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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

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
        for (int i = 0; i < PARTS; i++) SHAPES[i] = shape(Long.parseUnsignedLong(SOLID, i * 16, i * 16 + 16, 16));
    }

    private static VoxelShape shape(long solid) {
        VoxelShape out = Shapes.empty();
        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 4; z++) {
                int from = -1;
                for (int x = 0; x <= 4; x++) {
                    boolean on = x < 4 && (solid >>> (x + 4 * z + 16 * y) & 1) != 0;
                    if (on && from < 0) from = x;
                    if (!on && from >= 0) {
                        out = Shapes.or(out, Block.box(from * 4, y * 4, z * 4, x * 4, y * 4 + 4, z * 4 + 4));
                        from = -1;
                    }
                }
            }
        }
        return out;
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
