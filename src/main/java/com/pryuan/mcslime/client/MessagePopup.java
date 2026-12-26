package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mixin.client.HudMessageAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.BitSet;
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
    private static List<KeyMessage.Line> lines = List.of();
    /** The message's keys, null when it names none, and their pictures as the lines were made. */
    private static KeyMessage keys;
    private static List<KeyIcons.Icon> icons = List.of();
    private static int textWidth;
    private static float slide, x, y;
    private static int bossBottom;
    private static MessagePopupLayout.Box rest;
    private static final MessagePopupLayout.Notices notices = new MessagePopupLayout.Notices();
    /** Which places in the top right corner the game's notices take: only read, and only the game knows. If it cannot be read there are none, so no mixin, which would have to work. */
    private static final @Nullable Field PLACES = places();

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
            notices.clear();
            return;
        }
        int w = gui.guiWidth(), h = gui.guiHeight();
        if (now != message || wrappedFor != w || keys != null && !icons.equals(KeyIcons.of(keys.actions))) wrap(mc, now, w, h);

        float passed = delta.getGameTimeDeltaTicks();
        boolean fresh = slide <= 0.0F;
        slide = MessagePopupLayout.slide(slide, ticksLeft - delta.getGameTimeDeltaPartialTick(false), passed);
        int under = Math.max(bossBottom, Math.max(WeatherAlertClient.bottom(), TargetInfoHud.bottom()));
        int taken = noticesNow(mc);
        taken = notices.seen(taken, MessagePopupLayout.room(h, lines.size(), keys != null, taken), passed);
        MessagePopupLayout.Box box = MessagePopupLayout.place(w, h, textWidth, lines.size(), keys != null, under, taken);
        rest = box;
        // glide when a card above comes or goes; a new message starts in its own place
        float follow = fresh ? 1.0F : Math.min(1.0F, passed * 0.4F);
        x += (box.x0() - x) * follow;
        y += (box.y0() - y) * follow;

        int cw = box.x1() - box.x0(), ch = box.y1() - box.y0();
        int edge = MessagePopupLayout.edge(box, under, taken);
        int x0 = Math.round(x), y0 = Math.round(MessagePopupLayout.slideY(y, ch, edge, slide));
        boolean cut = slide < 1.0F && edge > 0;
        if (cut) gui.enableScissor(0, edge, w, h);
        draw(gui, mc, x0, y0, x0 + cw, y0 + ch);
        if (cut) gui.disableScissor();
    }

    private static @Nullable Field places() {
        try {
            Field f = ToastManager.class.getDeclaredField("occupiedSlots");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            McSlimeMod.LOGGER.warn("The message card cannot see the game's notices", e);
            return null;
        }
    }

    /** How many places from the top the notices reach down now. */
    private static int noticesNow(Minecraft mc) {
        try {
            return PLACES != null && PLACES.get(mc.gui.toastManager()) instanceof BitSet taken ? taken.length() : 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    private static void draw(GuiGraphicsExtractor gui, Minecraft mc, int x0, int y0, int x1, int y1) {
        SrDraw.card(gui, x0, y0, x1, y1, 7, SrDraw.darken(SrDraw.TEAL, 0.75F), SrDraw.CREAM);
        SrDraw.roundBox(gui, x0 + 1, y0 + 1, x0 + 26, y1 - 1, 6, SrDraw.TEAL);
        gui.fill(x0 + 21, y0 + 1, x0 + 27, y1 - 1, SrDraw.CREAM);
        int mid = (y0 + y1) / 2;
        gui.fill(x0 + 10, mid - 6, x0 + 12, mid + 2, SrDraw.WHITE);
        gui.fill(x0 + 10, mid + 4, x0 + 12, mid + 6, SrDraw.WHITE);
        int lineHeight = keys != null ? MessagePopupLayout.KEY_LINE : MessagePopupLayout.LINE;
        int ty = y0 + (y1 - y0 - lines.size() * lineHeight) / 2 + 1, tx = x0 + MessagePopupLayout.PAD + MessagePopupLayout.BADGE;
        for (KeyMessage.Line line : lines) {
            for (KeyMessage.Part part : line.parts()) {
                if (part.icon() != null) KeyIcons.draw(gui, mc.font, part.icon(), tx + part.x(), ty);
                else gui.text(mc.font, part.text(), tx + part.x(), ty + (keys != null ? 2 : 0), SrDraw.BROWN, false);
            }
            ty += lineHeight;
        }
    }

    /** Only when the text (or the screen) changes: a message sent again every tick keeps its card and its lines. */
    private static void wrap(Minecraft mc, Component now, int guiWidth, int guiHeight) {
        KeyMessage named = KeyMessage.of(now);
        List<KeyIcons.Icon> pictures = named == null ? List.of() : KeyIcons.of(named.actions);
        boolean same = wrappedFor == guiWidth && now.equals(message) && pictures.equals(icons);
        message = now;
        wrappedFor = guiWidth;
        if (same) return;
        keys = named;
        icons = pictures;
        List<KeyMessage.Line> split = split(mc, now, MessagePopupLayout.textWidth(guiWidth));
        if (MessagePopupLayout.tooTall(split.size(), named != null, guiHeight)) {
            split = split(mc, now, MessagePopupLayout.wideTextWidth(guiWidth));
        }
        textWidth = split.stream().mapToInt(KeyMessage.Line::width).max().orElse(0);
        lines = split;
    }

    private static List<KeyMessage.Line> split(Minecraft mc, Component now, int width) {
        List<KeyMessage.Line> split = keys != null ? keys.lines(mc.font, icons, width)
                : mc.font.split(now, width).stream().map(l -> new KeyMessage.Line(List.of(new KeyMessage.Part(0, l, null)), mc.font.width(l))).toList();
        return split.stream().map(l -> new KeyMessage.Line(l.parts().stream()
                .map(p -> p.text() == null ? p : new KeyMessage.Part(p.x(), darkened(p.text()), null)).toList(), l.width())).toList();
    }

    private static FormattedCharSequence darkened(FormattedCharSequence line) {
        return sink -> line.accept((index, style, codepoint) -> {
            TextColor colour = style.getColor();
            return sink.accept(index, colour == null ? style : style.withColor(MessagePopupLayout.ink(colour.getValue())), codepoint);
        });
    }
}
