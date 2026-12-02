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
 * the big cards show slots 6-9 (or, page key Alt + wheel, the four other slots), the wheel picks a card, left click
 * shoots its item, right click vacuums; number keys still pick hotbar slots. Not equipped, the hotbar is drawn as
 * compact SR2 cards.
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null) return;
        var vac = mc.player.getData(McSlimeAttachments.VACPACK_DATA);
        boolean holding = vac.isEquipped()
                || mc.player.getMainHandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get())
                || mc.player.getOffhandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get());
        if (holding && vac.hasJetpack() && mc.options.keyJump.isDown()
                && !mc.player.onGround() && !mc.player.isInWater()) {
            send(6);
        }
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
            VacpackHandAnimator.triggerShoot();
            send(2);
            event.setSwingHand(false);
            event.setCanceled(true);
        } else if (event.isPickBlock()) {
            event.setCanceled(true);
        }
    }

    /** Our SR2 cards always stand in for the vanilla hotbar; equipped, the item-name popup goes too. */
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        if (event.getName().equals(VanillaGuiLayers.HOTBAR) || event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH)
                || event.getName().equals(VanillaGuiLayers.FOOD_LEVEL) || event.getName().equals(VanillaGuiLayers.ARMOR_LEVEL)
                || event.getName().equals(VanillaGuiLayers.AIR_LEVEL) || event.getName().equals(VanillaGuiLayers.VEHICLE_HEALTH)) {
            event.setCanceled(true);   // replaced by our cards and StatBarsHud
        } else if (isEquipped() && mc.player.getMainHandItem().getItem() instanceof com.pryuan.mcslime.item.VacpackItem
                && (event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME) || event.getName().equals(VanillaGuiLayers.EXPERIENCE_LEVEL)
                    || event.getName().equals(VanillaGuiLayers.CONTEXTUAL_INFO_BAR) || event.getName().equals(VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND))) {
            event.setCanceled(true);   // V mode: XP moves into the side column (StatBarsHud)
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
