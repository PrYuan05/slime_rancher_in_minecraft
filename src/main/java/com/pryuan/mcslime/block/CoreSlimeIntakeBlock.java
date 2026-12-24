package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The machine of the last battle that slimes are shot into: {@link #WIDE} x {@link #HIGH} blocks. Part 0 is the lowest one on the left, seen
 * from its front ({@link #FACING}); the parts go to the right, then up. {@link #LIT}: it takes slimes now.
 * {@link #FILL}: how full its gauge is, only on the part that has the gauge ({@link #GAUGE}, the highest one on the left).
 */
public class CoreSlimeIntakeBlock extends Block {
    public static final int WIDE = 2, HIGH = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * HIGH - 1);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int GAUGE = 6, FULL = 6;
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, FULL);

    public CoreSlimeIntakeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(FILL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, LIT, FILL);
    }

    /** All its blocks, with part 0 at this spot. */
    public Map<BlockPos, BlockState> cells(BlockPos at, Direction facing, boolean lit, int fill) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < WIDE * HIGH; part++)
            out.put(at.relative(facing.getCounterClockWise(), part % WIDE).above(part / WIDE),
                    defaultBlockState().setValue(PART, part).setValue(FACING, facing).setValue(LIT, lit).setValue(FILL, part == GAUGE ? fill : 0));
        return out;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(PART);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(PART, part / WIDE * WIDE + WIDE - 1 - part % WIDE);
    }
}
