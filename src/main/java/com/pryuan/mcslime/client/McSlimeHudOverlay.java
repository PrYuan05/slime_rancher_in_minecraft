package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
                ItemStack icon = slot.isEmpty() ? ItemStack.EMPTY : iconFor(slot.entryId);
                if (icon.isEmpty()) {
                    String shortName = slot.isEmpty() ? "-" : formatShortId(slot.entryId);
                    gui.text(mc.font, Component.literal(shortName), x + 3, baseY + 4, 0xFFFFB8E0);
                } else {
                    // icon (face icon for slimes & chickens, item icon for plorts / food), drawn 1.5x
                    gui.pose().pushMatrix();
                    gui.pose().translate(x + 2, baseY + 1);
                    gui.pose().scale(1.5F, 1.5F);
                    gui.fakeItem(icon, 0, 0);
                    gui.pose().popMatrix();
                    if (slot.entryId.endsWith(":radiant")) {
                        gui.text(mc.font, Component.literal("\u2605"), x + 30, baseY + 2, 0xFFFFE066);
                    }
                }
                String count = slot.isEmpty() ? "" : String.valueOf(slot.count);
                gui.text(mc.font, Component.literal(count), x + 39 - mc.font.width(count), baseY + 22, 0xFFFFFFFF);
            }
        }
    }

    /** Vacpack entry id -> icon: "slime:<species>[:radiant]", "chicken:<variant>", "item:<item id>". */
    private static ItemStack iconFor(String entryId) {
        Identifier id = null;
        if (entryId.startsWith("slime:")) {
            String species = entryId.split(":")[1];
            id = McSlimeMod.id(species + "_slime_spawn_egg");
        } else if (entryId.startsWith("chicken:")) {
            id = McSlimeMod.id(entryId.substring("chicken:".length()) + "_spawn_egg");
        } else if (entryId.startsWith("item:")) {
            id = Identifier.tryParse(entryId.substring("item:".length()));
        }
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static String formatShortId(String entryId) {
        int lastColon = entryId.lastIndexOf(':');
        String raw = lastColon >= 0 ? entryId.substring(lastColon + 1) : entryId;
        if (raw.length() > 6) return raw.substring(0, 6);
        return raw;
    }

    private McSlimeHudOverlay() {}
}
