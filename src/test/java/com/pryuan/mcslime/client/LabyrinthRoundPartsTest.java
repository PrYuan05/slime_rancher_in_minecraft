package com.pryuan.mcslime.client;

import com.pryuan.mcslime.block.LabyrinthBridgeArchBlock;
import com.pryuan.mcslime.block.LabyrinthRoundLiningBlock;
import com.pryuan.mcslime.block.LabyrinthRoundPaneBlock;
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
            "portal_switch", "labyrinth_round_pane");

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

    /** And for the edges of the round windows: up to three models a part, stone, glass and rim, or one (none) that says it draws nothing: it is there to stand on, under a round roof. */
    @Test
    void everyPartOfTheRoundPaneIsDrawn() throws IOException {
        try (var list = Files.list(assets().resolve("models/block/labyrinth_round_pane"))) {
            assertEquals(LabyrinthRoundPaneBlock.PARTS, list.map(f -> f.getFileName().toString().split("_")[0]).filter(n -> !n.equals("ring")).distinct().count());
        }
    }

    /**
     * Some parts draw a brass ring's cell as well. The rings' models may hold pieces with a tint number, for BrassRingModels to choose from; drawn here
     * they would all show. If this fails, run scripts/sr2/dream_garden_entrance_70.py: it writes copies without them.
     */
    @Test
    void theRoundPaneDrawsNoSparePieces() throws IOException {
        List<String> bad = new java.util.ArrayList<>();
        var models = java.util.regex.Pattern.compile("mcslime:(block/[^\"]*ring_d[^\"]*)").matcher(Files.readString(assets().resolve("blockstates/labyrinth_round_pane.json")));
        while (models.find()) if (Files.readString(assets().resolve("models/" + models.group(1) + ".json")).contains("tintindex")) bad.add(models.group(1));
        assertEquals(List.of(), bad);
    }

    /** Its stone, glass and rim are models of their own, drawn in one place: no two of their faces may lie in one plane. */
    @Test
    void theRoundPaneDoesNotFlicker() throws IOException {
        List<String> bad = new java.util.ArrayList<>();
        for (int part = 0; part < LabyrinthRoundPaneBlock.PARTS; part++) {
            int n = part;
            bad.addAll(CoplanarFacesTest.find(java.util.stream.Stream.of("stone", "glass", "rim").map(f -> "block/labyrinth_round_pane/" + n + "_" + f)
                    .filter(f -> Files.exists(assets().resolve("models/" + f + ".json"))).toArray(String[]::new)));
        }
        assertEquals(List.of(), bad);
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
