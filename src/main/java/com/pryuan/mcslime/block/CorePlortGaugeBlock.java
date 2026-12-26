package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashMap;
import java.util.Map;

/** The glass tube beside a {@link CorePlortIntakeBlock}, {@link #HIGH} blocks from {@link #PART} 0 up: {@link #FILL} plorts are in. */
public class CorePlortGaugeBlock extends Block {
    public static final int HIGH = 4, FULL = 6;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HIGH - 1);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, FULL);
    private static final VoxelShape TOP = Block.box(0, 0, 0, 16, 3, 16);

    public CorePlortGaugeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH).setValue(FILL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, FILL);
    }

    /** All its blocks, with the lowest at this spot. */
    public Map<BlockPos, BlockState> cells(BlockPos at, Direction facing, int fill) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < HIGH; part++) out.put(at.above(part), defaultBlockState().setValue(PART, part).setValue(FACING, facing).setValue(FILL, fill));
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == HIGH - 1 ? TOP : Shapes.block();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }
}
