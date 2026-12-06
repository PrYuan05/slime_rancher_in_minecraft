package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Outer paver + low white bolted rail block for Partner's 9x9 Garden Plot (machines_plan.md §2 & §5.3).
 * Rail rises 5/16 block above the paver (below player step-up height 0.6), so players walk smoothly into the 7x7 soil bed.
 * Automatically connects to neighboring GardenRailBlocks like vanilla stairs (straight / inner / outer corners)!
 */
public class GardenRailBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;

    private static final VoxelShape PAVER = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape BAR_NORTH = Block.box(0.0, 16.0, 0.0, 16.0, 21.0, 8.0);
    private static final VoxelShape BAR_SOUTH = Block.box(0.0, 16.0, 8.0, 16.0, 21.0, 16.0);
    private static final VoxelShape BAR_WEST = Block.box(0.0, 16.0, 0.0, 8.0, 21.0, 16.0);
    private static final VoxelShape BAR_EAST = Block.box(8.0, 16.0, 0.0, 16.0, 21.0, 16.0);

    private static final VoxelShape QUAD_NW = Block.box(0.0, 16.0, 0.0, 8.0, 21.0, 8.0);
    private static final VoxelShape QUAD_NE = Block.box(8.0, 16.0, 0.0, 16.0, 21.0, 8.0);
    private static final VoxelShape QUAD_SE = Block.box(8.0, 16.0, 8.0, 16.0, 21.0, 16.0);
    private static final VoxelShape QUAD_SW = Block.box(0.0, 16.0, 8.0, 8.0, 21.0, 16.0);

    private static final VoxelShape RAIL_SOUTH = Shapes.or(PAVER, BAR_NORTH);
    private static final VoxelShape RAIL_WEST = Shapes.or(PAVER, BAR_EAST);
    private static final VoxelShape RAIL_NORTH = Shapes.or(PAVER, BAR_SOUTH);
    private static final VoxelShape RAIL_EAST = Shapes.or(PAVER, BAR_WEST);

    private static final VoxelShape CORNER_NW = Shapes.or(PAVER, BAR_NORTH, BAR_WEST);
    private static final VoxelShape CORNER_NE = Shapes.or(PAVER, BAR_NORTH, BAR_EAST);
    private static final VoxelShape CORNER_SE = Shapes.or(PAVER, BAR_SOUTH, BAR_EAST);
    private static final VoxelShape CORNER_SW = Shapes.or(PAVER, BAR_SOUTH, BAR_WEST);

    private static final VoxelShape OUTER_NW = Shapes.or(PAVER, QUAD_NW);
    private static final VoxelShape OUTER_NE = Shapes.or(PAVER, QUAD_NE);
    private static final VoxelShape OUTER_SE = Shapes.or(PAVER, QUAD_SE);
    private static final VoxelShape OUTER_SW = Shapes.or(PAVER, QUAD_SW);

    public GardenRailBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(SHAPE, StairsShape.STRAIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState base = this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
        return base.setValue(SHAPE, computeShape(base, context.getLevel(), pos));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTickAccess,
                                     BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighborState, RandomSource random) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(SHAPE, computeShape(state, level, pos));
        }
        return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    /**
     * Stair-like auto-connection: FACING points to the open (inward) side, so the raised rail sits on FACING.getOpposite().
     * Matches vanilla StairBlock logic for seamless straight, inner L-corner, and outer corner connections.
     */
    public static StairsShape computeShape(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);

        // Check neighbor on the open/front side -> forms an L-shaped inner corner (two perpendicular rails joining)
        BlockState front = level.getBlockState(pos.relative(facing));
        if (front.getBlock() instanceof GardenRailBlock) {
            Direction frontFacing = front.getValue(FACING);
            if (frontFacing.getAxis() != facing.getAxis()
                    && canTakeShape(state, level, pos, frontFacing.getOpposite())) {
                return frontFacing == facing.getCounterClockWise()
                        ? StairsShape.INNER_RIGHT
                        : StairsShape.INNER_LEFT;
            }
        }

        // Check neighbor on the raised/back side -> forms a compact outer corner post
        BlockState back = level.getBlockState(pos.relative(facing.getOpposite()));
        if (back.getBlock() instanceof GardenRailBlock) {
            Direction backFacing = back.getValue(FACING);
            if (backFacing.getAxis() != facing.getAxis()
                    && canTakeShape(state, level, pos, backFacing)) {
                return backFacing == facing.getCounterClockWise()
                        ? StairsShape.OUTER_RIGHT
                        : StairsShape.OUTER_LEFT;
            }
        }

        return StairsShape.STRAIGHT;
    }

    private static boolean canTakeShape(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        BlockState neighbor = level.getBlockState(pos.relative(dir));
        return !(neighbor.getBlock() instanceof GardenRailBlock)
                || neighbor.getValue(FACING) != state.getValue(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        StairsShape shape = state.getValue(SHAPE);
        int baseRot = switch (facing) {
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0; // SOUTH
        };
        return switch (shape) {
            case STRAIGHT -> switch (baseRot) {
                case 1 -> RAIL_WEST;
                case 2 -> RAIL_NORTH;
                case 3 -> RAIL_EAST;
                default -> RAIL_SOUTH;
            };
            case INNER_RIGHT -> switch (baseRot) {
                case 1 -> CORNER_NE;
                case 2 -> CORNER_SE;
                case 3 -> CORNER_SW;
                default -> CORNER_NW;
            };
            case INNER_LEFT -> switch ((baseRot + 1) & 3) {
                case 1 -> CORNER_NE;
                case 2 -> CORNER_SE;
                case 3 -> CORNER_SW;
                default -> CORNER_NW;
            };
            case OUTER_RIGHT -> switch (baseRot) {
                case 1 -> OUTER_NE;
                case 2 -> OUTER_SE;
                case 3 -> OUTER_SW;
                default -> OUTER_NW;
            };
            case OUTER_LEFT -> switch ((baseRot + 1) & 3) {
                case 1 -> OUTER_NE;
                case 2 -> OUTER_SE;
                case 3 -> OUTER_SW;
                default -> OUTER_NW;
            };
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                BlockState rotated = state.setValue(FACING, state.getValue(FACING).getClockWise());
                level.setBlock(pos, rotated.setValue(SHAPE, computeShape(rotated, level, pos)), 3);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
