package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Flicker-free procedural 3D skill models & Ringtail stone statue model rendered in {@link SlimeBodyRenderer}:
 * - Uses single-sided outward-facing meshes (RenderTypes.entityTranslucentCull) or strictly offset inner faces
 *   with ground clearance (+0.02..+0.04) to prevent Z-fighting and alpha-sorting flicker.
 * - Includes carved stone Ringtail statue mesh (stone body plinth, stone ears, stone curled tail) when petrified.
 */
public final class SlimeSkillVisuals {
    public static final Identifier STONE_TEX = Identifier.withDefaultNamespace("textures/block/stone.png");
    private static final Identifier TANGLE_VINE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/tangle_vine.png");

    private SlimeSkillVisuals() {}

    private static boolean has(CubeSlimeRenderState st, SlimeSpecies sp) {
        return st.species == sp || st.secondarySpecies == sp;
    }

    /** Carved Minecraft-stone Ringtail statue extras: chamfered stone pedestal, stone ears, and stone curled tail. */
    public static void submitStoneStatueExtras(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            float scale,
            float rotDeg,
            int light,
            int overlay
    ) {
        poseStack.pushPose();
        poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(STONE_TEX), (pose, vc) -> {
            // Stone Ringtail ears (opaque carved stone)
            emitBox(pose, vc, -0.34F * scale, 0.68F * scale, -0.10F * scale, -0.14F * scale, 0.94F * scale, 0.10F * scale,
                    0.88F, 0.89F, 0.91F, light, overlay);
            emitBox(pose, vc, 0.14F * scale, 0.68F * scale, -0.10F * scale, 0.34F * scale, 0.94F * scale, 0.10F * scale,
                    0.88F, 0.89F, 0.91F, light, overlay);
            // Stone curled bushy Ringtail tail behind the statue (+Z is back)
            emitBox(pose, vc, -0.16F * scale, 0.14F * scale, 0.36F * scale, 0.16F * scale, 0.42F * scale, 0.66F * scale,
                    0.76F, 0.78F, 0.80F, light, overlay);
            emitBox(pose, vc, -0.12F * scale, 0.38F * scale, 0.50F * scale, 0.12F * scale, 0.64F * scale, 0.76F * scale,
                    0.84F, 0.86F, 0.88F, light, overlay);
        });
        poseStack.popPose();
    }

    public static void submitAll(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            CubeSlimeRenderState st,
            float scale,
            float rotDeg,
            float animSec
    ) {
        if (st.isPetrified) return; // Stone statue has no active jelly aura/skills

        int fullBright = LightCoordsUtil.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        // 1. Rad Slime: flicker-free single-sided outward translucent green radiation dome
        if (has(st, SlimeSpecies.RAD)) {
            float pulse = 1.0F + 0.06F * Mth.sin(animSec * 3.6F);
            float rad = 0.82F * scale * pulse;   // hugs the body like the wiki's halo (was 1.55: a huge dome)
            float alpha = 0.13F + 0.03F * Mth.sin(animSec * 4.2F);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.36F * scale, 0.0F);
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitSphere(pose, vc, rad, 14, 8, 0.35F, 1.0F, 0.25F, alpha, fullBright, overlay));
            poseStack.popPose();
        }

        // 2. Crystal Slime：地上的晶簇改成真正的方塊（CrystalSpikeBlock），由 CrystalSpikeRenderer 繪製。

        // 3. Mosaic Slime: orbiting 3D octahedron prism facets in daylight (no intersecting planes)
        if (has(st, SlimeSpecies.MOSAIC) && !st.isNight) {
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitMosaicPrisms(pose, vc, scale, animSec, fullBright, overlay));
            poseStack.popPose();
        }

        // 4. Sloomber Slime: soft lavender-white dream cloud ring + rising translucent dream bubbles when sleeping
        if (has(st, SlimeSpecies.SLOOMBER)) {
            boolean sleeping = st.expression == SlimeExpression.SLEEPING;
            float sleepBoost = sleeping ? 1.25F : 0.80F;
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> {
                        emitRing(pose, vc, 0.86F * scale, 0.56F * scale + 0.06F * Mth.sin(animSec * 2.0F),
                                0.16F * scale, 16, 0.86F, 0.78F, 1.0F, 0.24F * sleepBoost, animSec * 0.8F, fullBright, overlay);
                        if (sleeping) {
                            for (int b = 0; b < 3; b++) {
                                float ph = (animSec * 0.42F + b / 3.0F) % 1.0F;
                                float ang = animSec * 0.7F + b * 2.1F;
                                float bx = Mth.cos(ang) * (0.28F + 0.18F * ph) * scale;
                                float bz = Mth.sin(ang) * (0.28F + 0.18F * ph) * scale;
                                float by = (0.72F + ph * 0.95F) * scale;
                                float br = (0.07F + 0.07F * Mth.sin(ph * Mth.PI)) * scale;
                                float ba = 0.38F * Mth.sin(ph * Mth.PI);
                                poseStack.pushPose();
                                poseStack.translate(bx, by, bz);
                                emitSphere(poseStack.last(), vc, br, 10, 6, 0.94F, 0.84F, 1.0F, ba, fullBright, overlay);
                                poseStack.popPose();
                            }
                        }
                    });
            poseStack.popPose();
        }

        // 5. Honey Slime: warm golden nectar shimmer ring hovering safely above ground
        if (has(st, SlimeSpecies.HONEY)) {
            float r = (0.74F + 0.10F * Mth.sin(animSec * 2.4F)) * scale;
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRing(pose, vc, r, 0.20F * scale, 0.08F * scale, 16,
                            1.0F, 0.76F, 0.18F, 0.20F, -animSec * 0.6F, fullBright, overlay));
            poseStack.popPose();
        }

        // 6. Dervish Tornado: 3D multi-ring translucent swirling wind funnel rising 3.4 blocks
        if (st.skillDervish > 0.01F) {
            float life01 = 1.0F - Mth.clamp(st.skillDervish / 42.0F, 0.0F, 1.0F);
            float env = life01 < 0.2F ? (life01 / 0.2F) : (life01 > 0.75F ? (1.0F - life01) / 0.25F : 1.0F);
            poseStack.pushPose();
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitTornadoFunnel(pose, vc, scale, animSec, env, fullBright, overlay));
            poseStack.popPose();
        }

        // 7. Boom Shockwave: 3-layer blast (white-hot flash core + fiery orange blast sphere + ground shockwave ring)
        if (st.skillBoom > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillBoom / 22.0F, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - t) * (1.0F - t);
            float r = (0.55F + 2.45F * ease) * scale;
            float fade = (1.0F - t) * (1.0F - t);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.40F * scale, 0.0F);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> {
                        emitSphere(pose, vc, r, 16, 10, 1.0F, 0.48F * (1.0F - t * 0.45F), 0.10F, 0.48F * fade, fullBright, overlay);
                        if (t < 0.55F) {
                            float coreFade = (1.0F - t / 0.55F);
                            emitSphere(pose, vc, r * 0.58F, 12, 8, 1.0F, 0.94F, 0.62F, 0.68F * coreFade, fullBright, overlay);
                        }
                    });
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRing(pose, vc, r * 1.18F, -0.22F * scale, (0.24F - 0.14F * t) * scale,
                            20, 1.0F, 0.72F, 0.24F, 0.62F * fade, animSec * 3.0F, fullBright, overlay));
            poseStack.popPose();
        }

        // 8. Angler Lure Flash: expanding cyan-white bioluminescent flash sphere from lure
        if (st.skillAnglerFlash > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillAnglerFlash / 18.0F, 0.0F, 1.0F);
            float r = (0.35F + 1.85F * t) * scale;
            float alpha = 0.62F * (1.0F - t);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.85F * scale, 0.0F);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitSphere(pose, vc, r, 12, 7, 0.55F, 0.96F, 1.0F, alpha, fullBright, overlay));
            poseStack.popPose();
        }

        // 9. Tangle Vine Pull: textured 3D twisted jungle vines + alpha-cutout veined tropical leaves
        if (st.skillTangleVine > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillTangleVine / 18.0F, 0.0F, 1.0F);
            float reach = Mth.sin(t * Mth.PI);
            poseStack.pushPose();
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityCutout(TANGLE_VINE_TEX),
                    (pose, vc) -> emitTangleVines(pose, vc, scale, reach, animSec, fullBright, overlay));
            poseStack.popPose();
        }

        // 10. Saber Sonic Roar: 2 expanding amber-gold shock rings projecting forward
        if (st.skillSaberRoar > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillSaberRoar / 18.0F, 0.0F, 1.0F);
            poseStack.pushPose();
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRoarRings(pose, vc, scale, t, fullBright, overlay));
            poseStack.popPose();
        }

        // 11. Twin Double-Hop Ring: expanding indigo-gold pulse ring underneath
        if (st.skillTwinHop > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillTwinHop / 16.0F, 0.0F, 1.0F);
            float r = (0.45F + 1.15F * t) * scale;
            float alpha = 0.58F * (1.0F - t);
            poseStack.pushPose();
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRing(pose, vc, r, 0.16F * scale, 0.12F * scale, 16,
                            0.72F, 0.65F, 1.0F, alpha, t * 4.0F, fullBright, overlay));
            poseStack.popPose();
        }

        // 12. Flutter Calming Halo: expanding pastel-gold halo ring
        if (st.skillFlutterCalm > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillFlutterCalm / 24.0F, 0.0F, 1.0F);
            float r = (0.55F + 1.35F * t) * scale;
            float alpha = 0.48F * (1.0F - t);
            poseStack.pushPose();
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRing(pose, vc, r, (0.45F + 0.45F * t) * scale, 0.10F * scale, 18,
                            1.0F, 0.92F, 0.55F, alpha, animSec * 2.0F, fullBright, overlay));
            poseStack.popPose();
        }
    }

    /** Single-sided outward-facing UV sphere (no backface overlap, zero alpha-sorting flicker). */
    private static void emitSphere(PoseStack.Pose pose, VertexConsumer vc, float radius, int segs, int rings,
                                   float r, float g, float b, float a, int light, int overlay) {
        if (a <= 0.005F) return;
        for (int iy = 0; iy < rings; iy++) {
            float v0 = (float) iy / rings;
            float v1 = (float) (iy + 1) / rings;
            float phi0 = (v0 - 0.5F) * Mth.PI;
            float phi1 = (v1 - 0.5F) * Mth.PI;
            float y0 = Mth.sin(phi0) * radius;
            float y1 = Mth.sin(phi1) * radius;
            float c0 = Mth.cos(phi0) * radius;
            float c1 = Mth.cos(phi1) * radius;
            for (int ix = 0; ix < segs; ix++) {
                float th0 = (ix / (float) segs) * Mth.TWO_PI;
                float th1 = ((ix + 1) / (float) segs) * Mth.TWO_PI;
                float x00 = Mth.cos(th0) * c0, z00 = Mth.sin(th0) * c0;
                float x10 = Mth.cos(th1) * c0, z10 = Mth.sin(th1) * c0;
                float x11 = Mth.cos(th1) * c1, z11 = Mth.sin(th1) * c1;
                float x01 = Mth.cos(th0) * c1, z01 = Mth.sin(th0) * c1;
                quad(pose, vc, x00, y0, z00, x01, y1, z01, x11, y1, z11, x10, y0, z10, r, g, b, a, light, overlay);
            }
        }
    }

    /**
     * Outward cylindrical band with a slightly inset inner band (offset by -0.025F so front & back NEVER Z-fight).
     */
    private static void emitRing(PoseStack.Pose pose, VertexConsumer vc, float radius, float yCenter, float bandH,
                                 int segs, float r, float g, float b, float a, float rotOffset, int light, int overlay) {
        if (a <= 0.005F) return;
        float halfH = bandH * 0.5F;
        float innerR = Math.max(0.05F, radius - 0.025F);
        for (int i = 0; i < segs; i++) {
            float a0 = rotOffset + (i / (float) segs) * Mth.TWO_PI;
            float a1 = rotOffset + ((i + 1) / (float) segs) * Mth.TWO_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            // Outer face (outward winding)
            quad(pose, vc, c0 * radius, yCenter - halfH, s0 * radius,
                    c0 * radius, yCenter + halfH, s0 * radius,
                    c1 * radius, yCenter + halfH, s1 * radius,
                    c1 * radius, yCenter - halfH, s1 * radius, r, g, b, a, light, overlay);
            // Inset inner face (inward winding, separated by 0.025 blocks -> zero Z-fighting)
            quad(pose, vc, c1 * innerR, yCenter - halfH, s1 * innerR,
                    c1 * innerR, yCenter + halfH, s1 * innerR,
                    c0 * innerR, yCenter + halfH, s0 * innerR,
                    c0 * innerR, yCenter - halfH, s0 * innerR, r, g, b, a * 0.65F, light, overlay);
        }
    }

    private static void emitTornadoFunnel(PoseStack.Pose pose, VertexConsumer vc, float scale, float animSec,
                                          float env, int light, int overlay) {
        // 1. Continuous curved tapered vortex funnel (hue-shifted lavender-violet base -> luminous pale violet-white top)
        final int levels = 10, segs = 18;
        for (int k = 0; k < levels; k++) {
            float f0 = k / (float) levels;
            float f1 = (k + 1) / (float) levels;
            float y0 = (0.14F + f0 * 4.65F) * scale;
            float y1 = (0.14F + f1 * 4.65F) * scale;
            // Curved trumpet-funnel profile (narrow spinning ankle, wide swirling crown)
            float r0 = (0.44F + 1.95F * f0 * f0 + 0.25F * f0) * scale;
            float r1 = (0.44F + 1.95F * f1 * f1 + 0.25F * f1) * scale;
            float wx0 = 0.14F * scale * Mth.sin(animSec * 5.2F - f0 * 4.2F);
            float wz0 = 0.14F * scale * Mth.cos(animSec * 4.6F - f0 * 4.2F);
            float wx1 = 0.14F * scale * Mth.sin(animSec * 5.2F - f1 * 4.2F);
            float wz1 = 0.14F * scale * Mth.cos(animSec * 4.6F - f1 * 4.2F);
            float spin0 = animSec * 8.5F + f0 * 3.8F;
            float spin1 = animSec * 8.5F + f1 * 3.8F;
            float cr = 0.68F + 0.24F * f0, cg = 0.56F + 0.34F * f0, cb = 0.88F + 0.12F * f0;
            float alpha = (0.28F * Mth.sin(f0 * Mth.PI * 0.85F + 0.15F)) * env;
            if (alpha <= 0.005F) continue;
            for (int i = 0; i < segs; i++) {
                float a0 = (i / (float) segs) * Mth.TWO_PI;
                float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
                float x00 = wx0 + Mth.cos(a0 + spin0) * r0, z00 = wz0 + Mth.sin(a0 + spin0) * r0;
                float x10 = wx0 + Mth.cos(a1 + spin0) * r0, z10 = wz0 + Mth.sin(a1 + spin0) * r0;
                float x11 = wx1 + Mth.cos(a1 + spin1) * r1, z11 = wz1 + Mth.sin(a1 + spin1) * r1;
                float x01 = wx1 + Mth.cos(a0 + spin1) * r1, z01 = wz1 + Mth.sin(a0 + spin1) * r1;
                quad(pose, vc, x00, y0, z00, x01, y1, z01, x11, y1, z11, x10, y0, z10, cr, cg, cb, alpha, light, overlay);
            }
        }
        // 2. Three high-speed helical wind ribbons spiraling upward around the funnel
        for (int rib = 0; rib < 3; rib++) {
            float baseAng = animSec * 10.5F + rib * (Mth.TWO_PI / 3.0F);
            final int steps = 16;
            for (int s = 0; s < steps; s++) {
                float u0 = s / (float) steps, u1 = (s + 1) / (float) steps;
                float a0 = baseAng + u0 * Mth.TWO_PI * 1.65F;
                float a1 = baseAng + u1 * Mth.TWO_PI * 1.65F;
                float r0 = (0.50F + 2.02F * u0 * u0 + 0.25F * u0) * scale;
                float r1 = (0.50F + 2.02F * u1 * u1 + 0.25F * u1) * scale;
                float y0 = (0.18F + u0 * 4.55F) * scale;
                float y1 = (0.18F + u1 * 4.55F) * scale;
                float bw = (0.16F + 0.10F * u0) * scale;
                float fade = Mth.sin(u0 * Mth.PI) * env;
                float x0 = Mth.cos(a0) * r0, z0 = Mth.sin(a0) * r0;
                float x1 = Mth.cos(a1) * r1, z1 = Mth.sin(a1) * r1;
                quad(pose, vc, x0, y0, z0, x0, y0 + bw, z0, x1, y1 + bw, z1, x1, y1, z1,
                        0.90F, 0.86F, 1.0F, 0.44F * fade, light, overlay);
            }
        }
    }

    /**
     * 維基原圖（Creating crystals on the ground）：一叢藍青色六角晶柱，底下一灘洋紅色晶液。
     * 以 (cx, 0, cz) 為中心；scale 1 ≈ 主晶柱高 0.40 格。Crystal 方塊與其它地方共用。
     */
    public static void emitCrystalCluster(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float scale,
                                          int seed, int light, int overlay) {
        float ang0 = seed * 2.399F;
        emitGoo(pose, vc, cx, cz, 0.27F * scale, seed, light, overlay);
        // 主水晶：中央最高最粗，幾乎直立
        emitHexCrystal(pose, vc, cx, 0.02F, cz, 0.078F * scale, 0.58F * scale,
                Mth.cos(ang0) * 0.06F, Mth.sin(ang0) * 0.06F, seed, light, overlay);
        // 周圍一圈由小到大的晶柱（繞一圈逐漸變大），越小的越往外傾
        int n = 7;
        for (int k = 0; k < n; k++) {
            float t = k / (float) (n - 1);
            float a = ang0 + k * (Mth.TWO_PI / n) + 0.25F * Mth.sin(seed + k * 1.3F);
            float dist = (0.085F + 0.055F * t) * scale;
            float px = cx + Mth.cos(a) * dist, pz = cz + Mth.sin(a) * dist;
            float h = (0.10F + 0.30F * t) * scale;
            float r = (0.020F + 0.038F * t) * scale;
            float tilt = 0.75F - 0.40F * t;
            emitHexCrystal(pose, vc, px, 0.02F, pz, r, h, Mth.cos(a) * tilt, Mth.sin(a) * tilt, seed + k + 1, light, overlay);
        }
    }

    /** 洋紅色晶液斑（不規則扁平圓盤，貼地 0.02）。 */
    private static void emitGoo(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float rad, int seed,
                                int light, int overlay) {
        int seg = 14;
        float y = 0.021F;
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            float r0 = rad * (0.78F + 0.22F * Mth.sin(a0 * 3.0F + seed * 1.7F));
            float r1 = rad * (0.78F + 0.22F * Mth.sin(a1 * 3.0F + seed * 1.7F));
            float x0 = cx + Mth.cos(a0) * r0, z0 = cz + Mth.sin(a0) * r0;
            float x1 = cx + Mth.cos(a1) * r1, z1 = cz + Mth.sin(a1) * r1;
            // 中心較亮、外緣較深
            vtx(pose, vc, cx, y, cz, 0.95F, 0.38F, 0.86F, 0.85F, light, overlay, 0, 1, 0);
            vtx(pose, vc, x1, y, z1, 0.74F, 0.16F, 0.66F, 0.80F, light, overlay, 0, 1, 0);
            vtx(pose, vc, x0, y, z0, 0.74F, 0.16F, 0.66F, 0.80F, light, overlay, 0, 1, 0);
            vtx(pose, vc, cx, y, cz, 0.95F, 0.38F, 0.86F, 0.85F, light, overlay, 0, 1, 0);
        }
    }

    /** 六角晶柱＋尖頂：側面依朝向在亮青與深藍之間變化（全亮光照下用顏色做稜面），雙面繪製。 */
    private static void emitHexCrystal(PoseStack.Pose pose, VertexConsumer vc, float bx, float by, float bz,
                                       float r, float h, float tiltX, float tiltZ, int seed, int light, int overlay) {
        float body = h * 0.70F;
        float[] up = {tiltX, 1.0F, tiltZ};
        float len = Mth.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2]);
        up[0] /= len; up[1] /= len; up[2] /= len;
        float[] ex = {1, 0, 0};
        float d = ex[0] * up[0];
        ex = new float[]{ex[0] - up[0] * d, -up[1] * d, -up[2] * d};
        float el = Mth.sqrt(ex[0] * ex[0] + ex[1] * ex[1] + ex[2] * ex[2]);
        ex[0] /= el; ex[1] /= el; ex[2] /= el;
        float[] ez = {up[1] * ex[2] - up[2] * ex[1], up[2] * ex[0] - up[0] * ex[2], up[0] * ex[1] - up[1] * ex[0]};
        float[][] bot = new float[6][], top = new float[6][];
        for (int i = 0; i < 6; i++) {
            float a = i * Mth.TWO_PI / 6.0F + seed * 0.4F;
            float ca = Mth.cos(a) * r, sa = Mth.sin(a) * r;
            bot[i] = new float[]{bx + ex[0] * ca + ez[0] * sa, by + ex[1] * ca + ez[1] * sa, bz + ex[2] * ca + ez[2] * sa};
            top[i] = new float[]{bot[i][0] + up[0] * body, bot[i][1] + up[1] * body, bot[i][2] + up[2] * body};
        }
        float[] tip = {bx + up[0] * h, by + up[1] * h, bz + up[2] * h};
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            float k = 0.5F + 0.5F * Mth.sin(i * 1.9F + seed);            // 每面不同的稜面明暗
            float cr = 0.22F + 0.30F * k, cg = 0.50F + 0.40F * k, cb = 1.0F;
            twoSided(pose, vc, bot[i], bot[j], top[j], top[i], cr, cg, cb, 0.80F, light, overlay);
            float tr = Math.min(1F, cr + 0.25F), tg = Math.min(1F, cg + 0.20F);
            twoSided(pose, vc, top[i], top[j], tip, tip, tr, tg, cb, 0.86F, light, overlay);
        }
    }

    private static void twoSided(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                 float r, float g, float bl, float al, int light, int overlay) {
        float[][] q = {a, b, c, d};
        for (int pass = 0; pass < 2; pass++)
            for (int v = 0; v < 4; v++) {
                float[] p = q[pass == 0 ? v : 3 - v];
                vtx(pose, vc, p[0], p[1], p[2], r, g, bl, al, light, overlay, 0, 1, 0);
            }
    }

    private static void vtx(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z,
                            float r, float g, float b, float a, int light, int overlay, float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** 6 spinning iridescent 3D octahedron prism crystals orbiting Mosaic in daylight with faceted hue-shift sheen. */
    private static void emitMosaicPrisms(PoseStack.Pose pose, VertexConsumer vc, float scale, float animSec,
                                         int light, int overlay) {
        for (int i = 0; i < 6; i++) {
            float ang = animSec * 1.45F + i * (Mth.TWO_PI / 6.0F);
            float rad = (0.82F + (i % 2) * 0.16F) * scale;
            float cx = Mth.cos(ang) * rad;
            float cy = (0.52F + (i % 3) * 0.14F + 0.16F * Mth.sin(animSec * 2.6F + i * 1.7F)) * scale;
            float cz = Mth.sin(ang) * rad;
            float s = (0.075F + (i % 2) * 0.025F) * scale;
            float h = s * 1.45F;
            float spin = animSec * 3.2F + i * 1.1F;
            float cs = Mth.cos(spin) * s, ss = Mth.sin(spin) * s;
            float r1 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F);
            float g1 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F + 2.1F);
            float b1 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F + 4.2F);
            float r2 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F + 1.1F);
            float g2 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F + 3.2F);
            float b2 = 0.65F + 0.35F * Mth.sin(animSec * 3.6F + i * 1.2F + 5.3F);
            // Rotated 4 equatorial corners
            float[][] eq = {
                    {cx + cs, cy, cz + ss}, {cx - ss, cy, cz + cs},
                    {cx - cs, cy, cz - ss}, {cx + ss, cy, cz - cs}
            };
            for (int f = 0; f < 4; f++) {
                int fn = (f + 1) & 3;
                float r = (f % 2 == 0) ? r1 : r2, g = (f % 2 == 0) ? g1 : g2, b = (f % 2 == 0) ? b1 : b2;
                quad(pose, vc, eq[f][0], cy, eq[f][2], cx, cy + h, cz, cx, cy + h, cz, eq[fn][0], cy, eq[fn][2], r, g, b, 0.82F, light, overlay);
                quad(pose, vc, eq[fn][0], cy, eq[fn][2], cx, cy - h, cz, cx, cy - h, cz, eq[f][0], cy, eq[f][2], r * 0.85F, g * 0.85F, b * 0.85F, 0.72F, light, overlay);
            }
        }
    }

    private static void emitTangleVines(PoseStack.Pose pose, VertexConsumer vc, float scale, float reach,
                                        float animSec, int light, int overlay) {
        if (reach <= 0.02F) return;
        float len = (0.55F + 2.35F * reach) * scale;
        // Ground-level textured mossy-earth burst ring where the underground vines erupt in front of Tangle
        for (int i = 0; i < 12; i++) {
            float a0 = (i / 12.0F) * Mth.TWO_PI, a1 = ((i + 1) / 12.0F) * Mth.TWO_PI;
            float r = 0.34F * scale, y0 = 0.005F * scale, y1 = 0.065F * scale;
            uvQuad(pose, vc, Mth.cos(a0) * r, y0, Mth.sin(a0) * r, Mth.cos(a0) * r, y1, Mth.sin(a0) * r,
                    Mth.cos(a1) * r, y1, Mth.sin(a1) * r, Mth.cos(a1) * r, y0, Mth.sin(a1) * r,
                    0.02F, 0.48F, 0.02F, 0.35F, 0.52F, 0.38F, 0.24F, 1.0F, light, overlay);
        }
        for (int v = -1; v <= 1; v++) {
            float spread = v * 0.36F * scale;
            int segs = 8;
            for (int i = 0; i < segs; i++) {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;
                float w0 = (0.048F * (1.0F - 0.62F * t0)) * scale;
                float w1 = (0.048F * (1.0F - 0.62F * t1)) * scale;
                float x0 = spread * t0 + Mth.sin(animSec * 7.5F + t0 * 5.8F + v * 1.6F) * (0.03F + 0.09F * t0) * scale;
                float x1 = spread * t1 + Mth.sin(animSec * 7.5F + t1 * 5.8F + v * 1.6F) * (0.03F + 0.09F * t1) * scale;
                float y0 = (0.040F + 0.14F * Mth.sin(t0 * Mth.PI) + 0.10F * t0 * t0) * scale;
                float y1 = (0.040F + 0.14F * Mth.sin(t1 * Mth.PI) + 0.10F * t1 * t1) * scale;
                float z0 = -(0.28F * scale + t0 * len);
                float z1 = -(0.28F * scale + t1 * len);
                // Continuous toroidal vine texture UV (left half u=0..0.5, repeating v cleanly per 2 segments)
                float vv0 = (i % 2) * 0.5F;
                float vv1 = vv0 + 0.5F;
                // Top (sunlit), Bottom (shaded), Left & Right (mid-lit) all mapped seamlessly around the vine bark tile
                uvQuad(pose, vc, x0 - w0, y0 + w0, z0, x0 + w0, y0 + w0, z0, x1 + w1, y1 + w1, z1, x1 - w1, y1 + w1, z1,
                        0.005F, 0.245F, vv0, vv1, 1.00F, 1.00F, 0.96F, 1.0F, light, overlay);
                uvQuad(pose, vc, x0 + w0, y0 - w0, z0, x0 - w0, y0 - w0, z0, x1 - w1, y1 - w1, z1, x1 + w1, y1 - w1, z1,
                        0.255F, 0.495F, vv0, vv1, 0.72F, 0.78F, 0.80F, 1.0F, light, overlay);
                uvQuad(pose, vc, x0 - w0, y0 - w0, z0, x0 - w0, y0 + w0, z0, x1 - w1, y1 + w1, z1, x1 - w1, y1 - w1, z1,
                        0.125F, 0.375F, vv0, vv1, 0.88F, 0.92F, 0.90F, 1.0F, light, overlay);
                uvQuad(pose, vc, x0 + w0, y0 + w0, z0, x0 + w0, y0 - w0, z0, x1 + w1, y1 - w1, z1, x1 + w1, y1 + w1, z1,
                        0.375F, 0.495F, vv0, vv1, 0.86F, 0.90F, 0.90F, 1.0F, light, overlay);

                // Textured alpha-cutout veined tropical leaves (right half u=0.5..1.0, v=0..1) sprouting alternately
                if (i >= 1 && i <= segs - 2) {
                    float side = ((i + v) % 2 == 0) ? 1.0F : -1.0F;
                    float ls = (0.24F * (1.0F - 0.32F * t0)) * scale;
                    float lw = ls * 0.52F;
                    float mx = (x0 + x1) * 0.5F, my = (y0 + y1) * 0.5F + w0 * 0.65F, mz = (z0 + z1) * 0.5F;
                    // Base corners near vine stem (v=1.0), pointed tip outward/forward (v=0.0)
                    float bx0 = mx, by0 = my, bz0 = mz + lw * 0.45F;
                    float bx1 = mx, by1 = my, bz1 = mz - lw * 0.45F;
                    float tx0 = mx + side * ls, ty0 = my + ls * 0.36F, tz0 = mz - ls * 0.32F + lw * 0.45F;
                    float tx1 = mx + side * ls, ty1 = my + ls * 0.36F, tz1 = mz - ls * 0.32F - lw * 0.45F;
                    uvQuad(pose, vc, bx0, by0, bz0, bx1, by1, bz1, tx1, ty1, tz1, tx0, ty0, tz0,
                            0.51F, 0.99F, 0.99F, 0.01F, 1.0F, 1.0F, 0.98F, 1.0F, light, overlay);
                }
            }
        }
    }

    private static void uvQuad(PoseStack.Pose pose, VertexConsumer vc,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               float x2, float y2, float z2, float x3, float y3, float z3,
                               float u0, float u1, float v0, float v1,
                               float r, float g, float b, float a, int light, int overlay) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static void emitRoarRings(PoseStack.Pose pose, VertexConsumer vc, float scale, float t,
                                      int light, int overlay) {
        for (int k = 0; k < 2; k++) {
            float u = Mth.clamp(t * 1.25F - k * 0.25F, 0.0F, 1.0F);
            if (u <= 0.01F || u >= 0.99F) continue;
            float r = (0.35F + 1.05F * u) * scale;
            float z = -(0.55F + 1.85F * u) * scale;
            float y = 0.45F * scale;
            float alpha = 0.60F * (1.0F - u);
            int segs = 14;
            float thick = 0.07F * scale;
            for (int i = 0; i < segs; i++) {
                float a0 = (i / (float) segs) * Mth.TWO_PI;
                float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                quad(pose, vc,
                        c0 * (r - thick), y + s0 * (r - thick), z,
                        c1 * (r - thick), y + s1 * (r - thick), z,
                        c1 * (r + thick), y + s1 * (r + thick), z,
                        c0 * (r + thick), y + s0 * (r + thick), z,
                        1.0F, 0.78F, 0.28F, alpha, light, overlay);
            }
        }
    }

    private static void emitBox(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float r, float g, float b, int light, int overlay) {
        // Top (+Y)
        texQuad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, 0, 1, 0, light, overlay);
        // Bottom (-Y)
        texQuad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.72F, g * 0.72F, b * 0.72F, 0, -1, 0, light, overlay);
        // North (-Z)
        texQuad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.88F, g * 0.88F, b * 0.88F, 0, 0, -1, light, overlay);
        // South (+Z)
        texQuad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r * 0.88F, g * 0.88F, b * 0.88F, 0, 0, 1, light, overlay);
        // West (-X)
        texQuad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.80F, g * 0.80F, b * 0.80F, -1, 0, 0, light, overlay);
        // East (+X)
        texQuad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.80F, g * 0.80F, b * 0.80F, 1, 0, 0, light, overlay);
    }

    private static void texQuad(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float r, float g, float b, float nx, float ny, float nz, int light, int overlay) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, 1.0F).setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, 1.0F).setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, 1.0F).setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, 1.0F).setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float r, float g, float b, float a, int light, int overlay) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
