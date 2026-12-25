package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.properties.UncatchableProperty;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * Le plateau de jeu dans le ciel : deux allées de trois portes en forme de Poké Ball, face au sud.
 * Sa position et ses dimensions servent aussi au client pour accrocher les indices au-dessus des portes.
 */
public final class Plateau {
    public static final int LANES = 2, DOORS = 3;
    /** Écart entre les centres des deux salles et le milieu du plateau. */
    static final int LANE_X = 14;
    static final int DOOR_SPACING = 9;
    /** Place de la porte du milieu ; les deux autres avancent un peu, le long du mur courbe. */
    static final int WALL_Z = 12, SIDE_FORWARD = 2;
    static final int HALF_WIDTH = 33, FRONT_Z = -28, BACK_Z = 20;
    /** Hauteur du centre de la Poké Ball, et son rayon au carré en blocs. */
    static final int DOOR_Y = 4, BALL = 10;
    private static final int BALL_RADIUS = 3, BULGE = 5, AIM_HEIGHT = 15;
    /** Place des joueurs : le centre de la salle, assez loin pour voir les trois portes et leurs écrans d'un coup. */
    static final int STAND_Z = -7;
    private static final int WATCH_ASIDE = 4, WATCH_BACK = 3;
    /** Milieu de l'écran d'indice, au-dessus du sol. */
    public static final double PANEL_Y = 11.7;
    /** L'écran est posé au-dessus du cercle d'or, un bloc devant la porte. */
    public static final double PANEL_Z = -1.05;
    /** Les écrans de côté sont tournés vers le joueur. */
    private static final float PANEL_TURN = 24;

    private static final int BLOCKS_PER_TICK = 2500;
    private static final String TAG = "cobblemonmysterydoors.display";
    /** Place disponible derrière une porte. */
    private static final float MAX_WIDTH = 5f, MAX_HEIGHT = 5.8f, MIN_HEIGHT = 4f;

    /** Le bouton de la Poké Ball, en relief au milieu de la porte. */
    private static final BlockState BUTTON = Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH);

    private static final Deque<Map.Entry<BlockPos, BlockState>> PENDING = new ArrayDeque<>();
    /** Garde les chunks du plateau chargés jusqu'à l'arrivée des joueurs : les charger pendant la pose fige le serveur. */
    private static final TicketType<ChunkPos> HOLD = TicketType.create(CobblemonMysteryDoors.MOD_ID + ":plateau",
            Comparator.comparingLong(ChunkPos::toLong), 200);
    private static Set<ChunkPos> held = Set.of();

    private Plateau() {}

    public static BlockPos origin() {
        DoorsConfig.DoorSettings c = DoorsConfig.get().doors;
        return new BlockPos(c.plateauX, c.plateauY, c.plateauZ);
    }

    /** Milieu d'une porte, au niveau du sol. Vu de face, la porte 0 est à gauche. */
    public static BlockPos door(BlockPos origin, int lane, int door) {
        return origin.offset(laneX(lane) + (1 - door) * DOOR_SPACING, 0, door == 1 ? WALL_Z : WALL_Z - SIDE_FORWARD);
    }

    static int laneX(int lane) {
        return lane == 0 ? LANE_X : -LANE_X;
    }

    /** Angle de l'écran d'indice d'une porte, en degrés, 180 étant plein nord. */
    public static float panelYaw(int door) {
        return 180 + (1 - door) * PANEL_TURN;
    }

    /** Place de celui qui joue dans cette salle, ou de celui qui le regarde, en retrait du côté de l'autre salle. */
    public static Vec3 stand(int lane, boolean playing) {
        BlockPos o = origin();
        int side = playing ? 0 : lane == 0 ? -WATCH_ASIDE : WATCH_ASIDE;
        return new Vec3(o.getX() + laneX(lane) + side + 0.5, o.getY() + 1, o.getZ() + STAND_Z - (playing ? 0 : WATCH_BACK) + 0.5);
    }

    /** La porte (ou son écran) que ce joueur regarde, ou -1. */
    public static int aimed(ServerPlayer p, int lane) {
        BlockPos o = origin();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        if (look.z < 0.05) return -1;
        for (int d = 0; d < DOORS; d++) {
            BlockPos door = door(o, lane, d);
            double t = (door.getZ() - 1 - eye.z) / look.z;
            double x = eye.x + look.x * t, y = eye.y + look.y * t - o.getY();
            if (t > 0 && y >= 0 && y <= AIM_HEIGHT && Math.abs(x - (door.getX() + 0.5)) <= DOOR_SPACING / 2.0) return d;
        }
        return -1;
    }

    // ---------------------------------------------------------------- construction

    static void startBuilding(ServerLevel level) {
        PENDING.clear();
        clearDisplays(level);
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        Decor.plan(plan, origin());
        close(plan::put, false);
        PENDING.addAll(plan.entrySet());
        held = plan.keySet().stream().map(ChunkPos::new).collect(Collectors.toSet());
    }

    /** Un bloc de la porte : une Poké Ball ronde, dorée à la dernière manche. */
    private static BlockState face(int dx, int dy, boolean golden) {
        int d2 = dx * dx + dy * dy;
        if (d2 == 0) return (golden ? Blocks.SEA_LANTERN : Blocks.SMOOTH_QUARTZ).defaultBlockState();
        if (dy == 0 || d2 == 1) return Blocks.BLACK_CONCRETE.defaultBlockState();
        if (dy > 0) return (golden ? Blocks.GOLD_BLOCK : Blocks.RED_WOOL).defaultBlockState();
        return Blocks.WHITE_CONCRETE.defaultBlockState();
    }

    /** Parcourt les cases rondes d'une porte. */
    private static void ball(BiConsumer<Integer, Integer> cell) {
        for (int dx = -BALL_RADIUS; dx <= BALL_RADIUS; dx++) {
            for (int dy = -BALL_RADIUS; dy <= BALL_RADIUS; dy++) if (dx * dx + dy * dy <= BALL) cell.accept(dx, dy);
        }
    }

    static boolean building() {
        return !PENDING.isEmpty();
    }

    static void stopBuilding() {
        PENDING.clear();
    }

    static void tickBuilding(ServerLevel level) {
        for (ChunkPos chunk : held) level.getChunkSource().addRegionTicket(HOLD, chunk, 0, chunk);
        for (ChunkPos chunk : held) if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return; // en préparation
        for (int n = 0; n < BLOCKS_PER_TICK && !PENDING.isEmpty(); n++) {
            Map.Entry<BlockPos, BlockState> e = PENDING.poll();
            set(level, e.getKey(), e.getValue());
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos) != state) level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // ---------------------------------------------------------------- portes

    static void close(ServerLevel level, boolean golden) {
        clearDisplays(level);
        close((pos, state) -> set(level, pos, state), golden);
    }

    private static void close(BiConsumer<BlockPos, BlockState> put, boolean golden) {
        for (int lane = 0; lane < LANES; lane++) {
            for (int d = 0; d < DOORS; d++) {
                BlockPos c = door(origin(), lane, d).above(DOOR_Y);
                ball((dx, dy) -> {
                    put.accept(c.offset(dx, dy, 0), face(dx, dy, golden));
                    // Le milieu avance d'un bloc : la Ball est bombée.
                    put.accept(c.offset(dx, dy, -1), dx * dx + dy * dy <= BULGE ? face(dx, dy, golden) : Blocks.AIR.defaultBlockState());
                    put.accept(c.offset(dx, dy, -2), dx == 0 && dy == 0 ? BUTTON : Blocks.AIR.defaultBlockState());
                });
            }
        }
    }

    /** Des barreaux devant une porte fermée à clé par l'adversaire. */
    static void bars(ServerLevel level, int lane, int door, boolean locked) {
        BlockPos c = door(origin(), lane, door).above(DOOR_Y);
        BlockState bar = !locked ? Blocks.AIR.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState()
                .setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
        ball((dx, dy) -> set(level, c.offset(dx, dy, -2), !locked && dx == 0 && dy == 0 ? BUTTON : bar));
    }

    /** Étapes de l'ouverture : la Ball s'écarte depuis son milieu. */
    static final int OPEN_STEPS = BALL_RADIUS + 1;

    static void openStep(ServerLevel level, int lane, int door, int step) {
        BlockPos c = door(origin(), lane, door).above(DOOR_Y);
        ball((dx, dy) -> {
            if (Math.abs(dy) != step) return;
            for (int z = -2; z <= 0; z++) set(level, c.offset(dx, dy, z), Blocks.AIR.defaultBlockState());
        });
        level.playSound(null, c, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5f, 0.7f + step * 0.2f);
    }

    /** Montre un Pokémon derrière sa porte, mis à une taille qui remplit bien l'alcôve. */
    static void show(ServerLevel level, int lane, int door, Pokemon pokemon) {
        remove(level, lane, door);
        Pokemon copy = pokemon.clone(true, level.registryAccess());
        copy.getCustomProperties().add(UncatchableProperty.INSTANCE.uncatchable());
        EntityDimensions box = copy.getForm().getHitbox();
        float base = copy.getForm().getBaseScale();
        float width = box.width() * base, height = box.height() * base;
        float scale = Math.min(MAX_WIDTH / width, MAX_HEIGHT / height);
        // Un petit Pokémon est un peu grossi pour rester visible, jamais plus que nécessaire.
        copy.setScaleModifier(Math.min(scale, Math.max(1f, MIN_HEIGHT / height)));
        PokemonEntity e = new PokemonEntity(level, copy, CobblemonEntities.POKEMON);
        BlockPos c = door(origin(), lane, door);
        e.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 1.6, 180f, 0f);
        e.setYHeadRot(180f);
        e.setYBodyRot(180f);
        e.setNoAi(true);
        e.setInvulnerable(true);
        e.setPersistenceRequired();
        e.getEntityData().set(PokemonEntity.getUNBATTLEABLE(), true);
        e.getEntityData().set(PokemonEntity.getHIDE_LABEL(), true);
        e.addTag(TAG);
        e.addTag(TAG + "." + lane + "." + door);
        level.addFreshEntity(e);
        level.sendParticles(pokemon.getShiny() ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.CLOUD,
                e.getX(), e.getY() + 1.2, e.getZ() - 1, pokemon.getShiny() ? 80 : 25, 1, 1, 0.6, 0.15);
    }

    static void cry(ServerLevel level, int lane, int door) {
        for (PokemonEntity e : displays(level)) if (e.getTags().contains(TAG + "." + lane + "." + door)) e.cry();
    }

    private static void remove(ServerLevel level, int lane, int door) {
        for (PokemonEntity e : displays(level)) if (e.getTags().contains(TAG + "." + lane + "." + door)) e.discard();
    }

    static void clearDisplays(ServerLevel level) {
        displays(level).forEach(PokemonEntity::discard);
    }

    public static java.util.List<PokemonEntity> displays(ServerLevel level) {
        return level.getEntitiesOfClass(PokemonEntity.class, new AABB(origin()).inflate(HALF_WIDTH + 8), Plateau::isDisplay);
    }

    static boolean isDisplay(net.minecraft.world.entity.Entity e) {
        return e.getTags().contains(TAG);
    }
}
