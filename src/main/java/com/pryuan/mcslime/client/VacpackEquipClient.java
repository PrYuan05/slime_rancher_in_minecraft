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
 * Client side of the equipped Vacpack (SR2 style): the vanilla 9-slot hotbar stays as it is; while equipped the
 * mouse wheel picks Vacpack slots (cards above the hotbar), left click shoots, right click vacuums, and the
 * number keys switch hotbar slots as usual (which puts the Vacpack away).
 */
public final class VacpackEquipClient {

    public static boolean isEquipped() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getData(McSlimeAttachments.VACPACK_DATA).isEquipped();
    }

    private static void send(int action) {
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(action));
    }

    /** Number keys 1-9 are left to the vanilla hotbar (picking another slot puts the Vacpack away). */
    public static void onClientTickPre(ClientTickEvent.Pre event) {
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

    /** Vanilla hotbar stays; only its item-name popup is hidden while holding the Vacpack (it would sit on the cards). */
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof com.pryuan.mcslime.item.VacpackItem
                && event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME)) {
            event.setCanceled(true);
        }
    }

    private VacpackEquipClient() {}
}
