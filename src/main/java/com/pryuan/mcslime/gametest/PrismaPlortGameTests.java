package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.StabilizingGateBlock;
import com.pryuan.mcslime.block.UnstablePortalBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.mechanic.disruption.PrismaStabilizing;
import com.pryuan.mcslime.mechanic.disruption.UnstablePortals;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeDataComponents;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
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

    /**
     * Drops only move, and blocks only tick, where the chunk runs them, and a test keeps just the chunk of its own block going:
     * a spot three blocks on may be in the next one. Sets up once the spot's chunk runs, then steps every tick from 1 on.
     */
    private static void whenLive(GameTestHelper helper, BlockPos rel, Runnable setUp, BiConsumer<Integer, Runnable> step) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(rel);
        boolean forced = level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        Runnable done = () -> {
            if (forced) level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            helper.succeed();
        };
        int[] t = {-1};
        helper.onEachTick(() -> {
            if (t[0] < 0 && !level.isPositionEntityTicking(at)) return;
            if (++t[0] == 0) setUp.run(); else step.accept(t[0], done);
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
            p.setInvulnerableTime(0);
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
