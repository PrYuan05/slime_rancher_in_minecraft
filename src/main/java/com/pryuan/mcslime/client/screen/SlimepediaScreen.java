package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Portable Slimepedia guidebook screen displaying all slimes, strict diets, villager buyers, and ranching guides.
 */
public class SlimepediaScreen extends Screen {
    private int selectedIndex = 0;

    public SlimepediaScreen() {
        super(Component.translatable("gui.mcslime.slimepedia.title"));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 90;
        List<SlimepediaEntryCatalog.Entry> entries = SlimepediaEntryCatalog.getAll();
        for (int i = 0; i < entries.size(); i++) {
            final int idx = i;
            addRenderableWidget(CreamButton.cream(Component.literal(entries.get(i).title()),
                    b -> this.selectedIndex = idx)
                    .bounds(left + 6, top + 22 + i * 20, 118, 18).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 95;
        gui.fill(left, top, left + 350, top + 210, 0xFFF6EBCB);
        gui.fill(left + 128, top + 20, left + 344, top + 204, 0xFFEADBB4);
        gui.text(this.font, this.title, left + 10, top + 7, 0xFF8A5A1E, false);

        List<SlimepediaEntryCatalog.Entry> entries = SlimepediaEntryCatalog.getAll();
        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            SlimepediaEntryCatalog.Entry entry = entries.get(selectedIndex);
            gui.text(this.font, Component.literal(entry.title()), left + 136, top + 28, 0xFF9A6A10, false);
            gui.text(this.font, Component.literal(entry.subtitle()), left + 136, top + 42, 0xFF2E6E8E, false);
            int y = top + 62;
            for (String line : entry.lines()) {
                gui.textWithWordWrap(this.font, Component.literal(line), left + 136, y, 200, 0xFF4A3A28);
                y += 30;
            }
        }
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
