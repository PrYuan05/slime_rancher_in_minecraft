package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchFlow;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** The way from the switch room to the core: the button, the door in the well, the rainbow ball, the two bridges, and the jump down to the islands (2026-12-25). */
final class RisingRouteGameTests {
    private RisingRouteGameTests() {}

    private static final Identifier BRIDGE = McSlimeMod.id("sr2_bld/core_road_bridge1");

    /** A short way of its own: a button at {@code c}, a ball 8 blocks east of it, and the road's first bridge to the north, under them. */
    private record Way(ServerLevel level, BlockPos c, RisingRoute route, String room, String road, Map<BlockPos, BlockState> bridge, List<ChunkPos> forced) {
        static Way at(GameTestHelper helper, int y, String name) {
            ServerLevel level = helper.getLevel();
            BlockPos c = helper.absolutePos(new BlockPos(0, y, 0)), low = c.offset(-8, -12, -44);
            String room = "link:test_" + name + "_" + level.getGameTime(), road = "switch:test_" + name + "_" + level.getGameTime();
            Map<BlockPos, BlockState> bridge = blocks(BRIDGE, low);
            List<ChunkPos> forced = new ArrayList<>();
            ChunkPos.rangeClosed(ChunkPos.containing(low), ChunkPos.containing(c.offset(16, 0, 8))).forEach(p -> {
                level.getChunk(p.x(), p.z());
                if (level.setChunkForced(p.x(), p.z(), true)) forced.add(p);
            });
            RisingRoute route = new RisingRoute(
                    List.of(new RisingRoute.Switch(c.offset(2, 0, 2), room), new RisingRoute.Switch(c.offset(10, 0, 0), road)),
                    List.of(new RisingRoute.Ball(c.offset(10, 0, 0), room, road)), List.of(new RisingRoute.Door(c.offset(4, 6, 0), room)),
                    List.of(new RisingRoute.Rise(BRIDGE, low, road, Direction.NORTH)), List.of());
            Way way = new Way(level, c, route, room, road, bridge, forced);
            way.clear();
            return way;
        }

        BlockPos ball() {
            return c.offset(10, 0, 0);
        }

        private void clear() {
            for (BlockPos p : bridge.keySet()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(12, 8, 5))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }

        /** How many of the bridge's blocks are there, of those {@code which} picks. */
        long there(Predicate<BlockPos> which) {
            return bridge.entrySet().stream().filter(e -> which.test(e.getKey()) && level.getBlockState(e.getKey()) == e.getValue()).count();
        }

        void end() {
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            clear();
            for (ChunkPos p : forced) level.setChunkForced(p.x(), p.z(), false);
        }
    }

    /** A structure file's blocks, air left out, with its low corner at {@code low}. */
    private static Map<BlockPos, BlockState> blocks(Identifier structure, BlockPos low) {
        CompoundTag tag;
        try (InputStream in = RisingRouteGameTests.class.getResourceAsStream("/data/" + structure.getNamespace() + "/structure/" + structure.getPath() + ".nbt")) {
            CompoundTag file = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            tag = DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), file, NbtUtils.getDataVersion(file, 500));   // as the game reads it: older files name their blocks differently
        } catch (IOException e) {
            throw new IllegalStateException(structure.toString(), e);
        }
        List<BlockState> palette = new ArrayList<>();
        for (var t : tag.getListOrEmpty("palette")) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, (CompoundTag) t));
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (var t : tag.getListOrEmpty("blocks")) {
            CompoundTag b = (CompoundTag) t;
            ListTag at = b.getListOrEmpty("pos");
            BlockState state = palette.get(b.getIntOr("state", 0));
            if (!state.isAir()) out.put(low.offset(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), state);
        }
        if (out.isEmpty()) throw new IllegalStateException("no blocks read from " + structure);
        return out;
    }

    /** The button brings up the ball and no bridge; the ball brings up the bridge, near end first. */
    static void opens(GameTestHelper helper) {
        Way w = Way.at(helper, 270, "rising_opens");
        ServerLevel level = w.level;
        McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(w.c, Direction.NORTH, false).forEach((p, s) -> level.setBlock(p, s, 3));
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, w.route));
        int near = w.bridge.keySet().stream().mapToInt(BlockPos::getZ).max().orElseThrow(), far = w.bridge.keySet().stream().mapToInt(BlockPos::getZ).min().orElseThrow();
        String[] wrong = {null};
        helper.runAfterDelay(22, () -> {
            if (!level.getBlockState(w.ball()).isAir() || w.there(p -> true) > 0) wrong[0] = "nothing should be there before the button is pressed";
            if (!LabyrinthFloorButtonBlock.press(level, w.c)) wrong[0] = "the button could not be pressed";
        });
        helper.runAfterDelay(44, () -> {
            BlockState ball = level.getBlockState(w.ball());
            if (wrong[0] != null) return;
            if (!(ball.getBlock() instanceof PortalSwitchBlock) || ball.getValue(PortalSwitchBlock.ACTIVE)) wrong[0] = "the button should bring up a ball that is not pressed yet: " + ball;
            else if (!LinkNodeManager.isUnlocked(level, w.room) || LinkNodeManager.isUnlocked(level, w.road)) wrong[0] = "the button should unlock its own flag only";
            else if (w.there(p -> true) > 0) wrong[0] = "the button alone should bring up no bridge";
            else if (!w.road.equals(PortalSwitchFlow.press(level, w.ball()))) wrong[0] = "the ball should unlock the road";
        });
        helper.runAfterDelay(52, () -> {
            if (wrong[0] == null && (w.there(p -> p.getZ() == near) == 0 || w.there(p -> p.getZ() == far) > 0)) wrong[0] = "the bridge should come up from its near end";
        });
        helper.runAfterDelay(94, () -> {
            long is = w.there(p -> true);
            boolean lit = level.getBlockState(w.ball()).getBlock() instanceof PortalSwitchBlock && level.getBlockState(w.ball()).getValue(PortalSwitchBlock.ACTIVE);
            w.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else if (!lit) helper.fail("a pressed ball should stay lit");
            else if (is != w.bridge.size()) helper.fail("the whole bridge should be there: " + is + " of " + w.bridge.size() + " blocks");
            else helper.succeed();
        });
    }

    /** All pressed before, in a world whose chunks do not have it: the lit ball and the bridge are there at the next look, and a door that is still shut opens. */
    static void ofAnOldWorld(GameTestHelper helper) {
        Way w = Way.at(helper, 290, "rising_old_world");
        BlockPos door = w.route.doors().getFirst().at();
        McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(door, Direction.NORTH).forEach((p, s) -> w.level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        RisingRoutes.TEST.add(new RisingRoutes.Trial(w.level, w.route));
        String[] wrong = {null};
        helper.runAfterDelay(22, () -> {
            if (w.level.getBlockState(door).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SHUT) wrong[0] = "the door must stay shut until its flag is unlocked";
            LinkNodeManager.unlock(w.level, w.room);
            LinkNodeManager.unlock(w.level, w.road);
        });
        helper.runAfterDelay(44, () -> {
            long is = w.there(p -> true);
            BlockState ball = w.level.getBlockState(w.ball());
            if (wrong[0] != null) return;
            if (!(ball.getBlock() instanceof PortalSwitchBlock) || !ball.getValue(PortalSwitchBlock.ACTIVE)) wrong[0] = "the ball should be there and lit: " + ball;
            else if (is != w.bridge.size()) wrong[0] = "the whole bridge should be there: " + is + " of " + w.bridge.size() + " blocks";
        });
        helper.runAfterDelay(110, () -> {
            BlockState now = w.level.getBlockState(door);
            boolean free = now.getCollisionShape(w.level, door).isEmpty();
            w.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else if (now.getValue(LabyrinthRoundDoorBlock.GATE) != Gate.OPEN || !free) helper.fail("the door should be open: " + now);
            else helper.succeed();
        });
    }

    /** The switch room's button opens its own round door and the bronze door at the bottom of the well, 55 blocks off, where the room has them. */
    static void wellDoor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RisingRoute real = RisingRoute.FROM_SWITCH_ROOM_TO_CORE;
        BlockPos button = helper.absolutePos(new BlockPos(0, 256, 0)), by = button.subtract(real.switches().getFirst().at());
        String room = "link:test_rising_well_" + level.getGameTime();
        List<RisingRoute.Door> doors = real.doors().stream().map(d -> new RisingRoute.Door(d.at().offset(by), room)).toList();
        RisingRoute route = new RisingRoute(List.of(new RisingRoute.Switch(button, room)), List.of(), doors, List.of(), List.of());
        List<LabyrinthRoundDoorBlock> kinds = List.of(McSlimeBlocks.LABYRINTH_ROUND_DOOR.get(), McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get());
        List<BlockPos> laid = new ArrayList<>();
        List<ChunkPos> forced = new ArrayList<>();
        ChunkPos.rangeClosed(ChunkPos.containing(doors.getLast().at().offset(-4, 0, -4)), ChunkPos.containing(button.offset(4, 0, 4))).forEach(p -> {
            level.getChunk(p.x(), p.z());
            if (level.setChunkForced(p.x(), p.z(), true)) forced.add(p);
        });
        Map<BlockPos, BlockState> all = new HashMap<>(McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button.offset(-2, 0, -2), Direction.NORTH, false));
        for (int i = 0; i < doors.size(); i++) all.putAll(kinds.get(i).cells(doors.get(i).at(), i == 0 ? Direction.SOUTH : Direction.NORTH));
        all.forEach((p, s) -> {
            level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            laid.add(p);
        });
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        String[] wrong = {null};
        helper.runAfterDelay(22, () -> {
            for (RisingRoute.Door d : doors) if (level.getBlockState(d.at()).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SHUT) wrong[0] = "a door is open before the button is pressed: " + d.at();
            if (!LabyrinthFloorButtonBlock.press(level, button)) wrong[0] = "the button could not be pressed";
            else if (level.getBlockState(doors.getLast().at()).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SHUT) wrong[0] = "the door in the well is too far off to open as one near the button";
        });
        helper.runAfterDelay(110, () -> {
            for (RisingRoute.Door d : doors) {
                BlockState now = level.getBlockState(d.at());
                if (wrong[0] == null && (now.getValue(LabyrinthRoundDoorBlock.GATE) != Gate.OPEN || !now.getCollisionShape(level, d.at()).isEmpty())) wrong[0] = "the door should be open: " + now;
            }
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            for (BlockPos p : laid) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (ChunkPos p : forced) level.setChunkForced(p.x(), p.z(), false);
            if (wrong[0] != null) helper.fail(wrong[0]); else helper.succeed();
        });
    }

    /** On the road as it is built: from the island under the platform one walks to the portal with both bridges, and not without either. */
    static void noWayWithoutTheBridges(GameTestHelper helper) {
        RisingRoute way = RisingRoute.FROM_SWITCH_ROOM_TO_CORE;
        Set<BlockPos> road = solid(blocks(McSlimeMod.id("sr2_bld/core_road"), new BlockPos(-60, 20, -447)));
        List<Set<BlockPos>> bridges = way.rises().stream().map(r -> solid(blocks(r.structure(), r.low()))).toList();
        BlockPos start = null;
        for (int y = 80; y > 66 && start == null; y--) if (stands(road, new BlockPos(63, y, -128))) start = new BlockPos(63, y, -128);
        if (start == null) { helper.fail("no island under the platform"); return; }
        for (int have = 0; have < 1 << bridges.size(); have++) {
            Set<BlockPos> all = new HashSet<>(road);
            for (int i = 0; i < bridges.size(); i++) if ((have >> i & 1) != 0) all.addAll(bridges.get(i));
            boolean through = reaches(all, start, -430);
            if (through != (have == (1 << bridges.size()) - 1)) { helper.fail("bridges " + Integer.toBinaryString(have) + ": the portal is " + (through ? "" : "not ") + "reached"); return; }
        }
        // each door of the way has its place in the switch room: the door itself, or a hole of its size in the wall
        Map<BlockPos, BlockState> room = blocks(McSlimeMod.id("sr2_bld/switchroom"), new BlockPos(30, 66, -118));
        Set<BlockPos> wall = solid(room);
        for (RisingRoute.Door d : way.doors()) {
            if (room.containsKey(d.at()) && room.get(d.at()).getBlock() instanceof LabyrinthRoundDoorBlock) continue;
            for (BlockPos p : McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(d.at(), Direction.NORTH).keySet()) if (wall.contains(p)) { helper.fail(p + " is in the way of the door at " + d.at()); return; }
            for (BlockPos p : List.of(d.at().above(3), d.at().below(3), d.at().east(3), d.at().west(3))) if (!wall.contains(p)) { helper.fail("the door at " + d.at() + " has no wall at " + p); return; }
        }
        // the jump down: unhurt under the platform's edge, hurt as ever beside it, and nothing for a step down
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(63.5, 90, -125);
        player.fallDistance = 28;
        boolean soft = RisingRoutes.soften(way, player);
        player.fallDistance = 1;
        boolean step = RisingRoutes.soften(way, player);
        player.setPos(63.5, 90, -170);
        player.fallDistance = 28;
        boolean beside = RisingRoutes.soften(way, player);
        if (!soft || step || beside) { helper.fail("only the fall from the platform should be soft: " + soft + ", " + step + ", " + beside); return; }
        helper.succeed();
    }

    private static Set<BlockPos> solid(Map<BlockPos, BlockState> blocks) {
        Set<BlockPos> out = new HashSet<>();
        blocks.forEach((p, s) -> {
            var shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (!shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.2) out.add(p);
        });
        return out;
    }

    private static boolean stands(Set<BlockPos> solid, BlockPos feet) {
        return solid.contains(feet.below()) && !solid.contains(feet) && !solid.contains(feet.above());
    }

    /** Whether one walks from {@code start} as far north as {@code z}: a block up, three down, no jumps over a gap. */
    private static boolean reaches(Set<BlockPos> solid, BlockPos start, int z) {
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            if (p.getZ() <= z) return true;
            for (Direction d : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -3; up--) {
                BlockPos to = p.relative(d).above(up);
                if (!stands(solid, to) || up > 0 && solid.contains(p.above(2)) || up < 0 && (solid.contains(p.relative(d)) || solid.contains(p.relative(d).above()))) continue;
                if (seen.add(to)) todo.add(to);
                break;
            }
        }
        return false;
    }
}
