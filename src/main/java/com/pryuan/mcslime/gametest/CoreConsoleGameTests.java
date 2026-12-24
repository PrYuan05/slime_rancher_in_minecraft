package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.EnergyConduitBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.HarmonizerBlockEntity;
import com.pryuan.mcslime.block.PrismaCoreConsoleBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk.Result;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk.Talk;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * The Prisma Core's battle starts with a yes to its Gigi, not with the fifth bell (user 2026-12-23, 2026-12-24), the console works once it is
 * won, and a rung bell lights its conduits. The tests of the talk bring a progress of their own, read as a saved world's is; the world's is not touched.
 */
final class CoreConsoleGameTests {
    private CoreConsoleGameTests() {}

    private static final String ALL_RUNG = "\"harmonizer:gold\",\"harmonizer:blue\",\"harmonizer:red\",\"harmonizer:violet\",\"harmonizer:emerald\"";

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

    private static void talk(GameTestHelper helper, FakePlayer who, ProgressionSavedData data, Talk talk) {
        boolean active = data.isPurificationActive();
        int clears = data.getPurificationClears();
        Talk was = GigiTalk.talk(helper.getLevel(), who, data);
        helper.assertTrue(was == talk, "expected " + talk + ", was " + was);
        helper.assertTrue(data.isPurificationActive() == active && data.getPurificationClears() == clears, "a talk alone must not touch the battle: " + talk);
    }

    /** The player says yes. */
    private static void yes(GameTestHelper helper, FakePlayer who, ProgressionSavedData data, Result result, boolean active, int clears) {
        Result was = GigiTalk.start(helper.getLevel(), who, data);
        helper.assertTrue(was == result, "yes: expected " + result + ", was " + was);
        battle(helper, data, active, clears, "after a yes");
    }

    private static void console(GameTestHelper helper, FakePlayer who, ProgressionSavedData data, boolean sneaking) {
        PrismaCoreConsoleBlock.toggleOrRestart(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2)), who, sneaking, data);
    }

    private static void battle(GameTestHelper helper, ProgressionSavedData data, boolean active, int clears, String when) {
        helper.assertTrue(data.isPurificationActive() == active && data.getPurificationClears() == clears,
                when + ": battle " + data.isPurificationActive() + ", " + data.getPurificationClears() + " cleared, expected " + active + ", " + clears);
    }

    /** Some bells rung: Gigi starts nothing, not even for an answer sent without a question, and names just those that are missing. */
    static void consoleNamesMissingBells(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[\"harmonizer:gold\",\"harmonizer:blue\",\"harmonizer:emerald\"]}");
        FakePlayer p = player(helper, "GigiMissing");
        talk(helper, p, data, Talk.HARMONIZERS_MISSING);
        yes(helper, p, data, Result.HARMONIZERS_MISSING, false, 0);
        List<String> missing = PurificationBattleManager.missingHarmonizers(data);
        helper.assertTrue(missing.equals(List.of("red", "violet")), "missing: " + missing);
        TranslatableContents said = (TranslatableContents) GigiTalk.missingMessage(missing).getContents();
        helper.assertTrue(said.getArgs()[0].equals(2), "says " + said.getArgs()[0] + " are missing");
        String names = ((net.minecraft.network.chat.Component) said.getArgs()[1]).getSiblings().toString();
        for (String c : PurificationBattleManager.HARMONIZER_COLORS)
            helper.assertTrue(names.contains("harmonizer.mcslime." + c) == missing.contains(c), c + " is rung or not, but Gigi says " + names);
        talk(helper, p, saved("{}"), Talk.HARMONIZERS_MISSING);
        helper.succeed();
    }

    /** An older world with all five rung and no battle: the talk alone starts nothing, one yes does; that of a second player asked at the same time, another one and one after reopening do not start it over. */
    static void consoleStartsBattleOnce(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "]}");
        FakePlayer a = player(helper, "GigiA"), b = player(helper, "GigiB");
        talk(helper, a, data, Talk.READY);
        talk(helper, b, data, Talk.READY);
        yes(helper, a, data, Result.BATTLE_STARTED, true, 0);
        data.setPurificationState(true, 5);
        yes(helper, b, data, Result.BATTLE_RUNNING, true, 5);   // b had been asked before a said yes
        talk(helper, b, data, Talk.BATTLE_RUNNING);
        yes(helper, a, reopened(data), Result.BATTLE_RUNNING, true, 5);
        helper.succeed();
    }

    /** An older world in the middle of the battle goes on with it. */
    static void consoleOldSaveInBattle(GameTestHelper helper) {
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "],\"purification_active\":true,\"purification_clears\":7}");
        FakePlayer p = player(helper, "GigiInBattle");
        talk(helper, p, data, Talk.BATTLE_RUNNING);
        yes(helper, p, data, Result.BATTLE_RUNNING, true, 7);
        for (boolean sneaking : new boolean[]{false, true}) {
            console(helper, p, data, sneaking);
            battle(helper, data, true, 7, "after using the console in the first battle");
        }
        helper.assertFalse(data.isLabyrinthStabilized(), "a talk must not end the battle");
        helper.succeed();
    }

    /** The console starts nothing before the purification, whatever has been rung; after it the replay goes on and off there and sneaking takes the battle on again. Gigi starts no battle in a purified world. */
    static void consoleOldSavePurified(GameTestHelper helper) {
        FakePlayer p = player(helper, "GigiPurified");
        for (String rung : List.of("", ALL_RUNG)) {
            ProgressionSavedData before = saved("{\"unlocked_flags\":[" + rung + "]}");
            for (boolean sneaking : new boolean[]{false, true}) {
                console(helper, p, before, sneaking);
                battle(helper, before, false, 0, "after using the console before the purification");
                helper.assertFalse(before.isManualReplayDisruption(), "no replay before the labyrinth is purified");
            }
        }
        ProgressionSavedData data = saved("{\"unlocked_flags\":[" + ALL_RUNG + "],\"labyrinth_stabilized\":true,\"purification_clears\":18}");
        talk(helper, p, data, Talk.PURIFIED);
        yes(helper, p, data, Result.NOTHING, false, 18);
        console(helper, p, data, false);
        helper.assertTrue(data.isManualReplayDisruption(), "replay must be on");
        console(helper, p, data, false);
        helper.assertFalse(data.isManualReplayDisruption(), "replay must be off");
        battle(helper, data, false, 18, "after the replay");
        console(helper, p, data, true);
        battle(helper, data, true, 0, "after taking the battle on again");
        talk(helper, p, data, Talk.BATTLE_RUNNING);
        helper.assertTrue(data.isLabyrinthStabilized(), "the labyrinth must stay purified");
        helper.succeed();
    }

    /** Her question can be sent: written as the packet writes it (NBT) and read again, it is still the same, with "start" and "not now", which carries no answer. A yes nobody was asked for does nothing, and only the Gigi in the core hall can ask. */
    static void gigiQuestionsCanBeSent(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        net.minecraft.server.dialog.Dialog sent = GigiTalk.question();
        var written = net.minecraft.server.dialog.Dialog.DIRECT_CODEC.encodeStart(ops, sent).getOrThrow();
        var back = net.minecraft.server.dialog.Dialog.DIRECT_CODEC.parse(ops, written).getOrThrow();
        var again = net.minecraft.server.dialog.Dialog.DIRECT_CODEC.encodeStart(ops, back).getOrThrow();
        helper.assertTrue(again.equals(written), "the question came back changed: " + written + " / " + again);
        var buttons = ((net.minecraft.server.dialog.MultiActionDialog) back).actions();
        helper.assertTrue(buttons.size() == 2 && buttons.getFirst().action().isPresent() && buttons.getLast().action().isEmpty(), "\"not now\" must only close the screen");
        helper.assertFalse(back.common().pause(), "the game must go on behind it");
        FakePlayer p = player(helper, "GigiNobodyAsked");
        var world = ProgressionSavedData.get(helper.getLevel());
        boolean active = world.isPurificationActive();
        helper.assertTrue(GigiTalk.onClick(p, com.pryuan.mcslime.McSlimeMod.id("gigi/start")), "that is the answer to her");
        helper.assertTrue(world.isPurificationActive() == active, "an answer nobody was asked for must do nothing");
        helper.assertFalse(GigiTalk.onClick(p, com.pryuan.mcslime.McSlimeMod.id("gigi")), "that is none to her");
        Vec3 core = new Vec3(LabyrinthLayout.CX + 0.5D, LabyrinthLayout.CORE_FLOOR + 1, LabyrinthLayout.CZ + 0.5D);
        var labyrinth = helper.getLevel().getServer().getLevel(LabyrinthDimension.LEVEL);
        helper.assertTrue(labyrinth != null, "no labyrinth to look at");
        helper.assertTrue(GigiTalk.atCore(labyrinth, core.add(-3, 0, -14)), "the core's Gigi must start the battle");
        helper.assertFalse(GigiTalk.atCore(labyrinth, core.add(0, 0, 60)), "a Gigi outside the core must not");
        helper.assertFalse(GigiTalk.atCore(helper.getLevel(), core), "nor one in another dimension");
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
