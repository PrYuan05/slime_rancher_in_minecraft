package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Outer paver + low white bolted rail block for Partner's 9x9 Garden Plot (machines_plan.md §2 & §5.3).
 * Rail rises 5/16 block above the paver (below player step-up height 0.6), so players walk smoothly into the 7x7 soil bed.
 * Sneak-right-click to toggle between straight rail and L-corner with 16-sided corner post!
 */
public class GardenRailBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty CORNER = BooleanProperty.create("corner");

    private static final VoxelShape PAVER = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape RAIL_SOUTH = Shapes.or(PAVER, Block.box(0.0, 16.0, 0.0, 16.0, 21.0, 8.0));
    private static final VoxelShape RAIL_NORTH = Shapes.or(PAVER, Block.box(0.0, 16.0, 8.0, 16.0, 21.0, 16.0));
    private static final VoxelShape RAIL_EAST = Shapes.or(PAVER, Block.box(0.0, 16.0, 0.0, 8.0, 21.0, 16.0));
    private static final VoxelShape RAIL_WEST = Shapes.or(PAVER, Block.box(8.0, 16.0, 0.0, 16.0, 21.0, 16.0));

    public GardenRailBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(CORNER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CORNER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(CORNER, context.getPlayer() != null && context.getPlayer().isShiftKeyDown());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(CORNER)) {
            // L-shaped outer corner: the two rails it joins (matches garden_rail_corner.json + blockstate rotation)
            return switch (state.getValue(FACING)) {
                case WEST -> Shapes.or(RAIL_SOUTH, RAIL_WEST);   // north + east bars
                case NORTH -> Shapes.or(RAIL_NORTH, RAIL_WEST);  // south + east bars
                case EAST -> Shapes.or(RAIL_EAST, RAIL_NORTH);   // west + south bars
                default -> Shapes.or(RAIL_SOUTH, RAIL_EAST);     // north + west bars
            };
        }
        return switch (state.getValue(FACING)) {
            case NORTH -> RAIL_NORTH;
            case EAST -> RAIL_EAST;
            case WEST -> RAIL_WEST;
            default -> RAIL_SOUTH;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(CORNER, !state.getValue(CORNER)), 3);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
