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

    // SR2 iconSlimeRock 岩塊：暗面 #556170（V0.44）、亮面 #7789A2（V0.64）；舊的 8AA2BE 在實拍比 SR2 亮約 0.3，岩冠看起來像淺色薄片

    private static final float[] PHOS_STEM    = rgb(0xB9BCFF);
    private static final float[] PHOS_BULB    = rgb(0xF3E2B8);
    private static final float[] PHOS_WING    = rgb(0xD2D0FF);
    private static final float[] PHOS_WING_HI = rgb(0xF0F1FF);

    private static final float[] COTTON_MAIN   = rgb(0xFAD98E);   // 明亮暖奶油金（對照 cotton_slime_sr2.png 耳朵比身體亮一階）
    private static final float[] COTTON_LIGHT  = rgb(0xFFEDC2);
    private static final float[] COTTON_PUFF   = rgb(0xFFF7E2);

    // Batch 2 基準色盤
    private static final float[] ANGLER_FIN    = rgb(0x204EB2);
    private static final float[] ANGLER_FIN_DK = rgb(0x16347A);
    private static final float[] ANGLER_STEM   = rgb(0x56D6FF);
    private static final float[] ANGLER_LURE   = rgb(0xFFA82C);
    private static final float[] ANGLER_CORE   = rgb(0xFFF8D6);

    private static final float[] BATTY_MAIN    = rgb(0x5F19BF);
    private static final float[] BATTY_INNER   = rgb(0x38106C);
    private static final float[] BATTY_WING    = rgb(0x461294);
    private static final float[] BATTY_BONE    = rgb(0x260958);

    private static final float[] FLUT_VEIN     = rgb(0x2D2542);
    private static final float[] FLUT_OUTER    = rgb(0xF65224);
    private static final float[] FLUT_INNER    = rgb(0xFFC24C);

    private static final float[] RING_MAIN     = rgb(0x734C37);   // SR2 ringtail 圖示：身體 #734C37、環紋／眼罩 #4A3123、口鼻 #BD8F6B
    private static final float[] RING_TAN      = rgb(0xBD8F6B);
    private static final float[] RING_DARK     = rgb(0x4A3123);
    // SR2 alb_ringtail_statue：淡紫灰石像（#A89DA7）、亮面 #B8A9B1、刻線 #7E7C93
    private static final float[] RT_STONE      = rgb(0xA89DA7);
    private static final float[] RT_STONE_LT   = rgb(0xB8A9B1);
    private static final float[] RT_STONE_DK   = rgb(0x8A8497);
    /** Ringtail 耳朵和尾巴的手繪貼圖（64×32：左半尾巴、右上耳朵正面／背面；paint_ringtail_3d.py 畫）。 */
    private static final net.minecraft.resources.Identifier TAB_PARTS_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/tabby_parts.png");
    private static final net.minecraft.resources.Identifier ROCK_PARTS_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/rock_parts.png");
    private static final net.minecraft.resources.Identifier ROCK_PARTS_STONE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/rock_parts_stone.png");
    private static final net.minecraft.resources.Identifier TAB_PARTS_RADIANT_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/tabby_parts_radiant.png");
    private static final net.minecraft.resources.Identifier RT_PARTS_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/ringtail_parts.png");
    private static final net.minecraft.resources.Identifier RT_PARTS_STONE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/ringtail_parts_stone.png");
    private static final float[] WHITE_RGB = {1f, 1f, 1f};

    // Batch 3 基準色盤
    private static final float[] BOOM_CRACK    = rgb(0xFFDF5C);
    private static final float[] BOOM_CORE     = rgb(0xFF9830);
    private static final float[] RAD_AURA      = rgb(0x5AFF9C);
    private static final float[] RAD_LIME      = rgb(0x9CFF2E);
    private static final float[] CRYS_TOP      = rgb(0x5AE6FF);
    private static final float[] CRYS_DEEP     = rgb(0x1672D0);
    private static final float[] CRYS_GLINT    = rgb(0xFFA038);
    private static final float[] HUNT_MAIN     = rgb(0x946459);
    private static final float[] HUNT_MASK     = rgb(0x2C2238);   // SR2 眼罩深藍紫（#281D33 一帶）
    private static final float[] HUNT_DARK     = rgb(0x1E1829);

    // Batch 4 基準色盤
    private static final float[] FIRE_RED      = rgb(0xF61E21);
    private static final float[] FIRE_ORANGE   = rgb(0xF7780D);
    private static final float[] FIRE_GOLD     = rgb(0xFDD059);
    private static final float[] QUANTUM_GOLD  = rgb(0xEAC41C);
    private static final float[] QUANTUM_GHOST = rgb(0xFFF772);
    private static final float[] DERV_RING_LT  = rgb(0xBBA3D8);
    private static final float[] DERV_RING_MD  = rgb(0x965CA5);   // 審核 v4「環太深」：SR2 圖示外圈 (145,89,159)
    /** 靠身體的波浪帶：SR2 圖示是淡灰紫 (156,152,184)～(140,134,171)，比外圈亮。 */
    private static final float[] DERV_BAND = rgb(0x9A96B6);
    private static final float[] DERV_RING_DK  = rgb(0x6F4C94);
    private static final float[] TANG_LEAF     = rgb(0x358752);
    private static final float[] TANG_LEAF_LT  = rgb(0x1ADA83);
    private static final float[] TANG_PETAL    = rgb(0xF3C635);
    private static final float[] TANG_PETAL_LT = rgb(0xEBE469);
    // Tangle bud (from the SR2 screenshots): peach-orange pointed petals, green ringed stalk, yellow-green bud
    private static final float[] TANG_PETAL_OR    = rgb(0xE8A062);
    private static final float[] TANG_PETAL_OR_LT = rgb(0xF4BE82);
    private static final float[] TANG_PETAL_OR_DK = rgb(0xB8693A);
    private static final float[] TANG_STALK       = rgb(0x4E9A4A);
    private static final float[] TANG_BUD         = rgb(0xB5D44E);
    private static final float[] TANG_BUD_LT      = rgb(0xDDF07A);
    private static final float[] SABER_TAN     = rgb(0xD2A26D);
    private static final float[] SABER_BROW    = rgb(0x9C6F44);
    private static final float[] SABER_TUSK    = rgb(0xFACBA1);   // SR2 圖示的劍齒是淺棕奶油色 (225,183,145)，H28 S0.36，不是白色
    private static final float[] SABER_TUSK_DK = rgb(0xDEA878);
    private static final float[] YOLKY_WHITE   = rgb(0xFFFAEE);   // 蛋白頂面：接近白、微暖（不用純白）
    private static final float[] YOLKY_CREAM   = rgb(0xE9DFCF);   // 蛋白外緣、底面：暖灰陰影
    private static final float[] YOLKY_CORE    = rgb(0xFFE680);
    private static final float[] TWIN_RED      = rgb(0xFF7CA8);
    private static final net.minecraft.resources.Identifier SLOOMBER_CLOUD_TEX =
            com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/sloomber_cloud.png");
    // 審核 P1「雲太深 V0.65；SR2 淡藍紫約 V0.95」→ 三個雲色都提亮
    private static final float[] SLOOM_CLOUD   = rgb(0xF0E8FF);
    private static final float[] SLOOM_LAV     = rgb(0xD2C8FA);
    private static final float[] SLOOM_BLUE    = rgb(0x99B5FF);
    private static final float[] SLOOM_PINK    = rgb(0xF8CCFC);

    /**
     * 依主／副種族提交所有可組合 3D 特徵飾件（自動套用 §5.2 同槽位優先序染色與 §5.3 跨槽位避讓）。
     */
    /** Set by the renderer right before {@link #submitAll}: the Fire slime's flame is doused (render thread only). */
    public static boolean nextFireOut = false;
    /** Tangle pod of the slime about to be drawn (0 = none, 1 fruit, 2 veggie, 3 meat). */
    public static int nextTangleBud = 0;
    /** Twin 粉↔藍變色進度（0 粉、1 藍，和身體的淡入淡出同一個值）：兩顆衛星球跟著換色。 */
    public static float nextTwinBlend = 0.0F;
    /** 0..1 stone coat of the Ringtail about to be drawn (render thread only): its ears and tail turn to stone with its body. */
    public static float nextStoneCoat = 0.0F;
    /** Set right before {@link #submitAll} to draw the traits as a carved stone statue (render thread only): 1 = all stone. */
    public static float nextStatue = 0.0F;
    /** 身體的體型（由 SlimeBodyRenderer 設定；目前只有 Hunter 的耳朵、尾巴跟著球形身體掛）。 */
    public static SlimeBodyMesh.Shape nextBodyShape = SlimeBodyMesh.Shape.STANDARD;
    /** 身體座標裡指向鏡頭的單位向量（MosaicGlass.toCamLocal；由渲染器在 submitAll 前設定，用完清掉）。Hyper 火焰要面向鏡頭。 */
    public static float[] nextCamLocal = null;
    /** 鏡頭到身體中心的距離（身體像素；0 = 不知道）。Hyper 光環的透視修正用。 */
    public static float nextCamDistPx = 0.0F;
    /** 從哪裡看這隻史萊姆（SlimeBodyRenderer 在 submitAll 前設定，用完還原）：不透明飾件背對鏡頭的面可以不送。沒設定＝全送。 */
    static SlimeBodyRenderer.View nextView = SlimeBodyRenderer.View.UNKNOWN;
    /** 光輝版的換色表，{@link #submitAll} 送飾件時用；null＝顏色照舊（普通版，和還沒有光輝色的種類）。 */
    private static RadiantColors radiantColors = null;
    private static final float[] STONE_MAIN = rgb(0x787A7E), STONE_LIGHT = rgb(0x909296), STONE_DARK = rgb(0x5D5F64);

    public static void submitAll(SubmitNodeCollector collector, PoseStack poseStack,
                                 SlimeSpecies primary, SlimeSpecies secondary,
                                 boolean isRadiant, boolean isNight,
                                 SlimeBodyMesh.Params shellP, float squash01,
                                 float animSec, int bodyLight, int overlay) {
        submitAll(collector, poseStack, primary, secondary, isRadiant, isNight, shellP, squash01, animSec, bodyLight, overlay, null);
    }

    /** 物種的嘴做成有厚度的薄片（Saber 稍微突出、Hunter W 形薄片），貼在捏出來的口吻上。 */
    /** Hunter 的 W 嘴做成薄片（只疊嘴線，張嘴的實心口腔不疊，避免半透明邊緣疊出毛邊）。Saber 的口吻已從模型捏出，嘴不疊層。 */
    public static boolean hasHunterSheetMouth(SlimeSpecies primary, SlimeSpecies secondary) {
        boolean saber = primary == SlimeSpecies.SABER || secondary == SlimeSpecies.SABER;
        return !saber && (primary == SlimeSpecies.HUNTER || secondary == SlimeSpecies.HUNTER);
    }

    public static boolean hasModelMouth(SlimeSpecies primary, SlimeSpecies secondary) {
        return primary == SlimeSpecies.SABER || secondary == SlimeSpecies.SABER
                || primary == SlimeSpecies.HUNTER || secondary == SlimeSpecies.HUNTER;
    }

    public static void submitAll(SubmitNodeCollector collector, PoseStack poseStack,
                                 SlimeSpecies primaryIn, SlimeSpecies secondaryIn,
                                 boolean isRadiant, boolean isNight,
                                 SlimeBodyMesh.Params shellP, float squash01,
                                 float animSec, int bodyLight, int overlay, SlimeFace.FaceParams faceIn) {
        // Saber Largo（使用者：直接用 Saber 的模型，顏色用另一隻的）：Largo 特徵的配色都跟「主種族」走，
        // Saber 當主種族時就把另一隻當主，配色才會用另一隻的（身體形狀由 SlimeBodyRenderer 固定成 Saber）
        final boolean saberSwap = primaryIn == SlimeSpecies.SABER && secondaryIn != null && secondaryIn != primaryIn;
        final SlimeSpecies primary = saberSwap ? secondaryIn : primaryIn;
        final SlimeSpecies secondary = saberSwap ? primaryIn : secondaryIn;
        final SlimeFace.FaceParams face = faceIn != null ? faceIn : SlimeFace.Expr.NEUTRAL.params;
        final boolean fireOut = nextFireOut;
        nextFireOut = false;
        final int tangleBud = nextTangleBud;
        nextTangleBud = 0;
        final float twinBlend = nextTwinBlend;
        nextTwinBlend = 0.0F;
        final float stone = Math.min(1.0F, nextStoneCoat * nextStoneCoat * 1.15F);   // same curve as the body's stone coat
        nextStoneCoat = 0.0F;
        final float statue = nextStatue;
        nextStatue = 0.0F;
        final SlimeBodyMesh.Shape huntShape = nextBodyShape == SlimeBodyMesh.Shape.HUNTER ? SlimeBodyMesh.Shape.HUNTER : SlimeBodyMesh.Shape.STANDARD;
        nextBodyShape = SlimeBodyMesh.Shape.STANDARD;
        final float[] camLocal = nextCamLocal;
        nextCamLocal = null;
        final float camDistPx = nextCamDistPx;
        nextCamDistPx = 0.0F;
        final SlimeBodyRenderer.View view = nextView;
        nextView = SlimeBodyRenderer.View.UNKNOWN;
        boolean isLargo = secondary != null && secondary != primary;
        boolean hasTabby    = primary == SlimeSpecies.TABBY    || secondary == SlimeSpecies.TABBY;
        boolean hasRock     = primary == SlimeSpecies.ROCK     || secondary == SlimeSpecies.ROCK;
        boolean hasPhosphor = primary == SlimeSpecies.PHOSPHOR || secondary == SlimeSpecies.PHOSPHOR;
        boolean hasCotton   = primary == SlimeSpecies.COTTON   || secondary == SlimeSpecies.COTTON;
        boolean hasHoney    = primary == SlimeSpecies.HONEY    || secondary == SlimeSpecies.HONEY;
        boolean hasAngler   = primary == SlimeSpecies.ANGLER   || secondary == SlimeSpecies.ANGLER;
        boolean hasBatty    = primary == SlimeSpecies.BATTY    || secondary == SlimeSpecies.BATTY;
        boolean hasFlutter  = primary == SlimeSpecies.FLUTTER  || secondary == SlimeSpecies.FLUTTER;
        boolean hasRingtail = primary == SlimeSpecies.RINGTAIL || secondary == SlimeSpecies.RINGTAIL;
        boolean hasBoom     = primary == SlimeSpecies.BOOM     || secondary == SlimeSpecies.BOOM;
        boolean hasRad      = primary == SlimeSpecies.RAD      || secondary == SlimeSpecies.RAD;
        boolean hasCrystal  = primary == SlimeSpecies.CRYSTAL  || secondary == SlimeSpecies.CRYSTAL;
        boolean hasHunter   = primary == SlimeSpecies.HUNTER   || secondary == SlimeSpecies.HUNTER;
        boolean hasFire     = primary == SlimeSpecies.FIRE     || secondary == SlimeSpecies.FIRE;
        boolean hasQuantum  = primary == SlimeSpecies.QUANTUM  || secondary == SlimeSpecies.QUANTUM;
        boolean hasDervish  = primary == SlimeSpecies.DERVISH  || secondary == SlimeSpecies.DERVISH;
        boolean hasTangle   = primary == SlimeSpecies.TANGLE   || secondary == SlimeSpecies.TANGLE;
        boolean hasMosaic   = primary == SlimeSpecies.MOSAIC   || secondary == SlimeSpecies.MOSAIC;
        boolean hasSaber    = primary == SlimeSpecies.SABER    || secondary == SlimeSpecies.SABER;
        boolean hasYolky    = primary == SlimeSpecies.YOLKY    || secondary == SlimeSpecies.YOLKY;
        boolean hasTwin     = primary == SlimeSpecies.TWIN     || secondary == SlimeSpecies.TWIN;
        boolean hasSloomber = primary == SlimeSpecies.SLOOMBER || secondary == SlimeSpecies.SLOOMBER;
        boolean hasShadow   = primary == SlimeSpecies.SHADOW   || secondary == SlimeSpecies.SHADOW;
        boolean hasHyper    = primary == SlimeSpecies.HYPER    || secondary == SlimeSpecies.HYPER;
        boolean hasLucky    = primary == SlimeSpecies.LUCKY;

        if (!hasTabby && !hasRock && !hasPhosphor && !hasCotton
                && !hasAngler && !hasBatty && !hasFlutter && !hasRingtail
                && !hasBoom && !hasRad && !hasCrystal && !hasHunter
                && !hasFire && !hasQuantum && !hasDervish && !hasTangle
                && !hasMosaic && !hasSaber && !hasYolky && !hasTwin && !hasSloomber && !hasShadow && !hasHyper && !hasLucky) {
            return;
        }

        radiantColors = isRadiant ? RadiantColors.of(primary, secondary) : null;

        // §5.3 跨槽位條件判斷
        boolean hasEars = hasCotton || hasBatty || hasHunter || hasTabby || hasRingtail;
        boolean hasPairAntennae = hasPhosphor || hasFlutter;
        boolean hasRingCrown = hasRock || hasCrystal;
        float earExtraTilt = (hasEars && hasRingCrown) ? 10f : 0f;         // X2_EARS_RINGCROWN
        float earMinAz = (hasEars && hasPairAntennae) ? 40f : 0f;          // X1_EARS_ANTENNAE
        float antAz = hasAngler ? 30f : ((hasEars && hasPairAntennae) ? 10f : 16f); // LURE_CENTER_PAIR_OUT / X1
        float phosWingFreq = isLargo ? 6.3f : 9.0f;
        float batWingFreq  = isLargo ? 4.2f : 6.0f;
        float flutWingFreq = isLargo ? 2.8f : 4.0f;

        // 0. （Mosaic 的身體改由 MosaicGlass 畫：玻璃磁磚殼＋暖色果凍；舊的彩虹多面體核心已拿掉）

        // 1. 不透明剛體飾件（order 2，與蜂巢冠同層）；沒有任何飾件會畫在這層時不送
        final boolean ownParts = hasCotton || hasBatty || hasHunter || hasAngler || hasTangle || hasSaber || hasDervish || hasYolky
                || hasHyper || hasLucky || hasTwin || hasFlutter || hasPhosphor || (isLargo && (hasTabby || hasRingtail));
        if (ownParts) geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                (pose, vc) -> {
                    // EARS 槽位優先序：Cotton > Batty > Hunter > Tabby > Ringtail（SHAPE_WIN_TINT_LOSE）
                    if (hasCotton) {
                        float[] earMain = hasTabby ? TABBY_MAIN
                                : (hasBatty ? BATTY_MAIN : (hasHunter ? HUNT_MAIN : (hasRingtail ? RING_MAIN : primaryMainRgb(primary, COTTON_MAIN))));
                        float[] earInner = hasTabby ? TABBY_INNER : COTTON_LIGHT;
                        float az = Math.max(30f, earMinAz);
                        emitCottonEars(pose, vc, shellP, az, earExtraTilt, squash01, animSec, earMain, earInner, bodyLight, overlay);
                    } else if (hasBatty) {
                        float[] earMain = isLargo ? speciesMainRgb(primary, BATTY_MAIN) : BATTY_MAIN;
                        float[] earInner = darken(earMain, 0.80f);
                        emitBattyEars(pose, vc, shellP, Math.max(34f, earMinAz), earExtraTilt, earMain, earInner, bodyLight, overlay);
                    } else if (hasHunter) {
                        float[] earMain = isLargo ? speciesMainRgb(primary, HUNT_MAIN) : HUNT_MAIN;
                        emitHunterEars(pose, vc, shellP, huntShape, Math.max(50f, earMinAz), earExtraTilt, earMain, HUNT_MASK, HUNT_DARK, bodyLight, overlay);
                    } else if (hasTabby) {
                        if (isLargo) {   // 純 Tabby（和 Gordo）的耳朵用手繪貼圖另外畫（下面 1c）
                            float[] earMain = speciesMainRgb(primary, TABBY_MAIN);
                            emitTabbyEarsCup(pose, vc, shellP, Math.max(40f, earMinAz), earExtraTilt, earMain, darken(earMain, 0.84f), bodyLight, overlay, false);
                        }
                    } else if (hasRingtail) {
                        if (isLargo) {   // 純 Ringtail（和 Gordo）的耳朵用手繪貼圖另外畫（下面 rtTex）
                            float[] earMain = mix(speciesMainRgb(primary, RING_MAIN), RT_STONE, stone);
                            emitRingtailEars(pose, vc, shellP, Math.max(46f, earMinAz), earExtraTilt, earMain,
                                    mix(RING_TAN, RT_STONE_LT, stone), bodyLight, overlay, 0f, 1f, false);
                        }
                    }

                    // CROWN 槽位
                    // （Rock 的岩塊有自己的貼圖，下面 1a）
                    if (hasAngler) {
                        float[] finCol = isLargo ? darken(speciesMainRgb(primary, ANGLER_FIN), 0.74f) : ANGLER_FIN;
                        emitAnglerDorsalFin(pose, vc, shellP, hasHoney || hasRock || hasCrystal || hasTangle, finCol, bodyLight, overlay);
                        emitAnglerPectoralFins(pose, vc, shellP, finCol, bodyLight, overlay);
                        emitAnglerLureStem(pose, vc, shellP, animSec, bodyLight, overlay);
                    }
                    if (hasTangle) {
                        emitTangleFlowerCrown(pose, vc, shellP, hasHoney || hasRock || hasAngler, animSec, bodyLight, overlay, tangleBud);
                    }

                    // FACE 槽位：Saber 劍齒與口吻圓凸起（Largo 時口吻色跟隨主種族色）
                    if (hasSaber) {
                        float[] browCol = isLargo ? darken(speciesMainRgb(primary, SABER_BROW), 0.72f) : SABER_MUZZLE_RGB;
                        SlimeBodyMesh.Shape faceShape = SlimeBodyMesh.Shape.SABER;   // Saber 和它的 Largo 都是 Saber 的身體
                        float[] saberSkin = isLargo ? speciesMainRgb(primary, SABER_SKIN_RGB) : SABER_SKIN_RGB;
                        emitSaberTusksAndBrows(pose, vc, shellP, browCol, saberSkin, face.mouthOpen(), bodyLight, overlay, faceShape);
                    }

                    // BELT 槽位：Dervish 赤道土星環
                    if (hasDervish) {
                        float[] ringMain = isLargo ? lighten(speciesMainRgb(primary, DERV_RING_MD), 0.25f) : DERV_RING_MD;
                        SlimeBodyMesh.Draw.closed(1, () -> emitDervishSaturnRing(pose, vc, shellP, animSec, ringMain, bodyLight, overlay));
                    }

                    // BASE / SKIRT 槽位：Quantum 波紋裙 / Yolky 蛋白裙 / Sloomber 夢境雲朵裙
                    if (hasQuantum) {
                        // 審核 P1：腳下 2～3 圈金色圓盤 SR2 沒有 → 不畫（SR2 的量子效果是激動時的橫條紋殘影，由 QuantumTrail 畫）
                    }
                    if (hasYolky) {
                        emitYolkyEggWhiteSkirt(pose, vc, shellP, animSec, bodyLight, overlay);
                    }
                    // (Sloomber 夢境雲朵裙移至半透明貼圖層 order 4，使用 sloomber_cloud.png 柔和透光)

                    // FACE / AURA：Hyper 面罩帶、Shadow 黑霧（Largo 時自動疊上）
                    if (hasHyper) {
                        emitHyperVisor(pose, vc, shellP, bodyLight, overlay);
                    }
                    // Shadow：審核 P1「身體外有灰色有稜角的半透明殼、頭上大塊方形像素團」＝這裡的 7 顆上升低模 blob → 不畫；
                    // 使用者後來決定「殼和煙要留」、照 SR2 做回來 → 改由 emitShadowAura（下面 3b，柔邊深靛藍）畫，WISP 方塊煙粒仍不噴

                    // Lucky：淡灰貓耳 ＋ 頭頂立著一枚金幣
                    if (hasLucky) {
                        // 使用者：「lucky的耳朵修正一下」：舊的是四層截面疊起來的方塊耳（側面一階一階）。改用 Tabby 那副照 SR2 模型做的
                        // 平滑杯狀貓耳（SR2 沒有 Lucky 專屬耳朵模型），淡灰色。Largo 上已經有別的耳朵（Cotton／Batty／Hunter／Tabby／Ringtail）就不再疊一副。
                        if (!(hasCotton || hasBatty || hasHunter || hasTabby || hasRingtail))
                            emitTabbyEarsCup(pose, vc, shellP, 40f, earExtraTilt, LUCKY_MAIN, LUCKY_INNER, bodyLight, overlay, false);
                        emitLuckyCoin(pose, vc, shellP, animSec, bodyLight, overlay);
                    }

                    // AURA 衛星球：Twin 雙子星
                    if (hasTwin) {
                        SlimeBodyMesh.Draw.closed(1, () -> emitTwinOrbitingSpheres(pose, vc, shellP, animSec, twinBlend, bodyLight, overlay));
                    }

                    // ANTENNAE 槽位
                    if (hasFlutter) {
                        SlimeBodyMesh.Draw.closed(1, () -> emitFlutterAntennae(pose, vc, shellP, antAz, animSec, bodyLight, overlay));
                    } else if (hasPhosphor) {
                        SlimeBodyMesh.Draw.closed(-1, () -> emitPhosphorAntennaeStems(pose, vc, shellP, antAz, animSec, bodyLight, overlay));
                    }

                    // TAIL 槽位：Ringtail > Tabby > Hunter > Angler；Cotton 棉球可疊於尾根
                    if (hasCotton) {
                        SlimeBodyMesh.Draw.closed(1, () -> emitCottonPuffTail(pose, vc, shellP, bodyLight, overlay));
                    }
                    if (hasRingtail) {
                        if (isLargo) {
                            float[] tMain = speciesMainRgb(primary, RING_MAIN);
                            SlimeBodyMesh.Draw.closed(1, () -> emitRingtailTail(pose, vc, shellP, animSec, stone, mix(tMain, RT_STONE, stone),
                                    mix(darken(tMain, 0.62f), RT_STONE_DK, stone), bodyLight, overlay, 0f, 1f, false));
                        }
                    } else if (hasTabby) {
                        if (isLargo) {
                            float tailH = hasCotton ? 0.34f : 0.25f;
                            float[] tailMain = darken(speciesMainRgb(primary, TABBY_MAIN), 0.92f);
                            SlimeBodyMesh.Draw.closed(1, () -> emitTabbyTailRound(pose, vc, shellP, tailH, animSec, tailMain, darken(tailMain, 0.86f), bodyLight, overlay, false));
                        }
                    } else if (hasLucky) {
                        // 使用者「lucky slime 要有尾巴」：SR2 Lucky 借 Tabby 的耳朵，尾巴同樣借 Tabby 的圓尾（tabby_tail），淡灰＋和身體一樣的灰條紋
                        float tailH = hasCotton ? 0.34f : 0.25f;
                        SlimeBodyMesh.Draw.closed(1, () -> emitTabbyTailRound(pose, vc, shellP, tailH, animSec, LUCKY_MAIN, LUCKY_TAIL_BAND, bodyLight, overlay, false));
                    } else if (hasHunter) {
                        float tailH = hasCotton ? 0.34f : 0.25f;
                        float[] tailMain = isLargo ? speciesMainRgb(primary, HUNT_MAIN) : HUNT_MAIN;
                        emitHunterTail(pose, vc, shellP, huntShape, tailH, animSec, tailMain, HUNT_MASK, bodyLight, overlay);
                    } else if (hasAngler) {
                        float[] finCol = isLargo ? darken(speciesMainRgb(primary, ANGLER_FIN), 0.74f) : ANGLER_FIN;
                        SlimeBodyMesh.Draw.closed(-1, () -> emitAnglerTailFin(pose, vc, shellP, animSec, finCol, bodyLight, overlay));
                    }
                });

        // 1a. Rock（含 Largo、Gordo、雕像）的岩塊：石頭貼圖
        if (hasRock) {
            // 雕像、石化的 Largo：StoneTintConsumer 只改頂點顏色，蓋不掉貼圖的藍色 → 換石頭灰的貼圖，不再染色
            final boolean carved = statue > 0F;
            geo(view, collector.order(2), 0F, poseStack, RenderTypes.entityCutout(carved ? ROCK_PARTS_STONE_TEX : ROCK_PARTS_TEX), (pose, vc) -> SlimeBodyMesh.Draw.closed(1, () -> {
                emitRockCrown(pose, vc, shellP, hasHoney || hasAngler || hasCrystal || hasTangle, bodyLight, overlay);
                emitRockBaseStuds(pose, vc, shellP, bodyLight, overlay);
            }));
        }

        // 1c. 純 Tabby（含 Gordo）：耳朵和尾巴用手繪貼圖（內耳深灰帶細毛、尾巴環紋）
        if (hasTabby && !isLargo) {
            final boolean tabEars = !hasCotton && !hasBatty && !hasHunter;
            final float tabAz = Math.max(40f, earMinAz);
            final float tabTailH = hasCotton ? 0.34f : 0.25f;
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(painted(SlimeSpecies.TABBY, statue, TAB_PARTS_TEX, TAB_PARTS_RADIANT_TEX)), (pose, vc) -> {
                if (tabEars) emitTabbyEarsCup(pose, vc, shellP, tabAz, earExtraTilt, WHITE_RGB, WHITE_RGB, bodyLight, overlay, true);
                if (!hasRingtail) SlimeBodyMesh.Draw.closed(1, () -> emitTabbyTailRound(pose, vc, shellP, tabTailH, animSec, WHITE_RGB, WHITE_RGB, bodyLight, overlay, true));
            });
        }

        // 1b. 純 Ringtail（含 Gordo）：耳朵和尾巴用手繪貼圖；變石頭時石頭貼圖一層層蓋上去，石像時只剩石頭
        if (hasRingtail && !isLargo) {
            final boolean rtEars = !hasCotton && !hasBatty && !hasHunter && !hasTabby;
            final float az = Math.max(46f, earMinAz);
            if (stone < 0.999f)
                geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(RT_PARTS_TEX), (pose, vc) -> {
                    if (rtEars) emitRingtailEars(pose, vc, shellP, az, earExtraTilt, WHITE_RGB, WHITE_RGB, bodyLight, overlay, 0f, 1f, true);
                    SlimeBodyMesh.Draw.closed(1, () -> emitRingtailTail(pose, vc, shellP, animSec, stone, WHITE_RGB, WHITE_RGB, bodyLight, overlay, 0f, 1f, true));
                });
            if (stone > 0.01f) {
                final boolean full = stone >= 0.999f;
                final float a = full ? 1f : stone;
                final float inf = full ? 0f : 0.06f;
                geo(view, collector.order(full ? 2 : 3), statue, poseStack,
                        full ? RenderTypes.entityCutout(RT_PARTS_STONE_TEX) : RenderTypes.entityTranslucent(RT_PARTS_STONE_TEX), (pose, vc) -> {
                    if (rtEars) emitRingtailEars(pose, vc, shellP, az, earExtraTilt, WHITE_RGB, WHITE_RGB, bodyLight, overlay, inf, a, true);
                    SlimeBodyMesh.Draw.closed(1, () -> emitRingtailTail(pose, vc, shellP, animSec, stone, WHITE_RGB, WHITE_RGB, bodyLight, overlay, inf, a, true));
                });
            }
        }

        // 2. 自發光剛體件（Phosphor 觸角球 / Angler 燈籠頭，FULL_BRIGHT）
        if (hasPhosphor && !hasFlutter) {
            int glowLight = LightCoordsUtil.FULL_BRIGHT;
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitPhosphorAntennaeBulbs(pose, vc, shellP, antAz, animSec, glowLight, overlay));
        }
        if (hasAngler) {
            int glowLight = LightCoordsUtil.FULL_BRIGHT;
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> SlimeBodyMesh.Draw.closed(1, () -> emitAnglerLureLantern(pose, vc, shellP, animSec, glowLight, overlay)));
        }

        // 2b. Saber 吻部臉面＋SR2 臉斑：半透明（隆起邊緣 alpha 漸淡，透出身體外殼）；在臉部貼花（order 3）之前畫
        if (hasSaber) {
            float[] mSkin = isLargo ? speciesMainRgb(primary, SABER_SKIN_RGB) : SABER_SKIN_RGB;
            float[] mPatch = isLargo ? scaleRgb(mSkin, SABER_PATCH_K) : SABER_PATCH_RGB;
            float[] mBrow = isLargo ? scaleRgb(mSkin, SABER_BROW_K) : SABER_BROW_SPOT_RGB;
            SlimeBodyMesh.Shape mShape = SlimeBodyMesh.Shape.SABER;   // Saber 和它的 Largo 都是 Saber 的身體
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitSaberMuzzleFace(pose, vc, shellP, mShape, mSkin, mPatch, mBrow, bodyLight, overlay, view));
        }

        // 3. 半透明層（order 3）：翅膀 ＋ 半透明虹彩水晶簇 ＋ Quantum 量子幻影分身
        if (hasCrystal) {
            geo(view, collector.order(3), statue, poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> {
                        emitCrystalCrown(pose, vc, shellP, hasHoney || hasAngler, hasRock, bodyLight, overlay);
                        emitCrystalBaseShards(pose, vc, shellP, bodyLight, overlay);
                    });
        }
        if (hasFlutter) {
            SlimeSpecies other = (primary == SlimeSpecies.FLUTTER) ? secondary : primary;
            // Largo：翅室染成另一種史萊姆的顏色（翅脈本來就深，乘上去仍是深色）
            float[] wingTint = (isLargo && other != null) ? mix(WHITE_RGB, lighten(speciesMainRgb(other, FLUT_OUTER), 0.25f), 0.8f) : WHITE_RGB;
            final float freq = flutWingFreq * 0.4f;
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(FLUT_WING_TEX),
                    (pose, vc) -> emitFlutterWings(pose, vc, shellP, animSec, freq, wingTint, bodyLight, overlay));
        } else if (hasBatty) {
            float[] wingCol = isLargo ? darken(speciesMainRgb(primary, BATTY_MAIN), 0.72f) : BATTY_WING;
            final float freq = batWingFreq;
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitBattyWings(pose, vc, shellP, animSec, freq, wingCol, BATTY_BONE, bodyLight, overlay));
        } else if (hasPhosphor) {
            final float freq = phosWingFreq;
            geo(view, collector.order(3), statue, poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitPhosphorWings(pose, vc, shellP, animSec, freq, bodyLight, overlay));
        }
        if (hasSloomber) {
            geo(view, collector.order(4), statue, poseStack, RenderTypes.entityTranslucent(SLOOMBER_CLOUD_TEX),
                    (pose, vc) -> emitSloomberCloudSkirt(pose, vc, shellP, animSec, bodyLight, overlay));
        }

        // 3b. Phosphor 肚子內部發光（畫在表層，order 2 先畫，臉部貼花 order 3 會蓋在上面，不遮嘴）
        if (hasPhosphor) {
            // 審核 v4「缺發光黃肚」：SR2 圖示肚子上一塊清楚的奶油黃圓盤，外面一圈淡紫環（白天也看得到）
            geo(view, collector.order(2), statue, poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitPhosphorBellyDisc(pose, vc, shellP, animSec));
            if (isNight) {   // 晚上再疊一層加亮的光暈（白天疊上去會把圓盤洗成白色）
                geo(view, collector.order(2), statue, poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                        (pose, vc) -> emitPhosphorBellyGlow(pose, vc, shellP, animSec, 0.7f));
            }
        }

        // 3c. Sloomber 身上的四角星閃光（使用者「Sloomber 身上也要有星星閃光」；SR2 實機：白色 ✦ 散在身體上半，慢慢亮起再淡掉）。
        //     面向鏡頭的十字星，離殼 0.35 px、背向鏡頭的不畫；order 16 在臉之後，不擋臉（臉部區域不放星）。
        if (hasSloomber) {
            geo(view, collector.order(16), statue, poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),   // r13 半透明白星被打光壓成灰色 → 改加法，永遠是亮白
                    (pose, vc) -> emitSloomberStars(pose, vc, shellP, animSec, camLocal));
        }

        // 3b. Shadow 外層霧殼＋煙（使用者 2026-12-19「Shadow的殼和煙要留」、照 SR2 做回來）：
        //     SR2 SlimeBody_shadow（_SlimeExpansion 0.1、邊緣雜訊柔和淡出、頂部淡出）＋ SR_AMP_Particle_ShadowAuraBlob（#2F3763）。
        //     半透明（不是加法：深色加法會看不見），order 15 在臉之後畫；中心與輪廓都淡到 0，所以不擋臉、也沒有稜角。
        if (hasShadow) {
            geo(view, collector.order(15), statue, poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitShadowAura(pose, vc, shellP, animSec, isNight, camLocal, bodyLight));
        }

        // 4. 加法光暈層（order 14，RenderTypes.eyes）：發光、火焰冠、旋風氣流、閃爍星芒
        if ((hasPhosphor && !hasFlutter) || hasAngler || hasBoom || hasRad || (hasFire && !fireOut)) {   // 其他種族這層現在沒有東西
            float glowAlpha = isNight ? 0.84f : 0.56f;
            boolean drawPhosBulbs = hasPhosphor && !hasFlutter;
            geo(view, collector.order(14), statue, poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                    (pose, vc) -> {
                        if (hasPhosphor) {
                            if (drawPhosBulbs) {
                                emitPhosphorBulbHalos(pose, vc, shellP, antAz, animSec, glowAlpha);
                            }
                        }
                        if (hasAngler) {
                            emitAnglerLureHalo(pose, vc, shellP, animSec, glowAlpha);
                        }
                        if (hasBoom) {
                            emitBoomMagmaGlow(pose, vc, shellP, animSec, glowAlpha);
                        }
                        if (hasRad) {
                            emitRadAuraShell(pose, vc, shellP, animSec, isNight ? 0.42f : 0.30f, camLocal);
                        }
                        if (hasCrystal) {
                            // (moving sparkles / swirls / sleep aura are now the mod's own particles: SlimeAbilities.clientTick)
                        }
                        if (hasFire && !fireOut) {
                            emitFireFlameCrownAndEmbers(pose, vc, shellP, animSec, isNight ? 0.92f : 0.78f);
                        }
                        if (hasQuantum) {
                            // 審核 P1：平常就畫的金色相位豎條在身體裡看得到方形內面和十字縫，SR2 平常沒有 → 不畫
                        }
                        if (hasDervish) {
                            // (moving sparkles / swirls / sleep aura are now the mod's own particles: SlimeAbilities.clientTick)
                        }
                        if (hasMosaic) {
                            // (moving sparkles / swirls / sleep aura are now the mod's own particles: SlimeAbilities.clientTick)
                        }
                        if (hasYolky) {
                            // 審核 P1：加法的方盒「蛋黃核心光」把蛋黃洗成淡黃，SR2 沒有 → 不畫
                        }
                        if (hasTwin) {
                            // (moving sparkles / swirls / sleep aura are now the mod's own particles: SlimeAbilities.clientTick)
                        }
                        if (hasSloomber) {
                            // (moving sparkles / swirls / sleep aura are now the mod's own particles: SlimeAbilities.clientTick)
                        }
                    });
        }
        // Hyper 火焰（使用者：「她身上的尖刺火焰也要調整一下」）：SR2 圖示是貼著身體輪廓的一圈波浪黃火，往後上方拖幾條火舌，
        // 不是往外射的尖刺。做成永遠面向鏡頭的一圈（在身體中心那一面，被身體正面擋住，只露出輪廓外面那圈），半透明黃色不是加法發光。
        if (hasHyper && camLocal != null) {
            final float flameA = isNight ? 1.0f : 0.92f;
            geo(view, collector.order(14), statue, poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                    (pose, vc) -> emitHyperFlame(pose, vc, shellP, animSec, camLocal, camDistPx, flameA));
        }
    }

    /** 依種族回傳體型縮放係數（對應 SPECIES_TABLES.md）。 */
    public static float speciesScaleXZ(SlimeSpecies sp) {
        if (sp == null) return 1.0f;
        return switch (sp) {
            case PHOSPHOR -> 0.92f;
            case FLUTTER -> 0.90f;
            case COTTON -> 0.95f;
            case ANGLER, HUNTER -> 1.05f;
            default -> 1.0f;
        };
    }

    public static float speciesScaleY(SlimeSpecies sp) {
        if (sp == null) return 1.0f;
        return switch (sp) {
            case PHOSPHOR -> 0.92f;
            case FLUTTER -> 0.90f;
            case COTTON, ROCK -> 0.95f;
            case SLOOMBER -> 1.15f;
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

    // SR2 圖示的 Tabby 耳朵：尖尖的杯狀貓耳，耳尖微圓、稍微往外張；正面一圈身體色的邊，裡面深灰。
    private static final float[][] TAB_EAR = earOutline(new float[][]{
            {-1.9f, -2.2f}, {-2.1f, -0.4f}, {-1.8f, 1.4f}, {-1.2f, 3.0f}, {-0.5f, 4.3f}, {0.3f, 3.6f},
            {1.1f, 2.3f}, {1.8f, 0.9f}, {2.2f, -0.6f}, {2.0f, -2.2f}}, 30);

    // 貼圖座標（tabby_parts.png 64×32）：耳朵正面 (32..48, 0..16)、背面 (48..64, 0..16)；局部 x∈[-2.4,2.6]、y∈[-2.5,4.9]
    private static float tabEarU(float x, boolean back) { return ((back ? 48f : 32f) + (x + 2.4f) / 5.0f * 16f) / 64f; }
    private static float tabEarV(float y) { return ((4.9f - y) / 7.4f * 16f) / 32f; }

    private static void emitTabbyEarsCup(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         float azDeg, float extraTiltDeg, float[] colMain, float[] colInner,
                                         int light, int overlay, boolean tex) {
        final float[] rimSide = darken(colMain, 0.93f), backDark = darken(colMain, 0.90f), innerDeep = darken(colInner, 0.94f);
        final float T = 0.42f;                 // 耳朵半厚
        final float cxE = -0.1f, cyE = 0.9f;   // 正面內凹的中心（x 已左右翻過；等於 paint_tabby_3d.py 的 EAR_C）
        int n = TAB_EAR.length;
        for (int side : new int[]{-1, 1}) {
            // SR2 模型（tabby_ears_LOD0）：耳朵長在頭頂兩側的肩上（中心 x ±4.6、高 10.8、往後 1.5），
            // 幾乎直立（往外 6°），耳面朝前外 33°；耳根埋進身體。
            float[] anchor = {side * 4.6f, 9.8f, 1.5f};
            float[][] B = eulerBasis((float) Math.toRadians(-side * 33f), 0f,
                    (float) Math.toRadians(-side * (6f + extraTiltDeg)));
            final float FLOP = 4.5f, WAVE = 0.18f;   // 貓耳短硬：甩得比兔耳小
            float[][] F = new float[n][], K = new float[n][], I1 = new float[n][];
            float[][] uF = new float[n][], uK = new float[n][], uI = new float[n][];
            for (int k = 0; k < n; k++) {
                // 輪廓的 x 以「往外」為正：耳尖（x<0 那側）朝身體中間還是外側由 side 決定——SR2 耳尖稍微往外
                float x = -TAB_EAR[k][0], y = TAB_EAR[k][1];
                float bend = 0.02f * y * y + 0.10f * x * x;      // 杯狀：兩側往前捲（SR2 耳朵凹得很深）
                float x1 = cxE + (x - cxE) * 0.66f, y1 = cyE + (y - cyE) * 0.66f - 0.2f;
                float bend1 = 0.02f * y1 * y1 + 0.10f * x1 * x1;
                float e = Math.max(0f, y + 2.2f) / 6.6f, e1 = Math.max(0f, y1 + 2.2f) / 6.6f;
                F[k]  = flexPt(anchor, B, side * x, y, -T - bend, e, side, shellP, FLOP, WAVE);
                K[k]  = flexPt(anchor, B, side * x, y, T - bend, e, side, shellP, FLOP, WAVE);
                I1[k] = flexPt(anchor, B, side * x1, y1, -T * 0.2f - bend1, e1, side, shellP, FLOP, WAVE);
                uF[k] = new float[]{tabEarU(-x, false), tabEarV(y)};
                uK[k] = new float[]{tabEarU(-x, true), tabEarV(y)};
                uI[k] = new float[]{tabEarU(-x1, false), tabEarV(y1)};
            }
            float ec = (cyE + 2.2f) / 6.6f;
            float[] cF = flexPt(anchor, B, side * cxE, cyE - 0.3f, 0.18f - 0.02f * cyE * cyE, ec, side, shellP, FLOP, WAVE);
            float[] cK = flexPt(anchor, B, side * cxE, cyE, T + 0.35f - 0.02f * cyE * cyE, ec, side, shellP, FLOP, WAVE);
            float[] ucF = {tabEarU(-cxE, false), tabEarV(cyE - 0.3f)}, ucK = {tabEarU(-cxE, true), tabEarV(cyE)};
            for (int k = 0; k < n; k++) {
                int k2 = (k + 1) % n;
                if (tex) {
                    emitDoubleQuadUV(pose, vc, F[k], F[k2], I1[k2], I1[k], uF[k], uF[k2], uI[k2], uI[k], 1f, light, overlay);
                    emitDoubleQuadUV(pose, vc, I1[k], I1[k2], cF, I1[k], uI[k], uI[k2], ucF, uI[k], 1f, light, overlay);
                    emitDoubleQuadUV(pose, vc, K[k], K[k2], cK, K[k], uK[k], uK[k2], ucK, uK[k], 1f, light, overlay);
                    emitDoubleQuadUV(pose, vc, F[k], F[k2], K[k2], K[k], uF[k], uF[k2], uK[k2], uK[k], 1f, light, overlay);
                    continue;
                }
                emitDoubleQuad(pose, vc, F[k], F[k2], I1[k2], I1[k], colMain, 1f, light, overlay);
                emitDoubleQuad(pose, vc, I1[k], I1[k2], cF, I1[k], k % 2 == 0 ? colInner : innerDeep, 1f, light, overlay);
                emitDoubleQuad(pose, vc, K[k], K[k2], cK, K[k], colMain, 1f, light, overlay);
                emitDoubleQuad(pose, vc, F[k], F[k2], K[k2], K[k], k == n - 1 ? backDark : rimSide, 1f, light, overlay);
            }
        }
    }

    // SR2 模型（tabby_tail_LOD0）的 Tabby 尾巴：從背後下方伸出，幾乎直直往後、微微往上，
    // 尾根細（半徑 0.9）、中後段最胖（1.95）、尾尖收圓；長約 8.8。擺動：左右搖，跳起來往下拖、落地往上翹。
    private static final float[][] TAB_TAIL_PROF = {{0f, 0.9f}, {0.25f, 1.05f}, {0.45f, 1.75f}, {0.70f, 1.95f}, {0.85f, 1.65f}, {0.95f, 1.1f}, {1.0f, 0.0f}};
    private static final float[][] TAB_TAIL_BANDS = {{0.16f, 0.25f}, {0.36f, 0.45f}, {0.56f, 0.65f}, {0.76f, 0.84f}, {0.93f, 1.01f}};

    private static void emitTabbyTailRound(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                           float anchorH, float animSec, float[] colMain, float[] colBand,
                                           int light, int overlay, boolean tex) {
        final int N = 18, SIDES = 10;
        final float L = 8.8f;
        float[] root = restAnchor(180f, anchorH * 0.55f);
        root[2] -= 2.3f;                                   // 尾根埋進身體
        float wag = (float) Math.sin(animSec * 2.0 * Math.PI * 0.6) * 14f;
        float st = shellP.stretch();
        float[][] ring = new float[(N + 1) * SIDES][];
        float x = root[0], y = root[1], z = root[2];
        float[] sAt = new float[N + 1];
        float[][] p = TAB_TAIL_PROF;
        for (int i = 0; i <= N; i++) {
            float s = i / (float) N;
            double pitch = Math.toRadians(26f - 18f * smooth01(0f, 1f, s) - st * 140f * s);   // 先往後上，再放平；跳躍時跟著甩
            double yaw = Math.toRadians(wag * (0.25f + 0.75f * s) * s);                      // 越靠尾尖搖越多（像鞭子）
            float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
            float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
            float[] T = {sy * cp, sp, cy * cp};
            float[] X = {cy, 0f, -sy};
            float[] Nn = {T[1] * X[2] - T[2] * X[1], T[2] * X[0] - T[0] * X[2], T[0] * X[1] - T[1] * X[0]};
            float r = 0f;
            for (int q = 1; q < p.length; q++)
                if (s <= p[q][0]) { r = p[q - 1][1] + (p[q][1] - p[q - 1][1]) * (s - p[q - 1][0]) / (p[q][0] - p[q - 1][0]); break; }
            float rv = r * 0.85f;                          // SR2 尾巴截面略扁
            for (int k = 0; k < SIDES; k++) {
                double a = 2 * Math.PI * k / SIDES;
                float ca = (float) Math.cos(a) * r, sa = (float) Math.sin(a) * rv;
                ring[i * SIDES + k] = jelly(new float[]{x + X[0] * ca + Nn[0] * sa, y + X[1] * ca + Nn[1] * sa, z + X[2] * ca + Nn[2] * sa}, shellP);
            }
            sAt[i] = s;
            float ds = L / N;
            x += T[0] * ds; y += T[1] * ds; z += T[2] * ds;
        }
        for (int i = 0; i < N; i++) {
            float sm = (sAt[i] + sAt[i + 1]) * 0.5f;
            boolean band = false;
            for (float[] b : TAB_TAIL_BANDS) if (sm >= b[0] && sm < b[1]) band = true;
            float[] c = band ? colBand : colMain;
            for (int k = 0; k < SIDES; k++) {
                int k2 = (k + 1) % SIDES;
                float[] a0 = ring[i * SIDES + k], a1 = ring[i * SIDES + k2], b1 = ring[(i + 1) * SIDES + k2], b0 = ring[(i + 1) * SIDES + k];
                if (tex) {   // 貼圖左半 32×32：u＝繞尾巴一圈、v＝從尾根到尾尖
                    float u0 = k * 0.5f / SIDES, u1 = (k + 1) * 0.5f / SIDES;
                    emitDoubleQuadUV(pose, vc, a0, a1, b1, b0, new float[]{u0, sAt[i]}, new float[]{u1, sAt[i]},
                            new float[]{u1, sAt[i + 1]}, new float[]{u0, sAt[i + 1]}, 1f, light, overlay);
                } else {
                    emitDoubleQuad(pose, vc, a0, a1, b1, b0, c, 1f, light, overlay);
                }
            }
        }
    }

    // =========================================================================
    //  2. ROCK — SR2 rocks_spine：頭頂到背後一整片岩塊，兩側和前下方散幾顆小石
    // =========================================================================

    /**
     * SR2 rocks_spine_LOD0 拆出來的 19 顆岩塊（審核 session 用 docs/collab/slime_look/review 的工具量的）。
     * 每列：底座方位°、底座仰角°、岩塊往外長的方位°、離垂直的傾角°、露出身體的長度 px、底部半寬 px。
     * 方位 0＝正前方（-Z）、+90＝+X、180＝正後方；仰角從身體中心 (0,6,0) 看。
     * 仰角 ≥ 0 的是頭頂到背後那一片（emitRockCrown），< 0 的是前下方兩顆小石（emitRockBaseStuds）。
     */
    private static final float[][] ROCK_SPINE = {
            {   176f,   80f,    160f,   30f,  1.9f,  2.1f},
            {  -130f,   61f,   -144f,   38f,  1.4f,  1.2f},
            {   128f,   58f,    139f,   30f,  0.8f,  1.2f},
            {  -167f,   57f,   -165f,   33f,  2.6f,  1.4f},
            {   -96f,   57f,   -121f,   34f,  3.0f,  2.4f},
            {    79f,   55f,    102f,   32f,  3.4f,  2.3f},
            {    17f,   52f,     17f,   35f,  1.6f,  1.2f},
            {   124f,   38f,    131f,   48f,  1.7f,  1.6f},
            {  -131f,   38f,   -148f,   53f,  2.8f,  1.8f},
            {   136f,   37f,    131f,   42f,  2.3f,  1.5f},
            {  -162f,   36f,   -165f,   51f,  1.7f,  1.7f},
            {   160f,   34f,    169f,   59f,  2.2f,  2.0f},
            {   139f,   19f,    152f,   80f,  0.8f,  0.9f},
            {    90f,   18f,     89f,   80f,  1.0f,  1.3f},
            {   -91f,   18f,    -89f,   75f,  1.0f,  0.9f},
            {   143f,   12f,    147f,   83f,  0.6f,  1.0f},
            {  -145f,    7f,   -147f,   76f,  1.4f,  1.6f},
            {   -41f,  -18f,    -40f,  112f,  1.6f,  1.2f},
            {    45f,  -29f,     49f,  121f,  1.1f,  1.0f},
    };
    /** 岩塊、晶刺的底座往身體裡埋多深（px），不會浮在表面上。 */
    private static final float SPINE_SINK = 0.6f;
    /** 表格裡的長度、底寬是用 11.84 px／SR2 單位換算的；SR2 身體寬對齊我們的身體時是 13.1 px／單位，所以全部乘這個倍率。 */
    private static final float SPINE_SIZE = 1.108f;

    private static void emitRockCrown(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      boolean widenForCenterCrown, int light, int overlay) {
        for (int i = 0; i < ROCK_SPINE.length; i++) {
            float[] s = ROCK_SPINE[i];
            if (s[1] < 0f) continue;
            // 和 Honey／Angler／Crystal／Tangle 融合時，頭頂正中和額頭上方讓給它們的頭頂飾件
            if (widenForCenterCrown && spineOnCenterCrown(s)) continue;
            emitRockSpineRock(pose, vc, shellP, s, i, light, overlay);
        }
    }

    private static void emitRockBaseStuds(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          int light, int overlay) {
        for (int i = 0; i < ROCK_SPINE.length; i++) {
            if (ROCK_SPINE[i][1] < 0f) emitRockSpineRock(pose, vc, shellP, ROCK_SPINE[i], i, light, overlay);
        }
    }

    /** 一顆岩塊：底座貼在外殼上（埋進去 SPINE_SINK），往外長成上窄下寬的多面體。 */
    private static void emitRockSpineRock(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float[] s, int i, int light, int overlay) {
        float[][] b = radialTiltBasis((float) Math.toRadians(s[2]), (float) Math.toRadians(s[3]), i * 0.6f);
        float[] a = addScaled(spineAnchor(s[0], s[1], shellP), b[1], -SPINE_SINK);
        float r = s[5] * SPINE_SIZE;
        emitRockSpike(pose, vc, a, b, r * 0.85f, r * 0.32f, s[4] * SPINE_SIZE + SPINE_SINK, i, light, overlay);
    }

    /** 頭頂正中（仰角 ≥ 70°）或額頭上方（前方 ±60°、仰角 ≥ 40°）：融合時讓給別的種族的頭頂飾件。 */
    private static boolean spineOnCenterCrown(float[] s) {
        return s[1] >= 70f || (Math.abs(s[0]) <= 60f && s[1] >= 40f);
    }

    /** 從身體中心 (0,6,0) 往（方位°, 仰角°）射出去、打到圓角外殼的點，再跟著身體一起變形（Rock 岩塊、Crystal 晶刺用）。 */
    private static float[] spineAnchor(float azDeg, float elDeg, SlimeBodyMesh.Params shellP) {
        double az = Math.toRadians(azDeg), el = Math.toRadians(elDeg);
        float dx = (float) (Math.sin(az) * Math.cos(el)), dy = (float) Math.sin(el), dz = (float) (-Math.cos(az) * Math.cos(el));
        float t = 6f / Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.max(Math.abs(dz), 1e-4f));
        float[] base = new float[3];
        float[] out = new float[3];
        SlimeBodyMesh.roundPoint(dx * t, 6f + dy * t, dz * t, LO, HI, SlimeBodyMesh.RADII_SHELL, base);
        SlimeBodyMesh.deform(base, shellP, out);
        return out;
    }

    // 岩塊貼圖 rock_parts.png（64×16，paint_rock_parts.py 畫的）：每 px 1 個貼圖像素（16 texel／格），v 從岩塊頂端往下量，
    // 所以頂端的亮面和大小無關、四面接得起來。大岩塊側面 8 款 6×6（第 0 列），小石側面 8 款 4×4（第 6 列），
    // 頂面 4 款 3×3（第 10 列），底面埋在身體裡（和側面最下緣同色，第 13 列）。
    private static final int ROCK_FACES = 8, ROCK_TOPS = 4;

    private static void emitRockSpike(PoseStack.Pose pose, VertexConsumer vc, float[] origin, float[][] basis,
                                      float baseR, float tipR, float height, int i, int light, int overlay) {
        float[][] bot = new float[4][], top = new float[4][];
        for (int k = 0; k < 4; k++) {   // 從上面看逆時針：(-x,-z) (-x,+z) (+x,+z) (+x,-z)
            float sx = k < 2 ? -1f : 1f, sz = k == 1 || k == 2 ? 1f : -1f;
            bot[k] = offsetLocal(origin, basis, sx * baseR, 0f, sz * baseR);
            top[k] = offsetLocal(origin, basis, sx * tipR, height, sz * tipR);
        }
        float slant = (float) Math.hypot(height, baseR - tipR), wb = baseR, wt = tipR;
        boolean big = slant > 4f || wb > 2f;
        float cell = big ? 6f : 4f, v0 = big ? 0f : 6f;
        for (int k = 0; k < 4; k++) {
            int n = (k + 1) % 4;
            float mid = ((i * 3 + k * 5) % ROCK_FACES + 0.5f) * cell;
            putQuadUV(pose, vc, top[k], bot[k], bot[n], top[n], rockUv(mid - wt, v0), rockUv(mid - wb, v0 + slant),
                    rockUv(mid + wb, v0 + slant), rockUv(mid + wt, v0), 1f, light, overlay);
        }
        float tm = (i % ROCK_TOPS + 0.5f) * 3f, tv = 11.5f;
        putQuadUV(pose, vc, top[0], top[1], top[2], top[3], rockUv(tm - wt, tv - wt), rockUv(tm - wt, tv + wt),
                rockUv(tm + wt, tv + wt), rockUv(tm + wt, tv - wt), 1f, light, overlay);
        float[] under = rockUv(1f, 14f);
        putQuadUV(pose, vc, bot[0], bot[3], bot[2], bot[1], under, under, under, under, 1f, light, overlay);
    }

    private static float[] rockUv(float x, float y) { return new float[]{x / 64f, y / 16f}; }

    // =========================================================================
    //  3. PHOSPHOR — 球頭觸角 ＋ 雙面半透明昆蟲翅 ＋ 螢火蟲自發光核心與光暈
    // =========================================================================

    // SR2 phosphor_antennae：頭頂前方一個小底座，觸角先往上 2 格，再往前彎約 60°，尖端是往前指的燈泡（頂 14.3）。
    // 每列 {x, y, z}（右邊；左邊 x 鏡射），我們的身體靜止時頂部比 SR2 矮約 0.8，y 一律 +0.7。
    private static final float[][] PHOS_ANT = {
            {1.75f, 10.45f, -2.85f}, {2.10f, 11.60f, -3.00f}, {2.35f, 12.55f, -3.30f}, {2.85f, 13.30f, -4.60f}, {3.20f, 13.75f, -6.05f}};

    private static float[][] phosphorAntennaTip(int side, float azDeg, float animSec, SlimeBodyMesh.Params shellP) {
        float sway = TRAIT_REST_POSE ? 0f : (float) Math.sin(animSec * 3.1 + side * 0.8);
        float[][] pts = new float[PHOS_ANT.length][];
        for (int i = 0; i < PHOS_ANT.length; i++) {
            float e = i / (PHOS_ANT.length - 1f);
            float[] p = {side * PHOS_ANT[i][0], PHOS_ANT[i][1] + 0.7f, PHOS_ANT[i][2]};
            p[0] += side * sway * 0.25f * e * e;
            p[1] += sway * 0.15f * e * e;
            pts[i] = jelly(p, shellP);
        }
        return pts;
    }

    private static void emitPhosphorAntennaeStems(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                  float azDeg, float animSec, int light, int overlay) {
        float[] stemLight = lighten(PHOS_STEM, 0.14f);
        float[] stemDark  = darken(PHOS_STEM, 0.78f);
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            emitBlob(pose, vc, pts[0], 0.62f, 0.45f, 0.62f, stemLight, PHOS_STEM, stemDark, 1f, light, overlay);   // 底座
            emitTube(pose, vc, pts, new float[]{0.30f, 0.22f, 0.20f, 0.20f, 0.18f},
                    new float[][]{stemDark, PHOS_STEM, stemLight, stemLight, stemLight}, light, overlay);   // 伸進燈泡裡
        }
    }

    private static void emitPhosphorAntennaeBulbs(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                  float azDeg, float animSec, int glowLight, int overlay) {
        float[] bulbTop = lighten(PHOS_BULB, 0.38f);
        float[] bulbMid = lighten(PHOS_BULB, 0.18f);
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            float[] tip = pts[pts.length - 1];
            emitBlob(pose, vc, tip, 0.62f, 0.62f, 0.92f, bulbTop, bulbMid, PHOS_BULB, 1.0f, glowLight, overlay);   // 往前指的尖燈泡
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
        float[] glowCol = {1.0f, 0.94f, 0.70f};
        emitBlob(pose, vc, center, 3.4f * pulse, 3.6f * pulse, 3.4f * pulse, glowCol, PHOS_BULB, PHOS_BULB, alpha * 0.62f, full, OverlayTexture.NO_OVERLAY);
        emitBlob(pose, vc, center, 4.7f * pulse, 4.9f * pulse, 4.7f * pulse, PHOS_BULB, PHOS_STEM, PHOS_STEM, alpha * 0.28f, full, OverlayTexture.NO_OVERLAY);
    }

    // SR2 圖示量的（身體半寬 6 換算）：奶油黃圓盤 (241,211,153) 半徑 2.5、淡紫環 (167,159,225) 外半徑 3.3，圓心 fy −1.4；
    // 身體 (120,124,225)。嘴巴的左上角疊在圓盤上（臉的貼花在 FACE_Z 0.06 以上、order 3 後畫，蓋在圓盤上面）。
    private static final float[] PHOS_DISC = rgb(0xF1D399), PHOS_DISC_RING = rgb(0xA79FE1), PHOS_BODY_MIX = rgb(0x787CE1);
    private static final float PHOS_DISC_R = 2.5f, PHOS_RING_R = 3.3f, PHOS_DISC_Y = -1.4f, PHOS_DISC_DZ = 0.03f;

    /**
     * 肚子圓盤（RenderTypes.entityTranslucent(WHITE)，全亮）：一張貼在身體正面的極座標網格，dz 0.03
     * （比臉的貼花 0.06 低一層，不共平面）。圓盤邊緣、環的外緣各留 0.2 的柔邊；跟著發光節奏微微變亮。
     */
    private static void emitPhosphorBellyDisc(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, float animSec) {
        final float[] RS = {0f, 0.8f, 1.6f, 2.3f, 2.45f, 2.6f, 3.1f, 3.3f, 3.5f};
        final int SEG = 32;
        float pulse = 0.94f + 0.06f * (float) Math.sin(animSec * Math.PI * 1.4);
        int full = LightCoordsUtil.FULL_BRIGHT;
        int ov = OverlayTexture.NO_OVERLAY;
        float[][][] P = new float[RS.length][SEG][];
        float[][] col = new float[RS.length][];
        for (int i = 0; i < RS.length; i++) {
            float r = RS[i];
            float[] c;
            float a;
            // 使用者：「光芒太亮要再融入主色藍紫色一點」：圓盤混入 25～40% 身體藍紫、半透明一點，往外漸漸融進身體，
            // 淡紫環也混身體色、更淡；整片乘 0.9 不再是全亮的奶油色。
            float edge = SlimeBodyMesh.smoothstep(1.2f, 2.5f, r);
            if (r <= 2.35f) { c = mix(PHOS_DISC, PHOS_BODY_MIX, 0.25f + 0.15f * edge); a = 0.82f - 0.12f * edge; }
            else if (r < 2.65f) { c = mix(mix(PHOS_DISC, PHOS_BODY_MIX, 0.4f), mix(PHOS_DISC_RING, PHOS_BODY_MIX, 0.3f), (r - 2.35f) / 0.3f); a = 0.70f - 0.15f * (r - 2.35f) / 0.3f; }
            else if (r <= 3.15f) { c = mix(PHOS_DISC_RING, PHOS_BODY_MIX, 0.3f); a = 0.55f; }
            else { c = mix(PHOS_DISC_RING, PHOS_BODY_MIX, 0.3f); a = Math.max(0f, 0.55f * (3.5f - r) / 0.35f); }
            float k = (r < 2.5f ? pulse : 1f) * 0.9f;
            col[i] = new float[]{Math.min(1f, c[0] * k), Math.min(1f, c[1] * k), Math.min(1f, c[2] * k), a};
            for (int j = 0; j < SEG; j++) {
                double ang = 2 * Math.PI * j / SEG;
                float[] p = new float[3];
                SlimeBodyMesh.facePoint(r * (float) Math.cos(ang), PHOS_DISC_Y + r * 0.95f * (float) Math.sin(ang), PHOS_DISC_DZ, shellP, p);
                P[i][j] = p;
            }
        }
        for (int i = 0; i < RS.length - 1; i++) {
            for (int j = 0; j < SEG; j++) {
                int j1 = (j + 1) % SEG;
                float[][] q = {P[i][j], P[i + 1][j], P[i + 1][j1], P[i][j1]};
                float[][] qc = {col[i], col[i + 1], col[i + 1], col[i]};
                SlimeBodyMesh.Draw.quad(pose, vc, q[0], q[1], q[2], q[3], rgba(qc[0]), rgba(qc[1]), rgba(qc[2]), rgba(qc[3]), 0f, 1f, 0f, full, ov);
            }
        }
    }

    /**
     * 磷光肚子上的奶油色發光盤（使用者說明：是內部發光體，畫在表層上）——
     * 沿身體前方表面鋪一張放射漸層的發光貼片：中心最亮、往外柔和淡出，底部以圓弧收邊。
     */
    private static void emitPhosphorBellyGlow(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float animSec, float alpha) {
        final int RINGS = 8, SEG = 28;
        float pulse = 0.88f + 0.12f * (float) Math.sin(animSec * Math.PI * 1.4);
        float cx = 0f, cy = -1.9f, rx = 4.6f, ry = 4.1f;
        int full = LightCoordsUtil.FULL_BRIGHT;
        int ov = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        float[] hot = {1.0f, 0.98f, 0.86f}, warm = {0.98f, 0.86f, 0.56f};
        float[][][] P = new float[RINGS + 1][SEG][];
        float[][][] C = new float[RINGS + 1][SEG][];
        for (int i = 0; i <= RINGS; i++) {
            float r = i / (float) RINGS;
            float f = (float) Math.pow(Math.max(0f, 1f - r * r), 1.2) * pulse * alpha;
            float[] col = lerp3(hot, warm, r);
            for (int j = 0; j < SEG; j++) {
                double a = 2 * Math.PI * j / SEG;
                float fx = cx + rx * r * (float) Math.cos(a);
                float fy = cy + ry * r * (float) Math.sin(a);
                float[] p = new float[3];
                SlimeBodyMesh.facePoint(fx, fy, 0.06f, shellP, p);
                P[i][j] = p;
                C[i][j] = new float[]{col[0] * f, col[1] * f, col[2] * f, f};
            }
        }
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SEG; j++) {
                int j1 = (j + 1) % SEG;
                float[][] q = {P[i][j], P[i][j1], P[i + 1][j1], P[i + 1][j]};
                float[][] qc = {C[i][j], C[i][j1], C[i + 1][j1], C[i + 1][j]};
                SlimeBodyMesh.Draw.quad(pose, vc, q[0], q[1], q[2], q[3], rgba(qc[0]), rgba(qc[1]), rgba(qc[2]), rgba(qc[3]), 0f, 0f, -1f, full, ov);
                SlimeBodyMesh.Draw.quad(pose, vc, q[3], q[2], q[1], q[0], rgba(qc[3]), rgba(qc[2]), rgba(qc[1]), rgba(qc[0]), 0f, 0f, -1f, full, ov);
            }
        }
    }

    private static void emitPhosphorBulbHalos(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float azDeg, float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float pulse = 0.92f + 0.14f * (float) Math.sin(animSec * 4.2f);
        float[] glowHot = {1.0f, 0.97f, 0.82f};
        for (int side : new int[]{-1, 1}) {
            float[][] pts = phosphorAntennaTip(side, azDeg, animSec, shellP);
            float[] tip = pts[pts.length - 1];
            emitBlob(pose, vc, tip, 1.35f * pulse, 1.35f * pulse, 1.35f * pulse, glowHot, PHOS_BULB, PHOS_BULB, alpha * 0.58f, full, OverlayTexture.NO_OVERLAY);
            emitBlob(pose, vc, tip, 2.05f * pulse, 2.05f * pulse, 2.05f * pulse, PHOS_BULB, PHOS_STEM, PHOS_STEM, alpha * 0.24f, full, OverlayTexture.NO_OVERLAY);
        }
    }

    // SR2 phosphor_wings：兩片小葉形翅膀長在身體後上方（翅根 (±3.4, 8.3, +4.7)），往外上約 45° 伸到 (±8.4, 13.3, +6.2)，
    // 長 7.2、最寬 5.9（約 45% 處），翅面法線 (±0.76, −0.57, −0.32)。我們的身體頂部矮約 0.8，整片 y +0.7。
    private static final float[] PHOS_WING_ROOT = {3.4f, 9.0f, 4.7f}, PHOS_WING_TIP = {8.4f, 13.95f, 6.2f};
    private static final float[] PHOS_WING_N = {0.756f, -0.574f, -0.315f};

    private static void emitPhosphorWings(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float freqHz, int light, int overlay) {
        float flap = TRAIT_REST_POSE ? 0f : (float) Math.sin(animSec * 2.0 * Math.PI * freqHz) * 22f;
        int wingLight = LightCoordsUtil.lightCoordsWithEmission(light, 14);
        float[] veinCol = {0.98f, 0.98f, 1.0f};
        final int N = 8;
        for (int side : new int[]{-1, 1}) {
            float[] r = {side * PHOS_WING_ROOT[0], PHOS_WING_ROOT[1], PHOS_WING_ROOT[2]};
            float[] ax = {side * (PHOS_WING_TIP[0] - PHOS_WING_ROOT[0]), PHOS_WING_TIP[1] - PHOS_WING_ROOT[1], PHOS_WING_TIP[2] - PHOS_WING_ROOT[2]};
            float len = (float) Math.sqrt(ax[0] * ax[0] + ax[1] * ax[1] + ax[2] * ax[2]);
            float[] u = {ax[0] / len, ax[1] / len, ax[2] / len};
            float[] n = {side * PHOS_WING_N[0], PHOS_WING_N[1], PHOS_WING_N[2]};
            float[] w = SlimeBodyMesh.norm(n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0]);
            // 拍動：整片繞翅根的前後軸（z）轉
            float fa = (float) Math.toRadians(side * flap), cf = (float) Math.cos(fa), sf = (float) Math.sin(fa);
            float[][] L = new float[N + 1][], Rr = new float[N + 1][], M = new float[N + 1][];
            for (int k = 0; k <= N; k++) {
                float t = k / (float) N;
                float hw = 2.95f * (float) Math.sin(Math.PI * Math.pow(t, 0.75)) * (k == N ? 0f : 1f);
                float bow = 0.35f * (float) Math.sin(Math.PI * t);             // 翅面中間微拱
                float[][] pp = new float[3][];
                for (int e = -1; e <= 1; e++) {
                    float lx = u[0] * len * t + w[0] * hw * e + n[0] * bow;
                    float ly = u[1] * len * t + w[1] * hw * e + n[1] * bow;
                    float lz = u[2] * len * t + w[2] * hw * e + n[2] * bow;
                    float rx = lx * cf - ly * sf, ry = lx * sf + ly * cf;
                    pp[e + 1] = jelly(new float[]{r[0] + rx, r[1] + ry, r[2] + lz}, shellP);
                }
                L[k] = pp[0]; M[k] = pp[1]; Rr[k] = pp[2];
            }
            for (int k = 0; k < N; k++) {
                float t0 = k / (float) N, t1 = (k + 1) / (float) N;
                float a0 = 0.80f - 0.30f * t0, a1 = 0.80f - 0.30f * t1;
                float[] c0 = mix(PHOS_WING, PHOS_WING_HI, t0), c1 = mix(PHOS_WING, PHOS_WING_HI, t1);
                emitLitWingQuad(pose, vc, M[k], L[k], L[k + 1], M[k + 1], c0, a0, c1, a1, wingLight, overlay);
                emitLitWingQuad(pose, vc, M[k], M[k + 1], Rr[k + 1], Rr[k], c0, a0, c1, a1, wingLight, overlay);
            }
            // 中間一條亮白翅脈
            for (int k = 0; k < N - 1; k++) {
                emitStrand(pose, vc, M[k], M[k + 1], 0.08f, 0.06f, veinCol, wingLight, overlay);
            }
        }
    }

    /** 單片半透明漸層翅膜（render type 不剔除背面，兩面都看得到），法線一律 (0,1,0)，左右鏡像翅膀亮度一致。 */
    private static void emitLitWingQuad(PoseStack.Pose pose, VertexConsumer vc,
                                        float[] b0, float[] b1, float[] t1, float[] t0,
                                        float[] cBot, float aBot, float[] cTop, float aTop, int light, int overlay) {
        int bot = rgbInt(cBot, aBot), top = rgbInt(cTop, aTop);
        SlimeBodyMesh.Draw.quad(pose, vc, b0, b1, t1, t0, bot, bot, top, top, 0, 1, 0, light, overlay);
        // 使用者：「phospher 的翅膀不要閃爍」。以前這裡再畫一次反向的同一片（兩面重疊在同一個平面，半透明時一格灰一格白地閃）；
        // entityTranslucent 本來就兩面都畫，只要一片就好。
    }

    // =========================================================================
    //  4. COTTON — 直立花瓣形長兔耳 ＋ 葉片形兔鬚 ＋ 圓球尾巴（照 SR2 模型）
    // =========================================================================

    // 以下尺寸都量自 SR2 模型（sr2_resource/Assets/Mesh/LF_cotton_{ears,whiskers,tail}_LOD0.glb、LF_slime_cotton_body_LOD0.glb）：
    // SR2 身體寬 0.976，模組身體寬 12，所以 1 SR2 單位 ≈ 12.3 模組單位；SR2 的臉朝 +z，模組朝 -z。
    // 耳朵：直立的扁花瓣形，耳根窄、約 2/3 高處最寬、耳尖圓，兩耳內緣幾乎貼在一起；露出身體 9.8、寬 3.8、厚 1.2。
    private static final float[][] COTTON_EAR = earOutline(new float[][]{
            {0.30f, -1.2f}, {0.25f, 0.0f}, {0.20f, 1.2f}, {0.14f, 3.5f}, {0.10f, 4.7f}, {0.09f, 5.8f}, {0.15f, 6.9f},
            {0.28f, 8.1f}, {0.64f, 9.2f}, {1.75f, 9.78f}, {2.88f, 9.2f}, {3.23f, 8.1f}, {3.62f, 6.9f}, {3.81f, 5.8f},
            {3.84f, 4.7f}, {3.64f, 3.5f}, {3.22f, 1.2f}, {2.98f, 0.0f}, {2.70f, -1.2f}}, 34);
    // 鬍鬚（每側兩根）：{根 x,y,z, 尖 x,y,z, 最大半高, 最大半深}，相對於身體側面中點（6, 6, 0）。
    // 形狀是葉片：根部是尖的（埋在身體裡），往外變粗，約 80% 處最粗，尾端收圓；從上面看往後掃。
    private static final float[][] COTTON_WHISKERS = {
            {-2.4f, 0.65f, -2.45f, 3.2f, 2.20f, -1.10f, 0.50f, 0.52f},     // 上面那根：往上翹、比較長
            {-1.9f, 0.05f, -2.40f, 2.4f, 0.15f, -1.20f, 0.38f, 0.46f}};    // 下面那根：接近水平、比較短

    private static void emitCottonEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       float azDeg, float extraTiltDeg, float squash01, float animSec,
                                       float[] colMain, float[] colInner, int light, int overlay) {
        // 陰影色只比主色深一點點（使用者：陰影太深）
        final float[] rimSide = {colMain[0] * 0.97f, colMain[1] * 0.94f, colMain[2] * 0.89f};
        final float[] backCol = {colMain[0] * 0.98f, colMain[1] * 0.96f, colMain[2] * 0.93f};
        final float[] whiskDark = {colMain[0] * 0.97f, colMain[1] * 0.94f, colMain[2] * 0.89f};
        final float H = 9.78f;                       // 耳長（擺動用）
        final float FLOP = 15f, WAVE = 0.6f;         // 長耳朵：甩得比較大（使用者：不夠彈）
        float spread = azDeg > 32f ? 1.1f : 0f;      // 和其他頭飾（王冠等）共用頭頂時兩耳稍微分開
        final float ZF = -0.37f, ZB = 0.86f;         // 耳朵正面、背面（SR2：z +0.03 ~ -0.07）
        final float icx = 1.95f, icy = 4.6f;         // 內耳往這個中心縮
        int n = COTTON_EAR.length;
        float[] top = restAnchor(0f, 1f);
        SlimeBodyMesh.Params bp = shellP;
        for (int side : new int[]{-1, 1}) {
            float[][] B = eulerBasis(0f, 0f, (float) Math.toRadians(-side * (2f + extraTiltDeg * 0.7f)));
            float[] anchor = {top[0] + side * spread, top[1] - 0.15f, top[2]};
            float[][] F = new float[n][], K = new float[n][], I1 = new float[n][];
            for (int k = 0; k < n; k++) {
                float x = COTTON_EAR[k][0], y = COTTON_EAR[k][1];
                float x1 = icx + (x - icx) * 0.70f, y1 = icy + (y - icy) * 0.86f;
                float e = Math.max(0f, y) / H, e1 = Math.max(0f, y1) / H;
                F[k]  = flexPt(anchor, B, side * x, y, ZF, e, side, bp, FLOP, WAVE);
                K[k]  = flexPt(anchor, B, side * x, y, ZB, e, side, bp, FLOP, WAVE);
                I1[k] = flexPt(anchor, B, side * x1, y1, ZF + 0.30f, e1, side, bp, FLOP, WAVE);
            }
            float[] cF = flexPt(anchor, B, side * icx, icy, ZF + 0.38f, icy / H, side, bp, FLOP, WAVE);
            float[] cK = flexPt(anchor, B, side * icx, icy, ZB + 0.15f, icy / H, side, bp, FLOP, WAVE);
            for (int k = 0; k < n; k++) {
                int k2 = (k + 1) % n;
                emitDoubleQuad(pose, vc, F[k], F[k2], I1[k2], I1[k], colMain, 1f, light, overlay);     // 正面一圈耳緣
                emitDoubleQuad(pose, vc, I1[k], I1[k2], cF, I1[k], colInner, 1f, light, overlay);      // 內耳（微凹）；第 4 點重複第 1 點，反面的法線才算得出來
                emitDoubleQuad(pose, vc, K[k], K[k2], cK, K[k], backCol, 1f, light, overlay);          // 背面
                emitDoubleQuad(pose, vc, F[k], F[k2], K[k2], K[k], rimSide, 1f, light, overlay);       // 側邊厚度
            }

            // 鬍鬚
            float[] cheek = restAnchor(side * 90f, 0.5f);
            final int RN = 7, SD = 6;
            for (float[] w : COTTON_WHISKERS) {
                float[][] ring = new float[(RN + 1) * SD][];
                for (int i = 0; i <= RN; i++) {
                    float t = i / (float) RN;
                    float r = t < 0.8f ? smooth01(0f, 0.8f, t) : (float) Math.sqrt(Math.max(0f, 1f - (t - 0.8f) * (t - 0.8f) / 0.04f));
                    float cx = cheek[0] + side * (w[0] + (w[3] - w[0]) * t);
                    float cy = cheek[1] + w[1] + (w[4] - w[1]) * t;
                    float cz = cheek[2] + w[2] + (w[5] - w[2]) * t;
                    cy += t * t * 0.35f * (float) Math.sin(bp.t() * 3.1f - t * 2.0f + side);     // 鬍鬚尖輕輕抖
                    cy -= t * t * bp.stretch() * 5f;                                               // 跳起來往下拖、落地往上彈
                    for (int k = 0; k < SD; k++) {
                        double a = 2 * Math.PI * k / SD;
                        ring[i * SD + k] = jelly(new float[]{cx, cy + (float) Math.sin(a) * w[6] * r, cz + (float) Math.cos(a) * w[7] * r}, bp);
                    }
                }
                for (int i = 0; i < RN; i++) {
                    for (int k = 0; k < SD; k++) {
                        int k2 = (k + 1) % SD;
                        emitDoubleQuad(pose, vc, ring[i * SD + k], ring[i * SD + k2], ring[(i + 1) * SD + k2], ring[(i + 1) * SD + k],
                                k >= SD / 2 ? whiskDark : colMain, 1f, light, overlay);
                    }
                }
            }
        }
    }

    // 尾巴：SR2 是一顆圓球（半徑 0.197 → 2.4），球心在背後下方（高 2.45、身體中心往後 5.7），約一半埋在身體裡。
    private static void emitCottonPuffTail(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                           int light, int overlay) {
        float[] anchor = restAnchor(180f, 0.20f);
        float st = shellP.stretch();
        // 跟著身體變形；跳起來往下拖、球拉長，落地往上彈、球壓扁
        float[] center = jelly(new float[]{anchor[0], anchor[1] - st * 4f, anchor[2] - 0.2f}, shellP);
        float rh = 2.4f * (1f - st * 0.5f), rv = 2.4f * (1f + st * 1.0f);
        emitBlob(pose, vc, center, rh, rv, rh,
                new float[]{1.0f, 0.99f, 0.94f}, COTTON_PUFF, new float[]{0.98f, 0.93f, 0.80f}, 1f, light, overlay);
    }

    // =========================================================================
    //  5. ANGLER — SR2 往前彎的誘餌柄＋發光圓燈泡 ＋ 3 瓣深藍背鰭 ＋ 胸鰭 ＋ 三片水滴形尾鰭
    // =========================================================================

    // SR2 LF_angler_bait（×12/0.976＝我們沒變形的身體單位；前方 SR2 +z → 我們 −z，再除以 Angler 的橫向縮放 1.05）。
    // 柄從額頭上方長出，往前上方彎、最後幾乎水平伸到臉前，燈泡（直徑 3.2）掛在柄的末端。
    private static final float[][] ANGLER_STALK = {   // (前方距離, 高)
            {4.0f, 10.30f}, {4.6f, 10.90f}, {5.2f, 11.50f}, {6.0f, 12.25f},
            {6.8f, 12.75f}, {7.6f, 13.05f}, {8.5f, 13.25f}, {9.3f, 13.30f}};
    private static final float[] ANGLER_BULB = {10.55f, 13.19f};
    private static final float ANGLER_BULB_R = 1.58f;

    /** 柄的中心線（前 8 點）＋燈泡中心（最後 1 點），已套擺動、果凍二次擺動與身體變形。 */
    private static float[][] anglerLurePoints(float animSec, SlimeBodyMesh.Params shellP) {
        int n = ANGLER_STALK.length;
        float[][] out = new float[n + 1][];
        float by = ANGLER_STALK[0][1], bz = -ANGLER_STALK[0][0] / 1.05f;
        float bob = (float) Math.toRadians(5.0 * Math.sin(animSec * 2.8));   // 燈泡上下輕晃（繞柄根）
        float cb = (float) Math.cos(bob), sb = (float) Math.sin(bob);
        for (int i = 0; i <= n; i++) {
            float[] src = i < n ? ANGLER_STALK[i] : ANGLER_BULB;
            float e01 = i < n ? i / (float) (n - 1) : 1f;
            // 我們的身體靜止時有下垂（比 SR2 矮約 0.8）：柄越往外抬高一點、往前一點，燈泡才在 SR2 的位置
            float z = -src[0] / 1.05f - bz - 0.6f * e01, y = src[1] - by + 0.9f * e01;
            float[] p = {0f, by + y * cb + z * sb, bz + z * cb - y * sb};
            flex(p, e01, 0, shellP, 1.5f, 0.25f);   // 跳起來往後拖、落地往前甩
            out[i] = jelly(p, shellP);
        }
        return out;
    }

    private static void emitAnglerLureStem(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                           float animSec, int light, int overlay) {
        float[][] pts = anglerLurePoints(animSec, shellP);
        int n = ANGLER_STALK.length;
        float[][] axis = java.util.Arrays.copyOf(pts, n);
        axis[n - 1] = mid3(pts[n - 1], pts[n], 0.35f);   // 柄插進燈泡裡一點
        float[] r = new float[n];
        float[][] col = new float[n][];
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            r[i] = 0.42f - 0.16f * t;                     // SR2 柄：根部粗 0.84、末端 0.52
            col[i] = mix(darken(ANGLER_STEM, 0.86f), lighten(ANGLER_STEM, 0.25f), t);
        }
        emitTube(pose, vc, axis, r, col, light, overlay);
    }

    private static void emitAnglerLureLantern(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float animSec, int glowLight, int overlay) {
        float[][] pts = anglerLurePoints(animSec, shellP);
        float[] c = pts[pts.length - 1];
        // SR2 圖示：乳白發光心、外圈黃。法線全部朝上，整顆球不受面向明暗影響，看起來是自己在發光
        final int LAT = 8, LON = 14;
        float[] top = rgb(0xFFFBE2), bot = rgb(0xFFDE4A);
        for (int i = 0; i < LAT; i++) {
            double t0 = Math.PI * i / LAT - Math.PI / 2, t1 = Math.PI * (i + 1) / LAT - Math.PI / 2;
            float[] c0 = mix(bot, top, i / (float) LAT), c1 = mix(bot, top, (i + 1) / (float) LAT);
            for (int j = 0; j < LON; j++) {
                double p0 = 2 * Math.PI * j / LON, p1 = 2 * Math.PI * (j + 1) / LON;
                float[][] q = {blobPt(c, ANGLER_BULB_R, ANGLER_BULB_R, ANGLER_BULB_R, t0, p0),
                        blobPt(c, ANGLER_BULB_R, ANGLER_BULB_R, ANGLER_BULB_R, t1, p0),
                        blobPt(c, ANGLER_BULB_R, ANGLER_BULB_R, ANGLER_BULB_R, t1, p1),
                        blobPt(c, ANGLER_BULB_R, ANGLER_BULB_R, ANGLER_BULB_R, t0, p1)};
                int k0 = rgbInt(c0, 1f), k1 = rgbInt(c1, 1f);   // 繞向同 emitBlob（正面朝外）
                SlimeBodyMesh.Draw.quad(pose, vc, q[0], q[1], q[2], q[3], k0, k1, k1, k0, 0f, 1f, 0f, glowLight, overlay);
            }
        }
    }

    private static void emitAnglerLureHalo(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                           float animSec, float alpha) {
        float[][] pts = anglerLurePoints(animSec, shellP);
        float[] c = pts[pts.length - 1];
        float pulse = 0.92f + 0.10f * (float) Math.sin(animSec * Math.PI * 1.8);
        float r = ANGLER_BULB_R * 1.45f * pulse;
        float[] glow = rgb(0xFFD95A);
        emitBlob(pose, vc, c, r, r, r, glow, glow, glow, alpha * 0.45f, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private static float[] mid3(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    /** 沿中心線的圓管（每圈 8 點，平滑法線），r[i]＝半徑，col[i]＝顏色。 */
    private static void emitTube(PoseStack.Pose pose, VertexConsumer vc, float[][] axis, float[] r, float[][] col,
                                 int light, int overlay) {
        final int NJ = 8;
        int n = axis.length;
        float[][][] P = new float[n][NJ][];
        for (int i = 0; i < n; i++) {
            float[] a0 = axis[Math.max(0, i - 1)], a1 = axis[Math.min(n - 1, i + 1)];
            float[] t = SlimeBodyMesh.norm(a1[0] - a0[0], a1[1] - a0[1], a1[2] - a0[2]);
            float[] n1 = SlimeBodyMesh.norm(1f - t[0] * t[0], -t[0] * t[1], -t[0] * t[2]);   // x 軸去掉切線分量
            float[] n2 = {t[1] * n1[2] - t[2] * n1[1], t[2] * n1[0] - t[0] * n1[2], t[0] * n1[1] - t[1] * n1[0]};
            for (int j = 0; j < NJ; j++) {
                float ang = j * (float) (2.0 * Math.PI / NJ);
                float c = (float) Math.cos(ang) * r[i], s = (float) Math.sin(ang) * r[i];
                P[i][j] = new float[]{axis[i][0] + c * n1[0] + s * n2[0], axis[i][1] + c * n1[1] + s * n2[1],
                        axis[i][2] + c * n1[2] + s * n2[2]};
            }
        }
        emitRingGrid(pose, vc, P, axis, col, light, overlay);
    }

    /**
     * 環狀網格（i 沿軸、j 繞一圈首尾相接）：法線用相鄰頂點算、朝外（離開軸心 C[i]），
     * 每個四邊形依法線自己決定繞向，不管網格怎麼排都是正面朝外。
     */
    private static void emitRingGrid(PoseStack.Pose pose, VertexConsumer vc, float[][][] P, float[][] C, float[][] col,
                                     int light, int overlay) {
        float[][][] cij = new float[P.length][][];
        for (int i = 0; i < P.length; i++) {
            cij[i] = new float[P[0].length][];
            java.util.Arrays.fill(cij[i], col[i]);
        }
        emitRingGrid(pose, vc, P, C, cij, light, overlay);
    }

    /** 同上，但每個頂點各自一個顏色（col[i][j]）。 */
    private static void emitRingGrid(PoseStack.Pose pose, VertexConsumer vc, float[][][] P, float[][] C, float[][][] col,
                                     int light, int overlay) {
        emitRingGrid(pose, vc, P, C, col, light, overlay, false);
    }

    /**
     * outwardCcw = true：四邊形從外面看是逆時針（遊戲照這個方向打光，面才會亮）。
     * 舊的 false 會挑成從外面看順時針，打光整片變暗（Angler 葉子／尾鰭、Batty 耳朵／翅膀、Dervish 環、Tangle 花瓣、emitTube 都是）；
     * 已審過的外觀先不動，新修的零件用 true。
     */
    private static void emitRingGrid(PoseStack.Pose pose, VertexConsumer vc, float[][][] P, float[][] C, float[][][] col,
                                     int light, int overlay, boolean outwardCcw) {
        emitRingGrid(pose, vc, P, C, col, light, overlay, outwardCcw, 0f);
    }

    /**
     * upBias > 0：送給遊戲打光的法線往上偏（薄片透光，例如花瓣：從側面、下面看也不會整片變暗）；繞向仍照真正的法線決定。
     */
    private static void emitRingGrid(PoseStack.Pose pose, VertexConsumer vc, float[][][] P, float[][] C, float[][][] col,
                                     int light, int overlay, boolean outwardCcw, float upBias) {
        if (SlimeBodyMesh.Draw.far() && (P[0].length >= 8 && P[0].length % 2 == 0 || P.length >= 7)) {   // 遠處：每兩圈、每兩條取一條
            boolean around = P[0].length >= 8 && P[0].length % 2 == 0;
            int sj = around ? 2 : 1, si = P.length >= 7 ? 2 : 1, n = (P.length - 1 + si - 1) / si + 1, w = P[0].length / sj;
            float[][][] p = new float[n][w][], c = new float[n][w][];
            float[][] m = new float[n][];
            for (int i = 0; i < n; i++) {
                int k = Math.min(P.length - 1, i * si);   // 頭尾兩圈一定留著
                m[i] = C[k];
                for (int j = 0; j < w; j++) { p[i][j] = P[k][j * sj]; c[i][j] = col[k][j * sj]; }
            }
            P = p; C = m; col = c;
        }
        int ni = P.length, nj = P[0].length;
        float[][][] N = new float[ni][nj][];
        for (int i = 0; i < ni; i++) {
            for (int j = 0; j < nj; j++) {
                float[] u0 = P[Math.max(0, i - 1)][j], u1 = P[Math.min(ni - 1, i + 1)][j];
                float[] v0 = P[i][(j + nj - 1) % nj], v1 = P[i][(j + 1) % nj];
                float ux = u1[0] - u0[0], uy = u1[1] - u0[1], uz = u1[2] - u0[2];
                float vx = v1[0] - v0[0], vy = v1[1] - v0[1], vz = v1[2] - v0[2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                float[] out = {P[i][j][0] - C[i][0], P[i][j][1] - C[i][1], P[i][j][2] - C[i][2]};
                float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (l < 1e-5f) {   // 尖端（半徑 0）：沿軸往外
                    float[] o = i == ni - 1 ? C[Math.max(0, i - 1)] : C[Math.min(ni - 1, i + 1)];
                    nx = C[i][0] - o[0]; ny = C[i][1] - o[1]; nz = C[i][2] - o[2];
                } else if (nx * out[0] + ny * out[1] + nz * out[2] < 0) { nx = -nx; ny = -ny; nz = -nz; }
                N[i][j] = SlimeBodyMesh.norm(nx, ny, nz);
            }
        }
        int[] quads = new int[(ni - 1) * nj * 4], argb = new int[ni * nj];
        float[] pos = new float[ni * nj * 3], nrm = new float[ni * nj * 3];
        for (int i = 0; i < ni; i++) {
            for (int j = 0; j < nj; j++) {
                int k = i * nj + j;
                float[] nn = N[i][j];
                if (upBias > 0f) nn = SlimeBodyMesh.norm(nn[0], Math.abs(nn[1]) + upBias, nn[2]);
                System.arraycopy(P[i][j], 0, pos, k * 3, 3);
                System.arraycopy(nn, 0, nrm, k * 3, 3);
                argb[k] = rgbInt(col[i][j], 1f);
            }
        }
        int at = 0;
        for (int i = 0; i < ni - 1; i++) {
            for (int j = 0; j < nj; j++) {
                int j1 = (j + 1) % nj;
                float[] a = P[i][j], c = P[i + 1][j1];
                float[] b = P[i][j1], d = P[i + 1][j];
                float ex = c[0] - a[0], ey = c[1] - a[1], ez = c[2] - a[2];
                float fx = d[0] - b[0], fy = d[1] - b[1], fz = d[2] - b[2];   // 對角線叉積＝四邊形法線
                float qx = fy * ez - fz * ey, qy = fz * ex - fx * ez, qz = fx * ey - fy * ex;
                float[] nm = N[i][j];
                boolean turn = (qx * nm[0] + qy * nm[1] + qz * nm[2] < 0) != outwardCcw;
                quads[at++] = i * nj + j;
                quads[at++] = turn ? (i + 1) * nj + j : i * nj + j1;
                quads[at++] = (i + 1) * nj + j1;
                quads[at++] = turn ? i * nj + j1 : (i + 1) * nj + j;
            }
        }
        SlimeBodyMesh.Draw.mesh(pose, vc, quads, pos, nrm, argb, 0, null, light, overlay, null, 0f);
    }

    // SR2 LF_angler_topfin／sidefins：每片鰭是一片彎的葉子（根埋進身體）。
    // {根 xyz, 彎曲控制點 xyz, 尖 xyz, 最大半寬, 最大半厚, 寬方向 xyz}（沒變形的身體單位，前方 −z，已除以橫向縮放 1.05）
    private static final float[][] ANGLER_TOPFIN = {
            {0f, 10.6f, -2.7f,   0f, 13.62f, -1.75f,   0f, 13.75f, 1.40f,   1.20f, 0.64f,   0f, -0.77f, 0.64f},   // 前片
            {0f, 11.6f, -0.75f,  0f, 12.10f,  2.15f,   0f, 13.40f, 4.45f,   1.68f, 0.90f,   0f, -0.95f, 0.31f}};  // 後片（較大）
    private static final float[][] ANGLER_SIDEFIN = {   // 左邊（−x）；右邊鏡射
            {-3.46f, 3.34f, -2.27f,  -5.4f, 3.25f, -0.2f,   -6.90f, 3.55f, 2.14f,   1.12f, 0.62f,   0.33f, 0.93f, 0.18f},
            {-4.87f, 3.93f, -0.84f,  -5.7f, 4.25f,  0.6f,   -6.23f, 4.53f, 2.01f,   0.77f, 0.50f,  -0.55f, -0.83f, -0.08f}};
    // 葉形半徑（相對最大值），沿鰭長 0 → 1
    private static final float[][] ANGLER_LEAF_PROFILE = {
            {0.00f, 0.25f}, {0.10f, 0.55f}, {0.25f, 0.85f}, {0.45f, 1.00f}, {0.65f, 0.92f},
            {0.82f, 0.68f}, {0.93f, 0.40f}, {1.00f, 0.00f}};

    private static void emitAnglerDorsalFin(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                            boolean shiftBack, float[] finCol, int light, int overlay) {
        float zOff = shiftBack ? 1.6f : 0f;   // 和頭頂飾件（Honey 等）融合時往後讓
        for (float[] f : ANGLER_TOPFIN) emitAnglerLeaf(pose, vc, shellP, f, 1, zOff, 0.7f, finCol, 0.6f, 0.2f, light, overlay);   // +0.7：我們的身體靜止時比 SR2 矮
    }

    private static void emitAnglerPectoralFins(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                               float[] finCol, int light, int overlay) {
        for (int side : new int[]{-1, 1})
            for (float[] f : ANGLER_SIDEFIN) emitAnglerLeaf(pose, vc, shellP, f, side, 0f, 0f, finCol, 0.8f, 0.35f, light, overlay);
    }

    /** 一片彎葉形鰭：沿二次 Bézier 中心線，橫切面是橢圓（寬方向＝f 的寬方向、厚方向＝切線×寬方向），根暗尖亮。 */
    private static void emitAnglerLeaf(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, float[] f,
                                       int side, float zOff, float yOff, float[] finCol, float flop, float wave, int light, int overlay) {
        final int NJ = 10;
        float sx = side < 0 ? 1f : -1f;   // 資料是左邊（−x）；side=+1 鏡射到右邊。頂鰭 x≈0，side 傳 1 時鏡射也一樣
        if (f[0] == 0f && f[6] == 0f) sx = 1f;
        int ni = ANGLER_LEAF_PROFILE.length;
        float[][][] P = new float[ni][NJ][];
        float[][] C = new float[ni][];
        float[][] col = new float[ni][];
        float[] cRoot = darken(finCol, 0.80f), cTip = lighten(finCol, 0.22f);
        float[] wd = {f[11] * sx, f[12], f[13]};
        for (int i = 0; i < ni; i++) {
            float t = ANGLER_LEAF_PROFILE[i][0], k = ANGLER_LEAF_PROFILE[i][1];
            float u = 1 - t;
            float[] c = new float[3], d = new float[3];
            for (int a = 0; a < 3; a++) {
                c[a] = u * u * f[a] + 2 * u * t * f[3 + a] + t * t * f[6 + a];
                d[a] = 2 * u * (f[3 + a] - f[a]) + 2 * t * (f[6 + a] - f[3 + a]);
            }
            c[0] *= sx; d[0] *= sx; c[2] += zOff; c[1] += yOff * t;
            float[] tg = SlimeBodyMesh.norm(d[0], d[1], d[2]);
            float dw = wd[0] * tg[0] + wd[1] * tg[1] + wd[2] * tg[2];
            float[] w = SlimeBodyMesh.norm(wd[0] - dw * tg[0], wd[1] - dw * tg[1], wd[2] - dw * tg[2]);
            float[] th = {tg[1] * w[2] - tg[2] * w[1], tg[2] * w[0] - tg[0] * w[2], tg[0] * w[1] - tg[1] * w[0]};
            float hw = f[9] * k, ht = f[10] * k;
            for (int j = 0; j < NJ; j++) {
                float ang = j * (float) (2.0 * Math.PI / NJ);
                float cw = (float) Math.cos(ang) * hw, st = (float) Math.sin(ang) * ht;
                float[] p = {c[0] + cw * w[0] + st * th[0], c[1] + cw * w[1] + st * th[1], c[2] + cw * w[2] + st * th[2]};
                flex(p, t, side, shellP, flop, wave);
                P[i][j] = jelly(p, shellP);
            }
            float[] cp = c.clone();
            flex(cp, t, side, shellP, flop, wave);
            C[i] = jelly(cp, shellP);
            col[i] = t < 0.5f ? mix(cRoot, finCol, t / 0.5f) : mix(finCol, cTip, (t - 0.5f) / 0.5f);
        }
        emitRingGrid(pose, vc, P, C, col, light, overlay);
    }

    // SR2 LF_angler_tail：三片水滴形長鰭從身體後下方同一點往後散開（(前方距離, 高)；根 → 尖）
    private static final float[][][] ANGLER_TAIL_LOBES = {
            {{-0.25f, 2.44f}, {-11.78f, 5.82f}},   // 中（最長 12.0）
            {{-0.87f, 2.55f}, {-9.86f, 6.71f}},    // 上
            {{-1.20f, 2.26f}, {-10.99f, 3.76f}}};  // 下
    private static final float[] ANGLER_TAIL_MAXR = {1.37f, 1.35f, 1.35f};
    // 水滴形半徑（相對最大值），沿鰭長 0 → 1；SR2 量的寬度：根 0.9、到 75% 最寬 2.7、尾端圓
    private static final float[][] ANGLER_TAIL_PROFILE = {
            {0.00f, 0.30f}, {0.06f, 0.34f}, {0.16f, 0.40f}, {0.26f, 0.58f}, {0.36f, 0.74f}, {0.46f, 0.82f},
            {0.56f, 0.90f}, {0.66f, 0.95f}, {0.76f, 1.00f}, {0.85f, 0.94f}, {0.92f, 0.78f}, {0.97f, 0.50f},
            {1.00f, 0.00f}};

    private static void emitAnglerTailFin(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float[] finCol, int light, int overlay) {
        final int NJ = 10;
        float wag = (float) Math.toRadians(14.0 * Math.sin(animSec * 2.0 * Math.PI * 1.2));
        float[] cRoot = darken(finCol, 0.78f), cTip = lighten(finCol, 0.20f);
        for (int l = 0; l < ANGLER_TAIL_LOBES.length; l++) {
            float[][] lobe = ANGLER_TAIL_LOBES[l];
            float r0z = -lobe[0][0] / 1.05f, r0y = lobe[0][1];
            float dz = -lobe[1][0] / 1.05f - r0z, dy = lobe[1][1] - r0y;
            float len = (float) Math.sqrt(dz * dz + dy * dy);
            float tz = dz / len, ty = dy / len;          // 鰭長方向（在 yz 平面）
            float n2z = -ty, n2y = tz;                   // 鰭的高度方向
            int ni = ANGLER_TAIL_PROFILE.length;
            float[][][] P = new float[ni][NJ][];
            float[][] C = new float[ni][];
            float[][] col = new float[ni][];
            for (int i = 0; i < ni; i++) {
                float t = ANGLER_TAIL_PROFILE[i][0], rr = ANGLER_TAIL_PROFILE[i][1] * ANGLER_TAIL_MAXR[l];
                float a = wag * t * t;                   // 從根部往尾端越擺越大
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                for (int j = 0; j <= NJ; j++) {
                    if (j == NJ) break;
                    float ang = j * (float) (2.0 * Math.PI / NJ);
                    float lx = (float) Math.cos(ang) * rr * 0.82f;   // 側面稍扁
                    float lh = (float) Math.sin(ang) * rr;
                    float z = r0z + tz * len * t + n2z * lh, y = r0y + ty * len * t + n2y * lh;
                    float zr = z - r0z;                  // 繞根部的 y 軸左右擺
                    float[] p = {lx * ca + zr * sa, y, r0z + zr * ca - lx * sa};
                    flex(p, t, 0, shellP, 1.6f, 0.15f);
                    P[i][j] = jelly(p, shellP);
                }
                float zr = tz * len * t;
                float[] cp = {zr * sa, r0y + ty * len * t, r0z + zr * ca};
                flex(cp, t, 0, shellP, 1.6f, 0.15f);
                C[i] = jelly(cp, shellP);
                col[i] = t < 0.5f ? mix(cRoot, finCol, t / 0.5f) : mix(finCol, cTip, (t - 0.5f) / 0.5f);
            }
            emitRingGrid(pose, vc, P, C, col, light, overlay);
        }
    }

    // =========================================================================
    //  6. BATTY — 寬大圓頂蝙蝠耳 ＋ 3 骨扇形深紫蝙蝠翼
    // =========================================================================

    // SR2 LF_bat_body：耳朵是身體模型本身長出來的實心圓錐（不是另外黏的薄片），頂端離地 15.84（沒變形的身體單位）。
    // 每一列：{高 y, 中心離中線 x, 中心前後 z（SR2 前方為 +，這裡已換成我們的 −z 為前）, 半寬 x, 半長 z}，右耳；左耳鏡射。
    // 9～11 的幾圈埋在身體裡，讓耳根往下攤開、和身體連成一塊。
    private static final float[][] BATTY_EAR_RINGS = {
            {8.3f, 4.75f, 1.85f, 1.30f, 1.70f}, {9.2f, 4.30f, 1.95f, 2.15f, 2.30f}, {10.2f, 3.90f, 1.95f, 2.60f, 2.40f},
            {11.1f, 3.66f, 1.88f, 2.65f, 2.22f}, {12.0f, 3.46f, 1.79f, 2.45f, 2.02f}, {13.0f, 3.28f, 1.67f, 2.13f, 1.77f},
            {14.0f, 2.98f, 1.47f, 1.73f, 1.44f}, {15.0f, 2.63f, 1.20f, 1.17f, 1.00f}, {15.6f, 2.37f, 1.05f, 0.60f, 0.56f},
            {15.84f, 2.30f, 1.00f, 0f, 0f}};

    private static void emitBattyEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      float azDeg, float extraTiltDeg, float[] colMain, float[] colInner,
                                      int light, int overlay) {
        final int NJ = 16, NI = BATTY_EAR_RINGS.length;
        float tilt = (float) Math.tan(Math.toRadians(extraTiltDeg));
        float push = Math.max(0f, azDeg - 34f) * 0.08f;   // 和觸角同時出現時耳朵往外讓一點
        // 耳朵是不透明的，身體是半透明果凍（底下透光、上面有柔光）：外側調亮一階，看起來才和身體同一塊
        float[] colBase = lighten(colMain, 0.22f), colTip = lighten(colMain, 0.30f);
        for (int side : new int[]{-1, 1}) {
            float[][][] P = new float[NI][NJ][];
            float[][] C = new float[NI][];
            float[][][] col = new float[NI][NJ][];
            for (int i = 0; i < NI; i++) {
                float[] r = BATTY_EAR_RINGS[i];
                // 我們的身體靜止時比 SR2 矮一點（下垂）：露出來的耳朵往上補一點，耳尖才到 SR2 的高度
                float e01 = Math.max(0f, (r[0] - 11.1f) / (15.84f - 11.1f));
                float y = r[0] + 1.5f * e01;
                float lean = (y - 11f) * tilt + push;
                for (int j = 0; j < NJ; j++) {
                    double th = 2 * Math.PI * j / NJ;
                    float ox = (float) Math.cos(th), oz = (float) Math.sin(th);   // oz＞0＝往前
                    float[] p = {side * (r[1] + lean + r[3] * ox), y, r[2] - r[4] * oz};
                    flex(p, e01, side, shellP, 0.9f, 0.12f);
                    P[i][j] = jelly(p, shellP);
                    // 耳朵內側（朝前、略朝內）顏色深：SR2 的 LF_bat_ears 內耳膜
                    float face = -0.38f * ox + 0.93f * oz;
                    float inner = smooth01(0.15f, 0.65f, face) * smooth01(11.3f, 12.4f, r[0]) * (1f - smooth01(15.2f, 15.84f, r[0]));
                    float[] outer = mix(colBase, colTip, smooth01(13.5f, 15.84f, r[0]));
                    col[i][j] = mix(outer, colInner, inner);
                }
                float[] c = {side * (r[1] + lean), y, r[2]};
                flex(c, e01, side, shellP, 0.9f, 0.12f);
                C[i] = jelly(c, shellP);
            }
            emitRingGrid(pose, vc, P, C, col, light, overlay);
        }
    }

    // SR2 LF_bat_wing（放在 bone_alt_wing：側邊、斜上，位置照骨架推測）：一片彎的葉形翼膜，
    // 根在身體側面（離中線 5.6、高 6.2、往後 1.4），往外 8.8 格、往上翹約 30°，最寬 4.4（中段），厚約 0.6，中間往後上方拱 0.7。
    // 每一列：{沿翼長 0→1, 上緣, 下緣, 拱起}（翼弦方向的距離）
    private static final float[][] BATTY_WING_PROFILE = {
            {0.00f, 0.00f, 0.00f, 0.00f}, {0.10f, 1.05f, -0.21f, 0.26f}, {0.20f, 1.71f, -0.44f, 0.44f},
            {0.30f, 2.24f, -0.77f, 0.57f}, {0.40f, 2.56f, -1.18f, 0.66f}, {0.50f, 2.84f, -1.59f, 0.72f},
            {0.60f, 2.58f, -1.09f, 0.70f}, {0.70f, 2.20f, -0.70f, 0.64f}, {0.80f, 1.61f, -0.38f, 0.51f},
            {0.90f, 0.85f, -0.18f, 0.28f}, {1.00f, 0.00f, 0.00f, 0.00f}};
    private static final float BATTY_WING_LEN = 9.2f;

    private static void emitBattyWings(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       float animSec, float freqHz, float[] wingCol, float[] boneCol,
                                       int light, int overlay) {
        final int NJ = 12, NI = BATTY_WING_PROFILE.length;
        // 拍動：繞根部的前後軸上下拍；落地壓扁時往下甩、跳起來往上收（審圖拍照時擺回 SR2 靜止姿勢）
        float flap = TRAIT_REST_POSE ? 0f
                : 26f * (float) Math.sin(animSec * 2.0 * Math.PI * freqHz) - shellP.stretch() * 40f;
        float[] colRoot = darken(wingCol, 0.82f), colTip = lighten(wingCol, 0.12f), colEdge = boneCol;
        for (int side : new int[]{-1, 1}) {
            float[] root = {side * 5.6f, 6.21f + 0.8f, 1.39f};   // 身體靜止下垂比 SR2 矮約 0.8：翅根跟著抬高
            float[] ax = {side * 0.857f, 0.502f, 0.117f};
            float[] ch = {-side * 0.326f, 0.703f, -0.632f};
            float[] nm = {-side * 0.399f, 0.503f, 0.766f};
            float fr = (float) Math.toRadians(flap), cf = (float) Math.cos(fr), sf = (float) Math.sin(fr);
            float[][][] P = new float[NI][NJ][];
            float[][] C = new float[NI][];
            float[][][] col = new float[NI][NJ][];
            for (int i = 0; i < NI; i++) {
                float[] w = BATTY_WING_PROFILE[i];
                float a = w[0] * BATTY_WING_LEN, mid = (w[1] + w[2]) * 0.5f, half = (w[1] - w[2]) * 0.5f;
                float th0 = 0.30f * (float) Math.sqrt(Math.max(0f, w[1] - w[2]) / 4.43f);   // 中間厚、邊緣薄
                float[] base = mix(colRoot, colTip, w[0]);
                for (int j = 0; j < NJ; j++) {
                    double t = 2 * Math.PI * j / NJ;
                    float cb = (float) Math.cos(t), sb = (float) Math.sin(t);
                    float b = mid + half * cb;                 // cb=1 上緣、−1 下緣
                    float c = w[3] * (1f - 0.35f * cb * cb) + th0 * sb;
                    P[i][j] = wingPt(root, ax, ch, nm, a, b, c, side, cf, sf, w[0], shellP);
                    col[i][j] = mix(base, colEdge, smooth01(0.55f, 0.95f, cb) * 0.85f);   // 上緣的骨架深色
                }
                C[i] = wingPt(root, ax, ch, nm, a, mid, w[3], side, cf, sf, w[0], shellP);
            }
            emitRingGrid(pose, vc, P, C, col, light, overlay);
        }
    }

    /** 翅膀局部座標 (沿翼長 a、翼弦 b、法線 c) → 拍動（繞根部前後軸）→ 果凍二次擺動 → 跟身體變形。 */
    private static float[] wingPt(float[] root, float[] ax, float[] ch, float[] nm, float a, float b, float c,
                                  int side, float cf, float sf, float e01, SlimeBodyMesh.Params shellP) {
        float dx = ax[0] * a + ch[0] * b + nm[0] * c, dy = ax[1] * a + ch[1] * b + nm[1] * c, dz = ax[2] * a + ch[2] * b + nm[2] * c;
        float ox = side * dx;   // 往外為正
        float rx = ox * cf - dy * sf, ry = ox * sf + dy * cf;   // 往上拍＝往外的部分往上轉
        float[] p = {root[0] + side * rx, root[1] + ry, root[2] + dz};
        flex(p, e01, side, shellP, 1.2f, 0.18f);
        return jelly(p, shellP);
    }

    // =========================================================================
    //  7. FLUTTER — 深靛藍 S 形長觸角 ＋ 圓潤帝王蝶花瓣翼（翅脈分格＋外緣白點＋Largo 自動染色）
    // =========================================================================

    private static void emitFlutterAntennae(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                            float azDeg, float animSec, int light, int overlay) {
        float[] hi = lighten(FLUT_VEIN, 0.18f);
        float[] lo = darken(FLUT_VEIN, 0.75f);
        for (int side : new int[]{-1, 1}) {
            float[] cur = surfaceAnchor(side * Math.max(azDeg, 18f), 0.92f, shellP);
            cur[1] -= 0.30f;
            float sway = (float) Math.sin(animSec * 2.4 + side * 0.7) * 5f;
            float[] rolls   = {10f, 18f, 10f, 22f, 34f};
            float[] pitches = {-10f, -14f, -8f, -18f, -26f};
            float[] rads    = {0.30f, 0.28f, 0.26f, 0.34f, 0.42f};
            for (int i = 0; i < 5; i++) {
                float[][] b = eulerBasis(0f, (float) Math.toRadians(pitches[i] + sway * 0.3f),
                        (float) Math.toRadians(-side * (rolls[i] + sway * 0.2f)));
                float segL = 1.25f;
                float r1 = (i < 4) ? rads[i + 1] : 0.24f;
                emitTaperedBox(pose, vc, cur, b, rads[i], rads[i], r1, r1, segL + 0.08f,
                        FLUT_VEIN, hi, lo, light, overlay);
                cur = addScaled(cur, b[1], segL);
            }
        }
    }

    // SR2 模型（LF_flutterfly_wing_L/R、prefab 的 bone_wing）：翅膀根在背上肩膀（方位 135°、高 0.79），
    // 一片往上 17 格、往後 12 格，比身體還大；靜止時兩片直立貼在背上，飛的時候繞前後軸往外張開。
    // 形狀交給貼圖 flutter_wing.png（32×48，往後 back -0.75～11.5、往上 up -4～14.4；由 paint_flutter_wing.py 照 SR2 遮罩畫），
    // 幾何是一張 6×9 格的彎曲薄片：往上越高越往內收（SR2 模型的杯形）。
    private static final net.minecraft.resources.Identifier FLUT_WING_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/flutter_wing.png");
    private static final float FW_B0 = -0.75f, FW_B1 = 11.5f, FW_U0 = -4.0f, FW_U1 = 14.38f;
    private static final float FW_U_MAX = 32f / 64f, FW_V_MAX = 48f / 64f;
    private static final float FW_PITCH_C = (float) Math.cos(Math.toRadians(14)), FW_PITCH_S = (float) Math.sin(Math.toRadians(14));
    /** 審圖拍照用（環境變數 MCSLIME_TRAIT_REST_POSE=1）：特徵擺成 SR2 模型的靜止姿勢，才能和 SR2 四視圖同姿勢疊圖。 */
    private static final boolean TRAIT_REST_POSE = System.getenv("MCSLIME_TRAIT_REST_POSE") != null;

    private static void emitFlutterWings(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         float animSec, float freqHz, float[] tint, int light, int overlay) {
        // 拍動：慢慢張合（張開 30°～68°，從正面也看得到翅面），落地壓扁時往外甩、跳起來時收攏
        float beat = 0.5f + 0.5f * (float) Math.sin(animSec * 2.0 * Math.PI * freqHz);
        float open = 30f + 38f * beat - shellP.stretch() * 60f;
        if (TRAIT_REST_POSE) open = 4f;   // 審圖用：和 SR2 模型同姿勢（翅膀直立收合）
        int wingLight = LightCoordsUtil.lightCoordsWithEmission(light, 6);   // 薄膜透光，背光面也不會整片發黑
        final int NB = 6, NU = 9;
        for (int side : new int[]{-1, 1}) {
            float[] root = restAnchor(side * 135f, 0.79f);
            root[0] -= side * 0.35f;   // 翼根埋進身體一點，張開時不會露縫
            double th = Math.toRadians(open);
            float ct = (float) Math.cos(th), st = (float) Math.sin(th);
            float[][] g = new float[(NB + 1) * (NU + 1)][];
            for (int j = 0; j <= NU; j++) {
                float up = FW_U0 + (FW_U1 - FW_U0) * j / NU;
                float cup = -0.9f - 0.6f * (float) Math.sin(Math.PI * net.minecraft.util.Mth.clamp(up / 13f, 0f, 1f));   // 往內收的杯形
                for (int i = 0; i <= NB; i++) {
                    float back = FW_B0 + (FW_B1 - FW_B0) * i / NB;
                    float out = cup * (0.6f + 0.4f * net.minecraft.util.Mth.clamp(back / 10f, 0f, 1f));
                    // 整片往前立起 14°（對齊 SR2 側面疊圖：翅尖比我們高約 6 格、翅膀比較直立）
                    // 再放大 1.12 倍：靜止時身體往下壓（sag），翼根跟著變低，SR2 側面疊圖翅尖仍高約 4 格
                    float bk = (back * FW_PITCH_C - up * FW_PITCH_S) * 1.12f, upp = (up * FW_PITCH_C + back * FW_PITCH_S) * 1.12f;
                    // 繞前後軸（z）往外轉 open 度：out 朝外、up 朝上
                    float ox = out * ct + upp * st, oy = -out * st + upp * ct;
                    float[] p = {root[0] + side * ox, root[1] + oy, root[2] + bk};
                    float e01 = net.minecraft.util.Mth.clamp((float) Math.sqrt(back * back + up * up) / 17f, 0f, 1f);
                    flex(p, e01, side, shellP, 4.0f, 0.25f);
                    g[j * (NB + 1) + i] = jelly(p, shellP);
                }
            }
            for (int j = 0; j < NU; j++) {
                for (int i = 0; i < NB; i++) {
                    float[] a = g[j * (NB + 1) + i], b = g[j * (NB + 1) + i + 1], c = g[(j + 1) * (NB + 1) + i + 1], d = g[(j + 1) * (NB + 1) + i];
                    float u0 = FW_U_MAX * i / NB, u1 = FW_U_MAX * (i + 1) / NB;
                    float v0 = FW_V_MAX * (1f - (float) j / NU), v1 = FW_V_MAX * (1f - (float) (j + 1) / NU);
                    float[] ua = {u0, v0}, ub = {u1, v0}, uc = {u1, v1}, ud = {u0, v1};
                    putQuadUVTint(pose, vc, a, b, c, d, ua, ub, uc, ud, tint, wingLight, overlay);
                    putQuadUVTint(pose, vc, d, c, b, a, ud, uc, ub, ua, tint, wingLight, overlay);
                }
            }
        }
    }

    private static void putQuadUVTint(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                      float[] ua, float[] ub, float[] uc, float[] ud, float[] tint, int light, int overlay) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = d[0] - a[0], vy = d[1] - a[1], vz = d[2] - a[2];
        float[] n = SlimeBodyMesh.norm(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        int col = rgbInt(tint, 1f);
        SlimeBodyMesh.Draw.quad(pose, vc, a, b, c, d, ua, ub, uc, ud, col, col, col, col, n[0], n[1], n[2], light, overlay);
    }

    // =========================================================================
    //  8. RINGTAIL — 圓滾滾浣熊耳 ＋ 巨大直立環紋膠囊尾（對照實機背面截圖）
    // =========================================================================

    // SR2 LF_ringtail_ears：小而圓的杯狀浣熊耳，正面淺棕內耳、背面身體色；耳根插進身體。
    private static final float[][] RT_EAR = earOutline(new float[][]{
            {-1.6f, -2.4f}, {-1.8f, -0.2f}, {-1.6f, 1.5f}, {-0.9f, 2.8f}, {0.1f, 3.5f},
            {1.1f, 3.2f}, {1.8f, 2.2f}, {2.1f, 0.6f}, {2.0f, -0.8f}, {1.8f, -2.4f}}, 30);

    /** Catmull-Rom 取樣一條封閉耳朵輪廓（最後一點接回第一點＝埋在身體裡的底邊）。 */
    private static float[][] earOutline(float[][] c, int nOut) {
        int segs = c.length - 1;
        float[][] out = new float[nOut + 1][];
        for (int k = 0; k <= nOut; k++) {
            float g = k * segs / (float) nOut;
            int i = Math.min((int) g, segs - 1);
            float t = g - i;
            float[] p0 = c[Math.max(i - 1, 0)], p1 = c[i], p2 = c[i + 1], p3 = c[Math.min(i + 2, segs)];
            float[] q = new float[2];
            for (int a = 0; a < 2; a++)
                q[a] = 0.5f * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t * t
                        + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t * t * t);
            out[k] = q;
        }
        return out;
    }

    // 貼圖座標：耳朵正面在 (32..48, 0..16)、背面在 (48..64, 0..16)；局部 x∈[-2.2,2.4]、y∈[-2.6,3.8]
    private static float rtEarU(float x, boolean back) { return ((back ? 48f : 32f) + (x + 2.2f) / 4.6f * 16f) / 64f; }
    private static float rtEarV(float y) { return ((3.8f - y) / 6.4f * 16f) / 32f; }

    private static void emitRingtailEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         float azDeg, float extraTiltDeg, float[] colMain, float[] colInner,
                                         int light, int overlay, float inflate, float alpha, boolean tex) {
        final float[] rim = colMain, rimSide = darken(colMain, 0.84f), back = colMain, backDark = darken(colMain, 0.80f);
        final float[] inner = colInner, innerDeep = darken(colInner, 0.88f);
        final float T = 0.40f + inflate;       // 耳朵半厚
        final float cxE = 0.2f, cyE = 1.3f;    // 正面內凹的中心
        final float grow = 1f + inflate * 0.6f;
        int n = RT_EAR.length;
        for (int side : new int[]{-1, 1}) {
            float[] anchor = surfaceAnchor(side * azDeg, 0.86f, shellP);
            float ah = (float) Math.hypot(anchor[0], anchor[2]);
            if (ah > 1e-3f) { anchor[0] -= anchor[0] / ah * 0.4f; anchor[2] -= anchor[2] / ah * 0.4f; }
            anchor[1] -= 0.2f;
            float[][] B = eulerBasis((float) Math.toRadians(-side * 10f), (float) Math.toRadians(6f),
                    (float) Math.toRadians(-side * (24f + extraTiltDeg)));
            float[][] F = new float[n][], K = new float[n][], I1 = new float[n][];
            float[][] uF = new float[n][], uK = new float[n][], uI = new float[n][];
            for (int k = 0; k < n; k++) {
                float x = RT_EAR[k][0] * grow, y = RT_EAR[k][1] * grow;
                float bend = 0.03f * y * y;
                float x1 = cxE + (x - cxE) * 0.58f, y1 = cyE + (y - cyE) * 0.58f - 0.25f;
                F[k]  = offsetLocal(anchor, B, side * x, y, -T + bend);
                K[k]  = offsetLocal(anchor, B, side * x, y, T + bend);
                I1[k] = offsetLocal(anchor, B, side * x1, y1, -T * 0.2f + 0.03f * y1 * y1);
                uF[k] = new float[]{rtEarU(x, false), rtEarV(y)};
                uK[k] = new float[]{rtEarU(x, true), rtEarV(y)};
                uI[k] = new float[]{rtEarU(x1, false), rtEarV(y1)};
            }
            float[] cF = offsetLocal(anchor, B, side * cxE, cyE - 0.3f, 0.16f + 0.03f * cyE * cyE);
            float[] cK = offsetLocal(anchor, B, side * cxE, cyE, T + 0.35f + 0.03f * cyE * cyE);
            float[] ucF = {rtEarU(cxE, false), rtEarV(cyE - 0.3f)}, ucK = {rtEarU(cxE, true), rtEarV(cyE)};
            for (int k = 0; k < n; k++) {
                int k2 = (k + 1) % n;
                boolean bottom = k == n - 1;
                if (tex) {
                    emitDoubleQuadUV(pose, vc, F[k], F[k2], I1[k2], I1[k], uF[k], uF[k2], uI[k2], uI[k], alpha, light, overlay);
                    emitDoubleQuadUV(pose, vc, I1[k], I1[k2], cF, cF, uI[k], uI[k2], ucF, ucF, alpha, light, overlay);
                    emitDoubleQuadUV(pose, vc, K[k], K[k2], cK, cK, uK[k], uK[k2], ucK, ucK, alpha, light, overlay);
                    emitDoubleQuadUV(pose, vc, F[k], F[k2], K[k2], K[k], uF[k], uF[k2], uK[k2], uK[k], alpha, light, overlay);
                    continue;
                }
                emitDoubleQuad(pose, vc, F[k], F[k2], I1[k2], I1[k], rim, alpha, light, overlay);          // 正面外框（身體色）
                emitDoubleQuad(pose, vc, I1[k], I1[k2], cF, cF, k % 2 == 0 ? inner : innerDeep, alpha, light, overlay);   // 內耳
                emitDoubleQuad(pose, vc, K[k], K[k2], cK, cK, back, alpha, light, overlay);                // 背面
                emitDoubleQuad(pose, vc, F[k], F[k2], K[k2], K[k], bottom ? backDark : rimSide, alpha, light, overlay);
            }
        }
    }

    // SR2 LF_ringtail_tail：粗大的蛋形環紋尾巴。比例照 SR2：伸出身體後約 1.5 個身體寬（≈17.5 px），
    // 最粗在 2/3 處（直徑 ≈ 0.7 個身體寬），尾根細、末端圓。活著時從背後下方往上立起；
    // 變石頭時（stone 0→1）尾巴往前捲，石像時整條蓋在頭頂上（SR2 LF_ringtail_stone 的姿勢）。
    private static final float[][] RT_TAIL_PROF = {{0f, 1.6f}, {0.12f, 2.2f}, {0.27f, 3.1f}, {0.42f, 3.8f}, {0.57f, 4.2f},
            {0.72f, 4.3f}, {0.86f, 3.9f}, {0.95f, 2.6f}, {1.0f, 0.0f}};
    private static final float[][] RT_TAIL_BANDS = {{0.20f, 0.29f}, {0.42f, 0.51f}, {0.63f, 0.72f}};

    private static float rtTailRadius(float s) {
        float[][] p = RT_TAIL_PROF;
        for (int i = 1; i < p.length; i++)
            if (s <= p[i][0]) return p[i - 1][1] + (p[i][1] - p[i - 1][1]) * (s - p[i - 1][0]) / (p[i][0] - p[i - 1][0]);
        return 0f;
    }

    private static float smooth01(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    private static void emitRingtailTail(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         float animSec, float stone, float[] colMain, float[] colBand,
                                         int light, int overlay, float inflate, float alpha, boolean tex) {
        final int N = 26, SIDES = 10;
        final float L = 17.5f;
        float[] root = surfaceAnchor(180f, 0.24f, shellP);
        float curl = smooth01(0f, 1f, stone);
        root[2] -= 1.4f - 0.8f * curl;                     // 尾根埋進身體（石像時稍微往後，讓尾巴貼著背立起來）
        float wag = (1f - curl) * (float) Math.sin(animSec * 2.0 * Math.PI * 0.5) * 7f;
        float cyaw = (float) Math.cos(Math.toRadians(wag)), syaw = (float) Math.sin(Math.toRadians(wag));
        float[][] ring = new float[(N + 1) * SIDES][];
        float y = root[1], z = root[2], x = root[0];
        float[] sAt = new float[N + 1];
        for (int i = 0; i <= N; i++) {
            float s = i / (float) N;
            float live = 32f + 50f * smooth01(0f, 0.5f, s);
            float st = 78f + 165f * Math.max(0f, s - 0.22f) / 0.78f;   // SR2 石像：貼著背立起，繞過頭頂，尾尖停在臉上方
            double phi = Math.toRadians(live + (st - live) * curl);
            // 切線（+z＝往後，y＝往上），再整條繞 y 軸擺動
            float ty = (float) Math.sin(phi), tz = (float) Math.cos(phi);
            float[] T = {syaw * tz, ty, cyaw * tz};
            float[] X = {cyaw, 0f, -syaw};
            float[] Nn = {T[1] * X[2] - T[2] * X[1], T[2] * X[0] - T[0] * X[2], T[0] * X[1] - T[1] * X[0]};
            float r = rtTailRadius(s) + (s < 0.995f ? inflate : 0f);
            for (int k = 0; k < SIDES; k++) {
                double a = 2 * Math.PI * k / SIDES;
                float ca = (float) Math.cos(a) * r, sa = (float) Math.sin(a) * r;
                ring[i * SIDES + k] = new float[]{x + X[0] * ca + Nn[0] * sa, y + X[1] * ca + Nn[1] * sa, z + X[2] * ca + Nn[2] * sa};
            }
            sAt[i] = s;
            float ds = L / N;
            x += T[0] * ds; y += T[1] * ds; z += T[2] * ds;
        }
        for (int i = 0; i < N; i++) {
            float sm = (sAt[i] + sAt[i + 1]) * 0.5f;
            boolean band = false;
            for (float[] b : RT_TAIL_BANDS) if (sm >= b[0] && sm < b[1]) band = true;
            float[] c = band ? colBand : colMain;
            for (int k = 0; k < SIDES; k++) {
                int k2 = (k + 1) % SIDES;
                if (tex) {   // 貼圖左半 32×32：u＝繞尾巴一圈、v＝從尾根到尾尖
                    float u0 = k * 0.5f / SIDES, u1 = (k + 1) * 0.5f / SIDES, v0 = sAt[i], v1 = sAt[i + 1];
                    emitDoubleQuadUV(pose, vc, ring[i * SIDES + k], ring[i * SIDES + k2], ring[(i + 1) * SIDES + k2], ring[(i + 1) * SIDES + k],
                            new float[]{u0, v0}, new float[]{u1, v0}, new float[]{u1, v1}, new float[]{u0, v1}, alpha, light, overlay);
                    continue;
                }
                emitDoubleQuad(pose, vc, ring[i * SIDES + k], ring[i * SIDES + k2], ring[(i + 1) * SIDES + k2], ring[(i + 1) * SIDES + k],
                        c, alpha, light, overlay);
            }
        }
    }

    // =========================================================================
    //  9. BOOM — 圓潤脈動熔岩心 ＋ 熾熱能量環（取代方塊核心）
    // =========================================================================

    private static void emitBoomMagmaGlow(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float alpha) {
        float[] centerBase = {0f, 5.4f, 0f};
        float[] center = new float[3];
        SlimeBodyMesh.deform(centerBase, shellP, center);
        float beat = 0.5f + 0.5f * (float) Math.sin(animSec * Math.PI * 3.2);
        float pulse = 0.88f + 0.24f * beat * beat;
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] hotWhite = rgb(0xFFF296);

        // 雙層圓潤脈動熔岩核（內層白金高熱核 → 外層熾橘紅熔岩殼）
        float rIn = 2.6f * pulse;
        float rOut = 4.1f * (0.94f + 0.14f * beat);
        emitBlob(pose, vc, center, rIn, rIn * 1.05f, rIn, hotWhite, BOOM_CORE, BOOM_CRACK, alpha * 0.72f, full, OverlayTexture.NO_OVERLAY);
        emitBlob(pose, vc, center, rOut, rOut * 0.96f, rOut, BOOM_CORE, BOOM_CRACK, FIRE_RED, alpha * 0.36f, full, OverlayTexture.NO_OVERLAY);

        // 傾斜脈動熔岩裂紋光環（隨蓄力心跳旋轉）
        int segs = 16;
        float rot = animSec * 1.4f;
        float ringR = 4.5f * (0.96f + 0.08f * beat);
        for (int i = 0; i < segs; i++) {
            float a0 = rot + i * (float) (2.0 * Math.PI / segs);
            float a1 = rot + (i + 1) * (float) (2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float yOff0 = s0 * 1.15f, yOff1 = s1 * 1.15f;
            float[] p00 = {center[0] + c0 * ringR, center[1] + yOff0 - 0.38f, center[2] + s0 * ringR};
            float[] p10 = {center[0] + c1 * ringR, center[1] + yOff1 - 0.38f, center[2] + s1 * ringR};
            float[] p11 = {center[0] + c1 * ringR, center[1] + yOff1 + 0.38f, center[2] + s1 * ringR};
            float[] p01 = {center[0] + c0 * ringR, center[1] + yOff0 + 0.38f, center[2] + s0 * ringR};
            emitDoubleQuad(pose, vc, p01, p00, p10, p11, BOOM_CORE, alpha * (0.34f + 0.24f * beat), full, OverlayTexture.NO_OVERLAY);
        }
    }

    // =========================================================================
    //  10. RAD — 平滑雙層漸層輻射球殼 ＋ 雙軌交錯傾斜電離光帶
    // =========================================================================

    /**
     * Rad 輻射光暈（審核 P1：「半徑約 2 格、硬邊淡青球罩，兩條交叉光帶穿過臉」→ SR2 RadAura 是貼身柔和的綠輝光）：
     * 以身體中心為圓心、身體 1.4 倍的球，面對鏡頭的部分最亮、往輪廓漸淡到 0（沒有硬邊）；拿掉兩條電離環。
     * 加法混色（order 14 的 eyes），疊在身體上就是一層綠光；慢慢呼吸。
     */
    /**
     * Shadow 的外層霧殼與煙團（SR2 SlimeBody_shadow ＋ ShadowAuraBlob，顏色 #2F3763）。
     * 殼：比身體大約一成的面向鏡頭橢球，透明度＝4·f·(1−f)（f＝面向鏡頭程度）→ 中心（臉）和輪廓都是 0、中間一圈最濃，
     * 再乘頂部淡出與緩慢流動的雜訊（_DepthFadeWispyness）。不和身體表面共面（半徑大一成），不會 z-fighting。
     * 煙：4 團面向鏡頭的柔邊小圓團，從身體上半部冒出、往上飄、邊飄邊淡到 0（中心 α 最高，邊緣 0）。
     */
    private static void emitShadowAura(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       float animSec, boolean night, float[] camLocal, int light) {
        float[] col = rgb(0x2F3763);
        float[] v = camLocal != null ? camLocal : new float[]{0f, 0f, -1f};
        float[] centerBase = {0f, 5.6f, 0f};
        float[] center = new float[3];
        SlimeBodyMesh.deform(centerBase, shellP, center);
        float peak = night ? 0.62f : 0.52f;
        float r = 6.9f;
        final int LAT = 16, LON = 32;
        float[][][] P = new float[LAT + 1][LON + 1][];
        float[][] A = new float[LAT + 1][LON + 1];
        for (int a = 0; a <= LAT; a++) {
            double th = Math.PI * a / LAT;
            float sy = (float) Math.cos(th), sr = (float) Math.sin(th);
            for (int b = 0; b <= LON; b++) {
                double ph = 2.0 * Math.PI * b / LON;
                float nx = sr * (float) Math.cos(ph), ny = sy, nz = sr * (float) Math.sin(ph);
                P[a][b] = new float[]{center[0] + nx * r, center[1] + ny * r * 0.92f, center[2] + nz * r};
                float f = Math.max(0f, nx * v[0] + ny * v[1] + nz * v[2]);
                float ring = 4f * f * (1f - f);
                float top = 1f - smooth(0.30f, 0.92f, ny);
                float wisp = 0.72f + 0.28f * (float) (Math.sin(5.0 * ph + animSec * 1.3) * Math.cos(3.0 * th - animSec * 0.9));
                A[a][b] = peak * ring * top * wisp;
            }
        }
        for (int a = 0; a < LAT; a++) {
            for (int b = 0; b < LON; b++) {
                float am = Math.max(Math.max(A[a][b], A[a + 1][b]), Math.max(A[a][b + 1], A[a + 1][b + 1]));
                if (am < 0.004f) continue;
                putGradientQuad(pose, vc, P[a][b], P[a + 1][b], P[a + 1][b + 1], P[a][b + 1],
                        col, A[a][b], A[a + 1][b], A[a + 1][b + 1], A[a][b + 1], light);
            }
        }
        // 面向鏡頭的基底
        float rx = v[2], rz = -v[0];
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-4f) { rx = 1f; rz = 0f; rl = 1f; }
        rx /= rl; rz /= rl;
        float ux = v[1] * rz, uy = v[2] * rx - v[0] * rz, uz = -v[1] * rx;   // up = v × right
        final int SEG = 14;
        for (int k = 0; k < 4; k++) {
            // 使用者「煙是往上飄的」：從身體上半部冒出來、往上慢慢飄、邊飄邊淡到 0；不繞身體轉（每一輪換一個隨機起點）
            double cyc = animSec * 0.20 + k / 4.0;
            float p = (float) (cyc - Math.floor(cyc));
            int round = (int) Math.floor(cyc) * 4 + k;
            double ang = ((round * 2654435761L) & 0xFFFF) / 65535.0 * 2 * Math.PI;
            float startY = 7.5f + 2.5f * (float) (((round * 40503L) & 0xFF) / 255.0);
            float rad0 = (float) Math.sqrt(Math.max(0.0, 36.0 - (startY - 6.0) * (startY - 6.0))) + 0.4f;   // 貼著上半部的表面外面
            float cx = center[0] + (float) Math.cos(ang) * rad0 * (1f - 0.25f * p), cz = center[2] + (float) Math.sin(ang) * rad0 * (1f - 0.25f * p);
            float cy = startY + 7.0f * p;
            float s = 1.6f + 1.6f * p;   // 使用者「煙略小」：約 1.8 倍（原 0.9＋0.9p）
            float al = (night ? 0.50f : 0.44f) * smooth(0f, 0.12f, p) * (1f - p);
            if (al < 0.01f) continue;
            float[] c = {cx, cy, cz};
            for (int i = 0; i < SEG; i++) {
                double a0 = 2 * Math.PI * i / SEG, a1 = 2 * Math.PI * (i + 1) / SEG;
                float c0 = (float) Math.cos(a0) * s, s0 = (float) Math.sin(a0) * s, c1 = (float) Math.cos(a1) * s, s1 = (float) Math.sin(a1) * s;
                float[] e0 = {cx + rx * c0 + ux * s0, cy + uy * s0, cz + rz * c0 + uz * s0};
                float[] e1 = {cx + rx * c1 + ux * s1, cy + uy * s1, cz + rz * c1 + uz * s1};
                float[] m0 = {cx + (e0[0] - cx) * 0.5f, cy + (e0[1] - cy) * 0.5f, cz + (e0[2] - cz) * 0.5f};
                float[] m1 = {cx + (e1[0] - cx) * 0.5f, cy + (e1[1] - cy) * 0.5f, cz + (e1[2] - cz) * 0.5f};
                putGradientQuad(pose, vc, c, m0, m1, c, col, al, al * 0.7f, al * 0.7f, al, light);
                putGradientQuad(pose, vc, m0, e0, e1, m1, col, al * 0.7f, 0f, 0f, al * 0.7f, light);
            }
        }
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    /** 方位°、高度（0..1）、閃爍相位、大小：避開正臉（方位 -25..25、高度 0.35..0.75）。 */
    private static final float[][] SLOOM_STARS = {
            {-38f, 0.86f, 0.0f, 1.00f}, {42f, 0.80f, 2.1f, 0.80f}, {8f, 0.97f, 4.0f, 0.70f},
            {128f, 0.74f, 1.2f, 0.90f}, {-120f, 0.62f, 3.3f, 0.75f}, {178f, 0.90f, 5.1f, 0.85f}};

    private static void emitSloomberStars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float[] camLocal) {
        float[] v = camLocal != null ? camLocal : new float[]{0f, 0f, -1f};
        float[] ctr = new float[3];
        SlimeBodyMesh.deform(new float[]{0f, 6f, 0f}, shellP, ctr);
        // 鏡頭平面上的右、上向量
        float rx = v[2], rz = -v[0];
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-4f) { rx = 1f; rz = 0f; rl = 1f; }
        rx /= rl; rz /= rl;
        float ux = v[1] * rz, uy = v[2] * rx - v[0] * rz, uz = -v[1] * rx;
        float[] white = {1.0f, 0.98f, 1.0f};
        int full = LightCoordsUtil.FULL_BRIGHT;
        for (float[] st : SLOOM_STARS) {
            float ph = 0.5f + 0.5f * (float) Math.sin(animSec * 1.3f + st[2]);
            float tw = ph * ph * ph;                              // 大部分時間暗，偶爾亮一下
            if (tw < 0.03f) continue;
            float[] p = surfaceAnchor(st[0], st[1], shellP);
            float nx = p[0] - ctr[0], ny = p[1] - ctr[1], nz = p[2] - ctr[2];
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nl < 1e-4f) continue;
            nx /= nl; ny /= nl; nz /= nl;
            float facing = nx * v[0] + ny * v[1] + nz * v[2];
            if (facing < 0.15f) continue;                         // 背面、輪廓上的不畫
            float[] c = {p[0] + nx * 0.35f, p[1] + ny * 0.35f, p[2] + nz * 0.35f};
            float r = (0.55f + 0.45f * tw) * 1.15f * st[3], w = r * 0.20f;
            float a = 0.95f * tw * Math.min(1f, (facing - 0.15f) / 0.25f);
            for (int k = 0; k < 2; k++) {                         // 橫一道、直一道細菱形 → ✦
                float ax = k == 0 ? rx : ux, ay = k == 0 ? 0f : uy, az = k == 0 ? rz : uz;
                float bx = k == 0 ? ux : rx, by = k == 0 ? uy : 0f, bz = k == 0 ? uz : rz;
                emitDoubleQuad(pose, vc,
                        new float[]{c[0] - ax * r, c[1] - ay * r, c[2] - az * r},
                        new float[]{c[0] + bx * w, c[1] + by * w, c[2] + bz * w},
                        new float[]{c[0] + ax * r, c[1] + ay * r, c[2] + az * r},
                        new float[]{c[0] - bx * w, c[1] - by * w, c[2] - bz * w},
                        new float[]{white[0] * a, white[1] * a, white[2] * a}, a, full, OverlayTexture.NO_OVERLAY);   // 加法：亮度直接乘進顏色
            }
        }
    }

    private static void emitRadAuraShell(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         float animSec, float alpha, float[] camLocal) {
        float[] centerBase = {0f, 5.6f, 0f};
        float[] center = new float[3];
        SlimeBodyMesh.deform(centerBase, shellP, center);
        float pulse = 0.97f + 0.04f * (float) Math.sin(animSec * Math.PI * 1.2);
        float r = 8.6f * pulse;
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] glow = rgb(0x58D868);                       // SR2 Rad 綠 H125（比身體 409848 亮）
        float[] v = camLocal != null ? camLocal : new float[]{0f, 0f, -1f};
        final int LAT = 12, LON = 24;
        float[][][] P = new float[LAT + 1][LON + 1][];
        float[][] A = new float[LAT + 1][LON + 1];
        for (int a = 0; a <= LAT; a++) {
            double th = Math.PI * a / LAT;
            float sy = (float) Math.cos(th), sr = (float) Math.sin(th);
            for (int b = 0; b <= LON; b++) {
                double ph = 2.0 * Math.PI * b / LON;
                float nx = sr * (float) Math.cos(ph), ny = sy * 0.9f, nz = sr * (float) Math.sin(ph);
                P[a][b] = new float[]{center[0] + nx * r, center[1] + ny * r, center[2] + nz * r};
                float facing = Math.max(0f, nx * v[0] + ny * v[1] + nz * v[2]);
                A[a][b] = alpha * 0.40f * facing * facing;   // 正對鏡頭最亮，輪廓處 0（兩面都送，背面剔除與否亮度都夠）
            }
        }
        for (int a = 0; a < LAT; a++) {
            for (int b = 0; b < LON; b++) {
                float am = Math.max(Math.max(A[a][b], A[a + 1][b]), Math.max(A[a][b + 1], A[a + 1][b + 1]));
                if (am < 0.004f) continue;
                putGradientQuad(pose, vc, P[a][b], P[a + 1][b], P[a + 1][b + 1], P[a][b + 1],
                        glow, A[a][b], A[a + 1][b], A[a + 1][b + 1], A[a][b + 1], full);
            }
        }
    }

    // =========================================================================
    //  11. CRYSTAL — SR2 crystals_spine：晶刺布滿頭頂、兩側、背面，底部一圈（半透明稜鏡）
    // =========================================================================

    /**
     * SR2 crystals_spine_LOD0 拆出來的 26 根晶刺（欄位同 ROCK_SPINE：底座方位°、底座仰角°、往外長的方位°、
     * 離垂直的傾角°、露出長 px、底部半寬 px）。仰角 ≥ 0 在頭頂、兩側、背面（emitCrystalCrown），< 0 是底部一圈（emitCrystalBaseShards）。
     */
    private static final float[][] CRYSTAL_SPINE = {
            {  -148f,   79f,   -128f,   12f,  3.1f,  1.8f},
            {   100f,   60f,     83f,   24f,  1.5f,  1.0f},
            {   -97f,   57f,   -103f,   36f,  2.0f,  1.0f},
            {   144f,   44f,    144f,   42f,  5.3f,  2.2f},
            {  -168f,   39f,   -132f,   40f,  1.4f,  1.8f},
            {  -147f,   37f,   -142f,   51f,  5.0f,  1.9f},
            {    99f,   27f,    101f,   59f,  3.0f,  1.9f},
            {  -157f,   23f,   -143f,   51f,  1.1f,  1.8f},
            {   133f,   21f,    142f,   74f,  1.8f,  1.9f},
            {  -101f,   17f,    -98f,   69f,  2.6f,  1.6f},
            {   170f,   17f,    167f,   70f,  1.9f,  2.0f},
            {  -161f,    8f,   -156f,   79f,  1.6f,  1.3f},
            {  -134f,    7f,   -106f,   63f,  1.3f,  1.1f},
            {  -169f,    7f,   -168f,   74f,  1.4f,  1.4f},
            {  -136f,   -1f,   -129f,   82f,  1.0f,  1.2f},
            {   112f,   -3f,     98f,  101f,  1.5f,  1.1f},
            {    87f,  -14f,     68f,   99f,  0.9f,  0.8f},
            {  -102f,  -17f,    -96f,  104f,  2.0f,  1.4f},
            {  -173f,  -21f,   -160f,  116f,  3.0f,  2.0f},
            {  -158f,  -22f,   -141f,  120f,  1.5f,  1.1f},
            {  -137f,  -25f,   -129f,  115f,  1.4f,  1.3f},
            {    38f,  -33f,     41f,  114f,  2.0f,  1.1f},   // 使用者「嘴巴下方的 crystal 向左手邊移動」（原方位 0＝正中）
            {   112f,  -43f,    107f,  133f,  1.9f,  1.7f},
            {   167f,  -49f,    179f,  132f,  1.7f,  1.4f},
            {   -53f,  -51f,    -54f,  139f,  1.6f,  1.1f},
            {  -125f,  -64f,   -101f,  159f,  0.7f,  0.9f},
    };

    private static void emitCrystalCrown(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                         boolean widenForCenterCrown, boolean interleaveWithRock,
                                         int light, int overlay) {
        for (int i = 0; i < CRYSTAL_SPINE.length; i++) {
            float[] s = CRYSTAL_SPINE[i];
            if (s[1] < 0f) continue;
            // 和 Honey／Angler 融合時，頭頂正中和額頭上方讓給它們的頭頂飾件
            if (widenForCenterCrown && spineOnCenterCrown(s)) continue;
            emitCrystalSpineShard(pose, vc, shellP, s, i, interleaveWithRock, light, overlay);
        }
    }

    private static void emitCrystalBaseShards(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              int light, int overlay) {
        for (int i = 0; i < CRYSTAL_SPINE.length; i++) {
            if (CRYSTAL_SPINE[i][1] < 0f) emitCrystalSpineShard(pose, vc, shellP, CRYSTAL_SPINE[i], i, false, light, overlay);
        }
    }

    /** 一根晶刺：底座貼在外殼上（埋進去 SPINE_SINK），往外長成尖錐。和 Rock 融合時轉開 25°、縮成 0.85 倍，跟岩塊交錯。 */
    private static void emitCrystalSpineShard(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float[] s, int i, boolean interleaveWithRock, int light, int overlay) {
        int crysLight = LightCoordsUtil.lightCoordsWithEmission(light, 12);
        float shift = interleaveWithRock ? 25f : 0f;
        float scale = (interleaveWithRock ? 0.85f : 1.0f) * SPINE_SIZE;
        float[][] b = radialTiltBasis((float) Math.toRadians(s[2] + shift), (float) Math.toRadians(s[3]), i * 0.6f);
        float[] a = addScaled(spineAnchor(s[0] + shift, s[1], shellP), b[1], -SPINE_SINK);
        emitTranslucentCrystalPrism(pose, vc, a, b, s[5] * scale, s[4] * scale + SPINE_SINK, 0.84f, crysLight, overlay);   // SR2 晶體幾乎不透明
    }

    /**
     * 半透明稜鏡水晶尖錐（alpha 0.66）：
     * 內層含冰白晶芯（alpha 0.82），外層四個折射面分別呈「亮冰青、電光紫、虹彩洋紅、金黃高光」，營造清澈通透的水晶折射感！
     */
    private static void emitTranslucentCrystalPrism(PoseStack.Pose pose, VertexConsumer vc, float[] origin, float[][] basis,
                                                    float baseR, float height, float alpha, int light, int overlay) {
        // SR2 晶體（iconSlimeCrystal H195～209 S0.97、Steam 05 實機）：飽和的藍青，亮面青、暗面深藍；舊的淡冰青疊在紫身體上被洗成灰藍（實拍 S0.52 V0.67）
        float[] colIceCyan  = {0.24f, 0.72f, 0.98f}; // 前面：亮青
        float[] colViolet   = {0.16f, 0.47f, 0.90f}; // 右側面：中藍
        float[] colMagenta  = {0.12f, 0.38f, 0.80f}; // 後側面：深藍
        float[] colGoldEdge = {0.45f, 0.85f, 1.00f}; // 左側面：亮邊
        float[] colCore     = {0.75f, 0.94f, 1.00f}; // 內層晶核

        // 1. 內層小晶芯（營造透明水晶內部折射深度）
        float cr = baseR * 0.44f;
        float ch = height * 0.68f;
        float[] c00 = offsetLocal(origin, basis, -cr, 0.2f, -cr);
        float[] c10 = offsetLocal(origin, basis,  cr, 0.2f, -cr);
        float[] c11 = offsetLocal(origin, basis,  cr, 0.2f,  cr);
        float[] c01 = offsetLocal(origin, basis, -cr, 0.2f,  cr);
        float[] cTip = offsetLocal(origin, basis, 0f, ch, 0f);
        putQuadAutoNormal(pose, vc, cTip, c10, c00, cTip, colCore, 0.80f, light, overlay);
        putQuadAutoNormal(pose, vc, cTip, c11, c10, cTip, colIceCyan, 0.72f, light, overlay);
        putQuadAutoNormal(pose, vc, cTip, c01, c11, cTip, colViolet, 0.72f, light, overlay);
        putQuadAutoNormal(pose, vc, cTip, c00, c01, cTip, colGoldEdge, 0.72f, light, overlay);

        // 2. 外層半透明尖錐（尖端收至 0.04 px，四面各自不同虹彩折射色）
        float tipR = 0.04f;
        float[] b00 = offsetLocal(origin, basis, -baseR, 0f, -baseR);
        float[] b10 = offsetLocal(origin, basis,  baseR, 0f, -baseR);
        float[] b11 = offsetLocal(origin, basis,  baseR, 0f,  baseR);
        float[] b01 = offsetLocal(origin, basis, -baseR, 0f,  baseR);

        float[] t00 = offsetLocal(origin, basis, -tipR, height, -tipR);
        float[] t10 = offsetLocal(origin, basis,  tipR, height, -tipR);
        float[] t11 = offsetLocal(origin, basis,  tipR, height,  tipR);
        float[] t01 = offsetLocal(origin, basis, -tipR, height,  tipR);

        putQuadAutoNormal(pose, vc, t10, b10, b00, t00, colIceCyan,  alpha, light, overlay); // -Z 前亮面
        putQuadAutoNormal(pose, vc, t11, b11, b10, t10, colViolet,   alpha, light, overlay); // +X 右紫面
        putQuadAutoNormal(pose, vc, t01, b01, b11, t11, colMagenta,  alpha, light, overlay); // +Z 後洋紅面
        putQuadAutoNormal(pose, vc, t00, b00, b01, t01, colGoldEdge, alpha, light, overlay); // -X 左金緣面
    }

    /** 水晶史萊姆頂部虹彩微光稜線與 4 顆閃爍四角星（對照使用者參考圖 image.png）。 */
    private static void emitCrystalShimmerAndSparkles(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                      boolean widenForCenterCrown, boolean interleaveWithRock,
                                                      float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] starCol = {0.95f, 0.99f, 1.0f};
        float[] prismCol = {0.72f, 0.96f, 1.0f};

        // 4 顆緩慢呼吸閃爍的立體四角星
        float[][] stars = {
                {-6.2f, 10.6f, -3.5f, 0.0f},
                { 6.6f, 11.4f, -2.5f, 1.6f},
                { 1.8f, 17.6f, -0.5f, 3.1f},
                {-7.0f,  3.8f, -4.2f, 4.7f},
        };
        for (float[] s : stars) {
            float tw = 0.45f + 0.55f * (float) Math.abs(Math.sin(animSec * 1.6f + s[3]));
            float r = 1.05f * tw;
            float w = 0.22f * tw;
            float[] c = {s[0], s[1], s[2]};
            // 水平星芒 + 垂直星芒
            emitDoubleQuad(pose, vc,
                    new float[]{c[0] - r, c[1], c[2]}, new float[]{c[0], c[1] + w, c[2]},
                    new float[]{c[0] + r, c[1], c[2]}, new float[]{c[0], c[1] - w, c[2]},
                    starCol, alpha * tw, full, OverlayTexture.NO_OVERLAY);
            emitDoubleQuad(pose, vc,
                    new float[]{c[0] - w, c[1], c[2]}, new float[]{c[0], c[1] + r, c[2]},
                    new float[]{c[0] + w, c[1], c[2]}, new float[]{c[0], c[1] - r, c[2]},
                    starCol, alpha * tw, full, OverlayTexture.NO_OVERLAY);
        }

        // 中央主晶尖的加法虹彩微光
        if (!interleaveWithRock) {
            float[] cAnchor = surfaceAnchor(widenForCenterCrown ? 180f : 0f, widenForCenterCrown ? 0.94f : 0.97f, shellP);
            cAnchor[1] -= 0.75f;
            float[][] upB = eulerBasis((float) Math.toRadians(18f), 0f, 0f);
            emitTranslucentBox(pose, vc, cAnchor, upB, 0.75f, 0.75f, 0.08f, 0.08f, 5.8f,
                    prismCol, alpha * 0.45f, full);
        }
    }

    // =========================================================================
    //  12. HUNTER — 非對稱山貓耳（深藍黑外框＋耳尖黑毛簇）＋ 短粗環紋貓尾
    // =========================================================================

    // SR2 hunter_ears：大片杯狀貓耳。正面＝深藍紫粗外框＋往內凹的棕色內耳，背面＝身體色；
    // 外緣下段幾根毛刺，耳尖一撮往頭頂內側捲的長毛（對照 hunter_ears_LOD0.glb 與 hunter_slime_sr2.png）。
    private static final float[][] HUNT_EAR_CTRL = {   // 局部座標（x＝往外、y＝往上，px）：內側底 → 耳尖 → 外側底
            {-1.8f, -2.6f}, {-2.0f, -0.4f}, {-1.85f, 1.4f}, {-1.25f, 3.2f}, {-0.3f, 4.8f}, {0.6f, 5.8f},
            {1.45f, 5.0f}, {2.2f, 3.3f}, {2.6f, 1.5f}, {2.5f, -0.4f}, {2.2f, -2.6f}};   // 使用者：耳根往下延伸、插進身體裡
    private static final int HUNT_EAR_N = 36;
    private static final float[][] HUNT_EAR = huntEarOutline();

    /** Catmull-Rom 取樣耳朵輪廓，外緣下段每隔幾點往外推一根毛刺（第 3 欄＝是否毛刺）。 */
    private static float[][] huntEarOutline() {
        float[][] c = HUNT_EAR_CTRL;
        int segs = c.length - 1;
        float[][] out = new float[HUNT_EAR_N + 1][];
        for (int k = 0; k <= HUNT_EAR_N; k++) {
            float g = k * segs / (float) HUNT_EAR_N;
            int i = Math.min((int) g, segs - 1);
            float t = g - i;
            float[] p0 = c[Math.max(i - 1, 0)], p1 = c[i], p2 = c[i + 1], p3 = c[Math.min(i + 2, segs)];
            float[] q = new float[3];
            for (int a = 0; a < 2; a++)
                q[a] = 0.5f * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t * t
                        + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t * t * t);
            out[k] = q;
        }
        // 毛刺：外緣 y 0.5~3.4 之間，每 3 點推出一根（沿外法線＋往下一點）
        for (int k = 2; k < HUNT_EAR_N - 1; k++) {
            float[] q = out[k];
            if (q[0] < 1.2f || q[1] < 0.7f || q[1] > 3.0f || k % 4 != 0) continue;
            float[] a = out[k - 1], b = out[k + 1];
            float tx = b[0] - a[0], ty = b[1] - a[1], l = (float) Math.hypot(tx, ty);
            float nx = -ty / l, ny = tx / l;          // 輪廓順時針走（內→尖→外），外法線＝(-ty,tx)
            q[0] += nx * 0.7f; q[1] += ny * 0.7f - 0.3f; q[2] = 1f;
        }
        return out;
    }

    private static void emitHunterEars(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, SlimeBodyMesh.Shape shape,
                                       float azDeg, float extraTiltDeg, float[] colMain, float[] colMask,
                                       float[] colDark, int light, int overlay) {
        final float[] inner = rgb(0x7A4438), innerDeep = rgb(0x6C3A30);
        final float[] rim = colMask, rimSide = darken(colMask, 0.82f), back = colMain, backDark = darken(colMain, 0.82f);
        final float T = 0.42f;                 // 耳朵半厚
        final float cxE = 0.35f, cyE = 2.1f;   // 正面內凹的中心
        int n = HUNT_EAR.length;
        for (int side : new int[]{-1, 1}) {
            float[] anchor = surfaceAnchor(side * azDeg, 0.85f, shellP, shape);
            float ah = (float) Math.hypot(anchor[0], anchor[2]);
            if (ah > 1e-3f) { anchor[0] -= anchor[0] / ah * 0.45f; anchor[2] -= anchor[2] / ah * 0.45f; }   // 耳根往身體裡面收
            anchor[1] -= 0.25f;
            float[][] B = eulerBasis((float) Math.toRadians(-side * 16f), (float) Math.toRadians(4f),
                    (float) Math.toRadians(-side * (22f + extraTiltDeg)));
            // 耳朵往後彎：越上面越往 +z（後）
            float[][] F = new float[n][], K = new float[n][], I1 = new float[n][], I2 = new float[n][];
            for (int k = 0; k < n; k++) {
                float x = HUNT_EAR[k][0], y = HUNT_EAR[k][1];
                float bend = 0.035f * y * y;
                float x1 = cxE + (x - cxE) * 0.64f, y1 = cyE + (y - cyE) * 0.64f - 0.30f;
                float x2 = cxE + (x - cxE) * 0.32f, y2 = cyE + (y - cyE) * 0.32f - 0.40f;
                F[k]  = offsetLocal(anchor, B, side * x, y, -T + bend);
                K[k]  = offsetLocal(anchor, B, side * x, y, T + bend);
                I1[k] = offsetLocal(anchor, B, side * x1, y1, -T * 0.25f + 0.035f * y1 * y1);
                I2[k] = offsetLocal(anchor, B, side * x2, y2, 0.02f + 0.035f * y2 * y2);
            }
            float[] cF = offsetLocal(anchor, B, side * cxE, cyE - 0.45f, 0.12f + 0.035f * cyE * cyE);
            float[] cK = offsetLocal(anchor, B, side * cxE, cyE, T + 0.38f + 0.035f * cyE * cyE);
            for (int k = 0; k < n; k++) {
                int k2 = (k + 1) % n;
                boolean bottom = k == n - 1;                                   // 最後一點接回第一點＝埋在身體裡的底邊
                emitDoubleQuad(pose, vc, F[k], F[k2], I1[k2], I1[k], rim, 1f, light, overlay);          // 正面外框
                emitDoubleQuad(pose, vc, I1[k], I1[k2], I2[k2], I2[k], inner, 1f, light, overlay);      // 內耳
                emitDoubleQuad(pose, vc, I2[k], I2[k2], cF, cF, innerDeep, 1f, light, overlay);         // 內耳最深處
                emitDoubleQuad(pose, vc, K[k], K[k2], cK, cK, back, 1f, light, overlay);                // 背面（身體色）
                emitDoubleQuad(pose, vc, F[k], F[k2], K[k2], K[k], bottom ? backDark : rimSide, 1f, light, overlay);   // 側壁
            }
            // 耳尖往內捲的一撮長毛（3 節漸細）
            int tipK = 0; for (int k = 1; k < n; k++) if (HUNT_EAR[k][1] > HUNT_EAR[tipK][1]) tipK = k;
            float[] tl = {HUNT_EAR[tipK][0], HUNT_EAR[tipK][1], 0.035f * HUNT_EAR[tipK][1] * HUNT_EAR[tipK][1]};
            float[][] dirs = {{0.10f, 1f, 0.10f}, {-0.45f, 0.85f, 0.15f}, {-0.95f, 0.30f, 0.10f}};
            float[] lens = {0.70f, 0.55f, 0.40f}, rads = {0.34f, 0.25f, 0.16f, 0.05f};
            float[] cur = offsetLocal(anchor, B, side * tl[0], tl[1] - 0.25f, tl[2]);
            for (int s2 = 0; s2 < dirs.length; s2++) {
                float[] d = dirs[s2];
                float[] nxt = offsetLocal(cur, B, side * d[0] * lens[s2], d[1] * lens[s2], d[2] * lens[s2]);
                emitStrand(pose, vc, cur, nxt, rads[s2], rads[s2 + 1], s2 == 0 ? rim : colDark, light, overlay);
                cur = nxt;
            }
        }
    }

    /** 兩點之間的四角漸細毛束（雙面，方向任意）。 */
    private static void emitStrand(PoseStack.Pose pose, VertexConsumer vc, float[] p0, float[] p1, float r0, float r1,
                                   float[] col, int light, int overlay) {
        float dx = p1[0] - p0[0], dy = p1[1] - p0[1], dz = p1[2] - p0[2];
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-4f) return;
        float[] ry = {dx / l, dy / l, dz / l};
        float[] a = Math.abs(ry[1]) < 0.9f ? new float[]{0, 1, 0} : new float[]{1, 0, 0};
        float[] rx = SlimeBodyMesh.norm(ry[1] * a[2] - ry[2] * a[1], ry[2] * a[0] - ry[0] * a[2], ry[0] * a[1] - ry[1] * a[0]);
        float[] rz = {rx[1] * ry[2] - rx[2] * ry[1], rx[2] * ry[0] - rx[0] * ry[2], rx[0] * ry[1] - rx[1] * ry[0]};
        float[][] b = {rx, ry, rz};
        float[][] q0 = new float[4][], q1 = new float[4][];
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            q0[i] = offsetLocal(p0, b, corners[i][0] * r0, 0, corners[i][1] * r0);
            q1[i] = offsetLocal(p0, b, corners[i][0] * r1, l, corners[i][1] * r1);
        }
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            emitDoubleQuad(pose, vc, q0[i], q0[j], q1[j], q1[i], i % 2 == 0 ? col : lighten(col, 0.10f), 1f, light, overlay);
        }
        emitDoubleQuad(pose, vc, q1[0], q1[1], q1[2], q1[3], lighten(col, 0.10f), 1f, light, overlay);
    }

    // SR2 hunter_tail：細尾根從背後下方伸出，往後幾乎貼地延伸，越往後越粗，末端一大撮深藍紫刺狀毛刷。
    private static void emitHunterTail(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, SlimeBodyMesh.Shape shape,
                                       float anchorH, float animSec, float[] colMain, float[] colMask,
                                       int light, int overlay) {
        float[] cur = surfaceAnchor(180f, anchorH, shellP, shape);
        cur[2] -= 0.3f;
        float wag = (float) Math.sin(animSec * 2.0 * Math.PI * 0.8) * 14f;
        float[] root = darken(colMain, 0.80f);
        // 比例照 SR2 hunter_tail_LOD0：伸出身體後方約 0.9 個身體寬（≈11 px），尾根細（≈2 px），
        // 越往後越粗，最粗是末端毛刷（≈0.55 個身體高，往上張開）。
        final float TS = 1.0f;
        float[] segLen   = {1.7f, 1.7f, 1.6f};
        float[] segRad   = {1.05f, 1.35f, 1.7f, 2.0f};
        float[] segPitch = {84f, 78f, 70f};
        float[][] b = null;
        for (int i = 0; i < segLen.length; i++) {
            float yaw = (float) Math.toRadians(wag * (0.35f + 0.25f * i));
            b = eulerBasis(yaw, (float) Math.toRadians(segPitch[i]), 0f);
            emitTaperedBox(pose, vc, cur, b, segRad[i], segRad[i], segRad[i + 1], segRad[i + 1], segLen[i],
                    root, lighten(root, 0.12f), darken(root, 0.78f), light, overlay);
            cur = addScaled(cur, b[1], segLen[i] - 0.15f * TS);
        }
        // 毛刷：中央一根粗刺＋一圈往外斜的刺（深藍紫）
        float[] axis = b[1];
        float[] tipEnd = addScaled(cur, axis, 3.6f);
        emitStrand(pose, vc, cur, tipEnd, 2.5f, 0.22f, colMask, light, overlay);
        float[] up = {0, 1, 0};
        float[] sideV = SlimeBodyMesh.norm(axis[1] * up[2] - axis[2] * up[1], axis[2] * up[0] - axis[0] * up[2], axis[0] * up[1] - axis[1] * up[0]);
        float[] upV = {sideV[1] * axis[2] - sideV[2] * axis[1], sideV[2] * axis[0] - sideV[0] * axis[2], sideV[0] * axis[1] - sideV[1] * axis[0]};
        for (int k = 0; k < 11; k++) {
            double a = 2 * Math.PI * k / 11 + 0.3;
            float along = 0.2f + 1.3f * ((k * 5) % 3) / 2f;
            float spread = 0.55f + 0.15f * (k % 2);   // 往後上方張開的毛刷（SR2 末端最寬）
            float len = 2.2f + 0.8f * ((k * 7) % 3) / 2f;
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            if (sn < -0.55f) continue;                  // 貼地那一側不長刺
            float[] base = addScaled(cur, axis, along);
            float[] dir = new float[3];
            for (int c = 0; c < 3; c++) dir[c] = axis[c] + spread * (cs * sideV[c] + sn * upV[c]) + 0.45f * upV[c];
            float[] p0 = new float[3];
            for (int c = 0; c < 3; c++) p0[c] = base[c] + 1.3f * (cs * sideV[c] + sn * upV[c]);
            float dl = (float) Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
            float[] p1 = new float[3];
            for (int c = 0; c < 3; c++) p1[c] = p0[c] + dir[c] / dl * len;
            emitStrand(pose, vc, p0, p1, 0.9f, 0.07f, k % 3 == 0 ? lighten(colMask, 0.08f) : colMask, light, overlay);
        }
    }

    // =========================================================================
    //  13. FIRE — 雕塑流線 3D 火焰披風（亮金貼體內焰 ＋ 9 條 S 形漸縮立體火舌 ＋ 飄升火星水滴）
    // =========================================================================

    private static void emitFireFlameCrownAndEmbers(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                    float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        // 使用者「邊緣的火焰顏色也要一起對」：SR2 圖示量的——貼身體一圈黃 (248,216,80)、火焰本體橘 (240,120,8)，沒有白色焰心
        float[] fireCore = rgb(0xF8D850);   // 貼體黃（原本白金 FFF39C，加法疊起來變白）
        float[] fireYel  = rgb(0xF8B830);   // 黃→橘過渡
        float[] fireOrg  = rgb(0xF07808);   // SR2 火焰橘
        float[] fireTip  = rgb(0xE05008);   // 尖端深橘

        // 1. 貼體亮金內焰光環罩（對照 fire_slime_sr2.png 緊貼紅色身體上緣與兩側的亮黃弧線）
        int hoodSegs = 16;
        float[] pIn0 = null, pOut0 = null, pOuterTip0 = null;
        for (int i = 0; i <= hoodSegs; i++) {
            float u = i / (float) hoodSegs; // 0 (左腰) -> 0.5 (正頂) -> 1 (右腰)
            float ang = (float) Math.toRadians(-86.0 + u * 172.0);
            float arch = (float) Math.sin(u * Math.PI);
            float wave = 0.55f * (float) Math.sin(animSec * 6.2f + u * 9.5f)
                    + 0.30f * (float) Math.cos(animSec * 9.4f - u * 14.0f);
            float rBody = 5.9f;
            float rGold = 6.95f + (1.35f + wave * 0.45f) * arch;
            float rOrg  = 7.85f + (2.95f + wave * 0.85f) * arch;
            float zArch = 1.6f + 0.9f * arch;
            float yOrig = 2.6f;
            float sinA = (float) Math.sin(ang), cosA = (float) Math.cos(ang);
            float[] curIn  = {sinA * rBody, yOrig + cosA * rBody * 0.84f, zArch - 0.35f};
            float[] curMid = {sinA * rGold + wave * 0.18f * arch, yOrig + cosA * rGold * 0.88f, zArch + 0.15f};
            float[] curOut = {sinA * rOrg  + wave * 0.38f * arch, yOrig + cosA * rOrg  * 0.95f, zArch + 0.65f};
            if (pIn0 != null) {
                emitGradientDoubleQuad(pose, vc, pIn0, curIn, curMid, pOut0,
                        fireCore, alpha * 0.82f, fireYel, alpha * 0.70f, full);
                emitGradientDoubleQuad(pose, vc, pOut0, curMid, curOut, pOuterTip0,
                        fireOrg, alpha * 0.66f, fireTip, alpha * 0.18f, full);
            }
            pIn0 = curIn; pOut0 = curMid; pOuterTip0 = curOut;
        }

        // 2. 9 條雕塑立體彎曲火舌（加寬飽滿鐘形底座，5 段 S 形漸縮 4 面稜錐，絕非疊球肉丸；各角度皆飽滿連貫）
        //    {azimuthDeg, heightRatio, baseRadius, plumeHeight, leanOut, curlPhase}
        float[][] plumes = {
                {180f, 0.94f, 3.25f, 8.8f, 0.28f, 0.0f},  // 正頂主火舌（寬厚底座＋優雅捲尖）
                {148f, 0.82f, 2.75f, 7.4f, 0.68f, 1.2f},  // 左上主火舌
                {212f, 0.82f, 2.75f, 7.2f, 0.68f, 2.5f},  // 右上主火舌
                {116f, 0.60f, 2.30f, 6.0f, 0.98f, 3.6f},  // 左肩側翼火舌
                {244f, 0.60f, 2.30f, 6.0f, 0.98f, 4.4f},  // 右肩側翼火舌
                { 88f, 0.40f, 1.80f, 4.6f, 1.15f, 5.1f},  // 左下包覆火舌
                {272f, 0.40f, 1.80f, 4.6f, 1.15f, 0.7f},  // 右下包覆火舌
                {165f, 0.54f, 2.45f, 6.5f, 0.90f, 2.0f},  // 背後左豐滿火舌
                {195f, 0.54f, 2.45f, 6.5f, 0.90f, 3.3f},  // 背後右豐滿火舌
        };
        for (float[] pl : plumes) {
            float az = pl[0], hRatio = pl[1], r0 = pl[2], ph = pl[3], leanOut = pl[4], phase = pl[5];
            float[] base = surfaceAnchor(az, hRatio, shellP);
            base[1] -= 0.95f;
            float rad = (float) Math.toRadians(az);
            float outX = (float) Math.sin(rad), outZ = (float) -Math.cos(rad);
            float tanX = -outZ, tanZ = outX;
            float heightPulse = ph * (0.92f + 0.14f * (float) Math.sin(animSec * 6.8f + phase));

            // 5 段平滑 S 曲線漸縮 3D 火焰稜錐（外層橘紅焰 + 內層金黃焰心）
            emitSculptedFlamePlume(pose, vc, base, outX, outZ, tanX, tanZ,
                    r0, heightPulse, leanOut, animSec, phase, fireYel, fireOrg, fireTip, alpha * 0.76f, full);
            emitSculptedFlamePlume(pose, vc, new float[]{base[0], base[1] + 0.15f, base[2]}, outX, outZ, tanX, tanZ,
                    r0 * 0.58f, heightPulse * 0.64f, leanOut * 0.62f, animSec, phase + 0.4f, fireCore, fireYel, fireOrg, alpha * 0.90f, full);
        }

        // 3. 3 顆沿火舌尖端緩緩脫離飄升的暖金小火滴（對照 fire_slime_sr2.png 右上方小火點）
        for (int i = 0; i < 3; i++) {
            float p = (animSec * 0.85f + i / 3.0f) % 1.0f;
            float ang = (float) Math.toRadians(-45.0 + i * 45.0 + 14.0 * Math.sin(animSec * 3.0f + i * 2.1f));
            float x = (float) Math.sin(ang) * (4.2f + p * 1.4f);
            float y = 12.2f + p * 5.2f;
            float z = 1.4f + (float) Math.cos(animSec * 2.4f + i) * 0.9f;
            float dr = (0.72f - 0.42f * p);
            float fade = (float) Math.sin(p * Math.PI);
            float[] dCol = lerp3(fireYel, fireOrg, p);
            emitBlob(pose, vc, new float[]{x, y, z}, dr, dr * 1.35f, dr, fireCore, dCol, fireOrg, alpha * 0.86f * fade, full, OverlayTexture.NO_OVERLAY);
        }
    }

    /** 單條 5 段平滑 S 形彎曲、漸縮至尖點的 4 面立體火舌（色相偏移漸層：根部亮金→中段熾橘→尖端深橘紅漸淡）。 */
    private static void emitSculptedFlamePlume(PoseStack.Pose pose, VertexConsumer vc, float[] base,
                                               float outX, float outZ, float tanX, float tanZ,
                                               float r0, float height, float leanOut, float animSec, float phase,
                                               float[] cRoot, float[] cMid, float[] cTip, float alpha, int full) {
        final int SEGS = 5;
        float[][] prevRing = null;
        float[] prevCol = cRoot;
        float prevA = alpha;
        for (int s = 0; s <= SEGS; s++) {
            float t = s / (float) SEGS; // 0 = base, 1 = tip
            // 寬厚鐘形底座（根部飽滿融合，中上段優雅收尖）
            float width = r0 * (float) Math.pow(1.0f - t, 0.66) * (1.0f + 0.24f * (float) Math.sin(t * Math.PI));
            float sway = (float) Math.sin(animSec * 7.2f - t * 3.6f + phase) * (0.35f + 1.15f * t * t);
            float curl = (float) Math.cos(animSec * 5.4f - t * 2.8f + phase * 1.3f) * (0.25f + 0.65f * t * t);
            // 外張再向內回勾的火焰 S 曲線
            float outward = leanOut * (float) Math.sin(t * Math.PI * 0.85f) * 1.8f;
            float cx = base[0] + outX * outward + tanX * sway;
            float cy = base[1] + height * t;
            float cz = base[2] + outZ * outward + tanZ * sway + curl * 0.55f;
            float twist = t * 0.75f + phase;
            float[][] ring = new float[4][3];
            for (int k = 0; k < 4; k++) {
                float a = twist + k * (float) (Math.PI * 0.5);
                float ca = (float) Math.cos(a) * width, sa = (float) Math.sin(a) * width * 0.78f;
                ring[k][0] = cx + outX * ca + tanX * sa;
                ring[k][1] = cy;
                ring[k][2] = cz + outZ * ca + tanZ * sa;
            }
            float[] curCol = t < 0.45f ? lerp3(cRoot, cMid, t / 0.45f) : lerp3(cMid, cTip, (t - 0.45f) / 0.55f);
            float curA = alpha * (1.0f - 0.72f * t * t);
            if (prevRing != null) {
                for (int k = 0; k < 4; k++) {
                    int kn = (k + 1) & 3;
                    emitGradientDoubleQuad(pose, vc, prevRing[k], prevRing[kn], ring[kn], ring[k],
                            prevCol, prevA, curCol, curA, full);
                }
            }
            prevRing = ring;
            prevCol = curCol;
            prevA = curA;
        }
    }

    /** 雙面頂點漸層四邊形（底邊 cBot/aBot -> 頂邊 cTop/aTop），用於立體火舌與火焰披風。 */
    private static void emitGradientDoubleQuad(PoseStack.Pose pose, VertexConsumer vc,
                                               float[] b0, float[] b1, float[] t1, float[] t0,
                                               float[] cBot, float aBot, float[] cTop, float aTop, int light) {
        int bot = rgbInt(cBot, aBot), top = rgbInt(cTop, aTop);
        SlimeBodyMesh.Draw.quad(pose, vc, b0, b1, t1, t0, bot, bot, top, top, 0, 1, 0, light, OverlayTexture.NO_OVERLAY);
        SlimeBodyMesh.Draw.quad(pose, vc, b1, b0, t0, t1, bot, bot, top, top, 0, -1, 0, light, OverlayTexture.NO_OVERLAY);
    }

    // =========================================================================
    //  14. QUANTUM — 基底波紋裙 ＋ 金色相變星芒（同網格殘影由 SlimeBodyRenderer 繪製）
    // =========================================================================

    private static void emitQuantumBaseRipples(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                               float animSec, int light, int overlay) {
        // 3 圈高低微幅起伏的金色量子相位干涉波紋（由內亮金向外淡化收細）
        float[][] basis = eulerBasis(0f, 0f, 0f);
        int segs = 30;
        float[] brightGold = lighten(QUANTUM_GOLD, 0.28f);
        for (int ring = 0; ring < 3; ring++) {
            float ph = (animSec * 0.52f + ring / 3.0f) % 1.0f;
            float rIn = 5.9f + ph * 3.8f;
            float bandW = 1.45f * (1.0f - 0.55f * ph);
            float rOut = rIn + bandW;
            float hh = 0.14f * (1.0f - 0.45f * ph);
            float[] col = lerp3(brightGold, QUANTUM_GOLD, ph);
            float[] center = {0f, 0.10f + 0.08f * (float) Math.sin(ph * Math.PI), 0f};
            for (int i = 0; i < segs; i++) {
                float a0 = i * (float) (2.0 * Math.PI / segs), a1 = (i + 1) * (float) (2.0 * Math.PI / segs);
                emitRingSeg(pose, vc, center, basis, rIn, rOut, hh, (float) Math.cos(a0), (float) Math.sin(a0),
                        (float) Math.cos(a1), (float) Math.sin(a1), col, light, overlay);
            }
        }
    }

    /** Quantum 身體周圍緩慢漂移的淡金時空相位干涉豎條（強化量子錯位視覺）。 */
    private static void emitQuantumPhaseShimmer(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] colTop = lighten(QUANTUM_GHOST, 0.25f);
        float[] colBot = QUANTUM_GOLD;
        for (int i = 0; i < 4; i++) {
            float ph = (animSec * 0.55f + i * 0.25f) % 1.0f;
            float az = i * 90f + animSec * 28f;
            float rad = (float) Math.toRadians(az);
            float r = 7.3f + 0.6f * (float) Math.sin(animSec * 3.0f + i);
            float cx = (float) Math.sin(rad) * r, cz = (float) -Math.cos(rad) * r;
            float tx = (float) Math.cos(rad) * 0.24f, tz = (float) Math.sin(rad) * 0.24f;
            float y0 = 1.6f + ph * 6.5f;
            float y1 = y0 + 2.8f;
            float fade = (float) Math.sin(ph * Math.PI);
            emitGradientDoubleQuad(pose, vc,
                    new float[]{cx - tx, y0, cz - tz}, new float[]{cx + tx, y0, cz + tz},
                    new float[]{cx + tx, y1, cz + tz}, new float[]{cx - tx, y1, cz - tz},
                    colBot, alpha * 0.20f * fade, colTop, alpha * 0.72f * fade, full);
        }
    }

    private static void emitQuantumSparkles(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                            float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        for (int i = 0; i < 4; i++) {
            float az = i * 90f + animSec * 36f;
            float[] p = surfaceAnchor(az, 0.55f + 0.18f * (float) Math.sin(animSec * 2.5f + i), shellP);
            p[0] *= 1.24f;
            p[2] *= 1.24f;
            float tw = 0.55f + 0.45f * (float) Math.sin(animSec * 5.0f + i * 1.7f);
            emitFourPointSparkle(pose, vc, p, 0.72f * tw, QUANTUM_GHOST, alpha * tw, full);
        }
    }

    // =========================================================================
    //  15. DERVISH — 赤道旋轉土星環（24 段扁平環帶，0.5 Hz 自轉）＋ 腳下旋風粒子
    // =========================================================================

    // SR2 dervishRing（bone_ring：身體中心，繞 x 轉 20°，前低後高）：內半徑 6.0、外半徑 10.15、厚 0.8 的環，
    // 而且是馬鞍形：前後翹高 0.82、左右壓低 0.82（高度 = 0.82·cos 2θ）。
    // 圖示：外圈紅紫 (145,89,159)、靠身體一圈波浪狀的淡灰紫帶 (156,152,184)、環的側緣和底面 (145,88,156) 稍暗。
    private static final float DERV_R_IN = 6.0f, DERV_R_OUT = 10.15f, DERV_SADDLE = 0.82f, DERV_HALF = 0.40f;

    private static void emitDervishSaturnRing(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float animSec, float[] ringBase, int light, int overlay) {
        float spin = TRAIT_REST_POSE ? 0f : animSec * 0.5f * (float) (2.0 * Math.PI);
        float tilt = (float) Math.toRadians(20.0), ct = (float) Math.cos(tilt), st = (float) Math.sin(tilt);
        // 傾斜方向慢慢左右晃（±6°，不往前翹，前緣一直比嘴低）
        float roll = TRAIT_REST_POSE ? 0f : (float) Math.sin(Math.toRadians(6.0) * Math.sin(animSec * 1.7f));
        // 審核 v4「環太深」：外圈就是 ringBase，內側波浪帶是淡灰紫（Largo 時往主色靠一點），底面只暗一階
        float[] lt = ringBase, dk = mix(DERV_BAND, lighten(ringBase, 0.25f), 0.25f), under = darken(ringBase, 0.86f);
        final int NI = 48;
        // 環的截面（j 繞一圈）：上面從內到外 6 點、下面從外到內 6 點
        final int NR = 6, NJ = NR * 2;
        float[][][] P = new float[NI + 1][NJ][];
        float[][] C = new float[NI + 1][];
        float[][][] col = new float[NI + 1][NJ][];
        for (int i = 0; i <= NI; i++) {
            float th = (float) (2 * Math.PI * i / NI);
            float a = th + spin;                       // 環上的位置（跟著自轉）
            float ca = (float) Math.cos(th), sa = (float) Math.sin(th);
            // 使用者：「環在他旋轉時會像流固體一樣上下移動」、「不太會被自己的環擋住笑容」：
            // 拿掉跟著環剛體轉的馬鞍（前緣有時翹高 0.82 擋住嘴），改成沿環一直繞著走的 3 個起伏（液體感），
            // 起伏在正前方（ca→1）壓小，前緣再往下收一點，所以笑容一直露出來；整片環另外慢慢左右晃（見 dervRingPt 的 roll）
            float front = Math.max(0f, ca);
            float yS = (TRAIT_REST_POSE ? 0f : 0.55f * (float) Math.sin(3 * th - animSec * 3.2f) * (1f - 0.75f * front))
                    - 0.45f * front * front;
            float wave = 8.0f + 0.55f * (float) Math.sin(5 * a);   // 深紫紋的外緣（波浪）
            for (int j = 0; j < NJ; j++) {
                boolean top = j < NR;
                int k = top ? j : NJ - 1 - j;
                float r = DERV_R_IN + (DERV_R_OUT - DERV_R_IN) * k / (NR - 1f);
                float ly = yS + (top ? DERV_HALF : -DERV_HALF);
                float lx = sa * r, lz = -ca * r;       // θ=0 在正前方（−z）
                P[i][j] = dervRingPt(lx, ly, lz, ct, st, shellP, roll);
                float[] c = r < wave ? dk : lt;
                if (r < wave && r > wave - 0.6f) c = mix(dk, lt, 0.5f);   // 波浪邊緣柔一點
                // 使用者：「dervish增加邊緣的陰影」：外緣最後兩圈往暗收（0.88→0.68），貼身體的內緣也暗一點（0.84，像身體擋住的光），
                // 底面外緣一樣再暗一階；用頂點色漸層，從上面看是一圈柔和的暗邊
                float shade = k == NR - 1 ? 0.68f : k == NR - 2 ? 0.88f : k == 0 ? 0.84f : 1f;
                col[i][j] = top ? darken(c, shade) : darken(under, Math.min(1f, shade + 0.06f));
            }
            float rm = (DERV_R_IN + DERV_R_OUT) * 0.5f;
            C[i] = dervRingPt(sa * rm, yS, -ca * rm, ct, st, shellP, roll);
        }
        // 環狀網格的 i 是開放軸：最後一列和第一列重疊，接起來。
        // 繞向改成從外面看逆時針（舊的 false 會讓整片環照成暗面）；法線往上偏 0.5，傾斜 20° 的環上下兩面亮度不會差太多
        emitRingGrid(pose, vc, P, C, col, light, overlay, true, 0.5f);
    }

    /** 環的局部座標 → 繞 x 轉 20°（前低後高）→ 放在身體中心（高 6），跟身體變形。 */
    private static float[] dervRingPt(float lx, float ly, float lz, float ct, float st, SlimeBodyMesh.Params shellP, float roll) {
        float y = ly * ct + lz * st + lx * roll, z = lz * ct - ly * st;   // 前方 lz<0 → y 變低；roll：左右晃
        float[] c = new float[3];
        SlimeBodyMesh.deform(new float[]{0f, 6f, 0f}, shellP, c);
        float[] e = new float[3];
        SlimeBodyMesh.deform(new float[]{lx > 0 ? 6f : -6f, 6f, 0f}, shellP, e);
        float k = Math.abs(e[0]) / 6f;                        // 身體被壓扁變寬時環跟著撐開
        return new float[]{c[0] + lx * k, c[1] + y, c[2] + z * k};
    }

    /** Dervish 腳下與赤道周圍的旋風粒子氣流（AURA CYCLONE）。 */
    private static void emitDervishCycloneSwirls(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                 float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] windCol = lighten(DERV_RING_LT, 0.35f);
        // 3 條螺旋上升的風絲弧帶 + 6 顆旋風微粒
        for (int s = 0; s < 3; s++) {
            float baseAng = animSec * 3.8f + s * (float) (2.0 * Math.PI / 3.0);
            float[] prevLo = null, prevHi = null;
            for (int k = 0; k <= 6; k++) {
                float u = k / 6.0f;
                float a = baseAng + u * 1.85f;
                float rad = 7.4f + u * 3.2f;
                float y = 0.55f + u * 3.6f;
                float[] curLo = {(float) Math.cos(a) * rad, y, (float) Math.sin(a) * rad};
                float[] curHi = {(float) Math.cos(a) * (rad + 0.35f), y + 0.42f, (float) Math.sin(a) * (rad + 0.35f)};
                if (prevLo != null) {
                    float fade = (float) Math.sin(u * Math.PI);
                    emitDoubleQuad(pose, vc, prevLo, curLo, curHi, prevHi,
                            windCol, alpha * 0.65f * fade, full, OverlayTexture.NO_OVERLAY);
                }
                prevLo = curLo; prevHi = curHi;
            }
        }
        for (int i = 0; i < 6; i++) {
            float ph = (animSec * 1.1f + i / 6.0f) % 1.0f;
            float a = animSec * 4.2f + i * (float) (Math.PI / 3.0);
            float rad = 7.2f + ph * 4.0f;
            float y = 0.4f + ph * 5.2f;
            float r = 0.28f * (1f - ph * 0.5f);
            emitBlob(pose, vc, new float[]{(float) Math.cos(a) * rad, y, (float) Math.sin(a) * rad},
                    r, r, r, windCol, windCol, DERV_RING_LT, alpha * (1f - ph), full, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void emitRingSeg(PoseStack.Pose pose, VertexConsumer vc, float[] center, float[][] basis,
                                    float r0, float r1, float hh, float c0, float s0, float c1, float s1,
                                    float[] col, int light, int overlay) {
        float[] it0 = offsetLocal(center, basis, r0 * c0, hh, r0 * s0);
        float[] it1 = offsetLocal(center, basis, r0 * c1, hh, r0 * s1);
        float[] ot0 = offsetLocal(center, basis, r1 * c0, hh, r1 * s0);
        float[] ot1 = offsetLocal(center, basis, r1 * c1, hh, r1 * s1);

        float[] ib0 = offsetLocal(center, basis, r0 * c0, -hh, r0 * s0);
        float[] ib1 = offsetLocal(center, basis, r0 * c1, -hh, r0 * s1);
        float[] ob0 = offsetLocal(center, basis, r1 * c0, -hh, r1 * s0);
        float[] ob1 = offsetLocal(center, basis, r1 * c1, -hh, r1 * s1);

        float[] topCol = lighten(col, 0.14f);
        float[] botCol = darken(col, 0.72f);
        putQuadAutoNormal(pose, vc, it0, ot0, ot1, it1, topCol, 1f, light, overlay);
        putQuadAutoNormal(pose, vc, ib1, ob1, ob0, ib0, botCol, 1f, light, overlay);
        putQuadAutoNormal(pose, vc, ot0, ob0, ob1, ot1, col, 1f, light, overlay);
        putQuadAutoNormal(pose, vc, it1, ib1, ib0, it0, col, 1f, light, overlay);
    }

    // =========================================================================
    //  16. TANGLE — 頭頂花苞：細緻環紋花梗 ＋ 8 片尖頭花瓣（下十字 ＋ 45° 上十字壓在其上）
    // =========================================================================

    private static final float[] TANG_POD_FRUIT  = rgb(0xE8455A);
    private static final float[] TANG_POD_VEGGIE = rgb(0xF08A2C);
    private static final float[] TANG_POD_MEAT   = rgb(0xF2EAD6);

    /** 果莢坐的高度（頭頂往上到花心頂端）。 */
    private static final float TANGLE_POD_BASE = 2.5f;

    /** Where a fruit / veggie pod item sits on a Tangle's flower, in the shell's 16-unit model space; null without a flower. */
    public static float[] tanglePodAnchor(SlimeSpecies primary, SlimeSpecies secondary, SlimeBodyMesh.Params shellP) {
        if (shellP == null || (primary != SlimeSpecies.TANGLE && secondary != SlimeSpecies.TANGLE)) return null;
        boolean splitBack = primary == SlimeSpecies.HONEY || secondary == SlimeSpecies.HONEY
                || primary == SlimeSpecies.ROCK || secondary == SlimeSpecies.ROCK
                || primary == SlimeSpecies.ANGLER || secondary == SlimeSpecies.ANGLER;
        float[] c = surfaceAnchor(splitBack ? 180f : 0f, splitBack ? 0.92f : 0.99f, shellP);
        return new float[]{c[0], c[1] - 0.15f + TANGLE_POD_BASE, c[2]};
    }

    // SR2 tangleFlower（放在頭頂）：一朵攤平的大花，寬 13～14。從上面看是兩層各 6 片寬大的尖花瓣疊成六角星
    // （外層伸到離中心 7.0、幾乎水平；第二層錯開 30°、伸到 5.8、稍微仰起），中間一個立起來的花冠杯
    // （像水仙的副花冠：杯緣一圈小尖齒，杯底是花心）。圖示：黃色花瓣、頭頂一圈深綠花萼。
    // 每一層：{方位起點°, 根離中心, 根高(離頭頂), 長, 最大半寬, 仰角°, 尖端上翹, 兩側下垂}
    // 兩層在重疊處上下至少隔 0.5 px（根高差 0.75 − 兩片厚度 0.3），往外仰角差讓距離越拉越開，不會閃。
    private static final float[][] TANGLE_PETALS = {
            {30f, 0.9f, 0.35f, 7.0f, 2.70f, 4f, 0.30f, 0.14f},
            {0f, 0.8f, 1.10f, 5.6f, 2.30f, 11f, 0.30f, 0.06f}};
    /** 我們的身體靜止時比 SR2 矮約 0.8，整朵花往上補（跟 Batty 耳朵、翅膀一樣）。 */
    private static final float TANGLE_LIFT = 0.6f;
    /** 花冠杯：杯底半徑、杯口半徑、杯高（從第二層花瓣根往上）、杯緣尖齒高。 */
    private static final float TANG_CUP_R0 = 1.35f, TANG_CUP_R1 = 2.05f, TANG_CUP_H = 1.35f, TANG_CUP_TOOTH = 0.30f;

    private static void emitTangleFlowerCrown(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              boolean splitBack, float animSec, int light, int overlay, int bud) {
        float[] base = splitBack ? restAnchor(180f, 0.92f) : new float[]{0f, SlimeBodyMesh.BODY_H, 0f};
        base = new float[]{base[0], base[1] + TANGLE_LIFT, base[2]};
        float sway = TRAIT_REST_POSE ? 0f : (float) Math.sin(animSec * 1.8f);
        // 花萼：頭頂一圈扁扁的深綠圓帽
        float[] cap = jelly(new float[]{base[0], base[1] - TANGLE_LIFT * 0.6f, base[2]}, shellP);   // 從頭頂墊到花瓣根，中間不留縫
        emitBlob(pose, vc, cap, 3.0f, 0.75f + TANGLE_LIFT * 0.6f, 3.0f, lighten(TANG_STALK, 0.10f), TANG_STALK, darken(TANG_STALK, 0.75f), 1f, light, overlay);
        for (int L = 0; L < TANGLE_PETALS.length; L++) {
            float[] f = TANGLE_PETALS[L];
            float[] cRoot = mix(TANG_PETAL_OR_DK, TANG_PETAL, L == 0 ? 0.35f : 0.55f);
            float[] cMid = L == 1 ? lighten(TANG_PETAL, 0.06f) : TANG_PETAL;
            float[] cTip = L == 0 ? TANG_PETAL_LT : lighten(TANG_PETAL_LT, 0.08f);
            for (int k = 0; k < 6; k++) {
                float az = (float) Math.toRadians(f[0] + k * 60f);
                float dx = (float) Math.sin(az), dz = -(float) Math.cos(az);
                float el = (float) Math.toRadians(f[5] + sway * 2.5f);
                emitTanglePetal(pose, vc, shellP, base, dx, dz, f[1], f[2], f[3], f[4], el, f[6], f[7],
                        cRoot, cMid, cTip, light, overlay);
            }
        }
        emitTangleCup(pose, vc, shellP, base, light, overlay);
        // 花心：坐在杯底
        float[] heart = jelly(new float[]{base[0], base[1] + TANGLE_PETALS[1][2] + 0.45f, base[2]}, shellP);
        emitBlob(pose, vc, heart, TANG_CUP_R0 + 0.05f, 0.55f, TANG_CUP_R0 + 0.05f, TANG_BUD_LT, TANG_BUD, darken(TANG_BUD, 0.75f), 1f, light, overlay);
        if (bud == 3) {   // chick pod: a round egg-white pod (fruit and veggie pods show the real item, drawn by SlimeBodyRenderer)
            float[] pc = TANG_POD_MEAT;
            float[] pod = jelly(new float[]{base[0], base[1] + TANGLE_POD_BASE + 1.3f, base[2]}, shellP);
            emitBlob(pose, vc, pod, 1.5f, 1.8f, 1.5f, lighten(pc, 0.15f), pc, darken(pc, 0.82f), 1f, light, overlay);
        }
    }

    /**
     * 花冠杯（SR2 花中間立起來的那圈）：外壁從第二層花瓣根往上微微外擴，杯緣一圈 12 個小尖齒，內壁往下到花心。
     * 外壁 outwardCcw（亮），內壁繞向反過來從杯裡看得到、法線朝外所以自然比較暗（杯裡的陰影）。外壁和內壁隔 0.35 以上，不重疊。
     */
    private static void emitTangleCup(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, float[] base,
                                      int light, int overlay) {
        final int NJ = 36;
        float y0 = base[1] + TANGLE_PETALS[1][2] - 0.2f;
        // 外壁：{半徑, 高}；杯緣兩圈加上尖齒
        float[][] outer = {{TANG_CUP_R0, 0f}, {TANG_CUP_R0 + 0.45f, 0.35f}, {TANG_CUP_R1 - 0.05f, TANG_CUP_H * 0.75f},
                {TANG_CUP_R1, TANG_CUP_H}, {TANG_CUP_R1 - 0.18f, TANG_CUP_H + 0.12f}};
        float[][] inner = {{TANG_CUP_R1 - 0.18f, TANG_CUP_H + 0.12f}, {TANG_CUP_R1 - 0.40f, TANG_CUP_H - 0.05f},
                {TANG_CUP_R0 - 0.05f, 0.65f}, {TANG_CUP_R0 - 0.30f, 0.40f}};
        for (int pass = 0; pass < 2; pass++) {
            float[][] prof = pass == 0 ? outer : inner;
            float[][][] P = new float[prof.length][NJ][];
            float[][] C = new float[prof.length][];
            float[][][] col = new float[prof.length][NJ][];
            for (int i = 0; i < prof.length; i++) {
                float rimK = pass == 0 ? Math.max(0f, (prof[i][1] - TANG_CUP_H * 0.75f) / (TANG_CUP_H * 0.25f + 0.12f))
                        : Math.max(0f, 1f - i);   // 尖齒只長在杯緣
                for (int j = 0; j < NJ; j++) {
                    double a = 2 * Math.PI * j / NJ;
                    float tooth = TANG_CUP_TOOTH * rimK * (float) Math.pow(Math.abs(Math.cos(a * 6.0)), 3.0);
                    float r = prof[i][0], y = y0 + prof[i][1] + tooth;
                    P[i][j] = jelly(new float[]{base[0] + (float) Math.sin(a) * r, y, base[2] - (float) Math.cos(a) * r}, shellP);
                    float k = prof[i][1] / (TANG_CUP_H + 0.12f);
                    col[i][j] = pass == 0 ? mix(mix(TANG_PETAL_OR_DK, TANG_PETAL, 0.55f), TANG_PETAL_LT, Math.min(1f, k))
                            : mix(mix(TANG_PETAL_OR_DK, TANG_PETAL, 0.35f), TANG_PETAL, Math.min(1f, k));
                }
                C[i] = jelly(new float[]{base[0], y0 + prof[i][1], base[2]}, shellP);
            }
            emitRingGrid(pose, vc, P, C, col, light, overlay, pass == 0, pass == 0 ? 0.5f : 0f);
        }
    }

    /** 一片花瓣：葉形（根窄、中段最寬、尖端收尖），厚 0.3，從根往外沿 (dx,dz)、仰角 el，尖端再往上翹 curl，兩側往下垂 droop。 */
    private static void emitTanglePetal(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP, float[] base,
                                        float dx, float dz, float rootR, float rootY, float len, float halfW,
                                        float el, float curl, float droop, float[] cRoot, float[] cMid, float[] cTip,
                                        int light, int overlay) {
        final int NI = 9, NJ = 8;
        float ce = (float) Math.cos(el), se = (float) Math.sin(el);
        float[] wdir = {-dz, 0f, dx};                         // 寬度方向（水平、垂直於花瓣）
        float[] up = {-dx * se, ce, -dz * se};                // 厚度方向（花瓣面的法線）
        float[][][] P = new float[NI][NJ][];
        float[][] C = new float[NI][];
        float[][] col = new float[NI][];
        for (int i = 0; i < NI; i++) {
            float t = i / (NI - 1f);
            // SR2 花瓣：根部就寬、中段最寬，最後三成收成尖角
            float w = halfW * (t < 0.40f ? 0.45f + 0.55f * (float) Math.sin(t / 0.40f * Math.PI / 2)
                    : 1f - (float) Math.pow((t - 0.40f) / 0.60f, 1.4f));
            float th = 0.15f * (1f - 0.6f * t);
            float along = len * t;
            float cx = base[0] + dx * (rootR + along * ce), cz = base[2] + dz * (rootR + along * ce);
            float cy = base[1] + rootY + along * se + curl * t * t;
            for (int j = 0; j < NJ; j++) {
                double a = 2 * Math.PI * j / NJ;
                float cw = (float) Math.cos(a) * w, cu = (float) Math.sin(a) * th
                        - droop * w * (float) Math.cos(a) * (float) Math.cos(a);   // 兩側邊緣略往下垂，花瓣有弧度
                P[i][j] = jelly(new float[]{cx + wdir[0] * cw + up[0] * cu, cy + up[1] * cu, cz + wdir[2] * cw + up[2] * cu}, shellP);
            }
            C[i] = jelly(new float[]{cx, cy, cz}, shellP);
            col[i] = t < 0.5f ? mix(cRoot, cMid, t / 0.5f) : mix(cMid, cTip, (t - 0.5f) / 0.5f);
        }
        float[][][] cij = new float[NI][NJ][];
        for (int i = 0; i < NI; i++) java.util.Arrays.fill(cij[i], col[i]);
        // 從外面看逆時針（舊繞向整片偏暗）；花瓣薄、會透光，法線往上偏，從側面看下面也是金黃色
        emitRingGrid(pose, vc, P, C, cij, light, overlay, true, 1.2f);
    }

    // =========================================================================
    //  18. SABER — 雙枚下彎象牙劍齒 ＋ 口吻雙圓凸起（無耳朵）
    // =========================================================================

    private static void emitSaberTusksAndBrows(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                               float[] browCol, float[] skin, float mouthOpen, int light, int overlay, SlimeBodyMesh.Shape shape) {
        // 吻部（使用者：直接照原版）：臉面本身照 SR2 slime_saber 量出來的凸出量隆起（SlimeBodyMesh.saberMuzzle），
        // 拱形上唇脊＋兩邊唇鞘；邊緣高度 0、顏色 = 身體色，往隆起處漸變成深褐吻部色；眼睛和嘴巴的貼花也貼在同一個面上。
        emitSaberMouth(pose, vc, shellP, shape, mouthOpen, light, overlay);   // 吻部臉面本身是半透明層，另外畫（submitAll 的 2b）
        for (int side : new int[]{-1, 1}) {
            // 劍齒：照 SR2 slime_saber 身體模型上做出來的牙——扁平刀片形，牙根埋在唇鞘底下，從唇鞘下緣長出來
            emitFlatTusk(pose, vc, shellP, shape, side, light, overlay);
        }
    }

    private static final float[] SABER_MOUTH_DK = rgb(0x2A0A0C), SABER_MOUTH = rgb(0x6E0812), SABER_TONGUE = rgb(0xE8788C);

    /**
     * Saber 的嘴（使用者：拔掉貼上去的嘴，用吻部模型做）：拱形上唇正下方的口腔凹口，上緣塞在上唇底下（被唇蓋住），
     * 照表情的 mouthOpen 往下張：閉嘴＝唇下一道深色縫，張嘴＝深紅口腔，開很大時底部露出舌頭。
     * 兩端收到唇鞘內側（|fx| 2.0，劍齒在 2.7）。
     */
    private static void emitSaberMouth(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       SlimeBodyMesh.Shape shape, float open, int light, int overlay) {
        open = Math.max(0f, Math.min(1f, open));
        final int NI = 16, NJ = 6;
        final float HW = 2.0f;
        float depth = 0.60f + 2.0f * open;
        float[][][] P = new float[NI + 1][NJ + 1][];
        float[][][] N = new float[NI + 1][NJ + 1][];
        float[][][] C = new float[NI + 1][NJ + 1][];
        float[] o = new float[3];
        for (int i = 0; i <= NI; i++) {
            float fx = -HW + 2f * HW * i / NI, e = fx / HW;
            float yTop = SlimeBodyMesh.saberLipEdge(Math.abs(fx)) - 0.30f;         // 緊貼倒 V 上唇的下緣
            float yBot = yTop - depth * (float) Math.pow(Math.max(0f, 1f - e * e), 0.6f);
            for (int j = 0; j <= NJ; j++) {
                float t = j / (float) NJ, fy = yTop + (yBot - yTop) * t;
                float[] p = new float[3];
                float lift = SlimeBodyMesh.saberMuzzle(fx, fy, null) + 0.10f;   // 貼在吻部臉面（+0.06）上面
                SlimeBodyMesh.facePointRaw(fx, fy, lift, shellP, shape, p);
                SlimeBodyMesh.facePointRaw(fx, fy, lift + 1f, shellP, shape, o);
                P[i][j] = p;
                N[i][j] = SlimeBodyMesh.norm(o[0] - p[0], o[1] - p[1], o[2] - p[2]);
                float[] c = lerp3(SABER_MOUTH_DK, SABER_MOUTH, SlimeBodyMesh.smoothstep(0.1f, 0.9f, t));
                float tongue = SlimeBodyMesh.smoothstep(0.25f, 0.6f, open) * SlimeBodyMesh.smoothstep(0.55f, 0.9f, t) * (1f - e * e);
                C[i][j] = lerp3(c, SABER_TONGUE, tongue);
            }
        }
        for (int i = 0; i < NI; i++) {
            for (int j = 0; j < NJ; j++) {
                int[][] q = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] v : q) {
                    float[] p = P[v[0]][v[1]], n = N[v[0]][v[1]], c = C[v[0]][v[1]];
                    SlimeBodyMesh.Draw.vert(pose, vc, p[0], p[1], p[2], c[0], c[1], c[2], 1f,
                            0.5f, 0.5f, overlay, light, n[0], n[1], n[2]);
                }
            }
        }
    }

    /**
     * 吻部臉面（平滑重做）：SlimeBodyMesh.saberMuzzle 的解析曲面，fx −5.625..5.625、fy −3.6..4.9，每 0.125 一個格點。
     * 顏色照區域（SR2 body_stripes_saber 量到的位置）：深棕臉斑（含兩根劍齒中間的下巴）＋兩顆圓眉斑，其他是身體色；
     * alpha = max(隆起淡入, 臉斑)，所以隆起的邊緣透出身體外殼、臉斑本身不透明。
     * 平的地方把小格併成大格（MuzzleGrid），形狀、顏色和全部用 0.125 的小格畫幾乎一樣，頂點少很多。
     */
    private static void emitSaberMuzzleFace(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                            SlimeBodyMesh.Shape shape, float[] skin, float[] patch, float[] brow, int light, int overlay,
                                            SlimeBodyRenderer.View view) {
        MuzzleGrid g = view.far() ? MuzzleGrid.FAR : MuzzleGrid.NEAR;
        // 身體轉過去、口吻在背面時看不到的格子不送（判斷方式和臉的貼花一樣）
        boolean[] turned = view.canHideFace() ? new boolean[g.used] : null;
        float[] P = MuzzleGrid.surface(shellP, shape, g.point, g.point.length, turned, turned == null ? null : pose);
        int n = g.used;
        float[] N = new float[n * 3], c = new float[3];
        int[] argb = new int[n];
        for (int v = 0; v < n; v++) {
            int k = g.point[v];
            // 三層由下往上疊（over）：隆起的身體色外殼 → 臉斑 → 眉斑。臉斑淡出的邊只淡 alpha、不混身體色，
            // 不然下巴（沒有隆起、身體本來就比較暗）邊緣會多一圈亮邊
            float dark = MuzzleGrid.normal(P, v, g.near, k, N);
            for (int i = 0; i < 3; i++) {
                float col = skin[i] + (patch[i] - skin[i]) * MuzzleGrid.PATCH[k];
                c[i] = SlimeFace.clamp((col + (brow[i] - col) * MuzzleGrid.BROW[k]) * MuzzleGrid.DARK[k] * dark);
            }
            argb[v] = rgbInt(c, MuzzleGrid.ALPHA[k]);
        }
        float[] shown = null;   // 四個角都背對的格子不送
        if (turned != null) {
            shown = new float[n];
            for (int v = 0; v < n; v++) shown[v] = turned[v] ? 0f : 1f;
        }
        SlimeBodyMesh.Draw.mesh(pose, vc, g.quads, P, N, argb, 0, null, light, overlay, shown, 0.5f);
    }

    /**
     * Saber 吻部的網格：0.125 的格點上，形狀、顏色都夠平的地方併成大格（最大 8×8）；大格的邊如果有小格的角，
     * 就把那個角也放進大格裡，所以大小格相接的地方沒有縫。和鏡頭、動畫無關的部分（凸出量、顏色比例、怎麼併）只算一次。
     */
    static final class MuzzleGrid {
        static final float X0 = -5.625f, Y0 = -3.6f, ST = 0.125f;
        static final int NX = 90, NY = 68, W = NY + 1, COUNT = (NX + 1) * W;
        /** 每個格點：離外殼多高、臉斑和眉斑的混合比例、透明度、往下變暗的比例、下巴的程度。 */
        static final float[] H = new float[COUNT], PATCH = new float[COUNT], BROW = new float[COUNT],
                ALPHA = new float[COUNT], DARK = new float[COUNT], CHIN = new float[COUNT];
        static {
            float[] info = new float[2];
            for (int i = 0; i <= NX; i++)
                for (int j = 0; j <= NY; j++) {
                    int k = i * W + j;
                    float fx = X0 + i * ST, fy = Y0 + j * ST;
                    float h = SlimeBodyMesh.saberMuzzle(fx, fy, info);
                    H[k] = h + 0.06f;   // 抬離身體 0.06，避免和外殼打架出斑點
                    float aS = SlimeBodyMesh.smoothstep(0.01f, 0.20f, h), aP = info[0], aB = info[1];
                    float a2 = aP + aS * (1f - aP), a3 = aB + a2 * (1f - aB);
                    PATCH[k] = a2 > 1e-4f ? aP / a2 : 0f;
                    BROW[k] = a3 > 1e-4f ? aB / a3 : 0f;
                    ALPHA[k] = a3;
                    // SR2 整塊臉斑是同一個顏色（審核 v16：下巴越往下越黑，像黑洞），所以只往下暗一點點
                    DARK[k] = 1f - 0.06f * SlimeBodyMesh.smoothstep(0.5f, -3.2f, fy);
                    CHIN[k] = SlimeBodyMesh.smoothstep(0.8f, -1.6f, fy) * Math.min(1f, a3 * 1.5f);
                }
        }
        /** 四邊形（每 4 個一組，指到 point 的順序）；point 前 used 個是頂點，後面是只用來算法線的鄰點。 */
        final int[] quads, point;
        final int used;
        /** 每個頂點左右下上的鄰點（point 裡的順序）：{i+1, i−1, j+1, j−1}。 */
        final int[] near;

        /** 可以併成的大小（寬、高，小格數），先試大的。 */
        private static final int[][] SIZES = {{8, 8}, {8, 4}, {4, 8}, {4, 4}, {8, 2}, {2, 8}, {4, 2}, {2, 4}, {8, 1}, {1, 8}, {2, 2}, {4, 1}, {1, 4}, {2, 1}, {1, 2}, {1, 1}};

        MuzzleGrid(float posTol, float nrmTol, float colTol) {
            int[] all = new int[COUNT];
            for (int k = 0; k < COUNT; k++) all[k] = k;
            float[] pos = surface(SlimeBodyMesh.Params.REST, SlimeBodyMesh.Shape.SABER, all, COUNT, null, null), nrm = new float[COUNT * 3], dark = new float[COUNT];
            int[] nb = neighbours(all, COUNT, null);
            for (int k = 0; k < COUNT; k++) dark[k] = normal(pos, k, nb, k, nrm);
            byte[] wide = new byte[NX * NY], tall = new byte[NX * NY];   // 每個小格屬於多大的格（左下角記寬高，其他記 −1；0 = 不畫）
            boolean[] corner = new boolean[COUNT], drawn = new boolean[NX * NY];
            for (int i = 0; i < NX; i++)
                for (int j = 0; j < NY; j++) {
                    int k = i * W + j;
                    drawn[i * NY + j] = Math.max(Math.max(ALPHA[k], ALPHA[k + W]), Math.max(ALPHA[k + W + 1], ALPHA[k + 1])) >= 0.004f;
                }
            for (int[] wh : SIZES)
                for (int i = 0; i + wh[0] <= NX; i += wh[0])
                    for (int j = 0; j + wh[1] <= NY; j += wh[1]) {
                        int s = wh[0], h = wh[1];
                        if (!fits(i, j, s, h, wide, drawn, pos, nrm, dark, posTol, nrmTol, colTol)) continue;
                        for (int x = i; x < i + s; x++) for (int y = j; y < j + h; y++) wide[x * NY + y] = -1;
                        wide[i * NY + j] = (byte) s;
                        tall[i * NY + j] = (byte) h;
                        corner[i * W + j] = corner[(i + s) * W + j] = corner[(i + s) * W + j + h] = corner[i * W + j + h] = true;
                    }
            java.util.LinkedHashMap<Integer, Integer> id = new java.util.LinkedHashMap<>();
            java.util.ArrayList<Integer> out = new java.util.ArrayList<>(), rim = new java.util.ArrayList<>();
            for (int i = 0; i < NX; i++)
                for (int j = 0; j < NY; j++) {
                    int s = wide[i * NY + j], h = tall[i * NY + j];
                    if (s <= 0) continue;
                    rim.clear();   // 逆時針一圈，邊上如果有隔壁小格的角也算進來
                    for (int x = 0; x < s; x++) if (corner[(i + x) * W + j]) rim.add((i + x) * W + j);
                    for (int y = 0; y < h; y++) if (corner[(i + s) * W + j + y]) rim.add((i + s) * W + j + y);
                    for (int x = s; x > 0; x--) if (corner[(i + x) * W + j + h]) rim.add((i + x) * W + j + h);
                    for (int y = h; y > 0; y--) if (corner[i * W + j + y]) rim.add(i * W + j + y);
                    int n = rim.size();
                    if (n == 4) out.addAll(rim);
                    else if (s > 1 && h > 1) {     // 從中心點拉扇形，每一個角都用到
                        int mid = (i + s / 2) * W + j + h / 2;
                        for (int q = 0; q < n; q += 2) { out.add(mid); out.add(rim.get(q)); out.add(rim.get((q + 1) % n)); out.add(rim.get(q + 1 < n ? (q + 2) % n : 0)); }
                    } else {                       // 只有一小格寬：兩條長邊之間來回接
                        int c1 = rim.indexOf((i + s) * W + j), c2 = rim.indexOf((i + s) * W + j + h), c3 = rim.indexOf(i * W + j + h);
                        boolean flat = s > 1;                                       // 橫的：下邊和上邊；直的：右邊和左邊
                        int lo = flat ? 0 : c1, hi = flat ? c1 : c2, p = flat ? c3 : n, end = flat ? c2 : c3;   // 一邊往前數、一邊往回數，方向相同
                        while (lo < hi || p > end) {
                            float ta = lo < hi ? along(rim.get(lo + 1), i, j, flat) : 99f, tb = p > end ? along(rim.get((p - 1) % n), i, j, flat) : 99f;
                            int A = rim.get(lo), B = rim.get(p % n), A2 = ta <= tb ? rim.get(++lo) : A, B2 = tb <= ta ? rim.get(--p % n) : B;
                            // 兩邊都前進是四邊形，只有一邊前進時其中兩點相同＝三角形
                            if (flat) { out.add(A); out.add(A2); out.add(B2); out.add(B); }
                            else { out.add(B); out.add(A); out.add(A2); out.add(B2); }
                        }
                    }
                }
            quads = new int[out.size()];
            for (int q = 0; q < quads.length; q++) quads[q] = id.computeIfAbsent(out.get(q), k -> id.size());
            used = id.size();
            int[] mine = id.keySet().stream().mapToInt(Integer::intValue).toArray();
            near = neighbours(mine, used, id);
            point = id.keySet().stream().mapToInt(Integer::intValue).toArray();
        }

        private static float along(int k, int i, int j, boolean x) { return x ? k / W - i : k % W - j; }

        /** 用四個角（兩個三角形）畫這一大格，裡面每個格點的位置、法線、疊出來的顏色都夠接近才可以併。 */
        private static boolean fits(int i, int j, int s, int h, byte[] wide, boolean[] drawn, float[] pos, float[] nrm, float[] dark, float posTol, float nrmTol, float colTol) {
            for (int a = i; a < i + s; a++) for (int b = j; b < j + h; b++) if (!drawn[a * NY + b] || wide[a * NY + b] != 0) return false;
            if (s * h == 1) return true;
            int k0 = i * W + j, k1 = (i + s) * W + j, k2 = k1 + h, k3 = k0 + h;
            for (int a = 0; a <= s; a++)
                for (int b = 0; b <= h; b++) {
                    int k = (i + a) * W + j + b;
                    float u = (float) a / s, v = (float) b / h;
                    // 三角形 0-1-2（u ≥ v）或 2-3-0
                    float w0 = 1 - Math.max(u, v), w2 = Math.min(u, v), w1 = Math.max(u - v, 0), w3 = Math.max(v - u, 0);
                    for (int c = 0; c < 3; c++) {
                        if (Math.abs(w0 * pos[k0 * 3 + c] + w1 * pos[k1 * 3 + c] + w2 * pos[k2 * 3 + c] + w3 * pos[k3 * 3 + c] - pos[k * 3 + c]) > posTol) return false;
                        if (Math.abs(w0 * nrm[k0 * 3 + c] + w1 * nrm[k1 * 3 + c] + w2 * nrm[k2 * 3 + c] + w3 * nrm[k3 * 3 + c] - nrm[k * 3 + c]) > nrmTol) return false;
                    }
                    float al = w0 * ALPHA[k0] + w1 * ALPHA[k1] + w2 * ALPHA[k2] + w3 * ALPHA[k3];
                    if (Math.abs(al - ALPHA[k]) > colTol) return false;
                    for (int c = 0; c < 3; c++) {
                        float mix = w0 * part(k0, c, dark) + w1 * part(k1, c, dark) + w2 * part(k2, c, dark) + w3 * part(k3, c, dark);
                        if (Math.abs(mix * al - part(k, c, dark) * ALPHA[k]) > colTol) return false;
                    }
                }
            return true;
        }

        /** 顏色裡身體色、臉斑、眉斑各佔多少。 */
        private static float part(int k, int c, float[] dark) {
            float w = c == 2 ? BROW[k] : (1 - BROW[k]) * (c == 1 ? PATCH[k] : 1 - PATCH[k]);
            return w * DARK[k] * dark[k];
        }

        private static int[] neighbours(int[] mine, int n, java.util.Map<Integer, Integer> id) {
            int[] nb = new int[n * 4];
            for (int v = 0; v < n; v++) {
                int i = mine[v] / W, j = mine[v] % W;
                int[] k = {Math.min(NX, i + 1) * W + j, Math.max(0, i - 1) * W + j, i * W + Math.min(NY, j + 1), i * W + Math.max(0, j - 1)};
                for (int c = 0; c < 4; c++) nb[v * 4 + c] = id == null ? k[c] : id.computeIfAbsent(k[c], x -> id.size());
            }
            return nb;
        }

        // 外殼本身很圓滑：每 0.625 × 0.5 px 算一次外殼的點和法線，中間用三次內插（看得到的地方最多差 0.016 px ＝ 1/1000 格，在幾乎透明的最外圈），凸出量再逐點加上去
        private static final int CX = 5, CY = 4, MI = NX / CX + 1, MJ = NY / CY + 1;
        private static final SlimeBodyMesh.Rest[] KNOTS = new SlimeBodyMesh.Rest[SlimeBodyMesh.Shape.values().length];
        private static final int[] BX = new int[NX + 1], BY = new int[NY + 1];
        private static final float[] WX = new float[(NX + 1) * 4], WY = new float[(NY + 1) * 4];
        static {
            cubic(NX, CX, MI, BX, WX);
            cubic(NY, CY, MJ, BY, WY);
        }

        /** 近處：形狀差 ≤ 0.008 px（1/2000 格）、顏色差 ≤ 3/255。 （要用到上面的表，所以放在這裡。）*/
        static final MuzzleGrid NEAR = new MuzzleGrid(0.008f, 0.03f, 3f / 255f);
        /** 遠處（24 格 × 體型以外，1 px 大約是 1080p 畫面的 1.6 個像素）。 */
        static final MuzzleGrid FAR = new MuzzleGrid(0.10f, 0.25f, 24f / 255f);

        /** 每 CX × CY 小格一個外殼點的靜止位置，每種體型第一次用到時算好。 */
        private static SlimeBodyMesh.Rest knots(SlimeBodyMesh.Shape shape) {
            SlimeBodyMesh.Rest k = KNOTS[shape.ordinal()];
            if (k == null) {
                float[] p = new float[MI * MJ * 9], r = new float[3];
                for (int i = 0; i < MI; i++)
                    for (int j = 0; j < MJ; j++) SlimeBodyMesh.faceRest(X0 + i * CX * ST, Y0 + j * CY * ST, shape, p, (i * MJ + j) * 9, r);
                KNOTS[shape.ordinal()] = k = new SlimeBodyMesh.Rest(p);
            }
            return k;
        }

        private static void cubic(int n, int step, int m, int[] base, float[] w) {
            for (int i = 0; i <= n; i++) {
                int b = Math.max(0, Math.min(m - 4, i / step - 1));
                float t = (float) i / step - b;
                base[i] = b;
                for (int a = 0; a < 4; a++) {
                    float l = 1f;
                    for (int c = 0; c < 4; c++) if (c != a) l *= (t - c) / (a - c);
                    w[i * 4 + a] = l;
                }
            }
        }

        /**
         * 格點 pts 這一幀的位置（每點 3 個數）。turned 不是 null 時，順便記下前 turned.length 點所在的外殼是不是背對鏡頭
         * （鏡頭在 pose 的原點）。
         */
        static float[] surface(SlimeBodyMesh.Params bp, SlimeBodyMesh.Shape shape, int[] pts, int n, boolean[] turned, PoseStack.Pose pose) {
            SlimeBodyMesh.Rest rest = knots(shape);
            float[] knot = new float[MI * MJ * 6], b = new float[6], d = new float[rest.p.length];
            SlimeBodyMesh.deform(rest, bp, shape, d);
            for (int k = 0; k < MI * MJ; k++) {
                SlimeBodyMesh.faceBasis(d, k * 9, b);
                System.arraycopy(b, 0, knot, k * 6, 6);
            }
            float[] col = new float[(NX + 1) * MJ * 6];   // 先沿 x 內插
            for (int i = 0; i <= NX; i++)
                for (int o = 0; o < MJ * 6; o++) {
                    int k = BX[i] * MJ * 6 + o, w = i * 4;
                    col[i * MJ * 6 + o] = WX[w] * knot[k] + WX[w + 1] * knot[k + MJ * 6] + WX[w + 2] * knot[k + 2 * MJ * 6] + WX[w + 3] * knot[k + 3 * MJ * 6];
                }
            float[] out = new float[n * 3];
            org.joml.Vector3f eye = new org.joml.Vector3f();
            float margin = turned == null ? 0f : SlimeBodyMesh.FaceSurface.hideMargin(SlimeBodyMesh.FaceSurface.eyeLocal(pose, eye), 1.0f);
            for (int v = 0; v < n; v++) {
                int i = pts[v] / W, j = pts[v] % W, k = (i * MJ + BY[j]) * 6, w = j * 4;
                float w0 = WY[w], w1 = WY[w + 1], w2 = WY[w + 2], w3 = WY[w + 3], h = H[pts[v]];
                for (int c = 0; c < 3; c++)
                    out[v * 3 + c] = w0 * (col[k + c] + col[k + c + 3] * h) + w1 * (col[k + c + 6] + col[k + c + 9] * h)
                            + w2 * (col[k + c + 12] + col[k + c + 15] * h) + w3 * (col[k + c + 18] + col[k + c + 21] * h);
                if (turned != null && v < turned.length) {
                    float ex = eye.x - out[v * 3], ey = eye.y - out[v * 3 + 1], ez = eye.z - out[v * 3 + 2];
                    float dot = (w0 * col[k + 3] + w1 * col[k + 9] + w2 * col[k + 15] + w3 * col[k + 21]) * ex
                            + (w0 * col[k + 4] + w1 * col[k + 10] + w2 * col[k + 16] + w3 * col[k + 22]) * ey
                            + (w0 * col[k + 5] + w1 * col[k + 11] + w2 * col[k + 17] + w3 * col[k + 23]) * ez;
                    turned[v] = dot < -margin * (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
                }
            }
            return out;
        }

        /** 第 v 個頂點（格點 k）的法線寫進 out，回傳唇緣底下背光要乘的亮度（下巴不算）。 */
        static float normal(float[] P, int v, int[] near, int k, float[] out) {
            int a = near[v * 4] * 3, b = near[v * 4 + 1] * 3, c = near[v * 4 + 2] * 3, d = near[v * 4 + 3] * 3, o = v * 3;
            float ux = P[a] - P[b], uy = P[a + 1] - P[b + 1], uz = P[a + 2] - P[b + 2], vx = P[c] - P[d], vy = P[c + 1] - P[d + 1], vz = P[c + 2] - P[d + 2];
            float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
            float l = 1f / (float) Math.sqrt(x * x + y * y + z * z);
            if (x * P[o] + y * (P[o + 1] - 6f) + z * P[o + 2] < 0f) l = -l;
            x *= l; y *= l; z *= l;
            // 下巴（臉斑在唇線以下那段）朝下，照實際法線打光會越往下越黑；法線往上偏，讓整塊臉斑亮度接近上半
            float chin = CHIN[k], dark = y < 0f ? 1f + 0.18f * y * (1f - chin) : 1f;
            if (chin > 0f) {
                y += 0.95f * chin;
                l = 1f / (float) Math.sqrt(x * x + y * y + z * z);
                x *= l; y *= l; z *= l;
            }
            out[o] = x; out[o + 1] = y; out[o + 2] = z;
            return dark;
        }
    }

    static float[] scaleRgb(float[] c, float[] k) { return new float[]{c[0] * k[0], c[1] * k[1], c[2] * k[2]}; }

    /** SR2 劍齒中心線 {離中線 x, 離身體中心高 fy, 凸出臉面 out, 半寬, 半厚}：第一列埋在身體裡。 */
    private static final float[][] SABER_TUSK_LINE = {
            {2.55f, 0.40f, 0.20f, 0.66f, 0.22f},
            {2.48f, -0.40f, 0.85f, 0.78f, 0.26f},
            {2.48f, -1.10f, 0.95f, 0.73f, 0.25f},
            {2.43f, -1.80f, 1.02f, 0.54f, 0.22f},
            {2.32f, -2.45f, 1.06f, 0.28f, 0.16f},
            {2.22f, -3.00f, 1.04f, 0.04f, 0.04f}};   // SR2 正面輪廓：fy −0.5～−1.0 佔 |fx| 1.7～3.25，往下收到 fy −3.1 的尖

    /** 12 緯 × 20 經的球面網格，每列 21 個格點（頭尾重複），從外面看逆時針。 */
    private static final int[] SPHERE_QUADS = new int[12 * 20 * 4];
    static {
        for (int i = 0, at = 0; i < 12; i++)
            for (int j = 0; j < 20; j++) {
                int k = i * 21 + j;
                SPHERE_QUADS[at++] = k; SPHERE_QUADS[at++] = k + 21; SPHERE_QUADS[at++] = k + 22; SPHERE_QUADS[at++] = k + 1;
            }
    }

    /** 平滑橢球（12×20 格、解析法線），顏色由上往下 colTop → colBot 漸層。 */
    static void emitSmoothBlob(PoseStack.Pose pose, VertexConsumer vc, float[] c, float rx, float ry, float rz,
                               float[] colTop, float[] colBot, int light, int overlay) {
        final int LAT = 12, LON = 20, W = LON + 1;
        float[] pos = new float[(LAT + 1) * W * 3], nrm = new float[pos.length];
        int[] argb = new int[(LAT + 1) * W];
        for (int i = 0; i <= LAT; i++) {
            double th = Math.PI * i / LAT - Math.PI / 2;
            float cy = (float) Math.sin(th), cr = (float) Math.cos(th);
            int col = rgbInt(lerp3(colBot, colTop, 0.5f + 0.5f * cy), 1f);
            for (int j = 0; j <= LON; j++) {
                double ph = 2 * Math.PI * j / LON;
                float nx = cr * (float) Math.cos(ph), nz = cr * (float) Math.sin(ph);
                int k = i * W + j;
                pos[k * 3] = c[0] + nx * rx; pos[k * 3 + 1] = c[1] + cy * ry; pos[k * 3 + 2] = c[2] + nz * rz;
                System.arraycopy(SlimeBodyMesh.norm(nx / rx, cy / ry, nz / rz), 0, nrm, k * 3, 3);
                argb[k] = col;
            }
        }
        SlimeBodyMesh.Draw.mesh(pose, vc, SPHERE_QUADS, pos, nrm, argb, 0, null, light, overlay, null, 0f);
    }

    private static void emitFlatTusk(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                     SlimeBodyMesh.Shape shape, int side, int light, int overlay) {
        final int NJ = 12, NI = SABER_TUSK_LINE.length;
        float[][][] P = new float[NI][NJ][];
        float[][] C = new float[NI][];
        float[][] col = new float[NI][];
        for (int i = 0; i < NI; i++) {
            float[] r = SABER_TUSK_LINE[i];
            float[] c = new float[3], o = new float[3], cx = new float[3];
            SlimeBodyMesh.facePointRaw(side * r[0], r[1], r[2], shellP, shape, c);
            SlimeBodyMesh.facePointRaw(side * r[0], r[1], r[2] + 0.2f, shellP, shape, o);
            SlimeBodyMesh.facePointRaw(side * r[0] + 0.2f, r[1], r[2], shellP, shape, cx);
            float[] n = sub(o, c); n = SlimeBodyMesh.norm(n[0], n[1], n[2]);           // 臉面法線（厚度方向）
            float[] w = sub(cx, c);                                                    // 寬度方向（沿臉面水平）
            float wd = w[0] * n[0] + w[1] * n[1] + w[2] * n[2];
            w = SlimeBodyMesh.norm(w[0] - n[0] * wd, w[1] - n[1] * wd, w[2] - n[2] * wd);
            for (int j = 0; j < NJ; j++) {
                double a = 2 * Math.PI * j / NJ;
                float cw = (float) Math.cos(a) * r[3], ct = (float) Math.sin(a) * r[4];
                P[i][j] = new float[]{c[0] + w[0] * cw + n[0] * ct, c[1] + w[1] * cw + n[1] * ct, c[2] + w[2] * cw + n[2] * ct};
            }
            C[i] = c;
            float u = i / (NI - 1f);
            // 牙根（埋在唇袋裡、被上唇擋住那段）用暖色的深奶油，不用灰白——審核 v16：那段原本是深灰 (96,87,79)
            col[i] = i == 0 ? SABER_TUSK_DK : lerp3(SABER_TUSK, SABER_TUSK_DK, 0.30f * u * u);
        }
        emitBladeLit(pose, vc, P, C, col, light, overlay, 0.3f);   // 上段亮、往尖端和內緣稍暗，像 SR2 模型的打光
    }

    /**
     * 跟 emitRingGrid 一樣的管狀網格（法線朝外），但四邊形照「從外面看逆時針」排，再把打光法線往上偏 upBend。
     * 遊戲會依四邊形繞向翻轉打光法線（見 SlimeFace.emitLayers 的 litUp），emitRingGrid 排出來的從外面看是順時針，
     * 所以那邊的打光法線其實是反的（往上偏反而變暗）；劍齒改走這裡。實測正面劍齒中段：emitRingGrid (173,138,108)、
     * 這裡 upBend 0.3 → (226,181,138)，SR2 圖示 (225,183,145)；upBend 0.9 會整片打到最亮、沒有陰影。
     * emitRingGrid 本身不動，用它的其他特徵外觀不變。
     */
    private static void emitBladeLit(PoseStack.Pose pose, VertexConsumer vc, float[][][] P, float[][] C, float[][] col,
                                     int light, int overlay, float upBend) {
        int ni = P.length, nj = P[0].length;
        float[][][] N = new float[ni][nj][];
        for (int i = 0; i < ni; i++) {
            for (int j = 0; j < nj; j++) {
                float[] u0 = P[Math.max(0, i - 1)][j], u1 = P[Math.min(ni - 1, i + 1)][j];
                float[] v0 = P[i][(j + nj - 1) % nj], v1 = P[i][(j + 1) % nj];
                float ux = u1[0] - u0[0], uy = u1[1] - u0[1], uz = u1[2] - u0[2];
                float vx = v1[0] - v0[0], vy = v1[1] - v0[1], vz = v1[2] - v0[2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                float[] out = {P[i][j][0] - C[i][0], P[i][j][1] - C[i][1], P[i][j][2] - C[i][2]};
                float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (l < 1e-5f) {   // 尖端（半徑 0）：沿軸往外
                    float[] o = i == ni - 1 ? C[Math.max(0, i - 1)] : C[Math.min(ni - 1, i + 1)];
                    nx = C[i][0] - o[0]; ny = C[i][1] - o[1]; nz = C[i][2] - o[2];
                } else if (nx * out[0] + ny * out[1] + nz * out[2] < 0) { nx = -nx; ny = -ny; nz = -nz; }
                N[i][j] = SlimeBodyMesh.norm(nx, ny, nz);
            }
        }
        for (int i = 0; i < ni - 1; i++) {
            for (int j = 0; j < nj; j++) {
                int j1 = (j + 1) % nj;
                int[][] q = {{i, j}, {i, j1}, {i + 1, j1}, {i + 1, j}};
                float[] a = P[i][j], b = P[i][j1], c = P[i + 1][j1], d = P[i + 1][j];
                // a→b→c→d 的右手法線 = (c−a)×(d−b)；要朝外（從外面看逆時針），朝內就反過來排
                float ex = c[0] - a[0], ey = c[1] - a[1], ez = c[2] - a[2];
                float fx = d[0] - b[0], fy = d[1] - b[1], fz = d[2] - b[2];
                float rx = ey * fz - ez * fy, ry = ez * fx - ex * fz, rz = ex * fy - ey * fx;
                float[] nm = N[i][j];
                if (rx * nm[0] + ry * nm[1] + rz * nm[2] < 0) q = new int[][]{{i, j}, {i + 1, j}, {i + 1, j1}, {i, j1}};
                for (int[] k : q) {
                    float[] p = P[k[0]][k[1]], n0 = N[k[0]][k[1]], cc = col[k[0]];
                    float[] nn = SlimeBodyMesh.norm(n0[0], n0[1] + upBend, n0[2]);
                    SlimeBodyMesh.Draw.vert(pose, vc, p[0], p[1], p[2], cc[0], cc[1], cc[2], 1f,
                            0.5f, 0.5f, overlay, light, nn[0], nn[1], nn[2]);
                }
            }
        }
    }

    /**
     * 沿 Catmull-Rom 曲線（經過 pts）長出圓截面管，半徑在第 2 點（出嘴處）前維持 r0、之後收尖到 r1；
     * 根部端點收成圓頭（藏在身體裡），整條用平滑法線。
     */
    private static void emitRoundTusk(PoseStack.Pose pose, VertexConsumer vc, float[][] pts, float r0, float r1,
                                      float[] skin, int light, int overlay) {
        final int SEG = 22, RING = 12;
        int nSpan = pts.length - 1;
        float[][] C = new float[SEG + 1][];
        for (int i = 0; i <= SEG; i++) {
            float u = i / (float) SEG * nSpan;
            int k = Math.min(nSpan - 1, (int) u);
            float t = u - k;
            float[] p0 = pts[Math.max(0, k - 1)], p1 = pts[k], p2 = pts[k + 1], p3 = pts[Math.min(nSpan, k + 2)];
            float[] c = new float[3];
            for (int d = 0; d < 3; d++) {
                c[d] = 0.5f * ((2 * p1[d]) + (-p0[d] + p2[d]) * t + (2 * p0[d] - 5 * p1[d] + 4 * p2[d] - p3[d]) * t * t
                        + (-p0[d] + 3 * p1[d] - 3 * p2[d] + p3[d]) * t * t * t);
            }
            C[i] = c;
        }
        float uLip = 1f / nSpan;   // 出嘴處的參數位置
        float[] nPrev = null;
        float[][][] ring = new float[SEG + 1][RING][];
        float[][][] nrm = new float[SEG + 1][RING][];
        for (int i = 0; i <= SEG; i++) {
            float[] T = sub(C[Math.min(SEG, i + 1)], C[Math.max(0, i - 1)]);
            T = SlimeBodyMesh.norm(T[0], T[1], T[2]);
            float[] N;
            if (nPrev == null) {
                float[] ref = Math.abs(T[1]) < 0.9f ? new float[]{0, 1, 0} : new float[]{1, 0, 0};
                N = cross(cross(T, ref), T);
            } else {
                float dp = nPrev[0] * T[0] + nPrev[1] * T[1] + nPrev[2] * T[2];
                N = new float[]{nPrev[0] - T[0] * dp, nPrev[1] - T[1] * dp, nPrev[2] - T[2] * dp};
            }
            N = SlimeBodyMesh.norm(N[0], N[1], N[2]);
            nPrev = N;
            float[] B = cross(T, N);
            float u = i / (float) SEG;
            float rad;
            if (u <= uLip) {
                float k = u / uLip;                       // 根部圓頭：0 → r0（四分之一圓）
                rad = r0 * (float) Math.sqrt(Math.max(0f, 1f - (1f - k) * (1f - k)));
                rad = Math.max(rad, 0.02f);
            } else {
                float k = (u - uLip) / (1f - uLip);
                // 中段加粗：出嘴後先鼓起（約 1/3 處最粗）再收尖
                float bulge = 1f + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, k * 1.4f));
                rad = (r0 + (r1 - r0) * (float) Math.pow(k, 1.6)) * bulge;
            }
            for (int j = 0; j < RING; j++) {
                double a = 2 * Math.PI * j / RING;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                float[] n = {N[0] * ca + B[0] * sa, N[1] * ca + B[1] * sa, N[2] * ca + B[2] * sa};
                nrm[i][j] = n;
                ring[i][j] = new float[]{C[i][0] + n[0] * rad, C[i][1] + n[1] * rad, C[i][2] + n[2] * rad};
            }
        }
        for (int i = 0; i < SEG; i++) {
            float u = (i + 0.5f) / SEG;
            float[] col = lerp3(SABER_TUSK_DK, SABER_TUSK, Math.min(1f, 0.35f + u));
            // the top of the tusk melts into the skin: skin colour at the root, tusk colour a little way out of the mouth
            float melt = Math.min(1f, Math.max(0f, (u - uLip * 0.55f) / (uLip * 1.25f + 0.10f)));
            col = lerp3(skin, col, melt * melt * (3f - 2f * melt));
            for (int j = 0; j < RING; j++) {
                int j1 = (j + 1) % RING;
                int[][] idx = {{i, j}, {i, j1}, {i + 1, j1}, {i + 1, j}};
                for (int[] q : idx) {
                    float[] p = ring[q[0]][q[1]], n = nrm[q[0]][q[1]];
                    SlimeBodyMesh.Draw.vert(pose, vc, p[0], p[1], p[2], col[0], col[1], col[2], 1f,
                            0.5f, 0.5f, overlay, light, n[0], n[1], n[2]);
                }
            }
        }
    }

    private static float[] sub(float[] a, float[] b) { return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static final float[] SABER_MUZZLE_RGB = rgb(0x8C6440);
    private static final float[] SABER_SKIN_RGB = rgb(0xD2A26D);
    // SR2 圖示：身體 (200,154,104)、臉斑 (153,108,65)、眉斑 (112,85,60) → 對身體色的倍率
    private static final float[] SABER_PATCH_K = {0.765f, 0.70f, 0.625f}, SABER_BROW_K = {0.56f, 0.55f, 0.58f};
    private static final float[] SABER_PATCH_RGB = scaleRgb(SABER_SKIN_RGB, SABER_PATCH_K), SABER_BROW_SPOT_RGB = scaleRgb(SABER_SKIN_RGB, SABER_BROW_K);   // = SlimeFace.SABER_BODY

    // =========================================================================
    //  19. YOLKY — SR2 扁帽形：置中蛋白圓盤 ＋ 暖金蛋黃內光
    // =========================================================================

    /**
     * Yolky 蛋白：照 SR2 SR2_yolky_body（跟 Puddle 同一個扁帽形，頂點色 R 通道＝蛋黃）的裙擺部分，
     * 置中的圓盤：寬 20、厚約 2，外緣圓潤，最後收進蛋黃底下。動態跟身體共用 SlimeBodyMesh.puddleLathe
     * （下垂時往外攤、外緣水波紋、晃動），蛋黃和蛋白才會一起動、不會分開。
     */
    private static void emitYolkyEggWhiteSkirt(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                               float animSec, int light, int overlay) {
        final float[][] prof = SlimeBodyMesh.YOLK_WHITE_PROFILE;
        final int NP = prof.length, SEG = 40;
        float[][][] P = new float[NP][SEG + 1][];
        float[][] nProf = new float[NP][];
        for (int i = 0; i < NP; i++) {   // 輪廓平面上的外法線：切線 (dR, dY) 順時針轉 90°
            float[] pa = prof[Math.max(0, i - 1)], pb = prof[Math.min(NP - 1, i + 1)];
            float dR = pb[0] - pa[0], dY = pb[1] - pa[1];
            float l = (float) Math.sqrt(dR * dR + dY * dY) + 1e-6f;
            nProf[i] = new float[]{dY / l, -dR / l};
        }
        for (int j = 0; j <= SEG; j++) {
            float ang = j * (float) (2.0 * Math.PI / SEG);
            for (int i = 0; i < NP; i++) {
                float[] o = new float[3];
                SlimeBodyMesh.puddleLathe(prof[i][0], prof[i][1], ang, prof[i][2], shellP, o);
                P[i][j] = o;
            }
        }
        float[] shine = SlimeBodyMesh.norm(-0.35f, 0.85f, -0.4f);
        for (int i = 0; i < NP - 1; i++) {
            for (int j = 0; j < SEG; j++) {
                int[][] idx = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] q : idx) {
                    float[] p = P[q[0]][q[1]];
                    float ang = q[1] * (float) (2.0 * Math.PI / SEG);
                    float[] np = nProf[q[0]];
                    float[] n = {np[0] * (float) Math.cos(ang), np[1], np[0] * (float) Math.sin(ang)};
                    // 上面白、外緣和底面帶一點奶油色；頂面一條濕亮高光
                    float rim = Math.min(1f, prof[q[0]][0] / 10f);
                    float[] col = lerp3(YOLKY_WHITE, YOLKY_CREAM, n[1] < -0.3f ? 1f : 0.55f * rim * rim * rim);
                    float spec = Math.max(0f, n[0] * shine[0] + n[1] * shine[1] + n[2] * shine[2]);
                    col = lerp3(col, new float[]{1f, 1f, 0.98f}, Math.min(0.7f, (float) Math.pow(spec, 14.0)));
                    SlimeBodyMesh.Draw.vert(pose, vc, p[0], p[1], p[2], col[0], col[1], col[2], 1f,
                            0.5f, 0.5f, overlay, light, n[0], n[1], n[2]);
                }
            }
        }
    }

    private static float[] lerp3(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static void emitYolkyCoreGlow(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                          float animSec, float alpha) {
        float[] center = new float[3];
        SlimeBodyMesh.puddleLathe(0f, 4.6f, 0f, 0f, shellP, center);   // 蛋黃圓頂中心（扁帽形，中心軸上）
        float pulse = 0.94f + 0.08f * (float) Math.sin(animSec * 2.2f);
        float[][] b = eulerBasis(0f, 0f, 0f);
        float r = 3.4f * pulse;
        emitTranslucentBox(pose, vc, new float[]{center[0], center[1] - r * 0.7f, center[2]}, b,
                r, r, r * 0.85f, r * 0.85f, r * 1.4f, YOLKY_CORE, alpha * 0.55f, LightCoordsUtil.FULL_BRIGHT);
    }

    // =========================================================================
    //  20. TWIN — 雙子星公轉雙球（紅球 ＋ 冰青球，0.4 Hz 雙軌環繞）
    // =========================================================================

    private static void emitTwinOrbitingSpheres(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                                float animSec, float twinBlend, int light, int overlay) {
        // 使用者：「他的外觀要調」。SR2 圖示：一紅一藍兩顆亮面小球貼著身體輪廓繞（球直徑約身體寬的 1/5），
        // 不是飄在頭頂上方的多面體。改成平滑法線＋上亮下暗漸層＋一個高光點的圓球，軌道貼近身體、斜著繞。
        // 實機（references/batch4/twin/ingame）兩顆球在暗處也是亮的（SR2 TwinOrbitals 材質有 _TwinGlowIntensity）：用全亮光照
        int glow = LightCoordsUtil.FULL_BRIGHT;
        // 使用者：「Change with the colour」。大顆跟身體同色、小顆是另一色（粉紅身體：大紅小藍；藍身體：大藍小紅），
        // 變色時和身體一起淡入淡出（twinBlend 0 粉 → 1 藍，約 0.9 秒）
        float t = Math.max(0f, Math.min(1f, twinBlend));
        float[] pA = twinOrbPos(animSec, 0);
        emitGlossyOrb(pose, vc, pA, TWIN_ORB_R, mixRgb(TWIN_ORB_RED_TOP, TWIN_ORB_BLUE_TOP, t),
                mixRgb(TWIN_ORB_RED, TWIN_ORB_BLUE, t), mixRgb(TWIN_ORB_RED_BOT, TWIN_ORB_BLUE_BOT, t), glow, overlay);
        float[] pB = twinOrbPos(animSec, 1);
        emitGlossyOrb(pose, vc, pB, TWIN_ORB_R * 0.94f, mixRgb(TWIN_ORB_BLUE_TOP, TWIN_ORB_RED_TOP, t),
                mixRgb(TWIN_ORB_BLUE, TWIN_ORB_RED, t), mixRgb(TWIN_ORB_BLUE_BOT, TWIN_ORB_RED_BOT, t), glow, overlay);
    }

    /**
     * 兩顆球在同一條斜軌道上對面繞（0.4 Hz）：軌道中心 (0, 6.5, 0)、半徑 10.5（身體半寬約 8，球半徑 1.65，
     * 中間留約 0.8 px，不穿進半透明的身體）；轉到臉前面（−z）時升高 5、轉到背後降低 5，不擋臉。
     */
    private static float[] twinOrbPos(float animSec, int which) {
        float ang = animSec * 0.4f * (float) (2.0 * Math.PI) + which * (float) Math.PI;
        float bob = (which == 0 ? 1f : -1f) * 0.4f * (float) Math.sin(animSec * 2.2f);
        float sn = (float) Math.sin(ang), cs = (float) Math.cos(ang);
        return new float[]{cs * TWIN_ORBIT_R, 6.5f - 5.0f * sn + bob, sn * TWIN_ORBIT_R};
    }

    private static final float TWIN_ORBIT_R = 10.5f;

    private static float[] mixRgb(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }
    private static final float TWIN_ORB_R = 1.65f;
    // SR2 圖示的兩顆球：紅 (232,72,88)、亮 (248,120,130)、暗 (184,32,64)；藍 (56,136,248)、亮 (8,168,248)→(120,200,255)、暗 (24,80,200)
    private static final float[] TWIN_ORB_RED      = rgb(0xE84858);
    private static final float[] TWIN_ORB_RED_TOP  = rgb(0xF88A92);
    private static final float[] TWIN_ORB_RED_BOT  = rgb(0xE03C54);   // 審核 r1 P2「暗面 V0.54～0.64，SR2 0.91」：暗面提亮
    private static final float[] TWIN_ORB_BLUE     = rgb(0x3888F8);
    private static final float[] TWIN_ORB_BLUE_TOP = rgb(0x78C8FF);
    private static final float[] TWIN_ORB_BLUE_BOT = rgb(0x2C74F0);

    /**
     * 平滑圓球（12 緯 × 20 經，每個頂點用球心往外的法線，遊戲打光是平滑的，不會一格一格）：
     * 顏色從底部暗色經中間色到頂部亮色，左上前方一個柔和高光點（照 SR2 圖示）。不透明，單一層面。
     */
    static void emitGlossyOrb(PoseStack.Pose pose, VertexConsumer vc, float[] c, float r,
                              float[] colTop, float[] colMid, float[] colBot, int light, int overlay) {
        final int lat = 12, lon = 20, w = lon + 1;
        final float hx = 0.45f, hy = 0.70f, hz = -0.55f;   // 高光方向（左上前方；臉朝 −z）
        float[] pos = new float[(lat + 1) * w * 3], nrm = new float[pos.length], col = new float[3];
        int[] argb = new int[(lat + 1) * w];
        for (int i = 0; i <= lat; i++) {
            double t = Math.PI * i / lat - Math.PI / 2;
            for (int j = 0; j <= lon; j++) {
                double p = 2 * Math.PI * j / lon;
                float nx = (float) (Math.cos(t) * Math.cos(p));
                float ny = (float) Math.sin(t);
                float nz = (float) (Math.cos(t) * Math.sin(p));
                float g = ny * 0.5f + 0.5f;   // 0 底 → 1 頂
                for (int k = 0; k < 3; k++) {
                    col[k] = g < 0.5f ? colBot[k] + (colMid[k] - colBot[k]) * (g / 0.5f)
                                      : colMid[k] + (colTop[k] - colMid[k]) * ((g - 0.5f) / 0.5f);
                }
                float d = (nx * hx + ny * hy + nz * hz) / 1.0f;
                float spec = d > 0.80f ? Math.min(1f, (d - 0.80f) / 0.15f) * 0.85f : 0f;
                for (int k = 0; k < 3; k++) col[k] = col[k] + (0.98f - col[k]) * spec;
                int o = i * w + j;
                pos[o * 3] = c[0] + r * nx; pos[o * 3 + 1] = c[1] + r * ny; pos[o * 3 + 2] = c[2] + r * nz;
                nrm[o * 3] = nx; nrm[o * 3 + 1] = ny; nrm[o * 3 + 2] = nz;
                argb[o] = rgbInt(col, 1f);
            }
        }
        SlimeBodyMesh.Draw.mesh(pose, vc, SPHERE_QUADS, pos, nrm, argb, 0, null, light, overlay, null, 0f);
    }

    private static void emitTwinOrbSparkles(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                            float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] pRed = twinOrbPos(animSec, 0), pCyan = twinOrbPos(animSec, 1);
        pRed[1] += 1.6f; pCyan[1] += 1.6f;
        emitFourPointSparkle(pose, vc, pRed, 0.85f, TWIN_ORB_RED, alpha, full);
        emitFourPointSparkle(pose, vc, pCyan, 0.85f, TWIN_ORB_BLUE, alpha, full);
    }

    // =========================================================================
    //  21. SLOOMBER — 夢境雲朵底座裙 ＋ 粉藍夢幻星芒與夜間柔光
    // =========================================================================

    /**
     * Sloomber's cloud as a clump of separate fluffy cloud balls (like the SR2 reference): an inner ring of big
     * puffs hugging the body, an outer ring of smaller ones in the gaps, each bobbing gently on its own phase.
     * Smooth-shaded, white on top fading to pink/lilac underneath.
     */
    private static void emitSloomberCloudSkirt(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                               float animSec, int light, int overlay) {
        // 使用者「sloomber 可以修一下牠的體型模型」：SR2 SR2_sloomber_cloud_LOD0 是緊貼下半身的一圈連續蓬鬆雲墊
        // （17.3×8.0×17.8、頂端離地 7.9；身體 12.8 → 我們 12 的比例約寬 16.3、頂 7.4）。
        // 原本 2 層 24 顆、外層推到 1.32 倍半徑，像散開的泡泡 → 改成單圈 10 顆大小交錯、互相貼緊的雲團，只輕微起伏。
        final int N = 10;
        for (int i = 0; i < N; i++) {
            float phi = i * (float) (2.0 * Math.PI / N) + 0.06f * (float) Math.sin(i * 1.7f);
            float az = (float) Math.toDegrees(phi);
            float[] a = surfaceAnchor(az, 0.16f, shellP);
            float rad = (float) Math.sqrt(a[0] * a[0] + a[2] * a[2]);
            float dx = (float) Math.sin(phi), dz = (float) Math.cos(phi);
            if (rad > 1e-3f) { dx = a[0] / rad; dz = a[2] / rad; }
            boolean big = (i & 1) == 0;
            float r = (big ? 2.35f : 2.0f) * (0.94f + 0.06f * (float) Math.sin(i * 2.399f));   // r12 前面的雲團還是蓋住嘴 → 縮小一點
            // 使用者「讓雲朵會跳」：每顆雲團輪流彈跳（|sin| 落地再彈起），沿著環一顆接一顆像波浪；落地時微微壓扁
            float hn = Math.abs((float) Math.sin(animSec * 2.4f + i * (float) (Math.PI * 2.0 / N) * 1.5f));
            float bob = 0.60f * hn;
            float squash = 1f - hn;
            float ring = rad * 1.08f;
            float cy = (big ? 2.0f : 1.8f) + bob;   // r10 雲頂到 7.1 蓋住嘴巴；使用者給的 SR2 模型圖雲頂約在身高 1/3～2/5 → 雲頂約 5.5
            float[] c = {dx * ring, cy, dz * ring};
            float pink = 0.35f + 0.35f * (float) Math.sin(i * 1.3f);
            float[] under = lerp3(SLOOM_LAV, SLOOM_PINK, pink);
            float[] top = lerp3(SLOOM_CLOUD, SLOOM_PINK, 0.22f);
            float uvDrift = (animSec * 0.04f + i * 0.19f) % 1.0f;
            emitSmoothPuff(pose, vc, c, r * 1.08f * (1f + 0.07f * squash), r * 1.12f * (1f - 0.12f * squash), r * 1.08f * (1f + 0.07f * squash), lerp3(SLOOM_CLOUD, SLOOM_BLUE, 0.30f), lerp3(SLOOM_CLOUD, SLOOM_PINK, 0.20f), 0.90f, uvDrift, light, overlay);   // 使用者「Sloomber 可以再不透明一點」：0.70→0.90（乘貼圖 α 後約 46%→60%）   // 使用者「再不透明一點 +20%」：0.58×1.2≈0.70   // SR2：上緣奶白粉紫、下緣淡藍紫，不要深紫；使用者「煙再柔一點」：更透（0.80→0.58）   // 使用者「改亮，照 SR2」：雲比身體亮，上奶白帶粉、下淡藍紫（外觀審核：原本雲比身體暗）
        }
    }

    /** Translucent textured cloud ellipsoid puff with spherical UVs and gentle pastel shading (no harsh white blowout). */
    private static void emitSmoothPuff(PoseStack.Pose pose, VertexConsumer vc, float[] c, float rx, float ry, float rz,
                                       float[] under, float[] top, float alpha, float uvDrift, int light, int overlay) {
        final boolean far = SlimeBodyMesh.Draw.far();
        final int LAT = far ? 4 : 8, LON = far ? 6 : 12;
        for (int i = 0; i < LAT; i++) {
            double t0 = Math.PI * i / LAT - Math.PI / 2, t1 = Math.PI * (i + 1) / LAT - Math.PI / 2;
            float v0 = i / (float) LAT, v1 = (i + 1) / (float) LAT;
            for (int j = 0; j < LON; j++) {
                double p0 = 2 * Math.PI * j / LON, p1 = 2 * Math.PI * (j + 1) / LON;
                float u0 = (j / (float) LON + uvDrift) % 1.0f;
                float u1 = ((j + 1) / (float) LON + uvDrift) % 1.0f;
                if (u1 < u0) u1 = 1.0f;
                double[][] corners = {{t0, p0, u0, v0}, {t1, p0, u0, v1}, {t1, p1, u1, v1}, {t0, p1, u1, v0}};
                for (double[] q : corners) {
                    float cl = (float) Math.cos(q[0]), sl = (float) Math.sin(q[0]);
                    float nx = cl * (float) Math.cos(q[1]), ny = sl, nz = cl * (float) Math.sin(q[1]);
                    float up = 0.5f + 0.5f * ny;
                    float[] col = lerp3(under, top, up);
                    SlimeBodyMesh.Draw.vert(pose, vc, c[0] + rx * nx, c[1] + ry * ny, c[2] + rz * nz, col[0], col[1], col[2], alpha,
                            (float) q[2], (float) q[3], overlay, light, nx, ny, nz);
                }
            }
        }
    }

    private static void emitSloomberSleepAura(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                              float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        // 夜間柔和夢境發光核
        float[] center = new float[3];
        SlimeBodyMesh.deform(new float[]{0f, 5.8f, 0f}, shellP, center);
        float pulse = 0.95f + 0.08f * (float) Math.sin(animSec * 1.8f);
        emitBlob(pose, vc, center, 4.4f * pulse, 5.2f * pulse, 4.4f * pulse,
                SLOOM_BLUE, SLOOM_PINK, SLOOM_LAV, alpha * 0.36f, full, OverlayTexture.NO_OVERLAY);
        // 6 顆緩慢飄升的粉藍四角星芒
        for (int i = 0; i < 6; i++) {
            float phase = (animSec * 0.35f + i / 6.0f) % 1.0f;
            float az = i * 60f + animSec * 18f;
            float[] p = surfaceAnchor(az, 0.42f + (i % 2) * 0.22f, shellP);
            p[0] *= 1.28f;
            p[2] *= 1.28f;
            p[1] += phase * 4.8f;
            float[] col = (i % 2 == 0) ? SLOOM_PINK : SLOOM_BLUE;
            float tw = (float) Math.sin(phase * Math.PI);
            emitFourPointSparkle(pose, vc, p, 0.88f * (0.55f + 0.45f * tw), col, alpha * tw, full);
        }
    }

    // =========================================================================
    //  HYPER — 黃色鋸齒光暈（身後兩片交叉的抖動火花環）＋ 額前淺色 V 形面罩帶（fandom 圖庫）
    // =========================================================================

    private static final float[] HYPER_YELLOW = rgb(0xFFE23A);
    private static final float[] HYPER_ORANGE = rgb(0xFF9A1E);
    private static final float[] HYPER_VISOR  = rgb(0xFFD040);

    private static void emitHyperHalo(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      float animSec, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] c = new float[3];
        SlimeBodyMesh.deform(new float[]{0f, 4.8f, 0f}, shellP, c);
        final int N = 22;
        for (int plane = 0; plane < 2; plane++) {
            for (int i = 0; i < N; i++) {
                float a0 = (float) (i * Math.PI * 2 / N), a1 = (float) ((i + 1) * Math.PI * 2 / N), am = (a0 + a1) * 0.5f;
                float jag = 0.55f + 0.45f * (float) Math.abs(Math.sin(i * 2.7f + animSec * 11f + plane));
                float rIn = 6.3f, rOut = 8.0f + 3.2f * jag * (i % 2 == 0 ? 1f : 0.55f);
                float[] b0 = ringPt(c, plane, a0, rIn), b1 = ringPt(c, plane, a1, rIn), tip = ringPt(c, plane, am, rOut);
                emitDoubleQuad(pose, vc, b0, tip, b1, b1, HYPER_YELLOW, alpha * 0.6f, full, OverlayTexture.NO_OVERLAY);
                float[] tip2 = ringPt(c, plane, am, rIn + (rOut - rIn) * 0.55f);
                emitDoubleQuad(pose, vc, b0, tip2, b1, b1, HYPER_ORANGE, alpha * 0.5f, full, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static final float[] HYPER_FLAME_IN = rgb(0xFFF06A), HYPER_FLAME_OUT = rgb(0xFFD81A);

    /**
     * Hyper 的火焰外框：面向鏡頭的一圈。內緣在身體輪廓裡面一點（被身體擋住），外緣隨角度和時間波動；
     * 往「身後＋上方」投影到畫面的那個方向拉出比較長的火舌（SR2 圖示火舌往後上方拖）。
     * 顏色照 SR2 圖示：貼身體那側淡黃、外緣飽和黃 (255,216,26)，外緣是清楚的波浪邊（不漸透明：透明的部分也會寫深度，會把後畫的雲擋掉）。
     * SR2 的 HyperSlimeFX_01 是一條條抖動的波浪火紋，這裡用低頻正弦模擬閃動，火舌只有幾條、寬的。
     */
    private static void emitHyperFlame(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       float t, float[] cam, float camDist, float alpha) {
        int full = LightCoordsUtil.FULL_BRIGHT;
        float[] c = new float[3];
        SlimeBodyMesh.deform(new float[]{0f, 5.7f, 0f}, shellP, c);
        float vx = cam[0], vy = cam[1], vz = cam[2];
        final float[] c0 = c.clone();
        float ux = -vx * vy, uy = 1f - vy * vy, uz = -vz * vy;               // 畫面的「上」
        float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (ul < 1e-4f) { ux = 0f; uy = 0f; uz = 1f; } else { ux /= ul; uy /= ul; uz /= ul; }
        float rx = uy * vz - uz * vy, ry = uz * vx - ux * vz, rz = ux * vy - uy * vx;   // 畫面的「右」
        // 火舌方向：身後 (+z) 加上方，投影到畫面
        float dx = 0f, dy = 1.1f, dz = 0.8f;
        float dd = dx * vx + dy * vy + dz * vz;
        dx -= dd * vx; dy -= dd * vy; dz -= dd * vz;
        float thD = (float) Math.atan2(dx * rx + dy * ry + dz * rz, dx * ux + dy * uy + dz * uz);
        final int N = 96;
        // 身體實際輪廓：殼的每個頂點投影到畫面平面，在每個角度取最遠的距離（support function），火焰沿著它貼一圈
        float[] sp = new float[SlimeBodyMesh.SHELL.pos.length];
        SlimeBodyMesh.deform(SlimeBodyMesh.SHELL.pos, shellP, sp);
        float[] supp = new float[N + 1];
        for (int i = 0; i <= N; i++) {
            float th = (float) (i * Math.PI * 2 / N);
            float sx = (float) Math.sin(th), co = (float) Math.cos(th);
            float ddx = rx * sx + ux * co, ddy = ry * sx + uy * co, ddz = rz * sx + uz * co;
            float best = 0f;
            for (int v = 0; v < sp.length; v += 3) {
                float d = (sp[v] - c[0]) * ddx + (sp[v + 1] - c[1]) * ddy + (sp[v + 2] - c[2]) * ddz;
                if (d > best) best = d;
            }
            supp[i] = best;
        }
        // 光環整片放在身體最前面再往前 0.3 的平面上（不和身體表面交錯，不會閃），內緣比輪廓內縮 0.35，蓋過身體邊緣一點
        float front = 0f;
        for (int v = 0; v < sp.length; v += 3) {
            float d = (sp[v] - c0[0]) * vx + (sp[v + 1] - c0[1]) * vy + (sp[v + 2] - c0[2]) * vz;
            if (d > front) front = d;
        }
        c = new float[]{c0[0] + vx * (front + 0.3f), c0[1] + vy * (front + 0.3f), c0[2] + vz * (front + 0.3f)};
        // 使用者：「hyper的火光與史萊姆本體抽離」。光環的平面比身體中心離鏡頭近 (front+0.3)，近看時透視會把它放大
        // （鏡頭 2 格遠時大 1.3 倍以上），內緣就離開身體輪廓、中間露出地面。照距離縮回去，投影到畫面上剛好貼著輪廓。
        float persp = camDist > front + 1f ? (camDist - (front + 0.3f)) / camDist : 1f;
        float[][] ring = new float[N + 1][];
        for (int i = 0; i <= N; i++) {
            float th = (float) (i * Math.PI * 2 / N);
            // 審核第三輪（使用者：「光環大小可以整理一下可以大一點」）：整圈均勻的圓弧光暈包住上半身，
            // 頭頂約 2、肩膀約 3、兩側 1～1.5、底下收細；邊緣一圈小火舌（沒有單根長火舌）。th 以畫面正上方為 0。
            float a = Math.abs((float) Math.atan2(Math.sin(th), Math.cos(th)));   // 0（上）～π（下）
            float base = haloWidth(a);
            float up = Math.max(0f, (float) Math.cos(a * 0.75f));                // 火舌在上半圈明顯、底下幾乎沒有
            float tg = (float) Math.max(0, Math.sin(th * 16f - t * 5f + Math.sin(th * 5f + t * 2.3f)));
            float flick = 0.12f * (float) Math.sin(th * 9f + t * 7f);
            float w = base * (1f + flick) + 0.55f * tg * tg * up;
            float rb = supp[i] + 0.1f;                                           // 身體輪廓（左右、底部都包到）
            ring[i] = new float[]{th, (rb - 0.6f) * persp, (rb + 0.5f * w) * persp, (rb + w) * persp};
        }
        for (int i = 0; i < N; i++) {
            float[] a = ring[i], b = ring[i + 1];
            // 貼身體那半圈淡黃 → 外半圈飽和黃，外緣清楚
            flameQuad(pose, vc, c, rx, ry, rz, ux, uy, uz, a[0], b[0], a[1], b[1], a[2], b[2],
                    HYPER_FLAME_IN, HYPER_FLAME_IN, alpha * 0.92f, alpha * 0.92f, full);
            flameQuad(pose, vc, c, rx, ry, rz, ux, uy, uz, a[0], b[0], a[2], b[2], a[3], b[3],
                    HYPER_FLAME_IN, HYPER_FLAME_OUT, alpha * 0.92f, alpha * 0.92f, full);
        }
    }

    /** 光環厚度（a：離畫面正上方的角度，0～π）：頭頂 2.0、肩膀（約 50°）3.0、兩側 1.3、底下 0.5。 */
    private static float haloWidth(float a) {
        float[] A = {0f, 0.87f, 1.57f, 2.27f, 3.15f};
        float[] W = {2.0f, 3.0f, 1.3f, 0.7f, 0.5f};
        for (int k = 1; k < A.length; k++) if (a <= A[k]) {
            float u = (a - A[k - 1]) / (A[k] - A[k - 1]);
            u = u * u * (3f - 2f * u);
            return W[k - 1] + (W[k] - W[k - 1]) * u;
        }
        return W[W.length - 1];
    }

    /** 一格火焰環（角度 th0→th1、半徑 r0→r1）。只畫面向鏡頭的那一面（逆時針朝鏡頭）：畫兩面會因為反面打光變暗而一條亮一條暗。 */
    private static void flameQuad(PoseStack.Pose pose, VertexConsumer vc, float[] c,
                                  float rx, float ry, float rz, float ux, float uy, float uz,
                                  float th0, float th1, float rIn0, float rIn1, float rOut0, float rOut1,
                                  float[] cIn, float[] cOut, float aIn, float aOut, int light) {
        float[][] P = {
                ringPoint(c, rx, ry, rz, ux, uy, uz, th0, rIn0), ringPoint(c, rx, ry, rz, ux, uy, uz, th1, rIn1),
                ringPoint(c, rx, ry, rz, ux, uy, uz, th1, rOut1), ringPoint(c, rx, ry, rz, ux, uy, uz, th0, rOut0)};
        int in = rgbInt(cIn, aIn), out = rgbInt(cOut, aOut);
        SlimeBodyMesh.Draw.quad(pose, vc, P[0], P[1], P[2], P[3], in, in, out, out, 0f, 1f, 0f, light, OverlayTexture.NO_OVERLAY);
    }

    private static float[] ringPoint(float[] c, float rx, float ry, float rz, float ux, float uy, float uz, float th, float r) {
        float s = (float) Math.sin(th) * r, co = (float) Math.cos(th) * r;
        return new float[]{c[0] + rx * s + ux * co, c[1] + ry * s + uy * co, c[2] + rz * s + uz * co};
    }

    /** plane 0: vertical plane across the front (XY, slightly behind); plane 1: side plane (ZY). */
    private static float[] ringPt(float[] c, int plane, float ang, float r) {
        float u = (float) Math.sin(ang) * r, v = (float) Math.cos(ang) * r * 0.92f;
        return plane == 0 ? new float[]{c[0] + u, c[1] + v, c[2] + 1.2f} : new float[]{c[0], c[1] + v, c[2] + u};
    }

    // SR2 SR2_hyper_shades：黑色包覆式墨鏡，貼在上半臉。每一列 {離中線 x, 下緣 y, 上緣 y}（右半；左半鏡射），
    // 中間鼻樑很細，兩片鏡片在 x≈4.5 最高（7.0～10.2），一路包到身體側面。圖示：深褐色鏡片，左邊鏡片一道白色反光。
    private static final float[][] HYPER_SHADES = {
            {0.0f, 8.31f, 8.86f}, {0.6f, 8.20f, 9.06f}, {1.2f, 7.95f, 9.14f}, {1.8f, 7.65f, 9.34f}, {2.4f, 7.37f, 9.50f},
            {3.0f, 7.18f, 9.72f}, {3.6f, 7.06f, 9.86f}, {4.2f, 7.02f, 9.92f}, {4.8f, 7.12f, 10.10f}, {5.3f, 7.40f, 10.20f},
            {5.7f, 8.30f, 9.80f}};
    // 鏡片（審核第三輪，使用者：「照 SR2 金橘」）：SR2 實機的半透明金橘 (255,168,43)；
    // 上緣偏橘 (255,132,55)、下緣 (254,142,41)、左右兩側偏金 (254,201,57)，只留一個反光點。
    // 半透明的感覺用「隔著鏡片看到的眼睛」顏色做（深橄欖棕，SlimeFace.HYPER 的 ink）：鏡片本身不透明，
    // 不和半透明的果凍身體交錯（交錯的半透明面會閃）。
    private static final float[] HYPER_LENS = rgb(0xFFA82B), HYPER_LENS_TOP = rgb(0xFF8437), HYPER_LENS_BOT = rgb(0xFE8E29),
            HYPER_LENS_SIDE = rgb(0xFEC939), HYPER_GLINT = rgb(0xFFE8B8);

    static void emitHyperVisor(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                       int light, int overlay) {
        final int NS = HYPER_SHADES.length, NC = NS * 2 - 1, NR = 5;
        // i 沿左右（−x → +x），j 繞截面一圈：前面從下到上 NR 點、後面從上到下 NR 點（厚 0.3，貼在身體表面外 0.15）
        float[][][] P = new float[NC][NR * 2][];
        float[][] C = new float[NC][];
        float[][][] col = new float[NC][NR * 2][];
        for (int i = 0; i < NC; i++) {
            int k = Math.abs(i - (NS - 1));
            float sx = i < NS - 1 ? -1f : 1f;
            float[] row = HYPER_SHADES[k];
            float x = sx * row[0];
            for (int j = 0; j < NR * 2; j++) {
                boolean front = j < NR;
                int m = front ? j : NR * 2 - 1 - j;
                float t = m / (NR - 1f);
                float y = row[1] + (row[2] - row[1]) * t;
                P[i][j] = jelly(lift(shellPoint(x, y, front ? 0.55f : 0.25f), HYPER_LIFT), shellP);
                float[] c = t < 0.5f ? mix(HYPER_LENS_BOT, HYPER_LENS, t / 0.5f) : mix(HYPER_LENS, HYPER_LENS_TOP, (t - 0.5f) / 0.5f);
                float side = Math.max(0f, (row[0] - 3.4f) / 2.3f);                 // 往兩側（x 3.4 → 5.7）偏金
                c = mix(c, HYPER_LENS_SIDE, Math.min(1f, side * side * 1.4f));
                // 只有一個反光點：觀看者左邊鏡片（+x）外上角一小塊，不蓋到眼睛（眼睛在 x≈2.8）
                float gx = (x - 4.3f) / 0.55f, gy = (y - 9.1f) / 0.45f;
                if (front && x > 0 && gx * gx + gy * gy < 1f) c = mix(c, HYPER_GLINT, 0.85f);
                col[i][j] = c;
            }
            C[i] = jelly(lift(shellPoint(x, (row[1] + row[2]) * 0.5f, 0.4f), HYPER_LIFT), shellP);
        }
        emitRingGrid(pose, vc, P, C, col, light, overlay, true);   // 鏡片朝外打光（舊的繞向讓深褐鏡片暗成黑色）
    }

    /** 我們的身體靜止時頂部比 SR2 矮約 0.8，墨鏡整副往上補。 */
    private static final float HYPER_LIFT = 0.5f;

    private static float[] lift(float[] p, float dy) { p[1] += dy; return p; }

    /** 靜止身體（球心 (0,6,0)、半徑 6）表面上 (x, y) 那一點的正面位置，再往外推 out 格。 */
    private static float[] shellPoint(float x, float y, float out) {
        float dy = y - 6f;
        float zz = (float) Math.sqrt(Math.max(0.3f, 36f - x * x - dy * dy));
        float[] n = SlimeBodyMesh.norm(x, dy, -zz);
        return new float[]{x + n[0] * out, y + n[1] * out, -zz + n[2] * out};
    }

    /** 墨鏡前面的一點和往外的方向 → b（野化的眼睛貼在鏡片上用，見 SlimeBodyMesh.FaceSurface.lens）；x、y 是還沒變形的身體上從正面看到的位置。 */
    static void lensBasis(float x, float y, SlimeBodyMesh.Params shellP, float[] b) {
        final float k = 6f / 6.55f, sx = x * k, sy = 6f + (y - 6f - HYPER_LIFT) * k;
        float[] a = jelly(lift(shellPoint(sx, sy, 0.55f), HYPER_LIFT), shellP), o = jelly(lift(shellPoint(sx, sy, 1.55f), HYPER_LIFT), shellP);
        float[] n = SlimeBodyMesh.norm(o[0] - a[0], o[1] - a[1], o[2] - a[2]);
        System.arraycopy(a, 0, b, 0, 3);
        System.arraycopy(n, 0, b, 3, 3);
    }

    // =========================================================================
    //  SHADOW — 身側緩緩上飄的黑色霧團（消失時留下的黑色漩渦的常駐版）
    // =========================================================================

    private static final float[] SHADOW_BLACK = rgb(0x07050E);
    private static final float[] SHADOW_MID   = rgb(0x1C162C);
    private static final float[] SHADOW_RIM   = rgb(0x4A4268);

    private static void emitShadowWisps(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                        float animSec, int light, int overlay) {
        for (int i = 0; i < 7; i++) {
            float phase = (animSec * 0.22f + i / 7.0f) % 1.0f;
            float az = i * 51.4f + animSec * 30f;
            float[] p = surfaceAnchor(az, 0.30f + (i % 3) * 0.12f, shellP);
            float spread = 1.12f + phase * 0.35f;
            p[0] *= spread;
            p[2] *= spread;
            p[1] += phase * 5.5f;
            float s = 1.25f * (float) Math.sin(Math.min(1f, phase * 1.15f) * Math.PI) + 0.1f;
            emitBlob(pose, vc, p, s * 0.8f, s * 0.7f, s * 0.8f, SHADOW_RIM, SHADOW_MID, SHADOW_BLACK, 0.42f * (1f - phase * 0.7f), light, overlay);
        }
    }

    // =========================================================================
    //  LUCKY — 頭頂立著的錢幣（正面朝前，邊框深金、幣面亮金、凸起的 n 字紋）
    // =========================================================================

    private static final float[] LUCKY_MAIN  = rgb(0xEEF0F4);   // 使用者「又 white 又亮」（原 C4C6CC）
    private static final float[] LUCKY_INNER = rgb(0xD4D8E2);   // 原 9C9EA6
    private static final float[] LUCKY_TAIL_BAND = rgb(0xC2C6D2);   // 和身體條紋（paint_lucky_ssbrush.py）同一個灰
    private static final float[] COIN_RIM    = rgb(0xE8A21C);
    private static final float[] COIN_FACE   = rgb(0xF6C64E);
    private static final float[] COIN_MARK   = rgb(0xFFE97A);

    private static void emitLuckyCoin(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                      float animSec, int light, int overlay) {
        // SR2 luckycat_coin：直徑 4.3、厚 0.8，中心在頭頂往前 1.0、高 12.3（下半埋進頭頂），上緣往後仰 20°
        float wob = TRAIT_REST_POSE ? 0f : (float) Math.sin(animSec * 2.1f) * 0.06f;
        float R = 2.14f, rimW = 0.42f, half = 0.40f;
        float[] c = jelly(new float[]{0f, 12.3f + 0.6f, -0.98f}, shellP);   // +0.6：我們靜止時頭頂比 SR2 低一點
        // 局部 X＝右、Y＝厚度方向（朝前、略朝上）、Z＝往上（往後仰 20°）；輕微左右晃動
        float cw = (float) Math.cos(wob), sw = (float) Math.sin(wob);
        float cl = (float) Math.cos(Math.toRadians(20)), sl = (float) Math.sin(Math.toRadians(20));
        float[][] b = {{cw, sw * cl, sw * sl}, {0f, sl, -cl}, {-sw, cw * cl, cw * sl}};
        int seg = 20;
        for (int k = 0; k < seg; k++) {
            float a0 = (float) (2 * Math.PI * k / seg), a1 = (float) (2 * Math.PI * (k + 1) / seg);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            emitRingSeg(pose, vc, c, b, R - rimW, R, half, c0, s0, c1, s1, COIN_RIM, light, overlay);
            emitRingSeg(pose, vc, c, b, 0f, R - rimW, half * 0.72f, c0, s0, c1, s1, COIN_FACE, light, overlay);
        }
        // 凸起的 n 字（正面）：兩根直柱 ＋ 上方半圓拱
        float y0 = half * 0.72f;
        float legH = 0.86f, legX = 0.47f, legW = 0.16f, legBot = -0.72f;
        float[][] lb = {b[0], b[2], new float[]{-b[1][0], -b[1][1], -b[1][2]}};
        for (int sx : new int[]{-1, 1}) {
            float[] o = offsetLocal(c, b, sx * legX, y0, legBot);
            emitTaperedBox(pose, vc, o, lb, legW, 0.14f, legW, 0.14f, legH, COIN_MARK, COIN_MARK, COIN_MARK, light, overlay);
        }
        float[] archC = offsetLocal(c, b, 0f, y0 + 0.14f, legBot + legH);
        for (int k = 0; k < 8; k++) {
            float a0 = (float) (Math.PI * k / 8), a1 = (float) (Math.PI * (k + 1) / 8);
            emitRingSeg(pose, vc, archC, b, legX - legW, legX + legW, 0.14f,
                    (float) Math.cos(a0), (float) Math.sin(a0), (float) Math.cos(a1), (float) Math.sin(a1),
                    COIN_MARK, light, overlay);
        }
    }

    private static void emitFourPointSparkle(PoseStack.Pose pose, VertexConsumer vc, float[] c,
                                             float r, float[] col, float alpha, int light) {
        float w = r * 0.22f;
        emitDoubleQuad(pose, vc,
                new float[]{c[0] - r, c[1], c[2]}, new float[]{c[0], c[1] + w, c[2]},
                new float[]{c[0] + r, c[1], c[2]}, new float[]{c[0], c[1] - w, c[2]},
                col, alpha, light, OverlayTexture.NO_OVERLAY);
        emitDoubleQuad(pose, vc,
                new float[]{c[0] - w, c[1], c[2]}, new float[]{c[0], c[1] + r, c[2]},
                new float[]{c[0] + w, c[1], c[2]}, new float[]{c[0], c[1] - r, c[2]},
                col, alpha, light, OverlayTexture.NO_OVERLAY);
        emitDoubleQuad(pose, vc,
                new float[]{c[0], c[1], c[2] - r}, new float[]{c[0], c[1] + w, c[2]},
                new float[]{c[0], c[1], c[2] + r}, new float[]{c[0], c[1] - w, c[2]},
                col, alpha, light, OverlayTexture.NO_OVERLAY);
    }

    // =========================================================================
    //  共用表面錨點與嚴格正向 CCW 幾何工具
    // =========================================================================

    /**
     * 依 (方位°, h) 計算貼附於變形果凍外殼上的即時表面座標：
     * azimuthDeg = 0° 為正前方 (-Z)，+90° 為 +X，180° 為正後方 (+Z)；h ∈ [0, 1]。
     */
    static float[] surfaceAnchor(float azimuthDeg, float h, SlimeBodyMesh.Params shellP) {
        return surfaceAnchor(azimuthDeg, h, shellP, SlimeBodyMesh.Shape.STANDARD);
    }

    static float[] surfaceAnchor(float azimuthDeg, float h, SlimeBodyMesh.Params shellP, SlimeBodyMesh.Shape shape) {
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
        SlimeBodyMesh.deform(base, shellP, shape, out);
        return out;
    }

    // ---- 流體變形：飾件跟著果凍身體一起變形（Cotton、Tabby 用） ----

    /** 身體還沒變形時的表面點（和 surfaceAnchor 同一個位置，但不套果凍變形）。 */
    static float[] restAnchor(float azimuthDeg, float h) {
        double rad = Math.toRadians(azimuthDeg);
        float dx = (float) Math.sin(rad), dz = (float) -Math.cos(rad);
        float m = Math.max(Math.abs(dx), Math.abs(dz));
        float ux = m > 1e-5f ? dx / m : 0f, uz = m > 1e-5f ? dz / m : 0f;
        float px, py, pz;
        if (h >= 0.99f) { px = 0f; py = 12f; pz = 0f; }
        else if (h > 0.85f) { float t = (1f - h) / 0.15f; px = ux * 6f * t; py = 12f; pz = uz * 6f * t; }
        else { px = ux * 6f; py = h * 12f; pz = uz * 6f; }
        float[] out = new float[3];
        SlimeBodyMesh.roundPoint(px, py, pz, LO, HI, SlimeBodyMesh.RADII_SHELL, out);
        return out;
    }

    /**
     * 把在「沒變形的身體」上建好的飾件頂點，照身體同一套果凍變形搬過去，整個飾件跟身體一起壓扁、拉長、晃動。
     * 身體高度以內直接套 deform；頭頂以上（耳朵）貼著頭頂一起動，多出來的高度跟著伸縮 85%（耳朵比身體硬一點）。
     */
    static float[] jelly(float[] p, SlimeBodyMesh.Params bp) {
        float[] out = new float[3];
        float top = SlimeBodyMesh.BODY_H;
        if (p[1] <= top) { SlimeBodyMesh.deform(p, bp, out); return out; }
        SlimeBodyMesh.deform(new float[]{p[0], top, p[2]}, bp, out);
        float hm = (1 + bp.stretch()) / (1 + SlimeBodyMesh.VOL * bp.sag());
        out[1] += (p[1] - top) * (1 + (hm - 1) * 0.85f);
        return out;
    }

    /**
     * 飾件的二次擺動（在沒變形的空間裡加位移；e01＝從根部 0 到尖端 1）：
     * 落地壓扁（stretch &lt; 0）時往前甩、跳起來（stretch &gt; 0）往後拖，彈簧回彈時跟著來回晃；
     * 再加一個從根部往尖端傳的小波，平常也會輕輕擺。
     */
    static void flex(float[] p, float e01, int side, SlimeBodyMesh.Params bp, float flop, float wave) {
        float f = e01 * e01, t = bp.t();
        p[2] += f * (bp.stretch() * flop + wave * (float) Math.sin(t * 2.4f - e01 * 2.2f));
        p[0] += side * f * wave * 0.5f * (float) Math.sin(t * 1.7f - e01 * 1.8f + side);
    }

    /** offsetLocal → flex → jelly。 */
    private static float[] flexPt(float[] origin, float[][] basis, float lx, float ly, float lz,
                                  float e01, int side, SlimeBodyMesh.Params bp, float flop, float wave) {
        float[] p = offsetLocal(origin, basis, lx, ly, lz);
        flex(p, e01, side, bp, flop, wave);
        return jelly(p, bp);
    }

    /**
     * 圓球／橢圓球（緯經網格，flat 法線）：上 1/3 用 colTop、中段 colMid、下 1/3 用 colBot（左上受光的果凍球感）。
     * Partner 新增：取代用方塊拼出的「圓」東西（Twin 衛星球、Sloomber 雲朵、Fire 火舌）。
     */
    static void emitBlob(PoseStack.Pose pose, VertexConsumer vc, float[] c, float rx, float ry, float rz,
                         float[] colTop, float[] colMid, float[] colBot, float alpha, int light, int overlay) {
        SlimeBodyMesh.Draw.closed(1, () -> emitBlobQuads(pose, vc, c, rx, ry, rz, colTop, colMid, colBot, alpha, light, overlay));
    }

    private static void emitBlobQuads(PoseStack.Pose pose, VertexConsumer vc, float[] c, float rx, float ry, float rz,
                                      float[] colTop, float[] colMid, float[] colBot, float alpha, int light, int overlay) {
        int lat = 6, lon = 10;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat - Math.PI / 2, t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
            float[] col = i >= lat * 2 / 3 ? colTop : (i < lat / 3 ? colBot : colMid);
            for (int j = 0; j < lon; j++) {
                double p0 = 2 * Math.PI * j / lon, p1 = 2 * Math.PI * (j + 1) / lon;
                float[] a = blobPt(c, rx, ry, rz, t0, p0), b = blobPt(c, rx, ry, rz, t0, p1);
                float[] d = blobPt(c, rx, ry, rz, t1, p0), e = blobPt(c, rx, ry, rz, t1, p1);
                // 法線＝從球心指向這塊面中心（極點的退化四邊形也不會算錯而變黑）
                float[] m = {(a[0] + b[0] + d[0] + e[0]) / 4 - c[0], ((a[1] + b[1] + d[1] + e[1]) / 4 - c[1]) * rx / Math.max(ry, 1e-4f),
                        (a[2] + b[2] + d[2] + e[2]) / 4 - c[2]};
                float[] n = SlimeBodyMesh.norm(m[0], m[1], m[2]);
                SlimeBodyMesh.Draw.quad(pose, vc, a, d, e, b, rgbInt(col, alpha), n[0], n[1], n[2], light, overlay);
            }
        }
    }

    private static float[] blobPt(float[] c, float rx, float ry, float rz, double lat, double lon) {
        return new float[]{c[0] + rx * (float) (Math.cos(lat) * Math.cos(lon)), c[1] + ry * (float) Math.sin(lat),
                c[2] + rz * (float) (Math.cos(lat) * Math.sin(lon))};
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
        if (!SlimeBodyMesh.Draw.onlyLast(a, b, c, d)) putQuadAutoNormal(pose, vc, a, b, c, d, col, alpha, light, overlay);
        SlimeBodyMesh.Draw.flip();
        putQuadAutoNormal(pose, vc, d, c, b, a, col, alpha, light, overlay);
        SlimeBodyMesh.Draw.flip();
    }

    /** 有貼圖座標的雙面四邊形（顏色白色，交給貼圖）。 */
    private static void emitDoubleQuadUV(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                         float[] ua, float[] ub, float[] uc, float[] ud, float alpha, int light, int overlay) {
        if (!SlimeBodyMesh.Draw.onlyLast(a, b, c, d)) putQuadUV(pose, vc, a, b, c, d, ua, ub, uc, ud, alpha, light, overlay);
        SlimeBodyMesh.Draw.flip();
        putQuadUV(pose, vc, d, c, b, a, ud, uc, ub, ua, alpha, light, overlay);
        SlimeBodyMesh.Draw.flip();
    }

    private static void putQuadUV(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                  float[] ua, float[] ub, float[] uc, float[] ud, float alpha, int light, int overlay) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float[] n = SlimeBodyMesh.norm(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        int col = SlimeBodyMesh.argb(1f, 1f, 1f, alpha);
        SlimeBodyMesh.Draw.quad(pose, vc, a, b, c, d, ua, ub, uc, ud, col, col, col, col, n[0], n[1], n[2], light, overlay);
    }

    private static void putQuadAutoNormal(PoseStack.Pose pose, VertexConsumer vc,
                                          float[] a, float[] b, float[] c, float[] d,
                                          float[] rgb, float alpha, int light, int overlay) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float[] n = SlimeBodyMesh.norm(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        SlimeBodyMesh.Draw.quad(pose, vc, a, b, c, d, rgbInt(rgb, alpha), n[0], n[1], n[2], light, overlay);
    }

    /** 每個頂點各自 alpha 的四邊形，兩種繞向都送（給加法光暈用；背向鏡頭那半 alpha 是 0）。 */
    private static void putGradientQuad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                        float[] rgb, float aa, float ab, float ac, float ad, int light) {
        int ca = rgbInt(rgb, aa), cb = rgbInt(rgb, ab), cc = rgbInt(rgb, ac), cd = rgbInt(rgb, ad);
        SlimeBodyMesh.Draw.quad(pose, vc, a, b, c, d, ca, cb, cc, cd, 0f, 1f, 0f, light, OverlayTexture.NO_OVERLAY);
        SlimeBodyMesh.Draw.quad(pose, vc, d, c, b, a, cd, cc, cb, ca, 0f, 1f, 0f, light, OverlayTexture.NO_OVERLAY);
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
            case HONEY -> rgb(0xC6721E);   // SR2 圖示琥珀橘
            case PUDDLE -> rgb(0x1898C8);   // SR2 圖示
            case TABBY -> TABBY_MAIN;
            case ROCK -> rgb(0x2F5CCD);
            case PHOSPHOR -> rgb(0x5D62EB);
            case COTTON -> COTTON_MAIN;
            case ANGLER -> rgb(0x1D9CF3);
            case BATTY -> BATTY_MAIN;
            case FLUTTER -> FLUT_OUTER;
            case RINGTAIL -> RING_MAIN;
            case BOOM -> rgb(0xF61E21);
            case RAD -> rgb(0x17BF18);
            case CRYSTAL -> rgb(0x3828D4);
            case HUNTER -> HUNT_MAIN;
            case FIRE -> FIRE_RED;
            case QUANTUM -> QUANTUM_GOLD;
            case DERVISH -> rgb(0xAB4DBF);
            case TANGLE -> TANG_LEAF_LT;
            case MOSAIC -> rgb(0x1B6BBF);
            case SABER -> SABER_TAN;
            case YOLKY -> rgb(0xFAA81E);
            case TWIN -> TWIN_RED;
            case SLOOMBER -> rgb(0xD497FF);
            case SHADOW -> rgb(0x2A2244);
            case HYPER -> rgb(0xF5801E);
            case GOLD -> rgb(0xF0A81A);
            case LUCKY -> rgb(0xCACBCF);
        };
    }

    /** 頂點顏色（跟遊戲自己換算的一樣）。 */
    private static int rgbInt(float[] c, float a) { return SlimeBodyMesh.argb(c[0], c[1], c[2], a); }

    private static int rgba(float[] c) { return SlimeBodyMesh.argb(c[0], c[1], c[2], c[3]); }

    private static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f};
    }

    /** 手繪貼圖的配件（頂點是白的，換色表染不了）：光輝版用重畫過的那一張，石像和普通版用原本的。 */
    private static net.minecraft.resources.Identifier painted(SlimeSpecies of, float statue, net.minecraft.resources.Identifier normal,
                                                              net.minecraft.resources.Identifier radiant) {
        return statue <= 0 && radiantColors != null && RadiantColors.DONE.contains(of) ? radiant : normal;
    }

    /** Submits trait geometry, carved in stone when {@code statue} > 0 (a plort statue of the species). */
    private static void geo(SlimeBodyRenderer.View view, net.minecraft.client.renderer.OrderedSubmitNodeCollector c, float statue, PoseStack poseStack,
                            net.minecraft.client.renderer.rendertype.RenderType type, SubmitNodeCollector.CustomGeometryRenderer r) {
        final RadiantColors colors = radiantColors;
        if (statue > 0) c.submitCustomGeometry(poseStack, type, (pose, vc) ->
                SlimeBodyMesh.Draw.layer(type, view.world(), view.outside(), view.far(), () -> r.render(pose, new StoneTintConsumer(vc, 1 - statue))));
        else view.layer(c, poseStack, type, colors == null ? r : (pose, vc) -> r.render(pose, colors.tint(vc)));
    }

    private static float[] mix(float[] a, float[] b, float t) {
        if (t <= 0) return a;
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static float[] darken(float[] c, float f) {
        return new float[]{c[0] * f, c[1] * f, c[2] * f};
    }

    private static float[] lighten(float[] c, float t) {
        return new float[]{c[0] + (1f - c[0]) * t, c[1] + (1f - c[1]) * t, c[2] + (1f - c[2]) * t};
    }
}
