package com.pryuan.mcslime.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** The mod's UI button: SR2-style cream card with a warm outline and dark brown label. */
public class CreamButton extends Button {
    public static final int CREAM = 0xFFF6EBCB, CREAM_HOVER = 0xFFFFF6DC, EDGE = 0xFFC8B27C, EDGE_HOVER = 0xFFE0A93C;
    public static final int TEXT = 0xFF4A3A28, TEXT_OFF = 0xFFA89A80, CREAM_OFF = 0xFFE3DAC4;

    protected CreamButton(int x, int y, int w, int h, Component msg, OnPress onPress) {
        super(x, y, w, h, msg, onPress, DEFAULT_NARRATION);
    }

    public static CreamBuilder cream(Component msg, OnPress onPress) {
        return new CreamBuilder(msg, onPress);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hover = this.active && this.isHovered();
        int edge = hover ? EDGE_HOVER : EDGE;
        int fill = !this.active ? CREAM_OFF : (hover ? CREAM_HOVER : CREAM);
        gui.fill(x + 1, y, x + w - 1, y + h, edge);
        gui.fill(x, y + 1, x + w, y + h - 1, edge);
        gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        gui.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0x22000000);        // soft bottom lip
        var font = Minecraft.getInstance().font;
        Component msg = getMessage();
        int tw = font.width(msg);
        int tx = x + (w - Math.min(tw, w - 6)) / 2;
        gui.text(font, msg, tx, y + (h - 8) / 2, this.active ? TEXT : TEXT_OFF, false);
    }

    public static class CreamBuilder {
        private final Component msg;
        private final OnPress onPress;
        private int x, y, w = 150, h = 20;

        CreamBuilder(Component msg, OnPress onPress) {
            this.msg = msg;
            this.onPress = onPress;
        }

        public CreamBuilder bounds(int x, int y, int w, int h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            return this;
        }

        public CreamButton build() {
            return new CreamButton(x, y, w, h, msg, onPress);
        }
    }
}
