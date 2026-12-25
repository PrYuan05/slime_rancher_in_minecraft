package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The snare's plate shows the food that was put in: the snare's own models hold none, and every food but ash is solid when it lies on the ground. */
class GordoSnareBaitTest {
    private static JsonObject read(String path) throws IOException {
        try (InputStream in = GordoSnareBaitTest.class.getResourceAsStream("/assets/mcslime/" + path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void aBaitedSnareIsTheEmptyOne() throws IOException {
        for (String tier : List.of("novice", "advanced", "master")) {
            JsonObject baited = read("models/block/" + tier + "_gordo_snare_baited.json");
            assertEquals("mcslime:block/" + tier + "_gordo_snare", baited.get("parent").getAsString());
            assertFalse(baited.has("elements"), tier + ": the food on the plate is drawn by the renderer");
        }
    }

    @Test
    void everyFoodButAshIsSolidOnTheGround() throws IOException {
        List<String> foods = SlimeFoodRegistry.foodPaths();
        assertEquals(18, foods.size());
        for (String food : foods) {
            JsonObject model = read("items/" + food + ".json").getAsJsonObject("model");
            if (food.equals("ash")) {
                assertEquals("minecraft:item/generated", read("models/item/ash.json").get("parent").getAsString());
                continue;
            }
            assertEquals("minecraft:display_context", model.get("property").getAsString(), food);
            for (var one : model.getAsJsonArray("cases")) assertFalse(one.getAsJsonObject().get("when").toString().contains("ground"), food + ": its flat picture would lie on the plate");
            assertEquals("mcslime:item/" + food + "_3d", model.getAsJsonObject("fallback").get("model").getAsString());
            assertNotNull(read("models/item/" + food + "_3d.json"));
        }
    }
}
