package com.pryuan.mcslime;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.client.dimension.LabyrinthAtmosphereState;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.world.labyrinth.LabyrinthBiomeSource;
import com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Milestone 3 unit tests: Grey Labyrinth 6-subzone biome partitioning, dimension JSON schemas,
 * and 3-layer Smoothstep atmosphere/fog math.
 */
class M6LabyrinthDimensionTest {

    private static Path projectRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        return root;
    }

    @Test
    void sixLabyrinthSubzonesAreMutuallyExclusiveAndCoverAllHubs() {
        // Grey Labyrinth L1 layout: Sky centre, Prismacore north, Lava east, Waterworks south,
        // Dream west, Terrarium north-east (chunk centres = cx*16+8, cz*16+8).
        assertEquals(RainbowIslandBiomes.LABYRINTH_PRISMACORE, LabyrinthBiomeSource.subzoneAtChunk(0, -14, 60));
        assertEquals(RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY, LabyrinthBiomeSource.subzoneAtChunk(0, 1, 80));
        assertEquals(RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS, LabyrinthBiomeSource.subzoneAtChunk(18, 2, 61));
        assertEquals(RainbowIslandBiomes.LABYRINTH_WATERWORKS, LabyrinthBiomeSource.subzoneAtChunk(-9, 16, 75));
        assertEquals(RainbowIslandBiomes.LABYRINTH_DREAM_LAND, LabyrinthBiomeSource.subzoneAtChunk(-16, 0, 92));
        assertEquals(RainbowIslandBiomes.LABYRINTH_TERRARIUM, LabyrinthBiomeSource.subzoneAtChunk(13, -12, 86));

        // Dual entry halls (zone extensions) and Prisma Core always have a deck altitude
        assertEquals(61, LabyrinthChunkGenerator.deckYForChunk(18, 15));
        assertEquals(75, LabyrinthChunkGenerator.deckYForChunk(-9, 28));
        assertEquals(59, LabyrinthChunkGenerator.deckYForChunk(0, -14));
    }

    @Test
    void dimensionAndDimensionTypeJsonsMatchMc263Schema() throws Exception {
        Path data = projectRoot().resolve("src/main/resources/data/mcslime");
        Path dimType = data.resolve("dimension_type/grey_labyrinth.json");
        Path dim = data.resolve("dimension/grey_labyrinth.json");
        assertTrue(Files.exists(dimType));
        assertTrue(Files.exists(dim));

        JsonObject dt = JsonParser.parseString(Files.readString(dimType, StandardCharsets.UTF_8)).getAsJsonObject();
        assertFalse(dt.get("has_skylight").getAsBoolean());
        assertFalse(dt.get("has_ceiling").getAsBoolean());
        // a sky pass runs so the custom skybox can draw the Impossible Sky's dome; it draws nothing in the other zones
        assertEquals("overworld", dt.get("skybox").getAsString());
        assertEquals("mcslime:grey_labyrinth", dt.getAsJsonObject("attributes").get("neoforge:custom_skybox").getAsString());
        assertEquals(0, dt.get("min_y").getAsInt());
        assertEquals(256, dt.get("height").getAsInt());

        JsonObject d = JsonParser.parseString(Files.readString(dim, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("mcslime:grey_labyrinth", d.get("type").getAsString());
        assertEquals("mcslime:labyrinth", d.getAsJsonObject("generator").get("type").getAsString());
    }

    @Test
    void atmosphereThreeLayerFogAndCloudSeaCompressionMatchSpec() {
        LabyrinthAtmosphereState.reset();
        assertEquals(0.0F, LabyrinthAtmosphereState.smoothBlend(), 1e-5F);

        // Ramp up over 60 ticks (3 seconds)
        LabyrinthAtmosphereState.applySync(true, RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier(), 4800);
        for (int i = 0; i < 30; i++) LabyrinthAtmosphereState.clientTick();
        assertEquals(0.5F, LabyrinthAtmosphereState.smoothBlend(), 0.02F);
        for (int i = 0; i < 30; i++) LabyrinthAtmosphereState.clientTick();
        assertEquals(1.0F, LabyrinthAtmosphereState.smoothBlend(), 1e-4F);

        // Normal fog distances vs disruption vs cloud dive (Y=28 -> near=2, far=22)
        float[] normal = LabyrinthAtmosphereState.computeFogDistances(160.0F, 80.0D, 0.0F);
        assertEquals(40.0F, normal[0], 0.1F);
        assertEquals(152.0F, normal[1], 0.1F);

        float[] disrupted = LabyrinthAtmosphereState.computeFogDistances(160.0F, 80.0D, 1.0F);
        assertEquals(19.2F, disrupted[0], 0.1F);
        assertEquals(115.2F, disrupted[1], 0.1F);

        float[] cloudDive = LabyrinthAtmosphereState.computeFogDistances(160.0F, 28.0D, 1.0F);
        assertEquals(2.0F, cloudDive[0], 0.05F);
        assertEquals(22.0F, cloudDive[1], 0.05F);

        // Cloud cover reaches 92% pure white at Y=28
        assertEquals(0.0F, LabyrinthAtmosphereState.cloudCoverWeight(55.0D), 1e-5F);
        assertEquals(0.92F, LabyrinthAtmosphereState.cloudCoverWeight(28.0D), 1e-4F);

        float[] rgbAtCloud = LabyrinthAtmosphereState.computeFogRgb(0.68F, 0.71F, 0.77F, 28.0D, 1.0F, 0.0F);
        assertTrue(rgbAtCloud[0] > 0.84F && rgbAtCloud[1] > 0.90F && rgbAtCloud[2] > 0.94F);
        LabyrinthAtmosphereState.reset();
    }
}
