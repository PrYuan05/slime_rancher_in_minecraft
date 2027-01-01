package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.StabilizingGateBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.ranch.TeleporterSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lays the Grey Labyrinth again in a world that was made with an older map (user 2026-12-23: 「寫重置迷宮功能」). The labyrinth is one fixed
 * map laid chunk by chunk as players see it, so after a change to {@link LabyrinthMap} a half-explored world would hold old chunks beside
 * new ones: ways that end at a cliff, doors and Gordos twice or not at all. When such a world is opened its labyrinth is set aside whole
 * ({@link LabyrinthMapFiles}: moved into the world's backup folder, nothing deleted) and made afresh from today's map.
 * <p>
 * What has been unlocked lives with the overworld and stays. This class makes the new labyrinth agree with it: a Gordo that has burst does not
 * come back over its open portal, fed statues and rung harmonizers look it, the stabilizing gates of a stabilized labyrinth are gone. Players
 * who logged out inside are put at the way in nearest to where they were. Raise {@link LabyrinthMap#MAP_VERSION} to do it again.
 */
public final class LabyrinthMapUpdate {
    private static final LabyrinthMapFiles.Outcome NONE = new LabyrinthMapFiles.Outcome(LabyrinthMapFiles.Result.LEFT, null);
    private static LabyrinthMapFiles.Outcome outcome = NONE;
    /** The mechanisms that show progress in their own blocks; null until the labyrinth is first visited. */
    private static List<LabyrinthMap.Placed> shown;

    private LabyrinthMapUpdate() {}

    public static void register(IEventBus bus) {
        bus.addListener(LabyrinthMapUpdate::onAboutToStart);
        bus.addListener(LabyrinthMapUpdate::onStarted);
        bus.addListener((ServerStoppedEvent e) -> { outcome = NONE; shown = null; });
        bus.addListener(LabyrinthMapUpdate::onLogin);
        bus.addListener(LabyrinthMapUpdate::onJoinLevel);
        bus.addListener(LabyrinthMapUpdate::onLevelTick);
    }

    /** Before any level is made, so none of the labyrinth's files are open yet. */
    private static void onAboutToStart(ServerAboutToStartEvent event) {
        shown = null;
        Path world = event.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path labyrinth = DimensionType.getStorageFolder(LabyrinthDimension.LEVEL, world);
        try {
            outcome = LabyrinthMapFiles.bring(world, labyrinth, LabyrinthMap.MAP_VERSION, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        } catch (Exception e) {
            outcome = new LabyrinthMapFiles.Outcome(LabyrinthMapFiles.Result.FAILED, null);
            McSlimeMod.LOGGER.error("The Grey Labyrinth of this world was laid with an older map and could not be set aside; it is left as it is", e);
        }
        McSlimeMod.LOGGER.info("Grey Labyrinth map {}: {}{}", LabyrinthMap.MAP_VERSION, outcome.result(), outcome.backup() == null ? "" : ", the map before it is in " + outcome.backup());
    }

    private static void onStarted(ServerStartedEvent event) {
        if (!outcome.current()) return;
        // teleporter pads that stood in the old labyrinth are gone with it: their partners must not send anyone there
        ServerLevel overworld = event.getServer().overworld();
        int pads = TeleporterSavedData.get(overworld).labyrinthIsOn(LabyrinthMap.MAP_VERSION, outcome.replaced(), LabyrinthDimension.LEVEL.identifier().toString());
        if (pads == 0) return;
        overworld.getDataStorage().saveAndJoin();   // now, not at the next autosave: a pad set in the new labyrinth must not be forgotten if the game is cut off
        McSlimeMod.LOGGER.info("Forgot {} teleporter pads of the old Grey Labyrinth", pads);
    }

    // ------------------------------------------------------------------ players

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isFakePlayer()) return;
        if (outcome.result() == LabyrinthMapFiles.Result.FAILED) {
            player.sendSystemMessage(Component.translatable("message.mcslime.labyrinth_map.failed"));
            return;
        }
        if (!outcome.current()) return;
        int seen = player.getData(McSlimeAttachments.LABYRINTH_MAP_SEEN);
        if (seen >= LabyrinthMap.MAP_VERSION) return;
        player.setData(McSlimeAttachments.LABYRINTH_MAP_SEEN, LabyrinthMap.MAP_VERSION);
        if (!outcome.replaced()) return;
        boolean inside = LabyrinthDimension.isLabyrinth(player.level());
        if (inside) {   // where they stood may be a wall or nothing at all now
            switch (wayIn(player.getBlockX(), player.getBlockZ())) {
                case LAVA -> LabyrinthDimension.teleportToLabyrinth(player, "portal:labyrinth_lava_dim");
                case WATER -> LabyrinthDimension.teleportToLabyrinth(player, "portal:labyrinth_water_dim");
                default -> LabyrinthDimension.teleportToSkyLanding(player);
            }
        }
        boolean isNew = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0;
        if (inside || !isNew) player.sendSystemMessage(Component.translatable("message.mcslime.labyrinth_map.replaced", outcome.backup()));
    }

    /**
     * The way in for a player who logged out at (x, z) of the old map: the Lava or the Water arrival cave for those zones and their caves
     * (from there the Sky is behind a statue door they may not have opened), else the Sky's portal landing.
     */
    static LabyrinthZone wayIn(int x, int z) {
        if (x >= 160 && z >= -90) return LabyrinthZone.LAVA;
        return z >= 145 ? LabyrinthZone.WATER : LabyrinthZone.SKY;
    }

    // ------------------------------------------------------------------ the new labyrinth and the old progress

    /** A Gordo that has burst is not laid again: its hidden portal comes up at once, and it would sit on it. */
    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!outcome.replaced() || !(event.getLevel() instanceof ServerLevel level) || !LabyrinthDimension.isLabyrinth(level)) return;
        if (event.getEntity() instanceof GordoSlimeEntity gordo && hasBurst(gordo, ProgressionSavedData.get(level))) event.setCanceled(true);
    }

    public static boolean hasBurst(GordoSlimeEntity gordo, ProgressionSavedData data) {
        return !gordo.getLinkId().isBlank() && data.isFlagUnlocked(gordo.getLinkId());
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!outcome.replaced() || !(event.getLevel() instanceof ServerLevel level) || !LabyrinthDimension.isLabyrinth(level)
                || level.players().isEmpty() || level.getGameTime() % 20 != 0) return;
        ProgressionSavedData data = ProgressionSavedData.get(level);
        if (shown == null) {
            shown = shownOf(LabyrinthMap.get().placed(), data);
            if (data.isPurificationActive()) data.setPurificationState(false, 0);   // the battle of the old map's core cannot be fought to its end in the new one
        }
        for (LabyrinthMap.Placed m : shown) {
            BlockPos pos = m.at();
            if (!level.isLoaded(pos)) continue;
            BlockState now = level.getBlockState(pos), want = shows(m, now, data);
            if (want != now) level.setBlock(pos, want, Block.UPDATE_ALL);
        }
    }

    /** Picks those mechanisms, and drops the fed statues of a door whose statues are others now (their count would be wrong). */
    static List<LabyrinthMap.Placed> shownOf(List<LabyrinthMap.Placed> mechs, ProgressionSavedData data) {
        List<LabyrinthMap.Placed> out = new ArrayList<>();
        Map<String, Set<String>> parts = new HashMap<>();
        for (LabyrinthMap.Placed m : mechs) {
            Block block = m.state().getBlock();
            boolean statue = block instanceof PlortStatueBlock && !gate(m).isEmpty();
            if (statue) parts.computeIfAbsent(gate(m), k -> new HashSet<>()).add(part(m));
            if (statue || block instanceof LabyrinthBigBellBlock || block instanceof HarmonizerBlock || block instanceof StabilizingGateBlock) out.add(m);
        }
        parts.forEach(data::retainGateParts);
        return out;
    }

    /** The door a statue opens, and its part of it. */
    private static String gate(LabyrinthMap.Placed statue) {
        return statue.data() == null ? "" : statue.data().getStringOr("GateId", "");
    }

    private static String part(LabyrinthMap.Placed statue) {
        return statue.data() == null ? "" : statue.data().getStringOr("PartId", statue.data().getStringOr("RequiredSpecies", ""));
    }

    /** The block a mechanism should be with this progress; {@code now} itself when it is right, or is no longer the mechanism. */
    public static BlockState shows(LabyrinthMap.Placed m, BlockState now, ProgressionSavedData data) {
        if (now.getBlock() != m.state().getBlock()) return now;
        return switch (now.getBlock()) {
            case PlortStatueBlock b when !now.getValue(PlortStatueBlock.ACTIVATED) && (data.isFlagUnlocked(gate(m)) || data.getGateParts(gate(m)).contains(part(m))) -> now.setValue(PlortStatueBlock.ACTIVATED, true);
            case LabyrinthBigBellBlock b when !now.getValue(LabyrinthBigBellBlock.ACTIVE) && rung(now.getValue(LabyrinthBigBellBlock.COLOR).getSerializedName(), data) -> now.setValue(LabyrinthBigBellBlock.ACTIVE, true);
            case HarmonizerBlock b when !now.getValue(HarmonizerBlock.ACTIVE) && rung(b.getColorId(), data) -> now.setValue(HarmonizerBlock.ACTIVE, true);
            case StabilizingGateBlock b when data.isLabyrinthStabilized() -> Blocks.AIR.defaultBlockState();
            default -> now;
        };
    }

    private static boolean rung(String color, ProgressionSavedData data) {
        return data.isFlagUnlocked(PurificationBattleManager.harmonizerFlag(color));
    }
}
