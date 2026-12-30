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
    private static final com.pryuan.mcslime.vacpack.JetpackClimb JETPACK_CLIMB = new com.pryuan.mcslime.vacpack.JetpackClimb();
    /** Climb cap: 12 blocks, 24 with the Refinery's jetpack booster (route A tiers, blueprint 7-a). */
    private static double jetpackMaxHeight() {
        var p = Minecraft.getInstance().player;
        return p == null ? com.pryuan.mcslime.item.JetpackBoosterItem.BASE_CLIMB : com.pryuan.mcslime.item.JetpackBoosterItem.climbCap(p);
    }
    private static long lastPulseClientMs = 0L;
    private static final long PULSE_COOLDOWN_MS = 2500L;
    private static boolean jetpackingNow = false;
    private static int jetpackWarnCooldown = 0;
    private static int holdShootCooldown = 0;
    private static ContinuousLoopSound jetpackLoopSound = null;

    public static void markPulseUsed() { lastPulseClientMs = System.currentTimeMillis(); }

    /** 1.0 = full climb remaining, 0.0 = reached the climb ceiling (12 blocks, 24 boosted). */
    public static float jetpackRemainingFrac() {
        var p = Minecraft.getInstance().player;
        if (p == null || p.onGround() || p.isInWater()) return 1.0F;
        double climbed = JETPACK_CLIMB.climbed(p.getY());
        return (float) Math.max(0.0D, Math.min(1.0D, 1.0D - climbed / jetpackMaxHeight()));
    }

    public static int jetpackRemainingBlocks() {
        return Math.round(jetpackRemainingFrac() * (float) jetpackMaxHeight());
    }

    /** 1.0 = Pulse Wave ready, 0..1 = recharging. */
    public static float pulseReadyFrac() {
        long elapsed = System.currentTimeMillis() - lastPulseClientMs;
        return elapsed >= PULSE_COOLDOWN_MS ? 1.0F : Math.max(0.0F, elapsed / (float) PULSE_COOLDOWN_MS);
    }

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
        var player = mc.player;
        if (jetpackWarnCooldown > 0) jetpackWarnCooldown--;
        if (player == null) {
            holdShootCooldown = 0;
            stopJetpackAudio(mc, null);
            return;
        }
        // Hold left-click rapid-fire while Vacpack is equipped (every 3 ticks after initial press)
        if (mc.gui.screen() == null && isEquipped() && mc.options.keyAttack.isDown()) {
            if (holdShootCooldown > 0) {
                holdShootCooldown--;
            } else {
                VacpackHandAnimator.triggerShoot();
                send(2);
                holdShootCooldown = 3;
            }
        } else {
            holdShootCooldown = 0;
        }
        JETPACK_CLIMB.tick(player.getY(), player.getDeltaMovement().y, player.onGround() || player.isInWater());
        if (mc.gui.screen() != null || player.getAbilities().flying) {
            stopJetpackAudio(mc, player);
            return;
        }
        var vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        if (!vac.hasJetpack() || !mc.options.keyJump.isDown() || player.onGround() || player.isInWater()) {
            stopJetpackAudio(mc, player);
            return;
        }

        // Check if player owns a Vacpack in inventory or equipped
        boolean hasVac = vac.isEquipped()
                || player.getMainHandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get())
                || player.getOffhandItem().is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get());
        if (!hasVac) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).is(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get())) {
                    hasVac = true;
                    break;
                }
            }
        }
        if (!hasVac) {
            stopJetpackAudio(mc, player);
            return;
        }

        var dm = player.getDeltaMovement();
        if (JETPACK_CLIMB.carried(dm.y)) {                                   // a geyser throws the player up faster than the jetpack flies: it starts when that is spent
            stopJetpackAudio(mc, player);
            return;
        }
        if (JETPACK_CLIMB.climbed(player.getY()) < jetpackMaxHeight()) {
            JETPACK_CLIMB.push();
            player.setDeltaMovement(dm.x, com.pryuan.mcslime.vacpack.JetpackClimb.pushed(dm.y), dm.z);
            player.resetFallDistance();
            send(6);
            if (!jetpackingNow) {
                jetpackingNow = true;
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.JETPACK_START.get(), 0.45F, 1.0F);
            }
            if (jetpackLoopSound == null || jetpackLoopSound.isStopped()) {
                jetpackLoopSound = new ContinuousLoopSound(
                        com.pryuan.mcslime.registry.McSlimeSounds.JETPACK_LOOP.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        player,
                        0.40F,
                        1.0F,
                        () -> jetpackingNow
                );
                mc.getSoundManager().play(jetpackLoopSound);
            }
        } else {
            stopJetpackAudio(mc, player);
            if (dm.y > 0.0D) {
                // Reached the climb ceiling (12, or 24 boosted): stop upward climb
                player.setDeltaMovement(dm.x, 0.0D, dm.z);
            }
            if (jetpackWarnCooldown == 0) {
                jetpackWarnCooldown = 25;
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.JETPACK_WARNING.get(), 0.45F, 1.0F);
            }
        }
    }

    private static void stopJetpackAudio(Minecraft mc, net.minecraft.world.entity.player.Player player) {
        if (jetpackingNow) {
            jetpackingNow = false;
            if (player != null) {
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.JETPACK_END.get(), 0.42F, 1.0F);
            }
        }
        if (jetpackLoopSound != null && (jetpackLoopSound.isStopped() || player == null || mc.level == null)) {
            if (!jetpackLoopSound.isStopped()) {
                mc.getSoundManager().stop(jetpackLoopSound);
            }
            jetpackLoopSound = null;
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
            holdShootCooldown = 4;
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
