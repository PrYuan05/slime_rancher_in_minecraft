package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.MarketLinkBlock;
import com.pryuan.mcslime.block.MarketLinkBlock.Half;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The market link of two blocks (user 2026-12-26: the old one was far too low): when it is large and when small, that it goes as one, and that both sell. */
final class MarketLinkGameTests {
    private MarketLinkGameTests() {}

    private static BlockState link(Half half) {
        return McSlimeBlocks.MARKET_LINK.get().defaultBlockState().setValue(MarketLinkBlock.HALF, half);
    }

    private static boolean tall(ServerLevel level, BlockPos low) {
        return level.getBlockState(low) == link(Half.LOWER) && level.getBlockState(low.above()) == link(Half.UPPER);
    }

    private static boolean small(ServerLevel level, BlockPos low) {
        return level.getBlockState(low) == link(Half.SMALL) && !level.getBlockState(low.above()).is(McSlimeBlocks.MARKET_LINK.get());
    }

    private static int dropped(ServerLevel level, BlockPos low) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(low).inflate(6), e -> e.isAlive() && e.getItem().is(McSlimeItems.MARKET_LINK_ITEM.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** One from an older world: it grows into free air only, and is small again when something comes to stand where its dish or its board is. */
    static void growsOnceThereIsRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        BlockPos low = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(low, link(Half.SMALL), 3);
        List<BlockPos> close = List.of(low.above(), low.above(2), low.east(), low.north().west());
        for (BlockPos p : close) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
            MarketLinkBlock.tend(level, low);
            if (!small(level, low) || !level.getBlockState(p).is(Blocks.STONE)) wrong.add("a stone at " + p.subtract(low) + " should keep it small");
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (Block block : List.of(Blocks.SHORT_GRASS, Blocks.WATER)) {
            level.setBlock(low.above(), block.defaultBlockState(), 2);
            MarketLinkBlock.tend(level, low);
            if (!small(level, low) || !level.getBlockState(low.above()).is(block)) wrong.add(block + " over it should stay");
            level.setBlock(low.above(), Blocks.AIR.defaultBlockState(), 2);
        }
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.EVENT);
        pig.snapTo(low.getX() + 1.5, low.getY(), low.getZ() + 0.5, 0, 0);
        level.addFreshEntity(pig);
        MarketLinkBlock.tend(level, low);
        if (!small(level, low)) wrong.add("it should not grow into a pig");
        pig.discard();
        level.setBlock(low.west(2), Blocks.STONE.defaultBlockState(), 3);   // what it does not touch is no hindrance
        level.setBlock(low.south(), Blocks.OAK_PRESSURE_PLATE.defaultBlockState(), 3);
        MarketLinkBlock.tend(level, low);
        if (!tall(level, low)) wrong.add("with room it should be tall, it is " + level.getBlockState(low));
        for (BlockPos p : close.subList(1, 4)) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
            MarketLinkBlock.tend(level, low);
            if (!small(level, low) || !level.getBlockState(low.above()).isAir()) wrong.add("a stone put down at " + p.subtract(low) + " should make it small again");
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            MarketLinkBlock.tend(level, low);
            if (!tall(level, low)) wrong.add("the stone at " + p.subtract(low) + " is gone, so it should grow again");
        }
        level.setBlock(low.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
        BlockPos beside = low.above(12), next = beside.east();
        level.setBlock(beside, link(Half.SMALL), 3);
        level.setBlock(next, link(Half.SMALL), 3);
        // from here on without help: every link looks for itself
        helper.runAfterDelay(90, () -> {
            if (!level.getBlockState(low.above()).is(Blocks.STONE) || level.getBlockState(low).getValueOrElse(MarketLinkBlock.HALF, Half.UPPER) != Half.SMALL) wrong.add("where its upper half was replaced: " + level.getBlockState(low));
            if (!small(level, beside) || !small(level, next)) wrong.add("two side by side should both stay small");
            level.setBlock(next, Blocks.AIR.defaultBlockState(), 3);
        });
        helper.runAfterDelay(180, () -> {
            if (!tall(level, beside)) wrong.add("the other one is gone, so it should have grown by itself");
            RanchMachinesGameTests.end(helper, wrong);
        });
    }

    /** Whatever takes away a half, and whichever: both are gone, and there is one link at most. */
    static void goesAsOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos low = helper.absolutePos(new BlockPos(4, 6, 4));
        FakePlayer digs = RanchMachinesGameTests.player(level, "Digger"), creates = RanchMachinesGameTests.player(level, "Creator");
        creates.setGameMode(GameType.CREATIVE);
        List<String> wrong = new ArrayList<>();
        record Way(String name, int links, Consumer<BlockPos> take) {}
        for (Way way : List.of(new Way("a player", 1, p -> digs.gameMode.destroyBlock(p)), new Way("a creative player", 0, p -> creates.gameMode.destroyBlock(p)),
                new Way("something that breaks blocks", 1, p -> level.destroyBlock(p, true)), new Way("another block", 0, p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3)),
                new Way("an explosion", 1, p -> level.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, Level.ExplosionInteraction.BLOCK)))) {
            for (int up = 0; up < 2; up++) {
                level.setBlock(low, link(Half.SMALL), 3);
                MarketLinkBlock.tend(level, low);
                String what = way.name + " takes the " + (up == 0 ? "lower" : "upper") + " half: ";
                if (!tall(level, low)) wrong.add(what + "it was not tall");
                way.take.accept(low.above(up));
                for (int k = 0; k < 2; k++) if (level.getBlockState(low.above(k)).is(McSlimeBlocks.MARKET_LINK.get())) wrong.add(what + level.getBlockState(low.above(k)) + " is left");
                int n = dropped(level, low);
                if (way.name.equals("an explosion") ? n > 1 : n != way.links) wrong.add(what + n + " links lie there");
                level.getEntitiesOfClass(ItemEntity.class, new AABB(low).inflate(8)).forEach(e -> e.discard());
                for (int k = 0; k < 2; k++) level.setBlock(low.above(k), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** A player puts one down: tall where there is room, at once, small under a ceiling. Both halves sell what is held against them. */
    static void isPutDownAndSells(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        FakePlayer p = RanchMachinesGameTests.player(level, "Seller");
        for (int k = 0; k < 2; k++) {
            BlockPos ground = helper.absolutePos(new BlockPos(4, 2 + 10 * k, 4)), low = ground.above();
            level.setBlock(ground, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(low.above(k == 0 ? 1 : 3), (k == 0 ? Blocks.STONE : Blocks.SHORT_GRASS).defaultBlockState(), 2);
            p.snapTo(low.getX() + 0.5, low.getY(), low.getZ() + 3.5, 180, 0);
            ItemStack item = new ItemStack(McSlimeItems.MARKET_LINK_ITEM.get(), 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, item);
            p.gameMode.useItemOn(p, level, item, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
            if (!(k == 0 ? small(level, low) : tall(level, low)) || item.getCount() != 1) wrong.add((k == 0 ? "under a ceiling: " : "in the open: ") + level.getBlockState(low) + ", " + item.getCount() + " of 2 left");
            for (int up = 0; up <= k; up++) {
                var pouch = p.getData(McSlimeAttachments.EMERALD_POUCH);
                long had = pouch.getBalance();
                ItemStack plorts = new ItemStack(McSlimeItems.PINK_PLORT.get(), 9);
                p.setItemInHand(InteractionHand.MAIN_HAND, plorts);
                p.gameMode.useItemOn(p, level, plorts, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(low.above(up)), Direction.SOUTH, low.above(up), false));
                if (plorts.getCount() != 8 || pouch.getBalance() <= had) wrong.add("block " + up + " of " + (k == 0 ? "a small" : "a tall") + " link sold " + (9 - plorts.getCount()) + " plorts");
            }
        }
        RanchMachinesGameTests.end(helper, wrong);
    }
}
