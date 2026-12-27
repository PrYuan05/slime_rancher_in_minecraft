package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.LightSourceBlock.LightSourceBlockEntity;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.mechanic.disruption.FlameBarrier;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/** A light source that is told which block to shine at ({@link RadiantBeamNetwork#traceAimed}), and that all the others shine as they did. */
final class AimedBeamGameTests {
    private AimedBeamGameTests() {}

    private static final BlockState ORB = McSlimeBlocks.LIGHT_ORB.get().defaultBlockState();

    /** What stands two blocks high, by the block the beam meets: its upper half. */
    private static void put(ServerLevel level, BlockPos upper, BlockState state) { level.setBlock(upper.below(), state, Block.UPDATE_ALL); }

    private static void away(ServerLevel level, BlockPos upper) {
        level.setBlock(upper, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(upper.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void load(ServerLevel level, BlockPos a, BlockPos b) {
        ChunkPos.rangeClosed(ChunkPos.containing(BlockPos.min(a, b)), ChunkPos.containing(BlockPos.max(a, b))).forEach(c -> level.getChunk(c.x(), c.z()));
    }

    /** From the beam puzzle's tower to the first pillar, from the museum to the gazebo, and one steeply up: to a projector and on as ever; not through a wall or flames. */
    static void shinesAtItsAim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lens = helper.absolutePos(BlockPos.ZERO).above(150);
        for (BlockPos way : List.of(new BlockPos(18, 0, -69), new BlockPos(125, -1, 0), new BlockPos(-20, 50, 30))) {
            BlockPos aim = lens.offset(way), orb = aim.east(10);
            load(level, lens, orb);
            load(level, orb, aim);
            Vec3 from = Vec3.atCenterOf(lens), to = Vec3.atCenterOf(aim), along = to.subtract(from).normalize();
            String gate = "gate:gametest_aimed_" + aim.asLong();
            put(level, aim, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, Direction.EAST));
            put(level, orb, ORB);
            ((LightOrbBlockEntity) level.getBlockEntity(orb.below())).setGateId(gate);
            List<BeamSegment> legs = List.of();
            for (int i = 0; i < 4; i++) legs = RadiantBeamNetwork.traceAimed(level, lens, aim, 5);
            List<BeamSegment> free = legs;
            BeamSegment first = legs.getFirst();
            helper.assertTrue(legs.size() == 2 && first.from().equals(lens) && first.to().equals(aim) && first.end() == End.LINK, "to the projector " + way + ": " + legs);
            helper.assertTrue(first.start().distanceTo(from.add(along.scale(0.375D))) < 1.0E-6D && first.tip().distanceTo(to) < 1.0D, "from the lens to its disc: " + first);
            helper.assertTrue(legs.get(1).to().equals(orb) && LinkNodeManager.isUnlocked(level, gate), "and on to the orb, which opens its gate: " + legs);

            BlockPos wall = BlockPos.containing(from.lerp(to, 0.4D));
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            legs = RadiantBeamNetwork.traceAimed(level, lens, aim, 0);
            level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            first = legs.getFirst();
            Vec3 tip = first.tip();
            helper.assertTrue(legs.size() == 1 && first.to().equals(wall) && first.end().isWall(), "a wall in between stops it: " + legs);
            helper.assertTrue(tip.subtract(from).cross(along).length() < 1.0E-6D && new AABB(wall).distanceToSqr(tip) < 1.0E-9D, "on its own line, at the wall: " + tip);
            double face = first.end() == End.WALL_X ? tip.x : first.end() == End.WALL_Z ? tip.z : tip.y;
            helper.assertTrue(Math.abs(face - Math.round(face)) < 1.0E-6D, "at the face it comes in through: " + first);

            Vec3 middle = from.lerp(to, 0.5D);
            FlameWall flames = new FlameWall(middle.x, middle.y - 1.5D, middle.z, Math.abs(way.getX()) > Math.abs(way.getZ()) ? 90 : 0, 8, 3.5F, 0, 0);
            FlameBarrier.TEST.add(flames);
            try {
                legs = RadiantBeamNetwork.traceAimed(level, lens, aim, 0);
            } finally {
                FlameBarrier.TEST.remove(flames);
            }
            helper.assertTrue(legs.size() == 1 && legs.getFirst().end() == End.AIR && legs.getFirst().tip().distanceTo(middle) < 1.5D, "and so do flames: " + legs);
            helper.assertTrue(RadiantBeamNetwork.traceAimed(level, lens, aim, 0).equals(free), "as before once they are out");

            away(level, aim);
            legs = RadiantBeamNetwork.traceAimed(level, lens, aim, 0);
            helper.assertTrue(legs.size() == 1 && legs.getFirst().end() == End.AIR && legs.getFirst().to().equals(aim), "with nothing there it ends there: " + legs);
            for (int off = 3; off >= 2; off--) {
                BlockPos beside = aim.relative(Direction.EAST, off);
                if (way.getX() > 100) beside = aim.relative(Direction.SOUTH, off);
                put(level, beside, ORB);
                legs = RadiantBeamNetwork.traceAimed(level, lens, aim, 0);
                away(level, beside);
                helper.assertTrue(legs.getFirst().to().equals(off == 2 ? beside : aim), "it takes hold of what is 2 blocks beside, and no farther: " + off + ", " + legs);
            }
            away(level, orb);
            RadiantBeamNetwork.clearSource(level, lens);
        }
        helper.assertTrue(RadiantBeamNetwork.canAim(lens, lens.east(128)) && !RadiantBeamNetwork.canAim(lens, lens.east(129)) && !RadiantBeamNetwork.canAim(lens, lens), "up to 128 blocks");
        helper.succeed();
    }

    /** Every other beam goes 48 blocks one of eight ways, or up, and not one more. */
    static void theOthersAsBefore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lens = helper.absolutePos(BlockPos.ZERO).above(150);
        load(level, lens.offset(-50, 0, -50), lens.offset(50, 0, 50));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int[] step = {dx, dx == 0 && dz == 0 ? 1 : 0, dz};
            BlockPos last = lens.offset(step[0] * 48, step[1] * 48, step[2] * 48), past = last.offset(step[0], step[1], step[2]);
            level.setBlock(past, ORB, Block.UPDATE_CLIENTS);
            List<BeamSegment> legs = RadiantBeamNetwork.traceAndCharge(level, lens, step, 0);
            away(level, past.above());
            Vec3 way = new Vec3(step[0], step[1], step[2]).normalize(), from = Vec3.atCenterOf(lens).add(way.scale(0.375D));
            helper.assertTrue(legs.equals(List.of(new BeamSegment(lens, last, End.AIR, from, Vec3.atCenterOf(last)))), "48 blocks and no more: " + legs);
            level.setBlock(last, ORB, Block.UPDATE_CLIENTS);
            legs = RadiantBeamNetwork.traceAndCharge(level, lens, step, 0);
            away(level, last.above());
            helper.assertTrue(legs.size() == 1 && legs.getFirst().end() == End.LINK && legs.getFirst().to().equals(last), "all of the 48: " + legs);
        }
        RadiantBeamNetwork.clearSource(level, lens);
        helper.succeed();
    }

    /** What it is told is saved with it, and goes along with it; one that was never told, or told too far, shines the way it faces. */
    static void aimIsSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1)), lens = at.above(), aim = helper.absolutePos(new BlockPos(4, 3, 11)), other = at.offset(5, 6, 7);
        BlockState state = McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.EAST);
        level.setBlock(at, state, Block.UPDATE_ALL);
        put(level, aim, ORB);
        level.setBlock(lens.east(9), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        LightSourceBlockEntity source = (LightSourceBlockEntity) level.getBlockEntity(at);
        CompoundTag old = source.saveWithFullMetadata(level.registryAccess());
        source.setAim(aim);
        CompoundTag saved = source.saveWithFullMetadata(level.registryAccess());
        helper.assertTrue(!old.contains("Aim") && ((LightSourceBlockEntity) BlockEntity.loadStatic(at, state, old, level.registryAccess())).aim() == null, "one from an old world: " + old);
        BlockPos moved = ((LightSourceBlockEntity) BlockEntity.loadStatic(other, state, saved, level.registryAccess())).aim();
        helper.assertTrue(moved != null && moved.subtract(other).equals(aim.subtract(at)), "saved, and moved along: " + saved);
        Runnable aimed = () -> helper.assertTrue(to(level, lens, aim), "it shines at the orb"), ahead = () -> helper.assertTrue(to(level, lens, lens.east(9)), "it shines the way it faces");
        helper.startSequence()
                .thenWaitUntil(aimed)
                .thenExecute(() -> source.setAim(lens.north(129)))
                .thenWaitUntil(ahead)
                .thenExecute(() -> source.setAim(aim))
                .thenWaitUntil(aimed)
                .thenExecute(() -> source.setAim(null))
                .thenWaitUntil(ahead)
                .thenExecute(() -> away(level, lens))
                .thenSucceed();
    }

    /** Whether the beam from {@code lens} ends its first leg at {@code there}. */
    private static boolean to(ServerLevel level, BlockPos lens, BlockPos there) {
        List<BeamSegment> legs = RadiantBeamNetwork.activeIn(level).get(lens);
        return legs != null && legs.getFirst().to().equals(there) && legs.getFirst().end() != End.AIR;
    }

    /**
     * A player stands at the far end, 120 blocks from the light source, where the game would not load it for them: its beam runs from end to end all
     * the same. Its chunk is let go once nobody is about, and the beam is back with it. A beam whose far end is not loaded stays as it was.
     */
    static void fromEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(0, 60, 3100), here = helper.absolutePos(rel), lens = here.east(120), up = here.above(6), farUp = lens.above(6);
        String gate = "gate:gametest_far_beam_" + here.asLong();
        int[] step = {0}, since = {0};
        Object[] kept = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            helper.assertTrue(!level.hasChunkAt(lens), "nothing should be loaded there yet");
            helper.assertTrue(RadiantBeamNetwork.traceAimed(level, up, farUp, 0).isEmpty() && !RadiantBeamNetwork.activeIn(level).containsKey(up), "nobody knows yet how far it gets");
            put(level, here, ORB);
            ((LightOrbBlockEntity) level.getBlockEntity(here.below())).setGateId(gate);
            RadiantBeamNetwork.hold(level, lens, here);
            load(level, here.offset(0, 0, -16), lens.offset(16, 0, 16));
        }, (t, done) -> {
            helper.assertTrue(t - since[0] < 350, "step " + step[0] + " takes too long: loaded " + level.hasChunkAt(lens) + ", beam " + RadiantBeamNetwork.activeIn(level).get(lens));
            boolean shines = to(level, lens, here);
            switch (step[0]) {
                case 0 -> {
                    RadiantBeamNetwork.hold(level, lens, here);
                    if (!level.hasChunkAt(lens)) return;
                    level.setBlock(lens.below(), McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState(), Block.UPDATE_ALL);
                    ((LightSourceBlockEntity) level.getBlockEntity(lens.below())).setAim(here);
                }
                case 1 -> {   // by itself: its chunk runs
                    if (!shines || !LinkNodeManager.isUnlocked(level, gate)) return;
                    List<BeamSegment> legs = RadiantBeamNetwork.traceAimed(level, up, farUp, 0);
                    helper.assertTrue(legs.size() == 1 && legs.getFirst().to().equals(farUp), "all of it is loaded: " + legs);
                    kept[0] = legs;
                    for (int cx = here.getX() >> 4; cx <= lens.getX() >> 4; cx++) for (int radius = 0; radius < 2; radius++)
                        level.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, new ChunkPos(cx, here.getZ() >> 4), radius);
                }
                case 2 -> {
                    if (level.hasChunkAt(lens)) return;
                    helper.assertTrue(RadiantBeamNetwork.traceAimed(level, up, farUp, 0).equals(kept[0]) && kept[0].equals(RadiantBeamNetwork.activeIn(level).get(up)), "the other beam should stay as it was");
                    RadiantBeamNetwork.clearSource(level, lens);   // the game does that as it puts the chunk away, which it has no time for in a test
                    RadiantBeamNetwork.hold(level, lens, here);
                }
                case 3 -> {   // by itself again, told as it was
                    if (!shines) return;
                    away(level, lens);
                    away(level, here);
                    RadiantBeamNetwork.clearSource(level, up);
                    done.run();
                }
                default -> { return; }
            }
            step[0]++;
            since[0] = t;
        });
        Vec3 beside = Vec3.atCenterOf(here.east(60));
        for (Map.Entry<Vec3, Boolean> e : Map.of(Vec3.atCenterOf(here), true, Vec3.atCenterOf(here.west(127)), true, Vec3.atCenterOf(here.west(129)), false,
                Vec3.atCenterOf(lens.east(127)), true, Vec3.atCenterOf(lens.east(129)), false, beside.add(0, 0, 127), true, beside.add(0, 0, 129), false).entrySet())
            helper.assertTrue(RadiantBeamNetwork.near(e.getKey(), lens, here) == e.getValue(), "near enough to keep it loaded? " + e);
    }
}
