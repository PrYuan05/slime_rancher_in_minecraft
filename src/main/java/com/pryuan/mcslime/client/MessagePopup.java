package com.pryuan.mcslime.client;

import com.pryuan.mcslime.mixin.client.HudMessageAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;

/**
 * The vanilla line above the hotbar (sendOverlayMessage: ours, vanilla's and other mods') as a cream card at the top of
 * the screen, in the look of WeatherAlertClient. Vanilla still keeps the message and its 3 seconds; only the drawing is
 * ours. The Vacpack's name label used to cover that line, and a long one ran off both sides of the screen.
 */
public final class MessagePopup {
    /** Dev captures only: true draws vanilla's line again, for the "before" photo. */
    public static boolean debugVanilla;

    private static Component message;
    private static int wrappedFor;
    private static List<FormattedCharSequence> lines = List.of();
    private static int textWidth;
    private static float slide, x, y;
    private static int bossBottom;
    private static MessagePopupLayout.Box rest;

    private MessagePopup() {}

    /** For the capture log: where the card is and how far it has slid in. */
    public static String state() {
        return "slide " + slide + ", x " + x + ", y " + y + ", " + lines.size() + " lines, text " + textWidth + " wide";
    }

    /** Whether the message or another card at the top middle is on this part of the screen (the beacon marker then goes). */
    public static boolean coversTop(int guiWidth, float x0, float y0, float x1, float y1) {
        int cards = Math.max(bossBottom, Math.max(WeatherAlertClient.bottom(), TargetInfoHud.bottom()));
        return MessagePopupLayout.covers(guiWidth, cards, slide > 0.0F ? rest : null, x0, y0, x1, y1);
    }

    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.BOSS_OVERLAY)) bossBottom = 0;
        else if (!debugVanilla && event.getName().equals(VanillaGuiLayers.OVERLAY_MESSAGE)) event.setCanceled(true);
    }

    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        bossBottom = event.getY() + 5;   // the bar is 5 px high, its name is above it
    }

    public static void render(GuiGraphicsExtractor gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        HudMessageAccessor hud = (HudMessageAccessor) mc.gui.hud;
        int ticksLeft = hud.mcslime$ticksLeft();
        Component now = hud.mcslime$message();
        if (ticksLeft <= 0 || now == null || mc.gui.hud.isHidden() || debugVanilla) {
            slide = 0.0F;
            return;
        }
        int w = gui.guiWidth(), h = gui.guiHeight();
        if (now != message || wrappedFor != w) wrap(mc, now, w, h);

        float passed = delta.getGameTimeDeltaTicks();
        boolean fresh = slide <= 0.0F;
        slide = MessagePopupLayout.slide(slide, ticksLeft - delta.getGameTimeDeltaPartialTick(false), passed);
        int under = Math.max(bossBottom, Math.max(WeatherAlertClient.bottom(), TargetInfoHud.bottom()));
        MessagePopupLayout.Box box = MessagePopupLayout.place(w, h, textWidth, lines.size(), under);
        rest = box;
        // glide when a card above comes or goes; a new message starts in its own place
        float follow = fresh ? 1.0F : Math.min(1.0F, passed * 0.4F);
        x += (box.x0() - x) * follow;
        y += (box.y0() - y) * follow;

        int cw = box.x1() - box.x0(), ch = box.y1() - box.y0();
        float away = 1.0F - slide;
        int x0 = Math.round(x), y0 = Math.round(y - (y + ch + 4) * away * away * away);
        draw(gui, mc, x0, y0, x0 + cw, y0 + ch);
    }

    private static void draw(GuiGraphicsExtractor gui, Minecraft mc, int x0, int y0, int x1, int y1) {
        SrDraw.card(gui, x0, y0, x1, y1, 7, SrDraw.darken(SrDraw.TEAL, 0.75F), SrDraw.CREAM);
        SrDraw.roundBox(gui, x0 + 1, y0 + 1, x0 + 26, y1 - 1, 6, SrDraw.TEAL);
        gui.fill(x0 + 21, y0 + 1, x0 + 27, y1 - 1, SrDraw.CREAM);
        int mid = (y0 + y1) / 2;
        gui.fill(x0 + 10, mid - 6, x0 + 12, mid + 2, SrDraw.WHITE);
        gui.fill(x0 + 10, mid + 4, x0 + 12, mid + 6, SrDraw.WHITE);
        int ty = y0 + (y1 - y0 - lines.size() * MessagePopupLayout.LINE) / 2 + 1;
        for (FormattedCharSequence line : lines) {
            gui.text(mc.font, line, x0 + MessagePopupLayout.PAD + MessagePopupLayout.BADGE, ty, SrDraw.BROWN, false);
            ty += MessagePopupLayout.LINE;
        }
    }

    /** Only when the text (or the screen) changes: a message sent again every tick keeps its card and its lines. */
    private static void wrap(Minecraft mc, Component now, int guiWidth, int guiHeight) {
        boolean same = wrappedFor == guiWidth && now.equals(message);
        message = now;
        wrappedFor = guiWidth;
        if (same) return;
        List<FormattedCharSequence> split = mc.font.split(now, MessagePopupLayout.textWidth(guiWidth));
        if (MessagePopupLayout.tooTall(split.size(), guiHeight)) {
            split = mc.font.split(now, MessagePopupLayout.wideTextWidth(guiWidth));
        }
        textWidth = split.stream().mapToInt(mc.font::width).max().orElse(0);
        lines = split.stream().map(MessagePopup::darkened).toList();
    }

    private static FormattedCharSequence darkened(FormattedCharSequence line) {
        return sink -> line.accept((index, style, codepoint) -> {
            TextColor colour = style.getColor();
            return sink.accept(index, colour == null ? style : style.withColor(MessagePopupLayout.ink(colour.getValue())), codepoint);
        });
    }
}
