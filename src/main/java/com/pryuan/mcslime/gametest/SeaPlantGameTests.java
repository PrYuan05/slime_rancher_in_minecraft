package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthCoralBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.pryuan.mcslime.gametest.SkyLampGameTests.arena;
import static com.pryuan.mcslime.gametest.SkyLampGameTests.use;

/** The Waterworks' seaweeds and finger corals (textures/models, 2026-12-23). */
final class SeaPlantGameTests {
    private SeaPlantGameTests() {}

    /** They stand in water and out of it, leave the water behind and stop nobody; seaweeds stand off the middle and their outline with them, corals give light. */
    static void plants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 232, 0));
        List<LabyrinthCoralBlock> seaweeds = List.of(McSlimeBlocks.LABYRINTH_BROAD_SEAWEED.get(), McSlimeBlocks.LABYRINTH_BUBBLE_SEAWEED.get(), McSlimeBlocks.LABYRINTH_TALL_BUBBLE_SEAWEED.get());
        List<LabyrinthCoralBlock> corals = List.of(McSlimeBlocks.LABYRINTH_BLUE_FINGER_CORAL.get(), McSlimeBlocks.LABYRINTH_PINK_FINGER_CORAL.get(), McSlimeBlocks.LABYRINTH_YELLOW_FINGER_CORAL.get());
        for (List<LabyrinthCoralBlock> kind : List.of(seaweeds, corals)) for (LabyrinthCoralBlock plant : kind) for (boolean wet : new boolean[]{false, true}) {
            arena(level, c);
            if (wet) level.setBlock(c, Blocks.WATER.defaultBlockState(), 3);
            use(helper, plant, c.below(), Direction.UP, 0);
            BlockState s = level.getBlockState(c);
            if (!s.is(plant) || s.getValue(LabyrinthCoralBlock.WATERLOGGED) != wet || s.getFluidState().is(Fluids.WATER) != wet) { helper.fail(plant + (wet ? " in water is " : " out of water is ") + s); return; }
            if (!s.getCollisionShape(level, c).isEmpty() || s.getShape(level, c).isEmpty()) { helper.fail(plant + " stops people, or cannot be clicked"); return; }
            if (s.getLightEmission() != (kind == corals ? 5 : 0)) { helper.fail(plant + " gives light " + s.getLightEmission()); return; }
            Vec3 middle = s.getShape(level, c).bounds().getCenter(), off = s.getOffset(c);
            if (kind == corals && !off.equals(Vec3.ZERO) || Math.abs(middle.x - 0.5 - off.x) > 1.0E-4 || Math.abs(middle.z - 0.5 - off.z) > 1.0E-4) { helper.fail(plant + " stands off the middle by " + off + ", its outline is round " + middle); return; }
            level.destroyBlock(c, false);
            if (level.getFluidState(c).is(Fluids.WATER) != wet || level.getBlockState(c).is(plant)) { helper.fail(plant + (wet ? " takes the water with it" : " leaves water behind")); return; }
        }
        if (seaweeds.stream().allMatch(p -> p.defaultBlockState().getOffset(c).equals(Vec3.ZERO))) { helper.fail("the seaweeds stand in the middle of their block"); return; }
        arena(level, c);
        helper.succeed();
    }
}
