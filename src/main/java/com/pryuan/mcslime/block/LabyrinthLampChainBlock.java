package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/**
 * What the sky buildings' hanging lamps hang from (SR2's labyChain01c): thin rods with a ball at every joint, 1.6 to 1.75 blocks apart
 * at 70 percent, so in every second block, and a round cap under the ceiling. Which piece it is follows from the block above it.
 */
public class LabyrinthLampChainBlock extends Block {
    public static final EnumProperty<Piece> PIECE = EnumProperty.create("piece", Piece.class);

    public enum Piece implements StringRepresentable {
        CAP(Shapes.or(Block.box(7, 0, 7, 9, 9, 9), Block.box(4, 9, 4, 12, 12, 12), Block.box(2, 12, 2, 14, 16, 14))),
        ROD(Block.box(7, 0, 7, 9, 16, 9)),
        JOINT(Shapes.or(Block.box(7, 0, 7, 9, 16, 9), Block.box(6, 1, 6, 10, 5, 10)));

        private final VoxelShape shape;

        Piece(VoxelShape shape) {
            this.shape = shape;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public LabyrinthLampChainBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(PIECE, Piece.ROD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE);
    }

    /** The piece that goes under {@code above}. */
    public BlockState under(BlockState above) {
        return defaultBlockState().setValue(PIECE, !above.is(this) ? Piece.CAP : above.getValue(PIECE) == Piece.ROD ? Piece.JOINT : Piece.ROD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return under(context.getLevel().getBlockState(context.getClickedPos().above()));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir == Direction.UP ? under(neighbor) : super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PIECE).shape;
    }
}
