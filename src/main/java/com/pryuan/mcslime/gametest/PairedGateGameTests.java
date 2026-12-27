package com.pryuan.mcslime.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Doors with a switch of their own ({@link RisingRoute.Door}, 2026-12-27), standing where the buildings' tables have them: the Terrarium's jungle
 * and the Dreamland's lighthouse gate and rotunda. Each test has a place of its own far from the others', for the buildings are wide.
 */
final class PairedGateGameTests {
    private PairedGateGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** A building's mechanisms, as its table lists them. */
    static List<JsonObject> mechs(String building) {
        try (InputStream in = PairedGateGameTests.class.getResourceAsStream("/data/mcslime/structure/sr2_bld/" + building + "_mechs.json")) {
            JsonArray all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("mechs");
            return all.asList().stream().map(e -> e.getAsJsonObject()).toList();
        } catch (IOException e) {
            throw new IllegalStateException(building, e);
        }
    }

    static BlockPos place(JsonObject mech, String key) {
        JsonArray a = mech.getAsJsonArray(key);
        return BlockPos.containing(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    static JsonObject one(String building, String kind) {
        return mechs(building).stream().filter(m -> m.get("kind").getAsString().startsWith(kind)).findFirst().orElseThrow(() -> new IllegalStateException("no " + kind + " in " + building));
    }

    /** A copper gate's first cell, from the middle of its doorway that the table gives. */
    private static BlockPos origin(JsonObject gate, int turn) {
        JsonArray c = gate.getAsJsonArray("centre");
        double x = c.get(0).getAsDouble(), z = c.get(2).getAsDouble();
        int y = c.get(1).getAsInt();
        return switch (turn) {
            case 0 -> new BlockPos(Mth.floor(x - 1.5), y, Mth.floor(z));
            case 2 -> new BlockPos(Mth.floor(x), y, Mth.floor(z + 1.5));
            default -> LabyrinthCopperGateBlock.step(BlockPos.containing(x, y, z), turn, -1);
        };
    }

    private static LabyrinthCopperGateBlock gate() {
        return McSlimeBlocks.LABYRINTH_COPPER_GATE.get();
    }

    private static void lay(ServerLevel level, Map<BlockPos, BlockState> laid, Map<BlockPos, BlockState> cells) {
        cells.forEach((p, s) -> level.setBlock(p, s, QUIET));
        laid.putAll(cells);
    }

    private static void end(GameTestHelper helper, RisingRoute route, Map<BlockPos, BlockState> laid, String wrong, Runnable done) {
        RisingRoutes.TEST.removeIf(t -> t.route() == route);
        RisingRoutes.forget(route);
        laid.keySet().forEach(p -> helper.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), QUIET));
        if (wrong != null) helper.fail(wrong);
        else done.run();
    }

    /** Each of the jungle's five buttons opens its own gate and no other; a button of no route opens the gate of no route near it, and none of these. */
    static void eachItsOwn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(0, 100, 1500), by = helper.absolutePos(rel).subtract(new BlockPos(439, 144, -56));
        RisingRoute route = RisingRoute.TERRARIUM_JUNGLE.moved(by);
        Map<String, BlockPos> gates = new TreeMap<>(), buttons = new TreeMap<>();
        Map<BlockPos, BlockState> laid = new HashMap<>();
        // by the same rules as ever, for they are in no route
        BlockPos looseGate = new BlockPos(434, 156, -66).offset(by), looseButton = new BlockPos(440, 156, -60).offset(by);
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 36, () -> {
            for (String building : List.of("terr_jungle", "terr_play", "terr_lab")) for (JsonObject m : mechs(building)) {
                String kind = m.get("kind").getAsString();
                if (kind.startsWith("labyrinth_copper_gate")) {
                    String block = m.get("block").getAsString();
                    int turn = block.charAt(block.indexOf("turn=") + 5) - '0';
                    BlockPos at = origin(m, turn).offset(by);
                    gates.put(m.get("flag").getAsString(), at);
                    lay(level, laid, gate().cells(at, turn));
                } else if (kind.startsWith("floor_button")) {
                    BlockPos at = place(m, "mod").offset(by), was = buttons.put(m.get("flag").getAsString(), at);
                    if (was != null && !was.equals(at)) wrong[0] = "two buildings have the same button at " + was + " and " + at;
                    lay(level, laid, McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(at.offset(-2, 0, -2), Direction.NORTH, false));
                }
            }
            lay(level, laid, gate().cells(looseGate, 0));
            lay(level, laid, McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(looseButton.offset(-2, 0, -2), Direction.NORTH, false));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }, (t, done) -> {
            int turn = t / 5 - 5;                                                        // 25: the loose button; 30 on: the five
            if (t % 5 == 0 && turn >= 0 && turn <= 5 && wrong[0] == null) {
                List<String> order = List.of("e", "d", "c", "b", "a");
                if (gates.size() != 5 || buttons.size() != 5) wrong[0] = "the tables have " + gates.size() + " gates and " + buttons.size() + " buttons with a flag";
                BlockPos press = turn == 0 ? looseButton : buttons.get("switch:terr_jungle_" + order.get(turn - 1));
                if (wrong[0] == null && !LabyrinthFloorButtonBlock.press(level, press)) wrong[0] = "the button could not be pressed: " + press.subtract(by);
                if (wrong[0] == null && level.getBlockState(looseGate).getValue(LabyrinthCopperGateBlock.GATE) == Gate.SHUT) wrong[0] = "the button of no route should open the gate near it";
                for (int i = 0; i < 5 && wrong[0] == null; i++) {
                    boolean shut = level.getBlockState(gates.get("switch:terr_jungle_" + order.get(i))).getValue(LabyrinthCopperGateBlock.GATE) == Gate.SHUT;
                    if (shut != i >= turn) wrong[0] = "after " + turn + " of the five buttons (" + order + ") gate " + order.get(i) + " is " + (shut ? "shut" : "open");
                }
            }
            if (t < 50 + LabyrinthCopperGateBlockEntity.SINK + 5 && wrong[0] == null) return;
            for (BlockPos g : gates.values()) if (wrong[0] == null && (level.getBlockState(g).getValue(LabyrinthCopperGateBlock.GATE) != Gate.OPEN || !level.getBlockState(g).getCollisionShape(level, g).isEmpty())) wrong[0] = "the gate should be down: " + level.getBlockState(g);
            end(helper, route, laid, wrong[0], done);
        });
    }

    /** The lighthouse gate takes the light of both orbs; of a world where both shone before the gate was there it opens by itself. */
    static void bothOrbs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(0, 100, 1700), by = helper.absolutePos(rel).subtract(new BlockPos(-226, 143, -112));
        RisingRoute real = RisingRoute.DREAM_LIGHTHOUSE_GATE.moved(by);
        RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), real.doors(), List.of(), List.of(), List.of(), List.of(), List.of(), real.all(), List.of());
        List<BlockPos> orbs = new java.util.ArrayList<>();
        BlockPos at = place(one("dream_lighthouse_gate", "labyrinth_copper_gate"), "mod").offset(by);
        Map<BlockPos, BlockState> laid = new HashMap<>();
        String[] wrong = {null};
        Consumer<BlockPos> light = orb -> ((LightOrbBlockEntity) level.getBlockEntity(orb)).addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
        PrismaPlortGameTests.whenLive(helper, rel, 24, () -> {
            for (JsonObject m : mechs("dream_lighthouse_gate")) {
                if (!m.get("kind").getAsString().startsWith("light_orb")) continue;
                BlockPos orb = place(m, "mod").offset(by);
                level.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), Block.UPDATE_ALL);
                laid.put(orb, level.getBlockState(orb));
                ((LightOrbBlockEntity) level.getBlockEntity(orb)).setGateId(m.get("gate_id").getAsString());
                orbs.add(orb);
            }
            lay(level, laid, gate().cells(at, 2));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }, (t, done) -> {
            if (t == 5 && orbs.size() != 2) wrong[0] = "the table has " + orbs.size() + " orbs";
            if (t == 5 && wrong[0] == null) light.accept(orbs.get(0));
            if (t == 30 && wrong[0] == null) {
                if (level.getBlockState(at).getValue(LabyrinthCopperGateBlock.GATE) != Gate.SHUT) wrong[0] = "one orb should not open the gate";
                light.accept(orbs.get(1));
                if (wrong[0] == null && level.getBlockState(at).getValue(LabyrinthCopperGateBlock.GATE) != Gate.SINKING) wrong[0] = "the second orb should open the gate at once";
            }
            if (t == 105 && wrong[0] == null) {
                if (level.getBlockState(at).getValue(LabyrinthCopperGateBlock.GATE) != Gate.OPEN) wrong[0] = "the gate should be down";
                RisingRoutes.forget(route);
                gate().cells(at, 2).keySet().forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET));
                lay(level, laid, gate().cells(at, 2));
            }
            if (t == 127 && wrong[0] == null && level.getBlockState(at).getValue(LabyrinthCopperGateBlock.GATE) == Gate.SHUT) wrong[0] = "a gate that is put there later should open at the next look";
            if (t < 128 && wrong[0] == null) return;
            end(helper, route, laid, wrong[0], done);
        });
    }

    /** The landing's button opens the rotunda's bronze door, 47 blocks off, and leaves a gate beside itself that has another flag alone. */
    static void farOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(0, 100, 1900), by = helper.absolutePos(rel).subtract(new BlockPos(-344, 151, -98));
        RisingRoute real = RisingRoute.DREAM_ROTUNDA.moved(by);
        BlockPos button = place(one("dream_lighthouse_landing", "labyrinth_floor_button"), "middle_mod").offset(by), door = real.doors().getFirst().at(), beside = button.offset(8, 0, 0);
        List<RisingRoute.Door> doors = List.of(real.doors().getFirst(), new RisingRoute.Door(beside, "switch:test_never"));
        RisingRoute route = new RisingRoute(real.switches(), List.of(), List.of(), doors, List.of(), List.of());
        Map<BlockPos, BlockState> laid = new HashMap<>();
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 30, () -> {
            Map<BlockPos, BlockState> cells = McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get().cells(door, Direction.NORTH);
            BlockPos corner = cells.keySet().stream().reduce(BlockPos::min).orElseThrow(), table = place(one("dream_rotunda", "labyrinth_bronze_door"), "mod").offset(by);
            if (!corner.equals(table)) wrong[0] = "the door's low corner is at " + corner.subtract(by) + ", the rotunda has it at " + table.subtract(by);
            lay(level, laid, cells);
            lay(level, laid, McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button.offset(-2, 0, -2), Direction.NORTH, false));
            lay(level, laid, gate().cells(beside, 0));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }, (t, done) -> {
            if (t == 25 && wrong[0] == null) {
                if (level.getBlockState(door).getValue(LabyrinthCopperGateBlock.GATE) != Gate.SHUT) wrong[0] = "the door should be shut before";
                else if (!LabyrinthFloorButtonBlock.press(level, button)) wrong[0] = "the button could not be pressed";
                else if (level.getBlockState(door).getValue(LabyrinthCopperGateBlock.GATE) != Gate.SINKING) wrong[0] = "the button should open the door at once";
            }
            if (t < 80 && wrong[0] == null) return;
            if (wrong[0] == null && (level.getBlockState(door).getValue(LabyrinthCopperGateBlock.GATE) != Gate.OPEN || !level.getBlockState(door).getCollisionShape(level, door).isEmpty())) wrong[0] = "the door should be open: " + level.getBlockState(door);
            if (wrong[0] == null && level.getBlockState(beside).getValue(LabyrinthCopperGateBlock.GATE) != Gate.SHUT) wrong[0] = "the gate beside the button has another flag and should stay shut";
            end(helper, route, laid, wrong[0], done);
        });
    }
}
