package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Slime Bait gadget: load any Fruit, Veggie, or Meat food to attract matching slimes within 16 blocks.
 */
public class SlimeBaitBlock extends Block implements EntityBlock {
    public SlimeBaitBlock(Properties properties) {
        super(properties.strength(1.5F).noOcclusion());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SlimeBaitBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.SLIME_BAIT.get()
                ? (lvl, p, st, be) -> SlimeBaitBlockEntity.serverTick(lvl, p, st, (SlimeBaitBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!(sl.getBlockEntity(pos) instanceof SlimeBaitBlockEntity be)) return InteractionResult.PASS;

        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        SlimeDiet cat = SlimeFoodRegistry.getFoodCategory(id.getNamespace(), id.getPath());
        if (cat == SlimeDiet.FRUIT || cat == SlimeDiet.VEGGIE || cat == SlimeDiet.MEAT) {
            be.setDietFilter(cat.name());
            if (!player.getAbilities().instabuild) stack.shrink(1);
            sl.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime_bait.set", cat.name()));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof SlimeBaitBlockEntity be) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime_bait.status", be.getDietFilter()));
        }
        return InteractionResult.SUCCESS;
    }
}
