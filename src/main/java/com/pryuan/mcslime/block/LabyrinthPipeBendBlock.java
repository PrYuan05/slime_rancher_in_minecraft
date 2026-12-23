package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One eighth of the labyrinth pipe's bend: a round-cornered 2×2×2 joint box the big pipes run into from any side, so it
 * makes elbows, T joints and crossings alike. {@link #OCTANT} bit 0, 1, 2 set means the joint's centre is on this
 * block's + side along x, y, z; {@link #state} works it out from a block's place in the 2×2×2.
 */
public class LabyrinthPipeBendBlock extends LabyrinthPipeWaterBlock {
    public static final IntegerProperty OCTANT = IntegerProperty.create("octant", 0, 7);

    public LabyrinthPipeBendBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OCTANT, 7).setValue(WATERLOGGED, false));
    }

    /** The state for the block at offset ({@code dx}, {@code dy}, {@code dz}), each 0 or 1, from the joint's low corner. */
    public static BlockState state(Block bend, int dx, int dy, int dz) {
        int o = (dx == 0 ? 1 : 0) | (dy == 0 ? 2 : 0) | (dz == 0 ? 4 : 0);
        return bend.defaultBlockState().setValue(OCTANT, o);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OCTANT);
    }

    /** The eight cells of the joint whose low corner is {@code low}. */
    static Map<BlockPos, BlockState> joint(Block bend, BlockPos low) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) {
            int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
            cells.put(low.offset(dx, dy, dz), state(bend, dx, dy, dz));
        }
        return cells;
    }

    /** The low corner of the joint that {@code state} at {@code pos} is an eighth of. */
    static BlockPos lowCorner(BlockState state, BlockPos pos) {
        int o = state.getValue(OCTANT);
        return pos.offset((o & 1) != 0 ? 0 : -1, (o & 2) != 0 ? 0 : -1, (o & 4) != 0 ? 0 : -1);
    }

    /** By hand the whole joint goes down, out from the clicked face and in line with a pipe whose end was clicked. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos low = LabyrinthPipeBlock.handLowCorner(context);
        if (face.getAxisDirection() == Direction.AxisDirection.NEGATIVE) low = low.relative(face);
        return HandPlacement.stateIfFits(context, joint(this, low));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        HandPlacement.placeRest(level, pos, joint(this, lowCorner(state, pos)));
    }
}
