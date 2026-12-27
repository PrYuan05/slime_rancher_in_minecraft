package com.pryuan.mcslime.client.model;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import org.joml.Vector3fc;

/**
 * A face whose picture lies on the world and not on the face: a point of the world has the same texel in every face of one plane, whichever
 * block draws it. So the picture runs on from block to block, and two faces that overlap in one plane show the same there and do not flicker.
 *
 * <p>The picture repeats every half of its own width, so a face as long as that half needs no cut. 16 texels to a block.
 *
 * @param x across the picture in the world: level, to the right of someone who looks at the face ({@code z} the same; it has no height)
 * @param downX down the picture: the steepest way down the face
 */
record LaidQuad(BakedQuad quad, double x, double z, double downX, double downY, double downZ) {
    static LaidQuad of(BakedQuad quad) {
        Vector3fc a = quad.position0(), b = quad.position1(), c = quad.position2(), d = quad.position3();
        double ux = c.x() - a.x(), uy = c.y() - a.y(), uz = c.z() - a.z(), vx = d.x() - b.x(), vy = d.y() - b.y(), vz = d.z() - b.z();
        double[] w = ways(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        return new LaidQuad(quad, w[0], w[1], w[2], w[3], w[4]);
    }

    /** For a face that looks along n: x and z of the way across, then x, y and z of the way down. */
    static double[] ways(double nx, double ny, double nz) {
        double n = Math.sqrt(nx * nx + ny * ny + nz * nz), level = Math.sqrt(nx * nx + nz * nz);
        nx /= n;
        ny /= n;
        nz /= n;
        double x = 1, z = 0;                                                // a floor or a ceiling: its picture's right is the east
        if (level > 1e-3 * n) {
            x = nz * n / level;
            z = -nx * n / level;
        }
        return new double[]{x, z, -ny * z, nx * z - nz * x, ny * x};        // down = across x n
    }

    /** The first corner's place in the picture, brought into its first repeat; {@code half} blocks long. */
    static double start(double low, double half) {
        return low - Math.floor(low / half) * half;
    }

    BakedQuad at(BlockPos pos) {
        TextureAtlasSprite sprite = quad.materialInfo().sprite();
        double size = sprite.contents().width() / 16.0, half = size / 2;
        double[] u = new double[4], v = new double[4];
        double lowU = Double.MAX_VALUE, lowV = Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            Vector3fc p = quad.position(i);
            u[i] = p.x() * x + p.z() * z;
            v[i] = p.x() * downX + p.y() * downY + p.z() * downZ;
            lowU = Math.min(lowU, u[i]);
            lowV = Math.min(lowV, v[i]);
        }
        double du = start(lowU + pos.getX() * x + pos.getZ() * z, half) - lowU;
        double dv = start(lowV + pos.getX() * downX + pos.getY() * downY + pos.getZ() * downZ, half) - lowV;
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) {
            uv[i] = UVPair.pack(sprite.getU((float) ((u[i] + du) / size)), sprite.getV((float) ((v[i] + dv) / size)));
        }
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), uv[0], uv[1], uv[2], uv[3],
                quad.direction(), quad.materialInfo(), quad.bakedNormals(), quad.bakedColors());
    }
}
