package com.pryuan.mcslime;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnRules;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.Condition;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.Entry;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.SubZone;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.Zone;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** GREY_LABYRINTH_SPEC section 5 (L2): main-island cleanup, labyrinth spawn tables, spawner placement rules. */
class LabyrinthSpawningTest {

    private static Path root() {
        Path r = Path.of("").toAbsolutePath();
        while (r != null && !Files.exists(r.resolve("src/main/resources"))) r = r.getParent();
        assertNotNull(r);
        return r;
    }

    private static JsonObject json(String rel) throws IOException {
        return JsonParser.parseString(Files.readString(root().resolve(rel), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static final List<String> MAIN_ISLAND = List.of("mcslime:rainbow_fields", "mcslime:powderfall_bluffs",
            "mcslime:starlight_strand_blue", "mcslime:starlight_strand_pink", "mcslime:ember_valley_basin",
            "mcslime:ember_valley_volcano", "mcslime:slime_sea");

    // ---------------------------------------------------------------- 5.2 the gap this fixes

    /** Before L2 nothing spawned slimes in the labyrinth: the top-up spawner skips it and the generator spawns nothing. */
    @Test
    void topUpSpawnerSkipsLabyrinthAndGeneratorSpawnsNothing() throws IOException {
        String topUp = Files.readString(root().resolve("src/main/java/com/pryuan/mcslime/world/SlimeTopUpSpawner.java"));
        assertTrue(topUp.contains("\"grey_labyrinth\".equals(level.dimension().identifier().getPath())) return;"),
                "SlimeTopUpSpawner is expected to leave the labyrinth to LabyrinthSlimeSpawner");
        String gen = Files.readString(root().resolve("src/main/java/com/pryuan/mcslime/world/labyrinth/LabyrinthChunkGenerator.java"));
        int i = gen.indexOf("public void spawnOriginalMobs(WorldGenRegion region) {");
        assertTrue(i > 0);
        String body = gen.substring(gen.indexOf('{', i) + 1, gen.indexOf('}', i)).replaceAll("//.*", "").trim();
        assertEquals("", body, "LabyrinthChunkGenerator.spawnOriginalMobs is empty, so chunk generation adds no slimes");
        String events = Files.readString(root().resolve("src/main/java/com/pryuan/mcslime/event/McSlimeEvents.java"));
        assertTrue(events.contains("LabyrinthSlimeSpawner.tick("), "LabyrinthSlimeSpawner must be ticked");
    }

    // ---------------------------------------------------------------- 5.4 main island

    @Test
    void mainIslandTagsHaveNoLabyrinthOnlySpecies() throws IOException {
        for (String sp : List.of("twin_slime", "sloomber_slime", "hyper_slime", "candied_hen", "shadow_slime")) {
            Path tag = root().resolve("src/main/resources/data/mcslime/tags/worldgen/biome/has_" + sp + ".json");
            if (!Files.exists(tag)) continue;
            for (var v : json(root().relativize(tag).toString()).getAsJsonArray("values")) {
                assertFalse(MAIN_ISLAND.contains(v.getAsString()), sp + " must not spawn on the main island: " + v);
            }
        }
        // vanilla biome entries stay (spec 9.2)
        var twin = json("src/main/resources/data/mcslime/tags/worldgen/biome/has_twin_slime.json").getAsJsonArray("values");
        assertTrue(twin.toString().contains("minecraft:birch_forest"));
    }

    /** Every spawn entry {@code type} anywhere in a biome JSON (old {@code spawners} or 26.3 {@code natural_mob_spawns}). */
    private static void spawnTypes(com.google.gson.JsonElement e, Set<String> out) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.get("type").isJsonPrimitive() && (o.has("weight") || o.has("count"))) out.add(o.get("type").getAsString());
            for (var en : o.entrySet()) spawnTypes(en.getValue(), out);
        } else if (e.isJsonArray()) {
            for (var v : e.getAsJsonArray()) spawnTypes(v, out);
        }
    }

    @Test
    void noMainIslandBiomeJsonSpawnsLabyrinthOnlySpecies() throws IOException {
        Set<String> labyrinthOnly = Set.of("mcslime:hyper_slime", "mcslime:twin_slime", "mcslime:sloomber_slime",
                "mcslime:shadow_slime", "mcslime:candied_hen");
        Path dir = root().resolve("src/main/resources/data/mcslime/worldgen/biome");
        int checked = 0;
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = f.getFileName().toString();
                if (name.startsWith("labyrinth_")) continue;
                Set<String> types = new java.util.TreeSet<>();
                spawnTypes(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)), types);
                for (String t : types) assertFalse(labyrinthOnly.contains(t), name + " still spawns labyrinth-only " + t);
                checked++;
            }
        }
        assertTrue(checked >= 7, "expected every main-island biome JSON to be checked, got " + checked);
        // each zone keeps its own SR2 slimes from its biome JSON
        Map<String, List<String>> keeps = Map.of(
                "rainbow_fields", List.of("mcslime:pink_slime", "mcslime:cotton_slime", "mcslime:tabby_slime"),
                "ember_valley_basin", List.of("mcslime:boom_slime", "mcslime:fire_slime", "mcslime:rock_slime", "mcslime:crystal_slime"),
                "ember_valley_volcano", List.of("mcslime:boom_slime", "mcslime:fire_slime", "mcslime:rock_slime"),
                "powderfall_bluffs", List.of("mcslime:saber_slime", "mcslime:hunter_slime", "mcslime:rock_slime", "mcslime:boom_slime"),
                "starlight_strand_blue", List.of("mcslime:angler_slime", "mcslime:honey_slime", "mcslime:flutter_slime"),
                "starlight_strand_pink", List.of("mcslime:angler_slime", "mcslime:honey_slime", "mcslime:flutter_slime"));
        for (var k : keeps.entrySet()) {
            Set<String> types = new java.util.TreeSet<>();
            spawnTypes(json("src/main/resources/data/mcslime/worldgen/biome/" + k.getKey() + ".json"), types);
            assertTrue(types.containsAll(k.getValue()), k.getKey() + " lost its own slimes: " + types);
        }
    }

    @Test
    void shadowIsNoLongerAddedToTheWholeOverworld() throws IOException {
        Path dir = root().resolve("src/main/resources/data/mcslime/neoforge/biome_modifier");
        try (var files = Files.list(dir)) {
            for (Path f : files.toList()) {
                String s = Files.readString(f);
                if (s.contains("mcslime:shadow_slime")) fail("a biome modifier still adds Shadow slimes: " + f.getFileName());
            }
        }
    }

    // ---------------------------------------------------------------- 5.1 tables

    private record Row(SlimeSpecies sp, int w, int min, int max, Condition c) {}

    private static final Map<Zone, List<Row>> SPEC = Map.of(
            Zone.LAVA_DEPTHS, List.of(new Row(SlimeSpecies.BOOM, 12, 1, 3, Condition.ANY), new Row(SlimeSpecies.ROCK, 12, 1, 3, Condition.ANY),
                    new Row(SlimeSpecies.FIRE, 10, 1, 2, Condition.NEAR_LAVA), new Row(SlimeSpecies.BATTY, 6, 1, 2, Condition.DARK),
                    new Row(SlimeSpecies.CRYSTAL, 4, 1, 2, Condition.ANY)),
            Zone.WATERWORKS, List.of(new Row(SlimeSpecies.ANGLER, 12, 1, 3, Condition.ANY), new Row(SlimeSpecies.PUDDLE, 10, 1, 2, Condition.NEAR_WATER),
                    new Row(SlimeSpecies.PINK, 8, 2, 4, Condition.ANY), new Row(SlimeSpecies.TABBY, 6, 1, 2, Condition.ANY),
                    new Row(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT)),
            Zone.IMPOSSIBLE_SKY, List.of(new Row(SlimeSpecies.TWIN, 14, 1, 2, Condition.ANY), new Row(SlimeSpecies.PINK, 8, 2, 4, Condition.ANY),
                    new Row(SlimeSpecies.COTTON, 8, 1, 3, Condition.ANY), new Row(SlimeSpecies.RINGTAIL, 6, 1, 2, Condition.ANY),
                    new Row(SlimeSpecies.HUNTER, 4, 1, 1, Condition.ANY), new Row(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT)),
            Zone.DREAM_LAND, List.of(new Row(SlimeSpecies.SLOOMBER, 14, 1, 2, Condition.ANY), new Row(SlimeSpecies.COTTON, 8, 1, 3, Condition.ANY),
                    new Row(SlimeSpecies.FLUTTER, 6, 1, 2, Condition.ANY), new Row(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT)),
            Zone.TERRARIUM, List.of(new Row(SlimeSpecies.HYPER, 14, 1, 3, Condition.ANY), new Row(SlimeSpecies.FLUTTER, 8, 1, 2, Condition.ANY),
                    new Row(SlimeSpecies.HUNTER, 6, 1, 2, Condition.ANY), new Row(SlimeSpecies.ANGLER, 4, 1, 2, Condition.ANY),
                    new Row(SlimeSpecies.PINK, 6, 2, 3, Condition.ANY)),
            Zone.PRISMACORE, List.of());

    @Test
    void everyZoneTableMatchesTheSpec() {
        for (Zone z : Zone.values()) {
            List<Row> got = new ArrayList<>();
            for (Entry e : LabyrinthSpawnTable.entries(z)) {
                if (e == LabyrinthSpawnTable.SHADOW) continue;
                got.add(new Row(e.species(), e.weight(), e.min(), e.max(), e.condition()));
            }
            assertEquals(SPEC.get(z), got, "spawn table of " + z);
            boolean hasShadow = LabyrinthSpawnTable.entries(z).contains(LabyrinthSpawnTable.SHADOW);
            assertEquals(z != Zone.PRISMACORE, hasShadow, "Shadow (dark only) everywhere except the Prismacore: " + z);
        }
        Entry shadow = LabyrinthSpawnTable.SHADOW;
        assertEquals(List.of(SlimeSpecies.SHADOW, 2, 5, Condition.DARK), List.of(shadow.species(), shadow.min(), shadow.max(), shadow.condition()));
        assertEquals(7, Condition.DARK_MAX_LIGHT);
    }

    @Test
    void tangleAndDervishAreGoneAndSignatureSpeciesStayInTheirZone() {
        Set<SlimeSpecies> all = LabyrinthSpawnTable.allSpecies();
        assertFalse(all.contains(SlimeSpecies.TANGLE));
        assertFalse(all.contains(SlimeSpecies.DERVISH));
        for (Zone z : Zone.values()) {
            for (Entry e : LabyrinthSpawnTable.entries(z)) {
                if (e.species() == SlimeSpecies.TWIN) assertEquals(Zone.IMPOSSIBLE_SKY, z);
                if (e.species() == SlimeSpecies.HYPER) assertEquals(Zone.TERRARIUM, z);
                if (e.species() == SlimeSpecies.SLOOMBER) {
                    assertEquals(Zone.DREAM_LAND, z);
                    assertEquals(EnumSet.of(SubZone.DREAM_NORTH, SubZone.DREAM_WEST), e.onlyIn());
                }
            }
        }
    }

    /** The labyrinth biome JSONs carry no slime spawners; the Java table is the only source. */
    @Test
    void labyrinthBiomeJsonsCarryNoSlimeSpawners() throws IOException {
        for (Zone z : Zone.values()) {
            String rel = "src/main/resources/data/mcslime/worldgen/biome/" + z.biome.identifier().getPath() + ".json";
            var spawners = json(rel).getAsJsonObject("spawners");
            for (var cat : spawners.entrySet()) {
                for (var e : cat.getValue().getAsJsonArray()) {
                    String type = e.getAsJsonObject().get("type").getAsString();
                    assertFalse(type.endsWith("_slime"), rel + " still spawns " + type);
                }
            }
        }
    }

    @Test
    void pickHonoursConditionsAndSubZones() {
        RandomSource r = RandomSource.create(5);
        for (int i = 0; i < 400; i++) {
            // daytime, no lava, lit: Phosphor, Fire, Batty and Shadow never come out
            Entry e = LabyrinthSpawnTable.pick(Zone.LAVA_DEPTHS, SubZone.NONE, c -> c == Condition.ANY, r);
            assertNotNull(e);
            assertTrue(Set.of(SlimeSpecies.BOOM, SlimeSpecies.ROCK, SlimeSpecies.CRYSTAL).contains(e.species()), e.toString());
            Entry w = LabyrinthSpawnTable.pick(Zone.WATERWORKS, SubZone.NONE, c -> c == Condition.ANY, r);
            assertNotEquals(SlimeSpecies.PHOSPHOR, w.species());
            assertNotEquals(SlimeSpecies.PUDDLE, w.species());
            // central Dream Land: no Sloomber
            Entry d = LabyrinthSpawnTable.pick(Zone.DREAM_LAND, SubZone.DREAM_CENTRAL, c -> true, r);
            assertNotEquals(SlimeSpecies.SLOOMBER, d.species());
        }
        // Sloomber comes out in the north and west sub-zones, and nowhere else (no sub-zone pass-through any more)
        boolean north = false, west = false, none = false;
        for (int i = 0; i < 400; i++) {
            north |= LabyrinthSpawnTable.pick(Zone.DREAM_LAND, SubZone.DREAM_NORTH, c -> true, r).species() == SlimeSpecies.SLOOMBER;
            west |= LabyrinthSpawnTable.pick(Zone.DREAM_LAND, SubZone.DREAM_WEST, c -> true, r).species() == SlimeSpecies.SLOOMBER;
            none |= LabyrinthSpawnTable.pick(Zone.DREAM_LAND, SubZone.NONE, c -> true, r).species() == SlimeSpecies.SLOOMBER;
        }
        assertTrue(north && west, "Sloomber should spawn in Dream Land north and west");
        assertFalse(none, "Sloomber must not spawn without a north/west sub-zone");
        // only Shadow allowed at an anchor, in the light: nothing fits
        assertNull(LabyrinthSpawnTable.pick(Zone.TERRARIUM, SubZone.NONE, c -> c != Condition.DARK, Set.of(SlimeSpecies.SHADOW), r));
        assertNull(LabyrinthSpawnTable.pick(Zone.PRISMACORE, SubZone.NONE, c -> true, r));
    }

    @Test
    void goldAndLuckyAreAboutOnePercentEach() {
        RandomSource r = RandomSource.create(11);
        int gold = 0, lucky = 0, n = 200_000;
        for (int i = 0; i < n; i++) {
            SlimeSpecies s = LabyrinthSpawnTable.rollRare(Zone.WATERWORKS, r);
            if (s == SlimeSpecies.GOLD) gold++;
            else if (s == SlimeSpecies.LUCKY) lucky++;
        }
        assertEquals(0.01, gold / (double) n, 0.0015);
        assertEquals(0.01, lucky / (double) n, 0.0015);
        for (int i = 0; i < 1000; i++) assertNull(LabyrinthSpawnTable.rollRare(Zone.PRISMACORE, r));
    }

    // ---------------------------------------------------------------- 5.2 placement rules

    @Test
    void spawnRingIs16To48Blocks() {
        assertFalse(LabyrinthSpawnRules.inSpawnRing(0, 0, 10, 0));
        assertTrue(LabyrinthSpawnRules.inSpawnRing(0, 0, 16, 0));
        assertTrue(LabyrinthSpawnRules.inSpawnRing(0, 0, 30, 30));
        assertFalse(LabyrinthSpawnRules.inSpawnRing(0, 0, 40, 40));
        assertTrue(LabyrinthSpawnRules.inSpawnRing(0, 0, 0, -48));
    }

    @Test
    void neverRightInFrontOfThePlayer() {
        // looking +Z
        assertTrue(LabyrinthSpawnRules.inFrontView(0, 0, 0, 1, 0, 30));
        assertTrue(LabyrinthSpawnRules.inFrontView(0, 0, 0, 1, 10, 30));       // ~18 degrees off
        assertFalse(LabyrinthSpawnRules.inFrontView(0, 0, 0, 1, 30, 20));      // ~56 degrees off
        assertFalse(LabyrinthSpawnRules.inFrontView(0, 0, 0, 1, 24, 0));       // beside
        assertFalse(LabyrinthSpawnRules.inFrontView(0, 0, 0, 1, 0, -30));      // behind
        assertFalse(LabyrinthSpawnRules.inFrontView(0, 0, 0, 0, 0, 30));       // looking straight up/down: no cone
    }

    @Test
    void standableNeedsFloorAndTwoBlocksOfHeadroom() {
        assertTrue(LabyrinthSpawnRules.standable(true, true, true));
        assertFalse(LabyrinthSpawnRules.standable(false, true, true));
        assertFalse(LabyrinthSpawnRules.standable(true, false, true));
        assertFalse(LabyrinthSpawnRules.standable(true, true, false));
    }

    @Test
    void atMostFourAroundOnePointAndTopUpBelowEight() {
        assertEquals(3, LabyrinthSpawnRules.groupRoom(3, 0));
        assertEquals(2, LabyrinthSpawnRules.groupRoom(4, 2));
        assertEquals(0, LabyrinthSpawnRules.groupRoom(2, 4));
        assertEquals(0, LabyrinthSpawnRules.groupRoom(5, 6));
        assertTrue(LabyrinthSpawnRules.needsTopUp(7));
        assertFalse(LabyrinthSpawnRules.needsTopUp(8));
        assertEquals(300, LabyrinthSpawnRules.INTERVAL_TICKS);
        assertEquals(0.20F, LabyrinthSpawnRules.UNSTABLE_CHANCE);
    }

    @Test
    void shadowPotAssetsExist() {
        for (String rel : List.of("assets/mcslime/blockstates/shadow_pot.json", "assets/mcslime/models/block/shadow_pot.json",
                "assets/mcslime/items/shadow_pot.json", "assets/mcslime/textures/block/shadow_pot.png")) {
            assertTrue(Files.exists(root().resolve("src/main/resources/" + rel)), rel);
        }
    }
}
