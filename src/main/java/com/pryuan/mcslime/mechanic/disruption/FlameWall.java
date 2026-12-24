package com.pryuan.mcslime.mechanic.disruption;

import net.minecraft.world.phys.Vec3;

/**
 * A wall of rainbow flames: where its foot runs, and how wide and high it is. Both sides can know it, so it needs no blocks.
 *
 * @param x      the middle of its foot, kept to sixteenths of a block so that its light lies on the floor's texels
 * @param yaw    in degrees, kept to 256ths of a turn; at 0 it runs along x and its front looks along z
 * @param width  in blocks, kept to eighths, as are its height and its radius; {@link #LARGEST} at most
 * @param radius 0 if it is straight, else how far behind it the point lies that it runs round
 * @param seed   0 to {@link #SEEDS}: two walls with the same one burn alike
 */
public record FlameWall(double x, double y, double z, float yaw, float width, float height, float radius, int seed) {
    public static final float LARGEST = 31.0F;
    public static final int SEEDS = 250;

    public FlameWall {
        if (!(width >= 1 && width <= LARGEST && height >= 1 && height <= LARGEST && radius >= 0 && radius <= LARGEST && seed >= 0 && seed <= SEEDS))
            throw new IllegalArgumentException("flames " + width + " x " + height + ", radius " + radius + ", seed " + seed);
        x = Math.round(x * 16) / 16.0;
        y = Math.round(y * 16) / 16.0;
        z = Math.round(z * 16) / 16.0;
        yaw = turn(yaw) * 360 / 256F;
        width = Math.round(width * 8) / 8F;
        height = Math.round(height * 8) / 8F;
        radius = Math.round(radius * 8) / 8F;
    }

    private static int turn(float yaw) {
        return Math.round(yaw * 256 / 360) & 255;
    }

    /** Which way it runs, in 256ths of a turn. */
    public int turn() {
        return turn(yaw);
    }

    /** The place so far along it from the middle of its foot (seen from its front: + to the right), so far before it and up. */
    public Vec3 at(double along, double before, double up) {
        double cos = Math.cos(Math.toRadians(yaw)), sin = Math.sin(Math.toRadians(yaw)), a = along, b = before;
        if (radius > 0) {
            a = (radius + before) * Math.sin(along / radius);
            b = (radius + before) * Math.cos(along / radius) - radius;
        }
        return new Vec3(x + a * cos - b * sin, y + up, z + a * sin + b * cos);
    }

    /** The other way round from {@link #at}: how far along the wall (x), up (y) and before it (z) a place is. */
    public Vec3 from(Vec3 place) {
        double cos = Math.cos(Math.toRadians(yaw)), sin = Math.sin(Math.toRadians(yaw)), dx = place.x - x, dz = place.z - z;
        double a = dx * cos + dz * sin, b = dz * cos - dx * sin;
        if (radius > 0) {
            double out = Math.hypot(a, b + radius);
            a = radius * Math.atan2(a, b + radius);
            b = out - radius;
        }
        return new Vec3(a, place.y - y, b);
    }
}
