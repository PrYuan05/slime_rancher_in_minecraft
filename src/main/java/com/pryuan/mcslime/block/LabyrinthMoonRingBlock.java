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
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * 塔 B 頂層房間中央的月環（SR2 labyWater_platformMoon_01 和它的底座），70%：一個直立、右上方開口、兩端內捲的石環，
 * 外徑約 3 格，立在圓石盤、銅環和一圈石台上，總高約 3.9 格。使用者 2026-12-21：「塔B那個圓弧額外做模型」。
 *
 * <p>四格拼成：{@link #PART} 0 是底座，1 在它正上方三格（環頂），2／3 在左／右一格、上兩格（「右」是 {@link #FACING} 順時針那一邊）。
 * 每格的模型和碰撞都伸出本格不到一格（{@code docs/art_spec_v7/labyrinth/build_moon_ring.py}）；遊戲只在隔壁格找得到伸出來的碰撞，
 * 斜對角的找不到，所以環頂自己佔一格。環的洞可以走過去。任何一格不見了，其他三格一起消失。
 */
public class LabyrinthMoonRingBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    /** 每一格相對底座的位置：{往右, 往上}。 */
    public static final int[][] OFFSETS = {{0, 0}, {0, 3}, {-1, 2}, {1, 2}};

    /** 石環：環心離地、外半徑、內半徑、捲頭半徑，px；兩個捲頭的中心相對環心；開口從頂端往右幾度到幾度。 */
    private static final double MID = 37.5, OUT = 24.4, IN = 20, ROLL = 4;
    private static final double[][] ROLLS = {{9.3, 18.2}, {19.5, 5.9}};
    private static final double OPEN = Math.tan(Math.toRadians(27.1)), CLOSE = Math.tan(Math.toRadians(73.2));
    /** 底座三層（石台、銅環、石盤）的半徑和頂面高，px。 */
    private static final double[][] BASE = {{17.4, 5.5}, {13.5, 7.9}, {12, 11.1}};
    private static final List<Map<Direction, VoxelShape>> SHAPES = IntStream.range(0, OFFSETS.length).mapToObj(part -> Shapes.rotateHorizontal(shape(part))).toList();

    public LabyrinthMoonRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** 朝北時某一格的形狀：照環和底座的輪廓切成 2 px 寬的直條，每一條歸本格或隔壁格的方塊。 */
    private static VoxelShape shape(int part) {
        VoxelShape s = Shapes.empty();
        for (int x = -30; x < 30; x += 2) {
            double at = x + 1, out = half(OUT, at), in = half(IN, at), low = at > 0 ? at / CLOSE : OUT, high = at > 0 ? at / OPEN : OUT;
            for (double[] step : BASE) s = add(s, part, x, 0, step[1], half(step[0], at));
            s = add(s, part, x, MID - out, MID - in, 3);
            s = add(s, part, x, MID + in, MID + Math.min(out, low), 3);            // 上半環到開口為止
            s = add(s, part, x, MID + Math.max(in, high), MID + out, 3);           // 開口的另一邊
            for (double[] roll : ROLLS) s = add(s, part, x, MID + roll[1] - half(ROLL, at - roll[0]), MID + roll[1] + half(ROLL, at - roll[0]), 3);
            if (Math.abs(at) > IN && Math.abs(at) < 28.3) s = add(s, part, x, MID - 2.5, MID + 3.5, 2);      // 側面的軸頭
        }
        return s.optimize();
    }

    /** 半徑 r 的圓在離圓心 at 處的一半弦長。 */
    private static double half(double r, double at) {
        return Math.sqrt(Math.max(0, r * r - at * at));
    }

    /** 往右 column 格、往上 row 格的那一小塊歸哪一格管：本格或隔壁格，沒有就是 -1。 */
    private static int owner(int column, int row) {
        for (int p = 0; p < OFFSETS.length; p++) if (Math.abs(column - OFFSETS[p][0]) + Math.abs(row - OFFSETS[p][1]) <= 1) return p;
        return -1;
    }

    /** 加一條：離底座中線 x 到 x + 2，高 y0 到 y1（離地），前後各 deep，px；只加歸 part 管的部分，換成那格自己的座標。 */
    private static VoxelShape add(VoxelShape s, int part, int x, double y0, double y1, double deep) {
        for (int row = 0; row < 4; row++) {
            double low = Math.max(y0, 16 * row), high = Math.min(y1, 16 * row + 16);
            if (high - low < 0.05 || deep < 0.25 || owner(Math.floorDiv(8 + x, 16), row) != part) continue;
            double left = 8 + x - 16 * OFFSETS[part][0], down = 16 * OFFSETS[part][1];
            s = Shapes.joinUnoptimized(s, Block.box(left, low - down, 8 - deep, left + 2, high - down, 8 + deep), BooleanOp.OR);
        }
        return s;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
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

    /** 手放：點的那格是底座，面向玩家；其他格要能放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos base = ctx.getClickedPos();
        for (int p = 1; p < OFFSETS.length; p++) {
            BlockPos q = partPos(base, facing, p);
            if (q.getY() > level.getMaxY() || !level.getBlockState(q).canBeReplaced(ctx)) return null;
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
