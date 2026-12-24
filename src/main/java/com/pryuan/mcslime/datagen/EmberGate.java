package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.EmberGatePartsData;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import com.pryuan.mcslime.world.gateway.RainbowArch;
import net.minecraft.nbt.CompoundTag;

import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_CLIFF;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_CLIFF_DARK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_ROCK_VIOLET;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_ROCK_VIOLET_DARK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_ROCK_VIOLET_LIGHT;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_LEDGE;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_PANEL;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.EV_WALL_TRIM;

/**
 * ev_labyrinth_gate: SR2's way from Ember Valley into the Grey Labyrinth at 70 % (1 m = 0.7 block), measured from SR2's
 * own scene (zoneGorgeGateTransfer): the arched wall with the Boom Gordo in its doorway, a rock tunnel under round stone
 * arches with two dead trees, the beam puzzle's room, the beam door, and a great hall of broken platforms over a pit with
 * the portal at its far end. 52 blocks from the wall to the door, 54 from the door to the portal. Its walls and roof are
 * SR2's own great stones, each where it lies there and as askew ({@link EmberGateStones}); what was built in it, and what
 * hangs and grows there, is {@link EmberGateRuins}'s (user: 太平淡了 沒有裝飾建築也都太方正).
 * <p>
 * Everything is laid out along {@code u} (blocks past the wall's face, template z = {@link #FACE} + u, world south) and
 * {@code w} (to the right as you walk in, template x = {@link #CX} - w, world west). The structure is never turned
 * (mcslime:fixed_template) and lies under the topology's own hill, the same in every world
 * (ArchipelagoTerrain.EMBER_GATE_X).
 */
final class EmberGate {
    static final int SX = 77, SY = 38, SZ = 142;
    /** Template x of the middle line, template z of the wall's face. */
    static final int CX = 38, FACE = 18;
    /** Floor blocks: outside and at the doorway, past the tunnel's three steps, and at the bottom of the hall's pit. */
    static final int BASE = 10, FLOOR = 13, PIT = 4;
    /** The beam door's plane and the portal's, and the door's slab (SR2 with its frame: 9 wide, 8 high at 70 %). */
    static final int DOOR_U = 52, PORTAL_U = 106, DOOR = 5;
    static final int BACK_U = 112;
    /** The niche's arch rings' outer radii (SR2's niche is 22 wide and 11 high at 70 %), innermost first. */
    static final double[] RINGS = {5.5, 8.25, 11.0};
    private static final double BAND = 1.35;
    static final String AIR = "minecraft:air", CAVE = "minecraft:cave_air", ASH = "mcslime:ember_ash_rock";
    /** What the great stones are of: the labyrinth's violet masonry; the ruined walls in the lilac one. */
    static final String BLOCKS = "mcslime:labyrinth_indigo_brick";

    /** The hall's side bays {u0, u1, w0, w1, floor over FLOOR, height}. */
    static final int[][] BAYS = {{54, 61, -23, -12, 0, 8}, {70, 78, -22, -12, -1, 8}, {84, 92, -23, -12, 0, 8},
            {54, 61, 12, 22, 2, 7}, {71, 79, 12, 23, 2, 7}, {86, 96, 12, 22, 1, 7}};
    /** The platforms over the pit {u0, u1, w0, w1, top over FLOOR}: the landing, the second, the sunk one, the third, the portal's. */
    static final int[][] PLATFORMS = {{53, 61, -6, 8, 0}, {64, 73, -7, 5, 0}, {74, 80, -10, 2, -3}, {85, 94, -6, 8, 0}, {96, 112, -8, 8, 0}};
    /** Fallen slabs between them: the steps down onto the sunk platform and up off it, and the two stairs' heads. */
    private static final int[][] SLABS = {{74, 74, -7, -5, -1}, {75, 75, -7, -5, -2}, {81, 81, -5, -2, -2}, {82, 83, -5, -2, -1}, {58, 61, 9, 10, 0}, {96, 99, 9, 10, 0}};

    final StoryStructureBuilder.TemplateGrid g = new StoryStructureBuilder.TemplateGrid(SX, SY, SZ);
    private final boolean[][][] air = new boolean[SX][SY][SZ];
    /** SR2's great stones: 1 a stone, 2 a ruined wall. */
    private final byte[][][] stone = new byte[SX][SY][SZ];

    private EmberGate() {}

    static CompoundTag build() {
        EmberGate e = new EmberGate();
        e.carve();
        e.skin();
        e.knoll();
        e.forecourt();
        e.wall();
        EmberGateRuins ruins = new EmberGateRuins(e);
        e.platforms();
        ruins.build();
        e.pieces();
        ruins.hang();
        e.dress();
        return e.g.toNbt();
    }

    // ---- the cave's shape

    private static double lerp(double[][] pts, double u) {
        if (u <= pts[0][0]) return pts[0][1];
        for (int i = 1; i < pts.length; i++) if (u <= pts[i][0]) {
            double t = (u - pts[i - 1][0]) / (pts[i][0] - pts[i - 1][0]);
            return pts[i - 1][1] + t * (pts[i][1] - pts[i - 1][1]);
        }
        return pts[pts.length - 1][1];
    }

    /** The tunnel's floor at {@code u}: three steps up, one at a time. */
    static int floorAt(int u) {
        return u < 10 ? BASE : u < 18 ? BASE + 1 : u < 25 ? BASE + 2 : FLOOR;
    }

    private static final double[][] TUNNEL_HALF = {{3, 2.6}, {7, 4.2}, {13, 6.8}, {18, 6.2}, {27, 6.0}},
            TUNNEL_HIGH = {{3, 6.2}, {7, 7.5}, {15, 10}, {21, 8.5}, {28, 9}};

    /** A cell's middle in the table's axes: u, w, h over the floor. */
    private void layStones() {
        for (int[] r : EmberGateStones.ALL) {
            double[] c = {r[1] / 10.0, r[2] / 10.0, r[3] / 10.0}, reach = new double[3];
            double[][] h = new double[3][3];
            double[] len = new double[3];
            for (int a = 0; a < 3; a++) for (int k = 0; k < 3; k++) {
                h[a][k] = r[4 + 3 * a + k] / 10.0;
                reach[k] += Math.abs(h[a][k]);
                len[a] += h[a][k] * h[a][k];
            }
            // a wall is at least a block thick, or it would come out full of holes
            for (int a = 0; a < 3; a++) if (len[a] < 0.36) {
                double by = 0.6 / Math.sqrt(Math.max(len[a], 1e-4));
                for (int k = 0; k < 3; k++) h[a][k] *= by;
                len[a] = 0.36;
            }
            for (int u = (int) Math.floor(c[0] - reach[0] - 1); u <= c[0] + reach[0] + 1; u++) for (int w = (int) Math.floor(c[1] - reach[1] - 1); w <= c[1] + reach[1] + 1; w++)
                for (int y = (int) Math.floor(c[2] - reach[2]) + FLOOR; y <= c[2] + reach[2] + FLOOR + 1; y++) {
                    int x = CX - w, z = FACE + u;
                    if (x < 0 || y < 0 || z < 0 || x >= SX || y >= SY || z >= SZ) continue;
                    double[] d = {u + 0.5 - c[0], w - c[1], y - FLOOR - 0.5 - c[2]};
                    boolean in = true;
                    for (int a = 0; a < 3 && in; a++) in = Math.abs(d[0] * h[a][0] + d[1] * h[a][1] + d[2] * h[a][2]) <= len[a];
                    if (in && stone[x][y][z] == 0) stone[x][y][z] = (byte) r[0];
                }
        }
    }

    /** The hall's roof over the floor at {@code u}: highest over the portal, and falling to both sides. */
    private static final double[][] HALL_HIGH = {{53, 11}, {60, 13.5}, {74, 13}, {82, 11.5}, {92, 14}, {97, 16}, {111, 15.5}},
            HALL_LEFT = {{53, 12}, {62, 14.5}, {69, 12.5}, {80, 15}, {90, 13}, {100, 14}, {111, 11}},
            HALL_RIGHT = {{53, 13}, {60, 12}, {68, 14}, {78, 12.5}, {88, 14.5}, {101, 13.5}, {111, 11}};

    /** The ways that nothing may stand in: {u0, u1, w0, w1, from over FLOOR, to}: the tunnel, the room's beams, the jumps and the stairs. */
    private static final int[][] CLEAR = {{3, 27, -2, 2, 1, 5}, {27, 51, -9, 9, 1, 7}, {53, 111, -5, 5, 1, 6}, {58, 99, 8, 11, 1, 5}, {99, 111, -9, 9, 1, 13}};

    private void carve() {
        layStones();
        for (int x = 2; x < SX - 2; x++) for (int z = 0; z < SZ - 2; z++) for (int y = PIT + 1; y < SY - 2; y++) {
            int u = z - FACE, wi = CX - x;
            if (u < 3) continue;
            double rough = GordoHomes.rough(0xE9A1L, x, y, z, 5.0), slow = GordoHomes.rough(0xE9A2L, x, y * 0.6, z, 9.0);
            boolean open = false;
            if (u <= 28) {   // the tunnel: an oval, its floor flat
                double dw = Math.abs(wi) / (lerp(TUNNEL_HALF, u) + 0.4 + (u > 11 ? 1.6 : 0)), dy = (y - floorAt(u) - 0.5) / (lerp(TUNNEL_HIGH, u) + (u > 11 ? 1.5 : 0));
                open = y > floorAt(u) && Math.pow(dw, 2.4) + Math.pow(Math.max(0, dy), 2.4) < 1 - (u > 6 ? 0.2 * rough : 0);
            }
            if (!open && y > FLOOR) {   // the puzzle's room: a rough cave round SR2's stones, a lamp alcove either side
                double du = Math.abs(u - 38.5) / (12.6 + 0.8 * slow), dw = Math.abs(wi) / (13.2 + 1.8 * slow), dy = (y - FLOOR - 0.5) / 11.6;
                open = u <= 50 && Math.pow(du, 4) + Math.pow(dw, 3.4) + Math.pow(dy, 3) < 1 - 0.22 * rough;
            }
            if (!open && u > DOOR_U && u < BACK_U) {
                double side = (wi < 0 ? lerp(HALL_LEFT, u) : lerp(HALL_RIGHT, u)) + 1.6 * slow, dw = Math.abs(wi) / side;
                double end = Math.min(u - 53.0, BACK_U - u) / 2.5;
                open = Math.pow(dw, 5) + Math.pow(Math.max(0, (y - FLOOR - 0.5) / (lerp(HALL_HIGH, u) + 0.8 * rough)), 3.2) < Math.min(1, 0.55 + 0.45 * end) - 0.1 * rough;
                for (int[] b : BAYS) if (!open && y > FLOOR + b[4]) {
                    double mid = (b[0] + b[1] + 1) / 2.0, half = (b[1] - b[0] + 1) / 2.0, in = Math.abs(b[2] < 0 ? b[2] : b[3]);
                    double bu = Math.abs(u + 0.5 - mid) / (half + 0.9 * slow), bw = Math.max(0, Math.abs(wi) - 11) / (in - 10.6 + 0.8 * rough), by = (y - FLOOR - b[4] - 0.5) / (b[5] + 0.6);
                    open = (wi < 0) == (b[2] < 0) && Math.abs(wi) > 10 && Math.pow(bu, 3.4) + Math.pow(bw, 3) + Math.pow(by, 3) < 1 - 0.12 * rough;
                }
            }
            boolean clear = false;
            for (int[] c : CLEAR) clear |= u >= c[0] && u <= c[1] && wi >= c[2] && wi <= c[3] && y >= (u < 28 ? floorAt(u) : FLOOR) + c[4] && y <= (u < 28 ? floorAt(u) : FLOOR) + c[5];
            // the stairs' way down into the pit
            clear |= u >= 62 && u <= 95 && wi >= 9 && wi <= 10 && y > PIT && y <= FLOOR + 4;
            if (stone[x][y][z] != 0 && !clear) open = false;
            else if (clear) stone[x][y][z] = 0;
            air[x][y][z] = open;
        }
        smooth();
        // the wall round the beam door stands clean on both sides, its frame showing
        for (int w = -8; w <= 8; w++) for (int y = FLOOR + 1; y <= FLOOR + 10; y++) for (int u = DOOR_U + 1; u <= DOOR_U + 3; u++) if (Math.hypot(w, y - FLOOR - 3) < 9.2) air[CX - w][y][FACE + u] = true;
        for (int w = -8; w <= 8; w++) for (int y = FLOOR + 1; y <= FLOOR + 10; y++) for (int u = DOOR_U - 3; u < DOOR_U; u++) if (Math.hypot(w, y - FLOOR - 3) < 8.4) air[CX - w][y][FACE + u] = true;
        // every bay's floor is level, whatever the wear did
        for (int[] b : BAYS) for (int u = b[0] - 1; u <= b[1] + 1; u++) for (int w = b[2] - 2; w <= b[3] + 2; w++)
            if (Math.abs(w) > 12) for (int y = PIT + 1; y <= FLOOR + b[4]; y++) air[CX - w][y][FACE + u] = false;
        // and nothing hangs in the air: rock not joined to the hill goes
        boolean[][][] held = new boolean[SX][SY][SZ];
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{0, 0, 0});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] < 0 || c[1] < 0 || c[2] < 0 || c[0] >= SX || c[1] >= SY || c[2] >= SZ || held[c[0]][c[1]][c[2]] || air[c[0]][c[1]][c[2]]) continue;
            held[c[0]][c[1]][c[2]] = true;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2]});
        }
        for (int x = 0; x < SX; x++) for (int y = 0; y < SY; y++) for (int z = 0; z < SZ; z++) if (!held[x][y][z]) air[x][y][z] = true;
    }

    /** Lone stubs and pockets out: a cell takes its neighbours' side when most of the 26 are on it. */
    private void smooth() {
        for (int round = 0; round < 2; round++) {
            boolean[][][] was = new boolean[SX][SY][];
            for (int x = 0; x < SX; x++) for (int y = 0; y < SY; y++) was[x][y] = air[x][y].clone();
            for (int x = 1; x < SX - 1; x++) for (int y = 1; y < SY - 1; y++) for (int z = FACE + 4; z < SZ - 1; z++) {
                int n = 0;
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) if (was[x + a][y + b][z + c]) n++;
                if (!was[x][y][z] && n >= 17 && was[x][y - 1][z]) air[x][y][z] = true;
                else if (was[x][y][z] && n <= 9) air[x][y][z] = false;
            }
        }
    }

    boolean isAir(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < SX && y < SY && z < SZ && air[x][y][z];
    }

    /**
     * SR2 9:09:38 (t=32978): purple-blue rock (user: 照 SR2 改成紫藍色), the violet variants of Ember Valley's rocks: the
     * plate rock on most faces, the dark one on the roof, a few light patches; 2 thick all round, so nothing gets in.
     */
    private void skin() {
        for (int x = 0; x < SX; x++) for (int y = 1; y < SY; y++) for (int z = 0; z < SZ; z++) {
            if (air[x][y][z]) {
                g.set(x, y, z, CAVE);
                continue;
            }
            boolean near = false;
            for (int a = -2; a <= 2 && !near; a++) for (int b = -2; b <= 2 && !near; b++) for (int c = -2; c <= 2 && !near; c++) near = isAir(x + a, y + b, z + c);
            if (!near) continue;
            double v = GordoHomes.rough(0xE7C1L, x, y, z, 6.0);
            boolean roof = isAir(x, y - 1, z) && !isAir(x, y + 1, z);
            // SR2's stones where they show in one piece; a lone corner of one stays rock
            int of = 0;
            if (stone[x][y][z] != 0) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++)
                if (x + a >= 0 && y + b >= 0 && z + c >= 0 && x + a < SX && y + b < SY && z + c < SZ && stone[x + a][y + b][z + c] != 0 && !air[x + a][y + b][z + c]) of++;
            if (of >= (stone[x][y][z] == 2 ? 5 : 9)) {
                g.set(x, y, z, stone[x][y][z] == 2 ? EV_WALL_PANEL : BLOCKS);
                continue;
            }
            g.set(x, y, z, roof ? EV_ROCK_VIOLET_DARK : v < -0.45 ? EV_ROCK_VIOLET_LIGHT : EV_ROCK_VIOLET);
        }
    }

    /**
     * The hill over the cave: where the roof comes near or through the ground, ash rock (the volcano's own ground) heaped
     * over it, falling away 1 in 1 to every side, so outside it is a low rise and never a box. Under the ground it is
     * simply rock in rock.
     */
    private void knoll() {
        int[][] roof = new int[SX][SZ];
        for (int x = 0; x < SX; x++) for (int z = 0; z < SZ; z++) {
            roof[x][z] = -1;
            for (int y = SY - 1; y > 0 && roof[x][z] < 0; y--) if (air[x][y][z]) roof[x][z] = y;
        }
        for (int x = 0; x < SX; x++) for (int z = FACE + 2; z < SZ; z++) {
            double top = -1;
            for (int a = -14; a <= 14; a++) for (int c = -14; c <= 14; c++) {
                int xx = x + a, zz = z + c;
                if (xx < 0 || zz < 0 || xx >= SX || zz >= SZ || roof[xx][zz] < 0) continue;
                top = Math.max(top, roof[xx][zz] + 4.0 - 0.95 * Math.max(0, Math.hypot(a, c) - 3.2));
            }
            if (top < 0) continue;
            top += 0.8 * GordoHomes.rough(0xE9A3L, x, 0, z, 7.0);
            int to = (int) Math.min(SY - 1, top);
            for (int y = Math.max(roof[x][z] + 1, BASE + 2); y <= to; y++) {
                if (g.idAt(x, y, z) != null) continue;
                g.set(x, y, z, y == to && GordoHomes.noise(0xE7D2L, x / 2.2, 0.5, z / 2.2) > 0.62 ? "mcslime:ev_magma_crack" : ASH);
            }
        }
    }

    // ---- outside

    /** The level ground in front of the wall, cut into the hill's foot, its sides sloping up into the hill. */
    private void forecourt() {
        for (int x = 0; x < SX; x++) for (int z = 0; z < FACE; z++) {
            double w = Math.abs(x - CX), side = 1.1 * Math.max(0, w - 10) + 0.5 * GordoHomes.rough(0xE9A5L, x, 0, z, 4.0)
                    + 0.8 * Math.max(0, 8 - z) * Math.clamp((w - 5) / 4, 0.0, 1.0);   // and no step at the template's edge
            int low = BASE + (int) Math.max(0, Math.round(side));
            for (int y = low + 1; y < SY; y++) g.set(x, y, z, AIR);
            if (low == BASE && z >= 3) for (int y = BASE - 2; y <= BASE; y++) g.set(x, y, z, ASH);
        }
    }

    /**
     * SR2 9:09:24 (t=32964): a great half-round niche let into the cliff, three arches stepping back into it 2 at a time,
     * each step with a round rim of wine stone (labyrinth_wine_ring), the rest lilac panels; the small doorway at its foot; a low ledge along it and green
     * vines hanging over it. A rounded crag of the hill's boulder rock round it (user: no flat slab).
     */
    private void wall() {
        double rOut = RINGS[2];
        int cy = BASE + 1, front = FACE - 2;
        for (int x = 0; x < SX; x++) {
            double ax = Math.abs(x - CX);
            if (ax > 18) continue;
            double dome = cy + 14.6 * (1 - Math.pow(ax / 18.5, 2.2));
            for (int z = front; z <= FACE + 12; z++) {
                double t = dome + 1.6 * GordoHomes.rough(0xE7B0L, x, 0, z, 4.0) - Math.max(0, z - (FACE + 4)) * 0.8;
                if (ax > rOut) t -= 0.5 * (ax - rOut) * Math.max(0, FACE + 1 - z);
                for (int y = BASE; y <= (int) Math.min(SY - 1, t); y++) {
                    if (y >= cy && Math.hypot(ax, y - cy) < rOut && z < FACE + 4) continue;
                    if (z == front && GordoHomes.hash(0xE7B1L, x, y, z) < 0.25 + 0.08 * Math.max(0, ax - rOut)) continue;
                    String id = g.idAt(x, y, z);
                    if (id != null && !AIR.equals(id) && !ASH.equals(id)) continue;
                    double ash = (z - FACE - 2) / 7.0 + Math.max(0, ax - rOut) / 6.0 + 0.45 * GordoHomes.rough(0xE7B3L, x, y, z, 2.5);
                    g.set(x, y, z, ash > 0.55 ? ASH : GordoHomes.rough(0xE7B2L, x, y, z, 3.0) > 0.35 ? EV_CLIFF_DARK : EV_CLIFF);
                }
            }
        }
        for (int x = 0; x < SX; x++) for (int y = cy; y < SY; y++) {
            double r = Math.hypot(x - CX, y - cy);
            if (r >= rOut) continue;
            int ring = r < RINGS[0] ? 0 : r < RINGS[1] ? 1 : 2, surf = FACE + 3 - 2 * ring;
            for (int z = 0; z < surf; z++) if (z >= front) g.set(x, y, z, AIR);
            g.set(x, y, surf, EV_WALL_PANEL);
            for (int z = surf + 1; z <= FACE + 4; z++) if (!isAir(x, y, z)) g.set(x, y, z, EV_WALL_PANEL);
            // the step's side: the band runs back from the outer ring's face to the inner one's
            for (int k = 0; k < 2; k++) if (r >= RINGS[k] && r < RINGS[k] + 1)
                for (int z = FACE + 2 - 2 * k; z <= FACE + 3 - 2 * k; z++) g.set(x, y, z, EV_WALL_TRIM);
        }
        // the ledge along its foot, open in the doorway's lane
        for (int x = CX - 10; x <= CX + 10; x++) for (int z = front; z <= FACE + 3; z++) {
            if (Math.abs(x - CX) > 3 && AIR.equals(g.idAt(x, cy, z)) && z >= FACE - 1) g.set(x, cy, z, EV_WALL_LEDGE);
            g.set(x, BASE, z, EV_WALL_LEDGE);
        }
        // the doorway: a round arch through the wall into the tunnel, a band of the trim round it
        for (int z = front; z <= FACE + 6; z++) for (int x = CX - 5; x <= CX + 5; x++) for (int y = cy; y <= BASE + 8; y++) {
            int a = Math.abs(x - CX), h = y - cy;
            if (a <= 2 && h < 3 || Math.hypot(a, h - 3) < 2.9) g.set(x, y, z, z < FACE + 3 ? AIR : CAVE);
            else if (z == FACE + 3 && a == 3 && h < 3) g.set(x, y, z, EV_WALL_TRIM);
        }
        // the round rims of the three steps and of the doorway, over the blocks' corners
        for (int size = 0; size < EmberGatePartsData.RINGS.length; size++) for (int i = 0; i < EmberGatePartsData.RINGS[size].length; i++) {
            int[] c = EmberGatePartsData.RINGS[size][i];
            int x = CX + c[0], y = (size == 3 ? cy + 3 : cy) + c[1];
            if (y >= cy) g.set(x, y, size == 3 ? FACE + 3 : Math.max(front, FACE + 1 - 2 * size), "mcslime:labyrinth_wine_ring[part=" + i + ",size=" + size + "]");
        }
        for (int z = FACE + 4; z <= FACE + 6; z++) for (int x = CX - 2; x <= CX + 2; x++) g.set(x, BASE, z, EV_ROCK_VIOLET);
        // vines over the rings' upper edges
        int strands = 0;
        for (int x = CX - 10; x <= CX + 10 && strands < 8; x += 2) {
            if (GordoHomes.hash(0xE7A1L, x, 0, FACE) < 0.25) continue;
            for (int y = BASE + 13; y > cy + 3; y--) {
                double r = Math.hypot(x - CX, y - cy);
                if (r >= rOut - 1 || r < RINGS[0] - BAND) continue;
                int ring = r < RINGS[0] ? 0 : r < RINGS[1] ? 1 : 2, z = FACE + 3 - 2 * ring - 1, len = 3 + (int) (GordoHomes.hash(0xE7A2L, x, y, z) * 4);
                for (int k = 0; k < len; k++) {
                    String behind = g.idAt(x, y - k, z + 1);
                    if (!AIR.equals(g.idAt(x, y - k, z)) || behind == null || StoryStructureBuilder.isOpen(behind) || y - k <= BASE + 2) break;
                    g.set(x, y - k, z, "minecraft:vine[east=false,north=false,south=true,up=false,west=false]");
                }
                strands++;
                break;
            }
        }
    }

    // ---- inside

    /** How far inside a platform's worn outline the column (u, w) lies at {@code down} under its top, 0 at the edge. */
    private static double inside(int[] p, int u, int w, int down) {
        double du = Math.min(u + 0.5 - p[0], p[1] + 1 - u - 0.5), dw = Math.min(w + 0.5 - p[2], p[3] + 1 - w - 0.5);
        double corner = du < 3 && dw < 3 ? 3 - Math.hypot(3 - du, 3 - dw) : Math.min(du, dw);
        // each course is broken off a little differently, in lengths of a few blocks
        return corner + 1.3 * GordoHomes.noise(0xE9B1L + p[0], u / 2.6, down * 0.55, w / 2.6) + (down == 1 ? 0.5 : 0);
    }

    /** SR2's broken floors: three courses of great slabs, their edges broken off course by course, on a rough foot of rock down to the pit. */
    private void platform(int[] p) {
        int top = FLOOR + p[4];
        for (int u = p[0] - 2; u <= p[1] + 2; u++) for (int w = p[2] - 2; w <= p[3] + 2; w++) {
            int x = CX - w, z = FACE + u;
            if (u <= DOOR_U || u >= BACK_U + 1) continue;
            boolean lane = Math.abs(w) <= 2 && u >= p[0] && u <= p[1];        // never narrower where one lands
            for (int y = PIT + 1; y <= top; y++) {
                int down = top - y;
                double in = inside(p, u, w, Math.min(down, 3)) - Math.max(0, down - 2) * (down < 5 ? 0.9 : 0.35) + (down < 5 ? 0 : -1.4);
                if (in <= 0.6 && !(lane && down < 2)) continue;
                String at = g.idAt(x, y, z);
                if (down > 0 && at != null && !CAVE.equals(at)) continue;
                g.set(x, y, z, down > 2 ? EV_ROCK_VIOLET : down == 0 && in > 1.7 ? EV_WALL_PANEL : EV_WALL_LEDGE);
            }
            if (p[4] < 0 && inside(p, u, w, 0) > 0.6) for (int y = top + 1; y <= FLOOR; y++) if (air[x][y][z]) g.set(x, y, z, CAVE);
        }
    }

    /** Solid from the pit up: a step, a fallen slab. */
    private void slab(int[] p) {
        int top = FLOOR + p[4];
        for (int u = p[0]; u <= p[1]; u++) for (int w = p[2]; w <= p[3]; w++) {
            int x = CX - w, z = FACE + u;
            for (int y = PIT + 1; y <= top; y++) {
                if (y != top && g.idAt(x, y, z) != null && !CAVE.equals(g.idAt(x, y, z))) continue;
                g.set(x, y, z, y == top ? EV_WALL_PANEL : y >= top - 1 ? EV_WALL_LEDGE : EV_ROCK_VIOLET);
            }
            for (int y = top + 1; y <= FLOOR; y++) if (air[x][y][z] && p[4] < 0) g.set(x, y, z, CAVE);
        }
    }

    private void platforms() {
        for (int[] p : PLATFORMS) platform(p);
        for (int[] p : SLABS) slab(p);
        // SR2's stones that lie level with the floors are floor too, not patches in it
        for (int u = DOOR_U + 1; u < BACK_U; u++) for (int w = -11; w <= 11; w++)
            if (isAir(CX - w, FLOOR + 1, FACE + u) && String.valueOf(g.idAt(CX - w, FLOOR, FACE + u)).matches(".*(rock|indigo).*")) g.set(CX - w, FLOOR, FACE + u, EV_WALL_LEDGE);
        // the stairs out of the pit along its right wall, back up to the landing and on up to the portal: the way for a
        // Largo, which can't jump the gaps
        for (int k = 0; k < FLOOR - PIT - 1; k++) {
            slab(new int[]{62 + k, 62 + k, 9, 10, -1 - k});
            slab(new int[]{95 - k, 95 - k, 9, 10, -1 - k});
        }
        // the pit's floor glows here and there: cracks of magma light, no lava
        for (int u = 54; u < BACK_U; u++) for (int w = -14; w <= 14; w++) {
            int x = CX - w, z = FACE + u;
            if (CAVE.equals(g.idAt(x, PIT + 1, z)) && GordoHomes.noise(0xE9A7L, x / 2.4, 0.5, z / 2.4) > 0.45) g.set(x, PIT, z, "mcslime:ev_magma_crack");
        }
    }

    private void pieces() {
        String flag = PortalNetwork.BEAM_EMBER_LABYRINTH;
        // SR2: the lamp back in the room's right corner, the receiver by the door on the left; the projector where the two
        // lines cross, so its beam turns once
        int lampZ = FACE + 30, orbZ = FACE + 48, right = CX - 9, left = CX + 7;
        StoryStructureBuilder.beamPuzzle(g, FLOOR + 1, new int[]{right, lampZ}, "east", new int[]{left, lampZ}, "north", new int[]{left, orbZ}, flag);
        StoryStructureBuilder.nodeRuin(g, CX - 6, FLOOR + 1, FACE + 45, "node:ember_volcano", new double[]{left + 0.5, orbZ + 0.5, 3}, new double[]{CX + 0.5, FACE + 50, 5});
        LabyrinthGateway.beamDoor(g, CX, FLOOR + 1, FACE + DOOR_U, true, flag, DOOR);
        LabyrinthGateway.arch(g, CX, FLOOR + 1, FACE + PORTAL_U, 0, -1, flag, StoryStructureBuilder.portalNbt("portal:labyrinth_lava_overworld", flag,
                "portal:labyrinth_lava_dim", "mcslime:grey_labyrinth", LabyrinthDimension.LAVA_ENTRY_POS), "mcslime:labyrinth_capsule_lamp", RainbowArch.Style.EMBER_WIDE);
        // SR2's capsule lamps either side of the door, in the room
        for (int side : new int[]{-1, 1}) {
            int x = CX + side * 4, z = FACE + DOOR_U - 1;
            if (StoryStructureBuilder.isOpen(String.valueOf(g.idAt(x, FLOOR + 4, z))) && !StoryStructureBuilder.isOpen(String.valueOf(g.idAt(x, FLOOR + 4, z + 1))))
                g.set(x, FLOOR + 4, z, "mcslime:labyrinth_capsule_lamp[facing=north]");
        }
        // SR2's Boom Gordo plugs the doorway, facing out
        g.addGordo(CX + 0.5, BASE + 1.0, FACE + 2.5, "boom", "link:ev_boom_gate", 180F);
        StoryStructureBuilder.gordoWall(g, CX - 3, BASE + 1, FACE, CX + 3, BASE + 7, FACE + 3, "link:ev_boom_gate");
    }

    /** The first floor cell under (x, z) from {@code y} down with cave air over it, or -1. */
    int ground(int x, int z, int y) {
        for (; y > PIT - 1; y--) {
            String id = g.idAt(x, y, z);
            if (id != null && !StoryStructureBuilder.isOpen(id)) return CAVE.equals(g.idAt(x, y + 1, z)) ? y : -1;
        }
        return -1;
    }

    private void dress() {
        LabyrinthGateway.lichen(g, CX - 11, FLOOR + 3, FACE + PORTAL_U - 8, CX + 11, FLOOR + 14, FACE + BACK_U, 0xA4C5L, 0.1);
        int[][] side = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int x = 2; x < SX - 2; x++) for (int z = FACE + 7; z < SZ - 2; z++) {
            if (Math.abs(z - FACE - DOOR_U) <= 3 && Math.abs(x - CX) <= 3) continue;
            for (int y = PIT; y <= FLOOR + 3; y++) {
                String id = g.idAt(x, y, z);
                if (id == null || !id.contains("rock") || !CAVE.equals(g.idAt(x, y + 1, z)) || !CAVE.equals(g.idAt(x, y + 2, z))) continue;
                boolean foot = false;
                for (int[] d : side) foot |= String.valueOf(g.idAt(x + d[0], y + 1, z + d[1])).contains("rock");
                if (foot && GordoHomes.noise(0xE7A3L, x / 2.5, y, z / 2.5) > 0.2 && GordoHomes.hash(0xE7A4L, x, y, z) < 0.45) g.set(x, y + 1, z, "mcslime:ember_spike_flower");
            }
        }
        // hidden lights (the violet only reads with light on it): 3 over the floor every 5 blocks, and high up in the hall
        for (int x = 3; x < SX - 2; x += 5) for (int z = FACE + 8; z < SZ - 2; z += 5) {
            int f = ground(x, z, FLOOR + 4);
            for (int up : z - FACE > DOOR_U ? new int[]{3, 9} : new int[]{4})
                if (f >= 0 && CAVE.equals(g.idAt(x, f + up, z))) g.set(x, f + up, z, "minecraft:light[level=" + StoryStructureBuilder.EV_HALL_LIGHT + "]");
        }
        lightTheDark();
    }

    /** One more hidden light wherever those leave a floor in the dark (under the platforms' edges): no monster spawns in here. */
    private void lightTheDark() {
        int[][][] light = new int[SX][SY][SZ];
        for (int x = 0; x < SX; x++) for (int y = 0; y < SY; y++) for (int z = 0; z < SZ; z++)
            if (String.valueOf(g.idAt(x, y, z)).startsWith("minecraft:light")) spread(light, x, y, z);
        for (int x = 1; x < SX - 1; x++) for (int y = PIT + 1; y < SY - 1; y++) for (int z = FACE + 7; z < SZ - 1; z++) {
            if (light[x][y][z] > 0 || !CAVE.equals(g.idAt(x, y, z)) || !CAVE.equals(g.idAt(x, y + 1, z)) || open(x, y - 1, z)) continue;
            g.set(x, y + 1, z, "minecraft:light[level=" + StoryStructureBuilder.EV_HALL_LIGHT + "]");
            spread(light, x, y + 1, z);
        }
    }

    private boolean open(int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return id != null && StoryStructureBuilder.isOpen(id) || id != null && id.startsWith("minecraft:light");
    }

    private void spread(int[][][] light, int x0, int y0, int z0) {
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{x0, y0, z0, StoryStructureBuilder.EV_HALL_LIGHT});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] < 0 || c[1] < 0 || c[2] < 0 || c[0] >= SX || c[1] >= SY || c[2] >= SZ || c[3] <= light[c[0]][c[1]][c[2]] || !open(c[0], c[1], c[2])) continue;
            light[c[0]][c[1]][c[2]] = c[3];
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2], c[3] - 1});
        }
    }
}
