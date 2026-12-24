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

    public static class GordoRenderer extends net.minecraft.client.renderer.entity.EntityRenderer<GordoSlimeEntity, CubeSlimeRenderState> {
        private static final class GordoAnim {
            final SlimeBodyMesh.BodyAnim anim = new SlimeBodyMesh.BodyAnim();
            final SlimeBodyMesh.Frame frame = new SlimeBodyMesh.Frame();
            final SlimeBodyMesh.FaceSurface faceSurface = new SlimeBodyMesh.FaceSurface();
            long lastNanos = -1L;
            float twinBlend = -1.0F;
        }
        private static final java.util.WeakHashMap<GordoSlimeEntity, GordoAnim> ANIMS = new java.util.WeakHashMap<>();

        public GordoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 1.45F;
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(GordoSlimeEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.species = entity.getSpecies();
            float progress = Math.min(1.0F, (float) entity.getFedCount() / Math.max(1, entity.getFedGoal()));
            state.gulpT = entity.clientFeedAnimTicks > 0 ? Math.max(0.0F, 20.0F - (entity.clientFeedAnimTicks - partialTick)) : -1.0F;
            state.expression = (state.gulpT >= 0.0F && state.gulpT < 10.0F) || progress > 0.75F
                    ? SlimeExpression.FEEDING : SlimeExpression.FEEDING; // 維基原圖：Gordo 常態張大嘴
            state.faceParams = SlimeFace.Expr.from(state.expression).params;
            state.bodyRot = net.minecraft.util.Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            state.scale = entity.getScale(); // Attributes.SCALE = 3.2D
            state.visualScale = 0.88F + progress * 0.22F; // 2.82x -> 3.52x swelling as fed!
            state.squish = progress; // Carry feed progress for near-burst tremble
            state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
            state.isNight = entity.level().isDarkOutside();
            state.petrifyProg = entity.getPetrifyProgress01();
            // 使用者「Gordo 的睡眠狀態也一起做」：Sloomber Gordo 晚上睡覺（︶ ︶ 閉眼＋小閉嘴，和小 Sloomber 睡臉一樣）；被餵的那一下會醒來張嘴
            if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER && state.isNight
                    && !(state.gulpT >= 0.0F && state.gulpT < 10.0F)) {
                state.expression = SlimeExpression.SLEEPING;
                state.faceParams = SlimeFace.Expr.from(state.expression).params;
            }
            if (state.petrifyProg > 0.5F) { state.expression = SlimeExpression.SLEEPING; state.faceParams = SlimeFace.Expr.from(state.expression).params; }

            GordoAnim holder = ANIMS.computeIfAbsent(entity, k -> new GordoAnim());
            long now = System.nanoTime();
            float dt = holder.lastNanos < 0L ? 0.0F : Math.min((now - holder.lastNanos) / 1.0e9F, 0.25F);
            holder.lastNanos = now;
            if (entity.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.TWIN) {
                float tgt = ((entity.tickCount / 300) & 1) == 1 ? 1.0F : 0.0F; // flips every 15 s like the small ones' portals
                if (holder.twinBlend < 0.0F) holder.twinBlend = tgt;
                float stp = dt / 0.9F;
                holder.twinBlend = holder.twinBlend < tgt ? Math.min(tgt, holder.twinBlend + stp) : Math.max(tgt, holder.twinBlend - stp);
                state.twinBlend = holder.twinBlend;
            }
            holder.anim.update(dt * 0.65F, true); // Slow, weighty giant breathing
            SlimeBodyMesh.Params baseShell = holder.anim.shell();
            SlimeBodyMesh.Params baseCore = holder.anim.core();
            // Extra-chubby giant gravity sag (+0.07F)
            state.shellParams = new SlimeBodyMesh.Params(baseShell.sag() + 0.07F, baseShell.stretch(), 1.0F, baseShell.t(), baseShell.wobble() * 0.6F);
            state.coreParams = new SlimeBodyMesh.Params(baseCore.sag() + 0.05F, baseCore.stretch(), 1.0F, baseCore.t(), baseCore.wobble() * 0.6F);
            state.bodyFrame = holder.frame;
            state.faceSurface = holder.faceSurface;
        }

        @Override
        public void submit(CubeSlimeRenderState state, PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector,
                           net.minecraft.client.renderer.state.level.CameraRenderState camera) {
            if (!state.isInvisible && state.bodyFrame != null && state.shellParams != null && state.coreParams != null) {
                final boolean twinG = state.species == com.pryuan.mcslime.slime.SlimeSpecies.TWIN;
                SlimeBodyMesh.Style bodyStyle = twinG
                        ? SlimeBodyMesh.Style.forSpecies(state.species, false).withTex(SlimeBodyMesh.TWIN_PINK_TEX)
                        : SlimeBodyMesh.Style.forSpecies(state.species, false);
                // SR2: the Sloomber Gordo is a wide, rounded dome sitting on its clouds -- not the tall bell of the small one
                // SR2 的 Gold Gordo 用通用的 LF_gordo_v4（圓頂），iconGordoGold 也是圓頂：不套小 Gold 的水滴尖
                final boolean goldG = state.species == com.pryuan.mcslime.slime.SlimeSpecies.GOLD;
                SlimeBodyMesh.Shape bodyShape = state.species == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER || goldG
                        ? SlimeBodyMesh.Shape.STANDARD : bodyStyle.shape();
                SlimeBodyMesh.Frame frame = state.bodyFrame.compute(state.shellParams, state.coreParams, bodyShape);
                int overlay = state.hasRedOverlay
                        ? net.minecraft.client.renderer.texture.OverlayTexture.pack(
                                net.minecraft.client.renderer.texture.OverlayTexture.u(0.0F),
                                net.minecraft.client.renderer.texture.OverlayTexture.v(true))
                        : net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
                float scale = state.visualScale * state.scale;
                float rotDeg = 180.0F - state.bodyRot;

                double cx = camera.pos.x - state.x;
                double cy = camera.pos.y - (state.y + 0.375D * scale);
                double cz = camera.pos.z - state.z;
                double distSq = cx * cx + cy * cy + cz * cz;

                SlimeFace.Palette facePal = SlimeFace.Palette.forSpecies(state.species);
                boolean glossy = bodyStyle.sheenBoost() > 1.01F;
                int emission = state.isNight ? 8 : (glossy ? 5 : 0);
                int bodyLight = emission > 0
                        ? net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, emission)
                        : state.lightCoords;
                int sheenLight = glossy
                        ? net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 15)
                        : bodyLight;

                poseStack.pushPose();
                poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
                float sxz = 1.0F;
                float sy = 1.0F;
                float swayDeg = 0.0F;
                if (state.gulpT >= 0.0F && state.gulpT <= 20.0F) {
                    float t = state.gulpT;
                    if (t < 5.0F) {
                        // Gulp squash: wide & low as it swallows food
                        float k = net.minecraft.util.Mth.sin((t / 5.0F) * net.minecraft.util.Mth.PI);
                        sxz += 0.14F * k;
                        sy -= 0.15F * k;
                    } else if (t < 12.0F) {
                        // Big chubby swell & joyful side sway
                        float u = (t - 5.0F) / 7.0F;
                        float swell = net.minecraft.util.Mth.sin(u * net.minecraft.util.Mth.PI);
                        sxz += 0.11F * swell;
                        sy += 0.13F * swell;
                        swayDeg += 5.5F * net.minecraft.util.Mth.sin(u * net.minecraft.util.Mth.TWO_PI);
                    } else {
                        // Damped springy jelly wobble settling back
                        float u = (t - 12.0F) / 8.0F;
                        float damp = (float) Math.exp(-3.2F * u) * net.minecraft.util.Mth.cos(u * 2.5F * net.minecraft.util.Mth.PI);
                        sxz += 0.08F * damp;
                        sy -= 0.09F * damp;
                        swayDeg += 3.0F * (1.0F - u) * net.minecraft.util.Mth.sin(u * net.minecraft.util.Mth.TWO_PI);
                    }
                }
                // Near-burst strain tremble when >= 70% full
                if (state.squish >= 0.70F) {
                    float intensity = (state.squish - 0.70F) / 0.30F;
                    float wob = net.minecraft.util.Mth.sin(state.ageInTicks * 1.8F) * 0.045F * intensity;
                    sxz += wob;
                    sy -= wob;
                    swayDeg += net.minecraft.util.Mth.cos(state.ageInTicks * 2.1F) * 2.2F * intensity;
                }
                if (swayDeg != 0.0F) {
                    poseStack.rotateDegrees(com.mojang.math.Axis.ZP, swayDeg);
                }
                float spXZ = SlimeTraitMeshes.speciesScaleXZ(state.species);
                float spY = SlimeTraitMeshes.speciesScaleY(state.species);
                if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER) { spXZ = 1.0F; spY = 1.0F; }   // 使用者「gordo 的模型要修」：SR2 Sloomber Gordo 是立起來的圓頂，不是壓扁的寬碟（原 1.2／0.86）
                if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.SABER) { spXZ = 1.0F; spY = 1.16F; }   // 身體不再整體壓矮 0.88（Saber 改洋蔥形），Gordo 維持原本高度
                if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.ROCK) { spY = 1.05F; }
                poseStack.scale(scale * spXZ * sxz / 16.0F, scale * spY * sy / 16.0F, scale * spXZ * sxz / 16.0F);

                final boolean mosaicG = state.species == com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC;
                if (mosaicG) {
                    // Mosaic Gordo：和小 Mosaic 同一套玻璃磁磚殼＋暖色果凍（MosaicGlass）
                    final SlimeBodyMesh.Params mosaicP = state.shellParams;
                    final float[] mosaicCam = MosaicGlass.toCamLocal(cx, cy, cz, rotDeg);
                    final int jellyLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 13);
                    collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                            (pose, vc) -> MosaicGlass.emitJelly(pose, vc, mosaicP, jellyLight, overlay, null));
                    collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                            (pose, vc) -> MosaicGlass.emitGlass(pose, vc, mosaicP, mosaicCam[0], mosaicCam[1], mosaicCam[2],
                                    bodyLight, overlay, 1.0F, 1.0F));
                } else if (goldG) {
                    // Gold Gordo：和小 Gold 一樣是不透明的金屬金
                    final float[] goldCam = MosaicGlass.toCamLocal(cx, cy, cz, rotDeg);
                    final float goldT = state.ageInTicks / 20.0F;   // 液態金流動
                    final int goldLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 13);   // SR2 的金史萊姆自己會發光
                    collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                            (pose, vc) -> SlimeBodyMesh.emitGoldMetal(pose, vc, frame, goldLight, overlay, goldCam, goldT));
                } else {
                collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(twinG && state.twinBlend > 0.5F ? SlimeBodyMesh.TWIN_BLUE_TEX : bodyStyle.tex()),
                        (pose, vc) -> SlimeBodyMesh.emitCore(pose, vc, frame, bodyLight, overlay));
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(bodyStyle.tex()),
                        (pose, vc) -> SlimeBodyMesh.emitShell(pose, vc, frame, bodyLight, overlay));
                }
                if (twinG && state.twinBlend > 0.01F) {
                    final float tb = state.twinBlend;
                    collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.TWIN_BLUE_TEX),
                            (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                    0F, 0F, 0F, 1.003F, 1F, 1F, 1F, tb));
                }
                if (state.petrifyProg > 0.02F) {
                    final float coat = state.petrifyProg;
                    collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeSkillVisuals.RINGTAIL_STONE_TEX),
                            (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                    0F, 0F, 0F, 1.012F, 1F, 1F, 1F, Math.min(1.0F, coat * coat * 1.15F)));
                }
                if (bodyStyle.hasHoneycombCrown()) {
                    SlimeBodyMesh.Params shellP = state.shellParams;
                    collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                            (pose, vc) -> SlimeBodyMesh.emitHoneycombCrown(pose, vc, shellP, bodyLight, overlay));
                }
                // Render ALL species 3D traits (ears, tails, wings, spikes, crystals, lures, halos, tusks, etc.) at Gordo scale!
                SlimeTraitMeshes.nextStoneCoat = state.petrifyProg;
                SlimeTraitMeshes.nextBodyShape = bodyShape;   // Hunter Gordo：耳朵、尾巴跟著兜帽體型掛（和小 Hunter 一致）
                SlimeTraitMeshes.nextCamLocal = MosaicGlass.toCamLocal(cx, cy, cz, rotDeg);   // Hyper Gordo 火焰面向鏡頭
                SlimeTraitMeshes.nextCamDistPx = (float) (Math.sqrt(distSq) * 16.0D / Math.max(0.01F, scale));   // Hyper 光環透視修正
                SlimeTraitMeshes.submitAll(collector, poseStack, state.species, null,
                        false, state.isNight, state.shellParams, 0.0F,
                        state.ageInTicks / 20.0F, bodyLight, overlay, state.faceParams);
                final boolean stoneG = state.petrifyProg > 0.5F;   // 石化的 Gordo：沒有果凍光澤，臉刻進石頭
                if (!mosaicG && !goldG && state.petrifyProg < 0.9F) {   // Mosaic：光澤由玻璃磁磚自己的高光負責；Gold：金屬反光算在殼上
                collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitSheen(pose, vc, frame, sheenLight, bodyStyle.sheenRgb(), bodyStyle.bounceRgb(), bodyStyle.sheenBoost()));
                }

                if (state.faceParams != null) {
                    SlimeBodyMesh.Params shellP = state.shellParams;
                    boolean hasCatWhiskers = state.species == com.pryuan.mcslime.slime.SlimeSpecies.TABBY
                            || state.species == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER;
                    java.util.List<float[]> faceQuads = SlimeFace.build(state.faceParams, facePal, distSq > 48.0D * 48.0D, false, hasCatWhiskers,
                            SlimeTraitMeshes.hasModelMouth(state.species, null), SlimeFace.hasCatEars(facePal));
                    final float faceLift = bodyShape == SlimeBodyMesh.Shape.SABER ? 0.06F : 0.0F; // 貼花蓋在吻部臉面上面（吻部高度 facePoint 已經加了）
                final SlimeBodyMesh.FaceSurface faceSurf = SlimeBodyRenderer.faceSurface(state, shellP, bodyShape, SlimeBodyRenderer.faceFar(distSq, scale));
                SlimeFace.Surface surface = faceSurf.lifted(faceLift);
                    // Hyper Gordo：眼睛畫在墨鏡鏡片上（和小 Hyper 一樣往外推到鏡片前面），不畫眼睛白色亮點
                    final boolean hyperG = state.species == com.pryuan.mcslime.slime.SlimeSpecies.HYPER;
                    SlimeFace.Surface eyeSurface = hyperG ? faceSurf.lifted(faceLift + 0.9F) : surface;
                    collector.order(3).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_SHADE, SlimeFace.L_BLUSH, surface));
                    collector.order(4).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_MOUTH, SlimeFace.L_TONGUE, surface)); // 口腔獨立一層，不和底色混排
                    collector.order(5).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_LINE, SlimeFace.L_LINE, surface));
                    // 嘴做成貼在捏出口吻上的薄片（Saber 稍微突出、Hunter W 形薄片）：把嘴的圖層往外疊出厚度
                    if (SlimeTraitMeshes.hasHunterSheetMouth(state.species, null)) {
                        float thick = 0.24F;
                        for (int k = 1; k <= 5; k++) {
                            final float off = thick * k / 5.0F;
                            SlimeFace.Surface sheet = faceSurf.lifted(off);
                            collector.order(5).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                                    (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_LINE, SlimeFace.L_LINE, sheet));
                        }
                    }
                    collector.order(6).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_SMOKE, SlimeFace.L_SMOKE, surface));
                    collector.order(7).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_EYE, SlimeFace.L_EYE, eyeSurface, false,
                                    facePal == SlimeFace.Palette.HUNTER));   // Hunter：亮黃貓眼不受正面光照壓暗（和小 Hunter 一致）
                    for (int r = 0; r < 5; r++) {
                        final int ringLayer = SlimeFace.L_RING0 + r;
                        collector.order(8 + r).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                                (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, ringLayer, ringLayer, eyeSurface));
                    }
                    if (!hyperG) {
                    collector.order(13).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, stoneG ? StoneTintConsumer.carved(vc, 0x6E6C84) : vc, bodyLight, faceQuads, SlimeFace.L_GLINT, SlimeFace.L_GLINT, surface));
                    }
                }

                if (state.isNight && switch (state.species) {   // 晚上的光圈：Boom 和會發光的種類（和 SlimeBodyRenderer 同一批）
                    case BOOM, PHOSPHOR, RAD, FIRE, SLOOMBER, TWIN, LUCKY -> true;
                    default -> false;
                }) {
                    double len = Math.sqrt(distSq);
                    double wx = len > 1.0e-6D ? cx / len : 0.0D;
                    double wy = len > 1.0e-6D ? cy / len : 0.0D;
                    double wz = len > 1.0e-6D ? cz / len : 1.0D;
                    double rad = Math.toRadians(rotDeg);
                    float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
                    float toCamX = (float) (wx * cos - wz * sin);
                    float toCamY = (float) wy;
                    float toCamZ = (float) (wx * sin + wz * cos);
                    collector.order(14).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                            (pose, vc) -> SlimeBodyMesh.emitHalo(pose, vc, frame, toCamX, toCamY, toCamZ, 1.0F, bodyStyle.haloRgb()));
                }

                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    public static class TarrRenderer extends net.minecraft.client.renderer.entity.EntityRenderer<TarrSlimeEntity, CubeSlimeRenderState> {
        private static final class TarrAnim {
            final SlimeBodyMesh.BodyAnim anim = new SlimeBodyMesh.BodyAnim();
            final SlimeBodyMesh.Frame frame = new SlimeBodyMesh.Frame();
            long lastNanos = -1L;
        }
        private static final java.util.WeakHashMap<TarrSlimeEntity, TarrAnim> ANIMS = new java.util.WeakHashMap<>();

        public TarrRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.78F;
        }

        @Override
        public CubeSlimeRenderState createRenderState() { return new CubeSlimeRenderState(); }

        @Override
        public void extractRenderState(TarrSlimeEntity entity, CubeSlimeRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.isTarr = true;
            state.bodyRot = net.minecraft.util.Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            state.scale = entity.getScale();
            state.visualScale = 1.0F; // Tarr already has Attributes.SCALE = 1.8D (Largo-sized)
            state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
            state.isNight = entity.level().isDarkOutside();

            TarrAnim holder = ANIMS.computeIfAbsent(entity, k -> new TarrAnim());
            long now = System.nanoTime();
            float dt = holder.lastNanos < 0L ? 0.0F : Math.min((now - holder.lastNanos) / 1.0e9F, 0.25F);
            holder.lastNanos = now;
            holder.anim.update(dt, entity.onGround());

            state.shellParams = holder.anim.shell();
            state.coreParams = holder.anim.core();
            state.bodyFrame = holder.frame;
            state.tarrBiteOpen = entity.getBiteOpen01(partialTick);
        }

        @Override
        public void submit(CubeSlimeRenderState state, PoseStack poseStack,
                           net.minecraft.client.renderer.SubmitNodeCollector collector,
                           net.minecraft.client.renderer.state.level.CameraRenderState camera) {
            if (!state.isInvisible && state.bodyFrame != null && state.shellParams != null && state.coreParams != null) {
                float biteOpen = state.tarrBiteOpen;
                // 張大嘴咬人時身體略微上仰伸展，讓撲咬更有張力
                SlimeBodyMesh.Params shellP = biteOpen > 0.01F
                        ? new SlimeBodyMesh.Params(
                                state.shellParams.sag() - 0.06F * biteOpen,
                                state.shellParams.stretch() + 0.10F * biteOpen,
                                state.shellParams.ground(),
                                state.shellParams.t(),
                                state.shellParams.wobble())
                        : state.shellParams;
                SlimeBodyMesh.Frame frame = state.bodyFrame.computeTarrBite(shellP, state.coreParams, biteOpen);
                int overlay = state.hasRedOverlay
                        ? net.minecraft.client.renderer.texture.OverlayTexture.pack(
                                net.minecraft.client.renderer.texture.OverlayTexture.u(0.0F),
                                net.minecraft.client.renderer.texture.OverlayTexture.v(true))
                        : net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
                float scale = state.visualScale * state.scale;
                float rotDeg = 180.0F - state.bodyRot;

                double cx = camera.pos.x - state.x;
                double cy = camera.pos.y - (state.y + 0.375D * scale);
                double cz = camera.pos.z - state.z;
                double distSq = cx * cx + cy * cy + cz * cz;

                int bodyLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, state.isNight ? 2 : 0);
                float animT = shellP.t();

                poseStack.pushPose();
                poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
                poseStack.scale(scale / 16.0F, scale / 16.0F, scale / 16.0F);

                // 1. Deep near-black core (pulled back during bite, order 0)
                collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.TARR_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitCore(pose, vc, frame, bodyLight, overlay));
                // 2. Near-black 92%-alpha organic undulating tar shell (hinged wide open in 3D during bite, order 1)
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.TARR_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitShell(pose, vc, frame, bodyLight, overlay));
                // 3. Subtle world-lit top-left specular wet glint ONLY (art_spec_v7 P0.1, order 2)
                collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitTarrOilSheen(pose, vc, frame, bodyLight));
                // 4. Thin 128x128 glowing flowing rainbow brushstrokes (art_spec_v7 P0.2, order 3)
                collector.order(3).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.TARR_STREAKS_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitTarrRainbowStreaks(pose, vc, frame, animT));
                // 5. Crisp, hard-edged irregular 3D inner mouth liner (zero blurry halo, blazing white + pink/cyan swirls, order 4)
                collector.order(4).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitTarrMawCavity(pose, vc, shellP, biteOpen, animT));
                // 6. Larger FULL_BRIGHT glowing white slanted eyes riding the 3D upper jaw (order 5)
                collector.order(5).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitTarrFace(pose, vc, shellP, biteOpen));
                // 7. Subtle iridescent rim halo at night only (art_spec_v7 P2: 0.50F, order 6)
                if (state.isNight) {
                    double len = Math.sqrt(distSq);
                    double wx = len > 1.0e-6D ? cx / len : 0.0D;
                    double wy = len > 1.0e-6D ? cy / len : 0.0D;
                    double wz = len > 1.0e-6D ? cz / len : 1.0D;
                    double rad = Math.toRadians(rotDeg);
                    float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
                    float toCamX = (float) (wx * cos - wz * sin);
                    float toCamY = (float) wy;
                    float toCamZ = (float) (wx * sin + wz * cos);
                    float hueShift = 0.5F + 0.5F * (float) Math.sin(animT * 1.4F);
                    float[] rimRgb = {0.30F + 0.55F * hueShift, 0.90F - 0.50F * hueShift, 1.0F};
                    collector.order(6).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                            (pose, vc) -> SlimeBodyMesh.emitHalo(pose, vc, frame, toCamX, toCamY, toCamZ, 0.50F, rimRgb));
                }

                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    public static class ToyRenderState extends net.minecraft.client.renderer.entity.state.EntityRenderState {
        public String toyId = "beach_ball";
        public float bodyRot;
        public boolean isInWater;
        public boolean isGlowing;
        public final net.minecraft.client.renderer.item.ItemStackRenderState toyItem =
                new net.minecraft.client.renderer.item.ItemStackRenderState();
    }

    public static class ToyRenderer extends net.minecraft.client.renderer.entity.EntityRenderer<SlimeToyEntity, ToyRenderState> {
        private final net.minecraft.client.renderer.item.ItemModelResolver itemModelResolver;

        public ToyRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.28F;
            this.itemModelResolver = ctx.getItemModelResolver();
        }

        @Override
        public ToyRenderState createRenderState() {
            return new ToyRenderState();
        }

        @Override
        public void extractRenderState(SlimeToyEntity entity, ToyRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            String id = entity.getToyId();
            state.toyId = id;
            state.bodyRot = net.minecraft.util.Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            state.isInWater = entity.isInWater();
            state.isGlowing = "night_light".equals(id) || "glow_worm".equals(id)
                    || "full_moon".equals(id) || "crystal_ball".equals(id)
                    || "charcoal_brick".equals(id) || "power_cell".equals(id);
            net.minecraft.world.item.Item toyItem = com.pryuan.mcslime.registry.McSlimeItems.getToyItem(id);
            itemModelResolver.updateForNonLiving(
                    state.toyItem,
                    new net.minecraft.world.item.ItemStack(toyItem),
                    net.minecraft.world.item.ItemDisplayContext.NONE,
                    entity);
        }

        @Override
        public void submit(ToyRenderState state, PoseStack poseStack,
                           net.minecraft.client.renderer.SubmitNodeCollector collector,
                           net.minecraft.client.renderer.state.level.CameraRenderState camera) {
            if (!state.isInvisible && !state.toyItem.isEmpty()) {
                float scale = 0.85F;
                float t = state.ageInTicks;
                String id = state.toyId;

                float bobY = 0.0F;
                float spinDeg = 0.0F;
                float rockDeg = 0.0F;

                if (state.isInWater && ("rubber_ducky".equals(id) || "beach_ball".equals(id) || "pufferfish".equals(id))) {
                    bobY = 0.045F * net.minecraft.util.Mth.sin(t * 0.14F);
                    rockDeg = 6.0F * net.minecraft.util.Mth.sin(t * 0.11F);
                } else if ("buzzy_bee".equals(id) || "night_light".equals(id) || "full_moon".equals(id)) {
                    bobY = 0.07F + 0.04F * net.minecraft.util.Mth.sin(t * 0.10F);
                }
                if ("gyro_top".equals(id) || "spinner_toy".equals(id) || "disco_ball".equals(id)) {
                    spinDeg = (t * 2.5F) % 360.0F;
                }

                int light = state.isGlowing
                        ? net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 10)
                        : state.lightCoords;

                poseStack.pushPose();
                // ItemStackRenderState centers [0..1] model coordinates by (-0.5, -0.5, -0.5);
                // offsetting +0.5 * scale keeps y=0 model bases flush with the ground.
                poseStack.translate(0.0F, 0.5F * scale + bobY, 0.0F);
                poseStack.rotateDegrees(com.mojang.math.Axis.YP, -state.bodyRot + spinDeg);
                if (rockDeg != 0.0F) {
                    poseStack.rotateDegrees(com.mojang.math.Axis.ZP, rockDeg);
                }
                poseStack.scale(scale, scale, scale);
                state.toyItem.submit(
                        poseStack,
                        collector,
                        light,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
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
