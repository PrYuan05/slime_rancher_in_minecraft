package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchFlow;
import com.pryuan.mcslime.mechanic.rising.CloudSea;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The way from the switch room to the core: the button, the door in the well, the rainbow ball, the two bridges, and the jump down to the islands (2026-12-25); and the Waterworks' walkway. */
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
                    List.of(new RisingRoute.Switch(c.offset(2, 0, 2), room), new RisingRoute.Switch(c.offset(10, 0, 0), road)), List.of(),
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
    static Map<BlockPos, BlockState> blocks(Identifier structure, BlockPos low) {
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

    /** The middle of a structure whose low corner is at {@code low}: where it is heard from as it comes up. */
    private static Vec3 middle(ServerLevel level, Identifier structure, BlockPos low) {
        return Vec3.atLowerCornerOf(low).add(Vec3.atLowerCornerOf(level.getServer().getStructureTemplateManager().get(structure).orElseThrow().getSize()).scale(0.5));
    }

    /** The button brings up the ball and no bridge; the ball brings up the bridge, near end first and with one sound. */
    static void opens(GameTestHelper helper) {
        Way w = Way.at(helper, 270, "rising_opens");
        ServerLevel level = w.level;
        McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(w.c, Direction.NORTH, false).forEach((p, s) -> level.setBlock(p, s, 3));
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, w.route));
        int near = w.bridge.keySet().stream().mapToInt(BlockPos::getZ).max().orElseThrow(), far = w.bridge.keySet().stream().mapToInt(BlockPos::getZ).min().orElseThrow();
        String[] wrong = {null};
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = MechanismSoundGameTests.listen(helper, McSlimeSounds.LABYRINTH_BRIDGE_RISE.get(), middle(level, BRIDGE, w.route.rises().getFirst().low()), 1, made);
        helper.runAfterDelay(22, () -> {
            if (!level.getBlockState(w.ball()).isAir() || w.there(p -> true) > 0) wrong[0] = "nothing should be there before the button is pressed";
            if (!LabyrinthFloorButtonBlock.press(level, w.c)) wrong[0] = "the button could not be pressed";
        });
        helper.runAfterDelay(44, () -> {
            BlockState ball = level.getBlockState(w.ball());
            if (wrong[0] != null) return;
            if (!(ball.getBlock() instanceof PortalSwitchBlock) || ball.getValue(PortalSwitchBlock.ACTIVE)) wrong[0] = "the button should bring up a ball that is not pressed yet: " + ball;
            else if (!LinkNodeManager.isUnlocked(level, w.room) || LinkNodeManager.isUnlocked(level, w.road)) wrong[0] = "the button should unlock its own flag only";
            else if (w.there(p -> true) > 0 || !heard.isEmpty()) wrong[0] = "the button alone should bring up no bridge";
            else if (!w.road.equals(PortalSwitchFlow.press(level, w.ball()))) wrong[0] = "the ball should unlock the road";
        });
        helper.runAfterDelay(52, () -> {
            if (wrong[0] == null && (w.there(p -> p.getZ() == near) == 0 || w.there(p -> p.getZ() == far) > 0)) wrong[0] = "the bridge should come up from its near end";
        });
        helper.runAfterDelay(94, () -> {
            long is = w.there(p -> true);
            boolean lit = level.getBlockState(w.ball()).getBlock() instanceof PortalSwitchBlock && level.getBlockState(w.ball()).getValue(PortalSwitchBlock.ACTIVE);
            w.end();
            made.forEach(NeoForge.EVENT_BUS::unregister);
            if (wrong[0] != null) helper.fail(wrong[0]);
            else if (heard.size() != 1) helper.fail("the bridge should be heard once, from its middle, not " + heard.size() + " times");
            else if (!lit) helper.fail("a pressed ball should stay lit");
            else if (is != w.bridge.size()) helper.fail("the whole bridge should be there: " + is + " of " + w.bridge.size() + " blocks");
            else helper.succeed();
        });
    }

    /** All pressed before, in a world whose chunks do not have it: the lit ball and the bridge are there at the next look, without a sound, and a door that is still shut opens. */
    static void ofAnOldWorld(GameTestHelper helper) {
        Way w = Way.at(helper, 290, "rising_old_world");
        BlockPos door = w.route.doors().getFirst().at();
        McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(door, Direction.NORTH).forEach((p, s) -> w.level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        RisingRoutes.TEST.add(new RisingRoutes.Trial(w.level, w.route));
        String[] wrong = {null};
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = MechanismSoundGameTests.listen(helper, McSlimeSounds.LABYRINTH_BRIDGE_RISE.get(), middle(w.level, BRIDGE, w.route.rises().getFirst().low()), 1, made);
        helper.runAfterDelay(22, () -> {
            if (w.level.getBlockState(door).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SHUT) wrong[0] = "the door must stay shut until its flag is unlocked";
            LinkNodeManager.unlock(w.level, w.room);
            LinkNodeManager.unlock(w.level, w.road);
            RisingRoutes.forget(w.route);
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
            made.forEach(NeoForge.EVENT_BUS::unregister);
            if (wrong[0] != null) helper.fail(wrong[0]);
            else if (!heard.isEmpty()) helper.fail("a bridge that came up long ago was heard");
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
        RisingRoute route = new RisingRoute(List.of(new RisingRoute.Switch(button, room)), List.of(), List.of(), doors, List.of(), List.of());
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
            else for (RisingRoute.Door d : doors) if (level.getBlockState(d.at()).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SINKING) wrong[0] = "the button should open both doors at once: " + d.at();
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

    /** The Waterworks' pit: only what hits the button over it brings the walkway up, from the bottom, and whoever is over its foot goes up with it. */
    static void walkway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RisingRoute real = RisingRoute.WATERWORKS_PIT;
        BlockPos low = helper.absolutePos(new BlockPos(0, 62, 0)), by = low.subtract(real.rises().getFirst().low());
        String flag = "gate:test_walkway_" + level.getGameTime();
        AABB box = real.targets().getFirst().box().move(by);
        RisingRoute route = new RisingRoute(List.of(), List.of(new RisingRoute.Target(box, flag)), List.of(), List.of(),
                List.of(new RisingRoute.Rise(real.rises().getFirst().structure(), low, flag, Direction.UP)), List.of());
        Map<BlockPos, BlockState> walkway = blocks(real.rises().getFirst().structure(), low);
        int top = walkway.keySet().stream().mapToInt(BlockPos::getY).max().orElseThrow();
        List<ChunkPos> forced = new ArrayList<>();
        ChunkPos.rangeClosed(ChunkPos.containing(low), ChunkPos.containing(low.offset(31, 0, 16))).forEach(p -> {
            level.getChunk(p.x(), p.z());
            if (level.setChunkForced(p.x(), p.z(), true)) forced.add(p);
        });
        Runnable clear = () -> BlockPos.betweenClosed(low, low.offset(30, 45, 15)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        clear.run();
        ArmorStand rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.EVENT);
        rider.setPos(box.getCenter().x, low.getY(), box.getCenter().z);
        rider.setNoGravity(true);
        level.addFreshEntity(rider);
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 eye = box.getCenter().add(0, -6, 0), up = new Vec3(0, 1, 0);
        String[] wrong = {null};
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = MechanismSoundGameTests.listen(helper, McSlimeSounds.LABYRINTH_WALKWAY_RISE.get(), middle(level, real.rises().getFirst().structure(), low), 1, made);
        helper.runAfterDelay(22, () -> {
            BlockPos wall = BlockPos.containing(eye).above(2);
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
            if (RisingRoutes.jet(level, player, eye, up)) wrong[0] = "a wall should stop the jet";
            level.setBlock(wall, Blocks.AIR.defaultBlockState(), 3);
            if (RisingRoutes.jet(level, player, eye.add(0, -6, 0), up)) wrong[0] = "the jet should not carry that far";
            if (RisingRoutes.jet(level, player, eye, new Vec3(1, 0, 0))) wrong[0] = "a jet beside the button should not press it";
            if (LinkNodeManager.isUnlocked(level, flag) || walkway.keySet().stream().anyMatch(p -> !level.getBlockState(p).isAir())) wrong[0] = "there must be no walkway before the button is hit";
            if (!RisingRoutes.jet(level, player, eye, up)) wrong[0] = "the jet should press the button";
            else if (!LinkNodeManager.isUnlocked(level, flag) || RisingRoutes.jet(level, player, eye, up)) wrong[0] = "the button is pressed once";
        });
        helper.runAfterDelay(42, () -> {
            boolean foot = walkway.keySet().stream().filter(p -> p.getY() == low.getY()).noneMatch(p -> level.getBlockState(p).isAir());
            boolean head = walkway.keySet().stream().filter(p -> p.getY() == top).anyMatch(p -> !level.getBlockState(p).isAir());
            if (wrong[0] == null && (!foot || head)) wrong[0] = "the walkway should come up from its foot";
        });
        helper.runAfterDelay(120, () -> {
            long is = walkway.entrySet().stream().filter(e -> level.getBlockState(e.getKey()) == e.getValue()).count();
            double y = rider.getY();
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            rider.discard();
            clear.run();
            for (ChunkPos p : forced) level.setChunkForced(p.x(), p.z(), false);
            made.forEach(NeoForge.EVENT_BUS::unregister);
            if (wrong[0] != null) helper.fail(wrong[0]);
            else if (heard.size() != 1) helper.fail("the walkway should be heard once, from its middle, not " + heard.size() + " times");
            else if (is != walkway.size()) helper.fail("the whole walkway should be there: " + is + " of " + walkway.size() + " blocks");
            else if (Math.abs(y - top - 1) > 0.01) helper.fail("who stands over its foot should end up on top, " + (top + 1) + ", not at " + y);
            else helper.succeed();
        });
    }

    /** The other ways to hit a target, and the hall as it is built: from the gatehouse's hall one gets across the pit only on the walkway. */
    static void walkwayIsTheOnlyWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 62, 0)));
        String name = "gate:test_target_" + level.getGameTime() + "_";
        List<RisingRoute.Target> targets = new ArrayList<>();
        for (int i = 0; i < 3; i++) targets.add(new RisingRoute.Target(AABB.ofSize(at.add(0, 8 * i, 0), 2, 2, 2), name + i));
        RisingRoute trial = new RisingRoute(List.of(), targets, List.of(), List.of(), List.of(), List.of());
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, trial));
        String wrong = null;
        try {
            AABB shot = AABB.ofSize(at.add(-3, 0, 0), 0.25, 0.25, 0.25);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            if (RisingRoutes.struck(level, shot.move(0, 0, 1.6), shot.move(6, 0, 1.6))) wrong = "a shot beside the button should not press it";
            else if (!RisingRoutes.struck(level, shot, shot.move(6, 0, 0))) wrong = "a fast shot should press the button on its way";
            player.setPos(at.x, at.y + 8 - 1 - 2.1, at.z);
            if (RisingRoutes.touched(level, player)) wrong = "a player under the button does not touch it yet";
            player.setPos(at.x, at.y + 8 - 1 - 1.78, at.z);
            if (!RisingRoutes.touched(level, player)) wrong = "a player who jumps against it should press it";
            BlockPos wall = BlockPos.containing(at.add(0, 16, 0));
            var use = CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, wall, new BlockHitResult(Vec3.atCenterOf(wall).add(0, -0.5, 0), Direction.DOWN, wall, false));
            if (!use.isCanceled()) wrong = "it can be used by hand";
            for (int i = 0; i < 3; i++) if (wrong == null && !LinkNodeManager.isUnlocked(level, name + i)) wrong = "each target should unlock its own flag: " + i;
        } finally {
            RisingRoutes.TEST.removeIf(t -> t.route() == trial);
        }
        if (wrong != null) { helper.fail(wrong); return; }

        RisingRoute.Rise rise = RisingRoute.WATERWORKS_PIT.rises().getFirst();
        Map<BlockPos, BlockState> hall = blocks(McSlimeMod.id("sr2_bld/ww_lower_b"), new BlockPos(-122, 35, 136));
        BlockPos start = new BlockPos(-104, 69, 148);
        Set<BlockPos> without = solid(hall), with = new HashSet<>(without);
        with.addAll(solid(blocks(rise.structure(), rise.low())));
        if (!stands(without, start)) { helper.fail("no floor in the hall at " + start); return; }
        if (reaches(without, start, p -> p.getX() > -64)) { helper.fail("there is a way across the pit without the walkway"); return; }
        if (!reaches(with, start, p -> p.getX() > -50)) { helper.fail("the walkway should lead across the pit"); return; }
        AABB box = RisingRoute.WATERWORKS_PIT.targets().getFirst().box();
        if (hall.keySet().stream().noneMatch(p -> p.getY() == 78 && box.intersects(new AABB(p)))) { helper.fail("the button is not where the hall has it"); return; }
        helper.succeed();
    }

    /** The sea of clouds hides the road to the core, and nobody walks there under it, until the ball is pressed; then the road is clear of it. */
    static void cloudsHideTheRoad(GameTestHelper helper) {
        CloudSea sea = CloudSea.CORE_ROAD;
        RisingRoute.Clouds own = RisingRoute.FROM_SWITCH_ROOM_TO_CORE.clouds().getFirst();
        helper.assertTrue(own.flag().equals(RisingRoute.CORE_ROAD) && own.by().equals(BlockPos.ZERO), "the clouds go with the ball");
        helper.assertTrue(CloudSea.gone(0) == 0 && CloudSea.gone(CloudSea.WAITS) == 0 && CloudSea.gone(CloudSea.TICKS) == CloudSea.DROP && CloudSea.gone(5000) == CloudSea.DROP, "they go down once, all the way");
        for (RisingRoute.Rise bridge : RisingRoute.FROM_SWITCH_ROOM_TO_CORE.rises()) {
            for (BlockPos p : solid(blocks(bridge.structure(), bridge.low()))) {
                double up = sea.top(p.getX() + 0.5, p.getZ() + 0.5, 0), down = sea.top(p.getX() + 0.5, p.getZ() + 0.5, CloudSea.DROP);
                helper.assertTrue(up > p.getY() + 1, p + " of a bridge stands out of the clouds, at " + up);
                helper.assertTrue(down < p.getY(), p + " of a bridge is still in the clouds, at " + down);
            }
        }
        // the islands between the landing and the last hill: what one can stand on
        Set<BlockPos> road = solid(blocks(McSlimeMod.id("sr2_bld/core_road"), new BlockPos(-60, 20, -447)));
        int ground = 0, hidden = 0, drowned = 0;
        for (BlockPos p : road) {
            if (p.getZ() > -60 || p.getZ() < -305 || p.getX() < 35 || p.getX() > 95 || !stands(road, p.above())) continue;
            ground++;
            if (sea.top(p.getX() + 0.5, p.getZ() + 0.5, 0) > p.getY() + 1) hidden++;
            if (sea.top(p.getX() + 0.5, p.getZ() + 0.5, CloudSea.DROP) > p.getY() + 1) drowned++;
        }
        // the rest are the tops of ruins and trees, which stand out of SR2's clouds at the same places (measured point by point), and hollows under the road that the banks beside it fill
        helper.assertTrue(ground > 2000 && hidden > ground * 0.83 && drowned < ground * 0.08, "of " + ground + " places on the islands the clouds hide " + hidden + ", and after they have gone " + drowned);
        helper.assertFalse(sea.swallows(63.5, 118, -114.5), "one stands by the ball, over the clouds");

        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 240, 1));
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        String flag = "switch:test_clouds_" + level.getGameTime();
        RisingRoute.Clouds clouds = new RisingRoute.Clouds(floor.subtract(new BlockPos(63, 90, -200)), flag);   // the floor is over the road there
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "CloudFaller"));
        Vec3 stood = Vec3.atBottomCenterOf(floor.above());
        p.getData(McSlimeAttachments.SAFE_ANCHOR).setLabyrinthAnchor(stood);
        p.setPos(stood);
        try {
            helper.assertFalse(RisingRoutes.lostIn(level, clouds, p), "over the clouds nothing happens");
            p.setPos(stood.subtract(0, 19, 0));
            helper.assertTrue(RisingRoutes.lostIn(level, clouds, p) && p.position().distanceTo(stood) < 1, "who sinks into them is brought back, now at " + p.position() + ", not " + stood);
            p.setPos(stood.subtract(0, 19, 0));
            p.setGameMode(GameType.CREATIVE);
            helper.assertFalse(RisingRoutes.lostIn(level, clouds, p), "but not who builds");
        } finally {
            level.setBlock(floor, Blocks.AIR.defaultBlockState(), 3);
        }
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
        return reaches(solid, start, p -> p.getZ() <= z);
    }

    private static boolean reaches(Set<BlockPos> solid, BlockPos start, Predicate<BlockPos> there) {
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            if (there.test(p)) return true;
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
