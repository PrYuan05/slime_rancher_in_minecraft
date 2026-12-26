package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The sprinkler under the dome of the Prisma Core hall; it hangs from this block's top, its nozzle {@link #NOZZLE} blocks below this block. {@link #ON}:
 * it runs. Straight under it stands the core, and so the barrier of Tarr that shuts round the core is drawn from this block too, whatever the core is
 * built of: {@link #BARRIER} says whether it is there, and while the sprinkler runs it is red and water hurts it. (client/render/CoreFightRenderer)
 */
public class CoreSprinklerBlock extends Block implements EntityBlock {
    public static final int NOZZLE = 6;
    /** The barrier's middle lies this far below. */
    public static final int CORE = 29;
    public static final BooleanProperty ON = BlockStateProperties.POWERED, BARRIER = BooleanProperty.create("barrier");

    public CoreSprinklerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ON, false).setValue(BARRIER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ON, BARRIER);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CoreFightPropBlockEntity(pos, state); }
}
