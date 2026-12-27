package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.util.TriState;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A machine that answers a sneaking right click with an item, such as selling the whole stack at once. While somebody sneaks with something in
 * a hand the game passes the block over and asks only the item, so the click has to be sent on to it.
 */
public interface SneakClickBlock {
    /** Whether a sneaking click with this item is meant for the machine. */
    boolean answersSneaking(ItemStack stack);

    @EventBusSubscriber(modid = McSlimeMod.MODID)
    final class Clicks {
        private Clicks() {}

        @SubscribeEvent
        static void onUse(PlayerInteractEvent.RightClickBlock event) {
            if (event.getEntity().isSecondaryUseActive() && event.getUseBlock().isDefault()
                    && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SneakClickBlock machine && machine.answersSneaking(event.getItemStack())) {
                event.setUseBlock(TriState.TRUE);
            }
        }
    }
}
