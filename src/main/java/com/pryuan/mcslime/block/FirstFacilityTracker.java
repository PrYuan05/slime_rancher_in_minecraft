package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Set;
import java.util.function.Supplier;

/**
 * The guide beacon's first step: the world has no ready-made Conservatory, so the guide asks the player to build the
 * ranch themselves. The first time a player places one of the ranch facilities below, this sets
 * {@link GuideBeaconBlockEntity#FIRST_FACILITY_FLAG} (a corral zone drawn with the zoning tool counts too, see
 * {@link GuideBeaconBlockEntity#ranchBuilt}).
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class FirstFacilityTracker {
    private static final Set<Supplier<? extends Block>> FACILITIES = Set.of(
            McSlimeBlocks.GARDEN_DOME, McSlimeBlocks.SILO, McSlimeBlocks.SILO_PART, McSlimeBlocks.INCINERATOR, McSlimeBlocks.AUTO_FEEDER,
            McSlimeBlocks.PLORT_COLLECTOR, McSlimeBlocks.REFINERY, McSlimeBlocks.PLORT_MARKET_BOARD, McSlimeBlocks.TELEPORTER);

    private FirstFacilityTracker() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) return;
        Block placed = event.getPlacedBlock().getBlock();
        for (Supplier<? extends Block> f : FACILITIES) {
            if (f.get() == placed) {
                ProgressionSavedData.get(level).unlockFlag(GuideBeaconBlockEntity.FIRST_FACILITY_FLAG);
                return;
            }
        }
    }
}
