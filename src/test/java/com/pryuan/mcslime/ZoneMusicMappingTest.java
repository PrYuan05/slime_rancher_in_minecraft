package com.pryuan.mcslime;

import com.pryuan.mcslime.client.IslandZones;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every Rainbow Island biome resolves to a zone, and every zone theme it can pick is registered and shipped. */
class ZoneMusicMappingTest {
    private static final Path ROOT = findRoot();
    private static final Path BIOMES = ROOT.resolve("src/main/resources/data/mcslime/worldgen/biome");
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/mcslime");

    private static Path findRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        return root;
    }

    private static List<String> biomePaths() throws Exception {
        try (Stream<Path> s = Files.list(BIOMES)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        }
    }

    @Test
    void everyBiomeHasAZone() throws Exception {
        for (String biome : biomePaths()) {
            assertNotNull(IslandZones.zoneOf(biome), "biome " + biome + " has no audio zone");
        }
        assertNull(IslandZones.zoneOf("plains"));
        assertNull(IslandZones.musicTrack("slime_sea", false), "the sea keeps the previous zone's music");
    }

    @Test
    void everyZoneThemeIsRegisteredAndShipped() throws Exception {
        String sounds = Files.readString(ASSETS.resolve("sounds.json"));
        for (String biome : biomePaths()) {
            for (boolean night : new boolean[]{false, true}) {
                String key = IslandZones.musicTrack(biome, night);
                if (key == null) continue;
                assertTrue(sounds.contains("\"music.mcslime.zone." + key + "\""), "sounds.json misses " + key);
                assertTrue(Files.isRegularFile(ASSETS.resolve("sounds/music/zone_" + key + ".ogg")), "missing ogg for " + key);
            }
        }
        assertEquals("labyrinth_waterworks", IslandZones.musicTrack("labyrinth_waterworks", true));
        assertEquals("ember_valley_night", IslandZones.musicTrack("ember_valley_volcano", true));
    }
}
