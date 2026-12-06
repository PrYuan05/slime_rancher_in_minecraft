package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** SR2-style UI shapes shared by the Slimepedia and the HUD: discs, pills, rounded boxes and icons. */
public final class SrDraw {
    public static final int CREAM = 0xFFF6EBCB, CREAM_D = 0xFFD6C391, CREAM_M = 0xFFE2CFA0, WHITE = 0xFFFFFDF8;
    public static final int TEAL = 0xFF2BB5C9, TEAL_L = 0xFF7FD9E4, PINK = 0xFFEE4E86, INK = 0xFF4A4060;
    public static final int BROWN = 0xFF4A3A28, MUTED = 0xFF9A8A68, GREEN = 0xFF3E8A4E;

    private static final Map<String, ItemStack> STACKS = new HashMap<>();
    private static final Map<String, Identifier> GUI_TEX = new HashMap<>();

    private SrDraw() {}

    public static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int col) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, col);
        }
    }

    public static void pill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
        int r = (y1 - y0) / 2;
        if (x1 - x0 < 2 * r) { g.fill(x0, y0, x1, y1, col); return; }
        g.fill(x0 + r, y0, x1 - r, y1, col);
        disc(g, x0 + r, y0 + r, r, col);
        disc(g, x1 - r, y0 + r, r, col);
    }

    public static void roundBox(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int r, int col) {
        r = Math.max(0, Math.min(r, Math.min(x1 - x0, y1 - y0) / 2));
        g.fill(x0 + r, y0, x1 - r, y1, col);
        g.fill(x0, y0 + r, x1, y1 - r, col);
        disc(g, x0 + r, y0 + r, r, col);
        disc(g, x1 - r - 1, y0 + r, r, col);
        disc(g, x0 + r, y1 - r - 1, r, col);
        disc(g, x1 - r - 1, y1 - r - 1, r, col);
    }

    /** Rounded card with a 1 px border and a soft drop shadow (the floating look). */
    public static void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int r, int border, int fill) {
        roundBox(g, x0 + 1, y0 + 2, x1 + 1, y1 + 2, r, 0x40000000);
        roundBox(g, x0, y0, x1, y1, r, border);
        roundBox(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, Math.max(0, r - 1), fill);
    }

    /** Small solid triangle arrow (dir -1 = left, 1 = right), h = half height. */
    public static void arrow(GuiGraphicsExtractor g, int cx, int cy, int dir, int h, int col) {
        for (int i = 0; i < h; i++) {
            int x = cx + dir * (i - h / 2);
            int hh = h - i;
            g.fill(x, cy - hh, x + 1, cy + hh, col);
        }
    }

    /** Painted 32 px GUI icon (textures/gui/icons/name.png) drawn at size. */
    public static void guiIcon(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        Identifier tex = GUI_TEX.computeIfAbsent(name, n -> McSlimeMod.id("textures/gui/icons/" + n + ".png"));
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, size, size, 32, 32, 32, 32);
    }

    /** "item:ns:path" or "gui:name" drawn in a size x size box at (x, y). */
    public static void icon(GuiGraphicsExtractor g, String icon, int x, int y, int size) {
        if (icon.startsWith("gui:")) { guiIcon(g, icon.substring(4), x, y, size); return; }
        ItemStack st = stack(icon);
        if (st.isEmpty()) return;
        if (McSlimeHudOverlay.drawBigIcon(g, st, x, y, size)) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 16.0F, size / 16.0F);
        g.fakeItem(st, 0, 0);
        pose.popMatrix();
    }

    public static ItemStack stack(String icon) {
        return STACKS.computeIfAbsent(icon, k -> {
            Identifier id = Identifier.tryParse(k.startsWith("item:") ? k.substring(5) : k);
            if (id == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        });
    }

    public static int darken(int argb, float f) {
        int r = (int) ((argb >> 16 & 255) * f), gr = (int) ((argb >> 8 & 255) * f), b = (int) ((argb & 255) * f);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    public static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int gr = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gr << 8 | bl;
    }
}
