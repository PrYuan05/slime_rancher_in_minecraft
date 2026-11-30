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
 * Client side of the equipped Vacpack (SR2 style, design A): the Vacpack's storage is hotbar slots 6-9. Equipped,
 * 4 cards show one page of the hotbar (1-4 / 5-8 / 9,1,2,3): the wheel picks a card, the page key (Alt, rebindable)
 * + wheel flips the page, left click shoots the card's item, right click vacuums; number keys still pick hotbar slots.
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

    /** Equipped: wheel picks a card; page key (Alt) + wheel flips to the next / previous 4 hotbar slots. */
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() != null || !isEquipped()) return;
        if (event.getScrollDeltaY() != 0) {
            boolean page = McSlimeClient.KEY_VAC_PAGE.isDown();
            if (page) send(event.getScrollDeltaY() > 0 ? 4 : 5);
            else send(event.getScrollDeltaY() > 0 ? 0 : 1);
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

    /** Equipped: the 4 Vacpack cards stand in for the vanilla hotbar (and its item-name popup). */
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (!isEquipped()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof com.pryuan.mcslime.item.VacpackItem)) return;
        if (event.getName().equals(VanillaGuiLayers.HOTBAR) || event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME)) {
            event.setCanceled(true);
        }
    }

    /** Inventory screens: teal frames around hotbar slots 6-9 (the Vacpack's slots; stored slimes live only there). */
    public static void onScreenRender(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> scr)) return;
        var g = event.getGuiGraphics();
        for (net.minecraft.world.inventory.Slot slot : scr.getMenu().slots) {
            if (slot.container instanceof net.minecraft.world.entity.player.Inventory
                    && com.pryuan.mcslime.vacpack.VacHotbar.isVacSlot(slot.getContainerSlot())) {
                int x = scr.getLeftPos() + slot.x - 1, y = scr.getTopPos() + slot.y - 1;
                int c = 0xFF2BB5C9;
                g.fill(x, y, x + 18, y + 1, c);
                g.fill(x, y + 17, x + 18, y + 18, c);
                g.fill(x, y, x + 1, y + 18, c);
                g.fill(x + 17, y, x + 18, y + 18, c);
            }
        }
    }

    private VacpackEquipClient() {}
}
