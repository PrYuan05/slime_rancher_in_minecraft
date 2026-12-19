package com.pryuan.mcslime.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.client.render.LabyrinthWaterGateGlass;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The water gate's glass (the user: 「直接改成一整面是同一個元素然後給它擺好完整的連接玻璃」): each pane one element
 * whose texture lives outside the block atlas (textures/misc), so it must be the renderer that binds it.
 * Checks that the texture the renderer binds exists, is the one the part model names, is a power of two, holds 16
 * texels a block once drawn 8 times bigger, and that no block or item model reaches the glass (it would come out
 * purple and black, as the atlas does not hold it).
 */
public class LabyrinthWaterGateGlassTest {
    private static final Path ROOT = root();
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/mcslime");
    private static final float SCALE = 8.0F;   // LabyrinthWaterGateRenderer.SCALE: parts are authored at 1/8

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    @Test
    void rendererTexturesAreTheModelsAndExist() throws IOException {
        assertEquals(LabyrinthWaterGateGlass.texture("upper"), LabyrinthWaterGateGlass.UPPER);
        assertEquals(LabyrinthWaterGateGlass.texture("lower"), LabyrinthWaterGateGlass.LOWER);
        for (String pane : LabyrinthWaterGateGlass.PANES) {
            Identifier tex = LabyrinthWaterGateGlass.texture(pane);
            assertEquals("mcslime", tex.getNamespace());
            Path png = ROOT.resolve("src/main/resources/assets/mcslime").resolve(tex.getPath());
            assertTrue(Files.exists(png), "the renderer binds a texture that is not there: " + png);
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img, png.toString());
            assertEquals(0, img.getWidth() & (img.getWidth() - 1), pane + ": width not a power of two");
            assertEquals(0, img.getHeight() & (img.getHeight() - 1), pane + ": height not a power of two");

            JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve("models/part/"
                    + LabyrinthWaterGateGlass.partModel(pane) + ".json"))).getAsJsonObject();
            // the part model names the same texture (mcslime:misc/x = textures/misc/x.png)
            String g = model.getAsJsonObject("textures").get("g").getAsString();
            assertEquals("textures/" + g.substring(g.indexOf(':') + 1) + ".png", tex.getPath(), pane + ": model and renderer differ");
            var els = model.getAsJsonArray("elements");
            assertEquals(1, els.size(), pane + ": a pane is one element");
            JsonObject el = els.get(0).getAsJsonObject();
            float w = (el.getAsJsonArray("to").get(0).getAsFloat() - el.getAsJsonArray("from").get(0).getAsFloat()) * SCALE;
            float h = (el.getAsJsonArray("to").get(1).getAsFloat() - el.getAsJsonArray("from").get(1).getAsFloat()) * SCALE;
            for (String face : new String[]{"north", "south"}) {
                var uv = el.getAsJsonObject("faces").getAsJsonObject(face).getAsJsonArray("uv");
                float du = Math.abs(uv.get(2).getAsFloat() - uv.get(0).getAsFloat()) / 16 * img.getWidth();
                float dv = Math.abs(uv.get(3).getAsFloat() - uv.get(1).getAsFloat()) / 16 * img.getHeight();
                // one texel a game pixel = 16 a block, the same across and down (not stretched)
                assertEquals(w, du, 1e-3, pane + " " + face + ": texels across");
                assertEquals(h, dv, 1e-3, pane + " " + face + ": texels down");
            }
        }
    }

    @Test
    void noBlockOrItemModelDrawsTheGlass() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String dir : new String[]{"blockstates", "items", "models/block", "models/item"}) {
            Path d = ASSETS.resolve(dir);
            if (!Files.isDirectory(d)) continue;
            try (var walk = Files.walk(d)) {
                for (Path f : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                    String s = Files.readString(f);
                    for (String pane : LabyrinthWaterGateGlass.PANES)
                        if (s.contains(LabyrinthWaterGateGlass.partModel(pane)) || s.contains("misc/labyrinth_water_gate_glass_" + pane))
                            bad.add(ASSETS.relativize(f) + " -> " + pane);
                }
            }
        }
        assertTrue(bad.isEmpty(), "the gate glass is not in the block atlas; only LabyrinthWaterGateRenderer may draw it: " + bad);
    }
}
