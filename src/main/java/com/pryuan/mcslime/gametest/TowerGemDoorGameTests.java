package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemBlock.Kind;
import com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Set;

/** Tower D's round gem door: each fed statue lights its own gem, only the third opens the door, and a door left half open goes on (2026-12-24). */
final class TowerGemDoorGameTests {
    private TowerGemDoorGameTests() {}

    private static final Set<String> ALL = Set.of("twin", "sloomber", "shadow");

    private static LabyrinthTowerGemDoorBlock door() {
        return McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get();
    }

    private static BlockPos middle(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(3, 3, 3));
    }

    /** The cell with the block entity: the lowest one in the middle of the front. */
    private static BlockPos foot(GameTestHelper helper) {
        return middle(helper).below(2);
    }

    /** A shut door that looks south, its three dull gems, and the three statues some blocks before it. */
    private static void build(GameTestHelper helper, String gate) {
        ServerLevel level = helper.getLevel();
        door().cells(middle(helper), Direction.SOUTH).forEach((p, state) -> level.setBlock(p, state, 3));
        ((LabyrinthTowerGemDoorBlockEntity) level.getBlockEntity(foot(helper))).setGateId(gate);
        for (Kind kind : Kind.values()) {
            level.setBlock(kind.at(middle(helper), Direction.SOUTH), McSlimeBlocks.LABYRINTH_TOWER_GEMS.get(kind).get().defaultBlockState(), 3);
            BlockPos statue = statue(helper, kind);
            level.setBlock(statue, McSlimeBlocks.PLORT_STATUE.get().defaultBlockState(), 3);
            ((PlortStatueBlockEntity) level.getBlockEntity(statue)).configure(kind.part(), gate, kind.part(), ALL);
        }
    }

    private static BlockPos statue(GameTestHelper helper, Kind kind) {
        return helper.absolutePos(new BlockPos(1 + 2 * kind.ordinal(), 1, 7));
    }

    private static void feed(GameTestHelper helper, Kind kind) {
        ((PlortStatueBlockEntity) helper.getLevel().getBlockEntity(statue(helper, kind))).activate(helper.getLevel());
    }

    private static Gate gate(GameTestHelper helper) {
        return helper.getLevel().getBlockState(foot(helper)).getValue(LabyrinthRoundDoorBlock.GATE);
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Only the gems of {@code fed} burn. */
    private static void lit(GameTestHelper helper, Kind... fed) {
        for (Kind kind : Kind.values()) {
            BlockState gem = helper.getLevel().getBlockState(kind.at(middle(helper), Direction.SOUTH));
            helper.assertTrue(gem.getValue(LabyrinthTowerGemBlock.LIT) == List.of(fed).contains(kind), kind + "'s gem should " + (List.of(fed).contains(kind) ? "burn" : "be dull"));
        }
    }

    static void opensForThreeStatues(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        build(helper, "gate:gametest_tower_gem_door");
        BlockPos foot = foot(helper), signal = foot.south();
        helper.runAfterDelay(6, () -> {
            lit(helper);
            LabyrinthRoundDoorBlock.openNear(level, foot);
            level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(gate(helper) == Gate.SHUT, "neither a button nor redstone may open the door");
            level.setBlock(signal, Blocks.AIR.defaultBlockState(), 3);
            feed(helper, Kind.TWIN);
        });
        helper.runAfterDelay(18, () -> {
            lit(helper, Kind.TWIN);
            feed(helper, Kind.SHADOW);
        });
        helper.runAfterDelay(24, () -> {
            lit(helper, Kind.TWIN, Kind.SHADOW);
            helper.assertTrue(gate(helper) == Gate.SHUT && !free(level, foot) && !free(level, foot.above()), "two statues are not enough");
            feed(helper, Kind.SLOOMBER);
        });
        helper.runAfterDelay(30 + GemDoorMove.SINKS, () -> {
            lit(helper, Kind.values());
            helper.assertTrue(gate(helper) == Gate.SINKING && !free(level, foot) && !free(level, foot.above(2)), "the stone still stands in the hole");
        });
        helper.runAfterDelay(34 + GemDoorMove.DOWN, () -> {
            for (int up = 0; up < 3; up++) for (int behind = 0; behind < 2; behind++)
                helper.assertTrue(free(level, foot.above(up).north(behind)), "the way through should be free");
            helper.assertFalse(free(level, foot.east(2)) || free(level, foot.west(2).above(4)), "the hole's corners should stay solid");
            helper.assertTrue(door().cells(middle(helper), Direction.SOUTH).keySet().stream()
                    .allMatch(p -> level.getBlockState(p).getValue(LabyrinthRoundDoorBlock.GATE) == Gate.OPEN), "every cell should be open");
            helper.succeed();
        });
    }

    /** The world is left while the stone is half way down, and loaded again: it goes on from there and does not stay in the way. */
    static void leftHalfway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        build(helper, "gate:gametest_tower_gem_door_left");
        for (Kind kind : Kind.values()) feed(helper, kind);
        BlockPos foot = foot(helper);
        int half = 6 + (GemDoorMove.SINKS + GemDoorMove.DOWN) / 2;
        helper.runAfterDelay(half, () -> {
            helper.assertTrue(gate(helper) == Gate.SINKING && !free(level, foot), "the stone should be half way down now");
            CompoundTag saved = level.getBlockEntity(foot).saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(foot);
            level.setBlockEntity(BlockEntity.loadStatic(foot, level.getBlockState(foot), saved, level.registryAccess()));
        });
        helper.runAfterDelay(half + 4, () -> helper.assertTrue(gate(helper) == Gate.SINKING && !free(level, foot), "it should go on where it was"));
        helper.runAfterDelay(12 + GemDoorMove.DOWN, () -> {
            helper.assertTrue(gate(helper) == Gate.OPEN && free(level, foot) && free(level, foot.above()), "the door should have finished opening");
            helper.succeed();
        });
    }
}
