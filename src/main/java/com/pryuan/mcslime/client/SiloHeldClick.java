package com.pryuan.mcslime.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.item.VacpackItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * One press of the use key moves a silo's screen on by one slot. The game clicks again every four ticks while the key is kept down, and the
 * slots would run past; so those repeated clicks stop here as long as the crosshair is on what chooses a slot.
 */
public final class SiloHeldClick {
    /** The key has gone down since the last click. */
    private static boolean pressed;

    private SiloHeldClick() {}

    static void onMouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == InputConstants.PRESS && Minecraft.getInstance().options.keyUse.matches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) pressed = true;
    }

    static void onKey(InputEvent.Key event) {
        if (event.getAction() == InputConstants.PRESS && Minecraft.getInstance().options.keyUse.matches(event.getKeyEvent())) pressed = true;
    }

    static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) return;
        boolean first = pressed;
        pressed = false;
        if (!first && chooses(Minecraft.getInstance())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Whether a click now would choose a slot: with an empty hand or the Vacpack; anything else is stored. */
    private static boolean chooses(Minecraft mc) {
        if (mc.player == null || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof SiloBlock)) return false;
        ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty() && mc.player.isShiftKeyDown()) return true;
        return (held.isEmpty() || held.getItem() instanceof VacpackItem) && SiloBlock.spot(state, hit.getBlockPos(), hit, mc.player.getEyePosition()).chooses();
    }
}
