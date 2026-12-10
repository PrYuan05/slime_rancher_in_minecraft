package com.pryuan.mcslime.progression;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Catalog and guidance solver for SR2 Map Data Nodes and story milestones across
 * Rainbow Island and the Grey Labyrinth.
 */
public final class MapNodeTracker {
    public record NodeSpec(String id, String regionNameKey, BlockPos pos, String linkedUnlockFlag, String objectiveKey) {}

    public static final List<NodeSpec> ALL_NODES = List.of(
            new NodeSpec("node:rainbow_hub", "biome.mcslime.rainbow_fields", new BlockPos(8, 72, 8),
                    "link:rf_pink_geyser", "objective.mcslime.rf_pink_geyser"),
            new NodeSpec("node:rainbow_east", "biome.mcslime.rainbow_fields", new BlockPos(232, 72, 232),
                    "link:rf_cotton_portal", "objective.mcslime.rf_cotton_portal"),
            new NodeSpec("node:ember_basin", "biome.mcslime.ember_valley_basin", new BlockPos(-728, 82, -376),
                    "gate:ev_waterfall_vault", "objective.mcslime.ev_waterfall_vault"),
            new NodeSpec("node:ember_volcano", "biome.mcslime.ember_valley_volcano", new BlockPos(-1784, 96, -696),
                    "link:ev_boom_gate", "objective.mcslime.ev_labyrinth_gate"),
            new NodeSpec("node:starlight_coast", "biome.mcslime.starlight_strand_blue", new BlockPos(936, 78, 872),
                    "link:ss_ringtail_return", "objective.mcslime.ss_gordo_caves"),
            new NodeSpec("node:starlight_south", "biome.mcslime.starlight_strand_pink", new BlockPos(1544, 84, 1576),
                    "link:ss_flutter_rift", "objective.mcslime.ss_labyrinth_rift"),
            new NodeSpec("node:powderfall", "biome.mcslime.powderfall_bluffs", new BlockPos(8, 108, -1720),
                    "link:pb_saber_return", "objective.mcslime.pb_saber_return"),
            // Rainbow Fields' own node, in a small ruin just north of the spawn plateau's rim (rf_rainbow_node)
            new NodeSpec("node:rainbow_fields", "biome.mcslime.rainbow_fields", new BlockPos(-11, 73, -59),
                    "link:rf_pink_geyser", "objective.mcslime.rf_pink_geyser")
    );

    public record NextObjective(String flagId, String objectiveKey, BlockPos targetPos, int distanceBlocks, String compassDir) {}

    private MapNodeTracker() {}

    public static boolean unlockNode(ServerLevel level, String nodeId) {
        if (nodeId == null || nodeId.isEmpty()) return false;
        return LinkNodeManager.unlock(level, nodeId);
    }

    public static int countUnlockedNodes(Set<String> unlockedFlags) {
        int count = 0;
        for (NodeSpec spec : ALL_NODES) {
            if (unlockedFlags.contains(spec.id())) count++;
        }
        return count;
    }

    public static Optional<NextObjective> findNearestLockedObjective(BlockPos from, Set<String> unlockedFlags) {
        NodeSpec best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (NodeSpec spec : ALL_NODES) {
            if (unlockedFlags.contains(spec.linkedUnlockFlag())) continue;
            double dSq = from.distSqr(spec.pos());
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = spec;
            }
        }
        if (best == null) return Optional.empty();
        int dist = (int) Math.round(Math.sqrt(bestDistSq));
        String dir = compassDirection(from, best.pos());
        return Optional.of(new NextObjective(best.linkedUnlockFlag(), best.objectiveKey(), best.pos(), dist, dir));
    }

    public static String compassDirection(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        if (Math.abs(dx) < 8 && Math.abs(dz) < 8) return "HERE";
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0 = East, 90 = South, -90 = North
        if (angle >= -22.5 && angle < 22.5) return "E";
        if (angle >= 22.5 && angle < 67.5) return "SE";
        if (angle >= 67.5 && angle < 112.5) return "S";
        if (angle >= 112.5 && angle < 157.5) return "SW";
        if (angle >= 157.5 || angle < -157.5) return "W";
        if (angle >= -157.5 && angle < -112.5) return "NW";
        if (angle >= -112.5 && angle < -67.5) return "N";
        return "NE";
    }
}
