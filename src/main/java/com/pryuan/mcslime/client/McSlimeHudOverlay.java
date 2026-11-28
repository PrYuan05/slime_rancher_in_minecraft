package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Renders the sleek Vacpack 4+1 Slot HUD (when holding Vacpack) and Emerald Coin Pouch badge.
 */
public final class McSlimeHudOverlay {
    public static void render(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;

        // 1. Emerald Coin Pouch balance pill (top-right corner)
        long balance = player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
        boolean holdingVac = player.getMainHandItem().is(McSlimeItems.VACPACK.get())
                || player.getOffhandItem().is(McSlimeItems.VACPACK.get());

        if (balance > 0 || holdingVac) {
            int w = gui.guiWidth();
            String balText = "◆ " + balance + " E";
            gui.fill(w - 86, 8, w - 8, 24, 0xAA163222);
            gui.text(mc.font, Component.literal(balText), w - 80, 12, 0xFF66FFAA);
        }

        // 2. Vacpack 4+1 independent slots HUD (bottom-left above hotbar when holding Vacpack)
        if (!holdingVac) return;
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        int baseX = 12;
        int baseY = gui.guiHeight() - 48;
        int slotCount = vac.hasWaterTank() ? VacpackInventoryModel.TOTAL_SLOTS : VacpackInventoryModel.VAC_SLOT_COUNT;

        for (int i = 0; i < slotCount; i++) {
            int x = baseX + i * 44;
            boolean selected = (vac.getSelectedSlot() == i);
            int borderColor = selected ? 0xFF55EEFF : 0xAA445566;
            gui.fill(x - 1, baseY - 1, x + 41, baseY + 33, borderColor);
            gui.fill(x, baseY, x + 40, baseY + 32, 0xCC19202B);

            if (i == VacpackInventoryModel.WATER_SLOT_INDEX) {
                gui.text(mc.font, Component.literal("H2O"), x + 4, baseY + 4, 0xFF66D9FF);
                gui.text(mc.font, Component.literal(vac.getWaterAmount() + "/" + vac.getWaterCapacity()), x + 4, baseY + 18, 0xFFFFFFFF);
            } else {
                VacpackInventoryModel.VacSlot slot = vac.getSlot(i);
                String shortName = slot.isEmpty() ? "-" : formatShortId(slot.entryId);
                gui.text(mc.font, Component.literal(shortName), x + 3, baseY + 4, 0xFFFFB8E0);
                gui.text(mc.font, Component.literal(slot.count + "/" + vac.getSlotCapacity()), x + 3, baseY + 18, 0xFFFFFFFF);
            }
        }
    }

    private static String formatShortId(String entryId) {
        int lastColon = entryId.lastIndexOf(':');
        String raw = lastColon >= 0 ? entryId.substring(lastColon + 1) : entryId;
        if (raw.length() > 6) return raw.substring(0, 6);
        return raw;
    }

    private McSlimeHudOverlay() {}
}
