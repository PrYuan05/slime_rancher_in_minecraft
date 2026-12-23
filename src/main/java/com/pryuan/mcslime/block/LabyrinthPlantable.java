package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;

/** What the sky buildings' pots and planters share: the plant stands in them, as part of the block, so it cannot float. */
final class LabyrinthPlantable {
    private LabyrinthPlantable() {}

    static final EnumProperty<Plant> PLANT = EnumProperty.create("plant", Plant.class);

    public enum Plant implements StringRepresentable {
        NONE("none"), BLUE("blue"), PINK("pink"), DREAM("dream");

        private final String id;

        Plant(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }

        Block block() {
            return switch (this) {
                case NONE -> Blocks.AIR;
                case BLUE -> McSlimeBlocks.SS_BLUE_TUFT.get();
                case PINK -> McSlimeBlocks.SS_PINK_TUFT.get();
                case DREAM -> McSlimeBlocks.DREAM_TUFT.get();
            };
        }
    }

    /** Puts the tuft in the player's hand into an empty pot. */
    static InteractionResult plant(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (stack.getItem() instanceof BlockItem item) {
            for (Plant p : Plant.values()) {
                if (p == Plant.NONE || item.getBlock() != p.block()) continue;
                if (state.getValue(PLANT) != Plant.NONE) return InteractionResult.CONSUME;
                level.setBlockAndUpdate(pos, state.setValue(PLANT, p));
                level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
                stack.consume(1, player);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Takes the plant out again with an empty hand. */
    static InteractionResult take(BlockState state, Level level, BlockPos pos, Player player) {
        Plant p = state.getValue(PLANT);
        if (p == Plant.NONE) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.setValue(PLANT, Plant.NONE));
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            ItemStack out = new ItemStack(p.block());
            if (!player.addItem(out)) Block.popResource(level, pos.above(), out);
        }
        return InteractionResult.SUCCESS;
    }
}
