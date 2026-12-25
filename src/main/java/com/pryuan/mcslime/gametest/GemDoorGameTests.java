package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The round gem doors: free row by row behind the sinking stone, never stuck half open, and an old save's open doorway stays as it was (2026-12-24). */
final class GemDoorGameTests {
    private GemDoorGameTests() {}

    private static BlockPos door(GameTestHelper helper, String gate, boolean open) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(at, McSlimeBlocks.PLORT_DOOR.get().defaultBlockState().setValue(PlortDoorBlock.OPEN, open), 3);
        PlortDoorBlockEntity be = (PlortDoorBlockEntity) level.getBlockEntity(at);
        be.setGateId(gate);
        be.setSize(5, 5);
        return at;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** The highest row is free first and the lowest last, each only after the stone's top has gone below it. */
    static void rowByRow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = door(helper, "gate:gametest_gem_door_rows", false);
        int[] began = {-1}, freed = {-1, -1, -1, -1};
        helper.runAfterDelay(8, () -> {
            if (free(level, at.above())) helper.fail("a shut door must not let anyone through");
            ProgressionSavedData.get(level).unlockFlag("gate:gametest_gem_door_rows");
        });
        helper.onEachTick(() -> {
            int now = (int) helper.getTick();
            BlockState state = level.getBlockState(at);
            if (began[0] < 0 && state.is(McSlimeBlocks.PLORT_DOOR.get()) && state.getValue(PlortDoorBlock.OPEN)) began[0] = now;
            for (int j = 0; j < 4 && began[0] >= 0; j++) if (freed[j] < 0 && free(level, at.above(j))) freed[j] = now;
        });
        helper.runAfterDelay(20 + GemDoorMove.DOWN, () -> {
            for (int j = 0; j < 4; j++) {
                int j1 = j;
                int due = java.util.stream.IntStream.rangeClosed(0, GemDoorMove.DOWN).filter(t -> GemDoorMove.freeFrom(5, t) <= j1).findFirst().orElseThrow();
                int took = freed[j] - began[0];
                if (freed[j] < 0 || Math.abs(took - due) > 2) {
                    helper.fail("row " + j + " should be free " + due + " ticks after the start, was after " + took);
                    return;
                }
            }
            if (free(level, at.offset(2, 0, 0)) || free(level, at.offset(-2, 4, 0))) {
                helper.fail("the round hole's frame should stay solid in the corners");
                return;
            }
            helper.succeed();
        });
    }

    /** A world left while the stone was half way down: when it is loaded again the way is free, not blocked for good. */
    static void leftHalfway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = door(helper, "gate:gametest_gem_door_left", false);
        ProgressionSavedData.get(level).unlockFlag("gate:gametest_gem_door_left");
        helper.runAfterDelay(6 + (GemDoorMove.SINKS + GemDoorMove.DOWN) / 2, () -> {
            BlockState state = level.getBlockState(at);
            if (!state.getValue(PlortDoorBlock.MOVING) || free(level, at)) {
                helper.fail("the stone should be half way down now");
                return;
            }
            CompoundTag saved = level.getBlockEntity(at).saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, state, saved, level.registryAccess()));
        });
        helper.runAfterDelay(12 + (GemDoorMove.SINKS + GemDoorMove.DOWN) / 2, () -> {
            BlockState state = level.getBlockState(at);
            if (state.getValue(PlortDoorBlock.MOVING) || !free(level, at) || !free(level, at.above()) || !free(level, at.above(2))) {
                helper.fail("a door loaded half open should be open");
                return;
            }
            if (free(level, at.offset(2, 0, 0))) {
                helper.fail("its round hole's frame should have been kept");
                return;
            }
            helper.succeed();
        });
    }

    /** A door that an older version opened left its whole doorway free, corners too: nothing may close it again. */
    static void openInOldSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ProgressionSavedData.get(level).unlockFlag("gate:gametest_gem_door_old");
        BlockPos at = door(helper, "gate:gametest_gem_door_old", true);
        helper.runAfterDelay(12, () -> {
            for (BlockPos p : PlortDoorBlockEntity.cells(at, Direction.Axis.X, 5, 5)) {
                if (!free(level, p)) {
                    helper.fail("an older save's open doorway should stay bare, solid at " + p.subtract(at));
                    return;
                }
            }
            helper.succeed();
        });
    }

    /** A door's colour comes from the stones beside it, not from the grass, soil, moss and wood between them (Rainbow Fields' cave door was greenish). */
    static void colourOfTheStones(GameTestHelper helper) {
        for (String id : List.of("sr2_soft_rock", "sr2_cave_wall", "sr2_cave_floor", "ev_cave_plate_rock", "ember_boulder_rock", "ember_ash_rock", "ss_cave_rock", "ss_white_rock", "ss_ruin_stone",
                "pb_cave_ice_rock", "frozen_stone", "sr2_soft_rock_ember", "labyrinth_stone_brick", "labyrinth_pale_brick", "labyrinth_indigo_brick", "labyrinth_lilac_brick", "labyrinth_wine_brick",
                "labyrinth_dusk_brick", "labyrinth_cream_brick")) {
            if (!PlortDoorBlockEntity.isRock(block("mcslime:" + id))) { helper.fail(id + " should give a door its colour"); return; }
        }
        for (String id : List.of("minecraft:dirt", "minecraft:grass_block", "minecraft:air", "mcslime:rainbow_grass_block", "mcslime:dream_soil", "mcslime:sr2_soil", "mcslime:sr2_sand", "mcslime:sr2_snow",
                "mcslime:labyrinth_terrarium_moss", "mcslime:redwood_log", "mcslime:rf_cypress_leaves")) {
            if (PlortDoorBlockEntity.isRock(block(id))) { helper.fail(id + " should not give a door its colour"); return; }
        }
        helper.succeed();
    }

    /** The wall round the hole is the stone seen on its left and right on that side: a layer before it counts, soil and what lies over the hole do not. */
    static void wallLikeItsNeighbour(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockState lilac = block("mcslime:labyrinth_lilac_brick"), indigo = block("mcslime:labyrinth_indigo_brick"), wine = block("mcslime:labyrinth_wine_brick"),
                rock = block("mcslime:sr2_soft_rock"), dirt = block("minecraft:dirt"), pale = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
        if (!looksLike(helper, foot, Direction.SOUTH, 2, 3, pale, "a door that stands free")) return;
        for (int j = 0; j < 5; j++) {
            level.setBlock(foot.offset(-3, j, 0), lilac, 2);
            level.setBlock(foot.offset(-3, j, 1), indigo, 2);
            level.setBlock(foot.offset(3, j, 0), j == 3 ? dirt : rock, 2);
        }
        for (int i = -3; i <= 3; i++) level.setBlock(foot.offset(i, 5, 0), wine, 2);
        if (looksLike(helper, foot, Direction.SOUTH, -2, 3, indigo, "a wall two blocks thick, from the outer side")
                && looksLike(helper, foot, Direction.NORTH, -2, 3, lilac, "the same wall from the other side")
                && looksLike(helper, foot, Direction.NORTH, -2, 4, lilac, "a corner with wine red brick over it")
                && looksLike(helper, foot, Direction.NORTH, 1, 4, rock, "the top row")
                && looksLike(helper, foot, Direction.NORTH, 2, 3, rock, "beside dirt, the next stone")
                && looksLike(helper, foot, Direction.NORTH, 0, 4, lilac, "the middle column's one half")) {
            for (int j = 0; j < 5; j++) for (int i = -3; i <= 3; i += 6) for (int z = 0; z < 2; z++) level.setBlock(foot.offset(i, j, z), dirt, 2);
            if (looksLike(helper, foot, Direction.NORTH, 1, 4, wine, "between walls of dirt, what lies over the hole")) helper.succeed();
        }
    }

    private static boolean looksLike(GameTestHelper helper, BlockPos foot, Direction face, int i, int j, BlockState due, String what) {
        BlockState is = com.pryuan.mcslime.block.GemDoorWall.beside(helper.getLevel(), foot.offset(i, j, 0), face, 5, i, j);
        if (is == due) return true;
        helper.fail(what + " should look like " + due + ", not " + is);
        return false;
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow(() -> new IllegalStateException("no block " + id)).defaultBlockState();
    }
}
