package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/**
 * The bend of the Grey Labyrinth's 1-wide round pipe ({@link LabyrinthPipeThinBlock}), a quarter turn within one cell, solid like
 * the pipe itself. {@link #ENDS} names the two sides it goes on to; {@link #RING} puts a brass ring at both of them, as on SR2's
 * labyPipe90_01. Models from {@code scripts/sr2/labyrinth_pipe_kit.py}.
 */
public class LabyrinthPipeThinElbowBlock extends LabyrinthPipeWaterBlock {
    /** The two sides, always in the order of {@link Direction}. */
    public enum Ends implements StringRepresentable {
        DOWN_NORTH(Direction.DOWN, Direction.NORTH), DOWN_SOUTH(Direction.DOWN, Direction.SOUTH),
        DOWN_WEST(Direction.DOWN, Direction.WEST), DOWN_EAST(Direction.DOWN, Direction.EAST),
        UP_NORTH(Direction.UP, Direction.NORTH), UP_SOUTH(Direction.UP, Direction.SOUTH),
        UP_WEST(Direction.UP, Direction.WEST), UP_EAST(Direction.UP, Direction.EAST),
        NORTH_WEST(Direction.NORTH, Direction.WEST), NORTH_EAST(Direction.NORTH, Direction.EAST),
        SOUTH_WEST(Direction.SOUTH, Direction.WEST), SOUTH_EAST(Direction.SOUTH, Direction.EAST);

        public final Direction first, second;
        private final VoxelShape shape;

        Ends(Direction first, Direction second) {
            this.first = first;
            this.second = second;
            this.shape = Shapes.or(arm(first), arm(second)).optimize();
        }

        /** The pipe from the middle of the cell out to its side {@code d}. */
        private static VoxelShape arm(Direction d) {
            int x = d.getStepX(), y = d.getStepY(), z = d.getStepZ();
            return Block.box(x < 0 ? 0 : 1, y < 0 ? 0 : 1, z < 0 ? 0 : 1, x > 0 ? 16 : 15, y > 0 ? 16 : 15, z > 0 ? 16 : 15);
        }

        /** The bend between two sides, given either way round. */
        public static Ends of(Direction a, Direction b) {
            for (Ends e : values()) if (e.first == a && e.second == b || e.first == b && e.second == a) return e;
            throw new IllegalArgumentException("no bend from " + a + " to " + b);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Ends> ENDS = EnumProperty.create("ends", Ends.class);
    public static final BooleanProperty RING = LabyrinthPipeThinBlock.RING;

    public LabyrinthPipeThinElbowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENDS, Ends.DOWN_NORTH).setValue(RING, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ENDS, RING);
    }

    /** By hand it goes on from what was clicked and turns off the way the player looks, like the wider pipes' bends. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction from = context.getClickedFace().getOpposite();
        Direction to = from.getAxis() == Direction.Axis.Y ? context.getHorizontalDirection() : Direction.UP;
        for (Direction d : context.getNearestLookingDirections()) {
            if (d.getAxis() == from.getAxis()) continue;
            to = d;
            break;
        }
        return placedIn(context.getLevel(), context.getClickedPos(), defaultBlockState().setValue(ENDS, Ends.of(from, to)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ENDS).shape;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Ends e = state.getValue(ENDS);
        return state.setValue(ENDS, Ends.of(rotation.rotate(e.first), rotation.rotate(e.second)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Ends e = state.getValue(ENDS);
        return state.setValue(ENDS, Ends.of(mirror.mirror(e.first), mirror.mirror(e.second)));
    }
}
