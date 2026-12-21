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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * 塔 B 牆上的銅齒輪環（SR2 labyPillar_Center01 + labyWater_platformMoon_01 (1)）：
 * 外圈是嵌入牆體的冷灰石底環（直徑約 4.125 格），內圈是三層突出的暖銅階梯齒輪環（外徑約 3.2 格）。
 *
 * <p>七格拼成（{@link #PART} 0..6），支援 {@link #DIAGONAL} 兩種角度：
 * <ul>
 *   <li>{@code diagonal=false}（正向貼牆，面向 {@link #FACING}）：
 *       {@code {right, up, back}} =
 *       part 0 {@code (0, 0, 0)} 中心、
 *       part 1 {@code (-1, +1, 0)} 左上、
 *       part 2 {@code (+1, +1, 0)} 右上、
 *       part 3 {@code (-1, -1, 0)} 左下、
 *       part 4 {@code (+1, -1, 0)} 右下、
 *       part 5 {@code (0, +1, 0)} 正上（預留，0 elements）、
 *       part 6 {@code (0, -1, 0)} 正下（預留，0 elements）。</li>
 *   <li>{@code diagonal=true}（相對 {@link #FACING} 順時針旋轉 45° 貼斜牆）：
 *       {@code {right, up, back}} =
 *       part 0 {@code (0, 0, 0)} 中心、
 *       part 1 {@code (-1, +1, -1)} 左上前、
 *       part 2 {@code (+1, +1, +1)} 右上後、
 *       part 3 {@code (-1, -1, -1)} 左下前、
 *       part 4 {@code (+1, -1, +1)} 右下後、
 *       part 5 {@code (0, +1, 0)} 正上、
 *       part 6 {@code (0, -1, 0)} 正下。</li>
 * </ul>
 * 其中 {@code right = facing.getClockWise()}，{@code back = facing.getOpposite()}（牆面方向）。
 * 模型由 {@code docs/art_spec_v7/labyrinth/build_wall_gear_ring.py} 產生。
 * 任何一格被移走，其他六格一起消失（不可破壞，無掉落）。
 */
public class LabyrinthWallGearRingBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 6);

    /** 正向（diagonal=false）七格相對中心的偏移：{right, up, back}。 */
    public static final int[][] OFFSETS_STRAIGHT = {
            {0, 0, 0}, {-1, 1, 0}, {1, 1, 0}, {-1, -1, 0}, {1, -1, 0}, {0, 1, 0}, {0, -1, 0}
    };
    /** 斜向 45°（diagonal=true）七格相對中心的偏移：{right, up, back}。 */
    public static final int[][] OFFSETS_DIAGONAL = {
            {0, 0, 0}, {-1, 1, -1}, {1, 1, 1}, {-1, -1, -1}, {1, -1, 1}, {0, 1, 0}, {0, -1, 0}
    };

    private static final VoxelShape SHAPE_NORTH = Block.box(0, 0, 2, 16, 16, 16);
    private static final VoxelShape SHAPE_SOUTH = Block.box(0, 0, 0, 16, 16, 14);
    private static final VoxelShape SHAPE_EAST = Block.box(0, 0, 0, 14, 16, 16);
    private static final VoxelShape SHAPE_WEST = Block.box(2, 0, 0, 16, 16, 16);
    private static final VoxelShape SHAPE_FULL = Block.box(0, 0, 0, 16, 16, 16);

    public LabyrinthWallGearRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(DIAGONAL, false)
                .setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIAGONAL, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(DIAGONAL)) {
            return SHAPE_FULL;
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    /** 回傳對應角度的 7 格偏移表。 */
    public static int[][] offsetsFor(boolean diagonal) {
        return diagonal ? OFFSETS_DIAGONAL : OFFSETS_STRAIGHT;
    }

    /** 某一格的世界座標：從中心往 {@code facing.getClockWise()} 走 {@code right}、往上 {@code up}、往 {@code facing.getOpposite()} 走 {@code back}。 */
    public static BlockPos partPos(BlockPos center, Direction facing, boolean diagonal, int part) {
        int[] o = offsetsFor(diagonal)[part];
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        return center.relative(right, o[0]).above(o[1]).relative(back, o[2]);
    }

    /** 由任一格反推所屬銅齒輪環的中心格（part=0）。 */
    public static BlockPos centerPos(BlockPos pos, BlockState state) {
        int[] o = offsetsFor(state.getValue(DIAGONAL))[state.getValue(PART)];
        Direction facing = state.getValue(FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        return pos.relative(right, -o[0]).below(o[1]).relative(back, -o[2]);
    }

    /** 手放：點的那格是中心（part=0），面向玩家（預設正向 diagonal=false）；另外六格要能放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos center = ctx.getClickedPos();
        for (int p = 1; p < OFFSETS_STRAIGHT.length; p++) {
            BlockPos q = partPos(center, facing, false, p);
            if (q.getY() < level.getMinY() || q.getY() > level.getMaxY() || !level.getBlockState(q).canBeReplaced(ctx)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, facing).setValue(DIAGONAL, false).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        boolean diagonal = state.getValue(DIAGONAL);
        for (int p = 1; p < OFFSETS_STRAIGHT.length; p++) {
            level.setBlock(partPos(pos, facing, diagonal, p), state.setValue(PART, p), Block.UPDATE_ALL);
        }
    }

    /**
     * 世界或結構裡放置一整組銅齒輪環（中心 {@code part=0} 在 {@code center}），
     * 供程式生成或結構 NBT 工具呼叫。
     */
    public static void place(LevelAccessor level, BlockPos center, Direction facing, boolean diagonal) {
        Block block = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_WALL_GEAR_RING.get();
        BlockState base = block.defaultBlockState().setValue(FACING, facing).setValue(DIAGONAL, diagonal);
        for (int p = 0; p < OFFSETS_STRAIGHT.length; p++) {
            level.setBlock(partPos(center, facing, diagonal, p), base.setValue(PART, p), Block.UPDATE_CLIENTS);
        }
    }

    /** 任何一格被移走：其他六格一起移走（不掉落；迷宮方塊預設不可破壞，此處供創造模式與指令使用）。 */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Direction facing = state.getValue(FACING);
        boolean diagonal = state.getValue(DIAGONAL);
        BlockPos center = centerPos(pos, state);
        for (int p = 0; p < OFFSETS_STRAIGHT.length; p++) {
            BlockPos q = partPos(center, facing, diagonal, p);
            BlockState there = level.getBlockState(q);
            if (!q.equals(pos) && there.is(this)
                    && there.getValue(PART) == p
                    && there.getValue(FACING) == facing
                    && there.getValue(DIAGONAL) == diagonal) {
                level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction right = state.getValue(FACING).getClockWise();
        return mirror.mirror(right) != right ? state.setValue(FACING, state.getValue(FACING).getOpposite()) : state;
    }
}
