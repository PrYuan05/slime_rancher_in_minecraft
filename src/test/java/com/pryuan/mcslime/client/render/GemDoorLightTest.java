package com.pryuan.mcslime.client.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A round gem door is lit like the wall it stands in, and nothing that hangs on that wall flickers with its edge. */
class GemDoorLightTest {
    @Test
    void lightRunsEvenlyBetweenTheCorners() {
        int[] lights = new int[16];
        float[] shades = new float[16];
        for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) {
            lights[j * 4 + i] = LightCoordsUtil.smoothPack(40 * i, 60 * j);
            shades[j * 4 + i] = 0.4F + 0.2F * i;
        }
        GemDoorDraw.WallLight lit = new GemDoorDraw.WallLight(3, lights, shades);
        for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) {
            float x = -16 + 16 * i, y = 16 * j;                       // the door reaches from -16 to 32 px across, its middle cell from 0 to 16
            assertEquals(lights[j * 4 + i], lit.light(x, y));
            assertEquals(shades[j * 4 + i], lit.shade(x, y), 1e-5F);
        }
        assertEquals(LightCoordsUtil.smoothPack(60, 90), lit.light(8, 24), "the middle of the middle cell");
        assertEquals(0.7F, lit.shade(8, 24), 1e-5F);
        assertEquals(lights[0], lit.light(-40, -8), "beyond the edge as at the edge");
    }

    @Test
    void nothingOnTheWallLiesInTheRingsPlane() throws Exception {
        for (String name : new String[]{"plort_door_5_frame", "plort_door_3_frame"}) {
            JsonObject model;
            try (InputStream in = GemDoorLightTest.class.getResourceAsStream("/assets/mcslime/part_models/" + name + ".json")) {
                assertNotNull(in, name);
                model = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            int fronts = 0;
            for (JsonElement e : model.getAsJsonArray("elements")) {
                if (!e.getAsJsonObject().getAsJsonObject("faces").has("south")) continue;
                double z = e.getAsJsonObject().getAsJsonArray("to").get(2).getAsDouble();
                // the wall itself, vines, the mod's ivy
                for (double plane : new double[]{16.0, 16.8, 17.0}) assertTrue(Math.abs(z - plane) > 0.16, name + " has a face at " + z);
                if (z > 16.0) fronts++;
            }
            assertTrue(fronts >= 13, "the ring stands out of the wall: " + fronts);
        }
    }
}
