package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import com.pryuan.mcslime.world.gateway.RainbowArch;

/**
 * SR2's way from the Flutter Gordo's garden down into the Grey Labyrinth at 70 % (1 m = 0.7 block), from SR2's own scenes
 * (zoneStrand_Area4's cellUnderBreach, zoneStrandLabyrinthGate's cellEntryDoor): the pit under the Gordo, the higher cave, a
 * hall of great round arches with the beam puzzle, the round beam door, a sandy cave, and over a deep void the broken slabs
 * that lead under four pale arches to the portal. Its arches, wall stones and crags are SR2's own, cell by cell
 * ({@link StrandGateStones}); what hangs, stands and grows there is {@link StrandGateRuins}'s.
 * <p>
 * Laid out along {@code u} (blocks past the Gordo's hole, template x = {@link #UX} - u, so the way runs west) and template z.
 * West because the high ground reaches 250 blocks that way; to the east, where it ran before, the coast is 50 blocks off.
 * The structure is never turned (mcslime:fixed_template); the garden keeps its place and stands on template x {@link #OX}.
 */
final class StrandGate {
    /** The garden's ground, its template x. */
    static final int D = 56, OX = 198;
    static final int UX = 213, SX = 236, SY = D + 44, SZ = 86;
    /** Floor blocks: the pit's, the higher cave's, the hall's and on to the slabs, the portal's; the void's. */
    static final int PIT = 9, LEDGE = 17, FLOOR = 19, PORTAL_FLOOR = 20, VOID = 5;
    static final int DOOR_U = 115, DOOR_Z = 40, DOOR = 5, PORTAL_U = 193, PORTAL_Z = 58;
    /** The highest open cell past the beam door: the ground there is 11 lower than over the hall. */
    private static final int LOW_ROOF = 39;
    /** The puzzle {u, z}: the lamp, the projector's place and the receiver (SR2's emitter stands at the second). */
    static final int[] LAMP = {83, 32}, MIRROR = {94, 32}, ORB = {94, 47};
    static final String CAVE = "minecraft:cave_air", ROCK = "mcslime:ss_cave_rock", BLUE_ROCK = "mcslime:labyrinth_violet_rock", SAND = "mcslime:ss_pink_sand",
            LILAC = "mcslime:labyrinth_lilac_brick", PALE = "mcslime:labyrinth_pale_brick", WINE = "mcslime:labyrinth_wine_brick", SLOT = "mcslime:labyrinth_bronze", WATER = "minecraft:water[level=0]";
    /** The slabs over the void {u0, u1, z0, z1, top}, each a step from the last. */
    static final int[][] SLABS = {{143, 152, 54, 62, 19}, {153, 160, 52, 60, 20}, {161, 168, 55, 63, 19}, {169, 177, 53, 61, 20}, {178, 184, 55, 62, 19}, {185, 201, 51, 65, 20}};
    private static final double SHAFT = 1.6, HOLE_Z = 20.5;

    final StoryStructureBuilder.TemplateGrid g;
    private final boolean[][][] air = new boolean[SX][SY][SZ];
    private final byte[][][] stone = StrandGateStones.cells();

    private StrandGate(StoryStructureBuilder.TemplateGrid garden) {
        g = garden.shifted(OX, D, SX, SZ);
    }

    /** The whole template under the garden {@code garden} (its ground on y 0). */
    static StoryStructureBuilder.TemplateGrid build(StoryStructureBuilder.TemplateGrid garden) {
        StrandGate s = new StrandGate(garden);
        s.carve();
        s.skin();
        s.shaft();
        s.slabs();
        StrandGateRuins ruins = new StrandGateRuins(s);
        s.pieces();
        ruins.build();
        s.lights();
        return s.g;
    }

    // ---- the cave's shape

    static int x(int u) {
        return UX - u;
    }

    private byte stoneAt(int x, int y, int z) {
        int i = UX - x - StrandGateStones.U0;
        return i < 0 || y < 0 || z < 0 || i >= StrandGateStones.NU || y >= StrandGateStones.NY || z >= StrandGateStones.NZ ? 0 : stone[i][y][z];
    }

    private static double lerp(double[][] pts, double u) {
        if (u <= pts[0][0]) return pts[0][1];
        for (int i = 1; i < pts.length; i++) if (u <= pts[i][0]) {
            double t = (u - pts[i - 1][0]) / (pts[i][0] - pts[i - 1][0]);
            return pts[i - 1][1] + t * (pts[i][1] - pts[i - 1][1]);
        }
        return pts[pts.length - 1][1];
    }

    private static final double[][] MIDDLE = {{0, 27}, {14, 31}, {34, 43}, {50, 46}, {66, 41}, {76, 40}, {119, 40.5}, {138, 58}, {206, 58.5}},
            HALF = {{14, 6}, {28, 9.5}, {46, 12}, {56, 8.5}, {66, 7}, {76, 9}, {112, 8}, {119, 6.5}, {126, 10}, {136, 10.5}, {143, 9}},
            HIGH = {{14, 10}, {28, 15}, {46, 15}, {58, 11}, {66, 11}, {76, 14}, {112, 12}, {119, 9.5}, {126, 14}, {138, 15}, {143, 14}};

    /** The middle of the way at {@code u}, template z. */
    static double middle(double u) {
        return lerp(MIDDLE, u);
    }

    /** The way's floor at {@code u}: up out of the pit and up to the hall, one step at a time. */
    static int floorAt(int u) {
        if (u < 38) return PIT + Math.clamp((u - 12) / 3, 0, LEDGE - PIT);
        return u < 62 ? LEDGE : u < 66 ? LEDGE + 1 : FLOOR;
    }

    /** The top floor block of the column (u, z): the way's level, and beside it sand and rock heaped against the walls. */
    private int ground(int u, int z) {
        if (u >= 144) return VOID;
        double off = Math.abs(z + 0.5 - middle(u));
        if (u < 28) return (int) Math.max(PIT, floorAt(u) - 1.4 * Math.max(0, off - 3));
        boolean lane = off < 2.5 || u >= 108 && u <= 121 && off < 6;
        for (int[] p : new int[][]{LAMP, MIRROR, ORB}) lane |= Math.hypot(u - p[0], z - p[1]) < 4.5;
        lane |= u >= LAMP[0] - 1 && u <= MIRROR[0] + 1 && Math.abs(z - LAMP[1]) <= 1 || Math.abs(u - MIRROR[0]) <= 1 && z >= MIRROR[1] && z <= ORB[1];
        if (lane) return floorAt(u);
        double heap = 1.7 * GordoHomes.noise(0x57A1L, u / 6.5, 0.5, z / 6.5) + 0.32 * Math.max(0, off - 5);
        return floorAt(u) + (int) Math.clamp(heap, 0, 3);
    }

    /** What must stay open whatever stone lies there. */
    private boolean clear(int u, int y, int z) {
        if (Math.hypot(u, z + 0.5 - HOLE_Z) < SHAFT + 0.9 && y > PIT - 3) return true;
        double off = Math.abs(z + 0.5 - middle(u));
        int f = floorAt(u);
        if (u >= 12 && u < 144) {
            if (off < 2.8 && y > f && y <= f + 5) return true;
            if (u >= 78 && u <= 110 && off < 6.5 && y > f && y <= f + 6) return true;
        }
        if (y > FLOOR && y <= FLOOR + 5) {
            if (u >= LAMP[0] - 3 && u <= MIRROR[0] + 3 && Math.abs(z - LAMP[1]) <= 3) return true;
            if (Math.abs(u - MIRROR[0]) <= 3 && z >= MIRROR[1] - 3 && z <= ORB[1] + 3) return true;
        }
        for (int[] s : SLABS) if (u >= s[0] - 1 && u <= s[1] && z >= s[2] && z <= s[3] && y > s[4] - 1 && y <= s[4] + 6) return true;
        return u >= PORTAL_U - 3 && u <= PORTAL_U + 5 && Math.abs(z - PORTAL_Z) <= 9 && y > PORTAL_FLOOR && y <= PORTAL_FLOOR + 15;
    }

    private void carve() {
        for (int x = 3; x < SX - 3; x++) for (int y = VOID - 2; y < D - 4; y++) for (int z = 3; z < SZ - 3; z++) {
            int u = UX - x;
            double rough = GordoHomes.rough(0x57A3L, x, y, z, 5.0), slow = GordoHomes.rough(0x57A4L, x, y * 0.6, z, 9.0);
            boolean open = false;
            int low = ground(u, z);
            if (u <= 34 && y > low) {   // the pit: a high round cave, narrowing upward to the hole
                double du = Math.abs(u - 5) / (22 + 1.5 * slow), dz = Math.abs(z + 0.5 - 28) / (17.5 + 1.5 * slow), dy = Math.max(0, y - PIT - 3) / 34.0;
                open = Math.pow(du, 2.6) + Math.pow(dz, 2.6) + Math.pow(dy, 2.2) < 1 - 0.2 * rough;
            }
            if (!open && u >= 14 && u < 146 && y > low) {   // on along the way: ovals on their floor
                double dz = Math.abs(z + 0.5 - middle(u)) / (lerp(HALF, u) + 1.3 * slow), dy = (y - floorAt(u) - 0.5) / (lerp(HIGH, u) + 0.9 * slow);
                open = Math.pow(dz, 2.7) + Math.pow(Math.max(0, dy), 2.5) < 1 - 0.2 * rough;
            }
            if (!open && u >= 68 && u <= 112 && y > low) {   // the hall inside its round arches
                double r = Math.hypot(z + 0.5 - 40, y - 27.5), end = Math.min(u - 67, 113 - u) / 4.0;
                open = r < Math.min(1, 0.5 + 0.5 * end) * (u < 100 ? 14.5 : 13 + 2.5 * rough);
            }
            if (!open && u >= 143 && u < 206) {   // the portal's hall: from the void up to the pale arches' crowns
                double side = z + 0.5 < 58.5 ? 58.5 - (z + 0.5) : z + 0.5 - 58.5, end = Math.min(u - 141.5, 206 - u) / 5.0;
                double dy = Math.max(0, y - 23) / (17.5 + rough);
                open = y > VOID && Math.pow(side / (15.5 + 1.4 * slow), 5) + Math.pow(dy, 3) < Math.min(1, end) - 0.12 * rough;
            }
            byte s = stoneAt(x, y, z);
            boolean free = clear(u, y, z);
            if (free) open = true;
            else if (s != 0) open = false;
            if (u > 124 && y > LOW_ROOF) open = false;
            // the wall round the beam door: whole but for its round recess on either side
            if (u >= DOOR_U - 4 && u <= DOOR_U + 4) {
                double r = Math.hypot(z - DOOR_Z, y - 25);
                open = Math.abs(u - DOOR_U) > 1 && r < 7.2 && y > FLOOR;
            }
            air[x][y][z] = open;
        }
        smooth();
        // no pillar one block thin beside the way
        for (int round = 0; round < 3; round++) for (int u = 44; u < 143; u++) for (int y = FLOOR + 1; y < D - 6; y++) for (int z = 4; z < SZ - 4; z++) {
            int x = x(u), n = 0;
            if (air[x][y][z] || Math.abs(u - DOOR_U) <= 4) continue;
            for (int[] d : SIX) if (d[1] == 0 && air[x + d[0]][y][z + d[2]]) n++;
            if (n >= 3) air[x][y][z] = true;
        }
        // the pool under the hole
        for (int u = -6; u <= 6; u++) for (int z = 14; z <= 27; z++) if (Math.hypot(u, z + 0.5 - HOLE_Z) < 4.6 + 0.6 * GordoHomes.noise(0x57A5L, u / 2.0, 0.5, z / 2.0))
            for (int y = PIT + 1; y <= PIT + 3; y++) air[x(u)][y][z] = true;
        // nothing hangs in the air: what is not joined to the rock outside goes (the stones afloat are the ruins' own)
        boolean[][][] held = new boolean[SX][SY][SZ];
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{0, 0, 0});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] < 0 || c[1] < 0 || c[2] < 0 || c[0] >= SX || c[1] >= SY || c[2] >= SZ || held[c[0]][c[1]][c[2]] || air[c[0]][c[1]][c[2]]) continue;
            held[c[0]][c[1]][c[2]] = true;
            for (int[] d : SIX) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2]});
        }
        for (int x = 0; x < SX; x++) for (int y = 0; y < SY; y++) for (int z = 0; z < SZ; z++) if (!held[x][y][z]) air[x][y][z] = true;
    }

    static final int[][] SIX = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** Lone stubs and pockets out: a cell of rock or air takes its neighbours' side when most of the 26 are on it. SR2's stones stay. */
    private void smooth() {
        for (int round = 0; round < 2; round++) {
            boolean[][][] was = new boolean[SX][SY][];
            for (int x = 0; x < SX; x++) for (int y = 0; y < SY; y++) was[x][y] = air[x][y].clone();
            for (int x = 1; x < SX - 1; x++) for (int y = 1; y < D - 4; y++) for (int z = 1; z < SZ - 1; z++) {
                int n = 0;
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) if (was[x + a][y + b][z + c]) n++;
                byte s = stoneAt(x, y, z);
                boolean built = s == StrandGateStones.LILAC || s == StrandGateStones.PALE;
                if (!was[x][y][z] && n >= (built ? 21 : 17) && was[x][y - 1][z]) air[x][y][z] = true;
                else if (was[x][y][z] && n <= 9) air[x][y][z] = false;
            }
        }
    }

    boolean isAir(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < SX && y < SY && z < SZ && air[x][y][z];
    }

    /** Dark indigo rock two deep round every open cell, SR2's stones in their own colours, pink sand on the floors. */
    private void skin() {
        for (int x = 0; x < SX; x++) for (int y = 0; y < D - 2; y++) for (int z = 0; z < SZ; z++) {
            if (air[x][y][z]) {
                g.set(x, y, z, CAVE);
                continue;
            }
            boolean near = false;
            for (int a = -2; a <= 2 && !near; a++) for (int b = -2; b <= 2 && !near; b++) for (int c = -2; c <= 2 && !near; c++) near = isAir(x + a, y + b, z + c);
            if (!near) continue;
            int u = UX - x, of = 0;
            byte s = stoneAt(x, y, z);
            if (s != 0) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) if (stoneAt(x + a, y + b, z + c) == s && !isAir(x + a, y + b, z + c)) of++;
            boolean top = isAir(x, y + 1, z) || isAir(x, y + 2, z) && !isAir(x, y + 1, z);
            boolean level = y <= ground(u, z) && y >= ground(u, z) - 2 && u < 144;
            String id = ROCK;
            if (Math.abs(u - DOOR_U) <= 4 && Math.hypot(z - DOOR_Z, y - 25) < 9.6) id = LILAC;   // the round wall that the beam door stands in
            else if (s == StrandGateStones.PALE && of >= 6) id = PALE;
            else if (s == StrandGateStones.LILAC && of >= 8) id = LILAC;
            else if (s == StrandGateStones.SAND || top && level && GordoHomes.noise(0x57A6L, x / 5.0, 0.5, z / 5.0) > (u < 40 ? 0.05 : -0.45)) id = SAND;
            else if (u > 64 && u < 114 && y >= FLOOR && lilacRound(x, y, z) > 40) id = LILAC;      // no odd rock between the hall's stones
            else if (GordoHomes.rough(0x57A7L, x, y * 1.6, z, 9.0) > 0.3) id = BLUE_ROCK;
            g.set(x, y, z, id);
        }
        // whole faces of stone and whole faces of rock: a cell goes with what lies round it
        for (int round = 0; round < 3; round++) {
            java.util.List<int[]> to = new java.util.ArrayList<>();
            for (int x = 2; x < SX - 2; x++) for (int y = 2; y < D - 4; y++) for (int z = 2; z < SZ - 2; z++) {
                String id = g.idAt(x, y, z);
                boolean rock = ROCK.equals(id) || BLUE_ROCK.equals(id);
                if (!rock && !LILAC.equals(id)) continue;
                int stones = 0, rocks = 0;
                for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int c = -2; c <= 2; c++) {
                    String n = g.idAt(x + a, y + b, z + c);
                    if (LILAC.equals(n) || PALE.equals(n)) stones++;
                    else if (ROCK.equals(n) || BLUE_ROCK.equals(n)) rocks++;
                }
                if (rock ? stones > rocks : rocks > 1.6 * stones && Math.abs(UX - x - DOOR_U) > 4) to.add(new int[]{x, y, z, rock ? 1 : 0});
            }
            for (int[] c : to) g.set(c[0], c[1], c[2], c[3] == 1 ? LILAC : ROCK);
        }
        for (int u = -7; u <= 7; u++) for (int z = 12; z <= 29; z++) {
            double r = Math.hypot(u, z + 0.5 - HOLE_Z) - 0.6 * GordoHomes.noise(0x57A5L, u / 2.0, 0.5, z / 2.0);
            if (r < 5.8) for (int y = PIT - 4; y <= PIT; y++) g.set(x(u), y, z, r < 4.6 && y > PIT - 3 ? WATER : r < 5.4 ? "mcslime:ss_blue_sand" : SAND);
        }
        for (int u = 144; u < 206; u++) for (int z = 40; z < 78; z++)   // dark water lies in the void's hollows
            if (CAVE.equals(g.idAt(x(u), VOID + 1, z)) && GordoHomes.noise(0x57A8L, u / 6.0, 0.5, z / 6.0) > 0.05) g.set(x(u), VOID, z, WATER);
    }

    /** How many of the 125 cells round one are lilac stones. */
    private int lilacRound(int x, int y, int z) {
        int n = 0;
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int c = -2; c <= 2; c++) if (stoneAt(x + a, y + b, z + c) == StrandGateStones.LILAC) n++;
        return n;
    }

    /** The hole from the pit's roof up through the garden to the seal under the Gordo: a round stone shaft hung with blue leaves. */
    private void shaft() {
        for (int u = -4; u <= 4; u++) for (int z = 16; z <= 24; z++) {
            double d = Math.hypot(u, z + 0.5 - HOLE_Z);
            if (d > SHAFT + 1.2) continue;
            int x = x(u);
            // (u is a cell's edge there: the hole's middle lies between the garden's x 15 and 16, as the platform's does)
            d = Math.hypot(x + 0.5 - OX - 16, z + 0.5 - HOLE_Z);
            for (int y = PIT + 1; y <= D + 5; y++) {
                boolean in = isAir(x, y, z) && y < D - 8;
                if (d <= SHAFT) g.set(x, y, z, y >= D + 2 ? "mcslime:ss_rift_seal" : CAVE);
                else if (y == D + 5 && z < StoryStructureBuilder.RIFT_WALL_Z) g.set(x, y, z, "minecraft:calcite");
                else if (y <= D + 1 && !in) g.set(x, y, z, y < D - 1 && GordoHomes.rough(0x5B19L, x, y, z, 2.0) > 0.25 ? "mcslime:starlight_blue_leaves" : LILAC);
            }
        }
    }

    // ---- over the void

    /** How far inside a slab's worn outline the column lies at {@code down} under its top, 0 at the edge. */
    private static double inside(int[] p, int u, int z, int down) {
        double du = Math.min(u + 0.5 - p[0], p[1] + 1 - u - 0.5), dz = Math.min(z + 0.5 - p[2], p[3] + 1 - z - 0.5);
        double corner = du < 3 && dz < 3 ? 3 - Math.hypot(3 - du, 3 - dz) : Math.min(du, dz);
        return corner + 1.2 * GordoHomes.noise(0x57B1L + p[0], u / 2.6, down * 0.55, z / 2.6) - 0.75 * Math.max(0, down - 1);
    }

    /** SR2's fallen walls: great slabs with broken edges, lilac on a course of wine stone; the portal's own on its pier; a slanting buttress up out of the void. */
    private void slabs() {
        for (int[] p : SLABS) {
            boolean last = p[0] == 185;
            for (int u = p[0] - 1; u <= p[1] + 1; u++) for (int z = p[2] - 1; z <= p[3] + 1; z++) {
                boolean lane = Math.abs(z - (p[2] + p[3]) / 2) <= 2 && u >= p[0] && u <= p[1];
                for (int down = 0; down < 5; down++) {
                    if (inside(p, u, z, down) <= 0.5 && !(lane && down < 2)) continue;
                    int y = p[4] - down;
                    String at = g.idAt(x(u), y, z);
                    if (at != null && !CAVE.equals(at) && down > 0) continue;
                    g.set(x(u), y, z, down == 0 ? (last && inside(p, u, z, 0) < 1.7 ? WINE : LILAC) : down == 1 ? WINE : down < 4 ? LILAC : ROCK);
                }
            }
        }
        // piers under two of them, broken off short of the void's floor or standing on it
        for (int[] p : new int[][]{{156, 55, 3}, {172, 56, 3}, {192, 57, 4}}) for (int u = p[0]; u < p[0] + p[2]; u++) for (int z = p[1]; z < p[1] + 3; z++)
            for (int y = VOID; y < 17; y++) g.set(x(u), y, z, y == 15 || y == VOID + 1 ? WINE : LILAC);
        // the way back up for whoever falls: a fallen wall leaning on the first slab, a step a block
        for (int k = 0; k < FLOOR - VOID; k++) for (int z = 63; z <= 65; z++) {
            int u = 164 - k, top = VOID + 1 + k;
            for (int y = Math.max(VOID, top - 4); y <= top; y++) g.set(x(u), y, z, y == top ? LILAC : y == top - 1 ? WINE : LILAC);
            for (int y = top + 1; y <= top + 4; y++) if (!CAVE.equals(g.idAt(x(u), y, z))) g.set(x(u), y, z, CAVE);
        }
        for (int u = 146; u <= 151; u++) for (int z = 60; z <= 65; z++) {
            g.set(x(u), FLOOR, z, LILAC);
            if (CAVE.equals(g.idAt(x(u), FLOOR - 1, z))) g.set(x(u), FLOOR - 1, z, WINE);
            for (int y = FLOOR + 1; y <= FLOOR + 4; y++) g.set(x(u), y, z, CAVE);
        }
    }

    // ---- the pieces

    private void pieces() {
        String flag = PortalNetwork.BEAM_STARLIGHT_LABYRINTH;
        for (int[] p : new int[][]{LAMP, MIRROR, ORB}) dais(p);
        StoryStructureBuilder.beamPuzzle(g, FLOOR + 2, new int[]{x(LAMP[0]), LAMP[1]}, "west", new int[]{x(MIRROR[0]), MIRROR[1]}, "north", new int[]{x(ORB[0]), ORB[1]}, flag);
        LabyrinthGateway.beamDoor(g, x(DOOR_U), FLOOR + 1, DOOR_Z, false, flag, DOOR);
        // SR2's round-headed copper gate: a row more in the middle for its arch (the frame's stones fill the corners), and the slot it sinks into
        for (int u = DOOR_U - 2; u <= DOOR_U + 2; u++) {
            for (int z = DOOR_Z - 1; z <= DOOR_Z + 1; z++) g.set(x(u), FLOOR + 1 + DOOR, z, CAVE);
        }
        for (int z = DOOR_Z - DOOR / 2; z <= DOOR_Z + DOOR / 2; z++) g.set(x(DOOR_U), FLOOR, z, SLOT);
        var door = g.nbtAt(x(DOOR_U), FLOOR + 1, DOOR_Z);
        door.putInt("Height", DOOR + 1);
        door.putBoolean("Bronze", true);
        for (int[] c : g.cellsOf("minecraft:infested_")) if (Math.abs(UX - c[0] - DOOR_U) <= 2 && Math.abs(c[2] - DOOR_Z) <= DOOR) g.set(c[0], c[1], c[2], LILAC);
        LabyrinthGateway.arch(g, x(PORTAL_U), PORTAL_FLOOR + 1, PORTAL_Z, 1, 0, flag, StoryStructureBuilder.portalNbt("portal:labyrinth_water_overworld", flag,
                "portal:labyrinth_water_dim", "mcslime:grey_labyrinth", LabyrinthDimension.WATER_ENTRY_POS), "mcslime:labyrinth_capsule_lamp", RainbowArch.Style.STRAND_WIDE);
        g.set(x(16), PIT + 1, 25, "mcslime:treasure_pod");
        g.set(x(51), LEDGE + 1, 53, "mcslime:treasure_pod");
    }

    /** SR2's round daises (9.5 m): one course high, a worn wine rim. */
    private void dais(int[] p) {
        for (int u = p[0] - 4; u <= p[0] + 4; u++) for (int z = p[1] - 4; z <= p[1] + 4; z++) {
            double r = Math.hypot(u - p[0], z - p[1]);
            if (r > 3.4) continue;
            for (int y = FLOOR; y <= FLOOR + 1; y++) g.set(x(u), y, z, r > 2.5 ? WINE : LILAC);
            for (int y = FLOOR + 2; y <= FLOOR + 5; y++) if (!CAVE.equals(g.idAt(x(u), y, z))) g.set(x(u), y, z, CAVE);
        }
    }

    // ---- light

    /** Hidden lights: three over the floor every five blocks and higher up in the halls, then wherever a floor is still dark, so no monster spawns in here. */
    private void lights() {
        String id = "minecraft:light[level=" + LIGHT + "]";
        for (int x = 3; x < SX - 2; x += 5) for (int z = 3; z < SZ - 2; z += 5) for (int y = VOID + 1; y < D - 6; y++) {
            if (!CAVE.equals(g.idAt(x, y, z)) || open(x, y - 1, z)) continue;
            for (int up : new int[]{3, 11}) if (CAVE.equals(g.idAt(x, y + up, z))) g.set(x, y + up, z, id);
        }
        int[][][] light = new int[SX][D][SZ];
        for (int[] c : g.cellsOf("minecraft:light[")) if (c[1] < D) spread(light, c[0], c[1], c[2]);
        for (int x = 1; x < SX - 1; x++) for (int y = VOID; y < D - 5; y++) for (int z = 1; z < SZ - 1; z++) {
            if (light[x][y][z] > 0 || !CAVE.equals(g.idAt(x, y, z)) || !CAVE.equals(g.idAt(x, y + 1, z)) || open(x, y - 1, z)) continue;
            g.set(x, y + 1, z, id);
            spread(light, x, y + 1, z);
        }
    }

    private static final int LIGHT = 11;

    private boolean open(int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return id != null && (StoryStructureBuilder.isOpen(id) || id.startsWith("minecraft:light"));
    }

    private void spread(int[][][] light, int x0, int y0, int z0) {
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{x0, y0, z0, LIGHT});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] < 0 || c[1] < 0 || c[2] < 0 || c[0] >= SX || c[1] >= D || c[2] >= SZ || c[3] <= light[c[0]][c[1]][c[2]] || !open(c[0], c[1], c[2])) continue;
            light[c[0]][c[1]][c[2]] = c[3];
            for (int[] d : SIX) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2], c[3] - 1});
        }
    }
}
