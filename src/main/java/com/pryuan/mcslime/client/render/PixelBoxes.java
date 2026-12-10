package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 在方塊實體渲染器裡畫「像素方塊」：座標以像素（1/16 格）計，每一面都是 16 texel／格（工法 G），
 * 超過 16 px 的面會切成多塊平鋪，所以 16×16 的貼圖不會被拉長。
 *
 * <p>貼圖直接綁定 {@code textures/block/*.png}（不經過方塊圖集），因此 .mcmeta 動畫不會自動播放；
 * 呼叫端用 {@link #frames(Identifier)} 查出動畫條有幾格，自己依時間選 {@code frame}。
 */
public final class PixelBoxes {
    private static final Map<Identifier, Integer> FRAMES = new ConcurrentHashMap<>();

    private PixelBoxes() {}

    /** 動畫條的格數（高 ÷ 寬）；讀 PNG 檔頭，讀不到就當作 1 格。 */
    public static int frames(Identifier texture) {
        return FRAMES.computeIfAbsent(texture, id -> {
            try {
                var res = Minecraft.getInstance().getResourceManager().getResource(id);
                if (res.isEmpty()) return 1;
                try (InputStream in = res.get().open()) {
                    byte[] h = in.readNBytes(24);
                    int w = ((h[16] & 0xFF) << 24) | ((h[17] & 0xFF) << 16) | ((h[18] & 0xFF) << 8) | (h[19] & 0xFF);
                    int ht = ((h[20] & 0xFF) << 24) | ((h[21] & 0xFF) << 16) | ((h[22] & 0xFF) << 8) | (h[23] & 0xFF);
                    return w > 0 ? Math.max(1, ht / w) : 1;
                }
            } catch (Exception e) {
                return 1;
            }
        });
    }

    /**
     * 軸對齊方塊（像素座標）。{@code frame}／{@code frames} 選動畫條的第幾格，{@code argb} 是頂點顏色（含透明度）。
     */
    public static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                           int light, int frame, int frames, int argb) {
        // 每一面：法向量、貼圖右方向 T_u、貼圖下方向 T_v（T_u × T_v = −n，頂點依 (0,0)(0,1)(1,1)(1,0) 逆時針）
        face(pose, vc, light, frame, frames, argb, 0, 0, 1, x0, x1, y1, y0, 'x', 'y', z1);   // south
        face(pose, vc, light, frame, frames, argb, 0, 0, -1, -x1, -x0, y1, y0, 'X', 'y', z0); // north
        face(pose, vc, light, frame, frames, argb, 1, 0, 0, -z1, -z0, y1, y0, 'Z', 'y', x1);  // east
        face(pose, vc, light, frame, frames, argb, -1, 0, 0, z0, z1, y1, y0, 'z', 'y', x0);   // west
        face(pose, vc, light, frame, frames, argb, 0, 1, 0, x0, x1, z0, z1, 'x', 'z', y1);    // up
        face(pose, vc, light, frame, frames, argb, 0, -1, 0, x0, x1, -z1, -z0, 'x', 'Z', y0); // down
    }

    /**
     * 一面：沿貼圖 u 方向的世界座標 [s0, s1]、沿 v 方向的 [t0, t1]（側面的 v 是 y，往下為正，所以 t0 = 上緣）。
     * 軸字母小寫＝正向、大寫＝反向；{@code fixed} 是這一面所在平面的座標。
     */
    private static void face(PoseStack.Pose pose, VertexConsumer vc, int light, int frame, int frames, int argb,
                             int nx, int ny, int nz, float s0, float s1, float t0, float t1, char ua, char va, float fixed) {
        boolean vIsY = va == 'y';
        // 側面：t 是 y，貼圖 v 從上緣往下，所以用 (−y)；上下面：t 是 z（或 −z）
        float v0 = vIsY ? -t0 : t0, v1 = vIsY ? -t1 : t1;
        for (float a = s0; a < s1; ) {
            float aEnd = Math.min(s1, (float) Math.floor(a / 16f) * 16f + 16f);
            for (float b = v0; b < v1; ) {
                float bEnd = Math.min(v1, (float) Math.floor(b / 16f) * 16f + 16f);
                float u0 = mod16(a) / 16f, u1 = u0 + (aEnd - a) / 16f;
                float vv0 = mod16(b) / 16f, vv1 = vv0 + (bEnd - b) / 16f;
                vv0 = (frame + vv0) / frames;
                vv1 = (frame + vv1) / frames;
                float[][] c = {
                        corner(ua, va, a, b, fixed), corner(ua, va, a, bEnd, fixed),
                        corner(ua, va, aEnd, bEnd, fixed), corner(ua, va, aEnd, b, fixed)};
                float[][] uv = {{u0, vv0}, {u0, vv1}, {u1, vv1}, {u1, vv0}};
                for (int k = 0; k < 4; k++) {
                    vc.addVertex(pose, c[k][0] / 16f, c[k][1] / 16f, c[k][2] / 16f)
                            .setColor(argb)
                            .setUv(uv[k][0], uv[k][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(pose, nx, ny, nz);
                }
                b = bEnd;
            }
            a = aEnd;
        }
    }

    /**
     * 軸對齊方塊，每面用指定的 UV（0..1，順序 south、north、east、west、up、down；null 的面不畫）。
     * 給工法 H 打包好的零件貼圖用（見 {@link PartModel}）；UV 方向和原版方塊模型的預設 UV 一致。
     */
    public static void uvBox(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                             float[][] uv, int light, int argb) {
        uvBox(pose, vc, x0, y0, z0, x1, y1, z1, uv, light, argb, null, null);
    }

    /**
     * 同上，元素有旋轉時：{@code rot} 是 3×3 旋轉矩陣（列優先，和方塊模型 rotation 的 Rz·Ry·Rx 一樣），
     * {@code origin} 是旋轉中心（像素）。蜂巢本體的斜板用這個。
     */
    public static void uvBox(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                             float[][] uv, int light, int argb, float[] rot, float[] origin) {
        uvFace(pose, vc, light, argb, uv[0], 0, 0, 1, x0, x1, -y1, -y0, 'x', 'y', z1, rot, origin);    // south
        uvFace(pose, vc, light, argb, uv[1], 0, 0, -1, -x1, -x0, -y1, -y0, 'X', 'y', z0, rot, origin); // north
        uvFace(pose, vc, light, argb, uv[2], 1, 0, 0, -z1, -z0, -y1, -y0, 'Z', 'y', x1, rot, origin);  // east
        uvFace(pose, vc, light, argb, uv[3], -1, 0, 0, z0, z1, -y1, -y0, 'z', 'y', x0, rot, origin);   // west
        uvFace(pose, vc, light, argb, uv[4], 0, 1, 0, x0, x1, z0, z1, 'x', 'z', y1, rot, origin);      // up
        uvFace(pose, vc, light, argb, uv[5], 0, -1, 0, x0, x1, -z1, -z0, 'x', 'Z', y0, rot, origin);   // down
    }

    private static void uvFace(PoseStack.Pose pose, VertexConsumer vc, int light, int argb, float[] uv,
                               int nx, int ny, int nz, float s0, float s1, float b0, float b1, char ua, char va, float fixed,
                               float[] rot, float[] origin) {
        if (uv == null) return;
        float[][] c = {corner(ua, va, s0, b0, fixed), corner(ua, va, s0, b1, fixed),
                corner(ua, va, s1, b1, fixed), corner(ua, va, s1, b0, fixed)};
        float[][] t = {{uv[0], uv[1]}, {uv[0], uv[3]}, {uv[2], uv[3]}, {uv[2], uv[1]}};
        float fnx = nx, fny = ny, fnz = nz;
        if (rot != null) {
            for (float[] p : c) {
                float px = p[0] - origin[0], py = p[1] - origin[1], pz = p[2] - origin[2];
                p[0] = rot[0] * px + rot[1] * py + rot[2] * pz + origin[0];
                p[1] = rot[3] * px + rot[4] * py + rot[5] * pz + origin[1];
                p[2] = rot[6] * px + rot[7] * py + rot[8] * pz + origin[2];
            }
            fnx = rot[0] * nx + rot[1] * ny + rot[2] * nz;
            fny = rot[3] * nx + rot[4] * ny + rot[5] * nz;
            fnz = rot[6] * nx + rot[7] * ny + rot[8] * nz;
        }
        for (int k = 0; k < 4; k++) {
            vc.addVertex(pose, c[k][0] / 16f, c[k][1] / 16f, c[k][2] / 16f)
                    .setColor(argb)
                    .setUv(t[k][0], t[k][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, fnx, fny, fnz);
        }
    }

    private static float mod16(float v) {
        float m = v % 16f;
        return m < 0 ? m + 16f : m;
    }

    /** 由貼圖座標 (s, t) 還原世界座標；側面的 t 是 −y。 */
    private static float[] corner(char ua, char va, float s, float t, float fixed) {
        float x = 0, y = 0, z = 0;
        // u 軸
        switch (ua) {
            case 'x' -> x = s;
            case 'X' -> x = -s;
            case 'z' -> z = s;
            case 'Z' -> z = -s;
            default -> { }
        }
        switch (va) {
            case 'y' -> y = -t;
            case 'z' -> z = t;
            case 'Z' -> z = -t;
            default -> { }
        }
        // 固定軸
        if (ua == 'x' || ua == 'X') {
            if (va == 'y') z = fixed; else y = fixed;
        } else {
            x = fixed;
        }
        return new float[]{x, y, z};
    }

    public static Identifier blockTexture(String name) {
        return Identifier.fromNamespaceAndPath("mcslime", "textures/block/" + name + ".png");
    }
}
