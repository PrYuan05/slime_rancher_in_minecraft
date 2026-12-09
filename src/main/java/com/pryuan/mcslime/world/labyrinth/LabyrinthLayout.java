package com.pryuan.mcslime.world.labyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure, deterministic geometry of the Grey Labyrinth dimension (route A M4). No Minecraft classes, so the
 * whole place can be unit-tested: the generator only maps {@link Mat} to block states and places {@link Mech}s.
 *
 * <p>Plan (block coordinates, centre {@code (8, 8)}):
 * <ul>
 *   <li><b>Prisma Core</b>: round hall, inner radius 24 (diameter 48), floor top Y59, walls to Y95 and a dome
 *       whose crown is Y109 (about 50 high). Five Harmonizer niches at 0/72/144/216/288 degrees, five arched
 *       doors between them, a purification arena in the middle and a terrace ring (r 27-35) outside.</li>
 *   <li><b>Impossible Sky</b>: four open bridges from the terrace out along the axes, descending in 4-step
 *       flights, with 16-high portal arches overhead, inverted arches and hanging piers underneath, floating
 *       ruin fragments around them, and the observatory island (beam puzzle) off the Lava bridge.</li>
 *   <li><b>Zones</b>: Lava Depths (west), Waterworks (south), Dream Land (east) and Terrarium (north). Each has a
 *       vaulted gallery (9 wide, 14 high) from the zone edge to a 43x43, 30-high themed hub hall (the Terrarium
 *       hub is a glass dome) and two side mechanism rooms.</li>
 *   <li><b>Cloud sea</b>: lumpy, collision-free cloud blocks around Y28.</li>
 * </ul>
 */
public final class LabyrinthLayout {
    public static final int CX = 8, CZ = 8;
    public static final int HEIGHT = 256;
    public static final int CLOUD_Y = 28;
    public static final int CORE_FLOOR = 59;
    public static final int CORE_R = 24;
    public static final int CORE_WALL_TOP = 95;
    public static final int CORE_DOME = 14;
    public static final int TERRACE_R = 35;
    public static final int BRIDGE_START = 35;
    public static final int GALLERY_START = 200;
    public static final int HUB_WALL = 20;
    public static final int ROOM_V = 35;
    /** Entry and core positions, mirrored from {@code LabyrinthDimension} (checked by a GameTest). */
    public static final int[] LAVA_ENTRY = {-288, 72, 8};
    public static final int[] WATER_ENTRY = {8, 80, 288};
    public static final int[] PRISMACORE = {8, 60, 8};
    /** Niche angles (degrees, x = cos, z = sin) and the Harmonizer colour each one holds. */
    public static final int[] NICHE_ANGLES = {0, 72, 144, 216, 288};
    public static final String[] NICHE_COLORS = {"violet", "blue", "red", "gold", "emerald"};
    public static final String SKY_BEAM_GATE = "labyrinth:sky_beam_gate";
    public static final String TERRARIUM_BEAM_GATE = "labyrinth:terrarium_beam_gate";
    public static final String DREAM_SUNDIAL = "labyrinth:dream_sundial";
    public static final int DREAM_SUNDIAL_COUNT = 5;
    /** Observatory island off the Lava bridge: bridge station and floor. */
    public static final int ISLAND_U = 124;

    public enum Dir {
        NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);
        public final int dx, dz;
        Dir(int dx, int dz) { this.dx = dx; this.dz = dz; }
        public static Dir of(int dx, int dz) {
            for (Dir d : values()) if (d.dx == dx && d.dz == dz) return d;
            throw new IllegalArgumentException(dx + "," + dz);
        }
        public Dir opposite() { return of(-dx, -dz); }
        public Dir clockwise() { return of(-dz, dx); }
    }

    /** Palette. Directional stairs are listed N, E, S, W so {@link #stair} can index them. */
    public enum Mat {
        AIR, BRICK, DARK, PALE, GILDED, CRACK, BRONZE, STEEL, CLOUD,
        GLASS, GLASS_YELLOW, GLASS_BLUE, GLASS_RED, GLASS_PURPLE, GLASS_LIME,
        LIGHT, LIGHT_WARM, LIGHT_GREEN,
        WATER, FALL_WATER, LAVA, FALL_LAVA,
        MOSS, MOSS_CARPET, RAINBOW_GRASS, SHORT_GRASS, FERN, LEAVES, FLOWER_LEAVES, CHERRY, PETALS,
        AMETHYST, AMETHYST_CLUSTER, EMBER_ROCK, EMBER_DARK, BASALT, LOG,
        CHAIN, LANTERN, LANTERN_HANG, BARS_X, BARS_Z,
        STAIR_N, STAIR_E, STAIR_S, STAIR_W, STAIR_TN, STAIR_TE, STAIR_TS, STAIR_TW,
        PSTAIR_N, PSTAIR_E, PSTAIR_S, PSTAIR_W, PSTAIR_TN, PSTAIR_TE, PSTAIR_TS, PSTAIR_TW,
        SLAB, SLAB_TOP, PSLAB, PSLAB_TOP;

        /** Something you can stand on (full block, stair, slab, top of a glass pane). */
        public boolean supports() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, LAVA, FALL_LAVA, MOSS_CARPET, SHORT_GRASS, FERN, PETALS,
                     AMETHYST_CLUSTER, CHAIN, LANTERN, LANTERN_HANG -> false;
                default -> true;
            };
        }

        /** A player can stand inside it (air, plants, carpets, water, clouds). */
        public boolean passable() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, MOSS_CARPET, SHORT_GRASS, FERN, PETALS -> true;
                default -> false;
            };
        }

        /** Stops a radiant beam (mirrors {@code isSolidRender}): every full opaque block. */
        public boolean stopsBeam() {
            return supports() && !name().contains("STAIR") && !name().contains("SLAB") && !name().startsWith("GLASS")
                    && this != GLASS && this != LEAVES && this != FLOWER_LEAVES && this != CHERRY && this != BARS_X && this != BARS_Z;
        }
    }

    public static Mat stair(boolean pale, Dir facing, boolean top) {
        int base = (pale ? Mat.PSTAIR_N : Mat.STAIR_N).ordinal();
        return Mat.values()[base + (top ? 4 : 0) + facing.ordinal()];
    }

    public enum MechKind {
        LIGHT_SOURCE, PROJECTOR, ORB, PLORT_DOOR, SUNDIAL_DOOR, UNSTABLE_WALL, STABILIZING_GATE,
        TREASURE_POD, HARMONIZER, CONDUIT, CONSOLE
    }

    /**
     * A functional block placed after terrain. {@code facing}: devices and pods; for a plort door its axis is
     * {@code facing}'s axis. {@code solution}: for projectors, the facing that solves the puzzle.
     */
    public record Mech(int x, int y, int z, MechKind kind, Dir facing, String id, int count, Dir solution) {
        Mech(int x, int y, int z, MechKind kind, Dir facing, String id) { this(x, y, z, kind, facing, id, 0, null); }
    }

    public enum Zone {
        LAVA(Dir.WEST, 296, 71, 12), WATER(Dir.SOUTH, 280, 79, 0), DREAM(Dir.EAST, 288, 87, 0), TERRARIUM(Dir.NORTH, 280, 83, 0);
        public final Dir dir;
        public final int hubU, floor, roomDu;
        Zone(Dir dir, int hubU, int floor, int roomDu) { this.dir = dir; this.hubU = hubU; this.floor = floor; this.roomDu = roomDu; }
        public Frame frame() { return new Frame(CX, CZ, dir); }
        /** World (x, z) of the hub hall centre. */
        public int[] hubXZ() { Frame f = frame(); return new int[]{f.x(hubU, 0), f.z(hubU, 0)}; }
    }

    public enum RoomKind { TREASURE, BEAM, UNSTABLE_VAULT, GATE_VAULT, SUNDIAL_VAULT }

    /** A mechanism room: centre, door front (where the player stands before the door) and kind. */
    public record Room(Zone zone, RoomKind kind, int[] center, int[] doorFront) {}

    /** Local frame: u runs outward along {@code d}, v to its right-hand side ({@code (-dz, dx)}). */
    public static final class Frame {
        final int ox, oz, dx, dz, px, pz;
        public Frame(int ox, int oz, Dir d) { this.ox = ox; this.oz = oz; dx = d.dx; dz = d.dz; px = -dz; pz = dx; }
        public int x(int u, int v) { return ox + u * dx + v * px; }
        public int z(int u, int v) { return oz + u * dz + v * pz; }
        int u(int x, int z) { return (x - ox) * dx + (z - oz) * dz; }
        int v(int x, int z) { return (x - ox) * px + (z - oz) * pz; }
        Dir alongU(int sign) { return Dir.of(dx * sign, dz * sign); }
        Dir alongV(int sign) { return Dir.of(px * sign, pz * sign); }
        Mat barsU() { return dx != 0 ? Mat.BARS_X : Mat.BARS_Z; }
    }

    interface Shape { Mat at(int x, int y, int z); }
    interface LShape { Mat at(int u, int v, int y); }

    record Piece(int x0, int y0, int z0, int x1, int y1, int z1, Shape s) {}

    private final List<Piece> pieces = new ArrayList<>();
    private final List<Mech> mechs = new ArrayList<>();
    private final List<Room> rooms = new ArrayList<>();
    private final List<int[]> fragments = new ArrayList<>();

    private static volatile LabyrinthLayout instance;

    public static LabyrinthLayout get() {
        LabyrinthLayout l = instance;
        if (l == null) {
            synchronized (LabyrinthLayout.class) {
                if (instance == null) instance = new LabyrinthLayout();
                l = instance;
            }
        }
        return l;
    }

    private LabyrinthLayout() {
        cloudSea();
        core();
        for (Zone z : Zone.values()) {
            bridge(z);
            fragmentsAlong(z);
        }
        island();
        for (Zone z : Zone.values()) {
            gallery(z);
            if (z == Zone.TERRARIUM) dome(z); else hub(z);
        }
        room(Zone.LAVA, +1, RoomKind.UNSTABLE_VAULT);
        room(Zone.LAVA, -1, RoomKind.TREASURE);
        room(Zone.WATER, +1, RoomKind.GATE_VAULT);
        room(Zone.WATER, -1, RoomKind.TREASURE);
        room(Zone.DREAM, +1, RoomKind.SUNDIAL_VAULT);
        room(Zone.DREAM, -1, RoomKind.TREASURE);
        room(Zone.TERRARIUM, +1, RoomKind.BEAM);
        room(Zone.TERRARIUM, -1, RoomKind.TREASURE);
    }

    public List<Mech> mechs() { return Collections.unmodifiableList(mechs); }
    public List<Room> rooms() { return Collections.unmodifiableList(rooms); }
    public List<int[]> fragments() { return Collections.unmodifiableList(fragments); }

    // ------------------------------------------------------------------ queries

    /** Every block of chunk (cx, cz): index {@code lx + 16 * (lz + 16 * y)}, {@code null} = air. */
    public Mat[] fillChunk(int cx, int cz) {
        Mat[] out = new Mat[16 * 16 * HEIGHT];
        int bx = cx << 4, bz = cz << 4;
        for (Piece p : pieces) {
            if (p.x1 < bx || p.x0 > bx + 15 || p.z1 < bz || p.z0 > bz + 15) continue;
            int xa = Math.max(p.x0, bx), xb = Math.min(p.x1, bx + 15);
            int za = Math.max(p.z0, bz), zb = Math.min(p.z1, bz + 15);
            int ya = Math.max(p.y0, 0), yb = Math.min(p.y1, HEIGHT - 1);
            for (int y = ya; y <= yb; y++) {
                for (int z = za; z <= zb; z++) {
                    int row = 16 * ((z - bz) + 16 * y);
                    for (int x = xa; x <= xb; x++) {
                        Mat m = p.s.at(x, y, z);
                        if (m != null) out[row + (x - bx)] = m;
                    }
                }
            }
        }
        for (int i = 0; i < out.length; i++) if (out[i] == Mat.AIR) out[i] = null;
        return out;
    }

    /** One column of the layout ({@code null} = air), for base-height queries. */
    public Mat[] column(int x, int z) {
        Mat[] col = new Mat[HEIGHT];
        for (Piece p : pieces) {
            if (x < p.x0 || x > p.x1 || z < p.z0 || z > p.z1) continue;
            for (int y = Math.max(p.y0, 0); y <= Math.min(p.y1, HEIGHT - 1); y++) {
                Mat m = p.s.at(x, y, z);
                if (m != null) col[y] = m;
            }
        }
        for (int i = 0; i < col.length; i++) if (col[i] == Mat.AIR) col[i] = null;
        return col;
    }

    /** Cached random access, for tests and tools (stores one byte per block). */
    public static final class Sampler {
        private static final Mat[] MATS = Mat.values();
        private final LabyrinthLayout layout;
        private final Map<Long, byte[]> cache = new HashMap<>();
        public Sampler(LabyrinthLayout layout) { this.layout = layout; }
        public Mat at(int x, int y, int z) {
            if (y < 0 || y >= HEIGHT) return null;
            long key = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xffffffffL);
            byte[] c = cache.computeIfAbsent(key, k -> {
                Mat[] full = layout.fillChunk(x >> 4, z >> 4);
                byte[] packed = new byte[full.length];
                for (int i = 0; i < full.length; i++) packed[i] = (byte) (full[i] == null ? -1 : full[i].ordinal());
                return packed;
            });
            int v = c[(x & 15) + 16 * ((z & 15) + 16 * y)];
            return v < 0 ? null : MATS[v];
        }
        public void clear() { cache.clear(); }
    }

    // ------------------------------------------------------------------ helpers

    private void add(int x0, int y0, int z0, int x1, int y1, int z1, Shape s) {
        pieces.add(new Piece(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1), s));
    }

    private void local(Frame f, int u0, int u1, int v0, int v1, int y0, int y1, LShape s) {
        add(f.x(u0, v0), y0, f.z(u0, v0), f.x(u1, v1), y1, f.z(u1, v1), (x, y, z) -> s.at(f.u(x, z), f.v(x, z), y));
    }

    private void block(int x, int y, int z, Mat m) {
        add(x, y, z, x, y, z, (a, b, c) -> m);
    }

    static double hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    static double noise2(double x, double z, int seed) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(xi, seed, zi), b = hash(xi + 1, seed, zi), c = hash(xi, seed, zi + 1), d = hash(xi + 1, seed, zi + 1);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    /** Angle in degrees [0, 360) of (dx, dz). */
    static double angle(double dx, double dz) {
        double a = Math.toDegrees(Math.atan2(dz, dx));
        return a < 0 ? a + 360 : a;
    }

    /** Signed difference a - b folded into (-180, 180]. */
    static double angDiff(double a, double b) {
        double d = (a - b) % 360;
        if (d > 180) d -= 360;
        if (d <= -180) d += 360;
        return d;
    }

    /** Lateral distance (blocks) of a point at radius r and angle a from the ray at angle slot. */
    static double lateral(double r, double a, double slot) {
        return Math.abs(r * Math.sin(Math.toRadians(angDiff(a, slot))));
    }

    /** Nearest slot of a fan {@code start + k * step}. */
    static double nearestSlot(double a, double start, double step) {
        return start + Math.round((a - start) / step) * step;
    }

    private void mech(int x, int y, int z, MechKind k, Dir facing, String id) { mechs.add(new Mech(x, y, z, k, facing, id)); }

    // ------------------------------------------------------------------ cloud sea

    private void cloudSea() {
        add(-4096, CLOUD_Y - 1, -4096, 4096, CLOUD_Y + 2, 4096, (x, y, z) -> {
            double n = noise2(x / 15.0, z / 15.0, 1) * 0.65 + noise2(x / 5.0, z / 5.0, 2) * 0.35;
            if (n < 0.2) return null;
            int top = n > 0.74 ? CLOUD_Y + 2 : n > 0.56 ? CLOUD_Y + 1 : CLOUD_Y;
            int bottom = n > 0.62 ? CLOUD_Y - 1 : CLOUD_Y;
            return y >= bottom && y <= top ? Mat.CLOUD : null;
        });
    }

    // ------------------------------------------------------------------ Prisma Core

    private void core() {
        int R = CORE_R;
        add(CX - 38, 20, CZ - 38, CX + 38, CORE_WALL_TOP + 20, CZ + 38, (x, y, z) -> {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r > 36.5) return null;
            double a = angle(dx, dz);
            double niche = nearestSlot(a, 0, 72), door = nearestSlot(a, 36, 72), pil = nearestSlot(a, 18, 36);
            double tN = lateral(r, a, niche), tD = lateral(r, a, door), tP = lateral(r, a, pil);
            boolean frontN = Math.abs(angDiff(a, niche)) < 90, frontD = Math.abs(angDiff(a, door)) < 90;
            if (y < CORE_FLOOR) {
                // inverted bowl foundation with ribs, a bronze band and a glowing keel spike
                if (r < 3.2 && y < 33 && r <= (y - 21) / 12.0 * 3.2) return y < 24 ? Mat.LIGHT : Mat.DARK;
                if (r > 35.5) return null;
                double yb = CORE_FLOOR - 1 - 0.75 * Math.sqrt(Math.max(0, 36 * 36 - r * r));
                if (y < yb) return null;
                if (y - yb < 1.6) {
                    if (lateral(r, a, nearestSlot(a, 0, 30)) < 0.8) return Mat.PALE;
                    if (y == 46 || y == 47) return Mat.BRONZE;
                    return Mat.DARK;
                }
                return Mat.DARK;
            }
            if (y == CORE_FLOOR) {
                if (r > 35.5) return null;
                if (r > 27.5) {                    // terrace
                    if (r >= 34.5) return Mat.PALE;
                    return lateral(r, a, nearestSlot(a, 0, 15)) < 0.5 ? Mat.PALE : Mat.BRICK;
                }
                if (r >= 23 && tD <= 3.5 && frontD) return Mat.GILDED;   // door thresholds
                if (r < 1.5) return Mat.GILDED;
                if (r >= 11 && r < 12.2) return Mat.GILDED;
                if (r >= 5.6 && r < 6.6) return Mat.PALE;
                if (r < 11 && tN < 0.6 && frontN) return Mat.PALE;
                if (r >= 12.2 && r < 24 && lateral(r, a, nearestSlot(a, 0, 36)) < 0.6) return Mat.PALE;
                if (r >= 18 && r < 18.9) return Mat.PALE;
                return Mat.BRICK;
            }
            int h = y - CORE_FLOOR;
            // terrace parapet and lamp posts
            if (r >= 34.5 && r < 35.5 && h <= 5) {
                boolean gap = Math.abs(dz) <= 4.5 || Math.abs(dx) <= 4.5;
                if (gap) return null;
                boolean post = lateral(r, a, nearestSlot(a, 22.5, 45)) < 0.6;
                if (post) return h <= 3 ? Mat.STEEL : h == 4 ? Mat.LANTERN : null;
                return h == 1 ? Mat.PALE : h == 2 ? Mat.PSLAB : null;
            }
            // exterior buttresses at the pilaster angles, tapering upward
            if (r >= 27.0 && tP <= 1.0 && y <= 90) {
                double depth = 3.2 - (y - 60) / 14.0;
                if (r < 27.0 + depth) return y == 90 || y == 61 ? Mat.BRONZE : Mat.PALE;
            }
            if (y <= CORE_WALL_TOP) {
                // inside: pilasters and niche/door frames stand proud of the wall
                if (r >= 22.8 && r < 24.5 && tP <= 1.0) {
                    if (y == 91) return Mat.LIGHT_WARM;
                    return y >= 92 ? Mat.BRONZE : Mat.PALE;
                }
                if (r >= 23.0 && r < 24.5 && frontN && tN <= 4.4) {
                    if (tN > 3.0 && y <= 65) return y == 65 ? Mat.BRONZE : Mat.PALE;
                    double in = 65 + Math.sqrt(Math.max(0, 9 - tN * tN)) * 1.4, out = 65 + Math.sqrt(Math.max(0, 19.4 - tN * tN)) * 1.4;
                    if (y >= in && y <= out && y > 65) return tN < 0.6 && y >= out - 1 ? Mat.BRONZE : Mat.PALE;
                }
                if (((r >= 23.0 && r < 24.5) || (r >= 27.0 && r < 28.5)) && frontD && tD <= 4.6) {
                    if (tD > 3.5 && y <= 66) return y == 66 ? Mat.BRONZE : Mat.GILDED;
                    double in = 66 + Math.sqrt(Math.max(0, 12.25 - tD * tD)) * 1.3, out = 66 + Math.sqrt(Math.max(0, 21.2 - tD * tD)) * 1.3;
                    if (y >= in && y <= out && y > 66) return tD < 0.6 && y >= out - 1 ? Mat.BRONZE : Mat.GILDED;
                }
                if (r < 24) return null;
                if (r >= 27.5) return null;
                // openings
                if (frontD && tD <= 3.5 && y <= 66 + Math.sqrt(Math.max(0, 12.25 - tD * tD)) * 1.3) return Mat.AIR;
                if (frontN && tN <= 3.0 && r < 26.0 && y <= 65 + Math.sqrt(Math.max(0, 9 - tN * tN)) * 1.4) return Mat.AIR;
                if (frontN && tN <= 1.5 && y >= 62 && y <= 66) {
                    int k = (int) Math.round(niche / 72) % 5;
                    if (r < 26.9) return switch (NICHE_COLORS[k]) {
                        case "violet" -> Mat.GLASS_PURPLE;
                        case "blue" -> Mat.GLASS_BLUE;
                        case "red" -> Mat.GLASS_RED;
                        case "gold" -> Mat.GLASS_YELLOW;
                        default -> Mat.GLASS_LIME;
                    };
                    return Mat.LIGHT;
                }
                // round windows above every door and niche
                double slot = nearestSlot(a, 0, 36);
                double tW = lateral(r, a, slot), dW = Math.sqrt(tW * tW + (y - 82) * (y - 82));
                if (Math.abs(angDiff(a, slot)) < 90 && dW < 2.6) return Mat.AIR;
                if (Math.abs(angDiff(a, slot)) < 90 && dW < 3.6) return Mat.STEEL;
                if (r < 25) return y == 60 ? Mat.PALE : (y == 72 || y == 88) ? Mat.BRONZE : Mat.BRICK;
                if (r < 26.5) return Mat.DARK;
                if (y <= 61) return Mat.PALE;
                if (y == 78) return Mat.BRONZE;
                if (y == CORE_WALL_TOP) return Mat.STEEL;
                return Mat.BRICK;
            }
            // dome
            if (r >= 27.5) return null;
            double hin = r < R ? CORE_WALL_TOP + CORE_DOME * Math.sqrt(1 - (r / R) * (r / R)) : CORE_WALL_TOP;
            double hout = CORE_WALL_TOP + (CORE_DOME + 3) * Math.sqrt(Math.max(0, 1 - (r / 27.5) * (r / 27.5)));
            boolean rib = lateral(r, a, nearestSlot(a, 0, 36)) < 0.9;
            if (y < hin) {
                if (rib && y >= hin - 1.2 && r > 3.5) return Mat.PALE;
                // chandelier: chain, a bronze ring with four lanterns, a light at the hub
                if (dx == 0 && dz == 0 && y >= 92) return y == 92 ? Mat.LIGHT : Mat.CHAIN;
                return null;
            }
            if (y < hout) {
                if (r < 3.5) return Mat.LIGHT;
                if (rib) return Mat.PALE;
                return y >= hout - 1.2 ? Mat.DARK : Mat.BRICK;
            }
            return null;
        });
        // chandelier ring (separate so it can sit below the dome's y window)
        add(CX - 5, 88, CZ - 5, CX + 5, 91, CZ + 5, (x, y, z) -> {
            int dx = x - CX, dz = z - CZ, m = Math.max(Math.abs(dx), Math.abs(dz));
            if (y == 91) {
                if (m == 4) return Mat.BRONZE;
                if (m < 4 && (dx == 0 || dz == 0)) return Mat.STEEL;
                return null;
            }
            if (y == 90 && Math.abs(dx) == 4 && Math.abs(dz) == 4) return Mat.LANTERN_HANG;
            if (y == 90 && m == 4 && (dx == 0 || dz == 0)) return Mat.CHAIN;
            if (y == 89 && m == 4 && (dx == 0 || dz == 0)) return Mat.LANTERN_HANG;
            return null;
        });
        // niches: pedestal, Harmonizer, conduit line to the arena
        for (int k = 0; k < 5; k++) {
            double t = Math.toRadians(NICHE_ANGLES[k]);
            int px = (int) Math.round(CX + 24.6 * Math.cos(t)), pz = (int) Math.round(CZ + 24.6 * Math.sin(t));
            block(px, CORE_FLOOR + 1, pz, Mat.PALE);
            mech(px, CORE_FLOOR + 2, pz, MechKind.HARMONIZER, Dir.NORTH, NICHE_COLORS[k]);
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (double r = 13; r <= 23.5; r += 0.25) {
                int qx = (int) Math.round(CX + r * Math.cos(t)), qz = (int) Math.round(CZ + r * Math.sin(t));
                if (seen.add(((long) qx << 32) ^ (qz & 0xffffffffL))) mech(qx, CORE_FLOOR, qz, MechKind.CONDUIT, Dir.NORTH, NICHE_COLORS[k]);
            }
        }
        // the console stands on a little dais at the north edge of the arena, outside the tarr spawn square
        block(CX, CORE_FLOOR + 1, CZ - 14, Mat.PALE);
        block(CX - 1, CORE_FLOOR + 1, CZ - 14, stair(true, Dir.EAST, false));
        block(CX + 1, CORE_FLOOR + 1, CZ - 14, stair(true, Dir.WEST, false));
        mech(CX, CORE_FLOOR + 2, CZ - 14, MechKind.CONSOLE, Dir.SOUTH, "");
    }

    // ------------------------------------------------------------------ Impossible Sky bridges

    /** Surface block height of a bridge at distance u from the core; stairs are placed at that height. */
    public static int bridgeSurface(Zone zn, int u) {
        int flights = (zn.floor - CORE_FLOOR) / 4;
        if (u < 45) return CORE_FLOOR;
        int i = (u - 45) / 10, j = (u - 45) % 10;
        if (i >= flights) return zn.floor;
        return j < 4 ? CORE_FLOOR + 4 * i + j + 1 : CORE_FLOOR + 4 * (i + 1);
    }

    /**
     * True where an arch-kit gate stands over a bridge: every 32 blocks from u = 64, on a level stretch (no stair
     * flight from one block before it to its far plinth) short of the gallery, and clear of the observatory branch.
     */
    public static boolean bridgeGateAt(Zone zn, int u) {
        if (Math.floorMod(u, 32) != 0 || u < 64 || u + 6 >= GALLERY_START) return false;
        if (zn == Zone.LAVA && Math.abs(u - ISLAND_U) <= 14) return false;
        for (int k = -2; k <= 6; k++) if (bridgeStair(zn, u + k)) return false;
        return true;
    }

    static boolean bridgeStair(Zone zn, int u) {
        int flights = (zn.floor - CORE_FLOOR) / 4;
        if (u < 45) return false;
        int i = (u - 45) / 10, j = (u - 45) % 10;
        return i < flights && j < 4;
    }

    private void bridge(Zone zn) {
        Frame f = zn.frame();
        Dir up = f.alongU(1);
        local(f, BRIDGE_START, GALLERY_START, -7, 7, CORE_FLOOR - 32, zn.floor + 18, (u, v, y) -> {
            int av = Math.abs(v), H = bridgeSurface(zn, u);
            boolean st = bridgeStair(zn, u);
            boolean nearStair = st || bridgeStair(zn, u - 1) || bridgeStair(zn, u + 1) || bridgeStair(zn, u + 2);
            // (the portal arches over the bridges are arch-kit gates now: LabyrinthArch, see bridgeGateAt)
            if (av <= 3) {
                if (y == H) {
                    if (st) return stair(false, up, false);
                    if (v == 0) return Mat.PALE;
                    return Math.floorMod(u, 8) == 0 ? Mat.GILDED : Mat.BRICK;
                }
                if (y == H - 1) return Mat.STEEL;
                if (y == H - 2) return Mat.DARK;
            }
            if (av == 4) {
                if (y == H - 1 || y == H - 2) return Mat.STEEL;
                if (y == H) return st ? stair(true, up, false) : Mat.PALE;
                boolean lamp = Math.floorMod(u, 16) == 8 && !nearStair;
                if (lamp && y > H && y <= H + 3) return Mat.STEEL;
                if (lamp && y == H + 4) return Mat.LANTERN;
                if (y == H + 1 && !st) return Mat.PSLAB;
            }
            // inverted arches hanging under the deck, with piers like stalactites at the joints
            if (av <= 2 && y < H - 2) {
                int p = Math.floorMod(u, 24) - 12;
                if (Math.abs(p) == 12 || p == -12) {
                    double len = 12, k = H - 3 - y;
                    double allowed = 2.2 * (1 - k / len);
                    if (k <= len && av <= allowed) return k > len - 1.5 ? Mat.LIGHT : av == 0 ? Mat.DARK : Mat.BRICK;
                }
                double arcY = H - 3 - Math.sqrt(Math.max(0, 144 - p * p)) * 0.85;
                if (y >= arcY - 0.5 && y < arcY + 1.4) return av == 2 ? Mat.PALE : Mat.DARK;
                if (p == 0 && v == 0 && y >= arcY - 1.5 && y < arcY - 0.5) return Mat.LANTERN_HANG;
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ zone galleries

    static boolean galleryOpening(int v, int h) {
        int av = Math.abs(v);
        if (av <= 4 && h >= 1 && h <= 10) return true;
        return h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 4.5;
    }

    private void gallery(Zone zn) {
        Frame f = zn.frame();
        int end = zn == Zone.TERRARIUM ? zn.hubU - 20 : zn.hubU - 22;
        int F = zn.floor;
        local(f, GALLERY_START, end, -7, 7, F - 4, F + 17, (u, v, y) -> {
            int h = y - F, av = Math.abs(v), sv = v >= 0 ? 1 : -1;
            // entrance facade facing the bridge
            if (u <= GALLERY_START + 1 && h >= 0 && av <= 7 && h <= 16) {
                if (galleryOpening(v, h)) {
                    double d = Math.sqrt(v * v + Math.max(0, h - 10) * Math.max(0, h - 10));
                    if (u == GALLERY_START && h > 0 && ((av == 4 && h <= 10) || (h > 10 && d >= 3.6))) return Mat.GILDED;
                } else {
                    if (h == 16 || av == 7) return Mat.DARK;
                    if (v == 0 && h == 15) return Mat.BRONZE;
                    return Mat.PALE;
                }
            }
            if (h < 0) {
                int reach = 6 + Math.min(0, h + 2);
                return av <= reach ? Mat.DARK : null;
            }
            if (h == 0) {
                if (av >= 5) return av <= 6 ? Mat.DARK : null;
                if (zn == Zone.WATER && av == 3) return Mat.WATER;
                if (av == 4) return Mat.PALE;
                if (Math.floorMod(u, 6) == 0) return zn == Zone.LAVA ? Mat.EMBER_DARK : Mat.GILDED;
                if (av <= 1 && Math.floorMod(u, 6) == 3) return Mat.PALE;
                if (zn == Zone.LAVA && hash(u, 3, v) < 0.18) return Mat.BASALT;
                return Mat.BRICK;
            }
            if (av > 6) {
                if (av == 7 && h >= 1 && h <= 10 && Math.floorMod(u, 6) == 0) return h == 10 ? Mat.BRONZE : Mat.PALE;
                if (av == 7 && h == 11) return stair(true, f.alongV(-sv), true);
                return null;
            }
            boolean pilaster = Math.floorMod(u, 6) == 0;
            if (h <= 10) {
                if (av >= 5) {
                    int wo = Math.floorMod(u, 6) - 3;
                    double dw = Math.sqrt(wo * wo + (h - 6) * (h - 6));
                    if (dw < 1.6) return Mat.AIR;
                    if (dw < 2.3 && av == 5) return Mat.STEEL;
                    if (av == 5) return h == 1 ? Mat.PALE : h == 6 ? Mat.BRONZE : Mat.BRICK;
                    return Mat.DARK;
                }
                if (av == 4) {
                    if (pilaster) return h == 10 ? Mat.BRONZE : (h == 8 && Math.floorMod(u, 12) == 0) ? Mat.LIGHT_WARM : Mat.PALE;
                    if (h == 1) return stair(true, f.alongV(sv), false);
                    if (h == 10) return stair(true, f.alongV(sv), true);
                }
                // theme floor dressing along the walls
                if (av == 3 && h == 1) {
                    double r = hash(u, 7, v);
                    if (zn == Zone.DREAM) return r < 0.45 ? Mat.PETALS : r < 0.6 ? Mat.CLOUD : r < 0.64 ? Mat.AMETHYST_CLUSTER : null;
                    if (zn == Zone.TERRARIUM) return r < 0.7 ? Mat.MOSS_CARPET : r < 0.85 ? Mat.FERN : null;
                }
                if (zn == Zone.DREAM && av == 3 && h == 2 && hash(u, 7, v) >= 0.45 && hash(u, 7, v) < 0.6) return Mat.CLOUD;
                return null;
            }
            double vd = Math.sqrt(v * v + (h - 10) * (h - 10));
            if (vd < 4.5) {
                if (pilaster && vd >= 3.6) return Mat.PALE;
                if (zn == Zone.TERRARIUM && vd >= 3.8 && hash(u, h, v) < 0.35) return Mat.LEAVES;
                if (Math.floorMod(u, 12) == 6 && v == 0 && h == 13) return Mat.LANTERN_HANG;
                return null;
            }
            if (vd < 6.6) return vd >= 5.6 ? Mat.DARK : Mat.BRICK;
            return null;
        });
    }

    // ------------------------------------------------------------------ hub halls

    private void hub(Zone zn) {
        Frame f = zn.frame();
        int U = zn.hubU, F = zn.floor;
        local(f, U - 24, U + 24, -24, 24, F - 7, F + HUB_WALL + 13, (u, v, y) -> {
            int du = u - U, h = y - F, adu = Math.abs(du), av = Math.abs(v), m = Math.max(adu, av);
            if (m > 24) return null;
            if (du < 0 && adu >= 21 && av <= 7 && galleryOpening(v, h)) return Mat.AIR;
            Mat t = switch (zn) {
                case LAVA -> lavaHub(f, du, v, h, adu, av, m);
                case WATER -> waterHub(du, v, h, adu, av, m);
                case DREAM -> dreamHub(du, v, h, adu, av, m);
                default -> null;
            };
            if (t != null) return t;
            if (h < 0) {
                int reach = 24 + h;
                if (h < -6 || m > reach) return null;
                return m == reach && h == -2 ? Mat.BRONZE : Mat.DARK;
            }
            boolean uWall = adu >= av;
            int w = uWall ? v : du;
            if (m == 24) {
                // outer facade: plinth, pilasters between the round windows, upside-down stair cornice
                if (du < 0 && uWall && av <= 9) return null;   // keep the gallery mouth clear
                Dir out = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                if (h == 0) return Mat.PALE;
                if (h == HUB_WALL + 1) return stair(true, out.opposite(), true);
                boolean pil = Math.floorMod(w, 8) == 0 || (adu == 24 && av == 24);
                if (pil && h >= 1 && h <= HUB_WALL) return h == HUB_WALL ? Mat.BRONZE : h == 1 ? Mat.DARK : Mat.PALE;
                if (h == 1) return stair(false, out.opposite(), false);
                return null;
            }
            if (h == 0) {
                if (m > 23) return null;
                if (m >= 21) return Mat.PALE;
                double r = Math.sqrt(du * du + v * v);
                if (r < 1.5) return Mat.GILDED;
                if (r < 3.5) return Mat.PALE;
                if (Math.floorMod(du, 8) == 0 || Math.floorMod(v, 8) == 0) return Mat.GILDED;
                if (zn == Zone.LAVA) {
                    double q = hash(du, 1, v);
                    if (q < 0.12) return Mat.EMBER_DARK;
                    if (q < 0.2) return Mat.BASALT;
                }
                return Mat.BRICK;
            }
            if (h <= HUB_WALL) {
                if (m >= 22) {
                    if (m > 23) return null;
                    if (h >= 8 && h <= 12) {
                        int wo = Math.floorMod(w, 8) - 4;
                        double d = Math.sqrt(wo * wo + (h - 10) * (h - 10));
                        if (d < 2.2) return Mat.AIR;
                        if (d < 3.1 && m == 22) return Mat.STEEL;
                    }
                    if (m == 22) return h == 1 ? Mat.PALE : (h == 7 || h == 14) ? Mat.BRONZE : Mat.BRICK;
                    if (h == 7 || h == 14) return Mat.BRONZE;
                    return h == HUB_WALL ? Mat.STEEL : Mat.DARK;
                }
                if (m == 21) {
                    if ((adu == 21 && av == 21) || Math.floorMod(w, 8) == 0) {
                        if (h == HUB_WALL - 3) return Mat.LIGHT_WARM;
                        return h >= HUB_WALL - 1 ? Mat.BRONZE : Mat.PALE;
                    }
                    Dir toWall = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                    if (h == 1) return stair(true, toWall, false);
                    if (h == HUB_WALL) return stair(true, toWall, true);
                    return null;
                }
                if (zn != Zone.DREAM && h >= HUB_WALL - 1) {
                    if (h == HUB_WALL && m == 4) return Mat.BRONZE;
                    if (h == HUB_WALL && m < 4 && (du == 0 || v == 0)) return m == 0 ? Mat.LIGHT : Mat.STEEL;
                    if (h == HUB_WALL - 1 && adu == 4 && av == 4) return Mat.LANTERN_HANG;
                }
                return null;
            }
            if (m > 23) return null;
            if (m >= 22) return h == HUB_WALL + 1 ? Mat.PSLAB : null;
            double c = HUB_WALL + 10 * (1 - (m / 22.0) * (m / 22.0));
            boolean rib = Math.abs(adu - av) <= 0.5 || adu == 0 || av == 0;
            if (h < c) {
                if (rib && h >= c - 1 && m > 2) return Mat.PALE;
                if (zn != Zone.DREAM && du == 0 && v == 0) return Mat.CHAIN;
                return null;
            }
            if (h < c + 2.2) {
                if (m < 2.5) return Mat.LIGHT;
                if (rib) return Mat.PALE;
                return h >= c + 1.2 ? Mat.DARK : Mat.BRICK;
            }
            return null;
        });
    }

    private Mat lavaHub(Frame f, int du, int v, int h, int adu, int av, int m) {
        if (m > 21) {
            // lava fall outlets in the side walls at the river ends
            if (av >= 22 && av <= 23 && adu <= 2 && h >= 15 && h <= 17) {
                if (av == 22 && adu <= 1 && h == 16) return Mat.LAVA;
                return Mat.BRONZE;
            }
            return null;
        }
        if (adu <= 5 && av <= 3) {                         // steel bridge across the river (Ember arrival)
            if (h == 0 || h == -1) return Mat.STEEL;
            if (av == 3 && h == 1) return Math.floorMod(du, 2) == 0 ? Mat.STEEL : f.barsU();
            if (av == 3 && h == 2) return Mat.STEEL;
            if (h == -2 && av <= 1) return Mat.STEEL;
        }
        if (adu <= 1 && av == 21 && h >= 1 && h <= 16) return Mat.FALL_LAVA;
        if (adu <= 4) {
            if (h == 0) return Mat.AIR;
            if (h == -1 || h == -2) return Mat.LAVA;
            if (h == -3) return Mat.EMBER_DARK;
        }
        if (adu == 5 && h == 0) return Mat.PALE;
        if (adu == 5 && h == 1 && av > 3 && av < 21) return Mat.PSLAB;
        return null;
    }

    private Mat waterHub(int du, int v, int h, int adu, int av, int m) {
        if (du >= 22 && du <= 23 && Math.abs(av - 5) <= 2 && h >= 14 && h <= 16) {
            if (du == 22 && Math.abs(av - 5) <= 1 && h == 15) return Mat.WATER;
            return Mat.BRONZE;
        }
        if (m > 21) return null;
        // waterfalls into the far pool
        if (du == 21 && Math.abs(av - 5) <= 1 && h >= 1 && h <= 14) return Mat.FALL_WATER;
        // bronze pipes along the side walls
        double dp = Math.sqrt((av - 19) * (av - 19) + (h - 12) * (h - 12));
        if (dp <= 1.5) return Math.floorMod(du, 6) == 0 ? Mat.STEEL : Mat.BRONZE;
        if (Math.floorMod(du, 12) == 0 && av == 19 && h >= 9 && h <= 10) return Mat.STEEL;   // pipe brackets
        // the far pool
        if (du >= 17 && av <= 14) {
            if (h == 0) return Mat.WATER;
            if (h == -1) return Mat.BRONZE;
        }
        if (du == 16 && av <= 14 && h == 1 && Math.abs(av - 9) > 2) return Mat.PSLAB;
        // two raised bronze channels running from the gallery to the pool
        int tv = Math.abs(av - 9);
        if (du >= -21 && du <= 17) {
            if (tv <= 1) { if (h == 1) return Mat.WATER; if (h == 0) return Mat.BRONZE; }
            if (tv == 2 && h == 1) return Mat.BRONZE;
        }
        // fountain
        double rf = Math.sqrt((du - 8) * (du - 8) + v * v);
        if (rf < 4.5) {
            if (rf >= 3.5) return h == 1 ? Mat.PALE : null;
            if (h == 0) return Mat.WATER;
            if (h == -1) return Mat.BRONZE;
            if (rf < 1.0 && h >= 1 && h <= 4) return Mat.PALE;
            if (rf < 1.6 && h >= 1 && h <= 4) return Mat.FALL_WATER;
            if (rf < 1.6 && h == 5) return Mat.WATER;
            if (rf < 2.3 && h == 5) return Mat.BRONZE;
            if (rf < 1.0 && h == 6) return Mat.BRONZE;
        }
        return null;
    }

    /** Dream Land stepping stones: (du, v, h) of each 2x2 stone, spiralling up to the sky disc. */
    static final int[][] DREAM_STONES = dreamStones();

    private static int[][] dreamStones() {
        int[][] s = new int[18][];
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(200 + k * 22.5);
            s[k] = new int[]{(int) Math.round(10 * Math.cos(a)), (int) Math.round(10 * Math.sin(a)), 2 + k};
        }
        double a = Math.toRadians(200 + 15 * 22.5);
        s[16] = new int[]{(int) Math.round(7.2 * Math.cos(a + 0.35)), (int) Math.round(7.2 * Math.sin(a + 0.35)), 18};
        s[17] = new int[]{(int) Math.round(5.6 * Math.cos(a + 0.9)), (int) Math.round(5.6 * Math.sin(a + 0.9)), 18};
        return s;
    }

    private Mat dreamHub(int du, int v, int h, int adu, int av, int m) {
        if (m > 21) return null;
        double r = Math.sqrt(du * du + v * v);
        // the sky disc, with a treasure pod on top
        if (r <= 4.5 && h == 18) return r > 3.5 ? Mat.GILDED : Mat.PALE;
        if (r <= 3.2 && h == 17) return Mat.BRICK;
        if (r <= 2.0 && h == 16) return Mat.BRICK;
        if (r < 1.0 && h == 15) return Mat.LIGHT;
        for (int k = 0; k < DREAM_STONES.length; k++) {
            int[] s = DREAM_STONES[k];
            if (du >= s[0] && du <= s[0] + 1 && v >= s[1] && v <= s[1] + 1) {
                if (h == s[2]) return Mat.PALE;
                if (h == s[2] - 1) return k % 3 == 0 ? Mat.LIGHT : Mat.BRICK;
            }
        }
        if (h == 0) {
            double n = noise2(du / 5.0, v / 5.0, 7);
            if (m < 21 && n > 0.58) return Mat.PALE;
            return null;
        }
        if (h >= 1 && h <= 3) {
            boolean walk = (av <= 3 && du <= 0) || adu <= 2 || r < 5.5;
            if (walk) return null;
            double n = noise2(du / 5.0, v / 5.0, 7);
            if (n > 0.58 && h <= 1 + (int) ((n - 0.58) * 12)) return Mat.CLOUD;
            int cx = Math.floorDiv(du, 7), cz = Math.floorDiv(v, 7);
            if (hash(cx, 11, cz) < 0.55 && (r < 7.5 || r > 12.5)) {
                double bx = cx * 7 + 3.5, bz = cz * 7 + 3.5;
                double d = Math.sqrt((du - bx) * (du - bx) + (v - bz) * (v - bz) + (h - 2) * (h - 2) * 1.6);
                if (d < 1.9) return Mat.CHERRY;
            }
            if (h == 1 && n > 0.40) return hash(du, 5, v) < 0.6 ? Mat.PETALS : null;
            if (h == 1 && hash(du, 9, v) < 0.035) return Mat.AMETHYST_CLUSTER;
        }
        // amethyst-crowned pilaster bases
        if (m == 21 && h == 1 && Math.floorMod(adu >= av ? v : du, 8) == 4) return Mat.AMETHYST;
        return null;
    }

    // ------------------------------------------------------------------ Terrarium glass dome

    /** The Terrarium dome is 23 wide in radius but about 30 high: heights are squashed by this factor. */
    static final double DOME_SQUASH = 23.0 / 30.0;

    private void dome(Zone zn) {
        Frame f = zn.frame();
        int U = zn.hubU, F = zn.floor;
        local(f, U - 27, U + 27, -27, 27, F - 6, F + 34, (u, v, y) -> {
            int du = u - U, h = y - F;
            double rr = Math.sqrt(du * du + v * v);
            if (rr > 26.5) return null;
            if (du < 0 && du >= -27 && Math.abs(v) <= 7 && galleryOpening(v, h) && rr > 17) return Mat.AIR;
            if (h < 0) {
                double reach = 25 + h * 1.2;
                if (rr > reach) return null;
                return h == -2 && rr > reach - 1 ? Mat.BRONZE : Mat.DARK;
            }
            double a = angle(du, v);
            if (h == 0) {
                if (rr > 25) return null;
                if (rr >= 23) return Mat.PALE;
                if (Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6)) return rr < 1.5 ? Mat.GILDED : Mat.PALE;
                return hash(du, 2, v) < 0.35 ? Mat.MOSS : Mat.RAINBOW_GRASS;
            }
            // stone base ring
            if (h <= 4 && rr >= 23 && rr < 25) return h == 4 || h == 1 ? Mat.PALE : Mat.BRICK;
            double hs = h * DOME_SQUASH, s = Math.sqrt(rr * rr + hs * hs);
            if (h > 4 && s >= 23 && s < 24.5) {
                double el = Math.toDegrees(Math.asin(Math.min(1, hs / s)));
                boolean meridian = lateral(rr, a, nearestSlot(a, 0, 30)) < 0.7;
                boolean parallel = Math.abs(el - 30) * Math.PI / 180 * s < 0.7 || Math.abs(el - 60) * Math.PI / 180 * s < 0.7;
                if (hs >= 22.5) return hs >= 23.2 ? Mat.LIGHT_GREEN : Mat.STEEL;
                if (meridian && parallel) return Mat.LIGHT_GREEN;
                if (meridian || parallel) return Mat.STEEL;
                double n = noise2(a / 9.0, h / 4.0, 21);
                if (n > 0.42 + h / 55.0) return hash(du, h, v) < 0.3 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                return Mat.GLASS;
            }
            if (h > 2 && s >= 24.5 && s < 25.6) {
                double n = noise2(a / 9.0, h / 4.0, 21);
                if (n > 0.58 + h / 45.0) return Mat.LEAVES;
            }
            if (s >= 23) return null;
            // central tree
            if (du >= -1 && du <= 0 && v >= -1 && v <= 0 && h <= 17) return Mat.LOG;
            double ct = Math.sqrt(du * du + v * v + (h - 19) * (h - 19) * 1.8);
            if (ct < 8 + 1.2 * noise2(du / 3.0 + h, v / 3.0, 23)) return hash(du, h, v) < 0.22 ? Mat.FLOWER_LEAVES : hash(du, h + 1, v) < 0.04 ? Mat.LIGHT_GREEN : Mat.LEAVES;
            if (h == 1 && rr < 3 && rr > 1.2 && hash(du, 4, v) < 0.5) return Mat.LOG;
            boolean path = Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6);
            if (!path && h >= 1 && h <= 3) {
                int cx = Math.floorDiv(du, 6), cz = Math.floorDiv(v, 6);
                if (hash(cx, 31, cz) < 0.6) {
                    double bx = cx * 6 + 3, bz = cz * 6 + 3;
                    double d = Math.sqrt((du - bx) * (du - bx) + (v - bz) * (v - bz) + (h - 1.5) * (h - 1.5) * 1.5);
                    if (d < 1.8) return hash(du, h, v) < 0.25 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                }
                if (h == 1) {
                    double q = hash(du, 8, v);
                    if (q < 0.30) return Mat.SHORT_GRASS;
                    if (q < 0.40) return Mat.FERN;
                }
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ mechanism rooms

    private void room(Zone zn, int side, RoomKind kind) {
        int uc = zn.hubU + zn.roomDu;
        roomAt(zn, zn.frame(), uc, side, zn.floor, kind);
    }

    private void roomAt(Zone zn, Frame f, int uc, int side, int F, RoomKind kind) {
        int vMin = side > 0 ? ROOM_V - 15 : -(ROOM_V + 13), vMax = side > 0 ? ROOM_V + 13 : -(ROOM_V - 15);
        Dir toBack = f.alongV(side);
        local(f, uc - 9, uc + 9, vMin, vMax, F - 4, F + 12, (u, v, y) -> {
            int p = u - uc, q = side * v - ROOM_V, h = y - F, ap = Math.abs(p), aq = Math.abs(q);
            // passage from the hub (or bridge) into the room
            if (q >= -15 && q <= -9 && ap <= 3) {
                if ((ap <= 1 && h >= 1 && h <= 4) || (ap == 0 && h == 5)) return Mat.AIR;
                if (h == 0 && ap <= 1) return Mat.PALE;
                if (q == -13 && ((ap == 2 && h >= 1 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 ? Mat.BRONZE : Mat.GILDED;
                if (q >= -11) {
                    if (h >= 0 && h <= 6 && ap >= 2) return ap == 2 ? (h == 0 ? Mat.PALE : Mat.BRICK) : Mat.DARK;
                    if (h == 6 || h == 7) return h == 6 ? Mat.BRICK : Mat.DARK;
                    if (h == -1) return Mat.DARK;
                }
                return null;
            }
            boolean alcove = kind == RoomKind.BEAM && q >= 7 && q <= 12 && ap <= 3;
            if (alcove && q >= 9) {
                if (h == 0) return ap <= 2 && q <= 11 ? Mat.GILDED : Mat.DARK;
                if (h < 0) return h >= -2 ? Mat.DARK : null;
                if (ap <= 2 && q <= 11 && h <= 5) return null;
                if (h == 6 && ap <= 2 && q <= 11) return ap == 0 && q == 10 ? Mat.LIGHT : Mat.BRICK;
                if (h <= 7) return ap == 3 || q == 12 ? Mat.DARK : Mat.BRICK;
                return null;
            }
            if ((ap == 9 && aq <= 9) || (aq == 9 && ap <= 9)) {
                if (q == -9 && ap <= 3) return null;           // passage
                if (alcove) return null;
                if (h < 0 || h > 11) return null;
                Dir in = ap == 9 && aq != 9 ? f.alongU(p > 0 ? -1 : 1) : f.alongV(-side * (q > 0 ? 1 : -1));
                if (h == 11) return ap == 9 && aq == 9 ? Mat.BRONZE : stair(true, in, true);
                int along = ap == 9 ? q : p;
                boolean pil = (ap == 9 && aq == 9) || Math.floorMod(along, 4) == 0;
                if (pil) return h == 0 ? Mat.DARK : h == 10 ? Mat.BRONZE : Mat.PALE;
                if (h == 0) return Mat.PALE;
                if (h == 1) return stair(false, in, false);
                return null;
            }
            if (ap > 8 || q < -8 || q > 8) return null;
            if (h == 12) return (ap == 8 || aq == 8) ? Mat.PSLAB : null;
            if (h < 0) return h >= -3 && ap <= 8 + h && aq <= 8 + h ? Mat.DARK : null;
            boolean wall = ap >= 7 || aq >= 7;
            if (h == 0) {
                if (wall) return Mat.DARK;
                if (ap == 6 || aq == 6) return Mat.GILDED;
                Mat floor = (p + q) % 2 == 0 ? Mat.PALE : Mat.BRICK;
                if (zn == Zone.LAVA && (p + q) % 2 != 0) floor = Mat.EMBER_DARK;
                if (zn == Zone.TERRARIUM && kind == RoomKind.TREASURE && (p + q) % 2 != 0) floor = Mat.MOSS;
                if (zn == Zone.WATER && kind == RoomKind.TREASURE && Math.max(ap, Math.abs(q - 1)) == 5 && ap > 1) floor = Mat.WATER;
                return floor;
            }
            if (h == 11) return (ap == 8 || aq == 8) ? Mat.STEEL : Mat.DARK;
            if (h == 10) {
                if (wall) return Mat.DARK;
                if (Math.floorMod(p, 4) == 0 && Math.floorMod(q, 4) == 0 && ap <= 4 && aq <= 4) return Mat.LIGHT;
                return (Math.floorMod(p, 4) == 0 || Math.floorMod(q, 4) == 0) ? Mat.PALE : Mat.BRICK;
            }
            if (h > 11) return null;
            if (wall) {
                // door in the near wall
                if (q <= -7 && ((ap <= 1 && h <= 4) || (ap == 0 && h == 5))) return Mat.AIR;
                if (q == -7 && ((ap == 2 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 && h == 6 ? Mat.BRONZE : Mat.GILDED;
                if (alcove && q <= 8 && ap <= 1 && h <= 3) return Mat.AIR;
                if (alcove && q == 7 && ((ap == 2 && h <= 4) || (ap <= 1 && h == 4))) return Mat.GILDED;
                if (ap == 7 || aq == 7) return h == 1 ? Mat.PALE : h == 5 ? Mat.BRONZE : Mat.BRICK;
                return Mat.DARK;
            }
            if (ap == 6 && aq == 6) return h == 5 ? Mat.BRONZE : Mat.PALE;
            if (ap == 6 || aq == 6) {
                if (q == -6 && ap <= 1) return null;
                if (alcove && q == 6 && ap <= 1 && h <= 3) return null;
                Dir toWall = aq == 6 ? f.alongV(side * (q > 0 ? 1 : -1)) : f.alongU(p > 0 ? 1 : -1);
                if (h == 1) return stair(true, toWall, false);
                if (h == 9) return stair(true, toWall, true);
            }
            // contents
            switch (kind) {
                case BEAM -> {
                    if (h == 1 && ((ap == 5 && q == -3) || (ap == 5 && q == 4))) return Mat.PALE;
                }
                default -> {
                    if (h == 1 && ((p == 0 && q == 2) || (ap == 4 && q == 3))) return Mat.PALE;
                    if (zn == Zone.DREAM && h <= 2 && ap >= 4 && ap <= 5 && aq >= 4 && aq <= 5 && q < 3) return Mat.CLOUD;
                    if (zn == Zone.TERRARIUM && h <= 2 && ap == 5 && aq == 5) return Mat.LEAVES;
                    if (zn == Zone.LAVA && h <= 3 && ap == 5 && q == -4) return h == 3 ? Mat.LIGHT_WARM : Mat.BASALT;
                }
            }
            return null;
        });
        // mechanisms
        java.util.function.BiFunction<Integer, Integer, int[]> at = (p, q) -> new int[]{f.x(uc + p, side * (q + ROOM_V)), f.z(uc + p, side * (q + ROOM_V))};
        Dir towardDoor = toBack.opposite();
        Dir plusP = f.alongU(1);
        int[] c = at.apply(0, 0), front = at.apply(0, -11);
        rooms.add(new Room(zn, kind, new int[]{c[0], F + 1, c[1]}, new int[]{front[0], F + 1, front[1]}));
        switch (kind) {
            case BEAM -> {
                String gate = zn == null ? SKY_BEAM_GATE : TERRARIUM_BEAM_GATE;
                int[] s = at.apply(-5, -3), p1 = at.apply(5, -3), p2 = at.apply(5, 4), o = at.apply(-5, 4);
                mech(s[0], F + 2, s[1], MechKind.LIGHT_SOURCE, plusP, gate);
                mechs.add(new Mech(p1[0], F + 2, p1[1], MechKind.PROJECTOR, towardDoor, gate, 0, toBack));
                mechs.add(new Mech(p2[0], F + 2, p2[1], MechKind.PROJECTOR, plusP, gate, 0, plusP.opposite()));
                mech(o[0], F + 2, o[1], MechKind.ORB, Dir.NORTH, gate);
                Dir axis = plusP;   // the door plane runs along p
                for (int q = 7; q <= 8; q++) for (int p = -1; p <= 1; p++) for (int h = 1; h <= 3; h++) {
                    int[] d = at.apply(p, q);
                    mech(d[0], F + h, d[1], MechKind.PLORT_DOOR, axis, gate);
                }
                int[] pod = at.apply(0, 10);
                mech(pod[0], F + 1, pod[1], MechKind.TREASURE_POD, towardDoor, "");
            }
            default -> {
                int[] a = at.apply(0, 2), b = at.apply(-4, 3), d = at.apply(4, 3);
                for (int[] pp : new int[][]{a, b, d}) mech(pp[0], F + 2, pp[1], MechKind.TREASURE_POD, towardDoor, "");
                MechKind fill = switch (kind) {
                    case UNSTABLE_VAULT -> MechKind.UNSTABLE_WALL;
                    case GATE_VAULT -> MechKind.STABILIZING_GATE;
                    case SUNDIAL_VAULT -> MechKind.SUNDIAL_DOOR;
                    default -> null;
                };
                if (fill != null) {
                    int qMin = fill == MechKind.UNSTABLE_WALL ? -8 : -7;
                    for (int q = qMin; q <= -7; q++) for (int p = -1; p <= 1; p++) for (int h = 1; h <= 5; h++) {
                        if (h == 5 && p != 0) continue;
                        int[] dd = at.apply(p, q);
                        String id = fill == MechKind.SUNDIAL_DOOR ? DREAM_SUNDIAL : "";
                        mechs.add(new Mech(dd[0], F + h, dd[1], fill, plusP, id, fill == MechKind.SUNDIAL_DOOR ? DREAM_SUNDIAL_COUNT : 0, null));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ observatory island (Impossible Sky beam puzzle)

    private void island() {
        Zone zn = Zone.LAVA;
        Frame f = zn.frame();
        int F = zn.floor, U = ISLAND_U, V = ROOM_V;
        // branch bridge from the Lava bridge to the island
        local(f, U - 4, U + 4, 4, 21, F - 14, F + 5, (u, v, y) -> {
            int du = u - U, adu = Math.abs(du), h = y - F;
            if (adu <= 2) {
                if (h == 0) return du == 0 ? Mat.PALE : Mat.BRICK;
                if (h == -1) return Mat.STEEL;
                if (h >= 1 && h <= 4) return Mat.AIR;
            }
            if (adu == 3) {
                if (h == 0) return Mat.PALE;
                if (h == -1) return Mat.STEEL;
                if (h == 1) return v == 12 ? Mat.STEEL : Mat.PSLAB;
                if (v == 12 && h >= 2 && h <= 3) return h == 3 ? Mat.LANTERN : Mat.STEEL;
            }
            if (adu <= 2 && h < -1) {
                int p = v - 12;
                double arcY = -2 - Math.sqrt(Math.max(0, 64 - p * p)) * 0.9;
                if (h >= arcY - 0.5 && h < arcY + 1.4) return adu == 2 ? Mat.PALE : Mat.DARK;
            }
            return null;
        });
        // floating rock
        local(f, U - 24, U + 24, V - 24, V + 24, F - 34, F + 9, (u, v, y) -> {
            int du = u - U, dv = v - V, h = y - F;
            double rr = Math.sqrt(du * du + dv * dv);
            if (h > 0) {
                // a ring of ruined columns around the room
                double a = angle(du, dv);
                if (rr >= 18.5 && rr < 20.5 && lateral(rr, a, nearestSlot(a, 15, 30)) < 1.0) {
                    int top = 3 + (int) (hash((int) nearestSlot(a, 15, 30), 5, 1) * 5);
                    if (h <= top) return h == top ? Mat.BRONZE : Mat.PALE;
                }
                return null;
            }
            double depth = -h;
            double allowed = 21 * Math.pow(Math.max(0, 1 - depth / 32.0), 0.8) + 2.2 * (noise2(du / 6.0, dv / 6.0 + h / 5.0, 31) - 0.5);
            if (rr > allowed) return null;
            if (h == 0) return rr > allowed - 1.5 ? Mat.PALE : hash(du, 0, dv) < 0.4 ? Mat.MOSS : Mat.RAINBOW_GRASS;
            if (depth > 29) return Mat.LIGHT;
            if (rr > allowed - 1.2 && Math.floorMod(h, 7) == 3) return Mat.BRONZE;
            return depth < 3 ? Mat.BRICK : Mat.DARK;
        });
        roomAt(null, f, U, +1, F, RoomKind.BEAM);
    }

    // ------------------------------------------------------------------ floating fragments

    private void fragmentsAlong(Zone zn) {
        Frame f = zn.frame();
        for (int k = 0; k < 9; k++) {
            int u = 52 + k * 17 + (int) (hash(k, 1, zn.ordinal()) * 8);
            int side = hash(k, 2, zn.ordinal()) < 0.5 ? -1 : 1;
            int v = side * (18 + (int) (hash(k, 3, zn.ordinal()) * 40));
            int y = 40 + (int) (hash(k, 4, zn.ordinal()) * 62);
            int size = 3 + (int) (hash(k, 5, zn.ordinal()) * 6);
            int x = f.x(u, v), z = f.z(u, v);
            // keep clear of the observatory island and of the neighbouring bridges
            Frame lava = Zone.LAVA.frame();
            int ix = lava.x(ISLAND_U, ROOM_V), iz = lava.z(ISLAND_U, ROOM_V);
            if (Math.hypot(x - ix, z - iz) < 34) continue;
            if (Math.abs(x - CX) < 14 + size || Math.abs(z - CZ) < 14 + size) continue;
            if (Math.hypot(x - CX, z - CZ) < 48) continue;
            fragment(x, y, z, size, hash(k, 6, zn.ordinal()) < 0.45);
        }
    }

    private void fragment(int cx, int cy, int cz, int size, boolean archOnTop) {
        fragments.add(new int[]{cx, cy, cz, size, archOnTop ? 1 : 0});
        int R = size;
        boolean alongX = hash(cx, cy, cz) < 0.5;
        add(cx - R - 2, cy - (int) (R * 1.8) - 2, cz - R - 2, cx + R + 2, cy + 2 * R + 3, cz + R + 2, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, h = y - cy;
            double rr = Math.sqrt(dx * dx + dz * dz);
            if (h > 0) {
                if (archOnTop) {
                    // an inverted (U-shaped) arch standing on the fragment
                    int along = alongX ? dx : dz, across = alongX ? dz : dx;
                    if (Math.abs(across) <= 0) {
                        double ay = cy + R + 1.0, d = Math.sqrt(along * along + (y - ay) * (y - ay));
                        if (y <= ay + R * 0.6 && d >= R - 0.6 && d < R + 0.8 && y >= cy + 1) return d > R + 0.2 ? Mat.PALE : Mat.BRICK;
                    }
                } else if (rr < R * 0.5 && h <= 2 + (int) (hash(cx, 9, cz) * 3) && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    return Mat.PALE;   // stump of a column
                }
                return null;
            }
            double depth = -h;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / (R * 1.8)), 0.75) + 1.4 * (noise2(x / 4.0, z / 4.0 + y / 3.0, 41) - 0.5);
            if (rr > allowed) return null;
            if (h == 0) return hash(x, 0, z) < 0.35 ? Mat.MOSS : Mat.PALE;
            if (depth > R * 1.8 - 1.5) return Mat.LIGHT;
            return depth < 2 ? Mat.BRICK : Mat.DARK;
        });
    }

    // ------------------------------------------------------------------ zone heights (kept for older callers)

    /** Walking floor block height of the zone that owns chunk (cx, cz), or -1 for Impossible Sky. */
    public static int zoneFloorY(int cx, int cz) {
        if (Math.abs(cx) <= 5 && Math.abs(cz) <= 5) return CORE_FLOOR;
        if (cx >= -10 && cx <= 10 && cz >= 13 && cz <= 32) return Zone.WATER.floor;
        if (cx >= -32 && cx <= -13 && cz >= -10 && cz <= 10) return Zone.LAVA.floor;
        if (cx >= 13 && cx <= 32 && cz >= -10 && cz <= 10) return Zone.DREAM.floor;
        if (cx >= -10 && cx <= 10 && cz >= -32 && cz <= -13) return Zone.TERRARIUM.floor;
        return -1;
    }
}
