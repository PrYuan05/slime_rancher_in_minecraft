package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.slime.SlimeExpression;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Clean renderers for Gordo Slimes, The Tarr, Slime Toys, and SR2 Chickens (Hen Hen, Roostro, Chickadoo).
 */
public final class ExtraEntityRenderers {
    public static final ModelLayerLocation CHICKEN_LAYER_LOCATION =
            new ModelLayerLocation(McSlimeMod.id("sr_chicken"), "main");

    public static class SRChickenModel extends EntityModel<CubeSlimeRenderState> {
        public SRChickenModel(ModelPart root) {
            super(root);
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            // Plump round SR2 chicken body: 8x7x8 -> UV (0..31, 0..14)
            root.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 14.0F, -4.0F, 8.0F, 7.0F, 8.0F),
                    PartPose.ZERO);
            // Head & neck tuft: 6x5x5 -> UV (0..21, 15..24)
            root.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 15).addBox(-3.0F, 10.0F, -5.0F, 6.0F, 5.0F, 5.0F),
                    PartPose.ZERO);
            // Crest / comb: 2x3x4 -> UV (22..33, 15..21)
            root.addOrReplaceChild("comb",
                    CubeListBuilder.create().texOffs(22, 15).addBox(-1.0F, 7.5F, -4.5F, 2.0F, 3.0F, 4.0F),
                    PartPose.ZERO);
            // Beak & wattle: 2x2x2 -> UV (34..41, 15..18)
            root.addOrReplaceChild("beak",
                    CubeListBuilder.create().texOffs(34, 15).addBox(-1.0F, 12.0F, -7.0F, 2.0F, 2.0F, 2.0F),
                    PartPose.ZERO);
            // Left & right plump wings: 1x4x6 -> UV (0..13, 25..34)
            root.addOrReplaceChild("wings",
                    CubeListBuilder.create()
                            .texOffs(0, 25).addBox(-5.0F, 15.0F, -3.0F, 1.0F, 4.0F, 6.0F)
                            .texOffs(0, 25).addBox(4.0F, 15.0F, -3.0F, 1.0F, 4.0F, 6.0F),
                    PartPose.ZERO);
            // Tail plumage: 4x4x3 -> UV (14..27, 25..31)
            root.addOrReplaceChild("tail",
                    CubeListBuilder.create().texOffs(14, 25).addBox(-2.0F, 13.0F, 4.0F, 4.0F, 4.0F, 3.0F),
                    PartPose.ZERO);
            // Legs: 2x3x2 -> UV (32..39, 0..4)
            root.addOrReplaceChild("legs",
                    CubeListBuilder.create()
                            .texOffs(32, 0).addBox(-2.5F, 21.0F, -1.0F, 2.0F, 3.0F, 2.0F)
                            .texOffs(32, 0).addBox(0.5F, 21.0F, -1.0F, 2.0F, 3.0F, 2.0F),
                    PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }
    }

    public static class GordoRenderer extends MobRenderer<GordoSlimeEntity, CubeSlimeRenderState, CubeSlimeModel> {
        public GordoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CubeSlimeModel(ctx.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 1.4F);
            this.addLayer(new CubeSlimeRenderer.SlimeFaceLayer(
                    this, new CubeSlimeModel.FaceModel(ctx.bakeLayer(CubeSlimeModel.FACE_LAYER_LOCATION))));
        }

        @Override
        protected RenderType getRenderType(CubeSlimeRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
            return bodyVisible ? RenderTypes.entityTranslucent(getTextureLocation(state)) : super.getRenderType(state, bodyVisible, translucent, glowing);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(GordoSlimeEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.species = entity.getSpecies();
            float progress = Math.min(1.0F, (float) entity.getFedCount() / Math.max(1, entity.getFedGoal()));
            state.expression = progress > 0.75F ? SlimeExpression.OPEN_MOUTH : SlimeExpression.HUNGRY;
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
        protected RenderType getRenderType(CubeSlimeRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
            return bodyVisible ? RenderTypes.entityTranslucent(TARR_TEX) : super.getRenderType(state, bodyVisible, translucent, glowing);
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
            state.isTarr = true;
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

    public static class ChickenRenderer extends MobRenderer<SRChickenEntity, CubeSlimeRenderState, SRChickenModel> {
        public ChickenRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new SRChickenModel(ctx.bakeLayer(CHICKEN_LAYER_LOCATION)), 0.3F);
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(SRChickenEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.chickenVariant = entity.getVariant();
            state.visualScale = entity.isBabyChickadoo() ? 0.55F : (entity.isRoostro() ? 0.92F : 0.8F);
            state.isTarr = true;
        }

        @Override
        protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
            poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
        }

        @Override
        public Identifier getTextureLocation(CubeSlimeRenderState state) {
            String variant = switch (state.chickenVariant) {
                case SRChickenEntity.ROOSTRO -> "roostro";
                case SRChickenEntity.CHICKADOO -> "chickadoo";
                default -> "hen_hen";
            };
            return McSlimeMod.id("textures/entity/chicken/" + variant + ".png");
        }
    }

    private ExtraEntityRenderers() {}
}
