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
 * A round boulder of the sky area that takes several cells (SR2's rockFields05 to 09 and rockFieldsGrp03). Its cells are counted along
 * its width, then its depth, then its height; facing north the first is the one in the north-west at the bottom.
 * docs/art_spec_v7/labyrinth/build_sky_rocks.py makes the models and the sizes.
 */
public class LabyrinthBoulderBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** Which stone. */
    public enum Kind {
        ROUND(LabyrinthBoulderData.BOULDER), TALL(LabyrinthBoulderData.BOULDER_TALL), WIDE(LabyrinthBoulderData.BOULDER_WIDE), GROUP(LabyrinthBoulderData.BOULDER_GROUP);

        private final LabyrinthBoulderData.Boulder data;

        Kind(LabyrinthBoulderData.Boulder data) {
            this.data = data;
        }

        public int cells() {
            return this.data.width() * this.data.height() * this.data.depth();
        }
    }

    private final Kind kind;
    private final IntegerProperty part;
    /** By part, then by facing. */
    private final List<Map<Direction, VoxelShape>> shapes = new ArrayList<>();

    public LabyrinthBoulderBlock(Kind kind, Properties properties) {
        this.kind = kind;                                        // before super(), which asks for the block states
        this.part = IntegerProperty.create("part", 0, kind.cells() - 1);
        super(properties);
        for (double[][] solids : kind.data.solids()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : solids) shape = Shapes.or(shape, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
            this.shapes.add(Shapes.rotateHorizontal(shape));
        }
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, this.part);
    }

    public Kind kind() {
        return this.kind;
    }

    /** From the first cell to a part's. */
    private BlockPos at(BlockPos first, Direction facing, int part) {
        int w = this.kind.data.width(), d = this.kind.data.depth();
        return first.relative(facing.getClockWise(), part % w).relative(facing.getOpposite(), part / w % d).above(part / w / d);
    }

    /** The first cell of the stone that has {@code state} at {@code pos}. */
    public BlockPos firstOf(BlockState state, BlockPos pos) {
        return pos.subtract(at(BlockPos.ZERO, state.getValue(FACING), state.getValue(this.part)));
    }

    /** All its cells, the first in {@code first}; the corners that no stone reaches are left out. */
    public Map<BlockPos, BlockState> cells(BlockPos first, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int i = 0; i < this.kind.cells(); i++) {
            if (this.kind.data.solids()[i].length > 0) out.put(at(first, facing, i), defaultBlockState().setValue(FACING, facing).setValue(this.part, i));
        }
        return out;
    }

    // --- by hand: all of it or nothing, away from the player, the clicked cell in the middle of its near side

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        int w = this.kind.data.width(), d = this.kind.data.depth();
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos().subtract(at(BlockPos.ZERO, facing, (d - 1) * w + (w - 1) / 2)), facing));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(firstOf(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(firstOf(state, pos), state.getValue(FACING)).forEach((p, whole) -> {
            if (level.getBlockState(p) == whole) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(state.getValue(this.part)).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** A mirror swaps its left and its right cells; the stone itself keeps its shape. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int w = this.kind.data.width(), i = state.getValue(this.part);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(this.part, i - i % w + w - 1 - i % w);
    }
}
