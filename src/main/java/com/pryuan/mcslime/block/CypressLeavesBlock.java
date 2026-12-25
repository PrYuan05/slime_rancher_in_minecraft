package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 柏樹的樹葉，多記一個「第幾階」：灰色迷宮的樹照 SR2 從樹腳的藍漸漸變成樹頂的綠，1 是最藍、8 是最綠（圖 labyrinth_tree_crown.png）。
 * 由 scripts/sr2/mod_trees.py 照每棵樹自己的高度寫進建築檔。野外的柏樹、舊存檔的葉子都是 0，用原本的圖。
 */
public class CypressLeavesBlock extends TreeLeavesBlock {
    public static final IntegerProperty TONE = IntegerProperty.create("tone", 0, 8);

    public CypressLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TONE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TONE);
    }
}
