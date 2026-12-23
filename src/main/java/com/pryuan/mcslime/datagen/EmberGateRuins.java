package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.EmberGatePartsData;

import java.util.ArrayList;
import java.util.List;

import static com.pryuan.mcslime.datagen.EmberGate.CAVE;
import static com.pryuan.mcslime.datagen.EmberGate.CX;
import static com.pryuan.mcslime.datagen.EmberGate.DOOR_U;
import static com.pryuan.mcslime.datagen.EmberGate.FACE;
import static com.pryuan.mcslime.datagen.EmberGate.FLOOR;
import static com.pryuan.mcslime.datagen.EmberGate.PIT;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_ROCK_VIOLET_DARK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_LEDGE;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_PANEL;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_TRIM;

/**
 * What was built in the Ember gate's cave, and what hangs and grows there, each piece where SR2 has it (zoneGorgeGateTransfer
 * at 70 %; user: 太平淡了 沒有裝飾建築也都太方正). {@code u} blocks past the wall's face, {@code h} over the cave's floor (0 the
 * cell on it), {@code w} to the right as you walk in, as in {@link EmberGate}.
 */
final class EmberGateRuins {
    private static final String STAIRS = "mcslime:labyrinth_lilac_brick_stairs", SLAB = "mcslime:labyrinth_lilac_brick_slab[type=bottom]", BUSH = "mcslime:ember_red_shrub";
    /** SR2's labyrinthPillar {u, w}: the room's two; the hall's, down either side. */
    private static final int[][] PILLARS = {{40, -12}, {40, 10}, {55, -16}, {56, 14}, {72, -17}, {72, 16}, {92, 15}, {93, -17}, {103, 16}, {105, -16}};
    /** Its ruinPillar: the thin ones by the room's lamp. */
    private static final int[][] THIN = {{34, -12}, {34, 11}};
    /** Its magmaTree02 {u, w}: two in the tunnel, one on the landing, one in a bay, one by the portal's stairs. */
    private static final int[][] TREES = {{17, 5}, {20, -5}, {55, 6}, {73, -15}, {96, 13}};
    /** Its CaveStal {u, w, radius}. */
    private static final int[][] STALACTITES = {{9, 2, 1}, {12, -4, 2}, {15, 3, 1}, {18, -2, 2}, {21, 4, 2}, {22, -4, 1}, {26, -3, 2}, {26, 5, 1}, {31, 7, 2}, {31, 3, 1}, {34, 5, 2}, {36, 9, 1}, {44, -7, 1}, {45, 8, 2}};
    /** Its labyBlock_CurvedBlock {u, h, w}: afloat over the pit and beside the platforms. */
    private static final int[][] AFLOAT = {{61, -4, -11}, {63, 11, -2}, {64, -4, 11}, {64, 7, 9}, {64, 11, 4}, {67, 6, -12}, {67, 9, 11}, {76, 2, 6}, {82, 5, -10}, {87, 4, 11}, {97, -3, -11}, {100, 8, 4}, {81, -5, 5}, {83, -6, -9}};
    /** Its vines' stems, from anchor to anchor {u, h, w}. */
    private static final double[][][] ROPES = {
            {{60, 11, -9.1}, {59.5, 5.8, -8}, {60.7, 2.7, -6.8}, {62.2, 1.2, -6.4}, {63.5, -.4, -6.6}, {64.5, -2.6, -7.6}, {65, -7, -8.4}},
            {{74.5, 11, 5.6}, {72.8, 5.4, 7.3}, {71.9, 2.7, 8}, {69, 1, 7}, {66, .1, 6.6}, {63, -1.3, 6.4}, {61.5, -4, 7}},
            {{74.5, 11, -4.6}, {76, 5.6, -5.4}, {76.5, 2.2, -7.2}, {77, -.6, -9.2}, {75.5, -3.7, -10.4}, {74.5, -8, -11}},
            {{90.5, 14, 6}, {90.4, 8.8, 6.6}, {92.8, 6, 6.6}, {94.3, 2.8, 6.4}, {95.1, .8, 6.6}, {97.5, -1.8, 9}},
            {{105.6, 13, -10}, {105.9, 7, -9.6}, {104.8, 3, -9.4}, {103.6, .6, -8.8}, {101.5, -1.6, -9.6}}};
    /** Red leaves massed under the roof with ivy hanging from them {u, w, radius, the ivy's length}. */
    private static final int[][] CLUMPS = {{58, -10, 2, 6}, {60, 10, 1, 9}, {72, 9, 2, 5}, {73, -10, 1, 9}, {78, -11, 2, 6}, {79, 1, 1, 3}, {85, -11, 2, 5}, {88, -4, 1, 3}, {87, 8, 2, 7}, {91, 10, 1, 9}, {106, -10, 1, 6}, {106, 9, 1, 5}};
    /** The room's copper {u, w, h it hangs down to, which}. */
    private static final int[][] COPPER = {{48, 4, 6, 0}, {49, 5, 5, 1}, {48, 6, 6, 3}, {50, 7, 5, 0}, {50, -4, 6, 2}, {49, -5, 5, 0}, {48, -6, 6, 1}, {50, -6, 5, 3},
            {104, -7, 6, 0}, {105, -8, 5, 1}, {104, 7, 5, 2}, {105, 8, 6, 0}};
    private static final String[] PENDANT = {"plate", "keyhole", "ring", "loop"};
    /** Its mesh_labyPottery {u, w}, then the shape and the plant. */
    private static final int[][] POTS = {{26, 4, 0}, {33, -10, 0}, {36, 6, 2}, {53, -4, 1}, {53, 4, 2}, {66, -4, 0}, {70, 4, 1}, {91, -3, 0}, {98, 6, 1}, {99, -6, 0}};
    /** Its ruinRockRubble {u, w, which, how it is turned}. */
    private static final int[][] RUBBLE = {{24, -7, 0, 0}, {28, -7, 2, 1}, {28, 7, 0, 2}, {31, 11, 3, 1}, {31, -10, 1, 0}, {36, -11, 2, 0}, {37, 11, 1, 3}, {38, -10, 3, 2}, {44, 11, 2, 1}, {45, -11, 0, 3}, {48, -11, 1, 1},
            {57, -14, 0, 1}, {58, 16, 3, 2}, {74, 18, 0, 0}, {71, -14, 3, 1}, {86, -14, 2, 2}, {88, 14, 0, 3}, {95, 16, 3, 0}, {98, -11, 1, 2}, {60, -12, 2, 3}, {80, 6, 0, 1}, {83, -13, 2, 0}, {92, 12, 0, 2}, {66, 12, 3, 3}};
    private static final String[] BOULDER = {"labyrinth_violet_boulder", "labyrinth_violet_boulder_tall", "labyrinth_violet_boulder_wide", "labyrinth_violet_boulder_group"};
    /** Their cells along the width, the height, the depth, and those that no stone reaches (LabyrinthBoulderData). */
    private static final int[][] BOULDER_SIZE = {{2, 2, 2}, {2, 3, 2}, {3, 2, 2}, {2, 1, 2}};
    private static final int[][] BOULDER_EMPTY = {{}, {}, {6, 9}, {}};

    /** Where a thing goes that has no room in its own place. */
    private static final int[][] NEAR = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {1, 2}, {-1, -2}, {3, 0}, {-3, 0}};

    private final EmberGate e;
    private final StoryStructureBuilder.TemplateGrid g;

    EmberGateRuins(EmberGate e) {
        this.e = e;
        this.g = e.g;
    }

    /** The masonry, after the platforms and before the puzzle's own pieces. */
    void build() {
        treads();
        for (int u : new int[]{11, 17, 24}) roundArch(u);
        // the way into the room, and the beam door on both its sides: SR2's openings with stepped corners
        gate(true, 29, 5, 9, 0, 30, false);
        gate(true, DOOR_U - 1, 4, 8, 0, 14, false);
        gate(true, DOOR_U + 1, 4, 8, 0, 14, false);
        // the bays' mouths: the third on the left and the second on the right have lost their lintels
        for (int i = 0; i < EmberGate.BAYS.length; i++) bay(EmberGate.BAYS[i], i == 2 || i == 4);
        for (int[] p : PILLARS) pillar(p[0], p[1], true);
        for (int[] p : THIN) pillar(p[0], p[1], false);
        // what is left of two more: stumps on the floor and their heads still under the roof
        broken(38, -5);
        broken(38, 3);
    }

    /** What hangs, lies and grows, after everything else is in its place. */
    void hang() {
        for (int[] s : STALACTITES) stalactite(s[0], s[1], s[2]);
        for (double[][] r : ROPES) rope(r);
        for (int[] c : CLUMPS) clump(c[0], c[1], c[2], c[3]);
        for (int[] p : EmberGate.PLATFORMS) drape(p);
        for (int[] c : COPPER) copper(c);
        for (int[] t : TREES) for (int[] d : NEAR) if (tree(t[0] + d[0], t[1] + d[1])) break;
        for (int[] r : RUBBLE) for (int[] d : NEAR) if (boulder(r[0] + d[0], r[1] + d[1], r[2], r[3])) break;
        for (int[] p : POTS) pot(p);
        for (int i = 0; i < AFLOAT.length; i++) afloat(AFLOAT[i], i % 4);
        seams();
        litter();
        lamps();
    }

    // ---- cells

    private static int x(int w) {
        return CX - w;
    }

    private static int z(int u) {
        return FACE + u;
    }

    private String at(int u, int h, int w) {
        return String.valueOf(g.idAt(x(w), FLOOR + 1 + h, z(u)));
    }

    private boolean free(int u, int h, int w) {
        return CAVE.equals(at(u, h, w)) && !beam(u, h, w);
    }

    /** The puzzle's beams: from the lamp across the room, then along it to the receiver. Nothing stands in them. */
    private static boolean beam(int u, int h, int w) {
        return h >= 0 && h <= 2 && (u == 30 && w >= -7 && w <= 9 || w == -7 && u >= 30 && u <= 48);
    }

    private boolean solid(int u, int h, int w) {
        String id = at(u, h, w);
        return id.contains("rock") || id.endsWith("_brick") || id.equals(BUSH) || id.equals("mcslime:ev_magma_crack");
    }

    private void set(int u, int h, int w, String id) {
        g.set(x(w), FLOOR + 1 + h, z(u), id);
    }

    private boolean put(int u, int h, int w, String id) {
        if (!free(u, h, w)) return false;
        set(u, h, w, id);
        return true;
    }

    /** The lowest free cell over the floor at (u, w), from {@code h} down; 99 where there is none. */
    private int floor(int u, int w, int h) {
        for (; h >= PIT - FLOOR; h--) if (free(u, h, w) && !free(u, h - 1, w)) return solid(u, h - 1, w) || at(u, h - 1, w).contains("stairs") ? h : 99;
        return 99;
    }

    /** The highest free cell under the roof at (u, w), from {@code h} up; 99 where there is none. */
    private int roof(int u, int w, int h) {
        while (h < 14 && !free(u, h, w)) h++;
        for (; h < 24 && free(u, h, w); h++) if (solid(u, h + 1, w)) return h;
        return 99;
    }

    private static double hash(int a, int b, int c) {
        return GordoHomes.hash(0xE9C1L, a, b, c);
    }

    /** Which way a stair's high side looks: +1 or -1 along {@code w} or {@code u}. */
    private static String along(int du, int dw) {
        return du > 0 ? "south" : du < 0 ? "north" : dw > 0 ? "west" : "east";
    }

    private static String stairs(int du, int dw, boolean top) {
        // a corner is an outer one, its high quarter towards both
        String shape = "straight", facing = along(du, dw);
        if (du != 0 && dw != 0) {
            facing = along(0, dw);
            shape = facing.equals("east") == du > 0 ? "outer_right" : "outer_left";
        }
        return STAIRS + "[facing=" + facing + ",half=" + (top ? "top" : "bottom") + ",shape=" + shape + "]";
    }

    // ---- masonry

    /** The long stairs by the right wall get real treads. */
    private void treads() {
        for (int k = 0; k < FLOOR - PIT - 1; k++) for (int w = 9; w <= 10; w++) {
            if (EV_WALL_PANEL.equals(at(62 + k, -2 - k, w))) set(62 + k, -2 - k, w, stairs(-1, 0, false));
            if (EV_WALL_PANEL.equals(at(95 - k, -2 - k, w))) set(95 - k, -2 - k, w, stairs(1, 0, false));
        }
    }

    /** labyBlock_Arch_C: a half circle of stones, 9 clear and 13 over all, 2 deep, on straight legs. */
    private void roundArch(int u) {
        int base = EmberGate.floorAt(u) - FLOOR, spring = base + 4;
        for (int d = 0; d < 2; d++) for (int w = -7; w <= 7; w++) for (int h = base; h <= spring + 6; h++) {
            double r = h < spring ? Math.abs(w) : Math.hypot(w, h + 0.5 - spring);
            if (r > 3.9 && r < 6.9 && solid(u + d, h, w)) set(u + d, h, w, CAVE);     // room for it in the rock
        }
        for (int d = 0; d < 2; d++) for (int s : new int[]{-1, 1}) for (int a = 5; a <= 6; a++) {
            set(u + d, base, s * a, EV_WALL_TRIM);
            for (int h = base + 1; h <= spring - 2; h++) set(u + d, h, s * a, EV_WALL_PANEL);
        }
        for (int i = 0; i < EmberGatePartsData.ARCH.length; i++) {
            int[] c = EmberGatePartsData.ARCH[i];
            g.set(CX + c[0], FLOOR + 1 + spring + c[1], z(u) + c[2], "mcslime:labyrinth_lilac_arch[axis=x,part=" + i + "]");
        }
    }

    /**
     * WallAngle_ArchSquare: an opening with stepped corners in a frame two thick, across the way ({@code across}) at u = {@code plane}
     * and w = 0, or beside it at w = {@code plane} and u = {@code mid}. It goes down to the ground and up {@code over} at most to the roof.
     */
    private void gate(boolean across, int plane, int half, int high, int mid, int over, boolean fallen) {
        for (int a = -half - 2; a <= half + 2; a++) {
            int b = Math.abs(a), u = across ? plane : mid + a, w = across ? a : plane;
            int notch = b == half ? 2 : b == half - 1 ? 1 : 0;
            boolean post = b > half;
            if (fallen && !post && a > -half + 1 && a < half) continue;
            int from = post ? 0 : high - notch, to = fallen && a > 0 ? high - 3 + (int) (hash(plane, a, mid) * 2) : high + 1;
            for (int h = from; h <= to; h++) if (free(u, h, w) || solid(u, h, w)) set(u, h, w, h == high + 1 && !fallen || post && h == 0 ? EV_WALL_TRIM : EV_WALL_PANEL);
            if (post) for (int h = -1; h > -10 && free(u, h, w); h--) set(u, h, w, EV_WALL_PANEL);
            if (!post && notch > 0) {
                int s = a > 0 ? 1 : -1;
                put(u, high - notch - 1, w, across ? stairs(0, s, true) : stairs(s, 0, true));
            }
            if (!fallen) for (int h = high + 2; h <= over && free(u, h, w); h++) set(u, h, w, EV_WALL_PANEL);
        }
    }

    private void bay(int[] b, boolean fallen) {
        int plane = b[2] < 0 ? -12 : 12, half = (b[1] - b[0]) / 2;
        // the frame stands on the bay's floor, which may lie over or under the hall's
        int mid = (b[0] + b[1]) / 2;
        gateAt(plane, half, b[5] - 1 + b[4], mid, b[4], fallen);
    }

    /** {@link #gate} beside the hall, its foot {@code low} over the floor. */
    private void gateAt(int plane, int half, int high, int mid, int low, boolean fallen) {
        for (int h = low; h < high - 1; h++) for (int a = -half + 1; a < half; a++) if (solid(mid + a, h, plane)) set(mid + a, h, plane, CAVE);   // the way in
        gate(false, plane, half, high, mid, 11, fallen);
    }

    /** labyrinthPillar on its stepped base, the same upside down under the roof. */
    private void pillar(int u0, int w0, boolean wide) {
        int out = wide ? 1 : 0, low = 99, high = -99;
        for (int u = u0 - out; u <= u0 + 1 + out; u++) for (int w = w0 - out; w <= w0 + 1 + out; w++) {
            int f = floor(u, w, 4), r = roof(u, w, 5);
            if (f == 99 || r == 99) continue;
            low = low == 99 ? f : Math.max(low, f);
            high = high == -99 ? r : Math.min(high, r);
        }
        if (low == 99 || high - low < 5) return;
        for (int u = u0 - out; u <= u0 + 1 + out; u++) for (int w = w0 - out; w <= w0 + 1 + out; w++) {
            boolean shaft = u >= u0 && u <= u0 + 1 && w >= w0 && w <= w0 + 1;
            int du = u < u0 ? 1 : u > u0 + 1 ? -1 : 0, dw = w < w0 ? 1 : w > w0 + 1 ? -1 : 0;
            for (int h = low; h > low - 14 && free(u, h, w); h--) set(u, h, w, EV_WALL_TRIM);
            for (int h = high; h < 24 && free(u, h, w); h++) set(u, h, w, EV_WALL_TRIM);
            for (int h = low + 1; h < high; h++) {
                if (shaft) put(u, h, w, EV_WALL_PANEL);
                else if (h == low + 1 || h == high - 1) put(u, h, w, stairs(du, dw, h == high - 1));
            }
        }
    }

    /** ruinPillar: broken through, its foot standing and its head hanging. */
    private void broken(int u0, int w0) {
        int f = floor(u0, w0, 4), r = roof(u0, w0, 5);
        if (f == 99 || r == 99) return;
        for (int u = u0; u <= u0 + 1; u++) for (int w = w0; w <= w0 + 1; w++) {
            int up = 2 + (int) (3 * hash(u, w0, w)), down = 2 + (int) (2.5 * hash(u, w0 + 50, w));
            for (int h = f - 3; h < f + up; h++) put(u, h, w, h <= f ? EV_WALL_TRIM : EV_WALL_PANEL);
            for (int h = r + 4; h > r - down; h--) put(u, h, w, h >= r ? EV_WALL_TRIM : EV_WALL_PANEL);
        }
        for (int[] d : new int[][]{{-1, 0}, {-1, 1}, {2, 0}, {0, -1}, {1, -1}, {1, 2}}) {
            int u = u0 + d[0], w = w0 + d[1], y = floor(u, w, f + 1);
            if (y != 99 && y >= f - 1) set(u, y, w, SLAB);
        }
    }

    // ---- what hangs

    /** CaveStal: the dark rock of the roof drawn down to a point. */
    private void stalactite(int u, int w, int r) {
        int top = roof(u, w, 5);
        if (top == 99) return;
        int len = r == 2 ? 4 : 2, low = top - len;
        for (int h = top + 3; h > low; h--) {
            double wide = r == 2 ? h >= top ? 2.3 : h == top - 1 ? 1.5 : h == top - 2 ? 1.05 : 0.3 : h >= top ? 1.05 : 0.3;
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.hypot(a, b) <= wide) put(u + a, h, w + b, EV_ROCK_VIOLET_DARK);
        }
        if (free(u, low, w) && free(u, low - 1, w)) set(u, low, w, "mcslime:ember_stalactite");
    }

    /** A thick red vine along its line, a length of it to a block, each turned the way the line goes there. */
    private void rope(double[][] line) {
        String[] way = {"south", "west", "north", "east"};
        int[] last = null;
        int n = 0;
        for (int i = 1; i < line.length; i++) {
            double du = line[i][0] - line[i - 1][0], dh = line[i][1] - line[i - 1][1], dw = line[i][2] - line[i - 1][2], len = Math.hypot(Math.hypot(du, dw), dh);
            int down = dh > 0 ? -1 : 1;                             // a length is named by the way that it goes down
            int yaw = Math.floorMod(Math.round((float) (Math.atan2(down * dw, down * du) / (Math.PI / 4))), 8);
            int slope = Math.clamp(Math.round((float) (Math.atan2(Math.abs(dh), Math.hypot(du, dw)) / (Math.PI / 8))), 0, 4);
            for (double t = 0; t < len; t += 0.45) {
                int[] c = {(int) Math.floor(line[i - 1][0] + du * t / len), (int) Math.floor(line[i - 1][1] + dh * t / len), (int) Math.round(line[i - 1][2] + dw * t / len)};
                if (last != null && Math.abs(c[0] - last[0]) + Math.abs(c[1] - last[1]) + Math.abs(c[2] - last[2]) < 1) continue;
                last = c;
                if (put(c[0], c[1], c[2], "mcslime:ember_red_vine[diagonal=" + (yaw % 2 == 1) + ",facing=" + way[yaw / 2] + ",roll=" + n % 3 + ",slope=" + slope + "]")) n++;
            }
        }
    }

    /** Red leaves in the roof's corner, and ivy down from them in strands of all lengths. */
    private void clump(int u0, int w0, int r, int len) {
        int top = roof(u0, w0, 5);
        if (top == 99) return;
        List<int[]> leaves = new ArrayList<>();
        for (int u = u0 - r; u <= u0 + r; u++) for (int w = w0 - r; w <= w0 + r; w++) for (int h = top + 2; h > top - r - 1; h--) {
            double d = Math.hypot(Math.hypot(u - u0, w - w0), Math.max(0, top - h) * 1.2) + 0.7 * hash(u, h, w);
            if (d < r + 0.55 && (!free(u, h + 1, w) || h < top) && put(u, h, w, BUSH)) leaves.add(new int[]{u, h, w});
        }
        for (int[] c : leaves) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            if (hash(c[0] * 7 + d[0], c[1], c[2] * 5 + d[1]) < 0.55) ivy(c[0] + d[0], c[1], c[2] + d[1], -d[0], -d[1], 1 + (int) (len * hash(c[0], d[0] + 9, c[2] + d[1])));
    }

    /** Ivy down from (u, h, w) on what stands beside it, {@code len} long, past its lower edge too; the last one has the tip. */
    private void ivy(int u, int h, int w, int du, int dw, int len) {
        if (!free(u, h, w) || !solid(u + du, h, w + dw)) return;
        int n = 0;
        while (n < len && free(u, h - n, w)) n++;
        if (solid(u, h - n, w) && n > 1) n--;                       // not down onto the floor
        String face = along(du, dw);
        for (int k = 0; k < n; k++) {
            StringBuilder id = new StringBuilder("mcslime:labyrinth_crimson_ivy[");
            for (String s : new String[]{"east", "north", "south"}) id.append(s).append('=').append(s.equals(face)).append(',');
            set(u, h - k, w, id + "tip=" + (k == n - 1) + ",up=false,west=" + face.equals("west") + "]");
        }
    }

    /** Ivy over the platforms' broken edges, in runs. */
    private void drape(int[] p) {
        for (int u = p[0] - 3; u <= p[1] + 3; u++) for (int w = p[2] - 3; w <= p[3] + 3; w++) for (int h = p[4] - 1; h >= p[4] - 2; h--) {
            if (!free(u, h, w) || GordoHomes.noise(0xE9C3L, u / 3.2, h, w / 3.2) < 0.12) continue;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (at(u + d[0], h, w + d[1]).endsWith("_brick") && free(u, h - 1, w)) {
                ivy(u, h, w, d[0], d[1], 2 + (int) (5 * hash(u, h, w)));
                break;
            }
        }
    }

    /** labyHanging: a round cap under the roof, a chain, a copper plate or ring. */
    private void copper(int[] c) {
        int top = roof(c[0], c[1], 5);
        if (top == 99 || top <= c[2]) return;
        for (int h = top; h > c[2]; h--) set(c[0], h, c[1], "mcslime:labyrinth_copper_chain[piece=" + (h == top ? "cap" : (top - h) % 2 == 1 ? "rod" : "joint") + "]");
        set(c[0], c[2], c[1], "mcslime:labyrinth_copper_pendant_" + PENDANT[c[3]] + "[rotation=" + (int) (hash(c[0], 3, c[1]) * 8) + "]");
    }

    // ---- what stands and lies

    /** The dead tree, turned the way it has most room; a branch in the rock is left out. */
    private boolean tree(int u0, int w0) {
        int f = floor(u0, w0, 4);
        if (f == 99 || Math.abs(w0) < 4) return false;
        String[] way = {"north", "east", "south", "west"};
        int best = -1, most = 0;
        for (int t = 0; t < 4; t++) {
            int n = 0;
            for (int[] c : EmberGatePartsData.TREE) if (free(u0 + turned(c, t)[1], f + c[1], w0 - turned(c, t)[0])) n++;
            if (n > most) {
                most = n;
                best = t;
            }
        }
        if (most < 15) return false;
        for (int i = 0; i < EmberGatePartsData.TREE.length; i++) {
            int[] c = EmberGatePartsData.TREE[i], d = turned(c, best);
            put(u0 + d[1], f + c[1], w0 - d[0], "mcslime:ember_dead_tree[facing=" + way[best] + ",part=" + i + "]");
        }
        return true;
    }

    /** A cell's x and z after {@code t} quarter turns clockwise. */
    private static int[] turned(int[] c, int t) {
        return switch (t) {
            case 1 -> new int[]{-c[2], c[0]};
            case 2 -> new int[]{-c[0], -c[2]};
            case 3 -> new int[]{c[2], -c[0]};
            default -> new int[]{c[0], c[2]};
        };
    }

    /** A boulder of several cells, whole or not at all. */
    private boolean boulder(int u0, int w0, int kind, int t) {
        int f = floor(u0, w0, 4);
        if (f == 99) return false;
        int[] size = BOULDER_SIZE[kind];
        List<int[]> cells = new ArrayList<>();
        for (int i = 0; i < size[0] * size[1] * size[2]; i++) {
            int part = i;
            if (java.util.Arrays.stream(BOULDER_EMPTY[kind]).anyMatch(n -> n == part)) continue;
            int[] d = turned(new int[]{i % size[0], 0, i / size[0] % size[2]}, t);
            int up = i / size[0] / size[2], u = u0 + d[1], w = w0 - d[0];
            if (Math.abs(w) <= 2 || !free(u, f + up, w) || up == 0 && free(u, f - 1, w)) return false;
            cells.add(new int[]{u, f + up, w, i});
        }
        for (int[] c : cells) set(c[0], c[1], c[2], "mcslime:" + BOULDER[kind] + "[facing=" + new String[]{"north", "east", "south", "west"}[t] + ",part=" + c[3] + "]");
        return true;
    }

    private void pot(int[] p) {
        int f = floor(p[0], p[1], 4);
        if (f != 99) set(p[0], f, p[1], "mcslime:labyrinth_pot_" + new String[]{"round", "tall", "low"}[p[2]] + "[plant=" + (hash(p[0], 1, p[1]) < 0.75 ? "pink" : "none") + "]");
    }

    /** A stone afloat, with room all round it. */
    private void afloat(int[] s, int tilt) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) if (!free(s[0] + a, s[1] + b, s[2] + c)) return;
        set(s[0], s[1], s[2], "mcslime:labyrinth_floating_stone[tilt=" + tilt + "]");
    }

    /** magmaSpill: lava seeping down the tunnel's walls out of the roof, a crack at its foot. */
    private void seams() {
        for (int[] s : new int[][]{{9, -1}, {13, 1}, {14, 1}, {15, -1}, {20, 1}, {21, -1}, {22, -1}}) {
            int foot = 99;
            for (int h = 9; h >= EmberGate.floorAt(s[0]) - FLOOR; h--) for (int out = 3; out < 12; out++) {
                if (free(s[0], h, s[1] * out)) continue;
                if (at(s[0], h, s[1] * out).contains("rock")) {
                    set(s[0], h, s[1] * out, "mcslime:ev_cave_lava_seam_vertical");
                    foot = out;
                }
                break;
            }
            int f = EmberGate.floorAt(s[0]) - FLOOR - 1;
            for (int k = 1; foot != 99 && k <= 3; k++) if (free(s[0], f + 1, s[1] * (foot - k)) && at(s[0], f, s[1] * (foot - k)).contains("rock") && foot - k > 2) set(s[0], f, s[1] * (foot - k), "mcslime:ev_magma_crack");
        }
    }

    /** decoFieldsRock: pebbles, and broken slabs of the old floor by the walls. */
    private void litter() {
        for (int u = 8; u < 110; u++) for (int w = -20; w <= 20; w++) {
            if (Math.abs(w) <= 2 || u >= 28 && u <= 50 && Math.abs(w) <= 9 && Math.abs(w) >= 6) continue;      // the way, the beams
            int f = floor(u, w, 4);
            if (f == 99 || f < -3 || !solid(u, f - 1, w) || !free(u, f + 1, w)) continue;
            double v = hash(u, 77, w);
            if (v < 0.025) set(u, f, w, "mcslime:labyrinth_violet_pebbles");
            else if (GordoHomes.noise(0xE9C5L, u / 2.4, 0.5, w / 2.4) > 0.72 && Math.abs(w) > 9) set(u, f, w, SLAB);
        }
    }

    /** labyLamp01b on the pillars, and a pair on the portal's side walls. */
    private void lamps() {
        for (int[] p : new int[][]{{40, -12}, {40, 10}, {34, -12}, {34, 11}, {72, -17}, {92, 15}, {56, 14}, {105, -16}}) {
            int s = p[1] < 0 ? 1 : -1, w = p[1] < 0 ? p[1] + 2 : p[1] - 1;
            int f = floor(p[0], w, 4);
            for (int h = f == 99 ? 4 : f + 4; h >= (f == 99 ? 3 : f + 3); h--) if (free(p[0], h, w) && solid(p[0], h, w - s)) {
                set(p[0], h, w, "mcslime:labyrinth_capsule_lamp[facing=" + along(0, s) + "]");
                break;
            }
        }
    }
}
