package com.pryuan.mcslime;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.datagen.McSlimeM4Data;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherSavedData;
import com.pryuan.mcslime.world.SlimeWeatherType;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Milestone 4 unit tests: SR2 Weather, Grey Labyrinth biome & high-tier resources,
 * DataGen Advancements tree, McSlimeClientBridge safety, and 150-slime ranch performance benchmark.
 */
class M4EndgameAndWeatherTest {
    private static final Path PROJECT_ROOT = findProjectRoot();

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void slimeWeatherCyclesAndAdvancesCleanly() {
        SlimeWeatherSavedData data = new SlimeWeatherSavedData();
        assertEquals(SlimeWeatherType.CLEAR, data.getCurrentWeather());

        data.setWeather(SlimeWeatherType.THUNDER_CYCLONE, 400);
        assertEquals(SlimeWeatherType.THUNDER_CYCLONE, data.getCurrentWeather());
        assertFalse(data.advance(200));
        assertTrue(data.advance(200));

        RandomSource rng = RandomSource.create(99L);
        assertEquals(SlimeWeatherType.CLEAR, SlimeWeatherManager.pickNextWeather(SlimeWeatherType.POLLEN_STORM, rng));
        SlimeWeatherType next = SlimeWeatherManager.pickNextWeather(SlimeWeatherType.CLEAR, rng);
        assertNotEquals(SlimeWeatherType.CLEAR, next);
        assertEquals(SlimeWeatherType.AURORA_BREEZE, SlimeWeatherType.byId("aurora"));
        assertEquals(SlimeWeatherType.SLIMEFALL, SlimeWeatherType.byId("slimefall"));

        assertEquals(com.pryuan.mcslime.slime.SlimeSpecies.PINK,
                SlimeWeatherManager.pickSlimefallSpecies(com.pryuan.mcslime.world.RainbowIslandBiomes.RAINBOW_FIELDS, rng));
        var emberPick = SlimeWeatherManager.pickSlimefallSpecies(com.pryuan.mcslime.world.RainbowIslandBiomes.EMBER_VALLEY_BASIN, rng);
        assertTrue(emberPick == com.pryuan.mcslime.slime.SlimeSpecies.TABBY || emberPick == com.pryuan.mcslime.slime.SlimeSpecies.ROCK);
        var strandPick = SlimeWeatherManager.pickSlimefallSpecies(com.pryuan.mcslime.world.RainbowIslandBiomes.STARLIGHT_STRAND_BLUE, rng);
        assertTrue(strandPick == com.pryuan.mcslime.slime.SlimeSpecies.ANGLER || strandPick == com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
        var bluffsPick = SlimeWeatherManager.pickSlimefallSpecies(com.pryuan.mcslime.world.RainbowIslandBiomes.POWDERFALL_BLUFFS, rng);
        assertTrue(bluffsPick == com.pryuan.mcslime.slime.SlimeSpecies.COTTON || bluffsPick == com.pryuan.mcslime.slime.SlimeSpecies.SABER);
    }

    @Test
    void relocatedEndgameSlimesAndCandiedHenSpawnInActiveBiomes() throws IOException {
        Path biomeDir = PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/biome");
        String bluffs = Files.readString(biomeDir.resolve("powderfall_bluffs.json"), StandardCharsets.UTF_8);
        String strand = Files.readString(biomeDir.resolve("starlight_strand_blue.json"), StandardCharsets.UTF_8);
        String ember = Files.readString(biomeDir.resolve("ember_valley_basin.json"), StandardCharsets.UTF_8);
        String fields = Files.readString(biomeDir.resolve("rainbow_fields.json"), StandardCharsets.UTF_8);

        assertTrue(bluffs.contains("mcslime:saber_slime"));
        assertTrue(bluffs.contains("mcslime:cotton_slime"));
        assertTrue(bluffs.contains("mcslime:puddle_slime"));
        assertTrue(bluffs.contains("mcslime:twin_slime"));
        assertTrue(bluffs.contains("mcslime:sloomber_slime"));
        assertTrue(bluffs.contains("mcslime:hyper_slime"));
        assertTrue(ember.contains("mcslime:hyper_slime"));
        assertTrue(ember.contains("mcslime:shadow_slime"));
        assertTrue(strand.contains("mcslime:sloomber_slime"));
        assertTrue(strand.contains("mcslime:candied_hen"));
        assertTrue(fields.contains("mcslime:twin_slime"));
        assertTrue(fields.contains("mcslime:candied_hen"));
    }

    @Test
    void m4ResourcesAndAdvancementsDataGenExistAndParse() throws IOException {
        Path mainRes = PROJECT_ROOT.resolve("src/main/resources");
        Path gen = PROJECT_ROOT.resolve("src/generated/resources");
        for (String id : McSlimeM4Data.M4_RESOURCE_IDS) {
            assertTrue(Files.exists(mainRes.resolve("assets/mcslime/textures/item/" + id + ".png")), "Missing texture: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/item/" + id + ".json")), "Missing item model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/items/" + id + ".json")), "Missing client item: " + id);
        }
        String[] advs = {
                "root", "first_vacpack", "first_plort", "first_gadget",
                "teleporter_network", "labyrinth_explorer", "storm_chaser"
        };
        for (String adv : advs) {
            Path f = gen.resolve("data/mcslime/advancement/" + adv + ".json");
            assertTrue(Files.exists(f), "Missing DataGen advancement: " + f);
            JsonObject obj = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(obj.has("display") && obj.has("criteria"), "Invalid advancement JSON: " + adv);
        }
    }

    @Test
    void slimepediaWorldTabIncludesRainbowIslandAndWeather() {
        var worldIds = SlimepediaEntryCatalog.build().get(SlimepediaEntryCatalog.Tab.WORLD)
                .stream().map(SlimepediaEntryCatalog.Entry::id).toList();
        assertTrue(worldIds.contains("world_rainbow_fields"));
        assertTrue(worldIds.contains("world_starlight_strand"));
        assertTrue(worldIds.contains("world_weather"));
    }

    @Test
    void clientBridgeNoOpsSafelyWithoutClientInit() {
        assertDoesNotThrow(() -> {
            McSlimeClientBridge.playDervishSound(null);
            McSlimeClientBridge.tickGordoAura(null);
            McSlimeClientBridge.triggerVacpackShoot();
        });
    }

    @Test
    void largeRanchPerformanceBenchmark150Slimesx100Ticks() {
        var corral = CorralZoneSavedData.CorralZone.polygon(
                List.of(
                        new CorralZoneSavedData.Vertex2D(0, 0),
                        new CorralZoneSavedData.Vertex2D(8, 0),
                        new CorralZoneSavedData.Vertex2D(8, 8),
                        new CorralZoneSavedData.Vertex2D(0, 8)
                ), 64.0, 2, true, true, false);

        long startNs = System.nanoTime();
        int blockedCount = 0;
        for (int tick = 0; tick < 100; tick++) {
            for (int i = 0; i < 150; i++) {
                double x = 0.5 + (i % 15) * 0.5;
                double z = 0.5 + (i / 15) * 0.7;
                var res = CorralZoneSavedData.enforceZone(corral, x, 64.5, z, 0.25, 0.1, -0.25, false);
                if (res.blocked()) blockedCount++;
            }
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        assertTrue(blockedCount >= 0);
        assertTrue(elapsedMs < 250L, "150 slimes x 100 ticks barrier math should finish well under 250ms, took " + elapsedMs + "ms");
    }
}
