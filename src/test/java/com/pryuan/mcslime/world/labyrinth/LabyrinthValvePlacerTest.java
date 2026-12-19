package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.LabyrinthPipeValveBlock;
import com.pryuan.mcslime.world.labyrinth.LabyrinthValvePlacer.Valve;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The handwheel valves (LabyrinthValvePlacer): three on the Waterworks hall's pipe, one on the Lava Depths arrival
 * cave's wall; each in the air, its pipe or wall behind it, clear of the pipe fittings; and every block state has its model.
 */
class LabyrinthValvePlacerTest {
    static LabyrinthLayout layout;
    static LabyrinthLayout.Sampler s;
    static List<Valve> valves;

    @BeforeAll
    static void build() {
        LabyrinthLayoutTest.build();
        layout = LabyrinthLayoutTest.layout;
        s = LabyrinthLayoutTest.s;
        valves = LabyrinthValvePlacer.valves();
    }

    private static boolean in(String module, Valve v) {
        return layout.modules().stream().anyMatch(m -> m.name().equals(module)
                && v.x() >= m.x0() && v.x() <= m.x1() && v.z() >= m.z0() && v.z() <= m.z1() && v.y() >= m.y0() && v.y() <= m.y1());
    }

    @Test
    void threeOnTheWaterworksPipeAndOneInTheLavaCave() {
        assertEquals(3, valves.stream().filter(v -> in("water_entry_cave", v)).count(), "Waterworks hall: " + valves);
        assertEquals(1, valves.stream().filter(v -> in("lava_entry_cave", v)).count(), "Lava arrival cave: " + valves);
        assertEquals(4, valves.size(), valves.toString());
    }

    @Test
    void eachInTheAirOnItsPipeOrWall() {
        Set<Long> pipe = new HashSet<>();
        for (LabyrinthLayout.PipeRun p : layout.pipes())
            for (int i = 0; i < p.len(); i++)
                for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                    int[] c = p.at(i, a, b);
                    pipe.add(net.minecraft.core.BlockPos.asLong(c[0], c[1], c[2]));
                }
        for (Valve v : valves) {
            assertNull(s.at(v.x(), v.y(), v.z()), "a valve in the layout's solid: " + v);
            long self = net.minecraft.core.BlockPos.asLong(v.x(), v.y(), v.z());
            assertTrue(!pipe.contains(self), "a valve inside a pipe: " + v);
            int back = v.offset() == LabyrinthPipeValveBlock.Offset.NONE ? 2 : 1;   // a wall valve stands a block out, on its short pipe
            int bx = v.x() - back * v.facing().getStepX(), by = v.y() - back * v.facing().getStepY(), bz = v.z() - back * v.facing().getStepZ();
            assertTrue(s.at(bx, by, bz) != null || pipe.contains(net.minecraft.core.BlockPos.asLong(bx, by, bz)),
                    "nothing behind a valve: " + v);
            for (LabyrinthLayout.PipeFitting f : layout.pipeFittings())
                assertTrue(Math.abs(f.x() - v.x()) > 2 || Math.abs(f.y() - v.y()) > 2 || Math.abs(f.z() - v.z()) > 2,
                        "a valve by a pipe fitting: " + v + " " + f);
        }
    }

    @Test
    void wallValvesAtHeadHeight() {
        for (Valve v : valves) {
            if (v.facing().getAxis().isVertical() || v.offset() != LabyrinthPipeValveBlock.Offset.NONE) continue;
            int g = v.y() - 1;
            while (g > v.y() - 8 && s.at(v.x(), g, v.z()) == null) g--;
            assertEquals(2, v.y() - g, "a wall valve not two over the ground in front of its wall: " + v);
        }
    }

    @Test
    void everyBlockStateHasItsModel() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        Path assets = (root == null ? Path.of("") : root).resolve("src/main/resources/assets/mcslime");
        JsonObject bs = JsonParser.parseString(Files.readString(assets.resolve("blockstates/labyrinth_pipe_valve.json"), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("variants");
        assertEquals(6 * 4, bs.size());
        for (String facing : new String[]{"up", "down", "north", "south", "east", "west"})
            for (String off : new String[]{"none", "x", "y", "z"}) {
                JsonObject v = bs.getAsJsonObject("facing=" + facing + ",offset=" + off);
                String model = v.get("model").getAsString().replace("mcslime:", "");
                assertTrue(Files.exists(assets.resolve("models/" + model + ".json")), model);
            }
        for (String part : new String[]{"labyrinth_valve_wheel_hub", "labyrinth_valve_wheel_arm"})
            assertTrue(Files.exists(assets.resolve("models/part/" + part + ".json")), part);
    }
}
