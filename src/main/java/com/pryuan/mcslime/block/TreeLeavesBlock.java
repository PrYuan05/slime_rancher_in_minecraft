package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** 野外樹的樹葉：樹砍掉後會自己消失（{@link LeafFall}），其他和普通方塊一樣。 */
public class TreeLeavesBlock extends Block {
    /**
     * 這片葉子是不是灰色迷宮新樹（scripts/sr2/mod_trees.py）的樹冠。野外的樹、舊存檔、迷宮牆上和地上的葉子都是 {@link Crown#NONE}，外觀照舊：
     * 野外照樹幹長成一片片，迷宮裡是整塊。
     */
    public static final EnumProperty<Crown> CROWN = EnumProperty.create("crown", Crown.class);

    public enum Crown implements StringRepresentable {
        NONE("none"),
        /** 迷宮的樹，葉片和野外的樹一樣排。 */
        ROUND("round"),
        /** 迷宮的柏樹：葉片往上，樹冠像火焰。 */
        FLAME("flame");

        private final String id;

        Crown(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public TreeLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LeafFall.FALLS, false).setValue(CROWN, Crown.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LeafFall.FALLS, CROWN);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        LeafFall.tick(state, level, pos);
    }
}
