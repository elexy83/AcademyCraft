package cn.academy.enemy.baba.world;

import cn.academy.enemy.baba.BabaContent;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ConcretePowderBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WallMountedBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.enums.SlabType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Arrays;

/**
 * What stands in the yard of a hideout of Baba Yoshio, block by block, before {@link BabaHideoutPiece} puts it in the world.
 * <p>
 * {@link #terminal} (2026-12-27) is made of Minecraft's blocks, after the container terminal where Misaka Mikoto destroyed the Type: Mantis
 * (Railgun T, ep. 6): Baba's truck under a shed of sheet metal, a yellow gantry crane astride the yard, containers stacked all around, and four of
 * them in the middle, which turn around it like the sails of a mill. The Mantis slides into them (it is stunned then), they hide from its slide and
 * its missiles, and one of them is open at both ends: it is too large to follow. Every lane is at least 5 blocks wide, for a Mantis of 3.
 * {@link #first} is the yard of before: the hideouts that a world already knows are finished with it.
 * <p>
 * x from 0 to the east, z from 0 (the truck's side) to the south (the gate), y = 0 the ground; the states are written in that frame.
 * tools/baba/arena.py draws the same yard out of the game, with the same functions: change both (tools/offline compares them).
 */
final class HideoutYard {

    static final int SIZE = 41, HEIGHT = 19, FIRST_SIZE = 33, FIRST_HEIGHT = 11;

    private static final BlockState AIR = Blocks.AIR.getDefaultState();

    final int size, height;
    private final BlockState[] blocks;
    /** The middle of the yard, which the Mantis guards; the rear door of the truck; where Baba appears in it. */
    BlockPos home, door, baba;
    /** Where the first Great Danes wait. */
    BlockPos[] dogs;

    private HideoutYard(int size, int height) {
        this.size = size;
        this.height = height;
        blocks = new BlockState[size * size * height];
        Arrays.fill(blocks, AIR);
    }

    BlockState get(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= size || y >= height || z >= size ? AIR : blocks[(y * size + z) * size + x];
    }

    private void put(int x, int y, int z, BlockState s) {
        blocks[(y * size + z) * size + x] = s;
    }

    private void put(int x, int y, int z, Block b) {
        put(x, y, z, b.getDefaultState());
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState edge, BlockState inside) {
        for (int x = x0; x <= x1; ++x) {
            for (int y = y0; y <= y1; ++y) {
                for (int z = z0; z <= z1; ++z) {
                    put(x, y, z, x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1 ? edge : inside);
                }
            }
        }
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        fill(x0, y0, z0, x1, y1, z1, s, s);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        fill(x0, y0, z0, x1, y1, z1, b.getDefaultState());
    }

    /** 0 to 1, always the same for the same place. */
    private static double dice(int i, int j, int seed) {
        int k = i * 374761393 + j * 668265263 + seed * 1442695041;
        k = (k ^ k >>> 13) * 1274126177;
        return ((k ^ k >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }

    /** 0 to 1, in patches of a few blocks. */
    private static double noise(int x, int z, int seed) {
        int i = Math.floorDiv(x, 5), j = Math.floorDiv(z, 5);
        double a = x / 5.0 - i, b = z / 5.0 - j;
        a = a * a * (3 - 2 * a);
        b = b * b * (3 - 2 * b);
        double patch = (dice(i, j, seed) * (1 - a) + dice(i + 1, j, seed) * a) * (1 - b)
                + (dice(i, j + 1, seed) * (1 - a) + dice(i + 1, j + 1, seed) * a) * b;
        return 0.6 * patch + 0.4 * dice(x + 991, z - 37, seed);
    }

    // ---- The truck

    /**
     * The trailer (x 6..20, z 1..7, y 2..7): a white hull over the command center (walls of screens, a ceiling with two green neon strips, a
     * console and a chair at its front, as in the anime), its rear door (x = 6), locked until the Mantis is destroyed, the steps up to it, its
     * wheels. It can't be broken.
     */
    private void trailer(int dx) {
        BlockState hull = BabaContent.TRUCK_HULL.getDefaultState();
        Block panel = BabaContent.TRUCK_PANEL, screen = BabaContent.MONITOR_WALL, neon = BabaContent.NEON_PANEL;
        fill(dx + 6, 2, 1, dx + 20, 7, 7, hull, AIR);
        fill(dx + 6, 2, 1, dx + 20, 2, 7, panel);
        fill(dx + 7, 3, 2, dx + 19, 5, 2, screen);
        fill(dx + 7, 3, 6, dx + 19, 5, 6, screen);
        fill(dx + 19, 3, 3, dx + 19, 5, 5, screen);
        fill(dx + 7, 6, 2, dx + 19, 6, 6, panel);
        fill(dx + 8, 6, 3, dx + 18, 6, 3, neon);
        fill(dx + 8, 6, 5, dx + 18, 6, 5, neon);
        fill(dx + 18, 3, 3, dx + 18, 3, 5, Blocks.POLISHED_BLACKSTONE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
        put(dx + 16, 3, 4, stairs(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.WEST));
        fill(dx + 6, 3, 3, dx + 6, 5, 5, BabaContent.TRUCK_DOOR);
        fill(dx + 5, 2, 3, dx + 5, 2, 5, stairs(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
        fill(dx + 5, 1, 3, dx + 5, 1, 5, Blocks.SMOOTH_STONE);
        fill(dx + 4, 1, 3, dx + 4, 1, 5, Blocks.SMOOTH_STONE_SLAB);
        for (int x : new int[] { 8, 9, 17, 18 }) {
            put(dx + x, 1, 1, Blocks.BLACK_CONCRETE);
            put(dx + x, 1, 7, Blocks.BLACK_CONCRETE);
        }
        for (int x : new int[] { 22, 23 }) {
            put(dx + x, 1, 2, Blocks.BLACK_CONCRETE);
            put(dx + x, 1, 6, Blocks.BLACK_CONCRETE);
        }
        door = new BlockPos(dx + 6, 4, 4);
        baba = new BlockPos(dx + 12, 3, 4);
    }

    /** The cab (x 21..26): its slanted windshield, its bumper and its lights, its mirrors; the hubs of the wheels, the guards between them. */
    private void cab(int dx) {
        BlockState hull = BabaContent.TRUCK_HULL.getDefaultState(), slope = stairs(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.WEST);
        fill(dx + 21, 2, 3, dx + 21, 5, 5, Blocks.GRAY_CONCRETE);
        fill(dx + 22, 2, 2, dx + 25, 6, 6, hull, AIR);
        fill(dx + 22, 2, 2, dx + 25, 2, 6, Blocks.GRAY_CONCRETE);
        fill(dx + 23, 4, 2, dx + 24, 5, 2, Blocks.TINTED_GLASS);
        fill(dx + 23, 4, 6, dx + 24, 5, 6, Blocks.TINTED_GLASS);
        fill(dx + 25, 4, 2, dx + 25, 5, 6, Blocks.TINTED_GLASS);
        fill(dx + 25, 6, 2, dx + 25, 6, 6, slope);
        fill(dx + 22, 7, 2, dx + 22, 7, 6, hull);
        fill(dx + 23, 7, 2, dx + 23, 7, 6, slope);
        fill(dx + 26, 1, 2, dx + 26, 1, 6, Blocks.LIGHT_GRAY_CONCRETE);
        fill(dx + 26, 2, 2, dx + 26, 2, 6, Blocks.GRAY_CONCRETE);
        put(dx + 26, 2, 2, Blocks.OCHRE_FROGLIGHT);
        put(dx + 26, 2, 6, Blocks.OCHRE_FROGLIGHT);
        fill(dx + 26, 3, 3, dx + 26, 3, 5, Blocks.POLISHED_BLACKSTONE_SLAB);
        fill(dx + 25, 4, 1, dx + 25, 5, 1, Blocks.POLISHED_BLACKSTONE_WALL);
        fill(dx + 25, 4, 7, dx + 25, 5, 7, Blocks.POLISHED_BLACKSTONE_WALL);
        BlockState hub = Blocks.STONE_BUTTON.getDefaultState().with(WallMountedBlock.FACE, BlockFace.WALL)
                .with(WallMountedBlock.FACING, Direction.SOUTH);
        for (int x : new int[] { 8, 9, 17, 18 }) {
            put(dx + x, 1, 8, hub);
        }
        for (int x : new int[] { 22, 23 }) {
            put(dx + x, 1, 7, hub);
        }
        fill(dx + 10, 1, 7, dx + 16, 1, 7, Blocks.IRON_BARS);
    }

    private static BlockState stairs(Block b, Direction facing) {
        return b.getDefaultState().with(StairsBlock.FACING, facing);
    }

    /** An open trapdoor: a panel standing on the side it turns its back to. */
    private static BlockState panel(Block trapdoor, Direction facing) {
        return trapdoor.getDefaultState().with(TrapdoorBlock.FACING, facing).with(TrapdoorBlock.OPEN, true);
    }

    // ---- What the terminal is made of

    /** The colours of a container: its two tones (its ribs), its frame, its doors. */
    private enum Paint {
        RED(Blocks.RED_CONCRETE, Blocks.RED_CONCRETE_POWDER, Blocks.RED_CONCRETE, Blocks.CRIMSON_TRAPDOOR),
        TEAL(Blocks.STRIPPED_WARPED_HYPHAE, Blocks.STRIPPED_WARPED_HYPHAE, Blocks.CYAN_CONCRETE, Blocks.WARPED_TRAPDOOR),
        WHITE(Blocks.QUARTZ_PILLAR, Blocks.QUARTZ_PILLAR, Blocks.LIGHT_GRAY_CONCRETE, Blocks.IRON_TRAPDOOR),
        BLUE(Blocks.LIGHT_BLUE_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE_POWDER, Blocks.LIGHT_BLUE_CONCRETE, Blocks.IRON_TRAPDOOR),
        GREEN(Blocks.GREEN_CONCRETE, Blocks.GREEN_CONCRETE_POWDER, Blocks.GREEN_CONCRETE, Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR),
        YELLOW(Blocks.YELLOW_CONCRETE, Blocks.YELLOW_CONCRETE_POWDER, Blocks.YELLOW_CONCRETE, Blocks.IRON_TRAPDOOR),
        ORANGE(Blocks.ORANGE_CONCRETE, Blocks.ORANGE_CONCRETE_POWDER, Blocks.ORANGE_TERRACOTTA, Blocks.WAXED_COPPER_TRAPDOOR);

        final Block rib, light, frame, doors;

        Paint(Block rib, Block light, Block frame, Block doors) {
            this.rib = rib;
            this.light = light;
            this.frame = frame;
            this.doors = doors;
        }
    }

    /**
     * A container of 3 x 3 blocks from the corner (x, y, z), so many blocks long along x or z, hollow. doors: at its far end (1), at its near one
     * (-1), not seen (0). Powder falls: it is only used where something holds it.
     */
    private void container(int x, int y, int z, int length, boolean alongX, Paint p, int doors) {
        box(x, y, z, length, alongX, p, false);
        int i = doors > 0 ? length : -1;
        if (doors == 0 || !isFree(x, y, z, i, alongX)) {
            return;
        }
        BlockState leaf = panel(p.doors, alongX ? doors > 0 ? Direction.EAST : Direction.WEST : doors > 0 ? Direction.SOUTH : Direction.NORTH);
        for (int a = 0; a < 3; ++a) {
            for (int h = 0; h < 3; ++h) {
                put(alongX ? x + i : x + a, y + h, alongX ? z + a : z + i, leaf);
            }
        }
    }

    private boolean isFree(int x, int y, int z, int i, boolean alongX) {
        for (int a = 0; a < 3; ++a) {
            for (int h = 0; h < 3; ++h) {
                if (!get(alongX ? x + i : x + a, y + h, alongX ? z + a : z + i).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** open: at both ends, one can run through it. */
    private void box(int x, int y, int z, int length, boolean alongX, Paint p, boolean open) {
        boolean powder = p.light instanceof ConcretePowderBlock;
        for (int i = 0; i < length; ++i) {
            boolean end = i == 0 || i == length - 1;
            for (int a = 0; a < 3; ++a) {
                for (int h = 0; h < 3; ++h) {
                    Block b;
                    if (a == 1 && h < 2 && (open || !end)) {   // inside; a pillar under the powder of its roof
                        b = powder && i % 2 == 1 && !open ? p.rib : Blocks.AIR;
                    } else {
                        b = end || open && a == 1 && powder ? p.frame : i % 2 == 1 ? p.light : p.rib;
                    }
                    put(alongX ? x + i : x + a, y + h, alongX ? z + a : z + i, b == Blocks.QUARTZ_PILLAR && h == 2 ? Blocks.SMOOTH_QUARTZ : b);
                }
            }
        }
    }

    /** Worn concrete, lighter than the Mantis; the rails of the crane, brown on both sides. */
    private void ground(int... rails) {
        for (int x = 0; x < size; ++x) {
            for (int z = 0; z < size; ++z) {
                double q = noise(x, z, 5);
                put(x, 0, z, q < 0.62 ? Blocks.LIGHT_GRAY_CONCRETE : q < 0.74 ? Blocks.STONE : Blocks.ANDESITE);
            }
        }
        for (int x : rails) {
            fill(x - 1, 0, 11, x + 1, 0, size - 5, Blocks.BROWN_TERRACOTTA);
            fill(x, 0, 11, x, 0, size - 5, Blocks.SMOOTH_QUARTZ);
        }
    }

    /** A painted line, worn through in places. */
    private void line(int x0, int z0, int x1, int z1, Block paint) {
        for (int x = x0; x <= x1; ++x) {
            for (int z = z0; z <= z1; ++z) {
                if (noise(x, z, 77) < 0.74) {
                    put(x, 0, z, paint);
                }
            }
        }
    }

    /** A curb, bars between posts (which stand one above them: with nothing on it, a wall between two bars is flat), the gate on the south side. */
    private void fence(int gate0, int gate1) {
        int n = size - 1;
        for (int i = 0; i <= n; ++i) {
            for (int[] p : new int[][] { { i, 0 }, { i, n }, { 0, i }, { n, i } }) {
                put(p[0], 0, p[1], Blocks.SMOOTH_STONE);
                if (p[1] == n && p[0] >= gate0 && p[0] <= gate1) {
                    continue;
                }
                boolean post = i % 8 == 0;
                fill(p[0], 1, p[1], p[0], post ? 4 : 3, p[1], post ? Blocks.POLISHED_BLACKSTONE_WALL : Blocks.IRON_BARS);
            }
        }
    }

    /** A street lamp. */
    private void mast(int x, int z) {
        put(x, 1, z, Blocks.POLISHED_BLACKSTONE);
        fill(x, 2, z, x, 6, z, Blocks.POLISHED_BLACKSTONE_WALL);
        put(x, 7, z, Blocks.OCHRE_FROGLIGHT);
        put(x, 8, z, Blocks.POLISHED_BLACKSTONE_SLAB);
    }

    /**
     * A floodlight high above the ground. The light of a block only reaches 14 blocks: what it lights below, dz further, is a block of light
     * (minecraft:light), which cannot be seen.
     */
    private void flood(int x, int y, int z, int dz) {
        put(x, y, z, Blocks.OCHRE_FROGLIGHT);
        put(x, 5, z + dz, Blocks.LIGHT);
    }

    private void stripes(int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; ++y) {
            put(x, y, z, y % 2 == 1 ? Blocks.BLACK_CONCRETE : Blocks.YELLOW_CONCRETE);
        }
    }

    /** The two posts of the gate, its barrier (raised). */
    private void gate(int x0, int x1) {
        int n = size - 1;
        for (int x : new int[] { x0 - 1, x1 + 1 }) {
            stripes(x, n, 1, 4);
            put(x, 5, n, Blocks.OCHRE_FROGLIGHT);
        }
        put(x0 - 1, 1, n - 1, Blocks.POLISHED_BLACKSTONE);
        for (int y = 2; y < 8; ++y) {
            put(x0 - 1, y, n - 1, y % 2 == 1 ? Blocks.RED_NETHER_BRICK_WALL : Blocks.DIORITE_WALL);
        }
    }

    private void barrels(int[][] places) {
        for (int[] p : places) {
            put(p[0], p[1], p[2], Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP));
        }
    }

    /** Turned to the north. */
    private void forklift(int x, int z) {
        fill(x, 1, z, x, 2, z, panel(Blocks.IRON_TRAPDOOR, Direction.NORTH));
        fill(x, 1, z + 1, x, 1, z + 2, Blocks.YELLOW_CONCRETE);
        put(x, 2, z + 2, stairs(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH));
        put(x, 1, z - 1, Blocks.IRON_TRAPDOOR);
    }

    /** The shed over the truck, open on the yard's side: walls of sheet metal between rust red posts, its ribbed roof on trusses, lamps. */
    private void shed(int x0, int x1, int z1, int high) {
        Block steel = Blocks.RED_NETHER_BRICKS, brace = Blocks.RED_NETHER_BRICK_WALL;
        for (int x = x0; x <= x1; ++x) {
            fill(x, 1, 0, x, high - 1, 0, (x - x0) % 7 == 0 ? steel : sheet(x));
        }
        for (int z = 0; z <= z1; ++z) {
            Block b = z == 0 || z == z1 ? steel : sheet(z);
            fill(x0, 1, z, x0, high - 1, z, b);
            fill(x1, 1, z, x1, high - 1, z, b);
        }
        fill(x0, high, 0, x1, high, 0, steel);
        fill(x0, high, z1, x1, high, z1, steel);
        for (int x = x0 + 1; x < x1; ++x) {
            put(x, high - 2, z1, Blocks.RED_NETHER_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
            if (x % 2 == 0) {
                put(x, high - 1, z1, brace);
            }
        }
        for (int x = x0 + 7; x < x1; x += 7) {
            for (int z = 1; z < z1; ++z) {
                put(x, high, z, steel);
                if (z % 2 == 0) {
                    put(x, high - 1, z, brace);
                }
            }
        }
        for (int x = x0 - 1; x <= x1 + 1; ++x) {
            fill(x, high + 1, 0, x, high + 1, z1 + 1, x % 2 == 0 ? Blocks.GRAY_CONCRETE : Blocks.CYAN_TERRACOTTA);
        }
        for (int x = x0 + 3; x < x1; x += 7) {
            put(x, high, 5, Blocks.OCHRE_FROGLIGHT);
        }
        for (int x : new int[] { x0 + 7, (x0 + x1) / 2, x1 - 7 }) {
            flood(x, high - 2, z1, 2);
        }
    }

    private static Block sheet(int i) {
        return i % 2 == 0 ? Blocks.CYAN_TERRACOTTA : Blocks.STRIPPED_WARPED_HYPHAE;
    }

    /**
     * The gantry crane astride the yard: four legs on their rails (x0 and x1), two girders with their guard rails (a ladder leads there), its
     * trolley above (hx, hz) and its cabin, and the container it sets down on the pile (never above the middle of the yard: it would stop the
     * Mantis's missiles, which rise first).
     */
    private void crane(int x0, int x1, int za, int zb, int high, int hx, int hz) {
        Block yellow = Blocks.YELLOW_CONCRETE, black = Blocks.BLACK_CONCRETE;
        for (int x : new int[] { x0, x1 }) {
            for (int z : new int[] { za, zb }) {
                fill(x, 1, z - 1, x, 1, z + 1, Blocks.POLISHED_BLACKSTONE);
                put(x, 1, z, black);
                stripes(x, z, 2, 5);
                fill(x, 6, z, x, high - 1, z, yellow);
            }
            fill(x, 8, za, x, 8, zb, yellow);
            fill(x, high - 1, za, x, high - 1, zb, yellow);
        }
        for (int z : new int[] { za, zb }) {
            fill(x0 - 3, high, z, x1 + 3, high, z, yellow);
            fill(x0 - 3, high + 1, z, x1 + 3, high + 1, z, panel(Blocks.IRON_TRAPDOOR, z == za ? Direction.SOUTH : Direction.NORTH));
        }
        for (int x : new int[] { x0 - 3, x1 + 3 }) {
            fill(x, high, za, x, high, zb, black);
        }
        for (int x : new int[] { x0 + 7, x0 + 15 }) {
            flood(x, high - 1, za, 0);
            flood(x, high - 1, zb, 0);
        }
        fill(x0 - 1, 1, za, x0 - 1, high, za, Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.WEST));
        // its trolley and its drum; its cabin under it
        fill(hx - 2, high + 1, za, hx + 2, high + 1, zb, black.getDefaultState(), Blocks.GRAY_CONCRETE.getDefaultState());
        fill(hx - 1, high + 2, hz - 1, hx + 1, high + 2, hz + 1, Blocks.POLISHED_BASALT.getDefaultState().with(PillarBlock.AXIS, Direction.Axis.Z));
        fill(hx - 6, high - 3, zb - 2, hx - 4, high - 1, zb, Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState(), AIR);
        fill(hx - 6, high - 3, zb - 2, hx - 4, high - 3, zb, yellow);
        fill(hx - 6, high, zb - 2, hx - 4, high, zb, yellow);
        // what hangs from it
        for (int x : new int[] { hx - 1, hx + 1 }) {
            for (int z : new int[] { hz - 2, hz + 2 }) {
                fill(x, 12, z, x, high, z, Blocks.CHAIN);
            }
        }
        fill(hx - 1, 11, hz - 2, hx + 1, 11, hz + 2, black.getDefaultState(), AIR);
        container(hx - 1, 8, hz - 3, 7, false, Paint.TEAL, 1);
    }

    // ---- The yards

    static HideoutYard terminal() {
        HideoutYard w = new HideoutYard(SIZE, HEIGHT);
        w.ground(5, 35);
        w.fence(18, 22);
        w.line(5, 9, 35, 9, Blocks.YELLOW_CONCRETE);
        w.line(17, 32, 17, 39, Blocks.WHITE_CONCRETE);
        w.line(23, 32, 23, 39, Blocks.WHITE_CONCRETE);
        // around: west, east, then on both sides of the gate
        w.container(1, 1, 2, 6, false, Paint.GREEN, 0);
        w.container(1, 1, 10, 11, false, Paint.RED, 1);
        w.container(1, 4, 11, 9, false, Paint.WHITE, 1);
        w.container(1, 1, 24, 11, false, Paint.TEAL, -1);
        w.container(1, 4, 24, 7, false, Paint.ORANGE, 1);
        w.container(37, 1, 2, 6, false, Paint.BLUE, 0);
        w.container(37, 1, 10, 9, false, Paint.YELLOW, 1);
        w.container(37, 4, 10, 7, false, Paint.TEAL, 1);
        w.container(37, 1, 22, 13, false, Paint.BLUE, -1);
        w.container(37, 4, 23, 9, false, Paint.RED, -1);
        w.container(37, 7, 24, 7, false, Paint.GREEN, 1);
        w.container(4, 1, 37, 11, true, Paint.WHITE, 1);
        w.container(4, 4, 37, 9, true, Paint.RED, 1);
        w.container(26, 1, 37, 11, true, Paint.GREEN, -1);
        w.container(28, 4, 37, 9, true, Paint.ORANGE, -1);
        // the middle
        w.container(10, 1, 14, 7, false, Paint.YELLOW, 1);
        w.container(24, 1, 13, 7, true, Paint.RED, 1);
        w.container(27, 1, 24, 7, false, Paint.GREEN, -1);
        w.container(27, 4, 24, 7, false, Paint.BLUE, -1);
        w.box(11, 1, 29, 7, true, Paint.WHITE, true);
        w.barrels(new int[][] { { 13, 1, 15 }, { 13, 1, 16 }, { 13, 2, 15 }, { 26, 1, 28 }, { 26, 1, 29 }, { 26, 2, 29 }, { 25, 1, 29 },
                { 24, 1, 12 }, { 2, 1, 22 }, { 2, 1, 23 }, { 3, 1, 22 }, { 38, 1, 20 }, { 18, 1, 28 }, { 18, 1, 29 }, { 18, 2, 29 } });
        w.mast(16, 38);
        w.mast(24, 38);
        w.mast(3, 36);
        w.mast(37, 36);
        w.gate(18, 22);
        w.forklift(36, 27);
        w.trailer(4);
        w.cab(4);
        w.shed(5, 35, 9, 11);
        w.crane(5, 35, 23, 31, 15, 28, 27);
        for (int x : new int[] { 5, 35 }) {   // lamps on its legs, over the heads
            for (int z : new int[] { 23, 31 }) {
                int in = x == 5 ? x + 1 : x - 1;
                w.put(in, 6, z, Blocks.OCHRE_FROGLIGHT);
                w.put(in, 7, z, Blocks.POLISHED_BLACKSTONE_SLAB);
            }
        }
        w.put(7, 5, 15, Blocks.LIGHT);   // where no lamp reaches
        w.put(24, 5, 19, Blocks.LIGHT);
        w.home = new BlockPos(20, 1, 22);
        w.dogs = new BlockPos[] { new BlockPos(14, 1, 11), new BlockPos(18, 1, 12), new BlockPos(32, 1, 11) };
        return w;
    }

    /** The yard until 2026-12-27: plain boxes along its sides, an empty middle. */
    static HideoutYard first() {
        HideoutYard w = new HideoutYard(FIRST_SIZE, FIRST_HEIGHT);
        int n = FIRST_SIZE - 1;
        w.fill(0, 0, 0, n, 0, n, Blocks.GRAY_CONCRETE);
        w.fill(4, 0, 9, 28, 0, 9, Blocks.YELLOW_CONCRETE);
        for (int z = 12; z <= 28; z += 4) {
            w.fill(5, 0, z, 6, 0, z, Blocks.LIGHT_GRAY_CONCRETE);
            w.fill(26, 0, z, 27, 0, z, Blocks.LIGHT_GRAY_CONCRETE);
        }
        for (int i = 0; i <= n; ++i) {
            for (int[] p : new int[][] { { i, 0 }, { i, n }, { 0, i }, { n, i } }) {
                w.put(p[0], 0, p[1], Blocks.SMOOTH_STONE);
                if (p[1] != n || p[0] < 14 || p[0] > 18) {
                    w.fill(p[0], 1, p[1], p[0], 2, p[1], Blocks.IRON_BARS);
                }
            }
        }
        for (int x : new int[] { 4, 28 }) {
            for (int z : new int[] { 10, 29 }) {
                w.fill(x, 1, z, x, 4, z, Blocks.POLISHED_BLACKSTONE_WALL);
                w.put(x, 5, z, Blocks.SEA_LANTERN);
                w.put(x, 6, z, Blocks.SMOOTH_STONE_SLAB);
            }
        }
        w.plain(1, 1, 11, 3, 3, 17, Blocks.RED_CONCRETE);
        w.plain(1, 4, 11, 3, 6, 17, Blocks.BLUE_CONCRETE);
        w.plain(1, 1, 20, 3, 3, 26, Blocks.GREEN_CONCRETE);
        w.plain(29, 1, 10, 31, 3, 16, Blocks.YELLOW_CONCRETE);
        w.plain(29, 1, 18, 31, 3, 24, Blocks.WHITE_CONCRETE);
        w.plain(29, 4, 18, 31, 6, 24, Blocks.RED_CONCRETE);
        w.plain(26, 1, 2, 31, 3, 4, Blocks.LIGHT_BLUE_CONCRETE);
        w.put(4, 1, 19, Blocks.BARREL);
        w.put(4, 1, 18, Blocks.BARREL);
        w.put(28, 1, 17, Blocks.BARREL);
        w.trailer(0);
        w.fill(21, 2, 2, 25, 6, 6, BabaContent.TRUCK_HULL.getDefaultState(), AIR);
        w.fill(25, 4, 3, 25, 5, 5, Blocks.TINTED_GLASS);
        w.fill(23, 4, 2, 24, 5, 2, Blocks.TINTED_GLASS);
        w.fill(23, 4, 6, 24, 5, 6, Blocks.TINTED_GLASS);
        w.fill(25, 2, 2, 25, 2, 6, BabaContent.TRUCK_PANEL);
        w.put(25, 3, 2, Blocks.SEA_LANTERN);
        w.put(25, 3, 6, Blocks.SEA_LANTERN);
        w.home = new BlockPos(16, 1, 20);
        w.dogs = new BlockPos[] { new BlockPos(10, 1, 11), new BlockPos(14, 1, 12), new BlockPos(18, 1, 11) };
        return w;
    }

    private void plain(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        fill(x0, y0, z0, x1, y1, z1, b.getDefaultState(), AIR);
        if (z1 - z0 >= 4) {
            put(x0 + 1, y0 + 1, z1, Blocks.IRON_BLOCK);
        }
    }

}
