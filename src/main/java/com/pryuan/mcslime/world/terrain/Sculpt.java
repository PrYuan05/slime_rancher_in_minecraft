package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * A window onto an unbounded terrain field: a ground height field plus smooth solids, shape carves
 * and volume carves (noise caves, lava), voxelised into a grid of {@link Mat}.
 *
 * <p>Coordinates are field coordinates: x in [x0, x1], z in [z0, z1], y in [0, height). Everything a
 * zone adds comes from functions of position or from a seeded cell grid, so two windows that overlap
 * produce exactly the same blocks in the overlap; that is what keeps the terrain continuous across
 * windows (and, in Phase 2, across chunks).
 *
 * <p>Solids are smooth-unioned into the ground so slabs and domes grow out of it instead of being
 * pasted on top. Each voxel is painted by whichever part is closest, using its depth below the
 * nearest open surface above it (0 = the top block), which gives grass lips over rock walls.
 */
public final class Sculpt {

    /** Ground height at a column (local y, may be fractional); {@link Double#NaN} for no ground. */
    @FunctionalInterface
    public interface Height {
        double at(double x, double z);
    }

    /** Chooses the block for one solid voxel. */
    @FunctionalInterface
    public interface Painter {
        Mat paint(Cell c);
    }

    /** Returns what replaces a voxel (AIR, WATER, LAVA) or null to leave it; {@code ground} is the column's ground height. */
    @FunctionalInterface
    public interface Volume {
        Mat at(int x, int y, int z, double ground);
    }

    /**
     * Blends the window edge into the surrounding world: {@code weight} is 1 inside and falls to 0 at
     * the border, where the ground meets {@code worldHeight} and the zone's shapes fade out.
     */
    public interface Feather {
        double weight(int x, int z);

        double worldHeight(int x, int z);

        /** Local y of the world's water surface at this column before the build, or -1 when it was dry. */
        default double worldWater(int x, int z) {
            return -1;
        }
    }

    /** What a painter knows about the voxel it paints. */
    public static final class Cell {
        public int x, y, z;
        /** Solid blocks above this one before the first open block (0 = exposed top). */
        public int depth;
        /** Ground steepness at this column (blocks of rise per block). */
        public double slope;
        public long seed;

        public double hash() {
            return Noise.hash01(seed, x, y, z);
        }
    }

    public record Solid(Shape shape, Painter painter, double blend) {}

    /** Empties a shape; voxels at or below {@code level} are filled with {@code fluid} instead of air. */
    public record Carve(Shape shape, Mat fluid, double level) {}

    public final int x0, z0, x1, z1, height, sea, sx, sz;
    public final long seed;
    private Height ground;
    private Painter groundPainter = c -> Mat.DIRT;
    private Volume volume;
    private Feather feather;
    private final List<Solid> solids = new ArrayList<>();
    private final List<Carve> carves = new ArrayList<>();
    private final byte[] grid;
    private static final Mat[] MATS = Mat.values();

    public Sculpt(int x0, int z0, int x1, int z1, int height, int sea, long seed) {
        this.x0 = x0;
        this.z0 = z0;
        this.x1 = x1;
        this.z1 = z1;
        this.height = height;
        this.sea = sea;
        this.seed = seed;
        this.sx = x1 - x0 + 1;
        this.sz = z1 - z0 + 1;
        this.grid = new byte[sx * sz * height];
    }

    public Sculpt ground(Height h, Painter p) {
        this.ground = h;
        this.groundPainter = p;
        return this;
    }

    public Sculpt volume(Volume v) {
        this.volume = v;
        return this;
    }

    public Sculpt feather(Feather f) {
        this.feather = f;
        return this;
    }

    public Sculpt add(Shape s, Painter p, double blend) {
        solids.add(new Solid(s, p, blend));
        return this;
    }

    public Sculpt carve(Shape s, Mat fluid, double level) {
        carves.add(new Carve(s, fluid, level));
        return this;
    }

    public Sculpt carve(Shape s) {
        return carve(s, Mat.AIR, -1);
    }

    private static double smin(double a, double b, double k) {
        if (k <= 0) return Math.min(a, b);
        double h = Math.max(0, Math.min(1, 0.5 + 0.5 * (b - a) / k));
        return b + (a - b) * h - k * h * (1 - h);
    }

    /** The ground value at any column (inside the window or not) after the feather's blend into the world. */
    public double blendedGround(int x, int z) {
        return groundAt(x, z, weight(x, z));
    }

    private double groundAt(int x, int z, double w) {
        double g = ground == null ? Double.NaN : ground.at(x, z);
        if (feather != null && w < 1) {
            double wh = feather.worldHeight(x, z);
            g = Double.isNaN(g) ? (w > 0.5 ? g : wh) : g * w + wh * (1 - w);
        }
        return g;
    }

    // ------------------------------------------------------------------ voxelisation

    /** Evaluates one column into {@code out} (length {@link #height}). Works for columns outside the window too. */
    public void evalColumn(int x, int z, Mat[] out) {
        double w = feather == null ? 1 : feather.weight(x, z);
        double g = groundAt(x, z, w);
        double slope = 0;
        if (!Double.isNaN(g)) {
            double gx = groundAt(x + 1, z, w) - groundAt(x - 1, z, w);
            double gz = groundAt(x, z + 1, w) - groundAt(x, z - 1, w);
            slope = Math.sqrt(gx * gx + gz * gz) * 0.5;
        }
        double fade = (1 - w) * 60;   // pushes shapes out of existence near the border
        List<Solid> col = new ArrayList<>();
        for (Solid s : solids) {
            Shape sh = s.shape;
            if (Math.abs(x - sh.cx) <= sh.bx && Math.abs(z - sh.cz) <= sh.bz) col.add(s);
        }
        List<Carve> ccol = new ArrayList<>();
        if (w >= 0.999) {
            for (Carve c : carves) {
                Shape sh = c.shape;
                if (Math.abs(x - sh.cx) <= sh.bx && Math.abs(z - sh.cz) <= sh.bz) ccol.add(c);
            }
        }
        boolean[] solid = new boolean[height];
        Painter[] painter = new Painter[height];
        Mat[] fill = new Mat[height];
        for (int y = 0; y < height; y++) {
            double py = y + 0.5;
            double d = Double.isNaN(g) ? Double.MAX_VALUE : py - g;
            double best = d;
            Painter p = groundPainter;
            for (Solid s : col) {
                if (Math.abs(py - s.shape.cy) > s.shape.by) continue;
                double ds = s.shape.dist(x, py, z) + fade;
                d = smin(d, ds, s.blend);
                if (ds < best) {
                    best = ds;
                    p = s.painter;
                }
            }
            Mat f = null;
            for (Carve c : ccol) {
                if (Math.abs(py - c.shape.cy) > c.shape.by) continue;
                if (c.shape.dist(x, py, z) < 0) f = y <= c.level ? c.fluid : Mat.AIR;
            }
            if (f == null && volume != null && w >= 0.999 && d < 0) f = volume.at(x, y, z, g);
            solid[y] = f == null && d < 0;
            painter[y] = p;
            fill[y] = f;
        }
        Cell cell = new Cell();
        cell.seed = seed;
        int depth = 0;
        // inside: the zone's own sea; in the border: whatever water the world had, so no dry pits or water walls
        double waterTop = (sea >= 0 && w > 0.9) ? sea : -1;
        if (feather != null && w <= 0.9) waterTop = feather.worldWater(x, z);
        for (int y = height - 1; y >= 0; y--) {
            if (solid[y]) {
                depth = (y < height - 1 && solid[y + 1]) ? depth + 1 : 0;
                cell.x = x;
                cell.y = y;
                cell.z = z;
                cell.depth = depth;
                cell.slope = slope;
                out[y] = painter[y].paint(cell);
            } else if (fill[y] != null) {
                out[y] = fill[y];
            } else {
                out[y] = y <= waterTop ? Mat.WATER : Mat.AIR;
            }
        }
    }

    /** Voxelises the whole window. */
    public Sculpt build() {
        Mat[] col = new Mat[height];
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                evalColumn(x, z, col);
                for (int y = 0; y < height; y++) set(x, y, z, col[y]);
            }
        }
        return this;
    }

    // ------------------------------------------------------------------ grid access

    public boolean inside(int x, int y, int z) {
        return x >= x0 && x <= x1 && z >= z0 && z <= z1 && y >= 0 && y < height;
    }

    private int index(int x, int y, int z) {
        return ((x - x0) * sz + (z - z0)) * height + y;
    }

    public Mat get(int x, int y, int z) {
        return inside(x, y, z) ? MATS[grid[index(x, y, z)] & 0xFF] : Mat.AIR;
    }

    public void set(int x, int y, int z, Mat m) {
        if (!inside(x, y, z)) return;
        int i = index(x, y, z);
        grid[i] = (byte) m.ordinal();
        if (crown) falls.set(i);
        else if (falls != null) falls.clear(i);
    }

    private java.util.BitSet falls;
    private boolean crown;

    /** From here until it is switched off, what is laid is a grown tree's crown: it falls once the tree is felled ({@link LeafHold}). */
    void crown(boolean on) {
        crown = on;
        if (on && falls == null) falls = new java.util.BitSet();
    }

    /** Whether the cell is part of a grown tree's crown. */
    public boolean falls(int x, int y, int z) {
        return falls != null && inside(x, y, z) && falls.get(index(x, y, z));
    }

    private final java.util.Map<Integer, Integer> trees = new java.util.HashMap<>();

    /** One block of an outdoor tree's wood: {@link TreeShapes#code} says which tree and which part of it. */
    void setTree(int x, int y, int z, int code) {
        if (!inside(x, y, z)) return;
        set(x, y, z, Mat.TREE_WOOD);
        trees.put(index(x, y, z), code);
    }

    /** What {@link #setTree} put in a cell that still holds {@link Mat#TREE_WOOD}. */
    public int tree(int x, int y, int z) {
        return trees.getOrDefault(index(x, y, z), 0);
    }

    /** Highest solid voxel in a window column, or -1. */
    public int top(int x, int z) {
        for (int y = height - 1; y >= 0; y--) {
            if (get(x, y, z).solid()) return y;
        }
        return -1;
    }

    /** Surface of any column: highest solid voxel and its material, evaluated even outside the window. */
    public record Surface(int y, Mat mat, boolean wet) {}

    public Surface surface(int x, int z) {
        // always the raw terrain (never decorations already drawn), so every window agrees
        Mat[] col = new Mat[height];
        evalColumn(x, z, col);
        for (int y = height - 1; y >= 0; y--) {
            if (col[y].solid()) return new Surface(y, col[y], y + 1 < height && col[y + 1].fluid());
        }
        return new Surface(-1, Mat.AIR, false);
    }

    /** Feather weight at a column (1 when no feather is set). */
    public double weight(int x, int z) {
        return feather == null ? 1 : feather.weight(x, z);
    }

    /** Voxelises a decoration shape. {@code hard} overwrites ground; otherwise it only fills air and plants. */
    public void stamp(Shape s, Mat m, boolean hard) {
        int ax = (int) Math.floor(s.cx - s.bx), bx = (int) Math.ceil(s.cx + s.bx);
        int ay = Math.max(0, (int) Math.floor(s.cy - s.by)), by = Math.min(height - 1, (int) Math.ceil(s.cy + s.by));
        int az = (int) Math.floor(s.cz - s.bz), bz = (int) Math.ceil(s.cz + s.bz);
        if (ax > x1 || bx < x0 || az > z1 || bz < z0 || ay > by) return;
        Part part = hard ? null : mainPart(s, ax, ay, az, bx, by, bz);
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x1); x++) {
            for (int z = Math.max(az, z0); z <= Math.min(bz, z1); z++) {
                for (int y = ay; y <= by; y++) {
                    if (part != null ? !part.has(x, y, z) : s.dist(x, y + 0.5, z) >= 0) continue;
                    Mat cur = get(x, y, z);
                    if (hard || cur == Mat.AIR || !cur.solid() && !cur.fluid()) set(x, y, z, m);
                }
            }
        }
    }

    /** The voxels of a soft stamp that are kept: one face-connected piece of its shape, in the shape's own box. */
    private record Part(int ax, int ay, int az, int ny, int nz, java.util.BitSet keep) {
        boolean has(int x, int y, int z) {
            return keep.get(((x - ax) * nz + (z - az)) * ny + (y - ay));
        }
    }

    /**
     * Soft stamps (leaves, shrubs) keep only the biggest face-connected piece of their shape. Ragged and wobbled
     * edges otherwise leave sprigs of one to a few leaves hanging in the air beside the crown. The piece is judged
     * over the shape's whole box, never just this window, so every chunk that draws part of the shape agrees.
     */
    private static Part mainPart(Shape s, int ax, int ay, int az, int bx, int by, int bz) {
        int nx = bx - ax + 1, ny = by - ay + 1, nz = bz - az + 1, n = nx * ny * nz;
        java.util.BitSet in = new java.util.BitSet(n);
        for (int x = 0; x < nx; x++)
            for (int z = 0; z < nz; z++)
                for (int y = 0; y < ny; y++)
                    if (s.dist(ax + x, ay + y + 0.5, az + z) < 0) in.set((x * nz + z) * ny + y);
        java.util.BitSet seen = new java.util.BitSet(n), best = new java.util.BitSet(n);
        int bestSize = 0;
        int[] queue = new int[n];
        for (int i = in.nextSetBit(0); i >= 0; i = in.nextSetBit(i + 1)) {
            if (seen.get(i)) continue;
            int head = 0, tail = 0;
            queue[tail++] = i;
            seen.set(i);
            while (head < tail) {
                int c = queue[head++];
                int y = c % ny, z = (c / ny) % nz, x = c / (ny * nz);
                if (y > 0 && in.get(c - 1) && !seen.get(c - 1)) { seen.set(c - 1); queue[tail++] = c - 1; }
                if (y < ny - 1 && in.get(c + 1) && !seen.get(c + 1)) { seen.set(c + 1); queue[tail++] = c + 1; }
                if (z > 0 && in.get(c - ny) && !seen.get(c - ny)) { seen.set(c - ny); queue[tail++] = c - ny; }
                if (z < nz - 1 && in.get(c + ny) && !seen.get(c + ny)) { seen.set(c + ny); queue[tail++] = c + ny; }
                int sx = ny * nz;
                if (x > 0 && in.get(c - sx) && !seen.get(c - sx)) { seen.set(c - sx); queue[tail++] = c - sx; }
                if (x < nx - 1 && in.get(c + sx) && !seen.get(c + sx)) { seen.set(c + sx); queue[tail++] = c + sx; }
            }
            if (tail > bestSize) {
                bestSize = tail;
                best.clear();
                for (int k = 0; k < tail; k++) best.set(queue[k]);
            }
        }
        return new Part(ax, ay, az, ny, nz, best);
    }

    /** A material chosen per column, e.g. leaves coloured by which side of a line they grow on. */
    @FunctionalInterface
    public interface ColumnMat {
        Mat at(int x, int z);
    }

    /** Like {@link #stamp(Shape, Mat, boolean)}, with the material picked per column. */
    public void stamp(Shape s, ColumnMat m, boolean hard) {
        int ax = (int) Math.floor(s.cx - s.bx), bx = (int) Math.ceil(s.cx + s.bx);
        int ay = Math.max(0, (int) Math.floor(s.cy - s.by)), by = Math.min(height - 1, (int) Math.ceil(s.cy + s.by));
        int az = (int) Math.floor(s.cz - s.bz), bz = (int) Math.ceil(s.cz + s.bz);
        if (ax > x1 || bx < x0 || az > z1 || bz < z0 || ay > by) return;
        Part part = hard ? null : mainPart(s, ax, ay, az, bx, by, bz);
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x1); x++) {
            for (int z = Math.max(az, z0); z <= Math.min(bz, z1); z++) {
                Mat cm = null;
                for (int y = ay; y <= by; y++) {
                    if (part != null ? !part.has(x, y, z) : s.dist(x, y + 0.5, z) >= 0) continue;
                    if (cm == null) cm = m.at(x, z);
                    Mat cur = get(x, y, z);
                    if (hard || cur == Mat.AIR || !cur.solid() && !cur.fluid()) set(x, y, z, cm);
                }
            }
        }
    }

    /** Number of voxels of each material, for tests and debug output. */
    public int[] histogram() {
        int[] h = new int[MATS.length];
        for (byte b : grid) h[b & 0xFF]++;
        return h;
    }
}
