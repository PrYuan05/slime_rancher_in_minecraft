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
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The small Shadow vault door (style=vault_small): a 4 x 4 picture with a round top, and the big one's outline as it was. */
class ShadowSundialDoorSmallTest {
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Whether the shut door fills the picture's pixel ({@code px}, {@code py}), counted from its top left. */
    private static boolean filled(Style style, int columns, Direction.Axis axis, int px, int py) {
        VoxelShape cell = ShadowSundialDoorBlock.closedShape(style, py / 16 * columns + px / 16 + 1, axis);
        double along = (px % 16 + 0.5) / 16, up = (15.5 - py % 16) / 16;
        return cell.toAabbs().stream().anyMatch(b -> axis == Direction.Axis.X ? b.contains(along, up, 0.5) : b.contains(0.5, up, along));
    }

    @Test
    void theOutlineIsAHalfCircleOverASquare() {
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            for (int py = 0; py < 64; py++) for (int px = 0; px < 64; px++) {
                boolean in = py >= 32 || Math.hypot(px + 0.5 - 32, py + 0.5 - 32) <= 32;
                assertEquals(in, filled(Style.VAULT_SMALL, 4, axis, px, py), axis + " " + px + "," + py);
            }
            for (int py = 0; py < 96; py++) for (int px = 0; px < 80; px++) {
                boolean in = py >= 40 || Math.hypot(px + 0.5 - 40, py + 0.5 - 40) <= 34;
                assertEquals(in, filled(Style.VAULT, 5, axis, px, py), "the big door, " + axis + " " + px + "," + py);
            }
            for (int part = 9; part <= 30; part++) assertEquals(Shapes.block(), ShadowSundialDoorBlock.closedShape(Style.VAULT_SMALL, part, axis), "part " + part);
        }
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
