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
    /** 石化的 Ringtail：SR2 淡紫灰石像，眼罩刻成淺凹槽（paint_ringtail_3d.py 畫，和身體同一套 UV）。 */
    public static final Identifier RINGTAIL_STONE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/ringtail_statue.png");
    private static final Identifier TANGLE_VINE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/tangle_vine.png");

    private SlimeSkillVisuals() {}

    private static boolean has(CubeSlimeRenderState st, SlimeSpecies sp) {
        return st.species == sp || st.secondarySpecies == sp;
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
        if (false && has(st, SlimeSpecies.RAD)) {   // 審核 r2 P1「側面、背面、頂視約 2 倍寬的淡綠圓罩」＝這顆 0.82 格硬邊球；光暈改由 SlimeTraitMeshes.emitRadAuraShell 負責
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

        // 6a. Dervish 腳下的小旋風（使用者選「半透明旋轉漏斗」；第二輪：「看起來是一圈淺灰色底座」→ 要看得出風在轉）：
        //     照 SR2 宣傳圖的旋風——白色半透明、一條條分開的螺旋風帶，帶與帶之間全透明；仍是同一張面（不和身體、不和自己交錯）。
        //     比身體寬 0.07 格以上；旋風技能放出來時由 6 的大漏斗接手。
        if (has(st, SlimeSpecies.DERVISH) && st.skillDervish <= 0.01F) {
            // r3～r5 實拍：半透明面會寫深度，前面幾乎透明的四邊形把後面的風帶擋成方格狀的階梯 → 改加法、不寫深度（eyes）
            collector.order(15).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitSwirlFunnel(pose, vc, 8, 36, 0.02F * scale, 0.30F * scale,
                            0.53F * scale, 0.65F * scale, 0.0F, animSec * 9.0F, 3.2F, 3,
                            0.62F, 0.0F, 1.0F, fullBright, overlay));
        }

        // 6. Dervish Tornado: 3D multi-ring translucent swirling wind funnel rising 3.4 blocks
        if (st.skillDervish > 0.01F) {
            float life01 = 1.0F - Mth.clamp(st.skillDervish / 42.0F, 0.0F, 1.0F);
            float env = life01 < 0.2F ? (life01 / 0.2F) : (life01 > 0.75F ? (1.0F - life01) / 0.25F : 1.0F);
            poseStack.pushPose();
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),   // 同上：不寫深度，消掉階梯鋸齒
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

        // 9. Tangle 藤蔓抓取（SR2 tangle_vine_grab：三股扭在一起的藤、沿途小葉子）：從目標腳下的地面長出來、纏住目標，
        //    目標被舉高、送到 Tangle 嘴邊時藤蔓跟著彎過去；吃完縮回地面。
        if (st.tangleGrow > 0.01F) {
            final float[] r0 = st.tangleRoot.clone(), tp = st.tangleTip.clone();
            final float grow = st.tangleGrow, wrapR = st.tangleWrapR;
            final boolean wrap = st.tangleWrap;
            final int vineLight = st.lightCoords;
            collector.order(16).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitTangleGrabVine(pose, vc, r0, tp, grow, wrap, wrapR, animSec, vineLight, overlay));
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

    /**
     * 旋風技能的大漏斗：從腳下往上 3 格、底窄頂寬（底 0.5、頂 2.3 格），只有一層面（舊版另外三條風帶會和晃動的漏斗面交錯、閃爍），
     * 風的螺旋紋用頂點透明度畫在同一層面上；上半段跟著時間左右晃。
     */
    private static void emitTornadoFunnel(PoseStack.Pose pose, VertexConsumer vc, float scale, float animSec,
                                          float env, int light, int overlay) {
        emitSwirlFunnel(pose, vc, 28, 96, 0.04F * scale, 3.0F * scale, 0.50F * scale, 2.30F * scale,
                0.16F * scale, animSec * 11.0F, 6.0F, 6, 1.6F, 0.12F, env, light, overlay, 2);   // 使用者「加到 6 條風帶」（原 4）。審核 P2「風帶偏淡像光束」→ 使用者「旋風再白一點」：寬帶（2 次方）、aMax 1.6（中段飽和白）、帶間淡白霧 0.12
    }

    /**
     * 半透明旋轉漏斗（RenderTypes.entityTranslucentCull，只畫朝外的一面，自己不會疊兩層）：
     * 高 y0→y1、半徑 r0→r1（往上用平方曲線張開），上半段依 wobble 晃動；
     * 透明度沿 bands 條螺旋紋在 aMin～aMax 之間變化（spin 轉動、twist 是從底到頂扭幾弧度），上下兩端淡出。
     * 顏色從底部淡紫往上變成淡紫白。
     */
    static void emitSwirlFunnel(PoseStack.Pose pose, VertexConsumer vc, int levels, int segs, float y0, float y1,
                                float r0, float r1, float wobble, float spin, float twist, int bands,
                                float aMax, float aMin, float env, int light, int overlay) {
        emitSwirlFunnel(pose, vc, levels, segs, y0, y1, r0, r1, wobble, spin, twist, bands, aMax, aMin, env, light, overlay, 6);
    }

    /** bandPow：風帶銳利度（band 的次方；6＝細帶，3＝寬帶）。 */
    static void emitSwirlFunnel(PoseStack.Pose pose, VertexConsumer vc, int levels, int segs, float y0, float y1,
                                float r0, float r1, float wobble, float spin, float twist, int bands,
                                float aMax, float aMin, float env, int light, int overlay, int bandPow) {
        if (env <= 0.005F) return;
        float animT = spin / 11.0F;
        float[][][] P = new float[levels + 1][segs + 1][];
        float[][][] C = new float[levels + 1][segs + 1][];
        for (int k = 0; k <= levels; k++) {
            float f = k / (float) levels;
            float y = y0 + (y1 - y0) * f;
            float r = r0 + (r1 - r0) * f * f;
            float w = wobble * f;
            float wx = w * Mth.sin(animT * 5.2F - f * 4.2F), wz = w * Mth.cos(animT * 4.6F - f * 4.2F);
            float edge = Math.min(1.0F, Math.min(f / 0.2F, (1.0F - f) / 0.25F));   // 上下兩端淡出
            float cr = 0.90F + 0.06F * f, cg = 0.90F + 0.07F * f, cb = 0.98F + 0.02F * f;   // 審核 r1：SR2 旋風是白色，不是淡藍玻璃
            for (int i = 0; i <= segs; i++) {
                float a = i / (float) segs * Mth.TWO_PI;
                P[k][i] = new float[]{wx + Mth.cos(a) * r, y, wz + Mth.sin(a) * r};
                float band = 0.5F + 0.5F * Mth.sin(bands * a - spin + f * twist);
                // 審核 r1「帶幾乎看不到」→ 細帶、帶間透明。r3/r4 實拍：clamp 門檻讓 alpha 在頂點之間硬切，邊緣是階梯鋸齒 → 改平滑的 6 次方
                band = (float) Math.pow(band, bandPow);
                // 帶間 alpha＝aMin（小旋風傳 0＝全透明）；使用者「旋風再白一點」：大漏斗用 aMax>1 讓風帶中段飽和成全白，帶間鋪一層淡白霧
                float alpha = Math.min(1.0F, Math.max(aMax * band, aMin) * edge * env);
                float wh = 0.80F * band * band;                                  // 風帶中線偏白（SR2 旋風是白色）
                C[k][i] = new float[]{cr + (1.0F - cr) * wh, cg + (1.0F - cg) * wh, cb + (1.0F - cb) * wh, Math.max(0.0F, alpha)};
            }
        }
        for (int k = 0; k < levels; k++) {
            for (int i = 0; i < segs; i++) {
                float[][] q = {P[k][i], P[k + 1][i], P[k + 1][i + 1], P[k][i + 1]};
                float[][] c = {C[k][i], C[k + 1][i], C[k + 1][i + 1], C[k][i + 1]};
                if (c[0][3] + c[1][3] + c[2][3] + c[3][3] < 0.01F) continue;
                for (int v = 0; v < 4; v++)
                    vc.addVertex(pose, q[v][0], q[v][1], q[v][2]).setColor(c[v][0], c[v][1], c[v][2], c[v][3])
                      .setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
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
            float rad = (1.02F + (i % 2) * 0.12F) * scale;   // 使用者「飄浮碎片可以略改」：審核「q34 大菱形擋在臉前」→ 繞遠一點（原 0.82）
            float cx = Mth.cos(ang) * rad;
            float cy = (0.52F + (i % 3) * 0.14F + 0.16F * Mth.sin(animSec * 2.6F + i * 1.7F)) * scale;
            float cz = Mth.sin(ang) * rad;
            float s = (0.052F + (i % 2) * 0.018F) * scale;   // 小三成（原 0.075＋0.025）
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

    private static final float[] VINE_DK = {0.20F, 0.40F, 0.15F}, VINE_LT = {0.38F, 0.62F, 0.24F},
            VINE_LEAF = {0.52F, 0.80F, 0.30F}, VINE_SOIL = {0.34F, 0.25F, 0.16F};

    /**
     * Tangle 抓取的藤蔓：中心線是從地面下 0.3 格出發、往上再彎到目標的三次曲線，只畫前 grow 那一段；
     * 三股細藤繞著中心線扭（SR2 tangle_vine_grab 是三股扭在一起），沿途交錯長小葉子；
     * 抓著的時候在目標身上繞一圈半（wrap）；根部地面一圈翻起來的土。
     */
    private static void emitTangleGrabVine(PoseStack.Pose pose, VertexConsumer vc, float[] root, float[] tip, float grow,
                                           boolean wrap, float wrapR, float animSec, int light, int overlay) {
        float dx = tip[0] - root[0], dy = tip[1] - root[1], dz = tip[2] - root[2];
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float[] P0 = {root[0], root[1] - 0.3F, root[2]};
        float[] P1 = {root[0], root[1] + Math.min(1.2F, 0.3F + 0.5F * d), root[2]};
        // 纏繞時藤蔓接到目標靠根那一側的身側，再繞目標一圈半
        float hl = (float) Math.sqrt(dx * dx + dz * dz);
        float hx = hl > 0.05F ? -dx / hl : 0F, hz = hl > 0.05F ? -dz / hl : 1F;
        float[] P3 = wrap ? new float[]{tip[0] + hx * wrapR, tip[1] - 0.12F, tip[2] + hz * wrapR} : tip;
        float[] P2 = {P3[0] - dx * 0.15F, P3[1] - Math.min(0.9F, 0.15F + 0.4F * d), P3[2] - dz * 0.15F};
        final int N = 28;
        int n = Math.max(2, Math.round(N * grow));
        float[][] c = new float[n + 1][];
        for (int i = 0; i <= n; i++) c[i] = bez3(P0, P1, P2, P3, grow * i / (float) n);
        // 抓著目標：接著在目標身上繞一圈半
        java.util.List<float[]> path = new java.util.ArrayList<>(java.util.Arrays.asList(c));
        if (wrap && grow >= 0.999F) {
            float a0 = (float) Math.atan2(hz, hx);
            for (int k = 1; k <= 18; k++) {
                float a = a0 + k / 18.0F * 3.0F * Mth.PI;
                path.add(new float[]{tip[0] + Mth.cos(a) * wrapR, tip[1] - 0.12F + 0.30F * k / 18.0F, tip[2] + Mth.sin(a) * wrapR});
            }
        }
        float[][] cl = path.toArray(new float[0][]);
        // 三股細藤繞中心線扭
        for (int sIdx = 0; sIdx < 3; sIdx++) {
            float ph = sIdx * Mth.TWO_PI / 3.0F;
            float[][] strand = new float[cl.length][];
            float[] rad = new float[cl.length];
            for (int i = 0; i < cl.length; i++) {
                float[] a = cl[Math.max(i - 1, 0)], b = cl[Math.min(i + 1, cl.length - 1)];
                float[] T = nrm3(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
                float[] U = Math.abs(T[1]) > 0.9F ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
                float[] Nn = nrm3(T[1] * U[2] - T[2] * U[1], T[2] * U[0] - T[0] * U[2], T[0] * U[1] - T[1] * U[0]);
                float[] Bn = {T[1] * Nn[2] - T[2] * Nn[1], T[2] * Nn[0] - T[0] * Nn[2], T[0] * Nn[1] - T[1] * Nn[0]};
                float tw = ph + i * 0.55F;
                float off = 0.075F;
                strand[i] = new float[]{cl[i][0] + (Nn[0] * Mth.cos(tw) + Bn[0] * Mth.sin(tw)) * off,
                        cl[i][1] + (Nn[1] * Mth.cos(tw) + Bn[1] * Mth.sin(tw)) * off,
                        cl[i][2] + (Nn[2] * Mth.cos(tw) + Bn[2] * Mth.sin(tw)) * off};
                float f = i / (float) Math.max(1, cl.length - 1);
                rad[i] = 0.068F * (1.0F - 0.45F * f);
            }
            vineTube(pose, vc, strand, rad, sIdx == 0 ? VINE_LT : VINE_DK, sIdx == 0 ? VINE_DK : VINE_LT, light, overlay);
        }
        // 小葉子：中心線上每隔幾點交錯長一片
        for (int i = 4; i < c.length - 2; i += 4) {
            float[] a = c[i - 1], b = c[i + 1];
            float[] T = nrm3(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            float side = (i / 4) % 2 == 0 ? 1F : -1F;
            float[] S = nrm3(-T[2] * side, 0, T[0] * side);
            if (S[0] == 0 && S[2] == 0) S = new float[]{side, 0, 0};
            float L = 0.20F, W = 0.08F;
            float[] base = c[i];
            float[] tipL = {base[0] + S[0] * L + T[0] * 0.08F, base[1] + 0.07F + T[1] * 0.08F, base[2] + S[2] * L + T[2] * 0.08F};
            float[] mid = {(base[0] + tipL[0]) / 2, (base[1] + tipL[1]) / 2 + 0.02F, (base[2] + tipL[2]) / 2};
            float[] e1 = {mid[0] + T[0] * W, mid[1] + T[1] * W, mid[2] + T[2] * W};
            float[] e2 = {mid[0] - T[0] * W, mid[1] - T[1] * W, mid[2] - T[2] * W};
            for (int face = 0; face < 2; face++) {
                float[][] q = face == 0 ? new float[][]{base, e1, tipL, e2} : new float[][]{base, e2, tipL, e1};
                for (float[] v : q)
                    vc.addVertex(pose, v[0], v[1], v[2]).setColor(VINE_LEAF[0], VINE_LEAF[1], VINE_LEAF[2], 1.0F)
                      .setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
        }
        // 根部翻起來的一圈土（貼地小土丘）
        float rr = 0.32F + 0.08F * grow;
        for (int k = 0; k < 10; k++) {
            float a0 = k * Mth.TWO_PI / 10, a1 = (k + 1) * Mth.TWO_PI / 10;
            // 土丘邊緣離地 0.04 格（> 0.5 px），不和地面同平面閃爍
            float[] top = {root[0], root[1] + 0.12F, root[2]};
            float[] p0 = {root[0] + Mth.cos(a0) * rr, root[1] + 0.04F, root[2] + Mth.sin(a0) * rr};
            float[] p1 = {root[0] + Mth.cos(a1) * rr, root[1] + 0.04F, root[2] + Mth.sin(a1) * rr};
            float sh = 0.85F + 0.15F * Mth.cos(a0 * 3.0F);
            for (float[][] q : new float[][][]{{top, p1, p0, top}, {top, p0, p1, top}}) {
                for (float[] v : q)
                    vc.addVertex(pose, v[0], v[1], v[2]).setColor(VINE_SOIL[0] * sh, VINE_SOIL[1] * sh, VINE_SOIL[2] * sh, 1.0F)
                      .setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
        }
    }

    private static float[] bez3(float[] a, float[] b, float[] c, float[] d, float t) {
        float u = 1 - t, w0 = u * u * u, w1 = 3 * u * u * t, w2 = 3 * u * t * t, w3 = t * t * t;
        return new float[]{a[0] * w0 + b[0] * w1 + c[0] * w2 + d[0] * w3, a[1] * w0 + b[1] * w1 + c[1] * w2 + d[1] * w3,
                a[2] * w0 + b[2] * w1 + c[2] * w2 + d[2] * w3};
    }

    private static float[] nrm3(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1e-6F ? new float[]{0, 1, 0} : new float[]{x / l, y / l, z / l};
    }

    /** 一條細藤（6 邊形截面），每格依外側法線決定繞向（從外面看逆時針，打光和背面剔除才對），顏色在兩色之間沿長度交錯成條紋。 */
    private static void vineTube(PoseStack.Pose pose, VertexConsumer vc, float[][] pts, float[] rad, float[] cA, float[] cB,
                                 int light, int overlay) {
        final int S = 6;
        int n = pts.length;
        float[][][] ring = new float[n][S][];
        float[][][] nr = new float[n][S][];
        for (int i = 0; i < n; i++) {
            float[] a = pts[Math.max(i - 1, 0)], b = pts[Math.min(i + 1, n - 1)];
            float[] T = nrm3(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            float[] U = Math.abs(T[1]) > 0.9F ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
            float[] Nn = nrm3(T[1] * U[2] - T[2] * U[1], T[2] * U[0] - T[0] * U[2], T[0] * U[1] - T[1] * U[0]);
            float[] Bn = {T[1] * Nn[2] - T[2] * Nn[1], T[2] * Nn[0] - T[0] * Nn[2], T[0] * Nn[1] - T[1] * Nn[0]};
            for (int j = 0; j < S; j++) {
                float a2 = j * Mth.TWO_PI / S;
                float[] o = {Nn[0] * Mth.cos(a2) + Bn[0] * Mth.sin(a2), Nn[1] * Mth.cos(a2) + Bn[1] * Mth.sin(a2), Nn[2] * Mth.cos(a2) + Bn[2] * Mth.sin(a2)};
                nr[i][j] = o;
                ring[i][j] = new float[]{pts[i][0] + o[0] * rad[i], pts[i][1] + o[1] * rad[i], pts[i][2] + o[2] * rad[i]};
            }
        }
        for (int i = 0; i < n - 1; i++) {
            float[] col = (i / 2) % 2 == 0 ? cA : cB;
            for (int j = 0; j < S; j++) {
                int j1 = (j + 1) % S;
                float[][] q = {ring[i][j], ring[i][j1], ring[i + 1][j1], ring[i + 1][j]};
                float[][] qn = {nr[i][j], nr[i][j1], nr[i + 1][j1], nr[i + 1][j]};
                float[] e1 = {q[1][0] - q[0][0], q[1][1] - q[0][1], q[1][2] - q[0][2]};
                float[] e2 = {q[3][0] - q[0][0], q[3][1] - q[0][1], q[3][2] - q[0][2]};
                float cx = e1[1] * e2[2] - e1[2] * e2[1], cy = e1[2] * e2[0] - e1[0] * e2[2], cz = e1[0] * e2[1] - e1[1] * e2[0];
                float on = qn[0][0] + qn[1][0] + qn[2][0] + qn[3][0], onY = qn[0][1] + qn[1][1] + qn[2][1] + qn[3][1], onZ = qn[0][2] + qn[1][2] + qn[2][2] + qn[3][2];
                int[] ord = cx * on + cy * onY + cz * onZ >= 0 ? new int[]{0, 1, 2, 3} : new int[]{3, 2, 1, 0};
                for (int k : ord) {
                    // 烘焙明暗：朝上的一面亮、朝下暗；靠地面那一段（剛從土裡鑽出來）再暗一點
                    int ii = k == 2 || k == 3 ? i + 1 : i;
                    float up = 0.5F + 0.5F * qn[k][1];
                    float low = Math.min(1.0F, ii / Math.max(1.0F, 0.22F * n));
                    float sh = (0.70F + 0.30F * up) * (0.72F + 0.28F * low);
                    vc.addVertex(pose, q[k][0], q[k][1], q[k][2]).setColor(col[0] * sh, col[1] * sh, col[2] * sh, 1.0F).setUv(0.5F, 0.5F)
                      .setOverlay(overlay).setLight(light).setNormal(pose, qn[k][0], qn[k][1], qn[k][2]);
                }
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
