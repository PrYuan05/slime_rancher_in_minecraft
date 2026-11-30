package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

/**
 * Interactive Large Refinery Crafting Screen!
 * Crafts Vacpack Upgrades, Create-style Ranch Devices, Slime Toys & Accessories
 * using both Refinery stored Plorts AND Emerald Coin Pouch balance.
 */
public class RefineryScreen extends Screen {
    private final BlockPos refineryPos;
    private int page = 0;
    private static final int PER_PAGE = 6;

    public RefineryScreen(BlockPos refineryPos) {
        super(Component.translatable("gui.mcslime.refinery.title"));
        this.refineryPos = refineryPos;
    }

    @Override
    protected void init() {
        rebuildButtons();
    }

    private void rebuildButtons() {
        clearWidgets();
        int cx = this.width / 2;
        int top = this.height / 2 - 75;
        List<RefineryRecipeRegistry.RefineryRecipe> all = RefineryRecipeRegistry.getAll();
        int start = page * PER_PAGE;
        int end = Math.min(all.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            RefineryRecipeRegistry.RefineryRecipe recipe = all.get(i);
            int row = i - start;
            String label = recipe.displayName() + " [" + recipe.emeraldCost() + "E]";
            addRenderableWidget(CreamButton.cream(Component.literal(label),
                    b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.RefineryCraftPayload(refineryPos, recipe.id())))
                    .bounds(cx - 125, top + 24 + row * 22, 250, 20).build());
        }

        if (page > 0) {
            addRenderableWidget(CreamButton.cream(Component.literal("< Prev"), b -> {
                page--;
                rebuildButtons();
            }).bounds(cx - 125, top + 160, 60, 20).build());
        }
        if (end < all.size()) {
            addRenderableWidget(CreamButton.cream(Component.literal("Next >"), b -> {
                page++;
                rebuildButtons();
            }).bounds(cx + 65, top + 160, 60, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int cx = this.width / 2;
        int top = this.height / 2 - 85;
        gui.fill(cx - 140, top, cx + 140, top + 195, 0xFFF6EBCB);
        gui.text(this.font, this.title, cx - 60, top + 8, 0xFF8A5A1E, false);

        long balance = 0;
        if (Minecraft.getInstance().player != null) {
            balance = Minecraft.getInstance().player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
        }
        gui.text(this.font, Component.literal("Emerald Pouch: " + balance + " E"), cx - 125, top + 20, 0xFF3E8A4E, false);
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
