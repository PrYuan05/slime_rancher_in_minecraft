package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGateBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGateBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The water gates of the Waterworks' tower ({@link RisingRoute.Gate}, 2026-12-25). */
final class TowerGateGameTests {
    private TowerGateGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** The button lets its two gates down, one of each size, and not the third; they stay open, in a world that was loaded again too. */
    static void byTheButton(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 120, 2), o = helper.absolutePos(rel), button = o.offset(0, 0, -6), mine = o.offset(-4, 0, 3);
        String a = "switch:test_tower_a_" + level.getGameTime(), b = "switch:test_tower_b_" + level.getGameTime();
        // each reaches ten cells to the right of its front: the first two to the north, from z + 5, the third to the south
        RisingRoute.Gate low = new RisingRoute.Gate(o.offset(6, 0, 5), Direction.EAST, false, a), tall = new RisingRoute.Gate(o.offset(-4, 0, 5), Direction.EAST, true, a),
                other = new RisingRoute.Gate(o.offset(-8, 0, -5), Direction.WEST, false, b);
        RisingRoute route = new RisingRoute(List.of(new RisingRoute.Switch(button, a)), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(low, tall, other), List.of());
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            clear(level, o);
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, -1, 6))) level.setBlock(p, Blocks.STONE.defaultBlockState(), QUIET);
            level.setBlock(mine, Blocks.GOLD_BLOCK.defaultBlockState(), QUIET);           // something that stands in the hole stays
            McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(button, Direction.NORTH, false).forEach((q, s) -> level.setBlock(q, s, 3));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }, (t, done) -> {
            if (t == 25) {
                for (RisingRoute.Gate g : route.gates()) if (wrong[0] == null) wrong[0] = shut(helper, g);
                if (wrong[0] == null && !level.getBlockState(mine).is(Blocks.GOLD_BLOCK)) wrong[0] = "the block in the hole is gone";
                var be = level.getBlockEntity(low.at());
                if (wrong[0] == null && !LabyrinthFloorButtonBlock.press(level, button)) wrong[0] = "the button could not be pressed";
                if (wrong[0] == null && !level.getBlockState(low.at()).getValue(LabyrinthTowerGateBlock.SINKING)) wrong[0] = "the gate should sink at once";
                if (wrong[0] == null && !be.saveWithoutMetadata(level.registryAccess()).contains("Start")) wrong[0] = "the gate should save when it began to sink";
            }
            if (t == 25 + LabyrinthTowerGateBlockEntity.LOW / 2 && wrong[0] == null) {
                float depth = level.getBlockEntity(low.at()) instanceof LabyrinthTowerGateBlockEntity be ? be.depthNow(0) : -1;
                boolean topFree = level.getBlockState(LabyrinthTowerGateBlock.cell(low.at(), Direction.EAST, 1, 6)).isAir(), footShut = level.getBlockState(LabyrinthTowerGateBlock.cell(low.at(), Direction.EAST, 1, 0)).is(Blocks.BARRIER);
                if (depth < 2 || depth > 6 || !topFree || !footShut) wrong[0] = "halfway: " + depth + " blocks down, its top cell free " + topFree + ", its foot shut " + footShut;
            }
            if (t == 80) {
                for (RisingRoute.Gate g : List.of(low, tall)) if (wrong[0] == null) wrong[0] = open(level, g);
                if (wrong[0] == null) wrong[0] = shut(helper, other);
                LinkNodeManager.unlock(level, b);
                RisingRoutes.TEST.removeIf(r -> r.route() == route);               // unlocked, and saved before anything moved: only the shut gate is there
                level.setBlock(other.at(), Blocks.AIR.defaultBlockState(), QUIET);
                level.setBlock(other.at(), McSlimeBlocks.LABYRINTH_TOWER_GATE.get().defaultBlockState().setValue(LabyrinthTowerGateBlock.FACING, other.facing()).setValue(LabyrinthTowerGateBlock.TALL, false), QUIET);
                RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
            }
            if (t < 80 + 22 + LabyrinthTowerGateBlockEntity.LOW + 4) return;
            for (RisingRoute.Gate g : route.gates()) if (wrong[0] == null) wrong[0] = open(level, g);
            RisingRoutes.TEST.removeIf(r -> r.route() == route);
            RisingRoutes.forget(route);
            clear(level, o);
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }

    private static void clear(ServerLevel level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, 10, 6))) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
    }

    /** What is wrong with a gate that should be shut; null if nothing is. Nobody gets through under its arc. */
    private static String shut(GameTestHelper helper, RisingRoute.Gate g) {
        ServerLevel level = helper.getLevel();
        if (!(level.getBlockEntity(g.at()) instanceof LabyrinthTowerGateBlockEntity)) return "no gate at " + g;
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (double right = 0.5; right < 8; right += 0.25) for (int up = 0; up + 1.8 < LabyrinthTowerGateBlock.top(g.tall(), right + 0.3); up++) {
            Vec3 at = Vec3.atBottomCenterOf(g.at()).add(Vec3.atLowerCornerOf(g.facing().getCounterClockWise().getUnitVec3i()).scale(right - 0.5)).add(0, up, 0);
            AABB box = player.getDimensions(player.getPose()).makeBoundingBox(at);
            if (level.noBlockCollision(player, box)) return "a player gets through the shut gate " + g + ", " + right + " to the right, " + up + " up";
        }
        return null;
    }

    private static String open(ServerLevel level, RisingRoute.Gate g) {
        for (int right = 0; right < LabyrinthTowerGateBlock.REACH; right++) for (int up = 0; up < LabyrinthTowerGateBlock.REACH; up++) {
            BlockPos p = LabyrinthTowerGateBlock.cell(g.at(), g.facing(), right, up);
            if (!level.getBlockState(p).isAir() && !level.getBlockState(p).is(Blocks.GOLD_BLOCK)) return "the gate " + g + " should be gone, but there is " + level.getBlockState(p) + " " + right + " to the right, " + up + " up";
        }
        return null;
    }
}
