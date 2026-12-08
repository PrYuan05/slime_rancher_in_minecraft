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
 * （同一份 UV 可以配不同顏色的貼圖）。零件模型不能有旋轉元素。
 */
public final class PartModel {
    private static final Map<String, PartModel> CACHE = new ConcurrentHashMap<>();
    private static final String[] FACES = {"south", "north", "east", "west", "up", "down"};

    /** 一個方塊：像素座標，與每面的 UV（0..1，順序同 {@link #FACES}；被剔除的面是 null）。 */
    public record Box(float x0, float y0, float z0, float x1, float y1, float z1, float[][] uv) {}

    private final List<Box> boxes;

    private PartModel(List<Box> boxes) {
        this.boxes = boxes;
    }

    public List<Box> boxes() {
        return boxes;
    }

    public static PartModel get(String name) {
        return CACHE.computeIfAbsent(name, PartModel::load);
    }

    private static PartModel load(String name) {
        Identifier id = McSlimeMod.id("models/part/" + name + ".json");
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
                    out.add(new Box(f.get(0).getAsFloat(), f.get(1).getAsFloat(), f.get(2).getAsFloat(),
                            t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat(), uv));
                }
            }
        } catch (Exception ex) {
            McSlimeMod.LOGGER.warn("Failed to read part model {}", id, ex);
        }
        return new PartModel(out);
    }

    /** 畫整個零件（像素座標，跟方塊模型一樣 0..16 = 一格）。 */
    public void render(PoseStack.Pose pose, VertexConsumer vc, int light, int argb) {
        for (Box b : boxes) {
            PixelBoxes.uvBox(pose, vc, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1, b.uv, light, argb);
        }
    }
}
