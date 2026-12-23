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

/** The marker only points at beacons that stand somewhere: the list is checked against the buildings' files. */
class BeaconTargetsTest {
    /** Gradle runs the tests in a folder of its own under build. */
    private static Path projectRoot() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.isDirectory(cur.resolve("src/main/java"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    private static final Path BUILDINGS = projectRoot().resolve("src/generated/resources/data/mcslime/structure");

    @Test
    void everyListedBeaconStandsInABuildingAndTheOtherWayRound() throws IOException {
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
        assertEquals(expected, placed, "the list and the buildings hold different beacons");
    }

    @Test
    void goesToTheNextOneWhenABeaconIsSwitchedOnAndAwayWhenAllAre() {
        BlockPos spawn = new BlockPos(8, 72, 8);
        Set<String> flags = new HashSet<>();
        double last = 0;
        assertEquals(7, MapNodeTracker.ALL_NODES.size());
        for (int i = 0; i < 7; i++) {
            var next = BeaconTargets.nearest(spawn, flags);
            assertNotNull(next, "gone after " + i);
            if (i == 0) assertEquals("node:rainbow_fields", next.id());
            if (i == 1) assertEquals("node:rainbow_east", next.id());
            assertTrue(spawn.distSqr(next.pos()) >= last, "not the nearest one");
            last = spawn.distSqr(next.pos());
            assertTrue(flags.add(next.id()), "the same one again");
        }
        assertNull(BeaconTargets.nearest(spawn, flags), "all seven are on");
    }

    @Test
    void onlyTheBeaconItselfCounts() {
        BlockPos spawn = new BlockPos(8, 72, 8);
        assertEquals("node:rainbow_fields", BeaconTargets.nearest(spawn, Set.of("link:rf_pink_geyser")).id(), "the story is further on, the beacon is still off");
        // an old save with some on, the one that is gone among them, and other flags
        Set<String> old = Set.of("node:rainbow_hub", "node:rainbow_fields", "node:powderfall", "node:ember_basin", "link:rf_pink_geyser", "gate:ev_waterfall_vault");
        assertEquals("node:rainbow_east", BeaconTargets.nearest(spawn, old).id());
        assertEquals("node:ember_volcano", BeaconTargets.nearest(new BlockPos(-728, 82, -376), old).id());
        assertEquals("node:starlight_south", BeaconTargets.nearest(new BlockPos(1500, 80, 1500), old).id());
    }
}
