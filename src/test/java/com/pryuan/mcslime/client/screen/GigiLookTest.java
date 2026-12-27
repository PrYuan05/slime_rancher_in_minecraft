package com.pryuan.mcslime.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Every line with a look of its own is one she says, and every part of a look is in the picture where the game takes it from. */
class GigiLookTest {
    private static Path assets() {
        Path at = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(at.resolve("src/main/java"))) at = at.getParent();
        return at.resolve("src/main/resources/assets/mcslime");
    }

    @Test
    void linesAreHers() throws Exception {
        for (String tongue : List.of("en_us", "zh_tw")) {
            JsonObject words = JsonParser.parseString(Files.readString(assets().resolve("lang/" + tongue + ".json"))).getAsJsonObject();
            for (String key : GigiLook.LOOKS.keySet()) assertTrue(words.has(key), tongue + " " + key);
        }
        assertEquals(GigiLook.CALM, GigiLook.of(Component.translatable("dialogue.mcslime.gigi.projector.go.bell")), "a line without a look");
        assertEquals(GigiLook.CALM, GigiLook.of(Component.literal("?")));
        assertEquals(GigiLook.Body.WAVE, GigiLook.of(Component.translatable("dialogue.mcslime.gigi.projector.hello")).body());
    }

    @Test
    void everyPartIsPainted() throws Exception {
        BufferedImage im = ImageIO.read(assets().resolve("textures/gui/gigi_portrait.png").toFile());
        assertEquals(512, im.getWidth());
        assertEquals(512, im.getHeight());
        for (int i = 0; i < 8; i++) assertTrue(painted(im, i % 4 * GigiLook.WIDTH, i / 4 * GigiLook.HEIGHT, GigiLook.WIDTH, GigiLook.HEIGHT) > 100, "body " + i);
        int parts = GigiLook.Eyes.values().length + GigiLook.Brow.values().length + GigiLook.Mouth.values().length;
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < parts; i++) assertTrue(painted(im, i * 32, 372 + row * 24, 32, 24) > 4, "face " + row + " " + i);
            assertEquals(0, painted(im, parts * 32, 372 + row * 24, 512 - parts * 32, 24), "nothing after the last");
        }
    }

    private static int painted(BufferedImage im, int x, int y, int w, int h) {
        int n = 0;
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) if (im.getRGB(i, j) >>> 24 != 0) n++;
        return n;
    }
}
