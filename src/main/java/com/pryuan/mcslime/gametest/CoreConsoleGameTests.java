package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.EnergyConduitBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.HarmonizerBlockEntity;
import com.pryuan.mcslime.block.PrismaCoreConsoleBlock;
import com.pryuan.mcslime.block.PrismaCoreConsoleBlock.Press;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * The Prisma Core's battle starts at its console, not with the fifth bell (user 2026-12-23), and a rung bell lights its conduits.
 * The console tests bring a progress of their own, read as a saved world's is; the world's is not touched.
 */
final class CoreConsoleGameTests {
    private CoreConsoleGameTests() {}

    private static final String ALL_RUNG = "\"mcslime:harmonizer:gold\",\"mcslime:harmonizer:blue\",\"mcslime:harmonizer:red\",\"mcslime:harmonizer:violet\",\"mcslime:harmonizer:emerald\"";

    /** A world's progress as its file holds it; what an older world did not write is left out. */
    private static ProgressionSavedData saved(String json) {
        return ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static ProgressionSavedData reopened(ProgressionSavedData data) {
        return ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, ProgressionSavedData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        return new FakePlayer(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
    }

    private static void press(GameTestHelper helper, FakePlayer who, boolean sneak, ProgressionSavedData data, Press press, boolean active, int clears) {
        Press was = PrismaCoreConsoleBlock.press(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2)), who, sneak, data);
        helper.assertTrue(was == press, "expected " + press + ", was " + was);
        helper.assertTrue(data.isPurificationActive() == active && data.getPurificationClears() == clears,
                "after " + press + ": battle " + data.isPurificationActive() + ", " + data.getPurificationClears() + " cleared, expected " + active + ", " + clears);
    }

    /** Some bells rung: the console starts nothing and names just those that are missing. */
    static void consoleNamesMissingBells(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[\"mcslime:harmonizer:gold\",\"mcslime:harmonizer:blue\",\"mcslime:harmonizer:emerald\"]}");
        FakePlayer p = player(helper, "ConsoleMissing");
        press(helper, p, false, data, Press.HARMONIZERS_MISSING, false, 0);
        press(helper, p, true, data, Press.HARMONIZERS_MISSING, false, 0);
        List<String> missing = PurificationBattleManager.missingHarmonizers(data);
        helper.assertTrue(missing.equals(List.of("red", "violet")), "missing: " + missing);
        TranslatableContents said = (TranslatableContents) PrismaCoreConsoleBlock.missingMessage(missing).getContents();
        helper.assertTrue(said.getArgs()[0].equals(2), "says " + said.getArgs()[0] + " are missing");
        String names = ((net.minecraft.network.chat.Component) said.getArgs()[1]).getSiblings().toString();
        for (String c : PurificationBattleManager.HARMONIZER_COLORS)
            helper.assertTrue(names.contains("harmonizer.mcslime." + c) == missing.contains(c), c + " is rung or not, but the console says " + names);
        press(helper, p, false, saved("{}"), Press.HARMONIZERS_MISSING, false, 0);
        helper.succeed();
    }

    /** An older world with all five rung and no battle: one press starts it; another player's, a sneaking one and one after reopening do not start it over. */
    static void consoleStartsBattleOnce(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "]}");
        FakePlayer a = player(helper, "ConsoleA"), b = player(helper, "ConsoleB");
        press(helper, a, false, data, Press.BATTLE_STARTED, true, 0);
        press(helper, b, false, data, Press.BATTLE_RUNNING, true, 0);
        data.setPurificationState(true, 5);
        press(helper, b, false, data, Press.BATTLE_RUNNING, true, 5);
        press(helper, a, true, data, Press.BATTLE_RUNNING, true, 5);
        press(helper, a, false, reopened(data), Press.BATTLE_RUNNING, true, 5);
        helper.succeed();
    }

    /** An older world in the middle of the battle goes on with it. */
    static void consoleOldSaveInBattle(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "],\"purification_active\":true,\"purification_clears\":7}");
        FakePlayer p = player(helper, "ConsoleInBattle");
        press(helper, p, false, data, Press.BATTLE_RUNNING, true, 7);
        press(helper, p, true, data, Press.BATTLE_RUNNING, true, 7);
        helper.assertFalse(data.isLabyrinthStabilized(), "a press must not end the battle");
        helper.succeed();
    }

    /** A purified world: a press only turns the replay on and off. Taking the battle on again needs a sneaking press, and that does not start over a running one. */
    static void consoleOldSavePurified(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "],\"labyrinth_stabilized\":true,\"purification_clears\":18}");
        FakePlayer p = player(helper, "ConsolePurified");
        press(helper, p, false, data, Press.REPLAY_ON, false, 18);
        helper.assertTrue(data.isManualReplayDisruption(), "replay must be on");
        press(helper, p, false, data, Press.REPLAY_OFF, false, 18);
        press(helper, p, true, data, Press.BATTLE_AGAIN, true, 0);
        data.setPurificationState(true, 4);
        press(helper, p, true, data, Press.BATTLE_RUNNING, true, 4);
        helper.assertTrue(data.isLabyrinthStabilized(), "the labyrinth must stay purified");
        helper.succeed();
    }

    // ------------------------------------------------------------------ conduits

    /** As the core lays them: a bell on a pedestal, its conduits in the floor beside that, with a step across a corner. */
    private static final BlockPos BELL = new BlockPos(2, 3, 2), OTHER_BELL = new BlockPos(2, 3, 8);
    private static final List<BlockPos> LINE = List.of(new BlockPos(3, 1, 3), new BlockPos(4, 1, 3), new BlockPos(5, 1, 4), new BlockPos(6, 1, 4)),
            OTHER_LINE = List.of(new BlockPos(3, 1, 8), new BlockPos(4, 1, 8), new BlockPos(5, 1, 7));

    private static boolean lit(GameTestHelper helper, BlockPos rel) {
        BlockState s = helper.getBlockState(rel);
        return s.getBlock() instanceof EnergyConduitBlock && s.getValue(EnergyConduitBlock.POWERED);
    }

    private static void all(GameTestHelper helper, List<BlockPos> line, boolean lit, String when) {
        for (BlockPos p : line) helper.assertTrue(lit(helper, p) == lit, when + ": conduit " + p.toShortString() + " must be " + (lit ? "lit" : "dark"));
    }

    /** Ringing one bell lights its line and no other; cut in creative, only the part still joined to the bell stays lit. */
    static void conduitsFollowTheirBell(GameTestHelper helper) {
        PrismaPlortGameTests.whenLive(helper, BELL, () -> {
            helper.setBlock(BELL, McSlimeBlocks.HARMONIZER_RED.get());
            helper.setBlock(OTHER_BELL, McSlimeBlocks.HARMONIZER_BLUE.get());
            for (BlockPos p : LINE) helper.setBlock(p, McSlimeBlocks.ENERGY_CONDUIT.get());
            for (BlockPos p : OTHER_LINE) helper.setBlock(p, McSlimeBlocks.ENERGY_CONDUIT.get());
        }, (t, done) -> {
            if (t == 5) {
                all(helper, LINE, false, "before ringing");
                all(helper, OTHER_LINE, false, "before ringing");
                BlockPos bell = helper.absolutePos(BELL);
                ((HarmonizerBlock) McSlimeBlocks.HARMONIZER_RED.get()).ring(helper.getLevel(), bell, helper.getLevel().getBlockState(bell), null);
            }
            if (t == 10) {
                all(helper, LINE, true, "after ringing");
                all(helper, OTHER_LINE, false, "the other bell is silent");
                // set down later, at the end of a lit line: lit at once
                helper.setBlock(new BlockPos(7, 1, 5), McSlimeBlocks.ENERGY_CONDUIT.get());
                helper.assertTrue(lit(helper, new BlockPos(7, 1, 5)), "a conduit joined to a lit line must light");
                helper.setBlock(LINE.get(1), net.minecraft.world.level.block.Blocks.AIR);
                helper.assertTrue(lit(helper, LINE.get(0)), "still beside the bell");
                all(helper, LINE.subList(2, 4), false, "cut off from the bell");
                helper.setBlock(BELL, net.minecraft.world.level.block.Blocks.AIR);
                helper.assertFalse(lit(helper, LINE.get(0)), "its bell is gone");
                done.run();
            }
        });
    }

    /**
     * A line that runs over the edge of a chunk: while the chunk beyond is not there only the near part is lit and the bell knows that it is
     * not done; once it is there the rest lights too, and a look from the far side that does not reach the bell darkens nothing.
     */
    static void conduitsAcrossAChunkEdge(GameTestHelper helper) {
        BlockPos from = helper.absolutePos(new BlockPos(4, 1, 2));
        int edge = (from.getX() + 15 >> 4) * 16;   // the first block of the next chunk
        BlockPos bell = new BlockPos(edge - 4, from.getY() + 2, from.getZ());
        List<BlockPos> near = List.of(bell.offset(1, -2, 0), bell.offset(2, -2, 0), bell.offset(3, -2, 1)), far = List.of(bell.offset(4, -2, 1), bell.offset(5, -2, 2), bell.offset(6, -2, 2));
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
        var level = helper.getLevel();
        java.util.function.BiConsumer<List<BlockPos>, Boolean> must = (line, lit) -> {
            for (BlockPos p : line) helper.assertTrue(level.getBlockState(p).getValue(EnergyConduitBlock.POWERED) == lit, "conduit " + p.toShortString() + " must be " + (lit ? "lit" : "dark") + ", the edge is at x " + edge);
        };
        PrismaPlortGameTests.whenLive(helper, helper.relativePos(bell), () -> {
            for (List<BlockPos> part : List.of(near, far)) for (BlockPos p : part) level.setBlock(p, McSlimeBlocks.ENERGY_CONDUIT.get().defaultBlockState(), quiet);
            level.setBlock(bell, McSlimeBlocks.HARMONIZER_EMERALD.get().defaultBlockState().setValue(HarmonizerBlock.ACTIVE, true), quiet);
            helper.assertTrue(near.getLast().getX() >> 4 != far.getFirst().getX() >> 4, "the line must cross the edge");
            helper.assertFalse(com.pryuan.mcslime.block.ConduitLines.refreshBell(level, bell, p -> p.getX() < edge), "a line cut off by a missing chunk is not done");
            must.accept(near, true);
            must.accept(far, false);
            // the far chunk alone: it cannot see the bell, so it must leave what is lit as it is
            level.setBlock(far.getFirst(), level.getBlockState(far.getFirst()).setValue(EnergyConduitBlock.POWERED, true), quiet);
            com.pryuan.mcslime.block.ConduitLines.refreshBell(level, far.getLast().above(2), p -> p.getX() >= edge);
            must.accept(far.subList(0, 1), true);
            ((HarmonizerBlockEntity) level.getBlockEntity(bell)).onLoad();
        }, (t, done) -> {
            if (t != 5) return;
            must.accept(near, true);
            must.accept(far, true);
            done.run();
        });
    }

    /** An older world: the bell had been rung while nothing lit its conduits. They light when its chunk is loaded, and what is lit is in the saved block. */
    static void conduitsOfAnOldWorld(GameTestHelper helper) {
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;   // laid as a chunk is read: no block is told
        PrismaPlortGameTests.whenLive(helper, BELL, () -> {
            for (BlockPos p : LINE) helper.getLevel().setBlock(helper.absolutePos(p), McSlimeBlocks.ENERGY_CONDUIT.get().defaultBlockState(), quiet);
            for (BlockPos p : OTHER_LINE) helper.getLevel().setBlock(helper.absolutePos(p), McSlimeBlocks.ENERGY_CONDUIT.get().defaultBlockState(), quiet);
            helper.getLevel().setBlock(helper.absolutePos(BELL), McSlimeBlocks.HARMONIZER_GOLD.get().defaultBlockState().setValue(HarmonizerBlock.ACTIVE, true), quiet);
            helper.getLevel().setBlock(helper.absolutePos(OTHER_BELL), McSlimeBlocks.HARMONIZER_VIOLET.get().defaultBlockState(), quiet);
            all(helper, LINE, false, "as the old world left them");
            for (BlockPos bell : List.of(BELL, OTHER_BELL)) ((HarmonizerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(bell))).onLoad();
        }, (t, done) -> {
            if (t != 5) return;
            all(helper, LINE, true, "after loading");
            all(helper, OTHER_LINE, false, "the other bell had not been rung");
            BlockState s = helper.getBlockState(LINE.getFirst());
            helper.assertTrue(BlockState.CODEC.parse(JsonOps.INSTANCE, BlockState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow() == s, "a lit conduit must be saved as lit");
            done.run();
        });
    }
}
