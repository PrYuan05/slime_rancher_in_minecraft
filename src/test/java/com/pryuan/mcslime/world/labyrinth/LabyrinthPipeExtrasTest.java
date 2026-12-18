package com.pryuan.mcslime.world.labyrinth;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link LabyrinthPipeExtras}: the 2 x 2 pipes' clamps, windows and burst ends sit where they can be seen whole. */
class LabyrinthPipeExtrasTest {
    @Test
    void clampsWindowsAndBurstEndsSitOnTheirPipes() throws Exception {
        LabyrinthLayout l = LabyrinthLayout.get();
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(l);
        Set<Long> pipeCells = new HashSet<>(), fittings = new HashSet<>();
        for (LabyrinthLayout.PipeRun r : l.pipes()) {
            if (r.core()) continue;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] c = r.at(i, a, b);
                pipeCells.add(LabyrinthPipeExtras.key(c[0], c[1], c[2]));
            }
        }
        for (LabyrinthLayout.PipeFitting f : l.pipeFittings()) fittings.add(LabyrinthPipeExtras.key(f.x(), f.y(), f.z()));
        Map<LabyrinthPipeExtras.Kind, Integer> n = new EnumMap<>(LabyrinthPipeExtras.Kind.class);
        Set<Long> seen = new HashSet<>();
        Map<String, com.google.gson.JsonObject> states = new HashMap<>();
        for (LabyrinthPipeExtras.Cell c : LabyrinthPipeExtras.cells()) {
            long k = LabyrinthPipeExtras.key(c.x(), c.y(), c.z());
            assertTrue(seen.add(k), "two extras on one block: " + c);
            assertTrue(!fittings.contains(k), "an extra on a fitting's block: " + c);
            LabyrinthLayout.Mat m = s.at(c.x(), c.y(), c.z());
            assertTrue(m == null || m == LabyrinthLayout.Mat.AIR, "an extra in the layout's solid: " + c + " " + m);
            n.merge(c.kind(), 1, Integer::sum);
            String name = "labyrinth_pipe_" + c.kind().name().toLowerCase();
            com.google.gson.JsonObject bs = states.computeIfAbsent(name, nm -> {
                try (var in = LabyrinthPipeExtrasTest.class.getResourceAsStream("/assets/mcslime/blockstates/" + nm + ".json")) {
                    return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
                } catch (Exception e) { throw new RuntimeException(nm, e); }
            });
            String axis = "xyz".substring(c.axis(), c.axis() + 1);
            if (c.kind() == LabyrinthPipeExtras.Kind.PORT) {
                assertTrue(pipeCells.contains(k), "a window off its pipe: " + c);
                int corner = (c.a() == 0 ? 1 : 0) | (c.b() == 0 ? 2 : 0);
                String v = "axis=" + axis + ",corner=" + corner + ",section=" + new String[]{"first", "mid", "last"}[c.section()];
                String model = bs.getAsJsonObject("variants").getAsJsonObject(v).get("model").getAsString();
                assertTrue(model.contains("pipe_fitting/port_"), "a window block drawn as plain pipe: " + c + " " + model);
            } else {
                if (c.kind() == LabyrinthPipeExtras.Kind.BURST) assertTrue(pipeCells.contains(k), "a burst end off its pipe: " + c);
                else assertTrue(!pipeCells.contains(k), "a clamp block on the pipe itself: " + c);
                String v = "axis=" + axis + ",part=" + c.part() + ",positive=" + c.positive();
                assertTrue(bs.getAsJsonObject("variants").has(v), "no model for " + c);
                if (c.kind() == LabyrinthPipeExtras.Kind.BURST)
                    assertNotEquals("mcslime:block/pipe_fitting/empty", bs.getAsJsonObject("variants").getAsJsonObject(v).get("model").getAsString(), "an empty burst block " + c);
            }
        }
        System.out.println("[PipeExtras] blocks by kind " + n + ", caps replaced " + LabyrinthPipeExtras.capsReplaced().size());
        // a clamp is 8 blocks round its pipe, a window 8 (two by four)
        assertTrue(n.getOrDefault(LabyrinthPipeExtras.Kind.SUPPORT, 0) >= 8, "no clamp anywhere: " + n);
        assertEquals(0, n.getOrDefault(LabyrinthPipeExtras.Kind.SUPPORT, 0) % 8, "a clamp not whole: " + n);
        assertTrue(n.getOrDefault(LabyrinthPipeExtras.Kind.PORT, 0) >= 8, "no window anywhere: " + n);
        assertEquals(0, n.getOrDefault(LabyrinthPipeExtras.Kind.PORT, 0) % 8, "a window not whole: " + n);
        for (long cap : LabyrinthPipeExtras.capsReplaced()) assertTrue(fittings.contains(cap), "a replaced cap that is not a fitting");
    }
}
