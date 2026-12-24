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
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * 水工廠建築裡圓形空間的弧面：斜的圓管、拱頂、圓拱門、彎玻璃、圓花台（SR2 {@code labyBuildingCylinder_Hollow}、{@code labyCurvedGlass}…）。
 * 使用者的規定：圓的部分用斜放元素做，不用階梯。天空區的同類方塊是 {@link LabyrinthRoundLiningBlock}，這一個用淺色磚，而且管子可以是斜的。
 *
 * <p>{@link #PART} 是第幾種零件。模型、方塊狀態、{@link LabyrinthWaterworksLiningData} 由 {@code scripts/sr2/ww_lining.py} 產生，
 * 編號照 {@code scripts/sr2/ww_lining_parts.txt} 的行號，只能往後加，不能重排：已經存好的結構檔記的就是這個編號。
 * 沒有物品，只出現在那些結構裡，也不支援把結構轉向。碰撞箱照弧面每 4 px 一階。
 */
public class LabyrinthWaterworksLiningBlock extends Block {
    public static final int PARTS = LabyrinthWaterworksLiningData.COUNT;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    private static final VoxelShape[] SHAPES = new VoxelShape[PARTS];

    static {
        Map<Long, VoxelShape> seen = new HashMap<>();
        for (int n = 0; n < PARTS; n++) SHAPES[n] = seen.computeIfAbsent(LabyrinthWaterworksLiningData.solid(n), LabyrinthWaterworksLiningBlock::shape);
    }

    public LabyrinthWaterworksLiningBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    /** 每 4 px 一格的實心小方塊（第 x + 4y + 16z 個位元）合成碰撞箱。 */
    private static VoxelShape shape(long solid) {
        if (solid == -1L) return Shapes.block();
        VoxelShape out = Shapes.empty();
        for (int z = 0; z < 4; z++)
            for (int y = 0; y < 4; y++)
                for (int x = 0, from = -1; x <= 4; x++) {
                    boolean on = x < 4 && (solid >>> (x + 4 * y + 16 * z) & 1) != 0;
                    if (on && from < 0) from = x;
                    if (!on && from >= 0) {
                        out = Shapes.or(out, Block.box(from * 4, y * 4, z * 4, x * 4, y * 4 + 4, z * 4 + 4));
                        from = -1;
                    }
                }
        return out;
    }

    /** 圓環側面的圓燈和它靠的牆是同一格。 */
    public static int light(BlockState state) {
        return LabyrinthWaterworksLiningData.kind(state.getValue(PART)) == 2 ? 15 : 0;
    }

    public static boolean isGlass(BlockState state) {
        return LabyrinthWaterworksLiningData.kind(state.getValue(PART)) == 1;
    }

    /** 立在海裡的零件：空的部分就是海水，不然水面會在圓柱旁邊缺一圈。 */
    public static boolean isUnderWater(BlockState state) {
        return LabyrinthWaterworksLiningData.kind(state.getValue(PART)) == 3;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return isUnderWater(state) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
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

    /** 填滿整格的零件不給旁邊的磚加陰影：從它旁邊看得到後面的磚，不然那一條會變成全黑。 */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    /** 玻璃外面就是水：水朝玻璃的那一面是一格一格的平面，畫出來會在弧面後面變成階梯，所以不畫。 */
    @Override
    public boolean shouldHideAdjacentFluidFace(BlockState state, Direction selfFace, FluidState adjacentFluid) {
        return !isUnderWater(state);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(isGlass(state) ? McSlimeBlocks.TERRARIUM_GLASS.get() : McSlimeBlocks.LABYRINTH_PALE_BRICK.get());
    }
}
