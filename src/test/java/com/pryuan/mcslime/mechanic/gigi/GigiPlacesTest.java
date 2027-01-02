package com.pryuan.mcslime.mechanic.gigi;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces.Place;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces.Step;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMapTest;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** What Gigi says at her projectors is there in both languages, and short; what she points at is where the buildings' files have it. */
class GigiPlacesTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Path projectRoot() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.isDirectory(cur.resolve("src/main/java"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    private static JsonObject json(String file) throws IOException {
        return JsonParser.parseString(Files.readString(projectRoot().resolve("src/main/resources").resolve(file))).getAsJsonObject();
    }

    private static List<JsonObject> mechs(String building, String kind) throws IOException {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement m : json("data/mcslime/structure/sr2_bld/" + building + "_mechs.json").getAsJsonArray("mechs"))
            if (m.getAsJsonObject().get("kind").getAsString().contains(kind)) out.add(m.getAsJsonObject());
        assertFalse(out.isEmpty(), building + " has no " + kind);
        return out;
    }

    private static BlockPos at(JsonArray a) { return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()); }

    private static Step step(Place place, String line) {
        return place.steps().stream().filter(s -> s.line().equals(line)).findFirst().orElseThrow();
    }

    @Test
    void everyLineIsThereAndShort() throws IOException {
        Set<String> lines = new HashSet<>(List.of("hello", "says", "answer.here", "answer.go", "answer.about", "answer.more", "answer.leave", "here.rung", "here.calm",
                "go.nullifier", "go.others", "go.core", "go.calm"));
        for (int i = 1; i <= GigiProjectorTalk.PAGES; i++) lines.add("about." + i);
        for (Place p : GigiPlaces.ALL) {
            lines.add("here." + p.id());
            for (Step s : p.steps()) lines.add("go." + s.line());
        }
        String start = "dialogue.mcslime.gigi.projector.";
        for (String lang : List.of("zh_tw", "en_us")) {
            JsonObject all = json("assets/mcslime/lang/" + lang + ".json");
            for (String line : lines) {
                assertTrue(all.has(start + line), lang + " has no " + line);
                String text = all.get(start + line).getAsString();
                assertTrue(text.split("[。？.?](\\s|$)|[。？]").length <= 2, lang + " " + line + " has more than two sentences: " + text);
            }
            for (String key : all.keySet()) if (key.startsWith(start)) assertTrue(lines.contains(key.substring(start.length())), lang + ": nobody says " + key);
            for (Place p : GigiPlaces.ALL) assertTrue(all.has("block.mcslime.labyrinth_big_bell_" + p.color()) && all.has("harmonizer.mcslime." + p.color()), lang + " has no name for the bell " + p.color());
        }
    }

    @Test
    void theLastStepIsTheZonesBell() {
        Set<String> ids = new HashSet<>();
        for (Place p : GigiPlaces.ALL) {
            assertTrue(ids.add(p.id()) && GigiPlaces.byId(p.id()) == p, p.id());
            assertEquals("harmonizer:" + p.color(), p.steps().getLast().flag());
            for (Step s : p.steps()) assertTrue(s.flag() != null || s.reach() > 0 || s.wall(), p.id() + " never gets past " + s);
        }
        assertNull(GigiPlaces.byId(""));
    }

    @Test
    void shePointsAtWhatTheFilesHave() throws IOException {
        assertTrue(wall("ww_corridor").contains(step(GigiPlaces.WATERWORKS, "ww_corridor.wall").at()));
        assertTrue(wall("dream_bells").contains(step(GigiPlaces.DREAM, "dream_garden_entrance.wall").at()));
        near(mechs("ww_corridor", "大鐘").getFirst(), GigiPlaces.WATERWORKS.steps().getLast().at(), 3);
        near(mechs("dream_bells", "大鐘").getFirst(), GigiPlaces.DREAM.steps().getLast().at(), 3);
        near(mechs("core_road", "labyrinth_floor_button").getFirst(), GigiPlaces.SKY.steps().getLast().at(), 0);
        near(mechs("tower_d", "gem_door").getFirst(), step(GigiPlaces.SKY, "sky_mid_courtyard.gem_door").at(), 3);
        near(mechs("switchroom", "portal_switch").getFirst(), step(GigiPlaces.SKY, "sky_mid_courtyard.switch").at(), 3);
        near(mechs("ww_corridor", "投影機").getFirst(), GigiPlaces.WATERWORKS.lamp(), 0);
        assertEquals(GigiPlaces.DREAM_DOOR, mechs("dream_garden_entrance", "plort_door").getFirst().get("gate_id").getAsString());
    }

    /** Every projector of the map stands where its place says, and what she points at is there on the map. */
    @Test
    void everyProjectorOfTheMapKnowsItsPlace() {
        LabyrinthMap map = LabyrinthMap.get();
        Set<String> seen = new HashSet<>();
        for (LabyrinthMap.Placed b : map.placed()) {
            if (!b.state().is(McSlimeBlocks.GIGI_PROJECTOR.get())) continue;
            Place p = GigiPlaces.byId(b.data() == null ? "" : b.data().getStringOr("place", ""));
            assertTrue(p != null && p.lamp().equals(b.at()) && seen.add(p.id()), "the projector at " + b.at().toShortString() + " has the place " + p);
            for (Step s : p.steps()) if (s.wall()) assertTrue(LabyrinthMapTest.at(s.at().getX(), s.at().getY(), s.at().getZ()).is(McSlimeBlocks.UNSTABLE_WALL.get()), p.id() + ": no unstable wall at " + s.at().toShortString());
            LabyrinthMap.Bell bell = map.bells().stream().filter(x -> x.color().getSerializedName().equals(p.color())).findFirst().orElseThrow();
            assertTrue(bell.at().closerThan(p.steps().getLast().at(), 8), p.id() + " ends at " + p.steps().getLast().at().toShortString() + ", the bell hangs at " + bell.at().toShortString());
        }
        assertEquals(GigiPlaces.ALL.size(), seen.size());
    }

    private static Set<BlockPos> wall(String building) throws IOException {
        Set<BlockPos> cells = new HashSet<>();
        for (JsonElement c : mechs(building, "不穩定牆").getFirst().getAsJsonArray("cells_mod")) cells.add(at(c.getAsJsonArray()));
        return cells;
    }

    private static void near(JsonObject mech, BlockPos shown, double far) {
        BlockPos there = at(mech.getAsJsonArray("mod"));
        assertTrue(Math.sqrt(there.distSqr(shown)) <= far, "she points at " + shown + ", but it is at " + there);
    }
}
