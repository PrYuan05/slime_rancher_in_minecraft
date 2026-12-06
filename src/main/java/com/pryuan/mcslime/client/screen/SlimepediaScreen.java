package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Portable Slimepedia guidebook screen displaying updated ranching guides and all 24 slime species.
 * Supports category tabs (All / Guides / Slimes) and clean left-sidebar pagination.
 */
public class SlimepediaScreen extends Screen {
    private static final int PER_PAGE = 6;
    private int filterTab = 0; // 0 = All, 1 = Guides, 2 = Slimes
    private int selectedIndex = 0;
    private int page = 0;

    public SlimepediaScreen() {
        super(Component.translatable("gui.mcslime.slimepedia.title"));
    }

    private List<SlimepediaEntryCatalog.Entry> filteredEntries() {
        List<SlimepediaEntryCatalog.Entry> all = SlimepediaEntryCatalog.getAll();
        if (filterTab == 1) {
            return all.stream().filter(e -> !"Slimes".equals(e.category())).toList();
        }
        if (filterTab == 2) {
            return all.stream().filter(e -> "Slimes".equals(e.category())).toList();
        }
        return all;
    }

    @Override
    protected void init() {
        rebuildEntries();
    }

    private void rebuildEntries() {
        clearWidgets();
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 105;

        // Category tabs on top-right of header
        String[] tabLabels = {"全部", "指南", "史萊姆"};
        for (int t = 0; t < 3; t++) {
            final int tabIdx = t;
            addRenderableWidget(CreamButton.cream(Component.literal(tabLabels[t]), b -> {
                filterTab = tabIdx;
                page = 0;
                selectedIndex = 0;
                rebuildEntries();
            }).bounds(left + 178 + t * 56, top + 3, 52, 15).build());
        }

        List<SlimepediaEntryCatalog.Entry> entries = filteredEntries();
        int totalPages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, totalPages - 1));
        if (selectedIndex >= entries.size()) selectedIndex = 0;

        int start = page * PER_PAGE;
        int end = Math.min(entries.size(), start + PER_PAGE);
        for (int i = start; i < end; i++) {
            final int idx = i;
            String label = entries.get(i).title();
            int paren = label.indexOf(" (");
            if (paren > 0) label = label.substring(0, paren);
            if (label.length() > 11) label = label.substring(0, 10) + "…";
            addRenderableWidget(CreamButton.cream(Component.literal(label),
                    b -> this.selectedIndex = idx)
                    .bounds(left + 6, top + 24 + (i - start) * 25, 118, 21).build());
        }

        if (totalPages > 1) {
            addRenderableWidget(CreamButton.cream(Component.literal("<"), b -> {
                page = (page - 1 + totalPages) % totalPages;
                rebuildEntries();
            }).bounds(left + 6, top + 184, 34, 18).build());
            addRenderableWidget(CreamButton.cream(Component.literal(">"), b -> {
                page = (page + 1) % totalPages;
                rebuildEntries();
            }).bounds(left + 90, top + 184, 34, 18).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 105;
        gui.fill(left, top, left + 350, top + 210, 0xFFF6EBCB);
        gui.fill(left + 128, top + 22, left + 344, top + 204, 0xFFEADBB4);
        gui.text(this.font, this.title, left + 10, top + 7, 0xFF8A5A1E, false);

        List<SlimepediaEntryCatalog.Entry> entries = filteredEntries();
        int totalPages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        if (totalPages > 1) {
            String pStr = (page + 1) + "/" + totalPages;
            gui.text(this.font, Component.literal(pStr), left + 65 - this.font.width(pStr) / 2, top + 189, 0xFF6B4E2E, false);
        }

        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            SlimepediaEntryCatalog.Entry entry = entries.get(selectedIndex);
            gui.text(this.font, Component.literal(entry.title()), left + 136, top + 30, 0xFF9A6A10, false);
            gui.text(this.font, Component.literal(entry.subtitle()), left + 136, top + 43, 0xFF2E6E8E, false);
            int y = top + 60;
            int maxY = top + 196;
            for (String line : entry.lines()) {
                List<FormattedCharSequence> wrapped = this.font.split(Component.literal(line), 200);
                for (FormattedCharSequence seq : wrapped) {
                    if (y > maxY) break;
                    gui.text(this.font, seq, left + 136, y, 0xFF4A3A28, false);
                    y += 10;
                }
                y += 5;
            }
        }
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
