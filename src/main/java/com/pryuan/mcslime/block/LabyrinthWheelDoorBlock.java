package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/**
 * L6, the Impossible Sky's wheel window (SR2 8:04:42, 29070-29121): the window is the door. Its spokes, hub and inner
 * ring are this block in bronze and its panes this block in the Sky's light blue glass ({@link #GLASS}); each knows
 * its gate flag ({@link LabyrinthWheelDoorBlockEntity}) and is gone once the flag is set, the beam having charged the
 * orb over the window. Unbreakable, like the rest of the Labyrinth.
 */
public class LabyrinthWheelDoorBlock extends Block implements EntityBlock {
    public static final BooleanProperty GLASS = BooleanProperty.create("glass");

    public LabyrinthWheelDoorBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.COPPER)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p, box) -> false)
                );
        registerDefaultState(stateDefinition.any().setValue(GLASS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLASS);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return state.getValue(GLASS);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(GLASS) ? 1.0F : super.getShadeBrightness(state, level, pos);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, net.minecraft.core.Direction side) {
        return state.getValue(GLASS) && adjacent.is(this) && adjacent.getValue(GLASS) || super.skipRendering(state, adjacent, side);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthWheelDoorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.LABYRINTH_WHEEL_DOOR.get()
                ? (l, p, s, be) -> LabyrinthWheelDoorBlockEntity.serverTick((ServerLevel) l, p, (LabyrinthWheelDoorBlockEntity) be)
                : null;
    }
}
