package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of the big window of Gigi's room in the Prisma Core's hall: SR2's three lobes, the bell line inside them and the short arcs, all one
 * model, so that every line runs through from cell to cell. {@link #CELL} counts {@link LabyrinthGigiWindowCells#ALL}, row by row from the bottom
 * left as seen from the front; the glass is the block behind. Only structures place it; it has no item.
 * Models: docs/art_spec_v7/labyrinth/gen_gigi_window.py.
 */
public class LabyrinthGigiWindowBlock extends Block {
    public static final int CELLS = LabyrinthGigiWindowCells.ALL.length;
    /** How far out of the glass the outer frame and the thin lines stand, in pixels. */
    private static final int FRAME = 16, LINE = 7;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, CELLS - 1);
    private static final VoxelShape[][] SHAPES = shapes();

    public LabyrinthGigiWindowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CELL, 0));
    }

    /** {blocks to the viewer's right of the window's middle, blocks up; the floor before it is 7} of a cell. */
    public static int[] place(int cell) {
        return new int[] {LabyrinthGigiWindowCells.ALL[cell][0], LabyrinthGigiWindowCells.ALL[cell][1]};
    }

    private static VoxelShape[][] shapes() {
        VoxelShape[][] out = new VoxelShape[Direction.values().length][CELLS];
        for (int cell = 0; cell < CELLS; cell++) {
            List<int[]> boxes = new ArrayList<>();
            for (int layer = 0; layer < 2; layer++) {
                for (int q = 0; q < 16; q++) {
                    if ((LabyrinthGigiWindowCells.ALL[cell][2 + layer] >> q & 1) != 0) boxes.add(new int[] {q % 4 * 4, q % 4 * 4 + 4, q / 4 * 4, q / 4 * 4 + 4, 0, layer == 0 ? FRAME : LINE});
                }
            }
            for (Direction f : FACING.getPossibleValues()) out[f.ordinal()][cell] = BrassFrameGeometry.union(f, boxes);
        }
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CELL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).ordinal()][state.getValue(CELL)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
