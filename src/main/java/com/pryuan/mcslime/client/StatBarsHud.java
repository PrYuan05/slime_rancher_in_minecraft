package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * SR2-style stat bars instead of vanilla hearts / food / armour / air / mount hearts: a cream pill with a round icon
 * on the left and a coloured bar holding the number. Left above the hotbar: health (and armour above it);
 * right: food (air and mount health stack above it when they matter).
 */
public final class StatBarsHud {
    private static final int CREAM = 0xFFF6EBCB, CREAM_D = 0xFFD6C391, TRACK = 0xFF3A3550;
    private static final int W = 88, H = 13;

    public static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.gui.hud.isHidden() || mc.gameMode == null) return;
        var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        boolean vacMode = vac.isEquipped()
                && p.getMainHandItem().getItem() instanceof com.pryuan.mcslime.item.VacpackItem;
        boolean survival = mc.gameMode.canHurtPlayer();
        boolean showJet = vac.hasJetpack() && (vacMode || !p.onGround());
        boolean showPulse = vac.hasPulseWave() && (vacMode || VacpackEquipClient.pulseReadyFrac() < 1.0F);
        renderLookedAtSlimeHungerBar(g, mc);
        if (!survival && !showJet && !showPulse) return;
        float hp = p.getHealth(), max = Math.max(1F, p.getMaxHealth()), abs = p.getAbsorptionAmount();
        String hpTxt = Mth.ceil(hp) + (abs > 0 ? "+" + Mth.ceil(abs) : "");
        int armor = p.getArmorValue();
        int air = p.getAirSupply(), maxAir = p.getMaxAirSupply();
        boolean showAir = p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || air < maxAir;
        LivingEntity mount = p.getVehicle() instanceof LivingEntity le ? le : null;

        if (vacMode) {
            boolean right = McSlimeClientConfig.VAC_HUD_SIDE.get() == McSlimeClientConfig.Side.RIGHT;
            int x = right ? g.guiWidth() - W - 8 : 10;
            java.util.List<Runnable> rows = new java.util.ArrayList<>();
            int[] y = {0};
            if (survival) {
                rows.add(() -> bar(g, mc, x, y[0], "hud_heart", hp / max, abs > 0 ? Math.min(1F, abs / max) : 0F, 0xFFF25C7E, hpTxt));
                if (mount != null) rows.add(() -> bar(g, mc, x, y[0], "hud_mount", mount.getHealth() / Math.max(1F, mount.getMaxHealth()), 0F,
                        0xFFF7A23B, String.valueOf(Mth.ceil(mount.getHealth()))));
                else rows.add(() -> bar(g, mc, x, y[0], "hud_food", p.getFoodData().getFoodLevel() / 20F, 0F, 0xFFD9893A,
                        String.valueOf(p.getFoodData().getFoodLevel())));
                if (armor > 0) rows.add(() -> bar(g, mc, x, y[0], "hud_armor", armor / 20F, 0F, 0xFF8A93C6, String.valueOf(armor)));
                if (showAir) rows.add(() -> bar(g, mc, x, y[0], "hud_air", Math.max(0, air) / (float) maxAir, 0F, 0xFF4FB6F0, Math.max(0, air) / 20 + "s"));
                rows.add(() -> bar(g, mc, x, y[0], "hud_xp", p.experienceProgress, 0F, 0xFF6FD13A, "Lv " + p.experienceLevel));
            }
            if (showJet) {
                float jf = VacpackEquipClient.jetpackRemainingFrac();
                rows.add(() -> bar(g, mc, x, y[0], "jetpack", jf, 0F, 0xFF46C6E8, VacpackEquipClient.jetpackRemainingBlocks() + "m"));
            }
            if (showPulse) {
                float pf = VacpackEquipClient.pulseReadyFrac();
                String pt = pf >= 1.0F ? "READY" : String.format("%.1fs", (1.0F - pf) * 2.5F);
                rows.add(() -> bar(g, mc, x, y[0], "pulse_wave", pf, 0F, 0xFFA66BFF, pt));
            }
            if (right) {
                y[0] = g.guiHeight() / 2 - 20;                       // mid-height, downwards
                for (Runnable r : rows) { r.run(); y[0] += 16; }
            } else {
                y[0] = g.guiHeight() - 8 - H;                        // bottom-left corner, upwards
                for (Runnable r : rows) { r.run(); y[0] -= 16; }
            }
            return;
        }

        int cx = g.guiWidth() / 2, base = g.guiHeight() - 47;
        int lx = cx - 91, rx = cx + 91 - W;

        int ly = base, ry = base;
        if (survival) {
            bar(g, mc, lx, ly, "hud_heart", hp / max, abs > 0 ? Math.min(1F, abs / max) : 0F, 0xFFF25C7E, hpTxt);
            ly -= 15;
            if (armor > 0) {
                bar(g, mc, lx, ly, "hud_armor", armor / 20F, 0F, 0xFF8A93C6, String.valueOf(armor));
                ly -= 15;
            }
            if (mount != null) {
                float mh = mount.getHealth(), mm = Math.max(1F, mount.getMaxHealth());
                bar(g, mc, rx, ry, "hud_mount", mh / mm, 0F, 0xFFF7A23B, String.valueOf(Mth.ceil(mh)));
            } else {
                int food = p.getFoodData().getFoodLevel();
                bar(g, mc, rx, ry, "hud_food", food / 20F, 0F, 0xFFD9893A, String.valueOf(food));
            }
            ry -= 15;
            if (showAir) {
                int secs = Math.max(0, air) / 20;
                bar(g, mc, rx, ry, "hud_air", Math.max(0, air) / (float) maxAir, 0F, 0xFF4FB6F0, secs + "s");
                ry -= 15;
            }
        }
        if (showJet) {
            float jf = VacpackEquipClient.jetpackRemainingFrac();
            bar(g, mc, lx, ly, "jetpack", jf, 0F, 0xFF46C6E8, VacpackEquipClient.jetpackRemainingBlocks() + "m");
        }
        if (showPulse) {
            float pf = VacpackEquipClient.pulseReadyFrac();
            String pt = pf >= 1.0F ? "READY" : String.format("%.1fs", (1.0F - pf) * 2.5F);
            bar(g, mc, rx, ry, "pulse_wave", pf, 0F, 0xFFA66BFF, pt);
        }
    }

    /** One pill: icon disc on the left, bar with value fill (+ extra golden segment, e.g. absorption) and text. */
    private static void bar(GuiGraphicsExtractor g, Minecraft mc, int x, int y, String icon, float frac, float extra, int col, String text) {
        pill(g, x - 1, y - 1, x + W + 1, y + H + 1, CREAM_D);
        pill(g, x, y, x + W, y + H, CREAM);
        int bx0 = x + 13, bx1 = x + W - 3, by0 = y + 2, by1 = y + H - 2;
        pill(g, bx0, by0, bx1, by1, TRACK);
        int fw = Math.round((bx1 - bx0) * Mth.clamp(frac, 0F, 1F));
        if (fw > 0) pill(g, bx0, by0, bx0 + Math.max(fw, by1 - by0), by1, col);
        if (extra > 0) {
            int ew = Math.round((bx1 - bx0) * extra);
            g.fill(bx0, by0, bx0 + ew, by0 + 2, 0xFFFFD34A);
        }
        Component t = Component.literal(text);
        g.text(mc.font, t, (bx0 + bx1) / 2 - mc.font.width(t) / 2, y + 3, 0xFFFFFFFF, true);
        // round icon badge overlapping the left end
        disc(g, x + 6, y + H / 2, 8, CREAM);
        Identifier tex = McSlimeMod.id("textures/gui/icons/" + icon + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x - 1, y - 1, 0F, 0F, 14, 14, 32, 32, 32, 32);
    }

    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int col) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, col);
        }
    }

    private static void pill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
        int r = (y1 - y0) / 2;
        if (x1 - x0 < 2 * r) { g.fill(x0, y0, x1, y1, col); return; }
        g.fill(x0 + r, y0, x1 - r, y1, col);
        disc(g, x0 + r, y0 + r, r, col);
        disc(g, x1 - r, y1 - r - ((y1 - y0) % 2 == 0 ? 0 : 0), r, col);
    }


    /** Shows a compact SR2 fullness/hunger bar at top-center when aiming at a slime. */
    private static void renderLookedAtSlimeHungerBar(GuiGraphicsExtractor g, Minecraft mc) {
        if (!(mc.crosshairPickEntity instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity slime)) return;
        if (slime.getSpecies().isWaterDependent()) return;
        int fullness = Math.max(0, Math.min(100, 100 - slime.getHunger()));
        float frac = fullness / 100.0F;
        int barCol = slime.isFull() ? 0xFF5AD86E : (slime.isHungry() ? 0xFFE8634F : 0xFFF2B63D);
        String label = slime.isFull() ? ("FULL " + fullness + "%") : (fullness + "%");

        int cx = g.guiWidth() / 2;
        int bx = cx - W / 2;
        int by = 18;
        Component name = slime.getDisplayName();
        int nw = mc.font.width(name);
        pill(g, cx - nw / 2 - 6, 4, cx + nw / 2 + 6, 15, CREAM);
        g.text(mc.font, name, cx - nw / 2, 6, 0xFF4A3528, false);
        bar(g, mc, bx, by, "hud_food", frac, 0F, barCol, label);
    }

    private StatBarsHud() {}
}
