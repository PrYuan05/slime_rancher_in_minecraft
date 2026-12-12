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
 * fills the part of the cell the stair leaves empty with its tile of the veil's picture ({@link RainbowArchVeilBlock#COL};
 * the stairs stand only at the opening's top corners, tile row 6), so the curtain runs on through the stair (the models:
 * blockstates/rainbow_labyrinth_stone_brick_stairs, written by docs/art_spec_v7/labyrinth/gen_rainbow_veil_models.py).
 * Lit by its gate's flag like the veil ({@link RainbowArchVeilBlockEntity}).
 */
public class RainbowStairBlock extends StairBlock implements EntityBlock {
    public RainbowStairBlock(BlockState base, Properties properties) {
        super(base, properties.lightLevel(s -> s.getValue(RainbowArchVeilBlock.LIT) ? 12 : 0));
        registerDefaultState(defaultBlockState().setValue(RainbowArchVeilBlock.COL, 0).setValue(RainbowArchVeilBlock.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RainbowArchVeilBlock.COL, RainbowArchVeilBlock.LIT);
    }

    /** East / west stairs fill along x, north / south ones along z (the fill models' y 90): turned or mirrored, the tile columns run back where the cells do. */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        boolean x = state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.X;
        if (RainbowArchVeilBlock.flipsColumns(x, rotation)) state = state.setValue(RainbowArchVeilBlock.COL, 7 - state.getValue(RainbowArchVeilBlock.COL));
        return super.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        boolean x = state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.X;
        if (RainbowArchVeilBlock.flipsColumns(x, mirror)) state = state.setValue(RainbowArchVeilBlock.COL, 7 - state.getValue(RainbowArchVeilBlock.COL));
        return super.mirror(state, mirror);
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
