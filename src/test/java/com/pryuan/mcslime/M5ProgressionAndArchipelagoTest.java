package com.pryuan.mcslime;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.client.color.RainbowGrassColor;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.mechanic.safety.SafeAnchorAttachment;
import com.pryuan.mcslime.mechanic.safety.SlimeSeaHandler;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Milestone 1-2 unit tests covering progression state machine, Codec persistence,
 * archipelago topology, Slime Sea inventory rules, and 2D rainbow grass continuity.
 */
class M5ProgressionAndArchipelagoTest {

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void progressionFlagsAndAnchorsDeduplicateAndPersistViaCodec() {
        ProgressionSavedData data = new ProgressionSavedData();
        assertTrue(data.unlockFlag("link:rf_pink_geyser"));
        assertFalse(data.unlockFlag("link:rf_pink_geyser"), "Unlocking the same flag twice should return false");
        assertTrue(data.isFlagUnlocked("link:rf_pink_geyser"));
        assertFalse(data.isFlagUnlocked("link:non_existent"));

        GlobalPos anchor = GlobalPos.of(Level.OVERWORLD, new BlockPos(-1792, 82, -704));
        assertTrue(data.recordAnchor("portal:labyrinth_lava_overworld", anchor));
        assertFalse(data.recordAnchor("portal:labyrinth_lava_overworld", anchor), "Identical anchor should deduplicate");
        assertEquals(anchor, data.getAnchor("portal:labyrinth_lava_overworld").orElseThrow());

        data.setDisruptionState(true, Identifier.parse("mcslime:labyrinth_waterworks"), 4800);
        data.setLastZoneId(Identifier.parse("mcslime:labyrinth_lava_depths"));
        data.setLabyrinthStabilized(true);
        data.setManualReplayDisruption(true);
        data.setPurificationState(false, 18);

        Codec<ProgressionSavedData> codec = ProgressionSavedData.CODEC;
        Tag encoded = codec.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        ProgressionSavedData decoded = codec.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertTrue(decoded.isFlagUnlocked("link:rf_pink_geyser"));
        assertEquals(anchor, decoded.getAnchor("portal:labyrinth_lava_overworld").orElseThrow());
        assertTrue(decoded.isDisruptionActive());
        assertEquals(Identifier.parse("mcslime:labyrinth_waterworks"), decoded.getActiveZoneId());
        assertEquals(Identifier.parse("mcslime:labyrinth_lava_depths"), decoded.getLastZoneId());
        assertEquals(4800, decoded.getStateTimerTicks());
        assertTrue(decoded.isLabyrinthStabilized());
        assertTrue(decoded.isManualReplayDisruption());
        assertFalse(decoded.isPurificationActive());
        assertEquals(18, decoded.getPurificationClears());
    }

    @Test
    void multiStatueGateRequiresAllThreePartsToUnlock() {
        ProgressionSavedData data = new ProgressionSavedData();
        Set<String> required = Set.of("boom", "tabby", "batty");

        assertFalse(data.submitGateCondition("gate:ev_waterfall_vault", "boom", required));
        assertFalse(data.isFlagUnlocked("gate:ev_waterfall_vault"));

        assertFalse(data.submitGateCondition("gate:ev_waterfall_vault", "tabby", required));
        assertFalse(data.isFlagUnlocked("gate:ev_waterfall_vault"));

        assertTrue(data.submitGateCondition("gate:ev_waterfall_vault", "batty", required));
        assertTrue(data.isFlagUnlocked("gate:ev_waterfall_vault"));
        assertEquals(Set.of("boom", "tabby", "batty"), data.getGateParts("gate:ev_waterfall_vault"));
    }

    @Test
    void saberGordoRequiresFiftyFoodsToBurst() {
        assertEquals(50, GordoSlimeEntity.goalFor(SlimeSpecies.SABER));
    }

    @Test
    void archipelagoTopologyMapsAllElevenAnchorsStraitsAndOuterModes() {
        assertEquals(7, RainbowIslandBiomes.OVERWORLD_ARCHIPELAGO.size());
        assertEquals(6, RainbowIslandBiomes.LABYRINTH_SUBZONES.size());
        assertEquals(13, RainbowIslandBiomes.ALL_13.size());
        assertNotNull(McSlimeConfig.OUTSIDE_ARCHIPELAGO_MODE);
        assertNotNull(McSlimeConfig.SLIME_SEA_PENALTY_ENABLED);

        // Central Conservatory plateau must be flat Y=72
        assertEquals(RainbowIslandBiomes.RAINBOW_FIELDS, ArchipelagoTopology.biomeAt(8, 8, false).orElseThrow());
        assertEquals(72, ArchipelagoTopology.targetSurfaceY(0, 0, false).orElseThrow());
        assertEquals(72, ArchipelagoTopology.targetSurfaceY(30, -30, false).orElseThrow());

        // Remaining Rainbow Fields anchors
        assertEquals(RainbowIslandBiomes.RAINBOW_FIELDS, ArchipelagoTopology.biomeAt(-216, -184, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.RAINBOW_FIELDS, ArchipelagoTopology.biomeAt(232, 232, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.RAINBOW_FIELDS, ArchipelagoTopology.biomeAt(-248, 264, false).orElseThrow());
        assertTrue(ArchipelagoTopology.targetSurfaceY(-248, 264, false).orElseThrow() >= 66);

        // Inner sea strait isolating center from outer islands
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(0, 500, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(500, 0, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(-500, 0, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(0, -500, false).orElseThrow());
        assertTrue(ArchipelagoTopology.targetSurfaceY(500, 0, false).orElseThrow() <= 55);

        // Ember Valley twin zones
        assertEquals(RainbowIslandBiomes.EMBER_VALLEY_BASIN, ArchipelagoTopology.biomeAt(-728, -376, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.EMBER_VALLEY_BASIN, ArchipelagoTopology.biomeAt(-1016, -1208, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.EMBER_VALLEY_VOLCANO, ArchipelagoTopology.biomeAt(-1304, -824, false).orElseThrow());
        assertEquals(RainbowIslandBiomes.EMBER_VALLEY_VOLCANO, ArchipelagoTopology.biomeAt(-1784, -696, false).orElseThrow());

        // Starlight Strand twin zones (including southern r=2206 rift)
        assertEquals(RainbowIslandBiomes.STARLIGHT_STRAND_BLUE, ArchipelagoTopology.biomeAt(936, 872, false).orElseThrow());
        // the seam ends in the Labyrinth's gate: all blue west of it, all pink east of it, the walk between them
        for (int d = 30; d <= 90; d += 20) {   // the seam is at x 1497 on this line
            assertEquals(RainbowIslandBiomes.STARLIGHT_STRAND_BLUE, ArchipelagoTopology.biomeAt(1497 - 2 * d, 1500, false).orElseThrow());
            assertEquals(RainbowIslandBiomes.STARLIGHT_STRAND_PINK, ArchipelagoTopology.biomeAt(1497 + d, 1500, false).orElseThrow());
        }
        assertTrue(ArchipelagoTopology.targetSurfaceY(1544, 1576, false).orElseThrow() >= 68);

        // Powderfall Bluffs isolated north island (with channel separating from Ember Valley)
        assertEquals(RainbowIslandBiomes.POWDERFALL_BLUFFS, ArchipelagoTopology.biomeAt(8, -1720, false).orElseThrow());
        assertTrue(ArchipelagoTopology.targetSurfaceY(8, -1720, false).orElseThrow() >= 90);
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(-600, -1400, false).orElseThrow());

        // Outer buffer and r > 2400 delegation
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(2350, 0, false).orElseThrow());
        assertTrue(ArchipelagoTopology.biomeAt(3000, 0, false).isEmpty());
        assertTrue(ArchipelagoTopology.targetSurfaceY(3000, 0, false).isEmpty());
        assertEquals(RainbowIslandBiomes.SLIME_SEA, ArchipelagoTopology.biomeAt(3000, 0, true).orElseThrow());
        assertTrue(ArchipelagoTopology.targetSurfaceY(3000, 0, true).orElseThrow() <= 55);
    }

    @Test
    void slimeSeaHandlerClearsOnlyUnlockedCargoSlotsAndRoundTripsSafeAnchor() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        vac.setTankLevel(2);
        vac.setHasJetpack(true);

        List<SlimeSeaHandler.CargoSlotView> hotbar = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            hotbar.add(new SlimeSeaHandler.CargoSlotView(true, false, 0));
        }
        hotbar.set(0, new SlimeSeaHandler.CargoSlotView(false, true, 1));   // Vacpack
        hotbar.set(1, new SlimeSeaHandler.CargoSlotView(false, true, 1));   // Emerald Pouch
        hotbar.set(4, new SlimeSeaHandler.CargoSlotView(false, false, 12)); // Regular hotbar slot 5
        hotbar.set(5, new SlimeSeaHandler.CargoSlotView(false, false, 8));  // Cargo slot 6
        hotbar.set(6, new SlimeSeaHandler.CargoSlotView(false, false, 5));  // Cargo slot 7

        assertTrue(SlimeSeaHandler.indicesToClearForSlimeSea(vac, hotbar, false).isEmpty());
        assertEquals(List.of(5, 6), SlimeSeaHandler.indicesToClearForSlimeSea(vac, hotbar, true));

        // Extra Tank Lv.2 expands dynamic vac slots down to index 3..8, still preserving protected tools
        vac.setExtraTankLevel(2);
        hotbar.set(3, new SlimeSeaHandler.CargoSlotView(false, true, 1));   // Ranch Zoning Tool
        assertEquals(List.of(4, 5, 6), SlimeSeaHandler.indicesToClearForSlimeSea(vac, hotbar, true));

        SafeAnchorAttachment anchor = new SafeAnchorAttachment();
        anchor.setOverworldAnchor(new Vec3(10.5, 72.0, -4.5));
        anchor.setLabyrinthAnchor(new Vec3(-200.5, 80.0, 15.5));
        Tag tag = SafeAnchorAttachment.CODEC.codec().encodeStart(NbtOps.INSTANCE, anchor).getOrThrow();
        SafeAnchorAttachment decoded = SafeAnchorAttachment.CODEC.codec().parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(anchor.getOverworldAnchor(), decoded.getOverworldAnchor());
        assertEquals(anchor.getLabyrinthAnchor(), decoded.getLabyrinthAnchor());
    }

    @Test
    void rainbowGrassColorBlendsSmoothlyAndProducesOpaqueRgbAcross2DNoise() {
        int minStep = Integer.MAX_VALUE;
        int maxStep = 0;
        java.util.Set<Integer> distinct = new java.util.HashSet<>();
        for (int z = -128; z <= 128; z += 4) {
            for (int x = -128; x <= 128; x += 4) {
                int argb = RainbowGrassColor.sampleColor(x, z);
                assertEquals(0xFF, (argb >>> 24) & 0xFF, "Grass tint must be fully opaque ARGB");
                distinct.add(argb);
                int nextX = RainbowGrassColor.sampleColor(x + 1, z);
                int dr = Math.abs(((argb >> 16) & 0xFF) - ((nextX >> 16) & 0xFF));
                int dg = Math.abs(((argb >> 8) & 0xFF) - ((nextX >> 8) & 0xFF));
                int db = Math.abs((argb & 0xFF) - (nextX & 0xFF));
                int step = Math.max(dr, Math.max(dg, db));
                minStep = Math.min(minStep, step);
                maxStep = Math.max(maxStep, step);
            }
        }
        assertTrue(distinct.size() >= 120, "Rainbow grass should vary smoothly across 2D coordinates");
        assertTrue(maxStep <= 24, "Adjacent block color transition must be continuous, max delta=" + maxStep);
    }

    @Test
    void rainbowGrassSeaCoversSixtyFiveToSeventyFivePercentInSoftWaves() {
        int washed = 0, n = 0, maxStep = 0;
        for (int z = -400; z <= 400; z += 2) {
            for (int x = -400; x <= 400; x += 2) {
                n++;
                if (RainbowGrassColor.washWeight(x, z) > 0.5) washed++;
                int a = RainbowGrassColor.sampleColor(x, z), b = RainbowGrassColor.sampleColor(x + 1, z), c = RainbowGrassColor.sampleColor(x, z + 1);
                for (int o : new int[]{b, c}) {
                    for (int sh = 0; sh <= 16; sh += 8) maxStep = Math.max(maxStep, Math.abs(((a >> sh) & 0xFF) - ((o >> sh) & 0xFF)));
                }
            }
        }
        double cover = washed / (double) n;
        assertTrue(cover >= 0.65 && cover <= 0.75, "rainbow grass covers " + cover + " of the ground, outside 65-75 %");
        assertTrue(maxStep <= 13, "neighbouring grass differs by " + maxStep + " in a channel: the waves should be soft");
    }

    @Test
    void allThirteenBiomeJsonsExistUseHexColorsAndCleanLegacyFiles() throws java.io.IOException {
        java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();
        while (root != null && !java.nio.file.Files.exists(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root, "Could not locate project root containing src/main/resources");
        java.nio.file.Path biomeDir = root.resolve("src/main/resources/data/mcslime/worldgen/biome");
        assertFalse(java.nio.file.Files.exists(biomeDir.resolve("ember_valley.json")));
        assertFalse(java.nio.file.Files.exists(biomeDir.resolve("starlight_strand.json")));
        for (var key : RainbowIslandBiomes.ALL_13) {
            java.nio.file.Path bf = biomeDir.resolve(key.identifier().getPath() + ".json");
            assertTrue(java.nio.file.Files.exists(bf), "Missing biome JSON: " + bf);
            var obj = com.google.gson.JsonParser.parseString(
                    java.nio.file.Files.readString(bf, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var attrs = obj.getAsJsonObject("attributes");
            var fx = obj.getAsJsonObject("effects");
            for (String k : new String[]{"minecraft:visual/sky_color", "minecraft:visual/fog_color", "minecraft:visual/water_fog_color"}) {
                String v = attrs.get(k).getAsString();
                assertTrue(v.matches("^#[0-9A-Fa-f]{6}$"), key.identifier() + " attribute " + k + " must be #RRGGBB, got " + v);
            }
            for (String k : new String[]{"water_color", "grass_color", "foliage_color"}) {
                String v = fx.get(k).getAsString();
                assertTrue(v.matches("^#[0-9A-Fa-f]{6}$"), key.identifier() + " effect " + k + " must be #RRGGBB, got " + v);
            }
        }
    }

    @Test
    void uniqueRegionPlacementMatchesOnlyAnchorChunkAndMapNodeTrackerGuidesToNearestLocked() {
        var placement = new com.pryuan.mcslime.world.structure.UniqueRegionPlacement(-64, -76, 84);
        assertTrue(placement.isStructureChunk(null, -64, -76));
        assertFalse(placement.isStructureChunk(null, -64, -75));
        assertFalse(placement.isStructureChunk(null, 0, 0));
        assertEquals(new net.minecraft.core.BlockPos(-1016, 84, -1208), placement.locateBlockPos());

        var next = com.pryuan.mcslime.progression.MapNodeTracker.findNearestLockedObjective(
                new net.minecraft.core.BlockPos(0, 72, 0), java.util.Set.of()).orElseThrow();
        assertEquals("link:rf_pink_geyser", next.flagId());
        assertEquals(new net.minecraft.core.BlockPos(-11, 73, -59), next.targetPos());
        assertEquals("E", com.pryuan.mcslime.progression.MapNodeTracker.compassDirection(
                new net.minecraft.core.BlockPos(0, 72, 0), new net.minecraft.core.BlockPos(100, 72, 0)));
        assertTrue(com.pryuan.mcslime.world.SunSapHandler.isDaytime(6000L));
        assertFalse(com.pryuan.mcslime.world.SunSapHandler.isDaytime(18000L));
    }

    @Test
    void everyStoryStructureNbtExistsWithAirCarving() throws Exception {
        // 14 story structures: the Conservatory hub is gone (players build their own facilities)
        assertEquals(24, com.pryuan.mcslime.datagen.StoryStructureBuilder.OVERWORLD_STORY_IDS.length);
        assertFalse(java.util.Arrays.asList(com.pryuan.mcslime.datagen.StoryStructureBuilder.OVERWORLD_STORY_IDS).contains("conservatory_hub"));
        java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();
        while (root != null && !java.nio.file.Files.exists(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        java.nio.file.Path storyDir = root.resolve("src/generated/resources/data/mcslime/structure/story");
        for (String id : com.pryuan.mcslime.datagen.StoryStructureBuilder.OVERWORLD_STORY_IDS) {
            java.nio.file.Path nbtFile = storyDir.resolve(id + ".nbt");
            assertTrue(java.nio.file.Files.exists(nbtFile), "Missing generated story NBT: " + nbtFile);
            try (var in = java.nio.file.Files.newInputStream(nbtFile)) {
                var tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                var palette = tag.getListOrEmpty("palette");
                boolean hasAir = false;
                for (int i = 0; i < palette.size(); i++) {
                    // 26.3 palette entries key the block as "id" (older templates used "Name")
                    var entry = palette.getCompoundOrEmpty(i);
                    String block = entry.getStringOr("id", entry.getStringOr("Name", ""));
                    if ("minecraft:air".equals(block) || "minecraft:cave_air".equals(block)) {
                        hasAir = true;
                        break;
                    }
                }
                assertTrue(hasAir, "Story structure " + id + " must include explicit minecraft:air carving");
            }
        }
        assertFalse(java.nio.file.Files.exists(storyDir.resolve("conservatory_hub.nbt")), "The Conservatory hub template must be gone");
    }

    @Test
    void labyrinthGatePadsFallBackToTheZoneArrivalSpots() throws Exception {
        // the two overworld gates' pads: their fallback target is where LabyrinthDimension lands the player,
        // not the old hand-copied (-288,72,8) / (8,80,288), the first of which lies in the Dream zone, the second 160 blocks from the Waterworks arrival
        java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();
        while (root != null && !java.nio.file.Files.exists(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        java.nio.file.Path storyDir = root.resolve("src/generated/resources/data/mcslime/structure/story");
        String[][] gates = {
                {"ev_labyrinth_gate_v2", "portal:labyrinth_lava_overworld"},
                {"ss_labyrinth_rift_v2", "portal:labyrinth_water_overworld"}};
        net.minecraft.core.BlockPos[] entries = {
                com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS,
                com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS};
        for (int g = 0; g < gates.length; g++) {
            int pads = 0;
            try (var in = java.nio.file.Files.newInputStream(storyDir.resolve(gates[g][0] + ".nbt"))) {
                var tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                var blocks = tag.getListOrEmpty("blocks");
                for (int i = 0; i < blocks.size(); i++) {
                    var be = blocks.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt");
                    if (!gates[g][1].equals(be.getStringOr("LinkId", ""))) continue;
                    pads++;
                    assertEquals(entries[g], new net.minecraft.core.BlockPos(be.getIntOr("TargetX", 0), be.getIntOr("TargetY", 0),
                            be.getIntOr("TargetZ", 0)), gates[g][0] + " pad fallback");
                }
            }
            assertTrue(pads > 0, gates[g][0] + " has no " + gates[g][1] + " pad");
        }
    }
}
