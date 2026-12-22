package io.github.yanney.cobblemonmysterydoors.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Map;

/**
 * Le décor du plateau : un grand stand de fête foraine, comme celui du menu. Les portes sont au fond de niches, entre des
 * colonnes ; au-dessus, les écrans d'indices, un store rayé et une enseigne « ? ». Devant, une place et des jardins.
 * Le tout est enfermé sous un chapiteau : on ne voit jamais le ciel.
 * Le nord (z négatif) est le côté des joueurs. Coordonnées relatives à l'origine du plateau.
 */
final class Decor {
    /** Avant de la façade, et le plus haut bloc du décor. */
    static final int FRONT = Plateau.WALL_Z - 2, TOP = 31;
    private static final int LINTEL = 6, CORNICE = 11, SIGN_Y = 18, SQUARE_Z = -12;
    /** Hauteur du toit du chapiteau contre les murs et à son sommet. */
    private static final int WALLS = 18, RIDGE = 29;
    private static final String[] MARK = {
            ".###.",
            "#...#",
            "....#",
            "..##.",
            "..#..",
            ".....",
            "..#.."};

    private final Map<BlockPos, BlockState> plan;
    private final BlockPos origin;

    private Decor(Map<BlockPos, BlockState> plan, BlockPos origin) {
        this.plan = plan;
        this.origin = origin;
    }

    static void plan(Map<BlockPos, BlockState> plan, BlockPos origin) {
        Decor d = new Decor(plan, origin);
        d.empty();
        d.ground();
        d.facade();
        for (int lane = 0; lane < Plateau.LANES; lane++) {
            int center = lane == 0 ? Plateau.LANE_X : -Plateau.LANE_X;
            for (int door = 0; door < Plateau.DOORS; door++) d.niche(center + (1 - door) * Plateau.DOOR_SPACING, lane);
            d.sign(center);
        }
        d.awning();
        d.tower(0, true);
        d.tower(-Plateau.HALF_WIDTH + 1, false);
        d.tower(Plateau.HALF_WIDTH - 1, false);
        d.tent();
    }

    private void put(int x, int y, int z, BlockState s) {
        plan.put(origin.offset(x, y, z), s);
    }

    private void put(int x, int y, int z, Block b) {
        put(x, y, z, b.defaultBlockState());
    }

    private static BlockState stairs(Block b, Direction back, Half half) {
        return b.defaultBlockState().setValue(StairBlock.FACING, back).setValue(StairBlock.HALF, half);
    }

    private static BlockState slab(Block b, SlabType type) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState light() {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Une bande violette, une bande crème. */
    private static BlockState stripe(int x) {
        return (Math.floorMod(x, 2) == 0 ? Blocks.PURPLE_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
    }

    // ---------------------------------------------------------------- espace et sol

    private void empty() {
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = Plateau.FRONT_Z; z <= Plateau.BACK_Z; z++) {
                for (int y = 1; y <= TOP; y++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (z < FRONT - 1 && (y == 6 || y == 15) && x % 6 == 0 && z % 6 == 0) s = light();
                    put(x, y, z, s);
                }
            }
        }
    }

    private void ground() {
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = Plateau.FRONT_Z; z <= Plateau.BACK_Z; z++) {
                int dx = Math.abs(x) - Plateau.LANE_X, dz = z - Plateau.STAND_Z;
                boolean square = z >= FRONT || Math.abs(dx) <= 9 && z >= SQUARE_Z;
                BlockState ball = ball(dx * dx + dz * dz, dz, x > 0);
                if (ball != null) put(x, 0, z, ball);
                else if (z >= FRONT) put(x, 0, z, Blocks.DARK_OAK_PLANKS);
                else if (Math.abs(dx) == 9 && square || z == SQUARE_Z && square) put(x, 0, z, Blocks.STRIPPED_DARK_OAK_WOOD);
                else if (square) put(x, 0, z, (x + z) % 2 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE);
                else garden(x, z);
            }
        }
        for (int x : new int[]{-23, -3, 3, 23}) for (int z : new int[]{-11, -2}) lamp(x, z);
    }

    /** Un cercle de Poké Ball sous chaque joueur, rouge à gauche, bleu à droite. */
    private static BlockState ball(int d2, int dz, boolean red) {
        if (d2 <= 2) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (d2 <= 6 || d2 <= 30 && dz == 0 || d2 > 22 && d2 <= 30) return Blocks.BLACK_CONCRETE.defaultBlockState();
        if (d2 > 22) return null;
        return (dz <= 0 ? Blocks.WHITE_CONCRETE : red ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE).defaultBlockState();
    }

    /** Pelouse, fleurs, et des haies au milieu et sur les bords. */
    private void garden(int x, int z) {
        put(x, 0, z, Blocks.GRASS_BLOCK);
        int a = Math.abs(x), n = Math.floorMod(a * 31 + z * 17 + a * z, 11);
        if (a == 0) {
            put(x, 1, z, leaves(z % 3 == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
            put(x, 2, z, Blocks.BARRIER);
        } else if (a >= Plateau.HALF_WIDTH - 1 || z <= Plateau.FRONT_Z + 1) {
            put(x, 1, z, leaves(n < 4 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
        } else if (n < 5) {
            put(x, 1, z, n == 0 ? Blocks.ALLIUM : n == 1 ? Blocks.OXEYE_DAISY : n == 2 ? Blocks.AZURE_BLUET : Blocks.SHORT_GRASS);
        }
    }

    private void lamp(int x, int z) {
        put(x, 1, z, Blocks.DARK_OAK_LOG);
        put(x, 2, z, Blocks.DARK_OAK_FENCE);
        put(x, 3, z, Blocks.DARK_OAK_FENCE);
        put(x, 4, z, Blocks.LANTERN);
    }

    // ---------------------------------------------------------------- façade

    /** Le bâtiment plein, creusé ensuite par les niches. */
    private void facade() {
        BlockState beam = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = FRONT; z <= Plateau.BACK_Z; z++) {
                for (int y = 1; y <= CORNICE; y++) {
                    boolean front = z == FRONT;
                    if (z > Plateau.WALL_Z && y > Plateau.ALCOVE_HEIGHT + 1) break;
                    put(x, y, z, front && (y == LINTEL || y == CORNICE) ? beam : Blocks.DARK_OAK_PLANKS.defaultBlockState());
                }
            }
        }
    }

    /** Une porte au fond de sa niche : colonnes claires, arche, lanternes et rideau derrière le Pokémon. */
    private void niche(int cx, int lane) {
        for (int side = -1; side <= 1; side += 2) {
            int x = cx + side * 3;
            for (int y = 2; y < LINTEL - 1; y++) put(x, y, FRONT, Blocks.QUARTZ_PILLAR);
            put(x, 1, FRONT, Blocks.CHISELED_QUARTZ_BLOCK);
            put(x, LINTEL - 1, FRONT, Blocks.CHISELED_QUARTZ_BLOCK);
            put(x, 1, FRONT - 1, stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, Half.BOTTOM));
            put(x, LINTEL - 1, FRONT - 1, stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, Half.TOP));
            put(x, LINTEL - 2, FRONT - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int z = FRONT; z < Plateau.WALL_Z; z++) {
                put(cx + dx, 0, z, dx == -2 || dx == 2 ? Blocks.DARK_OAK_PLANKS : lane == 0 ? Blocks.RED_WOOL : Blocks.BLUE_WOOL);
                for (int y = 1; y <= Plateau.DOOR_HEIGHT; y++) put(cx + dx, y, z, Blocks.AIR);
            }
            for (int z = Plateau.WALL_Z + 1; z < Plateau.BACK_Z; z++) {
                boolean back = z == Plateau.BACK_Z - 1;
                put(cx + dx, 0, z, Blocks.SMOOTH_QUARTZ);
                for (int y = 1; y <= Plateau.ALCOVE_HEIGHT; y++) {
                    put(cx + dx, y, z, back ? dx % 2 == 0 ? Blocks.PURPLE_WOOL : Blocks.MAGENTA_WOOL : Blocks.AIR);
                }
            }
        }
        // Le cadre en bois devient une arche au ras de la façade.
        put(cx - 2, Plateau.DOOR_HEIGHT, FRONT, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST, Half.TOP));
        put(cx + 2, Plateau.DOOR_HEIGHT, FRONT, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, Half.TOP));
        for (int z = 1; z <= 5; z += 2) put(cx, 5, Plateau.WALL_Z + z, light());
        put(cx, 5, FRONT, light());
    }

    /** Le store rayé, qui descend vers les joueurs, avec un bord en festons et des ampoules. */
    private void awning() {
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            put(x, CORNICE + 3, FRONT + 1, stripe(x));
            put(x, CORNICE + 2, FRONT, stripe(x));
            put(x, CORNICE + 2, FRONT + 1, stripe(x));
            put(x, CORNICE + 1, FRONT, stripe(x));
            put(x, CORNICE + 1, FRONT - 1, stripe(x));
            if (Math.floorMod(x, 2) == 0) put(x, CORNICE, FRONT - 1, stripe(x));
            put(x, CORNICE + 3, FRONT + 2, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            put(x, CORNICE + 1, FRONT + 2, Blocks.DARK_OAK_PLANKS);
            put(x, CORNICE + 2, FRONT + 2, Blocks.DARK_OAK_PLANKS);
        }
    }

    /** Un grand disque doré et violet, avec un point d'interrogation lumineux en relief. */
    private void sign(int cx) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                int d2 = dx * dx + dy * dy;
                if (d2 > 29) continue;
                put(cx + dx, SIGN_Y + dy, FRONT + 1, d2 > 18 ? Blocks.GOLD_BLOCK : Blocks.PURPLE_CONCRETE);
                put(cx + dx, SIGN_Y + dy, FRONT + 2, Blocks.DARK_OAK_PLANKS);
                if (d2 > 18) put(cx + dx, SIGN_Y + dy, FRONT, Blocks.GOLD_BLOCK);
            }
        }
        for (int row = 0; row < MARK.length; row++) {
            for (int col = 0; col < 5; col++) {
                // Vu depuis le nord, x diminue vers la droite.
                if (MARK[row].charAt(col) == '#') put(cx + 2 - col, SIGN_Y + 3 - row, FRONT, Blocks.OCHRE_FROGLIGHT);
            }
        }
    }

    /** Hauteur de la toile : elle monte depuis les trois murs du côté des joueurs. */
    private static int roof(int x, int z) {
        int in = Math.min(Plateau.HALF_WIDTH - Math.abs(x), z - Plateau.FRONT_Z);
        return Math.min(RIDGE, WALLS + in * 3 / 5);
    }

    /** Une rayure large de deux blocs. */
    private static BlockState wide(int i) {
        return stripe(Math.floorDiv(i, 2));
    }

    /** Le chapiteau : un soubassement en bois, des murs et un toit en toile rayée, deux lustres. */
    private void tent() {
        int back = FRONT + 3;
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = Plateau.FRONT_Z; z <= back; z++) {
                boolean side = Math.abs(x) == Plateau.HALF_WIDTH, front = z == Plateau.FRONT_Z;
                int h = roof(x, z);
                // Sur les pentes de côté les rayures suivent z, sur celle de devant elles suivent x.
                BlockState cloth = wide(Plateau.HALF_WIDTH - Math.abs(x) < z - Plateau.FRONT_Z ? z : x);
                put(x, h, z, cloth);
                put(x, h + 1, z, cloth);
                if (z == back) {
                    for (int y = CORNICE + 1; y < h; y++) put(x, y, z, Blocks.DARK_OAK_PLANKS);
                } else if ((side || front) && z < FRONT - 1) {
                    int along = front ? x : z;
                    for (int y = 1; y < h; y++) {
                        put(x, y, z, along % 6 == 0 || y == 4 ? Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState()
                                : y < 4 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : wide(along));
                    }
                } else if (side) {
                    for (int y = CORNICE + 1; y < h; y++) {
                        if (plan.get(origin.offset(x, y, z)).isAir()) put(x, y, z, Blocks.DARK_OAK_PLANKS);
                    }
                }
            }
        }
        chandelier(Plateau.LANE_X, 0);
        chandelier(-Plateau.LANE_X, 0);
    }

    private void chandelier(int cx, int cz) {
        int y = WALLS - 1;
        for (int up = y + 1; up < roof(cx, cz); up++) put(cx, up, cz, Blocks.CHAIN);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int d = Math.abs(dx) + Math.abs(dz);
                if (d == 0) put(cx, y, cz, Blocks.GOLD_BLOCK);
                else if (dx == 0 || dz == 0) put(cx + dx, y, cz + dz, d == 2 ? Blocks.OCHRE_FROGLIGHT : Blocks.STRIPPED_DARK_OAK_WOOD);
                if (d == 2 && (dx == 0 || dz == 0)) {
                    put(cx + dx, y - 1, cz + dz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            }
        }
    }

    /** Une tour carrée qui dépasse de la façade ; celle du milieu a un toit pointu, les autres touchent la toile. */
    private void tower(int cx, boolean spire) {
        int half = 1, top = CORNICE + 5;
        for (int dx = -half; dx <= half; dx++) {
            boolean corner = Math.abs(dx) == half;
            for (int z = FRONT - 1; z <= FRONT + 1; z++) {
                for (int y = 1; y <= top; y++) {
                    Block b = y == 1 || y == top ? Blocks.CHISELED_QUARTZ_BLOCK : corner ? Blocks.QUARTZ_PILLAR
                            : y == LINTEL || y == CORNICE ? Blocks.OCHRE_FROGLIGHT : Blocks.PURPLE_CONCRETE;
                    put(cx + dx, y, z, b);
                }
                put(cx + dx, top + 1, z, Blocks.PURPLE_WOOL);
                if (!corner || z == FRONT) put(cx + dx, top + 2, z, Blocks.WHITE_WOOL);
            }
        }
        if (!spire) return;
        put(cx, top + 3, FRONT, Blocks.PURPLE_WOOL);
        put(cx, top + 4, FRONT, Blocks.PURPLE_WOOL);
        put(cx, top + 5, FRONT, Blocks.GOLD_BLOCK);
        put(cx, top + 6, FRONT, Blocks.LIGHTNING_ROD);
    }
}
