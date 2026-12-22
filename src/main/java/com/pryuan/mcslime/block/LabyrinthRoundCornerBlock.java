package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A corner of a wall or a rim that is a quarter round, as high as a block or a slab: one cell, or 2 x 2 for a corner that is a step of
 * one block. The round lies between {@link #FACING} and the side clockwise of it.
 * docs/art_spec_v7/labyrinth/build_round_corners.py makes the models.
 */
public class LabyrinthRoundCornerBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Which cell of the four: 0 in the middle of the round, +1 towards FACING, +2 clockwise of it, so 3 is the outermost. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);

    private final int size;
    /** By part, then by facing. */
    private final List<Map<Direction, VoxelShape>> shapes;

    /**
     * @param size   1 cell, or 2 for 2 x 2
     * @param height 16 px, or 8 for a slab
     */
    public LabyrinthRoundCornerBlock(int size, int height, Properties properties) {
        this.size = size;                                        // before super(), which asks for the block states
        this.shapes = shapes(size, height);
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        if (this.size > 1) builder.add(PART);
    }

    /** Facing north the round is the north-east one: rows 4 px deep, as wide as the circle there. */
    private static List<Map<Direction, VoxelShape>> shapes(int size, int height) {
        List<Map<Direction, VoxelShape>> out = new ArrayList<>();
        for (int part = 0; part < size * size; part++) {
            VoxelShape shape = Shapes.empty();
            for (int row = 0; row < 16; row += 4) {
                double off = 16 * (part & 1) + row + 2;
                long wide = Math.min(16, Math.round(Math.sqrt(256.0 * size * size - off * off)) - 16 * (part >> 1));
                if (wide > 0) shape = Shapes.or(shape, Block.box(0, 0, 12 - row, wide, height, 16 - row));
            }
            out.add(Shapes.rotateHorizontal(shape));
        }
        return out;
    }

    private int part(BlockState state) {
        return this.size > 1 ? state.getValue(PART) : 0;
    }

    /** From the cell in the middle of the round to a part's. */
    private static BlockPos at(BlockPos middle, Direction facing, int part) {
        return middle.relative(facing, part & 1).relative(facing.getClockWise(), part >> 1);
    }

    /** The cell in the middle of the round that has {@code state} at {@code pos}. */
    public BlockPos middleOf(BlockState state, BlockPos pos) {
        return at(pos, state.getValue(FACING).getOpposite(), part(state));
    }

    /** All its cells, the round's middle in {@code middle}. */
    public Map<BlockPos, BlockState> cells(BlockPos middle, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockState state = this.stateDefinition.any().setValue(FACING, facing);
        for (int part = 0; part < this.size * this.size; part++) out.put(at(middle, facing, part), this.size > 1 ? state.setValue(PART, part) : state);
        return out;
    }

    // --- by hand: all of it or nothing, the round towards the player

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = Direction.fromYRot(context.getRotation() + 180.0F - 45.0F);
        return HandPlacement.stateIfFits(context, cells(at(context.getClickedPos(), facing.getOpposite(), this.size * this.size - 1), facing));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(middleOf(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(middleOf(state, pos), state.getValue(FACING)).forEach((p, whole) -> {
            if (level.getBlockState(p) == whole) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(part(state)).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** In a mirror the two sides of the round change places. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        BlockState out = state.setValue(FACING, mirror.mirror(state.getValue(FACING).getClockWise()));
        return this.size > 1 ? out.setValue(PART, state.getValue(PART) >> 1 | (state.getValue(PART) & 1) << 1) : out;
    }
}
