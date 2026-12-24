package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.ranch.CoopSpace;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/** The player's chickens stay when the player is far away (the game removes other mobs over 128 blocks off); wild ones may go. */
final class ChickenPersistenceGameTests {
    private static final BlockPos AT = new BlockPos(4, 2, 4);

    private ChickenPersistenceGameTests() {}

    /** Every way a player gets a chicken into the world marks it as one that stays; what nature makes is left alone. */
    static void ranchChickensAreKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos abs = helper.absolutePos(AT);
        Vec3 at = Vec3.atBottomCenterOf(abs);
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "TestHenKeeper"));
        p.setPos(at);

        VacHotbar.tryInsert(p, "chicken:hen_hen", 1);
        p.getInventory().setSelectedSlot(VacHotbar.FIRST);
        kept(helper, "shot from the Vacpack", 1, () -> VacpackItem.shootFromVacpack(level, p));

        VacHotbar.tryInsert(p, "chicken:hen_hen", 1);
        kept(helper, "let out of the Vacpack", 1, () -> VacHotbar.release(level, at, p.getInventory().getItem(VacHotbar.FIRST)));

        var egg = McSlimeBlocks.GIANT_EGG.get().defaultBlockState();
        level.setBlock(abs, egg, 3);
        kept(helper, "hatched from a giant egg", 5, () -> egg.useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));

        var tangle = helper.spawn(McSlimeEntities.TANGLE_SLIME.get(), AT);
        tangle.setTangleBud(3);
        kept(helper, "picked off a Tangle", 1, () -> tangle.popTangleBud(level));
        tangle.discard();

        var coop = coop(at);
        kept(helper, "let out of the Elder Collector", 2, () -> CoopSpace.releaseElders(level, p, coop.withElderStored(2)));
        SRChickenEntity mother = spawn(level, SRChickenEntity.HEN_HEN, at), father = spawn(level, SRChickenEntity.ROOSTRO, at);
        int before = chickens(level, at).size();
        helper.assertTrue(CoopSpace.coopBreed(level, mother, coop), "the coop's hen should lay");
        List<SRChickenEntity> laid = chickens(level, at).stream().filter(c -> c != mother && c != father).toList();
        helper.assertTrue(before == 2 && laid.size() == 1 && laid.getFirst().isPersistenceRequired(), "laid in a coop: " + laid);
        laid.forEach(Entity::discard);

        // out of a coop the chick takes after the hen that laid it: these two are wild
        helper.assertFalse(mother.isPersistenceRequired() || father.isPersistenceRequired(), "a wild chicken must not be kept");
        helper.assertFalse(chick(helper, mother, at).isPersistenceRequired(), "a wild hen's chick must not be kept");
        mother.discard();
        VacHotbar.release(level, at, vacStack(p));
        SRChickenEntity own = chickens(level, at).stream().filter(SRChickenEntity::isHen).findFirst().orElseThrow();
        SRChickenEntity loaded = reload(level, own);
        own.discard();
        helper.assertTrue(chick(helper, loaded, at).isPersistenceRequired(), "the player's hen, saved and loaded, should lay a chick that is kept");
        father.discard();

        // a vanilla chicken is swapped for one of ours: one that was to stay still does
        var vanilla = EntityTypes.CHICKEN.create(level, EntitySpawnReason.COMMAND);
        vanilla.setPos(at);
        vanilla.setPersistenceRequired();
        level.addFreshEntity(vanilla);
        helper.runAfterDelay(3, () -> {
            var swapped = chickens(level, at);
            helper.assertTrue(swapped.size() == 1 && swapped.getFirst().isPersistenceRequired(), "a vanilla chicken that stays, swapped: " + swapped);
            swapped.getFirst().discard();
            helper.succeed();
        });
    }

    /**
     * The game's own check, with the nearest player far away. The chickens stand 20,000 blocks off and are never put into the
     * world, so no other test's player can be near them; a wild one is removed there, which shows the check does bite.
     */
    static void coopHenStaysFarFromPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "TestFarAway"));
        Vec3 here = Vec3.atBottomCenterOf(helper.absolutePos(AT)), far = here.add(20000, 0, 20000);
        p.setPos(here);
        level.addNewPlayer(p);
        var coop = coop(far);
        var zones = CorralZoneSavedData.get(level);
        zones.addZone(coop);
        boolean zoneThere = true;
        try {
            SRChickenEntity wild = make(level, SRChickenEntity.HEN_HEN, far.add(50, 0, 0));
            wild.checkDespawn();
            helper.assertTrue(wild.isRemoved(), "a wild hen this far from every player should be removed, or this test shows nothing");
            SRChickenEntity mother = spawn(level, SRChickenEntity.HEN_HEN, here), father = spawn(level, SRChickenEntity.ROOSTRO, here);
            SRChickenEntity wildChick = reload(level, chick(helper, mother, here));
            mother.discard();
            father.discard();
            wildChick.setPos(far.add(50, 0, 0));
            wildChick.checkDespawn();
            helper.assertTrue(wildChick.isRemoved(), "a wild hen's chick should be removed as before");

            // as an older save has it: in the coop, without the mark, and not ticked yet
            SRChickenEntity hen = reload(level, make(level, SRChickenEntity.HEN_HEN, far));
            helper.assertFalse(hen.isPersistenceRequired(), "it should start without the mark");
            hen.checkDespawn();
            helper.assertFalse(hen.isRemoved(), "the coop's hen was removed because the player is far away");
            helper.assertTrue(hen.isPersistenceRequired(), "once seen in a coop it should be kept for good");
            zones.removeZone(coop.id());
            zoneThere = false;
            hen.checkDespawn();
            helper.assertFalse(hen.isRemoved(), "the hen was removed after its coop was taken down");

            // staying does not save an unstable one from its time
            long now = level.getGameTime();
            hen.setUnstableUntil(now + 20L);
            helper.assertTrue(hen.checkUnstable(level, now) && !hen.isRemoved(), "an unstable hen went too early");
            helper.assertTrue(!hen.checkUnstable(level, now + 20L) && hen.isRemoved(), "an unstable hen should vanish when its time is up");
        } finally {
            if (zoneThere) zones.removeZone(coop.id());
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    /** Runs it, then checks that it made n chickens and that all of them stay; clears them away. */
    private static void kept(GameTestHelper helper, String what, int n, Runnable act) {
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(AT));
        act.run();
        List<SRChickenEntity> made = chickens(helper.getLevel(), at);
        helper.assertTrue(made.size() == n, what + ": expected " + n + " chickens, got " + made.size());
        helper.assertTrue(made.stream().allMatch(Mob::isPersistenceRequired), what + ": the game would remove it once the player is far away");
        made.forEach(Entity::discard);
    }

    private static SRChickenEntity chick(GameTestHelper helper, SRChickenEntity hen, Vec3 at) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(hen.tryAutoBreed(level), "the hen should lay");
        SRChickenEntity chick = chickens(level, at).stream().filter(SRChickenEntity::isBabyChickadoo).findFirst().orElseThrow();
        chick.discard();
        return chick;
    }

    private static net.minecraft.world.item.ItemStack vacStack(FakePlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) p.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
        VacHotbar.tryInsert(p, "chicken:hen_hen", 1);
        return p.getInventory().getItem(VacHotbar.FIRST);
    }

    private static CorralZoneSavedData.CorralZone coop(Vec3 at) {
        return CorralZoneSavedData.CorralZone.circle(at.x, at.z, 3.6, at.y, 1, false, false, false).withFlag(CorralZoneSavedData.CorralZone.COOP, true);
    }

    private static List<SRChickenEntity> chickens(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(SRChickenEntity.class, AABB.ofSize(at, 8, 8, 8));
    }

    private static SRChickenEntity make(ServerLevel level, String variant, Vec3 at) {
        SRChickenEntity c = McSlimeEntities.getChickenType(variant).create(level, EntitySpawnReason.NATURAL);
        c.setVariant(variant);
        c.setPos(at);
        return c;
    }

    private static SRChickenEntity spawn(ServerLevel level, String variant, Vec3 at) {
        SRChickenEntity c = make(level, variant, at);
        level.addFreshEntity(c);
        return c;
    }

    private static SRChickenEntity reload(ServerLevel level, SRChickenEntity c) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        c.saveWithoutId(out);
        SRChickenEntity back = make(level, c.getVariant(), c.position());
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        return back;
    }
}
