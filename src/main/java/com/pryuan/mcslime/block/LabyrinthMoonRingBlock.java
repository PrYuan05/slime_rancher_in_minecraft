package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tower B's moon ring (SR2 labyWater_platformMoon_01 on labyrinthPlatform01): the open stone ring on its round stone
 * and bronze base in the middle of the tower's top room, five blocks drawn together. {@link #PART} 0 is the base on
 * the floor; 1-4 hold the ring's lower left, lower right, upper left and upper right quarters, at (-1, 2), (1, 2),
 * (-1, 4) and (1, 4) blocks across and up from the base (across: to the right seen from the ring's front, {@link #FACING}
 * north = seen from the south). Models: scripts/sr2/moon_ring_model.py. Only the base stops you; the ring is looks.
 */
public class LabyrinthMoonRingBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 4);

    public LabyrinthMoonRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == 0 ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
}
