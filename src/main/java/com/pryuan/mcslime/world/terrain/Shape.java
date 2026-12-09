package com.pryuan.mcslime.world.terrain;

/**
 * A smooth solid described by an approximate signed distance (negative inside, in blocks).
 *
 * <p>SR2 rocks are rounded pebbles, lens-shaped slabs and soft domes, never sharp fractures, so every
 * shape here is a superquadric, capsule or torus. Shapes are voxelised later; keeping radii at 3+
 * blocks keeps them reading as round once they become cubes.
 */
public abstract class Shape {
    protected final double cx, cy, cz;
    private final double cosYaw, sinYaw, cosPitch, sinPitch;
    /** Half-size of the axis-aligned box that contains the whole shape, for quick rejection. */
    public final double bx, by, bz;

    protected Shape(double cx, double cy, double cz, double yaw, double pitch, double bx, double by, double bz) {
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.cosYaw = Math.cos(yaw);
        this.sinYaw = Math.sin(yaw);
        this.cosPitch = Math.cos(pitch);
        this.sinPitch = Math.sin(pitch);
        this.bx = bx;
        this.by = by;
        this.bz = bz;
    }

    public final boolean mayContain(double x, double y, double z) {
        return Math.abs(x - cx) <= bx && Math.abs(y - cy) <= by && Math.abs(z - cz) <= bz;
    }

    /** Signed distance at a world-local point. */
    public final double dist(double x, double y, double z) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double lx = dx * cosYaw + dz * sinYaw;
        double lz = -dx * sinYaw + dz * cosYaw;
        double ly = dy * cosPitch - lx * sinPitch;
        double lx2 = lx * cosPitch + dy * sinPitch;
        return local(lx2, ly, lz);
    }

    /** Distance in the shape's own frame (origin at its centre, unrotated). */
    protected abstract double local(double x, double y, double z);

    // ------------------------------------------------------------------ factories

    /**
     * Superquadric: {@code pXZ} shapes the footprint (2 = ellipse, 6+ = rounded square) and {@code pY}
     * the profile (2 = ellipsoid, 5 = flat lens slab, 9+ = flat-topped cliff pillar).
     */
    public static Shape superquadric(double x, double y, double z, double rx, double ry, double rz,
                                     double pXZ, double pY, double yaw, double pitch) {
        double b = Math.max(rx, Math.max(ry, rz)) * 1.05 + 1;
        double bxz = pitch == 0 && yaw == 0 ? Math.max(rx, 0) + 1 : b;
        return new Shape(x, y, z, yaw, pitch, pitch == 0 && yaw == 0 ? bxz : b,
                pitch == 0 ? ry + 1 : b, pitch == 0 && yaw == 0 ? rz + 1 : b) {
            private final double minR = Math.min(rx, Math.min(ry, rz));

            @Override
            protected double local(double lx, double ly, double lz) {
                double ax = Math.abs(lx) / rx, ay = Math.abs(ly) / ry, az = Math.abs(lz) / rz;
                double horiz = Math.pow(Math.pow(ax, pXZ) + Math.pow(az, pXZ), 1.0 / pXZ);
                double r = Math.pow(Math.pow(horiz, pY) + Math.pow(ay, pY), 1.0 / pY);
                return (r - 1.0) * minR;
            }
        };
    }

    public static Shape ellipsoid(double x, double y, double z, double rx, double ry, double rz) {
        return superquadric(x, y, z, rx, ry, rz, 2, 2, 0, 0);
    }

    public static Shape sphere(double x, double y, double z, double r) {
        return new Shape(x, y, z, 0, 0, r + 1, r + 1, r + 1) {
            @Override
            protected double local(double lx, double ly, double lz) {
                return Math.sqrt(lx * lx + ly * ly + lz * lz) - r;
            }
        };
    }

    /** Capsule from a to b whose radius tapers from {@code ra} to {@code rb}. */
    public static Shape capsule(double ax, double ay, double az, double bxp, double byp, double bzp, double ra, double rb) {
        double mx = (ax + bxp) / 2, my = (ay + byp) / 2, mz = (az + bzp) / 2;
        double r = Math.max(ra, rb) + 1;
        return new Shape(mx, my, mz, 0, 0,
                Math.abs(bxp - ax) / 2 + r, Math.abs(byp - ay) / 2 + r, Math.abs(bzp - az) / 2 + r) {
            private final double vx = bxp - ax, vy = byp - ay, vz = bzp - az;
            private final double len2 = Math.max(1e-9, vx * vx + vy * vy + vz * vz);

            @Override
            protected double local(double lx, double ly, double lz) {
                double px = lx + mx - ax, py = ly + my - ay, pz = lz + mz - az;
                double t = Math.max(0, Math.min(1, (px * vx + py * vy + pz * vz) / len2));
                double qx = px - vx * t, qy = py - vy * t, qz = pz - vz * t;
                return Math.sqrt(qx * qx + qy * qy + qz * qz) - (ra + (rb - ra) * t);
            }
        };
    }

    /**
     * Upright torus ring (a natural arch) standing in the vertical plane turned by {@code yaw}.
     * {@code minY} cuts the ring off below that local height, e.g. -R*0.2 leaves a little more than half.
     */
    public static Shape arch(double x, double y, double z, double major, double minor, double yaw, double cutBelow) {
        double b = major + minor + 1;
        return new Shape(x, y, z, yaw, 0, b, b, b) {
            @Override
            protected double local(double lx, double ly, double lz) {
                double q = Math.sqrt(lx * lx + ly * ly) - major;
                double d = Math.sqrt(q * q + lz * lz) - minor;
                return Math.max(d, cutBelow - ly);
            }
        };
    }

    /**
     * A melting ice spike from its base centre {@code a} to its tip {@code b}: radius {@code r0} at the base, thinning
     * as {@code (1 - t)^power} (above 1 the flanks curve in like a dripping icicle turned upright), with
     * {@code flutes} rounded ridges around it that wind {@code twist} radians from base to tip.
     */
    public static Spike spike(double ax, double ay, double az, double bxp, double byp, double bzp,
                              double r0, double power, int flutes, double fluteAmp, double twist) {
        return new Spike(ax, ay, az, bxp, byp, bzp, r0, power, flutes, fluteAmp, twist);
    }

    /** See {@link #spike}. */
    public static final class Spike extends Shape {
        private final double ax, ay, az, len, dx, dy, dz, ux, uy, uz, wx, wy, wz, r0, power, amp, twist;
        private final int flutes;

        Spike(double ax, double ay, double az, double bxp, double byp, double bzp,
              double r0, double power, int flutes, double amp, double twist) {
            super((ax + bxp) / 2, (ay + byp) / 2, (az + bzp) / 2, 0, 0,
                    Math.abs(bxp - ax) / 2 + r0 * (1 + amp) + 1, Math.abs(byp - ay) / 2 + r0 * (1 + amp) + 1,
                    Math.abs(bzp - az) / 2 + r0 * (1 + amp) + 1);
            this.ax = ax;
            this.ay = ay;
            this.az = az;
            double vx = bxp - ax, vy = byp - ay, vz = bzp - az;
            this.len = Math.max(1e-6, Math.sqrt(vx * vx + vy * vy + vz * vz));
            this.dx = vx / len;
            this.dy = vy / len;
            this.dz = vz / len;
            // a frame around the axis for the flutes' angle: u = axis x (0, 0, 1) (or x (1, 0, 0) when the axis is along z)
            double px = Math.abs(dz) < 0.9 ? 0 : 1, pz = Math.abs(dz) < 0.9 ? 1 : 0;
            double cx1 = dy * pz, cy1 = dz * px - dx * pz, cz1 = -dy * px;
            double cl = Math.sqrt(cx1 * cx1 + cy1 * cy1 + cz1 * cz1);
            this.ux = cx1 / cl;
            this.uy = cy1 / cl;
            this.uz = cz1 / cl;
            this.wx = dy * uz - dz * uy;
            this.wy = dz * ux - dx * uz;
            this.wz = dx * uy - dy * ux;
            this.r0 = r0;
            this.power = power;
            this.flutes = flutes;
            this.amp = amp;
            this.twist = twist;
        }

        /** -1..1 around the spike at a world point: 1 on a flute's ridge, -1 in the groove between two. */
        public double ridge(double x, double y, double z) {
            double px = x - ax, py = y - ay, pz = z - az;
            double t = Math.max(0, Math.min(1, (px * dx + py * dy + pz * dz) / len));
            double qu = px * ux + py * uy + pz * uz, qw = px * wx + py * wy + pz * wz;
            return Math.cos(flutes * Math.atan2(qw, qu) + twist * t);
        }

        /** 0 at the base, 1 at the tip, for a world point. */
        public double along(double x, double y, double z) {
            return Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / len));
        }

        @Override
        protected double local(double lx, double ly, double lz) {
            double px = lx + cx - ax, py = ly + cy - ay, pz = lz + cz - az;
            double s = px * dx + py * dy + pz * dz, t = s / len;
            double tc = Math.max(0, Math.min(1, t));
            double qx = px - dx * s, qy = py - dy * s, qz = pz - dz * s;
            double rad = Math.sqrt(qx * qx + qy * qy + qz * qz);
            double qu = qx * ux + qy * uy + qz * uz, qw = qx * wx + qy * wy + qz * wz;
            double r = r0 * Math.pow(1 - tc, power) * (1 + amp * Math.cos(flutes * Math.atan2(qw, qu) + twist * tc));
            r = Math.max(r, 0.75 * Math.min(1, (1 - tc) * len / 2));   // keep the last few blocks a solid one-wide tip
            double d = rad - r;
            if (t < 0) d = Math.max(d, -s);
            if (t > 1) d = Math.max(d, s - len);
            return d;
        }
    }

    /**
     * A tube swept along a Catmull-Rom spline through {@code pts} ({x, y, z, radius} each), its radius eased between
     * the control points: flowing ice waves, hooked horns and ribs. The curve passes through every point; the first
     * and last are its ends.
     */
    public static Sweep sweep(double[]... pts) {
        return new Sweep(pts);
    }

    /** See {@link #sweep}. */
    public static final class Sweep extends Shape {
        /** Segment ends and radii: ax, ay, az, bx, by, bz, ra, rb per segment. */
        private final double[] seg;
        private final int count;

        private Sweep(double[][] pts) {
            this(sample(pts));
        }

        private Sweep(double[] seg) {
            super(centre(seg, 0), centre(seg, 1), centre(seg, 2), 0, 0, half(seg, 0), half(seg, 1), half(seg, 2));
            this.seg = seg;
            this.count = seg.length / 8;
        }

        private static double[] sample(double[][] p) {
            int n = p.length;
            java.util.List<double[]> out = new java.util.ArrayList<>();
            for (int i = 0; i < n - 1; i++) {
                double[] p0 = p[Math.max(0, i - 1)], p1 = p[i], p2 = p[i + 1], p3 = p[Math.min(n - 1, i + 2)];
                double len = Math.sqrt(sq(p2[0] - p1[0]) + sq(p2[1] - p1[1]) + sq(p2[2] - p1[2]));
                int steps = Math.max(1, (int) Math.ceil(len / 1.5));
                for (int k = 0; k <= steps; k++) {
                    if (i > 0 && k == 0) continue;
                    double t = (double) k / steps, t2 = t * t, t3 = t2 * t;
                    double[] q = new double[4];
                    for (int c = 0; c < 3; c++)
                        q[c] = 0.5 * (2 * p1[c] + (-p0[c] + p2[c]) * t + (2 * p0[c] - 5 * p1[c] + 4 * p2[c] - p3[c]) * t2
                                + (-p0[c] + 3 * p1[c] - 3 * p2[c] + p3[c]) * t3);
                    double e = t * t * (3 - 2 * t);
                    q[3] = p1[3] + (p2[3] - p1[3]) * e;
                    out.add(q);
                }
            }
            double[] seg = new double[(out.size() - 1) * 8];
            for (int i = 0; i + 1 < out.size(); i++) {
                double[] a = out.get(i), b = out.get(i + 1);
                System.arraycopy(new double[]{a[0], a[1], a[2], b[0], b[1], b[2], a[3], b[3]}, 0, seg, i * 8, 8);
            }
            return seg;
        }

        private static double sq(double v) {
            return v * v;
        }

        private static double lo(double[] s, int c) {
            double m = Double.MAX_VALUE;
            for (int i = 0; i < s.length; i += 8) m = Math.min(m, Math.min(s[i + c], s[i + 3 + c]) - Math.max(s[i + 6], s[i + 7]));
            return m;
        }

        private static double hi(double[] s, int c) {
            double m = -Double.MAX_VALUE;
            for (int i = 0; i < s.length; i += 8) m = Math.max(m, Math.max(s[i + c], s[i + 3 + c]) + Math.max(s[i + 6], s[i + 7]));
            return m;
        }

        private static double centre(double[] s, int c) {
            return (lo(s, c) + hi(s, c)) / 2;
        }

        private static double half(double[] s, int c) {
            return (hi(s, c) - lo(s, c)) / 2 + 1;
        }

        /** The part of the tube that can reach column ({@code x}, {@code z}), or null: a cheap per-column filter. */
        public Sweep near(double x, double z) {
            double[] keep = new double[seg.length];
            int k = 0;
            for (int i = 0; i < seg.length; i += 8) {
                double r = Math.max(seg[i + 6], seg[i + 7]) + 1;
                if (x < Math.min(seg[i], seg[i + 3]) - r || x > Math.max(seg[i], seg[i + 3]) + r) continue;
                if (z < Math.min(seg[i + 2], seg[i + 5]) - r || z > Math.max(seg[i + 2], seg[i + 5]) + r) continue;
                System.arraycopy(seg, i, keep, k, 8);
                k += 8;
            }
            return k == 0 ? null : new Sweep(java.util.Arrays.copyOf(keep, k));
        }

        @Override
        protected double local(double lx, double ly, double lz) {
            double x = lx + cx, y = ly + cy, z = lz + cz, best = Double.MAX_VALUE;
            for (int i = 0; i < count * 8; i += 8) {
                double vx = seg[i + 3] - seg[i], vy = seg[i + 4] - seg[i + 1], vz = seg[i + 5] - seg[i + 2];
                double px = x - seg[i], py = y - seg[i + 1], pz = z - seg[i + 2];
                double len2 = Math.max(1e-9, vx * vx + vy * vy + vz * vz);
                double t = Math.max(0, Math.min(1, (px * vx + py * vy + pz * vz) / len2));
                double qx = px - vx * t, qy = py - vy * t, qz = pz - vz * t;
                double d = Math.sqrt(qx * qx + qy * qy + qz * qz) - (seg[i + 6] + (seg[i + 7] - seg[i + 6]) * t);
                if (d < best) best = d;
            }
            return best;
        }
    }

    /** Adds low-frequency noise to the surface so outlines are organic instead of perfectly geometric. */
    public static Shape wobble(Shape base, Noise noise, double scale, double amp) {
        return new Shape(base.cx, base.cy, base.cz, 0, 0, base.bx + amp, base.by + amp, base.bz + amp) {
            @Override
            protected double local(double lx, double ly, double lz) {
                double wx = lx + base.cx, wy = ly + base.cy, wz = lz + base.cz;
                return base.dist(wx, wy, wz) + amp * noise.noise(wx / scale, wy / scale, wz / scale);
            }
        };
    }

    /**
     * Per-voxel jitter of the surface: each block cell gets its own offset in [-amp, amp] from a coordinate hash, so a
     * voxelised blob loses its flat faces and square corners and gets a ragged, leafy edge (sprigs out, notches in).
     * Window-independent (pure function of the cell), so neighbouring chunks agree.
     */
    public static Shape ragged(Shape base, long salt, double amp) {
        return new Shape(base.cx, base.cy, base.cz, 0, 0, base.bx + amp, base.by + amp, base.bz + amp) {
            @Override
            protected double local(double lx, double ly, double lz) {
                double wx = lx + base.cx, wy = ly + base.cy, wz = lz + base.cz;
                long h = salt * 0x9E3779B97F4A7C15L ^ (long) Math.floor(wx) * 0x85EBCA77C2B2AE63L
                        ^ (long) Math.floor(wy) * 0xC2B2AE3D27D4EB4FL ^ (long) Math.floor(wz) * 0x165667B19E3779F9L;
                h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
                double u = (h >>> 11) * 0x1.0p-53;
                return base.dist(wx, wy, wz) + amp * (2 * u - 1);
            }
        };
    }
}
