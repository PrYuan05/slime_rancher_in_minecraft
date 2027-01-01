package com.pryuan.mcslime.world.labyrinth.spawn;

import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import com.pryuan.mcslime.world.labyrinth.SpawnAnchor;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** L2 on top of L1: spawn points come from {@link LabyrinthMap}'s anchors (spec 5.1, 5.2). */
class AnchorPointSourceTest {
    private static final AnchorPointSource SOURCE = new AnchorPointSource();

    @org.junit.jupiter.api.BeforeAll
    static void bootstrapMinecraft() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static Path root() {
        Path r = Path.of("").toAbsolutePath();
        while (r != null && !Files.exists(r.resolve("src/main/resources"))) r = r.getParent();
        return r;
    }

    @Test
    void spawnerUsesTheAnchorSourceByDefault() throws IOException {
        String src = Files.readString(root().resolve("src/main/java/com/pryuan/mcslime/world/labyrinth/spawn/LabyrinthSlimeSpawner.java"), StandardCharsets.UTF_8);
        assertTrue(src.contains("source = new AnchorPointSource()"), "the live spawner should read L1's anchors");
    }

    @Test
    void everyLayoutZoneAndSubzoneMaps() {
        for (LabyrinthZone z : LabyrinthZone.values()) assertNotNull(LabyrinthSpawnTable.Zone.of(z));
        for (LabyrinthZone.Subzone s : LabyrinthZone.Subzone.values()) assertEquals(s.name(), LabyrinthSpawnTable.SubZone.of(s).name());
    }

    @Test
    void anchorsKeepTheirZoneAndDreamSubzone() {
        int dreamNorthOrWest = 0;
        for (SpawnAnchor a : LabyrinthMap.get().anchors()) {
            SpawnPointSource.SpawnPoint p = SOURCE.toPoint(a);
            assertEquals(a.x(), p.pos().getX());
            assertEquals(a.y(), p.pos().getY());
            assertEquals(a.z(), p.pos().getZ());
            assertEquals(LabyrinthSpawnTable.Zone.of(a.zone()), p.zone());
            assertEquals(LabyrinthSpawnTable.SubZone.of(a.subzone()), p.subZone());
            if (p.subZone() == LabyrinthSpawnTable.SubZone.DREAM_NORTH || p.subZone() == LabyrinthSpawnTable.SubZone.DREAM_WEST) dreamNorthOrWest++;
            // the L2 table and L1's per-anchor species list agree on what a non-Yolky anchor may spawn (Shadow aside)
            if (!p.allowed().isEmpty()) continue;
            for (LabyrinthSpawnTable.Entry e : LabyrinthSpawnTable.entries(p.zone())) {
                if (e == LabyrinthSpawnTable.SHADOW) continue;
                assertEquals(e.allowedIn(p.subZone()), a.species().contains(e.species().name().toLowerCase(java.util.Locale.ROOT)),
                        e.species() + " at anchor " + a.room() + " (" + p.subZone() + ")");
            }
        }
        assertTrue(dreamNorthOrWest > 0, "Sloomber needs anchors in Dream Land north or west");
    }

    @Test
    void oneOrTwoFixedYolkyPointsPerZone() {
        Map<LabyrinthZone, Integer> perZone = new EnumMap<>(LabyrinthZone.class);
        Set<SpawnAnchor> yolky = SOURCE.yolkyPoints();
        for (SpawnAnchor a : yolky) {
            perZone.merge(a.zone(), 1, Integer::sum);
            assertEquals(AnchorPointSource.YOLKY_ONLY, SOURCE.toPoint(a).allowed());
        }
        for (LabyrinthZone z : LabyrinthZone.values()) {
            if (z == LabyrinthZone.CORE) { assertNull(perZone.get(z), "no Yolky in the Prismacore"); continue; }
            if (LabyrinthMap.get().anchors().stream().noneMatch(a -> a.zone() == z)) continue;
            int n = perZone.getOrDefault(z, 0);
            assertTrue(n >= 1 && n <= 2, z + " has " + n + " Yolky points");
        }
        assertEquals(yolky, new AnchorPointSource().yolkyPoints(), "Yolky points must be the same every run");
        assertTrue(LabyrinthSpawnTable.allSpecies().contains(SlimeSpecies.YOLKY));
    }

    @Test
    void candiedHenOnlyInDreamNorthAndWest() throws IOException {
        assertEquals(Set.of(LabyrinthSpawnTable.SubZone.DREAM_NORTH, LabyrinthSpawnTable.SubZone.DREAM_WEST), LabyrinthSpawnTable.CANDIED_HEN_SUBZONES);
        String ev = Files.readString(root().resolve("src/main/java/com/pryuan/mcslime/event/McSlimeEvents.java"), StandardCharsets.UTF_8);
        assertTrue(ev.contains("CANDIED_HEN_SUBZONES") && ev.contains("SpawnPlacementCheck"), "the Candied Hen sub-zone check must be wired");
    }
}
