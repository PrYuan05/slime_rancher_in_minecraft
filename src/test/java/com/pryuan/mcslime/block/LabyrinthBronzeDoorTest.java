package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The bronze door: the way through its arch, the leaf's way down, the wall in the corners over the arch, and a model for every state. */
class LabyrinthBronzeDoorTest {
    private static final int CELLS = 50;
    /** The arch in px, as docs/art_spec_v7/labyrinth/build_bronze_door.py draws it: its round part's middle over the hole's foot, its edges inside and outside. */
    private static final double ARCH = 37, IN = 28.4, OUT = 41.2;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Whether something stands at a place in px: right of the door's middle as seen from the front, over the hole's foot, before the wall's middle. */
    private static boolean solid(boolean shut, Direction facing, double right, double up, double out) {
        Vec3 a = Vec3.atLowerCornerOf(facing.getCounterClockWise().getUnitVec3i()), f = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        Vec3 p = new Vec3(0.5, 0.5, 0.5).add(a.scale(right / 16)).add(0, up / 16 - 2.5, 0).add(f.scale(out / 16 - 0.5));
        for (int part = 0; part < CELLS; part++) {
            Vec3 in = p.subtract(Vec3.atLowerCornerOf(LabyrinthRoundDoorBlock.cell(BlockPos.ZERO, facing, part)));
            if (LabyrinthBronzeDoorBlock.shape(shut, part, facing).toAabbs().stream().anyMatch(b -> b.contains(in))) return true;
        }
        return false;
    }

    @Test
    void oneWalksThroughTheArchOverTheSill() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int y = 0; y < 80; y += 2) for (int x = -39; x < 40; x += 2) {
            double r = y < ARCH ? Math.abs(x) : Math.hypot(x, y + 0.5 - ARCH);
            for (double out : new double[]{-15.5, -9, -1.5, 0.5, 6.5, 7.5, 14.5, 15.5}) {
                String where = facing + " " + x + "," + y + " at " + out;
                boolean stone = solid(false, facing, x, y + 0.5, out);
                if (y < 6) assertTrue(stone, "the sill: " + where);
                else if (r < 26) assertTrue(!stone, "in the way of the open door: " + where);
                if (r > 32) assertTrue(stone, "a hole beside the arch: " + where);
                assertEquals(stone || out > 7 && out < 15, solid(true, facing, x, y + 0.5, out), "shut, the leaf stands in the front half: " + where);
            }
        }
    }

    @Test
    void theSillLiesBeforeTheWallOnBothSides() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int x = -39; x < 40; x += 6) for (int side = -1; side <= 1; side += 2) {
            for (double y : new double[]{0.5, 5.5}) assertTrue(solid(false, facing, x, y, side * 23.5), facing + " " + x + "," + y);
            assertTrue(!solid(false, facing, x, 5.5, side * 24.5) && !solid(true, facing, x, 6.5, side * 17), facing + " " + x);
        }
    }

    /** The stone of the wall ends behind the arch: no gap is left between them, and none of it is seen in the way through. */
    @Test
    void theWallRunsOnUpToTheArch() {
        for (int part = 0; part < CELLS; part++) for (Direction facing : Direction.Plane.HORIZONTAL) {
            LabyrinthBronzeDoorBlock.Place at = LabyrinthBronzeDoorBlock.Place.of(facing, part);
            BlockPos d = LabyrinthRoundDoorBlock.cell(BlockPos.ZERO, facing, part);
            int i = facing.getAxis() == Direction.Axis.Z ? d.getX() : d.getZ(), j = d.getY() + 2;
            assertEquals(new LabyrinthBronzeDoorBlock.Place(part < 25 ? facing : facing.getOpposite(), i, j), at, part + " facing " + facing);
            List<double[]> wall = at.wall();
            for (double y = 0.25; y < 16; y += 0.5) for (double x = 0.25; x < 16; x += 0.5) {
                double px = 16 * i - 8 + x, py = 16 * j + y, a = x, b = y;
                // how far out it lies, towards the nearest of the arch's sixteen sides
                double r = py < ARCH ? Math.abs(px) : 0;
                if (py >= ARCH) for (int k = 0; k < 16; k++) r = Math.max(r, px * Math.sin(k * Math.PI / 8) + (py - ARCH) * Math.cos(k * Math.PI / 8));
                long n = wall.stream().filter(w -> a > w[0] && a < w[2] && b > w[1] && b < w[3]).count();
                String where = part + " facing " + facing + ": " + px + "," + py;
                assertTrue(n <= 1, "two pieces of wall in one place: " + where);
                if (r > OUT - 0.2) assertEquals(1, n, "nothing is seen between the arch and the wall: " + where);
                if (r < IN + 1) assertEquals(0, n, "the wall is seen through the arch: " + where);
            }
        }
    }

    @Test
    void theLeafSinksUnderTheSill() {
        float top = 27.0F / 16, drop = 62.0F / 16;
        assertTrue(16 * (top + 2.5F - drop) < 6, "its top ends under the sill's");
        int last = LabyrinthRoundDoorBlockEntity.clearFrom(0, top, drop);
        assertTrue(last > 2, "no row that the leaf stands in is clear while it is up: " + last);
        for (int t = 1; t <= LabyrinthRoundDoorBlockEntity.SINK; t++) {
            float depth = LabyrinthRoundDoorBlockEntity.depth(t) * drop / LabyrinthRoundDoorBlockEntity.DEPTH;
            int from = LabyrinthRoundDoorBlockEntity.clearFrom(depth, top, drop);
            assertTrue(from <= last, "a row does not shut again, tick " + t);
            if (t < LabyrinthRoundDoorBlockEntity.SINK) assertTrue(from - 0.5F >= top - depth - 1e-3F, "row " + from + " opens before the leaf has left it, tick " + t);
            last = from;
        }
        assertEquals(-2, last, "at the end every row is clear");
    }

    private static JsonObject read(String path) throws IOException {
        try (InputStream in = LabyrinthBronzeDoorTest.class.getResourceAsStream("/assets/mcslime/" + path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyStateHasItsModel() throws IOException {
        JsonObject variants = read("blockstates/labyrinth_bronze_door.json").getAsJsonObject("variants");
        List<String> facings = List.of("south", "west", "north", "east");
        int some = 0;
        for (String facing : facings) for (String gate : new String[]{"shut", "sinking", "open"}) for (int part = 0; part < CELLS; part++) {
            String state = "facing=" + facing + ",gate=" + gate + ",part=" + part;
            JsonObject v = variants.getAsJsonObject(state);
            assertNotNull(v, state);
            boolean edge = part % 5 % 4 == 0 || part % 25 < 5;                              // where the hole's edge is, the stone beside it may show
            assertEquals(edge, v.has("type"), state);
            if (edge) {
                assertEquals("mcslime:door_in_wall", v.get("type").getAsString());
                v = v.getAsJsonObject("door");
            }
            String model = v.get("model").getAsString();
            assertNotNull(read("models/" + model.substring("mcslime:".length()) + ".json").get("textures"), state + " " + model);
            if (model.endsWith("/empty")) continue;
            some++;
            assertEquals("mcslime:block/labyrinth_bronze_door/" + (gate.equals("shut") ? "shut_" : "open_") + part, model);
            assertEquals(90 * facings.indexOf(facing), v.has("y") ? v.get("y").getAsInt() : 0, state);
        }
        assertEquals(4 * 3 * CELLS, variants.size());
        assertEquals(4 * (38 + 30 + 30), some, "cells that show something");
    }
}
