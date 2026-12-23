package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.progression.MapNodeTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The marker only points at beacons that stand somewhere: the list of missing ones is checked against the buildings' files. */
class BeaconTargetsTest {
    private static final Path BUILDINGS = Path.of("src/generated/resources/data/mcslime/structure");

    @Test
    void everyListedBeaconStandsInABuildingExceptTheOnesKnownToBeMissing() throws IOException {
        List<Path> files;
        try (Stream<Path> all = Files.walk(BUILDINGS)) {
            files = all.filter(p -> p.toString().endsWith(".nbt")).toList();
        }
        assertTrue(files.size() > 20, "only " + files.size() + " buildings read");
        Set<String> placed = new TreeSet<>();
        for (Path file : files) {
            CompoundTag building = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            for (var entry : building.getListOrEmpty("blocks")) {
                String id = ((CompoundTag) entry).getCompoundOrEmpty("nbt").getStringOr("NodeId", "");
                if (!id.isEmpty()) placed.add(id);
            }
        }
        Set<String> expected = MapNodeTracker.ALL_NODES.stream().map(MapNodeTracker.NodeSpec::id).collect(Collectors.toCollection(TreeSet::new));
        expected.removeAll(BeaconTargets.NOT_PLACED);
        assertEquals(expected, placed, "a beacon was added or lost: put NOT_PLACED right");
    }

    @Test
    void neverPointsAtAMissingBeacon() {
        Set<String> flags = new HashSet<>();
        for (int i = 0; i <= MapNodeTracker.ALL_NODES.size(); i++) {
            var next = BeaconTargets.nearest(new BlockPos(8, 72, 8), flags);   // on the listed place of the missing one
            if (next == null) {
                assertTrue(MapNodeTracker.ALL_NODES.stream().allMatch(n -> BeaconTargets.NOT_PLACED.contains(n.id()) || flags.contains(n.linkedUnlockFlag())));
                return;
            }
            assertFalse(BeaconTargets.NOT_PLACED.contains(next.id()), next.id());
            if (i == 0) assertEquals("node:rainbow_fields", next.id());
            assertTrue(flags.add(next.linkedUnlockFlag()), "the same one again");
        }
        fail("never runs out");
    }
}
