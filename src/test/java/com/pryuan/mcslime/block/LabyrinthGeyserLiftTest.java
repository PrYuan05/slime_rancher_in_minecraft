package com.pryuan.mcslime.block;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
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

    /**
     * The geyser on a corner is the same one half a block on, and no cell of it reaches into the cell slantwise from it: the game does not look for
     * collisions there, and a small slime would sink in.
     */
    @Test
    void onACornerItIsTheSameHalfABlockOn() {
        VoxelShape[] plain = LabyrinthGeyserBlock.shapes(5, 1.0), corner = LabyrinthGeyserBlock.shapes(5, 1.0, 8);
        VoxelShape one = Shapes.empty(), other = Shapes.empty();
        for (int c = 0; c < 25; c++) {
            one = Shapes.joinUnoptimized(one, plain[c].move(c % 5 + 0.5, 0, c / 5 + 0.5), BooleanOp.OR);
            other = Shapes.joinUnoptimized(other, corner[c].move(c % 5, 0, c / 5), BooleanOp.OR);
            for (AABB b : corner[c].toAabbs()) {
                assertTrue(b.minX >= 0 && b.minZ >= 0 && (b.maxX <= 1 || c % 5 == 4) && (b.maxZ <= 1 || c / 5 == 4), "cell " + c + " reaches out of its own: " + b);
                assertTrue(b.maxX <= 1 || b.maxZ <= 1, "cell " + c + " reaches out slantwise: " + b);
            }
        }
        double differ = Shapes.joinUnoptimized(one, other, BooleanOp.NOT_SAME).toAabbs().stream().mapToDouble(b -> b.getXsize() * b.getYsize() * b.getZsize()).sum();
        assertEquals(0, differ, 0.05);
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
