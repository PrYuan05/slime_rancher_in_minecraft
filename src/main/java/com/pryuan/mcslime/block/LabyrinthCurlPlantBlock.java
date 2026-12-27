package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 溫室的捲莖植物（SR2 {@code labyTerrariumTree}、{@code _branch}）：一整棵植物照經過的格子切開，一格一種零件。
 *
 * <p>{@link #PART} 是哪一種零件。模型、方塊狀態、貼圖和 {@link LabyrinthCurlPlantData} 由 {@code scripts/sr2/curl_plants.py} 產生，編號只會往後加。
 * 同一格裡原本有銅飾條或半磚時，也由這個零件一起畫。沒有物品，只出現在結構裡，也不支援把結構轉向。碰撞箱照零件的樣子，每 4 px 一格。
 */
public class LabyrinthCurlPlantBlock extends Block implements SimpleWaterloggedBlock {
    public static final int PARTS = LabyrinthCurlPlantData.SOLID.length() / 16;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape[] SHAPES = new VoxelShape[PARTS];

    static {
        for (int i = 0; i < PARTS; i++)
            SHAPES[i] = LabyrinthCopperTrimBlock.shape(Long.parseUnsignedLong(LabyrinthCurlPlantData.SOLID, i * 16, i * 16 + 16, 16));
    }

    public LabyrinthCurlPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, WATERLOGGED);
    }

    /** 有幾株長在水池裡。 */
    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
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
        return ItemStack.EMPTY;
    }
}
