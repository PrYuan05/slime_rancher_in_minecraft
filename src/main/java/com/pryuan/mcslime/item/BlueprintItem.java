package com.pryuan.mcslime.item;

import com.pryuan.mcslime.economy.RefineryBlueprints;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A blueprint (SR2: found in treasure pods and behind doors): right-click to learn it, which uses it up and unlocks its
 * Refinery recipe for this player ({@link RefineryBlueprints}). A blueprint already learned stays in the hand.
 */
public class BlueprintItem extends Item {
    private final String blueprint;

    public BlueprintItem(Properties properties, String blueprint) {
        super(properties.stacksTo(1));
        this.blueprint = blueprint;
    }

    public String blueprint() {
        return blueprint;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (!RefineryBlueprints.learn(sp, blueprint)) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.blueprint.known"));
            return InteractionResult.FAIL;
        }
        level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.4F);
        sp.sendOverlayMessage(Component.translatable("message.mcslime.blueprint.learned", stack.getHoverName()));
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
