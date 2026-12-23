package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.block.MapDataNodeBlockEntity;
import com.pryuan.mcslime.progression.MapNodeTracker;
import com.pryuan.mcslime.progression.MapNodeTracker.NodeSpec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Which beacon the marker points at, and where it stands. {@link MapNodeTracker} only knows about where: up to 40 blocks
 * off, and turned with its building. So the block itself is looked for once its chunks are there, and remembered.
 */
final class BeaconTargets {
    /** Listed in {@link MapNodeTracker#ALL_NODES}, but no building holds them: there is nothing to walk to. */
    static final Set<String> NOT_PLACED = Set.of("node:rainbow_hub");
    /** Chunks around the listed place: the largest of these buildings is 61 blocks wide, turned either way. */
    private static final int REACH = 4;

    private static final Map<String, BlockPos> FOUND = new HashMap<>();
    private static @Nullable ClientLevel world;

    private BeaconTargets() {}

    /** The nearest beacon that has not been switched on (user 2026-12-24); null once they all are. */
    static @Nullable NodeSpec nearest(BlockPos from, Set<String> flags) {
        NodeSpec best = null;
        for (NodeSpec node : MapNodeTracker.ALL_NODES) {
            if (NOT_PLACED.contains(node.id()) || flags.contains(node.id())) continue;
            if (best == null || from.distSqr(node.pos()) < from.distSqr(best.pos())) best = node;
        }
        return best;
    }

    /** Another world: the places found in the last one are forgotten. True when it is another one. */
    static boolean entered(ClientLevel level) {
        if (level == world) return false;
        world = level;
        FOUND.clear();
        return true;
    }

    static BlockPos place(NodeSpec node) {
        return FOUND.getOrDefault(node.id(), node.pos());
    }

    /** Called about once a second, and does nothing once the block is found. */
    static void look(ClientLevel level, NodeSpec node) {
        if (FOUND.containsKey(node.id())) return;
        int cx = node.pos().getX() >> 4, cz = node.pos().getZ() >> 4;
        for (int x = cx - REACH; x <= cx + REACH; x++) for (int z = cz - REACH; z <= cz + REACH; z++) {
            if (!(level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
            for (var entity : chunk.getBlockEntities().values()) {
                if (entity instanceof MapDataNodeBlockEntity beacon && beacon.getNodeId().equals(node.id())) {
                    FOUND.put(node.id(), beacon.getBlockPos().immutable());
                    return;
                }
            }
        }
    }
}
