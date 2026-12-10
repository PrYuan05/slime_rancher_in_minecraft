package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One quarter of SR2's big round lily pad: four of these on open water make one 2×2 pad.
 * {@link #CORNER} is the quarter's place in the world (0 north-west, 1 north-east, 2 south-west, 3 south-east);
 * {@link #ROT} turns the whole pad by 90° steps, so the blockstate picks the texture quarter that lands there.
 * Worldgen places the four quarters, {@link #orient} gives them one shared turn from the pad's position,
 * and breaking any quarter takes the whole pad with it.
 */
public class GiantLilypadBigBlock extends LilyPadBlock {
    public static final IntegerProperty CORNER = IntegerProperty.create("corner", 0, 3);
    public static final IntegerProperty ROT = IntegerProperty.create("rot", 0, 3);
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 1.5);

    public GiantLilypadBigBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CORNER, 0).setValue(ROT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CORNER, ROT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The same turn for all four quarters, chosen from the pad's north-west block. */
    public static BlockState orient(BlockState state, BlockPos pos) {
        int c = state.getValue(CORNER);
        long x = pos.getX() - (c & 1), z = pos.getZ() - (c >> 1);
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        return state.setValue(ROT, (int) (h & 3));
    }

    /** A quarter whose neighbour in the pad is gone goes too, so the pad never stays half broken. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        int c = state.getValue(CORNER);
        int cx = c & 1, cz = c >> 1;
        Direction partner = null;
        if (dir == (cx == 0 ? Direction.EAST : Direction.WEST)) partner = dir;
        if (dir == (cz == 0 ? Direction.SOUTH : Direction.NORTH)) partner = dir;
        if (partner != null) {
            int want = dir.getAxis() == Direction.Axis.X ? c ^ 1 : c ^ 2;
            if (!neighbourState.is(this) || neighbourState.getValue(CORNER) != want
                    || !neighbourState.getValue(ROT).equals(state.getValue(ROT))) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeItems.GIANT_LILYPAD_ITEM.get());
    }
}
