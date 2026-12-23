package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * SR2-style weather popup: a cream card that drops in at the top of the screen with the weather's diamond icon,
 * its name and strength arrows, and the message, then slides back up. Replaces the old action-bar line.
 */
public final class WeatherAlertClient {
    private static final int SLIDE = 8, HOLD = 110, WIDTH = 210;

    private static String messageKey = null;
    private static String weatherId = "clear";
    private static int intensity = 0;
    private static long shownAt = 0;
    private static int bottom = 0;

    private WeatherAlertClient() {}

    public static void show(String key, String weather, int lvl) {
        messageKey = key;
        weatherId = weather;
        intensity = lvl;
        Minecraft mc = Minecraft.getInstance();
        shownAt = mc.level != null ? mc.level.getGameTime() : 0;
    }

    /** Lower edge of the card as last drawn, 0 when there is none (MessagePopup goes below it). */
    static int bottom() {
        return bottom;
    }

    static int accent(String id) {
        return switch (id) {
            case "pollen" -> 0xFFF4B430;
            case "storm" -> 0xFF8B6FE8;
            case "aurora" -> 0xFF2C9FD0;
            case "slimefall" -> 0xFFF26A9C;
            case "rain" -> 0xFF4E8FF2;
            case "wind" -> 0xFF3CC09E;
            case "snow" -> 0xFF74B0EA;
            default -> 0xFFD6C391;
        };
    }

    public static void render(GuiGraphicsExtractor gui, Minecraft mc) {
        bottom = 0;
        if (messageKey == null || mc.level == null) return;
        float age = mc.level.getGameTime() - shownAt + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (age < 0 || age > HOLD + 2 * SLIDE) {
            messageKey = null;
            return;
        }
        float in = Math.min(1.0F, age / SLIDE), out = Math.min(1.0F, Math.max(0.0F, (HOLD + 2 * SLIDE - age) / SLIDE));
        float t = Math.min(in, out);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);

        boolean peak = messageKey.endsWith(".peak");
        Component title = Component.translatable("weather.mcslime.name." + weatherId + (peak ? ".peak" : ""));
        List<FormattedCharSequence> lines = mc.font.split(Component.translatable(messageKey), WIDTH - 54);
        int h = Math.max(42, 22 + lines.size() * 10 + 6);
        int x0 = (gui.guiWidth() - WIDTH) / 2;
        int y0 = Math.round(-h - 4 + (h + 12) * ease);
        bottom = Math.max(0, y0 + h);
        int acc = accent(weatherId);

        SrDraw.card(gui, x0, y0, x0 + WIDTH, y0 + h, 7, SrDraw.darken(acc, 0.75F), SrDraw.CREAM);
        SrDraw.roundBox(gui, x0 + 1, y0 + 1, x0 + 46, y0 + h - 1, 6, acc);
        SrDraw.roundBox(gui, x0 + 40, y0 + 1, x0 + 46, y0 + h - 1, 0, SrDraw.CREAM);

        Identifier tex = McSlimeMod.id("textures/gui/weather/" + weatherId + ".png");
        int iy = y0 + (h - 32) / 2;
        if (mc.getResourceManager().getResource(tex).isPresent()) {
            gui.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x0 + 6, iy, 0.0F, 0.0F, 32, 32, 32, 32, 32, 32);
        }
        int tx = x0 + 50;
        gui.text(mc.font, title, tx, y0 + 7, SrDraw.darken(acc, 0.6F), false);
        if (intensity > 0) {   // strength arrows side by side after the name
            int ax = tx + mc.font.width(title) + 5;
            for (int i = 0; i < intensity; i++) McSlimeHudOverlay.strengthArrow(gui, ax + i * 7, y0 + 8, intensity);
        }
        SrDraw.roundBox(gui, tx, y0 + 18, x0 + WIDTH - 8, y0 + 19, 0, SrDraw.CREAM_D);
        int ly = y0 + 23;
        for (FormattedCharSequence line : lines) {
            gui.text(mc.font, line, tx, ly, SrDraw.BROWN, false);
            ly += 10;
        }
    }
}
