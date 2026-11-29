// ============================================================================
// ⚠ 草稿（SKETCH）— 沒有在 Minecraft 裡編譯過。Minecraft 26.x、Mojang 映射、GeckoLib 5。
//   方法名稱（RenderTypes / VertexConsumer / GeoRenderLayer 的簽名、render state
//   的寫法）請依實際版本調整。幾何部分（build / Eye / stroke / feather …）
//   與 ../work/face.py 一行對一行（已用替身類別編譯並比對頂點輸出），改數值時
//   兩邊一起改，再跑 face_previews.py 看圖。
// ============================================================================
package mcslime.client.face;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 參數化向量臉（規格 §2.6）：SR2 風格的小黑點眼睛＋偏右的偷笑小嘴，興奮時張成 O；
 * {@code feral} 讓小黑點連續變成野化的發光半月眼（怒眉眼瞼斜切、同心光環、煙霧暗框、睫毛），
 * {@code shade} 把臉的中下方壓暗，{@code mouthWave} 讓嘴線變成波浪「~」。
 *
 * <h2>接在哪裡</h2>
 * <ul>
 *   <li><b>伺服器</b>：史萊姆實體多一個 {@code SynchedEntityData}，只同步表情 id：
 *   <pre>
 *   static final EntityDataAccessor&lt;Byte&gt; DATA_EXPRESSION =
 *       SynchedEntityData.defineId(PinkSlime.class, EntityDataSerializers.BYTE);
 *   protected void defineSynchedData(SynchedEntityData.Builder b) {
 *       super.defineSynchedData(b); b.define(DATA_EXPRESSION, (byte) Expr.NEUTRAL.ordinal()); }
 *   // AI／飢餓／餵食時：entity.getEntityData().set(DATA_EXPRESSION, (byte) Expr.EXCITED.ordinal());
 *   </pre></li>
 *   <li><b>用戶端</b>：每個實體一份 {@link State}（實體的 client-only 欄位或 WeakHashMap）。
 *   renderer 的 {@code extractRenderState} 呼叫 {@code state.update(Expr.values()[id])}，
 *   把結果存進 render state。</li>
 *   <li><b>畫</b>：在史萊姆 renderer 加一個 {@code GeoRenderLayer}（{@code SlimeFaceLayer}），
 *   在 {@code shell} 骨骼的矩陣下（跳躍形變、縮放都已套用）呼叫 {@link #render}；用可變形身體（§2.6A、SlimeBodyMesh.java）時改傳 {@code Surface}，臉直接貼在變形後的正面，順序在外殼之後、光暈之前。
 *   26.x 的 submit 管線：{@code collector.submitCustomGeometry(poseStack, RENDER_TYPE, (pose, vc) -> ...)}。</li>
 * </ul>
 */
public final class SlimeFace {
    private SlimeFace() {}

    // ---- 常數（= face.py）----------------------------------------------------
    static final float FEATHER = 0.08f, BLUSH_FEATHER = 0.4f;
    static final float FACE_Z = 0.02f, LAYER_DZ = 0.002f;   // translucent 依距離排序 → 每層再往前一點，不能共面
    static final int SEG_EYE = 12, SEG_MOUTH = 16, SEG_CAP = 6;
    static final float[] INK = rgb(0x1A0A10), MOUTH_IN = rgb(0x5A0F24), MOUTH_RIM = rgb(0x3A0818),
                         TONGUE = rgb(0xFF5E8E), GLINT = rgb(0xFFFFFF), TOOTH = rgb(0xFFF3F6), BLUSH = rgb(0xFF8FB8);

    // 野化（§2.6.1 的 feral／shade）：小黑點連續變成怒眉眼瞼斜切的發光半月眼
    static final float FERAL_RX = 1.6f, FERAL_RY = 1.35f;     // 發光眼橢圓 = eyeR × 這兩個（小黑點是 1 × 1.15）
    static final float LID_K = 0.9f;                          // 眼瞼斜率：往外眼角每模型像素升 0.9（「\ /」怒眉）
    static final float LID_D = 0.0f;                          // 完全野化時眼瞼在眼睛中心上方多少（× ry）
    static final float RIM = 0.06f;                           // 沿眼瞼留下的暗框寬（光環比眼瞼再低這麼多）
    static final float FOCUS_IN = 0.3f, FOCUS_DOWN = 0.22f;   // 光環中心：往內眼角 0.3 rx、眼瞼下 0.22 ry
    static final float[] RING_S = {0.88f, 0.7f, 0.6f, 0.38f, 0.26f};   // 光環（外 → 內）對光環中心的縮放
    static final int[] RING_C = {Palette.PALE, Palette.RING, Palette.CORE, Palette.RING2, Palette.CORE};
    static final int SEG_RING = 10;
    static final float SMOKE_RX = 1.1f, SMOKE_RY = 0.85f, SMOKE_DX = 0.35f, SMOKE_DY = 0.18f;
    static final float WISP = 0.8f, WISP_W = 0.2f, WISP_ANG = (float) (2 * Math.PI * 5 / 28);   // 煙霧尖端 = 第 5 個取樣點
    static final float SMOKE_A = 0.95f, SMOKE_EDGE_A = 0.5f, SMOKE_FEATHER = 0.3f;
    static final int SEG_SMOKE = 28;
    static final float LASH_W = 0.06f;
    // 睫毛：起點（× rx 往外、× ry 往上；NaN = 從內眼角尖端開始）、貝茲控制點與終點的位移（模型像素）
    static final float[][][] LASHES = {
        {{0.9f, -0.4f}, {0.35f, -0.1f}, {0.6f, -0.02f}},
        {{-1.0f, Float.NaN}, {-0.25f, -0.05f}, {-0.45f, -0.02f}}};
    static final float SHADE_X = 0, SHADE_Y = -1.3f, SHADE_RX = 5.6f, SHADE_RY = 5.0f, SHADE_A = 0.62f;
    static final int SHADE_RINGS = 6, SEG_SHADE = 32;         // 切細：大四邊形才會貼著彎曲的正面
    static final float WAVE_A = 0.09f;                        // mouthWave 的波浪振幅 × 嘴寬
    static final int BISECT = 30;

    static final int L_SHADE = 0, L_BLUSH = 1, L_MOUTH = 2, L_TONGUE = 3, L_LINE = 4, L_SMOKE = 5, L_EYE = 6;
    static final int L_RING0 = 7, L_GLINT = L_RING0 + 5;      // 每個光環一層（巢狀，順序要固定）
    /** 全亮（FULL_BRIGHT）的層：野化光環與反光點，晚上也會亮。 */
    static boolean emissive(int layer) { return layer >= L_RING0 && layer <= L_GLINT; }

    /**
     * 野化配色：以粉紅史萊姆為準（references/sr2_feral.png），其他物種把整組顏色的色相轉
     * 「物種主色色相 − 粉紅主色色相」，飽和度與明度不變 → 每種史萊姆都是暗框＋白熱核心，光環帶自己的色調。
     */
    public static final class Palette {
        static final int FRAME = 0, CORE = 1, PALE = 2, RING = 3, RING2 = 4, MOUTH = 5, SHADE = 6;
        static final int PINK_BODY = 0xFF2F78;
        static final int[] PINK = {0x1A0610, 0xFFF3F6, 0xFFB8C8, 0xE8203C, 0xB0102A, 0x6A081C, 0x3A0418};
        public static final Palette PINK_FERAL = forBody(PINK_BODY);
        final float[][] c = new float[PINK.length][];
        float[] get(int k) { return c[k]; }

        public static Palette forBody(int bodyRgb) {
            Palette p = new Palette();
            double dh = hsv(bodyRgb)[0] - hsv(PINK_BODY)[0];
            for (int k = 0; k < PINK.length; k++) {
                if (dh == 0) { p.c[k] = rgb(PINK[k]); continue; }
                double[] h = hsv(PINK[k]);
                p.c[k] = hsvToRgb(h[0] + dh, h[1], h[2]);
            }
            return p;
        }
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

    /** 1×1 白色貼圖（examples/face_white.png）；顏色全部放在頂點色。 */
    static final Identifier WHITE = Identifier.fromNamespaceAndPath("mcslime", "textures/entity/slime/face_white.png");
    // static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(WHITE);   // 舊版：RenderType.entityTranslucent

    // ---- 參數（§2.6.1）--------------------------------------------------------
    public record FaceParams(float eyeR, float eyeOpen, float eyeArc, float eyeGap, float eyeY, float glint,
                             float lookX, float lookY, float mouthX, float mouthY, float mouthW, float mouthCurve,
                             float mouthTilt, float mouthOpen, float tongue, float teeth, float blush, float lineW,
                             float feral, float shade, float mouthWave) {
        static final int N = 21, EYE_OPEN = 1;

        float[] arr() { return new float[]{eyeR, eyeOpen, eyeArc, eyeGap, eyeY, glint, lookX, lookY, mouthX, mouthY,
                                           mouthW, mouthCurve, mouthTilt, mouthOpen, tongue, teeth, blush, lineW,
                                           feral, shade, mouthWave}; }
        static FaceParams of(float[] a) { return new FaceParams(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8],
                                                                a[9], a[10], a[11], a[12], a[13], a[14], a[15], a[16], a[17],
                                                                a[18], a[19], a[20]); }
        public FaceParams lerp(FaceParams o, float t) {
            float[] a = arr(), b = o.arr();
            for (int i = 0; i < N; i++) a[i] += (b[i] - a[i]) * t;
            return of(a);
        }
        public FaceParams withEyeOpen(float v) { float[] a = arr(); a[EYE_OPEN] = v; return of(a); }
        /** 混合表情：Σ wᵢ·pᵢ / Σ wᵢ（例如飢餓 0.6 ＋ 驚訝 0.4）。 */
        public static FaceParams blend(float[] w, FaceParams... p) {
            float[] out = new float[N]; float tot = 0;
            for (int k = 0; k < p.length; k++) { float[] a = p[k].arr(); tot += w[k]; for (int i = 0; i < N; i++) out[i] += w[k] * a[i]; }
            for (int i = 0; i < N; i++) out[i] /= tot;
            return of(out);
        }
    }

    /** 表情預設值（= face.py PRESETS = 規格 §2.6.2）。順序就是同步用的 id，只能往後加。 */
    public enum Expr {
        //                       eyeR  open  arc   gap   eyeY glint lookX lookY mX    mY    mW    curve tilt  open  tongue teeth blush lineW  feral shade wave
        NEUTRAL  (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.4f, 0.6f, 0.35f, 0,   0,    0, 0,    0.22f, 0,    0,    0)),
        HAPPY    (new FaceParams(0.5f, 0.15f,0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.8f, 0.9f, 0.4f,  0,   0,    0, 0,    0.22f, 0,    0,    0)),
        EXCITED  (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    0,    -0.6f, 3.2f, 0.6f, 0.35f, 0.9f,0.6f, 0, 0,    0.22f, 0,    0,    0)),
        HUNGRY   (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0,  -0.5f, 0.4f, -0.6f, 1.8f, 0.6f, 0.35f, 0.35f,0.8f,0, 0,    0.22f, 0,    0,    0)),
        FEEDING  (new FaceParams(0.5f, 0.2f, 0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    0,    -0.6f, 3.8f, 0.6f, 0.35f, 1.0f,0.4f, 0, 0,    0.22f, 0,    0,    0)),
        SURPRISED(new FaceParams(0.6f, 1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    0.2f, -0.6f, 1.3f, 0.6f, 0.35f, 0.9f,0,    0, 0,    0.22f, 0,    0,    0)),
        SHY      (new FaceParams(0.5f, 1,    0,    5.6f, 0.8f, 0.3f, 0.6f,-0.3f, 1.3f, -0.6f, 1.0f, 0.5f, 0.35f, 0,   0,    0, 0.8f, 0.22f, 0,    0,    0)),
        AGITATED (new FaceParams(0.45f,1,    0,    5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.6f,-0.6f,-0.3f,  0,   0,    0, 0,    0.22f, 0,    0,    0)),
        SLEEPING (new FaceParams(0.5f, 0,   -0.8f, 5.6f, 0.8f, 0.3f, 0,   0,    1.3f, -0.6f, 1.0f, 0.2f, 0.35f, 0,   0,    0, 0,    0.22f, 0,    0,    0)),
        // 野化 = references/sr2_feral.png：發光半月眼＋煙霧暗框、偏左的細波浪撇嘴、臉中下方壓暗
        FERAL    (new FaceParams(0.5f, 1,    0,    6.0f, 0.9f, 0,    0,   0,   -0.3f, -0.9f, 2.1f,-0.25f,-0.35f,0,   0,    0, 0,    0.2f,  1,    0.85f,0.7f));
        public final FaceParams params;
        Expr(FaceParams p) { this.params = p; }
    }

    // ---- 用戶端每個實體的狀態（= face.py FaceAnimator）-----------------------------
    public static final class State {
        static final float BLINK_TICKS = 4;
        FaceParams current = Expr.NEUTRAL.params;
        float blinkT = -1, nextBlink = 3;     // blinkT 單位 tick，nextBlink 單位秒
        long lastNanos = -1;
        final java.util.Random rng = new java.util.Random();

        /** 每一幀呼叫一次。回傳要畫的參數（已疊上眨眼）。 */
        public FaceParams update(Expr target) {
            long now = System.nanoTime();
            float dt = lastNanos < 0 ? 0 : Math.min((now - lastNanos) / 1e9f, 0.25f);
            lastNanos = now;
            current = current.lerp(target.params, 1 - (float) Math.exp(-12 * dt));   // 約 0.25 秒走完 95%
            if (blinkT >= 0) { blinkT += dt * 20; if (blinkT >= BLINK_TICKS) blinkT = -1; }
            else if ((nextBlink -= dt) <= 0) { blinkT = 0; nextBlink = 2.5f + rng.nextFloat() * 3.5f; }
            // §2.6.3 的小動作可在這裡疊加：lookX/Y 跟著最近的玩家、壓扁時 eyeGap 與 mouthW +8%
            float f = blinkT < 0 ? 1 : 0.5f + 0.5f * (float) Math.cos(2 * Math.PI * blinkT / BLINK_TICKS); // 1→0→1
            return current.withEyeOpen(current.eyeOpen() * f);
        }
    }

    // ---- 畫 ---------------------------------------------------------------------
    /** 臉空間 → 模型空間（模型像素、Blockbench 座標：正面朝 −Z、原點在底面中心）。dz = 往前的距離。 */
    @FunctionalInterface
    public interface Surface { void map(float fx, float fy, float dz, float[] out); }

    /** 平的外殼正面（舊的硬方塊，§2.6A.4 的退路）。 */
    public static final Surface FLAT = (fx, fy, dz, out) -> { out[0] = -fx; out[1] = 6 + fy; out[2] = -6 - dz; };

    /**
     * poseStack 在 shell 骨骼的空間（單位 = 方塊；模型像素 /16），外殼正面朝 −Z。
     * 臉空間：原點 = 外殼正面中心、x = 觀看者的右邊、y 向上、單位 = 模型像素。
     * 進遊戲如果看到臉左右相反（嘴跑到左邊），把 FLAT 的 out[0] 改成 +fx。
     */
    public static void render(PoseStack poseStack, VertexConsumer vc, int light, FaceParams p, double distSq) {
        render(poseStack, vc, light, p, distSq, FLAT);
    }

    /**
     * 可變形身體（§2.6A）用這個：surface 把臉的每個頂點貼到變形後的外殼正面上，例如
     * {@code (fx, fy, dz, out) -> SlimeBodyMesh.facePoint(fx, fy, dz, shellParams, out)}；
     * 臉因此跟著正面中心點移動、跟著鼓起的表面彎曲，壓扁時一起變寬。
     */
    public static void render(PoseStack poseStack, VertexConsumer vc, int light, FaceParams p, double distSq,
                              Surface surface) {
        render(poseStack, vc, light, p, distSq, surface, Palette.PINK_FERAL);
    }

    /** pal = {@code Palette.forBody(物種主色)}：野化光環帶物種自己的色調。 */
    public static void render(PoseStack poseStack, VertexConsumer vc, int light, FaceParams p, double distSq,
                              Surface surface, Palette pal) {
        List<float[]> quads = build(p, distSq > 24 * 24, pal);   // 24 格外用簡化版
        poseStack.pushPose();
        poseStack.scale(1 / 16f, 1 / 16f, 1 / 16f);       // 模型像素 → 方塊
        PoseStack.Pose pose = poseStack.last();
        float[] m = new float[3];
        for (float[] q : quads) {                         // q = {layer, 4 × (x, y, r, g, b, a)}
            int layer = (int) q[0];
            float z = FACE_Z + layer * LAYER_DZ;
            boolean glint = emissive(layer);              // 反光點與野化光環：全亮、法線朝上 → 晚上也會亮
            for (int v = 0; v < 4; v++) {
                int o = 1 + v * 6;
                surface.map(q[o], q[o + 1], z, m);
                vc.addVertex(pose, m[0], m[1], m[2])
                  .setColor(q[o + 2], q[o + 3], q[o + 4], q[o + 5])
                  .setUv(0.5f, 0.5f)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(glint ? LightTexture.FULL_BRIGHT : light)
                  .setNormal(pose, 0, glint ? 1 : 0, glint ? 0 : -1);
            }
        }
        poseStack.popPose();
    }

    // ---- 幾何（= face.py build_face）-----------------------------------------
    static final class Mesh {
        final List<float[]> quads = new ArrayList<>();
        void quad(int layer, float[] a, float[] b, float[] c, float[] d) {
            float[] q = new float[25]; q[0] = layer;
            System.arraycopy(a, 0, q, 1, 6); System.arraycopy(b, 0, q, 7, 6);
            System.arraycopy(c, 0, q, 13, 6); System.arraycopy(d, 0, q, 19, 6);
            quads.add(q);
        }
        void tri(int layer, float[] a, float[] b, float[] c) { quad(layer, a, b, c, c); }  // QUADS 模式：三角形 = 退化四邊形
    }

    static float[] rgb(int c) { return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f}; }
    static float[] V(float[] p, float[] col, float a) { return new float[]{p[0], p[1], col[0], col[1], col[2], a}; }
    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float smooth01(float t) { t = clamp(t); return t * t * (3 - 2 * t); }
    static float clamp1(float v) { return Math.max(-1, Math.min(1, v)); }
    static float[] P(double x, double y) { return new float[]{(float) x, (float) y}; }
    static float[] lerp3(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }

    public static List<float[]> build(FaceParams p, boolean lod) { return build(p, lod, Palette.PINK_FERAL); }

    public static List<float[]> build(FaceParams p, boolean lod, Palette pal) {
        Mesh m = new Mesh();
        int segEye = lod ? 6 : SEG_EYE, segMouth = lod ? 6 : SEG_MOUTH;

        // 壓暗：臉中下方一大片柔和的深酒紅（野化）
        if (p.shade() > 0.005f)
            softDisc(m, L_SHADE, P(SHADE_X, SHADE_Y), SHADE_RX, SHADE_RY, pal.get(Palette.SHADE), SHADE_A * clamp(p.shade()),
                     lod ? 3 : SHADE_RINGS, lod ? 16 : SEG_SHADE);

        // 腮紅（只有害羞）
        if (p.blush() > 0.01f)
            for (int s = -1; s <= 1; s += 2)
                ellipse(m, L_BLUSH, P(s * (p.eyeGap() / 2 + 0.2f), p.eyeY() - 0.85f), 0.75f, 0.32f,
                        BLUSH, clamp(p.blush()) * 0.6f, lod ? 12 : 20, BLUSH_FEATHER);

        // 嘴：偷笑的小弧線，連續張成 O
        float w = p.mouthW(), op = clamp(p.mouthOpen());
        float cx = p.mouthX() + p.lookX() * 0.2f, cy = p.mouthY() + p.lookY() * 0.15f;
        float curve = clamp1(p.mouthCurve()) * (1 - 0.75f * op);   // O 是圓的，張嘴時弧度與歪斜收掉
        float tilt = clamp1(p.mouthTilt()) * (1 - 0.75f * op);
        float sag = 0.3f * w * curve;
        float[] P0 = P(cx - w / 2, cy + sag / 2 - tilt * w * 0.15f);   // tilt > 0：右嘴角較高
        float[] P2 = P(cx + w / 2, cy + sag / 2 + tilt * w * 0.15f);
        float[] P1 = P(cx, cy - sag * 1.5f);
        float[] ts = new float[segMouth + 1];
        float[][] base = new float[segMouth + 1][];
        for (int i = 0; i <= segMouth; i++) {
            ts[i] = (1 - (float) Math.cos(Math.PI * i / segMouth)) / 2;   // 嘴角處較密
            base[i] = bez(P0, P1, P2, ts[i]);
        }
        float wave = clamp(p.mouthWave()) * WAVE_A * w * (1 - 0.75f * op);    // 野化的「~」波浪
        if (wave > 0)
            for (int i = 0; i <= segMouth; i++) base[i] = P(base[i][0], base[i][1] + wave * Math.sin(2 * Math.PI * ts[i]));
        float[] rim = lerp3(lerp3(INK, pal.get(Palette.MOUTH), clamp(p.feral())), MOUTH_RIM, clamp(op / 0.3f));
        float[][] upper = base;
        if (op > 0.005f) {
            float H = 0.85f * w * op;                                  // O 的高度約寬度的 0.85
            float[][] lower = new float[segMouth + 1][];
            upper = new float[segMouth + 1][];
            for (int i = 0; i <= segMouth; i++) {
                float k = 2 * (float) Math.sqrt(Math.max(0, ts[i] * (1 - ts[i])));   // 橢圓輪廓：圓角
                upper[i] = P(base[i][0], base[i][1] + 0.42f * H * k);
                lower[i] = P(base[i][0], base[i][1] - 0.58f * H * k);
            }
            fillBetween(m, L_MOUTH, upper, lower, MOUTH_IN, 1);
            float tg = clamp(p.tongue());
            if (tg > 0.01f) {                                          // 舌頭：底部亮粉紅圓頂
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
                fillBetween(m, L_TONGUE, tt, tb, TONGUE, 1);
            }
            float th = clamp(p.teeth());
            if (th > 0.01f)                                            // 野化：上緣 4 顆小尖牙
                for (float tpar : new float[]{0.22f, 0.4f, 0.6f, 0.78f}) {
                    int i = Math.round(segMouth * tpar);
                    float x = upper[i][0], y = upper[i][1] - p.lineW() * 0.3f;
                    float d = upper[i][1] - lower[i][1], hw = 0.16f * th;
                    float[] a = P(x - hw, y), b = P(x + hw, y), tip = P(x, y - Math.min(0.5f * th, d * 0.4f));
                    m.tri(L_LINE, V(a, TOOTH, 1), V(b, TOOTH, 1), V(tip, TOOTH, 1));
                    feather(m, L_LINE, new float[][]{a, tip, b}, TOOTH, 1, FEATHER * 0.7f);
                }
            stroke(m, L_LINE, lower, p.lineW(), rim, clamp(op / 0.1f));
        }
        stroke(m, L_LINE, upper, p.lineW(), rim, 1);

        // 眼睛：小黑點＋極小反光；野化時變成怒眉斜切的發光半月眼
        float eo = clamp(p.eyeOpen());
        for (int side = -1; side <= 1; side += 2) {
            Eye e = new Eye(p, side);
            float fe = e.fe;
            float[] frame = lerp3(INK, pal.get(Palette.FRAME), fe);
            float[][][] tb = lidded(e::x, e::top, e::bottom, e::lid, fe > 0 ? e.lidW : 0, side, segEye);
            float[][] top = tb[0], bot = tb[1];
            if (fe > 0.001f) {                                         // 煙霧暗框：從小黑點長出來，外眼角上方有尖尖的一縷
                float ry0 = p.eyeR() * 1.15f;
                float[] sc = P(e.cx + side * SMOKE_DX * e.rx * fe, e.cy + SMOKE_DY * fe);
                float Rx = e.rx + (SMOKE_RX - e.rx) * fe, Ry = ry0 + (SMOKE_RY - ry0) * fe;
                int ns = lod ? 14 : SEG_SMOKE;
                float[][] pts = new float[ns][];
                for (int i = 0; i < ns; i++) {
                    double a = 2 * Math.PI * i / ns;
                    double d = ((a - WISP_ANG + Math.PI) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI) - Math.PI;
                    double k = 1 + WISP * fe * Math.exp(-Math.abs(d) / WISP_W);
                    pts[i] = P(sc[0] + side * Rx * Math.cos(a) * k, sc[1] + Ry * Math.sin(a) * k);
                }
                blob(m, L_SMOKE, sc, pts, pal.get(Palette.FRAME), SMOKE_A * fe, SMOKE_EDGE_A * fe, SMOKE_FEATHER);
            }
            fillBetween(m, L_EYE, top, bot, frame, 1);
            if (fe > 0.02f) {
                float la = 0.8f * clamp(fe / 0.3f);                    // 往兩側伸出的細睫毛
                int nl = lod ? 3 : 5;
                for (float[][] L : LASHES) {
                    float[] s0 = Float.isNaN(L[0][1]) ? top[0] : P(e.cx + side * L[0][0] * e.rx, e.cy + L[0][1] * e.ry);
                    float[] q1 = P(s0[0] + side * L[1][0] * fe, s0[1] + L[1][1] * fe);
                    float[] q2 = P(s0[0] + side * L[2][0] * fe, s0[1] + L[2][1] * fe);
                    float[][] lp = new float[nl + 1][];
                    for (int j = 0; j <= nl; j++) lp[j] = bez(s0, q1, q2, (float) j / nl);
                    stroke(m, L_EYE, lp, LASH_W, pal.get(Palette.FRAME), la);
                }
                float ga = smooth01(e.fr / 0.5f) * clamp((eo - 0.15f) / 0.35f);   // 同心光環（巢狀橢圓，對眼瞼內下方的中心縮放）
                if (ga > 0) {
                    float ox = e.cx - side * FOCUS_IN * e.rx;
                    float oy = e.cy + (LID_D - FOCUS_DOWN) * e.ry - LID_K * FOCUS_IN * e.rx * eo;
                    int nr = lod ? 5 : SEG_RING;
                    for (int i = 0; i < RING_S.length; i++) {
                        float sg = RING_S[i] * e.fr;
                        float rcx = ox + (e.cx - ox) * sg, rcy = oy + (e.cy - oy) * sg, rrx = e.rx * sg, rry = e.ry * sg;
                        if (rrx < 1e-3f || rry < 1e-3f) continue;
                        float[][][] r = lidded(u -> rcx + rrx * u,
                                               u -> rcy + rry * (float) Math.sqrt(Math.max(0, 1 - u * u)),
                                               u -> rcy - rry * (float) Math.sqrt(Math.max(0, 1 - u * u)),
                                               x -> e.lid(x) - RIM, e.lidW, side, nr);
                        fillBetween(m, L_RING0 + i, r[0], r[1], pal.get(RING_C[i]), ga);
                    }
                }
            }
            float r = p.glint() > 0 ? (0.04f + 0.08f * clamp(p.glint())) * clamp((eo - 0.5f) / 0.4f) * (1 - fe) : 0;
            if (r > 0.005f)
                ellipse(m, L_GLINT, P(e.cx + 0.35f * e.rx, e.cy + 0.4f * e.ry), r, r, GLINT, 0.8f, lod ? 6 : 8, FEATHER * 0.5f);
        }
        return m.quads;
    }

    /**
     * 小圓點，閉眼時「連續」壓成一條短弧帶（不是淡入淡出）。區域 = u∈[-1,1] 上 top(u)～bottom(u)。
     * feral > 0：圓點長成大一點的橢圓，怒眉眼瞼 lid(x) 從上方斜切下來（內眼角低、外眼角高）；feral 0 時眼瞼遠在圓點上方，沒有作用。
     */
    static final class Eye {
        final float close, fe, fl, fr, rx, ry, aw, cx, cy, arc, hl, lidD, lidW;
        final int side;
        Eye(FaceParams p, int side) {
            float op = clamp(p.eyeOpen()), c = clamp((0.6f - op) / 0.6f);
            close = c * c * (3 - 2 * c);
            fe = smooth01(p.feral());
            this.side = side;
            rx = p.eyeR() * (1 + (FERAL_RX - 1) * fe);
            float ry0 = p.eyeR() * (1.15f + (FERAL_RY - 1.15f) * fe);  // 略為直立的圓點 ...
            ry = ry0 * op;                                           // ... 眨眼時壓扁
            aw = rx * (1 + 0.7f * close);                            // 閉眼的弧比圓點寬一點
            cx = side * p.eyeGap() / 2 + p.lookX() * 0.4f;
            cy = p.eyeY() + p.lookY() * 0.4f;
            arc = clamp1(p.eyeArc()); hl = p.lineW() / 2;
            float d0 = ry0 + 2 * rx + 0.2f;                          // 在圓點與閉眼弧的上方，碰不到
            fl = smooth01(p.feral() / 0.6f);                         // 眼瞼先降下來 ...
            fr = smooth01((p.feral() - 0.15f) / 0.85f);              // ... 光環再長出來
            lidD = d0 + (LID_D * ry0 - d0) * fl;
            lidW = 1 - close;                                        // 閉著的眼睛不切
        }
        float x(float u) { return cx + aw * u; }
        float lid(float x) { return cy + lidD + LID_K * side * (x - cx); }
        float[] band(float u) {                                     // {e, 弧中心, 半寬}
            float e = (float) Math.sqrt(Math.max(0, 1 - u * u));
            float mid = cy + arc * 0.8f * rx * ((1 - u * u) - 0.5f); // arc > 0：「^」，< 0：「‿」
            return new float[]{e, mid, hl * (0.45f + 0.55f * (float) Math.sqrt(e))};
        }
        float top(float u) { float[] b = band(u); float t = cy + ry * b[0]; return t + (b[1] + b[2] - t) * close; }
        float bottom(float u) { float[] b = band(u); float v = cy - ry * b[0]; return v + (b[1] - b[2] - v) * close; }
    }

    interface Fn { float f(float v); }

    /**
     * top(u)～bot(u) 之間的區域，被直線 lid(x) 從上方切掉（權重 w，0 = 不切）。回傳 {上緣點, 下緣點}。
     * 取樣 v∈[vIn, 1]、u = side·v（v = 1 是外眼角）：vIn 是眼瞼碰到下緣的地方（尖尖的內眼角，二分法求），
     * 最靠近「眼瞼與上緣交點」的取樣點移到交點上，外眼角上方的角才會是尖的。
     */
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
        vs[0] = vIn; vs[n] = 1;                                     // 端點要精確（外端尖點必須是重複點）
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

    /** 扇形橢圓＋羽化。 */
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

    /** 扇形，中心不透明度 aC、輪廓 aE（徑向漸層），外面再羽化到 0（煙霧）。 */
    static void blob(Mesh m, int layer, float[] c, float[][] pts, float[] col, float aC, float aE, float fw) {
        if (aC <= 0 && aE <= 0) return;
        int n = pts.length;
        for (int i = 0; i < n; i++) m.tri(layer, V(c, col, aC), V(pts[i], col, aE), V(pts[(i + 1) % n], col, aE));
        feather(m, layer, pts, col, aE, fw);
    }

    /** 大片柔邊橢圓：不透明度 alpha·(1 − smoothstep(0.3, 1, r))，切成 rings 圈（切細才會貼著彎曲的正面）。 */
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

    /** 有寬度的折線：三角帶＋兩端半圓蓋＋羽化。 */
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
        float[][] end = cap(m, layer, pts[n - 1], nrm[n - 1], h, -1, col, alpha);   // L[n-1] → R[n-1]
        float[][] start = cap(m, layer, pts[0], nrm[0], h, +1, col, alpha);         // L[0] → R[0]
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

    /** 兩條同參數取樣的折線之間填滿（眼睛、O 嘴、舌頭）。 */
    static void fillBetween(Mesh m, int layer, float[][] top, float[][] bot, float[] col, float alpha) {
        if (alpha <= 0) return;
        int n = top.length;
        for (int i = 0; i < n - 1; i++) m.quad(layer, V(top[i], col, alpha), V(top[i + 1], col, alpha), V(bot[i + 1], col, alpha), V(bot[i], col, alpha));
        float[][] outline = new float[2 * n][];
        for (int i = 0; i < n; i++) { outline[i] = top[i]; outline[2 * n - 1 - i] = bot[i]; }
        feather(m, layer, outline, col, alpha, FEATHER);
    }

    /** 羽化邊：輪廓外一圈，內緣 = alpha、外緣 = 0。重複的點（帶狀形狀的尖端）會被跳過。 */
    static void feather(Mesh m, int layer, float[][] o, float[] col, float alpha, float fw) {
        int n = o.length;
        if (n < 3 || alpha <= 0) return;
        float area = 0;
        for (int i = 0; i < n; i++) { float[] a = o[i], b = o[(i + 1) % n]; area += a[0] * b[1] - b[0] * a[1]; }
        float sgn = area > 0 ? 1 : -1;                 // 逆時針 → 外法線 = (dy, −dx)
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
