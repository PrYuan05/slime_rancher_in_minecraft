package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.CypressLeavesBlock;
import com.pryuan.mcslime.block.OutdoorTreeBlock;
import com.pryuan.mcslime.block.TreeLeavesBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.terrain.TreeShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

/** The outdoor trees' round wood: what it drops, the axe, and what a player bumps into. */
final class OutdoorTreeGameTests {
    private OutdoorTreeGameTests() {}

    /** Every part of every tree: logs from the thick wood, a stick from a twig, an axe is quicker, a twig is walked through. */
    static void woodDropsAndAxe(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Map<Block, Block> logs = new java.util.HashMap<>(Map.of(McSlimeBlocks.RF_BONSAI_TREE.get(), McSlimeBlocks.RF_BONSAI_LOG.get(), McSlimeBlocks.EV_CHARWOOD_TREE.get(), McSlimeBlocks.EV_CHARWOOD_LOG.get(),
                McSlimeBlocks.SS_UMBRELLA_TREE.get(), McSlimeBlocks.SS_PUFFBALL_LOG.get(), McSlimeBlocks.CRIMSON_SPRUCE_TREE.get(), McSlimeBlocks.CRIMSON_SPRUCE_LOG.get()));
        logs.putAll(Map.of(McSlimeBlocks.RF_CYPRESS_TREE.get(), McSlimeBlocks.RF_CYPRESS_LOG.get(), McSlimeBlocks.EV_AMBER_TREE.get(), McSlimeBlocks.EV_AMBER_LOG.get(), McSlimeBlocks.EV_PALM_TREE.get(), McSlimeBlocks.EV_PALM_LOG.get(), McSlimeBlocks.MAGMA_PALM_TREE.get(), McSlimeBlocks.MAGMA_PALM_LOG.get(), McSlimeBlocks.REDWOOD_TREE.get(), McSlimeBlocks.REDWOOD_LOG.get(), McSlimeBlocks.AURORA_PINE_TREE.get(), McSlimeBlocks.AURORA_PINE_LOG.get()));
        for (var big : List.of(McSlimeBlocks.SS_GREAT_TREE, McSlimeBlocks.SS_MIDDAY_TREE, McSlimeBlocks.SS_MANGROVE_TREE)) logs.put(big.get(), McSlimeBlocks.SS_MANGROVE_WOOD.get());
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        for (TreeShapes.Kind kind : TreeShapes.Kind.values()) {
            for (int p = 0; p < kind.parts().length; p++) {
                if (kind.parts().length > 500 && p % 7 != 0 && p < kind.parts().length - 60) continue;   // the big trees: a sample, and all the odd ones at the end
                BlockState st = McSlimeBlocks.outdoorTree(kind.ordinal() << 16 | p);
                helper.assertTrue(st.getFluidState().isEmpty() != kind.parts()[p].wet(), st + " and its water");
                helper.assertTrue(st.getBlock() instanceof OutdoorTreeBlock b && b.kind() == kind, kind + " is another tree's block: " + st);
                helper.assertTrue(st.is(BlockTags.LOGS), st + " must hold leaves up (tag logs)");
                helper.assertTrue(axe.getDestroySpeed(st) > 1.0F, "an axe must be quicker on " + st);
                boolean thick = kind.parts()[p].thick();
                List<ItemStack> drops = Block.getDrops(st, level, at, null, null, kind.parts()[p].frond() ? new ItemStack(Items.SHEARS) : axe);   // a palm leaf comes whole only with shears
                Block log = logs.get(st.getBlock());
                int count = thick && (kind == TreeShapes.Kind.RF_CYPRESS || kind == TreeShapes.Kind.EV_AMBER) ? 2 : 1;   // the two slender cypresses are two blocks of wood tall
                helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == count && drops.getFirst().is(thick ? log.asItem() : !kind.parts()[p].frond() ? Items.STICK
                        : kind == TreeShapes.Kind.EV_PALM ? McSlimeBlocks.EV_PALM_LEAVES.get().asItem() : McSlimeBlocks.MAGMA_PALM_LEAVES.get().asItem()), st + " dropped " + drops);
                var hit = st.getCollisionShape(level, at);
                helper.assertTrue(hit.isEmpty() != thick, st + " collision " + hit);
                if (thick) {
                    var box = st.getShape(level, at).bounds();
                    helper.assertTrue(box.equals(hit.bounds()) && box.minX >= 0 && box.minY >= 0 && box.minZ >= 0 && box.maxX <= 1 && box.maxY <= 1 && box.maxZ <= 1, st + " collides outside its wood: " + hit);
                }
            }
        }
        // a log a player put down gives back the one log, whatever the tree gave: no wood out of nothing
        for (Block log : new java.util.HashSet<>(logs.values())) {
            List<ItemStack> drops = Block.getDrops(log.defaultBlockState(), level, at, null, null, axe);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1 && drops.getFirst().is(log.asItem()), log + " dropped " + drops);
        }
        helper.succeed();
    }

    /** A palm's leaves hang on while its trunk stands, and fall once the top of the trunk is cut. */
    static void frondsFallWithTheTrunk(GameTestHelper helper) {
        TreeShapes.Kind kind = TreeShapes.Kind.MAGMA_PALM;
        int hub = 0;
        while (TreeShapes.held(kind, hub, 0).isEmpty()) hub++;
        BlockPos top = new BlockPos(2, 2, 2);
        helper.setBlock(top, McSlimeBlocks.outdoorTree(kind.ordinal() << 16 | hub));
        List<BlockPos> leaves = new java.util.ArrayList<>();
        for (int[] f : TreeShapes.held(kind, hub, 0)) {
            BlockPos at = top.offset(f[0], f[1], f[2]);
            if (at.getX() < 0 || at.getX() > 4 || at.getZ() < 0 || at.getZ() > 4 || at.getY() < 2 || at.getY() > 5) continue;   // the ones that fit in the test's room
            helper.setBlock(at, McSlimeBlocks.outdoorTree(kind.ordinal() << 16 | f[3]));
            leaves.add(at);
        }
        helper.assertTrue(leaves.size() > 3, "only " + leaves.size() + " leaves fit in the room");
        helper.runAfterDelay(45, () -> {
            for (BlockPos p : leaves) helper.assertBlockPresent(McSlimeBlocks.MAGMA_PALM_TREE.get(), p);
            helper.destroyBlock(top);
        });
        helper.runAfterDelay(90, () -> {
            for (BlockPos p : leaves) helper.assertBlockNotPresent(McSlimeBlocks.MAGMA_PALM_TREE.get(), p);
            helper.succeed();
        });
    }

    /** The crowns do not wither, near the wood or far from it, nor when the trunk is cut: the terrain lays them to stay. */
    static void crownsStay(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos trunk = new BlockPos(2, 2, 2);
        helper.setBlock(trunk, McSlimeBlocks.outdoorTree(TreeShapes.Kind.SS_UMBRELLA.ordinal() << 16));
        for (var leaf : List.of(com.pryuan.mcslime.world.terrain.Mat.RF_BONSAI_LEAVES, com.pryuan.mcslime.world.terrain.Mat.RED_SHRUB, com.pryuan.mcslime.world.terrain.Mat.SS_PINK_LEAVES,
                com.pryuan.mcslime.world.terrain.Mat.SS_BLUE_LEAVES, com.pryuan.mcslime.world.terrain.Mat.CRIMSON_SPRUCE_LEAVES)) {
            BlockState st = com.pryuan.mcslime.world.terrain.TerrainKitBuilder.palette().get(leaf);
            for (BlockPos p : List.of(trunk.above(), trunk.offset(0, 4, 0))) {
                helper.setBlock(p, st);
                BlockPos abs = helper.absolutePos(p);
                for (int i = 0; i < 40; i++) level.getBlockState(abs).randomTick(level, abs, level.getRandom());
                level.getBlockState(abs).tick(level, abs, level.getRandom());
                helper.assertTrue(level.getBlockState(abs).is(st.getBlock()), leaf + " withered at " + p.toShortString());
                helper.assertTrue(!st.hasProperty(LeavesBlock.PERSISTENT) || st.getValue(LeavesBlock.PERSISTENT), leaf + " is laid without 'persistent'");
            }
        }
        helper.succeed();
    }

    /** The leaves of a grown tree go once no wood holds them; the same leaves put down by a player stay for good. */
    static void leavesFallWithTheTree(GameTestHelper helper) {
        var level = helper.getLevel();
        var falls = com.pryuan.mcslime.block.LeafFall.FALLS;
        BlockPos foot = new BlockPos(1, 2, 1), crown = foot.above(2), byHand = foot.above(3);
        int code = TreeShapes.Kind.RF_CYPRESS.ordinal() << 16;   // its first shape: two blocks of wood, then the leaves
        helper.setBlock(foot, McSlimeBlocks.outdoorTree(code));
        helper.setBlock(foot.above(), McSlimeBlocks.outdoorTree(code | 1));
        BlockState leaf = McSlimeBlocks.RF_CYPRESS_LEAVES.get().defaultBlockState();
        helper.assertTrue(!leaf.getValue(falls), "a leaf a player puts down must stay");
        helper.setBlock(crown, leaf.setValue(falls, true));
        helper.setBlock(byHand, leaf);
        BlockPos fruit = new BlockPos(3, 2, 3);
        BlockState fruitLeaf = McSlimeBlocks.CUBERRY_LEAVES.get().defaultBlockState();
        helper.setBlock(fruit, McSlimeBlocks.CUBERRY_LOG.get().defaultBlockState());
        helper.setBlock(fruit.above(), fruitLeaf.setValue(falls, true));
        helper.setBlock(fruit.above(2), fruitLeaf);
        helper.destroyBlock(foot.above());
        helper.assertTrue(!level.getBlockTicks().hasScheduledTick(helper.absolutePos(crown), leaf.getBlock()), "the leaf still has the foot to hold it");
        tick(helper, crown);
        helper.assertBlockPresent(leaf.getBlock(), crown);
        helper.destroyBlock(foot);
        helper.destroyBlock(fruit);
        for (BlockPos p : List.of(crown, fruit.above())) {
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(helper.absolutePos(p), helper.getBlockState(p).getBlock()), "nothing told the leaf at " + p.toShortString() + " that its wood is gone");
            tick(helper, p);
            helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, p);
        }
        tick(helper, byHand);
        tick(helper, fruit.above(2));
        helper.assertBlockPresent(leaf.getBlock(), byHand);
        helper.assertBlockPresent(fruitLeaf.getBlock(), fruit.above(2));
        helper.succeed();
    }

    /** The great tree and the Midday tree shed thousands of leaves: those give a tenth of the saplings; the other trees with the same leaves do not. */
    static void bigTreesGiveFewSaplings(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos wood = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockState leaf = McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState().setValue(com.pryuan.mcslime.block.LeafFall.FALLS, true);
        for (TreeShapes.Kind kind : List.of(TreeShapes.Kind.SS_GREAT, TreeShapes.Kind.SS_UMBRELLA, TreeShapes.Kind.SS_MIDDAY, TreeShapes.Kind.SS_MANGROVE)) {
            int code = kind.ordinal() << 16;
            BlockPos at = com.pryuan.mcslime.world.terrain.LeafHold.loosened(code, wood.getX(), wood.getY(), wood.getZ(), (x, y, z) -> -1).stream()
                    .map(c -> new BlockPos(c[0], c[1], c[2])).filter(p -> !p.equals(wood)).min(java.util.Comparator.comparingDouble(p -> p.distSqr(wood))).orElseThrow();
            level.setBlock(wood, McSlimeBlocks.outdoorTree(code), 3);
            level.setBlock(at, leaf, 3);
            level.destroyBlock(wood, false);
            boolean big = kind == TreeShapes.Kind.SS_GREAT || kind == TreeShapes.Kind.SS_MIDDAY;
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(at, leaf.getBlock()), kind + ": the leaf was not told");
            helper.assertTrue(com.pryuan.mcslime.block.LeafFall.fewSaplings(level, at) == big, kind + ": wrong share of saplings");
            level.getBlockState(at).tick(level, at, level.getRandom());
            helper.assertTrue(level.getBlockState(at).isAir() && !com.pryuan.mcslime.block.LeafFall.fewSaplings(level, at), kind + ": the leaf stayed, or is still remembered");
        }
        helper.succeed();
    }

    /** Every wild tree's sapling: grows into its own tree, on soil only, and never through a roof. */
    static void saplingsGrow(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(foot.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        for (var item : com.pryuan.mcslime.registry.McSlimeWoods.saplings()) {
            var sapling = (com.pryuan.mcslime.block.OutdoorSaplingBlock) item.get().getBlock();
            level.setBlockAndUpdate(foot, sapling.defaultBlockState());
            helper.assertTrue(level.getBlockState(foot).is(sapling), sapling + " does not stand on dirt");
            level.setBlockAndUpdate(foot.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            helper.assertTrue(!sapling.grow(level, foot, level.getRandom()) && level.getBlockState(foot.above()).is(net.minecraft.world.level.block.Blocks.STONE), sapling + " grew through a roof");
            level.setBlockAndUpdate(foot.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            helper.assertTrue(sapling.grow(level, foot, level.getRandom()), sapling + " did not grow in the open");
            int wood = 0, leaves = 0;
            for (BlockPos p : BlockPos.betweenClosed(foot.offset(-20, -2, -20), foot.offset(20, 32, 20))) {
                BlockState st = level.getBlockState(p);
                if (st.getBlock() instanceof OutdoorTreeBlock) wood++;
                if (st.getValueOrElse(com.pryuan.mcslime.block.LeafFall.FALLS, false)) leaves++;
                if (st.getBlock() instanceof OutdoorTreeBlock || st.is(BlockTags.LEAVES) || st.hasProperty(com.pryuan.mcslime.block.LeafFall.FALLS) || st.is(McSlimeBlocks.SS_MANGROVE_WOOD.get()))
                    level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            helper.assertTrue(wood > 1 && (leaves > 10 || wood > 20), sapling + " grew only " + wood + " wood and " + leaves + " leaves");
        }
        helper.succeed();
    }

    /** The labyrinth's trees gave the leaves two more states. What an old save or building holds has neither, and stays what it was: no crown, no colour. */
    static void leavesOfOldSaves(GameTestHelper helper) {
        int blocks = 0;
        for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (!(block instanceof TreeLeavesBlock)) continue;
            blocks++;
            for (String falls : new String[] {"true", "false", null}) {
                var old = new net.minecraft.nbt.CompoundTag();
                old.putString("Name", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString());
                if (falls != null) {
                    var states = new net.minecraft.nbt.CompoundTag();
                    states.putString("falls", falls);
                    old.put("Properties", states);
                }
                BlockState read = BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
                helper.assertTrue(read == block.defaultBlockState().setValue(com.pryuan.mcslime.block.LeafFall.FALLS, "true".equals(falls)), "an old save's " + old + " became " + read);
                helper.assertTrue(read.getValue(TreeLeavesBlock.CROWN) == TreeLeavesBlock.Crown.NONE, read + " has a crown");
                helper.assertTrue(read.getValueOrElse(CypressLeavesBlock.TONE, 0) == 0, read + " has a colour");
            }
        }
        helper.assertTrue(blocks >= 11, "only " + blocks + " kinds of wild leaves");
        helper.assertTrue(McSlimeBlocks.RF_CYPRESS_LEAVES.get() instanceof CypressLeavesBlock, "the cypress leaves have no colours");
        helper.succeed();
    }

    private static void tick(GameTestHelper helper, BlockPos at) {
        BlockPos p = helper.absolutePos(at);
        helper.getLevel().getBlockState(p).tick(helper.getLevel(), p, helper.getLevel().getRandom());
    }
}
