package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * 溫室的銅條（SR2 {@code labyTrim_arch}、{@code _box}、{@code _ring}）和斜窗的玻璃：照 SR2 的位置和弧度，一段一段斜放的元素。
 * 使用者的規定：圓的部分用斜放元素做，不用階梯。
 *
 * <p>{@link #PART} 是哪一種零件。模型、方塊狀態和 {@link LabyrinthCopperTrimData} 由 {@code scripts/sr2/copper_trim.py} 產生，編號只會往後加。
 * 沒有物品，只出現在結構裡，也不支援把結構轉向。碰撞箱照零件的樣子，每 4 px 一格。
 */
public class LabyrinthCopperTrimBlock extends Block {
    private static final String SOLID = String.join("", LabyrinthCopperTrimData.SOLID);
    public static final int PARTS = SOLID.length() / 16;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    private static final VoxelShape[] SHAPES = new VoxelShape[PARTS];

    static {
        Map<Long, VoxelShape> seen = new HashMap<>();
        for (int i = 0; i < PARTS; i++) SHAPES[i] = seen.computeIfAbsent(solid(i), LabyrinthCopperTrimBlock::shape);
    }

    /** 第 part 種零件實心的小方塊：第 x + 4z + 16y 個位元。 */
    static long solid(int part) {
        return Long.parseUnsignedLong(SOLID, part * 16, part * 16 + 16, 16);
    }

    /**
     * 4×4×4 小方塊合成碰撞箱。直接填格子，不用 {@code Shapes.or} 一條一條合併：五萬種零件合併起來，每次開遊戲要多等 3 秒（2026-12-27 量的）。
     * 不能等用到才算：遊戲登記方塊時就會問每一種狀態的碰撞箱；改成 {@code dynamicShape} 可以不問，但零件會被當成不擋水的東西，被水沖掉。
     */
    static VoxelShape shape(long solid) {
        if (solid == 0L) return Shapes.empty();
        if (solid == -1L) return Shapes.block();
        BitSetDiscreteVoxelShape cells = new BitSetDiscreteVoxelShape(4, 4, 4);
        for (int i = 0; i < 64; i++) if ((solid >>> i & 1) != 0) cells.fill(i & 3, i >> 4, i >> 2 & 3);
        return new CubeVoxelShape(cells);
    }

    public LabyrinthCopperTrimBlock(Properties properties) {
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

    /** 不讓旁邊的面因為它變黑（零件只佔一格的一部分）。 */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND.get());
    }
}
