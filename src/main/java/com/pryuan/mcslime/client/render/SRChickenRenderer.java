package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vanilla-native Minecraft 26.3 Chicken renderer for all SR2 chicken breeds ({@link SRChickenBreed}):
 * - Hen Hen &amp; Roostro extend Mojang's official Temperate AdultChickenModel.createBaseChickenModel()
 *   and add crisp 3D scalloped combs + prominent arching rooster tail plumes (64x32 Jappa feather textures);
 * - Chicks (Chickadoo and every breed's chick) use the SR2-shaped round chick model (createChickLayer).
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
    /** One SR2-shaped round chick layer per chick variant (Chickadoo and every breed's chick). */
    public static final Map<String, ModelLayerLocation> CHICK_LAYERS = new LinkedHashMap<>();

    static {
        for (SRChickenBreed b : SRChickenBreed.values()) {
            if (b.chick != null) CHICK_LAYERS.put(b.chick, new ModelLayerLocation(McSlimeMod.id("sr_" + b.chick), "main"));
        }
    }

    public static class SRChickenState extends ChickenRenderState {
        public String srVariant = SRChickenEntity.HEN_HEN;
        public boolean unstable;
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
            if (SRRoundHenModel.ROUND.contains(variant)) return SRRoundHenModel.createLayer(variant);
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

    /**
     * SR2-shaped round hen: one plump feather ball (head merged into the body, no neck), short legs,
     * a big comb leaning forward, a fan tail and wing patches on the sides. Built from stacked boxes so the
     * silhouette reads round from every side; every box is 16 texels per block on a 64x64 texture.
     * Keeps the vanilla part names so ChickenModel walks the legs and flaps the wings; the head only turns a
     * little because it is part of the body.
     * UV map (64x64): body core 0,0 / body wide 0,17 / body long 0,30 / top 0,47 / bottom 28,47 / head 36,0 /
     * comb plane 36,11 / wattle plane 48,11 / beak 54,11 / tail side plane 36,24 / tail back plane 50,36 /
     * wing plane 50,24 / leg 48,19 / foot 54,15 / long beak (Sea Hen, Thundercluck) 0,56. Roosters (128x64) add comb 64,0 / wattle 78,0 / tail side 84,0 /
     * tail back 102,0. Textures: docs/art_spec_v7/chickens/paint_round_hen.py.
     */
    public static class SRRoundHenModel extends AdultChickenModel {
        /** Every adult variant uses the round model now (the breeds differ in texture, beak and rooster planes). */
        public static final java.util.Set<String> ROUND = java.util.Set.copyOf(SRChickenBreed.adultVariants());
        private static final float HEAD_TURN = 0.35F;
        private final ModelPart headPart;

        public SRRoundHenModel(ModelPart root) {
            super(root);
            this.headPart = root.getChild("head");
        }

        @Override
        public void setupAnim(ChickenRenderState state) {
            super.setupAnim(state);
            this.headPart.xRot *= HEAD_TURN;
            this.headPart.yRot *= HEAD_TURN;
        }

        public static LayerDefinition createLayer(String variant) {
            // Roosters (Roostro): same ball, a tall spiky comb, a long wattle and a big tail fan; those larger
            // planes live in a second 64x64 block of a 128x64 texture (x 64..120, y 0..19).
            boolean rooster = SRChickenBreed.stageOf(variant) == SRChickenBreed.Stage.ROOSTER;
            boolean longBeak = variant.equals("sea_hen") || variant.equals("thundercluck");
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            // Body: a core box plus a wider, a longer, a top and a bottom slab = a rounded ball (y 12..21)
            root.addOrReplaceChild("body", CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.0F, 13.0F, -5.0F, 8.0F, 7.0F, 10.0F)
                            .texOffs(0, 17).addBox(-5.0F, 14.0F, -4.0F, 10.0F, 5.0F, 8.0F)
                            .texOffs(0, 30).addBox(-3.0F, 14.0F, -6.0F, 6.0F, 5.0F, 12.0F)
                            .texOffs(0, 47).addBox(-3.0F, 12.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                            .texOffs(28, 47).addBox(-3.0F, 20.0F, -4.0F, 6.0F, 1.0F, 8.0F),
                    PartPose.ZERO);
            // Head: the front-top of the ball (y 10..15, z -7..-2; its top runs on into the back), a little wider
            // than the body core so the eyes wrap round its front corners, comb on top, beak and wattle in front
            PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                            .texOffs(36, 0).addBox(-4.5F, -3.0F, -3.0F, 9.0F, 5.0F, 5.0F),
                    PartPose.offset(0.0F, 13.0F, -4.0F));
            // Sea Hen and Thundercluck have a longer beak (2x2x3 at 0,56)
            head.addOrReplaceChild("beak", longBeak
                    ? CubeListBuilder.create().texOffs(0, 56).addBox(-1.0F, -1.0F, -6.0F, 2.0F, 2.0F, 3.0F)
                    : CubeListBuilder.create().texOffs(54, 11).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 2.0F), PartPose.ZERO);
            // Thin parts are single planes (zero thickness, shape cut out in the texture), as vanilla does
            // for thin things: comb and wattle stand in the middle (x = 0), wings lie just off the body sides.
            head.addOrReplaceChild("red_thing", rooster
                    ? CubeListBuilder.create().texOffs(78, 0).addBox(0.0F, 1.0F, -5.0F, 0.0F, 6.0F, 3.0F)
                    : CubeListBuilder.create().texOffs(48, 11).addBox(0.0F, 1.0F, -5.0F, 0.0F, 4.0F, 3.0F), PartPose.ZERO);
            head.addOrReplaceChild("sr_comb", rooster
                    ? CubeListBuilder.create().texOffs(64, 0).addBox(0.0F, -10.0F, -4.0F, 0.0F, 8.0F, 7.0F)
                    : CubeListBuilder.create().texOffs(36, 11).addBox(0.0F, -8.0F, -4.0F, 0.0F, 6.0F, 6.0F), PartPose.ZERO);
            // Tail: a feather fan seen from the side, crossed with a fan seen from behind
            root.addOrReplaceChild("sr_tail", rooster
                            ? CubeListBuilder.create()
                                    .texOffs(84, 0).addBox(0.0F, -10.0F, 0.0F, 0.0F, 10.0F, 9.0F)
                                    .texOffs(102, 0).addBox(-4.5F, -10.0F, 3.5F, 9.0F, 8.0F, 0.0F)
                            : CubeListBuilder.create()
                                    .texOffs(36, 24).addBox(0.0F, -8.0F, 0.0F, 0.0F, 8.0F, 7.0F)
                                    .texOffs(50, 36).addBox(-3.5F, -8.0F, 3.0F, 7.0F, 6.0F, 0.0F),
                    PartPose.offset(0.0F, 14.0F, 3.5F));
            // Wings: feather planes half a pixel off the body sides (flap around their top edge)
            root.addOrReplaceChild("right_wing", CubeListBuilder.create()
                    .texOffs(50, 24).addBox(0.0F, 0.0F, -3.5F, 0.0F, 5.0F, 7.0F), PartPose.offset(-5.5F, 14.0F, 0.5F));
            root.addOrReplaceChild("left_wing", CubeListBuilder.create()
                    .texOffs(50, 24).addBox(0.0F, 0.0F, -3.5F, 0.0F, 5.0F, 7.0F), PartPose.offset(5.5F, 14.0F, 0.5F));
            // Legs: short orange legs with a foot (ground is y 24)
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                    .texOffs(48, 19).addBox(-1.0F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F)
                    .texOffs(54, 15).addBox(-1.5F, 2.0F, -2.0F, 2.0F, 1.0F, 3.0F), PartPose.offset(-1.5F, 21.0F, 0.5F));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                    .texOffs(48, 19).addBox(0.0F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F)
                    .texOffs(54, 15).addBox(-0.5F, 2.0F, -2.0F, 2.0F, 1.0F, 3.0F), PartPose.offset(1.5F, 21.0F, 0.5F));
            return LayerDefinition.create(mesh, rooster ? 128 : 64, 64);
        }
    }

    /**
     * The unstable hen: she glows all over, so every face is lit as if it faced the sky, however her head, wings and legs
     * are turned, and no side of her is shaded.
     */
    static class GlowingHenModel extends SRRoundHenModel {
        private final Map<ModelPart.Cube, Vector3f> skyward = new IdentityHashMap<>();
        private final PoseStack walk = new PoseStack();

        GlowingHenModel(ModelPart root) {
            super(root);
            root.visit(walk, (pose, path, index, cube) -> {
                Vector3f up = new Vector3f();
                skyward.put(cube, up);
                for (int i = 0; i < cube.polygons.length; i++) cube.polygons[i] = new ModelPart.Polygon(cube.polygons[i].vertices(), up);
            });
        }

        @Override
        public void setupAnim(ChickenRenderState state) {
            super.setupAnim(state);
            // a model's up is -y; turned back by each part's own pose
            root().visit(walk, (pose, path, index, cube) -> pose.normal().transformTranspose(skyward.get(cube).set(0.0F, -1.0F, 0.0F)));
        }
    }

    /**
     * SR2-shaped round chick (Chickadoo and the breed chicks): a small ball with a feather tuft on top, big eyes wrapping round the
     * head's front corners, a tiny beak and drop wattle, and wing / tail tufts. Thin parts are cut-out planes
     * like the round hens. Baked into {@link SRRoundHenModel} (same part names, damped head turn).
     * UV map (32x32): body core 0,0 / top 0,10 / bottom 16,10 / head 0,15 / beak 24,0 / wattle plane 30,0 /
     * tail plane 24,2 / tuft plane 20,15 / wing plane 0,22 / leg 8,22 / foot plane 12,22;
     * Sea Chick's long beak 18,24. Breeds differ only in texture, except that long beak.
     * Texture: docs/art_spec_v7/chickens/paint_round_hen.py.
     */
    public static LayerDefinition createChickLayer(String variant) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0F, 18.0F, -3.0F, 6.0F, 4.0F, 6.0F)
                        .texOffs(0, 10).addBox(-2.0F, 17.0F, -2.0F, 4.0F, 1.0F, 4.0F)
                        .texOffs(16, 10).addBox(-2.0F, 22.0F, -2.0F, 4.0F, 1.0F, 4.0F),
                PartPose.ZERO);
        // Head: front-top of the ball (y 16..20, z -4..-1), a little wider than the body for the eyes
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 15).addBox(-3.5F, -3.0F, -2.0F, 7.0F, 4.0F, 3.0F),
                PartPose.offset(0.0F, 19.0F, -2.0F));
        head.addOrReplaceChild("beak", "sea_chick".equals(variant)
                ? CubeListBuilder.create().texOffs(18, 24).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 1.0F, 2.0F)
                : CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 1.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("red_thing", CubeListBuilder.create()
                .texOffs(30, 0).addBox(0.0F, 0.0F, -3.0F, 0.0F, 2.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("sr_comb", CubeListBuilder.create()
                .texOffs(20, 15).addBox(0.0F, -6.0F, -1.5F, 0.0F, 3.0F, 4.0F), PartPose.ZERO);
        root.addOrReplaceChild("sr_tail", CubeListBuilder.create()
                .texOffs(24, 2).addBox(0.0F, -3.0F, 0.0F, 0.0F, 3.0F, 3.0F), PartPose.offset(0.0F, 19.0F, 2.5F));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .texOffs(0, 22).addBox(0.0F, 0.0F, -2.0F, 0.0F, 3.0F, 4.0F), PartPose.offset(-3.5F, 18.5F, 0.5F));
        root.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(0, 22).addBox(0.0F, 0.0F, -2.0F, 0.0F, 3.0F, 4.0F), PartPose.offset(3.5F, 18.5F, 0.5F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(8, 22).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 1.0F, 1.0F)
                .texOffs(12, 22).addBox(-0.5F, 1.0F, -1.5F, 1.0F, 0.0F, 2.0F), PartPose.offset(-1.5F, 23.0F, 0.5F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(8, 22).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 1.0F, 1.0F)
                .texOffs(12, 22).addBox(-0.5F, 1.0F, -1.5F, 1.0F, 0.0F, 2.0F), PartPose.offset(1.5F, 23.0F, 0.5F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    private static final Identifier BABY_FALLBACK = McSlimeMod.id("textures/entity/chicken/chickadoo.png");
    /** SR2 has one look for all unstable meat, dead or alive. Texture: docs/art_spec_v7/unstable/build_unstable.py. */
    private static final Identifier UNSTABLE_HEN = McSlimeMod.id("textures/entity/chicken/unstable_hen.png");

    private final Map<String, ChickenModel> adultModels = new LinkedHashMap<>();
    private final Map<String, ChickenModel> chickModels = new LinkedHashMap<>();
    private final ChickenModel glowingHen;

    public SRChickenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SRRoundHenModel(ctx.bakeLayer(HEN_LAYER)), 0.30F);
        ADULT_LAYERS.forEach((v, layer) -> adultModels.put(v, SRRoundHenModel.ROUND.contains(v)
                ? new SRRoundHenModel(ctx.bakeLayer(layer)) : new SRAdultChickenModel(ctx.bakeLayer(layer))));
        CHICK_LAYERS.forEach((v, layer) -> chickModels.put(v, new SRRoundHenModel(ctx.bakeLayer(layer))));
        glowingHen = new GlowingHenModel(ctx.bakeLayer(HEN_LAYER));
    }

    @Override
    public SRChickenState createRenderState() {
        return new SRChickenState();
    }

    @Override
    public void extractRenderState(SRChickenEntity entity, SRChickenState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.unstable = entity.isUnstable();
        state.srVariant = state.unstable ? SRChickenEntity.HEN_HEN : entity.getVariant();   // SR2: one look for all unstable meat
        if (state.unstable) state.lightCoords = 0x00F000F0;   // it glows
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
        this.model = state.unstable ? glowingHen
                : state.isBaby ? chickModels.getOrDefault(state.srVariant, chickModels.get(SRChickenEntity.CHICKADOO))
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

    /** The unstable hen's faces all look up ({@link GlowingHenModel}); drawn from the back as well, one would be lit from below. */
    @Override
    protected RenderType getRenderType(SRChickenState state, boolean visible, boolean ghost, boolean outlined) {
        return state.unstable && visible ? RenderTypes.entityCutoutCull(UNSTABLE_HEN) : super.getRenderType(state, visible, ghost, outlined);
    }

    @Override
    protected float getShadowRadius(SRChickenState state) {
        return (state.isBaby ? 0.20F : 0.30F) * state.vac.shrink();
    }

    @Override
    public Identifier getTextureLocation(SRChickenState state) {
        if (state.unstable) return UNSTABLE_HEN;
        if (state.srVariant == null || state.srVariant.isEmpty()) return BABY_FALLBACK;
        return McSlimeMod.id("textures/entity/chicken/" + state.srVariant + ".png");
    }
}
