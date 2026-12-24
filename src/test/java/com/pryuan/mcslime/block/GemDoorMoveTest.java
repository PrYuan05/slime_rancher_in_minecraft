package com.pryuan.mcslime.block;

import org.junit.jupiter.api.Test;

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

    /** The wall goes on up to the hole's edge without a gap, never into the hole, and its steps are hidden behind the edge's sixteen bars. */
    @Test
    void theWallEndsBehindTheEdge() {
        for (int size : new int[]{5, 3}) {
            int half = size / 2, boxes = 0;
            for (int j = 0; j < size; j++) for (int i = -half; i <= half; i++) {
                List<double[]> wall = GemDoorMove.wall(size, i, j);
                assertEquals(area(wall), area(GemDoorMove.wall(size, -i, j)), 1e-6, "left and right alike");
                boxes += wall.size();
                for (double[] b : wall) assertTrue(b[0] >= 0 && b[2] <= 16 && b[0] < b[2] && b[1] >= 0 && b[3] <= 16 && b[1] < b[3]);
                for (double y = 0.125; y < 16; y += 0.25) for (double x = 0.125; x < 16; x += 0.25) {
                    double px = 16 * i - 8 + x, py = 16 * j + y - GemDoorMove.middle(size), reach = 0;
                    for (int bar = 0; bar < 16; bar++) reach = Math.max(reach, px * Math.sin(bar * Math.PI / 8) + py * Math.cos(bar * Math.PI / 8));
                    int in = 0;
                    for (double[] b : wall) if (x > b[0] && x < b[2] && y > b[1] && y < b[3]) in++;
                    String at = size + ": " + px + " " + py;
                    if (reach > GemDoorMove.edge(size)) assertTrue(in >= 1, "a gap beside the edge at " + at);
                    if (reach < GemDoorMove.radius(size) + 0.05) assertEquals(0, in, "wall in the hole at " + at);
                    assertTrue(in <= 1, "two boxes over one another at " + at);
                }
            }
            assertTrue(boxes < 60, "few faces: " + boxes);
        }
    }

    @Test
    void framesNameTheirCells() {
        assertEquals(null, GemDoorMove.cell(0));
        for (int size : new int[]{5, 3}) for (int j = 0; j < size; j++) for (int i = -(size / 2); i <= size / 2; i++) {
            org.junit.jupiter.api.Assertions.assertArrayEquals(new int[]{size, i, j}, GemDoorMove.cell(GemDoorMove.number(size, i, j)));
        }
    }

    private static double area(List<double[]> boxes) {
        double a = 0;
        for (double[] b : boxes) a += (b[2] - b[0]) * (b[3] - b[1]);
        return a;
    }
}
