package com.pryuan.mcslime.client.model;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** A piece cut out of a stone's face shows what the whole face shows there, so that the wall's pattern runs on round a gem door. */
class GemDoorWallModelTest {
    private static final BakedQuad.MaterialInfo NONE = new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 0, true);

    /** A whole face of a block on this side; its texture lies at u 0.5 .. 0.75, v 0.25 .. 0.5, as vanilla lays it: v from the top down. */
    private static BakedQuad whole(Direction face) {
        boolean alongX = face.getAxis() == Direction.Axis.Z;
        float far = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        boolean turned = face == Direction.NORTH || face == Direction.EAST;                 // seen from there the axis runs to the left
        float[][] at = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};                                    // to the right and up, as one looks at it
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int n = 0; n < 4; n++) {
            float a = turned ? 1 - at[n][0] : at[n][0];
            p[n] = alongX ? new Vector3f(a, at[n][1], far) : new Vector3f(far, at[n][1], a);
            uv[n] = UVPair.pack(0.5F + 0.25F * at[n][0], 0.5F - 0.25F * at[n][1]);
        }
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], face, NONE);
    }

    @Test
    void aPieceKeepsItsPlaceInTheTexture() {
        for (Direction face : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST}) {
            boolean alongX = face.getAxis() == Direction.Axis.Z, turned = face == Direction.NORTH || face == Direction.EAST;
            BakedQuad all = whole(face), piece = GemDoorWallModel.cut(all, alongX, new double[]{4, 6, 16, 9});
            for (int n = 0; n < 4; n++) {
                float a = alongX ? piece.position(n).x() : piece.position(n).z(), up = piece.position(n).y(), was = alongX ? all.position(n).x() : all.position(n).z();
                assertEquals(was == 0 ? 0.25F : 1.0F, a, 1e-6F, face + ": the corners keep their order");
                assertEquals(all.position(n).y() == 0 ? 6 / 16.0F : 9 / 16.0F, up, 1e-6F);
                assertEquals(alongX ? all.position(n).z() : all.position(n).x(), alongX ? piece.position(n).z() : piece.position(n).x(), 0.0F, "in the wall's plane");
                float right = turned ? 1 - a : a;
                assertEquals(0.5F + 0.25F * right, UVPair.unpackU(piece.packedUV(n)), 1e-6F);
                assertEquals(0.5F - 0.25F * up, UVPair.unpackV(piece.packedUV(n)), 1e-6F);
            }
            assertEquals(face, piece.direction());
        }
    }

    /** Where the stones on the left and right differ, each fills its half of the middle column and nothing is drawn twice. */
    @Test
    void theMiddleColumnIsSharedInTheMiddle() {
        List<double[]> boxes = List.of(new double[]{0, 11, 16, 16}, new double[]{0, 4, 3, 11}, new double[]{13, 4, 16, 11});
        List<double[]> left = GemDoorWallModel.half(boxes, -1), right = GemDoorWallModel.half(boxes, 1);
        assertEquals(2, left.size());
        assertEquals(2, right.size());
        assertArrayEquals(new double[]{0, 11, 8, 16}, left.get(0));
        assertArrayEquals(new double[]{0, 4, 3, 11}, left.get(1));
        assertArrayEquals(new double[]{8, 11, 16, 16}, right.get(0));
        assertArrayEquals(new double[]{13, 4, 16, 11}, right.get(1));
    }

    @Test
    void whatLiesBesideTheFaceGivesNothing() {
        BakedQuad low = GemDoorWallModel.cut(whole(Direction.SOUTH), true, new double[]{0, 0, 16, 8});
        assertNull(GemDoorWallModel.cut(low, true, new double[]{0, 8, 16, 16}));
        assertEquals(0.5F, GemDoorWallModel.cut(low, true, new double[]{0, 4, 16, 16}).position(0).y(), 1e-6F, "no higher than the face itself");
    }
}
