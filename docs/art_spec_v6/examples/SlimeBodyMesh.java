// ============================================================================
// ⚠ 草稿（SKETCH）— 沒有在 Minecraft 裡編譯過。Minecraft 26.x、Mojang 映射。
//   只用替身類別（PoseStack / VertexConsumer / LightTexture / OverlayTexture /
//   Identifier）做過 javac 檢查，並把 deform() 的輸出和 ../work/body_mesh.py
//   比對過（同一組參數，誤差 < 1e-4 模型像素）。RenderType／submit 管線、
//   render state 的寫法請依實際版本調整（見下面「接在哪裡」）。
//   幾何函式（buildBase / roundPoint / deform / normals / facePoint …）
//   與 body_mesh.py 一一對應：改數值時兩邊一起改，再跑 body_previews.py 看圖。
// ============================================================================
package mcslime.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * 受重力往下擠壓的果凍身體（規格 §2.6A）：程式產生、每一幀變形的圓角立方網格，取代
 * {@code pink_slime.geo.json} 裡 {@code core}／{@code shell}／{@code halo} 三根骨骼的靜態方塊。
 * 貼圖完全不變（{@code pink_slime.png}、{@code pink_slime_halo.png}，64×64，同一套 UV 配置）。
 *
 * <h2>接在哪裡</h2>
 * <ol>
 *   <li><b>Renderer</b>：自訂 {@code EntityRenderer<PinkSlime, PinkSlimeRenderState>}（不用 GeckoLib 的
 *   方塊模型，或者在 GeckoLib renderer 裡把三根骨骼設為隱藏，改由一個 {@code GeoRenderLayer} 呼叫這裡）。
 *   <pre>
 *   // extractRenderState（每幀，用戶端）
 *   BodyAnim anim = entity.bodyAnim();                  // 實體上的 client-only 欄位
 *   anim.update(deltaSeconds, entity.onGround());       // 偵測離地／落地 → 彈簧
 *   state.shell = anim.shell(); state.core = anim.core(); state.squash = anim.squash01();
 *   // submit（26.x 的 submit 管線；舊版是 render(..., MultiBufferSource buffers, ...)）
 *   poseStack.pushPose();
 *   poseStack.mulPose(Axis.YP.rotationDegrees(180f - state.bodyRot)); // 模型正面（−Z）朝實體前方
 *   poseStack.scale(1 / 16f, 1 / 16f, 1 / 16f);                        // 模型像素 → 方塊；不鏡射
 *   Frame f = Frame.compute(state.shell, state.core, cache);           // 變形＋法線（每幀一次）
 *   collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(TEX),
 *       (pose, vc) -&gt; emitCore(pose, vc, f, state.lightCoords, overlay));
 *   collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX),
 *       (pose, vc) -&gt; emitShell(pose, vc, f, state.lightCoords, overlay));
 *   collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(WHITE),
 *       (pose, vc) -&gt; emitSheen(pose, vc, f, state.lightCoords));     // 光澤＋地面反光
 *   SlimeFace.render(poseStack, faceVc, light, faceParams, distSq,      // 臉貼在變形後的正面
 *       (fx, fy, dz, out) -&gt; facePoint(fx, fy, dz, state.shell, out));
 *   if (night || radiant)
 *       collector.submitCustomGeometry(poseStack, RenderTypes.eyes(HALO),
 *           (pose, vc) -&gt; emitHalo(pose, vc, f, toCamX, toCamY, toCamZ, glow));
 *   poseStack.popPose();
 *   </pre>
 *   舊版（1.21.1 以前）：{@code RenderType.entityCutoutNoCull(TEX)} 等，用 {@code buffers.getBuffer(...)}。</li>
 *   <li><b>外殼用 entityTranslucent（不剔除）</b>：從外面看得到背面，果凍才有厚度；Minecraft 會依距離排序四邊形，
 *   所以 384 個四邊形一次送出即可。效能不夠時改 {@code entityTranslucentCull}（只畫正面，看起來比較薄）。</li>
 *   <li><b>跳躍、落地怎麼驅動彈簧</b>：只在用戶端，看 {@code onGround()} 的變化 —
 *   {@code true → false} 呼叫 {@link BodyAnim#takeoff()}、{@code false → true} 呼叫 {@link BodyAnim#land()}。
 *   起跳前 3 tick 的蓄力（{@link BodyAnim#anticipate()}）用戶端猜不到：伺服器的 MoveControl 在
 *   {@code jumpDelay == 3} 時 {@code level().broadcastEntityEvent(this, EVENT_ANTICIPATE)}，
 *   用戶端在 {@code handleEntityEvent(byte)} 收到就呼叫 anticipate()。沒做也可以，只是少了蓄力壓扁。</li>
 *   <li><b>光暈的視線方向</b>：{@code toCam} 是「從實體指向攝影機」的單位向量，轉到模型空間
 *   （世界向量繞 Y 轉 {@code -(180 - bodyRot)}）。光暈只在輪廓附近亮（{@link #haloRim}）。</li>
 *   <li><b>沒辦法用程式網格時</b>（例如必須全部走 GeckoLib 骨骼）：退回 {@code pink_slime.geo.json} 的硬方塊，
 *   照規格 §2.6A.4 加「裙邊」盒子與 scale 動畫。</li>
 * </ol>
 */
public final class SlimeBodyMesh {
    private SlimeBodyMesh() {}

    static final Identifier TEX = Identifier.fromNamespaceAndPath("mcslime", "textures/entity/slime/pink_slime.png");
    static final Identifier HALO = Identifier.fromNamespaceAndPath("mcslime", "textures/entity/slime/pink_slime_halo.png");
    static final Identifier WHITE = Identifier.fromNamespaceAndPath("mcslime", "textures/entity/slime/face_white.png");

    // ---- 常數（= body_mesh.py）------------------------------------------------
    static final float BODY_H = 12f;                       // h = y / BODY_H（外殼與內核共用同一個果凍場）
    static final float[] GRID_SHELL = {0, 1, 2.5f, 4, 6, 8, 9.5f, 11, 12};   // 每面 8 格，外圈 1 px 自成一格
    static final float[] GRID_CORE = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    static final float[] RADII_SHELL = {3.5f, 5.0f, 2.5f}; // 側、頂、底：圓頂、貼地處收得緊
    static final float[] RADII_CORE = {3.0f, 3.5f, 2.0f};

    static final float SAG0 = 0.18f, SAG_K = 1.2f;         // 水平 × (1 + sag·SAG_K·(1 − smoothstep(h)))
    static final float FOOT_H = 0.08f, FOOT_W = 0.04f, FOOT_PRESS = 0.6f;
    static final float DOME_H = 0.65f, DOME_IN = 0.07f, DOME_UP = 0.9f;
    static final float VOL = 0.5f;
    static final float BREATH_AMP = 0.03f, BREATH_T = 2.4f;
    static final float WOB_AMP = 0.02f, WOB_W = 3f, WOB_K = 0.6f;
    static final float ANTIC_SAG = 0.15f, AIR_SAG = -0.12f, AIR_STRETCH = 0.12f, LAND_SAG = 0.30f, LAND_STRETCH = -0.20f;
    static final float SPRING_K = 180f, SPRING_C = 14f, SUB = 1 / 120f;
    static final int CORE_LAG_TICKS = 2;
    static final float CORE_AMP = 0.6f, CORE_TOP_GAP = 1.5f, CORE_SIDE_GAP = 1.5f;
    static final float FACE_WIDEN = 0.08f, HALO_OUT = 0.5f;
    static final float SHEEN_A = 0.6f, BOUNCE_A = 0.45f;
    static final float[] SHEEN_DIR = norm(0.3f, 1f, -0.55f);
    static final float[] SHEEN_RGB = {0xFF / 255f, 0xE0 / 255f, 0xEC / 255f};   // SL hl
    static final float[] BOUNCE_RGB = {0xFF / 255f, 0xA6 / 255f, 0xC6 / 255f};  // SL l2

    // 貼圖配置（= build_assets.py），順序 north, south, east, west, up, down
    static final int[][] SHELL_FRAME = {{0, 0}, {12, 0}, {24, 0}, {36, 0}, {48, 0}, {0, 24}};
    static final int[][] SHELL_FULL = {{1, 13}, {13, 13}, {25, 13}, {37, 13}, {49, 13}, {13, 25}};
    static final int[][] CORE_FRAME = {{0, 40}, {8, 40}, {16, 40}, {24, 40}, {32, 40}, {40, 40}};
    static final int[][] CORE_FULL = {{1, 49}, {9, 49}, {17, 49}, {25, 49}, {33, 49}, {41, 49}};

    // ---- 1. 基礎網格（快取一次）------------------------------------------------
    /** 未變形的網格：焊接後的頂點 p₀、每個四邊形的 4 個頂點編號（TL, BL, BR, TR，從外面看逆時針）與 UV（texel）。 */
    public static final class Base {
        final boolean shell;
        final float[] pos;      // V × 3
        final int[] quads;      // Q × 4
        final float[] uv;       // Q × 8（texel；送出時 /64）
        final byte[] dir;       // Q
        Base(boolean shell, float[] pos, int[] quads, float[] uv, byte[] dir) {
            this.shell = shell; this.pos = pos; this.quads = quads; this.uv = uv; this.dir = dir;
        }
        int vertexCount() { return pos.length / 3; }
        int quadCount() { return quads.length / 4; }
    }

    public static final Base SHELL = buildBase(true);
    public static final Base CORE = buildBase(false);

    /** 立方表面上的點 → 圓角立方（橢圓倒角；側、頂、底三種半徑）。= body_mesh.round_point */
    static void roundPoint(float px, float py, float pz, float[] lo, float[] hi, float[] r, float[] out) {
        float rs = r[0], rt = r[1], rb = r[2];
        float cx = clamp(px, lo[0] + rs, hi[0] - rs), cy = clamp(py, lo[1] + rb, hi[1] - rt), cz = clamp(pz, lo[2] + rs, hi[2] - rs);
        float dx = px - cx, dy = py - cy, dz = pz - cz;
        float ry = dy > 0 ? rt : rb;
        float ex = dx / rs, ey = dy / ry, ez = dz / rs;
        float n = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (n < 1e-9f) { out[0] = px; out[1] = py; out[2] = pz; return; }
        out[0] = cx + ex / n * rs; out[1] = cy + ey / n * ry; out[2] = cz + ez / n * rs;
    }

    /** = geo_render.face_frame：(P00, Pu, Pv) = 貼圖左上、右上、左下角（從外面看）。 */
    static float[][] faceFrame(int d, float[] lo, float[] hi) {
        float x0 = lo[0], y0 = lo[1], z0 = lo[2], x1 = hi[0], y1 = hi[1], z1 = hi[2];
        return switch (d) {
            case 0 -> new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x1, y0, z0}};   // north
            case 1 -> new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x0, y0, z1}};   // south
            case 2 -> new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z1}};   // east
            case 3 -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z0}};   // west
            case 4 -> new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x0, y1, z1}};   // up
            default -> new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x0, y0, z0}};  // down
        };
    }

    static Base buildBase(boolean shell) {
        float[] lo = shell ? new float[]{-6, 0, -6} : new float[]{-4, 1, -4};
        float[] hi = shell ? new float[]{6, 12, 6} : new float[]{4, 9, 4};
        float[] G = shell ? GRID_SHELL : GRID_CORE;
        float[] R = shell ? RADII_SHELL : RADII_CORE;
        int n = shell ? 12 : 8;
        int[][] frame = shell ? SHELL_FRAME : CORE_FRAME, full = shell ? SHELL_FULL : CORE_FULL;
        Map<String, Integer> keys = new HashMap<>();
        float[] pos = new float[6 * 81 * 3];
        int[] vcount = {0};
        int[] quads = new int[6 * 64 * 4];
        float[] uv = new float[6 * 64 * 8];
        byte[] dir = new byte[6 * 64];
        float[] tmp = new float[3];
        int q = 0;
        for (int d = 0; d < 6; d++) {
            float[][] f = faceFrame(d, lo, hi);
            int[][] idx = new int[9][9];
            for (int i = 0; i < 9; i++)
                for (int j = 0; j < 9; j++) {
                    float a = G[i] / n, b = G[j] / n;
                    float px = f[0][0] + a * (f[1][0] - f[0][0]) + b * (f[2][0] - f[0][0]);
                    float py = f[0][1] + a * (f[1][1] - f[0][1]) + b * (f[2][1] - f[0][1]);
                    float pz = f[0][2] + a * (f[1][2] - f[0][2]) + b * (f[2][2] - f[0][2]);
                    String k = Math.round(px * 1e4) + "," + Math.round(py * 1e4) + "," + Math.round(pz * 1e4);
                    Integer id = keys.get(k);
                    if (id == null) {                       // 焊接：相鄰兩面共用稜線上的頂點，法線才連續
                        id = vcount[0]++;
                        keys.put(k, id);
                        roundPoint(px, py, pz, lo, hi, R, tmp);
                        System.arraycopy(tmp, 0, pos, id * 3, 3);
                    }
                    idx[i][j] = id;
                }
            int fu = frame[d][0], fv = frame[d][1], cu = full[d][0], cv = full[d][1];
            for (int i = 0; i < 8; i++)
                for (int j = 0; j < 8; j++) {
                    boolean ringC = i == 0 || i == 7, ringR = j == 0 || j == 7;
                    float[][] ab = {{G[i], G[j]}, {G[i], G[j + 1]}, {G[i + 1], G[j + 1]}, {G[i + 1], G[j]}};
                    for (int v = 0; v < 4; v++) {
                        float u0, v0;
                        if (ringC && ringR) {               // 舊方塊的倒角角落沒有 texel → 取同一列相鄰的外圈 texel（單色）
                            u0 = fu + (i == 0 ? 1 : n - 2) + 0.5f; v0 = fv + G[j] + 0.5f;
                        } else if (ringC || ringR) {        // FRAME 區（12×12／8×8 的外圈）
                            u0 = fu + ab[v][0]; v0 = fv + ab[v][1];
                        } else {                            // FULL 區（10×10／6×6）
                            u0 = cu + ab[v][0] - 1; v0 = cv + ab[v][1] - 1;
                        }
                        uv[q * 8 + v * 2] = u0; uv[q * 8 + v * 2 + 1] = v0;
                    }
                    quads[q * 4] = idx[i][j]; quads[q * 4 + 1] = idx[i][j + 1];
                    quads[q * 4 + 2] = idx[i + 1][j + 1]; quads[q * 4 + 3] = idx[i + 1][j];
                    dir[q] = (byte) d;
                    q++;
                }
        }
        float[] p = new float[vcount[0] * 3];
        System.arraycopy(pos, 0, p, 0, p.length);
        return new Base(shell, p, quads, uv, dir);   // 外殼、內核各 386 個頂點、384 個四邊形
    }

    // ---- 2. 變形（§2.6A.2）----------------------------------------------------
    /** sag 已含呼吸與壓扁；stretch：高度 ×(1 + stretch)；ground：1 貼地、0 在空中；t：秒（晃動波）。 */
    public record Params(float sag, float stretch, float ground, float t, float wobble) {
        public static final Params REST = new Params(SAG0, 0, 1, 0, WOB_AMP);
    }

    static float sagProfile(float h) { return 1 - h * h * (3 - 2 * h); }   // 1 − smoothstep(h)

    /** = body_mesh.deform。in/out 都是 V×3（可以是同一個陣列以外的兩個陣列）。 */
    public static void deform(float[] p0, Params bp, float[] out) {
        float hm = (1 + bp.stretch()) / (1 + VOL * bp.sag());
        float vol = 1 / (float) Math.sqrt(1 + Math.max(bp.stretch(), 0));   // 壓扁時的變寬已經由 sag 給了
        for (int i = 0; i < p0.length; i += 3) {
            float x = p0[i], y = p0[i + 1], z = p0[i + 2];
            float h = clamp(y / BODY_H, 0, 1);
            float s = 1 + bp.sag() * sagProfile(h) * SAG_K;                 // 1. 重力下垂：底部外鼓
            float foot = (1 - smoothstep(0, FOOT_H * 2, h)) * bp.ground();  // 2. 貼地：壓平、再寬 4%
            s *= 1 + FOOT_W * foot;
            float wd = smoothstep(DOME_H, 1, h);                            // 3. 頂部圓頂
            s *= 1 - DOME_IN * wd;
            float rr = clamp((x * x + z * z) / 36f, 0, 1);
            float lift = DOME_UP * wd * (1 - rr);
            s *= 1 + bp.wobble() * (float) Math.sin(bp.t() * WOB_W + y * WOB_K);   // 5. 晃動
            s *= vol;                                                       // 4. 保持體積
            out[i] = x * s;
            out[i + 1] = (y * (1 - FOOT_PRESS * foot) + lift) * hm;
            out[i + 2] = z * s;
        }
    }

    /** 內核不可以穿出外殼：太高／太寬時把內核壓回去（= body_mesh.contain_core）。 */
    static void containCore(float[] cpos, float[] spos) {
        float st = -1e9f, ct = -1e9f, sr = 0, cr = 0;
        for (int i = 0; i < spos.length; i += 3) { st = Math.max(st, spos[i + 1]); sr = Math.max(sr, (float) Math.hypot(spos[i], spos[i + 2])); }
        for (int i = 0; i < cpos.length; i += 3) { ct = Math.max(ct, cpos[i + 1]); cr = Math.max(cr, (float) Math.hypot(cpos[i], cpos[i + 2])); }
        float ky = ct > st - CORE_TOP_GAP ? (st - CORE_TOP_GAP) / ct : 1;
        float kr = cr > sr - CORE_SIDE_GAP ? (sr - CORE_SIDE_GAP) / cr : 1;
        for (int i = 0; i < cpos.length; i += 3) { cpos[i] *= kr; cpos[i + 1] *= ky; cpos[i + 2] *= kr; }
    }

    /** 變形後重算法線：每個四邊形的面法線（面積加權）累加到焊接後的頂點。 */
    static void normals(float[] pos, int[] quads, float[] out) {
        java.util.Arrays.fill(out, 0);
        for (int q = 0; q < quads.length; q += 4) {
            int a = quads[q] * 3, b = quads[q + 1] * 3, c = quads[q + 2] * 3, d = quads[q + 3] * 3;
            float ux = pos[b] - pos[d], uy = pos[b + 1] - pos[d + 1], uz = pos[b + 2] - pos[d + 2];   // BL − TR
            float vx = pos[c] - pos[a], vy = pos[c + 1] - pos[a + 1], vz = pos[c + 2] - pos[a + 2];   // BR − TL
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            for (int k = 0; k < 4; k++) { int o = quads[q + k] * 3; out[o] += nx; out[o + 1] += ny; out[o + 2] += nz; }
        }
        for (int i = 0; i < out.length; i += 3) {
            float l = (float) Math.sqrt(out[i] * out[i] + out[i + 1] * out[i + 1] + out[i + 2] * out[i + 2]);
            if (l > 1e-9f) { out[i] /= l; out[i + 1] /= l; out[i + 2] /= l; }
        }
    }

    /** 一幀的變形結果（每個實體各一份，重複使用陣列，不要每幀 new）。 */
    public static final class Frame {
        final float[] spos = new float[SHELL.pos.length], snrm = new float[SHELL.pos.length];
        final float[] cpos = new float[CORE.pos.length], cnrm = new float[CORE.pos.length];
        public Frame compute(Params shell, Params core) {
            deform(SHELL.pos, shell, spos);
            normals(spos, SHELL.quads, snrm);
            deform(CORE.pos, core, cpos);
            containCore(cpos, spos);
            normals(cpos, CORE.quads, cnrm);
            return this;
        }
    }

    // ---- 3. 送出頂點 ------------------------------------------------------------
    /** 內核：entityCutoutNoCull(TEX)。顏色白色，明暗由 Minecraft 依法線算。 */
    public static void emitCore(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) {
        emit(pose, vc, CORE, f.cpos, f.cnrm, light, overlay, 1f);
    }

    /** 外殼：entityTranslucent(TEX)（不剔除，背面也畫）。 */
    public static void emitShell(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) {
        emit(pose, vc, SHELL, f.spos, f.snrm, light, overlay, 1f);
    }

    static void emit(PoseStack.Pose pose, VertexConsumer vc, Base m, float[] pos, float[] nrm, int light, int overlay, float a) {
        for (int q = 0; q < m.quadCount(); q++)
            for (int v = 0; v < 4; v++) {
                int i = m.quads[q * 4 + v] * 3;
                vc.addVertex(pose, pos[i], pos[i + 1], pos[i + 2])
                  .setColor(1f, 1f, 1f, a)
                  .setUv(m.uv[q * 8 + v * 2] / 64f, m.uv[q * 8 + v * 2 + 1] / 64f)
                  .setOverlay(overlay)
                  .setLight(light)
                  .setNormal(pose, nrm[i], nrm[i + 1], nrm[i + 2]);
            }
    }

    /** 光澤：entityTranslucentCull(WHITE)，頂點色 = 頂部大片柔光（近白）＋鼓起處的地面反光（亮粉紅）。
     *  只送有顏色的四邊形（約 1/4），沿法線往外 0.01，免得和外殼共面。 */
    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light) {
        float[] a = new float[SHELL.vertexCount()], col = new float[SHELL.vertexCount() * 3];
        sheen(f.spos, f.snrm, a, col);
        for (int q = 0; q < SHELL.quadCount(); q++) {
            float mx = 0;
            for (int v = 0; v < 4; v++) mx = Math.max(mx, a[SHELL.quads[q * 4 + v]]);
            if (mx < 0.004f) continue;
            for (int v = 0; v < 4; v++) {
                int k = SHELL.quads[q * 4 + v], i = k * 3;
                vc.addVertex(pose, f.spos[i] + f.snrm[i] * 0.01f, f.spos[i + 1] + f.snrm[i + 1] * 0.01f, f.spos[i + 2] + f.snrm[i + 2] * 0.01f)
                  .setColor(col[i], col[i + 1], col[i + 2], a[k])
                  .setUv(0.5f, 0.5f)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(light)
                  .setNormal(pose, f.snrm[i], f.snrm[i + 1], f.snrm[i + 2]);
            }
        }
    }

    /** = body_mesh.sheen_alpha */
    static void sheen(float[] pos, float[] nrm, float[] aOut, float[] colOut) {
        for (int k = 0; k < aOut.length; k++) {
            int i = k * 3;
            float h = clamp(pos[i + 1] / BODY_H, 0, 1);
            float nd = nrm[i] * SHEEN_DIR[0] + nrm[i + 1] * SHEEN_DIR[1] + nrm[i + 2] * SHEEN_DIR[2];
            float gloss = SHEEN_A * smoothstep(0.55f, 0.97f, nd);
            float bounce = h < 0.35f ? BOUNCE_A * clamp(1 - Math.abs(nrm[i + 1] + 0.12f) / 0.3f, 0, 1) * clamp(-nrm[i + 2] + 0.3f, 0, 1) : 0;
            float a = gloss + bounce, t = a > 1e-6f ? bounce / a : 0;
            aOut[k] = Math.min(a, 0.9f);
            for (int c = 0; c < 3; c++) colOut[i + c] = SHEEN_RGB[c] * (1 - t) + BOUNCE_RGB[c] * t;
        }
    }

    /** 光暈：RenderType.eyes(HALO)，外殼沿法線往外推 HALO_OUT；每個四邊形取它那一面外圈中間的 texel（60% 光色），
     *  亮度由 {@link #haloRim} 決定 → 光聚在輪廓上，不會在圓角上出現舊方塊稜線的亮條。glow：夜間 1、Radiant 1.5。 */
    public static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow) {
        for (int q = 0; q < SHELL.quadCount(); q++) {
            int d = SHELL.dir[q];
            float u = (SHELL_FRAME[d][0] + 6.5f) / 64f, v = (SHELL_FRAME[d][1] + 0.5f) / 64f;
            for (int k = 0; k < 4; k++) {
                int i = SHELL.quads[q * 4 + k] * 3;
                float nx = f.snrm[i], ny = f.snrm[i + 1], nz = f.snrm[i + 2];
                float r = haloRim(nx * toCamX + ny * toCamY + nz * toCamZ) * glow;
                vc.addVertex(pose, f.spos[i] + nx * HALO_OUT, f.spos[i + 1] + ny * HALO_OUT, f.spos[i + 2] + nz * HALO_OUT)
                  .setColor(r, r, r, 1f)
                  .setUv(u, v)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(LightTexture.FULL_BRIGHT)
                  .setNormal(pose, nx, ny, nz);
            }
        }
    }

    static float haloRim(float nDotView) {
        float c = Math.abs(nDotView);
        return clamp(0.15f + 1.5f * (float) Math.pow(1 - c, 1.5), 0, 1.3f);   // 頂點色超過 1 會被夾住，沒關係
    }

    // ---- 4. 臉貼在變形後的正面（§2.6A.3）------------------------------------------
    /** 臉空間（模型像素；原點 = 外殼正面中心、x = 觀看者的右邊、y 向上）→ 變形後外殼正面上的點，沿表面法線往前 dz。
     *  = body_mesh.face_surface。SlimeFace.render(..., Surface) 每個頂點呼叫一次。 */
    public static void facePoint(float fx, float fy, float dz, Params bp, float[] out) {
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        float cx = clamp(-fx, -6, 6), cy = clamp(6 + fy, 0, 12), e = 0.05f;
        float[] p = new float[9], r = new float[3], d = new float[9];
        roundPoint(cx, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 0, 3);
        roundPoint(cx + e, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 3, 3);
        roundPoint(cx, cy + e, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 6, 3);
        deform(p, bp, d);
        float ax = d[6] - d[0], ay = d[7] - d[1], az = d[8] - d[2];     // ∂/∂y
        float bx = d[3] - d[0], by = d[4] - d[1], bz = d[5] - d[2];     // ∂/∂x
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        out[0] = d[0] + nx / l * dz; out[1] = d[1] + ny / l * dz; out[2] = d[2] + nz / l * dz;
    }

    // ---- 5. 用戶端動畫狀態 ----------------------------------------------------------
    /** 每個實體一份（client-only）。update() 每幀呼叫；內核讀 2 tick 前的值 × 0.6。 */
    public static final class BodyAnim {
        float xs, xh, vs, vh, ts, th;               // 彈簧：sag 偏移、stretch，速度與目標
        float ground = 1, groundTarget = 1, t, acc;
        boolean wasOnGround = true;
        final float[] hist = new float[16 * 4];     // 每 tick 一筆：t, sag 偏移, stretch, breath
        int histN;
        float tickAcc;

        public void anticipate() { ts = ANTIC_SAG; th = 0; }
        public void takeoff() { ts = AIR_SAG; th = AIR_STRETCH; groundTarget = 0; }
        public void land() { xs = LAND_SAG; xh = LAND_STRETCH; vs = vh = 0; ts = th = 0; groundTarget = 1; ground = 1; }

        public void update(float dt, boolean onGround) {
            if (wasOnGround && !onGround) takeoff();
            if (!wasOnGround && onGround) land();
            wasOnGround = onGround;
            acc += Math.min(dt, 0.25f);
            while (acc >= SUB) {                    // 固定 1/120 秒的半隱式 Euler（和 Python 一樣）
                acc -= SUB;
                vs += (SPRING_K * (ts - xs) - SPRING_C * vs) * SUB; xs += vs * SUB;
                vh += (SPRING_K * (th - xh) - SPRING_C * vh) * SUB; xh += vh * SUB;
                ground += (groundTarget - ground) * (1 - (float) Math.exp(-30 * SUB));
                t += SUB;
            }
            tickAcc += dt;
            while (tickAcc >= 0.05f) {              // 20 Hz 記錄，給內核的延遲用
                tickAcc -= 0.05f;
                int o = (histN++ % 16) * 4;
                hist[o] = t; hist[o + 1] = xs; hist[o + 2] = xh; hist[o + 3] = breath(t);
            }
        }

        float breath(float tt) { return BREATH_AMP * (float) Math.sin(2 * Math.PI * tt / BREATH_T); }

        public Params shell() { return new Params(SAG0 + breath(t) * ground + xs, xh, ground, t, WOB_AMP); }

        public Params core() {
            float tl = t - CORE_LAG_TICKS / 20f, so = xs, st = xh, br = breath(t);
            for (int k = Math.max(0, histN - 16); k < histN; k++) {   // 最後一筆 ≤ tl 的紀錄
                int o = (k % 16) * 4;
                if (hist[o] <= tl + 1e-6f) { so = hist[o + 1]; st = hist[o + 2]; br = hist[o + 3]; }
            }
            return new Params(SAG0 + CORE_AMP * (br * ground + so), CORE_AMP * st, ground, tl, WOB_AMP * CORE_AMP);
        }

        /** 0..1，落地壓扁的程度：給臉加寬 8%（§2.6.3）。 */
        public float squash01() { return clamp(xs / LAND_SAG, 0, 1); }
        public float airborne() { return 1 - ground; }
    }

    // ---- 小工具 ---------------------------------------------------------------------
    static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
    static float smoothstep(float e0, float e1, float x) { float t = clamp((x - e0) / (e1 - e0), 0, 1); return t * t * (3 - 2 * t); }
    static float[] norm(float x, float y, float z) { float l = (float) Math.sqrt(x * x + y * y + z * z); return new float[]{x / l, y / l, z / l}; }
}
