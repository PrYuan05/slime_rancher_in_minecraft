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
 * Renders glowing golden-cyan radiant beam segments in MC 26.3 via {@link SubmitCustomGeometryEvent}.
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
            float halfW = 0.14F;
            for (var seg : segments) {
                float x0 = seg.from().getX() + 0.5F;
                float y0 = seg.from().getY() + 0.55F;
                float z0 = seg.from().getZ() + 0.5F;
                float x1 = seg.to().getX() + 0.5F;
                float y1 = seg.to().getY() + 0.55F;
                float z1 = seg.to().getZ() + 0.5F;
                emitRibbon(vc, pose, x0, y0 - halfW, z0, x0, y0 + halfW, z0, x1, y1 + halfW, z1, x1, y1 - halfW, z1);
                emitRibbon(vc, pose, x0 - halfW, y0, z0, x0 + halfW, y0, z0, x1 + halfW, y1, z1, x1 - halfW, y1, z1);
            }
        });
        poseStack.popPose();
    }

    private static void emitRibbon(VertexConsumer vc, PoseStack.Pose pose,
                                   float x0, float y0, float z0, float x1, float y1, float z1,
                                   float x2, float y2, float z2, float x3, float y3, float z3) {
        vc.addVertex(pose, x0, y0, z0).setColor(1.0F, 0.92F, 0.45F, 0.88F).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(0.35F, 0.95F, 1.0F, 0.88F).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(0.35F, 0.95F, 1.0F, 0.88F).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(1.0F, 0.92F, 0.45F, 0.88F).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
