package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 受重力往下擠壓的果凍身體（規格 §2.6A）：程式產生、每一幀變形的圓角立方網格。
 * 幾何與變形函式（buildBase / roundPoint / deform / normals / facePoint / BodyAnim）
 * 與 mcslime_spec_v5/work/body_mesh.py 一一對應。
 */
public final class SlimeBodyMesh {
    private SlimeBodyMesh() {}

    public static final Identifier PINK_TEX = McSlimeMod.id("textures/entity/slime/pink_slime.png");
    public static final Identifier PINK_HALO = McSlimeMod.id("textures/entity/slime/pink_slime_halo.png");
    public static final Identifier HONEY_TEX = McSlimeMod.id("textures/entity/slime/honey_slime.png");
    public static final Identifier HONEY_HALO = McSlimeMod.id("textures/entity/slime/honey_slime_halo.png");
    public static final Identifier PUDDLE_TEX = McSlimeMod.id("textures/entity/slime/puddle_slime.png");
    public static final Identifier PUDDLE_HALO = McSlimeMod.id("textures/entity/slime/puddle_slime_halo.png");
    public static final Identifier TARR_TEX = McSlimeMod.id("textures/entity/slime/tarr_slime.png");
    public static final Identifier TARR_HALO = McSlimeMod.id("textures/entity/slime/tarr_slime_halo.png");
    public static final Identifier WHITE = McSlimeMod.id("textures/entity/slime/face_white.png");

    /** 身體變形輪廓：標準果凍圓頂，或水窪史萊姆的寬裙擺液態水窪。 */
    public enum Shape { STANDARD, PUDDLE }

    /** 各物種果凍身體視覺樣式（貼圖、頂部柔光、腹部反光、夜間輪廓光暈、蜂巢冠、光澤強度、體型）。 */
    public record Style(Identifier tex, float[] sheenRgb, float[] bounceRgb, float[] haloRgb,
                        boolean hasHoneycombCrown, float sheenBoost, Shape shape) {
        public static final Style PINK = new Style(
                PINK_TEX,
                new float[]{0xFF / 255f, 0xE0 / 255f, 0xEC / 255f},
                new float[]{0xFF / 255f, 0xA6 / 255f, 0xC6 / 255f},
                new float[]{0xFF / 255f, 0x86 / 255f, 0xB4 / 255f},
                false,
                1.0f,
                Shape.STANDARD);
        public static final Style HONEY = new Style(
                HONEY_TEX,
                new float[]{0xFF / 255f, 0xF4 / 255f, 0xA8 / 255f},
                new float[]{0xFF / 255f, 0xDF / 255f, 0x58 / 255f},
                new float[]{0xFF / 255f, 0xD6 / 255f, 0x48 / 255f},
                true,
                1.25f,
                Shape.STANDARD);
        public static final Style PUDDLE = new Style(
                PUDDLE_TEX,
                new float[]{0x8A / 255f, 0xF2 / 255f, 0xFF / 255f},
                new float[]{0x4C / 255f, 0xD8 / 255f, 0xFF / 255f},
                new float[]{0x5C / 255f, 0xDC / 255f, 0xFF / 255f},
                false,
                1.18f,
                Shape.PUDDLE);
        public static final Style TARR = new Style(
                TARR_TEX,
                new float[]{0x60 / 255f, 0xEC / 255f, 0xFF / 255f},
                new float[]{0xB8 / 255f, 0x48 / 255f, 0xFF / 255f},
                new float[]{0x48 / 255f, 0xE8 / 255f, 0xFF / 255f},
                false,
                1.30f,
                Shape.STANDARD);

        public static Style forSpecies(com.pryuan.mcslime.slime.SlimeSpecies species) {
            if (species == com.pryuan.mcslime.slime.SlimeSpecies.HONEY) return HONEY;
            if (species == com.pryuan.mcslime.slime.SlimeSpecies.PUDDLE) return PUDDLE;
            return PINK;
        }
    }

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
    static final float ANTIC_SAG = 0.15f, AIR_SAG = -0.12f, AIR_STRETCH = 0.12f;
    static final float LAND_SAG = 0.20f, LAND_STRETCH = -0.20f;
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
        deform(p0, bp, Shape.STANDARD, out);
    }

    /** 依體型變形：STANDARD 為標準果凍圓頂，PUDDLE 為寬裙擺液態水窪＋圓潤水滴頭（對照 IMG_4609 / IMG_4610）。 */
    public static void deform(float[] p0, Params bp, Shape shape, float[] out) {
        if (shape == Shape.PUDDLE) {
            deformPuddle(p0, bp, out);
            return;
        }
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

    /**
     * 水窪史萊姆專用液態變形：
     * - 下緣（h < 0.44）向外大幅攤開成薄而平的寬水窪裙擺（~1.55×），並帶有緩慢有機水波紋；
     * - 上半部（h >= 0.40）柔順收攏成圓潤飽滿的水滴小圓頭（整體更低、更液態流體感）。
     */
    static void deformPuddle(float[] p0, Params bp, float[] out) {
        float hm = (1 + bp.stretch()) / (1 + VOL * bp.sag());
        float vol = 1 / (float) Math.sqrt(1 + Math.max(bp.stretch(), 0));
        for (int i = 0; i < p0.length; i += 3) {
            float x = p0[i], y = p0[i + 1], z = p0[i + 2];
            float h = clamp(y / BODY_H, 0, 1);
            float rr = clamp((x * x + z * z) / 36f, 0, 1);
            // 1. 飽滿水滴圓頭（0.95× 寬）＋ 底部寬水窪裙擺（外攤至 ~1.53×）
            float skirt = 1f - smoothstep(0.02f, 0.42f, h);
            float skirt2 = skirt * skirt;
            float dome = smoothstep(0.36f, 0.96f, h);
            float s = 0.95f + 0.58f * skirt2;
            s *= 1f - 0.08f * dome;
            // 2. 重力下垂與貼地擴散
            s *= 1f + bp.sag() * sagProfile(h) * 0.85f;
            float foot = (1f - smoothstep(0f, FOOT_H * 2.5f, h)) * bp.ground();
            s *= 1f + 0.08f * foot;
            // 3. 液態水波紋（裙擺外緣緩慢起伏）＋較柔軟的液體晃動
            float ang = (float) Math.atan2(z, x);
            float ripple = 1f + skirt * (0.050f * (float) Math.sin(4f * ang + bp.t() * 2.2f)
                                       + 0.028f * (float) Math.cos(3f * ang - bp.t() * 1.6f));
            s *= ripple;
            s *= 1f + bp.wobble() * 1.45f * (float) Math.sin(bp.t() * (WOB_W * 1.15f) + y * WOB_K);
            s *= vol;

            // 4. 高度：飽滿水滴圓頂（0.82× 高度），裙擺外圈緊貼水面／地面
            float skirtFlatten = 1f - 0.54f * skirt * smoothstep(0.30f, 0.92f, rr);
            float topLift = 1.35f * smoothstep(0.45f, 1.0f, h) * (1f - rr);
            float ny = (y * 0.82f * skirtFlatten * (1f - 0.42f * foot) + topLift) * hm;

            out[i] = x * s;
            out[i + 1] = Math.max(0.05f, ny);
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
            return compute(shell, core, Shape.STANDARD);
        }

        public Frame compute(Params shell, Params core, Shape shape) {
            deform(SHELL.pos, shell, shape, spos);
            normals(spos, SHELL.quads, snrm);
            deform(CORE.pos, core, shape, cpos);
            if (shape == Shape.PUDDLE) {
                // 水窪內核隨水滴圓頭一併放大，飽滿融入圓頂同時保持外圈裙擺清澈透明
                for (int i = 0; i < cpos.length; i += 3) {
                    cpos[i] *= 0.84f;
                    cpos[i + 1] = cpos[i + 1] * 0.86f + 0.25f;
                    cpos[i + 2] *= 0.84f;
                }
            }
            containCore(cpos, spos);
            normals(cpos, CORE.quads, cnrm);
            return this;
        }
    }

    // ---- 3. 送出頂點 ------------------------------------------------------------
    /** 內核：RenderTypes.entityCutout(TEX)（26.3 無背面剔除 cutout）。 */
    public static void emitCore(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) {
        emit(pose, vc, CORE, f.cpos, f.cnrm, light, overlay, 1f);
    }

    /** 外殼：RenderTypes.entityTranslucent(TEX)（不剔除，背面也畫）。 */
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

    static final float[] SHEEN_DIR2 = norm(-0.36f, 0.52f, -0.78f);

    /** 光澤：RenderTypes.entityTranslucentCull(WHITE)，頂點色 = 頂部大片柔光＋濕潤高光點＋鼓起處的地面反光。 */
    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float[] sheenRgb, float[] bounceRgb, float sheenBoost) {
        float[] a = new float[SHELL.vertexCount()], col = new float[SHELL.vertexCount() * 3];
        sheen(f.spos, f.snrm, a, col, sheenRgb, bounceRgb, sheenBoost);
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

    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float[] sheenRgb, float[] bounceRgb) {
        emitSheen(pose, vc, f, light, sheenRgb, bounceRgb, 1.0f);
    }

    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light) {
        emitSheen(pose, vc, f, light, SHEEN_RGB, BOUNCE_RGB, 1.0f);
    }

    /** = body_mesh.sheen_alpha（含蜂蜜等高光澤物種的銳利濕潤高光，保留金黃果凍本體不泛白） */
    static void sheen(float[] pos, float[] nrm, float[] aOut, float[] colOut, float[] sheenRgb, float[] bounceRgb, float sheenBoost) {
        float extra = Math.max(0f, sheenBoost - 1.0f);
        float maxAlpha = extra > 0.01f ? 0.94f : 0.90f;
        for (int k = 0; k < aOut.length; k++) {
            int i = k * 3;
            float h = clamp(pos[i + 1] / BODY_H, 0, 1);
            float nd = nrm[i] * SHEEN_DIR[0] + nrm[i + 1] * SHEEN_DIR[1] + nrm[i + 2] * SHEEN_DIR[2];
            // 扁平低裙擺（水窪外緣）避免大片白霧反光蓋掉透明水藍本色，高光集中在圓頂與斜坡
            float domeFade = 0.28f + 0.72f * smoothstep(0.08f, 0.34f, h);
            float gloss = SHEEN_A * (1f + extra * 0.35f) * smoothstep(0.60f, 0.97f, nd) * domeFade;
            float spec = 0f;
            if (extra > 0.01f) {
                float nd2 = nrm[i] * SHEEN_DIR2[0] + nrm[i + 1] * SHEEN_DIR2[1] + nrm[i + 2] * SHEEN_DIR2[2];
                // 銳利濕潤高光點（只亮在受光最高點，不覆蓋整片裙擺與臉部）
                spec = (0.78f * smoothstep(0.86f, 0.99f, nd) + 0.50f * smoothstep(0.88f, 0.995f, nd2)) * domeFade;
            }
            float bounce = h < 0.35f ? BOUNCE_A * (1f + extra * 0.45f) * clamp(1 - Math.abs(nrm[i + 1] + 0.12f) / 0.3f, 0, 1) * clamp(-nrm[i + 2] + 0.3f, 0, 1) : 0;
            float a = gloss + spec + bounce;
            float tBounce = a > 1e-6f ? bounce / a : 0;
            float tSpec = a > 1e-6f ? clamp(spec / a * 1.25f, 0f, 1f) : 0;
            aOut[k] = Math.min(a, maxAlpha);
            for (int c = 0; c < 3; c++) {
                float baseCol = sheenRgb[c] * (1 - tBounce) + bounceRgb[c] * tBounce;
                float specCol = c == 2 ? 0.93f : 1.0f; // 亮金白高光點
                colOut[i + c] = baseCol * (1 - tSpec) + specCol * tSpec;
            }
        }
    }

    /** 野化面容微黑暗影：直接沿外殼 8×8 曲面法線 +0.018 疊加依物種色相偏移的平滑暗影，完美貼合圓角曲面不穿模。 */
    public static void emitFeralShade(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float feral, float[] shadeRgb) {
        if (feral <= 0.01f) return;
        float[] a = new float[SHELL.vertexCount()];
        for (int k = 0; k < a.length; k++) {
            int i = k * 3;
            float h = clamp(f.spos[i + 1] / BODY_H, 0, 1);
            float front = smoothstep(0.05f, 0.85f, -f.snrm[i + 2]);
            float lower = 1.0f - 0.52f * smoothstep(0.35f, 0.92f, h);
            a[k] = clamp(0.46f * feral * front * lower, 0f, 0.52f);
        }
        for (int q = 0; q < SHELL.quadCount(); q++) {
            float mx = 0;
            for (int v = 0; v < 4; v++) mx = Math.max(mx, a[SHELL.quads[q * 4 + v]]);
            if (mx < 0.004f) continue;
            for (int v = 0; v < 4; v++) {
                int k = SHELL.quads[q * 4 + v], i = k * 3;
                vc.addVertex(pose, f.spos[i] + f.snrm[i] * 0.018f, f.spos[i + 1] + f.snrm[i + 1] * 0.018f, f.spos[i + 2] + f.snrm[i + 2] * 0.018f)
                  .setColor(shadeRgb[0], shadeRgb[1], shadeRgb[2], a[k])
                  .setUv(0.5f, 0.5f)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(light)
                  .setNormal(pose, f.snrm[i], f.snrm[i + 1], f.snrm[i + 2]);
            }
        }
    }

    /**
     * 蜂蜜史萊姆／蜂蜜混種標誌性的「三格焦糖琥珀六角蜂巢冠」（對照 SR2 實機 ds_honey.jpg / ds_honey_gordo.jpg）：
     * 上排 2 格 ＋ 下排中央 1 格，前傾 52° 貼合於變形後的額頭斜面上，採用柔和淺焦糖色與低對比柔邊，融入果凍體色。
     */
    public static void emitHoneycombCrown(PoseStack.Pose pose, VertexConsumer vc, Params shellP, int light, int overlay) {
        // 錨點設在額頭前斜面（y=9.8, z=-4.8），隨果凍呼吸／壓扁即時變形
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        float[] base = new float[3], anchor = new float[3];
        roundPoint(0f, 9.8f, -4.8f, lo, hi, RADII_SHELL, base);
        deform(base, shellP, anchor);

        // 沿著額頭圓頂前傾 52°（讓正面與 3/4 視角都清楚看到三格蜂巢的六角平面）
        double tilt = Math.toRadians(52.0);
        float cosT = (float) Math.cos(tilt), sinT = (float) Math.sin(tilt);

        // 3 格六角蜂巢中心（上排 2 格 ＋ 下排中央 1 格朝眉心）
        float cellR = 1.42f;
        float hexH = 0.64f;
        float dx = cellR * 0.90f;
        float dz = cellR * 1.48f;
        float[][] centers = {
            {-dx,  dz * 0.48f},   // 左上格
            { dx,  dz * 0.48f},   // 右上格
            { 0f, -dz * 0.52f},   // 下中格（朝眉心）
        };

        // 對照 ds_honey.jpg：淺暖蜜糖太妃色、低對比（修正為正向 CCW 繞序後正常受光，呈現柔和淺焦糖色）
        float[] colRim  = {0xF6 / 255f, 0xC2 / 255f, 0x78 / 255f};  // 淺蜂蜜柔亮稜邊
        float[] colTop  = {0xE6 / 255f, 0xA6 / 255f, 0x5C / 255f};  // 柔和淺暖焦糖頂面
        float[] colSide = {0xD4 / 255f, 0x90 / 255f, 0x48 / 255f};  // 柔和淺褐側壁（低對比）
        float[] colEdge = {0xCA / 255f, 0x86 / 255f, 0x40 / 255f};  // 柔邊格縫
        int crownLight = LightCoordsUtil.lightCoordsWithEmission(light, 6);

        for (float[] c : centers) {
            emitHexCell(pose, vc, anchor, cosT, sinT, c[0], c[1], cellR, hexH, colRim, colTop, colSide, colEdge, crownLight, overlay);
        }
    }

    private static void emitHexCell(PoseStack.Pose pose, VertexConsumer vc, float[] anchor, float cosT, float sinT,
                                    float cu, float cv, float r, float h,
                                    float[] colRim, float[] colTop, float[] colSide, float[] colEdge, int light, int overlay) {
        float rOuter = r * 0.94f;
        float rInner = r * 0.76f;
        float yBase = -0.48f;
        float yTop  = h;
        float yDish = h - 0.03f;

        float[][] bOut = new float[6][3], tOut = new float[6][3], tIn = new float[6][3];
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(30.0 + 60.0 * i); // 尖頂朝前後（標準蜂巢排版）
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            toCrownWorld(cu + rOuter * ca, yBase, cv + rOuter * sa, anchor, cosT, sinT, bOut[i]);
            toCrownWorld(cu + rOuter * ca, yTop,  cv + rOuter * sa, anchor, cosT, sinT, tOut[i]);
            toCrownWorld(cu + rInner * ca, yDish, cv + rInner * sa, anchor, cosT, sinT, tIn[i]);
        }
        float[] centerDish = new float[3];
        toCrownWorld(cu, yDish - 0.01f, cv, anchor, cosT, sinT, centerDish);

        // 朝上偏置法線，搭配正向 CCW 繞序讓蜂巢頂面柔和受光
        float nTopX = 0f, nTopY = 0.96f, nTopZ = -0.28f;

        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            double midAng = Math.toRadians(60.0 + 60.0 * i);
            float snx = (float) Math.cos(midAng) * 0.35f;
            float snz = (float) Math.sin(midAng) * 0.35f;
            float[] sideN = norm(snx, 0.88f, snz * cosT);
            float[] sideCol = (i == 0 || i == 5) ? colEdge : colSide;

            // 嚴格正向 CCW 繞序（從外部看逆時針，避免雙面著色翻轉法線導致變暗）
            // 1. 側壁
            putQuad(pose, vc, tOut[j], bOut[j], bOut[i], tOut[i], sideCol, light, overlay, sideN[0], sideN[1], sideN[2]);
            // 2. 蜂巢頂部厚稜框（淺蜂蜜高光邊）
            putQuad(pose, vc, tOut[i], tIn[i], tIn[j], tOut[j], colRim, light, overlay, nTopX, nTopY, nTopZ);
            // 3. 蜂巢格內平滑暖焦糖面（退化四邊形＝三角形）
            putQuad(pose, vc, centerDish, tIn[j], tIn[i], tIn[i], colTop, light, overlay, nTopX, nTopY, nTopZ);
        }
    }

    private static void toCrownWorld(float lu, float lh, float lv, float[] anchor, float cosT, float sinT, float[] out) {
        // 局部 (lu, lh, lv) 繞 X 軸前傾 tilt：+lh 往 (0, cosT, -sinT)，+lv 往 (0, sinT, cosT)
        out[0] = anchor[0] + lu;
        out[1] = anchor[1] + lh * cosT + lv * sinT;
        out[2] = anchor[2] - lh * sinT + lv * cosT;
    }

    private static void putQuad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                float[] rgb, int light, int overlay, float nx, float ny, float nz) {
        float[][] pts = {a, b, c, d};
        for (float[] p : pts) {
            vc.addVertex(pose, p[0], p[1], p[2])
              .setColor(rgb[0], rgb[1], rgb[2], 1f)
              .setUv(0.5f, 0.5f)
              .setOverlay(overlay)
              .setLight(light)
              .setNormal(pose, nx, ny, nz);
        }
    }

    static final float[] HALO_RGB = {0xFF / 255f, 0x86 / 255f, 0xB4 / 255f};

    /** 光暈：Minecraft 26.3 的 RenderTypes.eyes(WHITE)（depthWrite=false）輪廓柔光。glow：夜間 1、Radiant 1.5。 */
    public static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow, float[] haloRgb) {
        for (int q = 0; q < SHELL.quadCount(); q++) {
            for (int k = 0; k < 4; k++) {
                int i = SHELL.quads[q * 4 + k] * 3;
                float nx = f.snrm[i], ny = f.snrm[i + 1], nz = f.snrm[i + 2];
                float rim = haloRim(nx * toCamX + ny * toCamY + nz * toCamZ);
                float alpha = clamp(rim * 0.58f * glow, 0f, 0.88f);
                vc.addVertex(pose, f.spos[i] + nx * HALO_OUT, f.spos[i + 1] + ny * HALO_OUT, f.spos[i + 2] + nz * HALO_OUT)
                  .setColor(haloRgb[0], haloRgb[1], haloRgb[2], alpha)
                  .setUv(0.5f, 0.5f)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(LightCoordsUtil.FULL_BRIGHT)
                  .setNormal(pose, nx, ny, nz);
            }
        }
    }

    public static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow) {
        emitHalo(pose, vc, f, toCamX, toCamY, toCamZ, glow, HALO_RGB);
    }

    static float haloRim(float nDotView) {
        float c = Math.abs(nDotView);
        return clamp(0.18f + 1.65f * (float) Math.pow(1 - c, 1.45), 0, 1.45f);
    }

    /**
     * 焦油怪專屬「虹彩油漬流動光澤」：
     * 在深紫黑焦油外殼表面上動態流動電青／霓紫／毒綠／桃紅的油膜虹光，並帶出濕潤焦油高光。
     */
    public static void emitTarrOilSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, float t) {
        int n = SHELL.vertexCount();
        float[] a = new float[n], col = new float[n * 3];
        for (int k = 0; k < n; k++) {
            int i = k * 3;
            float x = f.spos[i], y = f.spos[i + 1], z = f.spos[i + 2];
            float nx = f.snrm[i], ny = f.snrm[i + 1], nz = f.snrm[i + 2];
            float nd = nx * SHEEN_DIR[0] + ny * SHEEN_DIR[1] + nz * SHEEN_DIR[2];
            float phase = x * 0.42f + y * 0.50f - z * 0.35f + t * 1.9f;
            float swirl = 0.5f + 0.5f * (float) Math.sin(phase * 1.35f + 0.7f * (float) Math.cos(y * 0.6f - t * 1.2f));
            // 虹彩油膜（青→綠→紫→桃紅）
            float r = 0.50f + 0.50f * (float) Math.sin(phase + 0.0f);
            float g = 0.50f + 0.50f * (float) Math.sin(phase + 2.094f);
            float b = 0.50f + 0.50f * (float) Math.sin(phase + 4.188f);
            float gloss = 0.42f * smoothstep(0.45f, 0.96f, nd);
            float oilBand = 0.36f * smoothstep(0.55f, 0.96f, swirl);
            float alpha = clamp(gloss + oilBand, 0f, 0.68f);
            // 高光處略偏亮白青，油膜帶維持高飽和虹彩
            float w = clamp(gloss / Math.max(alpha, 1e-4f) * 0.55f, 0f, 0.55f);
            a[k] = alpha;
            col[i]     = r * (1f - w) + 0.85f * w;
            col[i + 1] = g * (1f - w) + 0.96f * w;
            col[i + 2] = b * (1f - w) + 1.00f * w;
        }
        for (int q = 0; q < SHELL.quadCount(); q++) {
            float mx = 0;
            for (int v = 0; v < 4; v++) mx = Math.max(mx, a[SHELL.quads[q * 4 + v]]);
            if (mx < 0.01f) continue;
            for (int v = 0; v < 4; v++) {
                int k = SHELL.quads[q * 4 + v], i = k * 3;
                vc.addVertex(pose, f.spos[i] + f.snrm[i] * 0.014f, f.spos[i + 1] + f.snrm[i + 1] * 0.014f, f.spos[i + 2] + f.snrm[i + 2] * 0.014f)
                  .setColor(col[i], col[i + 1], col[i + 2], a[k])
                  .setUv(0.5f, 0.5f)
                  .setOverlay(OverlayTexture.NO_OVERLAY)
                  .setLight(LightCoordsUtil.FULL_BRIGHT)
                  .setNormal(pose, f.snrm[i], f.snrm[i + 1], f.snrm[i + 2]);
            }
        }
    }

    // 焦油怪不規則鋸齒裂嘴基礎折點：{fx, upperY, lowerY}
    private static final float[][] TARR_MAW_BASE = {
        {-4.65f, -0.35f, -0.82f},   // 左嘴角尖端
        {-3.85f,  0.55f, -0.30f},   // 左側高拱尖牙
        {-2.95f, -0.42f, -1.35f},   // 左中深凹
        {-1.85f,  0.28f, -0.78f},   // 中左厚牙
        {-0.75f, -0.25f, -1.10f},   // 正中偏左微凹
        { 0.35f,  0.48f, -0.42f},   // 中右大突起
        { 1.55f, -0.22f, -1.25f},   // 右中深切口
        { 2.75f,  0.72f, -0.25f},   // 右側寬大發光厚塊
        { 3.85f,  0.38f, -0.68f},   // 右外緣厚牙
        { 4.65f, -0.28f, -0.70f},   // 右嘴角尖端
    };

    /**
     * 張大嘴咬人時的「高亮度純白＋流動青紫粉虹彩能量巨口」（對照 SR2 實機 image_2.png / image_3.png）：
     * 外圈熾白發光、內部動態流動電青／薰衣草紫／霓虹粉紅能量漩渦，貼合於果凍曲面上。
     */
    public static void emitTarrMawCavity(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen, float animT) {
        float open = clamp(biteOpen, 0f, 1f);
        if (open <= 0.02f) return;
        float alpha = smoothstep(0.02f, 0.22f, open);
        int cols = 10, rows = 6;
        float[][] px = new float[cols + 1][rows + 1];
        float[][] py = new float[cols + 1][rows + 1];
        float[][] pz = new float[cols + 1][rows + 1];
        float[][] cr = new float[cols + 1][rows + 1];
        float[][] cg = new float[cols + 1][rows + 1];
        float[][] cb = new float[cols + 1][rows + 1];
        float[] tmp = new float[3];

        for (int i = 0; i <= cols; i++) {
            float u = (float) i / cols;                  // 0..1 左到右
            float fx = -4.65f + u * 9.30f;
            float arch = (float) Math.sqrt(Math.max(0f, 1f - (fx / 4.78f) * (fx / 4.78f)));
            float topY = 0.05f + 2.05f * open * arch;
            float botY = -0.65f - 2.65f * open * arch;
            for (int j = 0; j <= rows; j++) {
                float v = (float) j / rows;              // 0..1 下到上
                float fy = botY + v * (topY - botY);
                facePoint(fx, fy, 0.068f, shellP, Shape.STANDARD, tmp);
                px[i][j] = tmp[0]; py[i][j] = tmp[1]; pz[i][j] = tmp[2];

                // 距離嘴巴邊緣的程度：外緣熾白（#FFFFFF），中央為青／紫／粉虹彩漩渦
                float dx = (u - 0.5f) * 2f;
                float dy = (v - 0.5f) * 2f;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float edgeWhite = smoothstep(0.50f, 0.92f, dist);
                float swirl = (float) Math.sin(fx * 0.95f + fy * 0.85f + animT * 3.2f)
                            + 0.65f * (float) Math.cos(fx * 0.65f - fy * 1.10f - animT * 2.4f);
                // 三段能量色：亮電青 (#88F6FF) / 薰衣草紫藍 (#9E96FF) / 霓虹粉紫 (#FA82FF)
                float s01 = clamp(0.5f + 0.35f * swirl, 0f, 1f);
                float r, g, b;
                if (s01 < 0.5f) {
                    float t = s01 * 2f;
                    r = 0.54f + (0.62f - 0.54f) * t;
                    g = 0.96f + (0.58f - 0.96f) * t;
                    b = 1.00f;
                } else {
                    float t = (s01 - 0.5f) * 2f;
                    r = 0.62f + (0.98f - 0.62f) * t;
                    g = 0.58f + (0.52f - 0.58f) * t;
                    b = 1.00f;
                }
                // 混合外緣純白高光＋局部白熱亮點
                float hotSpot = smoothstep(0.90f, 1.45f, swirl) * 0.65f;
                float w = clamp(Math.max(edgeWhite, hotSpot), 0f, 1f);
                cr[i][j] = r * (1f - w) + 1.0f * w;
                cg[i][j] = g * (1f - w) + 1.0f * w;
                cb[i][j] = b * (1f - w) + 1.0f * w;
            }
        }

        // 正向 CCW 送出細分曲面的發光巨口（FULL_BRIGHT）
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                putColoredFaceQuad(pose, vc,
                        px[i][j + 1], py[i][j + 1], pz[i][j + 1], cr[i][j + 1], cg[i][j + 1], cb[i][j + 1],
                        px[i][j],     py[i][j],     pz[i][j],     cr[i][j],     cg[i][j],     cb[i][j],
                        px[i + 1][j], py[i + 1][j], pz[i + 1][j], cr[i + 1][j], cg[i + 1][j], cb[i + 1][j],
                        px[i + 1][j + 1], py[i + 1][j + 1], pz[i + 1][j + 1], cr[i + 1][j + 1], cg[i + 1][j + 1], cb[i + 1][j + 1],
                        alpha);
            }
        }
    }

    /**
     * 焦油怪專屬發光表情（支援 SR2 原作張大嘴咬人動畫 biteOpen = 0..1，對照 image_2.png / image_3.png）：
     * - 閉嘴（biteOpen=0）：寬大不規則純白虹彩鋸齒裂嘴；
     * - 張大嘴咬人（biteOpen=1）：雙眼推高貼近額頭、深黑焦油尖牙從上下唇向內咬出（右側有一顆超醒目大黑尖牙！），框住熾白虹彩巨口！
     */
    public static void emitTarrFace(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen) {
        float open = clamp(biteOpen, 0f, 1f);
        float[] glowEyeCol = {1.0f, 0.72f, 0.92f};
        float[] glowMouthCol = {0.62f, 0.96f, 1.0f};
        float[] white = {1.0f, 1.0f, 1.0f};
        float[] tarLip = {0x1A / 255f, 0x0A / 255f, 0x1E / 255f};      // 深焦油黑紫唇與大尖牙
        float[] tarLipEdge = {0x2E / 255f, 0x16 / 255f, 0x36 / 255f};  // 焦油唇厚邊

        // 1. 不對稱斜切發光白眼（張大嘴咬人時大幅推高至額頭邊緣，讓出超大巨口空間）
        float eyeLift = 1.05f * open;
        float eyeScaleY = 1.0f + 0.22f * open;
        emitTarrEye(pose, vc, shellP, -2.55f, 1.85f + eyeLift, 0.98f, 0.44f * eyeScaleY, -0.36f, glowEyeCol, white);
        emitTarrEye(pose, vc, shellP,  2.45f, 1.95f + eyeLift, 1.16f, 0.54f * eyeScaleY,  0.34f, glowEyeCol, white);

        if (open <= 0.04f) {
            // 閉嘴：寬大不規則發光鋸齒裂嘴
            emitTarrMaw(pose, vc, shellP, TARR_MAW_BASE, 0.24f, 0.07f, glowMouthCol, 0.56f);
            emitTarrMaw(pose, vc, shellP, TARR_MAW_BASE, 0.00f, 0.10f, white, 1.0f);
        } else {
            // 張大嘴咬人：深黑焦油上唇與下唇＋向內突出的不規則大黑尖牙（對照 image_2.png / image_3.png！）
            float fangAlpha = smoothstep(0.04f, 0.25f, open);
            // 上唇厚焦油外框（貼在發光巨口上方邊緣）
            float[][] upperLip = new float[9][3];
            float[][] lowerLip = new float[9][3];
            for (int i = 0; i < 9; i++) {
                float u = i / 8f;
                float x = -4.80f + u * 9.60f;
                float arch = (float) Math.sqrt(Math.max(0f, 1f - (x / 4.88f) * (x / 4.88f)));
                float topEdge = 0.05f + 2.05f * open * arch;
                float botEdge = -0.65f - 2.65f * open * arch;
                upperLip[i][0] = x; upperLip[i][1] = topEdge + 0.55f; upperLip[i][2] = topEdge - 0.14f;
                lowerLip[i][0] = x; lowerLip[i][1] = botEdge + 0.16f; lowerLip[i][2] = botEdge - 0.55f;
            }
            emitTarrMaw(pose, vc, shellP, upperLip, 0.0f, 0.095f, tarLipEdge, fangAlpha);
            emitTarrMaw(pose, vc, shellP, lowerLip, 0.0f, 0.095f, tarLipEdge, fangAlpha);

            // 上唇向內刺出的不規則深黑焦油尖牙（{baseLeftX, baseRightX, baseY, tipX, tipY}）
            float[][] fangs = {
                {-3.90f, -2.55f, 0.05f + 1.35f * open, -3.15f, 0.05f + 0.55f * open}, // 左側小尖牙
                {-1.55f, -0.35f, 0.05f + 2.00f * open, -0.95f, 0.05f + 1.15f * open}, // 中左鋸齒
                { 0.55f,  2.45f, 0.05f + 1.92f * open,  1.55f, 0.05f + 0.10f * open}, // 右側超醒目大黑尖牙（image_2 招牌！）
                // 下唇向上突出的焦油鋸齒
                {-2.10f, -0.45f, -0.65f - 2.55f * open, -1.25f, -0.65f - 1.65f * open}, // 下左鈍尖牙
                { 1.45f,  3.10f, -0.65f - 2.15f * open,  2.20f, -0.65f - 1.35f * open}, // 下右尖牙
            };
            float[] pL = new float[3], pR = new float[3], pTip = new float[3];
            for (float[] fg : fangs) {
                facePoint(fg[0], fg[2], 0.105f, shellP, Shape.STANDARD, pL);
                facePoint(fg[1], fg[2], 0.105f, shellP, Shape.STANDARD, pR);
                facePoint(fg[3], fg[4], 0.105f, shellP, Shape.STANDARD, pTip);
                // 確保 CCW 正向繞序（上排尖牙向下指、下排尖牙向上指）
                if (fg[4] < fg[2]) {
                    putFaceQuad(pose, vc, pL, pTip, pR, pR, tarLip, fangAlpha);
                } else {
                    putFaceQuad(pose, vc, pL, pR, pTip, pTip, tarLip, fangAlpha);
                }
            }
        }
    }

    public static void emitTarrFace(PoseStack.Pose pose, VertexConsumer vc, Params shellP) {
        emitTarrFace(pose, vc, shellP, 0f);
    }

    private static void putColoredFaceQuad(PoseStack.Pose pose, VertexConsumer vc,
                                           float ax, float ay, float az, float ar, float ag, float ab,
                                           float bx, float by, float bz, float br, float bg, float bb,
                                           float cx, float cy, float cz, float cr, float cg, float cb,
                                           float dx, float dy, float dz, float dr, float dg, float db,
                                           float alpha) {
        vc.addVertex(pose, ax, ay, az).setColor(ar, ag, ab, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(pose, bx, by, bz).setColor(br, bg, bb, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(pose, cx, cy, cz).setColor(cr, cg, cb, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(pose, dx, dy, dz).setColor(dr, dg, db, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
    }

    private static void emitTarrEye(PoseStack.Pose pose, VertexConsumer vc, Params shellP,
                                    float cx, float cy, float rx, float ry, float tiltRad,
                                    float[] glowCol, float[] coreCol) {
        float cos = (float) Math.cos(tiltRad), sin = (float) Math.sin(tiltRad);
        emitTarrOval(pose, vc, shellP, cx, cy, rx * 1.28f, ry * 1.38f, cos, sin, 0.07f, glowCol, 0.48f);
        emitTarrOval(pose, vc, shellP, cx, cy, rx, ry, cos, sin, 0.10f, coreCol, 1.0f);
    }

    private static void emitTarrOval(PoseStack.Pose pose, VertexConsumer vc, Params shellP,
                                     float cx, float cy, float rx, float ry, float cos, float sin,
                                     float dz, float[] col, float alpha) {
        int seg = 12;
        float[] center = new float[3], p1 = new float[3], p2 = new float[3];
        facePoint(cx, cy, dz, shellP, Shape.STANDARD, center);
        for (int i = 0; i < seg; i++) {
            double a1 = 2 * Math.PI * i / seg;
            double a2 = 2 * Math.PI * (i + 1) / seg;
            float x1 = (float) (rx * Math.cos(a1)), y1 = (float) (ry * Math.sin(a1));
            float x2 = (float) (rx * Math.cos(a2)), y2 = (float) (ry * Math.sin(a2));
            // 壓平上緣呈現凶狠內斜半月眼
            if (y1 > ry * 0.25f) y1 = ry * 0.25f + (y1 - ry * 0.25f) * 0.25f;
            if (y2 > ry * 0.25f) y2 = ry * 0.25f + (y2 - ry * 0.25f) * 0.25f;
            facePoint(cx + x1 * cos - y1 * sin, cy + x1 * sin + y1 * cos, dz, shellP, Shape.STANDARD, p1);
            facePoint(cx + x2 * cos - y2 * sin, cy + x2 * sin + y2 * cos, dz, shellP, Shape.STANDARD, p2);
            putFaceQuad(pose, vc, center, p1, p2, p2, col, alpha);
        }
    }

    private static void emitTarrMaw(PoseStack.Pose pose, VertexConsumer vc, Params shellP,
                                    float[][] maw, float expand, float dz, float[] col, float alpha) {
        float[] a = new float[3], b = new float[3], c = new float[3], d = new float[3];
        for (int i = 0; i < maw.length - 1; i++) {
            float x0 = maw[i][0], ut0 = maw[i][1] + expand, lt0 = maw[i][2] - expand;
            float x1 = maw[i + 1][0], ut1 = maw[i + 1][1] + expand, lt1 = maw[i + 1][2] - expand;
            facePoint(x0, ut0, dz, shellP, Shape.STANDARD, a);
            facePoint(x1, ut1, dz, shellP, Shape.STANDARD, b);
            facePoint(x1, lt1, dz, shellP, Shape.STANDARD, c);
            facePoint(x0, lt0, dz, shellP, Shape.STANDARD, d);
            // 正向 CCW 繞序（確保 FULL_BRIGHT 純白不吃背面 0.4× 陰影）
            putFaceQuad(pose, vc, a, d, c, b, col, alpha);
        }
    }

    private static void putFaceQuad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                    float[] rgb, float alpha) {
        float[][] pts = {a, b, c, d};
        for (float[] p : pts) {
            vc.addVertex(pose, p[0], p[1], p[2])
              .setColor(rgb[0], rgb[1], rgb[2], alpha)
              .setUv(0.5f, 0.5f)
              .setOverlay(OverlayTexture.NO_OVERLAY)
              .setLight(LightCoordsUtil.FULL_BRIGHT)
              .setNormal(pose, 0f, 1f, 0f);
        }
    }

    // ---- 4. 臉貼在變形後的正面（§2.6A.3）------------------------------------------
    /** 臉空間（模型像素；原點 = 外殼正面中心、x = 觀看者的右邊、y 向上）→ 變形後外殼正面上的點，沿表面法線往前 dz。 */
    public static void facePoint(float fx, float fy, float dz, Params bp, float[] out) {
        facePoint(fx, fy, dz, bp, Shape.STANDARD, out);
    }

    public static void facePoint(float fx, float fy, float dz, Params bp, Shape shape, float[] out) {
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        float cx = shape == Shape.PUDDLE ? clamp(-fx * 1.06f, -5.8f, 5.8f) : clamp(-fx, -6, 6);
        float cy = shape == Shape.PUDDLE ? clamp(6.6f + fy * 0.88f, 3.2f, 11.4f) : clamp(6 + fy, 0, 12);
        float e = 0.05f;
        float[] p = new float[9], r = new float[3], d = new float[9];
        roundPoint(cx, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 0, 3);
        roundPoint(cx + e, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 3, 3);
        roundPoint(cx, cy + e, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 6, 3);
        deform(p, bp, shape, d);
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
