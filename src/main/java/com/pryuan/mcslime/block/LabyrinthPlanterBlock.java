package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A planter just over half a block high that joins up: no wall towards a planter next to it, so any row, corner, T or cross of
 * them is one trough. Models: {@code scripts/sr2/labyrinth_pots_model.py}.
 *
 * <p>The four corner properties say whether the planter across that corner is there too, which decides between soil and an
 * inner corner post. They only matter where both sides beside the corner are joined; a change across a corner then always
 * changes one of those two neighbours as well, and that is what tells this block.
 */
public class LabyrinthPlanterBlock extends Block {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    public static final BooleanProperty[] SIDE = {BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST};
    /** Between side i and the next one clockwise. */
    public static final BooleanProperty[] CORNER = {BooleanProperty.create("north_east"), BooleanProperty.create("south_east"),
            BooleanProperty.create("south_west"), BooleanProperty.create("north_west")};
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

    public LabyrinthPlanterBlock(Properties properties) {
        super(properties);
        BlockState s = stateDefinition.any().setValue(LabyrinthPlantable.PLANT, LabyrinthPlantable.Plant.NONE);
        for (int i = 0; i < 4; i++) s = s.setValue(SIDE[i], false).setValue(CORNER[i], false);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDE).add(CORNER).add(LabyrinthPlantable.PLANT);
    }

    private BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (int i = 0; i < 4; i++) {
            BlockPos side = pos.relative(SIDES[i]), next = pos.relative(SIDES[(i + 1) % 4]), across = side.relative(SIDES[(i + 1) % 4]);
            boolean a = level.getBlockState(side).is(this), b = level.getBlockState(next).is(this);
            state = state.setValue(SIDE[i], a).setValue(CORNER[i], a && b && level.getBlockState(across).is(this));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir.getAxis().isHorizontal() ? joined(state, level, pos) : state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int by = rotation.ordinal();   // none, 90, 180, 270 clockwise
        BlockState out = state;
        for (int i = 0; i < 4; i++) out = out.setValue(SIDE[(i + by) % 4], state.getValue(SIDE[i])).setValue(CORNER[(i + by) % 4], state.getValue(CORNER[i]));
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        BlockState out = state;
        for (int i = 0; i < 4; i++) {
            int side = mirror == Mirror.LEFT_RIGHT ? (6 - i) % 4 : (4 - i) % 4;     // north and south change places, or east and west
            int corner = mirror == Mirror.LEFT_RIGHT ? (5 - i) % 4 : 3 - i;
            out = out.setValue(SIDE[side], state.getValue(SIDE[i])).setValue(CORNER[corner], state.getValue(CORNER[i]));
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return LabyrinthPlantable.plant(stack, state, level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return LabyrinthPlantable.take(state, level, pos, player);
    }
}
