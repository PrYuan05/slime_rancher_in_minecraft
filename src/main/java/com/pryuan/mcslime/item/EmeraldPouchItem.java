package com.pryuan.mcslime.item;

import com.pryuan.mcslime.client.ClientScreenOpener;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Opens the virtual Emerald Coin Pouch UI for 1:1 deposit/withdrawal of Vanilla Emeralds.
 */
public class EmeraldPouchItem extends Item {
    public EmeraldPouchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            ClientScreenOpener.openEmeraldPouchScreen();
        } else {
            long bal = player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
            player.sendOverlayMessage(Component.translatable("gui.mcslime.emerald_pouch.balance", bal));
        }
        return InteractionResult.SUCCESS;
    }
}
