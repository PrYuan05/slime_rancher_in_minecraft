package com.pryuan.mcslime.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A round gem door: a quarter turn, a moment's wait, then down; and what its round hole leaves solid. */
class GemDoorMoveTest {
    @Test
    void turnsThenWaitsThenSinks() {
        assertEquals(0.0F, GemDoorMove.turn(0));
        assertEquals(0.0F, GemDoorMove.down(GemDoorMove.TURNED));
        assertEquals(90.0F, GemDoorMove.turn(GemDoorMove.TURNED), 1e-4F);
        for (int t = GemDoorMove.TURNED; t <= GemDoorMove.SINKS; t++) {
            assertEquals(90.0F, GemDoorMove.turn(t), 1e-4F);
            assertEquals(0.0F, GemDoorMove.down(t), "it waits before it goes down");
        }
        assertEquals(1.0F, GemDoorMove.down(GemDoorMove.DOWN), 1e-4F);
        float turn = 0, down = 0;
        for (float t = 0; t <= GemDoorMove.DARK; t += 0.25F) {
            assertTrue(GemDoorMove.turn(t) >= turn && GemDoorMove.turn(t) - turn < 2.0F, "the turn never jumps nor goes back");
            assertTrue(GemDoorMove.down(t) >= down && GemDoorMove.down(t) - down < 0.02F, "the way down never jumps nor goes back");
            turn = GemDoorMove.turn(t);
            down = GemDoorMove.down(t);
        }
    }

    /** The top row is free first; a row is never free while the stone's top still stands in it. */
    @Test
    void rowsAreFreeBehindTheStone() {
        for (int size : new int[]{5, 3}) {
            assertEquals(size, GemDoorMove.freeFrom(size, GemDoorMove.SINKS), "the turning stone fills its hole");
            assertEquals(0, GemDoorMove.freeFrom(size, GemDoorMove.DOWN));
            int was = size;
            for (float t = 0; t <= GemDoorMove.DOWN; t += 0.25F) {
                int now = GemDoorMove.freeFrom(size, t);
                assertTrue(now <= was && now >= was - 1, "one row after the other");
                float top = GemDoorMove.middle(size) + GemDoorMove.radius(size) - GemDoorMove.way(size) * GemDoorMove.down(t);
                if (t < GemDoorMove.DOWN) assertTrue(16 * now >= top, "row " + now + " is free while the stone still stands in it");
                was = now;
            }
        }
    }

    /** Only the round stone and its gem turn and sink; the arches round the hole belong to the frame, which stands still. */
    @Test
    void onlyTheRoundStoneTurns() throws Exception {
        for (int size : new int[]{5, 3}) {
            float r = GemDoorMove.radius(size);
            assertTrue(reach(size, "stone") < r + 1.5F, "the stone of a door of " + size + " reaches out of its hole");   // its grooves end just under the arches
            assertTrue(reach(size, "gem") < r * 0.5F, "the gem sits in the stone's middle");
            assertTrue(reach(size, "frame") > r + 8, "the arches stand round the hole");
        }
    }

    /** How far a part reaches from the door's middle, seen from the front, in pixels. */
    private static double reach(int size, String part) throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/mcslime/part_models/plort_door_" + size + "_" + part + ".json"))).getAsJsonObject();
        double far = 0;
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            double[][] ends = {xyz(el.getAsJsonArray("from")), xyz(el.getAsJsonArray("to"))};
            for (int c = 0; c < 8; c++) {
                double[] p = {ends[c >> 2][0], ends[c >> 1 & 1][1], ends[c & 1][2]};
                if (el.has("rotation")) {
                    JsonObject rot = el.getAsJsonObject("rotation");
                    double[] o = xyz(rot.getAsJsonArray("origin"));
                    for (int a = 0; a < 3; a++) {                  // about x, then y, then z
                        String axis = "xyz".substring(a, a + 1);
                        double turn = Math.toRadians(rot.has("axis") ? rot.get("axis").getAsString().equals(axis) ? rot.get("angle").getAsDouble() : 0 : rot.has(axis) ? rot.get(axis).getAsDouble() : 0);
                        int i = (a + 1) % 3, j = (a + 2) % 3;
                        double u = p[i] - o[i], v = p[j] - o[j];
                        p[i] = o[i] + u * Math.cos(turn) - v * Math.sin(turn);
                        p[j] = o[j] + u * Math.sin(turn) + v * Math.cos(turn);
                    }
                }
                far = Math.max(far, Math.hypot(p[0] - 8, p[1] - GemDoorMove.middle(size)));
            }
        }
        return far;
    }

    private static double[] xyz(JsonArray a) {
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    @Test
    void theGemFlaresAndGoesOut() {
        assertEquals(0.3F, GemDoorMove.glow(0, 0.3F), 1e-4F);
        assertEquals(1.0F, GemDoorMove.glow(GemDoorMove.TURNS, 0.3F), 1e-4F);
        assertEquals(1.0F, GemDoorMove.glow(GemDoorMove.DOWN - 1, 0.3F), 1e-4F);
        assertEquals(0.0F, GemDoorMove.glow(GemDoorMove.DARK, 0.3F), 1e-4F);
    }

    /** Solid only where the drawn frame is, the same left and right, and wide enough to walk through. */
    @Test
    void theHoleLeavesItsCorners() {
        for (int size : new int[]{5, 3}) {
            int half = size / 2;
            for (int j = 0; j < size; j++) for (int i = -half; i <= half; i++) {
                List<double[]> here = GemDoorMove.frame(size, i, j), there = GemDoorMove.frame(size, -i, j);
                assertEquals(area(here), area(there), 1e-6, "left and right alike");
                for (double[] b : here) {
                    assertTrue(b[0] >= 0 && b[2] <= 16 && b[0] < b[2] && b[1] >= 0 && b[3] <= 16 && b[1] < b[3]);
                    double x0 = 16 * i - 8 + b[0], x1 = 16 * i - 8 + b[2], y0 = 16 * j + b[1] - GemDoorMove.middle(size), y1 = y0 + 4;
                    double x = x0 * x1 < 0 ? 0 : Math.min(Math.abs(x0), Math.abs(x1)), y = y0 * y1 < 0 ? 0 : Math.min(Math.abs(y0), Math.abs(y1));
                    assertTrue(Math.hypot(x, y) >= GemDoorMove.radius(size) - 1e-6, "solid inside the hole at " + size + " " + i + " " + j);
                }
            }
            assertTrue(GemDoorMove.frame(size, 0, 0).isEmpty() && GemDoorMove.frame(size, 0, 1).isEmpty(), "two blocks high in the middle");
            assertEquals(256.0, area(GemDoorMove.frame(5, 2, 4)), 1e-6, "a top corner is all stone");
        }
        for (int i = -1; i <= 1; i++) assertTrue(GemDoorMove.frame(5, i, 0).isEmpty(), "three blocks wide at the floor");
    }

    private static double area(List<double[]> boxes) {
        double a = 0;
        for (double[] b : boxes) a += (b[2] - b[0]) * (b[3] - b[1]);
        return a;
    }
}
