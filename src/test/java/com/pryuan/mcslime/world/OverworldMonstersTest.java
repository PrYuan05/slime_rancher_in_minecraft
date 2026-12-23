package com.pryuan.mcslime.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The vanilla monsters of the four overworld zones: none may go missing (user, 2026-12-23), each zone has its own mix. */
class OverworldMonstersTest {
    private static final Set<String> PLAINS = Set.of("spider", "zombie", "zombie_villager", "skeleton", "creeper", "slime", "enderman", "witch");
    /** What each biome had before the plan: these must all still be there. */
    private static final Map<String, Set<String>> KEPT = Map.of(
            "rainbow_fields", PLAINS, "starlight_strand_pink", PLAINS, "starlight_strand_blue", PLAINS,
            "ember_valley_basin", Set.of("skeleton"), "ember_valley_volcano", Set.of("skeleton"), "powderfall_bluffs", Set.of("stray"));
    private static final Map<String, Set<String>> ADDED = Map.of(
            "rainbow_fields", Set.of(), "starlight_strand_pink", Set.of("bogged"), "starlight_strand_blue", Set.of("bogged"),
            "ember_valley_basin", Set.of("husk", "spider", "creeper"), "ember_valley_volcano", Set.of("husk", "magma_cube"),
            "powderfall_bluffs", Set.of("skeleton", "spider"));

    @Test
    void everyZoneKeepsItsMonstersAndGetsItsOwn() throws Exception {
        for (String biome : KEPT.keySet()) {
            Set<String> want = new TreeSet<>(KEPT.get(biome));
            want.addAll(ADDED.get(biome));
            Set<String> have = new TreeSet<>();
            for (JsonElement e : monsters(biome)) {
                JsonObject o = e.getAsJsonObject();
                assertTrue(have.add(o.get("type").getAsString().replace("minecraft:", "")), biome + " lists a monster twice: " + o);
                assertTrue(o.get("weight").getAsInt() > 0, biome + ": " + o);
            }
            assertEquals(want, have, biome);
        }
    }

    @Test
    void creepersComeAloneInTheStarterZone() throws Exception {
        for (JsonElement e : monsters("rainbow_fields")) {
            JsonObject o = e.getAsJsonObject();
            if (o.get("type").getAsString().equals("minecraft:creeper")) assertEquals(1, o.get("count").getAsInt());
        }
    }

    @Test
    void spawnPlateauOnlyStopsMonstersSpawningByThemselves() {
        assertTrue(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.NATURAL, 0, 0));
        assertTrue(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.CHUNK_GENERATION, -30, 38));
        assertFalse(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.NATURAL, 52, 0), "outside the plateau");
        assertFalse(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.NATURAL, 40, 40), "outside the plateau");
        assertFalse(OverworldMonsterRules.inSafeZone(MobCategory.CREATURE, EntitySpawnReason.NATURAL, 0, 0), "slimes and animals still spawn");
        for (EntitySpawnReason r : EntitySpawnReason.values()) {
            boolean natural = r == EntitySpawnReason.NATURAL || r == EntitySpawnReason.CHUNK_GENERATION;
            assertEquals(natural, OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, r, 0, 0), r.toString());
        }
    }

    /** Largos turning Tarr (CONVERSION) and Tarrs splitting (REINFORCEMENT) must still work on the plateau. */
    @Test
    void tarrsStillFormOnTheSpawnPlateau() {
        assertFalse(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.CONVERSION, 0, 0));
        assertFalse(OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.REINFORCEMENT, 0, 0));
    }

    private static Iterable<JsonElement> monsters(String biome) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        assertNotNull(root);
        return JsonParser.parseString(Files.readString(root.resolve("src/main/resources/data/mcslime/worldgen/biome/" + biome + ".json")))
                .getAsJsonObject().getAsJsonObject("attributes").getAsJsonObject("minecraft:gameplay/natural_mob_spawns")
                .getAsJsonObject("argument").getAsJsonObject("spawns_by_category").getAsJsonArray("monster");
    }
}
