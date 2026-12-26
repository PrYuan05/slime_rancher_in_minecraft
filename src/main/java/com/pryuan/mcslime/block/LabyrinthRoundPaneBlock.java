package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 圓窗的邊：圓弧從一格中間穿過時，弧的一邊是玻璃，另一邊是牆原本的石頭（或什麼都沒有），沿著弧有一圈和牆一樣厚的窄邊。
 * 使用者對一格一格的玻璃說過兩次「鋸齒」，所以玻璃照弧切，切口藏在銅環後面。
 *
 * <p>夢境花園翼走廊的玻璃屋頂也用它：一片一片斜放的玻璃和青銅拱，由中間的一格畫出周圍的幾片；玻璃經過的其他格只有碰撞箱，不畫東西。
 *
 * <p>{@link #PART} 的模型、方塊狀態、{@link LabyrinthRoundPaneData} 和用到它的結構檔都由 {@code scripts/sr2/round_pane.py} 一起產生，
 * 石頭的磚縫也照那一格在地圖上的位置取，所以沒有物品，也不支援把結構轉向。碰撞箱每 4 px 一階。
 */
public class LabyrinthRoundPaneBlock extends Block {
    public static final int PARTS = LabyrinthRoundPaneData.PARTS.length;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    private static final VoxelShape[] SHAPES = new VoxelShape[PARTS];

    static {
        for (int i = 0; i < PARTS; i++) SHAPES[i] = shape(LabyrinthRoundPaneData.PARTS[i]);
    }

    private static VoxelShape shape(int bits) {
        if ((bits & 0xffff) == 0xffff) return Shapes.block();
        boolean alongZ = (bits & 1 << 16) != 0;
        VoxelShape out = Shapes.empty();
        for (int row = 0; row < 4; row++) {
            for (int a = 0; a < 4; a++) {
                if ((bits & 1 << row * 4 + a) == 0) continue;
                int b = a;
                while (b < 4 && (bits & 1 << row * 4 + b) != 0) b++;
                int y = row * 4;
                out = Shapes.or(out, alongZ ? Block.box(0, y, a * 4, 16, y + 4, b * 4) : Block.box(a * 4, y, 0, b * 4, y + 4, 16));
                a = b;
            }
        }
        return out;
    }

    public LabyrinthRoundPaneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    /** 旁邊整格的玻璃朝這一格的側面不畫，不然透過玻璃會看到一圈階梯。 */
    @Override
    public boolean hidesNeighborFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighborState, Direction dir) {
        return neighborState.is(McSlimeBlocks.LABYRINTH_DOME_GLASS.get());
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeBlocks.LABYRINTH_DOME_GLASS.get());
    }
}
