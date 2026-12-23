package com.pryuan.mcslime.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.block.Blocks;

/** GameTests for {@link com.pryuan.mcslime.world.OverworldMonsterRules}, through the real spawn check and its event. */
final class OverworldMonsterGameTests {

    /** A Magma Cube may spawn by itself in a dark stone box, not in a lit one; a spawn egg or spawner doesn't care. */
    static void magmaCubeNeedsTheDark(GameTestHelper helper) {
        BlockPos dark = new BlockPos(2, 2, 2), lit = new BlockPos(8, 2, 2);
        for (BlockPos c : new BlockPos[]{dark, lit}) {
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, -2, -2), c.offset(2, 2, 2))) helper.setBlock(p, Blocks.STONE);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(1, 1, 1))) helper.setBlock(p, Blocks.AIR);
        }
        helper.setBlock(lit.offset(1, 0, 1), Blocks.GLOWSTONE);
        helper.runAfterDelay(40, () -> {   // the light engine needs a few ticks
            if (!allowed(helper, dark, EntitySpawnReason.NATURAL)) { helper.fail("a Magma Cube should spawn in the dark"); return; }
            if (allowed(helper, lit, EntitySpawnReason.NATURAL)) { helper.fail("a Magma Cube should not spawn by itself in the light"); return; }
            if (!allowed(helper, lit, EntitySpawnReason.SPAWNER)) { helper.fail("a spawner should work in the light"); return; }
            helper.succeed();
        });
    }

    private static boolean allowed(GameTestHelper helper, BlockPos pos, EntitySpawnReason reason) {
        ServerLevel level = helper.getLevel();
        return SpawnPlacements.checkSpawnRules(EntityTypes.MAGMA_CUBE, level, reason, helper.absolutePos(pos), level.getRandom());
    }
}
