package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.SiloBlock.Part;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The ranch's machines can be clicked where their models show something to click, and their shapes turn with them. */
class RanchShapesTest {
    private static final BlockPos LOW = new BlockPos(40, 70, -30);
    private static final List<SiloBlock.Cell> HALVES = List.of(SiloBlock.Cell.LOWER, SiloBlock.Cell.UPPER);

    private static BlockState silo(Direction facing, int ports, SiloBlock.Cell half) {
        return McSlimeBlocks.SILO.get().defaultBlockState().setValue(SiloBlock.FACING, facing).setValue(SiloBlock.PORTS, ports).setValue(SiloBlock.CELL, half);
    }

    /** A place before a side of the silo: px from its middle to the right, px up, px out from its axis. */
    private static Vec3 place(Direction side, double right, double up, double out) {
        return Vec3.atBottomCenterOf(LOW).add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(right / 16)).add(0, up / 16, 0)
                .add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(out / 16));
    }

    /** What someone hits who stands two blocks before a side of the silo and looks straight at this place of it: px from its middle to the right, px up. */
    private static SiloBlock.Spot click(Direction facing, int ports, Direction side, double right, double up) {
        return look(facing, ports, place(side, right, up, 40), place(side, right, up, 0));
    }

    /** Which part of the silo a look from one place to another hits. */
    private static SiloBlock.Spot look(Direction facing, int ports, Vec3 from, Vec3 to) {
        BlockHitResult first = null;
        BlockState hit = null;
        for (SiloBlock.Cell half : HALVES) {
            BlockPos pos = half == SiloBlock.Cell.LOWER ? LOW : LOW.above();
            BlockState state = silo(facing, ports, half);
            BlockHitResult r = state.getShape(EmptyBlockGetter.INSTANCE, pos).clip(from, to, pos);
            if (r != null && (first == null || r.getLocation().distanceToSqr(from) < first.getLocation().distanceToSqr(from))) {
                first = r;
                hit = state;
            }
        }
        assertNotNull(first, "nothing there to click between " + from + " and " + to);
        return SiloBlock.spot(hit, first.getBlockPos(), first, from);
    }

    private static final Part[] ROWS = {Part.BEFORE, Part.CHOSEN, Part.NEXT};

    @Test
    void everyPlaceOfTheSiloIsKnown() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            Direction side = facing;
            for (int port = 0; port < 4; port++, side = side.getClockWise()) {
                String what = "silo to the " + facing + " with " + ports + " ports, side " + port;
                if (port >= ports) {
                    for (double up : new double[]{5, 10, 13, 19}) assertEquals(new SiloBlock.Spot(-1, Part.TANK), click(facing, ports, side, 0, up), what);
                    continue;
                }
                for (int row = 0; row < ROWS.length; row++) for (double right : new double[]{-2.8, 0, 2.8}) for (double up : new double[]{0.1, 1, 1.9}) {
                    assertEquals(new SiloBlock.Spot(port, ROWS[row]), click(facing, ports, side, right, SiloBlock.BUTTON_Y[row] + up), what + ", row " + row);
                }
                assertEquals(new SiloBlock.Spot(port, Part.TANK), click(facing, ports, side, 0, 19), what + ": the panel's upper edge is a part of the tank");
                assertEquals(new SiloBlock.Spot(port, Part.BUTTON), click(facing, ports, side, 0, 5), what + ": the button is on the little body under the screen");
                assertEquals(new SiloBlock.Spot(port, Part.TANK), click(facing, ports, side, 5.5, 13), what + ": the tank beside it");
                assertEquals(new SiloBlock.Spot(port, Part.TANK), look(facing, ports, place(side, 2, 60, 9), place(side, 2, 8, 1)), what + ": the dome from above, seen from this side");
            }
        }
    }

    /** The little body before a panel hides a part of its lowest row from someone who stands there and looks down at it. The row is found all the same. */
    @Test
    void aPlayerWhoStandsBeforeTheSiloReachesEveryRow() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            Direction side = facing;
            for (int port = 0; port < ports; port++, side = side.getClockWise()) {
                for (int row = 0; row < ROWS.length; row++) for (double away : new double[]{20, 40, 64}) for (double aside : new double[]{-16, 0, 16}) for (double up : new double[]{0.3, 1.1, 1.8}) {
                    Vec3 eye = place(side, aside, 1.62 * 16, 8 + away), cell = place(side, 0, SiloBlock.BUTTON_Y[row] + up, 8);
                    assertEquals(new SiloBlock.Spot(port, ROWS[row]), look(facing, ports, eye, cell.add(cell.subtract(eye).scale(0.05))),
                            "silo to the " + facing + " with " + ports + " ports, port " + port + ", row " + row + ", from " + away + " px away and " + aside + " px aside, " + up + " px up on it");
                }
            }
        }
    }

    @Test
    void theSiloGrowsWithItsPorts() {
        double before = 0;
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            double top = silo(Direction.NORTH, ports, SiloBlock.Cell.UPPER).getShape(EmptyBlockGetter.INSTANCE, LOW.above()).max(Direction.Axis.Y);
            assertTrue(top > before && top < 1, ports + " ports: " + top);
            before = top;
        }
    }

    /** A machine's front, its screen's slab and its back turn round with FACING, and none reaches out of its own block; the harvester alone stands 2 px out of it. */
    @Test
    void theShapesTurnWithTheMachines() {
        for (var block : List.of(McSlimeBlocks.AUTO_FEEDER, McSlimeBlocks.PLORT_COLLECTOR, McSlimeBlocks.SLIME_MUSIC_BOX, McSlimeBlocks.HARVESTER)) {
            double out = block == McSlimeBlocks.HARVESTER ? 2 / 16.0 : 1e-6;
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
                VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, LOW);
                AABB box = shape.bounds();
                assertTrue(box.minX > -out && box.minZ > -out && box.maxX < 1 + out && box.maxZ < 1 + out && box.minY > -1e-6, state + ": " + box);
                Direction f = state.getValue(DynamicZoneBlock.FACING);
                AABB south = state.setValue(DynamicZoneBlock.FACING, Direction.SOUTH).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds();
                double front = switch (f) { case SOUTH -> box.maxZ; case NORTH -> 1 - box.minZ; case EAST -> box.maxX; default -> 1 - box.minX; };
                assertEquals(south.maxZ, front, 1e-6, state.toString());
            }
        }
    }

    /** What one bumps into and clicks on is as large as what one sees: both sizes of the market link against their models. */
    @Test
    void theMarketLinksAreAsLargeAsTheyLook() throws IOException {
        BlockState link = McSlimeBlocks.MARKET_LINK.get().defaultBlockState();
        AABB small = link.setValue(MarketLinkBlock.HALF, MarketLinkBlock.Half.SMALL).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds();
        AABB tall = link.setValue(MarketLinkBlock.HALF, MarketLinkBlock.Half.LOWER).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds()
                .minmax(link.setValue(MarketLinkBlock.HALF, MarketLinkBlock.Half.UPPER).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds().move(0, 1, 0));
        same(model("market_link_shell"), small);
        same(model("market_link_tall").move(0, 1, 0), tall);          // its upper half draws it
        assertTrue(tall.getYsize() > 2.4 && tall.getXsize() > 1.7, "SR2's size: " + tall);
    }

    /** So are the machines of one block, which stand a little out of it since the user had them made as large as SR2's (2026-12-26). */
    @Test
    void theSmallMachinesAreAsLargeAsTheyLook() throws IOException {
        for (var m : Map.of("plort_intake", McSlimeBlocks.PLORT_INTAKE, "garden_dome", McSlimeBlocks.GARDEN_DOME, "refinery_link_shell", McSlimeBlocks.REFINERY_LINK).entrySet()) {
            same(model(m.getKey()), m.getValue().get().defaultBlockState().getShape(EmptyBlockGetter.INSTANCE, LOW).bounds());
        }
        same(model("harvester"), McSlimeBlocks.HARVESTER.get().defaultBlockState().setValue(DynamicZoneBlock.FACING, Direction.NORTH).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds());
    }

    /**
     * Put together, the refinery is as large as it was from the first day on: it fills its three blocks each way, never more, and its chimneys end at 3.5.
     * (The user, 2026-12-27: it is to keep its old size.) Its smoke rises from where they end.
     */
    @Test
    void theRefineryFillsItsBlocks() throws IOException {
        AABB body = model("refinery_formed_body").move(0, 1, 0), chimneys = model("refinery_formed_chimneys").move(0, 2, 0);          // drawn by the middle block and the one over it
        assertTrue(body.minX >= -1 && body.maxX <= 2 && body.minZ >= -1 && body.maxZ <= 2 && body.minY > -0.01, "outside its blocks: " + body);
        assertTrue(body.getXsize() > 2.85 && body.getZsize() > 2.85, "too narrow: " + body);
        assertEquals(3.0, body.maxY, 0.05, "the body's height");
        assertEquals(3.5, chimneys.maxY, 0.1, "the chimneys' height");
        assertEquals(chimneys.maxY, 1 + RefineryBlock.SMOKE_UP, 0.1, "the smoke's height");
        assertTrue(RefineryBlock.SMOKE_OUT > 0.9 && RefineryBlock.SMOKE_OUT < chimneys.maxZ - 0.5, "the smoke's place: " + chimneys);
    }

    private static void same(AABB seen, AABB felt) {
        for (Direction.Axis a : Direction.Axis.values()) {
            assertEquals(seen.min(a), felt.min(a), 1.2 / 16, "from, " + a + ": " + seen + " against " + felt);
            assertEquals(seen.max(a), felt.max(a), 1.2 / 16, "to, " + a + ": " + seen + " against " + felt);
        }
    }

    /** The room that a model takes, in blocks. */
    private static AABB model(String name) throws IOException {
        AABB all = null;
        try (Reader in = new InputStreamReader(RanchShapesTest.class.getResourceAsStream("/assets/mcslime/models/block/" + name + ".json"), StandardCharsets.UTF_8)) {
            for (JsonElement q : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements")) {
                JsonObject e = q.getAsJsonObject(), r = e.getAsJsonObject("rotation");
                Vector3f from = vector(e, "from"), to = vector(e, "to"), about = r == null ? new Vector3f() : vector(r, "origin");
                Matrix3f turn = new Matrix3f();
                if (r != null && r.has("axis")) {
                    float by = (float) Math.toRadians(r.get("angle").getAsFloat());
                    switch (r.get("axis").getAsString()) { case "x" -> turn.rotateX(by); case "y" -> turn.rotateY(by); default -> turn.rotateZ(by); }
                } else if (r != null) {
                    turn.rotateZYX(angle(r, "z"), angle(r, "y"), angle(r, "x"));
                }
                for (int c = 0; c < 8; c++) {
                    Vector3f p = new Vector3f((c & 1) == 0 ? from.x : to.x, (c & 2) == 0 ? from.y : to.y, (c & 4) == 0 ? from.z : to.z).sub(about).mul(turn).add(about).div(16);
                    AABB one = new AABB(p.x, p.y, p.z, p.x, p.y, p.z);
                    all = all == null ? one : all.minmax(one);
                }
            }
        }
        return all;
    }

    private static float angle(JsonObject r, String axis) { return r.has(axis) ? (float) Math.toRadians(r.get(axis).getAsFloat()) : 0; }

    private static Vector3f vector(JsonObject e, String of) {
        JsonArray v = e.getAsJsonArray(of);
        return new Vector3f(v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat());
    }

    /** No machine takes light away from itself, whichever way it stands; the refinery's plain blocks still do. */
    @Test
    void daylightReachesEveryMachine() {
        for (var block : List.of(McSlimeBlocks.AUTO_FEEDER, McSlimeBlocks.PLORT_COLLECTOR, McSlimeBlocks.SLIME_MUSIC_BOX, McSlimeBlocks.HARVESTER, McSlimeBlocks.PLORT_INTAKE,
                McSlimeBlocks.GARDEN_DOME, McSlimeBlocks.PLORT_PRICE_SIGN, McSlimeBlocks.MARKET_LINK, McSlimeBlocks.REFINERY_LINK, McSlimeBlocks.SILO)) {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) assertEquals(0, dampening(state), state.toString());
        }
        for (BlockState state : McSlimeBlocks.REFINERY.get().getStateDefinition().getPossibleStates()) {
            assertEquals(state.getValue(RefineryBlock.FORMED) ? 0 : 1, dampening(state), state.toString());
        }
        for (var part : List.of(McSlimeBlocks.REFINERY_CASING, McSlimeBlocks.REFINERY_BASE)) {
            for (BlockState state : part.get().getStateDefinition().getPossibleStates()) {
                assertEquals(state.getValue(RefineryPartBlock.VISUAL) == RefineryPartBlock.FormedVisual.NONE ? 1 : 0, dampening(state), state.toString());
            }
        }
    }

    /** The levels of daylight a block takes away, worked out here: without the game's own start the state still says 0. */
    private static int dampening(BlockState state) {
        state.initCache();
        return state.getLightDampening();
    }
}
