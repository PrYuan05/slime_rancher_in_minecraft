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
}
