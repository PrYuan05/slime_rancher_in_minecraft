package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A light that shows whether the great bell of its region has been rung (user 2026-12-24): dark until then, lit from then on. It cannot be
 * rung itself. It looks when it is laid, when its chunk is loaded, and when a bell of its colour is rung ({@link LabyrinthBells}); its block
 * entity puts it on that list.
 */
public abstract class BellProgressBlock extends Block implements EntityBlock {
    public static final EnumProperty<BellColor> COLOR = LabyrinthBigBellBlock.COLOR;
    public static final BooleanProperty ACTIVE = HarmonizerBlock.ACTIVE;

    protected BellProgressBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(ACTIVE) ? 14 : 0));
        registerDefaultState(defaultBlockState().setValue(COLOR, BellColor.GOLD).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR, ACTIVE);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        look(level, pos, ProgressionSavedData.get(level));
    }

    /** Lights it, or darkens it, as that progress has it. */
    public static void look(ServerLevel level, BlockPos pos, ProgressionSavedData data) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BellProgressBlock)) return;
        boolean rung = data.isFlagUnlocked(PurificationBattleManager.harmonizerFlag(state.getValue(COLOR).getSerializedName()));
        if (state.getValue(ACTIVE) != rung) level.setBlock(pos, state.setValue(ACTIVE, rung), Block.UPDATE_ALL);
    }

    /** The item that lays it in this colour. */
    public ItemStack stack(BellColor color) {
        ItemStack stack = new ItemStack(this);
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, color));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("block.mcslime.bell_progress_of", getName(), Component.translatable("harmonizer.mcslime." + color.getSerializedName())));
        return stack;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return stack(state.getValue(COLOR));
    }
}
