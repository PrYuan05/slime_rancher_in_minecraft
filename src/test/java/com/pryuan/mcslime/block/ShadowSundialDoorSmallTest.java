package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The small Shadow vault door (style=vault_small): a 4 x 4 picture. */
class ShadowSundialDoorSmallTest {
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theMapsDataNamesIt() {
        assertEquals(Style.VAULT_SMALL, Style.ofData("vault_small:16"));
        assertEquals(16, ShadowSundialDoorBlock.partOfData("vault_small:16"));
        assertEquals(Style.VAULT, Style.ofData("vault:30"));
        assertNull(Style.ofData("vault_smaller:1"));
    }

    @Test
    void everyStateHasItsPicture() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        JsonObject variants = JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/mcslime/blockstates/shadow_sundial_door.json")))
                .getAsJsonObject().getAsJsonObject("variants");
        for (Style style : Style.values()) for (String axis : new String[]{"x", "z"}) for (boolean open : new boolean[]{false, true}) for (int part = 0; part <= 30; part++) {
            JsonObject v = variants.getAsJsonObject("axis=" + axis + ",open=" + open + ",part=" + part + ",style=" + style.getSerializedName());
            assertTrue(v != null, style + " " + axis + " " + open + " " + part);
            if (style != Style.VAULT_SMALL || part < 1 || part > 16) continue;
            assertEquals("mcslime:block/shadow_sundial_door_vault_small" + (open ? "_open_" : "_") + part, v.get("model").getAsString());
            assertEquals(axis.equals("z") ? 90 : 0, v.has("y") ? v.get("y").getAsInt() : 0);
        }
        assertEquals(Style.values().length * 2 * 2 * 31, variants.size());
    }
}
