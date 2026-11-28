package com.pryuan.mcslime.block;

import com.pryuan.mcslime.client.ClientScreenOpener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive Large Refinery block!
 * - Right-click holding a Plort deposits it straight into the Refinery storage
 * - Empty-hand right-click opens the Interactive Refinery Crafting Screen
 * - Also accepts Plorts shot directly from the Vacpack!
 */
public class RefineryBlock extends Block implements EntityBlock {
    public RefineryBlock(Properties properties) {
        super(properties.strength(3.5F));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RefineryBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RefineryBlockEntity refinery) {
                int amt = player.isShiftKeyDown() ? stack.getCount() : 1;
                refinery.depositMaterial(key.toString(), amt);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(amt);
                }
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.7F, 1.4F);
                player.sendOverlayMessage(Component.literal(
                        "Deposited " + amt + "x " + stack.getHoverName().getString()
                                + " (Total: " + refinery.getStoredCount(key.toString()) + ")"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            ClientScreenOpener.openRefineryScreen(pos);
        }
        return InteractionResult.SUCCESS;
    }
}
