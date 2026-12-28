package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The plate over a bronze gate that tells which mechanism opens it (SR2's labyDoorSymbolDecal_bronze_Lava, sheet 104): a ring of stone on the wall, a
 * bronze disc in it, and on that the sign of lava. The sign is a pale relief; once the gate under it opens it glows ({@link #lightOver}).
 *
 * <p>All of it is one model in one block, 37 pixels across (docs/art_spec_v7/labyrinth/bronze_set/symbol_plate.py). A gate is four blocks wide, so the
 * plate's middle lies on an edge between two blocks: that of its own and the next one to the right of who looks at it.
 */
public class LabyrinthSymbolPlateBlock extends Block {
    /** Where it looks: away from its wall. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape NORTH = Block.box(0, 0, 6, 16, 16, 16), EAST = Block.box(0, 0, 0, 10, 16, 16), SOUTH = Block.box(0, 0, 0, 16, 16, 10), WEST = Block.box(6, 0, 0, 16, 16, 16);

    public LabyrinthSymbolPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** Lights the plates on both sides of the wall over a {@link LabyrinthCopperGateBlock} whose first cell is {@code origin}. */
    static void lightOver(ServerLevel level, BlockPos origin, int turn) {
        Vec3 middle = LabyrinthCopperGateBlock.middle(origin, turn);
        BlockPos over = BlockPos.containing(middle.x, origin.getY() + LabyrinthCopperGateBlock.HEIGHT, middle.z);
        for (BlockPos p : BlockPos.betweenClosed(over.offset(-1, 0, -1), over.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof LabyrinthSymbolPlateBlock && !state.getValue(LIT)) level.setBlock(p.immutable(), state.setValue(LIT, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** Looks the right way, but its middle is then on the block's other edge: a mirrored plate has to move by one. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
