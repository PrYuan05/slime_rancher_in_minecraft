package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.List;

/**
 * Renders glowing orange-gold radiant beam segments (SR2's broad beam: a glow, a core, a hot centre) in MC 26.3 via {@link SubmitCustomGeometryEvent}.
 */
public final class RadiantBeamRenderer {
    private static final Identifier TEX_BEAM = McSlimeMod.id("textures/environment/prisma_sky_band.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    private RadiantBeamRenderer() {}

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        List<RadiantBeamNetwork.BeamSegment> segments = RadiantBeamNetwork.getAllActiveSegments();
        if (segments.isEmpty()) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX_BEAM), (pose, vc) -> {
            for (var seg : segments) {
                float x0 = seg.from().getX() + 0.5F, y0 = seg.from().getY() + 0.55F, z0 = seg.from().getZ() + 0.5F;
                float x1 = seg.to().getX() + 0.5F, y1 = seg.to().getY() + 0.55F, z1 = seg.to().getZ() + 0.5F;
                // two axes across the beam, whichever way it runs (the vertical leg too, and a 45-degree one: its
                // sideways axis is the level one square to it)
                boolean vertical = x0 == x1 && z0 == z1;
                float hx = x1 - x0, hz = z1 - z0, hl = (float) Math.sqrt(hx * hx + hz * hz);
                float[] a = vertical ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
                float[] b = vertical ? new float[]{0, 0, 1} : new float[]{-hz / hl, 0, hx / hl};
                // SR2's beam (8:04:42, 8:04:54, 8:05:12): a broad, bright orange-gold band, seen from across the clouds.
                // A soft orange glow, then the core, then a hot yellow centre; four ribbons each so it is thick from any side.
                beam(vc, pose, x0, y0, z0, x1, y1, z1, a, b, GLOW_HALF_W, 1.00F, 0.55F, 0.10F, 0.38F);
                beam(vc, pose, x0, y0, z0, x1, y1, z1, a, b, CORE_HALF_W, 1.00F, 0.70F, 0.18F, 0.95F);
                beam(vc, pose, x0, y0, z0, x1, y1, z1, a, b, HOT_HALF_W, 1.00F, 0.93F, 0.60F, 1.00F);
            }
        });
        poseStack.popPose();
    }

    /** Glow, core and hot centre half widths: the core 0.7 across, its glow 1.2 (coordinator: 0.6-0.8 plus a halo). */
    private static final float GLOW_HALF_W = 0.6F, CORE_HALF_W = 0.35F, HOT_HALF_W = 0.14F;

    private static void beam(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1,
                             float[] a, float[] b, float hw, float r, float g, float bl, float al) {
        float k = 0.70710677F;
        float[][] axes = {a, b, {(a[0] + b[0]) * k, (a[1] + b[1]) * k, (a[2] + b[2]) * k}, {(a[0] - b[0]) * k, (a[1] - b[1]) * k, (a[2] - b[2]) * k}};
        for (float[] d : axes) {
            float dx = d[0] * hw, dy = d[1] * hw, dz = d[2] * hw;
            // both windings: the render type culls back faces, and a one-sided ribbon vanishes seen from its back
            emitRibbon(vc, pose, x0 - dx, y0 - dy, z0 - dz, x0 + dx, y0 + dy, z0 + dz, x1 + dx, y1 + dy, z1 + dz, x1 - dx, y1 - dy, z1 - dz,
                    r, g, bl, al);
            emitRibbon(vc, pose, x1 - dx, y1 - dy, z1 - dz, x1 + dx, y1 + dy, z1 + dz, x0 + dx, y0 + dy, z0 + dz, x0 - dx, y0 - dy, z0 - dz,
                    r, g, bl, al);
        }
    }

    private static void emitRibbon(VertexConsumer vc, PoseStack.Pose pose,
                                   float x0, float y0, float z0, float x1, float y1, float z1,
                                   float x2, float y2, float z2, float x3, float y3, float z3,
                                   float r, float g, float b, float a) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
