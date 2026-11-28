package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Clean renderers for Gordo Slimes, The Tarr, Slime Toys, and SR2 Chickens.
 */
public final class ExtraEntityRenderers {
    public static class GordoRenderer extends MobRenderer<GordoSlimeEntity, CubeSlimeRenderState, CubeSlimeModel> {
        public GordoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CubeSlimeModel(ctx.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 1.4F);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(GordoSlimeEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.species = entity.getSpecies();
            float progress = Math.min(1.0F, (float) entity.getFedCount() / Math.max(1, entity.getFedGoal()));
            state.visualScale = 2.8F + progress * 0.7F;
        }

        @Override
        protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
            poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
        }

        @Override
        public Identifier getTextureLocation(CubeSlimeRenderState state) {
            return McSlimeMod.id("textures/entity/slime/" + state.species.getId() + "_slime.png");
        }
    }

    public static class TarrRenderer extends MobRenderer<TarrSlimeEntity, CubeSlimeRenderState, CubeSlimeModel> {
        private static final Identifier TARR_TEX = McSlimeMod.id("textures/entity/slime/tarr_slime.png");

        public TarrRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CubeSlimeModel(ctx.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.75F);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(TarrSlimeEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.isTarr = true;
            state.visualScale = 1.45F;
        }

        @Override
        protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
            poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
        }

        @Override
        public Identifier getTextureLocation(CubeSlimeRenderState state) { return TARR_TEX; }
    }

    public static class ToyRenderer extends MobRenderer<SlimeToyEntity, CubeSlimeRenderState, CubeSlimeModel> {
        public ToyRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CubeSlimeModel(ctx.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.3F);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(SlimeToyEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.visualScale = 0.55F;
        }

        @Override
        protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
            poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
        }

        @Override
        public Identifier getTextureLocation(CubeSlimeRenderState state) {
            return McSlimeMod.id("textures/entity/slime/pink_slime.png");
        }
    }

    public static class ChickenRenderer extends MobRenderer<SRChickenEntity, CubeSlimeRenderState, CubeSlimeModel> {
        public ChickenRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CubeSlimeModel(ctx.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.3F);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(SRChickenEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.visualScale = entity.isBabyChickadoo() ? 0.45F : 0.7F;
            state.isTarr = true; // hide honeycomb
        }

        @Override
        protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
            poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
        }

        @Override
        public Identifier getTextureLocation(CubeSlimeRenderState state) {
            return McSlimeMod.id("textures/entity/chicken/hen_hen.png");
        }
    }

    private ExtraEntityRenderers() {}
}
