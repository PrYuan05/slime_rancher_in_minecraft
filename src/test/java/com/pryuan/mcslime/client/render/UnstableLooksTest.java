package com.pryuan.mcslime.client.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.client.model.EvenlyLitItemModel;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 不穩定的水果、蔬菜、雞、plort：檔案齊全、尺寸是 2 的次方；會發亮的東西不管轉到哪個方向，每一面都一樣亮。 */
class UnstableLooksTest {
    private static final Path ASSETS = root().resolve("src/main/resources/assets/mcslime");

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    private static JsonObject json(String rel) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(rel))).getAsJsonObject();
    }

    private static BufferedImage picture(String id) throws IOException {
        BufferedImage im = ImageIO.read(ASSETS.resolve("textures/" + id.replace("mcslime:", "") + ".png").toFile());
        assertTrue(Integer.bitCount(im.getWidth()) == 1 && Integer.bitCount(im.getHeight()) == 1, id + " is " + im.getWidth() + "x" + im.getHeight());
        return im;
    }

    /** 每種外觀：格子裡是 16x16 的平面圖示（Vacpack 直接讀 textures/item/unstable_*.png），其他地方是自己會亮的立體模型。 */
    @Test
    void everyLookIsComplete() throws IOException {
        for (String look : new String[]{"unstable_fruit", "unstable_veggie", "unstable_meat", "unstable_plort"}) {
            JsonObject item = json("items/" + look + ".json").getAsJsonObject("model");
            String text = item.toString();
            String solidPart = "{\"type\":\"mcslime:evenly_lit\",\"model\":\"mcslime:item/" + look + "_3d\"}";
            assertTrue(text.contains(solidPart), look + ": " + text);
            assertEquals("mcslime:item/" + look + "_3d", EvenlyLitItemModel.Unbaked.MAP_CODEC.codec()
                    .parse(JsonOps.INSTANCE, JsonParser.parseString(solidPart)).getOrThrow().plain().model().toString());
            JsonObject slot = item.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("gui", slot.getAsJsonArray("when").get(0).getAsString());
            assertEquals("mcslime:item/" + look, slot.getAsJsonObject("model").get("model").getAsString());
            assertEquals("mcslime:item/" + look, json("models/item/" + look + ".json").getAsJsonObject("textures").get("layer0").getAsString());
            assertEquals(16, picture("mcslime:item/" + look).getWidth());

            JsonObject solid = json("models/item/" + look + "_3d.json");
            for (var t : solid.getAsJsonObject("textures").entrySet()) picture(t.getValue().getAsString());
            solid.getAsJsonArray("elements").forEach(e -> assertEquals(15, e.getAsJsonObject().get("light_emission").getAsInt(), look));
        }
        assertEquals(64, picture("mcslime:entity/chicken/unstable_hen").getWidth());
    }

    /** core/light.glsl：兩盞斜上方的燈，0.4 + 0.6 倍；1 就是貼圖原本的顏色。 */
    private static float light(float[] v) {
        Vector3f n = new Vector3f(v[8], v[9], v[10]);
        float a = new Vector3f(0.2F, 1.0F, -0.7F).normalize().dot(n), b = new Vector3f(-0.2F, 1.0F, 0.7F).normalize().dot(n);
        return Math.min(1.0F, (Math.max(0.0F, a) + Math.max(0.0F, b)) * 0.6F + 0.4F);
    }

    /** 掉在地上轉一圈、被吸走時拉長：立體模型的六個方向都是 1。同樣的面不處理就會有暗面。 */
    @Test
    void itemsAreEvenlyLit() {
        float darkest = 1.0F;
        for (int yaw = 0; yaw < 360; yaw += 15) {
            PoseStack ps = new PoseStack();
            ps.translate(3.0F, -1.0F, 2.0F);
            ps.scale(0.7F, 0.95F, 0.7F);
            ps.rotateDegrees(Axis.YP, yaw);
            for (Direction d : Direction.values()) {
                Vector3f o = new Vector3f();
                BakedQuad q = new BakedQuad(o, o, o, o, 0L, 0L, 0L, 0L, d, MATERIAL);
                SlimeDrawCullTest.Rec plain = new SlimeDrawCullTest.Rec(), even = new SlimeDrawCullTest.Rec();
                plain.putBakedQuad(ps.last(), q, new QuadInstance());
                even.putBakedQuad(ps.last(), EvenlyLitItemModel.skyward(q), new QuadInstance());
                for (float[] v : plain.all()) darkest = Math.min(darkest, light(v));
                for (float[] v : even.all()) assertEquals(1.0F, light(v), 1e-4F, d + " at " + yaw);
            }
        }
        assertTrue(darkest < 0.5F, "the plain faces should be shaded: " + darkest);
    }

    private static final BakedQuad.MaterialInfo MATERIAL = new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 15, true);

    private static float[][] draw(ChickenModel hen, ChickenRenderState state, float yaw) {
        PoseStack ps = new PoseStack();
        ps.rotateDegrees(Axis.YP, yaw);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        SlimeDrawCullTest.Rec out = new SlimeDrawCullTest.Rec();
        hen.setupAnim(state);
        hen.renderToBuffer(ps, out, 0x00F000F0, 0, -1);
        return out.all();
    }

    /** 活的母雞走路、轉頭、拍翅膀：形狀和貼圖位置跟普通母雞完全一樣，只有每一面都是 1；普通母雞自己不受影響。 */
    @Test
    void theHenIsEvenlyLitInEveryPose() {
        var layer = SRChickenRenderer.SRRoundHenModel.createLayer(SRChickenEntity.HEN_HEN);
        ChickenModel plain = new SRChickenRenderer.SRRoundHenModel(layer.bakeRoot()), glowing = new SRChickenRenderer.GlowingHenModel(layer.bakeRoot());
        float darkest = 1.0F;
        for (int k = 0; k < 48; k++) {
            ChickenRenderState s = new ChickenRenderState();
            s.xRot = -40 + k * 7 % 80;
            s.yRot = -75 + k * 31 % 150;
            s.walkAnimationPos = k * 0.9F;
            s.walkAnimationSpeed = k % 5 * 0.25F;
            s.flap = k * 0.45F;
            s.flapSpeed = k % 2;
            float[][] a = draw(plain, s, k * 37), b = draw(glowing, s, k * 37);
            assertEquals(a.length, b.length);
            for (int i = 0; i < a.length; i++) {
                assertArrayEquals(java.util.Arrays.copyOf(a[i], 8), java.util.Arrays.copyOf(b[i], 8), 1e-6F);
                assertEquals(1.0F, light(b[i]), 1e-4F, "pose " + k + ", vertex " + i);
                darkest = Math.min(darkest, light(a[i]));
            }
        }
        assertTrue(darkest < 0.5F, "the plain hen should be shaded: " + darkest);
    }

    /** 發亮的母雞只畫朝外的一面，所以薄片（雞冠、翅膀、尾巴）兩側都要有自己的面，而且朝外。 */
    @Test
    void thinPartsHaveBothSides() {
        int[] thin = {0};
        SRChickenRenderer.SRRoundHenModel.createLayer(SRChickenEntity.HEN_HEN).bakeRoot().visit(new PoseStack(), (pose, path, index, cube) -> {
            if (cube.minX != cube.maxX && cube.minZ != cube.maxZ) return;
            thin[0]++;
            int area = 0;
            Vector3f sum = new Vector3f();
            for (ModelPart.Polygon p : cube.polygons) {
                Vector3f[] c = new Vector3f[4];
                for (int i = 0; i < 4; i++) c[i] = new Vector3f(p.vertices()[i].x(), p.vertices()[i].y(), p.vertices()[i].z());
                Vector3f n = c[1].sub(c[0], new Vector3f()).cross(c[2].sub(c[0], new Vector3f()));
                if (n.length() < 1e-3F) continue;
                area++;
                assertTrue(n.normalize().dot(p.normal()) > 0.99F, path + " " + index + " turned inside out");
                sum.add(p.normal());
            }
            assertEquals(2, area, path);
            assertEquals(0.0F, sum.length(), 1e-6F, path);
        });
        assertEquals(6, thin[0], "comb, wattle, tail, fan and two wings");
    }
}
