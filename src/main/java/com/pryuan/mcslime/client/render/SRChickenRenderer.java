package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.chicken.BabyChickenModel;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.resources.Identifier;

/**
 * Vanilla-native Minecraft 26.3 Chicken renderer for SR2 Chickens (Hen Hen, Roostro, Chickadoo):
 * - Hen Hen &amp; Roostro extend Mojang's official Temperate AdultChickenModel.createBaseChickenModel()
 *   and add crisp 3D scalloped combs + prominent arching rooster tail plumes (64x32 Jappa feather textures);
 * - Chickadoo uses Mojang's official BabyChickenModel (native 16x16 baby chick) with warm apricot feather texture.
 */
public class SRChickenRenderer extends MobRenderer<SRChickenEntity, SRChickenRenderer.SRChickenState, ChickenModel> {
    public static final ModelLayerLocation HEN_LAYER = new ModelLayerLocation(McSlimeMod.id("sr_hen_hen"), "main");
    public static final ModelLayerLocation ROOSTRO_LAYER = new ModelLayerLocation(McSlimeMod.id("sr_roostro"), "main");

    public static class SRChickenState extends ChickenRenderState {
        public String srVariant = SRChickenEntity.HEN_HEN;
    }

    /**
     * Subclass of Mojang's AdultChickenModel adding 3D scalloped comb &amp; prominent tail plumes
     * directly onto the vanilla Temperate Chicken skeleton.
     */
    public static class SRAdultChickenModel extends AdultChickenModel {
        public SRAdultChickenModel(ModelPart root) {
            super(root);
        }

        public static LayerDefinition createHenLayer() {
            MeshDefinition mesh = AdultChickenModel.createBaseChickenModel();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.getChild("head");
            // Cute 2-lobe 3D rosy comb on top of vanilla head (y=-6 is top of head; texOffs 44, 0)
            head.addOrReplaceChild("sr_comb",
                    CubeListBuilder.create()
                            .texOffs(44, 0).addBox(-0.5F, -7.5F, -1.6F, 1.0F, 1.6F, 1.4F)
                            .texOffs(44, 0).addBox(-0.5F, -7.8F, -0.2F, 1.0F, 1.9F, 1.3F),
                    PartPose.ZERO);
            // Cute small upturned tail tuft on back of vanilla body (texOffs 38, 9)
            root.addOrReplaceChild("sr_tail",
                    CubeListBuilder.create()
                            .texOffs(38, 9).addBox(-1.5F, -2.6F, 0.0F, 3.0F, 2.8F, 1.8F),
                    PartPose.offsetAndRotation(0.0F, 14.4F, 3.6F, -0.35F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 32);
        }

        public static LayerDefinition createRoostroLayer() {
            MeshDefinition mesh = AdultChickenModel.createBaseChickenModel();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.getChild("head");
            // Tall, proud 3-lobe scalloped 3D crimson rooster comb (texOffs 44, 0)
            head.addOrReplaceChild("sr_comb",
                    CubeListBuilder.create()
                            .texOffs(44, 0).addBox(-0.55F, -8.2F, -2.0F, 1.1F, 2.3F, 1.3F)
                            .texOffs(44, 0).addBox(-0.55F, -8.8F, -0.7F, 1.1F, 2.9F, 1.3F)
                            .texOffs(44, 0).addBox(-0.55F, -8.0F,  0.6F, 1.1F, 2.1F, 1.2F),
                    PartPose.ZERO);
            // Prominent 2-tier arching 3D rooster tail plumes (texOffs 38, 9)
            PartDefinition tail = root.addOrReplaceChild("sr_tail",
                    CubeListBuilder.create()
                            .texOffs(38, 9).addBox(-1.6F, -4.4F, -0.2F, 3.2F, 4.6F, 2.2F),
                    PartPose.offsetAndRotation(0.0F, 14.5F, 3.5F, -0.38F, 0.0F, 0.0F));
            tail.addOrReplaceChild("sr_tail_plume",
                    CubeListBuilder.create()
                            .texOffs(38, 9).addBox(-1.1F, -4.4F, -0.2F, 2.2F, 4.6F, 2.0F),
                    PartPose.offsetAndRotation(0.0F, -3.6F, 0.9F, -0.58F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 32);
        }
    }

    private static final Identifier HEN_TEX = McSlimeMod.id("textures/entity/chicken/hen_hen.png");
    private static final Identifier ROOSTRO_TEX = McSlimeMod.id("textures/entity/chicken/roostro.png");
    private static final Identifier CHICK_TEX = McSlimeMod.id("textures/entity/chicken/chickadoo.png");

    private final ChickenModel henModel;
    private final ChickenModel roostroModel;
    private final ChickenModel babyModel;

    public SRChickenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SRAdultChickenModel(ctx.bakeLayer(HEN_LAYER)), 0.30F);
        this.henModel = this.model;
        this.roostroModel = new SRAdultChickenModel(ctx.bakeLayer(ROOSTRO_LAYER));
        this.babyModel = new BabyChickenModel(ctx.bakeLayer(ModelLayers.CHICKEN_BABY));
    }

    @Override
    public SRChickenState createRenderState() {
        return new SRChickenState();
    }

    @Override
    public void extractRenderState(SRChickenEntity entity, SRChickenState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.srVariant = entity.getVariant();
        state.isBaby = entity.isBabyChickadoo();
        boolean flapping = !entity.isNoAi() && !entity.onGround() && entity.getDeltaMovement().y < -0.05D;
        state.flap = flapping ? (entity.tickCount + partialTick) * 0.45F : 0.0F;
        state.flapSpeed = flapping ? 1.0F : 0.0F;
    }

    @Override
    public void submit(SRChickenState state, PoseStack poseStack, SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        if (state.isBaby) {
            this.model = this.babyModel;
        } else if (SRChickenEntity.ROOSTRO.equals(state.srVariant)) {
            this.model = this.roostroModel;
        } else {
            this.model = this.henModel;
        }
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected void scale(SRChickenState state, PoseStack poseStack) {
        if (SRChickenEntity.ROOSTRO.equals(state.srVariant)) {
            poseStack.scale(1.12F, 1.12F, 1.12F);
        }
    }

    @Override
    protected float getShadowRadius(SRChickenState state) {
        return state.isBaby ? 0.20F : 0.30F;
    }

    @Override
    public Identifier getTextureLocation(SRChickenState state) {
        return switch (state.srVariant) {
            case SRChickenEntity.ROOSTRO -> ROOSTRO_TEX;
            case SRChickenEntity.CHICKADOO -> CHICK_TEX;
            default -> HEN_TEX;
        };
    }
}
