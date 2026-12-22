package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The sky buildings' ivy (SR2's VinesThick and VinesThin): the faces of vanilla's vine, so it goes in its place, but it does not grow
 * and nobody climbs it, as in SR2. TIP is a strand's lowest block, whose leaves run out.
 * docs/art_spec_v7/labyrinth/build_sky_ivy.py makes the models.
 */
public class LabyrinthIvyBlock extends VineBlock {
    public static final BooleanProperty TIP = BooleanProperty.create("tip");

    public LabyrinthIvyBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TIP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TIP);
    }

    /** It without the faces that have nothing left to hold on to: anything solid will do, or the same face of ivy above. */
    private BlockState held(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above()), out = state;
        for (Map.Entry<Direction, BooleanProperty> face : PROPERTY_BY_DIRECTION.entrySet()) {
            if (!state.getValue(face.getValue())) continue;
            BlockPos on = pos.relative(face.getKey());
            boolean hangs = face.getKey().getAxis().isHorizontal() && above.is(this) && above.getValue(face.getValue());
            if (!hangs && level.getBlockState(on).getCollisionShape(level, on).isEmpty()) out = out.setValue(face.getValue(), false);
        }
        return out;
    }

    private static boolean bare(BlockState state) {
        return PROPERTY_BY_DIRECTION.values().stream().noneMatch(state::getValue);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !bare(held(state, level, pos));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(TIP, !context.getLevel().getBlockState(context.getClickedPos().below()).is(this));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (dir == Direction.DOWN) return state.setValue(TIP, !neighbor.is(this));
        BlockState out = held(state, level, pos);
        return bare(out) ? Blocks.AIR.defaultBlockState() : out;
    }
}
