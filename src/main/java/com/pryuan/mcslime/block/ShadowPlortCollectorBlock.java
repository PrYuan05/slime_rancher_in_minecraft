package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * SR2's Shadow Plort collector (objLabyShadowPlortCollector, 3.1 m round and 3 m high: a stone drum with a domed hood
 * at its back, in the hood's face a half-round window with a bronze boss, the intake, before it; a disc turns behind the
 * window, the sun sets and the moon comes up; two bronze lids on the tray at its front).
 * One block in the middle of the 3 x 3 x 3 it fills: the model and the shapes reach a block out on every side.
 * {@link #FACING} the way its dial looks; {@link #FILL} how far the disc has turned, in eighths; {@link #CLAIMED} its reward
 * given and the moon alight; {@link #SMALL} the one of 70 %, 34 px round and high, for the buildings laid at 70 %: it
 * stands on the same floor, a block under its own.
 */
public class ShadowPlortCollectorBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Eighths of the disc's way from sun to moon: at {@link #FULL} it is fed. */
    public static final int FULL = 8;
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, FULL);
    public static final BooleanProperty CLAIMED = BooleanProperty.create("claimed");
    public static final BooleanProperty SMALL = BooleanProperty.create("small");

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> SMALL_SHAPES = new EnumMap<>(Direction.class);
    /** A round 34 px wide as three boxes: half as wide, half as deep. */
    private static final int[][] ROUND = {{17, 6}, {13, 11}, {6, 17}};
    /** The small one's hood, a dome in steps: from, to (px up the block), how wide of {@link #ROUND}. */
    private static final double[][] HOOD = {{-4, 5, 1}, {5, 11, 0.85}, {11, 15, 0.65}, {15, 18, 0.35}};

    static {
        // facing north (dial toward -z): the drum one block high over the whole 3 x 3, the hood behind the dial
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST})
            SHAPES.put(d, Shapes.or(box(d, -16, -16, -16, 32, 0, 32), box(d, -16, 0, 6, 32, 32, 32)));
        for (Direction d : SHAPES.keySet()) SMALL_SHAPES.put(d, small(d));
    }

    /** The drum 12 px high, the hood from 4 px before its middle back, the window's ring before the hood. */
    private static VoxelShape small(Direction d) {
        VoxelShape s = box(d, -4, -4, 1, 20, 12, 4);
        for (int[] r : ROUND) {
            s = Shapes.or(s, box(d, 8 - r[0], -16, 8 - r[1], 8 + r[0], -4, 8 + r[1]));
            for (double[] h : HOOD) {
                long x = Math.round(r[0] * h[2]), z = Math.round(r[1] * h[2]);
                s = Shapes.or(s, box(d, 8 - x, h[0], 4, 8 + x, h[1], 8 + z));
            }
        }
        return s;
    }

    /** A box given facing north, turned to {@code d} about the block's middle. */
    private static VoxelShape box(Direction d, double x0, double y0, double z0, double x1, double y1, double z1) {
        double ax = x0, az = z0, bx = x1, bz = z1;
        int turns = switch (d) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        for (int i = 0; i < turns; i++) {   // a quarter turn clockwise seen from above: (x, z) -> (16 - z, x)
            double nax = 16 - bz, nbx = 16 - az, naz = ax, nbz = bx;
            ax = nax; bx = nbx; az = naz; bz = nbz;
        }
        return Block.box(ax, y0, az, bx, y1, bz);
    }

    public ShadowPlortCollectorBlock(BlockBehaviour.Properties properties) {
        super(properties.noOcclusion().lightLevel(s -> s.getValue(CLAIMED) ? 9 : 2 + s.getValue(FILL) / 2));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILL, 0).setValue(CLAIMED, false).setValue(SMALL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL, CLAIMED, SMALL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(SMALL) ? SMALL_SHAPES : SHAPES).get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShadowPlortCollectorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.SHADOW_PLORT_COLLECTOR.get()
                ? (l, p, s, be) -> ShadowPlortCollectorBlockEntity.serverTick(l, p, s, (ShadowPlortCollectorBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!(sl.getBlockEntity(pos) instanceof ShadowPlortCollectorBlockEntity be)) return InteractionResult.PASS;
        if (!state.getValue(CLAIMED) && stack.is(McSlimeItems.SHADOW_PLORT.get())) {
            int took = be.deposit(sl, stack.getCount());
            if (took > 0 && !player.isCreative()) stack.shrink(took);
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer())
            sp.sendOverlayMessage(state.getValue(CLAIMED)
                    ? Component.translatable("message.mcslime.shadow_collector_claimed")
                    : Component.translatable("message.mcslime.shadow_collector_progress", be.getDepositedCount(), be.getRequiredCount()));
        return InteractionResult.SUCCESS;
    }
}
