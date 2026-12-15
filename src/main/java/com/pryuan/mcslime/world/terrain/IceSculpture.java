package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * A free-standing ice landmark far taller than a terrain kit's box (Powderfall's wave arch, hooked fang, rib arch and
 * monolith peaks), built from smooth-blended solids with round holes cut through, and voxelised column by column so
 * worldgen can place each chunk's share as a decoration. Smooth flowing ice is translucent glacier ice under a thick
 * cap of snow wherever it faces up; icicles pale toward their points; monoliths are chiseled ice blocks. Pure Java.
 *
 * <p>All coordinates are kit-local (local y 0 = world y {@code ArchipelagoTerrain.BASE_Y}).
 */
public final class IceSculpture {
    /** How a part is painted. */
    public enum Role { ICE, ICICLE, MONOLITH, SNOW, NEEDLE }

    private record Part(Shape shape, Role role, double blend) {}

    private final String name;
    private final List<Part> solids = new ArrayList<>();
    private final List<Shape> holes = new ArrayList<>();
    /** Aurora seams on the ground in the gaps: {x, local ground y, z}. */
    private final List<int[]> glows = new ArrayList<>();
    /** Inclusive box of everything the sculpture can fill (after {@link #finish}). */
    public int minX, minZ, maxX, maxZ, minY, maxY;

    public IceSculpture(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    /** Adds a solid, smooth-blended over {@code blend} blocks into the parts already there. */
    public IceSculpture add(Shape s, Role role, double blend) {
        solids.add(new Part(s, role, blend));
        return this;
    }

    /** Cuts a hole (a window, the space under an arch) through the solids. */
    public IceSculpture hole(Shape s) {
        holes.add(s);
        return this;
    }

    /**
     * An icicle hanging from ({@code x}, {@code top}, {@code z}) {@code len} blocks down to a point, {@code r} thick at
     * its root; centred on a block column so the point always shows.
     */
    public IceSculpture icicle(double x, double top, double z, double len, double r) {
        double px = Math.floor(x), pz = Math.floor(z);
        return add(Shape.spike(px, top, pz, px, top - len, pz, r, 1.15, 4, 0.1, 0), Role.ICICLE, 1.5);
    }

    /**
     * A sharp icicle: a straight cone down a block-centred axis, so it steps 5 -> 3 -> 1 blocks wide, with a pointed
     * {@link Mat#ICICLE_TIP} hung under its end.
     */
    public IceSculpture sharpIcicle(double x, double top, double z, double len, double r) {
        double px = Math.floor(x) + 0.5, pz = Math.floor(z) + 0.5;
        return add(Shape.spike(px, top, pz, px, top - len, pz, r, 1.0, 4, 0.08, 0), Role.NEEDLE, 1.5);
    }

    /**
     * A chiseled ice block: a chamfered box {@code 2hx x 2hy x 2hz} standing on {@code bottom}, turned {@code yaw}
     * and tipped {@code tilt}, under a rounded cushion of snow that overhangs its top edges.
     */
    public IceSculpture block(double x, double bottom, double z, double hx, double hy, double hz, double yaw, double tilt) {
        double cy = bottom + hy;
        add(Shape.superquadric(x, cy, z, hx, hy, hz, 7, 7, yaw, tilt), Role.MONOLITH, 0);
        // the cap follows the block's tilt: its centre sits on the tipped top face
        double tx = -Math.sin(tilt) * Math.cos(yaw) * hy, tz = -Math.sin(tilt) * Math.sin(yaw) * hy, ty = Math.cos(tilt) * hy;
        add(Shape.superquadric(x + tx, cy + ty + 0.6, z + tz, hx + 0.9, 1.7, hz + 0.9, 5, 2.2, yaw, tilt), Role.SNOW, 0);
        return this;
    }

    /**
     * A seam of aurora light on the ground from ({@code x0}, {@code z0}) to ({@code x1}, {@code z1}); {@code ground}
     * gives the local ground height to look near (the placer settles each cell onto the real surface).
     */
    public IceSculpture seam(double x0, double z0, double x1, double z1, java.util.function.DoubleBinaryOperator ground) {
        int n = (int) Math.ceil(Math.hypot(x1 - x0, z1 - z0));
        int[] last = null;
        for (int k = 0; k <= n; k++) {
            double t = n == 0 ? 0 : (double) k / n;
            int x = (int) Math.floor(x0 + (x1 - x0) * t), z = (int) Math.floor(z0 + (z1 - z0) * t);
            if (last != null && last[0] == x && last[2] == z) continue;
            last = new int[]{x, (int) Math.floor(ground.applyAsDouble(x + 0.5, z + 0.5)), z};
            glows.add(last);
        }
        return this;
    }

    public List<int[]> glows() {
        return glows;
    }

    /** Fixes the bounding box; call once after the last part. */
    public IceSculpture finish() {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        for (Part p : solids) {
            Shape s = p.shape;
            x0 = Math.min(x0, (int) Math.floor(s.cx - s.bx));
            x1 = Math.max(x1, (int) Math.ceil(s.cx + s.bx));
            z0 = Math.min(z0, (int) Math.floor(s.cz - s.bz));
            z1 = Math.max(z1, (int) Math.ceil(s.cz + s.bz));
            y0 = Math.min(y0, (int) Math.floor(s.cy - s.by));
            y1 = Math.max(y1, (int) Math.ceil(s.cy + s.by));
        }
        for (int[] g : glows) {
            x0 = Math.min(x0, g[0]);
            x1 = Math.max(x1, g[0]);
            z0 = Math.min(z0, g[2]);
            z1 = Math.max(z1, g[2]);
        }
        minX = x0;
        maxX = x1;
        minZ = z0;
        maxZ = z1;
        minY = y0;
        maxY = y1;
        return this;
    }

    /** True when the sculpture can fill something in the column box [x0, x1] x [z0, z1]. */
    public boolean reaches(int x0, int z0, int x1, int z1) {
        return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
    }

    private static double smin(double a, double b, double k) {
        if (k <= 0) return Math.min(a, b);
        double h = Math.max(0, Math.min(1, 0.5 + 0.5 * (b - a) / k));
        return b + (a - b) * h - k * h * (1 - h);
    }

    /** The parts that can reach a column, sweeps cut down to their nearby segments. */
    private List<Part> partsAt(int x, int z) {
        List<Part> col = new ArrayList<>();
        for (Part p : solids) {
            Shape s = p.shape;
            if (Math.abs(x - s.cx) > s.bx || Math.abs(z - s.cz) > s.bz) continue;
            if (s instanceof Shape.Sweep sw) {
                Shape.Sweep near = sw.near(x, z);
                if (near != null) col.add(new Part(near, p.role, p.blend));
            } else {
                col.add(p);
            }
        }
        return col;
    }

    private List<Shape> holesAt(int x, int z) {
        List<Shape> col = new ArrayList<>();
        for (Shape h : holes) if (Math.abs(x - h.cx) <= h.bx && Math.abs(z - h.cz) <= h.bz) col.add(h);
        return col;
    }

    /** Field value (negative inside) from prepared part lists, and the part closest to the point. */
    private static double field(List<Part> parts, List<Shape> holes, double x, double y, double z, Part[] who) {
        double d = Double.MAX_VALUE, best = Double.MAX_VALUE;
        for (Part p : parts) {
            if (Math.abs(y - p.shape.cy) > p.shape.by + p.blend) continue;
            double ds = p.shape.dist(x, y, z);
            d = d == Double.MAX_VALUE ? ds : smin(d, ds, p.blend);
            if (ds < best) {
                best = ds;
                if (who != null) who[0] = p;
            }
        }
        for (Shape h : holes) {
            if (Math.abs(y - h.cy) > h.by) continue;
            d = Math.max(d, -h.dist(x, y, z));
        }
        return d;
    }

    /**
     * The sculpture's blocks in one column: {@code out[y - minY]} for local y from {@link #minY} to {@link #maxY},
     * null where it is not.
     */
    public void column(int x, int z, Mat[] out) {
        column(x, z, out, null);
    }

    /** Thickness of the translucent ice shell over the opaque deep-ice core, in blocks. */
    static final double SHELL = 2.0;

    /** {@link #shape} code: a full block. */
    public static final byte FULL = 0;
    /** {@link #shape} code: a bottom slab (only the lower half of the voxel is inside). */
    public static final byte SLAB = 1;

    /**
     * Stair code for a bottom-half stair whose tall side faces {@code facing} (0 north, 1 east, 2 south, 3 west), with
     * {@code corner} 0 straight, 1 outer-left, 2 outer-right (as vanilla stairs name their outer corners).
     */
    public static byte stair(int facing, int corner) {
        return (byte) (2 + facing * 3 + corner);
    }

    /**
     * As {@link #column(int, int, Mat[])}, also filling {@code shape[y - minY]} (when not null): exposed top edges of
     * snow caps and monolith ice become stairs and slabs, so the chiseled blocks get chamfers and the snow cushions
     * round off. {@link #FULL} everywhere else.
     */
    public void column(int x, int z, Mat[] out, byte[] shape) {
        int h = maxY - minY + 1;
        java.util.Arrays.fill(out, 0, h, null);
        if (shape != null) java.util.Arrays.fill(shape, 0, h, FULL);
        List<Part> parts = partsAt(x, z);
        if (parts.isEmpty()) return;
        List<Shape> hs = holesAt(x, z);
        Part[] owner = new Part[h];
        double[] fv = new double[h];
        Part[] who = new Part[1];
        for (int i = 0; i < h; i++) {
            who[0] = null;
            fv[i] = field(parts, hs, x, minY + i + 0.5, z, who);
            if (fv[i] < 0) owner[i] = who[0];
        }
        // neighbour columns, only built when a surface voxel needs its slope
        List<Part>[] nb = null;
        List<Shape>[] nh = null;
        int depth = 0;
        for (int i = h - 1; i >= 0; i--) {
            Part p = owner[i];
            if (p == null) {
                depth = -1;
                continue;
            }
            depth = depth < 0 || i == h - 1 ? 0 : depth + 1;
            double py = minY + i + 0.5;
            Mat m;
            switch (p.role) {
                case ICICLE, NEEDLE -> m = Mat.GLACIER_ICICLE;
                case SNOW -> m = Mat.GLACIER_SNOW_CAP;
                default -> {
                    // ice: snow lies three deep on anything gentler than about 72 degrees, so stepped slopes read as one snow cover
                    int capDepth = p.role == Role.ICE ? 3 : 1;
                    boolean cap = false;
                    if (depth <= capDepth) {
                        if (nb == null) {
                            nb = neighbourParts(x, z);
                            nh = neighbourHoles(x, z);
                        }
                        cap = normalY(nb, nh, parts, hs, x, py, z) > (p.role == Role.ICE ? 0.3 : 0.6);
                    }
                    // ice: a translucent shell about SHELL blocks thick over an opaque deep-ice core
                    m = cap ? Mat.GLACIER_SNOW_CAP : p.role != Role.ICE ? Mat.MONOLITH_ICE
                            : fv[i] > -SHELL ? Mat.GLACIER_ICE_CORE : Mat.GLACIER_DEEP_ICE;
                }
            }
            out[i] = m;
            if (shape != null && (m == Mat.MONOLITH_ICE || m == Mat.GLACIER_SNOW_CAP) && (i == h - 1 || owner[i + 1] == null)) {
                if (nb == null) {
                    nb = neighbourParts(x, z);
                    nh = neighbourHoles(x, z);
                }
                shape[i] = edge(nb, nh, parts, hs, x, py, z);
            }
        }
        // a pointed end under each sharp icicle's last block
        for (int i = 1; i < h; i++) {
            Part p = owner[i];
            if (p != null && p.role == Role.NEEDLE && owner[i - 1] == null && out[i - 1] == null
                    && ((Shape.Spike) p.shape).along(x, minY + i + 0.5, z) > 0.8) out[i - 1] = Mat.ICICLE_TIP;
        }
    }

    /** dx, dz of north, east, south, west. */
    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    /** Index into the neighbour lists (east, west, south, north) for each of {@link #DIRS}. */
    private static final int[] NB = {3, 0, 2, 1};

    /** Shape of an exposed top voxel: a slab if its upper half is outside, a stair on an edge, full otherwise. */
    private static byte edge(List<Part>[] nb, List<Shape>[] nh, List<Part> here, List<Shape> hh, double x, double py, double z) {
        if (field(here, hh, x, py + 0.3, z, null) >= 0) return SLAB;
        boolean[] air = new boolean[4];
        int n = 0;
        for (int d = 0; d < 4; d++) {
            air[d] = field(nb[NB[d]], nh[NB[d]], x + DIRS[d][0], py, z + DIRS[d][1], null) >= 0;
            if (air[d]) n++;
        }
        if (n == 1) {
            for (int d = 0; d < 4; d++) if (air[d]) return stair((d + 2) % 4, 0);
        }
        if (n == 2) {
            for (int a = 0; a < 4; a++) {
                int b = (a + 1) % 4;
                if (!air[a] || !air[b]) continue;
                // tall quarter in the corner away from both open sides: face away from a; the other solid side
                // (away from b) is counter-clockwise of that facing -> outer-left, else outer-right
                int facing = (a + 2) % 4, other = (b + 2) % 4;
                return stair(facing, other == (facing + 3) % 4 ? 1 : 2);
            }
        }
        return FULL;
    }

    @SuppressWarnings("unchecked")
    private List<Part>[] neighbourParts(int x, int z) {
        return new List[]{partsAt(x + 1, z), partsAt(x - 1, z), partsAt(x, z + 1), partsAt(x, z - 1)};
    }

    @SuppressWarnings("unchecked")
    private List<Shape>[] neighbourHoles(int x, int z) {
        return new List[]{holesAt(x + 1, z), holesAt(x - 1, z), holesAt(x, z + 1), holesAt(x, z - 1)};
    }

    private static double normalY(List<Part>[] nb, List<Shape>[] nh, List<Part> here, List<Shape> hh, double x, double y, double z) {
        double gx = field(nb[0], nh[0], x + 1, y, z, null) - field(nb[1], nh[1], x - 1, y, z, null);
        double gz = field(nb[2], nh[2], x, y, z + 1, null) - field(nb[3], nh[3], x, y, z - 1, null);
        double gy = field(here, hh, x, y + 1, z, null) - field(here, hh, x, y - 1, z, null);
        double len = Math.sqrt(gx * gx + gy * gy + gz * gz);
        return len < 1e-9 ? 0 : gy / len;
    }
}
