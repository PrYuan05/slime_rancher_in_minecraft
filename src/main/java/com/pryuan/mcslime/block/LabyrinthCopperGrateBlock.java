package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Cutout ornamental copper lattice grate for the Grey Labyrinth Impossible Sky's round windows
 * (replacing the borrowed vanilla {@code minecraft:exposed_copper_grate}).
 *
 * <p>Uses a full-cube collision shape (registered in {@code #minecraft:blocks_motion_no_leaves}
 * and {@code #mcslime:vacpack_unmineable}), {@link BlockBehaviour.Properties#noOcclusion()},
 * full skylight propagation, and culls shared faces between adjacent grates so a 5×5 round window
 * renders cleanly without internal double faces or z-fighting.
 *
 * <p>Tracks 6-way connectivity ({@code up}, {@code down}, {@code north}, {@code south},
 * {@code east}, {@code west}) where {@code true} means the neighbor is another
 * {@code LabyrinthCopperGrateBlock} (no border drawn) and {@code false} draws a chamfered
 * copper connected border on exposed boundary edges via multipart blockstate models.
 */
public class LabyrinthCopperGrateBlock extends Block {
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public static final Map<Direction, BooleanProperty> CONNECT = new EnumMap<>(Map.of(
            Direction.UP, UP,
            Direction.DOWN, DOWN,
            Direction.NORTH, NORTH,
            Direction.SOUTH, SOUTH,
            Direction.EAST, EAST,
            Direction.WEST, WEST));

    public LabyrinthCopperGrateBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.COPPER)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p, box) -> false));
        BlockState def = stateDefinition.any();
        for (BooleanProperty p : CONNECT.values()) {
            def = def.setValue(p, false);
        }
        registerDefaultState(def);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CONNECT.values().forEach(builder::add);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState();
        for (var e : CONNECT.entrySet()) {
            BlockState neighbor = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(e.getKey()));
            state = state.setValue(e.getValue(), neighbor.is(this));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(CONNECT.get(dir), neighbor.is(this));
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentBlockState, Direction side) {
        return adjacentBlockState.is(this) || super.skipRendering(state, adjacentBlockState, side);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }
}
