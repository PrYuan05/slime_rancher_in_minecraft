package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * One cell of the face of a round water gate placed by hand ({@link LabyrinthWaterGateBlock}) other than its centre:
 * invisible (the gate's renderer draws it whole) and solid. A player who breaks one breaks the gate, so it can be taken
 * down from the ground; the gate clears the rest.
 */
public class LabyrinthWaterDiscPartBlock extends Block {
    public LabyrinthWaterDiscPartBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos gate = level.isClientSide() ? null : LabyrinthWaterGateBlock.discOf(level, pos);
        if (gate != null) HandPlacement.breakRest(level, pos, List.of(gate));
        return super.playerWillDestroy(level, pos, state, player);
    }
}
