package com.pryuan.mcslime.item;

import com.pryuan.mcslime.client.ClientScreenOpener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Portable Slimepedia guidebook displaying discovered slimes, strict diets, villager buyers, and ranch tips.
 */
public class SlimepediaItem extends Item {
    public SlimepediaItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            ClientScreenOpener.openSlimepediaScreen();
        }
        return InteractionResult.SUCCESS;
    }
}
