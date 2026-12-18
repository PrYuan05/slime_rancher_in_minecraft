package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Shadow Plort collector's models (fill_0..8 and claimed) stand on the floor: the lowest point of the model is the
 * bottom of the block under the machine's middle (y -16, the floor's top), and faces there close it from below
 * (user 2026-12-18: a gap showed under the collector).
 */
class ShadowCollectorModelTest {
    @Test
    void everyModelSitsOnTheFloorWithABottom() throws Exception {
        String[] names = {"fill_0", "fill_1", "fill_2", "fill_3", "fill_4", "fill_5", "fill_6", "fill_7", "fill_8", "claimed"};
        for (String name : names) {
            JsonObject m;
            try (InputStream in = ShadowCollectorModelTest.class.getResourceAsStream("/assets/mcslime/models/block/shadow_plort_collector/" + name + ".json")) {
                assertNotNull(in, "missing model " + name);
                m = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
            }
            double low = Double.MAX_VALUE;
            int bottoms = 0;
            for (JsonElement je : m.getAsJsonArray("elements")) low = Math.min(low, je.getAsJsonObject().getAsJsonArray("from").get(1).getAsDouble());
            for (JsonElement je : m.getAsJsonArray("elements")) {
                JsonObject e = je.getAsJsonObject();
                if (e.getAsJsonArray("from").get(1).getAsDouble() == low && e.getAsJsonObject("faces").has("down")) bottoms++;
            }
            assertEquals(-16.0, low, name + ": the base does not reach the floor");
            assertTrue(bottoms >= 16, name + ": the base has no bottom (" + bottoms + " faces)");
        }
    }
}
