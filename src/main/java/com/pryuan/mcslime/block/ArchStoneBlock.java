package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * Curved arch shoulder for the L6 sky stone: a full block with a quarter circle cut from one lower corner, so a
 * row of these turns the square top corners of a doorway or blind arch into a round inverted U.
 * <p>
 * {@link #FACING} points from the stone into the opening (the cut side). {@link #PART}:
 * <ul>
 *   <li>{@code r1}: radius 1 block. 3-wide opening: {@code r1} in both top corners of the opening, keystone above the middle.</li>
 *   <li>{@code r2_side} + {@code r2_top}: radius 2 blocks, for a 5-wide opening. Second row of the opening:
 *       {@code r2_side} against the jamb, {@code r2_top} next to it; middle column open, keystone above it.</li>
 * </ul>
 * The model (painted by docs/art_spec_v7/labyrinth_l6/paint_sky_stone_arch.py) uses the same profile as {@link #solidWidth}.
 */
public class ArchStoneBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable {
        R1("r1"), R2_SIDE("r2_side"), R2_TOP("r2_top");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * Solid width (px, from the side away from the opening) of the 1 px row whose centre is {@code y + 0.5}.
     * Model space: opening toward +x (east). Must match {@code profile()} in paint_sky_stone_arch.py.
     */
    public static int solidWidth(Part part, int y) {
        double yc = y + 0.5;
        double w = switch (part) {
            case R1 -> 16 - Math.sqrt(Math.max(0, 256 - yc * yc));
            case R2_SIDE -> 32 - Math.sqrt(Math.max(0, 1024 - (yc + 16) * (yc + 16)));
            case R2_TOP -> 16 - Math.sqrt(Math.max(0, 1024 - (yc + 16) * (yc + 16)));
        };
        return (int) Math.max(0, Math.min(16, Math.round(w)));
    }

    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Part.class);

    static {
        for (Part part : Part.values()) {
            Map<Direction, VoxelShape> byFacing = new EnumMap<>(Direction.class);
            for (Direction f : Direction.Plane.HORIZONTAL) {
                VoxelShape s = Shapes.empty();
                int y = 0;
                while (y < 16) {                       // merge rows of equal width into one box
                    int w = solidWidth(part, y), y1 = y + 1;
                    while (y1 < 16 && solidWidth(part, y1) == w) y1++;
                    if (w > 0) s = Shapes.or(s, box(w, y, y1, f));
                    y = y1;
                }
                byFacing.put(f, s.optimize());
            }
            SHAPES.put(part, byFacing);
        }
    }

    /** Model box x 0..w, y y0..y1, z 0..16 (opening east), turned like the blockstate turns the model. */
    private static VoxelShape box(int w, int y0, int y1, Direction facing) {
        return switch (facing) {
            case SOUTH -> Block.box(0, y0, 0, 16, y1, w);             // y=90: (x, z) -> (16 - z, x)
            case WEST -> Block.box(16 - w, y0, 0, 16, y1, 16);        // y=180
            case NORTH -> Block.box(0, y0, 16 - w, 16, y1, 16);       // y=270: (x, z) -> (z, 16 - x)
            default -> Block.box(0, y0, 0, w, y1, 16);
        };
    }

    public ArchStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(PART, Part.R1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Facing the wall, the opening is usually to the player's right.
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
