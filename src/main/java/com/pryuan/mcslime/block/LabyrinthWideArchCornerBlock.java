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
 * A quarter of an arch, 3 blocks in radius, made of the wall's own bricks: two in the top corners of an opening 6 blocks wide make the
 * whole arch over it, in every layer of the wall that has them. It is laid of straight sides that turn 22.5 degrees each and touch the
 * half circle from outside; what is solid follows the circle in rows 4 px high, some 2 px at most off the stone one sees. It is three
 * cells of the opening: the corner itself, the next one towards the opening's middle and the one under the corner. The arch's thin ends,
 * not 3 px thick, lie one cell further on both sides; those two models run on into it, and nothing is solid there.
 * docs/art_spec_v7/labyrinth/build_wide_arch.py makes the models.
 */
public class LabyrinthWideArchCornerBlock extends Block {
    /** To the opening's middle. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 0 the corner, 1 the cell beside it, 2 the one under it. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);

    private static final int R = 48, PARTS = 3;
    /** By part, then by facing. */
    private static final List<Map<Direction, VoxelShape>> SHAPES = shapes();

    public LabyrinthWideArchCornerBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** Facing north: rows 4 px high, as deep from the wall's side as the arch is there. */
    private static List<Map<Direction, VoxelShape>> shapes() {
        List<Map<Direction, VoxelShape>> out = new ArrayList<>();
        for (int part = 0; part < PARTS; part++) {
            VoxelShape shape = Shapes.empty();
            for (int y = 0; y < 16; y += 4) {
                double up = R - 16 + y + 2 - (part == 2 ? 16 : 0);
                long deep = Math.min(16, Math.round(R - Math.sqrt(R * R - up * up)) - (part == 1 ? 16 : 0));
                if (deep > 0) shape = Shapes.or(shape, Block.box(0, y, 16 - deep, 16, y + 4, 16));
            }
            out.add(Shapes.rotateHorizontal(shape));
        }
        return out;
    }

    /** The corner's cell, from the cell of {@code state}. */
    public static BlockPos cornerOf(BlockState state, BlockPos pos) {
        return switch (state.getValue(PART)) {
            case 1 -> pos.relative(state.getValue(FACING).getOpposite());
            case 2 -> pos.above();
            default -> pos;
        };
    }

    /** All its cells, for the opening's top corner in {@code corner}. */
    public Map<BlockPos, BlockState> cells(BlockPos corner, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        out.put(corner, state);
        out.put(corner.relative(facing), state.setValue(PART, 1));
        out.put(corner.below(), state.setValue(PART, 2));
        return out;
    }

    // --- by hand: all of it or nothing

    /** Across the way the player looks, its back to whichever side has a wall. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getHorizontalDirection().getClockWise();
        Direction facing = wall(context, side) && !wall(context, side.getOpposite()) ? side.getOpposite() : side;
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos(), facing));
    }

    private static boolean wall(BlockPlaceContext context, Direction side) {
        return context.getLevel().getBlockState(context.getClickedPos().relative(side)).isSolidRender();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(cornerOf(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(cornerOf(state, pos), state.getValue(FACING)).forEach((p, whole) -> {
            if (level.getBlockState(p) == whole) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Where another layer of the arch lies against it, nothing between the two is drawn: the edge that stands a hair out of the wall least of all. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent == state && side.getAxis().isHorizontal() && side.getAxis() != state.getValue(FACING).getAxis() || super.skipRendering(state, adjacent, side);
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
