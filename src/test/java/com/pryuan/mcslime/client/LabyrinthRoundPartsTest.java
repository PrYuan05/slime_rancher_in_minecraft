package com.pryuan.mcslime.client;

import com.pryuan.mcslime.block.LabyrinthBridgeArchBlock;
import com.pryuan.mcslime.block.LabyrinthRoundLiningBlock;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The labyrinth's round parts built by scripts/sr2 (pillars, geyser, bridge arches). */
class LabyrinthRoundPartsTest {
    private static final List<String> OURS = List.of("labyrinth_pillar_tapered", "labyrinth_pillar_ringed", "labyrinth_pillar_tapered_small", "labyrinth_pillar_ringed_small",
            "labyrinth_geyser", "labyrinth_bridge_arch", "labyrinth_geyser_small", "labyrinth_round_lining", "labyrinth_waterworks_lining",
            "portal_switch");

    private static Path assets() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur.resolve("src/main/resources/assets/mcslime");
        throw new IllegalStateException("project folder not found");
    }

    /**
     * Minecraft 26.3 does not read an element's "shade" any more: a model relying on it is lit by the game on top of its
     * painted light, and its joints come out as dotted lines. "shade_direction_override" is the key that works.
     */
    @Test
    void noModelReliesOnTheUnreadShadeKey() throws IOException {
        List<String> old = new ArrayList<>();
        for (String name : OURS) {
            Path dir = assets().resolve("models/block/" + name);
            assertTrue(Files.isDirectory(dir), "no models in " + dir);
            try (var walk = Files.walk(dir)) {
                for (Path f : walk.filter(q -> q.toString().endsWith(".json")).toList())
                    if (Files.readString(f).contains("\"shade\"")) old.add(name + "/" + f.getFileName());
            }
        }
        assertTrue(old.isEmpty(), "\"shade\" is not read in 26.3, use \"shade_direction_override\": " + old);
    }

    /** The generator numbers the pieces anew on each run; the block must have exactly as many. */
    @Test
    void theBridgeArchHasAsManyPartsAsModels() throws IOException {
        try (var list = Files.list(assets().resolve("models/block/labyrinth_bridge_arch"))) {
            assertEquals(LabyrinthBridgeArchBlock.PARTS, list.filter(f -> !f.toString().endsWith("_turned.json")).count());
        }
    }

    /** The same for the round tubes and vaults; the lamp in the tube's side is a model of its own. */
    @Test
    void theRoundLiningHasAsManyPartsAsModels() throws IOException {
        try (var list = Files.list(assets().resolve("models/block/labyrinth_round_lining"))) {
            assertEquals(LabyrinthRoundLiningBlock.PARTS, list.filter(f -> !f.endsWith("lamp.json")).count());
        }
    }

    /** Ours in the project folder, the game's own ("minecraft:block/pink_stained_glass") in Minecraft's jar, where there is one. */
    private static boolean hasTexture(String name) {
        if (name.startsWith("minecraft:")) {
            var jar = CoplanarFacesTest.jar();
            return jar == null || jar.getEntry("assets/minecraft/textures/" + name.substring(10) + ".png") != null;
        }
        return Files.exists(assets().resolve("textures/" + name.replace("mcslime:", "") + ".png"));
    }

    /** The trims' models stand in their blockstate file, one for each part; the game refuses an element without a face. */
    @Test
    void everyTrimHasAModelAndEveryElementAFace() throws IOException {
        var root = com.google.gson.JsonParser.parseString(Files.readString(assets().resolve("blockstates/labyrinth_copper_trim.json"))).getAsJsonObject();
        var parts = root.getAsJsonArray("parts");
        assertEquals(com.pryuan.mcslime.block.LabyrinthCopperTrimBlock.PARTS, parts.size());
        List<Integer> empty = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++)
            for (var e : com.google.gson.JsonParser.parseString(parts.get(i).getAsString()).getAsJsonArray())
                if (e.getAsJsonObject().getAsJsonObject("faces").isEmpty()) empty.add(i);
        assertTrue(empty.isEmpty(), "parts with an element without a face: " + empty);
        for (var t : root.getAsJsonObject("textures").entrySet())
            assertTrue(hasTexture(t.getValue().getAsString()), "no texture " + t);
    }
}
