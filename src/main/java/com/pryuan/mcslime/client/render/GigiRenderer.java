package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Translucent cyan-violet holographic column & floating silhouette renderer for {@link GigiEntity}.
 */
public class GigiRenderer extends EntityRenderer<GigiEntity, EntityRenderState> {
    private static final Identifier TEX_HOLOGRAM = McSlimeMod.id("textures/environment/prisma_sky_band.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    public GigiRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.35F;
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        float bob = (float) Math.sin(state.ageInTicks * 0.12F) * 0.12F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.25F + bob, 0.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX_HOLOGRAM), (pose, vc) -> {
            float w = 0.32F;
            float h = 1.45F;
            // Two crossed holographic planes
            emitPlane(vc, pose, -w, 0, 0, w, h, 0);
            emitPlane(vc, pose, 0, 0, -w, 0, h, w);
        });
        poseStack.popPose();
    }

    private static void emitPlane(com.mojang.blaze3d.vertex.VertexConsumer vc, PoseStack.Pose pose,
                                  float x0, float y0, float z0, float x1, float y1, float z1) {
        // Front face
        vc.addVertex(pose, x0, y0, z0).setColor(0.32F, 0.88F, 1.0F, 0.78F).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y1, z0).setColor(0.75F, 0.52F, 1.0F, 0.72F).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(0.75F, 0.52F, 1.0F, 0.72F).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(0.32F, 0.88F, 1.0F, 0.78F).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        // Back face (ensures 360-degree visibility under backface-culled entityTranslucent)
        vc.addVertex(pose, x1, y0, z1).setColor(0.32F, 0.88F, 1.0F, 0.78F).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(0.75F, 0.52F, 1.0F, 0.72F).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y1, z0).setColor(0.75F, 0.52F, 1.0F, 0.72F).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y0, z0).setColor(0.32F, 0.88F, 1.0F, 0.78F).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
