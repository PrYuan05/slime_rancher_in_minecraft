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

        // 2. Crystal Slime: 3D glowing ground crystal spikes (raised +0.025 above floor to prevent Z-fighting)
        if (has(st, SlimeSpecies.CRYSTAL)) {
            float pulse = 0.92F + 0.12F * Mth.sin(animSec * 3.0F);
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitCrystalSpikes(pose, vc, scale, pulse, animSec, fullBright, overlay));
            poseStack.popPose();
        }

        // 3. Mosaic Slime: orbiting 3D octahedron prism facets in daylight (no intersecting planes)
        if (has(st, SlimeSpecies.MOSAIC) && !st.isNight) {
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitMosaicPrisms(pose, vc, scale, animSec, fullBright, overlay));
            poseStack.popPose();
        }

        // 4. Sloomber Slime: soft lavender-white dream cloud ring (single-sided outward, zero coplanar overlap)
        if (has(st, SlimeSpecies.SLOOMBER)) {
            float sleepBoost = st.expression == SlimeExpression.SLEEPING ? 1.25F : 0.80F;
            poseStack.pushPose();
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitRing(pose, vc, 0.86F * scale, 0.56F * scale + 0.06F * Mth.sin(animSec * 2.0F),
                            0.16F * scale, 16, 0.86F, 0.78F, 1.0F, 0.24F * sleepBoost, animSec * 0.8F, fullBright, overlay));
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

        // 7. Boom Shockwave: expanding fiery-orange 3D blast sphere (single-sided outward)
        if (st.skillBoom > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillBoom / 22.0F, 0.0F, 1.0F);
            float r = (0.55F + 2.4F * (1.0F - (1.0F - t) * (1.0F - t))) * scale;
            float alpha = 0.52F * (1.0F - t) * (1.0F - t);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.40F * scale, 0.0F);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitSphere(pose, vc, r, 14, 8, 1.0F, 0.45F * (1.0F - t * 0.5F), 0.10F, alpha, fullBright, overlay));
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

        // 9. Tangle Vine Pull: 3D solid-tube emerald-green vine tendrils extending forward
        if (st.skillTangleVine > 0.01F) {
            float t = 1.0F - Mth.clamp(st.skillTangleVine / 18.0F, 0.0F, 1.0F);
            float reach = Mth.sin(t * Mth.PI);
            poseStack.pushPose();
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, rotDeg);
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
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
        int layers = 8;
        for (int k = 0; k < layers; k++) {
            float f = k / (float) (layers - 1);
            float y = (0.25F + f * 4.50F) * scale;
            float radius = (0.68F + f * 1.75F) * scale;
            float bandH = (0.28F + f * 0.18F) * scale;
            float spin = animSec * (9.5F - f * 3.0F) + k * 0.85F;
            float alpha = (0.34F - f * 0.13F) * env;
            emitRing(pose, vc, radius, y, bandH, 16, 0.82F, 0.93F, 1.0F, alpha, spin, light, overlay);
        }
    }

    private static void emitCrystalSpikes(PoseStack.Pose pose, VertexConsumer vc, float scale, float pulse,
                                          float animSec, int light, int overlay) {
        int count = 5;
        float dist = 0.68F * scale;
        float baseY = 0.025F;
        for (int i = 0; i < count; i++) {
            float ang = (i / (float) count) * Mth.TWO_PI + 0.3F;
            float cx = Mth.cos(ang) * dist;
            float cz = Mth.sin(ang) * dist;
            float h = baseY + (0.42F + 0.08F * Mth.sin(animSec * 3.0F + i)) * scale * pulse;
            float w = 0.11F * scale;
            float tx = cx + Mth.cos(ang) * 0.14F * scale;
            float tz = cz + Mth.sin(ang) * 0.14F * scale;
            float r = 0.82F, g = 0.36F, b = 0.96F, a = 0.72F;
            quad(pose, vc, cx - w, baseY, cz - w, tx, h, tz, tx, h, tz, cx + w, baseY, cz - w, r, g, b, a, light, overlay);
            quad(pose, vc, cx + w, baseY, cz - w, tx, h, tz, tx, h, tz, cx + w, baseY, cz + w, r, g, b, a, light, overlay);
            quad(pose, vc, cx + w, baseY, cz + w, tx, h, tz, tx, h, tz, cx - w, baseY, cz + w, r, g, b, a, light, overlay);
            quad(pose, vc, cx - w, baseY, cz + w, tx, h, tz, tx, h, tz, cx - w, baseY, cz - w, r, g, b, a, light, overlay);
        }
    }

    /** Small non-intersecting 3D octahedron prism facets orbiting Mosaic in daylight. */
    private static void emitMosaicPrisms(PoseStack.Pose pose, VertexConsumer vc, float scale, float animSec,
                                         int light, int overlay) {
        for (int i = 0; i < 4; i++) {
            float ang = animSec * 1.6F + i * (Mth.TWO_PI / 4.0F);
            float rad = 0.88F * scale;
            float cx = Mth.cos(ang) * rad;
            float cy = (0.58F + 0.20F * Mth.sin(animSec * 2.8F + i * 1.7F)) * scale;
            float cz = Mth.sin(ang) * rad;
            float s = 0.085F * scale;
            float r = 0.65F + 0.35F * Mth.sin(animSec * 4.0F + i * 2.0F);
            float g = 0.65F + 0.35F * Mth.sin(animSec * 4.0F + i * 2.0F + 2.1F);
            float b = 0.65F + 0.35F * Mth.sin(animSec * 4.0F + i * 2.0F + 4.2F);
            // Upper & lower 4-sided diamond pyramid (zero intersecting planes)
            quad(pose, vc, cx - s, cy, cz, cx, cy + s, cz, cx, cy + s, cz, cx, cy, cz + s, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx, cy, cz + s, cx, cy + s, cz, cx, cy + s, cz, cx + s, cy, cz, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx + s, cy, cz, cx, cy + s, cz, cx, cy + s, cz, cx, cy, cz - s, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx, cy, cz - s, cx, cy + s, cz, cx, cy + s, cz, cx - s, cy, cz, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx, cy, cz + s, cx, cy - s, cz, cx, cy - s, cz, cx - s, cy, cz, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx + s, cy, cz, cx, cy - s, cz, cx, cy - s, cz, cx, cy, cz + s, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx, cy, cz - s, cx, cy - s, cz, cx, cy - s, cz, cx + s, cy, cz, r, g, b, 0.78F, light, overlay);
            quad(pose, vc, cx - s, cy, cz, cx, cy - s, cz, cx, cy - s, cz, cx, cy, cz - s, r, g, b, 0.78F, light, overlay);
        }
    }

    private static void emitTangleVines(PoseStack.Pose pose, VertexConsumer vc, float scale, float reach,
                                        float animSec, int light, int overlay) {
        if (reach <= 0.02F) return;
        float len = (0.6F + 2.4F * reach) * scale;
        float w = 0.065F * scale;
        for (int v = -1; v <= 1; v++) {
            float spread = v * 0.36F * scale;
            int segs = 6;
            for (int i = 0; i < segs; i++) {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;
                float x0 = spread * t0 + Mth.sin(animSec * 8.0F + t0 * 5.0F + v) * 0.08F * scale;
                float x1 = spread * t1 + Mth.sin(animSec * 8.0F + t1 * 5.0F + v) * 0.08F * scale;
                float y0 = 0.05F + (0.55F * (1.0F - t0) + 0.25F * Mth.sin(t0 * Mth.PI)) * scale;
                float y1 = 0.05F + (0.55F * (1.0F - t1) + 0.25F * Mth.sin(t1 * Mth.PI)) * scale;
                float z0 = -t0 * len;
                float z1 = -t1 * len;
                // Opaque 3D square tube segment (top, bottom, left, right) -> zero Z-fighting!
                quad(pose, vc, x0 - w, y0 + w, z0, x0 + w, y0 + w, z0, x1 + w, y1 + w, z1, x1 - w, y1 + w, z1, 0.20F, 0.80F, 0.28F, 1.0F, light, overlay);
                quad(pose, vc, x0 + w, y0 - w, z0, x0 - w, y0 - w, z0, x1 - w, y1 - w, z1, x1 + w, y1 - w, z1, 0.12F, 0.58F, 0.18F, 1.0F, light, overlay);
                quad(pose, vc, x0 - w, y0 - w, z0, x0 - w, y0 + w, z0, x1 - w, y1 + w, z1, x1 - w, y1 - w, z1, 0.16F, 0.70F, 0.22F, 1.0F, light, overlay);
                quad(pose, vc, x0 + w, y0 + w, z0, x0 + w, y0 - w, z0, x1 + w, y1 - w, z1, x1 + w, y1 + w, z1, 0.16F, 0.70F, 0.22F, 1.0F, light, overlay);
            }
        }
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
