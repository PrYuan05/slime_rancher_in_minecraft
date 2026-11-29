package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Rainbow Treasure Pod found across Rainbow Fields & Starlight Strand!
 * Right-click pops it open to reward Fashion Accessories, Slime Toys, Plorts, and Emerald Pouch coins!
 */
public class TreasurePodBlock extends Block {
    public TreasurePodBlock(Properties properties) {
        super(properties.strength(2.5F).noOcclusion());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            RandomSource rng = serverLevel.getRandom();
            Item[] lootPool = new Item[]{
                    McSlimeItems.BEACH_BALL.get(),
                    McSlimeItems.BUZZY_BEE.get(),
                    McSlimeItems.RUBBER_DUCKY.get(),
                    McSlimeItems.ACCESSORY_RIBBON_BOW.get(),
                    McSlimeItems.ACCESSORY_SUNGLASSES.get(),
                    McSlimeItems.ACCESSORY_MINI_CROWN.get(),
                    McSlimeItems.ACCESSORY_FLOWER_CROWN.get(),
                    McSlimeItems.ACCESSORY_TOP_HAT.get(),
                    McSlimeItems.ACCESSORY_HYDRO_BUBBLE.get()
            };
            Item reward = lootPool[rng.nextInt(lootPool.length)];
            popResource(serverLevel, pos, new ItemStack(reward));
            popResource(serverLevel, pos, new ItemStack(McSlimeItems.HONEY_PLORT.get(), 2 + rng.nextInt(3)));

            int bonusEmeralds = 8 + rng.nextInt(12);
            player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(bonusEmeralds);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);

            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                    18, 0.4, 0.4, 0.4, 0.06);
            serverLevel.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.3F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.pod.opened")
                    .append(" (+" + bonusEmeralds + " Emeralds)"));
            serverLevel.removeBlock(pos, false);
        }
        return InteractionResult.SUCCESS;
    }
}
