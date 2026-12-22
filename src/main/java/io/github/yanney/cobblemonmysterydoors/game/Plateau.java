package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.properties.UncatchableProperty;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Le plateau de jeu dans le ciel : deux allées de trois portes en forme de Poké Ball, face au sud.
 * Sa position et ses dimensions servent aussi au client pour accrocher les indices au-dessus des portes.
 */
public final class Plateau {
    public static final int LANES = 2, DOORS = 3;
    /** Écart entre les centres des deux allées et le milieu du plateau. */
    static final int LANE_X = 12;
    static final int DOOR_SPACING = 7;
    /** Distance entre les joueurs et le mur des portes. */
    public static final int WALL_Z = 10;
    static final int HALF_WIDTH = 26, FRONT_Z = -14, BACK_Z = 18;
    static final int DOOR_HEIGHT = 5, AIM_HEIGHT = 11, ALCOVE_HEIGHT = 6;
    /** Place des joueurs, assez loin pour voir les trois portes et leurs écrans d'un coup. */
    static final int STAND_Z = -6;
    /** Milieu de l'écran d'indice, au-dessus du sol. */
    public static final double PANEL_Y = 8.5;
    /** L'écran est posé sur l'avant de la façade, deux blocs devant la porte. */
    public static final double PANEL_Z = Decor.FRONT - WALL_Z - 0.03;

    private static final int BLOCKS_PER_TICK = 1500;
    private static final String TAG = "cobblemonmysterydoors.display";
    /** Place disponible derrière une porte. */
    private static final float MAX_WIDTH = 4.2f, MAX_HEIGHT = 4.8f, MIN_HEIGHT = 2.6f;

    /** Le bouton de la Poké Ball, en relief au milieu de la porte. */
    private static final BlockState BUTTON = Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH);

    private static final Deque<Map.Entry<BlockPos, BlockState>> PENDING = new ArrayDeque<>();

    private Plateau() {}

    public static BlockPos origin() {
        DoorsConfig.DoorSettings c = DoorsConfig.get().doors;
        return new BlockPos(c.plateauX, c.plateauY, c.plateauZ);
    }

    /** Milieu d'une porte, au niveau du sol. Vu de face, la porte 0 est à gauche. */
    public static BlockPos door(BlockPos origin, int lane, int door) {
        int center = lane == 0 ? LANE_X : -LANE_X;
        return origin.offset(center + (1 - door) * DOOR_SPACING, 0, WALL_Z);
    }

    public static Vec3 stand(int lane) {
        BlockPos o = origin();
        return new Vec3(o.getX() + (lane == 0 ? LANE_X : -LANE_X) + 0.5, o.getY() + 1, o.getZ() + STAND_Z + 0.5);
    }

    /** La porte (ou son écran) que ce joueur regarde, ou -1. */
    public static int aimed(ServerPlayer p, int lane) {
        BlockPos o = origin();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double t = (o.getZ() + Decor.FRONT - eye.z) / look.z;
        if (look.z < 0.05 || t < 0) return -1;
        double x = eye.x + look.x * t, y = eye.y + look.y * t - o.getY();
        if (y < 0 || y > AIM_HEIGHT + 1) return -1;
        for (int d = 0; d < DOORS; d++) {
            if (Math.abs(x - (door(o, lane, d).getX() + 0.5)) <= DOOR_SPACING / 2.0) return d;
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
    }

    /** Un bloc de la porte : une Poké Ball ronde dans un cadre en bois, dorée à la dernière manche. */
    private static BlockState face(int dx, int y, boolean golden) {
        if (Math.abs(dx) == 2 && (y == 1 || y == DOOR_HEIGHT)) return Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();
        if (y == 3) {
            return (dx == 0 ? golden ? Blocks.SEA_LANTERN : Blocks.SMOOTH_QUARTZ : Blocks.BLACK_CONCRETE).defaultBlockState();
        }
        if (y > 3) return (golden ? Blocks.GOLD_BLOCK : Blocks.RED_CONCRETE).defaultBlockState();
        return Blocks.WHITE_CONCRETE.defaultBlockState();
    }

    static boolean building() {
        return !PENDING.isEmpty();
    }

    static void stopBuilding() {
        PENDING.clear();
    }

    static void tickBuilding(ServerLevel level) {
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
                BlockPos c = door(origin(), lane, d);
                for (int dx = -2; dx <= 2; dx++) {
                    for (int y = 1; y <= DOOR_HEIGHT; y++) {
                        put.accept(c.offset(dx, y, 0), face(dx, y, golden));
                        put.accept(c.offset(dx, y, -1), dx == 0 && y == 3 ? BUTTON : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Des barreaux devant une porte fermée à clé par l'adversaire. */
    static void bars(ServerLevel level, int lane, int door, boolean locked) {
        BlockPos c = door(origin(), lane, door);
        BlockState bar = !locked ? Blocks.AIR.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState()
                .setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
        for (int dx = -2; dx <= 2; dx++) {
            for (int y = 1; y <= DOOR_HEIGHT; y++) set(level, c.offset(dx, y, -1), !locked && dx == 0 && y == 3 ? BUTTON : bar);
        }
    }

    /** Étapes de l'ouverture : la Ball s'écarte depuis son milieu. */
    static final int OPEN_STEPS = 3;

    static void openStep(ServerLevel level, int lane, int door, int step) {
        BlockPos c = door(origin(), lane, door);
        if (step == 0) set(level, c.offset(0, 3, -1), Blocks.AIR.defaultBlockState());
        for (int dx = -2; dx <= 2; dx++) {
            set(level, c.offset(dx, 3 - step, 0), Blocks.AIR.defaultBlockState());
            set(level, c.offset(dx, 3 + step, 0), Blocks.AIR.defaultBlockState());
        }
        level.playSound(null, c.above(2), SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5f, 0.7f + step * 0.2f);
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
        e.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 1.2, 180f, 0f);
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
