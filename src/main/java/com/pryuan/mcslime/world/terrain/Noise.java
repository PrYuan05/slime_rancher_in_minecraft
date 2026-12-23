package com.pryuan.mcslime.world.terrain;

/**
 * Seeded gradient (Perlin) noise with no Minecraft dependency, so terrain kits can be unit tested.
 *
 * <p>SR2 terrain is smooth and large-scaled, so callers should keep octave counts low (1-3) and
 * scales large: high-frequency noise is what makes vanilla terrain look jagged.
 */
public final class Noise {
    private final int[] perm = new int[512];

    public Noise(long seed) {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;
        long s = seed ^ 0x5DEECE66DL;
        for (int i = 255; i > 0; i--) {
            s = s * 6364136223846793005L + 1442695040888963407L;
            int j = (int) ((s >>> 33) % (i + 1));
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double grad(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    /** 3D noise in roughly [-1, 1]. */
    public double noise(double x, double y, double z) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        int X = xi & 255, Y = yi & 255, Z = zi & 255;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        int a = perm[X] + Y, aa = perm[a] + Z, ab = perm[a + 1] + Z;
        int b = perm[X + 1] + Y, ba = perm[b] + Z, bb = perm[b + 1] + Z;
        return lerp(w,
                lerp(v, lerp(u, grad(perm[aa], xf, yf, zf), grad(perm[ba], xf - 1, yf, zf)),
                        lerp(u, grad(perm[ab], xf, yf - 1, zf), grad(perm[bb], xf - 1, yf - 1, zf))),
                lerp(v, lerp(u, grad(perm[aa + 1], xf, yf, zf - 1), grad(perm[ba + 1], xf - 1, yf, zf - 1)),
                        lerp(u, grad(perm[ab + 1], xf, yf - 1, zf - 1), grad(perm[bb + 1], xf - 1, yf - 1, zf - 1))));
    }

    /** 2D noise in roughly [-1, 1]. */
    public double noise(double x, double z) {
        return noise(x, 0.5, z);
    }

    /** Fractal sum of {@code octaves} layers; {@code scale} is the size in blocks of the largest feature. */
    public double fbm(double x, double z, double scale, int octaves) {
        double sum = 0, amp = 1, norm = 0, f = 1.0 / scale;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x * f + i * 31.7, z * f - i * 17.3);
            norm += amp;
            amp *= 0.5;
            f *= 2.0;
        }
        return sum / norm;
    }

    /** Integer hash in [0, 1) for per-block variation that does not need smoothness. */
    public static double hash01(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    /**
     * Distance from (x, z) to the nearest edge between Voronoi cells of size {@code cell}
     * (0 on an edge). Used for lava-crack plates and similar cracked ground.
     */
    public static double voronoiEdge(long seed, double x, double z, double cell) {
        double gx = x / cell, gz = z / cell;
        int cx = (int) Math.floor(gx), cz = (int) Math.floor(gz);
        double d1 = Double.MAX_VALUE, d2 = Double.MAX_VALUE;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int nx = cx + i, nz = cz + j;
                double px = nx + 0.15 + 0.7 * hash01(seed, nx, 0, nz);
                double pz = nz + 0.15 + 0.7 * hash01(seed, nx, 1, nz);
                double d = Math.hypot(gx - px, gz - pz);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
        return (d2 - d1) * 0.5 * cell;
    }

    /** A number in [0, 1) that is the same over one whole cell of {@link #voronoiEdge}'s pattern: one stone per plate. */
    public static double voronoiCell(long seed, double x, double z, double cell) {
        double gx = x / cell, gz = z / cell;
        int cx = (int) Math.floor(gx), cz = (int) Math.floor(gz), bx = cx, bz = cz;
        double best = Double.MAX_VALUE;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int nx = cx + i, nz = cz + j;
                double px = nx + 0.15 + 0.7 * hash01(seed, nx, 0, nz);
                double pz = nz + 0.15 + 0.7 * hash01(seed, nx, 1, nz);
                double d = Math.hypot(gx - px, gz - pz);
                if (d < best) {
                    best = d;
                    bx = nx;
                    bz = nz;
                }
            }
        }
        return hash01(seed, bx, 2, bz);
    }
}
