package com.pryuan.mcslime.mechanic.nullifier;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.network.SyncProgressionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Orchestrates the 5-Harmonizer convergence and Prisma Core Purification Battle:
 * - Once all 5 Harmonizers ({@code gold, blue, red, violet, emerald}) are rung, the battle can be started with Gigi.
 * - Every 100 ticks spawns a {@code mcslime:tarr_growth} inside the Prisma Core arena.
 * - Washing 18 Tarr Growths via Vacpack water spray stabilizes the Grey Labyrinth, halts wild
 *   disruptions, awards {@code mcslime:prisma_core_trophy}, and unlocks replay controls.
 */
public final class PurificationBattleManager {
    public static final List<String> HARMONIZER_COLORS = List.of("gold", "blue", "red", "violet", "emerald");
    public static final int TARGET_CLEARS = 18;
    public static final int SPAWN_INTERVAL_TICKS = 100;

    private PurificationBattleManager() {}

    public static String harmonizerFlag(String color) {
        return "harmonizer:" + color;
    }

    public static boolean areAllFiveHarmonizersUnlocked(ProgressionSavedData data) {
        return missingHarmonizers(data).isEmpty();
    }

    /** The colours that have not been rung yet, in {@link #HARMONIZER_COLORS}' order. */
    public static List<String> missingHarmonizers(ProgressionSavedData data) {
        return HARMONIZER_COLORS.stream().filter(c -> !data.isFlagUnlocked(harmonizerFlag(c))).toList();
    }

    /** Only a yes to Gigi calls this ({@link GigiTalk}; user 2026-12-24: 「改成跟 Gigi 說話」). Never starts a battle anew. */
    public static boolean tryStartBattle(ServerLevel level, ProgressionSavedData data) {
        if (data.isPurificationActive() || data.isLabyrinthStabilized()) return false;
        if (!areAllFiveHarmonizersUnlocked(data)) return false;

        data.setPurificationState(true, 0);
        broadcast(level, Component.translatable("message.mcslime.purification_started", TARGET_CLEARS));
        SyncProgressionPayload.syncToAll(level);
        return true;
    }

    public static void restartChallenge(ServerLevel level, ProgressionSavedData data) {
        data.setPurificationState(true, 0);
        broadcast(level, Component.translatable("message.mcslime.purification_restarted", TARGET_CLEARS));
    }

    public static void tick(ServerLevel level) {
        if (!LabyrinthDimension.isLabyrinth(level)) return;
        ProgressionSavedData data = ProgressionSavedData.get(level);
        if (!data.isPurificationActive()) return;
        if (level.getGameTime() % SPAWN_INTERVAL_TICKS != 0L) return;

        RandomSource rng = level.getRandom();
        BlockPos center = LabyrinthDimension.PRISMACORE_POS;
        for (int tries = 0; tries < 8; tries++) {
            int dx = rng.nextInt(15) - 7;
            int dz = rng.nextInt(15) - 7;
            BlockPos p = center.offset(dx, 0, dz);
            if (!level.hasChunkAt(p)) continue;
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isSolidRender()) {
                level.setBlock(p, McSlimeBlocks.TARR_GROWTH.get().defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
                break;
            }
        }
    }

    /**
     * Called when Vacpack water spray washes a {@code TarrGrowthBlock}.
     */
    public static boolean tryWashTarrGrowth(ServerLevel level, BlockPos pos, ServerPlayer actor) {
        if (!level.getBlockState(pos).is(McSlimeBlocks.TARR_GROWTH.get())) return false;
        level.removeBlock(pos, false);
        level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.TARR_GROWTH_WASH.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.08);

        ProgressionSavedData data = ProgressionSavedData.get(level);
        if (!data.isPurificationActive()) return true;

        int clears = data.getPurificationClears() + 1;
        data.setPurificationState(true, clears);
        if (clears >= TARGET_CLEARS) {
            completePurification(level, actor, data);
        }
        return true;
    }

    /** The labyrinth is stable from now on. Also the end of the last battle in a new core hall ({@code CoreFight}); only ever for the first win. */
    public static void completePurification(ServerLevel level, ServerPlayer actor, ProgressionSavedData data) {
        data.setPurificationState(false, TARGET_CLEARS);
        data.setLabyrinthStabilized(true);
        ServerLevel lab = level.getServer().getLevel(LabyrinthDimension.LEVEL);
        if (lab != null) com.pryuan.mcslime.block.StabilizingGateBlock.openLoaded(lab);   // the gate vaults open (user 2026-12-19), those far away once somebody comes near
        if (!data.isManualReplayDisruption()) {
            data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, 12000);
            SyncDisruptionPayload.broadcastToLabyrinth(level);
        }
        if (actor != null) {
            ItemStack trophy = new ItemStack(McSlimeItems.PRISMA_CORE_TROPHY_ITEM.get(), 1);
            if (!actor.addItem(trophy)) {
                level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, actor.getX(), actor.getY() + 0.5, actor.getZ(), trophy));
            }
        }
        broadcast(level, Component.translatable("message.mcslime.purification_complete"));
        SyncProgressionPayload.syncToAll(level);
    }

    private static void broadcast(ServerLevel level, Component msg) {
        if (level.getServer() == null) return;
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.sendSystemMessage(msg);
            }
        }
    }
}
