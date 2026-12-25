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
 * One cell of the round bronze plate with a sleeping slime's face (SR2 {@code labyFlatSlimeDeco}), 7 blocks across with its frame, which is
 * {@code labyrinth_brass_ring_d7}. {@link #CELL} counts {@link #CELLS} row by row from the bottom left as seen from the front, like
 * {@link LabyrinthBrassRingBlock}. Only structures place it; it has no item. Models: docs/art_spec_v7/labyrinth/gen_slime_face.py.
 */
public class LabyrinthSlimeFaceBlock extends Block {
    public static final int DIAMETER = 7;
    private static final int DEPTH = 5;
    /** {cells to the viewer's right, cells up} of each cell: the square without its corners. */
    public static final List<int[]> CELLS = cells();
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, CELLS.size() - 1);
    private static final VoxelShape[][] SHAPES = shapes();

    public LabyrinthSlimeFaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CELL, 0));
    }

    private static List<int[]> cells() {
        List<int[]> out = new ArrayList<>();
        int last = DIAMETER - 1;
        for (int y = 0; y <= last; y++) {
            for (int x = 0; x <= last; x++) {
                if (x > 0 && x < last || y > 0 && y < last) out.add(new int[] {x, y});
            }
        }
        return List.copyOf(out);
    }

    /** The plate's outline in one cell, a box {u0, u1, v0, v1, d0, d1} for each run of pixel rows of the same width. */
    private static List<int[]> boxes(int cx, int cy) {
        List<int[]> out = new ArrayList<>();
        for (int v = 0; v < 16; v++) {
            int u0 = 16, u1 = 0;
            for (int u = 0; u < 16; u++) {
                int dx = 2 * (cx * 16 + u) + 1 - 16 * DIAMETER, dy = 2 * (cy * 16 + v) + 1 - 16 * DIAMETER;
                if (dx * dx + dy * dy < 16 * DIAMETER * 16 * DIAMETER) {
                    u0 = Math.min(u0, u);
                    u1 = u + 1;
                }
            }
            if (u0 >= u1) continue;
            int[] before = out.isEmpty() ? null : out.getLast();
            if (before != null && before[0] == u0 && before[1] == u1 && before[3] == v) before[3]++;
            else out.add(new int[] {u0, u1, v, v + 1, 0, DEPTH});
        }
        return out;
    }

    private static VoxelShape[][] shapes() {
        VoxelShape[][] out = new VoxelShape[Direction.values().length][CELLS.size()];
        for (int i = 0; i < CELLS.size(); i++) {
            List<int[]> boxes = boxes(CELLS.get(i)[0], CELLS.get(i)[1]);
            for (Direction f : Direction.values()) out[f.ordinal()][i] = BrassFrameGeometry.union(f, boxes);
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
