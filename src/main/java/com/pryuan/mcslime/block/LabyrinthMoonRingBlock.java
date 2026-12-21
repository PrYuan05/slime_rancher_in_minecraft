package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * 塔 B 頂層房間中央的月環（SR2 labyWater_platformMoon_01 和它的底座）：一個直立、右上方開口、兩端內捲的石環，
 * 外徑約 4.4 格，立在圓形花台、銅環和圓台上，總高約 5.5 格。使用者 2026-12-21：「塔B那個圓弧額外做模型」。
 *
 * <p>五格拼成：{@link #PART} 0 在底座，1／2 在左／右一格、上兩格，3／4 在左／右一格、上四格（「右」是 {@link #FACING}
 * 順時針那一邊）。每格只畫自己那段，模型元素伸出本格最多一格（{@code docs/art_spec_v7/labyrinth/build_moon_ring.py}）。
 * 中間的空格是環的開口，不放方塊。任何一格不見了，其他四格一起消失。
 */
public class LabyrinthMoonRingBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 4);
    /** 每一格相對底座的位置：{往右, 往上}。 */
    public static final int[][] OFFSETS = {{0, 0}, {-1, 2}, {1, 2}, {-1, 4}, {1, 4}};

    private static final VoxelShape[] SHAPE_NORTH = {
            Block.box(0, 0, 0, 16, 16, 16),                      // the pedestal and the post
            Block.box(0, 0, 4, 16, 16, 12), Block.box(0, 0, 4, 16, 16, 12),
            Block.box(0, 0, 4, 16, 16, 12), Block.box(0, 0, 4, 16, 16, 12)};
    private static final VoxelShape[] SHAPE_EAST = {
            Block.box(0, 0, 0, 16, 16, 16),
            Block.box(4, 0, 0, 12, 16, 16), Block.box(4, 0, 0, 12, 16, 16),
            Block.box(4, 0, 0, 12, 16, 16), Block.box(4, 0, 0, 12, 16, 16)};

    public LabyrinthMoonRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NORTH : SHAPE_EAST)[state.getValue(PART)];
    }

    /** 某一格的位置：從底座往 {@code facing} 的順時針那邊走 {@code right} 格、往上 {@code up} 格。 */
    public static BlockPos partPos(BlockPos base, Direction facing, int part) {
        Direction right = facing.getClockWise();
        return base.relative(right, OFFSETS[part][0]).above(OFFSETS[part][1]);
    }

    /** 這一格所屬月環的底座。 */
    public static BlockPos basePos(BlockPos pos, BlockState state) {
        Direction right = state.getValue(FACING).getClockWise();
        int[] o = OFFSETS[state.getValue(PART)];
        return pos.relative(right, -o[0]).below(o[1]);
    }

    /** 手放：點的那格是底座，面向玩家；另外四格要能放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos base = ctx.getClickedPos();
        for (int p = 1; p < OFFSETS.length; p++) {
            BlockPos q = partPos(base, facing, p);
            if (!level.isInsideBuildHeight(q.getY()) || !level.getBlockState(q).canBeReplaced(ctx)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int p = 1; p < OFFSETS.length; p++)
            level.setBlock(partPos(pos, state.getValue(FACING), p), state.setValue(PART, p), Block.UPDATE_ALL);
    }

    /** 世界或結構裡放一整個月環（底座在 {@code base}），只放方塊。 */
    public void place(LevelAccessor level, BlockPos base, Direction facing) {
        for (int p = 0; p < OFFSETS.length; p++)
            level.setBlock(partPos(base, facing, p), defaultBlockState().setValue(FACING, facing).setValue(PART, p), Block.UPDATE_CLIENTS);
    }

    /** 任何一格被移走：其他格也移走（不掉落；迷宮方塊本來就挖不動，這是給創造模式和指令用的）。 */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos base = basePos(pos, state);
        for (int p = 0; p < OFFSETS.length; p++) {
            BlockPos q = partPos(base, state.getValue(FACING), p);
            BlockState there = level.getBlockState(q);
            if (!q.equals(pos) && there.is(this) && there.getValue(PART) == p && there.getValue(FACING) == state.getValue(FACING))
                level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /**
     * 鏡像：左右兩邊的格子互換位置，等於把朝向轉半圈（環前後對稱，開口換到另一邊，正是鏡像）；
     * 鏡像軸沿著朝向的話位置不變，朝向也不變。
     */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction right = state.getValue(FACING).getClockWise();
        return mirror.mirror(right) != right ? state.setValue(FACING, state.getValue(FACING).getOpposite()) : state;
    }
}
