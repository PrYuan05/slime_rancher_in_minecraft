package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.McSlimeWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** GameTest for wild hives: under a tree they hang from its leaves (SR2), with no tree about they stand on the ground. */
final class WildHiveGameTests {
    private static final BlockPos GROUND = new BlockPos(7, 1, 7);

    static void hangsFromATree(GameTestHelper helper) {
        var level = helper.getLevel();
        // bare ground, clear up to where a hive may hang
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            helper.setBlock(GROUND.offset(dx, 0, dz), Blocks.STONE);
            for (int dy = 1; dy <= 12; dy++) helper.setBlock(GROUND.offset(dx, dy, dz), Blocks.AIR);
        }
        BlockPos origin = helper.absolutePos(GROUND.above());
        var feature = new McSlimeWorldgen.ResourceNodePatchFeature(McSlimeBlocks.RESOURCE_NODE_HIVE.get());
        var generator = level.getChunkSource().getGenerator();
        helper.assertTrue(feature.place(level, generator, level.getRandom(), origin), "a hive should stand on bare ground");
        BlockState standing = level.getBlockState(origin);
        helper.assertTrue(standing.is(McSlimeBlocks.RESOURCE_NODE_HIVE.get()) && !standing.getValue(ResourceNodeBlock.HANGING), "with no tree about a hive stands");
        for (int dy = 1; dy <= 3; dy++) helper.setBlock(GROUND.above(dy), Blocks.AIR);

        // leaves too low for the hive and a player: it still stands
        BlockPos low = GROUND.offset(3, 4, 0), high = GROUND.offset(3, 7, 0);
        helper.setBlock(low, McSlimeBlocks.CRIMSON_SPRUCE_LEAVES.get());
        helper.assertTrue(feature.place(level, generator, level.getRandom(), origin), "a hive should be placed by low leaves");
        helper.assertTrue(!level.getBlockState(origin).getValue(ResourceNodeBlock.HANGING), "leaves this low leave no room to hang");
        for (int dy = 1; dy <= 3; dy++) helper.setBlock(GROUND.above(dy), Blocks.AIR);
        helper.setBlock(low, Blocks.AIR);

        helper.setBlock(high, McSlimeBlocks.CRIMSON_SPRUCE_LEAVES.get());
        helper.assertTrue(feature.place(level, generator, level.getRandom(), origin), "a hive should be placed by a tree");
        BlockState hanging = level.getBlockState(helper.absolutePos(high.below()));
        helper.assertTrue(hanging.is(McSlimeBlocks.RESOURCE_NODE_HIVE.get()) && hanging.getValue(ResourceNodeBlock.HANGING), "the hive should hang right under the leaves");
        helper.assertTrue(level.getBlockState(origin).isAir(), "one hive only");
        helper.assertTrue(!feature.place(level, generator, level.getRandom(), origin), "no second hive near a hanging one");
        helper.succeed();
    }
}
