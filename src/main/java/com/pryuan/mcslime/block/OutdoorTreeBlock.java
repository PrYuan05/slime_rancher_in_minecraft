package com.pryuan.mcslime.block;

import com.pryuan.mcslime.world.terrain.TreeShapes;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 四區戶外樹的木頭：圓的樹幹、樹枝、樹根，一格一格的，每格可以單獨砍。粗細只有原版的三種：整格、半格、柵欄寬。
 * 半格以上的砍下來是那種樹的原木，也會擋人；柵欄寬的細枝掉木棒，可以走過去。{@link #part} 是 {@link TreeShapes.Kind#parts} 裡的第幾格。
 * 只有地形會放（{@code TreeShapes.grow}），沒有自己的物品。
 */
public class OutdoorTreeBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** {@link #createBlockStateDefinition} 在建構子裡就會被呼叫，那時 {@link #kind} 還沒有值。 */
    private static final ThreadLocal<TreeShapes.Kind> MAKING = new ThreadLocal<>();

    private final TreeShapes.Kind kind;
    private final Supplier<? extends Block> log;
    private final VoxelShape[][] shapes, holds;
    private IntegerProperty part;

    private OutdoorTreeBlock(TreeShapes.Kind kind, Supplier<? extends Block> log, Properties properties) {
        super(properties);
        this.kind = kind;
        this.log = log;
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
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(part, 0));
    }

    public static OutdoorTreeBlock of(TreeShapes.Kind kind, Supplier<? extends Block> log, Properties properties) {
        MAKING.set(kind);
        try {
            return new OutdoorTreeBlock(kind, log, properties);
        } finally {
            MAKING.remove();
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        part = IntegerProperty.create("part", 0, MAKING.get().parts().length - 1);
        builder.add(FACING, part);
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
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(TreeShapes.facing(code) + 2 & 3)).setValue(part, TreeShapes.part(code));
    }

    public TreeShapes.Kind kind() {
        return kind;
    }

    private TreeShapes.Wood wood(BlockState state) {
        return kind.parts()[state.getValue(part)];
    }

    /** 從北順時針數。 */
    private static int turns(BlockState state) {
        return state.getValue(FACING).get2DDataValue() + 2 & 3;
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
        return wood(state).thick() ? super.getDrops(state, params) : List.of(new ItemStack(Items.STICK));
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(log.get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 樹左右不對稱，鏡射只轉方向；只有地形會放，不會用到。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
