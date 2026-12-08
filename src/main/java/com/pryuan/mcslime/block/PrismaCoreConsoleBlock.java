package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Post-purification Prisma Core control console:
 * - Normal right-click toggles manual Prisma Disruption replay mode.
 * - Sneak + right-click restarts the Purification Battle challenge.
 */
public class PrismaCoreConsoleBlock extends Block {
    public PrismaCoreConsoleBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> 12));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        toggleOrRestart(sl, pos, sp, player.isShiftKeyDown());
        return InteractionResult.SUCCESS;
    }

    public static void toggleOrRestart(ServerLevel sl, BlockPos pos, ServerPlayer sp, boolean restartBattle) {
        ProgressionSavedData data = ProgressionSavedData.get(sl);
        if (!data.isLabyrinthStabilized()) {
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.sendOverlayMessage(Component.translatable("message.mcslime.console_locked"));
            }
            return;
        }
        if (restartBattle) {
            PurificationBattleManager.restartChallenge(sl);
            sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.9F, 0.9F);
            return;
        }
        boolean next = !data.isManualReplayDisruption();
        data.setManualReplayDisruption(next);
        if (!next && data.isDisruptionActive()) {
            data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, 12000);
            SyncDisruptionPayload.broadcastToLabyrinth(sl);
        }
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, next ? 1.3F : 0.85F);
        if (sp.connection != null && !sp.isFakePlayer()) {
            sp.sendOverlayMessage(Component.translatable(next
                    ? "message.mcslime.console_replay_on"
                    : "message.mcslime.console_replay_off"));
        }
    }
}
