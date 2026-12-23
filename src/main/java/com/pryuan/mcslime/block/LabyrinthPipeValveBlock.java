package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * A Grey Labyrinth handwheel valve (SR2 labyPipeDecoValve_01): a brass drum and dome on a pipe or a wall, a three-spoke
 * handwheel on a short stem. FACING is the way it points (its back on the pipe or wall); the block model is the still
 * base and {@code LabyrinthValveRenderer} turns the wheel (user: make it turn; SR2's own valve does not).
 * <p>
 * The drum is 28 px across, wider than the block: {@link #OFFSET} moves the whole valve half a block along world x, y
 * or z, so one set on a 2 x 2 pipe's side sits on the pipe's centre line, which runs between two blocks. Placed by the labyrinth
 * (LabyrinthValvePlacer) or by hand on the clicked face.
 */
public class LabyrinthPipeValveBlock extends LabyrinthPipeWaterBlock implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Offset> OFFSET = EnumProperty.create("offset", Offset.class);

    /** Half a block along world +x, +y or +z, or none (an offset along the valve's own axis counts as none). */
    public enum Offset implements StringRepresentable {
        NONE("none"), X("x"), Y("y"), Z("z");
        private final String name;
        Offset(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
    }

    /** The drum inside the block (9 px deep from its back), by facing. */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.UP, Block.box(0, 0, 0, 16, 9, 16),
            Direction.DOWN, Block.box(0, 7, 0, 16, 16, 16),
            Direction.NORTH, Block.box(0, 0, 7, 16, 16, 16),
            Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 9),
            Direction.EAST, Block.box(0, 0, 0, 9, 16, 16),
            Direction.WEST, Block.box(7, 0, 0, 16, 16, 16)));

    public LabyrinthPipeValveBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(OFFSET, Offset.NONE).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, OFFSET);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return placedIn(context.getLevel(), context.getClickedPos(), this.defaultBlockState().setValue(FACING, context.getClickedFace()));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthPipeValveBlockEntity(pos, state);
    }
}
