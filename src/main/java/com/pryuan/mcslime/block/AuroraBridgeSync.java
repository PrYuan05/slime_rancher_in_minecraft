package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;

/**
 * Brings the aurora bridges' look in step with dusk and dawn without a lighting storm. Collision already follows the
 * clock ({@link AuroraBridgeBlock#isSolidNow}) and the light level is fixed, so only the cosmetic {@code SOLID}
 * state changes: when night begins or ends, the known bridge cells in loaded chunks are resynced at most
 * {@link #PER_TICK} per tick (no neighbour or light updates), about a second for all three bridges. The same pass
 * repeats every {@link #SWEEP} ticks for chunks that loaded since; it only writes cells whose look is wrong, and random
 * ticks remain the last fallback.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class AuroraBridgeSync {
    static final int PER_TICK = 48;
    static final int SWEEP = 200;
    private static List<BlockPos> cells;
    private static Boolean lastNight;
    private static int cursor = -1;

    private AuroraBridgeSync() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        boolean night = AuroraBridgeBlock.isAuroraNight(level);
        if (lastNight == null || night != lastNight || (cursor < 0 && level.getGameTime() % SWEEP == 0)) {
            lastNight = night;
            if (cells == null || cells.isEmpty()) cells = ArchipelagoTerrain.auroraBridgeCells();
            cursor = 0;
        }
        if (cursor < 0 || cells == null) return;
        int end = Math.min(cells.size(), cursor + PER_TICK);
        for (; cursor < end; cursor++) {
            BlockPos p = cells.get(cursor);
            if (level.isLoaded(p)) AuroraBridgeBlock.syncSolidState(level, p);
        }
        if (cursor >= cells.size()) cursor = -1;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        cells = null;
        lastNight = null;
        cursor = -1;
    }
}
