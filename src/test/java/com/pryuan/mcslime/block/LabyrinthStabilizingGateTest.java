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
    private static final int RIGHT = 80, HIGH = 112, OUT = 48;

    /** What to expect of either gate; in px where nothing else is said. */
    private enum Gate {
        LARGE(LabyrinthStabilizingGateBlock.LARGE, "labyrinth_stabilizing_gate", 98, 4, 6, 16, 56, 18, 24), SMALL(LabyrinthStabilizingGateBlock.SMALL, "labyrinth_stabilizing_gate_small", 54, 3, 4, 7, 34, 12, 16);

        final LabyrinthStabilizingGateBlock.Size size;
        final String name;
        /** How many cells it has, how far they reach to a side and up, how many belong to the ring's hole, how many show something; the lowest and highest place for the feet in the ring. */
        final int cells, side, high, hole, shown, low, most;

        Gate(LabyrinthStabilizingGateBlock.Size size, String name, int cells, int side, int high, int hole, int shown, int low, int most) {
            this.size = size;
            this.name = name;
            this.cells = cells;
            this.side = side;
            this.high = high;
            this.hole = hole;
            this.shown = shown;
            this.low = low;
            this.most = most;
        }
    }

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void itsCellsAreInThatBox() {
        for (Gate g : Gate.values()) {
            assertEquals(g.cells, g.size.cells.size());
            assertEquals(g.cells, new HashSet<>(g.size.cells).size());
            assertEquals(Vec3i.ZERO, g.size.cells.get(g.size.middle));
            BlockPos middle = new BlockPos(7, 70, -3);
            for (Direction facing : Direction.Plane.HORIZONTAL) for (int part = 0; part < g.cells; part++) {
                BlockPos d = g.size.cell(middle, facing, part).subtract(middle);
                int out = d.getX() * facing.getStepX() + d.getZ() * facing.getStepZ();
                int right = d.getX() * facing.getCounterClockWise().getStepX() + d.getZ() * facing.getCounterClockWise().getStepZ();
                assertEquals(g.size.cells.get(part), new Vec3i(right, d.getY(), out), g + " " + facing + " " + part);
                assertTrue(Math.abs(right) <= g.side && Math.abs(out) <= 2 && d.getY() >= 0 && d.getY() < g.high, g + " " + facing + " " + part + " " + d);
            }
        }
    }

    /** What stands in the way, px by px: [right of the middle + RIGHT][over the floor][before the middle + OUT]. */
    private static boolean[][][] solid(Gate g, Direction facing) {
        boolean[][][] is = new boolean[2 * RIGHT][HIGH][2 * OUT];
        Vec3i r = facing.getCounterClockWise().getUnitVec3i(), f = facing.getUnitVec3i();
        for (int part = 0; part < g.cells; part++) {
            BlockPos at = g.size.cell(BlockPos.ZERO, facing, part);
            for (AABB b : g.size.shape(part, facing).toAabbs()) {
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
        for (Gate g : Gate.values()) {
            boolean[][][] south = solid(g, Direction.SOUTH);
            for (Direction facing : Direction.Plane.HORIZONTAL) assertTrue(Arrays.deepEquals(south, solid(g, facing)), g + " turned to " + facing + " something else stands in the way");
            for (int x = 0; x < 2 * RIGHT; x++) for (int y = 0; y < HIGH; y++) for (int z = 0; z < 2 * OUT; z++) {
                assertEquals(south[x][y][z], south[2 * RIGHT - 1 - x][y][z], g + " left and right");
                assertEquals(south[x][y][z], south[x][y][2 * OUT - 1 - z], g + " front and back");
            }
        }
    }

    /** One walks over both rollers and through the ring without a jump: no step is higher than 0.6 blocks. */
    @Test
    void theWayThroughNeedsNoJump() {
        for (Gate g : Gate.values()) {
            boolean[][][] solid = solid(g, Direction.SOUTH);
            for (int right = -6; right <= 6; right++) {
                int feet = 0, most = 0;
                for (int out = OUT; out >= -OUT; out--) {
                    int at = 0;
                    while (at <= feet + 9 && !room(solid, right, at, out)) at++;
                    assertTrue(at <= feet + 9, g + " stuck " + out + " px before the middle, " + right + " right of it, with the feet at " + feet);
                    feet = at;
                    most = Math.max(most, feet);
                    if (out == 0) assertTrue(feet >= g.low && feet <= g.most, g + " in the ring the feet are at " + feet);
                }
                assertEquals(0, feet, g + " down again on the other side");
                assertTrue(most <= g.most, g + " as high as the ring's foot: " + most);
            }
        }
    }

    /** Only the ring's hole is open: beside it and over it stand the cradle and the ring. */
    @Test
    void theHoleIsRound() {
        for (Gate g : Gate.values()) {
            boolean[][][] solid = solid(g, Direction.SOUTH);
            float k = g.size.scale;
            for (int x = -RIGHT; x < RIGHT; x++) for (int y = 0; y < HIGH; y++) for (int z = -9; z < 9; z++) {
                double r = Math.hypot(x + 0.5, y + 0.5 - 46.5 * k);
                boolean is = solid[RIGHT + x][y][OUT + z];
                if (r < 28.4 * k - 2.4) assertTrue(!is, g + " in the way through the ring: " + x + "," + y);
                if (r > 28.4 * k + 2.6 && r < 45 * k - 3 && Math.abs(z + 0.5) < (g == Gate.LARGE ? 8 : 7)) assertTrue(is, g + " a hole in the ring: " + x + "," + y);
                if (Math.abs(x + 0.5) > 17 * k && Math.abs(x + 0.5) < 54 * k && y < 17 * k - 1) assertTrue(is, g + " a hole beside the way: " + x + "," + y);
                if (g == Gate.SMALL && is) assertTrue(y < 64, "it is four blocks high");
            }
            int cells = 0;
            for (Vec3i c : g.size.cells) if (g.size.inRing(c)) cells++;
            assertEquals(g.hole, cells, g + " cells of the ring's hole");
        }
    }

    /** Through whichever cell of the hole a plort flies, one of the cells it touches notices it. */
    @Test
    void nothingSlipsThroughTheHole() {
        for (Gate g : Gate.values()) {
            double k = g.size.scale, middle = 46.5 * k;
            for (int x = -30; x <= 30; x++) for (int y = 0; y < 80; y++) {                       // a plort's box: 4 px wide and high, its middle at x and y
                double far = Math.max(Math.hypot(Math.abs(x) + 2, y + 2 - middle), Math.hypot(Math.abs(x) + 2, y - 2 - middle));
                if (far > 28.4 * k) continue;
                boolean seen = false;
                for (Vec3i c : g.size.cells) {
                    if (g.size.inRing(c) && x + 2 > 16 * c.getX() - 8 && x - 2 < 16 * c.getX() + 8 && y + 2 > 16 * c.getY() && y - 2 < 16 * c.getY() + 16) seen = true;
                }
                assertTrue(seen, g + " a plort flies through unseen at " + x + "," + y);
            }
        }
    }

    @Test
    void everyStateHasItsModel() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        Path assets = root.resolve("src/main/resources/assets/mcslime");
        List<String> facings = List.of("south", "west", "north", "east");
        for (Gate g : Gate.values()) {
            Path models = assets.resolve("models/block/" + g.name);
            JsonObject variants = JsonParser.parseString(Files.readString(assets.resolve("blockstates/" + g.name + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            Set<String> seen = new HashSet<>();
            for (String facing : facings) for (int part = 0; part < g.cells; part++) {
                String state = "facing=" + facing + ",part=" + part;
                Vec3i c = g.size.cells.get(part);
                String name = ("c_" + c.getX() + "_" + c.getY() + "_" + c.getZ()).replace('-', 'm');
                boolean shows = Files.exists(models.resolve(name + ".json"));
                JsonObject v = variants.getAsJsonObject(state);
                assertTrue(v != null, g + " " + state);
                assertEquals("mcslime:block/" + g.name + "/" + (shows ? name : "empty"), v.get("model").getAsString(), state);
                assertEquals(shows ? 90 * facings.indexOf(facing) : 0, v.has("y") ? v.get("y").getAsInt() : 0, g + " " + state);
                if (shows) seen.add(name);
            }
            assertEquals(4 * g.cells, variants.size());
            assertEquals(g.shown, seen.size(), g + " cells that show something");
            try (var files = Files.list(models)) {
                assertEquals(g.shown + 1, files.count(), g + " a model that no cell shows");
            }
        }
    }
}
