package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Renders pure slimes & Largo hybrid slimes with translucent outer jelly shell,
 * live dynamic facial expression overlay, procedural Squash & Stretch hop physics,
 * and automatic Normal vs Radiant (★) texture switching.
 */
public class CubeSlimeRenderer<T extends BaseSlimeEntity> extends MobRenderer<T, CubeSlimeRenderState, CubeSlimeModel> {
    public CubeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new CubeSlimeModel(context.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.45F);
        this.addLayer(new SlimeFaceLayer(this, new CubeSlimeModel.FaceModel(context.bakeLayer(CubeSlimeModel.FACE_LAYER_LOCATION))));
    }

    public static class SlimeFaceLayer extends RenderLayer<CubeSlimeRenderState, CubeSlimeModel> {
        private final CubeSlimeModel.FaceModel faceModel;

        public SlimeFaceLayer(RenderLayerParent<CubeSlimeRenderState, CubeSlimeModel> parent, CubeSlimeModel.FaceModel faceModel) {
            super(parent);
            this.faceModel = faceModel;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, CubeSlimeRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.isTarr || state.expression == null) {
                return;
            }
            Identifier faceTex = McSlimeMod.id("textures/entity/slime/expressions/face_" + state.expression.getTextureKey() + ".png");
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
            collector.submitModel(this.faceModel, state, poseStack, RenderTypes.entityTranslucent(faceTex), packedLight, overlay, -1);
        }
    }

    @Override
    protected RenderType getRenderType(CubeSlimeRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible) {
            return RenderTypes.entityTranslucent(this.getTextureLocation(state));
        }
        return super.getRenderType(state, bodyVisible, translucent, glowing);
    }

    @Override
    public CubeSlimeRenderState createRenderState() {
        return new CubeSlimeRenderState();
    }

    @Override
    public void extractRenderState(T entity, CubeSlimeRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.species = entity.getSpecies();
        state.secondarySpecies = (entity instanceof LargoSlimeEntity largo) ? largo.getSecondarySpecies() : null;
        state.isRadiant = entity.isRadiant();
        state.expression = entity.getExpression();
        state.accessory = entity.getAccessory();
        state.squish = Mth.lerp(partialTick, entity.oSquish, entity.squish);
        state.visualScale = (entity instanceof LargoSlimeEntity) ? 1.85F : 1.0F;
        state.isTarr = false;
    }

    @Override
    protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
        float s = state.visualScale;
        float squishFactor = 1.0F / (state.squish * 0.5F + 1.0F);
        float xz = squishFactor * s;
        float y = (1.0F / squishFactor) * s;
        if (state.species == SlimeSpecies.PUDDLE) {
            xz *= 1.15F;
            y *= 0.52F; // Iconic flat jelly puddle silhouette!
        }
        poseStack.scale(xz, y, xz);
    }

    @Override
    public Identifier getTextureLocation(CubeSlimeRenderState state) {
        String id = state.species.getId();
        String suffix = state.isRadiant ? "_radiant" : "";
        return McSlimeMod.id("textures/entity/slime/" + id + "_slime" + suffix + ".png");
    }
}
