package com.pryuan.mcslime.block;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How high a labyrinth geyser throws one: as ever, unless its own Lift says otherwise. */
class LabyrinthGeyserLiftTest {
    private static final Path TOWER_D = list("tower_d");
    private static final Path SWITCH_ROOM = list("switchroom");

    /** The tests do not run in the project's own folder, so it is looked for upwards. */
    private static Path list(String building) {
        String file = "src/main/resources/data/mcslime/structure/sr2_bld/" + building + "_mechs.json";
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve(file))) return cur.resolve(file);
        return Path.of(file);
    }

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void withoutALiftItThrowsAsEver() {
        assertEquals(2.1, LabyrinthGeyserBlockEntity.speedFor(0));
        assertEquals(GordoGeyserBlock.LAUNCH_VELOCITY_Y, LabyrinthGeyserBlockEntity.speedFor(-3));
        assertEquals(21.7, LabyrinthGeyserBlockEntity.rise(GordoGeyserBlock.LAUNCH_VELOCITY_Y), 0.1);      // measured in the game: 21.71
    }

    @Test
    void aLiftIsHowManyBlocksItThrows() {
        for (int blocks = 1; blocks <= LabyrinthGeyserBlockEntity.MAX_LIFT; blocks++)
            assertEquals(blocks, LabyrinthGeyserBlockEntity.rise(LabyrinthGeyserBlockEntity.speedFor(blocks)), 0.01);
    }

    @Test
    void towerDsReachesItsBalcony() throws Exception {
        reaches(TOWER_D);
    }

    @Test
    void theSwitchRoomsReachesItsHouse() throws Exception {
        reaches(SWITCH_ROOM);
    }

    private static void reaches(Path list) throws Exception {
        JsonObject all = JsonParser.parseString(Files.readString(list)).getAsJsonObject();
        int geysers = 0;
        for (JsonElement e : all.getAsJsonArray("mechs")) {
            JsonObject m = e.getAsJsonObject();
            if (!m.has("lift")) continue;
            geysers++;
            double grate = m.getAsJsonArray("mod").get(1).getAsInt() + LabyrinthGeyserBlock.TOP;
            double feet = grate + LabyrinthGeyserBlockEntity.rise(LabyrinthGeyserBlockEntity.speedFor(m.get("lift").getAsInt()));
            assertTrue(feet > m.get("target_y").getAsInt() + 2, "it throws one only to " + feet);
            assertTrue(feet + 1.8 < m.get("clear_to_y").getAsInt(), "it throws one against the roof");
        }
        assertEquals(1, geysers);
    }
}
