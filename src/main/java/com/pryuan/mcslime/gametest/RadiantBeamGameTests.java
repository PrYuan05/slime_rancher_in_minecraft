package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.ArrayList;

/** A radiant beam takes hold of a device beside it (user 2026-12-23: 「自動吸附較近的光束」); numbers in BeamSnap. */
final class RadiantBeamGameTests {
    private RadiantBeamGameTests() {}

    private static final BlockPos SOURCE = new BlockPos(1, 2, 1);

    private static List<BeamSegment> beam(GameTestHelper helper, int pulses) {
        List<BeamSegment> out = List.of();
        for (int i = 0; i < pulses; i++) out = RadiantBeamNetwork.traceAndCharge(helper.getLevel(), helper.absolutePos(SOURCE), Direction.EAST, 5);
        return out;
    }

    private static void projector(GameTestHelper helper, BlockPos at, Direction facing) {
        helper.setBlock(at, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, facing));
    }

    private static void clear(GameTestHelper helper) { RadiantBeamNetwork.clearSource(helper.getLevel(), helper.absolutePos(SOURCE)); }

    /** East past a projector two blocks beside the line, on from it to an orb beside its own line, which opens its gate. */
    static void takesHold(GameTestHelper helper) {
        String gate = "gate:gametest_beam_snap_" + helper.absolutePos(BlockPos.ZERO).asLong();
        BlockPos pj = new BlockPos(8, 2, 3), orb = new BlockPos(10, 2, 9);
        projector(helper, pj, Direction.SOUTH);
        helper.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get());
        ((LightOrbBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(orb))).setGateId(gate);
        List<BeamSegment> legs = beam(helper, 4);
        BlockPos pjAim = helper.absolutePos(pj).above(), orbAim = helper.absolutePos(orb).above();
        helper.assertTrue(legs.size() == 2 && legs.get(0).to().equals(pjAim) && legs.get(1).from().equals(pjAim) && legs.get(1).to().equals(orbAim), "source, projector, orb: " + legs);
        helper.assertTrue(legs.get(0).end() == End.LINK && legs.get(1).end() == End.LINK, "both legs end on a device");
        helper.assertTrue(LinkNodeManager.isUnlocked(helper.getLevel(), gate), "the orb it took hold of should open its gate");
        clear(helper);
        helper.succeed();
    }

    /** What stands straight ahead comes first, even farther off; else the nearest; and nothing at all beyond 20 degrees. */
    static void picksOne(GameTestHelper helper) {
        BlockPos ahead = new BlockPos(13, 2, 1), near = new BlockPos(8, 2, 3), nearer = new BlockPos(7, 2, 0), wall = new BlockPos(16, 2, 1);
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(SOURCE.offset(4, 0, 4), McSlimeBlocks.LIGHT_ORB.get());   // 45 degrees off
        List<BeamSegment> legs = beam(helper, 1);
        helper.assertTrue(legs.size() == 1 && legs.get(0).end() == End.WALL && legs.get(0).to().equals(helper.absolutePos(wall)), "too far to the side: " + legs);
        // two as near as each other and as much in line: the same one every time, whichever was put there first
        BlockPos twin = new BlockPos(8, 2, -1);
        helper.setBlock(near, McSlimeBlocks.LIGHT_ORB.get());
        helper.setBlock(twin, McSlimeBlocks.LIGHT_ORB.get());
        BlockPos first = beam(helper, 1).get(0).to();
        helper.assertTrue(first.equals(helper.absolutePos(near).above()) || first.equals(helper.absolutePos(twin).above()), "one of the two: " + first);
        for (int i = 0; i < 4; i++) {
            BlockPos again = i % 2 == 0 ? near : twin;
            helper.setBlock(again.above(), Blocks.AIR);
            helper.setBlock(again, Blocks.AIR);
            beam(helper, 1);
            helper.setBlock(again, McSlimeBlocks.LIGHT_ORB.get());
            helper.assertTrue(beam(helper, 1).get(0).to().equals(first), "two alike, the same one every time");
        }
        helper.setBlock(nearer, McSlimeBlocks.LIGHT_ORB.get());
        for (int i = 0; i < 5; i++) {
            legs = beam(helper, 1);
            helper.assertTrue(legs.get(0).to().equals(helper.absolutePos(nearer).above()), "the nearest of two, every time: " + legs);
        }
        helper.setBlock(ahead, McSlimeBlocks.LIGHT_ORB.get());
        // the beam of a lone source block runs at its own height, where the orb's lower half stands
        legs = beam(helper, 1);
        helper.assertTrue(legs.get(0).to().equals(helper.absolutePos(ahead)), "straight ahead comes first: " + legs);
        clear(helper);
        helper.succeed();
    }

    /** A wall between them keeps it from taking hold, and it runs on to the wall ahead, whose face it stops at. */
    static void notThroughWalls(GameTestHelper helper) {
        BlockPos orb = new BlockPos(9, 2, 3);
        helper.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get());
        for (int y = 1; y <= 4; y++) for (int z = 2; z <= 5; z++) helper.setBlock(new BlockPos(6, y, z), Blocks.STONE);
        helper.setBlock(new BlockPos(12, 2, 1), Blocks.STONE);
        List<BeamSegment> legs = beam(helper, 1);
        BeamSegment leg = legs.get(0);
        helper.assertTrue(legs.size() == 1 && leg.end() == End.WALL && leg.to().equals(helper.absolutePos(new BlockPos(12, 2, 1))), "to the wall ahead: " + legs);
        helper.assertTrue(Math.abs(leg.tip().x - helper.absolutePos(new BlockPos(12, 2, 1)).getX()) < 1.0E-6D, "it stops at the wall's face, not inside: " + leg.tip());
        clear(helper);
        helper.succeed();
    }

    /** A projector the beam has been through is never taken hold of again, and one facing the beam does not take it. */
    static void neverBack(GameTestHelper helper) {
        BlockPos a = new BlockPos(7, 2, 1), b = new BlockPos(7, 2, 8);
        BlockPos wall = new BlockPos(7, 2, 14);
        helper.setBlock(wall, Blocks.STONE);
        projector(helper, a, Direction.SOUTH);
        projector(helper, b, Direction.NORTH);      // straight ahead of the first, throwing it back past it
        List<BeamSegment> legs = beam(helper, 1);
        helper.assertTrue(legs.size() == 3 && legs.get(2).to().equals(helper.absolutePos(a)), "it ends where it had been: " + legs);
        helper.setBlock(b, Blocks.AIR);
        helper.setBlock(b.above(), Blocks.AIR);
        projector(helper, b.east(2), Direction.NORTH);   // beside the line and facing the beam
        legs = beam(helper, 1);
        helper.assertTrue(legs.size() == 2 && legs.get(1).end() == End.WALL && legs.get(1).to().equals(helper.absolutePos(wall)), "a projector takes a beam beside it only from behind: " + legs);
        clear(helper);
        helper.succeed();
    }

    /**
     * Every beam puzzle there is, its real devices high above the arena: shut as it is generated, open once its
     * projectors are turned as intended. (Their walls are in LabyrinthLayoutTest, which traces them through the layout.)
     */
    static void puzzlesStillWork(GameTestHelper helper) {
        var level = helper.getLevel();
        Map<String, List<Mech>> puzzles = new TreeMap<>();
        for (Mech m : LabyrinthLayout.get().mechs())
            if (!m.id().isEmpty() && (m.kind() == MechKind.LIGHT_SOURCE || m.kind() == MechKind.PROJECTOR || m.kind() == MechKind.ORB)) puzzles.computeIfAbsent(m.id(), k -> new ArrayList<>()).add(m);
        helper.assertTrue(puzzles.size() == 4, "the Labyrinth's four: " + puzzles.keySet());
        // StoryStructureBuilder's two, from their templates: the Ember cave's and the Starlight hall's
        puzzles.put("ember", overworld(6, -3));
        puzzles.put("starlight", overworld(4, -9));
        BlockPos high = helper.absolutePos(BlockPos.ZERO).above(90);
        for (var e : puzzles.entrySet()) {
            List<Mech> ms = e.getValue();
            Mech src = ms.stream().filter(m -> m.kind() == MechKind.LIGHT_SOURCE).findFirst().orElseThrow();
            BlockPos lens = high.above();
            // a beam ends where no chunk is loaded: have all of them, between the devices too
            int x0 = ms.stream().mapToInt(Mech::x).min().orElseThrow() - src.x(), x1 = ms.stream().mapToInt(Mech::x).max().orElseThrow() - src.x();
            int z0 = ms.stream().mapToInt(Mech::z).min().orElseThrow() - src.z(), z1 = ms.stream().mapToInt(Mech::z).max().orElseThrow() - src.z();
            for (int cx = high.getX() + x0 >> 4; cx <= high.getX() + x1 >> 4; cx++) for (int cz = high.getZ() + z0 >> 4; cz <= high.getZ() + z1 >> 4; cz++) level.getChunk(cx, cz);
            for (boolean solved : new boolean[]{false, true}) {
                String gate = "gate:gametest_puzzle_" + e.getKey() + "_" + solved + "_" + high.asLong();
                List<BlockPos> placed = new ArrayList<>();
                for (Mech m : ms) {
                    BlockPos at = high.offset(m.x() - src.x(), m.y() - src.y(), m.z() - src.z());
                    LabyrinthChunkGenerator.placeMech(level, at, new Mech(m.x(), m.y(), m.z(), m.kind(), m.facing(), gate, m.count(), m.solution()), solved);
                    placed.add(at);
                }
                List<BeamSegment> legs = List.of();
                for (int i = 0; i < 6; i++) legs = RadiantBeamNetwork.traceAndCharge(level, lens, level.getBlockState(high).getValue(LightSourceBlock.FACING), 5);
                boolean open = LinkNodeManager.isUnlocked(level, gate);
                for (BlockPos at : placed) {
                    level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                RadiantBeamNetwork.clearSource(level, lens);
                helper.assertTrue(open == solved, e.getKey() + (solved ? " no longer opens the way it is meant to: " : " opens by itself: ") + legs);
            }
        }
        helper.succeed();
    }

    /** A lamp shining east, a projector {@code px} blocks on that starts facing south, an orb {@code oz} beside it to the north. */
    private static List<Mech> overworld(int px, int oz) {
        return List.of(new Mech(0, 0, 0, MechKind.LIGHT_SOURCE, LabyrinthLayout.Dir.EAST, "", 0, LabyrinthLayout.Dir.EAST),
                new Mech(px, 0, 0, MechKind.PROJECTOR, LabyrinthLayout.Dir.SOUTH, "", 0, LabyrinthLayout.Dir.NORTH),
                new Mech(px, 0, oz, MechKind.ORB, LabyrinthLayout.Dir.SOUTH, "", 0, LabyrinthLayout.Dir.SOUTH));
    }

    /** Beams are kept by level, and one whose light source is gone goes with it. */
    static void byLevel(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(SOURCE), lens = at.above();
        helper.setBlock(SOURCE, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.EAST));
        helper.succeedWhen(() -> {
            var here = RadiantBeamNetwork.activeIn(helper.getLevel());
            boolean standing = helper.getLevel().getBlockState(at).getBlock() instanceof LightSourceBlock;
            if (standing) {
                helper.assertTrue(here.containsKey(lens), "the source lights its beam by itself");
                var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
                helper.assertTrue(nether == null || !RadiantBeamNetwork.activeIn(nether).containsKey(lens), "not in the Nether, at the same place");
                // what a player arriving is sent, there and back through the network's bytes
                var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
                SyncBeamsPayload sent = RadiantBeamNetwork.allIn(helper.getLevel());
                SyncBeamsPayload.STREAM_CODEC.encode(buf, sent);
                helper.assertTrue(SyncBeamsPayload.STREAM_CODEC.decode(buf).equals(sent) && buf.readableBytes() == 0, "the packet arrives as it was sent");
                helper.assertTrue(sent.all() && sent.level() == Level.OVERWORLD && sent.beams().containsKey(lens), "with this beam in it");
                helper.assertTrue(nether == null || !RadiantBeamNetwork.allIn(nether).beams().containsKey(lens), "and not for the Nether");
                helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            helper.assertTrue(!RadiantBeamNetwork.activeIn(helper.getLevel()).containsKey(lens), "no source, no beam");
        });
    }
    private static void lit(GameTestHelper helper, BlockPos at, boolean lit, String why) {
        helper.assertTrue(helper.getBlockState(at).getValue(RadiantProjectorBlock.LIT) == lit, why);
    }

    private static void source(GameTestHelper helper, BlockPos at, Direction facing) {
        helper.setBlock(at, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, facing));
    }

    private static void away(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, Blocks.AIR);
        helper.setBlock(at.above(), Blocks.AIR);
    }

    /** Two sources shine on one projector: it stays lit until the last is gone, lights up again with the next, and goes out behind a wall. */
    static void lightsProjector(GameTestHelper helper) {
        BlockPos pj = new BlockPos(8, 2, 1), other = new BlockPos(8, 2, 9);
        projector(helper, pj, Direction.WEST);
        source(helper, SOURCE, Direction.EAST);
        source(helper, other, Direction.NORTH);
        lit(helper, pj, false, "unlit when it is put down");
        helper.startSequence()
                .thenWaitUntil(() -> lit(helper, pj, true, "a beam reaches it"))
                .thenIdle(6)                                           // the other source has shone too
                .thenExecute(() -> away(helper, SOURCE))
                .thenExecuteFor(24, () -> lit(helper, pj, true, "the other source still shines on it"))
                .thenExecute(() -> away(helper, other))
                .thenWaitUntil(() -> lit(helper, pj, false, "no source, no light"))
                .thenExecute(() -> source(helper, SOURCE, Direction.EAST))
                .thenWaitUntil(() -> lit(helper, pj, true, "a new source"))
                .thenExecute(() -> { for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(4, y, 1), Blocks.STONE); })
                .thenWaitUntil(() -> lit(helper, pj, false, "a wall in the way"))
                .thenExecute(() -> away(helper, SOURCE))
                .thenSucceed();
    }

    /** One taken hold of beside the beam lights up, and the next it is passed on to, but none that it misses; the beam runs as before. */
    static void lightsTheOneItTakesHoldOf(GameTestHelper helper) {
        BlockPos beside = new BlockPos(8, 2, 3), next = new BlockPos(8, 2, 9), missed = new BlockPos(3, 2, 9);
        projector(helper, beside, Direction.SOUTH);
        projector(helper, next, Direction.EAST);
        projector(helper, missed, Direction.EAST);
        List<BeamSegment> legs = beam(helper, 1);
        lit(helper, beside, true, "taken hold of: " + legs);
        lit(helper, next, true, "passed on to: " + legs);
        lit(helper, missed, false, "out of the beam's way");
        helper.assertTrue(beam(helper, 1).equals(legs), "the same beam once they are lit");
        clear(helper);
        helper.succeedWhen(() -> {
            lit(helper, beside, false, "the beam is gone");
            lit(helper, next, false, "the beam is gone");
        });
    }

    /**
     * Turned by a player, a projector stays lit and shines the new way at once; the one it shone on goes out, and one aimed up lights where it
     * points now. Turned on all the way round, it is as before.
     */
    static void lightsWhereItIsTurned(GameTestHelper helper) {
        BlockPos turned = new BlockPos(8, 2, 1), next = new BlockPos(8, 2, 9), up = new BlockPos(3, 2, 6);
        projector(helper, turned, Direction.SOUTH);
        projector(helper, next, Direction.EAST);
        helper.setBlock(new BlockPos(10, 3, 9), Blocks.STONE);         // the light goes no further than this
        helper.setBlock(up, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.AIM_UP, true));
        source(helper, SOURCE, Direction.EAST);
        Runnable asBefore = () -> {
            lit(helper, turned, true, "the source shines on it");
            lit(helper, next, true, "it shines south");
            lit(helper, up, false, "not that way");
        };
        helper.startSequence()
                .thenWaitUntil(asBefore)
                .thenExecute(() -> helper.useBlock(turned))
                .thenExecuteFor(24, () -> lit(helper, turned, true, "turning it does not put it out"))
                .thenExecute(() -> {
                    lit(helper, next, false, "it shines south-west now");
                    lit(helper, up, true, "one aimed up lights too");
                    for (int i = 0; i < 7; i++) helper.useBlock(turned);
                })
                .thenWaitUntil(asBefore)
                .thenExecute(() -> away(helper, SOURCE))
                .thenSucceed();
    }

    /** A projector saved before it could be lit loads unlit, turned as it was, and lights up; one put down lit without a beam goes out by itself. */
    static void lightsOldProjector(GameTestHelper helper) {
        var saved = new net.minecraft.nbt.CompoundTag();
        var properties = new net.minecraft.nbt.CompoundTag();
        properties.putString("facing", "south");
        properties.putString("aim_up", "false");
        properties.putString("diagonal", "true");
        saved.putString("id", "mcslime:radiant_projector");
        saved.put("properties", properties);
        var old = net.minecraft.nbt.NbtUtils.readBlockState(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK), saved);
        helper.assertTrue(old.getBlock() instanceof RadiantProjectorBlock && old.getValue(RadiantProjectorBlock.FACING) == Direction.SOUTH
                && old.getValue(RadiantProjectorBlock.DIAGONAL) && !old.getValue(RadiantProjectorBlock.LIT), "it loads as it was: " + old);
        BlockPos pj = new BlockPos(7, 2, 1), alone = new BlockPos(10, 2, 9);   // out of reach of the beam going south-west
        helper.setBlock(pj, old);
        helper.setBlock(alone, old.setValue(RadiantProjectorBlock.LIT, true));
        beam(helper, 1);
        lit(helper, pj, true, "a beam reaches it");
        helper.succeedWhen(() -> {
            lit(helper, alone, false, "no beam ever reached it");
            lit(helper, pj, true, "its beam is still there");
            clear(helper);
        });
    }
}
