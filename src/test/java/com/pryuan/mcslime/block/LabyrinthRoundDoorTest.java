package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The round door: its 50 cells, the round way through it, the leaf's way down, and a model for every state. */
class LabyrinthRoundDoorTest {
    private static final int CELLS = 50;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void itFillsAHoleFiveByFiveByTwo() {
        BlockPos middle = new BlockPos(7, 70, -3);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> cells = new HashSet<>();
            for (int part = 0; part < CELLS; part++) {
                BlockPos d = LabyrinthRoundDoorBlock.cell(middle, facing, part).subtract(middle);
                int out = d.getX() * facing.getStepX() + d.getZ() * facing.getStepZ();
                int right = d.getX() * facing.getCounterClockWise().getStepX() + d.getZ() * facing.getCounterClockWise().getStepZ();
                assertTrue(Math.abs(right) <= 2 && Math.abs(d.getY()) <= 2 && (out == 0 || out == -1), facing + " " + part + " " + d);
                assertEquals(part, (out == 0 ? 0 : 25) + 5 * (2 - d.getY()) + right + 2, "row by row from the top left, " + facing);
                cells.add(d);
            }
            assertEquals(CELLS, cells.size());
            assertEquals(middle, LabyrinthRoundDoorBlock.cell(middle, facing, LabyrinthRoundDoorBlock.MIDDLE));
            assertEquals(middle.below(2), LabyrinthRoundDoorBlock.cell(middle, facing, LabyrinthRoundDoorBlock.FOOT));
        }
    }

    /** Whether something stands at {@code p}, in blocks from the door's middle: its place right as seen from the front, up, and out to the front. */
    private static boolean solid(boolean shut, Direction facing, double right, double up, double out) {
        Vec3 a = Vec3.atLowerCornerOf(facing.getCounterClockWise().getUnitVec3i()), f = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        // the middle of the front's middle cell is half a block before the middle of the wall
        Vec3 p = new Vec3(0.5, 0.5, 0.5).add(a.scale(right)).add(0, up, 0).add(f.scale(out - 0.5));
        BlockPos in = BlockPos.containing(p);
        for (int part = 0; part < CELLS; part++) {
            if (!LabyrinthRoundDoorBlock.cell(BlockPos.ZERO, facing, part).equals(in)) continue;
            return LabyrinthRoundDoorBlock.shape(shut, part, facing).toAabbs().stream().anyMatch(b -> b.contains(p.subtract(Vec3.atLowerCornerOf(in))));
        }
        throw new AssertionError(p + " is in no cell");
    }

    @Test
    void theWayThroughIsRound() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int y = -40; y < 40; y++) for (int x = -40; x < 40; x++) {
            double right = (x + 0.5) / 16, up = (y + 0.5) / 16, r = Math.hypot(x + 0.5, y + 0.5);
            for (double out : new double[]{-0.95, -0.6, -0.2, 0.2, 0.7, 0.95}) {
                String where = facing + " " + x + "," + y + " at " + out;
                boolean open = solid(false, facing, right, up, out);
                if (r < 36) assertTrue(!open, "in the way of the open door: " + where);
                if (r > 42) assertTrue(open, "a hole beside the tube: " + where);
                assertEquals(open || out > -0.5 && out < 0.5625, solid(true, facing, right, up, out), "shut, the leaf stands in the wall's middle: " + where);
            }
        }
    }

    @Test
    void theLeafSinksOnceAndClearsRowByRow() {
        assertEquals(0.0F, LabyrinthRoundDoorBlockEntity.depth(0));
        assertEquals(LabyrinthRoundDoorBlockEntity.DEPTH, LabyrinthRoundDoorBlockEntity.depth(LabyrinthRoundDoorBlockEntity.SINK), 1e-3F);
        assertEquals(LabyrinthRoundDoorBlockEntity.DEPTH, LabyrinthRoundDoorBlockEntity.depth(1000), 1e-3F);
        int last = LabyrinthRoundDoorBlockEntity.clearFrom(0);
        assertTrue(last > 2, "no row is clear while the leaf is up");
        for (int t = 1; t <= LabyrinthRoundDoorBlockEntity.SINK; t++) {
            float depth = LabyrinthRoundDoorBlockEntity.depth(t), top = 45.5F / 16 - depth;
            assertTrue(depth > LabyrinthRoundDoorBlockEntity.depth(t - 1), "down all the time, tick " + t);
            int from = LabyrinthRoundDoorBlockEntity.clearFrom(depth);
            assertTrue(from <= last, "a row does not shut again, tick " + t);
            if (t < LabyrinthRoundDoorBlockEntity.SINK) assertTrue(from - 0.5F >= top - 1e-3F, "row " + from + " opens before the leaf has left it, tick " + t);
            last = from;
        }
        assertEquals(-2, last, "at the end every row is clear");
    }

    @Test
    void everyStateHasItsModel() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        Path assets = root.resolve("src/main/resources/assets/mcslime");
        JsonObject variants = JsonParser.parseString(Files.readString(assets.resolve("blockstates/labyrinth_round_door.json"))).getAsJsonObject().getAsJsonObject("variants");
        List<String> facings = List.of("south", "west", "north", "east");
        int some = 0;
        for (String facing : facings) for (String gate : new String[]{"shut", "sinking", "open"}) for (int part = 0; part < CELLS; part++) {
            String state = "facing=" + facing + ",gate=" + gate + ",part=" + part;
            JsonObject v = variants.getAsJsonObject(state);
            assertTrue(v != null, state);
            String model = v.get("model").getAsString();
            assertTrue(Files.exists(assets.resolve("models/" + model.substring("mcslime:".length()) + ".json")), state + " " + model);
            if (model.endsWith("/empty")) continue;
            some++;
            assertEquals("mcslime:block/labyrinth_round_door/" + (gate.equals("shut") ? "shut_" : "open_") + part, model);
            assertEquals(90 * facings.indexOf(facing), v.has("y") ? v.get("y").getAsInt() : 0, state);
        }
        assertEquals(4 * 3 * CELLS, variants.size());
        assertEquals(4 * (46 + 32 + 32), some, "cells that show something");
    }
}
