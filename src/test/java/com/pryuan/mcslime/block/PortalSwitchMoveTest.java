package com.pryuan.mcslime.block;

import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.DEPTH;
import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.LIDS;
import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.RISE;
import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.SINK;
import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.down;
import static com.pryuan.mcslime.block.PortalSwitchBlockEntity.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.PortalSwitchBlock.Lift;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The portal switches' way up and down, and that what the renderer draws on the way is what the block models show at rest. */
class PortalSwitchMoveTest {
    /** The renderer cuts the head off this high (px) over the floor. */
    private static final float PIT = 0.3F;

    @Test
    void theLidsAreOutOfTheWayWheneverTheHeadIs() {
        for (Lift way : new Lift[]{Lift.RISING, Lift.SINKING}) {
            int all = PortalSwitchBlockEntity.lasts(way);
            for (float t = 0; t <= all; t += 0.25F) {
                float down = down(way, t), open = open(way, t);
                assertTrue(down >= 0 && down <= DEPTH && open >= 0 && open <= 1, way + " " + t);
                if (open < 1) assertEquals(DEPTH, down, 1e-3F, "the head goes through a lid, " + way + " " + t);
                if (t > 0) assertTrue(way == Lift.RISING ? down <= down(way, t - 0.25F) : down >= down(way, t - 0.25F), "back and forth, " + way + " " + t);
            }
        }
        assertEquals(LIDS + RISE, PortalSwitchBlockEntity.lasts(Lift.RISING));
        assertEquals(SINK + LIDS, PortalSwitchBlockEntity.lasts(Lift.SINKING));
        assertTrue(DEPTH >= PortalSwitchBlockEntity.TOP - PIT, "nothing of it is left to see when it is down");
    }

    /** It must not jump when the block state follows. */
    @Test
    void theEndsAreTheStatesAtRest() {
        assertEquals(down(Lift.DOWN, 0), down(Lift.RISING, 0));
        assertEquals(open(Lift.DOWN, 0), open(Lift.RISING, 0));
        assertEquals(down(Lift.UP, 0), down(Lift.RISING, LIDS + RISE));
        assertEquals(open(Lift.UP, 0), open(Lift.RISING, LIDS + RISE));
        assertEquals(down(Lift.UP, 0), down(Lift.SINKING, 0));
        assertEquals(open(Lift.UP, 0), open(Lift.SINKING, 0));
        assertEquals(down(Lift.DOWN, 0), down(Lift.SINKING, SINK + LIDS), 1e-3F);
        assertEquals(open(Lift.DOWN, 0), open(Lift.SINKING, SINK + LIDS));
    }

    private static Path assets() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur.resolve("src/main/resources/assets/mcslime");
        throw new IllegalStateException("project folder not found");
    }

    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(assets().resolve(path))).getAsJsonObject();
    }

    private static Set<JsonElement> elements(String model) throws IOException {
        Set<JsonElement> out = new HashSet<>();
        json("models/" + model + ".json").getAsJsonArray("elements").forEach(out::add);
        return out;
    }

    @Test
    void whatMovesIsWhatStands() throws IOException {
        for (String style : List.of("white", "bronze")) {
            String block = "block/portal_switch/" + style, part = "part/portal_switch_" + style;
            Set<JsonElement> still = elements(block + "_open"), lids = elements(part + "_lid_front");
            lids.addAll(elements(part + "_lid_back"));
            for (String on : List.of("", "_on")) {
                Set<JsonElement> moves = elements(part + "_head" + on), up = elements(block + "_up" + on);
                moves.addAll(elements(part + "_light" + on));
                assertTrue(moves.size() > 100 && up.containsAll(moves), style + on + ": the standing head is not the one that moves");
                assertEquals(up.size(), moves.size() + still.size(), style + on + ": it stands in the open hole");
            }
            Set<JsonElement> down = elements(block + "_down");
            assertTrue(down.containsAll(lids), style + ": other lids when it is down");
            down.removeAll(lids);
            assertTrue(still.containsAll(down), style + ": another step when it is down");
            assertEquals(1, still.size() - down.size(), style + ": only the hole's bottom is left out under the lids");
        }
    }

    @Test
    void everyStateHasItsModel() throws IOException {
        List<String> facings = List.of("south", "west", "north", "east");
        for (String block : List.of("portal_switch", "labyrinth_portal_switch")) {
            JsonObject variants = json("blockstates/" + block + ".json").getAsJsonObject("variants");
            for (String facing : facings) for (boolean active : new boolean[]{false, true}) for (Lift lift : Lift.values()) {
                String state = "active=" + active + ",facing=" + facing + ",lift=" + lift.getSerializedName();
                JsonObject v = variants.getAsJsonObject(state);
                assertFalse(v == null, block + " " + state);
                String shows = lift.moves() ? "open" : lift == Lift.DOWN ? "down" : active ? "up_on" : "up";
                assertEquals("mcslime:block/portal_switch/" + (block.startsWith("labyrinth") ? "bronze_" : "white_") + shows, v.get("model").getAsString(), block + " " + state);
                assertEquals(90 * facings.indexOf(facing), v.has("y") ? v.get("y").getAsInt() : 0, block + " " + state);
            }
            assertEquals(32, variants.size(), block);
        }
    }
}
