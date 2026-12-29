package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pillars that go up or down whole ({@link RisingRoute.Lift}, 2026-12-27), with the blocks they are built of and those of the buildings round their way. */
final class LiftGameTests {
    private LiftGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** One of them at its place, moved by {@code by}, with flags of its own; {@code first} is what goes, {@code round} what the buildings have in {@code box}. */
    private record Pillars(ServerLevel level, BlockPos by, RisingRoute route, RisingRoute.Lift lift, Map<BlockPos, BlockState> first, Map<BlockPos, BlockState> round, BoundingBox box) {
        /** {@code box} is in the buildings' own coordinates, and {@code middle} in it goes to {@code rel}. */
        static Pillars of(GameTestHelper helper, BlockPos rel, RisingRoute real, String name, BlockPos middle, BoundingBox box, String... buildings) {
            ServerLevel level = helper.getLevel();
            BlockPos by = helper.absolutePos(rel).subtract(middle);
            RisingRoute there = real.moved(by);
            RisingRoute.Lift l = there.lifts().getFirst();
            String flag = "gate:test_" + name + "_" + level.getGameTime();
            RisingRoute.Lift lift = new RisingRoute.Lift(l.structure(), l.low(), l.by(), l.geyser(), l.orb() == null ? null : new RisingRoute.Orb(l.orb().at(), flag + "_orb"), flag);
            RisingRoute route = new RisingRoute(there.switches().stream().map(s -> new RisingRoute.Switch(s.at(), flag)).toList(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of(), List.of(lift));
            Map<BlockPos, BlockState> first = RisingRouteGameTests.blocks(lift.structure(), lift.low()), round = new HashMap<>();
            first.values().removeIf(BlockState::isAir);
            if (lift.geyser() != null) first.putAll(McSlimeBlocks.LABYRINTH_GEYSER.get().cells(lift.geyser().at(), lift.geyser().onCorner()));
            if (lift.orb() != null) {
                first.put(lift.orb().at(), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
                first.put(lift.orb().at().above(), McSlimeBlocks.PRISMA_UPPER.get().defaultBlockState());
            }
            BoundingBox all = box.moved(by.getX(), by.getY(), by.getZ());
            for (String b : buildings) RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/" + b), LeafDoorGameTests.Leaf.origin(b).offset(by)).forEach((p, s) -> { if (all.isInside(p) && !s.isAir()) round.put(p, s); });
            return new Pillars(level, by, route, lift, first, round, all);
        }

        /** The buildings, and the pillars as they stand after {@code k} blocks of their way, without what the route puts on them if {@code bare}. */
        void lay(int k, boolean bare) {
            clear();
            round.forEach((p, s) -> level.setBlock(p, s, QUIET));
            first.forEach((p, s) -> { if (!(bare && isOn(p)) && !round.containsKey(gone(p, k))) level.setBlock(gone(p, k), s, QUIET); });
        }

        private boolean isOn(BlockPos p) {
            return lift.geyser() != null && p.getY() == lift.geyser().at().getY() || lift.orb() != null && (p.equals(lift.orb().at()) || p.equals(lift.orb().at().above()));
        }

        BlockPos gone(BlockPos p, int k) {
            return p.above(lift.by() > 0 ? k : -k);
        }

        void clear() {
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }

        void end() {
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            RisingRoutes.forget(route);
            clear();
        }

        /** What is wrong after {@code k} blocks of the way: the buildings are whole, the pillars are there, and nothing else is. */
        String wrong(int k) {
            Map<BlockPos, BlockState> want = new HashMap<>();
            first.forEach((p, s) -> want.put(gone(p, k), s));
            want.putAll(round);
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockState is = level.getBlockState(p), its = want.getOrDefault(p, Blocks.AIR.defaultBlockState());
                if (is != its && !(is.getBlock() instanceof LabyrinthFloorButtonBlock && its.is(is.getBlock()))) return "after " + k + " blocks " + p.subtract(by).toShortString() + " is " + is + ", not " + its + (round.containsKey(p) ? " of the building" : "");
            }
            return null;
        }

        LabyrinthGeyserBlockEntity geyser(int k) {
            return level.getBlockEntity(gone(lift.geyser().at(), k)) instanceof LabyrinthGeyserBlockEntity g ? g : null;
        }

        /** A cow at a place in the buildings' coordinates that stays where it is put, on what is under it or in the air. */
        Cow cow(double x, double y, double z, boolean floats) {
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
            cow.goalSelector.removeAllGoals(g -> true);
            cow.setNoGravity(floats);
            cow.setPos(by.getX() + x, by.getY() + y, by.getZ() + z);
            level.addFreshEntity(cow);
            return cow;
        }

        String hurt(String who, Cow cow) {
            if (level.noBlockCollision(cow, cow.getBoundingBox().deflate(0.01)) && cow.isAlive() && cow.getHealth() >= cow.getMaxHealth()) return null;
            return who + " should be free and unhurt: at " + cow.position().subtract(Vec3.atLowerCornerOf(by)) + ", health " + cow.getHealth();
        }
    }

    /**
     * The golden room's button lets its pillar down the shaft: seen all the way, past everything the room is built of, with who stands on it, and
     * nobody under it is crushed. Its geyser sleeps until there was time to step off, and then throws one all the way up again.
     */
    static void gold(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2700);
        Pillars p = Pillars.of(helper, rel, RisingRoute.TERRARIUM_GOLD_PILLAR, "lift_gold", new BlockPos(384, 100, -11), new BoundingBox(374, 100, -20, 394, 154, -2), "terr_gold");
        BlockPos button = p.route.switches().getFirst().at();
        ServerLevel level = p.level;
        BoundingBox head = BoundingBox.encapsulatingPositions(RisingRouteGameTests.blocks(p.lift.structure(), p.lift.low()).entrySet().stream().filter(e -> !e.getValue().isAir()).map(Map.Entry::getKey).toList()).orElseThrow();
        double off = p.lift.geyser().onCorner() ? 1 : 0.5;
        if (Math.abs(p.lift.geyser().at().getX() + off - (head.minX() + head.maxX() + 1) / 2.0) > 1.0E-6 || Math.abs(p.lift.geyser().at().getZ() + off - (head.minZ() + head.maxZ() + 1) / 2.0) > 1.0E-6) {
            helper.fail("the geyser should stand in the middle of its pillar");
            return;
        }
        int way = -p.lift.by(), down = 25 + way * 4 + 6;
        Cow[] cows = new Cow[3];
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 24, () -> {
            p.round.putAll(McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button.offset(-2, 0, -2), Direction.NORTH, false));
            p.lay(0, true);
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, p.route));
            cows[1] = p.cow(384, 125, -11, true);
            cows[2] = p.cow(384, 104, -11, false);
        }, (t, done) -> {
            if (t == 21) cows[0] = p.cow(384.5, 150, -10.5, false);                 // the geyser is there now
            if (t == 25) {
                wrong[0] = p.wrong(0);
                if (wrong[0] == null && (p.geyser(0) == null || !p.geyser(0).asleep())) wrong[0] = "the geyser on it should sleep";
                if (!LabyrinthFloorButtonBlock.press(level, button)) wrong[0] = "the button could not be pressed";
            }
            if (t == 25 + 4 * 10 + 2 && wrong[0] == null) wrong[0] = p.wrong(10);
            if (t == down && wrong[0] == null) {
                wrong[0] = p.wrong(way);
                if (wrong[0] == null && !p.geyser(way).asleep()) wrong[0] = "the geyser should give one time to step off";
                double y = cows[0].getY() - p.by.getY();
                if (wrong[0] == null && Math.abs(y - 110 + 1 / 16.0) > 0.02) wrong[0] = "who stood on it should stand on it still, not at " + cows[0].position().subtract(Vec3.atLowerCornerOf(p.by));
                String[] who = {"who stood on it", "who was under it in the shaft", "who was under it in the cave"};
                for (int i = 0; i < 3; i++) if (wrong[0] == null) wrong[0] = p.hurt(who[i], cows[i]);
                for (Cow cow : cows) cow.discard();
            }
            if (t == down + 65 && wrong[0] == null) {
                LabyrinthGeyserBlockEntity geyser = p.geyser(way);
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                BlockPos at = geyser.getBlockPos();
                player.setPos(Vec3.atBottomCenterOf(at).add(0, McSlimeBlocks.LABYRINTH_GEYSER.get().top(), 0));
                player.setDeltaMovement(Vec3.ZERO);
                level.getBlockState(at).getBlock().stepOn(level, at, level.getBlockState(at), player);
                double rise = LabyrinthGeyserBlockEntity.rise(player.getDeltaMovement().y);
                if (geyser.asleep() || rise < 40) wrong[0] = "the geyser should throw one back up to the room, not " + rise + " blocks";
                player.setPos(Vec3.atBottomCenterOf(at).add(2.5, 20, 0));
                player.fallDistance = 10;
                if (wrong[0] == null && !geyser.catches(player)) wrong[0] = "who falls down the shaft beside it should land unhurt";
                // where an old geyser's middle has become another cell of a new one, its jet is gone
                BlockState side = level.getBlockState(at.north());
                if (wrong[0] == null && (side.getTicker(level, geyser.getType()) != null || level.getBlockState(at).getTicker(level, geyser.getType()) == null)) wrong[0] = "only the middle of a geyser spouts";
                // as the server leaves it when it stops on the way
                p.lay(17, false);
                RisingRoutes.forget(p.route);
            }
            if (t < down + 95 && wrong[0] == null) return;
            if (wrong[0] == null) wrong[0] = p.wrong(way);
            if (wrong[0] == null && p.geyser(way).asleep()) wrong[0] = "in an old world the geyser should be awake";
            for (Cow cow : cows) cow.discard();
            p.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }

    /**
     * The light orb of the puzzle's tower brings the four pillars up, to where terr_pillars_up has them, with who stands on one, past the islands'
     * rocks that lie in their way. The fourth pillar's own orb goes up with it, and still does what it is there for.
     */
    static void fourPillars(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 60, 2900);
        Pillars p = Pillars.of(helper, rel, RisingRoute.TERRARIUM_PILLARS, "lift_pillars", new BlockPos(141, 11, -92), new BoundingBox(124, 10, -108, 159, 119, -75), "core_road_scenery");
        ServerLevel level = p.level;
        BlockPos tower = new BlockPos(122, 75, -92).offset(p.by);
        int way = p.lift.by(), there = 25 + way * 4 + 6;
        Cow[] cows = new Cow[2];
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 24, () -> {
            p.lay(0, true);
            level.setBlock(tower, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), Block.UPDATE_ALL);
            ((LightOrbBlockEntity) level.getBlockEntity(tower)).setGateId(p.lift.flag());
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, p.route));
            cows[0] = p.cow(130.5, 75, -80.5, false);                               // with its feet in the ring on the floor
            cows[1] = p.cow(142.5, 82, -85.5, true);
            Map<BlockPos, BlockState> raised = new HashMap<>(), file = RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/terr_pillars_up"), LeafDoorGameTests.Leaf.origin("terr_pillars_up").offset(p.by));
            file.values().removeIf(BlockState::isAir);
            p.first.forEach((q, s) -> { if (!p.isOn(q)) raised.put(p.gone(q, way), s); });
            if (!raised.equals(file)) wrong[0] = "they should come to stand where terr_pillars_up has them";
        }, (t, done) -> {
            if (t == 25 && wrong[0] == null) {
                wrong[0] = p.wrong(0);
                ((LightOrbBlockEntity) level.getBlockEntity(tower)).addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
            }
            if (t == 25 + 4 * 10 + 2 && wrong[0] == null) wrong[0] = p.wrong(10);
            if (t == there && wrong[0] == null) {
                wrong[0] = p.wrong(way);
                for (int i = 0; i < 2; i++) {
                    if (wrong[0] == null) wrong[0] = p.hurt(i == 0 ? "who stood on a pillar" : "who was over one", cows[i]);
                    double y = cows[i].getY() - p.by.getY();
                    if (wrong[0] == null && (y < 116 || y > 116 + (i == 0 ? 0.313 : 1.1))) wrong[0] = "cow " + i + " should have come up with it, not be at " + y;      // one stands on the floor or on its ring, 5 px high; the other floats, and stays where it was pushed
                }
                if (wrong[0] == null && LinkNodeManager.isUnlocked(level, p.lift.orb().gate())) wrong[0] = "the pillar's own orb has had no light yet";
                // as the server leaves it when it stops on the way
                p.lay(20, false);
                RisingRoutes.forget(p.route);
            }
            if (t < there + 30 && wrong[0] == null) return;
            if (wrong[0] == null) wrong[0] = p.wrong(way);
            if (wrong[0] == null) {
                if (level.getBlockEntity(p.gone(p.lift.orb().at(), way)) instanceof LightOrbBlockEntity orb) orb.addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
                if (!LinkNodeManager.isUnlocked(level, p.lift.orb().gate())) wrong[0] = "the orb on the fourth pillar should open its door";
            }
            for (Cow cow : cows) cow.discard();
            level.setBlock(tower.above(), Blocks.AIR.defaultBlockState(), QUIET);
            level.setBlock(tower, Blocks.AIR.defaultBlockState(), QUIET);
            p.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }
}
