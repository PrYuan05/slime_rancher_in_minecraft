package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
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

/** The platforms that sink ({@link RisingRoute.Sink}, 2026-12-25): the Dreamland's four, with the blocks they are built of. */
final class SinkingGameTests {
    private SinkingGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** One of them, with its middle over {@code foot} on a stone floor, and a flag of its own. */
    private record Platform(ServerLevel level, BlockPos foot, RisingRoute route, RisingRoute.Sink sink, Map<BlockPos, BlockState> up, Map<BlockPos, BlockState> down, BoundingBox around) {
        static Platform of(GameTestHelper helper, RisingRoute real, BlockPos rel, String name) {
            ServerLevel level = helper.getLevel();
            BlockPos foot = helper.absolutePos(rel);
            RisingRoute.Sink was = real.sinks().getFirst();
            BlockPos middle = was.geyser() != null ? was.geyser() : was.low().offset(3, 0, 3);
            RisingRoute there = real.moved(new BlockPos(foot.getX() - middle.getX(), foot.getY() - was.low().getY(), foot.getZ() - middle.getZ()));
            RisingRoute.Sink at = there.sinks().getFirst();
            String flag = "gate:test_" + name + "_" + level.getGameTime();
            RisingRoute.Sink sink = new RisingRoute.Sink(at.structure(), at.low(), at.drop(), at.geyser(), flag);
            Map<BlockPos, BlockState> up = RisingRouteGameTests.blocks(sink.structure(), sink.low()), down = new HashMap<>();
            up.values().removeIf(BlockState::isAir);
            up.forEach((p, s) -> { if (p.getY() - sink.drop() >= foot.getY()) down.put(p.below(sink.drop()), s); });
            BoundingBox is = BoundingBox.encapsulatingPositions(up.keySet()).orElseThrow();
            BoundingBox around = new BoundingBox(is.minX() - 1, foot.getY(), is.minZ() - 1, is.maxX() + 1, is.maxY() + 4, is.maxZ() + 1);
            // a floor button by the platform, where the real one is in the next building
            RisingRoute route = new RisingRoute(there.switches().stream().map(s -> new RisingRoute.Switch(new BlockPos(around.minX() - 5, foot.getY(), foot.getZ() + 2), flag)).toList(),
                    List.of(), List.of(), List.of(), List.of(), List.of(), List.of(sink), List.of(), List.of());
            return new Platform(level, foot, route, sink, up, down, around);
        }

        void build() {
            clear();
            for (BlockPos p : BlockPos.betweenClosed(around.minX() - 8, foot.getY() - 1, around.minZ(), around.maxX(), foot.getY() - 1, around.maxZ())) level.setBlock(p, Blocks.STONE.defaultBlockState(), QUIET);
            up.forEach((p, s) -> level.setBlock(p, s, QUIET));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }

        private void clear() {
            for (BlockPos p : BlockPos.betweenClosed(around.minX() - 8, foot.getY() - 1, around.minZ(), around.maxX(), around.maxY(), around.maxZ())) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }

        void end() {
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            RisingRoutes.forget(route);
            clear();
        }

        /** What is wrong with the platform as it should stand when it is up, or down; null if nothing is. */
        String wrong(boolean isDown) {
            Map<BlockPos, BlockState> want = isDown ? down : up;
            for (var e : want.entrySet()) if (level.getBlockState(e.getKey()) != e.getValue()) return "at " + e.getKey().subtract(foot).toShortString() + " is " + level.getBlockState(e.getKey()) + ", not " + e.getValue();
            BlockPos geyser = geyser(isDown);
            Map<BlockPos, BlockState> cells = geyser == null ? Map.of() : McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().cells(geyser);
            for (BlockPos p : BlockPos.betweenClosed(around.minX(), around.minY(), around.minZ(), around.maxX(), around.maxY(), around.maxZ())) {
                BlockState is = level.getBlockState(p), part = cells.get(p);
                if (part != null ? is != part : !want.containsKey(p) && !is.isAir()) return "at " + p.subtract(foot).toShortString() + " is " + is + (part != null ? ", not the geyser" : ", which should be gone");
            }
            if (geyser != null && !(level.getBlockEntity(geyser) instanceof LabyrinthGeyserBlockEntity g && g.asleep() != isDown)) return "the geyser should " + (isDown ? "be awake" : "sleep");
            return null;
        }

        BlockPos geyser(boolean isDown) {
            return sink.geyser() == null ? null : isDown ? sink.geyser().below(sink.drop()) : sink.geyser();
        }

        /** How fast the geyser throws up a player who stands on it. */
        double thrown(GameTestHelper helper, boolean isDown) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos at = geyser(isDown);
            player.setPos(Vec3.atBottomCenterOf(at).add(0, McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().top(), 0));
            player.setDeltaMovement(Vec3.ZERO);
            level.getBlockState(at).getBlock().stepOn(level, at, level.getBlockState(at), player);
            return player.getDeltaMovement().y;
        }

        Cow cow(double x, double y, double z) {
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
            cow.goalSelector.removeAllGoals(g -> true);
            cow.setPos(foot.getX() + 0.5 + x, foot.getY() + y, foot.getZ() + 0.5 + z);
            level.addFreshEntity(cow);
            return cow;
        }
    }

    private static boolean inBlocks(ServerLevel level, Cow cow) {
        return !level.noBlockCollision(cow, cow.getBoundingBox().deflate(0.01));
    }

    /** The light in the orb lets the pathway's platform down: it is seen on its way, who rides on it comes down unhurt, and only then the geyser spouts. */
    static void byTheOrb(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 120, 2);
        Platform p = Platform.of(helper, RisingRoute.DREAM_PATHWAY, rel, "sink_orb");
        BlockPos orb = p.foot.offset(-7, 0, 0);
        Cow[] cows = new Cow[2];
        double[] gap = {0};
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            p.build();
            p.level.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), Block.UPDATE_ALL);
            ((LightOrbBlockEntity) p.level.getBlockEntity(orb)).setGateId(p.sink.flag());
            cows[0] = p.cow(3, 14, 0);
            cows[1] = p.cow(-3, 0, 0);
        }, (t, done) -> {
            if (t == 25) {
                wrong[0] = p.wrong(false);
                if (wrong[0] == null && p.thrown(helper, false) != 0) wrong[0] = "a geyser that sleeps should throw nobody up";
                ((LightOrbBlockEntity) p.level.getBlockEntity(orb)).addCharge(p.level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
                if (wrong[0] == null && !LinkNodeManager.isUnlocked(p.level, p.sink.flag())) wrong[0] = "the orb should unlock the platform";
            }
            if (t == 40 && wrong[0] == null) {
                boolean there = p.level.getBlockState(p.foot.offset(3, 13, 0)).isAir(), low = !p.level.getBlockState(p.foot.offset(3, 4, 0)).isAir();
                if (!there || low) wrong[0] = "the platform should be on its way: off the top " + there + ", down " + low;
            }
            if (t > 25 && t < 70 && wrong[0] == null) {
                int top = 18;
                while (top > 0 && p.level.getBlockState(p.foot.offset(3, top - 1, 0)).isAir()) top--;
                gap[0] = Math.max(gap[0], cows[0].getY() - p.foot.getY() - top);
            }
            if (t < 110) return;
            if (wrong[0] == null && gap[0] > 0.1) wrong[0] = "who stands on it should come down with it: " + gap[0] + " above it";
            if (wrong[0] == null) wrong[0] = p.wrong(true);
            if (wrong[0] == null && p.thrown(helper, true) < 1) wrong[0] = "the geyser should throw up who stands on it now";
            double y = cows[0].getY() - p.foot.getY();
            if (wrong[0] == null && (Math.abs(y - 5) > 0.01 || cows[0].getHealth() < cows[0].getMaxHealth())) wrong[0] = "who stood on it should stand on it still, unhurt: at " + y + ", health " + cows[0].getHealth();
            if (wrong[0] == null && (inBlocks(p.level, cows[1]) || cows[1].getHealth() < cows[1].getMaxHealth())) wrong[0] = "who stood under it should be free and unhurt: " + cows[1].position().subtract(Vec3.atLowerCornerOf(p.foot));
            finish(helper, p, wrong[0], done, cows);
        });
    }

    /** The button lets the lighthouse gate's platform down to the very ground: who stands under it is set beside it. */
    static void byTheButton(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 150, 2);
        Platform p = Platform.of(helper, RisingRoute.DREAM_LIGHTHOUSE_GATE, rel, "sink_button");
        BlockPos button = p.route.switches().getFirst().at();
        Cow[] cows = new Cow[2];
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            p.build();
            McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button, Direction.NORTH, false).forEach((q, s) -> p.level.setBlock(q, s, 3));
            cows[0] = p.cow(0, 0, 2.7);
            cows[1] = p.cow(2.6, 7, 0);
        }, (t, done) -> {
            if (t == 25) {
                wrong[0] = p.wrong(false);
                if (!LabyrinthFloorButtonBlock.press(p.level, button)) wrong[0] = "the button could not be pressed";
            }
            if (t < 100) return;
            if (wrong[0] == null) wrong[0] = p.wrong(true);
            for (Cow cow : cows) if (wrong[0] == null && (inBlocks(p.level, cow) || cow.getHealth() < cow.getMaxHealth())) wrong[0] = "nobody should be hurt or in a block: " + cow.position().subtract(Vec3.atLowerCornerOf(p.foot)) + ", health " + cow.getHealth();
            if (wrong[0] == null && Math.abs(cows[0].getY() - p.foot.getY()) > 0.01) wrong[0] = "who stood under it should stand beside it";
            if (wrong[0] == null && Math.abs(cows[1].getY() - p.foot.getY() - 1) > 0.01) wrong[0] = "who stood on it should stand on it still";
            finish(helper, p, wrong[0], done, cows);
        });
    }

    /** The pillar at the Dreamland's gate brings its light source down, with its beam all the way and none left above; in a world that was stopped halfway too. */
    static void withTheLight(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 240, 2);
        Platform p = Platform.of(helper, RisingRoute.DREAM_GATE, rel, "sink_light");
        BlockPos lens = p.foot.above(13);
        Cow[] cows = new Cow[1];
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            p.build();
            cows[0] = p.cow(-2, 12, 0);
        }, (t, done) -> {
            if (t == 25) {
                wrong[0] = p.wrong(false);
                if (wrong[0] == null) wrong[0] = beam(p, lens);
                LinkNodeManager.unlock(p.level, p.sink.flag());
            }
            if (t > 30 && t < 60 && wrong[0] == null) {
                BlockPos.MutableBlockPos at = lens.mutable();
                while (at.getY() > p.foot.getY() && !p.level.getBlockState(at).is(McSlimeBlocks.PRISMA_UPPER.get())) at.move(0, -1, 0);
                wrong[0] = beam(p, at.immutable());
                if (wrong[0] != null) wrong[0] = "on its way, " + t + ": " + wrong[0];
            }
            if (t == 85) {
                if (wrong[0] == null) wrong[0] = p.wrong(true);
                if (wrong[0] == null) wrong[0] = beam(p, lens.below(9));
                if (wrong[0] == null && (Math.abs(cows[0].getY() - p.foot.getY() - 3) > 0.01 || cows[0].getHealth() < cows[0].getMaxHealth())) wrong[0] = "who stood on it should stand on it still, unhurt: at " + (cows[0].getY() - p.foot.getY());
                // as the server leaves it when it stops four blocks down
                for (BlockPos q : BlockPos.betweenClosed(p.foot.offset(-3, 0, -3), p.foot.offset(3, 16, 3))) p.level.setBlock(q, Blocks.AIR.defaultBlockState(), QUIET);
                p.up.forEach((q, s) -> { if (q.getY() - 4 >= p.foot.getY()) p.level.setBlock(q.below(4), s, QUIET); });
                RisingRoutes.forget(p.route);
            }
            if (t < 112) return;
            if (wrong[0] == null) wrong[0] = p.wrong(true);
            if (wrong[0] == null) wrong[0] = beam(p, lens.below(9));
            finish(helper, p, wrong[0], done, cows);
        });
    }

    /** What is wrong with the beams from the pillar: there should be one, from {@code lens}. */
    private static String beam(Platform p, BlockPos lens) {
        List<BlockPos> from = RadiantBeamNetwork.activeIn(p.level).keySet().stream().filter(p.around::isInside).toList();
        return from.equals(List.of(lens)) ? null : "the beam should come from " + lens.subtract(p.foot).toShortString() + ", but there are " + from.stream().map(q -> q.subtract(p.foot).toShortString()).toList();
    }

    /** The bent bridge hangs free: all of it comes down, with who stands on the disc and on the bridge, and who is under it is set aside. In an old world too. */
    static void bridge(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 270, 2);
        Platform p = Platform.of(helper, RisingRoute.DREAM_CENTRAL_TOWER, rel, "sink_bridge");
        BlockPos button = p.route.switches().getFirst().at();
        Cow[] cows = new Cow[3];
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            p.build();
            McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button, Direction.NORTH, false).forEach((q, s) -> p.level.setBlock(q, s, 3));
            cows[0] = p.cow(2.6, 10, -1);
            cows[1] = p.cow(0, 10, 6);
            cows[2] = p.cow(0, 0, 0);
        }, (t, done) -> {
            if (t == 25) {
                wrong[0] = p.wrong(false);
                if (wrong[0] == null && p.down.size() != p.up.size()) wrong[0] = "all of it should come down: " + p.down.size() + " of " + p.up.size();
                if (wrong[0] == null && p.thrown(helper, false) != 0) wrong[0] = "a geyser that sleeps should throw nobody up";
                if (!LabyrinthFloorButtonBlock.press(p.level, button)) wrong[0] = "the button could not be pressed";
            }
            if (t == 85) {
                if (wrong[0] == null) wrong[0] = p.wrong(true);
                if (wrong[0] == null && p.thrown(helper, true) < 1) wrong[0] = "the geyser should throw up who stands on it now";
                for (int i = 0; i < 3; i++) if (wrong[0] == null && (inBlocks(p.level, cows[i]) || cows[i].getHealth() < cows[i].getMaxHealth() || Math.abs(cows[i].getY() - p.foot.getY() - (i < 2 ? 3 : 0)) > 0.01))
                    wrong[0] = "cow " + i + " should be unhurt and in no block: " + cows[i].position().subtract(Vec3.atLowerCornerOf(p.foot)) + ", health " + cows[i].getHealth();
                for (BlockPos q : BlockPos.betweenClosed(p.around.minX(), p.around.minY(), p.around.minZ(), p.around.maxX(), p.around.maxY(), p.around.maxZ())) p.level.setBlock(q, Blocks.AIR.defaultBlockState(), QUIET);
                p.up.forEach((q, s) -> p.level.setBlock(q, s, QUIET));              // unlocked, and loaded as it was before
                RisingRoutes.forget(p.route);
            }
            if (t < 110) return;
            if (wrong[0] == null) wrong[0] = p.wrong(true);
            finish(helper, p, wrong[0], done, cows);
        });
    }

    /** Solved where the chunks were not there, and stopped halfway: down at the next look, and what a player has put there stays. The geyser keeps its sleep when it is saved. */
    static void ofAnOldWorld(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 180, 2);
        Platform p = Platform.of(helper, RisingRoute.DREAM_PATHWAY, rel, "sink_old_world");
        BlockPos mine = p.foot.offset(4, 10, 4);
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            p.build();
            p.level.setBlock(p.foot.offset(3, 9, 0), Blocks.GOLD_BLOCK.defaultBlockState(), QUIET);     // in the platform's way
            p.level.setBlock(mine, Blocks.GOLD_BLOCK.defaultBlockState(), QUIET);
        }, (t, done) -> {
            if (t == 22) {
                var geyser = (LabyrinthGeyserBlockEntity) p.level.getBlockEntity(p.geyser(false));
                if (geyser == null || !geyser.asleep()) wrong[0] = "the geyser should be there and sleep";
                else {
                    var again = (LabyrinthGeyserBlockEntity) LabyrinthGeyserBlockEntity.loadStatic(p.geyser(false), geyser.getBlockState(), geyser.saveWithFullMetadata(p.level.registryAccess()), p.level.registryAccess());
                    if (again == null || again.getType() != McSlimeBlockEntities.LABYRINTH_GEYSER.get() || !again.asleep() || !geyser.getUpdateTag(p.level.registryAccess()).getBooleanOr("Asleep", false)) wrong[0] = "the geyser should sleep on after loading, for the player too";
                }
                LinkNodeManager.unlock(p.level, p.sink.flag());
                RisingRoutes.forget(p.route);                                 // stopped before it moved
            }
            if (t == 44) {
                for (BlockPos q : List.of(p.foot.offset(3, 9, 0), mine)) {
                    if (wrong[0] == null && !p.level.getBlockState(q).is(Blocks.GOLD_BLOCK)) wrong[0] = "a player's block was taken away at " + q.subtract(p.foot).toShortString();
                    p.level.setBlock(q, Blocks.AIR.defaultBlockState(), QUIET);
                }
                if (wrong[0] == null) wrong[0] = p.wrong(true);
                // as the server leaves it when it stops halfway down: five blocks lower, and the geyser asleep
                p.level.setBlock(p.geyser(true), Blocks.AIR.defaultBlockState(), QUIET);
                for (BlockPos q : BlockPos.betweenClosed(p.foot.offset(-5, 0, -5), p.foot.offset(5, 18, 5))) p.level.setBlock(q, Blocks.AIR.defaultBlockState(), QUIET);
                p.up.forEach((q, s) -> { if (q.getY() - 5 >= p.foot.getY()) p.level.setBlock(q.below(5), s, QUIET); });
                McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().cells(p.geyser(false).below(5)).forEach((q, s) -> p.level.setBlock(q, s, QUIET));
                RisingRoutes.forget(p.route);
            }
            if (t < 66) return;
            if (wrong[0] == null) wrong[0] = p.wrong(true);
            finish(helper, p, wrong[0], done);
        });
    }

    /** A platform whose structure file is not there: its switch does nothing, and the server goes on (it stopped with an exception, 2026-12-26). */
    static void withoutItsStructure(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 3, 2), low = helper.absolutePos(rel);
        String flag = "switch:test_no_structure_" + level.getGameTime();
        RisingRoute.Slide slide = new RisingRoute.Slide(McSlimeMod.id("test/there_is_no_such_platform"), low, Direction.WEST, 3, flag);
        RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(slide));
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            level.setBlock(low, Blocks.GOLD_BLOCK.defaultBlockState(), QUIET);
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }, (t, done) -> {
            if (t == 25) LinkNodeManager.unlock(level, flag);
            if (t < 60) return;
            boolean whole = level.getBlockState(low).is(Blocks.GOLD_BLOCK);
            RisingRoutes.TEST.removeIf(r -> r.route() == route);
            RisingRoutes.forget(route);
            level.setBlock(low, Blocks.AIR.defaultBlockState(), QUIET);
            if (!whole) helper.fail("a platform without its structure should leave the blocks there alone");
            else done.run();
        });
    }

    /** A platform comes out of its wall: its front first, pushing on who is in its way, and as the structure has it in the end; in an old world at once. */
    static void outOfTheWall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 210, 2), low = helper.absolutePos(rel);
        String flag = "switch:test_slide_" + level.getGameTime();
        RisingRoute.Slide slide = new RisingRoute.Slide(RisingRoute.DREAM_LIGHTHOUSE_GATE.sinks().getFirst().structure(), low, Direction.WEST, 7, flag);      // 7 x 7 x 7
        RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(slide));
        Map<BlockPos, BlockState> want = RisingRouteGameTests.blocks(slide.structure(), low);
        BlockPos wall = low.offset(7, 0, 0), past = low.offset(12, 6, 6), far = low.offset(-9, -1, 0);
        Cow[] cow = {null};
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            for (BlockPos p : BlockPos.betweenClosed(far, past)) level.setBlock(p, (p.getX() >= wall.getX() || p.getY() < low.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), QUIET);
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
            cow[0] = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
            cow[0].goalSelector.removeAllGoals(g -> true);
            cow[0].setPos(low.getX() + 5.5, low.getY(), low.getZ() + 3.5);
            level.addFreshEntity(cow[0]);
        }, (t, done) -> {
            if (t == 25) {
                if (BlockPos.betweenClosedStream(low, wall.offset(-1, 6, 6)).anyMatch(p -> !level.getBlockState(p).isAir())) wrong[0] = "nothing should stand there yet";
                LinkNodeManager.unlock(level, flag);
            }
            if (t == 25 + 4 * 3 + 2 && wrong[0] == null) {
                for (var e : want.entrySet()) {
                    BlockPos p = e.getKey().east(4);                             // three blocks are out: the structure's first three from the front
                    if (p.getX() < wall.getX() && level.getBlockState(p) != e.getValue()) wrong[0] = "on its way at " + p.subtract(low).toShortString() + " is " + level.getBlockState(p) + ", not " + e.getValue();
                }
                if (wrong[0] == null && !level.getBlockState(low.offset(0, 6, 3)).isAir()) wrong[0] = "its end should not be there yet";
            }
            if (t == 80) {
                if (wrong[0] == null) wrong[0] = stands(level, low, want);
                if (wrong[0] == null && (inBlocks(level, cow[0]) || cow[0].getHealth() < cow[0].getMaxHealth())) wrong[0] = "who was in its way should be free and unhurt: " + cow[0].position().subtract(Vec3.atLowerCornerOf(low));
                if (wrong[0] == null && BlockPos.betweenClosedStream(wall, past).anyMatch(p -> !level.getBlockState(p).is(Blocks.STONE))) wrong[0] = "the wall should be whole";
                for (BlockPos p : BlockPos.betweenClosed(low, wall.offset(-1, 6, 6))) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
                RisingRoutes.forget(route);                                      // as in a world that was saved before it came out
            }
            if (t < 105) return;
            if (wrong[0] == null) wrong[0] = stands(level, low, want);
            RisingRoutes.TEST.removeIf(r -> r.route() == route);
            RisingRoutes.forget(route);
            for (BlockPos p : BlockPos.betweenClosed(far, past)) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
            cow[0].discard();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }

    private static String stands(ServerLevel level, BlockPos low, Map<BlockPos, BlockState> want) {
        for (BlockPos p : BlockPos.betweenClosed(low, low.offset(6, 6, 6))) if (level.getBlockState(p) != want.getOrDefault(p, Blocks.AIR.defaultBlockState()))
            return "in the end at " + p.subtract(low).toShortString() + " is " + level.getBlockState(p) + ", not " + want.get(p);
        return null;
    }

    private static void finish(GameTestHelper helper, Platform p, String wrong, Runnable done, Cow... cows) {
        for (Cow cow : cows) cow.discard();
        p.end();
        if (wrong != null) helper.fail(wrong);
        else done.run();
    }
}
