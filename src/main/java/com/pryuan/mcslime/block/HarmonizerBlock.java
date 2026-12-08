package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Unmineable Grey Labyrinth Harmonizer chime (gold, blue, red, violet, emerald).
 * Ringing all 5 Harmonizers triggers the Prisma Core Purification Battle.
 */
public class HarmonizerBlock extends Block {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private final String colorId;

    public HarmonizerBlock(String colorId, MapColor mapColor, BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(mapColor)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> s.getValue(ACTIVE) ? 14 : 5));
        this.colorId = colorId;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    public String getColorId() { return colorId; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ring(sl, pos, state, player instanceof ServerPlayer sp ? sp : null);
        return InteractionResult.SUCCESS;
    }

    public void ring(ServerLevel sl, BlockPos pos, BlockState state, ServerPlayer actor) {
        if (!state.getValue(ACTIVE)) {
            sl.setBlock(pos, state.setValue(ACTIVE, true), 3);
        }
        LinkNodeManager.unlock(sl, PurificationBattleManager.harmonizerFlag(colorId));
        sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.15F);
        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 18, 0.3, 0.4, 0.3, 0.05);
        if (actor != null && actor.connection != null && !actor.isFakePlayer()) {
            actor.sendOverlayMessage(Component.translatable("message.mcslime.harmonizer_rung", colorId));
        }
        PurificationBattleManager.tryActivateBattleIfReady(sl);
    }
}
