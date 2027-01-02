package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.MapNodeTracker;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A beacon placed by hand, in an old world too, always switches on one that is on the map. */
class MapDataNodeIdTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theRemovedBeaconReadsAsRainbowFields() {
        for (String id : new String[]{null, "", "node:rainbow_hub"}) assertEquals("node:rainbow_fields", MapDataNodeBlockEntity.known(id), "from " + id);
    }

    @Test
    void theOthersStayWhatTheyAre() {
        assertTrue(MapNodeTracker.ALL_NODES.stream().anyMatch(n -> n.id().equals(MapDataNodeBlockEntity.DEFAULT_NODE)));
        for (var node : MapNodeTracker.ALL_NODES) assertEquals(node.id(), MapDataNodeBlockEntity.known(node.id()));
        assertEquals("node:made_by_a_map_maker", MapDataNodeBlockEntity.known("node:made_by_a_map_maker"));
    }

    /** The labyrinth's devices stand on the map where its page shows them, each with its own name, and each bell they speak of hangs there. */
    @Test
    void theLabyrinthsStandWhereItsMapShowsThem() {
        var map = com.pryuan.mcslime.world.labyrinth.LabyrinthMap.get();
        var there = new java.util.HashMap<String, net.minecraft.core.BlockPos>();
        for (var b : map.placed()) if (b.state().getBlock() instanceof MapDataNodeBlock) assertNull(there.put(b.data().getStringOr("NodeId", ""), b.at()));
        var listed = new java.util.HashMap<String, net.minecraft.core.BlockPos>();
        for (var n : MapNodeTracker.LABYRINTH_NODES) listed.put(n.id(), n.pos());
        assertEquals(listed, there);
        var flags = new java.util.HashSet<String>();
        for (int left = 5; left > 0; left--) {
            var next = MapNodeTracker.nearestSilentBell(MapNodeTracker.LABYRINTH_NODES.getFirst().pos(), flags).orElseThrow();
            if (left == 5) assertEquals("harmonizer:gold", next.flagId(), "the sky's own bell is the nearest to the sky's device");
            assertTrue(flags.add(next.flagId()));
        }
        assertTrue(MapNodeTracker.nearestSilentBell(net.minecraft.core.BlockPos.ZERO, flags).isEmpty());
        for (var n : MapNodeTracker.LABYRINTH_NODES) assertTrue(flags.contains(n.linkedUnlockFlag()), n.id());
    }
}
