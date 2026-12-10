package com.pryuan.mcslime.item;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Jetpack booster (Refinery, route A M2, blueprint 7-a): the jetpack starts at a 12-block climb so the early
 * islands' 8-12 block ledges need it and the 15-20 block gates (the Ember waterfall vault) do not open yet. Using
 * the booster raises the climb back to 24 blocks for good.
 */
public class JetpackBoosterItem extends Item {
    /** Climb cap of the jetpack without and with the booster. */
    public static final double BASE_CLIMB = 12.0D, BOOSTED_CLIMB = 24.0D;

    public JetpackBoosterItem(Item.Properties properties) {
        super(properties);
    }

    /** The jetpack climb cap for this player (client and server agree through the synced attachment). */
    public static double climbCap(Player player) {
        return Boolean.TRUE.equals(player.getData(McSlimeAttachments.JETPACK_BOOSTED)) ? BOOSTED_CLIMB : BASE_CLIMB;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!sp.getData(McSlimeAttachments.VACPACK_DATA).hasJetpack()) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.jetpack_booster.need_jetpack"));
            return InteractionResult.FAIL;
        }
        if (Boolean.TRUE.equals(sp.getData(McSlimeAttachments.JETPACK_BOOSTED))) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.jetpack_booster.already"));
            return InteractionResult.FAIL;
        }
        sp.setData(McSlimeAttachments.JETPACK_BOOSTED, Boolean.TRUE);
        sp.syncData(McSlimeAttachments.JETPACK_BOOSTED);
        if (!sp.getAbilities().instabuild) sp.getItemInHand(hand).shrink(1);
        sp.sendOverlayMessage(Component.translatable("message.mcslime.jetpack_booster.done"));
        level.playSound(null, sp.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        return InteractionResult.SUCCESS;
    }
}
