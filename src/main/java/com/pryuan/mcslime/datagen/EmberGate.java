package com.pryuan.mcslime.datagen;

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
 * own scene (zoneGorgeGateTransfer): the arched wall with the Boom Gordo in its doorway, a rock tunnel with stone ribs
 * and two dead trees, the beam puzzle's room, the beam door, and a great hall of broken platforms over a pit with the
 * portal at its far end. 52 blocks from the wall to the door, 54 from the door to the portal.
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
    private static final String AIR = "minecraft:air", CAVE = "minecraft:cave_air", ASH = "mcslime:ember_ash_rock";

    /** The hall's side bays {u0, u1, w0, w1, floor over FLOOR, height}. */
    static final int[][] BAYS = {{54, 61, -23, -12, 0, 8}, {70, 78, -22, -12, -1, 8}, {84, 92, -23, -12, 0, 8},
            {54, 61, 12, 22, 2, 7}, {71, 79, 12, 23, 2, 7}, {86, 96, 12, 22, 1, 7}};
    /** The platforms over the pit {u0, u1, w0, w1, top over FLOOR}: the landing, the second, the sunk one, the third, the portal's. */
    static final int[][] PLATFORMS = {{53, 61, -6, 8, 0}, {64, 73, -7, 5, 0}, {74, 80, -10, 2, -3}, {85, 94, -6, 8, 0}, {96, 112, -8, 8, 0}};
    /** Fallen slabs between them: the steps down onto the sunk platform and up off it, and the two stairs' heads. */
    private static final int[][] SLABS = {{74, 74, -7, -5, -1}, {75, 75, -7, -5, -2}, {81, 81, -5, -2, -2}, {82, 83, -5, -2, -1}, {58, 61, 9, 10, 0}, {96, 99, 9, 10, 0}};

    private final StoryStructureBuilder.TemplateGrid g = new StoryStructureBuilder.TemplateGrid(SX, SY, SZ);
    private final boolean[][][] air = new boolean[SX][SY][SZ];

    private EmberGate() {}

    static CompoundTag build() {
        EmberGate e = new EmberGate();
        e.carve();
        e.skin();
        e.knoll();
        e.forecourt();
        e.wall();
        e.ribs();
        e.platforms();
        e.pillars();
        e.pieces();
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

    private static boolean box(double u, double w, double y, double u0, double u1, double w0, double w1, double y0, double y1, double warp) {
        return u + warp > u0 && u - warp < u1 + 1 && w + warp > w0 && w - warp < w1 + 1 && y >= y0 && y - warp < y1 + 1;
    }

    private void carve() {
        for (int x = 2; x < SX - 2; x++) for (int z = 0; z < SZ - 2; z++) for (int y = PIT + 1; y < SY - 2; y++) {
            int u = z - FACE, wi = CX - x;
            if (u < 3) continue;
            double rough = GordoHomes.rough(0xE9A1L, x, y, z, 5.0);
            boolean open = false;
            if (u <= 28) {   // the tunnel: an oval, its floor flat
                double dw = Math.abs(wi) / (lerp(TUNNEL_HALF, u) + 0.4), dy = (y - floorAt(u) - 0.5) / lerp(TUNNEL_HIGH, u);
                open = y > floorAt(u) && Math.pow(dw, 2.4) + Math.pow(Math.max(0, dy), 2.4) < 1 - (u > 6 ? 0.14 * rough : 0);
            }
            if (!open && y > FLOOR) {   // the puzzle's room, square with rounded corners, a lamp alcove either side
                double du = Math.abs(u - 38.5) / 12.2, dw = Math.abs(wi) / 11.8, dy = (y - FLOOR - 0.5) / 10.2;
                open = u <= 50 && Math.pow(du, 6) + Math.pow(dw, 6) + Math.pow(dy, 5) < 1 - 0.18 * rough
                        || u >= 36 && u <= 38 && Math.abs(wi) <= 13 && y <= FLOOR + 6;
            }
            if (!open && u > DOOR_U) {
                // SR2's hall is all square blocks: straight walls, only a little worn (the warp moves them by whole blocks in patches)
                double warp = 0.9 * Math.max(-0.5, rough);
                int high = u >= 96 ? 15 : u >= 60 && u <= 73 ? 13 : 11;
                open = box(u, wi, y, 53.6, BACK_U - 1, -12, 12, PIT + 1, FLOOR + high, warp);
                for (int[] b : BAYS) open |= box(u, wi, y, b[0], b[1], b[2], b[3], FLOOR + b[4] + 1, FLOOR + b[4] + b[5], warp);
            }
            air[x][y][z] = open;
        }
        smooth();
        // the wall round the beam door stands clean on both sides, its frame showing
        for (int w = -11; w <= 11; w++) for (int y = FLOOR + 1; y <= FLOOR + 10; y++) for (int u = DOOR_U + 1; u <= DOOR_U + 3; u++) air[CX - w][y][FACE + u] = true;
        for (int w = -7; w <= 7; w++) for (int y = FLOOR + 1; y <= FLOOR + 8; y++) for (int u = DOOR_U - 2; u < DOOR_U; u++) air[CX - w][y][FACE + u] = true;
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

    private boolean isAir(int x, int y, int z) {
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
     * each ring edged in wine stone, the rest lilac panels; the small doorway at its foot; a low ledge along it and green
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
            String b = RINGS[ring] - r <= BAND ? EV_WALL_TRIM : EV_WALL_PANEL;
            for (int z = 0; z < surf; z++) if (z >= front) g.set(x, y, z, AIR);
            g.set(x, y, surf, b);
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
            double a = (x - CX) / 2.6, h = (y - cy + 0.5) / 6.2, e = a * a + h * h;
            if (e < 1) g.set(x, y, z, z < FACE + 3 ? AIR : CAVE);
            else if (z == FACE + 3 && e < 1.5 && EV_WALL_PANEL.equals(g.idAt(x, y, z))) g.set(x, y, z, EV_WALL_TRIM);
        }
        for (int z = FACE + 4; z <= FACE + 6; z++) for (int x = CX - 2; x <= CX + 2; x++) g.set(x, BASE, z, EV_ROCK_VIOLET);
        // vines over the rings' upper edges
        int strands = 0;
        for (int x = CX - 10; x <= CX + 10 && strands < 8; x += 2) {
            if (GordoHomes.hash(0xE7A1L, x, 0, FACE) < 0.25) continue;
            for (int y = BASE + 13; y > cy + 3; y--) {
                double r = Math.hypot(x - CX, y - cy);
                if (r >= rOut || r < RINGS[0] - BAND) continue;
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

    /** SR2's tunnel is held by round stone arches (labyBlock_Arch): two ribs of the wall's stone standing 1 out of the rock. */
    private void ribs() {
        for (int u : new int[]{9, 10, 16, 17}) {
            int z = FACE + u, f = floorAt(u);
            for (int x = 1; x < SX - 1; x++) for (int y = f + 1; y < SY - 1; y++) {
                if (!air[x][y][z] || air[x - 1][y][z] && air[x + 1][y][z] && air[x][y + 1][z]) continue;
                g.set(x, y, z, EV_WALL_PANEL);
            }
        }
    }

    /** Is the cell part of the pieces' standing ground: the lilac floor with its stone edge. */
    private void slab(int[] p, boolean edge) {
        int top = FLOOR + p[4];
        for (int u = p[0]; u <= p[1]; u++) for (int w = p[2]; w <= p[3]; w++) {
            int x = CX - w, z = FACE + u;
            boolean rim = edge && (u == p[0] || u == p[1] || w == p[2] || w == p[3]);
            // 3 thick, on a foot 2 smaller all round down to the pit's floor: broken off, not floating
            boolean foot = !edge || u >= p[0] + 2 && u <= p[1] - 2 && w >= p[2] + 2 && w <= p[3] - 2;
            for (int y = PIT + 1; y <= top; y++) {
                if (y < top - 2 && !foot) continue;
                if (y != top && g.idAt(x, y, z) != null && !CAVE.equals(g.idAt(x, y, z))) continue;
                g.set(x, y, z, y == top ? rim ? EV_WALL_LEDGE : EV_WALL_PANEL : y >= top - 2 && edge ? EV_WALL_LEDGE : EV_ROCK_VIOLET);
            }
            for (int y = top + 1; y <= FLOOR; y++) if (air[x][y][z] && p[4] < 0) g.set(x, y, z, CAVE);
        }
    }

    private void platforms() {
        for (int[] p : PLATFORMS) slab(p, true);
        for (int[] p : SLABS) slab(p, false);
        // the stairs out of the pit along its right wall, back up to the landing and on up to the portal: the way for a
        // Largo, which can't jump the gaps
        for (int k = 0; k < FLOOR - PIT - 1; k++) {
            slab(new int[]{62 + k, 62 + k, 9, 10, -1 - k}, false);
            slab(new int[]{95 - k, 95 - k, 9, 10, -1 - k}, false);
        }
        // the pit's floor glows here and there: cracks of magma light, no lava
        for (int u = 54; u < BACK_U; u++) for (int w = -12; w <= 12; w++) {
            int x = CX - w, z = FACE + u;
            if (CAVE.equals(g.idAt(x, PIT + 1, z)) && GordoHomes.noise(0xE9A7L, x / 2.4, 0.5, z / 2.4) > 0.45) g.set(x, PIT, z, "mcslime:ev_magma_crack");
        }
    }

    /** A square stone pillar with a wider foot and head, from the floor up into the roof. */
    private void pillar(int u, int w, int thick) {
        int x0 = CX - w, z0 = FACE + u;
        int from = FLOOR + 1, to = from;
        while (to < SY - 2 && air[x0][to][z0]) to++;
        for (int a = -1; a <= thick; a++) for (int c = -1; c <= thick; c++) for (int y = from; y < to; y++) {
            boolean shaft = a >= 0 && c >= 0 && a < thick && c < thick, block = y <= from || y >= to - 1;
            if (!shaft && !block) continue;
            int x = x0 + a, z = z0 + c;
            if (!air[x][y][z]) continue;
            g.set(x, y, z, shaft && !block ? y == from + 1 || y == to - 2 ? EV_WALL_TRIM : EV_WALL_PANEL : EV_WALL_LEDGE);
        }
    }

    private void pillars() {
        // the room's four (SR2 x 1659 and 1667, 16 m either side of the middle)
        for (int u : new int[]{33, 40}) {
            pillar(u, 10, 2);
            pillar(u, -9, 2);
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
        // SR2's capsule lamps on the walls behind the pillars and either side of the door, in the room
        for (int side : new int[]{-1, 1}) {
            wallLamp(FACE + 37, side, 5);
            int x = CX + side * 4, z = FACE + DOOR_U - 1;
            if (StoryStructureBuilder.isOpen(String.valueOf(g.idAt(x, FLOOR + 4, z))) && !StoryStructureBuilder.isOpen(String.valueOf(g.idAt(x, FLOOR + 4, z + 1))))
                g.set(x, FLOOR + 4, z, "mcslime:labyrinth_capsule_lamp[facing=north]");
        }
        // SR2's Boom Gordo plugs the doorway, facing out
        g.addGordo(CX + 0.5, BASE + 1.0, FACE + 2.5, "boom", "link:ev_boom_gate", 180F);
        StoryStructureBuilder.gordoWall(g, CX - 3, BASE + 1, FACE, CX + 3, BASE + 7, FACE + 3, "link:ev_boom_gate");
    }

    private void wallLamp(int z, int side, int up) {
        for (int out = 5; out < 20; out++) {
            String next = g.idAt(CX + side * (out + 1), FLOOR + up, z);
            if (StoryStructureBuilder.isOpen(String.valueOf(next))) continue;
            g.set(CX + side * out, FLOOR + up, z, "mcslime:labyrinth_capsule_lamp[facing=" + (side > 0 ? "west" : "east") + "]");
            return;
        }
    }

    /** The first floor cell under (x, z) from {@code y} down with cave air over it, or -1. */
    private int ground(int x, int z, int y) {
        for (; y > PIT - 1; y--) {
            String id = g.idAt(x, y, z);
            if (id != null && !StoryStructureBuilder.isOpen(id)) return CAVE.equals(g.idAt(x, y + 1, z)) ? y : -1;
        }
        return -1;
    }

    /** SR2's dead tree (magmaTree02): tall, thin and bare, arms on alternate sides turning up. */
    private void tree(int u, int w, int high, int sx) {
        int x = CX - w, z = FACE + u, f = ground(x, z, FLOOR + 3);
        if (f < 0) return;
        for (int y = f + 1; y <= f + high && CAVE.equals(g.idAt(x, y, z)); y++) g.set(x, y, z, "mcslime:ev_charwood_log[axis=y]");
        int[][] arms = {{3, sx, 0}, {4, 0, 1}, {5, -sx, 0}, {6, 0, -1}};
        for (int[] a : arms) {
            int len = 0, max = a[0] >= 5 ? 2 : 3;
            if (!String.valueOf(g.idAt(x, f + a[0], z)).contains("charwood")) continue;
            while (len < max && CAVE.equals(g.idAt(x + a[1] * (len + 1), f + a[0], z + a[2] * (len + 1)))) {
                len++;
                g.set(x + a[1] * len, f + a[0], z + a[2] * len, "mcslime:ev_charwood_log[axis=" + (a[1] != 0 ? "x" : "z") + "]");
            }
            for (int up = 1; len > 0 && up <= 2 && CAVE.equals(g.idAt(x + a[1] * len, f + a[0] + up, z + a[2] * len)); up++)
                g.set(x + a[1] * len, f + a[0] + up, z + a[2] * len, "mcslime:ev_charwood_log[axis=y]");
        }
    }

    private void dress() {
        // SR2's dead trees: two in the tunnel (the picture at 9:09:38), one on the landing past the door, one in a bay
        tree(20, 5, 7, 1);
        tree(22, -5, 7, -1);
        tree(56, 17, 6, 1);
        tree(75, -17, 6, -1);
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
