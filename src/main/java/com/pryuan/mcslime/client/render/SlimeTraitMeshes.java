package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/**
 * 模組化 3D 史萊姆特徵飾件網格（art_spec_v7 / slime_models_plan.md §2.2, §3, §5）：
 * 所有飾件皆透過 surfaceAnchor 貼附於 SlimeBodyMesh 變形後的外殼表面，
 * 嚴格使用正向 CCW 繞序（避免背面 0.400× 變暗），並完整支援 Largo 雙親槽位融合與跨槽位避讓規則。
 *
 * Batch 1 實作：
 * - Tabby：尖貓耳（EARS/POINTED）＋ 6 節擺動條紋 S 尾（TAIL/LONG）
 * - Rock：7 根多面體岩刺冠（CROWN/RING）＋ 左右下側岩塊（BASE/ITEMS）
 * - Phosphor：發光球頭觸角（ANTENNAE/PAIR）＋ 半透明 9 Hz 拍動昆蟲翅（WINGS/INSECT）＋ 發光奶油黃內核（CORE/GLOW）
 * - Cotton：兩節高挑垂折兔耳（EARS/LONG）＋ 蓬鬆棉花球尾（TAIL/PUFF）
 */
public final class SlimeTraitMeshes {
    private SlimeTraitMeshes() {}

    private static final float[] LO = {-6f, 0f, -6f};
    private static final float[] HI = {6f, 12f, 6f};

    // --- 基準色盤（對應 SPECIES_TABLES.md）---
    private static final float[] TABBY_MAIN   = rgb(0xA5ACAD);
    private static final float[] TABBY_SHADOW = rgb(0x6E7578);
    private static final float[] TABBY_INNER  = rgb(0xD9C3C3);

    private static final float[] ROCK_LIGHT   = rgb(0x7B8FA8);
    private static final float[] ROCK_MAIN    = rgb(0x556170);
    private static final float[] ROCK_DARK    = rgb(0x303C55);

    private static final float[] PHOS_STEM    = rgb(0xB9BCFF);
    private static final float[] PHOS_BULB    = rgb(0xF3E2B8);
    private static final float[] PHOS_WING    = rgb(0xD2D0FF);
    private static final float[] PHOS_WING_HI = rgb(0xF0F1FF);

    private static final float[] COTTON_MAIN  = rgb(0xF6C052);
    private static final float[] COTTON_LIGHT = rgb(0xFFE6B3);
    private static final float[] COTTON_PUFF  = rgb(0xFFF2D4);

    /**
     * 依主／副種族提交所有可組合 3D 特徵飾件（自動套用 §5.2 同槽位優先序染色與 §5.3 跨槽位避讓）。
     */
    public static void submitAll(SubmitNodeCollector collector, PoseStack poseStack,
                                 SlimeSpecies primary, SlimeSpecies secondary,
                                 boolean isRadiant, boolean isNight,
                                 SlimeBodyMesh.Params shellP, float squash01,
                                 float animSec, int bodyLight, int overlay) {
        boolean isLargo = secondary != null && secondary != primary;
        boolean hasTabby    = primary == SlimeSpecies.TABBY    || secondary == SlimeSpecies.TABBY;
        boolean hasRock     = primary == SlimeSpecies.ROCK     || secondary == SlimeSpecies.ROCK;
        boolean hasPhosphor = primary == SlimeSpecies.PHOSPHOR || secondary == SlimeSpecies.PHOSPHOR;
        boolean hasCotton   = primary == SlimeSpecies.COTTON   || secondary == SlimeSpecies.COTTON;
        boolean hasHoney    = primary == SlimeSpecies.HONEY    || secondary == SlimeSpecies.HONEY;

        if (!hasTabby && !hasRock && !hasPhosphor && !hasCotton) {
            return;
        }

        // §5.3 跨槽位條件判斷
        boolean hasEars = hasCotton || hasTabby;
        boolean hasAntennae = hasPhosphor;
        boolean hasRockCrown = hasRock;
        float earExtraTilt = (hasEars && hasRockCrown) ? 10f : 0f;     // X2_EARS_RINGCROWN
        float earMinAz = (hasEars && hasAntennae) ? 40f : 0f;          // X1_EARS_ANTENNAE
        float antAz = (hasEars && hasAntennae) ? 10f : 16f;            // X1_EARS_ANTENNAE
        float wingFreq = isLargo ? 6.3f : 9.0f;                        // §5.1.6 Largo 拍頻 ×0.7

        // 1. 不透明剛體飾件（order 2，與蜂巢冠同層）
        collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                (pose, vc) -> {
                    // EARS 槽位：Cotton (LONG) 勝過 Tabby (POINTED)，敗方提供外耳染色（SHAPE_WIN_TINT_LOSE）
                    if (hasCotton) {
                        float[] earMain = hasTabby ? TABBY_MAIN : primaryMainRgb(primary, COTTON_MAIN);
                        float[] earInner = hasTabby ? TABBY_INNER : COTTON_LIGHT;
                        float az = Math.max(30f, earMinAz);
                        emitCottonEars(pose, vc, shellP, az, earExtraTilt, squash01, animSec, earMain, earInner, bodyLight, overlay);
                    } else if (hasTabby) {
                        float[] earMain = isLargo ? speciesMainRgb(primary, TABBY_MAIN) : TABBY_MAIN;
                        float az = Math.max(46f, earMinAz);
                        emitTabbyEars(pose, vc, shellP, az, earExtraTilt, earMain, TABBY_INNER, bodyLight, overlay);
                    }

                    // CROWN/RING 槽位：Rock 7 根岩刺（若同時有 Honey 蜂巢冠則套用 CROWN_CENTER_RING 外擴）
                    if (hasRock) {
                        emitRockCrown(pose, vc, shellP, hasHoney, bodyLight, overlay);
                        emitRockBaseStuds(pose, vc, shellP, bodyLight, overlay);
                    }

                    // ANTENNAE 槽位：Phosphor 細觸角桿（末端發光球在 emissive 層繪製）
                    if (hasPhosphor) {
                        emitPhosphorAntennaeStems(pose, vc, shellP, antAz, animSec, bodyLight, overlay);
                    }

                    // TAIL 槽位：Cotton 棉球 ＋ Tabby 長尾可疊加（PUFF_UNDER_LONG）
                    if (hasCotton) {
                        emitCottonPuffTail(pose, vc, shellP, bodyLight, overlay);
                    }
                    if (hasTabby) {
                        float tailH = hasCotton ? 0.34f : 0.25f; // PUFF_UNDER_LONG
                        float[] tailMain = isLargo ? speciesMainRgb(primary, TABBY_MAIN) : TABBY_MAIN;
                        float[] tailStripe = darken(tailMain, 0.64f);
                        emitTabbyTail(pose, vc, shellP, tailH, animSec, tailMain, tailStripe, bodyLight, overlay);
                    }
                });

        // 2. Phosphor 發光觸角球（FULL_BRIGHT，order 2）＋ 內核微光（order 0）
        if (hasPhosphor) {
            int glowLight = LightCoordsUtil.FULL_BRIGHT;
            collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitPhosphorAntennaeBulbs(pose, vc, shellP, antAz, animSec, glowLight, overlay));

            // 3. Phosphor 半透明雙面拍動昆蟲翅（order 3，畫在果凍外殼之後）
            final float finalWingFreq = wingFreq;
            collector.order(3).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitPhosphorWings(pose, vc, shellP, animSec, finalWingFreq, bodyLight, overlay));

            // 4. Phosphor 觸角末端與內核柔和發光（RenderTypes.eyes，日夜皆發光、夜間更耀眼）
            float coreGlowAlpha = isNight ? 0.82f : 0.48f;
            collector.order(14).submitCustomGeometry(poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> {
                        emitPhosphorCoreGlow(pose, vc, shellP, animSec, coreGlowAlpha);
                        emitPhosphorBulbHalos(pose, vc, shellP, antAz, animSec, coreGlowAlpha);
                    });
        }
    }

    /** 依種族回傳體型縮放係數（對應 SPECIES_TABLES.md：Phosphor 0.92、Cotton 0.95、Rock y×0.95）。 */
    public static float speciesScaleXZ(SlimeSpecies sp) {
        if (sp == null) return 1.0f;
        return switch (sp) {
            case PHOSPHOR -> 0.92f;
            case COTTON -> 0.95f;
            default -> 1.0f;
        };
    }

    public static float speciesScaleY(SlimeSpecies sp) {
        if (sp == null) return 1.0f;
        return switch (sp) {
            case PHOSPHOR -> 0.92f;
            case COTTON, ROCK -> 0.95f;
            default -> 1.0f;
        };
    }

    // =========================================================================
    //  1. TABBY — SR2 原作非對稱弧形貓耳（內側平直、外側圓弧延伸至身側、圓潤耳尖）＋ 條紋尾
    // =========================================================================

    private static void emitTabbyEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      float azDeg, float extraTiltDeg, float[] colMain, float[] colInner,
                                      int light, int overlay) {
        float[] colDark = darken(colMain, 0.72f);
        float[] colLight = lighten(colMain, 0.14f);
        float[] innerDark = darken(colMain, 0.58f);

        // 4 層非對稱截面輪廓 (innerX, outerX, y, halfThicknessZ)：
        // 內側邊近乎直線平斜，外側邊呈飽滿圓弧往下延伸貼入史萊姆身側，耳尖圓潤不刺眼！
        float[][] slices = {
                {-0.20f, 3.35f, -1.95f, 0.72f}, // 0: 延伸貼入身側的底座
                { 0.25f, 3.25f,  0.35f, 0.64f}, // 1: 外側飽滿圓弧中下段
                { 0.72f, 2.55f,  2.25f, 0.48f}, // 2: 圓弧收斂中上段
                { 1.18f, 1.72f,  3.55f, 0.28f}, // 3: 柔和微圓貓耳尖（寬 0.54 px，不尖銳）
        };
        float[][] innerSlices = {
                { 0.32f, 2.45f, -0.55f, 0.14f},
                { 0.58f, 2.40f,  0.75f, 0.12f},
                { 0.88f, 1.98f,  2.05f, 0.10f},
                { 1.24f, 1.56f,  2.95f, 0.08f},
        };

        for (int side : new int[]{-1, 1}) {
            // 錨點位於額頭上側，讓耳基外側順勢包覆到頭頂與側面交界
            float[] anchor = surfaceAnchor(side * Math.min(azDeg, 36f), 0.88f, shellP);
            anchor[1] -= 0.15f;

            float roll = (float) Math.toRadians(-side * (6f + extraTiltDeg));
            float pitch = (float) Math.toRadians(-6f);
            float yaw = (float) Math.toRadians(-side * 10f);
            float[][] basis = eulerBasis(yaw, pitch, roll);

            emitAsymmetricProfile(pose, vc, anchor, basis, side, 0f, slices,
                    colMain, colLight, colDark, light, overlay);
            // 內耳深灰輪廓片（微貼於 -Z 正面）
            emitAsymmetricProfile(pose, vc, anchor, basis, side, -0.56f, innerSlices,
                    innerDark, colInner, darken(innerDark, 0.80f), light, overlay);
        }
    }

    /** 依多層非對稱 (xIn, xOut, y, hz) 輪廓掃出實體貓耳，嚴格維持正向 CCW 法線。 */
    private static void emitAsymmetricProfile(PoseStack.Pose pose, VertexConsumer vc, float[] origin,
                                              float[][] basis, int side, float zBias, float[][] slices,
                                              float[] colSide, float[] colTop, float[] colBot, int light, int overlay) {
        for (int i = 0; i < slices.length - 1; i++) {
            float[] lo = slices[i];
            float[] hi = slices[i + 1];
            // 統一以 bx0 < bx1（沿 local +X 排序）確保 CCW 繞序在左右側皆完全一致！
            float b0 = Math.min(side * lo[0], side * lo[1]);
            float b1 = Math.max(side * lo[0], side * lo[1]);
            float t0 = Math.min(side * hi[0], side * hi[1]);
            float t1 = Math.max(side * hi[0], side * hi[1]);
            float y0 = lo[2], y1 = hi[2];
            float bz = lo[3], tz = hi[3];

            float[] b00 = offsetLocal(origin, basis, b0, y0, zBias - bz);
            float[] b10 = offsetLocal(origin, basis, b1, y0, zBias - bz);
            float[] b11 = offsetLocal(origin, basis, b1, y0, zBias + bz);
            float[] b01 = offsetLocal(origin, basis, b0, y0, zBias + bz);

            float[] t00 = offsetLocal(origin, basis, t0, y1, zBias - tz);
            float[] t10 = offsetLocal(origin, basis, t1, y1, zBias - tz);
            float[] t11 = offsetLocal(origin, basis, t1, y1, zBias + tz);
            float[] t01 = offsetLocal(origin, basis, t0, y1, zBias + tz);

            if (i == slices.length - 2) {
                putQuadAutoNormal(pose, vc, t00, t01, t11, t10, colTop, 1f, light, overlay);
            }
            if (i == 0) {
                putQuadAutoNormal(pose, vc, b00, b10, b11, b01, colBot, 1f, light, overlay);
            }
            putQuadAutoNormal(pose, vc, t10, b10, b00, t00, colSide, 1f, light, overlay); // -Z 前面
            putQuadAutoNormal(pose, vc, t01, b01, b11, t11, colSide, 1f, light, overlay); // +Z 後面
            putQuadAutoNormal(pose, vc, t11, b11, b10, t10, colSide, 1f, light, overlay); // +X 右面
            putQuadAutoNormal(pose, vc, t00, b00, b01, t01, colSide, 1f, light, overlay); // -X 左面
        }
    }

    private static void emitTabbyTail(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      float anchorH, float animSec, float[] colMain, float[] colStripe,
                                      int light, int overlay) {
        float[] cur = surfaceAnchor(180f, anchorH, shellP);
        cur[2] -= 0.40f; // 埋入背部確保穩固

        float wag = (float) Math.sin(animSec * 2.0 * Math.PI * 1.2) * 22f + 16f; // 微微側擺讓正面也看得到一點尾巴！
        // 6 節蓬鬆上翹條紋貓尾（加粗讓剪影更接近 SR2 原作！）
        float[] segLen = {1.70f, 1.75f, 1.70f, 1.65f, 1.55f, 1.45f};
        float[] segRad = {1.12f, 1.18f, 1.16f, 1.08f, 0.96f, 0.78f};
        float[] segPitch = {66f, 44f, 20f, -2f, -18f, -12f};

        for (int i = 0; i < segLen.length; i++) {
            float segWag = wag * (0.35f + 0.16f * i);
            float yaw = (float) Math.toRadians(segWag);
            float pitch = (float) Math.toRadians(segPitch[i]);
            float[][] basis = eulerBasis(yaw, pitch, 0f);
            float r0 = segRad[i];
            float r1 = (i + 1 < segRad.length) ? segRad[i + 1] : 0.48f;
            float[] col = (i == 1 || i == 3 || i == 5) ? colStripe : colMain;
            emitTaperedBox(pose, vc, cur, basis, r0, r0, r1, r1, segLen[i],
                    col, lighten(col, 0.14f), darken(col, 0.76f), light, overlay);
            cur = addScaled(cur, basis[1], segLen[i] - 0.22f);
        }
    }

    // =========================================================================
    //  2. ROCK — 7 根多面體岩刺冠 ＋ 左右下側岩塊
    // =========================================================================

    private static void emitRockCrown(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      boolean widenForCenterCrown, int light, int overlay) {
        // 中央主岩刺（若與 Honey 蜂巢冠融合，主岩刺微後移以禮讓額頭蜂巢）
        float[] centerAnchor = surfaceAnchor(widenForCenterCrown ? 180f : 0f, widenForCenterCrown ? 0.94f : 0.99f, shellP);
        centerAnchor[1] -= 0.75f;
        if (widenForCenterCrown) {
            centerAnchor[2] += 1.4f;
        }
        float[][] upBasis = eulerBasis((float) Math.toRadians(22f), 0f, 0f);
        emitRockSpike(pose, vc, centerAnchor, upBasis, 1.45f, 0.36f, 4.4f, light, overlay);

        // 周圍 6 根斜向多面體岩刺
        float ringH = widenForCenterCrown ? 0.86f : 0.91f;
        float[] azList = {35f, 95f, 150f, -150f, -95f, -35f};
        float[] hList  = {3.1f, 3.6f, 3.3f, 3.4f, 3.5f, 3.0f};
        float[] rList  = {1.20f, 1.30f, 1.25f, 1.25f, 1.28f, 1.18f};
        float[] tiltList = {26f, 30f, 28f, 28f, 30f, 26f};

        for (int i = 0; i < azList.length; i++) {
            float az = azList[i];
            float[] a = surfaceAnchor(az, ringH, shellP);
            float azRad = (float) Math.toRadians(az);
            float outX = (float) Math.sin(azRad);
            float outZ = (float) -Math.cos(azRad);
            a[0] -= outX * 0.55f;
            a[1] -= 0.60f;
            a[2] -= outZ * 0.55f;

            float tilt = (float) Math.toRadians(tiltList[i] + (widenForCenterCrown ? 8f : 0f));
            float[][] b = radialTiltBasis(azRad, tilt, i * 0.55f);
            emitRockSpike(pose, vc, a, b, rList[i], 0.30f, hList[i], light, overlay);
        }
    }

    private static void emitRockBaseStuds(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          int light, int overlay) {
        for (int side : new int[]{-1, 1}) {
            float az = side * 106f;
            float[] a = surfaceAnchor(az, 0.16f, shellP);
            float azRad = (float) Math.toRadians(az);
            a[0] -= (float) Math.sin(azRad) * 0.65f;
            a[2] += (float) Math.cos(azRad) * 0.65f;
            float[][] b = radialTiltBasis(azRad, (float) Math.toRadians(68f), side * 0.35f);
            emitRockSpike(pose, vc, a, b, 1.15f, 0.55f, 2.15f, light, overlay);
        }
    }

    private static void emitRockSpike(PoseStack.Pose pose, VertexConsumer vc, float[] origin, float[][] basis,
                                      float baseR, float tipR, float height, int light, int overlay) {
        emitTaperedBox(pose, vc, origin, basis, baseR, baseR, tipR, tipR, height,
                ROCK_MAIN, ROCK_LIGHT, ROCK_DARK, light, overlay);
    }

    // =========================================================================
    //  3. PHOSPHOR — 球頭觸角 ＋ 雙面半透明昆蟲翅 ＋ 螢火蟲自發光核心與光暈
    // =========================================================================

    private static float[][] phosphorAntennaTip(int side, float azDeg, float animSec, SlimeBodyMesh.Params shellP) {
        float[] base = surfaceAnchor(side * azDeg, 0.94f, shellP);
        base[1] -= 0.35f;
        float sway = (float) Math.sin(animSec * 3.1 + side * 0.8) * 5f;
        float[][] pts = new float[5][3];
        pts[0] = base;
        float[] cur = base;
        float[] pitchSteps = {-18f, -34f, -52f, -68f}; // 優雅前彎
        float[] rollSteps  = {12f, 18f, 22f, 26f};     // 向外展開成 V 字
        float segL = 1.05f;
        for (int i = 0; i < 4; i++) {
            float[][] b = eulerBasis(0f, (float) Math.toRadians(pitchSteps[i] + sway * 0.35f),
                    (float) Math.toRadians(-side * (rollSteps[i] + sway * 0.25f)));
            cur = addScaled(cur, b[1], segL);
            pts[i + 1] = cur;
        }
        return pts;
    }

    private static void emitPhosphorAntennaeStems(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                  float azDeg, float animSec, int light, int overlay) {
        float[] stemLight = lighten(PHOS_STEM, 0.14f);
        float[] stemDark  = darken(PHOS_STEM, 0.78f);
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            for (int i = 0; i < 4; i++) {
                float[][] b = segmentBasis(pts[i], pts[i + 1]);
                float len = dist(pts[i], pts[i + 1]);
                emitTaperedBox(pose, vc, pts[i], b, 0.26f, 0.26f, 0.22f, 0.22f, len + 0.08f,
                        PHOS_STEM, stemLight, stemDark, light, overlay);
            }
        }
    }

    private static void emitPhosphorAntennaeBulbs(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                  float azDeg, float animSec, int glowLight, int overlay) {
        float[] bulbTop = lighten(PHOS_BULB, 0.35f);
        float[] bulbMid = lighten(PHOS_BULB, 0.18f);
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            float[] tip = pts[4];
            float[][] b = eulerBasis(0f, 0f, 0f);
            float[] origin = {tip[0], tip[1] - 0.76f, tip[2]};
            // 兩階倒角高亮度螢火球（直徑 1.55 px，FULL_BRIGHT）
            emitTaperedBox(pose, vc, origin, b, 0.60f, 0.60f, 0.78f, 0.78f, 0.76f,
                    bulbMid, bulbTop, PHOS_BULB, glowLight, overlay);
            emitTaperedBox(pose, vc, new float[]{tip[0], tip[1], tip[2]}, b, 0.78f, 0.78f, 0.56f, 0.56f, 0.76f,
                    bulbMid, bulbTop, PHOS_BULB, glowLight, overlay);
        }
    }

    /** 磷光史萊姆胸口發光奶油黃核心（RenderTypes.eyes 加法柔光，日夜可見，隨呼吸脈動）。 */
    private static void emitPhosphorCoreGlow(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                             float animSec, float alpha) {
        float[] centerBase = {0f, 5.2f, 0f};
        float[] center = new float[3];
        SlimeBodyMesh.deform(centerBase, shellP, center);
        float pulse = 0.90f + 0.14f * (float) Math.sin(animSec * Math.PI * 1.4);
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[][] b = eulerBasis(0f, 0f, 0f);
        float[] glowCol = {1.0f, 0.93f, 0.68f}; // 暖螢火奶油金

        // 內層亮核（半徑 3.4 px）
        float rIn = 3.35f * pulse;
        emitTranslucentBox(pose, vc, new float[]{center[0], center[1] - rIn, center[2]}, b,
                rIn * 0.74f, rIn * 0.74f, rIn, rIn, rIn, glowCol, alpha * 0.72f, full);
        emitTranslucentBox(pose, vc, center, b,
                rIn, rIn, rIn * 0.74f, rIn * 0.74f, rIn, glowCol, alpha * 0.72f, full);

        // 外層柔暈（半徑 4.6 px）
        float rOut = 4.65f * pulse;
        emitTranslucentBox(pose, vc, new float[]{center[0], center[1] - rOut, center[2]}, b,
                rOut * 0.72f, rOut * 0.72f, rOut, rOut, rOut, PHOS_BULB, alpha * 0.34f, full);
        emitTranslucentBox(pose, vc, center, b,
                rOut, rOut, rOut * 0.72f, rOut * 0.72f, rOut, PHOS_BULB, alpha * 0.34f, full);
    }

    private static void emitPhosphorBulbHalos(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float azDeg, float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] glowCol = {1.0f, 0.94f, 0.72f};
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            float[] tip = pts[4];
            float r = 1.45f;
            float[][] b = eulerBasis(0f, 0f, 0f);
            emitTranslucentBox(pose, vc, new float[]{tip[0], tip[1] - r, tip[2]}, b,
                    r * 0.75f, r * 0.75f, r, r, r, glowCol, alpha * 0.75f, full);
            emitTranslucentBox(pose, vc, tip, b,
                    r, r, r * 0.75f, r * 0.75f, r, glowCol, alpha * 0.75f, full);
        }
    }

    private static void emitPhosphorWings(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float freqHz, int light, int overlay) {
        float flap = (float) Math.sin(animSec * 2.0 * Math.PI * freqHz) * 34f;
        int wingLight = LightCoordsUtil.lightCoordsWithEmission(light, 11);

        for (int side : new int[]{-1, 1}) {
            float[] root = surfaceAnchor(side * 108f, 0.72f, shellP);
            // 往後外伸展並高速拍動
            float yaw = (float) Math.toRadians(side * (24f + flap * 0.50f));
            float roll = (float) Math.toRadians(-side * (18f + flap * 0.60f));
            float[][] b = eulerBasis(yaw, (float) Math.toRadians(10f), roll);

            // 以雙段六邊橢圓片呈現昆蟲翅（長 6.0、寬 3.5）
            float sx = side;
            float[] p0 = root;
            float[] pTopMid = offsetLocal(root, b, sx * 2.8f,  1.80f, 0.25f);
            float[] pTipTop = offsetLocal(root, b, sx * 5.8f,  1.25f, 0.45f);
            float[] pTipBot = offsetLocal(root, b, sx * 6.0f, -0.60f, 0.45f);
            float[] pBotMid = offsetLocal(root, b, sx * 2.7f, -1.65f, 0.25f);

            // 雙面半透明主翼膜（alpha 0.58）
            emitDoubleQuad(pose, vc, p0, pTopMid, pTipTop, pBotMid, PHOS_WING, 0.58f, wingLight, overlay);
            emitDoubleQuad(pose, vc, pTopMid, pTipTop, pTipBot, pBotMid, PHOS_WING_HI, 0.52f, wingLight, overlay);
        }
    }

    // =========================================================================
    //  4. COTTON — 兩節高挑靠近立耳 ＋ 雙側奶油鬍鬚 ＋ 圓滾滾棉花球尾
    // =========================================================================

    private static void emitCottonEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       float azDeg, float extraTiltDeg, float squash01, float animSec,
                                       float[] colMain, float[] colInner, int light, int overlay) {
        float[] colLight = lighten(colMain, 0.14f);
        float[] colDark  = darken(colMain, 0.80f);
        float bounceBend = squash01 * 10f + (float) Math.sin(animSec * 2.6) * 2.5f;

        // 純 Cotton 雙耳緊靠頭頂中央（±24°, h=0.94）；若與 Phosphor 觸角混種則微外移至 ±34° 留出觸角空間
        boolean hasWideReq = azDeg > 32f;
        float earAz = hasWideReq ? 34f : 24f;
        float earH  = hasWideReq ? 0.91f : 0.94f;

        for (int side : new int[]{-1, 1}) {
            float[] anchor = surfaceAnchor(side * earAz, earH, shellP);
            anchor[1] -= 0.45f;

            // 下段直立兔耳僅微外張 8°（對照 cotton_slime_sr2.png 優雅併立感！）
            float roll1 = (float) Math.toRadians(-side * (8f + extraTiltDeg * 0.7f));
            float pitch1 = (float) Math.toRadians(4f + bounceBend * 0.30f);
            float[][] b1 = eulerBasis((float) Math.toRadians(-side * 5f), pitch1, roll1);
            emitTaperedBox(pose, vc, anchor, b1, 1.18f, 0.56f, 1.12f, 0.52f, 4.30f,
                    colMain, colLight, colDark, light, overlay);

            // 內耳奶油淺色帶（貼在 -Z 正面）
            float[] in1 = addScaled(addScaled(anchor, b1[1], 0.55f), b1[2], -0.48f);
            emitTaperedBox(pose, vc, in1, b1, 0.66f, 0.12f, 0.58f, 0.10f, 3.45f,
                    colInner, lighten(colInner, 0.08f), darken(colInner, 0.90f), light, overlay);

            // 上段圓潤兔耳尖（僅微外彎 13°，呈現圓滑可愛的兔耳弧度）
            float[] joint = addScaled(anchor, b1[1], 4.18f);
            float roll2 = (float) Math.toRadians(-side * (13f + extraTiltDeg * 0.7f));
            float pitch2 = (float) Math.toRadians(12f + bounceBend * 0.60f);
            float[][] b2 = eulerBasis((float) Math.toRadians(-side * 6f), pitch2, roll2);
            emitTaperedBox(pose, vc, joint, b2, 1.10f, 0.50f, 0.64f, 0.34f, 2.95f,
                    colMain, colLight, colDark, light, overlay);

            float[] in2 = addScaled(addScaled(joint, b2[1], 0.12f), b2[2], -0.42f);
            emitTaperedBox(pose, vc, in2, b2, 0.54f, 0.10f, 0.28f, 0.08f, 2.10f,
                    colInner, lighten(colInner, 0.08f), darken(colInner, 0.90f), light, overlay);

            // 臉頰兩側可愛的奶油兔鬚（對照 cotton_slime_sr2.png 每側 2 根微外張）
            float[] cheekTop = surfaceAnchor(side * 68f, 0.48f, shellP);
            float[][] w1 = eulerBasis(0f, 0f, (float) Math.toRadians(-side * 82f));
            emitTaperedBox(pose, vc, cheekTop, w1, 0.28f, 0.22f, 0.18f, 0.16f, 2.15f,
                    colInner, lighten(colInner, 0.10f), colMain, light, overlay);

            float[] cheekBot = surfaceAnchor(side * 72f, 0.35f, shellP);
            float[][] w2 = eulerBasis(0f, 0f, (float) Math.toRadians(-side * 102f));
            emitTaperedBox(pose, vc, cheekBot, w2, 0.26f, 0.20f, 0.16f, 0.14f, 1.90f,
                    colInner, lighten(colInner, 0.10f), colMain, light, overlay);
        }
    }

    private static void emitCottonPuffTail(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                           int light, int overlay) {
        float[] anchor = surfaceAnchor(180f, 0.26f, shellP);
        // 圓滾滾的蓬鬆小圓球棉花尾（直徑 4.0 px，突出於背後清晰可見）
        float[] center = {anchor[0], anchor[1] + 0.35f, anchor[2] + 1.45f};
        float[][] b = eulerBasis(0f, 0f, 0f);
        float[] topCol = lighten(COTTON_PUFF, 0.08f);
        float[] botCol = darken(COTTON_PUFF, 0.88f);

        emitTaperedBox(pose, vc, new float[]{center[0], center[1] - 1.95f, center[2]}, b,
                1.35f, 1.30f, 1.98f, 1.94f, 1.95f, COTTON_PUFF, topCol, botCol, light, overlay);
        emitTaperedBox(pose, vc, center, b,
                1.98f, 1.94f, 1.32f, 1.28f, 1.95f, COTTON_PUFF, topCol, botCol, light, overlay);
    }

    // =========================================================================
    //  共用表面錨點與嚴格正向 CCW 幾何工具
    // =========================================================================

    /**
     * 依 (方位°, h) 計算貼附於變形果凍外殼上的即時表面座標：
     * azimuthDeg = 0° 為正前方 (-Z)，+90° 為 +X，180° 為正後方 (+Z)；h ∈ [0, 1]。
     */
    static float[] surfaceAnchor(float azimuthDeg, float h, SlimeBodyMesh.Params shellP) {
        double rad = Math.toRadians(azimuthDeg);
        float dx = (float) Math.sin(rad);
        float dz = (float) -Math.cos(rad);
        float m = Math.max(Math.abs(dx), Math.abs(dz));
        float px, py, pz;
        if (h >= 0.99f) {
            px = 0f;
            py = 12f;
            pz = 0f;
        } else if (h > 0.85f) {
            float t = (1f - h) / 0.15f; // 0 在正頂，1 在 r=6
            px = (m > 1e-5f ? dx / m : 0f) * 6f * t;
            py = 12f;
            pz = (m > 1e-5f ? dz / m : 0f) * 6f * t;
        } else {
            px = (m > 1e-5f ? dx / m : 0f) * 6f;
            py = h * 12f;
            pz = (m > 1e-5f ? dz / m : 0f) * 6f;
        }
        float[] base = new float[3];
        float[] out = new float[3];
        SlimeBodyMesh.roundPoint(px, py, pz, LO, HI, SlimeBodyMesh.RADII_SHELL, base);
        SlimeBodyMesh.deform(base, shellP, out);
        return out;
    }

    /**
     * 繪製嚴格正向 CCW 繞序的漸縮盒（origin 在底面中心，沿 basis[1] 延伸 length）。
     * 所有 6 個面之 (v1 - v0) × (v2 - v0) 皆指向盒外，確保 MC 26.3 著色器正確受光不變黑。
     */
    private static void emitTaperedBox(PoseStack.Pose pose, VertexConsumer vc, float[] origin, float[][] basis,
                                       float bx, float bz, float tx, float tz, float length,
                                       float[] colSide, float[] colTop, float[] colBot, int light, int overlay) {
        float[] b00 = offsetLocal(origin, basis, -bx, 0f, -bz);
        float[] b10 = offsetLocal(origin, basis,  bx, 0f, -bz);
        float[] b11 = offsetLocal(origin, basis,  bx, 0f,  bz);
        float[] b01 = offsetLocal(origin, basis, -bx, 0f,  bz);

        float[] t00 = offsetLocal(origin, basis, -tx, length, -tz);
        float[] t10 = offsetLocal(origin, basis,  tx, length, -tz);
        float[] t11 = offsetLocal(origin, basis,  tx, length,  tz);
        float[] t01 = offsetLocal(origin, basis, -tx, length,  tz);

        // 6 個面：自動以幾何外積驗證 CCW 並計算精確面法線
        putQuadAutoNormal(pose, vc, t00, t01, t11, t10, colTop, 1f, light, overlay);   // +Y 頂面
        putQuadAutoNormal(pose, vc, b00, b10, b11, b01, colBot, 1f, light, overlay);   // -Y 底面
        putQuadAutoNormal(pose, vc, t10, b10, b00, t00, colSide, 1f, light, overlay);  // -Z 前面
        putQuadAutoNormal(pose, vc, t01, b01, b11, t11, colSide, 1f, light, overlay);  // +Z 後面
        putQuadAutoNormal(pose, vc, t11, b11, b10, t10, colSide, 1f, light, overlay);  // +X 右面
        putQuadAutoNormal(pose, vc, t00, b00, b01, t01, colSide, 1f, light, overlay);  // -X 左面
    }

    private static void emitTranslucentBox(PoseStack.Pose pose, VertexConsumer vc, float[] origin, float[][] basis,
                                           float bx, float bz, float tx, float tz, float length,
                                           float[] col, float alpha, int light) {
        float[] b00 = offsetLocal(origin, basis, -bx, 0f, -bz);
        float[] b10 = offsetLocal(origin, basis,  bx, 0f, -bz);
        float[] b11 = offsetLocal(origin, basis,  bx, 0f,  bz);
        float[] b01 = offsetLocal(origin, basis, -bx, 0f,  bz);

        float[] t00 = offsetLocal(origin, basis, -tx, length, -tz);
        float[] t10 = offsetLocal(origin, basis,  tx, length, -tz);
        float[] t11 = offsetLocal(origin, basis,  tx, length,  tz);
        float[] t01 = offsetLocal(origin, basis, -tx, length,  tz);

        putQuadAutoNormal(pose, vc, t00, t01, t11, t10, col, alpha, light, OverlayTexture.NO_OVERLAY);
        putQuadAutoNormal(pose, vc, b00, b10, b11, b01, col, alpha, light, OverlayTexture.NO_OVERLAY);
        putQuadAutoNormal(pose, vc, t10, b10, b00, t00, col, alpha, light, OverlayTexture.NO_OVERLAY);
        putQuadAutoNormal(pose, vc, t01, b01, b11, t11, col, alpha, light, OverlayTexture.NO_OVERLAY);
        putQuadAutoNormal(pose, vc, t11, b11, b10, t10, col, alpha, light, OverlayTexture.NO_OVERLAY);
        putQuadAutoNormal(pose, vc, t00, b00, b01, t01, col, alpha, light, OverlayTexture.NO_OVERLAY);
    }

    private static void emitDoubleQuad(PoseStack.Pose pose, VertexConsumer vc,
                                       float[] a, float[] b, float[] c, float[] d,
                                       float[] col, float alpha, int light, int overlay) {
        putQuadAutoNormal(pose, vc, a, b, c, d, col, alpha, light, overlay);
        putQuadAutoNormal(pose, vc, d, c, b, a, col, alpha, light, overlay);
    }

    private static void putQuadAutoNormal(PoseStack.Pose pose, VertexConsumer vc,
                                          float[] a, float[] b, float[] c, float[] d,
                                          float[] rgb, float alpha, int light, int overlay) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float[] n = SlimeBodyMesh.norm(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        float[][] pts = {a, b, c, d};
        for (float[] p : pts) {
            vc.addVertex(pose, p[0], p[1], p[2])
              .setColor(rgb[0], rgb[1], rgb[2], alpha)
              .setUv(0.5f, 0.5f)
              .setOverlay(overlay)
              .setLight(light)
              .setNormal(pose, n[0], n[1], n[2]);
        }
    }

    // --- 局部座標基底工具（右手系：rx × ry = rz）---

    private static float[][] eulerBasis(float yawY, float pitchX, float rollZ) {
        float cy = (float) Math.cos(yawY), sy = (float) Math.sin(yawY);
        float cp = (float) Math.cos(pitchX), sp = (float) Math.sin(pitchX);
        float cr = (float) Math.cos(rollZ), sr = (float) Math.sin(rollZ);

        // R = Ry(yaw) * Rx(pitch) * Rz(roll)
        float[] rx = {cy * cr + sy * sp * sr, cp * sr, -sy * cr + cy * sp * sr};
        float[] ry = {-cy * sr + sy * sp * cr, cp * cr, sy * sr + cy * sp * cr};
        float[] rz = {sy * cp, -sp, cy * cp};
        return new float[][]{rx, ry, rz};
    }

    /** 建立「+Y 朝向 (sin(az)*sin(tilt), cos(tilt), -cos(az)*sin(tilt))」並繞軸自轉 spin 的右手基底。 */
    private static float[][] radialTiltBasis(float azRad, float tiltRad, float spinRad) {
        float st = (float) Math.sin(tiltRad), ct = (float) Math.cos(tiltRad);
        float[] ry = SlimeBodyMesh.norm((float) Math.sin(azRad) * st, ct, (float) -Math.cos(azRad) * st);
        float[] ref = Math.abs(ry[1]) < 0.92f ? new float[]{0f, 1f, 0f} : new float[]{1f, 0f, 0f};
        float[] rx0 = SlimeBodyMesh.norm(
                ry[1] * ref[2] - ry[2] * ref[1],
                ry[2] * ref[0] - ry[0] * ref[2],
                ry[0] * ref[1] - ry[1] * ref[0]);
        float[] rz0 = SlimeBodyMesh.norm(
                rx0[1] * ry[2] - rx0[2] * ry[1],
                rx0[2] * ry[0] - rx0[0] * ry[2],
                rx0[0] * ry[1] - rx0[1] * ry[0]);
        float cs = (float) Math.cos(spinRad), ss = (float) Math.sin(spinRad);
        float[] rx = {rx0[0] * cs + rz0[0] * ss, rx0[1] * cs + rz0[1] * ss, rx0[2] * cs + rz0[2] * ss};
        float[] rz = {-rx0[0] * ss + rz0[0] * cs, -rx0[1] * ss + rz0[1] * cs, -rx0[2] * ss + rz0[2] * cs};
        return new float[][]{rx, ry, rz};
    }

    private static float[][] segmentBasis(float[] a, float[] b) {
        float[] ry = SlimeBodyMesh.norm(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        float[] ref = Math.abs(ry[1]) < 0.92f ? new float[]{0f, 1f, 0f} : new float[]{1f, 0f, 0f};
        float[] rx = SlimeBodyMesh.norm(
                ry[1] * ref[2] - ry[2] * ref[1],
                ry[2] * ref[0] - ry[0] * ref[2],
                ry[0] * ref[1] - ry[1] * ref[0]);
        float[] rz = SlimeBodyMesh.norm(
                rx[1] * ry[2] - rx[2] * ry[1],
                rx[2] * ry[0] - rx[0] * ry[2],
                rx[0] * ry[1] - rx[1] * ry[0]);
        return new float[][]{rx, ry, rz};
    }

    private static float[] offsetLocal(float[] origin, float[][] basis, float lx, float ly, float lz) {
        return new float[]{
                origin[0] + basis[0][0] * lx + basis[1][0] * ly + basis[2][0] * lz,
                origin[1] + basis[0][1] * lx + basis[1][1] * ly + basis[2][1] * lz,
                origin[2] + basis[0][2] * lx + basis[1][2] * ly + basis[2][2] * lz
        };
    }

    private static float[] addScaled(float[] a, float[] v, float s) {
        return new float[]{a[0] + v[0] * s, a[1] + v[1] * s, a[2] + v[2] * s};
    }

    private static float dist(float[] a, float[] b) {
        float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float[] primaryMainRgb(SlimeSpecies sp, float[] fallback) {
        return speciesMainRgb(sp, fallback);
    }

    private static float[] speciesMainRgb(SlimeSpecies sp, float[] fallback) {
        if (sp == null) return fallback;
        return switch (sp) {
            case PINK -> rgb(0xFF4F8E);
            case HONEY -> rgb(0xF6A828);
            case PUDDLE -> rgb(0x48B8F4);
            case TABBY -> TABBY_MAIN;
            case ROCK -> rgb(0x2F5CCD);
            case PHOSPHOR -> rgb(0x5D62EB);
            case COTTON -> COTTON_MAIN;
        };
    }

    private static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f};
    }

    private static float[] darken(float[] c, float f) {
        return new float[]{c[0] * f, c[1] * f, c[2] * f};
    }

    private static float[] lighten(float[] c, float t) {
        return new float[]{c[0] + (1f - c[0]) * t, c[1] + (1f - c[1]) * t, c[2] + (1f - c[2]) * t};
    }
}
