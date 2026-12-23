package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 參數化向量臉（規格 art_spec_v6 §2.6）：
 * - SR2 風格小圓眼＋偏右偷笑小嘴，興奮時張成 O，驚訝時為直立橢圓 O；
 * - 野化（feral）由小圓點連續變形為「怒眉眼瞼斜切的發光半月眼」：煙霧暗框與尖煙＋細睫毛＋5 層同心發光光環＋臉中下方壓暗＋波浪撇嘴；
 * - 依物種主色 HSV 色相偏移（非純黑），讓每種史萊姆的表情線條與野化光環都融入自身色調。
 */
public final class SlimeFace {
    private SlimeFace() {}

    // ---- 常數（= art_spec_v6/work/face.py）-----------------------------------
    static final float FEATHER = 0.08f, BLUSH_FEATHER = 0.4f;
    static final float FACE_Z = 0.06f, LAYER_DZ = 0.012f;     // 每層拉開間距並配合 SubmitNodeCollector.order，確保不穿插
    static final int SEG_EYE = 12, SEG_MOUTH = 16, SEG_CAP = 6;
    static final float[] GLINT = rgb(0xFFFFFF), TOOTH = rgb(0xFFF3F6);
    static final float[] QUANTUM_EYE_RIM = rgb(0xE88A12);
    // SR2 Hunter：杏仁形貓眼（外眼角上揚、上緣較平、下緣較圓）＋直立的深棕細長瞳孔
    static final float[] HUNTER_PUPIL = rgb(0x3E1E10);
    static final float CAT_TILT = 0.24f, CAT_TOP_POW = 1.0f, CAT_BOT_POW = 0.7f, CAT_RX = 1.45f;   // 使用者：眼睛拉長一點   // SR2 量子：淡檸檬黃眼睛外一圈金橘色
    // SR2 害羞：鼻樑上一條紅色斜線腮紅（所有物種共用）
    static final float[] BLUSH_BASE = rgb(0xFF6E8A), BLUSH_HATCH = rgb(0xF0304A);
    // 凹進去的嘴（使用者：「比較像是史萊姆下凹下去所以有一點深度，舌頭並沒有很明顯」）：
    // 整個嘴先填一層較淺的「內壁」色，再把嘴內（下緣往上收 WALL_K × 嘴高）疊上去 → 下緣露出一圈淺紅內壁；
    // 嘴內上緣 DEEP_K 的高度由更暗漸到嘴內色（上唇的陰影），下緣中間微亮（看不太出來的舌頭）
    static final float WALL_K = 0.24f, DEEP_K = 0.45f;

    // 野化：形狀照 SR2 的臉部貼圖 face_default_feral／face_hunter_feral 量出來（R＝暗框、G＝光圈、B＝眼睛、A＝嘴）。
    // 座標以眼睛中心為原點、x 往外眼角為正，單位＝模型像素（兩眼距離 6）；小圓點連續變成斜切的發光眼
    static final float FERAL_RX = 1.24f, FERAL_RY = 1.42f;    // 發光眼橢圓 = eyeR × 這兩個
    static final float LID_K = 0.9f, FERAL_LID_K = 0.80f;     // 眼瞼斜率（生氣、野化）：往外眼角每模型像素升多少（「\\ /」怒眉）
    static final float LID_D = 0.36f;                         // 完全野化時眼瞼在眼睛中心上方多少（× ry）
    static final float RIM = 0.03f;                           // 沿眼瞼留下的暗框寬
    static final float[] RING_S = {1.0f, 0.76f, 0.44f, 0.16f};   // 同心圓（外 → 內）：白、紅、白、紅心
    static final int[] RING_C = {Palette.PALE, Palette.RING, Palette.CORE, Palette.RING2};
    static final int SEG_RING = 12;
    static final float RING_FEATHER = 0.045f, DARK_FEATHER = 0.13f, FERAL_YK = 1.12f;
    /** 眼睛四周的暗框（上緣由內往外、下緣由外往內）。 */
    static final float[][] FERAL_DARK = {
        {-1.0f, -0.30f}, {-0.65f, -0.19f}, {-0.49f, -0.08f}, {-0.32f, 0.03f}, {-0.16f, 0.14f}, {0, 0.30f}, {0.16f, 0.46f},
        {0.32f, 0.53f}, {0.49f, 0.58f}, {0.65f, 0.57f}, {0.81f, 0.46f}, {0.92f, 0.20f}, {0.92f, -0.10f}, {0.81f, -0.41f},
        {0.65f, -0.60f}, {0.49f, -0.72f}, {0.32f, -0.78f}, {0.16f, -0.73f}, {0, -0.68f}, {-0.16f, -0.64f}, {-0.32f, -0.60f},
        {-0.49f, -0.57f}, {-0.65f, -0.50f}, {-1.0f, -0.42f}};
    static final float[][] HUNTER_DARK = {
        {-1.25f, -0.52f}, {-1.06f, -0.29f}, {-0.79f, -0.11f}, {-0.52f, 0.11f}, {-0.25f, 0.25f}, {0.02f, 0.34f}, {0.29f, 0.45f},
        {0.56f, 0.58f}, {0.83f, 0.55f}, {1.0f, 0.38f}, {1.10f, 0.15f}, {1.08f, -0.15f}, {0.94f, -0.34f}, {0.70f, -0.47f},
        {0.43f, -0.60f}, {0.16f, -0.70f}, {-0.20f, -0.78f}, {-0.52f, -0.80f}, {-0.79f, -0.76f}, {-1.06f, -0.70f}};
    /** 睫毛（二次貝茲：起點、控制點、終點）：外側一條往外下方再翹起，內側一條往上捲。 */
    static final float[][][] FERAL_LASH = {
        {{0.40f, -0.66f}, {1.05f, -1.45f}, {1.72f, -0.98f}},
        {{-0.80f, -0.36f}, {-1.28f, -0.36f}, {-1.14f, 0.36f}}};
    static final float[][][] HUNTER_LASH = {
        {{0.45f, -0.55f}, {0.75f, -0.85f}, {1.15f, -0.80f}},
        {{-0.05f, -0.70f}, {-0.25f, -1.05f}, {-0.62f, -1.00f}}};
    /** 獵手的杏仁眼：x、上緣、下緣（內眼角 → 外眼角）。 */
    static final float[][] HUNTER_EYE = {
        {-0.98f, -0.46f, -0.50f}, {-0.90f, -0.30f, -0.61f}, {-0.65f, -0.12f, -0.65f}, {-0.38f, 0.02f, -0.66f}, {-0.11f, 0.15f, -0.65f},
        {0.16f, 0.28f, -0.60f}, {0.43f, 0.39f, -0.47f}, {0.62f, 0.46f, -0.32f}, {0.76f, 0.44f, -0.14f}, {0.84f, 0.26f, 0.10f}};
    static final float SLIT_W = 0.40f, SLIT_IN = 0.16f, SLIT_IN_H = 0.44f;   // 獵手：直立白環的外半寬、裡面紅瞳的半寬和半高
    /** 獵手的嘴：x、上緣、下緣（右半邊，左半邊對稱；單位＝嘴寬 1.9 時的模型像素）。 */
    static final float[][] HUNTER_SNARL = {
        {0, 0.62f, 0.02f}, {0.20f, 0.44f, 0.01f}, {0.42f, 0.27f, -0.02f}, {0.70f, 0.10f, -0.08f}, {0.80f, -0.02f, -0.11f}, {0.95f, 0.02f, -0.17f},
        {1.12f, 0.04f, -0.24f}, {1.24f, 0.03f, -0.50f}, {1.36f, 0, -0.26f}, {1.50f, -0.08f, -0.36f}, {1.62f, -0.24f, -0.42f}};
    static final float SHADE_DY = 0.3f, SHADE_RX = 4.5f, SHADE_RY = 2.5f, SHADE_A = 0.66f;   // 兩眼之間的暗影（中心在眼睛高度上面一點）
    static final int SHADE_RINGS = 6, SEG_SHADE = 32;
    static final float WAVE_A = 0.09f;
    static final int BISECT = 30;

    public static final int L_SHADE = 0, L_BLUSH = 1, L_MOUTH = 2, L_TONGUE = 3, L_LINE = 4, L_SMOKE = 5, L_EYE = 6;
    public static final int L_RING0 = 7, L_RING4 = L_RING0 + 4, L_GLINT = L_RING0 + 5;

    /** 全亮（FULL_BRIGHT）的層：野化光環與反光點，晚上也會亮。 */
    /** 模型空間裡「朝上」的 y 方向（身體是倒著畫再翻正的話這裡是 -1）。 */
    static final float LIT_UP_Y = -1f;

    public static boolean emissive(int layer) { return layer >= L_RING0 && layer <= L_GLINT; }

    /** 1×1 白色貼圖；顏色全部放在頂點色。 */
    public static final Identifier WHITE = McSlimeMod.id("textures/entity/slime/face_white.png");

    /**
     * 物種表情與野化配色：
     * - 野化 7 色組以粉紅史萊姆（docs/art_spec_v6/references/sr2_feral.png）為基準，
     *   其他物種將整組色相旋轉「物種主色色相 − 粉紅主色色相」，保留暗框＋白熱核心＋物種光環色調；
     * - 平常表情的眼嘴線條（ink / mouthIn / mouthRim / tongue / blush）亦依物種色相偏移，絕不用純黑。
     */
    public static final class Palette {
        static final int FRAME = 0, CORE = 1, PALE = 2, RING = 3, RING2 = 4, MOUTH = 5, SHADE = 6;
        static final int PINK_BODY   = 0xFF2F78;
        static final int HONEY_BODY    = 0xC6721E;   // SR2 圖示琥珀橘 (198,114,30)
        static final int PUDDLE_BODY   = 0x1898C8;   // SR2 圖示 (24,152,200)
        static final int TARR_BODY     = 0x5C18A8;
        static final int TABBY_BODY    = 0xA5ACAD;
        static final int ROCK_BODY     = 0x2F5CCD;
        static final int PHOSPHOR_BODY = 0x5D62EB;
        static final int COTTON_BODY   = 0xEFC572;   // 暖奶油蜂蜜黃（對照 cotton_slime_sr2.png）
        static final int ANGLER_BODY   = 0x1D9CF3;
        static final int BATTY_BODY    = 0x5F19BF;
        static final int FLUTTER_BODY  = 0xF34A22;
        static final int RINGTAIL_BODY = 0x946247;
        static final int BOOM_BODY     = 0xF61E21;
        static final int RAD_BODY      = 0x17BF18;
        static final int CRYSTAL_BODY  = 0x3828D4;
        static final int HUNTER_BODY   = 0x946459;
        static final int FIRE_BODY     = 0xF61E21;
        static final int QUANTUM_BODY  = 0xEAC41C;
        static final int DERVISH_BODY  = 0xAB4DBF;
        static final int TANGLE_BODY   = 0x1ADA83;
        static final int MOSAIC_BODY   = 0x1B6BBF;
        static final int SABER_BODY    = 0xD2A26D;
        static final int YOLKY_BODY    = 0xFAA81E;
        static final int TWIN_BODY     = 0xF91E35;
        static final int SLOOMBER_BODY = 0xD497FF;
        static final int SHADOW_BODY   = 0x1C162C;
        static final int HYPER_BODY    = 0xFE5A2C;   // 審核第三輪（使用者：「改紅橘」）：SR2 實機 (253,76,42)～卡片 (255,110,35)
        static final int GOLD_BODY     = 0xF0A81A;
        static final int LUCKY_BODY    = 0xCACBCF;

        static final int[] PINK_FERAL_HEX = {0x1A0610, 0xFFF4F7, 0xFFDFE7, 0xE23A5C, 0xD83A58, 0x96101E, 0x1A0610};

        public static final Palette PINK = create(
                PINK_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x480A26), rgb(0xFF6698), rgb(0xFF8FB8))
                .withLine(rgb(0x5A0A16));
        public static final Palette HONEY = create(
                HONEY_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x4D2006), rgb(0xF58B42), rgb(0xFF9C66))
                .withLine(rgb(0x5A0A16));
        public static final Palette PUDDLE = create(
                PUDDLE_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0C3052), rgb(0xFF7CA8), rgb(0xFF88B4))
                .withLine(rgb(0x5A0A16));
        public static final Palette TARR = create(
                TARR_BODY, rgb(0x1E0A2E), rgb(0x2E1044), rgb(0x1E0A2E), rgb(0x8848C8), rgb(0x9868D8));
        public static final Palette TABBY = create(
                TABBY_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x324547), rgb(0xF08CA4), rgb(0xF4A4B8))
                .withLine(rgb(0xB01828));
        public static final Palette ROCK = create(
                ROCK_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0A1B47), rgb(0xD85E84), rgb(0x7FA4EE))
                .withLine(rgb(0x5A0A16));
        public static final Palette PHOSPHOR = create(
                PHOSPHOR_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x141547), rgb(0xE87CB4), rgb(0xC6C8FF))
                .withLine(rgb(0x5A0A16));
        public static final Palette COTTON = create(
                COTTON_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x4A3410), rgb(0xF7967A), rgb(0xFFE296))
                .withLine(rgb(0xB01828));
        public static final Palette ANGLER = create(
                ANGLER_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0A2E47), rgb(0xFF6E88), rgb(0x7EE4FF))
                .withLine(rgb(0x5A0A16));
        public static final Palette BATTY = create(
                BATTY_BODY, rgb(0xFF4A5E), rgb(0xFF4A5E), rgb(0xFF4A5E), rgb(0xFF7B8C), rgb(0xD87AFF));
        public static final Palette FLUTTER = create(
                FLUTTER_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x302B49), rgb(0xFF8468), rgb(0xFFC278))
                .withLine(rgb(0x5A0A16));
        public static final Palette RINGTAIL = create(
                RINGTAIL_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x2E1C14), rgb(0xE87C78), rgb(0xD8A886))
                .withLine(rgb(0x5A0A16));
        public static final Palette BOOM = create(
                BOOM_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x3A0A0E), rgb(0xFF9844), rgb(0xFFDF5C))
                .withLine(rgb(0x5A0A16));
        public static final Palette RAD = create(
                RAD_BODY, rgb(0x9CFF2E), rgb(0x52FF48), rgb(0x104A14), rgb(0xB8FF44), rgb(0x5AFF9C));
        public static final Palette CRYSTAL = create(
                CRYSTAL_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0F0A47), rgb(0xE878A4), rgb(0x70E4FF))
                .withLine(rgb(0x5A0A16));
        public static final Palette HUNTER = create(
                HUNTER_BODY, rgb(0xFFEC52), rgb(0x6E0812), rgb(0x212438), rgb(0xE87C78), rgb(0xFFEC52))
                .withLine(rgb(0xC81828));   // 使用者：Hunter 是紅色 w 貓嘴（SR2）
        public static final Palette FIRE = create(
                FIRE_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x580B0C), rgb(0xFDD059), rgb(0xFF7A38))
                .withLine(rgb(0x5A0A16));
        public static final Palette QUANTUM = create(
                QUANTUM_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x472808), rgb(0xFF9466), rgb(0xFFF772))
                .withLine(rgb(0x5A0A16))
                .withEyes(rgb(0xFFF8B0), rgb(0xFFF8B0));   // SR2：量子史萊姆是發光的黃眼睛（發光見 build 的 glowEyes）
        public static final Palette DERVISH = create(
                DERVISH_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x2C113A), rgb(0xE87CB4), rgb(0xC98AE0))
                .withLine(rgb(0x5A0A16));
        public static final Palette TANGLE = create(
                TANGLE_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0D3D24), rgb(0xF3889C), rgb(0x6CF0A8))
                .withLine(rgb(0x5A0A16));
        public static final Palette MOSAIC = create(
                MOSAIC_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x0C1E4E), rgb(0xFF88B4), rgb(0x65E58A))
                .withLine(rgb(0x5A0A16));
        public static final Palette SABER = create(
                SABER_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x2A160C), rgb(0xE8788C), rgb(0xD8A886))
                .withLine(rgb(0xB01828));   // 眼、嘴線深褐；張嘴是粉紅（SR2 遊戲內）
        public static final Palette YOLKY = create(
                YOLKY_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x4D2A06), rgb(0xFF9466), rgb(0xFFE680))
                .withLine(rgb(0x5A0A16));
        public static final Palette TWIN = create(
                TWIN_BODY, rgb(0x380A14), rgb(0x6E1234), rgb(0x380A14), rgb(0xFF7CA8), rgb(0x78D2F7))
                .withEyes(rgb(0xE8283C), rgb(0x1B4FD8));   // 左眼在藍色底上→紅；右眼在紅色底上→藍（SR2 圖示）
        public static final Palette SLOOMBER = create(
                SLOOMBER_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x3D235C), rgb(0xF4A3FC), rgb(0x99B5FF))
                .withLine(rgb(0x5A0A16));

        /** Shadow: white eyes on a near-black body (SR2 wiki), tiny pale mouth. */
        public static final Palette SHADOW = create(
                SHADOW_BODY, rgb(0xF4F0FF), rgb(0xC8C0E8), rgb(0xF4F0FF), rgb(0x8C7EB4), rgb(0x8C7EB4));
        public static final Palette HYPER = create(
                HYPER_BODY, rgb(0x7E5614), rgb(0xD8283A), rgb(0x8A1C0E), rgb(0xE8283A), rgb(0xFFE84A))
                .withLine(rgb(0x8A1C0E));   // 眼睛近黑（亮橘鏡片上要一眼看得到）；嘴線照 SR2 實機特寫的深紅褐 (138,28,13)
        /** Gold: dark charcoal eyes and smile on liquid gold (SR2 Slimepedia art). */
        public static final Palette GOLD = create(
                GOLD_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x34302F), rgb(0xE8603A), rgb(0xFFD24A))
                .withLine(rgb(0x5A0A16));
        /** Lucky: navy eyes, red-brown cat mouth on pale grey fur. */
        public static final Palette LUCKY = create(
                LUCKY_BODY, rgb(0x3A1A12), rgb(0x6E0812), rgb(0x8E3A3A), rgb(0xF08CA4), rgb(0xF4B4C0))
                .withLine(rgb(0xB01828));

        final float[][] feralColors = new float[PINK_FERAL_HEX.length][];
        final float[] ink, mouthIn, mouthRim, tongue, blush;
        /** Partner：左右眼各自的顏色（null＝用 ink）。左＝觀看者左邊（side −1）。Twin 用：眼睛和背後底色相反。 */
        float[] eyeLeft, eyeRight;

        Palette withEyes(float[] left, float[] right) { this.eyeLeft = left; this.eyeRight = right; return this; }

        /** 閉嘴時那條嘴線（w 貓嘴、笑線、生氣線）的顏色；null＝和眼睛同色（ink）。SR2：眼睛深褐、嘴線暗紅。 */
        float[] mouthLine;
        Palette withLine(float[] c) { this.mouthLine = c; return this; }
        float[] line() { return mouthLine != null ? mouthLine : ink; }

        private Palette(float[][] feralColors, float[] ink, float[] mouthIn, float[] mouthRim, float[] tongue, float[] blush) {
            System.arraycopy(feralColors, 0, this.feralColors, 0, feralColors.length);
            this.ink = ink; this.mouthIn = mouthIn; this.mouthRim = mouthRim; this.tongue = tongue; this.blush = blush;
        }

        public static Palette create(int bodyRgb, float[] ink, float[] mouthIn, float[] mouthRim, float[] tongue, float[] blush) {
            float[][] fc = new float[PINK_FERAL_HEX.length][];
            // SR2：每一種史萊姆野化都是同一組紅白光圈、深框和暗紅嘴（藍色的野化鮟鱇也是），不隨身體顏色換
            for (int k = 0; k < PINK_FERAL_HEX.length; k++) fc[k] = rgb(PINK_FERAL_HEX[k]);
            return new Palette(fc, ink, mouthIn, mouthRim, tongue, blush);
        }

        public static Palette forSpecies(SlimeSpecies species) {
            if (species == null) return PINK;
            return switch (species) {
                case HONEY -> HONEY;
                case PUDDLE -> PUDDLE;
                case TABBY -> TABBY;
                case ROCK -> ROCK;
                case PHOSPHOR -> PHOSPHOR;
                case COTTON -> COTTON;
                case ANGLER -> ANGLER;
                case BATTY -> BATTY;
                case FLUTTER -> FLUTTER;
                case RINGTAIL -> RINGTAIL;
                case BOOM -> BOOM;
                case RAD -> RAD;
                case CRYSTAL -> CRYSTAL;
                case HUNTER -> HUNTER;
                case FIRE -> FIRE;
                case QUANTUM -> QUANTUM;
                case DERVISH -> DERVISH;
                case TANGLE -> TANGLE;
                case MOSAIC -> MOSAIC;
                case SABER -> SABER;
                case YOLKY -> YOLKY;
                case TWIN -> TWIN;
                case SLOOMBER -> SLOOMBER;
                case SHADOW -> SHADOW;
                case HYPER -> HYPER;
                case GOLD -> GOLD;
                case LUCKY -> LUCKY;
                default -> PINK;
            };
        }

        float[] get(int k) { return feralColors[k]; }
        public float[] feralShade() { return feralColors[SHADE]; }

        static double[] hsv(int c) {
            double r = (c >> 16 & 255) / 255.0, g = (c >> 8 & 255) / 255.0, b = (c & 255) / 255.0;
            double mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn, h;
            if (d <= 0) h = 0;
            else if (mx == r) h = (((g - b) / d) % 6 + 6) % 6;
            else if (mx == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            return new double[]{h * 60, mx > 0 ? d / mx : 0, mx};
        }

        static float[] hsvToRgb(double h, double s, double v) {
            h = ((h % 360) + 360) % 360 / 60;
            double c = v * s, x = c * (1 - Math.abs(h % 2 - 1)), m = v - c, r, g, b;
            switch ((int) Math.floor(h) % 6) {
                case 0 -> { r = c; g = x; b = 0; }
                case 1 -> { r = x; g = c; b = 0; }
                case 2 -> { r = 0; g = c; b = x; }
                case 3 -> { r = 0; g = x; b = c; }
                case 4 -> { r = x; g = 0; b = c; }
                default -> { r = c; g = 0; b = x; }
            }
            return new float[]{(float) (r + m), (float) (g + m), (float) (b + m)};
        }
    }

    // ---- 參數（art_spec_v6 §2.6.1 ＋ mouthAspect 直立橢圓驚訝嘴）---------------
    public record FaceParams(float eyeR, float eyeOpen, float eyeArc, float eyeGap, float eyeY, float glint,
                             float lookX, float lookY, float mouthX, float mouthY, float mouthW, float mouthCurve,
                             float mouthTilt, float mouthOpen, float mouthAspect, float tongue, float teeth,
                             float blush, float lineW, float feral, float shade, float mouthWave) {
        static final int N = 22, EYE_OPEN = 1, EYE_GAP = 3, LOOK_X = 6, LOOK_Y = 7, MOUTH_W = 10;

        float[] arr() {
            return new float[]{eyeR, eyeOpen, eyeArc, eyeGap, eyeY, glint, lookX, lookY, mouthX, mouthY,
                               mouthW, mouthCurve, mouthTilt, mouthOpen, mouthAspect, tongue, teeth,
                               blush, lineW, feral, shade, mouthWave};
        }

        static FaceParams of(float[] a) {
            return new FaceParams(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9],
                                  a[10], a[11], a[12], a[13], a[14], a[15], a[16], a[17], a[18], a[19], a[20], a[21]);
        }

        public FaceParams lerp(FaceParams o, float t) {
            float[] a = arr(), b = o.arr();
            for (int i = 0; i < N; i++) a[i] += (b[i] - a[i]) * t;
            return of(a);
        }

        public FaceParams withEyeOpen(float v) { float[] a = arr(); a[EYE_OPEN] = v; return of(a); }

        public FaceParams withMotion(float eyeOpenScale, float widenFactor, float addLookX, float addLookY) {
            float[] a = arr();
            a[EYE_OPEN] *= eyeOpenScale;
            a[EYE_GAP] *= widenFactor;
            a[MOUTH_W] *= widenFactor;
            a[LOOK_X] = clamp1(a[LOOK_X] + addLookX);
            a[LOOK_Y] = clamp1(a[LOOK_Y] + addLookY);
            return of(a);
        }

        public static FaceParams blend(float[] w, FaceParams... p) {
            float[] out = new float[N]; float tot = 0;
            for (int k = 0; k < p.length; k++) { float[] a = p[k].arr(); tot += w[k]; for (int i = 0; i < N; i++) out[i] += w[k] * a[i]; }
            for (int i = 0; i < N; i++) out[i] /= tot;
            return of(out);
        }
    }

    /** 表情預設值（= art_spec_v6/work/face.py PRESETS）。順序就是同步用的 id。 */
    public enum Expr {
        //                       eyeR  open  arc   gap   eyeY glint lookX lookY mX    mY    mW    curve tilt  open  aspect tongue teeth blush lineW  feral shade wave
        NEUTRAL  (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.4f, 0.6f, 0.35f, 0,   1.0f,  0,    0, 0,    0.22f, 0,    0,    0)),
        // 開心（SR2 沒有對應圖，使用者核可設計稿）：^ ^ 閉眼＋小張嘴
        HAPPY    (new FaceParams(0.5f, 0.15f,0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    0,    -0.6f, 1.5f, 0.9f, 0.0f,  0.45f,0.85f, 0,    0, 0,    0.22f, 0,    0,    0)),
        EXCITED  (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    0,    -0.6f, 3.2f, 0.6f, 0.35f, 0.9f,1.0f,  0.6f, 0, 0,    0.22f, 0,    0,    0)),
        // 餓（SR2 Hungry）：歪扭的一團小嘴（上下緣起伏）＋中間偏右垂一滴口水；眼睛反光大
        HUNGRY   (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.6f, 0,  -0.3f, 0.1f, -0.6f, 1.3f, 0.1f, 0.08f, 0.8f,1.1f,   0,    0, 0,    0.22f, 0,    0,    1)),
        FEEDING  (new FaceParams(0.5f, 0.2f, 0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    0,    -0.6f, 3.8f, 0.6f, 0.35f, 1.0f,1.0f,  0.4f, 0, 0,    0.22f, 0,    0,    0)),
        // 驚訝：長軸直立的橢圓 O 嘴
        SURPRISED(new FaceParams(0.6f, 1,    0,    5.6f, 0.8f, 0.6f, 0,   0,    0.1f, -0.7f, 1.05f,0.6f, 0.0f,  0.95f,1.85f,0,    0, 0,    0.22f, 0,    0,    0)),
        // 害羞（SR2 Blush）：直立的小 O 嘴＋只有中間一條斜線腮紅
        SHY      (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.4f, 0,  -0.2f, 0.1f, -0.75f,0.85f,0.6f, 0.0f,  0.8f,1.75f,  0,    0, 0.8f, 0.22f, 0,    0,    0)),
        AGITATED (new FaceParams(0.45f,1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.6f,-0.6f,-0.3f,  0,   1.0f,  0,    0, 0,    0.22f, 0,    0,    0)),
        SLEEPING (new FaceParams(0.5f, 0,   -0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.0f, 0.2f, 0.35f, 0,   1.0f,  0,    0, 0,    0.22f, 0,    0,    0)),
        // 野化 = SR2 face_default_feral：斜切的紅白同心圓眼＋暗框＋睫毛、細的倒弧嘴（∧）、兩眼之間壓暗
        FERAL    (new FaceParams(0.5f, 1,    0,    6.0f, 0.9f, 0,    0,   0,    0.0f, -0.75f,1.9f,-0.75f, 0.0f,  0,   1.0f,  0,    0, 0,    0.18f, 1,    0.75f,0.0f));

        public final FaceParams params;
        Expr(FaceParams p) { this.params = p; }

        public static Expr from(SlimeExpression expr) {
            if (expr == null) return NEUTRAL;
            Expr[] all = values();
            int id = expr.ordinal();
            return (id >= 0 && id < all.length) ? all[id] : NEUTRAL;
        }
    }

    // ---- 用戶端每個實體的狀態（= face.py FaceAnimator）-----------------------------
    public static final class State {
        static final float BLINK_TICKS = 4;
        FaceParams current = Expr.NEUTRAL.params;
        float blinkT = -1, nextBlink = 3;
        long lastNanos = -1;
        final java.util.Random rng = new java.util.Random();

        public FaceParams update(Expr target) {
            return update(target, 0f, 0f, 0f);
        }

        public FaceParams update(Expr target, float squash01, float lookX, float lookY) {
            long now = SlimeBodyRenderer.now();
            float dt = lastNanos < 0 ? 0 : Math.min((now - lastNanos) / 1e9f, 0.25f);
            lastNanos = now;
            current = current.lerp(target.params, 1 - (float) Math.exp(-12 * dt));
            if (blinkT >= 0) { blinkT += dt * 20; if (blinkT >= BLINK_TICKS) blinkT = -1; }
            else if ((nextBlink -= dt) <= 0) { blinkT = 0; nextBlink = 2.5f + rng.nextFloat() * 3.5f; }
            float blink = blinkT < 0 ? 1 : 0.5f + 0.5f * (float) Math.cos(2 * Math.PI * blinkT / BLINK_TICKS);
            float widen = 1f + 0.08f * clamp(squash01);
            return current.withMotion(blink, widen, lookX, lookY);
        }

        /** 截圖測試用：立即切換到目標表情，不眨眼。 */
        public FaceParams snap(Expr target, float squash01) {
            current = target.params;
            blinkT = -1;
            lastNanos = SlimeBodyRenderer.now();
            float widen = 1f + 0.08f * clamp(squash01);
            return current.withMotion(1f, widen, 0f, 0f);
        }
    }

    // ---- 畫 ---------------------------------------------------------------------
    @FunctionalInterface
    public interface Surface {
        void map(float fx, float fy, float dz, float[] out);
        /** 大塊貼花最多切幾段（近處 4；遠處的臉 2，見 SlimeBodyRenderer.faceFar）。 */
        default int maxSubdiv() { return 4; }
        /** 不是 null：貼花沿格子切開，每一層都落在同一套平面上（野化的臉，見 FaceSurface.facets）。 */
        default FaceCellCutter cutter() { return null; }
    }

    /** 這塊貼花要切幾段：嘴、陰影、腮紅（同層段數固定，共用邊才對齊）和大塊（> 0.45 模型像素）切 sub 段，其他不切。 */
    static int subdivFor(float[] q, int sub) {
        int layer = (int) q[0];
        float ext = 0f;
        for (int v = 1; v < 4; v++) {
            ext = Math.max(ext, Math.abs(q[1 + v * 6] - q[1]));
            ext = Math.max(ext, Math.abs(q[2 + v * 6] - q[2]));
        }
        return (layer == L_MOUTH || layer == L_SHADE || layer == L_BLUSH || ext > 0.45f) ? sub : 1;
    }

    public static final Surface FLAT = (fx, fy, dz, out) -> { out[0] = -fx; out[1] = 6 + fy; out[2] = -6 - dz; };

    public static void emit(PoseStack.Pose pose, VertexConsumer vc, int light, FaceParams p, double distSq, Surface surface) {
        emit(pose, vc, light, p, Palette.PINK, distSq, surface);
    }

    public static void emit(PoseStack.Pose pose, VertexConsumer vc, int light, FaceParams p, Palette pal, double distSq, Surface surface) {
        List<float[]> quads = build(p, pal, distSq > 24 * 24);
        emitLayers(pose, vc, light, quads, L_SHADE, L_GLINT, surface);
    }

    /**
     * 依層級範圍送出臉部頂點，配合 SubmitNodeCollector.order(...) 確保煙霧暗框、眼底、5 層光環、舌頭與反光點絕不互相吃圖。
     */
    public static void emitLayers(PoseStack.Pose pose, VertexConsumer vc, int light, List<float[]> quads,
                                  int minLayer, int maxLayer, Surface surface) {
        emitLayers(pose, vc, light, quads, minLayer, maxLayer, surface, false);
    }

    public static void emitLayers(PoseStack.Pose pose, VertexConsumer vc, int light, List<float[]> quads,
                                  int minLayer, int maxLayer, Surface surface, boolean twoSided) {
        emitLayers(pose, vc, light, quads, minLayer, maxLayer, surface, twoSided, false);
    }

    /** litUp：這幾層用朝上的法線（遊戲的方向光照最亮），給要「發光」的眼睛用（Hunter 的亮黃貓眼）。 */
    public static void emitLayers(PoseStack.Pose pose, VertexConsumer vc, int light, List<float[]> quads,
                                  int minLayer, int maxLayer, Surface surface, boolean twoSided, boolean litUp) {
        final float upY = LIT_UP_Y;
        float[] m = new float[3];
        float[] tmp = new float[6], gridPos = new float[25 * 3];   // n ≤ 4：最多 5×5 個格點
        int[] corner = new int[4], gridArgb = new int[25];
        final int front = SlimeBodyMesh.Draw.front();
        final org.joml.Vector3f t = new org.joml.Vector3f();
        float lny = Float.NaN, lnz = 0f, nx = 0f, nY = 0f, nz = 0f;   // 法線整層都一樣，換了才重新轉
        final int sub = Math.max(1, Math.min(4, surface.maxSubdiv()));
        final FaceCellCutter cutter = surface.cutter();
        for (float[] q : quads) {
            int layer = (int) q[0];
            if (layer < minLayer || layer > maxLayer) continue;
            float z = FACE_Z + layer * LAYER_DZ;
            boolean glint = emissive(layer);
            int lt = glint ? LightCoordsUtil.FULL_BRIGHT : light;
            // litUp：遊戲的光照會隨四邊形繞向翻轉法線，所以依每塊的繞向挑「朝上」的那一邊（左右眼繞向相反）
            float area = 0f;
            if (litUp) for (int v = 0; v < 4; v++) { int a0 = 1 + v * 6, a1 = 1 + ((v + 1) % 4) * 6; area += q[a0] * q[a1 + 1] - q[a1] * q[a0 + 1]; }
            float ny = glint ? 1 : (litUp ? (area < 0 ? upY : -upY) : 0);
            // 大面積的貼花四邊形先切細再貼到曲面，避免跨過內凹處（如 Saber 捏出的口吻下緣）時中段陷進身體破圖；
            // 同一層用固定段數，相鄰色塊的共用邊才會對齊，不會出現細縫。遠處的臉切 2 段（surface.maxSubdiv）
            int n = subdivFor(q, sub);
            float lz = glint || litUp ? 0 : -1;
            if (ny != lny || lz != lnz) {
                pose.transformNormal(0, ny, lz, t);
                nx = t.x; nY = t.y; nz = t.z; lny = ny; lnz = lz;
            }
            if (cutter != null) {
                cutter.cut(q);
                for (int k = 0; k < cutter.pieces; k++) {
                    float[] c = cutter.piece[k];
                    int count = cutter.corners[k];
                    for (int v = 0; v < count; v++) {
                        surface.map(c[v * 6], c[v * 6 + 1], z, m);
                        pose.pose().transformPosition(m[0], m[1], m[2], t);
                        gridPos[v * 3] = t.x; gridPos[v * 3 + 1] = t.y; gridPos[v * 3 + 2] = t.z;
                    }
                    for (int v = 1; v < count - 1; v += 2) {   // 凸多邊形拉扇形，兩個三角形送成一個四邊形
                        corner[0] = 0; corner[1] = v; corner[2] = v + 1; corner[3] = Math.min(v + 2, count - 1);
                        if (SlimeBodyMesh.Draw.hidden(gridPos, 0, corner[1] * 3, corner[2] * 3, corner[3] * 3, front)) continue;
                        for (int g : corner)
                            vc.addVertex(gridPos[g * 3], gridPos[g * 3 + 1], gridPos[g * 3 + 2], SlimeBodyMesh.argb(c[g * 6 + 2], c[g * 6 + 3], c[g * 6 + 4], c[g * 6 + 5]),
                                    0.5f, 0.5f, OverlayTexture.NO_OVERLAY, lt, nx, nY, nz);
                    }
                }
                continue;
            }
            if (n == 1) {
                for (int v = 0; v < 4; v++) {
                    int o = 1 + v * 6;
                    surface.map(q[o], q[o + 1], z, m);
                    pose.pose().transformPosition(m[0], m[1], m[2], t);
                    gridPos[v * 3] = t.x; gridPos[v * 3 + 1] = t.y; gridPos[v * 3 + 2] = t.z;
                }
                if (SlimeBodyMesh.Draw.hidden(gridPos, 0, 3, 6, 9, front)) continue;
                for (int v = 0; v < 4; v++) {
                    int o = 1 + v * 6;
                    vc.addVertex(gridPos[v * 3], gridPos[v * 3 + 1], gridPos[v * 3 + 2], SlimeBodyMesh.argb(q[o + 2], q[o + 3], q[o + 4], q[o + 5]),
                            0.5f, 0.5f, OverlayTexture.NO_OVERLAY, lt, nx, nY, nz);
                }
                continue;
            }
            // 切細：(n+1)² 個格點各算一次（相鄰小塊共用角點），點和顏色跟逐塊重算完全一樣，送出順序也不變
            int w = n + 1;
            for (int gi = 0; gi <= n; gi++) {
                for (int gj = 0; gj <= n; gj++) {
                    bilerp(q, gi / (float) n, gj / (float) n, tmp);
                    surface.map(tmp[0], tmp[1], z, m);
                    int g = gi * w + gj;
                    pose.pose().transformPosition(m[0], m[1], m[2], t);
                    gridPos[g * 3] = t.x; gridPos[g * 3 + 1] = t.y; gridPos[g * 3 + 2] = t.z;
                    gridArgb[g] = SlimeBodyMesh.argb(tmp[2], tmp[3], tmp[4], tmp[5]);
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    corner[0] = i * w + j; corner[1] = (i + 1) * w + j; corner[2] = (i + 1) * w + j + 1; corner[3] = i * w + j + 1;
                    // 雙面：曲面上切細的小塊若因曲率翻面也不會被剔除成破洞
                    for (int pass = 0; pass < (twoSided ? 2 : 1); pass++) {
                        if (SlimeBodyMesh.Draw.hidden(gridPos, corner[pass * 3] * 3, corner[1 + pass] * 3, corner[2 - pass] * 3, corner[3 - pass * 3] * 3, front)) continue;
                        for (int v = 0; v < 4; v++) {
                            int g = corner[pass == 0 ? v : 3 - v];
                            vc.addVertex(gridPos[g * 3], gridPos[g * 3 + 1], gridPos[g * 3 + 2], gridArgb[g],
                                    0.5f, 0.5f, OverlayTexture.NO_OVERLAY, lt, nx, nY, nz);
                        }
                    }
                }
            }
        }
    }

    /** 這些貼花用到哪些圖層（第 n 位 = 圖層 n）：沒有內容的圖層就不用送。 */
    static int layerMask(List<float[]> quads) {
        int m = 0;
        for (float[] q : quads) m |= 1 << (int) q[0];
        return m;
    }

    /** minLayer..maxLayer 之間有沒有內容。 */
    static boolean hasLayers(int mask, int minLayer, int maxLayer) {
        return (mask >> minLayer & (1 << maxLayer - minLayer + 1) - 1) != 0;
    }

    /** 四邊形 a→b→c→d 的雙線性內插（s 沿 a→b，t 沿 a→d），含顏色。 */
    private static void bilerp(float[] q, float s, float t, float[] out) {
        for (int k = 0; k < 6; k++) {
            float a = q[1 + k], b = q[7 + k], c = q[13 + k], d = q[19 + k];
            float ab = a + (b - a) * s, dc = d + (c - d) * s;
            out[k] = ab + (dc - ab) * t;
        }
    }

    // ---- 幾何（= art_spec_v6/work/face.py build_face）---------------------------
    static final class Mesh {
        final List<float[]> quads = new ArrayList<>();
        void quad(int layer, float[] a, float[] b, float[] c, float[] d) {
            float[] q = new float[25]; q[0] = layer;
            System.arraycopy(a, 0, q, 1, 6); System.arraycopy(b, 0, q, 7, 6);
            System.arraycopy(c, 0, q, 13, 6); System.arraycopy(d, 0, q, 19, 6);
            quads.add(q);
        }
        void tri(int layer, float[] a, float[] b, float[] c) { quad(layer, a, b, c, c); }
    }

    static float[] rgb(int c) { return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f}; }
    static float[] V(float[] p, float[] col, float a) { return new float[]{p[0], p[1], col[0], col[1], col[2], a}; }
    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float smooth01(float t) { t = clamp(t); return t * t * (3 - 2 * t); }
    static float clamp1(float v) { return Math.max(-1, Math.min(1, v)); }
    static float[] P(double x, double y) { return new float[]{(float) x, (float) y}; }
    static float[] lerp3(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }

    /**
     * Partner：物種專屬的臉型（照 SR2 遊戲內畫面）。表情本身（眼睛開合、嘴巴張合）照常，只改位置與比例。
     * - SABER：臉長在下半的深褐口吻上——眼睛在口吻上緣兩側（較開），嘴置中在口吻中間、較寬，張嘴時是大圓嘴。
     */
    /** Hyper 的臉部位置（墨鏡戴在臉上半）：眼睛在鏡片正中、嘴緊貼墨鏡下緣。另一隻親本是 Hyper 的 Largo 也用這個位置（臉色照主親本）。 */
    public static FaceParams hyperLayout(FaceParams p) {
        float[] a = p.arr();
        final float f = clamp(p.feral());
        a[3] -= 0.8f * f;               // 野化的眼睛比較大：往中間收，整顆留在鏡片裡
        a[4] = 3.3f + 0.05f * f;        // eyeY：抬到鏡片正中（獵手野化的杏仁眼內角往下垂，再高一點點才不會碰到鏡片下緣）
        a[9] = 1.5f;                    // mouthY：SR2 圖示嘴巴緊貼在墨鏡下緣底下（身體高 7.5；鏡片下緣中間一帶 8.2～8.8）
        a[21] = HYPER_SMIRK;            // 閉嘴時畫得意的翹嘴（見 smirk）；clamp 後是 0，不影響其他用到 mouthWave 的地方
        return FaceParams.of(a);
    }

    /** mouthWave 填這個值＝Hyper 的翹嘴（hyperLayout 設定；只在 build 裡辨認）。 */
    static final float HYPER_SMIRK = -7f;
    /** Hyper 的鏡片色（同 SlimeTraitMeshes.HYPER_LENS），和野化的眼睛混進多少鏡片色（SR2 face_hyper_happy 的眼睛濃度約一般的 0.56）。 */
    static final float[] LENS = rgb(0xFFA82B);
    static final float LENS_MIX = 0.45f;

    /** 隔著 Hyper 的鏡片看到的顏色。 */
    static float[] behindLens(float[] col, float k) { return k <= 0 ? col : lerp3(col, LENS, k); }

    /**
     * Hyper 閉嘴：一條粗的深紅褐彎線，左邊低、右邊往上勾（SR2 實機嘴部特寫，使用者：「有點小翹嘴」）。
     * 中間偏左最粗，兩端收尖；右端往上翹再勾一點。
     */
    static void smirk(Mesh m, float cx, float cy, float lineW, float[] col, int seg) {
        final float W = 2.1f;                     // 嘴寬（臉座標）
        final float thick = Math.max(lineW, 0.22f) * 1.9f;
        int n = Math.max(seg, 10) + 1;
        float[][] pts = new float[n][];
        float[] wd = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f);
            float x = cx - W * 0.5f + W * t;
            // 往下彎的笑弧，最低點偏左；右邊三成往上翹、最後一段再勾起來
            float y = cy - 0.20f * (float) Math.sin(Math.PI * Math.pow(t, 0.85)) + 0.30f * smooth01((t - 0.6f) / 0.4f)
                    + 0.20f * smooth01((t - 0.85f) / 0.15f);
            pts[i] = P(x, y);
            // 粗細（照 SR2 特寫）：左端圓鈍、偏左最粗，往右一路收尖
            wd[i] = thick * (t < 0.25f ? 0.62f + 0.38f * smooth01(t / 0.25f) : 1f - 0.92f * smooth01((t - 0.25f) / 0.75f));
        }
        float[][] L = new float[n][], R = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = pts[Math.max(i - 1, 0)], b = pts[Math.min(i + 1, n - 1)];
            float[] tg = norm(b[0] - a[0], b[1] - a[1]);
            float h = wd[i] / 2;
            L[i] = P(pts[i][0] - tg[1] * h, pts[i][1] + tg[0] * h);
            R[i] = P(pts[i][0] + tg[1] * h, pts[i][1] - tg[0] * h);
        }
        for (int i = 0; i < n - 1; i++) m.quad(L_LINE, V(L[i], col, 1), V(L[i + 1], col, 1), V(R[i + 1], col, 1), V(R[i], col, 1));
        // 左端圓頭
        float[] t0 = norm(pts[1][0] - pts[0][0], pts[1][1] - pts[0][1]);
        float[][] cap = cap(m, L_LINE, pts[0], P(-t0[1], t0[0]), wd[0] / 2, +1, col, 1);
        java.util.List<float[]> outline = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) outline.add(L[i]);
        for (int i = n - 1; i >= 0; i--) outline.add(R[i]);
        for (int k = SEG_CAP - 1; k >= 1; k--) outline.add(cap[k]);
        feather(m, L_LINE, outline.toArray(new float[0][]), col, 1, FEATHER);
    }

    static FaceParams speciesFace(FaceParams p, Palette pal) {
        return speciesFace(p, pal, false);
    }

    /** saberLayout：Largo 含劍齒時，臉部排版（眼距、置中貓嘴）沿用 Saber，顏色仍用主種族色盤。 */
    static FaceParams speciesFace(FaceParams p, Palette pal, boolean saberLayout) {
        if (pal == Palette.SABER || saberLayout) {   // 野化也用這個位置（SR2 的野化眼和平常的眼睛在同一處）
            float[] a = p.arr();
            a[3] = 6.4f;                    // eyeGap：眼睛在口吻兩側
            a[4] = 2.1f + (pal == Palette.HYPER ? 0.7f * clamp(p.feral()) : 0f);   // eyeY：SR2 上唇脊兩端上方；戴 Hyper 墨鏡時野化的眼睛比較大，抬高一點才整顆在鏡片裡
            a[8] = 0f;                      // mouthX：置中
            a[9] = 0.3f;                    // mouthY：SR2 上唇脊下面、兩片唇鞘中間的平面
            a[10] = Math.max(a[10], 2.0f);  // mouthW：寬度 2.0（fx = ±1.0，兩端到唇鞘內側）
            a[12] = 0f;                     // mouthTilt：左右對稱
            return FaceParams.of(a);
        }
        if (pal == Palette.HYPER) {        // SR2 Hyper：眼睛藏在墨鏡後面（墨鏡在臉上半 7.5～10.2）
            return hyperLayout(p);
        }
        if (p.feral() >= 0.5f) return p;
        if (pal == Palette.TWIN) {
            float[] a = p.arr();
            if (a[13] > 0.10f) {            // 張嘴時：偏藍紅交界的大圓嘴
                a[8] = -0.55f;
                a[10] = Math.max(a[10], 2.70f);
                a[13] = Math.max(a[13], 0.74f);
                a[14] = 0.95f;
                a[15] = Math.max(a[15], 0.65f);
            }
            return FaceParams.of(a);
        }
        if (pal == Palette.SLOOMBER) {
            float[] a = p.arr();
            if (a[1] < 0.15f && a[2] < 0f) { // 睡覺：︶ ︶ ＋ 一般的小閉嘴斜笑（使用者看睡眠圖：比較喜歡 Pink×Sloomber Largo 那張；原本的小 o 嘴畫出來太寬）
                a[15] = 0f;
            } else if (a[10] >= 3.0f) {      // Gordo（常態 FEEDING）／小 Sloomber 吃東西：SR2 Gordo 是 ^ ^ 閉眼＋大大的橫橢圓開口（深紅口腔）
                a[1] = Math.min(a[1], 0.2f);
                a[2] = Math.max(a[2], 0.8f);
                a[8] = 0f;
                a[10] = 3.2f;
                a[12] = 0f;
                a[13] = 1.0f;
                a[14] = 0.92f;
                a[15] = Math.min(a[15], 0.3f);
            } else {                         // 使用者「表情情緒穩定一點」＋SR2 實機：醒著就是睜開的小橢圓眼＋一條置中的小紅弧笑，情緒起伏只微微改嘴
                a[8] = 0f;
                a[9] = -0.45f;                   // 嘴放高一點，不被雲擋住（SR2 實機嘴在身體中段）
                a[12] = 0f;
                a[15] = 0f;
                if (a[13] > 0.10f) {             // 張嘴的表情（興奮、餓、驚訝…）收成小小的開口
                    a[10] = Math.min(a[10], 1.45f);
                    a[13] = Math.min(a[13], 0.45f);
                    a[14] = Math.min(a[14], 1.10f);
                    a[21] = 0f;
                } else {                         // 閉嘴：置中的淺弧
                    a[10] = 1.55f;
                    a[11] = Math.max(-0.30f, Math.min(a[11], 0.75f));
                }
            }
            return FaceParams.of(a);
        }
        if (pal == Palette.FIRE) {           // 火焰：眼距窄、小點眼、小嘴／小 o 嘴
            float[] a = p.arr();
            a[0] *= 0.76f;
            a[3] = 4.1f;
            a[4] = -0.25f;
            a[9] = -1.45f;
            a[10] = Math.min(a[10], 1.35f);
            if (a[13] > 0.12f) {
                a[10] = 1.22f;
                a[13] = 0.58f;
                a[14] = Math.max(a[14], 0.95f);   // 保留驚訝的直立比例（沒嘴時用來畫白眼圈）
            }
            return FaceParams.of(a);
        }
        if (pal == Palette.TANGLE) {         // 藤蔓：預設 ^ ^ 閉眼寬笑；張嘴露舌（生氣時不瞇眼）
            float[] a = p.arr();
            if (a[13] <= 0.25f && a[11] >= 0f) {
                a[1] = 0f;
                a[2] = 0.85f;
                a[10] = Math.max(a[10], 2.65f);
                a[11] = Math.max(a[11], 0.88f);
                a[12] = 0f;
            } else {
                a[10] = Math.max(a[10], 2.80f);
                a[15] = Math.max(a[15], 0.85f);
            }
            return FaceParams.of(a);
        }
        if (pal == Palette.YOLKY) {          // 蛋黃：預設 ︶ ︶ 瞇眼不畫嘴，開心張嘴才畫小嘴
            float[] a = p.arr();
            a[3] = 5.2f;
            a[4] = -0.55f;
            if (a[13] <= 0.15f && a[11] >= 0f) {   // 生氣（嘴角下垂）時不瞇眼，才看得出斜切怒眼
                a[1] = 0f;
                a[2] = 0.72f;
            } else {
                a[9] = -1.60f;
                a[10] = Math.min(a[10], 1.65f);
            }
            return FaceParams.of(a);
        }
        return p;
    }

    public static List<float[]> build(FaceParams p, boolean lod) {
        return build(p, Palette.PINK, lod);
    }

    public static List<float[]> build(FaceParams p, Palette pal, boolean lod) {
        return build(p, pal, lod, false);
    }

    public static List<float[]> build(FaceParams p, Palette pal, boolean lod, boolean saberLayout) {
        return build(p, pal, lod, saberLayout, pal == Palette.TABBY || pal == Palette.HUNTER);
    }

    public static List<float[]> build(FaceParams p, Palette pal, boolean lod, boolean saberLayout, boolean hasCatWhiskers) {
        return build(p, pal, lod, saberLayout, hasCatWhiskers, false);
    }

    /** modelMouth：保留參數（嘴改由渲染器疊成薄片厚度），貼花照常畫嘴。 */
    public static List<float[]> build(FaceParams p, Palette pal, boolean lod, boolean saberLayout, boolean hasCatWhiskers,
                                      boolean modelMouth) {
        return build(p, pal, lod, saberLayout, hasCatWhiskers, modelMouth, hasCatEars(pal) || saberLayout);
    }

    /** 有貓耳的物種（Saber/Tabby/Hunter/Cotton/Lucky）：臉用 w 形貓嘴。Largo 的任一親本屬於這些時也要用。 */
    public static boolean hasCatEars(Palette pal) {
        return pal == Palette.SABER || pal == Palette.TABBY || pal == Palette.HUNTER || pal == Palette.COTTON || pal == Palette.LUCKY;
    }

    /** catMouth：嘴畫成 w（閉嘴＝w 線；開心／張嘴＝上緣為 w 的嘴）。 */
    public static List<float[]> build(FaceParams p, Palette pal, boolean lod, boolean saberLayout, boolean hasCatWhiskers,
                                      boolean modelMouth, boolean catMouth) {
        return build(p, pal, lod, saberLayout, hasCatWhiskers, modelMouth, catMouth, pal == Palette.HUNTER);
    }

    /** hunterFeral：野化時用獵手自己的臉（SR2 face_hunter_feral：紅色杏仁眼、白色直瞳、露牙的貓嘴）；獵手和獵手 Largo 用。 */
    public static List<float[]> build(FaceParams p, Palette pal, boolean lod, boolean saberLayout, boolean hasCatWhiskers,
                                      boolean modelMouth, boolean catMouth, boolean hunterFeral) {
        p = speciesFace(p, pal, saberLayout);
        // SR2: the liquid slimes (Puddle, Fire, Yolky) have no mouth at all -- eyes and, when shy, a pink blush only
        // Saber（含帶劍齒的 Largo）：嘴改由吻部模型做（SlimeTraitMeshes.emitSaberMouth），貼花不畫嘴
        final boolean noMouth = pal == Palette.PUDDLE || pal == Palette.FIRE || pal == Palette.YOLKY
                || pal == Palette.SABER || saberLayout;
        if (noMouth) {
            float[] a = p.arr();
            a[13] = 0f;   // mouthOpen
            a[15] = 0f;   // tongue
            a[16] = 0f;   // teeth
            p = FaceParams.of(a);
        }
        Mesh m = new Mesh();
        int segEye = lod ? 6 : SEG_EYE, segMouth = lod ? 6 : SEG_MOUTH;

        // 壓暗：兩眼之間一片柔和的暗影（野化）
        if (p.shade() > 0.005f)
            softDisc(m, L_SHADE, P(0, p.eyeY() + SHADE_DY), SHADE_RX, SHADE_RY, pal.get(Palette.SHADE),
                     SHADE_A * (hunterFeral ? 1.2f : 1f) * clamp(p.shade()), lod ? 3 : SHADE_RINGS, lod ? 16 : SEG_SHADE);

        // 腮紅（只有害羞）：水窪史萊姆為 SR2 標誌性的「鼻樑橫向粉紅底＋斜線腮紅 /////」（對照 IMG_4609.png）
        if (p.blush() > 0.01f) {
            float ba = clamp(p.blush());
            {
                float by = p.eyeY() - 0.18f;
                ellipse(m, L_BLUSH, P(0, by), 1.65f, 0.42f, BLUSH_BASE, ba * 0.30f, lod ? 12 : 20, BLUSH_FEATHER);
                float[] hatchCol = BLUSH_HATCH;
                for (int k = -2; k <= 2; k++) {
                    float hx = k * 0.56f;
                    stroke(m, L_BLUSH, new float[][]{P(hx - 0.18f, by - 0.30f), P(hx + 0.18f, by + 0.30f)},
                            0.14f, hatchCol, ba * 0.90f);
                }
            }
        }

        // 嘴：水窪史萊姆與蛋黃史萊姆在平常（閉嘴）時依 SR2 原作不畫嘴線；開心張嘴、野化等照常繪製。
        float w = p.mouthW(), op = clamp(p.mouthOpen());
        // Saber：閉嘴時嘴線縮到兩根加粗獠牙之間（不然 ω 兩端被獠牙蓋住，只剩中間一個尖角像破圖）；張嘴時再放寬。
        if ((saberLayout || pal == Palette.SABER) && p.feral() <= 0.05f) w = 1.55f + (w - 1.55f) * clamp(op / 0.3f);
        // 張嘴／開心：上緣（嘴的寬度）比原本寬 2.2 倍（小嘴才放大，已經很寬的最多放到 4.6 寬）；高度仍照原寬度算，避免變成大張的怪嘴
        final float w0 = w;
        // 震驚臉（mouthAspect ≥ 1.88，只有 Boom 爆炸後／嚇一跳用）：使用者「嘴型也不夠 O」→ 圓 O 嘴，不加寬、上下對稱
        final boolean roundO = p.mouthAspect() >= 1.88f && op > 0.5f;
        if (!roundO) {
            float k = clamp(op / 0.3f);
            float target = Math.max(w, Math.min(w * 2.2f, 4.6f));
            w = w + (target - w) * k;
        }
        boolean hidePuddleClosedSmile = noMouth || (pal == Palette.PUDDLE && op <= 0.005f && p.feral() <= 0.05f
                && p.mouthCurve() >= 0f && p.eyeOpen() > 0.35f)
                || (pal == Palette.YOLKY && op <= 0.15f && p.feral() <= 0.05f);
        float cx = p.mouthX() + p.lookX() * 0.2f, cy = p.mouthY() + p.lookY() * 0.15f;
        float curve = clamp1(p.mouthCurve()) * (1 - 0.75f * op);
        float tilt = clamp1(p.mouthTilt()) * (1 - 0.75f * op);
        float sag = 0.3f * w * curve;
        float[] P0 = P(cx - w / 2, cy + sag / 2 - tilt * w * 0.15f);
        float[] P2 = P(cx + w / 2, cy + sag / 2 + tilt * w * 0.15f);
        float[] P1 = P(cx, cy - sag * 1.5f);
        // 貓嘴：w 形（兩段向下鼓的弧在中心尖點相接）。張嘴／開心時上緣仍是 w，下緣是一條圓弧。
        final boolean isCatMouth = catMouth;
        if (isCatMouth && (segMouth & 1) == 1) segMouth++;   // 中心點要落在取樣點上
        float[] ts = new float[segMouth + 1];
        float[][] base = new float[segMouth + 1][];
        float[][] catLow = null;
        if (isCatMouth) {
            boolean sab = saberLayout || pal == Palette.SABER;
            float openK = clamp(op / 0.3f);          // 張嘴／開心時 w 的起伏加深，上緣的 w 才看得清楚
            float depth = (sab ? 0.40f : 0.34f) * (1f + 0.9f * openK);   // 每段弧向下鼓的深度
            float peak = (sab ? 0.30f : 0.26f) * (1f + 0.5f * openK);    // 中心尖點高出嘴角的量
            if (curve < -0.2f && op <= 0.005f) { depth = -depth; peak = -peak; }   // 生氣：倒過來的 w（SR2 Tabby Angry）
            float yc = cy + 0.08f + 0.22f * curve;  // 開心時嘴角上揚
            float yL = yc - tilt * w * 0.15f, yR = yc + tilt * w * 0.15f, yM = (yL + yR) / 2 + peak;
            for (int i = 0; i <= segMouth; i++) {
                float t = i / (float) segMouth;
                ts[i] = t;
                float s = t <= 0.5f ? t * 2f : (t - 0.5f) * 2f;
                float y0 = t <= 0.5f ? yL : yM, y1 = t <= 0.5f ? yM : yR;
                base[i] = P(cx - w / 2 + w * t, y0 + (y1 - y0) * s - depth * (float) Math.sin(Math.PI * s));
            }
            if (op > 0.005f) {
                float H = 0.85f * w0 * op * Math.max(0.5f, p.mouthAspect());
                catLow = new float[segMouth + 1][];
                for (int i = 0; i <= segMouth; i++) {
                    float t = ts[i], k = 2 * (float) Math.sqrt(Math.max(0, t * (1 - t)));
                    float chord = yL + (yR - yL) * t;
                    float low = chord - 0.9f * H * (float) Math.pow(k, 0.75);
                    catLow[i] = P(base[i][0], Math.min(low, base[i][1] - 0.06f * k));
                }
            }
        } else {
            for (int i = 0; i <= segMouth; i++) {
                ts[i] = (1 - (float) Math.cos(Math.PI * i / segMouth)) / 2;
                base[i] = bez(P0, P1, P2, ts[i]);
            }
            float wave = clamp(p.mouthWave()) * WAVE_A * w * (1 - 0.75f * op);
            if (wave > 0)
                for (int i = 0; i <= segMouth; i++) base[i] = P(base[i][0], base[i][1] + wave * Math.sin(2 * Math.PI * ts[i]));
        }
        float[] rim = lerp3(lerp3(pal.line(), pal.get(Palette.MOUTH), clamp(p.feral())), pal.mouthRim, clamp(op / 0.3f));
        float[][] upper = base;
        if (op > 0.005f) {
            float H = roundO ? 1.12f * w0 * op : 0.85f * w0 * op * Math.max(0.5f, p.mouthAspect());
            float[][] lower = new float[segMouth + 1][];
            upper = new float[segMouth + 1][];
            if (isCatMouth) {
                upper = base;
                lower = catLow;
            }
            float waveO = isCatMouth ? 0f : clamp(p.mouthWave());
            if (!isCatMouth)
            for (int i = 0; i <= segMouth; i++) {
                float k = 2 * (float) Math.sqrt(Math.max(0, ts[i] * (1 - ts[i])));
                // 對照使用者參考圖（Phosphor 張嘴）：上緣是小而淺的弧、下緣是較大的圓弧，兩邊嘴角圓順收起
                float kk = (float) Math.pow(k, 0.75);
                // SR2 大張嘴（Elated／Chomp）：上唇中間往下垂一點（兩側嘴角較高）；直立 O 嘴不垂
                float dip = 0.22f * H * clamp((w0 - 1.6f) / 1.2f) * (float) Math.pow(Math.sin(Math.PI * ts[i]), 3);
                upper[i] = roundO ? P(base[i][0], base[i][1] + 0.5f * H * k) : P(base[i][0], base[i][1] + 0.20f * H * kk - dip);
                lower[i] = roundO ? P(base[i][0], base[i][1] - 0.5f * H * k) : P(base[i][0], base[i][1] - 0.80f * H * kk);
                if (waveO > 0) {   // 餓：上下緣都起伏、左邊比較厚
                    double ph = 2 * Math.PI * ts[i];
                    upper[i] = P(upper[i][0], upper[i][1] + waveO * 0.035f * w * (float) Math.sin(2 * ph + 0.6) * k);
                    lower[i] = P(lower[i][0], lower[i][1] - waveO * H * 0.2f * (1 - ts[i]) * k + waveO * 0.03f * w * (float) Math.sin(3 * ph) * k);
                }
            }
            if (!isCatMouth && waveO > 0.5f) {
                // 餓：照使用者核可的設計稿（design_faces.py 的 HUNG 外形）——上緣兩個小鼓包像愛心、左邊較厚，
                // 下緣中間偏右垂一滴口水。設計稿座標：眼距 80 px＝eyeGap，y 向下為正
                float sc = p.eyeGap() / 80f * 1.05f;
                int n = HUNG_UP.length;
                float[][] hu = new float[n][], hl = new float[n][];
                for (int i = 0; i < n; i++) {
                    hu[i] = P(cx + HUNG_UP[i][0] * sc, cy - HUNG_UP[i][1] * sc);
                    hl[i] = P(cx + HUNG_LO[i][0] * sc, cy - HUNG_LO[i][1] * sc);
                }
                upper = hu; lower = hl;
                float[][] dr = new float[HUNG_DRIP_R.length][], dl = new float[HUNG_DRIP_L.length][];
                for (int i = 0; i < dr.length; i++) {
                    dr[i] = P(cx + HUNG_DRIP_R[i][0] * sc, cy - HUNG_DRIP_R[i][1] * sc);
                    dl[i] = P(cx + HUNG_DRIP_L[i][0] * sc, cy - HUNG_DRIP_L[i][1] * sc);
                }
                fillBetween(m, L_MOUTH, dr, dl, wallOf(pal.mouthIn), 1);   // 口水：外圈是內壁的亮紅
                float[][] ir = new float[dr.length][], il = new float[dl.length][];
                for (int i = 0; i < dr.length; i++) {   // 內芯：往中線收 40%、底端提高一點
                    float mx = (dr[i][0] + dl[i][0]) / 2, k = i == dr.length - 1 ? 0.75f : 0.6f;
                    ir[i] = P(mx + (dr[i][0] - mx) * 0.45f, dr[i][1] + (cy - dr[i][1]) * (1 - k) * 0.25f);
                    il[i] = P(mx + (dl[i][0] - mx) * 0.45f, dl[i][1] + (cy - dl[i][1]) * (1 - k) * 0.25f);
                }
                fillBetween(m, L_TONGUE, ir, il, pal.mouthIn, 1);
                emitRecessedMouth(m, upper, lower, pal.mouthIn, 12 * sc);
            } else
            emitRecessedMouth(m, upper, lower, pal.mouthIn, H);
            float tg = 0f;   // 使用者要求：嘴裡不畫舌頭
            if (tg > 0.01f) {
                int i0 = Math.round(segMouth * 0.2f), i1 = Math.round(segMouth * 0.8f), mid = segMouth / 2;
                float bottom = lower[mid][1] + p.lineW() * 0.4f;
                float height = tg * 0.5f * (upper[mid][1] - lower[mid][1]);
                float half = (lower[i1][0] - lower[i0][0]) / 2;
                float[][] tt = new float[i1 - i0 + 1][], tb = new float[i1 - i0 + 1][];
                for (int i = i0; i <= i1; i++) {
                    float x = lower[i][0], s = (x - lower[mid][0]) / half;
                    float y0 = lower[i][1] + p.lineW() * 0.4f;
                    float dome = bottom + height * (float) Math.sqrt(Math.max(0, 1 - s * s));
                    float yt = Math.min(dome, upper[i][1] - p.lineW() * 0.5f);
                    tb[i - i0] = P(x, y0);
                    tt[i - i0] = P(x, Math.max(y0, yt));
                }
                fillBetween(m, L_TONGUE, tt, tb, pal.tongue, 1);
            }
            float th = clamp(p.teeth());
            if (th > 0.01f)
                for (float tpar : new float[]{0.22f, 0.4f, 0.6f, 0.78f}) {
                    int i = Math.round(segMouth * tpar);
                    float x = upper[i][0], y = upper[i][1] - p.lineW() * 0.3f;
                    float d = upper[i][1] - lower[i][1], hw = 0.16f * th;
                    float[] a = P(x - hw, y), b = P(x + hw, y), tip = P(x, y - Math.min(0.5f * th, d * 0.4f));
                    m.tri(L_LINE, V(a, TOOTH, 1), V(b, TOOTH, 1), V(tip, TOOTH, 1));
                    feather(m, L_LINE, new float[][]{a, tip, b}, TOOTH, 1, FEATHER * 0.7f);
                }
        }
        // 像遊戲內一樣不描邊：張嘴時只有實心口腔，閉嘴的那條線本身就是嘴（張開時淡出）
        float lineA = 1f - clamp((op - 0.02f) / 0.10f);
        final boolean hyperSmirk = p.mouthWave() < HYPER_SMIRK * 0.5f && op <= 0.005f && p.feral() <= 0.05f && !noMouth;
        if (hyperSmirk) {
            smirk(m, cx, cy, p.lineW(), pal.line(), segMouth);
        } else if (hunterFeral && !hidePuddleClosedSmile && op <= 0.005f && p.feral() > 0.05f) {
            hunterSnarl(m, cx, cy, w, upper, p.lineW(), rim, smooth01(p.feral()));
        } else if (!hidePuddleClosedSmile && lineA > 0.01f) {
            stroke(m, L_LINE, upper, p.lineW(), rim, lineA);
        }

        // 虎斑（Tabby）與獵手（Hunter）臉頰兩側的貓咪鬍鬚（含對應 Largo）
        if (hasCatWhiskers) {
            float halfGap = p.eyeGap() * 0.5f;
            float wy = (p.eyeY() + cy) * 0.5f - 0.15f + p.lookY() * 0.15f;
            float wxOff = p.lookX() * 0.25f, wOut = (saberLayout ? 0.3f : 0.75f) * smooth01(p.feral());   // 野化：往外移，不疊在眼睛的暗框上；劍齒 Largo 移多了根部會掉進口吻邊的凹縫
            float wEnd = Math.min(wOut, Math.max(0f, 5.7f - halfGap - 2.35f)), wMid = (wOut + wEnd) / 2;   // 外端留在臉的範圍（±6）裡，不然尾端會被切齊
            wy -= 0.45f * smooth01(p.feral());
            float[] whiskerCol = (pal == Palette.HUNTER) ? pal.mouthRim : pal.ink;
            float wLine = p.lineW() * 0.85f;
            int wSeg = lod ? 4 : 7;
            for (int side = -1; side <= 1; side += 2) {
                // 上根鬍鬚（微向上弧）
                float[] u0 = P(wxOff + side * (halfGap + 0.55f + wOut), wy + 0.24f);
                float[] u1 = P(wxOff + side * (halfGap + 1.45f + wMid), wy + 0.46f);
                float[] u2 = P(wxOff + side * (halfGap + 2.35f + wEnd), wy + 0.52f);
                // 下根鬍鬚（微向下弧）
                float[] d0 = P(wxOff + side * (halfGap + 0.55f + wOut), wy - 0.18f);
                float[] d1 = P(wxOff + side * (halfGap + 1.45f + wMid), wy - 0.28f);
                float[] d2 = P(wxOff + side * (halfGap + 2.30f + wEnd), wy - 0.48f);
                float[][] upPts = new float[wSeg + 1][];
                float[][] dnPts = new float[wSeg + 1][];
                for (int i = 0; i <= wSeg; i++) {
                    float t = i / (float) wSeg;
                    upPts[i] = bez(u0, u1, u2, t);
                    dnPts[i] = bez(d0, d1, d2, t);
                }
                stroke(m, L_LINE, upPts, wLine, whiskerCol, 1);
                stroke(m, L_LINE, dnPts, wLine, whiskerCol, 1);
            }
        }

        // 眼睛：小圓點＋極小反光；野化時變成怒眉斜切的發光半月眼（煙霧暗框＋睫毛＋5 層同心光環）
        float eo = clamp(p.eyeOpen());
        for (int side = -1; side <= 1; side += 2) {
            // 沒有嘴的史萊姆餓了（SR2 Starving）：一眼睜、一眼 ^ 閉
            FaceParams pe = p;
            if (noMouth && clamp(p.mouthWave()) > 0.5f && side > 0) { float[] wa = p.arr(); wa[1] = 0f; wa[2] = 0.8f; pe = FaceParams.of(wa); }
            final boolean catEye = pal == Palette.HUNTER;
            Eye e = new Eye(pe, side, catEye);
            float fe = e.fe;
            float[] eyeInk = side < 0 ? (pal.eyeLeft != null ? pal.eyeLeft : pal.ink) : (pal.eyeRight != null ? pal.eyeRight : pal.ink);
            final float lens = pal == Palette.HYPER || p.mouthWave() < HYPER_SMIRK * 0.5f ? LENS_MIX * fe : 0f;   // 戴著 Hyper 墨鏡（hyperLayout；劍齒＋Hyper 只看得出臉色）
            float[] frame = behindLens(lerp3(eyeInk, pal.get(Palette.FRAME), fe), lens);
            float[][][] tb = lidded(e::x, e::top, e::bottom, e::lid, (fe > 0 || e.angry > 0) ? e.lidW : 0, side, segEye);
            // 沒有嘴的史萊姆（Puddle／Fire／Yolky）驚訝、害怕：深色瞳孔外一圈白眼（維基 Fire 害怕圖）
            // 從野化變過來時，等暗框快看不見了才漸漸出現
            final boolean whites = noMouth && fe < 0.05f && p.mouthAspect() >= 1.3f && p.blush() < 0.1f && eo > 0.5f;
            if (whites)
                ellipse(m, L_SMOKE, P(e.cx, e.cy), e.rx * 1.75f, e.ry * 1.55f, rgb(0xFFFFFF), 1f - fe / 0.05f, lod ? 12 : 20, FEATHER * 0.5f);
            float[][] top = tb[0], bot = tb[1];
            // 量子：黃色發光眼（整張臉由 SlimeBodyRenderer 用全亮光照畫，見 hasGlowEyes），外圈一圈柔和黃光；野化時照常用野化眼
            final boolean glowEyes = pal == Palette.QUANTUM && fe < 0.5f;
            final int eyeLayer = L_EYE;
            if (glowEyes && eo > 0.05f && !(e.angry > 0.5f && eo > 0.35f))
                ellipse(m, fe > 0.001f ? L_TONGUE : L_SMOKE, P(e.cx, e.cy), e.rx * 1.38f, Math.max(e.ry, e.rx * 0.35f) * 1.3f, QUANTUM_EYE_RIM, 0.95f, lod ? 12 : 20, FEATHER);
            final float fk = 0.55f + 0.45f * fe, fs = e.size;   // 暗框、睫毛從圓點大小長出來
            if (fe > 0.001f) {
                float[][] dark = hunterFeral ? HUNTER_DARK : FERAL_DARK;
                // 柔邊陰影放在暗框下面的另一層：同一層會和暗框搶深度，出現雜點、動起來會閃
                ellipse(m, L_BLUSH, P(e.cx + side * 0.45f * fs * fk, e.cy + 0.10f * fs), 0.66f * fs * fk, 0.70f * fs * fk,
                        pal.get(Palette.FRAME), 0.55f * fe * (1 - clamp(p.blush() * 4)), lod ? 12 : 20, 0.34f);
                float[][] pts = new float[dark.length][];
                for (int i = 0; i < pts.length; i++) pts[i] = feralPt(e, side, dark[i], fs * fk);
                // 遊戲會把同一層的面依遠近重排，疊在一起的會搶深度，出現碎點：有白眼圈時不畫暗框（那時還不到 5%）
                if (!whites) blob(m, L_SMOKE, feralPt(e, side, new float[]{0.1f, -0.12f}, fs * fk), pts, behindLens(pal.get(Palette.FRAME), lens), fe, fe, DARK_FEATHER);
            }
            if (e.angry > 0.5f && fe < 0.05f && eo > 0.35f) {   // 生氣：斜的短眉線（SR2 Angry 沒有眼珠）；外側高、內側低
                float ox = e.cx + side * 0.62f * p.eyeR() * 2, ix = e.cx - side * 0.55f * p.eyeR() * 2;
                float[][] dash = {P(ox, e.cy + 0.42f), P((ox + ix) / 2, e.cy + 0.12f), P(ix, e.cy - 0.18f)};
                stroke(m, eyeLayer, dash, p.lineW() * 1.55f, eyeInk, 1);
            } else {
            fillBetween(m, eyeLayer, top, bot, frame, 1);
            // Hunter 貓眼：直立的細長瞳孔（兩端尖的橄欖形）；閉眼、野化、生氣時不畫
            if (catEye && fe < 0.05f && e.close < 0.35f && eo > 0.3f) {
                float ph = e.ry * 0.88f, pw = e.rx * 0.30f;
                float y0 = e.cy - ph, y1 = e.cy + ph;
                if (e.angry > 0) y1 = Math.min(y1, e.lid(e.cx) - 0.05f);
                if (y1 - y0 > 0.12f) {
                    int n = lod ? 5 : 10;
                    float ym = (y0 + y1) / 2, hh = (y1 - y0) / 2;
                    float[][] pts = new float[2 * n][];
                    for (int i = 0; i < n; i++) {
                        float t = -1 + 2f * i / (n - 1), w2 = pw * (1 - t * t);
                        pts[i] = P(e.cx + w2, ym + hh * t);
                        pts[2 * n - 1 - i] = P(e.cx - w2, ym + hh * t);
                    }
                    blob(m, L_RING0, P(e.cx, ym), pts, HUNTER_PUPIL, 1f, 1f, FEATHER * 0.5f);
                }
            }
            }
            if (fe > 0.02f) {
                float la = clamp(fe / 0.3f);
                final float[][][] lashes = hunterFeral ? HUNTER_LASH : FERAL_LASH;
                for (float[][] L : lashes)
                    if (hunterFeral || !hasCatWhiskers || L != lashes[0])   // 有鬍鬚的（虎斑）外側睫毛會和鬍鬚打架，不畫
                    {
                        // 變化途中眼睛還是大圓點（或閉著的彎線）：睫毛從它的邊緣長出來，不疊在上面（同一層疊在一起會有雜點）
                        float out = 0.06f + 0.22f * (1 - fe), tall = e.ry * (1 - e.close) + (Math.abs(e.arc) * 0.6f * e.rx + e.hl) * e.close;
                        float rootX = L[0][0] * fs * fk / (e.aw + out), rootY = L[0][1] * fs * fk * FERAL_YK / (tall + out);
                        float ls = fs * fk * Math.max(1f, 1f / (float) Math.sqrt(rootX * rootX + rootY * rootY));
                        lash(m, L_EYE, feralPt(e, side, L[0], ls), lashPt(e, side, L, 1, ls, lens > 0), lashPt(e, side, L, 2, ls, lens > 0),
                                0.17f * fs, 0.03f, behindLens(pal.get(Palette.FRAME), lens), la, la * 0.35f, lod ? 4 : 8);
                    }
                float ga = smooth01(e.fr / 0.5f) * clamp((eo - 0.15f) / 0.35f);
                int q0 = m.quads.size();
                if (ga > 0 && hunterFeral) {
                    hunterEye(m, e, side, fs * e.fr, eo, pal, ga);
                } else if (ga > 0) {
                    int nr = lod ? 6 : SEG_RING;
                    for (int i = 0; i < RING_S.length; i++) {
                        float sg = RING_S[i] * e.fr, rrx = e.rx * sg, rry = e.ry * sg;
                        if (rrx < 1e-3f || rry < 1e-3f) continue;
                        float[][][] r = lidded(u -> e.cx + rrx * u,
                                               u -> e.cy + rry * (float) Math.sqrt(Math.max(0, 1 - u * u)),
                                               u -> e.cy - rry * (float) Math.sqrt(Math.max(0, 1 - u * u)),
                                               x -> e.lid(x) - RIM, e.lidW, side, nr);
                        fillBetween(m, L_RING0 + i, r[0], r[1], behindLens(pal.get(RING_C[i]), lens), ga, RING_FEATHER);
                    }
                }
                if (lens > 0 && hunterFeral)   // 獵手＋Hyper：杏仁眼也隔著鏡片
                    for (int i = q0; i < m.quads.size(); i++) { float[] q = m.quads.get(i); for (int v = 0; v < 4; v++) for (int c = 0; c < 3; c++) q[3 + v * 6 + c] += (LENS[c] - q[3 + v * 6 + c]) * lens; }
                sameWinding(m, q0);
            }
            // Boom 爆炸後（使用者附 SR2 圖「眼睛略有 @ 的樣子」）：glint ≥ 5 當旗標 → 深色眼睛上一條淺色螺旋，不畫亮點
            final boolean spiralEye = p.glint() >= 5f;
            if (spiralEye && eo > 0.5f && fe < 0.05f) {
                int ns = lod ? 16 : 30;
                float[][] sp = new float[ns][];
                for (int i = 0; i < ns; i++) {
                    float t = 0.10f + 0.90f * i / (ns - 1f);
                    double a = side * t * 2.25 * 2 * Math.PI;
                    sp[i] = P(e.cx + 0.80f * e.rx * t * (float) Math.cos(a), e.cy + 0.80f * e.ry * t * (float) Math.sin(a));
                }
                stroke(m, L_RING0, sp, p.lineW() * 0.55f, rgb(0xF4E6E0), 0.95f);
            }
            float r = !spiralEye && p.glint() > 0 && !(e.angry > 0.5f) ? (0.05f + 0.16f * clamp(p.glint())) * clamp((clamp(pe.eyeOpen()) - 0.5f) / 0.4f) * (1 - fe) : 0;
            if (catEye) r *= 1.5f;
            if (r > 0.005f)
                ellipse(m, L_GLINT, P(e.cx + 0.35f * e.rx, e.cy + 0.4f * e.ry), r, r, GLINT, 0.8f, lod ? 6 : 8, FEATHER * 0.5f);
        }
        return m.quads;
    }

    /** 野化形狀表上的點（x 往外眼角）→ 臉上的位置。 */
    static float[] feralPt(Eye e, int side, float[] p, float s) { return P(e.cx + side * p[0] * s, e.cy + p[1] * s * FERAL_YK); }

    /** 睫毛上的第 i 點；隔著鏡片時縮短，不伸到眼鏡外面。 */
    private static float[] lashPt(Eye e, int side, float[][] l, int i, float s, boolean behindLens) {
        float k = behindLens ? 0.55f : 1f;
        return feralPt(e, side, new float[]{l[0][0] + (l[i][0] - l[0][0]) * k, l[0][1] + (l[i][1] - l[0][1]) * k}, s);
    }

    /** 由粗到細、由濃到淡的一條睫毛。 */
    static void lash(Mesh m, int layer, float[] a, float[] b, float[] c, float w0, float w1, float[] col, float a0, float a1, int n) {
        float[] pl = null, pr = null, ol = null, or = null;
        float pa = 0;
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, al = a0 + (a1 - a0) * t, h = (w0 + (w1 - w0) * t) / 2;
            float[] c0 = bez(a, b, c, t), d0 = bez(a, b, c, Math.max(0, t - 0.02f)), d1 = bez(a, b, c, Math.min(1, t + 0.02f));
            float[] d = norm(d1[0] - d0[0], d1[1] - d0[1]);
            float f = h + 0.07f;
            float[] l = P(c0[0] - d[1] * h, c0[1] + d[0] * h), r = P(c0[0] + d[1] * h, c0[1] - d[0] * h);
            float[] lo = P(c0[0] - d[1] * f, c0[1] + d[0] * f), ro = P(c0[0] + d[1] * f, c0[1] - d[0] * f);
            if (i > 0) {
                m.quad(layer, V(pl, col, pa), V(l, col, al), V(r, col, al), V(pr, col, pa));
                m.quad(layer, V(ol, col, 0), V(lo, col, 0), V(l, col, al), V(pl, col, pa));
                m.quad(layer, V(pr, col, pa), V(r, col, al), V(ro, col, 0), V(or, col, 0));
            }
            pl = l; pr = r; ol = lo; or = ro; pa = al;
        }
    }

    /** 遊戲的打光會隨四邊形繞向翻轉法線：發光的眼睛兩邊用同一個繞向，才不會一隻亮、一隻灰。 */
    static void sameWinding(Mesh m, int from) {
        for (int k = from; k < m.quads.size(); k++) {
            float[] q = m.quads.get(k);
            float area = 0;
            for (int v = 0; v < 4; v++) { int a = 1 + v * 6, b = 1 + ((v + 1) % 4) * 6; area += q[a] * q[b + 1] - q[b] * q[a + 1]; }
            if (area >= 0) continue;
            for (int i = 0; i < 6; i++) {   // a b c d → d c b a（三角形的 c、d 同一點，仍是同一個三角形）
                float t = q[1 + i]; q[1 + i] = q[19 + i]; q[19 + i] = t;
                t = q[7 + i]; q[7 + i] = q[13 + i]; q[13 + i] = t;
            }
        }
    }

    /** 獵手的野化眼：紅色杏仁形、一圈直立的白環、中間一條紅瞳。 */
    static void hunterEye(Mesh m, Eye e, int side, float s, float open, Palette pal, float alpha) {
        int n = HUNTER_EYE.length;
        float[][] top = new float[n][], bot = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] h = HUNTER_EYE[i];
            top[i] = feralPt(e, side, new float[]{h[0], h[1] * open}, s);
            bot[i] = feralPt(e, side, new float[]{h[0], h[2] * open}, s);
        }
        fillBetween(m, L_RING0, top, bot, pal.get(Palette.RING), alpha, RING_FEATHER);
        for (int k = 0; k < 2; k++) {
            float hw = k == 0 ? SLIT_W : SLIT_IN, hh = k == 0 ? 1.04f : SLIT_IN_H, y0 = k == 0 ? 0 : 0.02f;
            int c = 9;
            float[][] t = new float[c][], b = new float[c][];
            for (int i = 0; i < c; i++) {
                float u = (float) -Math.cos(Math.PI * i / (c - 1)), x = hw * u, y = hh * (float) Math.sqrt(Math.max(0, 1 - u * u));
                float hi = Math.min(y0 + y, table(HUNTER_EYE, x, 1) - 0.01f), lo = Math.max(y0 - y, table(HUNTER_EYE, x, 2) + 0.01f);
                t[i] = feralPt(e, side, new float[]{x, Math.max(hi, lo) * open}, s);
                b[i] = feralPt(e, side, new float[]{x, lo * open}, s);
            }
            fillBetween(m, L_RING0 + 1 + k, t, b, pal.get(k == 0 ? Palette.PALE : Palette.RING), alpha, RING_FEATHER);
        }
    }

    /** 表格（第 0 欄 x 遞增）在 x 的線性內插。 */
    static float table(float[][] t, float x, int col) {
        for (int i = 1; i < t.length; i++)
            if (x <= t[i][0]) { float k = clamp((x - t[i - 1][0]) / (t[i][0] - t[i - 1][0])); return t[i - 1][col] + (t[i][col] - t[i - 1][col]) * k; }
        return t[t.length - 1][col];
    }

    /** 獵手的野化嘴：從平常的嘴線長成露牙的貓嘴。 */
    static void hunterSnarl(Mesh m, float cx, float cy, float w, float[][] line, float lineW, float[] col, float f) {
        int h = HUNTER_SNARL.length, n = 2 * h - 1;
        float s = w / 1.9f;
        float[][] top = new float[n][], bot = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] r = HUNTER_SNARL[Math.abs(i - (h - 1))];
            float x = cx + (i < h - 1 ? -1 : 1) * r[0] * s, k = i / (float) (n - 1) * (line.length - 1);
            int a = Math.min((int) k, line.length - 2);
            float[] l = P(line[a][0] + (line[a + 1][0] - line[a][0]) * (k - a), line[a][1] + (line[a + 1][1] - line[a][1]) * (k - a));
            top[i] = P(l[0] + (x - l[0]) * f, l[1] + lineW / 2 + (cy + r[1] * s - l[1] - lineW / 2) * f);
            bot[i] = P(l[0] + (x - l[0]) * f, l[1] - lineW / 2 + (cy + r[2] * s - l[1] + lineW / 2) * f);
        }
        fillBetween(m, L_LINE, top, bot, col, 1);
    }

    // 餓的嘴（設計稿 v3，使用者核可）：上緣／下緣取樣點（同樣的 x），單位＝設計稿像素，y 向下為正
    static final float[][] HUNG_UP = {{-19,-3},{-17,-9},{-11,-12},{-5,-11},{-1,-9},{3,-11},{9,-12},{15,-10},{19,-5}};
    static final float[][] HUNG_LO = {{-19,-3},{-17,4},{-11,7},{-5,8},{-1,8},{3,8},{9,8},{15,5.3f},{19,1}};
    // 口水：右緣、左緣（由上往下，最後一點相同＝尖端圓底）
    static final float[][] HUNG_DRIP_R = {{9,7},{8,13},{7,17},{5,19}};
    static final float[][] HUNG_DRIP_L = {{1,7},{2.5f,12},{3,17},{5,19}};

    static float[] wallOf(float[] in) { return new float[]{Math.min(1, in[0] * 1.6f + 0.04f), Math.min(1, in[1] * 1.6f + 0.06f), Math.min(1, in[2] * 1.6f + 0.06f)}; }

    /** 凹進去的嘴：L_MOUTH 填整個嘴的內壁色，L_TONGUE 疊嘴內（下緣往上收）＋上緣陰影漸層＋下緣中間微亮。 */
    static void emitRecessedMouth(Mesh m, float[][] upper, float[][] lower, float[] in, float H) {
        int n = upper.length;
        float[] wall = wallOf(in), deep = new float[]{in[0] * 0.66f, in[1] * 0.6f, in[2] * 0.66f};
        float[] glow = new float[]{Math.min(1, in[0] * 1.22f), Math.min(1, in[1] * 1.3f + 0.01f), Math.min(1, in[2] * 1.3f + 0.01f)};
        fillBetween(m, L_MOUTH, upper, lower, wall, 1);
        float d = Math.max(0.07f, Math.min(0.32f, WALL_K * H));
        float[][] lo = new float[n][], mid = new float[n][];
        for (int i = 0; i < n; i++) {
            float yl = Math.min(lower[i][1] + d, upper[i][1]);
            lo[i] = P(lower[i][0], yl);
            mid[i] = P(upper[i][0], upper[i][1] + (yl - upper[i][1]) * DEEP_K);
        }
        for (int i = 0; i < n - 1; i++) {   // 上段：上緣最暗 → 嘴內色
            m.quad(L_TONGUE, V(upper[i], deep, 1), V(upper[i + 1], deep, 1), V(mid[i + 1], in, 1), V(mid[i], in, 1));
        }
        for (int i = 0; i < n - 1; i++) {   // 下段：嘴內色 → 下緣中間微亮
            float c0 = (float) Math.sin(Math.PI * i / (n - 1)), c1 = (float) Math.sin(Math.PI * (i + 1) / (n - 1));
            m.quad(L_TONGUE, V(mid[i], in, 1), V(mid[i + 1], in, 1), V(lo[i + 1], lerp3(in, glow, c1 * c1), 1), V(lo[i], lerp3(in, glow, c0 * c0), 1));
        }
    }

    static final class Eye {
        final float size, close, fe, fl, fr, rx, ry, aw, cx, cy, arc, hl, lidW;
        float lidD, angry;
        final float lidK;
        final int side;
        final boolean cat;
        Eye(FaceParams p, int side) { this(p, side, false); }
        Eye(FaceParams p, int side, boolean cat) {
            this.cat = cat;
            float op = clamp(p.eyeOpen()), c = clamp((0.6f - op) / 0.6f);
            close = c * c * (3 - 2 * c);
            fe = smooth01(p.feral());
            this.side = side;
            fl = smooth01(p.feral() / 0.6f);
            // 野化和別的表情之間：發光眼不跟著另一個表情的大眼睛（驚訝）放大，不然中間會跳一下
            final float er = p.eyeR() + (Math.min(p.eyeR(), Expr.FERAL.params.eyeR() * 1.08f) - p.eyeR()) * fl;
            size = er / Expr.FERAL.params.eyeR();
            rx = er * (1 + (FERAL_RX - 1) * fe) * (cat ? 1 + (CAT_RX - 1) * (1 - fe) : 1);
            float ry0 = er * (1.15f + (FERAL_RY - 1.15f) * fe);
            ry = ry0 * op;
            aw = rx * (1 + 0.7f * close);
            cx = side * p.eyeGap() / 2 + p.lookX() * 0.4f;
            cy = p.eyeY() + p.lookY() * 0.4f;
            arc = clamp1(p.eyeArc()); hl = p.lineW() / 2;
            float d0 = ry0 + 2 * rx + 0.2f;
            lidK = LID_K + (FERAL_LID_K - LID_K) * fe;
            fr = smooth01((p.feral() - 0.15f) / 0.85f);
            lidD = d0 + (LID_D * fe * ry0 - d0) * fl;
            lidW = 1 - close;
            // 生氣（嘴角下垂、非野化）：眼睛上緣斜切，沒有嘴的史萊姆也看得出情緒
            angry = clamp((-p.mouthCurve() - 0.3f) / 0.3f) * (1 - fe);
            if (angry > 0) {
                float fa = Math.max(fl, 0.8f * angry);
                lidD = d0 + (LID_D * fe * ry0 - d0) * fa;
            }
        }
        float x(float u) { return cx + aw * u; }
        float lid(float x) { return cy + lidD + lidK * side * (x - cx); }
        float[] band(float u) {
            float e = (float) Math.sqrt(Math.max(0, 1 - u * u));
            float mid = cy + arc * 0.8f * rx * ((1 - u * u) - 0.5f);
            return new float[]{e, mid, hl * (0.45f + 0.55f * (float) Math.sqrt(e))};
        }
        /** 貓眼：上下緣用不同次方（上緣平、下緣圓、兩端尖），外眼角上揚；閉眼時照常收成弧線。 */
        float catShape(float u, float pw) { return (float) Math.pow(Math.max(0, 1 - u * u), pw); }
        float catTilt(float u) { return cat ? CAT_TILT * side * u * rx * (1 - close) * (1 - fe) : 0; }
        float top(float u) { float[] b = band(u); float t = cy + ry * (cat ? catShape(u, CAT_TOP_POW) * 1.08f : b[0]) + catTilt(u); return t + (b[1] + b[2] - t) * close; }
        float bottom(float u) { float[] b = band(u); float v = cy - ry * (cat ? catShape(u, CAT_BOT_POW) : b[0]) + catTilt(u); return v + (b[1] - b[2] - v) * close; }
    }

    interface Fn { float f(float v); }

    static float[][][] lidded(Fn x, Fn top, Fn bot, Fn lid, float w, int side, int n) {
        Fn teff = u -> { float t = top.f(u); return t + (Math.min(t, lid.f(x.f(u))) - t) * w; };
        Fn D = v -> teff.f(side * v) - bot.f(side * v);
        float vIn = -1;
        if (D.f(-1) < 0 && D.f(0) > 0) {
            float lo = -1, hi = 0;
            for (int i = 0; i < BISECT; i++) { float mid = (lo + hi) / 2; if (D.f(mid) > 0) hi = mid; else lo = mid; }
            vIn = hi;
        }
        float[] vs = new float[n + 1];
        for (int i = 0; i <= n; i++) vs[i] = vIn + (1 - vIn) * (1 - (float) Math.cos(Math.PI * i / n)) / 2;
        vs[0] = vIn; vs[n] = 1;
        if (w > 0) {
            Fn K = v -> lid.f(x.f(side * v)) - top.f(side * v);
            float[] orig = vs.clone(), ks = new float[n + 1];
            for (int i = 0; i <= n; i++) ks[i] = K.f(orig[i]);
            for (int i = 1; i <= n; i++) {
                if ((ks[i - 1] < 0) != (ks[i] < 0)) {
                    float lo = orig[i - 1], hi = orig[i];
                    for (int it = 0; it < BISECT; it++) {
                        float mid = (lo + hi) / 2;
                        if ((K.f(mid) < 0) == (ks[i - 1] < 0)) lo = mid; else hi = mid;
                    }
                    float vk = (lo + hi) / 2;
                    int j = vk - orig[i - 1] < orig[i] - vk ? i - 1 : i;
                    if (j > 0 && j < n) vs[j] = vk;
                }
            }
        }
        float[][] T = new float[n + 1][], B = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float u = side * vs[i], xx = x.f(u), b = bot.f(u);
            T[i] = P(xx, Math.max(b, teff.f(u)));
            B[i] = P(xx, b);
        }
        return new float[][][]{T, B};
    }

    // ---- 基本形狀 ----------------------------------------------------------------
    static float[] bez(float[] p0, float[] p1, float[] p2, float t) {
        float u = 1 - t;
        return P(u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0], u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1]);
    }

    static void ellipse(Mesh m, int layer, float[] c, float rx, float ry, float[] col, float alpha, int seg, float fw) {
        if (alpha <= 0 || rx <= 1e-4f || ry <= 1e-4f) return;
        float[][] pts = new float[seg][];
        for (int i = 0; i < seg; i++) {
            double t = 2 * Math.PI * i / seg;
            pts[i] = P(c[0] + rx * Math.cos(t), c[1] + ry * Math.sin(t));
        }
        for (int i = 0; i < seg; i++) m.tri(layer, V(c, col, alpha), V(pts[i], col, alpha), V(pts[(i + 1) % seg], col, alpha));
        feather(m, layer, pts, col, alpha, fw);
    }

    static void blob(Mesh m, int layer, float[] c, float[][] pts, float[] col, float aC, float aE, float fw) {
        if (aC <= 0 && aE <= 0) return;
        int n = pts.length;
        for (int i = 0; i < n; i++) m.tri(layer, V(c, col, aC), V(pts[i], col, aE), V(pts[(i + 1) % n], col, aE));
        feather(m, layer, pts, col, aE, fw);
    }

    static void softDisc(Mesh m, int layer, float[] c, float rx, float ry, float[] col, float alpha, int rings, int seg) {
        if (alpha <= 0) return;
        Fn aOf = r -> { float t = clamp((r - 0.3f) / 0.7f); return alpha * (1 - t * t * (3 - 2 * t)); };
        float r1 = 1f / rings;
        for (int i = 0; i < seg; i++)
            m.tri(layer, V(c, col, aOf.f(0)), V(discPt(c, rx, ry, r1, i, seg), col, aOf.f(r1)),
                  V(discPt(c, rx, ry, r1, i + 1, seg), col, aOf.f(r1)));
        for (int k = 1; k < rings; k++) {
            float ra = (float) k / rings, rb = (float) (k + 1) / rings;
            for (int i = 0; i < seg; i++)
                m.quad(layer, V(discPt(c, rx, ry, ra, i, seg), col, aOf.f(ra)), V(discPt(c, rx, ry, rb, i, seg), col, aOf.f(rb)),
                       V(discPt(c, rx, ry, rb, i + 1, seg), col, aOf.f(rb)), V(discPt(c, rx, ry, ra, i + 1, seg), col, aOf.f(ra)));
        }
    }

    static float[] discPt(float[] c, float rx, float ry, float r, int i, int seg) {
        double a = 2 * Math.PI * i / seg;
        return P(c[0] + rx * r * Math.cos(a), c[1] + ry * r * Math.sin(a));
    }

    static void stroke(Mesh m, int layer, float[][] pts, float width, float[] col, float alpha) {
        int n = pts.length;
        if (alpha <= 0 || n < 2) return;
        float h = width / 2;
        float[][] L = new float[n][], R = new float[n][], nrm = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = pts[Math.max(i - 1, 0)], b = pts[Math.min(i + 1, n - 1)];
            float[] t = norm(b[0] - a[0], b[1] - a[1]);
            nrm[i] = P(-t[1], t[0]);
            L[i] = P(pts[i][0] + nrm[i][0] * h, pts[i][1] + nrm[i][1] * h);
            R[i] = P(pts[i][0] - nrm[i][0] * h, pts[i][1] - nrm[i][1] * h);
        }
        for (int i = 0; i < n - 1; i++) m.quad(layer, V(L[i], col, alpha), V(L[i + 1], col, alpha), V(R[i + 1], col, alpha), V(R[i], col, alpha));
        float[][] end = cap(m, layer, pts[n - 1], nrm[n - 1], h, -1, col, alpha);
        float[][] start = cap(m, layer, pts[0], nrm[0], h, +1, col, alpha);
        List<float[]> outline = new ArrayList<>();
        for (float[] v : L) outline.add(v);
        for (int k = 1; k < SEG_CAP; k++) outline.add(end[k]);
        for (int i = n - 1; i >= 0; i--) outline.add(R[i]);
        for (int k = SEG_CAP - 1; k >= 1; k--) outline.add(start[k]);
        feather(m, layer, outline.toArray(new float[0][]), col, alpha, FEATHER);
    }

    static float[][] cap(Mesh m, int layer, float[] c, float[] n, float h, int sign, float[] col, float alpha) {
        double a0 = Math.atan2(n[1], n[0]);
        float[][] arc = new float[SEG_CAP + 1][];
        for (int k = 0; k <= SEG_CAP; k++) {
            double t = a0 + sign * Math.PI * k / SEG_CAP;
            arc[k] = P(c[0] + h * Math.cos(t), c[1] + h * Math.sin(t));
        }
        for (int k = 0; k < SEG_CAP; k++) m.tri(layer, V(c, col, alpha), V(arc[k], col, alpha), V(arc[k + 1], col, alpha));
        return arc;
    }

    static void fillBetween(Mesh m, int layer, float[][] top, float[][] bot, float[] col, float alpha) {
        fillBetween(m, layer, top, bot, col, alpha, FEATHER);
    }

    static void fillBetween(Mesh m, int layer, float[][] top, float[][] bot, float[] col, float alpha, float fw) {
        if (alpha <= 0) return;
        int n = top.length;
        for (int i = 0; i < n - 1; i++) m.quad(layer, V(top[i], col, alpha), V(top[i + 1], col, alpha), V(bot[i + 1], col, alpha), V(bot[i], col, alpha));
        float[][] outline = new float[2 * n][];
        for (int i = 0; i < n; i++) { outline[i] = top[i]; outline[2 * n - 1 - i] = bot[i]; }
        feather(m, layer, outline, col, alpha, fw);
    }

    static void feather(Mesh m, int layer, float[][] o, float[] col, float alpha, float fw) {
        int n = o.length;
        if (n < 3 || alpha <= 0) return;
        float area = 0;
        for (int i = 0; i < n; i++) { float[] a = o[i], b = o[(i + 1) % n]; area += a[0] * b[1] - b[0] * a[1]; }
        float sgn = area > 0 ? 1 : -1;
        float[][] outer = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] p = o[i];
            int j = Math.floorMod(i - 1, n); while (j != i && d2(o[j], p) < 1e-10f) j = Math.floorMod(j - 1, n);
            int k = (i + 1) % n;             while (k != i && d2(o[k], p) < 1e-10f) k = (k + 1) % n;
            float[] e1 = norm(p[0] - o[j][0], p[1] - o[j][1]), e2 = norm(o[k][0] - p[0], o[k][1] - p[1]);
            float[] nm = norm(e1[1] * sgn + e2[1] * sgn, -e1[0] * sgn - e2[0] * sgn);
            float miter = 1 / Math.max(0.5f, nm[0] * e2[1] * sgn - nm[1] * e2[0] * sgn);
            outer[i] = P(p[0] + nm[0] * fw * miter, p[1] + nm[1] * fw * miter);
        }
        for (int i = 0; i < n; i++) {
            int i2 = (i + 1) % n;
            m.quad(layer, V(o[i], col, alpha), V(o[i2], col, alpha), V(outer[i2], col, 0), V(outer[i], col, 0));
        }
    }

    static float d2(float[] a, float[] b) { float dx = a[0] - b[0], dy = a[1] - b[1]; return dx * dx + dy * dy; }
    static float[] norm(float x, float y) { float l = (float) Math.hypot(x, y); return l > 1e-12f ? P(x / l, y / l) : P(0, 0); }
}
