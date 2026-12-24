package com.pryuan.mcslime.block;

import com.pryuan.mcslime.world.terrain.TreeShapes;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * 四區戶外樹的木頭：圓的樹幹、樹枝、樹根，一格一格的，每格可以單獨砍。粗細只有原版的三種：整格、半格、柵欄寬。
 * 半格以上的砍下來是那種樹的原木，也會擋人；柵欄寬的細枝掉木棒，可以走過去；棕櫚的薄葉片掉樹葉，一碰就掉，樹幹頂端被砍也會掉。{@link #part} 是 {@link TreeShapes.Kind#parts} 裡的第幾格。
 * 只有地形會放（{@code TreeShapes.grow}），沒有自己的物品。
 */
public class OutdoorTreeBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** {@link #createBlockStateDefinition} 在建構子裡就會被呼叫，那時 {@link #kind} 還沒有值。 */
    private static final ThreadLocal<TreeShapes.Kind> MAKING = new ThreadLocal<>();

    private final TreeShapes.Kind kind;
    private final Supplier<? extends Block> log, leaves;
    private final VoxelShape[][] shapes, holds;
    private IntegerProperty part;

    private OutdoorTreeBlock(TreeShapes.Kind kind, Supplier<? extends Block> log, Supplier<? extends Block> leaves, Properties properties) {
        super(properties);
        this.kind = kind;
        this.log = log;
        this.leaves = leaves;
        TreeShapes.Wood[] parts = kind.parts();
        shapes = new VoxelShape[parts.length][4];
        holds = new VoxelShape[parts.length][4];
        for (int i = 0; i < parts.length; i++) {
            for (int f = 0; f < 4; f++) {
                int[] b = turned(parts[i].box(), f);
                shapes[i][f] = Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
                holds[i][f] = parts[i].thick() ? held(b) : Shapes.empty();
            }
        }
        registerDefaultState(kind.turns() ? stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(part, 0) : stateDefinition.any().setValue(part, 0));
    }

    /** {@code leaves}：棕櫚的葉片挖下來是什麼；別種樹沒有葉片，用不到。 */
    public static OutdoorTreeBlock of(TreeShapes.Kind kind, Supplier<? extends Block> log, Supplier<? extends Block> leaves, Properties properties) {
        MAKING.set(kind);
        try {
            return new OutdoorTreeBlock(kind, log, leaves, properties);
        } finally {
            MAKING.remove();
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        part = IntegerProperty.create("part", 0, MAKING.get().parts().length - 1);
        if (MAKING.get().turns()) builder.add(FACING);
        builder.add(part);
    }

    /** 順時針轉 {@code f} 次後的範圍。 */
    static int[] turned(int[] b, int f) {
        for (; f > 0; f--) b = new int[]{16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
        return b;
    }

    /** 樹幹離那一面 5 像素以內，樹液就掛得住。 */
    private static VoxelShape held(int[] b) {
        VoxelShape out = Shapes.empty();
        if (b[4] - b[1] < 12) return out;
        if (b[0] <= 5) out = Shapes.or(out, Block.box(0, 0, 0, 1, 16, 16));
        if (b[3] >= 11) out = Shapes.or(out, Block.box(15, 0, 0, 16, 16, 16));
        if (b[2] <= 5) out = Shapes.or(out, Block.box(0, 0, 0, 16, 16, 1));
        if (b[5] >= 11) out = Shapes.or(out, Block.box(0, 0, 15, 16, 16, 16));
        return out;
    }

    /** 地形記的那個數字（{@code Sculpt.tree}）是哪一格。 */
    public BlockState state(int code) {
        BlockState st = defaultBlockState().setValue(part, TreeShapes.part(code));
        return kind.turns() ? st.setValue(FACING, Direction.from2DDataValue(TreeShapes.facing(code) + 2 & 3)) : st;
    }

    /** {@link #state} 反過來。 */
    public int code(BlockState state) {
        return TreeShapes.code(kind, turns(state), state.getValue(part));
    }

    public TreeShapes.Kind kind() {
        return kind;
    }

    /** 棕櫚樹幹最上面、撐著葉片的那一格。 */
    public boolean holdsLeaves(BlockState state) {
        return !TreeShapes.held(kind, state.getValue(part), 0).isEmpty();
    }

    private TreeShapes.Wood wood(BlockState state) {
        return kind.parts()[state.getValue(part)];
    }

    /** 從北順時針數。 */
    private static int turns(BlockState state) {
        return state.hasProperty(FACING) ? state.getValue(FACING).get2DDataValue() + 2 & 3 : 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(part)][turns(state)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return wood(state).thick() ? shapes[state.getValue(part)][turns(state)] : Shapes.empty();
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return holds[state.getValue(part)][turns(state)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        TreeShapes.Wood wood = wood(state);
        if (wood.frond()) return leaves.get().defaultBlockState().getDrops(params);   // as the leaf block: itself with shears, else now and then a sapling
        return wood.thick() ? super.getDrops(state, params) : List.of(new ItemStack(Items.STICK));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return wood(state).wet() ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (wood(state).wet()) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    /** 棕櫚樹幹最上面那格被砍掉，掛在上面的葉片接著一片片掉下來。 */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        LeafFall.woodGone(level, pos, code(state));
        for (int[] f : TreeShapes.held(kind, state.getValue(part), turns(state))) {
            BlockPos at = pos.offset(f[0], f[1], f[2]);
            if (level.isLoaded(at) && level.getBlockState(at) == state.setValue(part, f[3])) level.scheduleTick(at, this, 4 + level.getRandom().nextInt(36));
        }
    }

    /** 只有樹幹頂端沒了的葉片會排到這裡。 */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!wood(state).frond()) return;
        dropResources(state, level, pos);
        level.removeBlock(pos, false);
    }

    /** 葉片和樹葉一樣好挖。 */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return super.getDestroyProgress(state, player, level, pos) * (wood(state).frond() ? 10 : 1);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return wood(state).frond() ? SoundType.GRASS : super.getSoundType(state, level, pos, entity);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(wood(state).frond() ? leaves.get() : log.get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.hasProperty(FACING) ? state.setValue(FACING, rotation.rotate(state.getValue(FACING))) : state;
    }

    /** 樹左右不對稱，鏡射只轉方向；只有地形會放，不會用到。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.hasProperty(FACING) ? state.rotate(mirror.getRotation(state.getValue(FACING))) : state;
    }
}
