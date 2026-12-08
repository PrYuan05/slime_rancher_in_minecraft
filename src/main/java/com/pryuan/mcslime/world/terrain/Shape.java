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
}
