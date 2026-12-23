package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthWarpLightBlock;
import com.pryuan.mcslime.block.LabyrinthWarpPadBlock;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.StabilizingGateBlock;
import com.pryuan.mcslime.block.StoryPortalBlock;
import com.pryuan.mcslime.block.UnstablePortalBlock;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.mechanic.disruption.PrismaStabilizing;
import com.pryuan.mcslime.mechanic.disruption.UnstablePortals;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeDataComponents;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Where Prisma Plorts come from (user 2026-12-23, as SR2): a Prisma Disruption makes food unstable, a slime fed it
 * spits Unstable Plorts, a Stabilizing Gate turns each into one Prisma Plort and an unstable portal sometimes into two;
 * and the Nullifier they pay for can be made again and again.
 */
final class PrismaPlortGameTests {
    private PrismaPlortGameTests() {}

    private static FakePlayer player(GameTestHelper helper, String name, BlockPos at) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        BlockPos abs = helper.absolutePos(at);
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        return p;
    }

    private static ItemStack unstable(GameTestHelper helper, Item item, int n) {
        ItemStack st = new ItemStack(item, n);
        PrismaDisruptionManager.markUnstable(st, helper.getLevel().getGameTime());
        return st;
    }

    private static List<ItemEntity> drops(GameTestHelper helper, BlockPos at, double r) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(r));
    }

    /** Tests that use {@link #whenLive} get this many ticks in all, and may wait this long for the chunk. */
    static final int LIVE_TICKS = 400, LIVE_MAX_WAIT = 250;

    /**
     * Drops only move, and blocks only tick, where the chunk runs them, and a test keeps just the chunk of its own block going:
     * a spot three blocks on may be in the next one. Sets up once the spot's chunk runs, then steps every tick from 1 on.
     */
    /** Writes its name to the log when it starts: the game only names tests that fail, never those that did not run. */
    static java.util.function.Consumer<GameTestHelper> logged(String name, java.util.function.Consumer<GameTestHelper> test) {
        return helper -> {
            com.pryuan.mcslime.McSlimeMod.LOGGER.info("[GAMETEST] {} runs", name);
            test.accept(helper);
        };
    }

    private static void whenLive(GameTestHelper helper, BlockPos rel, Runnable setUp, BiConsumer<Integer, Runnable> step) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(rel);
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        boolean forced = level.setChunkForced(cx, cz, true);
        // it runs only once the chunks around it are there; made in the background they come late, as the test server ticks as fast as it can
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.getChunk(cx + dx, cz + dz);
        Runnable done = () -> {
            if (forced) level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            helper.succeed();
        };
        int[] t = {-1}, waited = {0};
        helper.onEachTick(() -> {
            if (t[0] < 0 && !level.isPositionEntityTicking(at)) {
                helper.assertTrue(++waited[0] < LIVE_MAX_WAIT, "the chunk of " + at + " still does not run after " + waited[0] + " ticks");
                return;
            }
            if (++t[0] == 0) {
                com.pryuan.mcslime.McSlimeMod.LOGGER.info("[GAMETEST] {} runs after {} ticks", at, waited[0]);
                setUp.run();
            } else {
                step.accept(t[0], done);
            }
        });
    }

    private static int prisma(FakePlayer p) {
        return p.getInventory().countItem(McSlimeItems.PRISMA_PLORT.get());
    }

    /** Crops picked by hand, by the Vacpack or off the ground are unstable in the disrupted area only; the Vacpack keeps the mark. */
    static void foodTurnsUnstable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos soil = new BlockPos(3, 2, 3), crop = soil.above();
        helper.setBlock(soil, Blocks.GRASS_BLOCK);
        BlockState ripe = McSlimeBlocks.SLIME_CARROT_CROP.get().defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE);
        BlockPos abs = helper.absolutePos(crop);
        FakePlayer calm = player(helper, "TestCalmPick", crop), sp = player(helper, "TestUnstablePick", crop);
        Item carrot = McSlimeItems.SLIME_CARROT.get();

        level.setBlock(abs, ripe, 3);
        VacpackItem.harvestBySuction(level, calm, abs, ripe);
        ItemStack plain = calm.getInventory().getItem(VacHotbar.FIRST);
        helper.assertTrue(plain.is(carrot) && !PrismaDisruptionManager.isUnstable(plain), "ordinary carrots expected, got " + plain);

        PrismaDisruptionManager.testZone = new AABB(abs).inflate(1.0D);
        try {
            level.setBlock(abs, ripe, 3);
            VacpackItem.harvestBySuction(level, sp, abs, ripe);
        } finally {
            PrismaDisruptionManager.testZone = null;
        }
        ItemStack got = sp.getInventory().getItem(VacHotbar.FIRST);
        helper.assertTrue(got.is(carrot) && PrismaDisruptionManager.isUnstable(got), "unstable carrots expected, got " + got);
        ItemStack plort = unstable(helper, McSlimeItems.PINK_PLORT.get(), 1), fruit = unstable(helper, McSlimeItems.POGOFRUIT.get(), 1);
        helper.assertTrue("mcslime:unstable_veggie".equals(String.valueOf(got.get(DataComponents.ITEM_MODEL)))
                && "mcslime:unstable_plort".equals(String.valueOf(plort.get(DataComponents.ITEM_MODEL)))
                && "mcslime:unstable_fruit".equals(String.valueOf(fruit.get(DataComponents.ITEM_MODEL))), "wrong look: " + got.get(DataComponents.ITEM_MODEL));
        PrismaDisruptionManager.clearUnstable(fruit);
        helper.assertTrue(ItemStack.matches(fruit, new ItemStack(McSlimeItems.POGOFRUIT.get())), "it should look ordinary again: " + fruit.getComponentsPatch());
        helper.assertFalse(got.getHoverName().getString().equals(new ItemStack(carrot).getHoverName().getString()), "the name should say unstable");

        // unstable and ordinary things never share a slot, and topping up averages the time left
        int n = got.getCount();
        VacHotbar.tryInsert(sp, "item:mcslime:slime_carrot", 2);
        ItemStack beside = sp.getInventory().getItem(VacHotbar.FIRST + 1);
        helper.assertTrue(got.getCount() == n && beside.getCount() == 2 && !PrismaDisruptionManager.isUnstable(beside), "ordinary carrots joined the unstable ones");
        long before = PrismaDisruptionManager.expiryOf(got);
        VacHotbar.tryInsert(sp, "item:mcslime:slime_carrot", n, before - 200);
        ItemStack mixed = sp.getInventory().getItem(VacHotbar.FIRST);
        helper.assertTrue(mixed.getCount() == 2 * n && PrismaDisruptionManager.expiryOf(mixed) == before - 100,
                "topping up should average the time: " + (PrismaDisruptionManager.expiryOf(mixed) - before));
        helper.succeed();
    }

    /** Unstable food gives Unstable Plorts, once; ordinary food after it gives ordinary ones. */
    static void feedingUnstableFood(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.STONE);
        BaseSlimeEntity pink = helper.spawn(McSlimeEntities.getSlimeType(SlimeSpecies.PINK), at);
        pink.setSpecies(SlimeSpecies.PINK);
        pink.setNoAi(true);
        helper.assertFalse(LabyrinthSlimeSpawner.isUnstable(pink), "the slime itself is an ordinary one");
        for (boolean unstable : new boolean[]{true, false}) {
            pink.setHunger(100);
            ItemStack food = unstable ? unstable(helper, McSlimeItems.SLIME_CARROT.get(), 1) : new ItemStack(McSlimeItems.SLIME_CARROT.get());
            helper.assertTrue(pink.feedItem(food, null), "the slime would not eat");
            pink.spitPendingPlorts();
            List<ItemEntity> plorts = drops(helper, at, 3.0D);
            helper.assertTrue(!plorts.isEmpty(), "no plort");
            for (ItemEntity e : plorts) {
                helper.assertTrue(e.getItem().is(McSlimeItems.PINK_PLORT.get()) && PrismaDisruptionManager.isUnstable(e.getItem()) == unstable,
                        "fed " + (unstable ? "unstable" : "ordinary") + " food, got " + e.getItem());
                e.discard();
            }
        }
        helper.succeed();
    }

    /** The gate gives one Prisma Plort per Unstable Plort, thrown or carried; other unstable things just turn ordinary. */
    static void gateGivesOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        ItemEntity plorts = new ItemEntity(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, unstable(helper, McSlimeItems.PINK_PLORT.get(), 5));
        StabilizingGateBlock.stabilizeItemEntity(level, plorts);
        helper.assertTrue(ItemStack.matches(plorts.getItem(), new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 5)), "5 plorts gave " + plorts.getItem());
        ItemEntity food = new ItemEntity(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, unstable(helper, McSlimeItems.SLIME_CARROT.get(), 2));
        StabilizingGateBlock.stabilizeItemEntity(level, food);
        helper.assertTrue(ItemStack.matches(food.getItem(), new ItemStack(McSlimeItems.SLIME_CARROT.get(), 2)), "food should turn ordinary: " + food.getItem());
        ItemEntity plain = new ItemEntity(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, new ItemStack(McSlimeItems.PINK_PLORT.get()));
        helper.assertFalse(StabilizingGateBlock.stabilizeItemEntity(level, plain), "an ordinary plort should stay");

        FakePlayer sp = player(helper, "TestGateCross", new BlockPos(3, 2, 3));
        sp.getInventory().setItem(VacHotbar.FIRST, unstable(helper, McSlimeItems.PINK_PLORT.get(), 7));
        sp.getInventory().setItem(20, unstable(helper, McSlimeItems.TABBY_PLORT.get(), 3));
        sp.getInventory().setItem(21, new ItemStack(McSlimeItems.PINK_PLORT.get(), 4));
        helper.assertTrue(PrismaStabilizing.stabilize(level, sp, 0F), "nothing converted");
        helper.assertTrue(prisma(sp) == 10 && sp.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) == 4,
                "10 Prisma Plorts and the 4 ordinary plorts expected, got " + prisma(sp));

        // the vault lock stops players, the walk-through one does not
        BlockState shut = McSlimeBlocks.STABILIZING_GATE.get().defaultBlockState();
        helper.assertFalse(shut.getCollisionShape(level, at, CollisionContext.of(sp)).isEmpty(), "the vault's gate lets players in");
        helper.assertTrue(shut.setValue(StabilizingGateBlock.OPEN, true).getCollisionShape(level, at, CollisionContext.of(sp)).isEmpty(), "the open gate stops players");
        helper.succeed();
    }

    /** A portal converts what falls into it, sometimes two for one, and both halves are gone soon after. */
    static void portalConvertsAndCloses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int got = PrismaStabilizing.prismaFor(4000, PrismaStabilizing.PORTAL_DOUBLE_CHANCE, RandomSource.create(7L));
        helper.assertTrue(got > 4850 && got < 5150, "4000 plorts at 25% should give about 5000, got " + got);
        BlockPos rel = new BlockPos(3, 2, 3);
        helper.setBlock(rel.below(), Blocks.STONE);
        BlockPos at = helper.absolutePos(rel);
        whenLive(helper, rel, () -> {
            UnstablePortals.open(level, at);
            level.addFreshEntity(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, unstable(helper, McSlimeItems.PINK_PLORT.get(), 4), 0, 0, 0));
        }, (t, done) -> {
            if (t == 10) {
                int n = 0;
                for (ItemEntity e : drops(helper, rel, 2.0D)) {
                    helper.assertTrue(e.getItem().is(McSlimeItems.PRISMA_PLORT.get()), "not converted: " + e.getItem());
                    n += e.getItem().getCount();
                }
                helper.assertTrue(n >= 4 && n <= 8, "4 plorts gave " + n);
                helper.assertTrue(level.getBlockState(at).is(McSlimeBlocks.UNSTABLE_PORTAL.get()), "gone too soon for a burst of plorts");
            }
            // used within a tick or two of opening, so gone at the latest two steps later (else the test times out)
            if (t > 10 && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()) done.run();
        });
    }

    /** Carried through: the 25% holds for a lot of plorts too, and going through again gives nothing more. */
    static void portalOddsForPlayers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer p = player(helper, "TestPortalOdds", new BlockPos(3, 2, 3));
        int in = 0, out = 0;
        for (int round = 0; round < 10; round++) {
            p.getInventory().clearContent();
            for (int i = 0; i < 16; i++) p.getInventory().setItem(i, unstable(helper, McSlimeItems.PINK_PLORT.get(), 64));
            in += 16 * 64;
            PrismaStabilizing.stabilize(level, p, PrismaStabilizing.PORTAL_DOUBLE_CHANCE);
            int once = prisma(p);
            helper.assertFalse(PrismaStabilizing.stabilize(level, p, PrismaStabilizing.PORTAL_DOUBLE_CHANCE), "Prisma Plorts went through again");
            helper.assertTrue(prisma(p) == once, once + " became " + prisma(p));
            out += once;
        }
        double extra = out / (double) in - 1.0D;                     // 10240 plorts: 0.0043 either way is one standard deviation
        helper.assertTrue(Math.abs(extra - PrismaStabilizing.PORTAL_DOUBLE_CHANCE) < 0.026D, in + " plorts gave " + out);
        helper.succeed();
    }

    /** During a disruption a portal finds a free, visible two-high spot near the player, and none outside the disrupted area. */
    static void portalFindsASpot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 14; x++) for (int z = 0; z < 14; z++) helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
        for (int y = 5; y < 10; y++) for (int z = 0; z < 14; z++) helper.setBlock(new BlockPos(7, y, z), Blocks.STONE);   // a wall
        FakePlayer sp = player(helper, "TestPortalSpot", new BlockPos(2, 5, 7));
        BlockPos wall = helper.absolutePos(new BlockPos(7, 5, 7));
        helper.assertTrue(UnstablePortals.findSpot(level, sp, RandomSource.create(1L)) == null, "a portal with no disruption");
        PrismaDisruptionManager.testZone = new AABB(helper.absolutePos(new BlockPos(7, 5, 7))).inflate(7.0D, 3.0D, 7.0D);
        int found = 0;
        try {
            for (long seed = 1; seed <= 20; seed++) {
                BlockPos p = UnstablePortals.findSpot(level, sp, RandomSource.create(seed));
                if (p == null) continue;
                found++;
                helper.assertTrue(level.getBlockState(p.below()).is(Blocks.STONE) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir(), "bad spot " + p);
                helper.assertTrue(p.getX() < wall.getX(), "behind the wall: " + p);
            }
        } finally {
            PrismaDisruptionManager.testZone = null;
        }
        helper.assertTrue(found >= 10, "only " + found + " of 20 tries found a spot");
        helper.succeed();
    }

    /** With Gigi's blueprint the Refinery makes Nullifiers as often as wanted, from Prisma Plorts and Radiant Ore only. */
    static void nullifierIsRepeatable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer sp = player(helper, "TestNullifierTwice", new BlockPos(2, 2, 2));
        BlockPos refPos = new BlockPos(4, 2, 2);
        helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
        RefineryBlockEntity ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
        ref.depositMaterial("mcslime:prisma_plort", 6);
        ref.depositMaterial("mcslime:radiant_ore", 8);
        sp.getData(McSlimeAttachments.EMERALD_POUCH).deposit(100);
        if (!LinkNodeManager.isUnlocked(level, GigiEntity.FLAG_NULLIFIER_UNLOCKED)) {   // another test may have unlocked it
            helper.assertFalse(ref.craftRecipe(sp, "nullifier"), "made without Gigi's blueprint");
            LinkNodeManager.unlock(level, GigiEntity.FLAG_NULLIFIER_UNLOCKED);
        }
        helper.assertTrue(ref.craftRecipe(sp, "nullifier") && ref.craftRecipe(sp, "nullifier"), "the second Nullifier failed");
        helper.assertTrue(sp.getInventory().countItem(McSlimeItems.NULLIFIER.get()) == 2, "two Nullifiers expected");
        level.removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    /** A wall is open while a Nullifier stands by it, stays so for a second one, and closes after both, but not on a mob. */
    static void nullifierOpensWhileItStands(GameTestHelper helper) {
        BlockPos low = new BlockPos(3, 2, 3), high = low.above(), a = new BlockPos(3, 2, 4), b = new BlockPos(3, 2, 1), far = new BlockPos(3, 2, 6);
        helper.setBlock(low, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(high, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(far, McSlimeBlocks.NULLIFIER.get());
        helper.assertTrue(!open(helper, low), "opened by a Nullifier 3 blocks away");
        // from the hand: a click on the wall puts it down beside the wall
        FakePlayer sp = player(helper, "TestNullifierHand", new BlockPos(5, 2, 5));
        ItemStack held = new ItemStack(McSlimeItems.NULLIFIER.get());
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        BlockPos wall = helper.absolutePos(low);
        held.useOn(new net.minecraft.world.item.context.UseOnContext(sp, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(wall), net.minecraft.core.Direction.SOUTH, wall, false)));
        helper.assertBlockPresent(McSlimeBlocks.NULLIFIER.get(), a);
        helper.assertTrue(held.isEmpty() || sp.hasInfiniteMaterials(), "still in the hand");
        helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.assertTrue(open(helper, low) && open(helper, high), "the wall should be open");
        helper.assertTrue(helper.getBlockState(a).getValue(com.pryuan.mcslime.block.NullifierBlock.LIT), "a working Nullifier should be lit");
        helper.assertTrue(!helper.getBlockState(far).getValue(com.pryuan.mcslime.block.NullifierBlock.LIT), "lit with no wall by it");
        helper.assertTrue(helper.getBlockState(low).getCollisionShape(helper.getLevel(), wall).isEmpty(), "an open wall still stops players");
        helper.setBlock(b, McSlimeBlocks.NULLIFIER.get());
        helper.setBlock(a, Blocks.AIR);
        helper.assertTrue(open(helper, low) && open(helper, high), "the second Nullifier should keep it open");
        var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, low);
        helper.setBlock(b, Blocks.AIR);
        helper.assertTrue(open(helper, low), "closed on a mob");
        pig.discard();
        helper.succeedWhen(() -> helper.assertTrue(!open(helper, low) && !open(helper, high), "the wall should close again"));
    }

    /** 73 connected blocks open together; the wall next to them, within reach too but not the nearest, stays closed. */
    static void nullifierOpensOneWholeWall(GameTestHelper helper) {
        List<BlockPos> big = new java.util.ArrayList<>();
        for (int x = 0; x < 9; x++) for (int y = 2; y < 10; y++) big.add(new BlockPos(x, y, 3));
        BlockPos other = new BlockPos(0, 2, 1), arm = new BlockPos(8, 2, 4);   // the arm makes it an L
        big.addFirst(arm);
        for (BlockPos p : big) helper.setBlock(p, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(other, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(new BlockPos(1, 2, 2), McSlimeBlocks.NULLIFIER.get());
        long open = big.stream().filter(p -> open(helper, p)).count();
        helper.assertTrue(open == 73, "only " + open + " of 73 blocks are open");
        helper.assertTrue(!open(helper, other), "the other wall opened too");
        // the far end puts itself right as well, and finds the same Nullifier
        for (BlockPos p : List.of(arm, new BlockPos(8, 9, 3))) helper.getBlockState(p).randomTick(helper.getLevel(), helper.absolutePos(p), helper.getLevel().getRandom());
        helper.assertTrue(big.stream().allMatch(p -> open(helper, p)), "a random tick far from the Nullifier closed it");
        // a mob beside the L, within its outline but not in it, does not keep it open
        helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(5, 2, 4));
        // a wall an older version dissolved a part of: what is gone stays gone
        BlockPos gone = big.getLast();
        helper.setBlock(gone, Blocks.AIR);
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.AIR);
        helper.assertTrue(big.stream().filter(p -> !p.equals(gone)).noneMatch(p -> open(helper, p)), "part of the wall stayed open");
        helper.assertBlockPresent(Blocks.AIR, gone);
        helper.succeed();
    }

    /** Somebody takes the Nullifier while a player is in the room behind: the wall waits until the player is out. */
    static void nullifierShutsNobodyIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 1; x <= 5; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 5; z++)
            helper.setBlock(new BlockPos(x, y, z), x > 1 && x < 5 && y > 1 && y < 5 && z > 1 && z < 5 ? Blocks.AIR : Blocks.STONE);
        BlockPos low = new BlockPos(3, 2, 5), high = low.above(), by = new BlockPos(3, 2, 6);
        helper.setBlock(low, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(high, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(by, McSlimeBlocks.NULLIFIER.get());
        FakePlayer sp = player(helper, "TestShutIn", new BlockPos(3, 2, 2));
        level.addNewPlayer(sp);
        helper.setBlock(by, Blocks.AIR);
        helper.assertTrue(open(helper, low), "closed at once on a player in the room");
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(open(helper, low) && open(helper, high), "closed on a player in the room");
            BlockPos out = helper.absolutePos(new BlockPos(3, 2, 8));
            sp.setPos(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
            helper.succeedWhen(() -> {
                helper.assertTrue(!open(helper, low) && !open(helper, high), "still open with the room empty");
                level.removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
            });
        });
    }

    /** A piston cannot push the Nullifier away; a blast takes it like a hand does, both halves, and leaves one on the ground. */
    static void nullifierPushedOrBlownAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pushed = new BlockPos(1, 2, 1), blown = new BlockPos(7, 2, 1), lost = new BlockPos(4, 2, 7);
        for (BlockPos p : List.of(pushed, blown)) {
            helper.setBlock(p, McSlimeBlocks.UNSTABLE_WALL.get());
            helper.setBlock(p.south(2), McSlimeBlocks.NULLIFIER.get());
            helper.assertTrue(open(helper, p), "not open to begin with");
        }
        helper.setBlock(pushed.south(), Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, Direction.SOUTH));
        helper.setBlock(pushed.south().west(), Blocks.REDSTONE_BLOCK);
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(blown.south(2)));
        level.explode(null, at.x, at.y, at.z, 1.8F, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
        helper.assertBlockPresent(Blocks.AIR, blown.south(2));
        helper.assertBlockPresent(Blocks.AIR, blown.south(2).above());
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(blown.south(2))).inflate(4), e -> e.getItem().is(McSlimeItems.NULLIFIER.get())).size() == 1, "the blast lost the Nullifier");
        // open with no Nullifier near, as when one went while the wall's chunk was away: the next random tick closes it
        helper.setBlock(lost, McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState().setValue(com.pryuan.mcslime.block.UnstableWallBlock.OPEN, true));
        helper.getBlockState(lost).randomTick(level, helper.absolutePos(lost), level.getRandom());
        helper.assertTrue(!open(helper, lost), "stayed open with no Nullifier");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!open(helper, blown), "open with the Nullifier blown up");
            helper.assertTrue(!helper.getBlockState(pushed.south()).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED), "the piston went out");
            whole(helper, pushed.south(2));
            helper.assertTrue(open(helper, pushed), "closed, though the Nullifier is still there");
            helper.succeed();
        });
    }

    private static void whole(GameTestHelper helper, BlockPos at) {
        helper.assertBlockPresent(McSlimeBlocks.NULLIFIER.get(), at);
        helper.assertBlockPresent(McSlimeBlocks.PRISMA_UPPER.get(), at.above());
    }

    private static void gone(GameTestHelper helper, BlockPos at) {
        helper.assertBlockPresent(Blocks.AIR, at);
        helper.assertBlockPresent(Blocks.AIR, at.above());
    }

    /** Two blocks high: it does not go down under something, by hand or shot out of the Vacpack, and costs nothing then. */
    static void nullifierNeedsRoomAbove(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestNullifierRoom", new BlockPos(3, 2, 6));
        BlockPos floor = new BlockPos(3, 1, 2), at = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        BlockPos on = helper.absolutePos(floor);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false);
        ItemStack held = new ItemStack(McSlimeItems.NULLIFIER.get());
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        // a full block, an open unstable wall (nothing to see or touch, but it is there) and half a block
        for (BlockState above : List.of(Blocks.STONE.defaultBlockState(),
                McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState().setValue(com.pryuan.mcslime.block.UnstableWallBlock.OPEN, true),
                Blocks.OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP))) {
            helper.setBlock(at.above(), above);
            held.useOn(new net.minecraft.world.item.context.UseOnContext(sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            helper.assertBlockPresent(Blocks.AIR, at);
            helper.assertBlockPresent(above.getBlock(), at.above());
            helper.assertTrue(held.getCount() == 1, "used up under " + above);
        }
        helper.setBlock(at.above(), Blocks.AIR);
        held.useOn(new net.minecraft.world.item.context.UseOnContext(sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        whole(helper, at);
        helper.succeed();
    }

    /** Broken by either half it goes whole and leaves one behind, or none in creative; the wall closes. */
    static void nullifierBreaksWhole(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestNullifierBreak", new BlockPos(3, 2, 6));
        BlockPos at = new BlockPos(3, 2, 3), wall = new BlockPos(3, 2, 1);
        helper.setBlock(wall, McSlimeBlocks.UNSTABLE_WALL.get());
        for (net.minecraft.world.level.GameType mode : List.of(net.minecraft.world.level.GameType.SURVIVAL, net.minecraft.world.level.GameType.CREATIVE)) {
            sp.gameMode.changeGameModeForPlayer(mode);
            for (BlockPos half : List.of(at, at.above())) {
                String how = mode + " " + (half == at ? "lower" : "upper");
                helper.setBlock(at, McSlimeBlocks.NULLIFIER.get());
                whole(helper, at);
                helper.assertTrue(open(helper, wall), "the wall should be open, " + how);
                helper.assertTrue(sp.gameMode.destroyBlock(helper.absolutePos(half)), "not broken, " + how);
                gone(helper, at);
                List<ItemEntity> left = drops(helper, at, 4.0D);
                int n = left.stream().filter(e -> e.getItem().is(McSlimeItems.NULLIFIER.get())).mapToInt(e -> e.getItem().getCount()).sum();
                helper.assertTrue(left.size() == n && n == (mode.isCreative() ? 0 : 1), how + " left " + left);
                helper.assertTrue(!open(helper, wall), "the wall should close, " + how);
                left.forEach(Entity::discard);
            }
        }
        helper.succeed();
    }

    /** Shift and suction at either half takes it into the Vacpack, one of it, and the wall closes. */
    static void nullifierSuckedInWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos[] at = {new BlockPos(1, 2, 4), new BlockPos(7, 2, 4)};
        FakePlayer[] by = new FakePlayer[2];
        for (int i = 0; i < 2; i++) {
            helper.setBlock(at[i].south(2), McSlimeBlocks.UNSTABLE_WALL.get());
            helper.setBlock(at[i], McSlimeBlocks.NULLIFIER.get());
            helper.assertTrue(open(helper, at[i].south(2)), "the wall should be open");
            by[i] = player(helper, "TestNullifierVac" + i, at[i].north(3));
            by[i].gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            by[i].setYRot(0F);
            by[i].setXRot(i == 0 ? 25F : 0F);   // the first at the lower half, the second at the upper one
            BlockPos aim = level.clip(new net.minecraft.world.level.ClipContext(by[i].getEyePosition(), by[i].getEyePosition().add(by[i].getLookAngle().scale(5.0D)),
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, by[i])).getBlockPos();
            helper.assertTrue(aim.equals(helper.absolutePos(i == 0 ? at[i] : at[i].above())), "looking at " + aim);
        }
        int[] pulses = {0};
        helper.onEachTick(() -> {
            if (++pulses[0] > 10) return;
            for (FakePlayer p : by) VacpackItem.vacuumPulse(level, p, true);
            if (pulses[0] < 10) return;
            for (int i = 0; i < 2; i++) {
                String how = i == 0 ? "by the lower half" : "by the upper half";
                helper.assertTrue(by[i].getInventory().countItem(McSlimeItems.NULLIFIER.get()) == 1, "not in the Vacpack, " + how);
                gone(helper, at[i]);
                helper.assertTrue(drops(helper, at[i], 3.0D).isEmpty(), "one was dropped as well, " + how);
                helper.assertTrue(!open(helper, at[i].south(2)), "the wall should close, " + how);
            }
            helper.succeed();
        });
    }

    /** A world from when it was one block high: it loads, works and breaks as it is, and grows its upper half when there is room. */
    static void nullifierFromOldSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = new CompoundTag(), props = new CompoundTag();
        props.putString("facing", "west");
        props.putString("lit", "true");
        saved.putString("Name", "mcslime:nullifier");
        saved.put("Properties", props);
        BlockState old = BlockState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(old.equals(McSlimeBlocks.NULLIFIER.get().defaultBlockState().setValue(com.pryuan.mcslime.block.NullifierBlock.FACING, Direction.WEST)
                .setValue(com.pryuan.mcslime.block.NullifierBlock.LIT, true)), "read as " + old);
        BlockPos at = new BlockPos(3, 2, 3), wall = new BlockPos(3, 2, 1);
        helper.setBlock(wall, McSlimeBlocks.UNSTABLE_WALL.get());
        helper.setBlock(at.above(), Blocks.STONE);   // what somebody built over it
        helper.setBlock(at, old);
        helper.assertBlockPresent(Blocks.STONE, at.above());
        helper.assertTrue(open(helper, wall), "the old one should hold the wall open");
        helper.getBlockState(at).randomTick(level, helper.absolutePos(at), level.getRandom());
        helper.assertBlockPresent(Blocks.STONE, at.above());
        helper.setBlock(at.above(), Blocks.AIR);
        helper.assertBlockPresent(McSlimeBlocks.NULLIFIER.get(), at);
        // and from when it had no block entity: without one nothing would draw its ring while it works
        var chunk = level.getChunkAt(helper.absolutePos(at));
        chunk.removeBlockEntity(helper.absolutePos(at));
        helper.assertTrue(!chunk.getBlockEntities().containsKey(helper.absolutePos(at)), "as the old world has it");
        helper.getBlockState(at).randomTick(level, helper.absolutePos(at), level.getRandom());
        whole(helper, at);
        helper.assertTrue(chunk.getBlockEntities().get(helper.absolutePos(at)) instanceof com.pryuan.mcslime.block.NullifierBlockEntity, "it should get its block entity");
        helper.assertTrue(helper.getBlockState(at).equals(old) && open(helper, wall), "changed by its upper half: " + helper.getBlockState(at));
        // broken while it still has none
        level.setBlock(helper.absolutePos(at.above()), Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        level.destroyBlock(helper.absolutePos(at), true);
        gone(helper, at);
        helper.assertTrue(drops(helper, at, 4.0D).size() == 1, "it should leave one behind");
        helper.assertTrue(!open(helper, wall), "the wall should close");
        helper.succeed();
    }

    /** From the hand onto the floor: the beam's devices and the Nullifier. */
    static void devicesGoDownByHand(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestDevices", new BlockPos(4, 2, 6));
        var items = List.of(McSlimeItems.RADIANT_PROJECTOR_ITEM.get(), McSlimeItems.LIGHT_SOURCE_ITEM.get(), McSlimeItems.LIGHT_ORB_ITEM.get(), McSlimeItems.NULLIFIER.get());
        for (int i = 0; i < items.size(); i++) {
            BlockPos floor = new BlockPos(1 + i * 2, 1, 2);
            helper.setBlock(floor, Blocks.STONE);
            helper.setBlock(floor.above(), Blocks.AIR);
            helper.setBlock(floor.above(2), Blocks.AIR);
            ItemStack held = new ItemStack(items.get(i));
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            BlockPos on = helper.absolutePos(floor);
            held.useOn(new net.minecraft.world.item.context.UseOnContext(sp, net.minecraft.world.InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false)));
            helper.assertBlockPresent(items.get(i).getBlock(), floor.above());
        }
        helper.succeed();
    }

    private static boolean open(GameTestHelper helper, BlockPos wall) {
        return helper.getBlockState(wall).getValue(com.pryuan.mcslime.block.UnstableWallBlock.OPEN);
    }

    /** An old world's matrix counts as the 3 Prisma Plorts it cost, and reloading a refinery never adds materials. */
    static void oldMatrixAndReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos refPos = new BlockPos(4, 2, 2);
        helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
        RefineryBlockEntity ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
        String prisma = "mcslime:prisma_plort";
        int before = ref.getStoredCount(prisma);
        ref.depositMaterial("mcslime:nullifier_matrix", 1);
        helper.assertTrue(ref.getStoredCount(prisma) == before + 3 && ref.getStoredCount("mcslime:nullifier_matrix") == 0, "a matrix should be worth 3 Prisma Plorts");

        // the block saved and loaded again, as when its chunk comes back
        ref.depositMaterial("mcslime:rock_plort", 5);
        int rocks = ref.getStoredCount("mcslime:rock_plort");
        for (int i = 0; i < 3; i++) {
            CompoundTag tag = ref.saveWithFullMetadata(level.registryAccess());
            helper.setBlock(refPos, Blocks.AIR);
            helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
            ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
            ref.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        }
        helper.assertTrue(ref.getStoredCount("mcslime:rock_plort") == rocks, "5 plorts became " + ref.getStoredCount("mcslime:rock_plort") + " after reloads");

        // a refinery from before the shared storage, holding a matrix of its own: added once
        int had = ref.getStoredCount(prisma);
        CompoundTag old = ref.saveWithFullMetadata(level.registryAccess());
        CompoundTag mats = new CompoundTag();
        mats.putString("Data", "mcslime:nullifier_matrix=1");
        old.put("StoredMaterials", mats);
        ref.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), old));
        helper.assertTrue(ref.getStoredCount(prisma) == had + 3 && ref.getStoredCount(prisma) == had + 3, "the old refinery's matrix was lost or added twice");
        helper.succeed();
    }

    /** The mark lives on the item itself: it survives saving (also without the newer name and shimmer) and a chest, and never stacks with ordinary ones. */
    static void markSurvivesSavingAndChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack marked = unstable(helper, McSlimeItems.PINK_PLORT.get(), 6);
        ItemStack older = new ItemStack(McSlimeItems.PINK_PLORT.get(), 6);   // as worlds from before 2026-12-23 have it
        older.set(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get(), PrismaDisruptionManager.expiryOf(marked));
        for (ItemStack st : new ItemStack[]{marked, older}) {
            ItemStack back = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, st).getOrThrow()).getOrThrow();
            helper.assertTrue(ItemStack.matches(st, back) && PrismaStabilizing.isUnstablePlort(back), "lost in saving: " + back);
        }
        FakePlayer sp = player(helper, "TestOldSave", new BlockPos(2, 2, 2));   // carried, the older one gets the look and name
        sp.getInventory().setItem(5, older.copy());
        PrismaDisruptionManager.sweepInventory(level, sp, level.getGameTime());
        helper.assertTrue(ItemStack.matches(sp.getInventory().getItem(5), marked), "an older plort should look like a new one: " + sp.getInventory().getItem(5).getComponentsPatch());
        PrismaDisruptionManager.sweepInventory(level, sp, PrismaDisruptionManager.expiryOf(marked));
        helper.assertTrue(sp.getInventory().getItem(5).isEmpty(), "an older plort should vanish when its time is up");
        BlockPos chest = new BlockPos(2, 2, 5);
        helper.setBlock(chest, Blocks.CHEST);
        ChestBlockEntity be = helper.getBlockEntity(chest, ChestBlockEntity.class);
        ItemStack plain = new ItemStack(McSlimeItems.PINK_PLORT.get(), 4);
        helper.assertTrue(HopperBlockEntity.addItem(null, be, plain.copy(), null).isEmpty() && HopperBlockEntity.addItem(null, be, marked.copy(), null).isEmpty(), "the chest refused");
        helper.assertTrue(be.getItem(0).getCount() == 4 && be.getItem(1).getCount() == 6 && PrismaDisruptionManager.isUnstable(be.getItem(1))
                && !PrismaDisruptionManager.isUnstable(be.getItem(0)), "the chest mixed them: " + be.getItem(0) + ", " + be.getItem(1));
        helper.succeed();
    }

    /**
     * A real hit (through the damage event) makes one to three unstable things pop out of the Vacpack at once, still
     * unstable and not picked straight up again; ordinary ones stay, and hit after hit empties it without losing any.
     */
    static void hurtPopsUnstable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3), abs = helper.absolutePos(at);
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "TestHurtPop")) {
            @Override
            public boolean isInvulnerableTo(ServerLevel l, DamageSource s) { return false; }   // other fake players feel nothing
        };
        p.getAbilities().invulnerable = false;
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        long expiry = PrismaDisruptionManager.bucketedExpireTick(level.getGameTime());
        VacHotbar.tryInsert(p, "item:mcslime:pink_plort", 4);
        helper.assertTrue(p.hurtServer(level, level.damageSources().cactus(), 1.0F), "the hit did not land");
        helper.assertTrue(drops(helper, at, 3.0D).isEmpty() && p.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) == 4, "ordinary plorts must stay in");

        VacHotbar.tryInsert(p, "item:mcslime:tabby_plort", 5, expiry);
        VacHotbar.tryInsert(p, "item:mcslime:slime_carrot", 3, expiry);
        int out = 0;
        for (int hit = 1; out < 8; hit++) {
            helper.assertTrue(hit <= 8, "still not empty after 8 hits, out " + out);
            p.damageCooldownTime = 0;   // a hit so soon after the last one would not land
            p.setHealth(p.getMaxHealth());
            helper.assertTrue(p.hurtServer(level, level.damageSources().cactus(), 1.0F), "hit " + hit + " did not land");
            int now = 0;
            for (ItemEntity e : drops(helper, at, 3.0D)) {
                Long left = PrismaDisruptionManager.expiryOf(e.getItem());
                helper.assertTrue(left != null && left == expiry && e.hasPickUpDelay(), "popped out wrong: " + e.getItem() + " " + left);
                now += e.getItem().getCount();
            }
            int popped = now - out, held = p.getInventory().countItem(McSlimeItems.TABBY_PLORT.get()) + p.getInventory().countItem(McSlimeItems.SLIME_CARROT.get());
            helper.assertTrue(popped >= 1 && popped <= 3 && held + now == 8, "hit " + hit + " popped " + popped + ", held " + held + ", out " + now);
            out = now;
        }
        helper.assertTrue(p.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) == 4, "ordinary plorts must stay in");
        for (ItemEntity e : drops(helper, at, 3.0D)) e.discard();
        helper.succeed();
    }

    /** Left alone, unstable things pop out one at a time, 20 to 40 s apart, keep their time, and land where the player can get them. */
    static void popsOutByItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(4, 2, 4);
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        long expiry = level.getGameTime() + 100000L;
        FakePlayer p = player(helper, "TestPopOut", at);
        whenLive(helper, at, () -> {
            long now = level.getGameTime(), last = now;
            VacHotbar.tryInsert(p, "item:mcslime:tabby_plort", 4);
            helper.assertFalse(PrismaDisruptionManager.popByItself(level, p, now), "ordinary plorts must stay in");
            VacHotbar.tryInsert(p, "item:mcslime:pink_plort", 3, expiry);
            helper.assertFalse(PrismaDisruptionManager.popByItself(level, p, now), "popped out at once");
            for (int out = 0; out < 3; ) {
                now += 20;
                helper.assertTrue(now - last <= PrismaDisruptionManager.POP_MAX_TICKS + 20, "nothing popped out for " + (now - last) + " ticks");
                if (!PrismaDisruptionManager.popByItself(level, p, now)) continue;
                helper.assertTrue(now - last >= PrismaDisruptionManager.POP_MIN_TICKS, "popped out after only " + (now - last) + " ticks");
                last = now;
                helper.assertTrue(p.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) == 3 - ++out, "one at a time");
            }
            helper.assertFalse(PrismaDisruptionManager.popByItself(level, p, now + 1000), "nothing unstable is left");
            helper.assertTrue(p.getInventory().countItem(McSlimeItems.TABBY_PLORT.get()) == 4, "ordinary plorts must stay in");
        }, (t, done) -> {
            if (t != 60) return;
            int n = 0;
            for (ItemEntity e : drops(helper, at, 5.0D)) {
                Long left = PrismaDisruptionManager.expiryOf(e.getItem());
                helper.assertTrue(e.getItem().is(McSlimeItems.PINK_PLORT.get()) && left != null && left == expiry, "its time changed: " + left);
                helper.assertTrue(e.onGround() && e.distanceTo(p) < 5.0F && level.noCollision(e), "landed out of reach, at " + e.position() + " from " + p.position());
                n += e.getItem().getCount();
            }
            helper.assertTrue(n == 3, "3 popped out, " + n + " on the ground");
            done.run();
        });
    }

    /** Walled in, it drops at the player's feet, not into the wall; over lava it stays in the pack. */
    static void popsOutInTightSpots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3), cell = helper.absolutePos(at);
        for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) for (int y = 0; y <= 3; y++) {
            if (x != 3 || z != 3 || y < 2) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        }
        FakePlayer p = player(helper, "TestPopCell", at);
        whenLive(helper, at, () -> {
            VacHotbar.tryInsert(p, "item:mcslime:pink_plort", 2, level.getGameTime() + 100000L);
            helper.assertTrue(popWithin(level, p, 2000), "nothing popped out in the cell");
        }, (t, done) -> {
            if (t != 40) return;
            List<ItemEntity> out = drops(helper, at, 3.0D);
            helper.assertTrue(out.size() == 1 && out.getFirst().blockPosition().equals(cell) && level.noCollision(out.getFirst()), "it should lie in the cell: " + out);
            out.getFirst().discard();
            helper.setBlock(at.below(), Blocks.LAVA);
            helper.assertFalse(popWithin(level, p, 3000), "it popped out into the lava");
            helper.assertTrue(p.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) == 1, "the plort is gone");
            helper.setBlock(at.below(), Blocks.STONE);
            helper.assertTrue(popWithin(level, p, 3000), "it should pop out once there is a floor");
            done.run();
        });
    }

    private static boolean popWithin(ServerLevel level, FakePlayer p, int ticks) {
        long now = level.getGameTime();
        for (int t = 0; t <= ticks; t += 20) if (PrismaDisruptionManager.popByItself(level, p, now + t)) return true;
        return false;
    }

    /** Counts the times something sends it somewhere. */
    private static final class Traveller extends FakePlayer {
        int sent;

        Traveller(GameTestHelper helper, BlockPos at) {
            super(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "TestTraveller"));
            BlockPos abs = helper.absolutePos(at);
            setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        }

        @Override
        public boolean teleportTo(ServerLevel level, double x, double y, double z, Set<Relative> relatives, float yRot, float xRot, boolean resetCamera) {
            sent++;
            return true;
        }
    }

    /** No portal sends anyone carrying unstable things, wherever they keep them; once those are gone it works at once. */
    static void unstableBlocksTravel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Traveller p = new Traveller(helper, new BlockPos(1, 3, 1));
        ItemStack bad = unstable(helper, McSlimeItems.PINK_PLORT.get(), 1), bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(bad))));
        p.getInventory().setItem(3, new ItemStack(McSlimeItems.PINK_PLORT.get(), 5));
        helper.assertFalse(PrismaDisruptionManager.blocksTravel(p), "ordinary plorts must not block it");
        for (int slot : new int[]{0, VacHotbar.LAST, 20, 40}) {
            for (ItemStack st : new ItemStack[]{bad, bundle}) {
                p.getInventory().setItem(slot, st.copy());
                helper.assertTrue(PrismaDisruptionManager.blocksTravel(p), "missed " + st + " in slot " + slot);
                p.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        }
        p.containerMenu.setCarried(bad.copy());
        helper.assertTrue(PrismaDisruptionManager.blocksTravel(p), "missed the one on the cursor");
        p.containerMenu.setCarried(ItemStack.EMPTY);
        helper.assertFalse(PrismaDisruptionManager.blocksTravel(p), "nothing unstable is left");

        // the pads one stands on (story, home and Grey Labyrinth portals all count with this)
        long now = level.getGameTime();
        for (int t = 1; t <= 5; t++) helper.assertTrue(PortalNetwork.step(p, "test:unstable", now + t) == t, "the pad should count");
        p.getInventory().setItem(20, bad.copy());
        for (int t = 6; t <= 60; t++) helper.assertTrue(PortalNetwork.step(p, "test:unstable", now + t) == 0, "the pad still counts");
        p.getInventory().setItem(20, ItemStack.EMPTY);
        for (int t = 61; t <= 60 + PortalNetwork.DWELL_TICKS; t++)
            helper.assertTrue(PortalNetwork.step(p, "test:unstable", now + t) == t - 60, "the pad should count again at once");

        // the message comes back every two seconds, not every tick
        int told = 0;
        for (int t = 1000; t < 1100; t++) if (PrismaDisruptionManager.noticeDue(p, now + t)) told++;
        helper.assertTrue(told == 3, "told " + told + " times in 100 ticks");

        // teleporters
        BlockPos tp = new BlockPos(1, 2, 1);
        for (BlockPos q : new BlockPos[]{tp, new BlockPos(1, 2, 6)}) helper.setBlock(q, McSlimeBlocks.TELEPORTER.get());
        BlockPos abs = helper.absolutePos(tp);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        p.getInventory().setItem(20, bad.copy());
        level.getBlockState(abs).useWithoutItem(level, p, hit);
        helper.assertTrue(p.sent == 0, "the teleporter sent them");
        p.getInventory().setItem(20, ItemStack.EMPTY);
        level.getBlockState(abs).useWithoutItem(level, p, hit);
        helper.assertTrue(p.sent == 1, "the teleporter should work once it is gone");
        helper.setBlock(tp, Blocks.AIR);
        helper.setBlock(new BlockPos(1, 2, 6), Blocks.AIR);

        // walking through a labyrinth gate
        BlockPos mid = new BlockPos(5, 1, 3), absMid = helper.absolutePos(mid);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            helper.setBlock(mid.offset(dx, 0, dz), McSlimeBlocks.LABYRINTH_WARP_PAD.get().defaultBlockState()
                    .setValue(StoryPortalBlock.PART, LabyrinthWarpPadBlock.partOf(dx, dz)));
        helper.setBlock(mid.above(), LabyrinthWarpLightBlock.state(McSlimeBlocks.LABYRINTH_WARP_LIGHT.get(), LabyrinthWarpLightBlock.partAt(0, 1), Direction.Axis.X));
        LabyrinthWarpPadBlock.link(absMid, helper.absolutePos(new BlockPos(10, 1, 10)));
        try {
            p.getInventory().setItem(20, bad.copy());
            helper.assertFalse(walkThrough(level, p, absMid), "the labyrinth gate sent them");
            p.getInventory().setItem(20, ItemStack.EMPTY);
            helper.assertTrue(walkThrough(level, p, absMid) && p.sent == 2, "the labyrinth gate should work once it is gone");
        } finally {
            LabyrinthWarpPadBlock.unlink(absMid);
        }
        helper.succeed();
    }

    private static boolean walkThrough(ServerLevel level, FakePlayer p, BlockPos mid) {
        for (double z = mid.getZ() - 0.5; z <= mid.getZ() + 1.5; z += 0.25) {
            p.setPos(mid.getX() + 0.5, mid.getY() + 1, z);
            if (LabyrinthWarpPadBlock.playerTick(level, p)) return true;
        }
        return false;
    }

    /** Living chickens turn, but no chicks and none in a coop; the Vacpack, saving and a hit all keep the mark and its time. */
    static void chickensTurnUnstable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        BlockPos at = new BlockPos(3, 2, 3), abs = helper.absolutePos(at);
        SRChickenEntity hen = chicken(helper, SRChickenEntity.HEN_HEN, at), chick = chicken(helper, SRChickenEntity.CHICKADOO, at);
        SRChickenEntity ranch = chicken(helper, SRChickenEntity.HEN_HEN, new BlockPos(9, 2, 9)), away = chicken(helper, SRChickenEntity.HEN_HEN, new BlockPos(3, 2, 14));
        BlockPos c = ranch.blockPosition();
        var coop = CorralZoneSavedData.CorralZone.circle(c.getX() + 0.5, c.getZ() + 0.5, 2.0, c.getY(), 1, false, false, false)
                .withFlag(CorralZoneSavedData.CorralZone.COOP, true);
        CorralZoneSavedData.get(level).addZone(coop);
        PrismaDisruptionManager.testZone = new AABB(abs).inflate(8.0D);
        try {
            for (SRChickenEntity e : new SRChickenEntity[]{hen, chick, ranch, away}) e.checkUnstable(level, now);
        } finally {
            PrismaDisruptionManager.testZone = null;
            CorralZoneSavedData.get(level).removeZone(coop.id());
        }
        long expiry = PrismaDisruptionManager.bucketedExpireTick(now);
        helper.assertTrue(hen.isUnstable() && hen.unstableUntil() == expiry, "the hen should have turned");
        helper.assertFalse(chick.isUnstable(), "a chick is no food");
        helper.assertFalse(ranch.isUnstable(), "a coop's hen turned");
        helper.assertFalse(away.isUnstable(), "a hen outside the area turned");
        helper.assertTrue(PrismaDisruptionManager.isUnstable(hen.asFood()) && !PrismaDisruptionManager.isUnstable(ranch.asFood()), "eaten, only the unstable one counts");
        for (SRChickenEntity e : new SRChickenEntity[]{chick, ranch, away}) e.discard();

        // saved and loaded
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        hen.saveWithoutId(out);
        SRChickenEntity back = McSlimeEntities.getChickenType(SRChickenEntity.HEN_HEN).create(level, EntitySpawnReason.LOAD);
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        helper.assertTrue(back.isUnstable() && back.unstableUntil() == expiry, "lost in saving");

        // into the Vacpack and out again
        FakePlayer p = player(helper, "TestHenVac", at);
        p.setYRot(0F);
        p.setXRot(0F);
        hen.setPos(p.getX(), p.getEyeY() - 0.3, p.getZ() + 1.4);
        VacpackItem.vacuumPulse(level, p, false);
        ItemStack held = p.getInventory().getItem(VacHotbar.FIRST);
        helper.assertTrue(hen.isRemoved() && Long.valueOf(expiry).equals(PrismaDisruptionManager.expiryOf(held)), "sucked in, got " + held);
        helper.assertTrue(PrismaDisruptionManager.Look.MEAT.model.equals(held.get(DataComponents.ITEM_MODEL)), "it should look like unstable meat");
        VacHotbar.tryInsert(p, "chicken:hen_hen", 1);
        helper.assertFalse(PrismaDisruptionManager.isUnstable(p.getInventory().getItem(VacHotbar.FIRST + 1)), "an ordinary hen joined it");
        VacpackItem.shootFromVacpack(level, p);
        List<SRChickenEntity> shot = level.getEntitiesOfClass(SRChickenEntity.class, new AABB(abs).inflate(5.0D));
        helper.assertTrue(shot.size() == 1 && Long.valueOf(expiry).equals(shot.getFirst().unstableUntil()), "shot out: " + shot);
        shot.getFirst().discard();

        // a hit pops it out as a chicken
        VacHotbar.tryInsert(p, "chicken:hen_hen", 1, expiry);
        PrismaDisruptionManager.ejectUnstableOnDamage(level, p);
        List<SRChickenEntity> popped = level.getEntitiesOfClass(SRChickenEntity.class, new AABB(abs).inflate(5.0D));
        helper.assertTrue(popped.size() == 1 && Long.valueOf(expiry).equals(popped.getFirst().unstableUntil()) && drops(helper, at, 5.0D).isEmpty(), "popped out: " + popped);
        helper.assertTrue(p.getInventory().getItem(VacHotbar.FIRST + 1).getCount() == 1, "the ordinary hen must stay in");
        popped.getFirst().discard();
        helper.succeed();
    }

    private static SRChickenEntity chicken(GameTestHelper helper, String variant, BlockPos at) {
        helper.setBlock(at.below(), Blocks.STONE);
        SRChickenEntity e = helper.spawn(McSlimeEntities.getChickenType(variant), at);
        e.setVariant(variant);
        e.setNoAi(true);
        return e;
    }

    /** When its time is up the chicken is gone, by itself; an ordinary one is not. */
    static void unstableChickenVanishes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        SRChickenEntity[] hens = new SRChickenEntity[2];
        whenLive(helper, at, () -> {
            for (int i = 0; i < 2; i++) hens[i] = chicken(helper, SRChickenEntity.HEN_HEN, at);
            hens[0].setUnstableUntil(level.getGameTime() + 30L);
        }, (t, done) -> {
            if (t == 25) helper.assertFalse(hens[0].isRemoved(), "gone too early");
            if (t != 60) return;
            helper.assertTrue(hens[0].isRemoved() && !hens[1].isRemoved(), "only the unstable hen should be gone");
            hens[1].discard();
            done.run();
        });
    }

    /** Food on the ground in the area turns, at most {@link PrismaDisruptionManager#TURN_PER_TICK} a tick; nothing else does. */
    static void droppedFoodTurnsUnstable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        BlockPos at = new BlockPos(3, 2, 3), abs = helper.absolutePos(at);
        List<ItemEntity> food = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i++) food.add(drop(level, abs, new ItemStack(i % 2 == 0 ? McSlimeItems.SLIME_CARROT.get() : McSlimeItems.POGOFRUIT.get(), 2)));
        ItemEntity plort = drop(level, abs, new ItemStack(McSlimeItems.PINK_PLORT.get())), stone = drop(level, abs, new ItemStack(Items.STONE));
        ItemEntity away = drop(level, abs.offset(0, 0, 10), new ItemStack(McSlimeItems.SLIME_CARROT.get()));
        ItemStack first = new ItemStack(McSlimeItems.SLIME_CARROT.get());
        PrismaDisruptionManager.setExpiry(first, now + 300L);
        ItemEntity already = drop(level, abs, first);
        PrismaDisruptionManager.testZone = new AABB(abs).inflate(3.0D);
        try {
            for (int twice = 0; twice < 2; twice++) PrismaDisruptionManager.queueDroppedFood(level, new AABB(abs).inflate(16.0D));   // two players near
        } finally {
            PrismaDisruptionManager.testZone = null;
        }
        int[] want = {16, 16, 8, 0};
        for (int tick = 0; tick < want.length; tick++) {
            int n = PrismaDisruptionManager.turnQueuedFood(level, now + tick);
            helper.assertTrue(n == want[tick], "tick " + tick + " turned " + n);
        }
        for (ItemEntity e : food) helper.assertTrue(PrismaDisruptionManager.isUnstable(e.getItem()) && e.getItem().getCount() == 2, "left ordinary: " + e.getItem());
        for (ItemEntity e : new ItemEntity[]{plort, stone, away}) helper.assertFalse(PrismaDisruptionManager.isUnstable(e.getItem()), "should not turn: " + e.getItem());
        helper.assertTrue(PrismaDisruptionManager.expiryOf(already.getItem()) == now + 300L, "the time started over");
        food.addAll(List.of(plort, stone, away, already));
        food.forEach(Entity::discard);
        helper.succeed();
    }

    private static ItemEntity drop(ServerLevel level, BlockPos at, ItemStack stack) {
        ItemEntity e = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, stack, 0, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    /** Two players crossing and two drops thrown at the same moment: every plort converted once, none lost, none left to convert again. */
    static void twoAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(3, 2, 3);
        helper.setBlock(rel.below(), Blocks.STONE);
        helper.setBlock(rel, McSlimeBlocks.STABILIZING_GATE.get().defaultBlockState().setValue(StabilizingGateBlock.OPEN, true));
        BlockPos at = helper.absolutePos(rel);
        FakePlayer a = player(helper, "TestCrossA", rel), b = player(helper, "TestCrossB", rel);
        for (int i = 0; i < 36; i++) a.getInventory().setItem(i, unstable(helper, McSlimeItems.PINK_PLORT.get(), 64));   // full: nowhere to put extras
        b.getInventory().setItem(3, unstable(helper, McSlimeItems.TABBY_PLORT.get(), 9));
        for (int round = 0; round < 3; round++) {
            PrismaStabilizing.stabilize(level, a, 0F);
            PrismaStabilizing.stabilize(level, b, 0F);
        }
        int dropped = drops(helper, rel, 3.0D).stream().filter(e -> e.getItem().is(McSlimeItems.PRISMA_PLORT.get())).mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(prisma(a) + dropped == 36 * 64 && prisma(b) == 9, "got " + prisma(a) + " + " + dropped + " and " + prisma(b));
        for (ItemEntity e : drops(helper, rel, 3.0D)) e.discard();
        whenLive(helper, rel, () -> {
            for (Item it : new Item[]{McSlimeItems.PINK_PLORT.get(), McSlimeItems.TABBY_PLORT.get()}) {
                level.addFreshEntity(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, unstable(helper, it, 5), 0, 0, 0));
            }
        }, (t, done) -> {
            if (t != 20) return;
            int n = 0;
            for (ItemEntity e : drops(helper, rel, 3.0D)) {
                helper.assertTrue(e.getItem().is(McSlimeItems.PRISMA_PLORT.get()), "not converted: " + e.getItem());
                n += e.getItem().getCount();
            }
            helper.assertTrue(n == 10, "two drops of 5 gave " + n);
            done.run();
        });
    }
}
