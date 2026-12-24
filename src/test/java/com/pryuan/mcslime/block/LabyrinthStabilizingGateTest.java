package com.pryuan.mcslime.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The labyrinth's walk-through stabilizing gate: its cells, what stands in the way, and that every cell shows its own model. */
class LabyrinthStabilizingGateTest {
    private static final int CELLS = 98, RIGHT = 80, HIGH = 112, OUT = 48;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void itsCellsAreNineByFiveBySix() {
        assertEquals(CELLS, LabyrinthStabilizingGateBlock.CELLS.size());
        assertEquals(CELLS, new HashSet<>(LabyrinthStabilizingGateBlock.CELLS).size());
        assertEquals(Vec3i.ZERO, LabyrinthStabilizingGateBlock.CELLS.get(LabyrinthStabilizingGateBlock.MIDDLE));
        BlockPos middle = new BlockPos(7, 70, -3);
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int part = 0; part < CELLS; part++) {
            BlockPos d = LabyrinthStabilizingGateBlock.cell(middle, facing, part).subtract(middle);
            int out = d.getX() * facing.getStepX() + d.getZ() * facing.getStepZ();
            int right = d.getX() * facing.getCounterClockWise().getStepX() + d.getZ() * facing.getCounterClockWise().getStepZ();
            assertEquals(LabyrinthStabilizingGateBlock.CELLS.get(part), new Vec3i(right, d.getY(), out), facing + " " + part);
            assertTrue(Math.abs(right) <= 4 && Math.abs(out) <= 2 && d.getY() >= 0 && d.getY() < 6, facing + " " + part + " " + d);
        }
    }

    /** What stands in the way, px by px: [right of the middle + RIGHT][over the floor][before the middle + OUT]. */
    private static boolean[][][] solid(Direction facing) {
        boolean[][][] is = new boolean[2 * RIGHT][HIGH][2 * OUT];
        Vec3i r = facing.getCounterClockWise().getUnitVec3i(), f = facing.getUnitVec3i();
        for (int part = 0; part < CELLS; part++) {
            BlockPos at = LabyrinthStabilizingGateBlock.cell(BlockPos.ZERO, facing, part);
            for (AABB b : LabyrinthStabilizingGateBlock.shape(part, facing).toAabbs()) {
                for (int i = px(b.minX); i < px(b.maxX); i++) for (int k = px(b.minZ); k < px(b.maxZ); k++) for (int y = px(b.minY); y < px(b.maxY); y++) {
                    double x = at.getX() * 16 + i - 7.5, z = at.getZ() * 16 + k - 7.5;               // the px' middle, from the middle of the floor
                    is[RIGHT + (int) Math.floor(x * r.getX() + z * r.getZ())][at.getY() * 16 + y][OUT + (int) Math.floor(x * f.getX() + z * f.getZ())] = true;
                }
            }
        }
        return is;
    }

    private static int px(double blocks) {
        int px = (int) Math.round(blocks * 16);
        assertEquals(px, blocks * 16, 1e-6, "whole px");
        return px;
    }

    /** Whether somebody as big as a player (10 x 10 x 29 px) has room with their feet there. */
    private static boolean room(boolean[][][] solid, int right, int feet, int out) {
        for (int x = right - 5; x < right + 5; x++) for (int y = feet; y < feet + 29; y++) for (int z = out - 5; z < out + 5; z++) {
            if (Math.abs(z) < OUT && solid[RIGHT + x][y][OUT + z]) return false;
        }
        return true;
    }

    @Test
    void itIsTheSameFromAllSides() {
        boolean[][][] south = solid(Direction.SOUTH);
        for (Direction facing : Direction.Plane.HORIZONTAL) assertTrue(Arrays.deepEquals(south, solid(facing)), "turned to " + facing + " something else stands in the way");
        for (int x = 0; x < 2 * RIGHT; x++) for (int y = 0; y < HIGH; y++) for (int z = 0; z < 2 * OUT; z++) {
            assertEquals(south[x][y][z], south[2 * RIGHT - 1 - x][y][z], "left and right");
            assertEquals(south[x][y][z], south[x][y][2 * OUT - 1 - z], "front and back");
        }
    }

    /** One walks over both rollers and through the ring without a jump: no step is higher than 0.6 blocks. */
    @Test
    void theWayThroughNeedsNoJump() {
        boolean[][][] solid = solid(Direction.SOUTH);
        for (int right = -6; right <= 6; right++) {
            int feet = 0, most = 0;
            for (int out = OUT; out >= -OUT; out--) {
                int at = 0;
                while (at <= feet + 9 && !room(solid, right, at, out)) at++;
                assertTrue(at <= feet + 9, "stuck " + out + " px before the middle, " + right + " right of it, with the feet at " + feet);
                feet = at;
                most = Math.max(most, feet);
                if (out == 0) assertTrue(feet >= 18 && feet <= 24, "in the ring the feet are at " + feet);
            }
            assertEquals(0, feet, "down again on the other side");
            assertTrue(most <= 24, "as high as the ring's foot: " + most);
        }
    }

    /** Only the ring's hole is open: beside it and over it stand the cradle and the ring. */
    @Test
    void theHoleIsRound() {
        boolean[][][] solid = solid(Direction.SOUTH);
        for (int x = -RIGHT; x < RIGHT; x++) for (int y = 0; y < HIGH; y++) for (int z = -9; z < 9; z++) {
            double r = Math.hypot(x + 0.5, y + 0.5 - 46.5);
            boolean is = solid[RIGHT + x][y][OUT + z];
            if (r < 26) assertTrue(!is, "in the way through the ring: " + x + "," + y);
            if (r > 31 && r < 42 && Math.abs(z + 0.5) < 8) assertTrue(is, "a hole in the ring: " + x + "," + y);
            if (Math.abs(x + 0.5) > 17 && Math.abs(x + 0.5) < 54 && y < 17) assertTrue(is, "a hole beside the way: " + x + "," + y);
        }
        int cells = 0;
        for (Vec3i c : LabyrinthStabilizingGateBlock.CELLS) if (LabyrinthStabilizingGateBlock.inRing(c)) cells++;
        assertEquals(16, cells, "cells of the ring's hole");
    }

    @Test
    void everyStateHasItsModel() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        Path assets = root.resolve("src/main/resources/assets/mcslime"), models = assets.resolve("models/block/labyrinth_stabilizing_gate");
        JsonObject variants = JsonParser.parseString(Files.readString(assets.resolve("blockstates/labyrinth_stabilizing_gate.json"))).getAsJsonObject().getAsJsonObject("variants");
        List<String> facings = List.of("south", "west", "north", "east");
        Set<String> seen = new HashSet<>();
        for (String facing : facings) for (int part = 0; part < CELLS; part++) {
            String state = "facing=" + facing + ",part=" + part;
            Vec3i c = LabyrinthStabilizingGateBlock.CELLS.get(part);
            String name = ("c_" + c.getX() + "_" + c.getY() + "_" + c.getZ()).replace('-', 'm');
            boolean shows = Files.exists(models.resolve(name + ".json"));
            JsonObject v = variants.getAsJsonObject(state);
            assertTrue(v != null, state);
            assertEquals("mcslime:block/labyrinth_stabilizing_gate/" + (shows ? name : "empty"), v.get("model").getAsString(), state);
            assertEquals(shows ? 90 * facings.indexOf(facing) : 0, v.has("y") ? v.get("y").getAsInt() : 0, state);
            if (shows) seen.add(name);
        }
        assertEquals(4 * CELLS, variants.size());
        assertEquals(56, seen.size(), "cells that show something");
        try (var files = Files.list(models)) {
            assertEquals(57, files.count(), "a model that no cell shows");
        }
    }
}
