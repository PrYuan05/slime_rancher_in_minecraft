package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vanilla-native Minecraft 26.3 Chicken renderer for all SR2 chicken breeds ({@link SRChickenBreed}):
 * - Hen Hen &amp; Roostro extend Mojang's official Temperate AdultChickenModel.createBaseChickenModel()
 *   and add crisp 3D scalloped combs + prominent arching rooster tail plumes (64x32 Jappa feather textures);
 * - Chickadoo uses Mojang's official BabyChickenModel (native 16x16 baby chick) with warm apricot feather texture.
 */
public class SRChickenRenderer extends MobRenderer<SRChickenEntity, SRChickenRenderer.SRChickenState, ChickenModel> {
    /** One model layer per adult variant (hens and roosters of every breed). */
    public static final Map<String, ModelLayerLocation> ADULT_LAYERS = new LinkedHashMap<>();

    static {
        for (String v : SRChickenBreed.adultVariants()) {
            ADULT_LAYERS.put(v, new ModelLayerLocation(McSlimeMod.id("sr_" + v), "main"));
        }
    }

    public static final ModelLayerLocation HEN_LAYER = ADULT_LAYERS.get(SRChickenEntity.HEN_HEN);
    public static final ModelLayerLocation ROOSTRO_LAYER = ADULT_LAYERS.get(SRChickenEntity.ROOSTRO);

    public static class SRChickenState extends ChickenRenderState {
        public String srVariant = SRChickenEntity.HEN_HEN;
        public com.pryuan.mcslime.vacpack.VacSuction.Look vac = com.pryuan.mcslime.vacpack.VacSuction.Look.NONE;
    }

    /**
     * Mojang's AdultChickenModel (Temperate chicken skeleton) plus per-breed parts.
     * SR2 breeds share the body; they differ in beak, comb/crest, tail and plumage (texture).
     * UV map (64x32): vanilla head 0,0 / beak 14,0 / wattle 14,4 / legs 26,0 / body 0,9 / wings 24,13;
     * added parts: comb 40,0 / tail 38,9 / back spikes 0,23.
     */
    public static class SRAdultChickenModel extends AdultChickenModel {
        public SRAdultChickenModel(ModelPart root) {
            super(root);
        }

        public static LayerDefinition createHenLayer() { return createLayer(SRChickenEntity.HEN_HEN); }

        public static LayerDefinition createRoostroLayer() { return createLayer(SRChickenEntity.ROOSTRO); }

        public static LayerDefinition createLayer(String variant) {
            MeshDefinition mesh = AdultChickenModel.createBaseChickenModel();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.getChild("head");

            // ---- Beak: SR2 beaks are small; Sea Hen's is long, Thundercluck's a little longer ----
            CubeListBuilder beak = switch (variant) {
                case "sea_hen" -> CubeListBuilder.create().texOffs(14, 0).addBox(-1.0F, -4.0F, -6.0F, 2.0F, 2.0F, 4.0F);
                case "thundercluck" -> CubeListBuilder.create().texOffs(14, 0).addBox(-1.0F, -4.0F, -5.0F, 2.0F, 2.0F, 3.0F);
                default -> CubeListBuilder.create().texOffs(14, 0).addBox(-1.0F, -4.0F, -4.0F, 2.0F, 2.0F, 2.0F);
            };
            head.addOrReplaceChild("beak", beak, PartPose.ZERO);

            // ---- Wattle: only the red-combed breeds (and the elders, greyed) keep it ----
            boolean wattle = switch (variant) {
                case "hen_hen", "roostro", "briar_hen", "elder_hen", "elder_roostro" -> true;
                default -> false;
            };
            head.addOrReplaceChild("red_thing", wattle
                    ? CubeListBuilder.create().texOffs(14, 4).addBox(-1.0F, -2.0F, -3.0F, 2.0F, 2.0F, 1.0F)
                    : CubeListBuilder.create(), PartPose.ZERO);

            // ---- Comb / crest on top of the head (head top is y=-6, front z=-2, back z=1) ----
            CubeListBuilder comb = CubeListBuilder.create();
            switch (variant) {
                case "hen_hen" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -1.5F, 1.0F, 2.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 1.0F, 1.0F);
                case "roostro" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -9.0F, -2.0F, 1.0F, 3.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -10.0F, -1.0F, 1.0F, 4.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, 0.0F, 1.0F, 2.0F, 1.0F);
                case "briar_hen" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -2.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -9.0F, -1.0F, 1.0F, 3.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, 0.0F, 1.0F, 1.0F, 1.0F);
                // Stony: rounded pebbles on the crown
                case "stony_hen" -> comb
                        .texOffs(40, 0).addBox(-1.0F, -7.0F, -1.5F, 2.0F, 1.0F, 2.0F)
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -1.0F, 1.0F, 1.0F, 1.0F)
                        .texOffs(40, 0).addBox(-1.5F, -7.0F, 0.5F, 1.0F, 1.0F, 1.0F);
                // Painted: purple tuft swept back past the head
                case "painted_hen" -> comb
                        .texOffs(40, 0).addBox(-1.0F, -7.0F, -1.5F, 2.0F, 1.0F, 3.0F)
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -0.5F, 1.0F, 1.0F, 3.0F);
                // Candied: a lollipop swirl disc standing on the head
                case "candied_hen" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -10.0F, -2.0F, 1.0F, 4.0F, 4.0F);
                // Thundercluck: green dino spikes along the crown
                case "thundercluck" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -2.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -9.0F, -1.0F, 1.0F, 3.0F, 1.0F)
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, 0.0F, 1.0F, 2.0F, 1.0F);
                // Elders: tired comb lying flat and flopping over the back of the head
                case "elder_hen" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 1.0F, 3.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, 1.5F, 1.0F, 2.0F, 1.0F);
                case "elder_roostro" -> comb
                        .texOffs(40, 0).addBox(-0.5F, -8.0F, -2.0F, 1.0F, 2.0F, 2.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, 0.0F, 1.0F, 1.0F, 2.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, 2.0F, 1.0F, 3.0F, 1.0F);
                default -> { } // Sea Hen: no comb
            }
            head.addOrReplaceChild("sr_comb", comb, PartPose.ZERO);

            // ---- Tail ----
            boolean rooster = variant.equals("roostro") || variant.equals("elder_roostro");
            if (rooster) {
                PartDefinition tail = root.addOrReplaceChild("sr_tail",
                        CubeListBuilder.create().texOffs(38, 9).addBox(-1.5F, -5.0F, 0.0F, 3.0F, 5.0F, 2.0F),
                        PartPose.offsetAndRotation(0.0F, 14.5F, 3.5F, -0.38F, 0.0F, 0.0F));
                tail.addOrReplaceChild("sr_tail_plume",
                        CubeListBuilder.create().texOffs(38, 9).addBox(-1.0F, -4.0F, 0.0F, 2.0F, 4.0F, 2.0F),
                        PartPose.offsetAndRotation(0.0F, -3.6F, 0.9F, -0.58F, 0.0F, 0.0F));
            } else {
                root.addOrReplaceChild("sr_tail",
                        CubeListBuilder.create().texOffs(38, 9).addBox(-1.5F, -3.0F, 0.0F, 3.0F, 3.0F, 2.0F),
                        PartPose.offsetAndRotation(0.0F, 14.4F, 3.6F, -0.35F, 0.0F, 0.0F));
            }

            // ---- Thundercluck: spikes continue down the back ----
            if (variant.equals("thundercluck")) {
                root.addOrReplaceChild("sr_back_spikes", CubeListBuilder.create()
                                .texOffs(0, 23).addBox(-0.5F, -2.0F, -2.5F, 1.0F, 2.0F, 1.0F)
                                .texOffs(0, 23).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F)
                                .texOffs(0, 23).addBox(-0.5F, -1.0F, 1.5F, 1.0F, 1.0F, 1.0F),
                        PartPose.offset(0.0F, 13.0F, 0.0F));
            }
            return LayerDefinition.create(mesh, 64, 32);
        }
    }

    private static final Identifier BABY_FALLBACK = McSlimeMod.id("textures/entity/chicken/chickadoo.png");

    private final Map<String, ChickenModel> adultModels = new LinkedHashMap<>();
    private final ChickenModel babyModel;

    public SRChickenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SRAdultChickenModel(ctx.bakeLayer(HEN_LAYER)), 0.30F);
        ADULT_LAYERS.forEach((v, layer) -> adultModels.put(v, new SRAdultChickenModel(ctx.bakeLayer(layer))));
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
        state.vac = com.pryuan.mcslime.vacpack.VacSuction.look(entity.level(), entity.getVacPullerId(), entity,
                partialTick, entity.tickCount + partialTick);
        // flaps when falling, and frantically while being vacuumed
        boolean flapping = state.vac.active()
                || (!entity.isNoAi() && !entity.onGround() && entity.getDeltaMovement().y < -0.05D);
        state.flap = flapping ? (entity.tickCount + partialTick) * 0.45F : 0.0F;
        state.flapSpeed = flapping ? 1.0F : 0.0F;
    }

    @Override
    public void submit(SRChickenState state, PoseStack poseStack, SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        this.model = state.isBaby ? this.babyModel
                : adultModels.getOrDefault(state.srVariant, adultModels.get(SRChickenEntity.HEN_HEN));
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected void scale(SRChickenState state, PoseStack poseStack) {
        if (SRChickenBreed.stageOf(state.srVariant) == SRChickenBreed.Stage.ROOSTER) {
            poseStack.scale(1.12F, 1.12F, 1.12F);
        }
        if (state.vac.active()) {
            // Vacpack suction: shrink, stretch tall and spin (model space is y-down, flipped around 1.5 blocks)
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, state.vac.spinDeg());
            float s = state.vac.shrink();
            float st = state.vac.stretch();
            poseStack.scale(s / (float) Math.sqrt(st), s * st, s / (float) Math.sqrt(st));
        }
    }

    @Override
    protected float getShadowRadius(SRChickenState state) {
        return (state.isBaby ? 0.20F : 0.30F) * state.vac.shrink();
    }

    @Override
    public Identifier getTextureLocation(SRChickenState state) {
        if (state.srVariant == null || state.srVariant.isEmpty()) return BABY_FALLBACK;
        return McSlimeMod.id("textures/entity/chicken/" + state.srVariant + ".png");
    }
}
