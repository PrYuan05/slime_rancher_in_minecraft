package com.pryuan.mcslime.client;

import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Client side of the equipped Vacpack (SR2 style): while equipped, the Vacpack slots take over the hotbar --
 * number keys 1-5 and the mouse wheel pick Vacpack slots (the held hotbar slot stays on the Vacpack),
 * left click shoots, right click vacuums, and the vanilla hotbar is replaced by the Vacpack cards.
 */
public final class VacpackEquipClient {

    public static boolean isEquipped() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getData(McSlimeAttachments.VACPACK_DATA).isEquipped();
    }

    private static void send(int action) {
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(action));
    }

    /** Before vanilla handles keybinds: steal the hotbar number keys for Vacpack slots. */
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null || !isEquipped()) return;
        VacpackInventoryModel vac = mc.player.getData(McSlimeAttachments.VACPACK_DATA);
        int slots = vac.hasWaterTank() ? VacpackInventoryModel.TOTAL_SLOTS : VacpackInventoryModel.VAC_SLOT_COUNT;
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            while (mc.options.keyHotbarSlots[i].consumeClick()) {
                if (i < slots) send(10 + i);
            }
        }
    }

    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() != null || !isEquipped()) return;
        if (event.getScrollDeltaY() != 0) {
            send(event.getScrollDeltaY() > 0 ? 0 : 1);
            event.setCanceled(true);
        }
    }

    /** Left click shoots the selected slot (right click keeps vacuuming via the item). */
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isEquipped()) return;
        if (event.isAttack()) {
            send(2);
            event.setSwingHand(false);
            event.setCanceled(true);
        } else if (event.isPickBlock()) {
            event.setCanceled(true);
        }
    }

    /** Equipped: the Vacpack cards replace the vanilla hotbar (and its item-name popup). */
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (!isEquipped()) return;
        if (event.getName().equals(VanillaGuiLayers.HOTBAR) || event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME)) {
            event.setCanceled(true);
        }
    }

    private VacpackEquipClient() {}
}
