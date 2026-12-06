package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Interactive Emerald Coin Pouch UI allowing 1:1 deposit and withdrawal of Vanilla Emeralds.
 */
public class EmeraldPouchScreen extends Screen {
    public EmeraldPouchScreen() {
        super(Component.translatable("gui.mcslime.emerald_pouch.title"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        // Withdraw buttons (1 / 10 / 64 physical Emeralds)
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.withdraw", 1),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(true, 1)))
                .bounds(cx - 110, cy - 10, 70, 20).build());
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.withdraw", 10),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(true, 10)))
                .bounds(cx - 35, cy - 10, 70, 20).build());
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.withdraw", 64),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(true, 64)))
                .bounds(cx + 40, cy - 10, 70, 20).build());

        // Deposit buttons (1 / 10 / 64 physical Emeralds)
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.deposit", 1),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(false, 1)))
                .bounds(cx - 110, cy + 20, 70, 20).build());
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.deposit", 10),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(false, 10)))
                .bounds(cx - 35, cy + 20, 70, 20).build());
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.emerald_pouch.deposit", 64),
                b -> ClientPacketDistributor.sendToServer(new McSlimeNetwork.EmeraldPouchActionPayload(false, 64)))
                .bounds(cx + 40, cy + 20, 70, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int cx = this.width / 2;
        int cy = this.height / 2;
        gui.fill(cx - 125, cy - 58, cx + 125, cy + 56, 0xFFD6C391);
        gui.fill(cx - 123, cy - 56, cx + 123, cy + 54, 0xFFF6EBCB);

        long balance = 0;
        if (Minecraft.getInstance().player != null) {
            balance = Minecraft.getInstance().player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
        }
        gui.text(this.font, this.title, cx - 50, cy - 46, 0xFF3E8A4E, false);
        gui.text(this.font, Component.translatable("gui.mcslime.emerald_pouch.balance", balance), cx - 70, cy - 28, 0xFF4A3A28, false);
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
