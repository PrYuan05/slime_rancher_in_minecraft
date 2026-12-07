package com.pryuan.mcslime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated resource & packaging integrity tests:
 * - en_us / zh_tw 100% translation key parity
 * - sounds.json -> .ogg 100% file existence
 * - Production src/main/java excludes dev-only StageCaptureHelper
 * - DataGen Treasure Pod loot tables exist and parse cleanly
 */
class AssetIntegrityTest {
    private static final Path PROJECT_ROOT = findProjectRoot();
    private static final Path RESOURCES = PROJECT_ROOT.resolve("src/main/resources");
    private static final Path GENERATED = PROJECT_ROOT.resolve("src/generated/resources");

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void enUsAndZhTwHaveExactKeyParity() throws IOException {
        JsonObject en = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/mcslime/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/mcslime/lang/zh_tw.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        Set<String> enKeys = en.keySet();
        Set<String> zhKeys = zh.keySet();

        Set<String> missingInZh = new HashSet<>(enKeys);
        missingInZh.removeAll(zhKeys);
        Set<String> missingInEn = new HashSet<>(zhKeys);
        missingInEn.removeAll(enKeys);

        assertTrue(missingInZh.isEmpty(), "Keys missing in zh_tw.json: " + missingInZh);
        assertTrue(missingInEn.isEmpty(), "Keys missing in en_us.json: " + missingInEn);
        assertTrue(enKeys.size() >= 1250, "Expected full translation table (>=1250 keys)");
    }

    @Test
    void allSoundsJsonEntriesResolveToExistingOggFiles() throws IOException {
        JsonObject soundsJson = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/mcslime/sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(soundsJson.size() >= 200, "Expected at least 200 sound events in sounds.json");

        int checkedOggs = 0;
        for (String eventKey : soundsJson.keySet()) {
            JsonObject def = soundsJson.getAsJsonObject(eventKey);
            JsonArray sounds = def.getAsJsonArray("sounds");
            assertNotNull(sounds, "Sound event missing 'sounds' array: " + eventKey);
            assertFalse(sounds.isEmpty(), "Sound event has empty 'sounds' array: " + eventKey);
            for (JsonElement elem : sounds) {
                String name = elem.isJsonPrimitive() ? elem.getAsString() : elem.getAsJsonObject().get("name").getAsString();
                if (!name.startsWith("mcslime:")) continue;
                String rel = name.substring("mcslime:".length());
                Path ogg = RESOURCES.resolve("assets/mcslime/sounds/" + rel + ".ogg");
                assertTrue(Files.exists(ogg), "Missing .ogg file for sound event '" + eventKey + "': " + ogg);
                checkedOggs++;
            }
        }
        assertTrue(checkedOggs >= 200, "Expected at least 200 verified mcslime .ogg entries");
    }

    @Test
    void productionSourceExcludesStageCaptureHelper() {
        Path mainCapture = PROJECT_ROOT.resolve("src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java");
        Path devCapture = PROJECT_ROOT.resolve("src/devClient/java/com/pryuan/mcslime/client/StageCaptureHelper.java");
        assertFalse(Files.exists(mainCapture), "StageCaptureHelper must not live in src/main/java");
        assertTrue(Files.exists(devCapture), "StageCaptureHelper should live in src/devClient/java");
    }

    @Test
    void dataGeneratedTreasurePodLootTablesExistAndAreValid() throws IOException {
        for (String tier : new String[]{"green", "blue", "purple"}) {
            Path lootFile = GENERATED.resolve("data/mcslime/loot_table/chests/treasure_pod_" + tier + ".json");
            assertTrue(Files.exists(lootFile), "Missing DataGen loot table: " + lootFile);
            JsonObject obj = JsonParser.parseString(Files.readString(lootFile, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(obj.has("pools"), "Loot table missing pools: " + lootFile);
            assertEquals(2, obj.getAsJsonArray("pools").size(), "Expected plort pool + toy pool in " + tier);
        }
    }

    @Test
    void knockOutMessageKeyExistsInBothLanguages() throws IOException {
        JsonObject en = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/mcslime/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/mcslime/lang/zh_tw.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(en.has("message.mcslime.knocked_out"));
        assertTrue(zh.has("message.mcslime.knocked_out"));
    }
}
