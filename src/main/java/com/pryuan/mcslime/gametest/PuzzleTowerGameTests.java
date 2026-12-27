package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LightOrbBlock;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.LightSourceBlock.LightSourceBlockEntity;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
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

/** The sky's beam puzzle tower ({@link RisingRoute#SKY_PUZZLE_TOWER}, 2026-12-27), in the part of its own building that the light and the column are in. */
final class PuzzleTowerGameTests {
    private PuzzleTowerGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** In the building's own coordinates, as everything here: the hall, the top floor over it and the bronze door; the light source up there, and the orb. */
    private static final BoundingBox PART = new BoundingBox(104, 113, -31, 124, 131, 6);
    private static final BlockPos SOURCE = new BlockPos(113, 127, -9), ORB = new BlockPos(110, 127, 3), DOOR = new BlockPos(117, 117, -28), PILLAR = new BlockPos(131, 116, -78);

    /** The tower at {@code by} from its own place, with flags of its own. */
    private record Tower(ServerLevel level, BlockPos by, RisingRoute route, Map<BlockPos, BlockState> building, Map<BlockPos, BlockState> column) {
        static Tower of(ServerLevel level, BlockPos by, String flag) {
            RisingRoute real = RisingRoute.SKY_PUZZLE_TOWER.moved(by);
            RisingRoute.Sink s = real.sinks().getFirst();
            RisingRoute.Aim a = real.aims().getFirst();
            RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), List.of(new RisingRoute.Door(real.doors().getFirst().at(), flag + "_down")), List.of(), real.soft(),
                    List.of(new RisingRoute.Sink(s.structure(), s.low(), s.drop(), s.geyser(), flag, flag + "_down")), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(new RisingRoute.Aim(a.source(), a.at(), flag + "_down")));
            Map<BlockPos, BlockState> building = new HashMap<>(), column = RisingRouteGameTests.blocks(s.structure(), s.low());
            column.values().removeIf(BlockState::isAir);
            RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/sky_puzzle_tower"), LeafDoorGameTests.Leaf.origin("sky_puzzle_tower").offset(by)).forEach((p, state) -> {
                if (!state.isAir() && PART.isInside(p.subtract(by)) && !column.containsKey(p)) building.put(p, state);
            });
            return new Tower(level, by, route, building, column);
        }

        String flag() {
            return route.sinks().getFirst().flag();
        }

        /** The tower with its column {@code k} blocks down, the door shut, and a light orb that waits on the pillar. */
        void lay(int k) {
            clear();
            building.forEach((p, s) -> level.setBlock(p, s, QUIET));
            column.forEach((p, s) -> { if (p.getY() - k >= route.sinks().getFirst().low().getY()) level.setBlock(p.below(k), s, QUIET); });
            McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get().cells(DOOR.offset(by), Direction.NORTH).forEach((p, s) -> level.setBlock(p, s, QUIET));
            device(PILLAR, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        }

        void device(BlockPos at, BlockState state) {
            level.setBlock(at.offset(by), state, QUIET);
            level.setBlock(at.above().offset(by), state.isAir() ? state : McSlimeBlocks.PRISMA_UPPER.get().defaultBlockState(), QUIET);
        }

        void projector(BlockPos at, Direction facing, boolean diagonal) {
            device(at, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, facing).setValue(RadiantProjectorBlock.DIAGONAL, diagonal));
        }

        void clear() {
            for (BlockPos p : BlockPos.betweenClosed(PART.minX(), PART.minY(), PART.minZ(), PART.maxX(), PART.maxY(), PART.maxZ())) if (!level.getBlockState(p.offset(by)).isAir()) level.setBlock(p.offset(by), Blocks.AIR.defaultBlockState(), QUIET);
            device(PILLAR, Blocks.AIR.defaultBlockState());
        }

        void end() {
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            RisingRoutes.forget(route);
            clear();
        }

        Gate door() {
            return level.getBlockState(DOOR.offset(by)).getValueOrElse(LabyrinthCopperGateBlock.GATE, Gate.OPEN);
        }

        LightSourceBlockEntity source(int k) {
            return level.getBlockEntity(SOURCE.below(k).offset(by)) instanceof LightSourceBlockEntity be ? be : null;
        }

        /** What is wrong while it is not all done yet: the door stays shut until the column is down, and the light goes its new way only once the door is open. */
        String early() {
            LightSourceBlockEntity low = source(11);
            if (low == null) return door() == Gate.SHUT ? null : "the door should stay shut until the column is down";
            return door() == Gate.OPEN || low.aim() == null ? null : "the light should not go out through a shut door";
        }

        /** What is wrong with it in the end; null if nothing is. */
        String wrong() {
            Map<BlockPos, BlockState> down = RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/sky_puzzle_tower_lift_lowered"), route.sinks().getFirst().low());
            for (BlockPos p : column.keySet()) {
                BlockState is = level.getBlockState(p), its = down.getOrDefault(p, Blocks.AIR.defaultBlockState());
                if (is != its) return p.subtract(by).toShortString() + " of the column is " + is + ", not " + its;
            }
            if (door() != Gate.OPEN) return "the door should be open, not " + door();
            BlockPos lens = SOURCE.below(10).offset(by), to = PILLAR.above().offset(by);
            if (source(11) == null || !to.equals(source(11).aim())) return "the light source should shine at the pillar";
            List<BeamSegment> beam = RadiantBeamNetwork.activeIn(level).getOrDefault(lens, List.of());
            if (beam.size() != 1 || beam.getFirst().end() != RadiantBeamNetwork.End.LINK || !beam.getFirst().to().equals(to)) return "one beam should go from the hall to the pillar: " + beam;
            return level.getBlockState(PILLAR.offset(by)).getValue(LightOrbBlock.ACTIVATED) ? null : "the light should have reached what stands on the pillar";
        }
    }

    /**
     * Solved as a player does it, with three projectors: the column comes down with who stands on it, then the door opens, then the light goes out to
     * the first pillar. It stays so when the server starts again, and a tower that was left with its column halfway gets there too.
     */
    static void solved(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 60, 3400), middle = new BlockPos(122, 115, -38), by = helper.absolutePos(rel).subtract(middle);
        ServerLevel level = helper.getLevel();
        Tower[] now = {Tower.of(level, by, "gate:test_puzzle_tower_" + level.getGameTime())};
        Cow[] cow = new Cow[1];
        int[] since = {0}, stage = {0};
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 44, () -> {
            Tower t = now[0];
            t.lay(0);
            t.device(ORB, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
            ((LightOrbBlockEntity) level.getBlockEntity(ORB.offset(by))).setGateId(t.flag());
            t.projector(new BlockPos(113, 127, -19), Direction.EAST, false);
            t.projector(new BlockPos(121, 127, -19), Direction.SOUTH, false);
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, t.route));
            cow[0] = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
            cow[0].goalSelector.removeAllGoals(g -> true);
            cow[0].setPos(Vec3.atLowerCornerOf(by).add(112.2, 127, -8.5));
            level.addFreshEntity(cow[0]);
        }, (tick, done) -> {
            Tower t = now[0];
            int past = tick - since[0];
            if (wrong[0] == null) wrong[0] = t.early();
            if (stage[0] == 0 && past == 45) {
                if (wrong[0] == null && (LinkNodeManager.isUnlocked(level, t.flag()) || t.source(0) == null || t.door() != Gate.SHUT)) wrong[0] = "nothing should happen before the light is in the orb";
                t.projector(new BlockPos(121, 127, -8), Direction.SOUTH, true);
            }
            if (stage[0] == 0 && past > 45 && LinkNodeManager.isUnlocked(level, t.flag())) {
                stage[0] = 1;
                since[0] = tick;
            } else if (stage[0] == 0 && past > 120 && wrong[0] == null) wrong[0] = "three projectors should lead the light to the orb: " + RadiantBeamNetwork.activeIn(level).get(SOURCE.above().offset(by));
            if (stage[0] == 1 && past == 150) {
                if (wrong[0] == null) wrong[0] = t.wrong();
                double y = cow[0].getY() - by.getY();
                if (wrong[0] == null && (Math.abs(y - 116) > 0.02 || cow[0].getHealth() < cow[0].getMaxHealth() || !level.noBlockCollision(cow[0], cow[0].getBoundingBox().deflate(0.01)))) wrong[0] = "who stood on the column should stand on it still, free and unhurt: at " + y + ", health " + cow[0].getHealth();
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                player.setPos(Vec3.atLowerCornerOf(by).add(111.6, 119, -8.5));
                player.fallDistance = 8;
                if (wrong[0] == null && !RisingRoutes.soften(t.route, player)) wrong[0] = "who falls down the shaft that the column has left should land unhurt";
                RisingRoutes.forget(t.route);                                        // the server is stopped and started again
                stage[0] = 2;
                since[0] = tick;
            }
            if (stage[0] == 2 && past == 45) {
                if (wrong[0] == null) wrong[0] = t.wrong();
                t.end();
                // as the server leaves it when it stops with the column five blocks down
                Tower halfway = now[0] = Tower.of(level, by, t.flag() + "_halfway");
                halfway.lay(5);
                LinkNodeManager.unlock(level, halfway.flag());
                RisingRoutes.TEST.add(new RisingRoutes.Trial(level, halfway.route));
                stage[0] = 3;
                since[0] = tick;
            }
            if (wrong[0] == null && !(stage[0] == 3 && past == 130)) return;
            if (wrong[0] == null) wrong[0] = t.wrong();
            cow[0].discard();
            now[0].end();
            if (wrong[0] != null) helper.fail("stage " + stage[0] + ", " + (tick - since[0]) + ": " + wrong[0]);
            else done.run();
        });
    }
}
