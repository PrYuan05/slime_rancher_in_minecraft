package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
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
 * One quarter of the Grey Labyrinth's big round pipe (spec 4.7, the copper-ringed pipes at video 9:16): four of these
 * side by side make one pipe two blocks across. {@link #AXIS} is the way the pipe runs; {@link #CORNER} says where the
 * pipe's centre line is: bit 0 set means it runs along this block's + edge of the first cross axis, bit 1 the + edge of
 * the second (cross axes in x, y, z order, skipping {@link #AXIS}). {@link #state} works it out from a block's place in
 * the 2×2. The same class makes the plain pipe and the pipe with a copper ring (only the model differs).
 */
public class LabyrinthPipeBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final IntegerProperty CORNER = IntegerProperty.create("corner", 0, 3);
    private final VoxelShape[][] shapes = new VoxelShape[3][4];

    public LabyrinthPipeBlock(Properties properties, double radius) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(CORNER, 3));
        for (Direction.Axis axis : Direction.Axis.values()) {
            for (int c = 0; c < 4; c++) {
                shapes[axis.ordinal()][c] = quarterDisc(axis, (c & 1) != 0, (c & 2) != 0, radius);
            }
        }
    }

    /**
     * The state for the block at ({@code da}, {@code db}) in a 2×2 pipe running along {@code axis}: {@code da} and
     * {@code db} are 0 or 1, the block's offset along the first and second cross axes from the pipe's low corner.
     */
    public static BlockState state(Block pipe, Direction.Axis axis, int da, int db) {
        int corner = (da == 0 ? 1 : 0) | (db == 0 ? 2 : 0);
        return pipe.defaultBlockState().setValue(AXIS, axis).setValue(CORNER, corner);
    }

    /** The two cross axes of {@code axis}, in x, y, z order. */
    public static Direction.Axis[] crossAxes(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z};
            case Y -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z};
            case Z -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y};
        };
    }

    private static VoxelShape quarterDisc(Direction.Axis axis, boolean posA, boolean posB, double r) {
        Direction.Axis[] cross = crossAxes(axis);
        VoxelShape out = Shapes.empty();
        for (int v = 0; v < r; v += 2) {
            double w = Math.min(16.0, Math.floor(Math.sqrt(Math.max(0.0, r * r - v * v)) + 0.5));
            if (w <= 0) break;
            double v1 = Math.min(16.0, v + 2);
            double[] lo = new double[3];
            double[] hi = new double[3];
            lo[axis.ordinal()] = 0;
            hi[axis.ordinal()] = 16;
            lo[cross[0].ordinal()] = posA ? 16 - w : 0;
            hi[cross[0].ordinal()] = posA ? 16 : w;
            lo[cross[1].ordinal()] = posB ? 16 - v1 : v;
            hi[cross[1].ordinal()] = posB ? 16 - v : v1;
            out = Shapes.or(out, Block.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
        }
        return out.optimize();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, CORNER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(AXIS).ordinal()][state.getValue(CORNER)];
    }
}
