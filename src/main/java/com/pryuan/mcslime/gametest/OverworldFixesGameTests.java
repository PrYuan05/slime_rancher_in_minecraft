package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** GameTests for the overworld's small fixes: where fruit hangs in a crown, and no snow caps on Powderfall's leaves. */
final class OverworldFixesGameTests {

    /** Fruit only grows on the outside of a crown: a buried leaf stays plain, one open below or beside ripens. */
    static void fruitGrowsOnTheCrownsOutside(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockState ripe = McSlimeBlocks.CUBERRY_LEAVES.get().defaultBlockState().setValue(FruitingLeavesBlock.AGE, FruitingLeavesBlock.MAX_AGE);
        BlockState plain = ripe.setValue(FruitingLeavesBlock.AGE, 0);
        BlockPos centre = new BlockPos(3, 4, 3);
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-1, -1, -1), centre.offset(1, 1, 1))) helper.setBlock(p, plain);
        helper.setBlock(centre, ripe);   // as in a tree from before the rule
        BlockPos inner = helper.absolutePos(centre), under = inner.below(), side = inner.east(), top = inner.above();
        var leaves = (FruitingLeavesBlock) McSlimeBlocks.CUBERRY_LEAVES.get();
        helper.assertTrue(!leaves.canCarryFruit(level, inner), "a buried leaf should not carry fruit");
        helper.assertTrue(leaves.canCarryFruit(level, under), "a leaf open below should carry fruit");
        helper.assertTrue(leaves.canCarryFruit(level, side), "a leaf open to the side should carry fruit");
        helper.assertTrue(!leaves.canCarryFruit(level, top), "a leaf only open to the sky should not carry fruit");
        helper.assertTrue(!leaves.isValidBonemealTarget(level, inner, plain, null), "bone meal should not work on a buried leaf");
        RandomSource random = level.getRandom();
        for (int i = 0; i < 80; i++) {
            for (BlockPos p : new BlockPos[]{inner, side, top}) {
                BlockState st = level.getBlockState(p);
                // a ripe outer leaf may drop its fruit and start again, so stop ticking it once it is ripe
                if (p.equals(side) && st.getValue(FruitingLeavesBlock.AGE) == FruitingLeavesBlock.MAX_AGE) continue;
                st.randomTick(level, p, random);
            }
        }
        helper.assertTrue(level.getBlockState(inner).getValue(FruitingLeavesBlock.AGE) == 0, "old fruit inside the crown should go");
        int fell = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(inner).inflate(4),
                e -> e.getItem().is(leaves.getFruitItem())).stream().mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(fell == 1, "the old ripe fruit should drop once, not vanish: " + fell);
        // the same way out during a Prisma Disruption: the fruit that falls is unstable, as any other fruit picked there
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(inner).inflate(4));
        helper.assertTrue(drops.stream().noneMatch(e -> com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(e.getItem())), "ordinary fruit expected outside a disruption");
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        var zone = com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.testZone;
        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.testZone = new net.minecraft.world.phys.AABB(inner);
        try {
            helper.setBlock(centre, ripe);
            level.getBlockState(inner).randomTick(level, inner, random);
        } finally {
            com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.testZone = zone;
        }
        drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(inner).inflate(4), e -> e.getItem().is(leaves.getFruitItem()));
        helper.assertTrue(drops.size() == 1 && com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(drops.getFirst().getItem()), "one unstable fruit expected during a disruption: " + drops);
        helper.assertTrue(level.getBlockState(top).getValue(FruitingLeavesBlock.AGE) == 0, "no fruit should grow on top of the crown");
        helper.assertTrue(level.getBlockState(side).getValue(FruitingLeavesBlock.AGE) == FruitingLeavesBlock.MAX_AGE, "the outer leaf should ripen");
        // the rosette bush always carries
        BlockPos bush = new BlockPos(7, 2, 3);
        for (BlockPos p : BlockPos.betweenClosed(bush.offset(-1, -1, -1), bush.offset(1, 0, 1))) helper.setBlock(p, Blocks.STONE);
        helper.setBlock(bush, McSlimeBlocks.KOOKADOBA_LEAVES.get());
        helper.assertTrue(((FruitingLeavesBlock) McSlimeBlocks.KOOKADOBA_LEAVES.get()).canCarryFruit(level, helper.absolutePos(bush)), "a bush always carries fruit");
        helper.succeed();
    }

    /** A grown fruit tree has blossom or fruit on some leaves, and only on leaves open below or beside. */
    static void grownFruitTreeFruitsOutside(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(8, 2, 8);
        helper.setBlock(rel.below(), Blocks.GRASS_BLOCK);
        BlockPos origin = helper.absolutePos(rel);
        ((FruitTreeSaplingBlock) McSlimeBlocks.CUBERRY_SAPLING.get()).growTree(level, origin, RandomSource.create(42));
        int fruiting = 0, plain = 0;
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-5, 0, -5), origin.offset(5, 9, 5))) {
            BlockState st = level.getBlockState(p);
            if (!(st.getBlock() instanceof FruitingLeavesBlock leaves)) continue;
            if (st.getValue(FruitingLeavesBlock.AGE) == 0) { plain++; continue; }
            fruiting++;
            helper.assertTrue(leaves.canCarryFruit(level, p), "fruit inside the crown at " + p.subtract(origin).toShortString());
        }
        helper.assertTrue(fruiting >= 6 && plain >= 6, "a crown should have both fruit and plain leaves: " + fruiting + " / " + plain);
        helper.succeed();
    }

    /** Snow settles on the snowfield, not on the leaves of Powderfall's trees (nor palms, nor the frost shrub). */
    static void noSnowCapsOnPowderfallLeaves(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(3, 2, 3);
        BlockState snow = Blocks.SNOW.defaultBlockState();
        for (var leaf : java.util.List.of(McSlimeBlocks.CRIMSON_SPRUCE_LEAVES, McSlimeBlocks.AURORA_PINE_LEAVES, McSlimeBlocks.REDWOOD_LEAVES,
                McSlimeBlocks.PB_SPIRE_LEAVES, McSlimeBlocks.MAGMA_PALM_LEAVES, McSlimeBlocks.MAGMA_PALM_FROND_TIP, McSlimeBlocks.PB_FROST_SHRUB)) {
            helper.setBlock(rel, leaf.get());
            helper.assertTrue(!snow.canSurvive(level, helper.absolutePos(rel.above())), "snow should not settle on " + leaf.getId());
        }
        helper.setBlock(rel, Blocks.SNOW_BLOCK);
        helper.assertTrue(snow.canSurvive(level, helper.absolutePos(rel.above())), "snow should still settle on snow blocks");
        helper.succeed();
    }
}
