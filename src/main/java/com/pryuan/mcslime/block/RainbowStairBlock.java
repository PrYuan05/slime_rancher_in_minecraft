package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jspecify.annotations.Nullable;

/**
 * A stone stair in a Grey Labyrinth gate's rainbow plane, "rainbow-logged" the way a waterlogged stair holds water: the
 * stair keeps its own shape and collision (you can still walk up it), and while its gate is open the rainbow sheet
 * fills the part of the cell the stair leaves empty, in the same row ({@link RainbowArchVeilBlock#ROW}) and alignment
 * as the veil beside it, so the curtain runs on through the stair (the models: blockstates/rainbow_labyrinth_stone_brick_stairs).
 * Lit by its gate's flag like the veil ({@link RainbowArchVeilBlockEntity}).
 */
public class RainbowStairBlock extends StairBlock implements EntityBlock {
    public RainbowStairBlock(BlockState base, Properties properties) {
        super(base, properties.lightLevel(s -> s.getValue(RainbowArchVeilBlock.LIT) ? 12 : 0));
        registerDefaultState(defaultBlockState().setValue(RainbowArchVeilBlock.ROW, 0).setValue(RainbowArchVeilBlock.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RainbowArchVeilBlock.ROW, RainbowArchVeilBlock.LIT);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RainbowArchVeilBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.RAINBOW_ARCH_VEIL.get()
                ? (l, p, s, be) -> RainbowArchVeilBlockEntity.serverTick((ServerLevel) l, p, s, (RainbowArchVeilBlockEntity) be)
                : null;
    }
}
