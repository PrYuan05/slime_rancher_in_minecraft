package com.pryuan.mcslime.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 方塊實體渲染器畫的「零件模型」（工法 H）：會動的部分（蜂巢本體、和諧鐘的環和球）也用 tools/ssbrush_baker.py
 * 打包零重疊 UV、用世界座標著色，輸出成一般的方塊模型 JSON {@code assets/mcslime/models/part/<名稱>.json}。
 * 這裡讀那個 JSON 的 elements（from／to 與每面的 uv），交給 {@link PixelBoxes#uvBox} 畫；貼圖由呼叫端選
 * （同一份 UV 可以配不同顏色的貼圖）。元素可以有旋轉：單軸 {axis, angle} 或三軸 {x, y, z}（Rz·Ry·Rx，和方塊模型一樣），
 * 不支援 rescale。
 * 比 -16～32 還大的零件放 {@code assets/mcslime/part_models/}，用 {@link #large} 讀：遊戲會把 {@code models/} 底下全部當方塊模型載入，
 * 超過範圍就報錯。
 */
public final class PartModel {
    private static final Map<String, PartModel> CACHE = new ConcurrentHashMap<>();
    private static final String[] FACES = {"south", "north", "east", "west", "up", "down"};

    /** 一個方塊：像素座標，與每面的 UV（0..1，順序同 {@link #FACES}；被剔除的面是 null）。 */
    public record Box(float x0, float y0, float z0, float x1, float y1, float z1, float[][] uv, float[] rot, float[] origin) {}

    private final List<Box> boxes;

    private PartModel(List<Box> boxes) {
        this.boxes = boxes;
    }

    public List<Box> boxes() {
        return boxes;
    }

    public static PartModel get(String name) {
        return CACHE.computeIfAbsent("models/part/" + name, PartModel::load);
    }

    /** A part past the bounds of the game's own models, from {@code part_models/}, where the game does not look. */
    public static PartModel large(String name) {
        return CACHE.computeIfAbsent("part_models/" + name, PartModel::load);
    }

    private static PartModel load(String path) {
        Identifier id = McSlimeMod.id(path + ".json");
        List<Box> out = new ArrayList<>();
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) {
                McSlimeMod.LOGGER.warn("Missing part model {}", id);
                return new PartModel(out);
            }
            try (Reader r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                for (JsonElement e : root.getAsJsonArray("elements")) {
                    JsonObject el = e.getAsJsonObject();
                    JsonArray f = el.getAsJsonArray("from"), t = el.getAsJsonArray("to");
                    JsonObject faces = el.getAsJsonObject("faces");
                    float[][] uv = new float[6][];
                    for (int i = 0; i < 6; i++) {
                        if (faces == null || !faces.has(FACES[i])) continue;
                        JsonArray u = faces.getAsJsonObject(FACES[i]).getAsJsonArray("uv");
                        if (u == null) continue;
                        uv[i] = new float[]{u.get(0).getAsFloat() / 16f, u.get(1).getAsFloat() / 16f,
                                u.get(2).getAsFloat() / 16f, u.get(3).getAsFloat() / 16f};
                    }
                    float[] rot = null, origin = null;
                    if (el.has("rotation")) {
                        JsonObject rc = el.getAsJsonObject("rotation");
                        JsonArray o = rc.getAsJsonArray("origin");
                        origin = new float[]{o.get(0).getAsFloat(), o.get(1).getAsFloat(), o.get(2).getAsFloat()};
                        if (rc.has("axis")) {
                            float a = rc.get("angle").getAsFloat();
                            String ax = rc.get("axis").getAsString();
                            rot = euler(ax.equals("x") ? a : 0, ax.equals("y") ? a : 0, ax.equals("z") ? a : 0);
                        } else {
                            rot = euler(rc.has("x") ? rc.get("x").getAsFloat() : 0, rc.has("y") ? rc.get("y").getAsFloat() : 0,
                                    rc.has("z") ? rc.get("z").getAsFloat() : 0);
                        }
                    }
                    out.add(new Box(f.get(0).getAsFloat(), f.get(1).getAsFloat(), f.get(2).getAsFloat(),
                            t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat(), uv, rot, origin));
                }
            }
        } catch (Exception ex) {
            McSlimeMod.LOGGER.warn("Failed to read part model {}", id, ex);
        }
        return new PartModel(out);
    }

    /** Rz·Ry·Rx（度），列優先 3×3；和 tools/ssbrush_baker.py 的 rotation_of 一樣。 */
    private static float[] euler(float xd, float yd, float zd) {
        double x = Math.toRadians(xd), y = Math.toRadians(yd), z = Math.toRadians(zd);
        double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
        double[][] rx = {{1, 0, 0}, {0, cx, -sx}, {0, sx, cx}};
        double[][] ry = {{cy, 0, sy}, {0, 1, 0}, {-sy, 0, cy}};
        double[][] rz = {{cz, -sz, 0}, {sz, cz, 0}, {0, 0, 1}};
        double[][] m = mul(rz, mul(ry, rx));
        float[] out = new float[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) out[i * 3 + j] = (float) m[i][j];
        return out;
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] m = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) m[i][j] += a[i][k] * b[k][j];
        return m;
    }

    /** 一個角：像素座標和貼圖座標（0..1）。 */
    public interface Corner {
        void at(float x, float y, float z, float u, float v);
    }

    /** 每一面的四個角，順序同 {@link #FACES}；4、2、1 代表 x、y、z 在大的那一側。 */
    private static final int[][] CORNERS = {{3, 1, 5, 7}, {6, 4, 0, 2}, {7, 5, 4, 6}, {2, 0, 1, 3}, {2, 3, 7, 6}, {1, 0, 4, 5}};

    /** 一個方塊所有面的角，一面四個，自己的旋轉已經算進去；順序和 {@link #render} 畫的一樣。給要自己決定亮度和法線的渲染器用。 */
    public static void corners(Box b, Corner out) {
        for (int f = 0; f < 6; f++) {
            float[] uv = b.uv[f];
            if (uv == null) continue;
            for (int i = 0; i < 4; i++) {
                int c = CORNERS[f][i];
                float x = (c & 4) != 0 ? b.x1 : b.x0, y = (c & 2) != 0 ? b.y1 : b.y0, z = (c & 1) != 0 ? b.z1 : b.z0;
                if (b.rot != null) {
                    float[] m = b.rot, o = b.origin;
                    float dx = x - o[0], dy = y - o[1], dz = z - o[2];
                    x = m[0] * dx + m[1] * dy + m[2] * dz + o[0];
                    y = m[3] * dx + m[4] * dy + m[5] * dz + o[1];
                    z = m[6] * dx + m[7] * dy + m[8] * dz + o[2];
                }
                out.at(x, y, z, uv[i < 2 ? 0 : 2], uv[i == 0 || i == 3 ? 1 : 3]);
            }
        }
    }

    /** 畫整個零件（像素座標，跟方塊模型一樣 0..16 = 一格）。 */
    public void render(PoseStack.Pose pose, VertexConsumer vc, int light, int argb) {
        for (Box b : boxes) {
            PixelBoxes.uvBox(pose, vc, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1, b.uv, light, argb, b.rot, b.origin);
        }
    }
}
