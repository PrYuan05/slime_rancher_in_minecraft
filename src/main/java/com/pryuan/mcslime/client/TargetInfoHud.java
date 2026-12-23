package com.pryuan.mcslime.client;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import static com.pryuan.mcslime.client.SrDraw.*;

/**
 * SR2-style floating HUD pieces: a target card (top centre) for the slime / Gordo / chicken / Tarr under the
 * crosshair, and the top-right corner stack (emerald pouch + day / clock chip).
 */
public final class TargetInfoHud {
    private static final int CARD_W = 172;
    private static final int TRACK = 0xFF3A3550;

    // target card cache (rebuilt when the target changes or every 10 ticks)
    private static int cachedId = -1;
    private static long cachedAt;
    private static FormattedCharSequence name = FormattedCharSequence.EMPTY;
    private static FormattedCharSequence sub = FormattedCharSequence.EMPTY;
    private static String icon = "";
    private static int accent = TEAL;
    private static float fade;

    // corner cache
    private static long lastBalance = -1, lastClockKey = -1;
    private static String balanceText = "", dayText = "", clockText = "";
    private static boolean night;

    private static int bottom;

    private TargetInfoHud() {}

    /** Lower edge of the target card as last drawn, 0 when there is none (MessagePopup goes below it). */
    static int bottom() {
        return bottom;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
        bottom = 0;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.level == null || mc.gui.hud.isHidden()) return;
        corner(g, mc, p);
        if (mc.gui.screen() == null) target(g, mc);
    }

    // ------------------------------------------------------------------ top-right corner
    private static void corner(GuiGraphicsExtractor g, Minecraft mc, Player p) {
        long balance = p.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
        boolean holdingVac = p.getMainHandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get())
                || p.getOffhandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get());
        if (balance <= 0 && !holdingVac) return;
        if (balance != lastBalance) {
            lastBalance = balance;
            balanceText = String.valueOf(balance);
        }
        long t = mc.level.getOverworldClockTime();
        long tod = Math.floorMod(t, 24000L);
        long key = t / 24000L * 2000 + tod / 50;          // changes once per in-game ~minute step
        if (key != lastClockKey) {
            lastClockKey = key;
            int hours = (int) ((tod / 1000 + 6) % 24), mins = (int) (tod % 1000 * 60 / 1000);
            clockText = (hours < 10 ? "0" : "") + hours + ":" + (mins < 10 ? "0" : "") + mins;
            dayText = Component.translatable("pedia.mcslime.hud.day", t / 24000L + 1).getString();
            night = tod >= 13000 && tod < 23000;
        }
        var font = mc.font;
        int w = g.guiWidth();
        // pouch: floating card with a coin disc
        int bw = font.width(balanceText) + 32, x1 = w - 6, x0 = x1 - bw, y0 = 6;
        card(g, x0, y0, x1, y0 + 18, 9, CREAM_D, CREAM);
        disc(g, x0 + 9, y0 + 9, 8, WHITE);
        guiIcon(g, "coin", x0 + 2, y0 + 2, 14);
        g.text(font, balanceText, x0 + 20, y0 + 5, GREEN, false);
        // day chip under it: sun / moon dot + "Day N  HH:MM"
        String chip = dayText + "  " + clockText;
        int cw = font.width(chip) + 22, cx1 = w - 6, cx0 = cx1 - cw, cy0 = y0 + 22;
        card(g, cx0, cy0, cx1, cy0 + 14, 7, night ? 0xFF5B5A8C : CREAM_D, night ? 0xFF3A3A66 : CREAM);
        disc(g, cx0 + 8, cy0 + 7, 4, night ? 0xFFE8E4EE : 0xFFFFC94A);
        if (night) disc(g, cx0 + 10, cy0 + 6, 3, 0xFF3A3A66);   // crescent
        g.text(font, chip, cx0 + 16, cy0 + 3, night ? 0xFFE8E4EE : BROWN, false);
    }

    // ------------------------------------------------------------------ target card
    private static void target(GuiGraphicsExtractor g, Minecraft mc) {
        Entity e = mc.crosshairPickEntity;
        boolean valid = e instanceof BaseSlimeEntity || e instanceof GordoSlimeEntity
                || e instanceof SRChickenEntity || e instanceof TarrSlimeEntity;
        if (!valid) {
            fade = Math.max(0F, fade - 0.15F);
            if (fade <= 0F) cachedId = -1;
            if (fade <= 0F || cachedId == -1) return;
        } else {
            fade = Math.min(1F, fade + 0.25F);
            long now = mc.level.getGameTime();
            if (e.getId() != cachedId || now - cachedAt >= 10) {
                cachedId = e.getId();
                cachedAt = now;
                build(mc, e);
            }
        }
        var font = mc.font;
        int x0 = g.guiWidth() / 2 - CARD_W / 2, y0 = 4 - Math.round((1F - fade) * 10F);
        int h = 36;
        bottom = y0 + h;
        card(g, x0, y0, x0 + CARD_W, y0 + h, 8, accent, WHITE);
        // icon disc
        disc(g, x0 + 17, y0 + 18, 14, accent);
        disc(g, x0 + 17, y0 + 18, 12, mix(WHITE, accent, 0.25F));
        icon(g, icon, x0 + 7, y0 + 8, 20);
        int tx = x0 + 35;
        g.text(font, name, tx, y0 + 4, darken(accent, 0.65F), false);
        g.text(font, sub, tx, y0 + 14, 0xFF7A6A50, false);
        // live bars
        if (valid) bars(g, font, e, tx, y0 + 25, x0 + CARD_W - 6);
    }

    private static void bars(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, Entity e, int x0, int y, int x1) {
        if (e instanceof BaseSlimeEntity s) {
            int half = (x1 - x0 - 4) / 2;
            float full = (100 - s.getHunger()) / 100F, agi = s.getAgitation() / 100F;
            bar(g, x0, y, x0 + half, full, full < 0.65F ? 0xFFE89A3A : 0xFF6FD13A);
            bar(g, x0 + half + 4, y, x1, agi, agi >= 0.5F ? 0xFFC0405A : 0xFFA66BFF);
        } else if (e instanceof GordoSlimeEntity go) {
            bar(g, x0, y, x1, go.getFedCount() / (float) Math.max(1, go.getFedGoal()), accent);
        }
    }

    private static void bar(GuiGraphicsExtractor g, int x0, int y, int x1, float frac, int col) {
        pill(g, x0, y, x1, y + 6, TRACK);
        int fw = Math.round((x1 - x0) * Mth.clamp(frac, 0F, 1F));
        if (fw > 0) pill(g, x0, y, x0 + Math.max(fw, 6), y + 6, col);
    }

    private static void build(Minecraft mc, Entity e) {
        MutableComponent line;
        if (e instanceof BaseSlimeEntity s) {
            SlimeSpecies sp = s.getSpecies();
            name = first(mc, s.getDisplayName());
            icon = "item:mcslime:" + sp.getId() + "_slime_spawn_egg";
            accent = 0xFF000000 | (s.isRadiant() ? sp.getRadiantColor() : sp.getOuterColor());
            line = Component.translatable("pedia.mcslime.diet." + sp.getDiet().getId());
            if (sp.getFavoriteFoodId() != null) line.append("  ♥ ").append(SlimepediaEntryCatalog.foodName(sp.getFavoriteFoodId()));
            String state = s.getAgitation() >= 50 ? "hud.agitated" : s.isFull() ? "hud.full" : s.isHungry() ? "hud.hungry" : "hud.calm";
            line.append("  · ").append(Component.translatable("pedia.mcslime." + state));
        } else if (e instanceof GordoSlimeEntity go) {
            SlimeSpecies sp = go.getSpecies();
            name = first(mc, go.getDisplayName());
            icon = "item:mcslime:" + sp.getId() + "_slime_spawn_egg";
            accent = 0xFF000000 | sp.getOuterColor();
            line = go.isPetrified() ? Component.translatable("pedia.mcslime.hud.petrified")
                    : Component.translatable("pedia.mcslime.hud.fed", go.getFedCount(), go.getFedGoal());
            if (!go.isPetrified() && sp.getFavoriteFoodId() != null) {
                line.append("  ♥ ").append(SlimepediaEntryCatalog.foodName(sp.getFavoriteFoodId()));
            }
        } else if (e instanceof SRChickenEntity c) {
            name = first(mc, c.getDisplayName());
            icon = "item:mcslime:" + c.getBreed().hen + "_spawn_egg";
            accent = 0xFFD9893A;
            line = Component.translatable("pedia.mcslime.e.chicken_" + c.getBreed().name().toLowerCase(java.util.Locale.ROOT) + ".intro");
        } else {
            name = first(mc, e.getDisplayName());
            icon = "item:mcslime:tarr_slime_spawn_egg";
            accent = 0xFFC0405A;
            line = Component.translatable("pedia.mcslime.hud.tarr");
        }
        sub = first(mc, line);
    }

    private static FormattedCharSequence first(Minecraft mc, Component c) {
        var l = mc.font.split(c, CARD_W - 41);
        return l.isEmpty() ? FormattedCharSequence.EMPTY : l.get(0);
    }
}
