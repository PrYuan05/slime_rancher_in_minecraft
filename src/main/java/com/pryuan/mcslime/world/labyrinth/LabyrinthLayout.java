package com.pryuan.mcslime.world.labyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, deterministic geometry of the Grey Labyrinth dimension. No Minecraft classes, so the whole place can be
 * unit-tested: the generator only maps {@link Mat} to block states and places {@link Mech}s.
 *
 * <p>L1 skeleton of docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md (layout.png): the six {@link LabyrinthZone}s in
 * their SR2 places, built from room modules (zone x module): {@link #hall halls}, {@link #corridor corridors},
 * {@link #bridge bridges}, {@link #island islands}, {@link #landing landings}, {@link #gateWall gate walls}, vault
 * rooms and beam puzzles. Every module takes its materials from the zone's {@link ZonePalette}. The modules register
 * {@link Mech}s (puzzle blocks, doors, statues, pods) and {@link SpawnAnchor}s (where L2 spawns slimes).
 *
 * <p>Routes (block coordinates; floor = block the player stands on):
 * <ul>
 *   <li>1 Ember gate -> Lava arrival hall (300, 71, 240) -> corridor north down to the Lava hub (300, 61, 40) ->
 *       Rock / Boom statue door -> corridor west up to Y80 -> 3: bridge west to the Sky plaza.</li>
 *   <li>2 Starlight rift -> Waterworks arrival hall (-140, 79, 450) -> corridor north to the Waterworks hub
 *       (-140, 75, 265) -> Angler / Puddle / Tabby statue door -> corridor east, junction, corridor north to the
 *       gatehouse (-10, 79, 175) -> 4: bridge north to the Sky plaza.</li>
 *   <li>Impossible Sky: the plaza island (0, 80, 20). 7: bridge north down to the Prisma Core terrace (core at
 *       (0, 59, -215)). 5: bridge west to the Dream gate landing (2-projector beam door) and Dream Land's central
 *       island; 4-projector doors to the north and west islands. 6: from the west island a bridge and a corridor
 *       behind a Shadow plort door back to the Waterworks hub. 8: a branch off bridge 3 to the four-pipe building
 *       (3-projector door) and on to the Terrarium dome.</li>
 *   <li>Cloud sea: collision-free cloud blocks Y26-30 everywhere.</li>
 * </ul>
 */
public final class LabyrinthLayout {
    /** Prisma Core centre (the round hall, moved north to its SR2 place). */
    public static final int CX = 0, CZ = -215;
    public static final int HEIGHT = 256;
    public static final int CLOUD_Y = 28;
    public static final int CLOUD_MIN = 26, CLOUD_MAX = 30;
    public static final int CORE_FLOOR = 59;
    public static final int CORE_R = 24;
    public static final int CORE_WALL_TOP = 95;
    public static final int CORE_DOME = 14;
    public static final int TERRACE_R = 35;
    public static final int ROOM_V = 35;
    /** Entry and core positions, mirrored from {@code LabyrinthDimension} (checked by a GameTest). */
    public static final int[] LAVA_ENTRY = {300, 72, 240};
    public static final int[] WATER_ENTRY = {-140, 80, 450};
    public static final int[] PRISMACORE = {CX, 60, CZ};
    /** The Sky plaza island at the middle of everything. */
    public static final int[] SKY_PLAZA = {0, 81, 20};
    /** Niche angles (degrees, x = cos, z = sin) and the Harmonizer colour each one holds. */
    public static final int[] NICHE_ANGLES = {0, 72, 144, 216, 288};
    public static final String[] NICHE_COLORS = {"violet", "blue", "red", "gold", "emerald"};
    /** 5: the 2-projector beam door between the Impossible Sky and Dream Land's central island. */
    public static final String SKY_BEAM_GATE = "labyrinth:sky_beam_gate";
    /** 8: the 3-projector beam door of the four-pipe building on the way to the Terrarium. */
    public static final String TERRARIUM_BEAM_GATE = "labyrinth:terrarium_beam_gate";
    /** Dream Land's 4-projector doors to its north and west sub-zones. */
    public static final String DREAM_NORTH_GATE = "labyrinth:dream_north_gate";
    public static final String DREAM_WEST_GATE = "labyrinth:dream_west_gate";
    /** 3 and 4: the statue doors that open the zones' shortcuts to the Impossible Sky. */
    public static final String LAVA_STATUE_GATE = "labyrinth:lava_sky_shortcut";
    public static final String WATER_STATUE_GATE = "labyrinth:water_sky_shortcut";
    /** 6: the Shadow plort door on Dream Land west's shortcut back to the Waterworks. */
    public static final String DREAM_SUNDIAL = "labyrinth:dream_sundial";
    public static final int DREAM_SUNDIAL_COUNT = 30;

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

    /** Palette. Directional stairs are listed N, E, S, W so {@link #stair} can index them. New entries go at the end. */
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
        SLAB, SLAB_TOP, PSLAB, PSLAB_TOP,
        // L1 zone palettes (vanilla stand-ins until L3's labyrinth bricks)
        NETHER_BRICK, MAGMA, PURPUR, CALCITE, QUARTZ, MOSSY_BRICK, PRISMARINE, DARK_PRISMARINE, SEA_LANTERN,
        // L1 vegetation (vanilla / existing stand-ins until L3's labyrinth plants; see ZonePalette.Flora).
        // VINE_N hangs on the block to its north, and so on.
        VINE_N, VINE_E, VINE_S, VINE_W, FLAME_GRASS, BLACK_CRYSTAL, CORAL_PINK, CORAL_FAN_PINK, ANEMONE,
        LILY_0, LILY_1, LILY_2, LILY_3, BLUE_FLOWER, PURPLE_FLOWER, CYPRESS,
        // arrival caves (environment rock, not architecture): one mid grey-purple rock and its lighter shade,
        // glow lichen on the floor (GLOW_F) and under the cave roof (GLOW_C)
        CAVE_ROCK, CAVE_ROCK_LIGHT, GLOW_F, GLOW_C,
        // L3: Dream Land's wisteria hanging under its tree crowns (TOP is the strand's first piece, under the crown),
        // the Waterworks' 3x3 giant lily pad (GLILY_n is part n: row * 3 + column, rows run south), the Lava Depths'
        // potted lava plant and the Terrarium's display cases
        WISTERIA, WISTERIA_TOP, GLILY_0, GLILY_1, GLILY_2, GLILY_3, GLILY_4, GLILY_5, GLILY_6, GLILY_7, GLILY_8,
        POTTED_LAVA, DISPLAY,
        // Dream Land's soil under its grass; the interactive bounce bloom (flings you up to a terrace), lamp bloom
        // (opens and lights up as a player nears) and warp pad (links sub-zones)
        SOIL, BOUNCE, LAMP, WARP,
        // the warp portal's upright gate (#91 round 5): its bricks (columns, door frame, lintel, crown) and the door of
        // light filling its doorway (no collision, you walk into it)
        WARP_STONE, WARP_LIGHT,
        // #93 round 8 (L1 audit, lusher zones): the Waterworks' coral out of the water on the hall floors, the
        // Terrarium's yellow and white flowers, and round azalea bushes (green and flowering) for its beds and the Lava
        // Depths' planters
        CORAL_LAND, CORAL_FAN_LAND, ANEMONE_LAND, FLOWER_YELLOW, FLOWER_WHITE, AZALEA, AZALEA_FLOWERING,
        // #93 round 9 (zone dressing): glowing blocks set into walls and floors, the Lava Depths' warm light stone by the
        // lava and its red ember shrubs, Dream Land's glowing mushrooms and glow vines, the Waterworks' sand floors
        SHROOMLIGHT, WARM_STONE, WARM_STONE_Y, EMBER_SHRUB, GLOW_SHROOM_PINK, GLOW_SHROOM_BLUE, GLOW_VINE, SAND,
        EMBER_FUNGUS, CORAL_STEM, HANG_LANTERN,
        // #103 (SR2 footage review): the Lava Depths' only foliage is warm (nether wart stands in for leaves there)
        WART;

        /** Soft vegetation: no collision to speak of, nothing to stand on. */
        public boolean plant() {
            return switch (this) {
                case VINE_N, VINE_E, VINE_S, VINE_W, FLAME_GRASS, CORAL_PINK, CORAL_FAN_PINK, ANEMONE,
                     LILY_0, LILY_1, LILY_2, LILY_3, BLUE_FLOWER, PURPLE_FLOWER, GLOW_F, GLOW_C,
                     WISTERIA, WISTERIA_TOP, GLILY_0, GLILY_1, GLILY_2, GLILY_3, GLILY_4, GLILY_5, GLILY_6, GLILY_7, GLILY_8,
                     POTTED_LAVA, BOUNCE, LAMP, WARP_LIGHT, CORAL_LAND, CORAL_FAN_LAND, ANEMONE_LAND, FLOWER_YELLOW,
                     FLOWER_WHITE, GLOW_SHROOM_PINK, GLOW_SHROOM_BLUE, GLOW_VINE, EMBER_SHRUB, EMBER_FUNGUS -> true;
                default -> false;
            };
        }

        /** Something you can stand on (full block, stair, slab, top of a glass pane). */
        public boolean supports() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, LAVA, FALL_LAVA, MOSS_CARPET, SHORT_GRASS, FERN, PETALS,
                     AMETHYST_CLUSTER, CHAIN, LANTERN, LANTERN_HANG -> false;
                default -> !plant();
            };
        }

        /** A player can stand inside it (air, plants, carpets, water, clouds). */
        public boolean passable() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, MOSS_CARPET, SHORT_GRASS, FERN, PETALS -> true;
                default -> plant();
            };
        }

        /** Stops a radiant beam (mirrors {@code isSolidRender}): every full opaque block. */
        public boolean stopsBeam() {
            return supports() && !name().contains("STAIR") && !name().contains("SLAB") && !name().startsWith("GLASS")
                    && this != GLASS && this != LEAVES && this != FLOWER_LEAVES && this != CHERRY && this != BARS_X && this != BARS_Z
                    && this != BLACK_CRYSTAL && this != CYPRESS && this != DISPLAY && this != AZALEA && this != AZALEA_FLOWERING
                    && this != EMBER_SHRUB;
        }
    }

    public static Mat stair(boolean pale, Dir facing, boolean top) {
        int base = (pale ? Mat.PSTAIR_N : Mat.STAIR_N).ordinal();
        return Mat.values()[base + (top ? 4 : 0) + facing.ordinal()];
    }

    public enum MechKind {
        LIGHT_SOURCE, PROJECTOR, ORB, PLORT_DOOR, SUNDIAL_DOOR, UNSTABLE_WALL, STABILIZING_GATE,
        TREASURE_POD, HARMONIZER, CONDUIT, CONSOLE, PLORT_STATUE
    }

    /**
     * A functional block placed after terrain. {@code facing}: devices, statues and pods; for a plort door its axis is
     * {@code facing}'s axis. {@code solution}: for projectors, the facing that solves the puzzle. {@code data}: for a
     * statue, {@code species|part|part1,part2,...} (the parts every statue of its door needs).
     */
    public record Mech(int x, int y, int z, MechKind kind, Dir facing, String id, int count, Dir solution, String data) {
        public Mech(int x, int y, int z, MechKind kind, Dir facing, String id, int count, Dir solution) {
            this(x, y, z, kind, facing, id, count, solution, "");
        }
        Mech(int x, int y, int z, MechKind kind, Dir facing, String id) { this(x, y, z, kind, facing, id, 0, null, ""); }
    }

    public enum RoomKind { TREASURE, BEAM, UNSTABLE_VAULT, GATE_VAULT, SUNDIAL_VAULT }

    /** A mechanism room: centre, door front (where the player stands before the door) and kind. */
    public record Room(LabyrinthZone zone, RoomKind kind, int[] center, int[] doorFront) {}

    /** A named module and its box (inclusive), for tests, previews and the dev capture. */
    public record Module(String name, LabyrinthZone zone, String kind, int x0, int y0, int z0, int x1, int y1, int z1) {
        public int cx() { return (x0 + x1) / 2; }
        public int cz() { return (z0 + z1) / 2; }
    }

    /** Where an arch-kit temple gate stands over a bridge: deck top y, centre, and the way it faces. */
    public record BridgeGate(int x, int y, int z, Dir front, long salt) {}

    /** Local frame: u runs outward along {@code d}, v to its right-hand side ({@code (-dz, dx)}). */
    public static final class Frame {
        final int ox, oz, dx, dz, px, pz;
        public Frame(int ox, int oz, Dir d) { this.ox = ox; this.oz = oz; dx = d.dx; dz = d.dz; px = -dz; pz = dx; }
        public int x(int u, int v) { return ox + u * dx + v * px; }
        public int z(int u, int v) { return oz + u * dz + v * pz; }
        int u(int x, int z) { return (x - ox) * dx + (z - oz) * dz; }
        int v(int x, int z) { return (x - ox) * px + (z - oz) * pz; }
        public Dir alongU(int sign) { return Dir.of(dx * sign, dz * sign); }
        public Dir alongV(int sign) { return Dir.of(px * sign, pz * sign); }
        Mat barsU() { return dx != 0 ? Mat.BARS_X : Mat.BARS_Z; }
    }

    interface Shape { Mat at(int x, int y, int z); }
    interface LShape { Mat at(int u, int v, int y); }

    record Piece(int x0, int y0, int z0, int x1, int y1, int z1, Shape s) {}

    private final List<Piece> pieces = new ArrayList<>();
    /** Vegetation laid over the finished pieces (by chunk, then {x, y, z, mat}), see {@link #vegetation}. */
    private final Map<Long, List<int[]>> overlay = new HashMap<>();
    private final Map<Long, Mat> overlayAt = new HashMap<>();
    /** The last word on a cell, laid after every piece and overlay (later entries win): the zones' finishing rules. */
    private final Map<Long, List<int[]>> forced = new HashMap<>();
    private static final Mat[] ALL_MATS = Mat.values();

    /**
     * A straight run of the Waterworks' 2x2 labyrinth pipe (L3), drawn by the chunk generator into air only: its
     * cross-section's low corner at (x, y, z), running {@code len} blocks along {@code axis} (0 x, 1 y, 2 z), a ring
     * every 8 blocks. Kept out of the block grid so walkways and tests see the halls as before.
     */
    public record PipeRun(int x, int y, int z, int axis, int len) {
        /** Block {@code i} along the run, at ({@code a}, {@code b}) on the two cross axes (x, y, z order, run axis skipped). */
        public int[] at(int i, int a, int b) {
            int[] o = new int[3];
            o[axis] = i;
            o[axis == 0 ? 1 : 0] = a;
            o[axis == 2 ? 1 : 2] = b;
            return new int[]{x + o[0], y + o[1], z + o[2]};
        }
    }

    /** A 2x2x2 labyrinth_pipe_bend joint (low corner) where pipe runs meet: an elbow, a T or a crossing. */
    public record PipeJoint(int x, int y, int z) {}

    private final List<PipeRun> pipes = new ArrayList<>();
    private final List<PipeJoint> pipeJoints = new ArrayList<>();

    public List<PipeJoint> pipeJoints() { return pipeJoints; }
    public List<PipeRun> pipes() { return pipes; }
    private final List<Mech> mechs = new ArrayList<>();
    private final List<Room> rooms = new ArrayList<>();
    private final List<int[]> fragments = new ArrayList<>();
    private final List<Module> modules = new ArrayList<>();
    private final List<BridgeGate> bridgeGates = new ArrayList<>();
    private final List<SpawnAnchor> anchors = new ArrayList<>();
    /** Anchor candidates: {x, floorY, z, search radius} with their module name; resolved once every piece is in. */
    private final List<Object[]> anchorCandidates = new ArrayList<>();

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

    public List<Mech> mechs() { return Collections.unmodifiableList(mechs); }
    public List<Room> rooms() { return Collections.unmodifiableList(rooms); }
    public List<int[]> fragments() { return Collections.unmodifiableList(fragments); }
    public List<Module> modules() { return Collections.unmodifiableList(modules); }
    public List<BridgeGate> bridgeGates() { return Collections.unmodifiableList(bridgeGates); }

    // ------------------------------------------------------------------ spawn anchor API (L2)

    /** Every slime spawn anchor (spec 5.2). */
    public List<SpawnAnchor> spawnAnchors() { return Collections.unmodifiableList(anchors); }

    public List<SpawnAnchor> spawnAnchors(LabyrinthZone zone) {
        return anchors.stream().filter(a -> a.zone() == zone).toList();
    }

    /** Anchors between {@code minDist} and {@code maxDist} blocks of a point (e.g. 16-48 around a player). */
    public List<SpawnAnchor> spawnAnchorsNear(double x, double y, double z, double minDist, double maxDist) {
        double lo = minDist * minDist, hi = maxDist * maxDist;
        return anchors.stream().filter(a -> { double d = a.distanceSq(x, y, z); return d >= lo && d <= hi; }).toList();
    }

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
        List<int[]> ov = overlay.get(chunkKey(cx, cz));
        if (ov != null) for (int[] e : ov) out[(e[0] - bx) + 16 * ((e[2] - bz) + 16 * e[1])] = ALL_MATS[e[3]];
        List<int[]> fo = forced.get(chunkKey(cx, cz));
        if (fo != null) for (int[] e : fo) {
            Mat m = ALL_MATS[e[3]];
            out[(e[0] - bx) + 16 * ((e[2] - bz) + 16 * e[1])] = m == Mat.AIR ? null : m;
        }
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
        List<int[]> ov = overlay.get(chunkKey(x >> 4, z >> 4));
        if (ov != null) for (int[] e : ov) if (e[0] == x && e[2] == z) col[e[1]] = ALL_MATS[e[3]];
        return col;
    }

    /** One block ({@code null} = air). Slow (walks every piece): for the few look-ups the layout itself needs. */
    Mat sample(int x, int y, int z) {
        Mat out = null;
        for (Piece p : pieces) {
            if (x < p.x0 || x > p.x1 || z < p.z0 || z > p.z1 || y < p.y0 || y > p.y1) continue;
            Mat m = p.s.at(x, y, z);
            if (m != null) out = m;
        }
        Mat o = overlayAt.get(posKey(x, y, z));
        if (o != null) return o;
        return out == Mat.AIR ? null : out;
    }

    /** Cached random access, for tests and tools (stores one unsigned byte per block, so at most 255 Mats). */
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
            int v = c[(x & 15) + 16 * ((z & 15) + 16 * y)] & 0xFF;   // unsigned: up to 255 Mats, 255 is empty
            return v == 0xFF ? null : MATS[v];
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

    private void module(String name, LabyrinthZone zone, String kind, Frame f, int u0, int u1, int v0, int v1, int y0, int y1) {
        int xa = f.x(u0, v0), xb = f.x(u1, v1), za = f.z(u0, v0), zb = f.z(u1, v1);
        modules.add(new Module(name, zone, kind, Math.min(xa, xb), y0, Math.min(za, zb), Math.max(xa, xb), y1, Math.max(za, zb)));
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

    private void anchor(String room, int x, int floorY, int z, int search) {
        anchorCandidates.add(new Object[]{room, x, floorY, z, search});
    }

    // ------------------------------------------------------------------ the plan

    private LabyrinthLayout() {
        cloudSea();
        core();
        sky();
        lava();
        water();
        dream();
        terrarium();
        placeWarps();
        skyFragments();
        dress();
        vegetation();
        mossGarden();
        finishZones();
        resolveAnchors();
    }

    // ------------------------------------------------------------------ cloud sea

    private void cloudSea() {
        add(-4096, CLOUD_MIN, -4096, 4096, CLOUD_MAX, 4096, (x, y, z) -> {
            double n = noise2(x / 15.0, z / 15.0, 1) * 0.65 + noise2(x / 5.0, z / 5.0, 2) * 0.35;
            if (n < 0.2) return null;
            int top = n > 0.74 ? CLOUD_MAX : n > 0.56 ? CLOUD_Y + 1 : CLOUD_Y;
            int bottom = n > 0.7 ? CLOUD_MIN : n > 0.5 ? CLOUD_Y - 1 : CLOUD_Y;
            return y >= bottom && y <= top ? Mat.CLOUD : null;
        });
    }

    // ------------------------------------------------------------------ Prisma Core (unchanged hall, new place)

    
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
                if (r < 3.2 && y < 33 && r <= (y - 21) / 12.0 * 3.2) return y < 24 ? Mat.LIGHT : Mat.PALE;
                if (r > 35.5) return null;
                double yb = CORE_FLOOR - 1 - 0.75 * Math.sqrt(Math.max(0, 36 * 36 - r * r));
                if (y < yb) return null;
                if (y - yb < 1.6) {
                    if (lateral(r, a, nearestSlot(a, 0, 30)) < 0.8) return Mat.PALE;
                    if (y == 46 || y == 47) return Mat.BRICK;
                    return Mat.PALE;
                }
                return Mat.PALE;
            }
            if (y == CORE_FLOOR) {
                if (r > 35.5) return null;
                if (r > 27.5) {                    // terrace
                    if (r >= 34.5) return Mat.PALE;
                    return lateral(r, a, nearestSlot(a, 0, 15)) < 0.5 ? Mat.PALE : Mat.PALE;
                }
                if (r >= 23 && tD <= 3.5 && frontD) return Mat.BRICK;   // door thresholds
                if (r < 1.5) return Mat.BRICK;
                if (r >= 11 && r < 12.2) return Mat.BRICK;
                if (r >= 5.6 && r < 6.6) return Mat.PALE;
                if (r < 11 && tN < 0.6 && frontN) return Mat.PALE;
                if (r >= 12.2 && r < 24 && lateral(r, a, nearestSlot(a, 0, 36)) < 0.6) return Mat.PALE;
                if (r >= 18 && r < 18.9) return Mat.PALE;
                return Mat.PALE;
            }
            int h = y - CORE_FLOOR;
            // terrace parapet and lamp posts
            if (r >= 34.5 && r < 35.5 && h <= 5) {
                boolean gap = Math.abs(dz) <= 4.5 || Math.abs(dx) <= 4.5;
                if (gap) return null;
                boolean post = lateral(r, a, nearestSlot(a, 22.5, 45)) < 0.6;
                if (post) return h <= 3 ? Mat.BRICK : h == 4 ? Mat.LANTERN : null;
                return h == 1 ? Mat.PALE : h == 2 ? Mat.PSLAB : null;
            }
            // exterior buttresses at the pilaster angles, tapering upward
            if (r >= 27.0 && tP <= 1.0 && y <= 90) {
                double depth = 3.2 - (y - 60) / 14.0;
                if (r < 27.0 + depth) return y == 90 || y == 61 ? Mat.BRICK : Mat.PALE;
            }
            if (y <= CORE_WALL_TOP) {
                // inside: pilasters and niche/door frames stand proud of the wall
                if (r >= 22.8 && r < 24.5 && tP <= 1.0) {
                    if (y == 91) return Mat.LIGHT;
                    return y >= 92 ? Mat.BRICK : Mat.PALE;
                }
                if (r >= 23.0 && r < 24.5 && frontN && tN <= 4.4) {
                    if (tN > 3.0 && y <= 65) return y == 65 ? Mat.BRICK : Mat.PALE;
                    double in = 65 + Math.sqrt(Math.max(0, 9 - tN * tN)) * 1.4, out = 65 + Math.sqrt(Math.max(0, 19.4 - tN * tN)) * 1.4;
                    if (y >= in && y <= out && y > 65) return tN < 0.6 && y >= out - 1 ? Mat.BRICK : Mat.PALE;
                }
                if (((r >= 23.0 && r < 24.5) || (r >= 27.0 && r < 28.5)) && frontD && tD <= 4.6) {
                    if (tD > 3.5 && y <= 66) return y == 66 ? Mat.BRICK : Mat.BRICK;
                    double in = 66 + Math.sqrt(Math.max(0, 12.25 - tD * tD)) * 1.3, out = 66 + Math.sqrt(Math.max(0, 21.2 - tD * tD)) * 1.3;
                    if (y >= in && y <= out && y > 66) return tD < 0.6 && y >= out - 1 ? Mat.BRICK : Mat.BRICK;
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
                if (Math.abs(angDiff(a, slot)) < 90 && dW < 3.6) return Mat.BRICK;
                if (r < 25) return y == 60 ? Mat.PALE : (y == 72 || y == 88) ? Mat.BRICK : Mat.PALE;
                if (r < 26.5) return Mat.PALE;
                if (y <= 61) return Mat.PALE;
                if (y == 78) return Mat.BRICK;
                if (y == CORE_WALL_TOP) return Mat.BRICK;
                return Mat.PALE;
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
                return y >= hout - 1.2 ? Mat.PALE : Mat.PALE;
            }
            return null;
        });
        // layered terrain (SR2 footage review P0) without touching the arena floor (conduits, niches, console): a ring
        // gallery 14 up carried by a dense colonnade, kept off the door and niche lines; a band of blue glass clerestory
        // between the pilasters under the windows
        add(CX - 28, CORE_FLOOR + 1, CZ - 28, CX + 28, 78, CZ + 28, (x, y, z) -> {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r < 20.4 || r > 27.5) return null;
            double a = angle(dx, dz);
            double tS = lateral(r, a, nearestSlot(a, 0, 36)), tP = lateral(r, a, nearestSlot(a, 18, 36));
            int h = y - CORE_FLOOR;
            if (r < 24) {
                if (h == 14) return r < 21.3 ? Mat.BRICK : Mat.PALE;
                if (h == 15 && r < 21.3) return Mat.PSLAB;
                if (h < 14 && r < 21.6 && tS > 4.5 && lateral(r, a, nearestSlot(a, 5, 10)) < 0.7)
                    return h == 1 || h == 13 ? Mat.BRICK : Mat.PALE;
                return null;
            }
            if (y >= 74 && y <= 77 && tP > 1.6 && tS > 4.8 && r < 27.5) return r < 25 || r >= 26.5 ? Mat.GLASS_BLUE : Mat.GLASS;
            return null;
        });
        // chandelier ring (separate so it can sit below the dome's y window)
        add(CX - 5, 88, CZ - 5, CX + 5, 91, CZ + 5, (x, y, z) -> {
            int dx = x - CX, dz = z - CZ, m = Math.max(Math.abs(dx), Math.abs(dz));
            if (y == 91) {
                if (m == 4) return Mat.BRICK;
                if (m < 4 && (dx == 0 || dz == 0)) return Mat.BRICK;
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


    // ------------------------------------------------------------------ floor runs (corridors and bridges that climb)

    /** Height gained {@code t} blocks into a climb of {@code n}: 6 flat, then flights of 4 steps with 4 flat between. */
    static int climb(int t, int n) {
        if (n <= 0) return 0;
        int s = t - 6;
        if (s < 0) return 0;
        int k = s / 8, j = s % 8;
        if (4 * k >= n) return n;
        return j < 4 ? Math.min(n, 4 * k + j + 1) : Math.min(n, 4 * k + 4);
    }

    static boolean climbStair(int t, int n) {
        if (n <= 0) return false;
        int s = t - 6;
        if (s < 0) return false;
        int k = s / 8, j = s % 8;
        return j < 4 && 4 * k + j + 1 <= n;
    }

    /** Floor block height at {@code u} of a run from {@code f0} (u = 0) to {@code f1} (u = len). */
    public static int runFloor(int u, int len, int f0, int f1) {
        if (f1 >= f0) return f0 + climb(u, f1 - f0);
        return f1 + climb(len - u, f0 - f1);
    }

    static boolean runStair(int u, int len, int f0, int f1) {
        if (f1 >= f0) return climbStair(u, f1 - f0);
        return climbStair(len - u, f0 - f1);
    }

    /** Shortest run that fits a climb from f0 to f1 with flat ends. */
    public static int runMinLen(int f0, int f1) {
        int n = Math.abs(f1 - f0);
        return n == 0 ? 0 : 12 + 8 * ((n + 3) / 4);
    }

    private static boolean flatAt(int u, int len, int f0, int f1) {
        int h = runFloor(u, len, f0, f1);
        return runFloor(u - 1, len, f0, f1) == h && runFloor(u + 1, len, f0, f1) == h;
    }

    static boolean galleryOpening(int v, int h) {
        int av = Math.abs(v);
        if (av <= 4 && h >= 1 && h <= 10) return true;
        return h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 4.5;
    }

    // ------------------------------------------------------------------ module: corridor

    /**
     * Vaulted corridor (9 wide, 14 high, pilasters every 6, round windows, a barrel vault) from {@code u = 0} to
     * {@code len} along the frame, its floor climbing from {@code f0} to {@code f1} in stair flights. Its walking
     * space is carved (air), so it cuts its own way through hall walls it overlaps.
     */
    private void corridor(String name, LabyrinthZone zn, Frame f, int len, int f0, int f1, boolean facadeStart, boolean facadeEnd) {
        if (len < runMinLen(f0, f1)) throw new IllegalStateException(name + " too short for its climb");
        ZonePalette p = ZonePalette.of(zn);
        ZonePalette.Flora fl = ZonePalette.flora(zn);
        Dir up = f.alongU(f1 >= f0 ? 1 : -1);
        int lo = Math.min(f0, f1), hi = Math.max(f0, f1);
        module(name, zn, "corridor", f, 0, len, -7, 7, lo - 5, hi + 17);
        local(f, 0, len, -8, 8, lo - 5, hi + 17, (u, v, y) -> {
            int H = runFloor(u, len, f0, f1);
            boolean st = runStair(u, len, f0, f1);
            int h = y - H, av = Math.abs(v), sv = v >= 0 ? 1 : -1;
            // a facade where the corridor meets a bridge
            if (((facadeStart && u <= 1) || (facadeEnd && u >= len - 1)) && h >= 0 && av <= 7 && h <= 16) {
                int face = u <= 1 ? 0 : len;
                if (galleryOpening(v, h)) {
                    double d = Math.sqrt(v * v + Math.max(0, h - 10) * Math.max(0, h - 10));
                    if (u == face && h > 0 && ((av == 4 && h <= 10) || (h > 10 && d >= 3.6))) return Mat.BRICK;
                } else {
                    if (h == 16 || av == 7) return p.wallBack();
                    if (v == 0 && h == 15) return p.band();
                    return p.trim();
                }
            }
            if (h < 0) {
                if (h < -5) return null;
                int reach = 6 + Math.min(0, h + 2);
                return av <= reach ? p.wallBack() : null;
            }
            if (h == 0) {
                if (av >= 5) return av <= 6 ? p.wallBack() : null;
                if (st) return stair(av == 4, up, false);
                boolean flat = flatAt(u, len, f0, f1);
                if (zn == LabyrinthZone.WATER && av == 3 && flat && u > 1 && u < len - 1) return p.liquid();
                if (av == 4) return p.trim();
                if (Math.floorMod(u, 6) == 0) return p.inlay();
                if (av <= 1 && Math.floorMod(u, 6) == 3) return p.trim();
                if (hash(u, 3, v + 31 * zn.ordinal()) < 0.18) return p.floorAlt();
                return p.floor();
            }
            if (av > 6) {
                if (av == 7 && h >= 1 && h <= 10 && Math.floorMod(u, 6) == 0) return h == 10 ? p.band() : p.trim();
                if (av == 7 && h == 11) return stair(true, f.alongV(-sv), true);
                return null;
            }
            boolean pilaster = Math.floorMod(u, 6) == 0;
            if (h <= 10) {
                if (av >= 5) {
                    int wo = Math.floorMod(u, 6) - 3;
                    double dw = Math.sqrt(wo * wo + (h - 6) * (h - 6));
                    if (dw < 1.6) return av == 5 ? Mat.AIR : p.trim();   // a blind round niche: no sky colour through the wall
                    if (dw < 2.3 && av == 5) return Mat.BRICK;
                    if (av == 5) return h == 1 ? p.trim() : h == 6 ? p.band() : p.wall();
                    return p.wallBack();
                }
                if (av == 4) {
                    if (pilaster) return h == 10 ? p.band() : (h == 8 && Math.floorMod(u, 12) == 0) ? p.light() : p.trim();
                    // ruinPlanter troughs in every other pilaster bay (12 apart, sides alternating) with the zone's plant;
                    // indoor-vine zones hang a short vine curtain in the corner of the bays between
                    int bay = Math.floorDiv(u, 6), bu = Math.floorMod(u, 6);
                    if (fl.soil() != null && bay >= 1 && bay * 6 + 6 <= len - 3
                            && flatAt(bay * 6 + 1, len, f0, f1) && flatAt(bay * 6 + 5, len, f0, f1)) {
                        int side = Math.floorMod(bay / 2, 2) == 0 ? 1 : -1;
                        if (bay % 2 == 0 && sv == side && bu >= 2 && bu <= 4) {
                            if (h == 1) return bu == 3 ? fl.soil() : p.trim();
                            if (h == 2 && bu == 3) return fl.potted();
                        }
                        if (fl.innerVines() && bay % 2 == 1 && sv == -side && bu == 1
                                && hash(bay, 21, len) < 0.5 && h <= 9 && h > 9 - (2 + (int) (hash(bay, 22, bu) * 3)))
                            return vine(f.alongV(sv));
                    }
                    if (h == 1 && !st && flatAt(u, len, f0, f1)) return stair(true, f.alongV(sv), false);
                    if (h == 10) return stair(true, f.alongV(sv), true);
                    return Mat.AIR;
                }
                if (av == 3 && h == 1 && flatAt(u, len, f0, f1) && !st) {
                    double r = hash(u, 7, v);
                    if (zn == LabyrinthZone.DREAM) return r < 0.45 ? Mat.PETALS : Mat.AIR;
                    if (zn == LabyrinthZone.TERRARIUM) return r < 0.7 ? Mat.MOSS_CARPET : r < 0.85 ? Mat.FERN : Mat.AIR;
                }
                return Mat.AIR;
            }
            double vd = Math.sqrt(v * v + (h - 10) * (h - 10));
            if (vd < 4.5) {
                if (pilaster && vd >= 3.6) return p.trim();
                if (zn == LabyrinthZone.TERRARIUM && vd >= 3.8 && hash(u, h, v) < 0.35) return Mat.LEAVES;
                if (Math.floorMod(u, 12) == 6 && v == 0 && h == 13) return Mat.LANTERN_HANG;
                return Mat.AIR;
            }
            if (vd < 6.6) return vd >= 5.6 ? p.wallBack() : p.wall();
            return null;
        });
        anchor(name, f.x(len / 2, 2), runFloor(len / 2, len, f0, f1), f.z(len / 2, 2), 6);
    }

    // ------------------------------------------------------------------ module: open bridge

    /**
     * Open sky bridge (deck 7 wide, a slab parapet, lamp posts, inverted arches and hanging piers underneath) from
     * {@code u = 0} to {@code len}, its deck climbing from {@code f0} to {@code f1}. Arch-kit temple gates are put over
     * its level stretches every 32 blocks except inside {@code noGate} ({u0, u1} pairs).
     */
    private void bridge(String name, LabyrinthZone zn, Frame f, int len, int f0, int f1, int... noGate) {
        if (len < runMinLen(f0, f1)) throw new IllegalStateException(name + " too short for its climb");
        ZonePalette p = ZonePalette.of(zn);
        Dir up = f.alongU(f1 >= f0 ? 1 : -1);
        int lo = Math.min(f0, f1), hi = Math.max(f0, f1);
        module(name, zn, "bridge", f, 0, len, -4, 4, lo - 15, hi + 4);
        boolean[] levelSpan = new boolean[len + 1];
        for (int u = 0; u <= len; u++) {
            int u0 = u - Math.floorMod(u, 24), href = runFloor(Math.max(0, u0), len, f0, f1);
            boolean ok = u0 >= 0 && u0 + 24 <= len;   // whole spans only: a part-span at an end would be cut by the next module
            for (int k = Math.max(0, u0); k <= Math.min(len, u0 + 24) && ok; k++)
                if (runStair(k, len, f0, f1) || runFloor(k, len, f0, f1) != href) ok = false;
            levelSpan[u] = ok;
        }
        local(f, 0, len, -7, 7, lo - 16, hi + 5, (u, v, y) -> {
            int av = Math.abs(v), H = runFloor(u, len, f0, f1);
            boolean st = runStair(u, len, f0, f1);
            boolean nearStair = st || runStair(u - 1, len, f0, f1) || runStair(u + 1, len, f0, f1) || runStair(u + 2, len, f0, f1);
            if (av <= 3) {
                if (y == H) {
                    if (st) return stair(false, up, false);
                    if (v == 0) return p.trim();
                    return Math.floorMod(u, 8) == 0 ? p.inlay() : p.floor();
                }
                if (y == H - 1) return Mat.BRICK;
                if (y == H - 2) return p.wallBack();
                // #93 round 8: the Terrarium's bridges are overgrown along both edges, moss and leafy bushes
                if (zn == LabyrinthZone.TERRARIUM && av >= 2 && y == H + 1 && !st && u > 1 && u < len - 1) {
                    double g = hash(u, 51, v);
                    if (av == 3 && g < 0.18) return hash(u, 52, v) < 0.3 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                    // moss creeping in from the edges, thick at the rim and patchy a row in
                    if (g < (av == 3 ? 0.75 : 0.25 + 0.5 * noise2(u / 3.0, v, 53))) return Mat.MOSS_CARPET;
                }
                if (y > H && y <= H + 4) return Mat.AIR;
            }
            if (av == 4) {
                if (y == H - 1 || y == H - 2) return Mat.BRICK;
                if (y == H) return st ? stair(true, up, false) : p.trim();
                boolean lamp = Math.floorMod(u, 16) == 8 && !nearStair && u > 2 && u < len - 2;
                if (lamp && y > H && y <= H + 3) return Mat.BRICK;
                if (lamp && y == H + 4) return Mat.LANTERN;
                if (y == H + 1 && !st && u > 1 && u < len - 1) return Mat.PSLAB;
            }
            // inverted arches hanging under the deck, with piers like stalactites at the joints
            if (av <= 2 && y < H - 2) {
                int q = Math.floorMod(u, 24) - 12;
                if (Math.abs(q) == 12) {
                    double plen = 12, k = H - 3 - y;
                    double allowed = 2.2 * (1 - k / plen);
                    if (k <= plen && av <= allowed) return k > plen - 1.5 ? p.light() : av == 0 ? p.wallBack() : p.wall();
                }
                // arches only under level spans: over a climb each column's arc would sit at its own height and fall apart
                if (u < 0 || u > len || !levelSpan[u]) return null;
                double arcY = H - 3 - Math.sqrt(Math.max(0, 144 - q * q)) * 0.85;
                if (y >= arcY - 0.5 && y < arcY + 1.4) return av == 2 ? p.trim() : p.wallBack();
                if (q == 0 && v == 0 && y >= arcY - 1.5 && y < arcY - 0.5) return Mat.LANTERN_HANG;
            }
            return null;
        });
        // temple gates over the level stretches
        for (int u = 16; u + 14 < len; u += 32) {
            boolean ok = true;
            for (int k = -3; k <= 7 && ok; k++) if (runStair(u + k, len, f0, f1) || runFloor(u + k, len, f0, f1) != runFloor(u, len, f0, f1)) ok = false;
            for (int i = 0; i + 1 < noGate.length && ok; i += 2) if (u + 7 >= noGate[i] && u - 3 <= noGate[i + 1]) ok = false;
            if (ok) bridgeGates.add(new BridgeGate(f.x(u, 0), runFloor(u, len, f0, f1) + 1, f.z(u, 0), f.alongU(-1), 400L + name.hashCode() * 37L + u));
        }
    }

    // ------------------------------------------------------------------ module: hall

    /** The low corner of the world box over frame cells du in {@code du}, v in v0..v1, y in y0..y1. */
    private static int[] framedBox(Frame f, int[] du, int v0, int v1, int y0, int y1) {
        int x = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
        for (int u : du) for (int v = v0; v <= v1; v++) { x = Math.min(x, f.x(u, v)); z = Math.min(z, f.z(u, v)); }
        return new int[]{x, Math.min(y0, y1), z};
    }

    /** A 2 x 2 pipe run over frame cells du in {@code du}, v in v0..v1, y in y0..y1, running along its long world axis. */
    private static PipeRun framed(Frame f, int[] du, int v0, int v1, int y0, int y1, int localAxis) {
        int[] lo = framedBox(f, du, v0, v1, y0, y1);
        if (localAxis == 1) return new PipeRun(lo[0], lo[1], lo[2], 1, y1 - y0 + 1);
        int len = v1 - v0 + 1;
        boolean alongX = f.x(du[0], v0) != f.x(du[0], v1);
        return new PipeRun(lo[0], lo[1], lo[2], alongX ? 0 : 2, len);
    }

    enum Theme { PLAIN, LAVA_POOL, WATER_FOUNTAIN, PIPES, ENTRY_LAVA, ENTRY_WATER }

    static final int OPEN_UN = 1, OPEN_UP = 2, OPEN_VN = 4, OPEN_VP = 8;

    /**
     * Square domed hall, half-size {@code N} (outer face at {@code |u| or |v| = N}), walls {@code wallH} high with
     * pilasters, round windows and an upside-down-stair cornice, a ribbed dome, a stepped keel underneath and a gallery
     * opening (9 wide, 14 high arch) in each side named in {@code open}. The theme dresses the floor.
     */
    private void hall(String name, LabyrinthZone zn, Frame f, int N, int wallH, int F, int open, Theme theme) {
        ZonePalette p = ZonePalette.of(zn);
        double crown = Math.max(4, N * 0.42);
        int wb = wallH / 2, b1 = wb - 3, b2 = wb + 4;
        if (zn == LabyrinthZone.WATER) {
            // pipes along two walls under the cornice, joined by a third across the hall at the same height; bend joints
            // (T pieces) where the cross pipe meets the wall pipes. The walls are two thick (m = N - 1, N - 2 inside the
            // outer face): the runs hug their inner face, and the cross pipe keeps off the pilaster line (lat 0)
            int cx = f.x(0, 0), cz = f.z(0, 0), py = F + wallH - 3;
            int xa = cx - N + 3, xb = cx + N - 3, zs = cz - N + 3, zN = cz + N - 4, jx = cx + 2;
            for (int z : new int[]{zs, zN}) {
                pipes.add(new PipeRun(xa, py, z, 0, jx - xa));
                pipes.add(new PipeRun(jx + 2, py, z, 0, xb - jx - 1));
                pipeJoints.add(new PipeJoint(jx, py, z));
            }
            pipes.add(new PipeRun(jx, py, zs + 2, 2, zN - zs - 2));
            if (name.equals("water_hub") || name.equals("water_junction")) {
                // #93 round 10 (SR2 088/090): a great pipe along the closed (-u) wall into the corner, an
                // elbow, and up the corner toward the vault. du = -N + 4, -N + 5 stands just off the wall.
                int len = Math.min(12, N - 2), vEnd = N - 4, top = wallH - 6;
                // at head height over the floor's steps and channels (F + 4), so it is seen and walked under
                pipes.add(framed(f, new int[]{-N + 4, -N + 5}, vEnd - len, vEnd - 1, F + 4, F + 5, 2));
                int[] j = framedBox(f, new int[]{-N + 4, -N + 5}, vEnd, vEnd + 1, F + 4, F + 5);
                pipeJoints.add(new PipeJoint(j[0], j[1], j[2]));
                pipes.add(framed(f, new int[]{-N + 4, -N + 5}, vEnd, vEnd + 1, F + 6, F + top, 1));
            }
        }
        module(name, zn, "hall", f, -N, N, -N, N, F - 7, F + wallH + (int) crown + 3);
        local(f, -N, N, -N, N, F - 7, F + wallH + (int) crown + 3, (du, v, y) -> {
            int h = y - F, adu = Math.abs(du), av = Math.abs(v), m = Math.max(adu, av);
            if (m > N) return null;
            boolean uWall = adu >= av;
            int lat = uWall ? v : du;
            int side = uWall ? (du < 0 ? OPEN_UN : OPEN_UP) : (v < 0 ? OPEN_VN : OPEN_VP);
            boolean openHere = (open & side) != 0;
            if (openHere && m >= N - 3 && Math.abs(lat) <= 7 && galleryOpening(lat, h)) return Mat.AIR;
            Mat t = theme(theme, p, f, N, wallH, du, v, h, adu, av, m);
            if (t != null) return t;
            if (h < 0) {
                int reach = N + h;
                if (h < -6 || m > reach) return null;
                return m == reach && h == -2 ? p.band() : p.wallBack();
            }
            if (m == N) {
                if (openHere && Math.abs(lat) <= 9) return null;
                Dir out = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                if (h == 0) return p.trim();
                if (h == wallH + 1) return stair(true, out.opposite(), true);
                boolean pil = Math.floorMod(lat, 8) == 0 || (adu == N && av == N);
                if (pil && h >= 1 && h <= wallH) return h == wallH ? p.band() : h == 1 ? p.wallBack() : p.trim();
                if (h == 1) return stair(false, out.opposite(), false);
                return null;
            }
            if (h == 0) {
                if (m >= N - 3) return p.trim();
                double r = Math.sqrt(du * du + v * v);
                if (r < 1.5) return p.inlay();
                if (r < 3.5) return p.trim();
                if (Math.floorMod(du, 8) == 0 || Math.floorMod(v, 8) == 0) return p.inlay();
                if (hash(du, 1, v + 97 * zn.ordinal()) < 0.15) return p.floorAlt();
                return p.floor();
            }
            if (h <= wallH) {
                if (m >= N - 2) {
                    if (h >= wb - 2 && h <= wb + 2) {
                        int wo = Math.floorMod(lat, 8) - 4;
                        double d = Math.sqrt(wo * wo + (h - wb) * (h - wb));
                        if (d < 2.2) return m == N - 2 ? Mat.AIR : p.trim();   // blind round niche
                        if (d < 3.1 && m == N - 2) return Mat.BRICK;
                    }
                    if (m == N - 2) return h == 1 ? p.trim() : (h == b1 || h == b2) ? p.band() : p.wall();
                    if (h == b1 || h == b2) return p.band();
                    return h == wallH ? Mat.BRICK : p.wallBack();
                }
                if (m == N - 3) {
                    if ((adu == N - 3 && av == N - 3) || Math.floorMod(lat, 8) == 0) {
                        if (h == wallH - 3) return p.light();
                        return h >= wallH - 1 ? p.band() : p.trim();
                    }
                    Dir toWall = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                    if (h == 1) return stair(true, toWall, false);
                    if (h == wallH) return stair(true, toWall, true);
                    return null;
                }
                if (h >= wallH - 1 && N >= 12) {
                    if (h == wallH && m == 4) return p.band();
                    if (h == wallH && m < 4 && (du == 0 || v == 0)) return m == 0 ? p.light() : Mat.BRICK;
                    if (h == wallH - 1 && adu == 4 && av == 4) return Mat.LANTERN_HANG;
                }
                return null;
            }
            if (m >= N - 2) return h == wallH + 1 && m == N - 1 ? Mat.PSLAB : null;
            double c = wallH + crown * (1 - (m / (double) (N - 2)) * (m / (double) (N - 2)));
            boolean rib = Math.abs(adu - av) <= 0.5 || adu == 0 || av == 0;
            if (h < c) {
                if (rib && h >= c - 1 && m > 2) return p.trim();
                if (N >= 12 && du == 0 && v == 0) return Mat.CHAIN;
                return null;
            }
            if (h < c + 2.2) {
                if (m < 2.5) return p.light();
                if (rib) return p.trim();
                return h >= c + 1.2 ? p.wallBack() : p.wall();
            }
            return null;
        });
        int q = Math.max(3, N / 2);
        anchor(name, f.x(q, q), F, f.z(q, q), 5);
        if (N >= 12) {
            anchor(name, f.x(-q, -q), F, f.z(-q, -q), 5);
            anchor(name, f.x(-q, q), F, f.z(-q, q), 5);
        }
    }

    private Mat theme(Theme theme, ZonePalette p, Frame f, int N, int wallH, int du, int v, int h, int adu, int av, int m) {
        return switch (theme) {
            case PLAIN -> null;
            case LAVA_POOL -> {
                // the great lava pool: a round platform in a ring of lava, four causeways across it
                if (m > N - 4) yield null;
                double r = Math.sqrt(du * du + v * v);
                boolean causeway = adu <= 1 || av <= 1;
                if (r >= 6.5 && r < 12.5) {
                    if (causeway) {
                        if (h == 0) yield p.trim();
                        if (h == -1) yield p.wallBack();
                        yield null;
                    }
                    if (h == 0 || h == -1) yield Mat.LAVA;
                    if (h == -2) yield Mat.BRICK;
                    yield null;
                }
                if (r >= 12.5 && r < 13.5 && h == 1 && adu > 2 && av > 2) yield Mat.PSLAB;
                if (r >= 5.5 && r < 6.5 && h == 0) yield p.inlay();
                if (r < 1.0 && h >= 1 && h <= 2) yield h == 1 ? p.trim() : p.light();
                yield null;
            }
            case WATER_FOUNTAIN -> {
                // #93 round 8: both channels run on to the end walls, where water pours from a spout high in the wall
                // into them (four falls, the zone's flowing water; SR2 7:59-8:15). The fall is the two channel cells
                // off the pilaster line; its source sits in the wall behind it, under a bronze lip.
                int tvw = Math.abs(av - 9), fallTop = wallH - 5;
                boolean sheet = av >= 9 && av <= 10;
                if (adu == N - 2 && sheet && h == fallTop) yield Mat.WATER;
                if (adu == N - 3 && tvw <= 2) {
                    if (h == 0) yield p.band();
                    if (sheet && h == 1) yield Mat.WATER;
                    if (sheet && h >= 2 && h <= fallTop) yield Mat.FALL_WATER;
                    if ((sheet && h == fallTop + 1) || (!sheet && h >= fallTop - 1 && h <= fallTop + 1 && tvw == 2)) yield p.band();
                    if (h == 1) yield p.band();
                }
                if (adu >= N - 5 && adu <= N - 4 && tvw <= 2) {
                    if (h == 0) yield p.band();
                    if (h == 1) yield tvw <= 1 ? Mat.WATER : p.band();
                }
                if (m > N - 3) yield null;
                // bronze pipes along the side walls
                double dp = Math.sqrt((av - (N - 5)) * (av - (N - 5)) + (h - 12) * (h - 12));
                if (dp <= 1.5 && m <= N - 3) yield Math.floorMod(du, 6) == 0 ? Mat.BRICK : p.band();
                // two raised channels along u
                int tv = Math.abs(av - 9);
                if (adu <= N - 6) {
                    if (tv <= 1) { if (h == 1) yield Mat.WATER; if (h == 0) yield p.band(); }
                    if (tv == 2 && h == 1) yield p.band();
                }
                if (adu == N - 5 && tv <= 2 && h == 1) yield p.band();
                double rf = Math.sqrt(du * du + v * v);
                // layered terrain (SR2 footage review P0): a shallow pool sunk 5 into the floor between the channels, a pale
                // marble floor under a hand of water, tiered curved steps down to it; the fountain stands up out of it
                double e = Math.pow(du / (N - 8.5), 4) + Math.pow(v / 6.5, 4);
                if (e < 1 && h <= 0 && h >= -6 && !(rf < 4.5 && h >= -4)) {
                    int top = e < 0.55 ? -5 : e < 0.7 ? -3 : e < 0.85 ? -2 : -1;
                    if (top == -5) yield h == -4 ? Mat.WATER : h == -5 ? Mat.CALCITE : h > -4 ? Mat.AIR : p.wallBack();
                    if (h > top) yield Mat.AIR;
                    if (h == top) yield top == -3 && e >= 0.66 || top == -2 && e >= 0.82 || top == -1 && e >= 0.97 ? p.trim() : Mat.CALCITE;
                    yield p.wallBack();
                }
                if (rf < 4.5 && h >= -4 && h <= -1) yield rf >= 3.5 ? p.trim() : p.band();   // the fountain's pedestal
                // an arcade and a balcony (+7) along both long walls, a stair up to each at the closed end
                if (av >= N - 7 && av <= N - 4 && h >= 1 && h <= 8) {
                    if (du >= -18 && du <= -13) {
                        int st = du + 19;
                        if (h == st) yield stair(true, f.alongU(1), false);
                        if (h < st) yield p.wallBack();
                        yield null;
                    }
                    if (du >= -12 && du <= N - 6) {
                        if (h == 7) yield p.trim();
                        if (h == 8) yield av == N - 7 && (du & 1) == 0 ? p.band() : null;
                        if (av == N - 7 && Math.abs(du) > 7 && Math.abs(du - 18) > 3) {
                            int d = Math.abs(Math.floorMod(du, 6) - 3);
                            if (d == 3 || h == 6 || (h == 5 && d >= 2)) yield p.trim();
                        }
                        yield null;
                    }
                }
                // fountain
                if (rf < 4.5) {
                    if (rf >= 3.5) yield h == 1 ? p.trim() : null;
                    if (h == 0) yield Mat.WATER;
                    if (h == -1) yield p.band();
                    if (rf < 1.0 && h >= 1 && h <= 4) yield p.trim();
                    if (rf < 1.6 && h >= 1 && h <= 4) yield Mat.FALL_WATER;
                    if (rf < 1.6 && h == 5) yield Mat.WATER;
                    if (rf < 2.3 && h == 5) yield p.band();
                    if (rf < 1.0 && h == 6) yield p.band();
                }
                yield null;
            }
            case PIPES -> {
                // four great pipes (two of water, two of lava) from floor to vault, with glass windows
                for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
                    int cu = 5 * sx, cv = 5 * sz;
                    if (Math.abs(du - cu) > 1 || Math.abs(v - cv) > 1) continue;
                    if (h < 0 || h > wallH) continue;
                    if (h == 0 || h == wallH) yield p.band();
                    if (du == cu && v == cv) yield sx == sz ? Mat.WATER : Mat.LAVA;
                    yield Math.floorMod(h, 4) == 2 ? Mat.GLASS : Math.floorMod(h, 4) == 0 ? Mat.BRICK : p.band();
                }
                yield null;
            }
            case ENTRY_LAVA -> {
                // lava falls from bronze spouts high in both side walls into a river crossed by a stone bridge
                if (m > N - 3) {
                    if (av >= N - 2 && av <= N - 1 && adu <= 2 && h >= wallH - 5 && h <= wallH - 3) {
                        if (av == N - 2 && adu <= 1 && h == wallH - 4) yield Mat.LAVA;
                        yield p.band();
                    }
                    yield null;
                }
                if (adu <= 5 && av <= 3) {
                    if (h == 0 || h == -1) yield p.trim();
                    if (av == 3 && h == 1) yield Math.floorMod(du, 2) == 0 ? p.band() : f.barsU();
                    if (av == 3 && h == 2) yield p.band();
                    if (h == -2 && av <= 1) yield p.wallBack();
                }
                if (adu <= 1 && av == N - 3 && h >= 1 && h <= wallH - 4) yield Mat.FALL_LAVA;
                if (adu <= 4) {
                    if (h == 0) yield Mat.AIR;
                    if (h == -1 || h == -2) yield Mat.LAVA;
                    if (h == -3) yield Mat.BRICK;
                }
                if (adu == 5 && h == 0) yield p.trim();
                if (adu == 5 && h == 1 && av > 3 && av < N - 3) yield Mat.PSLAB;
                yield null;
            }
            case ENTRY_WATER -> {
                // a wide stair down to a pool at the back of the hall
                if (m > N - 4) yield null;
                if (du >= -7 && du <= -5) {
                    int top = du + 4;               // -1, -2, -3
                    if (h == top) yield stair(true, f.alongU(1), false);
                    if (h > top && h <= 0) yield Mat.AIR;
                    yield null;
                }
                if (du < -7) {
                    if (h == -3) yield Mat.WATER;
                    if (h == -4) yield p.band();
                    if (h > -3 && h <= 0) yield Mat.AIR;
                }
                yield null;
            }
        };
    }

    // ------------------------------------------------------------------ module: arrival cave

    /** Blocks from the arrival point to the cave mouth, where the entry corridor starts (its facade is the arch). */
    static final int CAVE_MOUTH = 36;

    /**
     * An arrival cave (video 7:41): the portal drops the player into a natural cave, not a building. Rough rock walls,
     * a floor and roof that rise and fall, stalactites, a few ancient stone arches sunk into the rock, and pools: lava
     * in the Lava Depths, shallow water in the Waterworks; both caves are one grey-purple rock. It is dim;
     * the path shows by sparse glow lichen and the pools' glow. The far end narrows to the corridor's facade, which the
     * rock half buries. The frame sits on the arrival point, {@code u} toward the corridor, floor {@code F}.
     */
    private void cave(String name, LabyrinthZone zn, Frame f, int F, boolean lava) {
        ZonePalette p = ZonePalette.of(zn);
        final int U0 = -16, U1 = CAVE_MOUTH + 2, VW = 17;
        int seed = lava ? 61 : 67;
        module(name, zn, "cave", f, U0 - 3, CAVE_MOUTH - 1, -VW, VW, F - 12, F + 26);
        // ancient arches sunk into the side walls: {u, side}
        int[][] reliefs = {{7, 1}, {17, -1}, {25, 1}};
        // spawn anchors in the cave, off the arrival point
        anchor(name, f.x(12, 3), F, f.z(12, 3), 6);
        anchor(name, f.x(20, -3), F, f.z(20, -3), 6);
        local(f, U0 - 3, U1, -VW, VW, F - 12, F + 26, (u, v, y) -> {
            int x = f.x(u, v), z = f.z(u, v), av = Math.abs(v), h = y - F;
            double W = caveHalfWidth(u, x, z, seed);
            // the mouth: the corridor's facade, half buried in the rock
            if (u >= CAVE_MOUTH) {
                if (galleryOpening(v, h) || h < -1 || h > 23 || av > 13) return null;
                double bury = noise2(x / 3.0, (y + z) / 3.0, seed + 5) + (h - 8) * 0.05 + (av - 4) * 0.06;
                boolean ring = (av == 5 && h <= 10) || (h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 5.6);
                if (ring && bury < 0.75) return null;                                // the arch itself shows
                if (u == CAVE_MOUTH && av <= 7 && h <= 16 && bury < 0.55) return null;   // and some of its facade
                return caveRock(u, x, y, z, seed);
            }
            // pools lie at F - 1 and nothing around them is lower, so lava and water stay put
            boolean pool = cavePool(u, v, x, z, W, lava, seed);
            int fl = pool ? F - 1 : Math.max(F - 1, caveFloor(u, v, x, z, F, W, seed));
            int cl = caveRoof(u, v, x, z, F, W, seed);
            // #93 round 8: in the lava cave a 2-wide lava fall pours down the east wall at u 14-15 into a slot of lava
            // at its foot, fed by a source set into the rock behind it (SR2's lava runs down the cave walls)
            if (lava && (u == 14 || u == 15) && v > 0) {
                int vEdge = (int) Math.ceil(W) - 1;
                if (v == vEdge) {
                    if (y == F - 1) return Mat.LAVA;
                    if (y >= F && y < cl) return Mat.FALL_LAVA;
                }
                int xe = f.x(u, v - 1), ze = f.z(u, v - 1);
                double We = caveHalfWidth(u, xe, ze, seed);
                if (v - 1 == (int) Math.ceil(We) - 1) {
                    int src = caveRoof(u, v - 1, xe, ze, F, We, seed) - 1;
                    if (y == src) return Mat.LAVA;
                    if (y >= F - 2 && y <= src + 2) return caveRock(u, x, y, z, seed);
                }
            }
            double shell = W + 3 + 1.5 * noise2(x / 4.0, (y + 40) / 4.0, seed + 9);
            double endBack = U0 + 1.5 * noise2(v / 3.0, y / 3.0, seed + 11);
            if (av > shell || u < endBack - 3) return null;
            int bottom = F - 6 - (int) Math.round(4 * Math.max(0, 1 - av / (W + 3.0)) * noise2(x / 6.0, z / 6.0, seed + 13));
            // one rock mass over the whole cave, so no wall column is ever lower than its neighbour's roof
            if (y < bottom || y > F + 23 + (int) (3 * noise2(x / 5.0, z / 5.0, seed + 15))) return null;
            boolean inside = av < W && u > endBack && y > fl && y < cl;
            if (!inside) {
                // an old stone arch in the wall: pillars and a round head standing out, its opening a shallow recess
                for (int[] r : reliefs) {
                    int Wi = (int) Math.floor(caveHalfWidth(r[0], f.x(r[0], r[1] * 10), f.z(r[0], r[1] * 10), seed));
                    if (Integer.signum(v) != r[1] || av < Wi - 1 || av > Wi + 1) continue;
                    int du = u - r[0], adu = Math.abs(du), rh = y - (F + 1);
                    if (adu > 4 || rh < 0 || rh > 10 || (y <= fl && y != F + 1)) continue;   // never carve the floor
                    double head = Math.sqrt(du * du + Math.max(0, rh - 6) * Math.max(0, rh - 6));
                    boolean opening = adu <= 2 && (rh <= 6 || head < 2.6);
                    boolean frame = !opening && (adu <= 3 && (rh <= 6 || head < 3.8)) || (adu <= 4 && rh == 0);
                    if (opening) return y == F + 1 || y <= fl ? p.trim() : Mat.AIR;
                    if (frame && hash(x, y, z) > 0.18) return rh == 0 || (rh <= 6 && adu == 3) ? p.trim() : p.wall();
                }
                if (y == fl && pool) return lava ? Mat.LAVA : Mat.WATER;
                if (y == fl && !lava && av < W && hash(x, 3, z) < 0.08 && !pool) return Mat.MOSS;
                return caveRock(u, x, y, z, seed);
            }
            // stalactites from the roof, stalagmites at the wall feet
            double sh = hash(x, 7, z);
            if (sh < 0.07) {
                int len = 2 + (int) (hash(x, 8, z) * 5);
                if (y >= cl - len && cl - len > F + 5 && (cl - y) <= len * (1 - 0.35 * Math.abs(hash(x, 9, z) - 0.5))) return caveRock(u, x, y, z, seed);
            }
            if (av > W - 3 && sh > 0.95 && y <= fl + 1 + (int) (hash(x, 10, z) * 2)) return caveRock(u, x, y, z, seed);
            // a little light: lichen on the floor along the walls and under the roof
            double lh = hash(x, y, z + 5);
            if (y == fl + 1 && !pool && (av > W - 4 || Math.abs(u) > 4) && lh < (lava ? 0.02 : 0.05)) return Mat.GLOW_F;
            if (y == cl - 1 && lh < (lava ? 0.015 : 0.03)) return Mat.GLOW_C;
            return Mat.AIR;
        });
    }

    private static double caveHalfWidth(int u, int x, int z, int seed) {
        double w = 10.5 + 3.5 * noise2(x / 8.0, z / 8.0, seed);
        if (u < -10) w *= Math.sqrt(Math.max(0.05, 1 - (-10 - u) / 7.0));       // the round back end
        if (u > 24) w = w + (9.5 - w) * Math.min(1, (u - 24) / 8.0);            // narrowing to the mouth
        return w;
    }

    private static int caveFloor(int u, int v, int x, int z, int F, double W, int seed) {
        if (u * u + v * v <= 12 || u >= 28) return F;                          // flat at the arrival point and mouth
        double n = noise2(x / 9.0, z / 9.0, seed + 1) - 0.5;
        double rim = Math.max(0, Math.abs(v) - (W - 4)) * 0.6;                    // rubble rising to the walls
        return F + (int) Math.round(n * 3.0 + rim);
    }

    private static int caveRoof(int u, int v, int x, int z, int F, double W, int seed) {
        double top = 12 + 5 * noise2(x / 7.0, z / 7.0, seed + 2);
        if (u > 22) top = Math.max(top, 12 + (u - 22) * 0.5);                   // high enough for the facade at the mouth
        double k = Math.min(1, Math.abs(v) / Math.max(1, W));
        return F + (int) Math.round(4 + top * Math.sqrt(Math.max(0, 1 - k * k)) + 1.5 * noise2(x / 3.0, z / 3.0, seed + 3));
    }

    private static boolean cavePool(int u, int v, int x, int z, double W, boolean lava, int seed) {
        if (u * u + v * v <= 20 || u > 26 || Math.abs(v) > W - 2) return false;
        if (lava && Math.abs(v) < 3) return false;                                // the path stays dry by the lava
        return noise2(x / 6.0, z / 6.0, seed + 4) > (lava ? 0.5 : 0.56);
    }

    /**
     * Both caves are one mid grey-purple rock with a few lighter patches; the lava's orange and the water's teal tell
     * them apart. Toward the mouth the rock lightens and old masonry shows through, so the corridor's arch grows out
     * of the cave instead of sitting on it.
     */
    private static Mat caveRock(int u, int x, int y, int z, int seed) {
        double n = noise2((x + y) / 4.0, (z - y) / 4.0, seed + 6);
        int toMouth = CAVE_MOUTH - u;
        if (toMouth <= 4) {
            double t = (5 - toMouth) / 5.0;                                       // 0.2 .. 1 at the arch
            if (hash(x, y, z) < 0.28 * t) return Mat.BRICK;
            if (n > 0.72 - 0.4 * t) return Mat.CAVE_ROCK_LIGHT;
        }
        return n > 0.72 ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
    }

    // ------------------------------------------------------------------ module: floating island

    /**
     * Dream Land's puff-ball trees (SR2 9:47): a trunk under a round, fluffy purple crown, wisteria hanging from the
     * crown's rim. One per 8x8 cell at most, kept off the paths; null where there is no tree.
     *
     * <p>Round, not boxy (user, #91 round 3): each crown is a main ball plus two or three side lobes, its radius 2.6-3.9
     * blocks and its surface lumpy, so the edges step irregularly. A crown may reach past its own cell, so every block
     * looks at the trees of the neighbouring cells too (judging only its own cell cut crowns off flat at the cell edge).
     */
    private static Mat dreamTree(int du, int dv, int h, int cx, int cz, int R, int[][] entries, int x, int y, int z,
                                 int[] pond, int[] terrace, int tr) {
        int gx0 = Math.floorDiv(du, 8), gz0 = Math.floorDiv(dv, 8);
        Mat hang = null;
        for (int gx = gx0 - 1; gx <= gx0 + 1; gx++) for (int gz = gz0 - 1; gz <= gz0 + 1; gz++) {
            int tx = gx * 8 + 4, tz = gz * 8 + 4;
            double trr = Math.sqrt(tx * tx + tz * tz), tpath = Double.MAX_VALUE;
            for (int[] e : entries) tpath = Math.min(tpath, segDist(cx + tx, cz + tz, cx, cz, e[0], e[1]));
            // round 9: more trees (thinner and smaller kinds stand closer to the paths)
            if (hash(gx, 13, gz + R) >= 0.72 || trr <= 9 || trr >= R - 8 || tpath <= 7.0) continue;
            // the crown reaches ~6 out: keep it off the pond and clear of the terrace and its bounce flight
            if (pond != null && Math.hypot(cx + tx - pond[0], cz + tz - pond[1]) < 9.5) continue;
            if (terrace != null && Math.hypot(cx + tx - terrace[0], cz + tz - terrace[1]) < tr + 9) continue;
            // #93 round 9 ("one wisteria type repeated"): four kinds of tree. 0 the puff-ball (most), 1 a tall slender
            // spire hung with glow vines, 2 a squat glowing mushroom tree with a flat cap, 3 a small round bush tree
            int kind = hash(gx, 41, gz + R) < 0.45 ? 0 : (int) (1 + hash(gx, 43, gz + R) * 3);
            int trunk = kind == 1 ? 7 + (int) (hash(gx, 19, gz + R) * 3) : kind == 2 ? 3 + (int) (hash(gx, 19, gz + R) * 2)
                    : kind == 3 ? 2 : 4 + (int) (hash(gx, 19, gz + R) * 3);
            double rc = kind == 1 ? 1.8 + 0.5 * hash(gx, 21, gz + R) : kind == 2 ? 3.6 + 0.8 * hash(gx, 21, gz + R)
                    : kind == 3 ? 1.9 + 0.4 * hash(gx, 21, gz + R) : 2.6 + 1.3 * hash(gx, 21, gz + R);
            double hc = trunk + rc * 0.55;
            int dx = du - tx, dz = dv - tz;
            if (gx == gx0 && gz == gz0 && dx == 0 && dz == 0 && h >= 1 && h <= trunk) return Mat.LOG;
            if (kind == 1) {
                // a spire: a narrow cone of canopy from the trunk's top half up, glow vines hanging off its rim
                double rd = Math.sqrt(dx * dx + dz * dz), ht = h - trunk / 2.0, tall = trunk * 0.9 + 3;
                if (ht >= 0 && ht <= tall && rd <= rc * (1 - ht / (tall + 0.5)) + 0.6 + 0.5 * (noise2(x / 2.0, z / 2.0, 73) - 0.5)) return Mat.CHERRY;
                if (hang == null && h >= 2 && rd >= 1.5 && rd <= rc + 1.2 && hash(x, 47, z) < 0.28) {
                    double ht1 = ht + 1;
                    if (ht1 >= 0 && ht1 <= tall && rd <= rc * (1 - ht1 / (tall + 0.5)) + 0.6 + 0.5 * (noise2(x / 2.0, z / 2.0, 73) - 0.5)) hang = Mat.GLOW_VINE;
                }
                continue;
            }
            if (kind == 2) {
                // a mushroom: a flat round cap, one or two thick, with glowing spots under it
                double rd = Math.sqrt(dx * dx + dz * dz);
                double edge = rc + 0.6 * (noise2(x / 2.0, z / 2.0, 75) - 0.5);
                if ((h == trunk + 1 && rd <= edge) || (h == trunk + 2 && rd <= edge - 1.3)) return Mat.CHERRY;
                // round 10: lanterns hanging under the cap, not glowing cubes in it
                if (h == trunk && rd > 1.2 && rd <= edge - 0.6 && hash(x, 49, z) < 0.12) return Mat.HANG_LANTERN;
                continue;
            }
            if (crown(dx, dz, h, rc, hc, gx, gz, R, x, y, z)) return Mat.CHERRY;   // the Dream zone draws CHERRY as dream_canopy
            if (hang == null && dx * dx + dz * dz >= 4 && h >= 2) {
                boolean above1 = crown(dx, dz, h + 1, rc, hc, gx, gz, R, x, y + 1, z);
                // 0.41 of the rim grows a strand: two blocks each now, about as much wisteria as the old 0.5 x 1.65
                if (above1 && hash(x, 17, z) < 0.41) hang = Mat.WISTERIA_TOP;
                // the strand's tail, always under its TOP piece: the flower racemes run on from TOP's bottom edge
                // into this block (one 16x32 drawing cut in two), so a TOP without its tail would end in cut stubs
                else if (!above1 && crown(dx, dz, h + 2, rc, hc, gx, gz, R, x, y + 2, z) && hash(x, 17, z) < 0.41)
                    hang = Mat.WISTERIA;
            }
        }
        return hang;
    }

    /** Inside the lumpy crown of radius rc centred hc above the tree's foot (offset dx, dz): a ball and side lobes. */
    private static boolean crown(int dx, int dz, int h, double rc, double hc, int gx, int gz, int R, int x, int y, int z) {
        double bump = 0.9 * (noise2((x + y * 0.7) / 2.3, (z - y * 0.5) / 2.3, 71) - 0.5);
        double dy = h - hc;
        if (Math.sqrt(dx * dx + dz * dz + dy * dy * 1.7) < rc + bump) return true;
        int lobes = 2 + (int) (hash(gx, 23, gz + R) * 2);
        for (int k = 0; k < lobes; k++) {
            double a = (hash(gx, 25 + k, gz + R) + k / (double) lobes) * Math.PI * 2;
            double lr = rc * (0.55 + 0.2 * hash(gx, 29 + k, gz + R));
            double ox = Math.cos(a) * rc * 0.75, oz = Math.sin(a) * rc * 0.75, oy = -0.6 + 1.4 * hash(gx, 31 + k, gz + R);
            double ex = dx - ox, ez = dz - oz, ey = dy - oy;
            if (Math.sqrt(ex * ex + ez * ez + ey * ey * 1.7) < lr + bump) return true;
        }
        return false;
    }

    /**
     * A raised terrace on an island, its grass top {@code top} blocks above the island floor, and the bounce bloom at its
     * foot that flings a player up to it: centre (x, z), radius r, bloom at (bx, floor + 1, bz).
     */
    public record Ledge(String island, int x, int z, int r, int floor, int top, int bx, int bz) {}

    private final List<Ledge> ledges = new ArrayList<>();

    public List<Ledge> ledges() { return Collections.unmodifiableList(ledges); }

    /** Terrace height above the island floor: within a bounce bloom's reach (about 7 blocks of rise). */
    static final int LEDGE_TOP = 5;

    /** Island spots kept flat and clear for the features: {x, z, radius}. */
    private final List<int[]> islandKeep = new ArrayList<>();

    private static double pathDist(int x, int z, int cx, int cz, int[][] entries) {
        double d = Double.MAX_VALUE;
        for (int[] e : entries) d = Math.min(d, segDist(x, z, cx, cz, e[0], e[1]));
        return d;
    }

    /**
     * A spot on the island for a feature of radius {@code r}: about {@code dist} out from the centre, {@code clear}
     * blocks off every path and every kept spot (anchors, warp pads, other features); {@code null} if none.
     */
    private int[] islandSpot(int cx, int cz, int R, int[][] entries, double dist, double r, double clear, int salt) {
        int start = (int) (hash(cx, salt, cz) * 24);
        for (int k = 0; k < 24; k++) {
            double ang = Math.toRadians((start + k) * 15 + 7);
            int x = cx + (int) Math.round(dist * Math.cos(ang)), z = cz + (int) Math.round(dist * Math.sin(ang));
            if (pathDist(x, z, cx, cz, entries) < r + clear) continue;
            boolean ok = true;
            for (int[] q : islandKeep) if (Math.hypot(x - q[0], z - q[1]) < r + q[2] + clear) { ok = false; break; }
            if (ok) return new int[]{x, z};
        }
        return null;
    }

    /**
     * A floating rock island of radius {@code R} with a grass top at {@code F}: paved paths from the centre to each
     * entry point, a ring of broken columns, shrubs and plants away from the paths, and a keel tapering to a glow.
     * Off the paths the ground is broken up: low grass mounds, broken masonry outcrops, a small pond and a raised
     * terrace with a bounce bloom at its foot; the keel's underside is lumpy, deeper in some places than others.
     * Dream Land's islands have its lilac soil under the grass.
     */
    private void island(String name, LabyrinthZone zn, int cx, int cz, int R, int F, int[][] entries) {
        ZonePalette p = ZonePalette.of(zn);
        boolean dream = zn == LabyrinthZone.DREAM;
        int D = Math.min(30, F - 40);
        int q = (int) (R * 0.5);
        int[][] anchorsAt = {{cx + q, cz - q / 2}, {cx - q, cz + q / 2}, {cx + q / 3, cz + q}};
        for (int[] a : anchorsAt) islandKeep.add(new int[]{a[0], a[1], 3});
        // the raised terrace and its bounce bloom (toward the island centre)
        int tr = R >= 36 ? 5 : 4;
        int[] t = null;
        for (double f : new double[]{0.58, 0.5, 0.66, 0.44, 0.72}) {
            t = islandSpot(cx, cz, R, entries, R * f, R >= 36 ? tr + 3 : tr + 1.5, R >= 36 ? 4 : 1.5, 91);
            if (t != null) break;
        }
        int[] bloom = null;
        if (t != null) {
            double ux = cx - t[0], uz = cz - t[1], ul = Math.max(1, Math.hypot(ux, uz));
            // the 2x2 bloom (bloom = its north-west block), its middle 2.5 out from the terrace's edge
            bloom = new int[]{(int) Math.round(t[0] + ux / ul * (tr + 2.5)) - 1, (int) Math.round(t[1] + uz / ul * (tr + 2.5)) - 1};
            islandKeep.add(new int[]{t[0], t[1], tr + 3});
            ledges.add(new Ledge(name, t[0], t[1], tr, F, LEDGE_TOP, bloom[0], bloom[1]));
        }
        int[] pond = null;
        for (double f : new double[]{0.36, 0.45, 0.3, 0.55}) {
            pond = islandSpot(cx, cz, R, entries, R * f, 3, R >= 36 ? 3 : 2, 93);
            if (pond != null) break;
        }
        if (pond != null) islandKeep.add(new int[]{pond[0], pond[1], 4});
        final int[] T = t, B = bloom, P = pond;
        modules.add(new Module(name, zn, "island", cx - R, F - D, cz - R, cx + R, F + 9, cz + R));
        add(cx - R - 3, F - (int) (D * 1.3) - 2, cz - R - 3, cx + R + 3, F + 9, cz + R + 3, (x, y, z) -> {
            int du = x - cx, dv = z - cz, h = y - F;
            double rr = Math.sqrt(du * du + dv * dv);
            double path = dream ? dreamPath(x, z, cx, cz, entries) : pathDist(x, z, cx, cz, entries);
            // Dream Land's rim (layered terrain): half of it a raised curved planter behind a colonnade, the other half a
            // pierced balustrade looking out over the cloud sea
            boolean planterSide = dream && angle(du, dv) < 180;
            boolean nearBloom = B != null && x >= B[0] - 2 && x <= B[0] + 3 && z >= B[1] - 2 && z <= B[1] + 3;
            boolean inPond = P != null && Math.hypot(x - P[0], z - P[1]) < 2.6 + 0.9 * noise2(x / 2.0, z / 2.0, 61);
            // ground height above F off the paths: the terrace, broken masonry, low mounds
            int g = 0;
            Mat gTop = p.ground();
            boolean free = path > 5.5 && rr > 9.5 && rr < R - 7 && !nearBloom && !inPond && (P == null || Math.hypot(x - P[0], z - P[1]) > 4.5);
            if (T != null && Math.hypot(x - T[0], z - T[1]) < tr + 0.9 * (noise2(x / 2.5, z / 2.5, 59) - 0.5)) {
                g = LEDGE_TOP;
            } else if (free && hash(x >> 2, 71, z >> 2) < 0.07 && hash(x, 72, z) < 0.6) {
                g = 1 + (hash(x, 73, z) < 0.35 ? 1 : 0);   // broken masonry blocks
                gTop = hash(x, 74, z) < 0.5 ? p.wall() : p.trim();
            } else if (planterSide && rr >= R - 4.5 && rr < R - 2.5 && path > 3.5) {
                g = 2;                                          // the curved planter's bed
            } else if (free && dream) {
                // gentle flower mounds up to 4 high that the paths wind over and between
                double n = noise2(x / 9.0, z / 9.0, 51 + R);
                g = Math.max(0, Math.min(4, (int) Math.round((n - 0.46) * 9)));
            } else if (free) {
                double n = noise2(x / 8.0, z / 8.0, 51 + R);
                g = n > 0.8 ? 2 : n > 0.64 ? 1 : 0;
            }
            if (h > 0) {
                if (rr > R - 1) return null;
                if (h <= g) {
                    if (planterSide && g == 2 && rr < R - 3.9 && rr >= R - 4.5) return h == g ? p.band() : p.trim();   // its retaining curb
                    if (h == g) return gTop;
                    if (g == LEDGE_TOP && h == 1) return p.trim();
                    return dream && gTop == p.ground() && h >= g - 2 ? Mat.SOIL : p.wall();
                }
                if (B != null && (x == B[0] || x == B[0] + 1) && (z == B[1] || z == B[1] + 1) && h == 1) return Mat.BOUNCE;
                if (inPond) return null;
                int hg = h - g;   // height above this column's ground
                double a = angle(du, dv);
                if (dream && !planterSide && rr >= R - 2 && path > 3.5) {
                    // a low curb with balusters standing on it (every other block), so nothing hangs over a gap
                    if (h == 1) return p.band();
                    if (h == 2) return ((x + z) & 1) == 0 ? p.trim() : null;
                }
                if (planterSide && rr >= R - 6.2 && rr < R - 4.8 && path > 5) {
                    double cs = nearestSlot(a, 6, 12);
                    if (lateral(rr, a, cs) < 0.8 && h <= 6) return h == 1 || h == 6 ? p.band() : p.trim();
                    if (h == 7) return p.band();
                    if (h < 7) return null;
                }
                double slot = nearestSlot(a, 15, 30);
                if (rr >= R - 6.5 && rr < R - 4.5 && lateral(rr, a, slot) < 1.0) {
                    double sx = cx + (R - 5.5) * Math.cos(Math.toRadians(slot)), sz = cz + (R - 5.5) * Math.sin(Math.toRadians(slot));
                    double sp = Double.MAX_VALUE;
                    for (int[] e : entries) sp = Math.min(sp, segDist((int) Math.round(sx), (int) Math.round(sz), cx, cz, e[0], e[1]));
                    if (sp > 7) {
                        int top = 3 + (int) (hash((int) slot, 5, R) * 5);
                        if (h <= top) return h == top ? p.band() : p.trim();
                    }
                }
                if (path < 4.5 || rr < 7.5) return null;
                if (p.canopy() != null && dream) {
                    Mat tm = dreamTree(du, dv, h, cx, cz, R, entries, x, y, z, P, T, tr);
                    if (tm != null) return tm;
                } else if (p.canopy() != null) {
                    int gx = Math.floorDiv(du, 7), gz = Math.floorDiv(dv, 7);
                    double bx = gx * 7 + 3.5, bz = gz * 7 + 3.5, brr = Math.sqrt(bx * bx + bz * bz), bpath = Double.MAX_VALUE;
                    // the whole shrub stands or none of it: judged at its centre with room for its radius
                    for (int[] e : entries) bpath = Math.min(bpath, segDist((int) Math.round(cx + bx), (int) Math.round(cz + bz), cx, cz, e[0], e[1]));
                    if (hash(gx, 11, gz + R) < 0.6 && brr > 11 && brr < R - 10 && bpath > 8.5 && clearOf(du, dv, 7, cx, cz, P, T, tr)) {
                        double d = Math.sqrt((du - bx) * (du - bx) + (dv - bz) * (dv - bz) + (h - 2) * (h - 2) * 1.6);
                        if (d < 1.9) return p.canopy();
                    }
                }
                if (hg == 1 && gTop == p.ground() && p.plant() != null && !nearBloom) {
                    double ph = hash(x, 8, z);
                    if (ph < (dream ? 0.38 : 0.3)) return p.plant();
                    if (ph < (dream ? 0.45 : 0.34)) return dream ? Mat.PURPLE_FLOWER : Mat.FERN;
                }
                return null;
            }
            double depth = -h;
            // a lumpy keel: deeper in some places than others, bulges on its flanks
            double Dc = D * (1 + 0.5 * (noise2(du / 9.0, dv / 9.0, 43 + R) - 0.5));
            if (depth > Dc) return null;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / Dc), 0.8) + 2.2 * (noise2(du / 6.0, dv / 6.0 + h / 5.0, 31) - 0.5)
                    + 3.0 * (noise2(du / 11.0 + 3, dv / 11.0, 37 + R) - 0.5) * Math.min(1, depth / 4.0);
            if (h == 0) allowed = Math.max(allowed, R - 0.5);
            if (rr > allowed) return null;
            if (h == 0) {
                if (rr > allowed - 1.5) return p.trim();
                if (inPond) return Mat.WATER;
                if (g > 0) return dream && gTop == p.ground() ? Mat.SOIL : p.wall();
                if (path < 2.5) return rr < 3 ? p.inlay() : p.floor();
                return hash(du, 0, dv) < 0.35 ? p.groundAlt() : p.ground();
            }
            if (depth > Dc - 3) return rr < 3 ? p.light() : p.wallBack();
            if (rr > allowed - 1.2 && Math.floorMod(h, 7) == 3) return p.band();
            if (dream && depth < 2.5 + 1.5 * noise2(x / 3.0, z / 3.0, 63)) return Mat.SOIL;
            return depth < 3 ? p.wall() : p.wallBack();
        });
        anchor(name, anchorsAt[0][0], F, anchorsAt[0][1], 7);
        anchor(name, anchorsAt[1][0], F, anchorsAt[1][1], 7);
        anchor(name, anchorsAt[2][0], F, anchorsAt[2][1], 7);
    }

    /**
     * Distance to Dream Land's paths, which wind: the point is swayed sideways by up to 3.5 before measuring, less so
     * near the island's centre and its entries, so the paths still meet the bridges and the middle straight.
     */
    private static double dreamPath(int x, int z, int cx, int cz, int[][] entries) {
        double toEnd = Math.hypot(x - cx, z - cz);
        for (int[] e : entries) toEnd = Math.min(toEnd, Math.hypot(x - e[0], z - e[1]));
        double amp = 3.5 * smooth01((toEnd - 6) / 10.0);
        double wx = x + amp * Math.sin(z / 7.0 + 1.3), wz = z + amp * Math.sin(x / 7.0 + 0.4);
        return pathDist((int) Math.round(wx), (int) Math.round(wz), cx, cz, entries);
    }

    /**
     * Dream Land's great amethyst basin (layered terrain): sunk 6 into the central island, ringed by curved steps one
     * high, an amethyst floor with crystals growing out of it.
     */
    private void dreamBasin(int cx, int cz, int R, int F, int[][] entries) {
        int[] b = null;
        for (double f : new double[]{0.42, 0.5, 0.34, 0.58, 0.26}) {
            for (double c : new double[]{2, 0.5}) { b = islandSpot(cx, cz, R, entries, R * f, 8, c, 97); if (b != null) break; }
            if (b != null) break;
        }
        if (b == null) throw new IllegalStateException("no room for Dream Land's amethyst basin");
        final int bx = b[0], bz = b[1];
        islandKeep.add(new int[]{bx, bz, 9});
        ZonePalette p = ZonePalette.of(LabyrinthZone.DREAM);
        add(bx - 9, F - 9, bz - 9, bx + 9, F + 10, bz + 9, (x, y, z) -> {
            double r = Math.hypot(x - bx, z - bz) + 0.5 * (noise2(x / 3.0, z / 3.0, 99) - 0.5);
            if (r >= 7.8) return null;
            int h = y - F, top = r < 3 ? -6 : Math.min(0, -6 + (int) ((r - 3) / 0.8));
            if (h > top) return h == top + 1 && r < 3 && hash(x, y, z) < 0.35 ? Mat.AMETHYST_CLUSTER : Mat.AIR;
            if (h == top) return r < 3 ? Mat.AMETHYST : top == 0 ? null : Math.floorMod((int) Math.round((r - 3) / 0.8), 2) == 0 ? p.trim() : p.band();
            if (h >= top - 2) return r < 3 ? Mat.AMETHYST : p.wall();
            return null;
        });
    }

    /** Whether the tree or shrub of the {@code cell}-wide grid cell holding (du, dv) stands clear of the pond and terrace. */
    private static boolean clearOf(int du, int dv, int cell, int cx, int cz, int[] pond, int[] terrace, int tr) {
        double tx = cx + Math.floorDiv(du, cell) * cell + cell / 2.0, tz = cz + Math.floorDiv(dv, cell) * cell + cell / 2.0;
        if (pond != null && Math.hypot(tx - pond[0], tz - pond[1]) < 7.5) return false;
        return terrace == null || Math.hypot(tx - terrace[0], tz - terrace[1]) > tr + 3.5;
    }

    /** Distance from (x, z) to the segment (ax, az)-(bx, bz). */
    static double segDist(int x, int z, int ax, int az, int bx, int bz) {
        double vx = bx - ax, vz = bz - az, wx = x - ax, wz = z - az;
        double len2 = vx * vx + vz * vz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, (wx * vx + wz * vz) / len2));
        double px = ax + t * vx - x, pz = az + t * vz - z;
        return Math.sqrt(px * px + pz * pz);
    }

    // ------------------------------------------------------------------ module: landing

    static final int SIDE_N = 1, SIDE_E = 2, SIDE_S = 4, SIDE_W = 8;

    /** A square platform, half-size {@code N}, on an inverted stepped keel; parapet gaps on the {@code open} sides. */
    private void landing(String name, LabyrinthZone zn, int cx, int cz, int N, int F, int open) {
        ZonePalette p = ZonePalette.of(zn);
        int keel = N / 2 + 3;
        modules.add(new Module(name, zn, "landing", cx - N, F - keel, cz - N, cx + N, F + 4, cz + N));
        add(cx - N, F - keel - 1, cz - N, cx + N, F + 4, cz + N, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, adx = Math.abs(dx), adz = Math.abs(dz), m = Math.max(adx, adz), h = y - F;
            if (h == 0) {
                if (m == N) return p.trim();
                if (dx == 0 || dz == 0) return p.inlay();
                return Math.floorMod(dx + dz, 2) == 0 ? p.floor() : p.floorAlt();
            }
            if (h == -1) return Mat.BRICK;
            if (h < -1) {
                int reach = N + h + 1;
                if (m > reach) return null;
                if (h == -keel || reach <= 1) return p.light();
                return m == reach ? p.wall() : p.wallBack();
            }
            boolean corner = adx == N && adz == N;
            if (corner) return h <= 3 ? p.trim() : h == 4 ? Mat.LANTERN : null;
            if (m == N && h == 1) {
                int side = adz == N ? (dz < 0 ? SIDE_N : SIDE_S) : (dx > 0 ? SIDE_E : SIDE_W);
                int lat = adz == N ? adx : adz;
                if ((open & side) != 0 && lat <= 4) return Mat.AIR;
                return Mat.PSLAB;
            }
            return h <= 4 && m < N ? Mat.AIR : null;
        });
        anchor(name, cx + N / 2, F, cz - N / 2, 3);
    }

    // ------------------------------------------------------------------ module: gate wall (puzzle and shadow doors)

    /**
     * A door wall across a corridor ({@code enclosed}: fills the whole vault) or a freestanding gate across a bridge,
     * at {@code u..u+1}, its doorway 3 wide and {@code dh} high framed in gilded stone. The doorway is left empty and
     * filled by the door mechanism: one plort door slab (3 x 3) or {@code fill} blocks in every doorway cell.
     */
    private void gateWall(String name, LabyrinthZone zn, Frame f, int u, int H, boolean enclosed, int dh, MechKind fill, String gate, int count) {
        ZonePalette p = ZonePalette.of(zn);
        module(name, zn, "gate", f, u, u + 1, -4, 4, H, H + 15);
        local(f, u, u + 1, -6, 6, H + 1, H + 16, (uu, v, y) -> {
            int av = Math.abs(v), h = y - H, layer = uu - u;
            boolean door = av <= 1 && h <= dh && !(dh >= 5 && h == dh && av == 1);
            if (door) return Mat.AIR;
            boolean inside;
            if (enclosed) {
                inside = av <= 4 && (h <= 10 || Math.sqrt(v * v + (h - 10) * (h - 10)) < 4.5);
            } else {
                inside = (av <= 3 && h <= dh + 4) || (av == 4 && h <= dh + 6);
            }
            if (!inside) return null;
            if (layer == 1) return p.wallBack();
            if ((av == 2 && h <= dh + 1) || (av <= 1 && h == dh + 1)) return Mat.BRICK;
            if (v == 0 && h == dh + 2) return p.band();
            if (!enclosed && av == 4) return h == dh + 6 ? p.band() : p.trim();
            if (h == 1) return p.trim();
            if (h == dh + 4) return p.band();
            return p.wall();
        });
        Dir axis = f.alongV(1);
        if (fill == MechKind.PLORT_DOOR) {
            mechs.add(new Mech(f.x(u, 0), H + 1, f.z(u, 0), MechKind.PLORT_DOOR, axis, gate, 0, null));
        } else {
            for (int v = -1; v <= 1; v++) for (int h = 1; h <= dh; h++) {
                if (dh >= 5 && h == dh && v != 0) continue;
                mechs.add(new Mech(f.x(u, v), H + h, f.z(u, v), fill, axis, gate, count, null));
            }
        }
    }

    // ------------------------------------------------------------------ module: beam puzzle

    /**
     * A light source, projectors and an orb at block height {@code y}: {@code pts[0]} the source, the last the orb,
     * the rest projectors, each pair in a straight line. Projectors start turned a quarter off their solution.
     */
    private void beamPuzzle(String gate, int y, int[]... pts) {
        Dir first = toward(pts[0], pts[1]);
        mech(pts[0][0], y, pts[0][1], MechKind.LIGHT_SOURCE, first, gate);
        for (int i = 1; i < pts.length - 1; i++) {
            Dir sol = toward(pts[i], pts[i + 1]), back = toward(pts[i], pts[i - 1]);
            Dir start = sol.clockwise();
            if (start == back) start = sol.clockwise().opposite();
            mechs.add(new Mech(pts[i][0], y, pts[i][1], MechKind.PROJECTOR, start, gate, 0, sol));
        }
        int[] o = pts[pts.length - 1];
        mech(o[0], y, o[1], MechKind.ORB, Dir.NORTH, gate);
    }

    static Dir toward(int[] a, int[] b) {
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        if (dx != 0 && dz != 0) throw new IllegalArgumentException("beam segment not straight");
        return Dir.of(dx, dz);
    }

    /** Statues that open {@code gate} together; each is fed its own species (spec 3). */
    private void statues(String gate, Dir facing, int y, String[] species, int[][] at) {
        String[] parts = new String[species.length];
        for (int i = 0; i < species.length; i++) parts[i] = species[i] + "_" + (i + 1);
        String all = String.join(",", parts);
        for (int i = 0; i < species.length; i++) {
            block(at[i][0], y - 1, at[i][1], Mat.PALE);
            mechs.add(new Mech(at[i][0], y, at[i][1], MechKind.PLORT_STATUE, facing, gate, 0, null, species[i] + "|" + parts[i] + "|" + all));
        }
    }

    private void pod(int x, int y, int z, Dir facing) { mech(x, y, z, MechKind.TREASURE_POD, facing, ""); }

    // ------------------------------------------------------------------ zones

    /** Impossible Sky: the plaza island and the five bridges out of it (3, 4, 5, 7, 8). */
    private void sky() {
        LabyrinthZone S = LabyrinthZone.SKY;
        int F = 80;
        islandKeep.add(new int[]{14, 10, 4});   // the cypress and the pods
        islandKeep.add(new int[]{6, 26, 3});
        islandKeep.add(new int[]{-6, 13, 3});
        island("sky_plaza", S, 0, 20, 28, F, new int[][]{{0, -8}, {28, 20}, {-28, 20}, {-10, 48}});
        cypress(14, F, 10);   // the one tall green cypress of the big island (10:05), off every path
        pod(6, F + 1, 26, Dir.NORTH);
        pod(-6, F + 1, 13, Dir.SOUTH);
        // 7: down to the Prisma Core terrace
        bridge("bridge_7_core", S, new Frame(0, -6, Dir.NORTH), 176, F, CORE_FLOOR);
        // 3: east to the Lava Depths' shortcut (the 8 branch leaves it at x 150)
        bridge("bridge_3_lava", S, new Frame(24, 20, Dir.EAST), 148, F, F, 110, 142);
        // 5: west to Dream Land's gate landing
        bridge("bridge_5_dream", S, new Frame(-24, 20, Dir.WEST), 132, F, LabyrinthZone.DREAM.floor);
        // 4: south to the Waterworks gatehouse
        bridge("bridge_4_water", S, new Frame(-10, 44, Dir.SOUTH), 123, F, 79);
        // 8: the branch to the four-pipe building at the Lava / Sky border
        bridge("bridge_8_pipes", S, new Frame(150, 16, Dir.NORTH), 86, F, F);
    }

    /**
     * Lava Depths (video 9:09-9:21, 11:20-11:26): one natural cave system. The arrival cave opens into a rock tunnel
     * down to the great cave, where a lava river runs across under a stone bridge; a rock tunnel climbs from it to the
     * Impossible Sky. Stone is kept for what the mechanisms need, as ruins sunk into the rock: the statue door, the
     * two vaults and the exit to bridge 3, with a few broken arches and columns in the cave.
     */
    private void lava() {
        LabyrinthZone L = LabyrinthZone.LAVA;
        int FE = 71, FH = L.floor;
        Frame hub = new Frame(300, 20, Dir.WEST);
        Frame c1 = new Frame(300, 240 - CAVE_MOUTH, Dir.NORTH), c2 = new Frame(278, 20, Dir.WEST);
        int len1 = 185 - (CAVE_MOUTH - 13), len2 = 108;
        List<CaveVol> sys = new ArrayList<>();
        sys.add(new TunnelVol(L, c1, len1, FE, FH, true, false, -1, 71));
        sys.add(new HubVol(L, hub, FH, 73));
        sys.add(new TunnelVol(L, c2, len2, FH, 80, false, true, 3, 79));
        caveSystem(sys);
        module("lava_corridor_entry", L, "corridor", c1, 0, len1, -7, 7, FH - 5, FE + 17);
        anchor("lava_corridor_entry", c1.x(len1 / 2, 2), runFloor(len1 / 2, len1, FE, FH), c1.z(len1 / 2, 2), 6);
        module("lava_hub", L, "cave", hub, -27, 27, -26, 26, FH - 8, FH + 27);
        anchor("lava_hub", hub.x(10, -6), FH, hub.z(10, -6), 5);
        anchor("lava_hub", hub.x(-12, -8), FH, hub.z(-12, -8), 5);
        anchor("lava_hub", hub.x(-14, 1), FH, hub.z(-14, 1), 5);
        module("lava_corridor_sky", L, "corridor", c2, 0, len2, -7, 7, FH - 5, 80 + 17);
        anchor("lava_corridor_sky", c2.x(len2 / 2, 2), runFloor(len2 / 2, len2, FH, 80), c2.z(len2 / 2, 2), 6);
        // arrive in a cave; its far end meets the tunnel at a half-buried arch
        cave("lava_entry_cave", L, new Frame(300, 240, Dir.NORTH), FE, true);
        // 3 Rock statues and a Boom statue by the west door open the shortcut to the Impossible Sky
        int[][] at = new int[4][];
        int[] us = {11, 14, 17, 20};
        for (int i = 0; i < 4; i++) at[i] = new int[]{hub.x(us[i], -15), hub.z(us[i], -15)};
        statues(LAVA_STATUE_GATE, hub.alongV(1), FH + 2, new String[]{"rock", "rock", "rock", "boom"}, at);
        gateWall("lava_statue_door", L, c2, 3, FH, true, 3, MechKind.PLORT_DOOR, LAVA_STATUE_GATE, 0);
        roomAt(L, hub, 0, +1, FH, RoomKind.UNSTABLE_VAULT);
        roomAt(L, hub, -17, -1, FH, RoomKind.TREASURE);
    }

    // ------------------------------------------------------------------ module: cave system (Lava Depths)

    /** A volume of a cave system: null outside it, {@link #ROCK} in its rock shell, else what fills the cave there. */
    interface CaveVol {
        int[] box();
        Mat at(int x, int y, int z);
    }

    /** Marker for "rock shell" (resolved to cave rock); never placed itself. */
    private static final Mat ROCK = Mat.CRACK;
    /** Marker for the outermost layer of a rock shell, what is seen from outside (resolved to {@link #volcanic}). */
    private static final Mat SKIN = Mat.GILDED;

    /**
     * The Lava Depths' outside, seen from the other zones: the cave rock, mostly its darker shade, and now and then a
     * glowing magma crack.
     */
    static Mat volcanic(int x, int y, int z) {
        // the zone keeps its one grey-purple rock (#93: no black rock); the outside reads volcanic by its crags,
        // ledges and keel, darker for having few light patches, with a glowing magma crack here and there
        if (hash(x, y + 903, z) < 0.006) return Mat.MAGMA;
        return noise2((x + y * 0.4) / 3.5, (z - y * 0.4) / 3.5, 901) > 0.82 ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
    }

    /** Keels and undersides stop above the cloud sea's safe line (nothing solid below Y34 away from the core). */
    static final int KEEL_MIN_Y = 36;

    /** Ledge bands round a rock face: every 5 up (a wavy line), the face stands 1.5 further out. */
    static double ledge(int x, int y, int z, int seed) {
        return Math.floorMod(y + (int) Math.round(3 * noise2(x / 8.0, z / 8.0, seed + 11)), 5) == 0 ? 1.5 : 0;
    }

    /**
     * Joins cave volumes into one: whatever a volume puts inside itself (air, lava, a column) wins over another's rock
     * shell, so tunnels and caves open into each other wherever they meet.
     */
    private void caveSystem(List<CaveVol> vols) {
        List<CaveVol> all = List.copyOf(vols);
        Shape joined = (x, y, z) -> {
            boolean rock = false, skin = false;
            for (CaveVol c : all) {
                int[] b = c.box();
                if (x < b[0] || x > b[3] || y < b[1] || y > b[4] || z < b[2] || z > b[5]) continue;
                Mat m = c.at(x, y, z);
                if (m == null) continue;
                if (m == ROCK) { rock = true; continue; }
                if (m == SKIN) { skin = true; continue; }
                return m;
            }
            return rock ? caveRock(-1000, x, y, z, 71) : skin ? volcanic(x, y, z) : null;
        };
        for (CaveVol c : all) { int[] b = c.box(); add(b[0], b[1], b[2], b[3], b[4], b[5], joined); }
    }

    private static Mat caveLight(int x, int y, int z, int fl, int cl, double rate) {
        double lh = hash(x, y, z + 5);
        if (y == fl + 1 && lh < rate) return Mat.GLOW_F;
        if (y == cl - 1 && lh < rate * 0.8) return Mat.GLOW_C;
        return null;
    }

    /** Stalactite hanging from a roof at {@code cl} over a floor at {@code fl}, or null. */
    private static boolean stalactite(int x, int y, int z, int fl, int cl) {
        if (hash(x, 7, z) >= 0.06) return false;
        int len = 1 + (int) (hash(x, 8, z) * 4);
        return cl - len > fl + 4 && y >= cl - len;
    }

    /**
     * A rock tunnel along a frame, following a corridor's walkable climb ({@link #runFloor}): rough walls and roof,
     * stalactites, a broken stone rib every 40 blocks, a stone portal at a facade end, and at {@code gateU} a narrow
     * stone doorway in the rock for a gate wall.
     */
    private final class TunnelVol implements CaveVol {
        final ZonePalette p; final Frame f; final int len, f0, f1, gateU, seed; final boolean facadeStart, facadeEnd;
        final int[] box;
        TunnelVol(LabyrinthZone zn, Frame f, int len, int f0, int f1, boolean facadeStart, boolean facadeEnd, int gateU, int seed) {
            this.p = ZonePalette.of(zn); this.f = f; this.len = len; this.f0 = f0; this.f1 = f1; this.gateU = gateU; this.seed = seed;
            this.facadeStart = facadeStart; this.facadeEnd = facadeEnd;
            int xa = f.x(-3, -16), xb = f.x(len + 3, 16), za = f.z(-3, -16), zb = f.z(len + 3, 16);
            box = new int[]{Math.min(xa, xb), Math.min(f0, f1) - 20, Math.min(za, zb), Math.max(xa, xb), Math.max(f0, f1) + 18, Math.max(za, zb)};
        }
        public int[] box() { return box; }
        public Mat at(int x, int y, int z) {
            int u = f.u(x, z), v = f.v(x, z), av = Math.abs(v);
            if (u < -3 || u > len + 3) return null;
            int base = runFloor(Math.max(0, Math.min(len, u)), len, f0, f1), h = y - base;
            if (u < 0 || u > len) {                                       // reach into the cave at an open end
                boolean open = u < 0 ? !facadeStart : !facadeEnd;
                return open && av <= 3 && h >= 1 && h <= 6 ? Mat.AIR : null;
            }
            // the exit portal sits in a rock face: rock flanks it and grows over its edges
            int reachV = 9 + (int) Math.round(5 * noise2(y / 3.0, u / 3.0 + 7, seed + 7));
            int reachH = 16 + (int) Math.round(7 * noise2(v / 3.0 + 20, u / 3.0, seed + 8));
            int reachU = len - 1 - (int) Math.round(4 * noise2(v / 3.0, y / 3.0, seed + 9));
            if (facadeEnd && u >= reachU && !galleryOpening(v, h) && h >= -4 + (av > 6 ? av - 6 : 0) && h <= reachH && av <= reachV) {
                double bury = noise2(x / 3.0, (y + z) / 3.0, seed + 6) + (h - 8) * 0.04 + (av - 4) * 0.07;
                boolean portal = u >= len - 1 && h >= 0 && h <= 16 && av <= 7;
                if (!portal || bury > 0.62) return ROCK;
            }
            // a stone portal where the tunnel meets a bridge or a cave mouth
            if (((facadeStart && u <= 1) || (facadeEnd && u >= len - 1)) && h >= 0 && h <= 16 && av <= 7) {
                int face = u <= 1 ? 0 : len;
                if (galleryOpening(v, h)) {
                    double d = Math.sqrt(v * v + Math.max(0, h - 10) * Math.max(0, h - 10));
                    if (u == face && h > 0 && ((av == 4 && h <= 10) || (h > 10 && d >= 3.6))) return Mat.BRICK;
                    return h == 0 ? p.trim() : Mat.AIR;
                }
                if (h == 16 || av == 7) return p.wallBack();
                return v == 0 && h == 15 ? p.band() : p.trim();
            }
            // the statue door: a narrow stone doorway cut through the rock
            if (gateU >= 0 && u >= gateU - 3 && u <= gateU + 4) {
                if (h >= 1 && galleryOpening(v, h)) return Mat.AIR;
                if (h == 0 && av <= 4) return p.trim();
                if (av <= 9 && h >= -5 && h <= 18) {
                    boolean ring = (av == 5 && h >= 0 && h <= 10) || (h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 5.6);
                    return ring && (u == gateU - 3 || u == gateU + 4) ? p.wall() : ROCK;
                }
                return null;
            }
            double W = 4.6 + 2.6 * noise2(x / 7.0, z / 7.0, seed);
            int fl = base + (av > 2 ? (int) Math.round(Math.max(0, av - (W - 2.5)) * 0.7) : 0);
            double k = Math.min(1, av / W);
            int cl = base + 6 + (int) Math.round((4 + 4 * noise2(x / 6.0, z / 6.0, seed + 1)) * Math.sqrt(Math.max(0, 1 - k * k))
                    + 1.2 * noise2(x / 3.0, z / 3.0, seed + 2));
            boolean inside = av < W && y > fl && y < cl;
            if (inside) {
                // a broken stone rib across the tunnel, an old arch the rock has grown over
                if (Math.floorMod(u - 20, 40) == 0 && (av >= W - 1.6 || y >= cl - 1) && hash(x, y, z) > 0.3)
                    return y <= fl + 1 ? p.trim() : p.wall();
                if (stalactite(x, y, z, fl, cl)) return ROCK_SOLID;
                Mat g = caveLight(x, y, z, fl, cl, 0.025);
                return g != null ? g : Mat.AIR;
            }
            // the shell seen from outside: underneath, a keel drawn in in steps
            double shell0 = W + 3 + 1.5 * noise2(x / 4.0, (base + 40) / 4.0, seed + 3);
            double shell = W + 3 + 1.5 * noise2(x / 4.0, (y + 40) / 4.0, seed + 3);
            int top = 11 + (int) Math.round(7 * noise2(x / 6.0, z / 6.0, seed + 4)) - (int) Math.max(0, av - W);
            int bottom = Math.max(Math.max(-16, KEEL_MIN_Y - base), -3 - 3 * (int) Math.floor(Math.max(0, shell0 - av) / 2.2)
                    - (int) Math.round(2 * noise2(x / 5.0 + 9, z / 5.0, seed + 5)));
            int topH = Math.max(top, cl - base + 2);
            if (av <= shell && h >= bottom && h <= topH) return av > shell - 1.6 || h < bottom + 2 || h > topH - 1 ? SKIN : ROCK;
            return null;
        }
    }

    /** Rock placed inside a cave (stalactites, boulders): wins over a neighbouring cave's air. */
    private static final Mat ROCK_SOLID = Mat.CAVE_ROCK;

    /**
     * The great cave of the Lava Depths around the old hub (frame u west, v north): a wide, round-cornered cave, a
     * lava river across its north half (5 or more blocks from the path to the west door) under a stone bridge on the
     * way to the north vault, a broken stone arch over the arrival path and a few broken columns. Its walls stop short
     * of the two vaults and the statue door, so those sit in the rock.
     */
    private final class HubVol implements CaveVol {
        final ZonePalette p; final Frame f; final int FH, seed; final int[] box;
        final int[][] columns = {{-19, -3, 6}, {16, 4, 4}, {-6, -15, 8}, {-22, 2, 3}};
        HubVol(LabyrinthZone zn, Frame f, int FH, int seed) {
            this.p = ZonePalette.of(zn); this.f = f; this.FH = FH; this.seed = seed;
            int xa = f.x(-38, -38), xb = f.x(38, 38), za = f.z(-38, -38), zb = f.z(38, 38);
            box = new int[]{Math.min(xa, xb), FH - 30, Math.min(za, zb), Math.max(xa, xb), FH + 30, Math.max(za, zb)};
        }
        public int[] box() { return box; }
        double radius(int u, int v, int x, int z) {
            double sc = 1 + 0.16 * (noise2(x / 9.0, z / 9.0, seed) - 0.5);
            double A = 26 * sc, B = 23 * sc;
            if (u > 0 && Math.abs(v) <= 16) A = Math.min(A, 21.5);     // the statue door stays in the rock
            // the vaults' passages run through rock
            if ((v > 0 && Math.abs(u) <= 9) || (v < 0 && u >= -26 && u <= -8)) B = Math.min(B, 19.5);
            double e = Math.pow(Math.abs(u) / A, 4) + Math.pow(Math.abs(v) / B, 4);
            double r = Math.pow(e, 0.25);
            // the statues and the vault passages always open onto the cave
            if (statueGround(u, v) || (Math.abs(u) <= 2 && v >= 12 && v <= 19) || (u >= -19 && u <= -15 && v >= -19 && v <= -12))
                return Math.min(r, 0.85);
            return r;
        }
        /** The statues stand on level ground well inside the cave. */
        boolean statueGround(int u, int v) { return u >= 8 && u <= 23 && v >= -19 && v <= -11; }
        /** Level ground where a door, tunnel or vault passage meets the cave. */
        boolean level(int u, int v) {
            return statueGround(u, v) || (u > 12 && Math.abs(v) <= 5) || (Math.abs(u) <= 5 && Math.abs(v) > 12)
                    || (v < -12 && u >= -22 && u <= -12);
        }
        /** Signed distance across the lava river (its centre line winds through the cave's north half). */
        double river(int u, int v) { return v - (11.5 + 2 * Math.sin(u / 6.0)); }
        /** The river's half width: broad under the cave's middle, narrower towards the statue door. */
        double riverHalf(int u, int x, int z) { return (u > 8 ? 3.5 : 5.0) + 1.2 * noise2(x / 7.0, z / 7.0, seed + 4); }
        /** Radius at frame cell (u, v). */
        double rr(int u, int v) { return radius(u, v, f.x(u, v), f.z(u, v)); }
        /** The cave roof over frame cell (u, v). */
        int roof(int u, int v) {
            int x = f.x(u, v), z = f.z(u, v);
            double r = rr(u, v);
            return FH + 5 + (int) Math.round(17 * Math.sqrt(Math.max(0, 1 - r * r)) + 2 * noise2(x / 4.0, z / 4.0, seed + 1));
        }
        /**
         * Lava falls where the river meets the cave wall at both its ends (#93 round 8, SR2 9:10 / 11:22): a 2-wide sheet
         * of falling lava down the last cell of open cave, fed by a source set into the rock just behind it. 1 at a fall
         * column, 2 at its source cell in the wall, else 0. {@code s} is the end's direction along u.
         */
        int fall(int u, int v) {
            for (int[] e : FALLS) {
                if (v < e[1] || v > e[1] + 1 || Math.abs(u - e[0]) > 5) continue;
                int s = e[2];
                if (rr(u, v) < 1 && rr(u + s, v) >= 1) return 1;
                if (rr(u, v) >= 1 && rr(u - s, v) < 1) return 2;
            }
            return 0;
        }
        /** The lava river's surface, down in its gorge, relative to the walk. */
        static final int RIVER_H = -7;
        /** {u near the river's end, first v of the sheet, direction}: the river's east end and west end. */
        final int[][] FALLS = {{20, 10, 1}, {-24, 12, -1}};
        public Mat at(int x, int y, int z) {
            int u = f.u(x, z), v = f.v(x, z), h = y - FH;
            if (Math.abs(u) > 38 || Math.abs(v) > 38) return null;
            int fk = fall(u, v);
            if (fk == 1 && h > RIVER_H && y < roof(u, v)) return Mat.FALL_LAVA;
            if (fk == 1 && (h == RIVER_H || h == RIVER_H - 1)) return Mat.LAVA;   // it lands in the river down in its gorge
            if (fk == 2) {
                int src = roof(u - (u > 0 ? 1 : -1), v) - 1;
                if (y == src) return Mat.LAVA;
                if (y > src && y <= src + 2) return ROCK_SOLID;   // keep the source capped even where the shell thins
            }
            double rr = radius(u, v, x, z);
            double rv = river(u, v);
            double rw = riverHalf(u, x, z);
            boolean lv = level(u, v);
            // the ground in levels (SR2 footage review P0, layered terrain): the river runs in a gorge (RIVER_H), a
            // ledge (-4) steps down to it on each side, the walk (0), and a raised shelf (+4) round the cave's rim
            double ledgeW = rw + 3 + 0.8 * (noise2(x / 3.0, z / 3.0, seed + 13) - 0.5);
            boolean riverHere = Math.abs(rv) < rw && rr < 1 && !lv;
            int off = riverHere ? RIVER_H : !lv && rr < 1 && Math.abs(rv) < ledgeW ? -4
                    : !lv && rr > 0.86 + 0.03 * noise2(x / 4.0, z / 4.0, seed + 14) ? 4 : 0;
            // the stone bridge on the way to the north vault (an arched belly over the gorge) and a broken one upstream
            boolean bridge = Math.abs(u) <= 3 && Math.abs(rv) < ledgeW + 1 && rr < 1;
            boolean broken = u >= -14 && u <= -11 && rr < 1 && Math.abs(rv) < ledgeW + 1
                    && Math.abs(rv) > rw - 1.0 - 2.0 * hash(u, 17, (int) Math.round(rv));
            int belly = -1 - (int) Math.round(7 * Math.pow(Math.min(1, Math.abs(rv) / (ledgeW + 1)), 3));
            int fl = FH + off;
            int cl = FH + 5 + (int) Math.round(17 * Math.sqrt(Math.max(0, 1 - rr * rr)) + 2 * noise2(x / 4.0, z / 4.0, seed + 1));
            if (rr < 1 && y > fl - (riverHere ? 1 : 0) && y < cl) {
                if (bridge || broken) {
                    if (h == 0) return Math.abs(u) == 3 || u == -14 || u == -11 ? p.trim() : p.wall();
                    if (h == 1 && (Math.abs(u) == 3 || u == -14 || u == -11) && hash(x, y, z) > 0.25) return p.trim();
                    if (h < 0 && h >= belly) return p.wall();
                }
                if (riverHere && h == RIVER_H) return Mat.LAVA;
                // a ruin wall leaning into the gorge's south cliff, a window in it
                if (u >= 6 && u <= 13 && h >= RIVER_H && h <= 3 && Math.abs(rv + rw + 2.2 + 0.4 * (h + 2)) < 0.7
                        && !((u == 9 || u == 10) && h >= -3 && h <= -1)) return h == 3 || u == 6 || u == 13 ? Mat.BRICK : Mat.PALE;
                // broken columns
                for (int[] c : columns) {
                    double d = Math.hypot(u - c[0], v - c[1]);
                    if (d < 1.3 && h >= 1 && h <= c[2] - (d > 0.8 && hash(x, y, z) < 0.4 ? 1 : 0))
                        return h == 1 || h == c[2] ? p.trim() : p.wall();
                }
                // a broken arch over the arrival path: two pillars, half its head fallen
                if (v == -17 || v == -18) {
                    int au = Math.abs(u);
                    if (au >= 4 && au <= 5 && h >= 1 && h <= (u < 0 ? 5 : 8)) return h == 1 ? p.trim() : p.wall();
                    double d = Math.sqrt(u * u + (h - 8) * (h - 8));
                    if (h >= 8 && d >= 3.5 && d < 5.4 && u >= 0) return p.trim();
                }
                if (rr < 0.85 && stalactite(x, y, z, fl, cl) && !bridge && !broken) return ROCK_SOLID;
                if (y == fl + 1 && !riverHere && !lv && rr > 0.55 && rr < 0.95 && hash(x, 11, z) < 0.025) return ROCK_SOLID;   // rubble
                Mat g = riverHere || bridge || broken ? null : caveLight(x, y, z, fl, cl, 0.02);
                return g != null ? g : Mat.AIR;
            }
            if (riverHere && h == RIVER_H - 1) return Mat.LAVA;
            // the shell seen from outside: underneath, a keel drawn in in steps
            double shell0 = 1 + (3.5 + 1.5 * noise2(x / 4.0, z / 4.0, seed + 2)) / 22.0;
            double shell = shell0;
            int bottom = Math.max(KEEL_MIN_Y - FH, -6 - 3 * (int) Math.floor(Math.max(0, shell0 - rr) * 22 / 2.2)
                    - (int) Math.round(2 * noise2(x / 5.0 + 9, z / 5.0, seed + 5)));
            bottom = Math.min(bottom, Math.min(0, off) - 3);                     // always rock under the gorge
            // its top: rounded shoulders in steps of 3 over the cave's roof, not a flat lid on sheer sides
            int topH = Math.min(26 + (int) (2 * noise2(x / 5.0, z / 5.0, seed + 3)),
                    7 + 3 * (int) Math.floor(20 * Math.sqrt(Math.max(0, 1 - Math.pow(rr / (shell0 + 0.06), 2))) / 3.0)
                            + (int) Math.round(1.5 * noise2(x / 4.0, z / 4.0, seed + 12)));
            if (rr <= shell && h >= bottom && h <= topH)
                return (shell - rr) * 22 < 1.6 || h < bottom + 2 || h > topH - 1 ? SKIN : ROCK;
            return null;
        }
    }

    /** Waterworks: Starlight arrival hall, corridor to the hub, statue door, junction and gatehouse to bridge 4. */
    private void water() {
        LabyrinthZone W = LabyrinthZone.WATER;
        int FE = 79, FH = W.floor;
        // arrive in a dim purple-grey cave with shallow pools; its far end meets the corridor at a half-buried arch
        Frame ce = new Frame(-140, 450 - CAVE_MOUTH, Dir.NORTH);
        corridor("water_corridor_entry", W, ce, 150 - (CAVE_MOUTH - 13), FE, FH, true, false);
        // the route alternates (SR2 footage review P0): the low wet grotto, then a glass tube with water all round it and
        // overhead, then the tall domed pool hall
        glassTube(W, ce, 40, 76, FE);
        cave("water_entry_cave", W, new Frame(-140, 450, Dir.NORTH), FE, false);
        Frame hub = new Frame(-140, 265, Dir.EAST);
        hall("water_hub", W, hub, 24, 20, FH, OPEN_UP | OPEN_VP | OPEN_VN, Theme.WATER_FOUNTAIN);
        // Angler, Puddle and Tabby statues by the east door open the way to the Impossible Sky
        int[][] at = new int[3][];
        int[] us = {12, 16, 20};
        for (int i = 0; i < 3; i++) at[i] = new int[]{hub.x(us[i], -13), hub.z(us[i], -13)};
        statues(WATER_STATUE_GATE, hub.alongV(1), FH + 2, new String[]{"angler", "puddle", "tabby"}, at);
        Frame c2 = new Frame(-118, 265, Dir.EAST);
        corridor("water_corridor_east", W, c2, 102, FH, FH, false, false);
        gateWall("water_statue_door", W, c2, 3, FH, true, 3, MechKind.PLORT_DOOR, WATER_STATUE_GATE, 0);
        hall("water_junction", W, new Frame(-10, 265, Dir.NORTH), 8, 16, FH, OPEN_UP | OPEN_VN, Theme.PLAIN);
        corridor("water_corridor_north", W, new Frame(-10, 259, Dir.NORTH), 76, FH, 79, false, false);
        hall("water_gatehouse", W, new Frame(-10, 175, Dir.NORTH), 10, 16, 79, OPEN_UP | OPEN_UN, Theme.PLAIN);
        roomAt(W, hub, 18, +1, FH, RoomKind.GATE_VAULT);
        roomAt(W, hub, 18, -1, FH, RoomKind.TREASURE);
    }

    /**
     * A stretch of corridor (u0..u1 on its frame, floor at F) turned into a glass tube through water: a path on a glass
     * floor, a ring of glass, a ring of water 2 thick all round and over it, an outer ring of glass, stone collars every
     * 8 (and at both ends, which seal the water in). The corridor's own walls and vault are cleared along it.
     */
    private void glassTube(LabyrinthZone zn, Frame f, int u0, int u1, int F) {
        ZonePalette p = ZonePalette.of(zn);
        local(f, u0, u1, -9, 9, F - 6, F + 17, (u, v, y) -> {
            int h = y - F, av = Math.abs(v);
            double r = Math.hypot(v, h - 3.5);
            if (h == 0 && av <= 3) return av <= 1 ? Mat.PALE : Mat.GLASS;
            if (r < 4.2 && h >= 1) return Mat.AIR;
            if (r >= 8.2) return Mat.AIR;
            if (u == u0 || u == u1 || Math.floorMod(u - u0, 8) == 0) return r >= 7.2 || r < 5.2 ? p.trim() : p.band();
            if (r < 5.2) return Mat.GLASS;
            if (r < 7.2) return Mat.WATER;
            return Mat.GLASS;
        });
    }

    /** Dream Land: gate landing (5), central island, north and west islands behind 4-projector doors, shortcut 6. */
    private void dream() {
        LabyrinthZone D = LabyrinthZone.DREAM;
        int F = D.floor;
        // 5: the gate landing at the end of the Sky bridge
        landing("dream_gate_landing", D, -165, 20, 11, F, SIDE_E | SIDE_W);
        beamPuzzle(SKY_BEAM_GATE, F + 1, new int[]{-157, 12}, new int[]{-170, 12}, new int[]{-170, 28}, new int[]{-160, 28});
        Frame b5 = new Frame(-174, 20, Dir.WEST);
        bridge("bridge_5_central", D, b5, 30, F, F);
        gateWall("dream_gate_door", D, b5, 3, F, false, 3, MechKind.PLORT_DOOR, SKY_BEAM_GATE, 0);
        islandKeep.add(new int[]{-234, 4, 3});
        islandKeep.add(new int[]{-306, -236, 3});
        islandKeep.add(new int[]{-396, 24, 3});
        island("dream_central", D, -240, 10, 40, F, new int[][]{{-201, 20}, {-270, -17}, {-275, 30}});
        dreamBasin(-240, 10, 40, F, new int[][]{{-201, 20}, {-270, -17}, {-275, 30}});
        pod(-234, F + 1, 4, Dir.EAST);
        // north sub-zone
        Frame bn = new Frame(-270, -13, Dir.NORTH);
        bridge("bridge_dream_north_1", D, bn, 88, F, 96);
        landing("dream_north_landing", D, -270, -110, 11, 96, SIDE_N | SIDE_S);
        beamPuzzle(DREAM_NORTH_GATE, 97, new int[]{-279, -103}, new int[]{-279, -118}, new int[]{-261, -118},
                new int[]{-261, -112}, new int[]{-264, -112}, new int[]{-264, -103});
        Frame bn2 = new Frame(-270, -119, Dir.NORTH);
        bridge("bridge_dream_north_2", D, bn2, 84, 96, 100);
        gateWall("dream_north_door", D, bn2, 3, 96, false, 3, MechKind.PLORT_DOOR, DREAM_NORTH_GATE, 0);
        island("dream_north", D, -300, -230, 42, 100, new int[][]{{-270, -201}});
        pod(-306, 101, -236, Dir.SOUTH);
        // west sub-zone
        Frame bw = new Frame(-272, 30, Dir.WEST);
        bridge("bridge_dream_west_1", D, bw, 30, F, F);
        landing("dream_west_landing", D, -312, 30, 11, F, SIDE_E | SIDE_W);
        beamPuzzle(DREAM_WEST_GATE, F + 1, new int[]{-304, 38}, new int[]{-320, 38}, new int[]{-320, 22},
                new int[]{-305, 22}, new int[]{-305, 25}, new int[]{-303, 25});
        Frame bw2 = new Frame(-321, 30, Dir.WEST);
        bridge("bridge_dream_west_2", D, bw2, 32, F, 96);
        gateWall("dream_west_door", D, bw2, 3, F, false, 3, MechKind.PLORT_DOOR, DREAM_WEST_GATE, 0);
        island("dream_west", D, -390, 30, 40, 96, new int[][]{{-350, 30}, {-364, 60}});
        pod(-396, 97, 24, Dir.EAST);
        // 6: Shadow plort door, then a bridge and a corridor back down to the Waterworks hub
        Frame b6 = new Frame(-361, 60, Dir.EAST);
        bridge("bridge_6_shortcut", D, b6, 217, 96, 96);
        gateWall("dream_shadow_door", D, b6, 6, 96, false, 5, MechKind.SUNDIAL_DOOR, DREAM_SUNDIAL, DREAM_SUNDIAL_COUNT);
        landing("dream_shortcut_node", D, -140, 60, 6, 96, SIDE_W | SIDE_S);
        corridor("corridor_6_waterworks", LabyrinthZone.WATER, new Frame(-140, 64, Dir.SOUTH), 179, 96, LabyrinthZone.WATER.floor, true, false);
    }

    /**
     * The four-pipe building's outside, as the Terrarium sees it (user: the neighbours seen from the Terrarium must look
     * good): stone buttresses tapering up the north, south and west faces, and under the hall a stepped keel drawn in
     * by ledges to a spike. Nothing on or past the east face (x 160+, where #94's ring wall stands), nothing below y 36,
     * the doors and the bridges' decks left clear, the west skirt within 2 of the wall. Sky stone only, no cloud.
     */
    private void pipeBuildingOutside(int cx, int cz, int N, int F) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        int xw = cx - N, zn = cz - N, zs = cz + N;
        add(xw - 2, 40, zn - 2, cx + 9, F + 13, zs + 2, (x, y, z) -> {
            if (x >= 160) return null;
            int h = y - F, dx = x - cx, dz = z - cz;
            // buttresses, 2 out at the foot, 1 out above +5, sloped off at +12
            boolean wB = x < xw && (Math.floorMod(dz + 2, 6) <= 1) && Math.abs(dz) <= N - 2;
            boolean nsB = (z < zn || z > zs) && (x == xw + 1 || x == xw + 2);
            if ((wB || nsB) && h >= -6 && h <= 12) {
                int out = x < xw ? xw - x : z < zn ? zn - z : z - zs;
                int reach = h <= 4 ? 2 : h <= 10 ? 1 : 0;
                if (out <= reach) return h == 0 || h == 4 || h == 10 ? p.band() : p.wallBack();
                return null;
            }
            if (h >= -1 || x < xw || z < zn || z > zs) return null;
            // the keel: ledges 4 deep, each drawn in 2, with ragged lips; a spike under the middle
            int d = -h;
            double rr = Math.max(Math.abs(dx), Math.abs(dz)) * 0.7 + Math.hypot(dx, dz) * 0.3;
            double reach = 11 - 2 * Math.floor((d - 1) / 4.0) + 1.2 * (noise2(x / 3.0, z / 3.0, 741) - 0.5);
            if (rr < reach) return rr > reach - 1.2 && (d - 1) % 4 == 0 ? p.band() : p.wallBack();
            if (rr < 1.6 + 0.4 * noise2(x, z, 743) && d <= 34) return d >= 32 ? p.light() : p.wallBack();
            return null;
        });
    }

    /** Terrarium: the four-pipe building (8, 3 projectors), the corner landing and the glass dome. */
    private void terrarium() {
        LabyrinthZone T = LabyrinthZone.TERRARIUM;
        int F = T.floor;
        hall("four_pipe_building", LabyrinthZone.SKY, new Frame(150, -80, Dir.NORTH), 12, 16, 80, OPEN_UP | OPEN_UN, Theme.PIPES);
        pipeBuildingOutside(150, -80, 12, 80);
        beamPuzzle(TERRARIUM_BEAM_GATE, 81, new int[]{142, -73}, new int[]{142, -87}, new int[]{158, -87},
                new int[]{158, -73}, new int[]{156, -73});
        Frame b8 = new Frame(150, -90, Dir.NORTH);
        bridge("bridge_8_terrarium", T, b8, 94, 80, F);
        gateWall("terrarium_beam_door", LabyrinthZone.SKY, b8, 3, 80, false, 3, MechKind.PLORT_DOOR, TERRARIUM_BEAM_GATE, 0);
        landing("terrarium_corner", T, 150, -190, 6, F, SIDE_S | SIDE_E);
        // the land first (SR2 footage review: 「地形先成形，建築再嵌入」): the dome stands on a floating hill of terraces
        // with a sunken courtyard; the bridge now lands on the hill's walk round the dome
        terrariumHill(T, TERR_CX, TERR_CZ, F);
        bridge("bridge_8_dome", T, new Frame(154, -190, Dir.EAST), 17, F, F);
        dome("terrarium_dome", T, new Frame(205, -190, Dir.EAST), F);
        pod(211, F + 1, -184, Dir.WEST);
    }

    // ------------------------------------------------------------------ warp pads

    /**
     * A warp pad set into the floor at (x, y, z) and where it sends a player: onto the floor block (tx, ty, tz), next to
     * the partner pad if there is one.
     */
    public record Warp(String name, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth, String on, String exit) {
        /** A warp inside the labyrinth, to (tx, ty, tz). */
        public Warp(String name, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth, String on) {
            this(name, x, y, z, tx, ty, tz, opensNorthSouth, on, "");
        }

        /**
         * SR2's ways out of the labyrinth (#93 round 8, user 「拱門要做SR2出入口」): back out through the Ember Valley or
         * Starlight Strand entrance, the Twin gordo's portal to the Rainbow Fields and the Sloomber gordo's one-way
         * portal to the ranch. {@link com.pryuan.mcslime.block.LabyrinthWarpPadBlock#landing} resolves them.
         */
        public static final String EXIT_ENTRY_LAVA = "entry_lava", EXIT_ENTRY_WATER = "entry_water",
                EXIT_RAINBOW = "rainbow_fields", EXIT_RANCH = "ranch";

        /** Whether this portal leads out of the labyrinth. */
        public boolean exits() { return exit != null && !exit.isEmpty(); }

        /**
         * Gate cell kinds: lilac brick, indigo brick, lilac stair rising toward +u / -u, door light, keystone, and (on the
         * buttresses in front of and behind the gate) a lilac stair sloping away from the gate and an upside-down lilac
         * stair under the cornice, both with their back to the gate.
         */
        public static final int STONE = 0, TRIM = 1, STEP_POS = 2, STEP_NEG = 3, LIGHT = 4, KEY = 5, CAP = 6, CORBEL = 7,
                INNER_POS = 8, INNER_NEG = 9, PLINTH = 10;   // round 11: upside-down stairs rounding the opening's head; the zone's floor stone

        /**
         * The upright gate over the portal's middle row (SR2's labyrinth teleporter, user #91 round 5: at least five blocks
         * tall, real blocks): {x, y, z, kind, u, h, f} per cell. u runs across the door (along x when it opens
         * north/south), h up from the floor, f through the door (f = 0 is the gate's own plane). Lilac columns with indigo
         * plinth and capital bands at u = +-3, an indigo door frame at u = +-2 and over the doorway, a 3 x 4 door of light
         * over the pads with a one-wide top (5 tall in all), a glowing keystone over it, a lilac lintel and a stepped
         * crown: 7 wide, 10 tall from the floor block up. Round 6 ("the wall is too flat"): the columns stand a block
         * proud on both faces as buttresses with sloped caps, and a corbelled cornice runs between them over the door,
         * so the door sits back in the gate. Round 7 (「下方傳送門要與上方等大小」): the gate's profile runs three deep
         * (f = -1..1), so the doorway is a 3-wide, 3-deep passage shaped like the door (3 wide to h4, 1 wide at h5) whose
         * floor is exactly the 3 x 3 pad; the buttresses stand at f = +-2 with a corbelled hood between them at h7.
         */
        /** Round 14: the gate ring's outer and inner radius and its centre's height over the floor block (h). */
        public static final double RING_OUT = 6.5, RING_IN = 4.5;
        public static final int RING_CY = 4;

        static double ringDist(int u, int h) { return Math.hypot(u, h - RING_CY); }

        /** Whether (u, h) (h >= 1, in the gate's plane f = 0) is in the ring's hole: the doorway you walk through. */
        public static boolean inHole(int u, int h) { return h >= 1 && ringDist(u, h) < RING_IN; }

        /**
         * A ring cell's kind: a stair where the curve runs diagonally (its empty corner toward the hole on the inner edge,
         * away from the centre on the outer edge), else plain stone. STEP_* are bottom-half stairs (empty corner up),
         * INNER_* top-half (empty corner down); POS / NEG face +u / -u (the full side).
         */
        static int ringEdge(int u, int h) {
            boolean inner = false, outer = false;
            int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] n : nb) {
                double dn = ringDist(u + n[0], h + n[1]);
                if (dn < RING_IN && h + n[1] >= 1) inner = true;
                if (dn > RING_OUT) outer = true;
            }
            if (inner == outer) return TRIM;
            double vx = u, vy = h - RING_CY, len = Math.hypot(vx, vy);
            double ex = (inner ? -vx : vx) / len, ey = (inner ? -vy : vy) / len;   // toward the empty side
            if (Math.abs(ex) < 0.35 || Math.abs(ey) < 0.35) return TRIM;
            if (ey > 0) return ex > 0 ? STEP_NEG : STEP_POS;
            return ex > 0 ? INNER_NEG : INNER_POS;
        }

        public java.util.List<int[]> gate() {
            // #93 round 12 (user: 「純石環，看的到一點傳送門：圓拱是空的，玩家走過門洞就自動被傳送，加一點明顯的光暈與粒子提示」)
            // and round 14 (user: 「圓環不夠圓 在大一點」; coordinator: an O like SR2 014's ring, not an arch on pillars): a
            // full stone circle standing in the gate's plane, 2 deep (f = 0, 1): stone where RING_IN <= d <= RING_OUT
            // from a centre RING_CY over the floor, so the ring's foot sinks into the floor (h0, with a plinth of the
            // zone's floor stone before and behind it) and the hole is round all the way up, 7 wide at your feet. Stairs on
            // the curve's diagonal edges, inner and outer, so it reads smooth from afar. The hole (LIGHT, f = 0 only,
            // h >= 1) is a see-through veil that glows and sparkles; walking through it warps.
            java.util.List<int[]> out = new ArrayList<>();
            int reach = (int) Math.ceil(RING_OUT);
            for (int f = -1; f <= 2; f++) for (int u = -reach; u <= reach; u++) for (int h = 0; h <= RING_CY + reach; h++) {
                double d = ringDist(u, h);
                boolean stone = d >= RING_IN && d <= RING_OUT, hole = d < RING_IN;
                int kind = -1;
                if (h == 0) kind = f == 0 || f == 1 ? (d <= RING_OUT ? TRIM : -1) : stone ? PLINTH : -1;   // round 15: a flush sill of the ring's stone across the threshold (no pad)
                else if (f < 0 || f > 1) kind = -1;
                else if (hole) kind = f == 0 ? LIGHT : -1;
                else if (stone) kind = ringEdge(u, h);
                if (kind < 0) continue;
                out.add(new int[]{x + (opensNorthSouth ? u : f), y + h, z + (opensNorthSouth ? f : u), kind, u, h, f});
            }
            return out;
        }
    }

    private final List<Warp> warpList = new ArrayList<>();

    public List<Warp> warps() { return Collections.unmodifiableList(warpList); }

    private void warp(String name, String on, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth) {
        warp(new Warp(name, x, y, z, tx, ty, tz, opensNorthSouth, on));
    }

    /**
     * A way out (#93 round 8) on the floor block (x, y, z): the gate stands over a 3 x 3 pad, the passage through it
     * and 3 blocks of approach on both sides are cleared to 6 high and floored, so it fits whatever ground it is put on.
     */
    private void exitGate(String name, String on, int x, int y, int z, boolean opensNorthSouth, String exit) {
        // round 14: room for the ring (13 wide, 11 tall) and a walk round it: 17 across, 9 through, 13 up
        int ru = opensNorthSouth ? 8 : 4, rf = opensNorthSouth ? 4 : 8;   // half-sizes along x and z
        // round 15 (user: 「熔岩區地面不該突然轉成石板很突兀」「其他區的也檢討一下」): no paved rectangle anywhere. In the
        // arrival caves the cleared ground is cave rock (levelling the rough cave floor); on the Sky plaza and Dream
        // Land's island the ground is left as it is (paving, path, grass) and only the air over it is cleared
        boolean cave = on.endsWith("_cave");
        add(x - ru, y - 1, z - rf, x + ru, y + 12, z + rf, (a, b, c) -> b > y ? Mat.AIR : cave ? Mat.CAVE_ROCK : null);
        warp(new Warp(name, x, y, z, 0, 0, 0, opensNorthSouth, on, exit));
    }

    private void warp(Warp w) {
        int x = w.x(), y = w.y(), z = w.z();
        warpList.add(w);
        // a 3 x 3 portal (SR2's labyrinth teleporters, user #91 round 3) centred on (x, z), flush with the floor, under
        // an upright brick gate across its middle row (round 5)
        // round 15 (user: 「底盤很突兀 改大小或讓它融入 不要這麼明顯的紫色」): no pad; the threshold is the ring's own stone
        for (int[] c : w.gate()) block(c[0], c[1], c[2], c[3] == Warp.LIGHT || c[3] == Warp.KEY ? Mat.WARP_LIGHT : Mat.WARP_STONE);
    }

    /**
     * The labyrinth places no warp of its own (user #93: 「照SR2做，拿掉內部傳送門」): SR2's Grey Labyrinth has no
     * teleporters between its own areas, only its ways in and out (the Ember Valley and Starlight Strand entrances, the
     * Twin gordo's portal to the Rainbow Fields, the Sloomber gordo's one-way portal home). {@link Warp}, its brick gate
     * and door of light stay for those portals; {@link #warp} is how one is placed.
     */
    private void placeWarps() {
        // #93 round 8 (user 「拱門要做SR2出入口」): the labyrinth's four ways out, each gate centred in its space.
        // Each arrival cave keeps a return gate 7 behind the arrival point, across the cave's middle, its door
        // facing the way you arrive (you land with it at your back, as in SR2)
        exitGate("exit_lava_entry", "lava_entry_cave", LAVA_ENTRY[0], LAVA_ENTRY[1] - 1, LAVA_ENTRY[2] + 7,
                true, Warp.EXIT_ENTRY_LAVA);
        exitGate("exit_water_entry", "water_entry_cave", WATER_ENTRY[0], WATER_ENTRY[1] - 1, WATER_ENTRY[2] + 7,
                true, Warp.EXIT_ENTRY_WATER);
        // the Twin gordo's portal to the Rainbow Fields, in the middle of the Impossible Sky's plaza; its door opens
        // east-west, along bridges 3 and 5
        exitGate("exit_twin_rainbow", "sky_plaza", 0, 80, 20, false, Warp.EXIT_RAINBOW);
        // the Sloomber gordo's one-way portal home, in the middle of Dream Land's central island, door along the way in
        exitGate("exit_sloomber_ranch", "dream_central", -240, LabyrinthZone.DREAM.floor, 10, false, Warp.EXIT_RANCH);
    }


    // ------------------------------------------------------------------ round 9: dressing the zones (set pieces)

    /**
     * #93 round 9 (coordinator, after the user's 「主要是模仿不是省空間而導致缺乏細節都是重複的」): the big set pieces a
     * player sees, laid over the finished architecture as an overlay before the vegetation (which then grows round
     * them): wide falls of lava and water down the walls, light set into rock and brick, crystal clusters, ember shrubs,
     * warm stone by the lava, sand floors, pipes over the Waterworks' corridors, coral beds by its channels, a dressed
     * Core hall, and tiered beds and a pond in the Terrarium.
     */
    private void dress() {
        Sampler sc = new Sampler(this);
        Set<Long> keep = new HashSet<>();
        for (Warp w : warpList) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) keep.add(((long) (w.x() + dx) << 32) ^ ((w.z() + dz) & 0xffffffffL));
        for (Mech m : mechs) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) keep.add(((long) (m.x() + dx) << 32) ^ ((m.z() + dz) & 0xffffffffL));
        // nothing of it reaches into the Impossible Sky's pieces (地形's), even where a lava tunnel runs into one
        for (Module m : modules) if (m.zone() == LabyrinthZone.SKY)
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) keep.add(((long) x << 32) ^ (z & 0xffffffffL));
        for (Module m : modules) {
            if (m.kind().equals("gate")) continue;
            switch (m.zone()) {
                case LAVA -> dressLava(m, sc, keep);
                case WATER -> dressWater(m, sc, keep);
                case DREAM -> { if (m.kind().equals("island")) dressDream(m, sc, keep); }
                case TERRARIUM -> { if (m.kind().equals("dome")) dressTerrarium(m, sc); }
                default -> { }
            }
        }
        dressCore(sc);
    }

    private static boolean solidAt(Mat m) {
        return m != null && m != Mat.WATER && m != Mat.LAVA && m != Mat.FALL_LAVA && m != Mat.FALL_WATER && m.supports()
                && m != Mat.WARP && m != Mat.WARP_STONE && !m.name().startsWith("GLASS") && m != Mat.GLASS;
    }

    private static boolean keepClear(Set<Long> keep, int x, int z) { return keep.contains(((long) x << 32) ^ (z & 0xffffffffL)); }

    /** The dressing stays in its own zone (the Impossible Sky is 地形's). */
    private static boolean offZone(Module m, int x, int z) { return LabyrinthZone.at(x, z) != m.zone(); }

    /** Overlay a block (first writer wins). */
    private void put(int x, int y, int z, Mat m) { plantAt(x, y, z, m); }

    /**
     * Wide falls down a module's walls (lava or water): where a stretch of wall stands at least {@code minH} high over a
     * level floor, a sheet {@code 3..maxW} wide pours from sources set into the rock at its top into a trough cut in the
     * floor at its foot. Picks the widest stretches, at least 14 apart; returns how many it poured.
     */
    private int wallFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH, int maxW) {
        record Cand(int x, int y, int z, int d, int top) {}
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        Map<String, List<Cand>> lines = new HashMap<>();
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            for (int d = 0; d < 4; d++) {
                int wx = x + D[d][0], wz = z + D[d][1];
                for (int y = m.y0() + 1; y < m.y1() - minH; y++) {
                    if (!solidAt(sc.at(x, y, z)) || !solidAt(sc.at(x, y - 1, z)) || sc.at(x, y + 1, z) != null) continue;
                    boolean ok = true;
                    for (int t = 1; t <= minH && ok; t++) ok = sc.at(x, y + t, z) == null && solidAt(sc.at(wx, y + t, wz));
                    // the trough's front and the wall behind the source stay solid
                    ok = ok && solidAt(sc.at(x - D[d][0], y, z - D[d][1]));
                    if (!ok || overlayAt.containsKey(posKey(x, y + 1, z)) || overlayAt.containsKey(posKey(x, y, z))) continue;
                    int top = y + minH;
                    while (top < y + 24 && sc.at(x, top + 1, z) == null && solidAt(sc.at(wx, top + 1, wz))) top++;
                    if (!solidAt(sc.at(wx, top + 1, wz)) || !solidAt(sc.at(wx + D[d][0], top, wz + D[d][1]))) break;
                    String key = d + ":" + (D[d][0] != 0 ? "x" + x : "z" + z) + ":" + y;
                    lines.computeIfAbsent(key, k -> new ArrayList<>()).add(new Cand(x, y, z, d, top));
                    break;
                }
            }
        }
        List<List<Cand>> runs = new ArrayList<>();
        for (List<Cand> line : lines.values()) {
            line.sort(Comparator.comparingInt(c -> D[c.d()][0] != 0 ? c.z() : c.x()));
            List<Cand> run = new ArrayList<>();
            for (Cand c : line) {
                if (!run.isEmpty()) {
                    Cand l = run.get(run.size() - 1);
                    int step = D[c.d()][0] != 0 ? c.z() - l.z() : c.x() - l.x();
                    if (step != 1) { runs.add(run); run = new ArrayList<>(); }
                }
                run.add(c);
            }
            if (!run.isEmpty()) runs.add(run);
        }
        runs.removeIf(r -> r.size() < 3);
        runs.sort(Comparator.comparingInt((List<Cand> r) -> -Math.min(r.size(), maxW) * 100 - r.stream().mapToInt(c -> c.top() - c.y()).min().orElse(0)));
        List<int[]> placed = new ArrayList<>();
        for (List<Cand> r : runs) {
            if (placed.size() >= want) break;
            int w = Math.min(r.size(), maxW), off = (r.size() - w) / 2;
            List<Cand> seg = r.subList(off, off + w);
            Cand mid = seg.get(w / 2);
            if (placed.stream().anyMatch(q -> Math.hypot(q[0] - mid.x(), q[1] - mid.z()) < 14)) continue;
            // the sheet's two ends: the rock beside the end sources and the floor beside the end troughs must hold
            Cand a = seg.get(0), b = seg.get(w - 1);
            int px = D[a.d()][0] != 0 ? 0 : 1, pz = 1 - px;
            int[] ends = {-1, 1};
            boolean ok = true;
            for (int e : ends) {
                Cand c = e < 0 ? a : b;
                int wx = c.x() + D[c.d()][0], wz = c.z() + D[c.d()][1];
                ok &= solidAt(sc.at(wx + e * px, c.top(), wz + e * pz)) && solidAt(sc.at(c.x() + e * px, c.y(), c.z() + e * pz));
            }
            if (!ok) continue;
            int top = seg.stream().mapToInt(Cand::top).min().orElse(0);
            for (Cand c : seg) {
                int wx = c.x() + D[c.d()][0], wz = c.z() + D[c.d()][1];
                put(wx, top, wz, src);
                for (int y = c.y() + 1; y <= top; y++) put(c.x(), y, c.z(), fall);
                for (int y = top + 1; y <= c.top(); y++) put(wx, y, wz, Mat.CAVE_ROCK);   // a sheet's top is level
                put(c.x(), c.y(), c.z(), src);   // the trough
            }
            placed.add(new int[]{mid.x(), mid.z()});
        }
        return placed.size();
    }

    /**
     * Falls from a cave's roof (the Lava Depths' caves are domes, their walls lean in, so no wall stands straight for
     * long): a sheet 3, 5 or 7 wide near a wall, along it, each column pouring from a source at one level just under the
     * roof down into a trough in the floor. A rock lip is set round the sources and troughs so the fluid stays put.
     */
    private int roofFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH) {
        return roofFalls(m, sc, keep, src, fall, want, minH, Mat.CAVE_ROCK);
    }

    private int roofFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH, Mat lip) {
        int[][] D = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        List<int[]> placed = new ArrayList<>();
        for (int x = m.x0() + 3; x <= m.x1() - 3 && placed.size() < want; x += 2) for (int z = m.z0() + 3; z <= m.z1() - 3 && placed.size() < want; z += 2) {
            final int fx = x, fz = z;
            if (keepClear(keep, x, z) || placed.stream().anyMatch(q -> Math.hypot(q[0] - fx, q[1] - fz) < 16)) continue;
            int fy = floorAt(m, sc, x, z, 3);
            if (fy == Integer.MIN_VALUE) continue;
            // the wall's side: the nearest direction with rock 2..3 away at chest height
            int nd = -1;
            for (int d = 0; d < 4 && nd < 0; d++)
                for (int k = 2; k <= 3; k++) if (solidAt(sc.at(x + D[d][0] * k, fy + 2, z + D[d][1] * k))) { nd = d; break; }
            if (nd < 0) continue;
            int px = D[(nd + 1) % 4][0], pz = D[(nd + 1) % 4][1];
            for (int w : new int[]{7, 5, 3}) {
                int k = w / 2, T = Integer.MAX_VALUE;
                int[] floors = new int[w];
                boolean ok = true;
                for (int i = -k; i <= k && ok; i++) {
                    int cx = x + px * i, cz = z + pz * i;
                    if (keepClear(keep, cx, cz) || offZone(m, cx, cz) || offZone(m, cx + D[nd][0] * 2, cz + D[nd][1] * 2)) { ok = false; break; }
                    int f = Integer.MIN_VALUE;
                    for (int y = fy - 2; y <= fy + 2; y++) if (solidAt(sc.at(cx, y, cz)) && solidAt(sc.at(cx, y - 1, cz)) && sc.at(cx, y + 1, cz) == null) { f = y; break; }
                    if (f == Integer.MIN_VALUE || overlayAt.containsKey(posKey(cx, f + 1, cz)) || overlayAt.containsKey(posKey(cx, f, cz))) { ok = false; break; }
                    floors[i + k] = f;
                    int roof = f + 1;
                    while (roof < m.y1() && sc.at(cx, roof, cz) == null) roof++;
                    if (roof >= m.y1() || roof - f - 1 < minH) { ok = false; break; }
                    T = Math.min(T, roof - 1);
                }
                if (!ok || T - fy < minH) continue;
                for (int i = -k; i <= k; i++) {
                    int cx = x + px * i, cz = z + pz * i, f = floors[i + k];
                    put(cx, T, cz, src);
                    for (int y = f + 1; y < T; y++) put(cx, y, cz, fall);
                    put(cx, f, cz, src);
                    if (sc.at(cx, T + 1, cz) == null) put(cx, T + 1, cz, lip);
                    for (int sgn = -1; sgn <= 1; sgn += 2) {
                        int ox = D[nd][0] * sgn, oz = D[nd][1] * sgn;
                        if (sc.at(cx + ox, T, cz + oz) == null) put(cx + ox, T, cz + oz, lip);   // the lip
                        if (!solidAt(sc.at(cx + ox, f, cz + oz))) put(cx + ox, f, cz + oz, lip);
                    }
                }
                for (int e = -1; e <= 1; e += 2) {
                    int ex = x + px * e * (k + 1), ez = z + pz * e * (k + 1);
                    if (sc.at(ex, T, ez) == null) put(ex, T, ez, lip);
                    int f = floors[e < 0 ? 0 : w - 1];
                    if (!solidAt(sc.at(ex, f, ez))) put(ex, f, ez, lip);
                }
                placed.add(new int[]{x, z});
                break;
            }
        }
        return placed.size();
    }

    /** Light set into wall faces (noise patches) and here and there into the floor. */
    private void glowWalls(Module m, Sampler sc, Set<Long> keep, Mat glow, double wallRate, double floorRate, int seed) {
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            for (int y = m.y0() + 1; y < m.y1(); y++) {
                Mat at = sc.at(x, y, z);
                if (!solidAt(at) || at == Mat.LIGHT || at == Mat.LAVA) continue;
                boolean face = sc.at(x + 1, y, z) == null || sc.at(x - 1, y, z) == null || sc.at(x, y, z + 1) == null || sc.at(x, y, z - 1) == null;
                boolean open = sc.at(x, y + 1, z) == null;
                if (face && !open && solidAt(sc.at(x, y - 1, z))) {
                    double n = noise2((x + z) / 3.0, y / 2.5, seed);
                    if (n > 1 - wallRate && hash(x, y + seed, z) < 0.55) put(x, y, z, glow);
                } else if (open && sc.at(x, y + 2, z) == null && hash(x, y + seed + 1, z) < floorRate) put(x, y, z, glow);
            }
        }
    }

    /** The top block of the floor at (x, z) in the module, with at least {@code head} of air over it, or MIN_VALUE. */
    private static int floorAt(Module m, Sampler sc, int x, int z, int head) {
        for (int y = m.y0() + 1; y < m.y1() - head; y++) {
            if (!solidAt(sc.at(x, y, z)) || !solidAt(sc.at(x, y - 1, z))) continue;
            boolean ok = true;
            for (int t = 1; t <= head && ok; t++) ok = sc.at(x, y + t, z) == null;
            if (ok) return y;
        }
        return Integer.MIN_VALUE;
    }

    /** True when a wall stands within {@code r} of (x, z) at height y + 1. */
    private static boolean nearWall(Sampler sc, int x, int y, int z, int r) {
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (solidAt(sc.at(x + dx, y + 1, z + dz))) return true;
        return false;
    }

    /** A crystal cluster (SR2's big glowing crystals): a tall spire and 2-4 shorter ones round it, cluster tips. */
    private void crystals(Sampler sc, int x, int y, int z, int seed) {
        int main = 3 + (int) (hash(x, seed, z) * 3);
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}};
        for (int t = 1; t <= main; t++) put(x, y + t, z, Mat.AMETHYST);
        put(x, y + main + 1, z, Mat.AMETHYST_CLUSTER);
        int n = 2 + (int) (hash(x, seed + 1, z) * 3);
        for (int k = 0; k < n; k++) {
            int[] o = around[(int) (hash(x + k, seed + 2, z) * around.length)];
            int ax = x + o[0], az = z + o[1];
            if (sc.at(ax, y + 1, az) != null || !solidAt(sc.at(ax, y, az))) continue;
            int hgt = 1 + (int) (hash(ax, seed + 3, az) * (main - 1));
            for (int t = 1; t <= hgt; t++) put(ax, y + t, az, Mat.AMETHYST);
            put(ax, y + hgt + 1, az, Mat.AMETHYST_CLUSTER);
        }
        if (seed != 465) put(x, y, z, Mat.SHROOMLIGHT);   // lit from its foot, so it glows (round 11: not on Dream's grass)
    }

    private void dressLava(Module m, Sampler sc, Set<Long> keep) {
        boolean cave = m.kind().equals("cave"), corridor = m.kind().equals("corridor");
        int len = Math.max(m.x1() - m.x0(), m.z1() - m.z0());
        int want = cave ? 3 : corridor ? Math.max(2, len / 35) : 1;
        int got = wallFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, want, cave ? 11 : 9, 7);
        if (got < want) got += roofFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, want - got, cave ? 10 : 7);
        // round 10: every big cave gets one wide sheet from the roof as well (the wall stretches give 3-wide ones)
        if (cave) roofFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, 1, 10);
        // the rock glows: shroomlight veins in the walls, more in the floor (SR2's lava zone is bright orange-pink)
        glowWalls(m, sc, keep, Mat.SHROOMLIGHT, corridor ? 0.42 : 0.38, 0.06, 401);   // round 12: no dark corners
        // round 11 ("still mostly purple"): every face of cave rock within 3 of lava is warm stone (and glowing magma
        // right at it), and the cave roofs carry clusters of shroomlight
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            for (int y = m.y0(); y <= m.y1(); y++) {
                Mat c = sc.at(x, y, z);
                if (c != Mat.CAVE_ROCK && c != Mat.CAVE_ROCK_LIGHT) continue;
                boolean exposed = false;
                for (int[] o : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    Mat q = sc.at(x + o[0], y + o[1], z + o[2]);
                    if (q == null || q == Mat.AIR || q.plant()) { exposed = true; break; }
                }
                if (!exposed) continue;
                int d = 9;
                for (int dx = -3; dx <= 3 && d > 1; dx++) for (int dz = -3; dz <= 3 && d > 1; dz++) for (int dy = -3; dy <= 1 && d > 1; dy++)
                    if (sc.at(x + dx, y + dy, z + dz) == Mat.LAVA) d = Math.min(d, Math.max(Math.abs(dx), Math.max(Math.abs(dz), Math.abs(dy))));
                if (d <= 3) put(x, y, z, d == 1 && noise2(x / 2.0, (z + y) / 2.0, 423) > 0.6 ? Mat.MAGMA
                        : noise2((x + y) / 3.0, (z - y) / 3.0, 425) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
            }
            // the roof over this column: the first rock above a floor with 5 clear
            int fl = floorAt(m, sc, x, z, 5);
            if (fl == Integer.MIN_VALUE) continue;
            int r = fl + 6;
            while (r < m.y1() && sc.at(x, r, z) == null) r++;
            if (r < m.y1() && solidAt(sc.at(x, r, z)) && noise2(x / 3.0, z / 3.0, 427) > 0.58) put(x, r, z, Mat.SHROOMLIGHT);
        }
        int count = 0;
        for (int x = m.x0() + 2; x <= m.x1() - 2; x++) for (int z = m.z0() + 2; z <= m.z1() - 2; z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            int y = floorAt(m, sc, x, z, 6);
            if (y == Integer.MIN_VALUE) continue;
            // warm, light stone round the lava
            int lavaD = 99;
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
                if (sc.at(x + dx, y, z + dz) == Mat.LAVA) lavaD = Math.min(lavaD, Math.max(Math.abs(dx), Math.abs(dz)));
            boolean byLava = lavaD <= 6;
            if (byLava && sc.at(x, y, z) != Mat.LAVA) {
                // round 10: warm light clay round the lava, glowing magma right at its edge, and the walls beside it warm too
                if (lavaD <= 2 && noise2(x / 2.5, z / 2.5, 417) > 0.55) put(x, y, z, Mat.MAGMA);
                else if (hash(x, 403, z) < 0.92 - lavaD * 0.06)
                    put(x, y, z, noise2(x / 3.0, z / 3.0, 405) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
                for (Dir d : Dir.values()) for (int h = 1; h <= 7 - lavaD / 2; h++) {
                    Mat w = sc.at(x + d.dx, y + h, z + d.dz);
                    if (!solidAt(w) || sc.at(x, y + h, z) != null || keepClear(keep, x + d.dx, z + d.dz)) continue;
                    put(x + d.dx, y + h, z + d.dz, hash(x + d.dx, 419 + h, z + d.dz) < 0.12 ? Mat.SHROOMLIGHT
                            : noise2((x + d.dx) / 3.0, (y + h) / 3.0, 421) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
                }
            }
            if (!nearWall(sc, x, y, z, 2) || lavaD <= 2) continue;
            double g = hash(x, 407, z);
            // crystal clusters every so often by the walls; ember plant beds (red roots, spike flowers, fungus) in clumps
            if (g < 0.004 && count < (cave ? 4 : 2) && hash(x >> 3, 409, z >> 3) < 0.6) { crystals(sc, x, y, z, 411); count++; }   // violet accents (SR2 048)
            else if (noise2(x / 4.0, z / 4.0, 413) > 0.68 && sc.at(x, y + 1, z) == null) {
                double k = hash(x, 415, z);
                put(x, y + 1, z, k < 0.45 ? Mat.EMBER_SHRUB : k < 0.8 ? Mat.FLAME_GRASS : Mat.EMBER_FUNGUS);
            }
        }
    }

    private void dressWater(Module m, Sampler sc, Set<Long> keep) {
        boolean hall = m.kind().equals("hall") || m.kind().equals("cave"), corridor = m.kind().equals("corridor");
        int len = Math.max(m.x1() - m.x0(), m.z1() - m.z0());
        int wantW = hall ? 2 : corridor ? Math.max(1, len / 45) : 1;
        int gotW = wallFalls(m, sc, keep, Mat.WATER, Mat.FALL_WATER, wantW, 8, 5);
        if (gotW < wantW) roofFalls(m, sc, keep, Mat.WATER, Mat.FALL_WATER, wantW - gotW, 8, Mat.PALE);
        // sea lanterns in the walls, a regular rhythm broken by the noise
        glowWalls(m, sc, keep, Mat.SEA_LANTERN, 0.07, 0.0, 421);
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            int y = floorAt(m, sc, x, z, 3);
            if (y == Integer.MIN_VALUE) continue;
            Mat fl = overlayAt.getOrDefault(posKey(x, y, z), sc.at(x, y, z));
            if (fl == Mat.WATER || fl == Mat.LAVA || overlayAt.containsKey(posKey(x, y + 1, z))) continue;   // a fall's trough
            boolean byWater = false;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) byWater |= sc.at(x + o[0], y, z + o[1]) == Mat.WATER;
            // sand drifts over the floor (SR2 076/085), coral beds along the channels
            if (noise2(x / 6.0, z / 6.0, 423) > 0.58 && fl != Mat.WATER) put(x, y, z, Mat.SAND);
            if (byWater && hash(x, 425, z) < 0.7) {
                double k = hash(x, 427, z);
                put(x, y + 1, z, k < 0.4 ? Mat.CORAL_LAND : k < 0.7 ? Mat.CORAL_FAN_LAND : Mat.ANEMONE_LAND);
            }
        }
        // in the channels: waterlogged coral on the bottom
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++)
            for (int y = m.y0() + 1; y < m.y1(); y++)
                if (sc.at(x, y, z) == Mat.WATER && solidAt(sc.at(x, y - 1, z)) && sc.at(x, y + 1, z) == null && hash(x, 429 + y, z) < 0.3)
                    put(x, y, z, hash(x, 431, z) < 0.5 ? Mat.CORAL_PINK : Mat.CORAL_FAN_PINK);
        // pipes across the corridors under the vault, every 22 blocks (SR2 088/090)
        if (corridor) {
            boolean alongX = m.x1() - m.x0() > m.z1() - m.z0();
            int a0 = alongX ? m.x0() : m.z0(), a1 = alongX ? m.x1() : m.z1();
            int c = alongX ? (m.z0() + m.z1()) / 2 : (m.x0() + m.x1()) / 2;
            for (int a = a0 + 11; a < a1 - 6; a += 22) {
                int x = alongX ? a : c, z = alongX ? c : a;
                int fl = floorAt(m, sc, x, z, 4);
                if (fl == Integer.MIN_VALUE) continue;
                int cl = fl + 1;
                while (cl < m.y1() && sc.at(x, cl, z) == null) cl++;
                if (cl - fl < 8) continue;
                int py = cl - 3;
                // across the open width only: from wall to wall at the pipe's height
                int lo = alongX ? z : x, hi = lo;
                while (sc.at(alongX ? x : lo - 1, py, alongX ? lo - 1 : z) == null && sc.at(alongX ? x : lo - 1, py + 1, alongX ? lo - 1 : z) == null && lo > (alongX ? m.z0() : m.x0())) lo--;
                while (sc.at(alongX ? x : hi + 1, py, alongX ? hi + 1 : z) == null && sc.at(alongX ? x : hi + 1, py + 1, alongX ? hi + 1 : z) == null && hi < (alongX ? m.z1() : m.x1())) hi++;
                if (hi - lo < 4) continue;
                if (alongX) pipes.add(new PipeRun(x, py, lo, 2, hi - lo + 1));
                else pipes.add(new PipeRun(lo, py, z, 0, hi - lo + 1));
            }
        }
    }

    private void dressDream(Module m, Sampler sc, Set<Long> keep) {
        int cx = (m.x0() + m.x1()) / 2, cz = (m.z0() + m.z1()) / 2;
        int ruins = 0, crys = 0;
        for (int x = m.x0() + 3; x <= m.x1() - 3; x++) for (int z = m.z0() + 3; z <= m.z1() - 3; z++) {
            if (keepClear(keep, x, z)) continue;
            int y = floorAt(m, sc, x, z, 7);
            if (y == Integer.MIN_VALUE) continue;
            Mat fl = sc.at(x, y, z);
            if (fl != Mat.MOSS && fl != Mat.SOIL && fl != Mat.RAINBOW_GRASS) continue;   // on grass, never on a path
            double r = Math.hypot(x - cx, z - cz);
            if (r < 6) continue;
            double g = hash(x, 451, z);
            // glowing mushrooms in rings and drifts (SR2 041's glowing bulbs)
            if (noise2(x / 5.0, z / 5.0, 453) > 0.7 && g < 0.45) put(x, y + 1, z, hash(x, 455, z) < 0.6 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
            // glowing lamp mushrooms (SR2 041's bulbs on stalks) standing over the grass: a stalk and a glowing head
            else if (g > 0.985 && g <= 0.993 && sc.at(x, y + 1, z) == null) {
                int st = 1 + (int) (hash(x, 467, z) * 2);
                for (int t = 1; t <= st; t++) put(x, y + t, z, Mat.LOG);
                put(x, y + st + 1, z, Mat.LANTERN);   // a lantern on a post (round 10: no glowing cube)
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (hash(x + o[0], 469, z + o[1]) < 0.5 && sc.at(x + o[0], y + 1, z + o[1]) == null && solidAt(sc.at(x + o[0], y, z + o[1])))
                        put(x + o[0], y + 1, z + o[1], hash(x, 470, z) < 0.5 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
            }
            // ruins: broken pillars of the old brick, some with a fallen block beside
            else if (g < 0.0035 && ruins < 10 && hash(x >> 4, 457, z >> 4) < 0.5) {
                int h = 2 + (int) (hash(x, 459, z) * 4);
                for (int t = 1; t <= h; t++) put(x, y + t, z, t == h && hash(x, 461, z) < 0.5 ? Mat.SLAB : t == 1 ? Mat.PALE : Mat.BRICK);
                if (hash(x, 463, z) < 0.6) put(x + 1, y + 1, z + 1, Mat.BRICK);
                ruins++;
            } else if (g > 0.9975 && crys < 6) { crystals(sc, x, y, z, 465); crys++; }
        }
        // round 10: ruined arches (two pillars and a broken lintel) and small pools on the grass
        // round 11: enough of them, and big enough, to show from above: 3 arches, 3 pools, 3 lantern clusters
        int arches = 0, pools = 0, lamps = 0;
        for (int x = m.x0() + 5; x <= m.x1() - 9; x += 3) for (int z = m.z0() + 5; z <= m.z1() - 9; z += 3) {
            if (arches >= 3 && pools >= 3 && lamps >= 3) break;
            double g = hash(x, 491, z);
            if (Math.hypot(x - cx, z - cz) < 7) continue;
            boolean alongX = hash(x, 493, z) < 0.5;
            if (arches < 3 && g < 0.06) {
                int ax = alongX ? 4 : 0, az = alongX ? 0 : 4;
                int y = grassFloor(m, sc, keep, x, z), y2 = grassFloor(m, sc, keep, x + ax, z + az);
                if (y == Integer.MIN_VALUE || y != y2) continue;
                boolean clear = true;
                for (int t = 0; t <= 4 && clear; t++) for (int h = 1; h <= 6 && clear; h++)
                    clear = sc.at(x + (alongX ? t : 0), y + h, z + (alongX ? 0 : t)) == null && !overlayAt.containsKey(posKey(x + (alongX ? t : 0), y + h, z + (alongX ? 0 : t)));
                if (!clear) continue;
                for (int h = 1; h <= 5; h++) { put(x, y + h, z, h == 1 ? Mat.PALE : Mat.BRICK); put(x + ax, y + h, z + az, h == 1 ? Mat.PALE : Mat.BRICK); }
                int broken = 1 + (int) (hash(x, 495, z) * 3);   // one of the lintel's three middle blocks has fallen
                for (int t = 1; t <= 3; t++) if (t != broken || hash(x, 497, z) < 0.3)
                    put(x + (alongX ? t : 0), y + 5, z + (alongX ? 0 : t), t == 2 ? Mat.BRICK : Mat.SLAB);
                put(x + (alongX ? broken : 0) + (alongX ? 0 : 1), y + 1, z + (alongX ? 1 : broken), Mat.BRICK);   // the fallen block
                arches++;
            } else if (lamps < 3 && g > 0.5 && g < 0.53) {
                // a lantern cluster: three or four lantern posts of different heights round a ring of glow mushrooms
                int y = grassFloor(m, sc, keep, x, z);
                if (y == Integer.MIN_VALUE) continue;
                int[][] posts = {{0, 0}, {2, 1}, {-1, 2}, {1, -2}};
                int placed = 0;
                for (int k = 0; k < posts.length; k++) {
                    int px = x + posts[k][0], pz = z + posts[k][1];
                    if (grassFloor(m, sc, keep, px, pz) != y) continue;
                    int ht = 1 + (k + (int) (hash(px, 505, pz) * 2)) % 3;
                    boolean clear = true;
                    for (int t = 1; t <= ht + 1 && clear; t++) clear = sc.at(px, y + t, pz) == null && !overlayAt.containsKey(posKey(px, y + t, pz));
                    if (!clear) continue;
                    for (int t = 1; t <= ht; t++) put(px, y + t, pz, Mat.LOG);
                    put(px, y + ht + 1, pz, Mat.LANTERN);
                    placed++;
                }
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    if (hash(x + dx, 507, z + dz) < 0.4 && grassFloor(m, sc, keep, x + dx, z + dz) == y)
                        put(x + dx, y + 1, z + dz, hash(x + dx, 509, z + dz) < 0.5 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
                if (placed >= 2) lamps++;
            } else if (pools < 3 && g > 0.94) {
                int y = grassFloor(m, sc, keep, x, z);
                if (y == Integer.MIN_VALUE) continue;
                double ra = 3.0 + hash(x, 499, z) * 2.0, rb = 2.2 + hash(x, 501, z) * 1.5;
                java.util.List<int[]> cells = new ArrayList<>();
                boolean ok = true;
                for (int dx = -8; dx <= 8 && ok; dx++) for (int dz = -8; dz <= 8 && ok; dz++) {
                    double e = Math.sqrt(dx * dx / (ra * ra) + dz * dz / (rb * rb));
                    if (e > 1.45) continue;
                    int yy = grassFloor(m, sc, keep, x + dx, z + dz);
                    ok = yy == y && solidAt(sc.at(x + dx, y - 1, z + dz));
                    if (e < 1.0) cells.add(new int[]{x + dx, z + dz});
                }
                if (!ok || cells.size() < 8) continue;
                for (int[] c : cells) {
                    put(c[0], y, c[1], Mat.WATER);
                    if (hash(c[0], 503, c[1]) < 0.18) put(c[0], y + 1, c[1], Mat.LILY_0);
                }
                pools++;
            }
        }
    }

    /** The grass floor at (x, z) of a Dream island, or MIN_VALUE where it is path, kept clear, dressed or open. */
    private int grassFloor(Module m, Sampler sc, Set<Long> keep, int x, int z) {
        if (keepClear(keep, x, z)) return Integer.MIN_VALUE;
        int y = floorAt(m, sc, x, z, 7);
        if (y == Integer.MIN_VALUE) return y;
        Mat fl = sc.at(x, y, z);
        if (fl != Mat.MOSS && fl != Mat.SOIL && fl != Mat.RAINBOW_GRASS) return Integer.MIN_VALUE;
        if (overlayAt.containsKey(posKey(x, y + 1, z)) || overlayAt.containsKey(posKey(x, y, z))) return Integer.MIN_VALUE;
        return y;
    }

    private void dressTerrarium(Module m, Sampler sc) {
        int cx = (m.x0() + m.x1()) / 2, cz = (m.z0() + m.z1()) / 2;
        // the floor under the dome
        int F = floorAt(m, sc, cx + 12, cz, 4);
        if (F == Integer.MIN_VALUE) return;
        // a small pond with a stream to it, between the planters (SR2 095)
        for (int x = cx - 16; x <= cx + 16; x++) for (int z = cz - 16; z <= cz + 16; z++) {
            double px = x - (cx - 12.5), pz = z - (cz + 3.5);
            double pond = Math.sqrt(px * px / 7.0 + pz * pz / 4.0);
            boolean stream = z == cz + 3 && x > cx - 10 && x < cx - 4;
            if ((pond < 1.0 || stream) && sc.at(x, F + 1, z) == null && solidAt(sc.at(x, F, z)) && solidAt(sc.at(x, F - 1, z))) {
                put(x, F, z, Mat.WATER);
                if (pond < 0.55 && hash(x, 471, z) < 0.2) put(x, F + 1, z, Mat.LILY_0);
            } else if (pond < 1.45 && sc.at(x, F + 1, z) == null && solidAt(sc.at(x, F, z))) put(x, F, z, Mat.PALE);   // its rim
        }
        // tiered beds: a 2-high stone planter ring with a 1-high step round it, ferns and flowers on both levels
        int[][] beds = {{cx + 10, cz - 10}, {cx - 10, cz - 11}, {cx + 11, cz + 10}};
        for (int[] b : beds) {
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                int x = b[0] + dx, z = b[1] + dz, a = Math.max(Math.abs(dx), Math.abs(dz));
                if (sc.at(x, F + 1, z) != null || !solidAt(sc.at(x, F, z))) continue;
                if (a == 4) put(x, F + 1, z, Mat.PALE);
                else if (a == 3) { put(x, F + 1, z, Mat.MOSS); put(x, F + 2, z, hash(x, 473, z) < 0.5 ? Mat.FERN : Mat.SHORT_GRASS); }
                else if (a == 2) { put(x, F + 1, z, Mat.PALE); put(x, F + 2, z, Mat.PALE); }
                else {
                    put(x, F + 1, z, Mat.MOSS); put(x, F + 2, z, Mat.MOSS);
                    double k = hash(x, 475, z);
                    put(x, F + 3, z, a == 0 ? Mat.AZALEA_FLOWERING : k < 0.4 ? Mat.BLUE_FLOWER : k < 0.7 ? Mat.FERN : Mat.FLOWER_WHITE);
                }
            }
        }
        // ivy over the dome's outside, from its foot up (SR2 054): vines on the glass's outer faces
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (noise2(x / 4.0, z / 4.0, 477) < 0.45) continue;
            for (int y = m.y0(); y <= m.y1(); y++) {
                if (sc.at(x, y, z) != null) continue;
                Dir to = null;
                for (Dir d : Dir.values()) {
                    Mat w = sc.at(x + d.dx, y, z + d.dz);
                    if (w != null && (w == Mat.GLASS || w.name().startsWith("GLASS") || w == Mat.PALE || w == Mat.BRICK)) { to = d; break; }
                }
                if (to == null) continue;
                double r = Math.hypot(x - cx, z - cz);
                if (r < 25) continue;   // outside only
                if (y - m.y0() > 4 + 14 * noise2(x / 3.0, z / 3.0, 479)) continue;
                put(x, y, z, vine(to));
            }
        }
    }

    /**
     * The Core hall dressed (coordinator, after SR2 039: the Prismacore's pedestal among red coral plants in a green
     * glow): a green-lit ring round the centre, raised planters of red ember shrubs round it, ivy up the walls between the
     * doors; the arena between the planters and the wall stays open.
     */
    private void dressCore(Sampler sc) {
        int F = CORE_FLOOR;
        for (int x = CX - 24; x <= CX + 24; x++) for (int z = CZ - 24; z <= CZ + 24; z++) {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (sc.at(x, F + 1, z) != null) continue;
            // the green glow in the floor round the pedestal
            if (r >= 2.5 && r < 3.5) put(x, F, z, Mat.LIGHT_GREEN);
            // eight raised planters on the ring r 10..12.6, between the spokes, clear of the fight's floor (+-7)
            double a = angle(dx, dz);
            double slot = nearestSlot(a, 22.5, 45), t = lateral(r, a, slot);
            if (r >= 10 && r <= 12.6 && t <= 1.9) {
                boolean rim = r < 10.6 || r > 12.0 || t > 1.3;
                put(x, F + 1, z, rim ? Mat.PALE : Mat.MOSS);
                if (!rim) {
                    // round 10: tall coral (a coral stem with coral on it), coral, red roots: fuller and taller
                    double k = hash(x, 481, z);
                    if (k < 0.4) { put(x, F + 2, z, Mat.CORAL_STEM); put(x, F + 3, z, hash(x, 482, z) < 0.5 ? Mat.CORAL_LAND : Mat.CORAL_FAN_LAND); }
                    else put(x, F + 2, z, k < 0.7 ? Mat.CORAL_LAND : Mat.EMBER_SHRUB);
                }
                else if (hash(x, 483, z) < 0.3) put(x, F + 2, z, Mat.FLAME_GRASS);
            }
        }
        // round 12 (user: 「核心的綠光柱是gigi的投影不是什麼台座的東西」): SR2 039's green light is Gigi's hologram in the
        // cutscene, not the room, so no beam and no pedestal; the glowing floor ring and the coral planters stay
        // ivy up the hall's wall, in clumps between the doors and niches
        for (int x = CX - 24; x <= CX + 24; x++) for (int z = CZ - 24; z <= CZ + 24; z++) {
            double r = Math.hypot(x - CX, z - CZ);
            if (r < 21.5 || r > 23.9 || noise2(x / 3.0, z / 3.0, 485) < 0.5) continue;
            for (int y = F + 1; y <= F + 14; y++) {
                if (sc.at(x, y, z) != null) continue;
                Dir to = null;
                for (Dir d : Dir.values()) if (solidAt(sc.at(x + d.dx, y, z + d.dz)) && Math.hypot(x + d.dx - CX, z + d.dz - CZ) > r) { to = d; break; }
                if (to == null || y - F > 4 + 10 * noise2(x / 2.0, z / 2.0, 487)) continue;
                put(x, y, z, vine(to));
            }
        }
    }

    /** The two arrival points (LabyrinthDimension's LAVA_ENTRY_POS and WATER_ENTRY_POS, the block a player stands in). */
    static final int[] LabyrinthDimension_LAVA = {300, 72, 240}, LabyrinthDimension_WATER = {-140, 80, 450};

    // ------------------------------------------------------------------ floating fragments

    /** Ruin fragments drifting over the clouds of the Impossible Sky and Dream Land, clear of every module. */
    private void skyFragments() {
        List<Module> mods = new ArrayList<>(modules);
        int placed = 0;
        for (int k = 0; k < 90 && placed < 26; k++) {
            int x = -460 + (int) (hash(k, 1, 77) * 600);
            int z = -320 + (int) (hash(k, 2, 77) * 460);
            int size = 3 + (int) (hash(k, 5, 77) * 6);
            int y = 55 + (int) (hash(k, 4, 77) * 55);
            LabyrinthZone zn = LabyrinthZone.at(x, z);
            if (zn != LabyrinthZone.SKY && zn != LabyrinthZone.DREAM) continue;
            boolean clear = Math.hypot(x - CX, z - CZ) > 60;
            for (Module m : mods) {
                int pad = size + 12;
                if (x >= m.x0() - pad && x <= m.x1() + pad && z >= m.z0() - pad && z <= m.z1() + pad) { clear = false; break; }
            }
            for (int[] fr : fragments) if (Math.hypot(fr[0] - x, fr[2] - z) < fr[3] + size + 10) clear = false;
            if (!clear) continue;
            fragment(x, y, z, size, hash(k, 6, 77) < 0.45);
            placed++;
        }
    }

    private void fragment(int cx, int cy, int cz, int size, boolean archOnTop) {
        fragments.add(new int[]{cx, cy, cz, size, archOnTop ? 1 : 0});
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(cx, cz));
        int R = size;
        boolean alongX = hash(cx, cy, cz) < 0.5;
        add(cx - R - 2, cy - (int) (R * 1.8) - 2, cz - R - 2, cx + R + 2, cy + 2 * R + 3, cz + R + 2, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, h = y - cy;
            double rr = Math.sqrt(dx * dx + dz * dz);
            if (h > 0) {
                if (archOnTop) {
                    // an inverted (U-shaped) arch standing on the fragment, its feet on the rock
                    int along = alongX ? dx : dz, across = alongX ? dz : dx;
                    if (across == 0) {
                        double ay = cy + R + 1.0, d = Math.sqrt(along * along + (y - ay) * (y - ay));
                        if (y <= ay + R * 0.6 && d >= R - 0.6 && d < R + 0.8 && y >= cy + 1 && Math.abs(along) <= R - 1) return d > R + 0.2 ? p.trim() : p.wall();
                    }
                } else if (rr < R * 0.5 && h <= 2 + (int) (hash(cx, 9, cz) * 3) && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    return p.trim();   // stump of a column
                }
                return null;
            }
            double depth = -h;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / (R * 1.8)), 0.75) + 1.4 * (noise2(x / 4.0, z / 4.0 + y / 3.0, 41) - 0.5);
            if (h == 0) allowed = Math.max(allowed, R - 0.5);
            if (rr > allowed) return null;
            if (h == 0) return hash(x, 0, z) < 0.35 ? p.ground() : p.trim();
            if (depth > R * 1.8 - 1.5) return p.light();
            return depth < 2 ? p.wall() : p.wallBack();
        });
    }

    // ------------------------------------------------------------------ spawn anchors

    private boolean standable(int x, int y, int z) {
        Mat below = sample(x, y - 1, z), at = sample(x, y, z), above = sample(x, y + 1, z);
        return below != null && below.supports() && below != Mat.PSLAB && (at == null || (at.passable() && at != Mat.WATER && at != Mat.CLOUD))
                && (above == null || above.passable()) && (sample(x, y + 2, z) == null || sample(x, y + 2, z).passable());
    }

    private boolean nearMat(int x, int y, int z, Mat a, Mat b) {
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int dy = -2; dy <= 1; dy++) {
            Mat m = sample(x + dx, y + dy, z + dz);
            if (m == a || m == b) return true;
        }
        return false;
    }

    private void resolveAnchors() {
        java.util.Set<Long> mechAt = new java.util.HashSet<>();
        for (Mech m : mechs) mechAt.add(((long) m.x() << 32) ^ (m.z() & 0xffffffffL));
        for (Object[] c : anchorCandidates) {
            String room = (String) c[0];
            int x0 = (int) c[1], f = (int) c[2], z0 = (int) c[3], search = (int) c[4];
            int[] found = null;
            for (int r = 0; r <= search && found == null; r++) {
                for (int dx = -r; dx <= r && found == null; dx++) for (int dz = -r; dz <= r && found == null; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = x0 + dx, z = z0 + dz;
                    if (mechAt.contains(((long) x << 32) ^ (z & 0xffffffffL))) continue;
                    for (int y = f + 1; y >= f; y--) if (standable(x, y + 1, z)) { found = new int[]{x, y + 1, z}; break; }
                }
            }
            if (found == null) continue;
            LabyrinthZone zn = LabyrinthZone.at(found[0], found[2]);
            LabyrinthZone.Subzone sub = LabyrinthZone.subzoneAt(found[0], found[2]);
            if (zn == LabyrinthZone.CORE) continue;
            anchors.add(new SpawnAnchor(found[0], found[1], found[2], zn, sub, zn.speciesFor(sub), room,
                    nearMat(found[0], found[1], found[2], Mat.WATER, Mat.FALL_WATER), nearMat(found[0], found[1], found[2], Mat.LAVA, Mat.FALL_LAVA)));
        }
        anchorCandidates.clear();
    }

    // ------------------------------------------------------------------ vegetation

    /** Nothing that stops a beam over (x, y, z) for 24 up: out under the sky, not in a cave. */
    private static boolean openSky(Sampler sc, int x, int y, int z) {
        for (int k = 1; k <= 24; k++) { Mat m = sc.at(x, y + k, z); if (m != null && m.stopsBeam()) return false; }
        return true;
    }

    private static long chunkKey(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    private static long posKey(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y; }

    private boolean plantAt(int x, int y, int z, Mat m) {
        if (y < 1 || y >= HEIGHT || overlayAt.putIfAbsent(posKey(x, y, z), m) != null) return false;
        overlay.computeIfAbsent(chunkKey(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[]{x, y, z, m.ordinal()});
        return true;
    }

    static Mat vine(Dir toWall) {
        return switch (toWall) {
            case NORTH -> Mat.VINE_N;
            case EAST -> Mat.VINE_E;
            case SOUTH -> Mat.VINE_S;
            case WEST -> Mat.VINE_W;
        };
    }

    /** A tall slender green cypress: a trunk and a narrow crown tapering to a point. */
    private void cypress(int x, int F, int z) {
        int H = 18;
        add(x - 3, F + 1, z - 3, x + 3, F + H + 1, z + 3, (a, y, c) -> {
            int dx = a - x, dz = c - z, h = y - F;
            if (dx == 0 && dz == 0 && h <= H - 3) return Mat.LOG;
            if (h < 4) return null;
            double t = (h - 4) / (double) (H - 3);
            double r = 2.6 * Math.pow(Math.max(0, 1 - t), 0.75) * Math.min(1, (h - 3) / 2.5);
            double d = Math.sqrt(dx * dx + dz * dz) + 0.35 * (hash(a, y, c) - 0.5);
            return d <= r ? Mat.CYPRESS : null;
        });
    }

    /**
     * "A little" vegetation (spec 4.1-4.5, about 10-20% of a view) in the stone's cracks, edges and corners: flame
     * grass and black crystals by the lava, moss, anemones, coral and big lily pads by and in the water, vines from
     * the top edges of the Sky's and Dream Land's islands, bridges and broken arches, purple grass at column feet,
     * blue flowers in the Terrarium. Corridors carry their own planter troughs; the Prisma Core stays bare. Run once
     * the architecture is final, as an overlay, so it only fills air (or water) the pieces left.
     */
    /** Floor a moss patch may spread onto: plain stone, brick or soil, never paving, steps, sand or glass. */
    private static boolean mossable(Mat m) {
        return m == Mat.BRICK || m == Mat.DARK || m == Mat.CRACK || m == Mat.CAVE_ROCK || m == Mat.CAVE_ROCK_LIGHT
                || m == Mat.SOIL || m == Mat.RAINBOW_GRASS || m == Mat.MOSSY_BRICK || m == Mat.CALCITE || m == Mat.EMBER_ROCK || m == Mat.BASALT;
    }

    private static boolean lowPlant(Mat m) {
        return m == Mat.SHORT_GRASS || m == Mat.FERN || m.plant() && m != Mat.AZALEA && m != Mat.AZALEA_FLOWERING;
    }

    private static boolean wet(Mat m) {
        return m == Mat.WATER || m == Mat.FALL_WATER || m == Mat.LAVA || m == Mat.FALL_LAVA;
    }

    /** The plants that grow on a zone's moss (light, low, in little groups), or null for none. */
    private static Mat mossPlant(LabyrinthZone zn, double k) {
        return switch (zn) {
            case WATER -> k < 0.55 ? Mat.FERN : k < 0.8 ? Mat.BLUE_FLOWER : Mat.PURPLE_FLOWER;
            case TERRARIUM, CORE -> k < 0.45 ? Mat.SHORT_GRASS : k < 0.75 ? Mat.FERN : k < 0.82 ? Mat.AZALEA
                    : k < 0.92 ? Mat.FLOWER_WHITE : Mat.FLOWER_YELLOW;
            case DREAM -> k < 0.6 ? Mat.PETALS : Mat.PURPLE_FLOWER;
            case LAVA -> k < 0.6 ? Mat.EMBER_SHRUB : Mat.FLAME_GRASS;
            default -> null;
        };
    }

    /**
     * #103 (user: 「請你讓各區的蘚苔方塊上面可以稍微放一些植物 然後在大區一點」): every zone's moss patches but the Impossible
     * Sky's (地形's, #94) grow about half again: moss blocks spread over the plain floor beside them and moss carpets
     * over the floor beside them, with ragged edges and a few satellite patches, never onto paving, steps, sand, by
     * water or lava, or near a gate or a puzzle. Then a few of the zone's own low plants stand on the moss tops in little
     * groups (about a fifth of them), each on a full moss block with two clear over it and floor all round it.
     */
    private void mossGarden() {
        Set<Long> keep = new HashSet<>();
        for (Warp w : warpList) for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) keep.add(((long) (w.x() + dx) << 32) ^ ((w.z() + dz) & 0xffffffffL));
        for (Mech m : mechs) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) keep.add(((long) (m.x() + dx) << 32) ^ ((m.z() + dz) & 0xffffffffL));
        for (Module m : modules) if (m.zone() == LabyrinthZone.SKY)
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) keep.add(((long) x << 32) ^ (z & 0xffffffffL));
        // 1. grow: collect against one view of the world, then lay it all
        Sampler sc = new Sampler(this);
        Map<Long, int[]> grow = new java.util.LinkedHashMap<>();
        Set<Long> seen = new HashSet<>();
        for (Module m : modules) {
            if (m.zone() == LabyrinthZone.SKY || m.kind().equals("gate")) continue;
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                if (keepClear(keep, x, z) || LabyrinthZone.at(x, z) == LabyrinthZone.SKY) continue;
                for (int y = Math.max(2, m.y0()); y <= Math.min(HEIGHT - 3, m.y1() + 1); y++) {
                    Mat at = sc.at(x, y, z);
                    boolean block = at == Mat.MOSS && sc.at(x, y + 1, z) == null, carpet = at == Mat.MOSS_CARPET;
                    if ((!block && !carpet) || !seen.add(posKey(x, y, z))) continue;
                    // the patch reaches out 1-2 (ragged), and now and then a satellite 3-4 off
                    for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                        int d = Math.max(Math.abs(dx), Math.abs(dz)), nx = x + dx, nz = z + dz;
                        if (d == 0 || keepClear(keep, nx, nz) || LabyrinthZone.at(nx, nz) == LabyrinthZone.SKY) continue;
                        double n = noise2(nx / 2.3, nz / 2.3, 611);
                        boolean take = d == 1 ? n > 0.36 : d == 2 ? n > 0.62 : noise2(nx / 1.7, nz / 1.7, 613) > 0.86;
                        if (!take) continue;
                        int fy = block ? y : y - 1;                                   // the floor block's height
                        Mat fl = sc.at(nx, fy, nz);
                        Mat up1 = sc.at(nx, fy + 1, nz), up2 = sc.at(nx, fy + 2, nz);   // open over it, or only low plants
                        if (!mossable(fl) || up1 != null && !lowPlant(up1) || up2 != null && !lowPlant(up2)) continue;
                        if (!block && up1 != null) continue;                          // a carpet needs the cell itself
                        boolean dry = true;
                        for (int ax = -1; ax <= 1 && dry; ax++) for (int az = -1; az <= 1 && dry; az++)
                            for (int ay = 0; ay <= 1 && dry; ay++) dry = !wet(sc.at(nx + ax, fy + ay, nz + az));
                        if (!dry) continue;
                        if (block) grow.putIfAbsent(posKey(nx, fy, nz), new int[]{nx, fy, nz, 0});
                        else grow.putIfAbsent(posKey(nx, fy + 1, nz), new int[]{nx, fy + 1, nz, 1});
                    }
                }
            }
        }
        for (int[] g : grow.values()) put(g[0], g[1], g[2], g[3] == 0 ? Mat.MOSS : Mat.MOSS_CARPET);
        // 2. plants on the moss tops, in little groups
        Sampler pc = new Sampler(this);
        seen.clear();
        for (Module m : modules) {
            if (m.zone() == LabyrinthZone.SKY || m.kind().equals("gate")) continue;
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                LabyrinthZone zn = LabyrinthZone.at(x, z);
                if (keepClear(keep, x, z) || zn == LabyrinthZone.SKY) continue;
                for (int y = Math.max(2, m.y0()); y <= Math.min(HEIGHT - 4, m.y1() + 1); y++) {
                    if (pc.at(x, y, z) != Mat.MOSS || pc.at(x, y + 1, z) != null || pc.at(x, y + 2, z) != null) continue;
                    if (!seen.add(posKey(x, y, z))) continue;
                    if (noise2(x / 2.2, z / 2.2, 617) < 0.4 || hash(x, y + 619, z) > 0.78) continue;
                    int floor = 0;                                                    // no narrow ledges
                    for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) if (solidAt(pc.at(x + ax, y, z + az))) floor++;
                    if (floor < 7) continue;
                    Mat p = mossPlant(zn, hash(x, y + 621, z));
                    if (p != null) put(x, y + 1, z, p);
                }
            }
        }
    }

    /** Floor paving open on top with the floor running on round it (not a planter rim, a step or a wall top). */
    static boolean openPaving(Sampler sc, int x, int y, int z) {
        if (!paving(sc.at(x, y, z)) || sc.at(x, y + 2, z) != null) return false;
        Mat up = sc.at(x, y + 1, z);
        if (up != null && up.supports()) return false;
        int n = 0;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Mat b = sc.at(x + d[0], y, z + d[1]), b1 = sc.at(x + d[0], y + 1, z + d[1]);
            if (solidAt(b) && (b1 == null || !b1.supports())) n++;
        }
        return n >= 3;
    }

    /** How many of the 8 cells round (x, y, z) are open floor paving. */
    static int pavedRound(Sampler sc, int x, int y, int z) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if ((dx != 0 || dz != 0) && openPaving(sc, x + dx, y, z + dz)) n++;
        return n;
    }

    /** True at the foot of a wall: a block standing 2 high beside the cell's open top. */
    static boolean wallFoot(Sampler sc, int x, int y, int z) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            if (solidAt(sc.at(x + d[0], y + 1, z + d[1])) && solidAt(sc.at(x + d[0], y + 2, z + d[1]))) return true;
        return false;
    }

    private void force(int x, int y, int z, Mat m) {
        if (y < 0 || y >= HEIGHT) return;
        forced.computeIfAbsent(chunkKey(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[]{x, y, z, m.ordinal()});
    }

    /** Green things that never grow in the Lava Depths (SR2 footage review: the zone shows no green at all). */
    static boolean lavaForbidden(Mat m) {
        return switch (m) {
            case MOSS, MOSS_CARPET, SHORT_GRASS, FERN, LEAVES, FLOWER_LEAVES, AZALEA, AZALEA_FLOWERING, BLUE_FLOWER,
                 FLOWER_WHITE, FLOWER_YELLOW, RAINBOW_GRASS, VINE_N, VINE_E, VINE_S, VINE_W, GLOW_F, GLOW_C, GLOW_VINE,
                 LILY_0, LILY_1, LILY_2, LILY_3 -> true;
            default -> false;
        };
    }

    /** Plants that make a grass bed (Dream Land's tufts and flowers), kept off the paths. */
    static boolean bedPlant(Mat m) {
        return m == Mat.PETALS || m == Mat.PURPLE_FLOWER || m == Mat.SHORT_GRASS || m == Mat.FERN || m == Mat.BLUE_FLOWER
                || m == Mat.FLOWER_WHITE || m == Mat.FLOWER_YELLOW;
    }

    /** Paving: the zone's brick floor (main and trim tone). */
    static boolean paving(Mat m) {
        return m == Mat.PALE || m == Mat.BRICK;
    }

    /** A path's own stone (the main tone): the trim brick of curbs and inlay lines is its edge, not the path. */
    static boolean pathStone(Mat m) {
        return m == Mat.PALE;
    }

    /** True where water or the Waterworks' glass tubes lie within 3 across and 2 up or down. */
    static boolean nearWater(Sampler sc, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -2; dy <= 2; dy++) {
            Mat b = sc.at(x + dx, y + dy, z + dz);
            if (b == Mat.WATER || b == Mat.FALL_WATER || b == Mat.GLASS) return true;
        }
        return false;
    }

    /**
     * #103, from the SR2 footage review the user approved: the zones' finishing rules, laid over everything else.
     * <ul>
     * <li>The Lava Depths show no green: grass, ferns and green flowers become ember shrubs, leaves become wart, moss
     *     becomes cave rock, and moss carpets, vines and lichen go.</li>
     * <li>The Waterworks' lilac moss stays on dry ground only: within 3 of water or a glass tube a moss block takes its
     *     floor's stone back and a carpet becomes a fern, a land coral or bare floor.</li>
     * <li>Dream Land's paths stay clear: a curb of the darker trim brick runs where a grass bed meets the walkable
     *     paving, and no tuft or flower stands on the paving.</li>
     * </ul>
     */
    private void finishZones() {
        Sampler sc = new Sampler(this);
        Set<Long> seen = new HashSet<>();
        for (Module m : modules) {
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                LabyrinthZone zn = LabyrinthZone.at(x, z);
                if (zn == LabyrinthZone.SKY) continue;
                for (int y = Math.max(1, m.y0() - 2); y <= Math.min(HEIGHT - 3, m.y1() + 2); y++) {
                    Mat a = sc.at(x, y, z);
                    if (a == null || !seen.add(posKey(x, y, z))) continue;
                    if (zn == LabyrinthZone.LAVA) {
                        if (!lavaForbidden(a)) continue;
                        if (a == Mat.GLOW_F || a == Mat.GLOW_C) {
                            // the lichen's pale green glow becomes a warm light set flush in the rock it clung to
                            int sy = a == Mat.GLOW_F ? y - 1 : y + 1;
                            Mat rock = sc.at(x, sy, z);
                            if (hash(x, y + 633, z) < 0.34 && rock != null && rock.supports() && !rock.name().startsWith("WARP"))
                                force(x, sy, z, Mat.SHROOMLIGHT);
                        }
                        Mat to = switch (a) {
                            case MOSS, RAINBOW_GRASS -> Mat.CAVE_ROCK;
                            case LEAVES, FLOWER_LEAVES -> Mat.WART;
                            case SHORT_GRASS, FERN, AZALEA, AZALEA_FLOWERING, BLUE_FLOWER, FLOWER_WHITE, FLOWER_YELLOW -> Mat.EMBER_SHRUB;
                            default -> Mat.AIR;
                        };
                        force(x, y, z, to);
                    } else if (zn == LabyrinthZone.TERRARIUM || zn == LabyrinthZone.CORE) {
                        // open paving stays clean: plants and carpets only in planters, on mounds and (Terrarium) in
                        // clumps at the wall feet
                        boolean foot = zn == LabyrinthZone.TERRARIUM && wallFoot(sc, x, y, z);
                        if (openPaving(sc, x, y, z)) {
                            Mat up = sc.at(x, y + 1, z);
                            if (up != null && (up.plant() || bedPlant(up) || up == Mat.MOSS_CARPET || up == Mat.CORAL_STEM) && !foot) {
                                force(x, y + 1, z, Mat.AIR);
                                if (up == Mat.CORAL_STEM) force(x, y + 2, z, Mat.AIR);
                            }
                            else if (foot && up == null && noise2(x / 2.0, z / 2.0, 641) > 0.42) {
                                force(x, y, z, Mat.MOSS);   // a clump at the wall's foot
                                double k = hash(x, y + 643, z);
                                force(x, y + 1, z, k < 0.45 ? Mat.FERN : k < 0.8 ? Mat.SHORT_GRASS : Mat.FLOWER_WHITE);
                            }
                        } else if (a == Mat.MOSS && !foot && pavedRound(sc, x, y, z) >= 5) {
                            // moss that crept into the plaza goes back to paving, with whatever grew on it
                            force(x, y, z, Mat.PALE);
                            Mat up = sc.at(x, y + 1, z);
                            if (up != null && !up.supports()) force(x, y + 1, z, Mat.AIR);
                        }
                    } else if (zn == LabyrinthZone.WATER) {
                        if (a != Mat.MOSS && a != Mat.MOSS_CARPET || !nearWater(sc, x, y, z)) continue;
                        if (a == Mat.MOSS) {
                            Map<Mat, Integer> nb = new HashMap<>();
                            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                                Mat b = sc.at(x + d[0], y, z + d[1]);
                                if (b != null && b != Mat.MOSS && mossable(b)) nb.merge(b, 1, Integer::sum);
                            }
                            Mat to = nb.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Mat.CAVE_ROCK);
                            force(x, y, z, to);
                        } else {
                            double k = hash(x, y + 631, z);
                            force(x, y, z, k < 0.3 ? Mat.FERN : k < 0.45 ? Mat.CORAL_LAND : Mat.AIR);
                        }
                    } else {
                        Mat up = sc.at(x, y + 1, z);
                        if (paving(a) && up != null && bedPlant(up)) { force(x, y + 1, z, Mat.AIR); continue; }
                        if (a != Mat.RAINBOW_GRASS || up != null && up.supports()) continue;
                        boolean edge = false;
                        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            Mat b = sc.at(x + d[0], y, z + d[1]), b1 = sc.at(x + d[0], y + 1, z + d[1]), b2 = sc.at(x + d[0], y + 2, z + d[1]);
                            if (pathStone(b) && (b1 == null || !b1.supports()) && b2 == null) { edge = true; break; }
                        }
                        if (!edge) continue;
                        force(x, y, z, Mat.BRICK);
                        if (up != null) force(x, y + 1, z, Mat.AIR);
                    }
                }
            }
        }
    }

    private void vegetation() {
        Set<Long> nearMech = new HashSet<>();
        for (Mech m : mechs)
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 3; dy++)
                nearMech.add(posKey(m.x() + dx, m.y() + dy, m.z() + dz));
        // nothing grows on a gate, its pad or the way through it
        for (Warp w : warpList)
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -1; dy <= 10; dy++)
                nearMech.add(posKey(w.x() + dx, w.y() + dy, w.z() + dz));
        coreGarden(new Sampler(this), nearMech);
        List<Object[]> boxes = new ArrayList<>();
        for (Module m : modules) {
            // the Lava Depths' tunnels are rock caves, not vaulted corridors: they grow like the caves (#93 round 8)
            boolean rockTunnel = m.zone() == LabyrinthZone.LAVA && m.kind().equals("corridor");
            if (m.zone() == LabyrinthZone.CORE || (m.kind().equals("corridor") && !rockTunnel) || m.kind().equals("gate")) continue;
            boxes.add(new Object[]{m.zone(), m.kind(), new int[]{m.x0() - 2, m.y0(), m.z0() - 2, m.x1() + 2, m.y1(), m.z1() + 2}});
        }
        for (int[] fr : fragments) {
            int R = fr[3];
            boxes.add(new Object[]{LabyrinthZone.at(fr[0], fr[2]), "fragment",
                    new int[]{fr[0] - R - 2, fr[1] - (int) (R * 1.8) - 2, fr[2] - R - 2, fr[0] + R + 2, fr[1] + 2 * R + 3, fr[2] + R + 2}});
        }
        for (Object[] b : boxes) {
            LabyrinthZone zn = (LabyrinthZone) b[0];
            String kind = (String) b[1];
            int[] bx = (int[]) b[2];
            ZonePalette.Flora fl = ZonePalette.flora(zn);
            if (fl == ZonePalette.Flora.NONE) continue;
            vegetate(zn, kind, fl, bx, new Sampler(this), nearMech);
        }
    }

    /**
     * #93 round 8 (zone audit D: vegetation on both sides of the Core's main paths): the arena floor stays clear for the
     * fight, but the ways in are planted. Beds of moss, grass, ferns and flowers flank every door's path from the wall to
     * the inner ring, run round the hall's foot between the doors and niches, and line both sides of the terrace's four
     * ways in; nothing grows on a path itself.
     */
    private void coreGarden(Sampler sc, Set<Long> nearMech) {
        int y = CORE_FLOOR + 1;
        for (int x = CX - 34; x <= CX + 34; x++) for (int z = CZ - 34; z <= CZ + 34; z++) {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r < 12.5 || r > 34.2 || (r > 22.6 && r < 28.0)) continue;   // arena, and the wall itself
            if (nearMech.contains(posKey(x, y, z))) continue;
            double a = angle(dx, dz);
            double door = nearestSlot(a, 36, 72), niche = nearestSlot(a, 0, 72);
            double tD = lateral(r, a, door), tN = lateral(r, a, niche);
            boolean frontD = Math.abs(angDiff(a, door)) < 90, frontN = Math.abs(angDiff(a, niche)) < 90;
            boolean bed;
            if (r <= 22.6) {
                // flanking each door's path (lateral 4..7), and round the foot of the wall (r 19..22.6) away from doors and niches
                bed = (frontD && tD >= 4.0 && tD <= 7.0) || (r >= 19.5 && (!frontD || tD > 4.0) && (!frontN || tN > 3.5));
            } else {
                // the terrace: both sides of the four ways in (|dx| or |dz| 5..9), and the parapet's foot
                double path = Math.min(Math.abs(dx), Math.abs(dz));
                bed = (path >= 5.0 && path <= 9.0) || r >= 32.5;
                if (frontD && tD <= 4.5) bed = false;   // the door's own threshold
            }
            if (!bed || sc.at(x, y, z) != null || sc.at(x, y + 1, z) != null) continue;
            Mat floor = sc.at(x, y - 1, z);
            if (floor == null || !floor.supports() || floor.plant()) continue;
            double g = hash(x, 61, z), n = noise2(x / 4.0, z / 4.0, 63);
            if (g > 0.55 + 0.4 * n) continue;   // patchy, not a carpet laid by rule
            double k = hash(x, 62, z);
            Mat m = k < 0.34 ? Mat.MOSS_CARPET : k < 0.58 ? Mat.SHORT_GRASS : k < 0.72 ? Mat.FERN
                    : k < 0.80 ? Mat.BLUE_FLOWER : k < 0.87 ? Mat.FLOWER_WHITE : k < 0.93 ? Mat.FLOWER_YELLOW : Mat.PETALS;
            plantAt(x, y, z, m);
        }
    }

    private void vegetate(LabyrinthZone zn, String kind, ZonePalette.Flora fl, int[] b, Sampler sc, Set<Long> nearMech) {
        boolean outer = fl.outerVines() && (kind.equals("island") || kind.equals("bridge") || kind.equals("landing") || kind.equals("fragment"));
        boolean inner = fl.innerVines() && kind.equals("hall");
        Dir[] dirs = Dir.values();
        List<int[]> lilies = new ArrayList<>();
        for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) for (int y = Math.max(1, b[1]); y <= Math.min(HEIGHT - 3, b[4]); y++) {
            Mat a = vat(sc, x, y, z);
            if (a == Mat.WATER && fl.aquatic()) {
                Mat below = vat(sc, x, y - 1, z);
                if (below == null || !below.supports() || below.plant() || nearMech.contains(posKey(x, y, z))) continue;
                int fit = 0;
                for (int n = 3; n >= 2 && fit == 0; n--) {
                    boolean ok = true;
                    for (int i = 0; i < n && ok; i++) for (int k = 0; k < n && ok; k++)
                        ok = vat(sc, x + i, y, z + k) == Mat.WATER && vat(sc, x + i, y + 1, z + k) == null;
                    if (ok) fit = n;
                }
                if (fit > 0) lilies.add(new int[]{x, y + 1, z, fit});
                double r = hash(x, y, z);
                // coral grows thicker along the pool's walls
                boolean byWall = false;
                for (Dir d : dirs) { Mat n = vat(sc, x + d.dx, y, z + d.dz); if (n != null && n.stopsBeam()) byWall = true; }
                double k = byWall ? 2.2 : 1.0;
                if (r < 0.045 * k) plantAt(x, y, z, Mat.CORAL_PINK);
                else if (r < 0.075 * k) plantAt(x, y, z, Mat.ANEMONE);
                else if (r < 0.1 * k) plantAt(x, y, z, Mat.CORAL_FAN_PINK);
                continue;
            }
            if (a != null) continue;
            Mat below = vat(sc, x, y - 1, z), above = vat(sc, x, y + 1, z);
            // vines from a top edge out in the open (islands, bridges, broken arches) or under an indoor overhang
            if ((outer || inner) && below == null) {
                for (Dir d : dirs) {
                    Mat n = vat(sc, x + d.dx, y, z + d.dz);
                    if (n == null || !n.stopsBeam()) continue;
                    boolean start;
                    if (outer) {
                        Mat nUp = vat(sc, x + d.dx, y + 1, z + d.dz);
                        start = above == null && (nUp == null || !nUp.stopsBeam())
                                && hash(x * 4 + d.ordinal(), y, z) < (zn == LabyrinthZone.DREAM ? 0.2 : 0.13);
                    } else {
                        // indoors only in a wall corner, under the cornice, and rarely
                        Mat p1 = vat(sc, x + dirs[(d.ordinal() + 1) % 4].dx, y, z + dirs[(d.ordinal() + 1) % 4].dz);
                        Mat p3 = vat(sc, x + dirs[(d.ordinal() + 3) % 4].dx, y, z + dirs[(d.ordinal() + 3) % 4].dz);
                        boolean inCorner = (p1 != null && p1.stopsBeam()) || (p3 != null && p3.stopsBeam());
                        start = inCorner && above != null && above.stopsBeam() && hash(x * 4 + d.ordinal(), y, z) < 0.12;
                    }
                    if (!start) continue;
                    int L = 2 + (int) (hash(x, y + 7, z) * 4);
                    for (int k = 0; k < L && vat(sc, x, y - k, z) == null; k++) plantAt(x, y - k, z, vine(d));
                    break;
                }
                continue;
            }
            if (below == null || !below.supports() || below.plant() || above != null || fl.edge() == null) continue;
            if (nearMech.contains(posKey(x, y, z))) continue;
            int solid = 0, tall = 0;
            boolean lavaAdj = false, waterAdj = false, rim = false, corner = false;
            boolean prev = false, first = false;
            for (int i = 0; i < 4; i++) {
                Dir d = dirs[i];
                Mat n = vat(sc, x + d.dx, y, z + d.dz), nb = vat(sc, x + d.dx, y - 1, z + d.dz);
                boolean sol = n != null && n.stopsBeam();
                if (sol) {
                    solid++;
                    Mat n1 = vat(sc, x + d.dx, y + 1, z + d.dz), n2 = vat(sc, x + d.dx, y + 2, z + d.dz);
                    if (n1 != null && n1.stopsBeam() && n2 != null && n2.stopsBeam()) tall++;
                }
                if (i == 0) first = sol;
                if (sol && prev) corner = true;
                prev = sol;
                Mat nbb = vat(sc, x + d.dx, y - 2, z + d.dz);
                if (n == Mat.LAVA || n == Mat.FALL_LAVA || nb == Mat.LAVA || nb == Mat.FALL_LAVA || (nb == null && nbb == Mat.LAVA)) lavaAdj = true;
                if (n == Mat.WATER || nb == Mat.WATER) waterAdj = true;
                if (n == null && nb == null && vat(sc, x + d.dx, y - 2, z + d.dz) == null) rim = true;
            }
            if (prev && first) corner = true;
            boolean ground = below == Mat.MOSS || below == Mat.RAINBOW_GRASS;
            switch (zn) {
                case LAVA -> {
                    boolean rocky = kind.equals("cave") || kind.equals("corridor");
                    if (rocky && openSky(sc, x, y, z)) break;          // the crags' outside stays bare rock
                    if (!lavaAdj) {
                        // #93 round 8 (SR2 9:12-9:20): glowing crystal clusters in patches at the wall feet, red-leaved
                        // urns and leafy bushes along the walls, so no stretch of tunnel is bare rock
                        double cr = noise2(x / 2.5, z / 2.5, 53);
                        if (rocky && solid >= 1 && cr > 0.68 && hash(x, y + 6, z) < 0.7) plantAt(x, y, z, Mat.AMETHYST_CLUSTER);
                        else if (rocky && solid >= 1 && hash(x, y + 9, z) < 0.035) plantAt(x, y, z, Mat.POTTED_LAVA);
                        else if (rocky && (corner || solid >= 1) && hash(x, y + 10, z) < 0.03)
                            plantAt(x, y, z, hash(x, y + 11, z) < 0.4 ? Mat.FLOWER_LEAVES : Mat.LEAVES);   // leaf bushes: rock is no soil
                        // scorched tufts scattered over the cave floors, away from the lava too, thicker by the walls
                        else if (rocky && noise2(x / 3.0, z / 3.0, 49) > (solid >= 1 ? 0.5 : 0.62) && hash(x, y + 4, z) < 0.4) plantAt(x, y, z, fl.edge());
                        break;
                    }
                    if (hash(x, y + 9, z) < 0.03 && vat(sc, x, y + 1, z) == null) plantAt(x, y, z, Mat.POTTED_LAVA);
                    else if (noise2(x / 2.5, z / 2.5, 41) > 0.5) plantAt(x, y, z, fl.edge());
                    else if (fl.crystal() != null && hash(x, y, z) < 0.14) {
                        plantAt(x, y, z, fl.crystal());
                        if (hash(x, y + 1, z) < 0.45 && vat(sc, x, y + 2, z) == null) plantAt(x, y + 1, z, fl.crystal());
                    }
                }
                case WATER -> {
                    // lamp blooms in wall corners and along the walls, so the dim halls light up as you walk them
                    if ((corner || (solid >= 1 && kind.equals("cave"))) && hash(x, y + 3, z) < (corner ? 0.12 : 0.03)) plantAt(x, y, z, Mat.LAMP);
                    else if (waterAdj && noise2(x / 3.0, z / 3.0, 43) > 0.45) plantAt(x, y, z, fl.edge());
                    else if (corner && hash(x, y, z) < 0.3) plantAt(x, y, z, fl.potted());
                    // #93 round 8 (SR2 8:05-8:14): coral beds out of the water along the walls, pink branches, fans and
                    // anemones mixed in one patch, with ferns and moss between them
                    else if (solid >= 1 && noise2(x / 3.0, z / 3.0, 57) > 0.58) {
                        double c = hash(x, y + 12, z);
                        plantAt(x, y, z, c < 0.3 ? Mat.CORAL_LAND : c < 0.5 ? Mat.CORAL_FAN_LAND : c < 0.68 ? Mat.ANEMONE_LAND
                                : c < 0.82 ? Mat.FERN : Mat.MOSS_CARPET);
                    }
                }
                case SKY -> {
                    if ((rim || corner) && noise2(x / 3.0, z / 3.0, 45) > 0.42 && hash(x, y, z) < 0.75) plantAt(x, y, z, fl.edge());
                    // moss carpets on the cream ruins' tops (bridges, landings, broken column heads)
                    else if (!ground && (rim || corner) && !kind.equals("hall") && noise2(x / 4.0, z / 4.0, 46) > 0.6) plantAt(x, y, z, Mat.MOSS_CARPET);
                }
                case DREAM -> {
                    // #93 round 8 (SR2 9:42-9:50): glowing violet crystal clusters in small drifts in the grass and at
                    // the landings' corners
                    if ((ground && noise2(x / 3.0, z / 3.0, 59) > 0.74 && hash(x, y + 13, z) < 0.55)
                            || (!ground && corner && hash(x, y + 14, z) < 0.35)) plantAt(x, y, z, Mat.AMETHYST_CLUSTER);
                    else if (tall >= 1 && hash(x, y, z) < 0.7) plantAt(x, y, z, fl.edge());
                    else if (!ground && (rim || corner) && hash(x, y + 2, z) < 0.25) plantAt(x, y, z, Mat.PETALS);
                }
                case TERRARIUM -> {
                    // #93 round 8: moss over the landings' paving, thickest at the parapet and in the corners
                    if (!ground && kind.equals("landing") && (solid >= 1 || corner || noise2(x / 3.0, z / 3.0, 55) > 0.55)) plantAt(x, y, z, Mat.MOSS_CARPET);
                    else if (ground && hash(x, y + 5, z) < 0.006 && kind.equals("hall")) plantAt(x, y, z, Mat.DISPLAY);
                    else if (ground && noise2(x / 4.0, z / 4.0, 47) > 0.74) plantAt(x, y, z, fl.edge());
                }
                default -> { }
            }
        }
        // one or two big round lily pads per pool, well apart
        if (kind.equals("hall") && !lilies.isEmpty()) {
            // the 3x3 giant lily pads first, then the small 2x2 ones where nothing wider fits
            lilies.sort(java.util.Comparator.comparingDouble(l -> -l[3] + hash(l[0], l[1] + 3, l[2])));
            List<int[]> kept = new ArrayList<>();
            for (int[] l : lilies) {
                if (kept.size() >= 2) break;
                boolean far = true;
                for (int[] k : kept) if (Math.abs(k[0] - l[0]) < 6 && Math.abs(k[2] - l[2]) < 6) far = false;
                if (!far) continue;
                int n = l[3];
                boolean free = true;
                for (int c = 0; c < n * n; c++) if (overlayAt.containsKey(posKey(l[0] + c % n, l[1], l[2] + c / n))) free = false;
                if (!free) continue;
                Mat first = n == 3 ? Mat.GLILY_0 : Mat.LILY_0;
                for (int c = 0; c < n * n; c++) plantAt(l[0] + c % n, l[1], l[2] + c / n, ALL_MATS[first.ordinal() + c]);
                kept.add(l);
            }
        }
    }

    /** What the scan sees: vegetation placed so far, else the architecture. */
    private Mat vat(Sampler sc, int x, int y, int z) {
        Mat o = overlayAt.get(posKey(x, y, z));
        return o != null ? o : sc.at(x, y, z);
    }

    // ------------------------------------------------------------------ zone heights (kept for older callers)

    /** Walking floor block height of the zone that owns chunk (cx, cz). */
    public static int zoneFloorY(int cx, int cz) {
        return LabyrinthZone.at(cx * 16 + 8, cz * 16 + 8).floor;
    }

    // ------------------------------------------------------------------ mechanism rooms

    /**
     * The Lava Depths' vaults are ruins sunk in the rock: a volcanic rock mass round the room's box (never inside it),
     * with ledge bands, a rock cap over its roof and a keel drawn in in steps underneath, so from the other zones it
     * reads as a crag, not a pale box.
     */
    private void encaseRoom(Frame f, int uc, int side, int F) {
        int R = 6;
        int va = side > 0 ? ROOM_V - 14 : -(ROOM_V + 13 + R), vb = side > 0 ? ROOM_V + 13 + R : -(ROOM_V - 14);
        local(f, uc - 9 - R, uc + 9 + R, va, vb, F - 26, F + 17, (u, v, y) -> {
            int p = u - uc, q = side * v - ROOM_V, h = y - F, ap = Math.abs(p);
            if (ap <= 9 && q >= -15 && q <= 13 && h >= -4 && h <= 12) return null;     // the room's own box
            int x = f.x(u, v), z = f.z(u, v);
            double reach0 = 3.5 + 2 * noise2(x / 4.0, z / 4.0, 931);
            double reach = reach0 + ledge(x, y, z, 933);
            double ex = Math.max(0, ap - 9), eq = Math.max(0, q - 13), out = Math.hypot(ex, eq);
            if (q < -14 || out > reach) return null;
            double in = Math.min(9 - Math.min(9, ap), 13 - Math.min(13, Math.max(q, -13))) + Math.max(0, reach0 - out);
            int bottom = Math.max(KEEL_MIN_Y - F, -5 - 3 * (int) Math.floor(in / 2.2) - (int) Math.round(2 * noise2(x / 5.0, z / 5.0, 935)));
            int top = 13 + (int) Math.round(2.5 * noise2(x / 4.0, z / 4.0, 937)) - (int) Math.round(out * 0.6);
            if (h < bottom || h > top) return null;
            return volcanic(x, y, z);
        });
    }

    private void roomAt(LabyrinthZone zn, Frame f, int uc, int side, int F, RoomKind kind) {
        final Mat ACCENT = ZonePalette.of(zn).light();
        int vMin = side > 0 ? ROOM_V - 15 : -(ROOM_V + 13), vMax = side > 0 ? ROOM_V + 13 : -(ROOM_V - 15);
        Dir toBack = f.alongV(side);
        if (zn == LabyrinthZone.LAVA) encaseRoom(f, uc, side, F);
        local(f, uc - 9, uc + 9, vMin, vMax, F - 4, F + 12, (u, v, y) -> {
            int p = u - uc, q = side * v - ROOM_V, h = y - F, ap = Math.abs(p), aq = Math.abs(q);
            // passage from the hub (or bridge) into the room
            if (q >= -15 && q <= -9 && ap <= 3) {
                if ((ap <= 1 && h >= 1 && h <= 4) || (ap == 0 && h == 5)) return Mat.AIR;
                if (h == 0 && ap <= 1) return Mat.PALE;
                if (q == -13 && ((ap == 2 && h >= 1 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 ? Mat.BRICK : Mat.BRICK;
                if (q >= -11) {
                    if (h >= 0 && h <= 6 && ap >= 2) return ap == 2 ? (h == 0 ? Mat.PALE : Mat.PALE) : Mat.PALE;
                    if (h == 6 || h == 7) return h == 6 ? Mat.PALE : Mat.PALE;
                    if (h == -1) return Mat.PALE;
                }
                return null;
            }
            boolean alcove = kind == RoomKind.BEAM && q >= 7 && q <= 12 && ap <= 3;
            if (alcove && q >= 9) {
                if (h == 0) return ap <= 2 && q <= 11 ? Mat.BRICK : Mat.PALE;
                if (h < 0) return h >= -2 ? Mat.PALE : null;
                if (ap <= 2 && q <= 11 && h <= 5) return null;
                if (h == 6 && ap <= 2 && q <= 11) return ap == 0 && q == 10 ? ACCENT : Mat.PALE;
                if (h <= 7) return ap == 3 || q == 12 ? Mat.PALE : Mat.PALE;
                return null;
            }
            if ((ap == 9 && aq <= 9) || (aq == 9 && ap <= 9)) {
                if (q == -9 && ap <= 3) return null;           // passage
                if (alcove) return null;
                if (h < 0 || h > 11) return null;
                Dir in = ap == 9 && aq != 9 ? f.alongU(p > 0 ? -1 : 1) : f.alongV(-side * (q > 0 ? 1 : -1));
                if (h == 11) return ap == 9 && aq == 9 ? Mat.BRICK : stair(true, in, true);
                int along = ap == 9 ? q : p;
                boolean pil = (ap == 9 && aq == 9) || Math.floorMod(along, 4) == 0;
                if (pil) return h == 0 ? Mat.PALE : h == 10 ? Mat.BRICK : Mat.PALE;
                if (h == 0) return Mat.PALE;
                if (h == 1) return stair(false, in, false);
                return null;
            }
            if (ap > 8 || q < -8 || q > 8) return null;
            if (h == 12) return (ap == 8 || aq == 8) ? Mat.PSLAB : null;
            if (h < 0) return h >= -3 && ap <= 8 + h && aq <= 8 + h ? Mat.PALE : null;
            boolean wall = ap >= 7 || aq >= 7;
            if (h == 0) {
                if (wall) return Mat.PALE;
                if (ap == 6 || aq == 6) return Mat.BRICK;
                Mat floor = Mat.PALE;
                    if (zn == LabyrinthZone.TERRARIUM && kind == RoomKind.TREASURE && (p + q) % 2 != 0) floor = Mat.MOSS;
                if (zn == LabyrinthZone.WATER && kind == RoomKind.TREASURE && Math.max(ap, Math.abs(q - 1)) == 5 && ap > 1) floor = Mat.WATER;
                return floor;
            }
            if (h == 11) return (ap == 8 || aq == 8) ? Mat.BRICK : Mat.PALE;
            if (h == 10) {
                if (wall) return Mat.PALE;
                if (Math.floorMod(p, 4) == 0 && Math.floorMod(q, 4) == 0 && ap <= 4 && aq <= 4) return ACCENT;
                return (Math.floorMod(p, 4) == 0 || Math.floorMod(q, 4) == 0) ? Mat.PALE : Mat.PALE;
            }
            if (h > 11) return null;
            if (wall) {
                // door in the near wall
                if (q <= -7 && ((ap <= 1 && h <= 4) || (ap == 0 && h == 5))) return Mat.AIR;
                if (q == -7 && ((ap == 2 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 && h == 6 ? Mat.BRICK : Mat.BRICK;
                if (alcove && q <= 8 && ap <= 1 && h <= 3) return Mat.AIR;
                if (alcove && q == 7 && ((ap == 2 && h <= 4) || (ap <= 1 && h == 4))) return Mat.BRICK;
                if (ap == 7 || aq == 7) return h == 1 ? Mat.PALE : h == 5 ? Mat.BRICK : Mat.PALE;
                return Mat.PALE;
            }
            if (ap == 6 && aq == 6) return h == 5 ? Mat.BRICK : Mat.PALE;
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
                    if (zn == LabyrinthZone.DREAM && h <= 2 && ap >= 4 && ap <= 5 && aq >= 4 && aq <= 5 && q < 3) return Mat.CLOUD;
                    if (zn == LabyrinthZone.TERRARIUM && h <= 2 && ap == 5 && aq == 5) return Mat.LEAVES;
                    if (zn == LabyrinthZone.LAVA && h <= 3 && ap == 5 && q == -4) return h == 3 ? ACCENT : Mat.BRICK;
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
        module("room_" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_" + c[0] + "_" + c[1], zn, "room", f, uc - 9, uc + 9, vMin, vMax, F - 4, F + 12);
        anchor("room_" + kind.name().toLowerCase(java.util.Locale.ROOT), c[0], F, c[1] - 0, 4);
        switch (kind) {
            case BEAM -> {
                String gate = "labyrinth:beam_room_" + c[0] + "_" + c[1];
                int[] s = at.apply(-5, -3), p1 = at.apply(5, -3), p2 = at.apply(5, 4), o = at.apply(-5, 4);
                mech(s[0], F + 2, s[1], MechKind.LIGHT_SOURCE, plusP, gate);
                mechs.add(new Mech(p1[0], F + 2, p1[1], MechKind.PROJECTOR, towardDoor, gate, 0, toBack));
                mechs.add(new Mech(p2[0], F + 2, p2[1], MechKind.PROJECTOR, plusP, gate, 0, plusP.opposite()));
                mech(o[0], F + 2, o[1], MechKind.ORB, Dir.NORTH, gate);
                Dir axis = plusP;   // the door plane runs along p
                // one 3 x 3 slab (its bottom-centre controller places the other cells) in the doorway's inner layer
                int[] d = at.apply(0, 8);
                mech(d[0], F + 1, d[1], MechKind.PLORT_DOOR, axis, gate);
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

    // ------------------------------------------------------------------ Terrarium hill (layered terrain prototype)

    /** The Terrarium dome's centre; the hill and its courtyard are laid out round it. */
    static final int TERR_CX = 205, TERR_CZ = -190;
    /** The sunken courtyard south-east of the dome: centre, half-axes, depth below the walk. */
    static final int COURT_X = 217, COURT_Z = -148, COURT_RX = 12, COURT_RZ = 10, COURT_DEPTH = 8;
    /** The terraces' stair up the north-east lobe runs north along x 215..219. */
    static final int TSTAIR_X0 = 215, TSTAIR_X1 = 219;
    /** The terraces' lobe wraps the dome's north and east (degrees, z south). */
    static final double NE_A0 = -150, NE_A1 = 0;
    /** The earth bank against the dome's base (r 24.5..28) and the paved walk outside it (r 28..32.5). */
    static final double BANK_R = 28, WALK_R = 32.5;
    /** The SE lawn's mound and its toppled ruin. */
    static final int MOUND_X = 244, MOUND_Z = -174;

    private static double smooth01(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    /** How much of a lobe an angle (degrees, z south) lies in. */
    private static double lobe(double a, double from, double to) {
        return smooth01((a - from) / 15.0) * smooth01((to - a) / 15.0);
    }

    /** The hill's outline: radius from the dome's centre at angle a. */
    static double hillEdge(double a, int x, int z) {
        return 35 + 26 * lobe(a, NE_A0, NE_A1) + 25 * lobe(a, 10, 110) + 1.5 * (noise2(x / 5.0, z / 5.0, 701) - 0.5);
    }

    /** Height of the terraces' tier at radius r (0 on the walk level). */
    static int tierAt(double r) { return r < 36 ? 0 : r < 42 ? 5 : r < 48 ? 10 : 15; }

    /**
     * The terraces' height at (x, z): the tier, capped near the hill's rim so the outside steps back down in rock
     * ledges (5 down for every 2.5 in from the rim) instead of standing as one sheer face. 0 off the lobe.
     */
    static int neTier(int x, int z) {
        double r = Math.hypot(x - TERR_CX, z - TERR_CZ), a = Math.toDegrees(Math.atan2(z - TERR_CZ, x - TERR_CX));
        double e = hillEdge(a, x, z);
        if (r >= e || r < 36 || lobe(a, NE_A0, NE_A1) <= 0.5) return 0;
        return Math.max(0, Math.min(tierAt(r), 5 * (int) Math.floor((e - r) / 2.5)));
    }

    /** The terraces' stair: its height at z (the walk is 0), or MIN_VALUE off the stair. */
    static int terraceStair(int x, int z) {
        if (x < TSTAIR_X0 || x > TSTAIR_X1) return Integer.MIN_VALUE;
        // z -222..-226 steps 1..5, landing -227..-229 at 5, steps -230..-234 6..10, landing -235..-237 at 10,
        // steps -238..-242 11..15
        int k = -222 - z;
        if (k < 0 || k > 20) return Integer.MIN_VALUE;
        if (k <= 4) return k + 1;
        if (k <= 7) return 5;
        if (k <= 12) return k - 2;
        if (k <= 15) return 10;
        return k - 5;
    }

    /** The courtyard stair: down the court's north rim, 5 wide (x 215..219), a landing half way. */
    static int courtStair(int x, int z) {
        if (x < 215 || x > 219) return Integer.MIN_VALUE;
        int k = z + 160;   // z -160 is the top step
        if (k < 0 || k > 9) return Integer.MIN_VALUE;
        if (k <= 3) return -1 - k;          // -1..-4
        if (k <= 5) return -4;              // landing
        return -5 - (k - 6);                // -5..-8 at k 6..9; k 10 floor
    }

    /**
     * The Terrarium's hill: the dome's glass stands sunk into a floating hill instead of on a disc in the air. An earth
     * bank buries the dome's stone base (3 up against it, stepping down to the walk) except at its west door; round it
     * a paved walk with vine-hung arches over it every quarter; to the north the terraces (+5, +10, +15) wrap the dome
     * behind curved retaining walls, grass and plants spilling over their tops and through a few breaches, vines down
     * their faces, a half-buried broken arch and toppled column stubs with rubble skirts on them, a 5-wide stair with
     * landings up them, and their outside stepping back down to the rim in rock ledges; to the south-east a lawn with
     * a mound and a toppled ruin, and a courtyard sunk 8 into the hill, ringed by a curved retaining wall, a stair
     * down, a paved floor of rings round a pool with two channels and two stepped planters (where 材質's cobalt grass
     * will go). Underneath, the hill draws in at once in stepped rock ledges to a point.
     */
    private void terrariumHill(LabyrinthZone zn, int cx, int cz, int F) {
        int R = 64;
        modules.add(new Module("terrarium_hill", zn, "terraces", cx - R, F - 32, cz - R, cx + R, F + 20, cz + R));
        add(cx - R, F - 32, cz - R, cx + R, F + 20, cz + R, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, h = y - F;
            double r = Math.hypot(dx, dz), a = Math.toDegrees(Math.atan2(dz, dx));
            double edge = hillEdge(a, x, z);
            if (r > edge) return null;
            if (r < 24.5 && h >= 0) return null;          // the dome's own floor and garden
            double ne = lobe(a, NE_A0, NE_A1), se = lobe(a, 10, 110);
            // ---- the ground's height here (relative to the walk) and what its top is
            int top = 0;
            Mat skin = Mat.RAINBOW_GRASS;
            boolean door = dx < 0 && Math.abs(dz) <= 6;
            boolean walk = r < WALK_R && (r >= BANK_R || door);
            double ce = Math.hypot((x - COURT_X) / (double) COURT_RX, (z - COURT_Z) / (double) COURT_RZ);
            int ts = terraceStair(x, z), cs = courtStair(x, z);
            double md = Math.hypot(x - MOUND_X, z - MOUND_Z);
            if (walk) skin = r >= WALK_R - 0.7 ? Mat.BRICK : Mat.PALE;
            else if (r < BANK_R) top = r < 26 ? 3 : r < 27 ? 2 : 1;   // the bank burying the dome's base
            else if (ts != Integer.MIN_VALUE && ne > 0.5) { top = ts; skin = Mat.PALE; }
            else if (ne > 0.5 && r >= 36) top = neTier(x, z);
            else if (se > 0.3 && ce < 1.0) { top = -COURT_DEPTH; skin = Mat.PALE; }
            else if (se > 0.3 && ce < 1.12) top = 1;                  // the court's retaining wall, a coping 1 up
            else if (se > 0.3 && ce < 1.6) top = noise2(x / 3.0, z / 3.0, 705) > 0.55 ? 1 : 0;   // the mound over it
            else if (md < 9) top = (int) Math.round(4.2 * smooth01(1 - md / 9.0) + 0.6 * (noise2(x / 2.5, z / 2.5, 721) - 0.5));
            if (cs != Integer.MIN_VALUE && ce < 1.25 && se > 0.3) { top = cs; skin = Mat.PALE; }
            // underneath: drawn in at once, in ledges 4 deep every 3 in from the rim, to a point
            double inEdge = edge - r;
            // uneven, not one smooth bulge: the ledges' depth and spacing change round the hill, crags hang below some
            // of them, and the lowest point wanders
            double sect = noise2(4 * dx / Math.max(1, r) + 9, 4 * dz / Math.max(1, r) + 9, 731);
            int stepD = 3 + (int) Math.round(3 * sect), stepW = 2 + (int) Math.round(2 * noise2(6 * dx / Math.max(1, r) + 3, 6 * dz / Math.max(1, r) + 3, 733));
            int bottom = -2 - stepD * (int) Math.floor((inEdge + 2 * noise2(11 * dx / Math.max(1, r), 11 * dz / Math.max(1, r), 735)) / stepW)
                    - (int) (3 * noise2(x / 4.0, z / 4.0, 703));
            double crag = noise2(x / 3.5, z / 3.5, 737);
            if (crag > 0.72 && inEdge > 2) bottom -= 3 + (int) ((crag - 0.72) * 30);
            bottom = Math.max(-31 + (int) (8 * noise2(x / 6.0, z / 6.0, 739)), Math.min(bottom, top - 3));
            if (h < bottom) return null;
            // ---- above ground: stairs, balustrades, arches, plants, ruins
            if (h > top) {
                // vines down the terraces' retaining walls (on whichever side the higher terrace is)
                if (ne > 0.5 && ts == Integer.MIN_VALUE && r >= 33 && noise2(a / 6.0, h / 3.0, 719) > 0.5) {
                    for (Dir d : new Dir[]{Dir.EAST, Dir.WEST, Dir.SOUTH, Dir.NORTH}) {
                        int nx = x + d.dx, nz = z + d.dz;
                        if (terraceStair(nx, nz) != Integer.MIN_VALUE || neTier(nx, nz) <= h) continue;
                        return vine(d);
                    }
                }
                // pierced balustrades along the stairs (not at landings, where the terraces open off)
                if (h == top + 1 && ne > 0.5 && (x == TSTAIR_X0 - 1 || x == TSTAIR_X1 + 1)) {
                    int t2 = terraceStair(x == TSTAIR_X0 - 1 ? x + 1 : x - 1, z);
                    if (t2 != Integer.MIN_VALUE && t2 % 5 != 0 && top < t2 && (z & 1) == 0) return Mat.BRICK;
                }
                if (h == top + 1 && se > 0.3 && (x == 214 || x == 220) && courtStair(x == 214 ? 215 : 219, z) != Integer.MIN_VALUE
                        && courtStair(x == 214 ? 215 : 219, z) != -4 && (z & 1) == 0 && top < 0) return Mat.BRICK;
                // vine-hung arches over the walk (compression), every quarter
                if (r >= BANK_R - 0.5 && r < WALK_R + 0.3) {
                    for (double a0 : new double[]{-100, -20, 60, 140}) {
                        double da = Math.toRadians(a - a0), lat = Math.abs(r * Math.sin(da));
                        if (Math.cos(da) < 0 || lat > 1.2) continue;
                        if (h >= 6 && h <= 7) return Mat.PALE;            // the lintel
                        if (h == 8) return lat < 0.8 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                        if (r >= WALK_R - 0.5 && h >= 1 && h <= 5) return Mat.PALE;   // the outer pillar
                    }
                }
                // the half-buried broken arch on the second terrace, sunk 2 into it, its east side fallen
                if (z >= -231 && z <= -230 && ne > 0.5) {
                    double ad = Math.hypot(x - 228, h - 8);
                    if (ad >= 3.4 && ad < 5.4 && !(x > 229 && h > 10)) return Mat.PALE;
                }
                // toppled column stubs on the first terrace with rubble skirts
                for (int[] col : new int[][]{{196, -228}, {240, -210}, {226, -224}}) {
                    int cdx = x - col[0], cdz = z - col[1];
                    if (Math.abs(cdx) > 4 || Math.abs(cdz) > 4 || neTier(col[0], col[1]) != top) continue;
                    if (cdx >= 0 && cdx <= 1 && cdz >= 0 && cdz <= 1 && h <= top + 2 + (int) (3 * hash(col[0], 707, col[1]))) return Mat.PALE;
                    double cr = Math.hypot(cdx - 0.5, cdz - 0.5);
                    if (cr < 3.3 && h == top + 1 && noise2(x / 1.5, z / 1.5, 709) > 0.4) return cr < 2.2 ? Mat.CRACK : Mat.SOIL;
                }
                // the SE lawn's ruin: a toppled column lying across the mound's east flank and a broken wall stub
                if (md < 9) {
                    if (z == MOUND_Z + 2 && x >= MOUND_X + 1 && x <= MOUND_X + 7 && h == top + 1) return Mat.PALE;
                    if (x >= MOUND_X - 3 && x <= MOUND_X - 1 && z == MOUND_Z - 2 && h <= top + 4 - (x - (MOUND_X - 3)) * 2
                            && !(x == MOUND_X - 2 && h == top + 2)) return h == top + 1 ? Mat.CRACK : Mat.PALE;
                    if (Math.abs(z - (MOUND_Z + 2)) == 1 && x >= MOUND_X + 1 && x <= MOUND_X + 7 && h == top + 1
                            && noise2(x / 1.5, z / 1.5, 723) > 0.55) return Mat.CRACK;
                }
                // plants on the grass tops: tufts, ferns, flowers, the odd bush
                if (h == top + 1 && skin == Mat.RAINBOW_GRASS && !walk) {
                    double k = hash(x, 711, z);
                    if (k < 0.22) return Mat.SHORT_GRASS;
                    if (k < 0.36) return Mat.FERN;
                    if (k < 0.44) return hash(x, 713, z) < 0.5 ? Mat.FLOWER_WHITE : Mat.BLUE_FLOWER;
                    if (k < 0.465) return Mat.AZALEA_FLOWERING;
                    if (k < 0.48) return Mat.LEAVES;
                }
                return Mat.AIR;
            }
            // ---- at and under the ground
            if (h == top) {
                // a stair block on each step (it faces up the stair)
                if (ts != Integer.MIN_VALUE && ne > 0.5 && ts % 5 != 0 && terraceStair(x, z - 1) == ts + 1) return stair(true, Dir.NORTH, false);
                if (cs != Integer.MIN_VALUE && se > 0.3 && top != -4 && top > -COURT_DEPTH && courtStair(x, z - 1) == top + 1) return stair(true, Dir.NORTH, false);
                // the court's floor: rings of paving round a pool, with a channel north and one east
                if (top == -COURT_DEPTH && skin == Mat.PALE) {
                    double pd = Math.hypot(x - 220, z + 145);
                    if (pd < 3.2) return Mat.WATER;
                    boolean chN = x == 220 && z >= -157 && z < -148, chE = z == -145 && x > 223 && x <= 228;
                    if (ce < 0.93 && (chN || chE)) return Mat.WATER;
                    if (ce < 0.93 && ((Math.abs(x - 220) == 1 && z >= -157 && z < -148) || (Math.abs(z + 145) == 1 && x > 223 && x <= 228))) return Mat.BRICK;
                    if (pd < 4.2) return Mat.BRICK;
                    return ((int) Math.floor(pd) % 3 == 0) ? Mat.BRICK : (x + z & 3) == 0 ? Mat.CALCITE : Mat.PALE;
                }
                return skin;
            }
            // the retaining walls: a terrace's face toward the dome, curved, down to the level in front of it
            if (ne > 0.5 && r >= 36 && ts == Integer.MIN_VALUE && skin == Mat.RAINBOW_GRASS) {
                int bx = x - (int) Math.round(dx / r), bz = z - (int) Math.round(dz / r);
                int below = Math.hypot(bx - cx, bz - cz) < 36 ? 0 : neTier(bx, bz);
                if (top > below && h > below) {
                    boolean breach = noise2(a / 9.0, top, 715) > 0.78;
                    if (breach) return h >= top - 1 ? Mat.MOSS : Mat.SOIL;
                    return h == top - 1 ? Mat.BRICK : Mat.PALE;
                }
            }
            // the bank's face against the walk: a low curb of stone
            if (r < BANK_R && !walk && h >= 1) return h == top ? skin : Mat.BRICK;
            if (se > 0.3 && ce >= 1.0 && ce < 1.12 && h > -COURT_DEPTH) return h >= 0 ? Mat.BRICK : Mat.PALE;
            // the court pool is 2 deep in the middle, on pale calcite; the channels are 1 deep
            if (top == -COURT_DEPTH && h == top - 1) {
                double pd = Math.hypot(x - 220, z + 145);
                if (pd < 2.0) return Mat.WATER;
                if (pd < 4.2) return Mat.CALCITE;
            }
            if (h >= top - 2) return walk || skin == Mat.PALE ? Mat.PALE : Mat.SOIL;
            return Mat.CAVE_ROCK;
        });
        // the court's two stepped planters (two tiers each, 材質's cobalt grass will take their soil)
        for (int[] p : new int[][]{{211, -144}, {224, -152}}) courtPlanter(p[0], F - COURT_DEPTH, p[1]);
        // spawn spots on the walk, the first terrace, the court floor and the SE lawn
        anchor("terrarium_hill", cx + 30, F, cz, 3);
        anchor("terrarium_hill", 211, F + 5, -230, 3);
        anchor("terrarium_hill", 213, F - COURT_DEPTH, -151, 3);
        anchor("terrarium_hill", MOUND_X - 6, F, MOUND_Z + 6, 3);
    }

    /** A round two-tier planter on the courtyard floor: a stone ring, a raised soil ring inside, a crowned middle. */
    private void courtPlanter(int cx, int floorY, int cz) {
        add(cx - 4, floorY + 1, cz - 4, cx + 4, floorY + 4, cz + 4, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz);
            int h = y - floorY;
            if (d >= 3.6) return null;
            int tier = d < 1.6 ? 2 : 1;
            boolean lip = d >= 2.9 || (d >= 1.2 && d < 1.6);
            if (h < tier) return Mat.PALE;
            if (h == tier) return lip ? Mat.BRICK : Mat.MOSS;
            if (h == tier + 1 && !lip) {
                double k = hash(x, 717, z);
                return tier == 2 && d < 0.8 ? Mat.AZALEA_FLOWERING : k < 0.4 ? Mat.FERN : k < 0.6 ? Mat.BLUE_FLOWER : k < 0.8 ? Mat.SHORT_GRASS : null;
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ Terrarium glass dome

    /** The Terrarium dome is 23 wide in radius but about 30 high: heights are squashed by this factor. */
    static final double DOME_SQUASH = 23.0 / 30.0;

    private void dome(String name, LabyrinthZone zn, Frame f, int F) {
        int U = 0;
        module(name, zn, "dome", f, -27, 27, -27, 27, F - 6, F + 34);
        local(f, U - 27, U + 27, -27, 27, F - 6, F + 34, (u, v, y) -> {
            int du = u - U, h = y - F;
            double rr = Math.sqrt(du * du + v * v);
            if (rr > 26.5) return null;
            if (du < 0 && du >= -27 && Math.abs(v) <= 7 && galleryOpening(v, h) && rr > 17) return Mat.AIR;
            if (h < 0) {
                double reach = 25 + h * 1.2;
                if (rr > reach) return null;
                return h == -2 && rr > reach - 1 ? Mat.BRICK : Mat.PALE;
            }
            double a = angle(du, v);
            if (h == 0) {
                if (rr > 25) return null;
                if (rr >= 23) return Mat.PALE;
                if (Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6)) return rr < 1.5 ? Mat.BRICK : Mat.PALE;
                return hash(du, 2, v) < 0.35 ? Mat.MOSS : Mat.RAINBOW_GRASS;
            }
            // stone base ring
            if (h <= 4 && rr >= 23 && rr < 25) return h == 4 || h == 1 ? Mat.PALE : Mat.PALE;
            double hs = h * DOME_SQUASH, s = Math.sqrt(rr * rr + hs * hs);
            if (h > 4 && s >= 23 && s < 24.5) {
                double el = Math.toDegrees(Math.asin(Math.min(1, hs / s)));
                boolean meridian = lateral(rr, a, nearestSlot(a, 0, 30)) < 0.7;
                boolean parallel = Math.abs(el - 30) * Math.PI / 180 * s < 0.7 || Math.abs(el - 60) * Math.PI / 180 * s < 0.7;
                if (hs >= 22.5) return hs >= 23.2 ? Mat.LIGHT : Mat.BRICK;
                if (meridian && parallel) return Mat.LIGHT;
                if (meridian || parallel) return Mat.BRICK;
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
            if (ct < 8 + 1.2 * noise2(du / 3.0 + h, v / 3.0, 23)) return hash(du, h, v) < 0.22 ? Mat.FLOWER_LEAVES : hash(du, h + 1, v) < 0.04 ? Mat.LIGHT : Mat.LEAVES;
            if (h == 1 && rr < 3 && rr > 1.2 && hash(du, 4, v) < 0.5) return Mat.LOG;
            boolean path = Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6);
            // #93 round 8 (SR2 11:14, 13:43): the garden as SR2 has it. Ivy hangs down the inside of the stone base ring
            if (rr >= 22 && h >= 2 && h <= 4 && hash(du, h + 40, v) < 0.55) {
                Dir out = Math.abs(du) >= Math.abs(v) ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                int nu = du + (Math.abs(du) >= Math.abs(v) ? Integer.signum(du) : 0), nv = v + (Math.abs(du) >= Math.abs(v) ? 0 : Integer.signum(v));
                if (Math.sqrt(nu * nu + nv * nv) >= 23) return vine(out);
            }
            // a ring of slender cone cypresses between the paths
            for (int k = 0; k < 8; k++) {
                double ang = Math.toRadians(22.5 + 45 * k), cr = 18.5 + 1.5 * hash(k, 41, 7);
                int tu = (int) Math.round(cr * Math.cos(ang)), tv = (int) Math.round(cr * Math.sin(ang));
                int ch = 8 + (int) (hash(k, 43, 7) * 4);                       // 8..11 tall
                int dx = du - tu, dz = v - tv;
                if (Math.abs(dx) > 2 || Math.abs(dz) > 2) continue;
                if (dx == 0 && dz == 0 && h >= 1 && h <= 2) return Mat.LOG;
                double rad = 1.8 * Math.max(0, 1 - (h - 2) / (double) (ch - 1));
                if (h >= 2 && h <= ch && Math.sqrt(dx * dx + dz * dz) <= rad + 0.25 * (hash(du, h, v) - 0.5)) return Mat.CYPRESS;
                if (h == 1 && Math.abs(dx) <= 2 && Math.abs(dz) <= 2) return null;   // bare soil at the trunk's foot
            }
            // four round raised planters around the great tree, stone rims with bushes and flowers in them
            for (int k = 0; k < 4; k++) {
                double ang = Math.toRadians(45 + 90 * k);
                double pu = 8.5 * Math.cos(ang), pv = 8.5 * Math.sin(ang), pd = Math.hypot(du - pu, v - pv);
                if (pd >= 2.6) continue;
                if (h == 1) return pd >= 1.7 ? Mat.PALE : Mat.MOSS;
                if (h == 2 && pd < 1.7) {
                    double q = hash(du, 9, v);
                    return pd < 0.8 ? (k % 2 == 0 ? Mat.AZALEA_FLOWERING : Mat.AZALEA)
                            : q < 0.35 ? Mat.FLOWER_YELLOW : q < 0.6 ? Mat.BLUE_FLOWER : q < 0.8 ? Mat.FLOWER_WHITE : Mat.FERN;
                }
                if (h == 2 && pd >= 1.7 && hash(du, 10, v) < 0.25) return Mat.MOSS_CARPET;
                return null;
            }
            if (!path && h >= 1 && h <= 3) {
                int cx = Math.floorDiv(du, 6), cz = Math.floorDiv(v, 6);
                if (hash(cx, 31, cz) < 0.6) {
                    double bx = cx * 6 + 3, bz = cz * 6 + 3;
                    double d = Math.sqrt((du - bx) * (du - bx) + (v - bz) * (v - bz) + (h - 1.5) * (h - 1.5) * 1.5);
                    if (d < 1.8) return hash(du, h, v) < 0.25 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                }
                if (h == 1) {
                    // ground cover on most of the beds: grass, ferns and four kinds of flowers in drifts
                    double q = hash(du, 8, v), dr = noise2(du / 4.0, v / 4.0, 77);
                    if (q < 0.36) return Mat.SHORT_GRASS;
                    if (q < 0.48) return Mat.FERN;
                    if (q < 0.62) return dr > 0.66 ? Mat.FLOWER_YELLOW : dr > 0.5 ? Mat.BLUE_FLOWER : dr > 0.34 ? Mat.FLOWER_WHITE : Mat.PETALS;
                    if (q < 0.72) return Mat.MOSS_CARPET;
                }
            }
            return null;
        });
        anchor(name, f.x(-8, 8), F, f.z(-8, 8), 5);
        anchor(name, f.x(8, -8), F, f.z(8, -8), 5);
        anchor(name, f.x(8, 8), F, f.z(8, 8), 5);
    }
}
