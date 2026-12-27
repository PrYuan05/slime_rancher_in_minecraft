package com.pryuan.mcslime.mechanic.gigi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Gigi's windows, and only hers, get her own look; its pictures are the size the game is told. */
class GigiWindowTest {
    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static CommonDialogData titled(Component title, boolean closes) {
        return new CommonDialogData(title, Optional.empty(), closes, false, DialogAction.CLOSE, List.of(), List.of());
    }

    @Test
    void allHerWindowsAndNoOthers() {
        MultiActionDialog atTheLamp = GigiProjectorTalk.window(GigiPlaces.DREAM, Component.empty(), 0);
        for (MultiActionDialog hers : List.of(atTheLamp, GigiTalk.question(), CoreFightTalk.question(CoreFightTalk.Talk.READY), CoreFightTalk.question(CoreFightTalk.Talk.READY_AGAIN)))
            assertTrue(GigiWindow.isHers(hers));
        Component name = Component.translatable(GigiWindow.NAME);
        assertFalse(GigiWindow.isHers(new MultiActionDialog(titled(Component.literal("Gigi"), true), atTheLamp.actions(), Optional.empty(), 1)));
        assertFalse(GigiWindow.isHers(new MultiActionDialog(titled(name, false), atTheLamp.actions(), Optional.empty(), 1)), "one that cannot be closed");
        assertFalse(GigiWindow.isHers(new NoticeDialog(titled(name, true), NoticeDialog.DEFAULT_ACTION)));
    }

    @Test
    void picturesFitTheirDescription() throws Exception {
        Path at = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(at.resolve("src/main/java"))) at = at.getParent();
        at = at.resolve("src/main/resources/assets/mcslime/textures/gui/sprites/gigi");
        for (String name : List.of("answer", "answer_chosen", "box", "name")) {
            BufferedImage im = ImageIO.read(at.resolve(name + ".png").toFile());
            JsonObject cut = JsonParser.parseString(Files.readString(at.resolve(name + ".png.mcmeta"))).getAsJsonObject().getAsJsonObject("gui").getAsJsonObject("scaling");
            assertEquals("nine_slice", cut.get("type").getAsString());
            assertEquals(cut.get("width").getAsInt(), im.getWidth());
            assertEquals(cut.get("height").getAsInt(), im.getHeight());
            int border = cut.get("border").getAsInt();
            for (int y = 0; y < im.getHeight(); y++) for (int x = border; x < im.getWidth() - border; x++)
                assertEquals(im.getRGB(border, y), im.getRGB(x, y), name + ": the middle is stretched, so its columns are alike");
        }
        BufferedImage pointer = ImageIO.read(at.resolve("pointer.png").toFile());
        assertEquals(10, pointer.getWidth());
        assertEquals(14, pointer.getHeight());
    }
}
