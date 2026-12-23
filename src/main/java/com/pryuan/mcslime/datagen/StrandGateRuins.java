package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.BrassRingMath;
import com.pryuan.mcslime.block.EmberGatePartsData;
import com.pryuan.mcslime.block.StrandGatePartsData;

import java.util.ArrayList;
import java.util.List;

import static com.pryuan.mcslime.datagen.StrandGate.CAVE;
import static com.pryuan.mcslime.datagen.StrandGate.D;
import static com.pryuan.mcslime.datagen.StrandGate.DOOR_U;
import static com.pryuan.mcslime.datagen.StrandGate.DOOR_Z;
import static com.pryuan.mcslime.datagen.StrandGate.FLOOR;
import static com.pryuan.mcslime.datagen.StrandGate.LILAC;
import static com.pryuan.mcslime.datagen.StrandGate.ROCK;
import static com.pryuan.mcslime.datagen.StrandGate.WINE;
import static com.pryuan.mcslime.datagen.StrandGate.x;

/**
 * What was built in the Strand gate's caves besides their stones, and what hangs, stands and grows there, each piece where SR2 has it
 * (zoneStrandLabyrinthGate at 70 %; user: 太平淡了 沒有裝飾建築也都太方正). Cells are {@code u} past the Gordo's hole, {@code y} and
 * {@code z} the template's, as in {@link StrandGate}.
 */
final class StrandGateRuins {
    private static final String[] WAY = {"north", "east", "south", "west"};
    /** The great arches {their first block, their last along the way, the middle of their circle}. */
    private static final int[][] ARCHES = {{146, 149, 25}, {159, 160, 25}, {172, 173, 26}, {187, 195, 28}};
    /** labyBlock_Arch_C along the passage to the hall: {u, the middle's z}. */
    private static final int[] ROUND = {54, 61};
    /** overgrownMushroom03 to 05 {u, y, z}. */
    private static final int[][] BELLS = {{-12, 12, 19}, {6, 12, 40}, {15, 13, 33}, {26, 14, 28}, {29, 18, 42}, {40, 20, 50}, {53, 20, 38}, {97, 23, 50}, {111, 22, 34}, {110, 24, 47}, {124, 22, 47},
            {131, 22, 50}, {147, 20, 47}, {150, 21, 46}, {158, 19, 65}, {171, 14, 66}, {188, 21, 48}, {187, 21, 67}, {202, 16, 60}, {184, 12, 50}};
    /** overgrownMushroom01, 02. */
    private static final int[][] SHELVES = {{-8, 12, 36}, {11, 12, 14}, {22, 12, 38}, {47, 20, 54}, {99, 23, 48}, {104, 24, 28}, {127, 22, 41}, {152, 22, 45}, {159, 20, 48}, {188, 23, 66}, {171, 14, 49}, {199, 16, 50}};
    /** overgrownTree with its leaves. */
    private static final int[][] TREES = {{-13, 13, 35}, {18, 13, 22}, {42, 20, 38}, {58, 20, 47}, {128, 23, 55}, {162, 19, 69}, {176, 19, 47}, {152, 19, 45}};
    /** overgrownRoots05, 06: where they come out of the wall. */
    private static final int[][] ROOTS = {{-4, 34, 14}, {-3, 36, 40}, {3, 38, 14}, {8, 36, 42}, {24, 32, 40}, {32, 28, 48}, {40, 26, 44}, {88, 36, 30}, {104, 36, 34}, {156, 32, 70}, {165, 30, 46}, {165, 34, 72},
            {176, 32, 72}, {180, 32, 45}, {183, 34, 72}, {199, 34, 48}};
    /** rockFields05_floating and more like it, afloat over the void and in the pit. */
    private static final int[][] AFLOAT = {{151, 26, 50}, {155, 17, 64}, {158, 13, 51}, {163, 29, 64}, {164, 23, 49}, {166, 14, 65}, {168, 34, 55}, {170, 26, 66}, {175, 13, 52}, {178, 30, 51}, {181, 24, 67}, {183, 15, 50},
            {186, 13, 64}, {199, 28, 66}, {198, 24, 50}, {-6, 22, 34}, {8, 26, 32}, {14, 21, 20}, {-10, 28, 26}, {4, 31, 38}};
    /** Blue leaves massed under the roof with ivy from them {u, z, radius, the ivy's length}. */
    private static final int[][] CLUMPS = {{-10, 20, 2, 9}, {-8, 38, 2, 8}, {6, 40, 2, 10}, {14, 18, 2, 9}, {20, 40, 2, 7}, {30, 36, 2, 6}, {38, 50, 2, 6}, {48, 38, 2, 5}, {47, 54, 2, 6}, {57, 40, 1, 4}, {66, 46, 1, 4},
            {86, 48, 2, 6}, {92, 34, 2, 7}, {100, 44, 2, 6}, {106, 34, 2, 7}, {123, 47, 2, 5}, {130, 46, 2, 5}, {134, 60, 1, 4}, {153, 50, 2, 8}, {155, 67, 2, 9}, {165, 51, 2, 7}, {167, 67, 2, 9}, {178, 49, 2, 8},
            {179, 68, 2, 9}, {200, 53, 2, 8}, {201, 65, 2, 9}};
    /** Pink wisteria down from the roof {u, z, length}. */
    private static final int[][] WISTERIA = {{-5, 30, 6}, {10, 24, 5}, {13, 36, 6}, {36, 40, 4}, {44, 50, 4}, {52, 47, 3}, {84, 44, 4}, {97, 38, 5}, {103, 46, 4}, {126, 44, 3}, {154, 58, 4}, {156, 53, 6}, {164, 62, 5}, {169, 52, 6},
            {177, 57, 4}, {181, 64, 6}, {184, 54, 4}};
    /** labyHanging03 to 05 {u, z, y it hangs down to, which}. */
    private static final int[][] COPPER = {{137, 54, 26, 0}, {138, 61, 27, 2}, {141, 54, 26, 1}, {141, 60, 26, 3}, {191, 53, 27, 0}, {191, 54, 29, 2}, {191, 55, 28, 1}, {191, 61, 28, 3}, {191, 62, 29, 0}, {191, 63, 27, 2},
            {80, 37, 29, 0}, {80, 44, 30, 1}, {112, 37, 29, 2}, {112, 43, 29, 3}};
    private static final String[] PENDANT = {"plate", "keyhole", "ring", "loop"};
    /** labyLampHanging01 {u, z, y of its foot}. */
    private static final int[][] HANGING = {{44, 44, 24}, {57, 44, 24}, {88, 37, 27}, {88, 43, 28}, {101, 40, 28}, {128, 48, 26}, {153, 52, 28}, {153, 63, 27}, {166, 53, 27}, {166, 64, 28}, {180, 52, 27}, {180, 65, 28}, {191, 51, 26},
            {191, 65, 26}};
    /** labyLamp03 {u, y, the wall's side along z}: on the way's walls. */
    private static final int[][] LAMPS = {{18, 15, -1}, {28, 18, 1}, {37, 21, -1}, {46, 21, 1}, {51, 21, -1}, {66, 22, 1}, {66, 22, -1}, {76, 23, 1}, {76, 23, -1}, {90, 23, 1}, {100, 23, -1}, {107, 23, 1}, {122, 23, -1}, {122, 23, 1},
            {133, 23, 1}, {140, 23, -1}, {140, 23, 1}};
    /** mesh_labyPottery {u, z, the shape}. */
    private static final int[][] POTS = {{39, 49, 0}, {52, 42, 1}, {69, 43, 0}, {79, 44, 2}, {107, 44, 1}, {119, 44, 0}, {136, 54, 2}, {146, 55, 0}, {151, 61, 1}, {155, 59, 0}, {163, 62, 1}, {171, 54, 2}, {181, 61, 0}, {187, 53, 1}, {187, 64, 1}};
    /** Fallen stones {u, z, which, how it is turned}. */
    private static final int[][] RUBBLE = {{-14, 26, 0, 0}, {-10, 34, 2, 1}, {-3, 40, 1, 2}, {9, 36, 3, 0}, {12, 26, 0, 3}, {15, 16, 1, 1}, {21, 28, 2, 2}, {33, 34, 0, 1}, {35, 50, 1, 0}, {43, 54, 2, 3}, {55, 51, 0, 2}, {62, 37, 3, 1},
            {74, 45, 1, 0}, {86, 46, 2, 1}, {100, 34, 0, 2}, {104, 33, 1, 3}, {106, 46, 3, 0}, {121, 36, 2, 1}, {126, 53, 0, 2}, {133, 62, 1, 1}, {138, 64, 2, 0}, {200, 62, 0, 0}, {199, 54, 2, 2}};
    private static final String[] BOULDER = {"labyrinth_violet_boulder", "labyrinth_violet_boulder_tall", "labyrinth_violet_boulder_wide", "labyrinth_violet_boulder_group"};
    /** Their cells along the width, the height, the depth, and those that no stone reaches (LabyrinthBoulderData). */
    private static final int[][] BOULDER_SIZE = {{2, 2, 2}, {2, 3, 2}, {3, 2, 2}, {2, 1, 2}}, BOULDER_EMPTY = {{}, {}, {6, 9}, {}};
    /** Where a thing goes that has no room in its own place. */
    private static final List<int[]> NEAR = new ArrayList<>();

    static {
        for (int a = -7; a <= 7; a++) for (int b = -7; b <= 7; b++) NEAR.add(new int[]{a, b});
        NEAR.sort(java.util.Comparator.comparingInt(d -> d[0] * d[0] + d[1] * d[1]));
    }

    private final StrandGate s;
    private final StoryStructureBuilder.TemplateGrid g;

    StrandGateRuins(StrandGate s) {
        this.s = s;
        this.g = s.g;
    }

    /** All of it, after the puzzle, the door and the portal are in their places. */
    void build() {
        for (int[] a : ARCHES) greatArch(a);
        for (int u : ROUND) roundArch(u);
        doorRing(DOOR_U - 2, "east");
        doorRing(DOOR_U + 2, "west");
        lampPost(9, 26);
        stalactites();
        for (int[] c : CLUMPS) clump(c[0], c[1], c[2], c[3]);
        for (int[] c : COPPER) copper(c);
        for (int[] h : HANGING) hangingLamp(h[0], h[1], h[2]);
        for (int[] l : LAMPS) wallLamp(l[0], l[1], l[2]);
        for (int[] t : TREES) for (int[] d : NEAR) if (tree(t[0] + d[0], t[1], t[2] + d[1])) break;
        for (int[] r : ROOTS) roots(r[0], r[1], r[2]);
        for (int[] b : BELLS) for (int[] d : NEAR) if (whole("strand_bell_shrooms", StrandGatePartsData.BELL, b[0] + d[0], b[1], b[2] + d[1], (b[0] + b[2]) & 3)) break;
        for (int[] b : SHELVES) for (int[] d : NEAR) if (whole("strand_shelf_shroom", StrandGatePartsData.SHELF, b[0] + d[0], b[1], b[2] + d[1], (b[0] + b[2]) & 3)) break;
        for (int[] r : RUBBLE) for (int[] d : NEAR) if (boulder(r[0] + d[0], r[1] + d[1], r[2], r[3])) break;
        for (int[] p : POTS) for (int[] d : NEAR) if (pot(p[0] + d[0], p[1] + d[1], p[2])) break;
        for (int[] w : WISTERIA) wisteria(w[0], w[1], w[2]);
        for (int i = 0; i < AFLOAT.length; i++) afloat(AFLOAT[i], i % 4);
        drapes();
        litter();
    }

    // ---- cells

    private String at(int u, int y, int z) {
        return String.valueOf(g.idAt(x(u), y, z));
    }

    private boolean free(int u, int y, int z) {
        return y < D - 8 && CAVE.equals(at(u, y, z)) && !beam(u, y, z);
    }

    /** The puzzle's beams, and the hole that one falls down. */
    private static boolean beam(int u, int y, int z) {
        int[] a = StrandGate.LAMP, b = StrandGate.MIRROR, c = StrandGate.ORB;
        return y > FLOOR && y <= FLOOR + 5 && (Math.abs(z - a[1]) <= 1 && u >= a[0] - 1 && u <= b[0] + 1 || Math.abs(u - b[0]) <= 1 && z >= b[1] - 1 && z <= c[1] + 1)
                || Math.hypot(u + 0.5, z + 0.5 - 20.5) < 2.6;
    }

    /** The way that has to stay walkable, a Largo's width. */
    private static boolean lane(int u, int z) {
        for (int[] p : StrandGate.SLABS) if (u >= p[0] - 1 && u <= p[1] + 1 && Math.abs(z - (p[2] + p[3]) / 2) <= 2) return true;
        if (u >= 146 && u <= 165 && z >= 62 && z <= 66) return true;                                        // the way back up
        return u >= 12 && u < 146 && Math.abs(z + 0.5 - StrandGate.middle(u)) < 2.6 || Math.abs(u - DOOR_U) <= 6 && Math.abs(z - DOOR_Z) <= 3;
    }

    private boolean solid(int u, int y, int z) {
        String id = at(u, y, z);
        return id.contains("rock") || id.endsWith("_brick") || id.endsWith("_sand") || id.endsWith("_leaves");
    }

    private void set(int u, int y, int z, String id) {
        g.set(x(u), y, z, id);
    }

    private boolean put(int u, int y, int z, String id) {
        if (!free(u, y, z)) return false;
        set(u, y, z, id);
        return true;
    }

    /** The lowest free cell over the ground at (u, z), from {@code y} down; -1 where there is none. */
    private int floor(int u, int z, int y) {
        for (; y > StrandGate.VOID; y--) if (free(u, y, z) && !free(u, y - 1, z)) return solid(u, y - 1, z) ? y : -1;
        return -1;
    }

    /** The highest free cell under the roof at (u, z), from {@code y} up; -1 where there is none. */
    private int roof(int u, int z, int y) {
        for (; y < D - 8; y++) if (free(u, y, z) && solid(u, y + 1, z)) return y;
        return -1;
    }

    private static double hash(int a, int b, int c) {
        return GordoHomes.hash(0x57C1L, a, b, c);
    }

    /** The direction one step along {@code u} or {@code z}. */
    private static String along(int du, int dz) {
        return du > 0 ? "west" : du < 0 ? "east" : dz > 0 ? "south" : "north";
    }

    /** A part's cell after {@code t} quarter turns clockwise, as {u, y, z}. */
    private static int[] turned(int[] c, int t) {
        return switch (t) {
            case 1 -> new int[]{c[2], c[1], c[0]};
            case 2 -> new int[]{c[0], c[1], -c[2]};
            case 3 -> new int[]{-c[2], c[1], -c[0]};
            default -> new int[]{-c[0], c[1], c[2]};
        };
    }

    // ---- masonry

    /** labyBlock_Arch16m's round edge: bars across the stepped stones of its inside, as many slices as the arch is thick. */
    private void greatArch(int[] a) {
        for (int u = a[0]; u <= a[1]; u++) for (int i = 0; i < StrandGatePartsData.ARCH.length; i++) {
            int[] c = StrandGatePartsData.ARCH[i];
            int y = a[2] + c[1], z = 58 + c[0];
            if (free(u, y, z) || solid(u, y, z)) set(u, y, z, "mcslime:strand_arch[part=" + i + ",side=" + (u == a[0] ? "front" : u == a[1] ? "back" : "middle") + "]");
        }
    }

    /** labyBlock_Arch_C across the way: a half circle of stones, 9 clear and 13 over all, 2 deep, on straight legs. */
    private void roundArch(int u) {
        int mid = (int) Math.floor(StrandGate.middle(u)), base = StrandGate.floorAt(u) + 1, spring = base + 4;
        for (int d = 0; d < 2; d++) for (int w = -7; w <= 7; w++) for (int y = base; y <= spring + 7; y++) {
            double r = y < spring ? Math.abs(w) : Math.hypot(w, y + 0.5 - spring);
            if (r <= 6.9 && solid(u + d, y, mid + w)) set(u + d, y, mid + w, CAVE);             // room for it
            if (r > 6.9 && r < 9 && free(u + d, y, mid + w)) set(u + d, y, mid + w, LILAC);
        }
        for (int d = 0; d < 2; d++) for (int s : new int[]{-1, 1}) for (int a = 5; a <= 6; a++) {
            set(u + d, base, mid + s * a, WINE);
            for (int y = base + 1; y <= spring - 2; y++) set(u + d, y, mid + s * a, LILAC);
        }
        // the walls beside and over it, out to the rock, so that it is a gateway and no hoop
        for (int d = 0; d < 2; d++) for (int z = mid - 14; z <= mid + 14; z++) for (int y = base - 1; y <= spring + 14; y++) {
            int w = z - mid;
            double r = y < spring ? Math.abs(w) : Math.hypot(w, y + 0.5 - spring);
            if (r >= 6.5 && free(u + d, y, z)) set(u + d, y, z, y == base ? WINE : LILAC);
        }
        for (int i = 0; i < EmberGatePartsData.ARCH.length; i++) {
            int[] c = EmberGatePartsData.ARCH[i];
            g.set(x(u) - c[2], spring + c[1], mid + c[0], "mcslime:labyrinth_lilac_arch[axis=z,part=" + i + "]");
        }
    }

    /** labyTrim_ring01: the brass ring round the beam door, 12 blocks across, its foot in the floor. */
    private void doorRing(int u, String facing) {
        List<int[]> cells = BrassRingMath.cells(13), round = BrassRingMath.cells(3);
        int right = facing.equals("east") ? -1 : 1;
        for (int i = 0; i < round.size(); i++)    // the door's round crest
            set(u, FLOOR + 7 + round.get(i)[1], DOOR_Z + right * (round.get(i)[0] - 1), "mcslime:labyrinth_brass_ring_d3[cell=" + i + ",facing=" + facing + "]");
        for (int side : new int[]{-4, 4}) set(u, FLOOR + 3, DOOR_Z + side, "mcslime:labyrinth_capsule_lamp[facing=" + facing + "]");
        for (int i = 0; i < cells.size(); i++) if (cells.get(i)[1] > 0)
            set(u, FLOOR + cells.get(i)[1], DOOR_Z + right * (cells.get(i)[0] - 6), "mcslime:labyrinth_brass_ring_d13[cell=" + i + ",facing=" + facing + "]");
    }

    /** labyrinthCoreLamp in the pit: a post with an arm to either side, a lamp under each. */
    private void lampPost(int u, int z) {
        int f = floor(u, z, StrandGate.PIT + 4);
        if (f < 0) return;
        for (int y = f; y <= f + 5; y++) set(u, y, z, y == f || y == f + 5 ? WINE : LILAC);
        for (int s : new int[]{-1, 1}) {
            for (int k = 1; k <= 2; k++) set(u, f + 5, z + s * k, LILAC);
            for (int part = 0; part < 2; part++) set(u, f + 3 + part, z + s * 2, "mcslime:labyrinth_hanging_lamp[part=" + part + ",rotation=4]");
        }
    }

    // ---- what hangs

    /** CaveStal: the rock of the roof drawn down to a point, where the roof is rock. */
    private void stalactites() {
        for (int u = -14; u < 204; u += 4) for (int z = 14; z < 74; z += 4) {
            if (hash(u, 5, z) > 0.42) continue;
            int u0 = u + (int) (3 * hash(u, 6, z)), z0 = z + (int) (3 * hash(u, 7, z)), top = roof(u0, z0, StrandGate.floorAt(Math.max(12, u0)) + 6), r = hash(u, 8, z) < 0.45 ? 2 : 1;
            if (top < 0 || !at(u0, top + 1, z0).endsWith("cave_rock")) continue;
            int low = top - (r == 2 ? 4 : 2);
            for (int y = top + 2; y > low; y--) {
                double wide = r == 2 ? y >= top ? 2.3 : y == top - 1 ? 1.5 : y == top - 2 ? 1.05 : 0.3 : y >= top ? 1.05 : 0.3;
                for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.hypot(a, b) <= wide) put(u0 + a, y, z0 + b, ROCK);
            }
            if (free(u0, low, z0) && free(u0, low - 1, z0)) set(u0, low, z0, "mcslime:ember_stalactite");
        }
    }

    /** Blue leaves in the roof's corner, and ivy down from them in strands of all lengths. */
    private void clump(int u0, int z0, int r, int len) {
        int top = roof(u0, z0, FLOOR + 7);
        if (top < 0) return;
        List<int[]> leaves = new ArrayList<>();
        for (int u = u0 - r; u <= u0 + r; u++) for (int z = z0 - r; z <= z0 + r; z++) for (int y = top + 2; y > top - r - 1; y--) {
            double d = Math.hypot(Math.hypot(u - u0, z - z0), Math.max(0, top - y) * 1.2) + 0.7 * hash(u, y, z);
            if (d < r + 0.55 && (!free(u, y + 1, z) || y < top) && put(u, y, z, "mcslime:starlight_blue_leaves")) leaves.add(new int[]{u, y, z});
        }
        for (int[] c : leaves) for (int[] d : StrandGate.SIX) if (d[1] == 0 && hash(c[0] * 7 + d[0], c[1], c[2] * 5 + d[2]) < 0.55)
            ivy(c[0] + d[0], c[1], c[2] + d[2], -d[0], -d[2], 1 + (int) (len * hash(c[0], d[0] + 9, c[2] + d[2])));
    }

    /** Ivy down from (u, y, z) on what stands beside it, {@code len} long, past its lower edge too; the last one has the tip. */
    private void ivy(int u, int y, int z, int du, int dz, int len) {
        if (!free(u, y, z) || !solid(u + du, y, z + dz)) return;
        int n = 0;
        while (n < len && free(u, y - n, z)) n++;
        if (solid(u, y - n, z) && n > 1) n--;                       // not down onto the floor
        String face = along(du, dz);
        for (int k = 0; k < n; k++) {
            StringBuilder id = new StringBuilder("mcslime:labyrinth_blue_ivy[");
            for (String s : new String[]{"east", "north", "south"}) id.append(s).append('=').append(s.equals(face)).append(',');
            set(u, y - k, z, id + "tip=" + (k == n - 1) + ",up=false,west=" + face.equals("west") + "]");
        }
    }

    /** Ivy over the slabs' broken edges, in runs. */
    private void drapes() {
        for (int[] p : StrandGate.SLABS) for (int u = p[0] - 2; u <= p[1] + 2; u++) for (int z = p[2] - 2; z <= p[3] + 2; z++) for (int y = p[4]; y >= p[4] - 2; y--) {
            if (!free(u, y, z) || GordoHomes.noise(0x57C3L, u / 3.2, y, z / 3.2) < 0.1) continue;
            for (int[] d : StrandGate.SIX) if (d[1] == 0 && at(u + d[0], y, z + d[2]).endsWith("_brick") && free(u, y - 1, z)) {
                ivy(u, y, z, d[0], d[2], 2 + (int) (5 * hash(u, y, z)));
                break;
            }
        }
    }

    private void wisteria(int u, int z, int len) {
        int top = roof(u, z, FLOOR + 6);
        if (top < 0 || top - len < StrandGate.floorAt(Math.max(12, u)) + 5) return;
        for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
            int t = roof(u + a, z + b, FLOOR + 6), n = len - (int) (3 * hash(u + a, 21, z + b));
            for (int k = 0; t > 0 && k < n && free(u + a, t - k, z + b); k++) set(u + a, t - k, z + b, "mcslime:dream_wisteria[top=" + (k == 0) + "]");
        }
    }

    private static String link(int down) {
        return down == 0 ? "cap" : down % 2 == 1 ? "rod" : "joint";
    }

    /** labyHanging: a round cap under what is over it, a chain, a copper plate or ring. */
    private void copper(int[] c) {
        int top = roof(c[0], c[1], c[2]);
        if (top <= c[2] || !free(c[0], c[2], c[1])) return;
        for (int y = top; y > c[2]; y--) if (!free(c[0], y, c[1])) return;
        for (int y = top; y > c[2]; y--) set(c[0], y, c[1], "mcslime:labyrinth_copper_chain[piece=" + link(top - y) + "]");
        set(c[0], c[2], c[1], "mcslime:labyrinth_copper_pendant_" + PENDANT[c[3]] + "[rotation=" + (int) (hash(c[0], 3, c[1]) * 8) + "]");
    }

    private void hangingLamp(int u, int z, int y) {
        int top = roof(u, z, y + 2);
        for (int k = y; k <= Math.max(top, y + 1); k++) if (top < 0 || !free(u, k, z)) return;
        for (int part = 0; part < 2; part++) set(u, y + part, z, "mcslime:labyrinth_hanging_lamp[part=" + part + ",rotation=" + (int) (hash(u, 4, z) * 16) + "]");
        for (int k = top; k > y + 1; k--) set(u, k, z, "mcslime:labyrinth_lamp_chain[piece=" + link(top - k) + "]");
    }

    /** labyLamp03 on the wall to one side of the way. */
    private void wallLamp(int u, int y, int side) {
        int z = (int) Math.floor(StrandGate.middle(u));
        while (free(u, y, z + side)) z += side;
        if (free(u, y, z) && solid(u, y, z + side)) set(u, y, z, "mcslime:labyrinth_capsule_lamp[facing=" + along(0, -side) + "]");
    }

    // ---- what stands and grows

    /** A thing of several cells on the ground at (u, z), whole or not at all, off the way. */
    private boolean whole(String name, int[][] cells, int u0, int y0, int z0, int t) {
        int f = floor(u0, z0, y0 + 3);
        if (f < 0) return false;
        for (int[] c : cells) {
            int[] d = turned(c, t);
            if (!free(u0 + d[0], f + d[1], z0 + d[2]) || lane(u0 + d[0], z0 + d[2])) return false;
        }
        for (int[] c : cells) if (c[1] == 0 && free(u0 + turned(c, t)[0], f - 1, z0 + turned(c, t)[2])) return false;
        for (int i = 0; i < cells.length; i++) {
            int[] d = turned(cells[i], t);
            set(u0 + d[0], f + d[1], z0 + d[2], "mcslime:" + name + "[facing=" + WAY[t] + ",part=" + i + "]");
        }
        return true;
    }

    /** overgrownTree: the trunk on its roots under a wide flat crown of pink leaves. */
    private boolean tree(int u0, int y0, int z0) {
        int f = floor(u0, z0, y0 + 4);
        if (f < 0 || Math.abs(f - y0) > (u0 < 144 ? 4 : 9) || u0 >= 144 && Math.abs(z0 - 58) < 9) return false;   // (its crown keeps off the slabs)
        int t = (u0 * 7 + z0) & 3;
        int room = 0;
        for (int up = 7; up <= 9; up++) for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) if (free(u0 + a, f + up, z0 + b)) room++;
        if (room < 105) return false;                                                           // of 147: the crown may lean on a wall
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (lane(u0 + a, z0 + b)) return false;
        for (int[] c : StrandGatePartsData.TREE) if (c[1] == 0 && free(u0 + turned(c, t)[0], f - 1, z0 + turned(c, t)[2])) return false;
        for (int up = 5; up <= 6; up++) if (!free(u0, f + up, z0)) return false;
        if (!whole("strand_tree", StrandGatePartsData.TREE, u0, f, z0, t)) return false;
        for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) for (int up = 6; up <= 11; up++) {
            double h = up - 7.4, r = Math.hypot(Math.hypot(a, b) / 4.6, h / (h < 0 ? 1.6 : 3.2)) + 0.22 * hash(u0 + a, f + up, z0 + b);
            if (r < 1.06 && (f + up > FLOOR + 8 || !lane(u0 + a, z0 + b))) put(u0 + a, f + up, z0 + b, "mcslime:starlight_pink_leaves");
        }
        return true;
    }

    /** Roots out of the wall nearest to (u, z), turned to hang where there is most room. */
    private void roots(int u0, int y0, int z0) {
        int most = 0, bt = 0;
        int[] best = null;
        for (int[] n : NEAR) for (int y = y0 - 2; y <= y0 + 2; y++) for (int t = 0; t < 4; t++) {
            int u = u0 + n[0], z = z0 + n[1];
            int[] wall = turned(new int[]{0, 0, 1}, t);
            if (!free(u, y, z) || !solid(u + wall[0], y, z + wall[2])) continue;
            int room = 0;
            for (int[] c : StrandGatePartsData.ROOTS) {
                int[] d = turned(c, t);
                if (!free(u + d[0], y + d[1], z + d[2]) || lane(u + d[0], z + d[2]) && y + d[1] < Math.max(StrandGate.floorAt(u + d[0]), FLOOR) + 8) break;
                room++;
            }
            if (room > most) {
                most = room;
                best = new int[]{u, y, z};
                bt = t;
            }
        }
        if (most < 12) return;
        for (int i = 0; i < most; i++) {
            int[] d = turned(StrandGatePartsData.ROOTS[i], bt);
            set(best[0] + d[0], best[1] + d[1], best[2] + d[2], "mcslime:strand_roots[facing=" + WAY[bt] + ",part=" + i + "]");
        }
    }

    /** A boulder of several cells, whole or not at all. */
    private boolean boulder(int u0, int z0, int kind, int t) {
        int f = floor(u0, z0, StrandGate.floorAt(Math.clamp(u0, 0, 143)) + 5);
        if (f < 0) return false;
        int[] size = BOULDER_SIZE[kind];
        List<int[]> cells = new ArrayList<>();
        for (int i = 0; i < size[0] * size[1] * size[2]; i++) {
            int part = i;
            if (java.util.Arrays.stream(BOULDER_EMPTY[kind]).anyMatch(n -> n == part)) continue;
            int[] d = turned(new int[]{i % size[0], i / size[0] / size[2], i / size[0] % size[2]}, t);
            int u = u0 + d[0], z = z0 + d[2];
            if (lane(u, z) || !free(u, f + d[1], z) || d[1] == 0 && free(u, f - 1, z)) return false;
            cells.add(new int[]{u, f + d[1], z, i});
        }
        for (int[] c : cells) set(c[0], c[1], c[2], "mcslime:" + BOULDER[kind] + "[facing=" + WAY[t] + ",part=" + c[3] + "]");
        return true;
    }

    private boolean pot(int u, int z, int kind) {
        int f = floor(u, z, FLOOR + 4);
        if (f < 0 || f < StrandGate.LEDGE || lane(u, z) || !free(u, f + 1, z)) return false;
        set(u, f, z, "mcslime:labyrinth_pot_" + new String[]{"round", "tall", "low"}[kind] + "[plant=" + (hash(u, 1, z) < 0.75 ? "pink" : "none") + "]");
        return true;
    }

    /** A stone afloat, with room all round it. */
    private void afloat(int[] p, int tilt) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) if (!free(p[0] + a, p[1] + b, p[2] + c)) return;
        set(p[0], p[1], p[2], "mcslime:labyrinth_floating_stone[tilt=" + tilt + "]");
    }

    /** Pebbles, tufts in patches on the sand, small mushrooms and glowing blooms by the walls, shelf fungus on them. */
    private void litter() {
        for (int u = -16; u < 206; u++) for (int z = 4; z < 82; z++) {
            if (u >= 144 && Math.abs(z - 58) <= 8 && floor(u, z, FLOOR + 3) > 18 || lane(u, z)) continue;
            int f = floor(u, z, (u < 38 ? StrandGate.floorAt(Math.max(u, 0)) : FLOOR) + 5);
            if (f < 0 || !free(u, f + 1, z)) continue;
            double v = hash(u, 77, z), patch = GordoHomes.noise(0x57C5L, u / 4.5, 0.5, z / 4.5);
            boolean sand = at(u, f - 1, z).endsWith("sand"), edge = false;
            for (int[] d : StrandGate.SIX) edge |= d[1] == 0 && solid(u + d[0], f, z + d[2]);
            if (sand && patch > 0.2 && v < 0.45) set(u, f, z, v < 0.2 ? "mcslime:ss_blue_tuft" : "mcslime:ss_pink_tuft");
            else if (edge && v > 0.93) set(u, f, z, "mcslime:labyrinth_lamp_bloom[open=true]");
            else if (edge && v > 0.85) set(u, f, z, v > 0.89 ? "mcslime:ss_spiral_shroom" : "mcslime:starlight_glow_shroom_blue");
            else if (v < 0.025) set(u, f, z, "mcslime:labyrinth_violet_pebbles");
        }
        for (int[] c : g.cellsOf(ROCK)) {
            int u = StrandGate.UX - c[0];
            if (c[1] >= D - 10 || hash(u, c[1] * 3, c[2]) > 0.018) continue;
            for (int[] d : StrandGate.SIX) if (d[1] == 0 && free(u + d[0], c[1], c[2] + d[2]) && free(u + d[0], c[1] - 1, c[2] + d[2]) && !lane(u + d[0], c[2] + d[2])) {
                set(u + d[0], c[1], c[2] + d[2], "mcslime:labyrinth_shelf_fungus[facing=" + along(d[0], d[2]) + "]");
                break;
            }
        }
    }
}
