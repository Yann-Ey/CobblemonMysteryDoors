package io.github.yanney.cobblemonmysterydoors.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

/**
 * Le décor du plateau : deux salles rondes réunies, une par joueur, chacune sous sa coupole rayée comme un chapiteau.
 * Les portes sont de grandes Poké Balls bombées, cerclées d'or et d'ampoules, posées sur le mur courbe.
 * Le nord (z négatif) est le côté des joueurs. Coordonnées relatives à l'origine du plateau.
 */
final class Decor {
    /** Demi-axes d'une salle au sol. L'exposant donne un arrondi un peu plus plat derrière les portes. */
    private static final double RADIUS_X = 17, RADIUS_Z = 19, ROUND = 2.5;
    /** Le mur monte droit jusqu'à la corniche, puis la coupole s'arrondit jusqu'à son sommet. */
    private static final int CORNICE = 15, DOME = 12;
    static final int TOP = CORNICE + DOME + 1;
    private static final int STRIPES = 24, FOLDS = 72;
    private static final int SIGN_Y = 19, SIGN_Z = 6;
    /** Rayon au carré du cercle d'or autour d'une porte. */
    private static final int RING = 20;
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
        d.shell();
        d.ground();
        d.hedge();
        for (int lane = 0; lane < Plateau.LANES; lane++) {
            for (int door = 0; door < Plateau.DOORS; door++) d.frame(Plateau.door(BlockPos.ZERO, lane, door), lane);
            int center = Plateau.laneX(lane);
            d.sign(center);
            d.chandelier(center);
        }
        d.column(0, 6);
        d.column(0, -20);
    }

    private void put(int x, int y, int z, BlockState s) {
        plan.put(origin.offset(x, y, z), s);
    }

    private void put(int x, int y, int z, Block b) {
        put(x, y, z, b.defaultBlockState());
    }

    private static BlockState light() {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    // ---------------------------------------------------------------- salles

    /** Distance au centre de la salle la plus proche : 0 au centre, 1 sur le mur. */
    private static double reach(int x, int z) {
        double dx = (Math.abs(x) - Plateau.LANE_X) / RADIUS_X, dz = (z - Plateau.STAND_Z) / RADIUS_Z;
        return Math.pow(Math.abs(dx), ROUND) + Math.pow(Math.abs(dz), ROUND);
    }

    private static boolean inside(int x, int y, int z) {
        if (y < 1) return false;
        double up = Math.max(0, y - CORNICE) / (double) DOME;
        return Math.pow(reach(x, z), 2 / ROUND) + up * up < 1;
    }

    private static boolean touchesInside(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) if (inside(x + dx, y + dy, z + dz)) return true;
            }
        }
        return false;
    }

    /** Numéro de la part de cercle où se trouve ce bloc, vu du centre de sa salle. */
    private static int slice(int x, int z, int count) {
        double angle = Math.atan2(z - Plateau.STAND_Z, Math.abs(x) - Plateau.LANE_X) / (2 * Math.PI) + 0.5;
        return (int) Math.floor(angle * count + 0.5) % count;
    }

    private void shell() {
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = Plateau.FRONT_Z; z <= Plateau.BACK_Z; z++) {
                for (int y = 1; y <= TOP; y++) {
                    boolean in = inside(x, y, z);
                    if (in) put(x, y, z, (y == 5 || y == 13 || y == 21) && x % 6 == 0 && z % 6 == 0 ? light() : Blocks.AIR.defaultBlockState());
                    else put(x, y, z, touchesInside(x, y, z) ? wall(x, y, z) : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** De bas en haut : une plinthe claire, un rideau plissé, une corniche dorée à ampoules, puis la toile rayée. */
    private static BlockState wall(int x, int y, int z) {
        Block b;
        if (y == 1) b = Blocks.CHISELED_QUARTZ_BLOCK;
        else if (y == 2) b = Blocks.GOLD_BLOCK;
        else if (y < CORNICE - 1) b = slice(x, z, FOLDS) % 3 == 0 ? Blocks.PURPLE_CONCRETE : Blocks.PURPLE_WOOL;
        else if (y == CORNICE - 1) b = Blocks.SMOOTH_QUARTZ;
        else if (y == CORNICE) b = slice(x, z, FOLDS) % 3 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK;
        else {
            double r = Math.pow(reach(x, z), 1 / ROUND);
            if (r < 0.14) b = Blocks.OCHRE_FROGLIGHT;
            else if (r < 0.24) b = Blocks.GOLD_BLOCK;
            else b = slice(x, z, STRIPES) % 2 == 0 ? Blocks.PURPLE_WOOL : Blocks.WHITE_WOOL;
        }
        return b.defaultBlockState();
    }

    /** Des anneaux concentriques autour d'une grande Poké Ball, rouge pour le premier joueur, bleue pour l'autre. */
    private void ground() {
        for (int x = -Plateau.HALF_WIDTH; x <= Plateau.HALF_WIDTH; x++) {
            for (int z = Plateau.FRONT_Z; z <= Plateau.BACK_Z; z++) {
                int dx = Math.abs(x) - Plateau.LANE_X, dz = z - Plateau.STAND_Z;
                double r = Math.sqrt(dx * dx + dz * dz);
                BlockState ball = ball(r, dz, x > 0);
                if (ball != null) put(x, 0, z, ball);
                else if (r < 8.5) put(x, 0, z, Blocks.GOLD_BLOCK);
                else if (r < 12.5) put(x, 0, z, Blocks.SMOOTH_SANDSTONE);
                else if (r < 13.5) put(x, 0, z, Blocks.PURPLE_CONCRETE);
                else put(x, 0, z, slice(x, z, STRIPES) % 2 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE);
            }
        }
    }

    private static BlockState ball(double r, int dz, boolean red) {
        if (r > 7.5) return null;
        if (r < 1.5) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (r < 2.9 || dz == 0 || r > 6.5) return Blocks.BLACK_CONCRETE.defaultBlockState();
        return (dz < 0 ? Blocks.WHITE_CONCRETE : red ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE).defaultBlockState();
    }

    /** Une haie fleurie entre les deux salles, que les joueurs ne peuvent pas franchir. */
    private void hedge() {
        for (int z = Plateau.FRONT_Z; z <= Plateau.WALL_Z; z++) {
            if (!inside(0, 1, z)) continue;
            put(0, 1, z, leaves(z % 3 == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
            put(0, 2, z, Blocks.BARRIER);
        }
    }

    // ---------------------------------------------------------------- portes

    /** Le tour rond d'une porte, et l'alcôve à rideau où attend le Pokémon. */
    private void frame(BlockPos at, int lane) {
        int cx = at.getX(), cz = at.getZ();
        for (int dx = -4; dx <= 4; dx++) {
            for (int y = 0; y <= 8; y++) {
                int dy = y - Plateau.DOOR_Y, d2 = dx * dx + dy * dy;
                boolean ring = d2 > Plateau.BALL && d2 <= RING;
                for (int z = cz + 1; z <= cz + 7; z++) {
                    boolean room = inside(cx + dx, y, z);
                    boolean hollow = z < cz + 6 && y > 0 && (room ? d2 <= Plateau.BALL : Math.abs(dx) <= 3 && y <= 7);
                    if (hollow) put(cx + dx, y, z, Blocks.AIR);
                    else if (!room && z == cz + 6) put(cx + dx, y, z, Math.floorMod(dx, 2) == 0 ? Blocks.PURPLE_WOOL : Blocks.MAGENTA_WOOL);
                    else if (!room || ring) put(cx + dx, y, z, y == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.PURPLE_CONCRETE);
                }
                if (d2 > RING) continue;
                // Le mur courbe s'efface devant la porte.
                if (y > 0) for (int z = cz - 5; z < cz; z++) put(cx + dx, y, z, Blocks.AIR);
                if (!ring) continue;
                put(cx + dx, y, cz, Blocks.SMOOTH_QUARTZ);
                int bulb = (int) Math.round(Math.atan2(dy, dx) / (Math.PI / 12));
                put(cx + dx, y, cz - 1, bulb % 3 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int z = cz - 4; z <= cz - 2; z++) put(cx + dx, 0, z, lane == 0 ? Blocks.RED_WOOL : Blocks.BLUE_WOOL);
        }
        for (int z = cz + 1; z <= cz + 5; z += 2) put(cx, 7, z, light());
        // Éclaire la Ball de face.
        put(cx, 6, cz - 3, light());
        put(cx, 2, cz - 3, light());
    }

    // ---------------------------------------------------------------- ornements

    /** Un disque doré et violet suspendu sous la coupole, avec un point d'interrogation lumineux en relief. */
    private void sign(int cx) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                int d2 = dx * dx + dy * dy;
                if (d2 > RING) continue;
                put(cx + dx, SIGN_Y + dy, SIGN_Z, d2 > 12 ? Blocks.GOLD_BLOCK : Blocks.PURPLE_CONCRETE);
                if (d2 > 12) put(cx + dx, SIGN_Y + dy, SIGN_Z - 1, Blocks.GOLD_BLOCK);
            }
        }
        for (int row = 0; row < MARK.length; row++) {
            for (int col = 0; col < 5; col++) {
                // Vu depuis le nord, x diminue vers la droite.
                if (MARK[row].charAt(col) == '#') put(cx + 2 - col, SIGN_Y + 3 - row, SIGN_Z - 1, Blocks.OCHRE_FROGLIGHT);
            }
        }
        hang(cx, SIGN_Y + 5, SIGN_Z);
    }

    /** Une chaîne jusqu'à la toile. */
    private void hang(int x, int from, int z) {
        for (int y = from; inside(x, y, z); y++) put(x, y, z, Blocks.CHAIN);
    }

    /** Un grand anneau d'ampoules au milieu de la salle. */
    private void chandelier(int cx) {
        int y = CORNICE + 3, cz = Plateau.STAND_Z;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < 4.5 || r >= 5.5) continue;
                boolean bulb = Math.floorMod(dx + dz, 2) == 0;
                put(cx + dx, y, cz + dz, bulb ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
                if (dx == 0 || dz == 0) {
                    put(cx + dx, y - 1, cz + dz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    hang(cx + dx, y + 1, cz + dz);
                }
            }
        }
    }

    /** Une colonne en sucre d'orge, dont la bande violette tourne en montant. */
    private void column(int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 1; y <= TOP && (y <= 2 || inside(cx, y, cz) || y <= CORNICE); y++) {
                    boolean cap = y <= 2 || y == CORNICE;
                    double turn = Math.atan2(dz, dx) / (2 * Math.PI) + y / 10.0;
                    put(cx + dx, y, cz + dz, cap ? Blocks.GOLD_BLOCK
                            : Math.floorMod((int) Math.floor(turn * 4), 2) == 0 ? Blocks.PURPLE_CONCRETE : Blocks.SMOOTH_QUARTZ);
                }
            }
        }
    }
}
