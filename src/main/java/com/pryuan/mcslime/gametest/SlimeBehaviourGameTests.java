package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.SlimeAbilities;
import com.pryuan.mcslime.entity.slime.SlimeBehaviours;
import com.pryuan.mcslime.item.PlortDecay;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.ShotDelivery;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** The SR2 behaviours in SlimeBehaviours, each on a stone platform of its own high above the other tests; time is driven by hand. */
final class SlimeBehaviourGameTests {
    private static final int R = 12;

    private SlimeBehaviourGameTests() {}

    // ------------------------------------------------------------------ helpers

    /** An empty 25 x 25 platform; returns the block to stand in at its middle. */
    private static BlockPos arena(GameTestHelper helper, int row) { return arena(helper, row, true); }

    private static BlockPos arena(GameTestHelper helper, int row, boolean empty) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 180 + row * 7, 0));   // row 12 still fits below the top of the world
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, 5, R))) {
            level.setBlock(p, (p.getY() < c.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
        if (empty) clear(helper, c);
        return c;
    }

    private static void clear(GameTestHelper helper, BlockPos c) {
        helper.getLevel().getEntities((Entity) null, new AABB(c).inflate(R + 2, 4, R + 2)).forEach(Entity::discard);
    }

    /** Runs a test within one tick and takes everybody away again, mock players above all. */
    private static void in(GameTestHelper helper, int row, Consumer<BlockPos> test) {
        BlockPos c = arena(helper, row);
        if (!helper.getLevel().getBlockState(c.below()).is(Blocks.STONE)) { helper.fail("no platform at " + c); return; }
        try { test.accept(c); } finally { clear(helper, c); }
    }

    /** Makes it start its next dash, roll or pounce as soon as it can. */
    private static boolean startMove(BaseSlimeEntity s) {
        for (int i = 0; i < 100; i++) {
            s.behaviour.hurry();
            tick(s, 1);
            if (s.behaviour.moving()) return true;
        }
        return false;
    }

    private static BaseSlimeEntity slime(GameTestHelper helper, SlimeSpecies species, BlockPos at, double dx, double dz) {
        BaseSlimeEntity s = McSlimeEntities.getSlimeType(species).create(helper.getLevel(), EntitySpawnReason.EVENT);
        return put(helper, s, at, dx, dz);
    }

    private static LargoSlimeEntity largo(GameTestHelper helper, SlimeSpecies a, SlimeSpecies b, BlockPos at, double dx, double dz) {
        LargoSlimeEntity s = McSlimeEntities.LARGO_SLIME.get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        s.setSpecies(a);
        s.setSecondarySpecies(b);
        return put(helper, s, at, dx, dz);
    }

    private static <T extends Entity> T put(GameTestHelper helper, T e, BlockPos at, double dx, double dz) {
        e.setPos(at.getX() + 0.5D + dx, at.getY(), at.getZ() + 0.5D + dz);
        e.setOnGround(true);
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    private static void calm(BaseSlimeEntity s) {
        s.setHunger(0);
        s.setAgitation(0);
    }

    private static void tick(BaseSlimeEntity s, int ticks) {
        for (int i = 0; i < ticks && s.isAlive(); i++) {
            s.tickCount++;
            s.tick();
        }
    }

    private static double flatDistance(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    private static ItemEntity drop(GameTestHelper helper, Item item, BlockPos at, double dx, double dz) {
        ItemEntity it = new ItemEntity(helper.getLevel(), at.getX() + 0.5D + dx, at.getY(), at.getZ() + 0.5D + dz, new ItemStack(item));
        it.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(it);
        return it;
    }

    /** The same, but lying about like one a slime made or a rancher threw. */
    private static ItemEntity loose(GameTestHelper helper, Item item, BlockPos at, double dx, double dz) {
        ItemEntity it = drop(helper, item, at, dx, dz);
        PlortDecay.loose(it);
        return it;
    }

    /** Ticks until the item is gone, or -1 when it still lies there after {@code limit}. */
    private static int lasts(ItemEntity it, int limit) {
        for (int i = 1; i <= limit; i++) {
            it.tickCount++;
            it.getItem().getItem().onEntityItemUpdate(it.getItem(), it);
            if (!it.isAlive()) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ tests

    /** Boom: starved ones explode up to three times as often, water stops the count, the blast hurts, throws things and dazes the Boom. */
    static void boom(GameTestHelper helper) { in(helper, 0, c -> boom(helper, c)); }

    private static void boom(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity boom = slime(helper, SlimeSpecies.BOOM, c, 0, 0);
        boom.setHunger(100);
        int starved = SlimeBehaviours.boomDelay(boom);
        calm(boom);
        int fed = SlimeBehaviours.boomDelay(boom);
        if (starved * 3 != fed) { helper.fail("a fed Boom should take three times as long: " + starved + " / " + fed); return; }
        Player player = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 1.3D, 0);
        float full = player.getHealth();
        ItemEntity plort = drop(helper, McSlimeItems.PINK_PLORT.get(), c, -2, 0);
        BaseSlimeEntity companion = slime(helper, SlimeSpecies.BOOM, c, -10, -10);
        companion.setCompanionMode(true);

        boom.splashWithWater();
        for (int i = 0; i < SlimeBehaviours.WATER_PAUSE - 1; i++) { boom.tickCount++; SlimeAbilities.tick(boom, level); }
        if (boom.behaviour.boomFuse >= 0 || boom.behaviour.daze > 0) { helper.fail("water should hold the explosion back for 20 seconds"); return; }
        int waited = 0;
        while (boom.behaviour.daze <= 0 && waited < 900) { boom.tickCount++; SlimeAbilities.tick(boom, level); waited++; }
        if (waited < fed * 0.8 || waited > fed * 1.2) { helper.fail("a fed Boom exploded after " + waited + " ticks"); return; }
        if (player.getHealth() >= full || player.getHealth() < full - 2.0F) { helper.fail("the blast should cost up to a heart: " + full + " -> " + player.getHealth()); return; }
        if (plort.getDeltaMovement().y < 0.2D || plort.getDeltaMovement().x >= 0) { helper.fail("the blast should throw the plort away: " + plort.getDeltaMovement()); return; }
        Vec3 at = boom.position();
        tick(boom, SlimeBehaviours.BOOM_DAZE - 5);
        if (boom.behaviour.daze <= 0 || flatDistance(at, boom.position()) > 0.6D) { helper.fail("a Boom should sit dazed after its explosion"); return; }
        tick(boom, 10);
        if (boom.behaviour.daze > 0) { helper.fail("the daze should be over"); return; }
        // agitated: 0.6 of the time
        boom.setAgitation(80);
        boom.behaviour.boomFuse = 600;
        waited = 0;
        while (boom.behaviour.boomFuse > 1 && waited < 900) { boom.tickCount++; boom.setAgitation(80); SlimeAbilities.tick(boom, level); waited++; }
        if (waited < 330 || waited > 400) { helper.fail("an agitated Boom needed " + waited + " ticks for a fuse of 600"); return; }
        // a companion's blast neither hurts nor dazes it
        player.setPos(companion.getX() + 1, companion.getY(), companion.getZ());
        player.setHealth(full);
        companion.behaviour.boomFuse = 1;
        companion.tickCount++;
        SlimeAbilities.tick(companion, level);
        if (companion.behaviour.daze > 0 || player.getHealth() < full) { helper.fail("a companion Boom should be harmless"); return; }
        // Largos explode too
        LargoSlimeEntity largo = largo(helper, SlimeSpecies.PINK, SlimeSpecies.BOOM, c, 9, 9);
        largo.behaviour.boomFuse = 1;
        SlimeAbilities.tick(largo, level);
        if (largo.behaviour.daze <= 0) { helper.fail("a Boom Largo should explode as well"); return; }
        helper.succeed();
    }

    /** Rock: revs up on the spot, then rolls in a straight line; a wall or a splash ends it, whoever it hits is hurt and knocked aside. */
    static void rock(GameTestHelper helper) { in(helper, 1, c -> rock(helper, c)); }

    private static void rock(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity rock = slime(helper, SlimeSpecies.ROCK, c, 0, 0);
        calm(rock);
        tick(rock, 5);
        if (!startMove(rock) || !rock.behaviour.windingUp()) { helper.fail("the Rock should rev up for a roll"); return; }
        Vec3 from = rock.position(), dir = rock.behaviour.heading();
        tick(rock, SlimeBehaviours.REV_TICKS - 3);
        if (flatDistance(from, rock.position()) > 0.3D) { helper.fail("it should spin on the spot first, moved " + flatDistance(from, rock.position())); return; }
        Player player = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), BlockPos.containing(from), dir.x * 4, dir.z * 4);
        float full = player.getHealth();
        int t = 0;
        while (rock.behaviour.moving() && t < 80) { tick(rock, 1); t++; }
        Vec3 way = rock.position().subtract(from);
        double far = flatDistance(from, rock.position());
        double off = Math.abs(way.x * dir.z - way.z * dir.x);
        if (far < 6.0D || off > 1.2D) { helper.fail("it should roll 6+ blocks in a straight line: " + far + " blocks, " + off + " aside, in " + t + " ticks"); return; }
        if (player.getHealth() > full - 1.5F || player.getHealth() < full - 3.5F) { helper.fail("being rolled over should cost about a heart: " + player.getHealth()); return; }
        player.discard();
        // a slime in its way is knocked aside once, not thrown over a corral wall (2 blocks)
        for (int round = 0; round < 5; round++) {
            rock.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
            rock.setDeltaMovement(Vec3.ZERO);
            if (!startMove(rock)) { helper.fail("the Rock should roll again"); return; }
            Vec3 d = rock.behaviour.heading();
            BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, d.x * 3, d.z * 3);
            calm(pink);
            Vec3 spot = pink.position();
            double high = 0;
            boolean hit = false, held = true;
            for (int i = 0; i < 80; i++) {
                if (held) {   // it stays in the way: by its own hops it had often left before the Rock came
                    pink.setPos(spot.x, spot.y, spot.z);
                    pink.setDeltaMovement(Vec3.ZERO);
                    held = pink.distanceTo(rock) >= 1.6F;
                    if (!held && round > 2) pink.setDeltaMovement(0, 0.43D, 0);   // just hopping up when it is hit
                }
                double up = pink.getDeltaMovement().y, along = pink.getDeltaMovement().dot(d);
                tick(rock, 1);
                hit |= pink.getDeltaMovement().dot(d) > along + 0.3D;
                if (pink.getDeltaMovement().y > Math.max(up, 0.22D) + 0.01D) { helper.fail("the roll threw a hopping slime up: " + up + " to " + pink.getDeltaMovement().y); return; }
                tick(pink, 1);
                high = Math.max(high, pink.getY() - c.getY());
            }
            pink.discard();
            if (!hit || high > 1.8D) { helper.fail("the Pink slime in its way should be nudged, it went up " + high + " blocks, moved: " + hit); return; }
        }
        // walls all round, three blocks away
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 2, 3))) {
            if (Math.abs(p.getX() - c.getX()) == 3 || Math.abs(p.getZ() - c.getZ()) == 3) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        rock.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
        rock.setDeltaMovement(Vec3.ZERO);
        if (!startMove(rock)) { helper.fail("the Rock should roll again"); return; }
        t = 0;
        while (rock.behaviour.moving() && t < 80) { tick(rock, 1); t++; }
        if (t > SlimeBehaviours.REV_TICKS + 20) { helper.fail("a wall should stop the roll, it went on for " + t + " ticks"); return; }
        // a splash stops it as well
        rock.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
        boolean before = startMove(rock);
        rock.splashWithWater();
        if (!before || rock.behaviour.moving()) { helper.fail("water should stop the roll"); return; }
        // standing against it pricks, but not when it is a companion
        rock.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
        Player near = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 0.4D, 0);
        for (int i = 0; i < 10; i++) { rock.tickCount++; SlimeAbilities.tick(rock, level); }
        if (near.getHealth() >= full) { helper.fail("its spikes should prick"); return; }
        near.discard();
        Player friend = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 0.4D, 0);
        rock.setCompanionMode(true);
        for (int i = 0; i < 10; i++) { rock.tickCount++; SlimeAbilities.tick(rock, level); }
        if (friend.getHealth() < full) { helper.fail("a companion Rock should not prick"); return; }
        helper.succeed();
    }

    /** Cotton: wiggles, then dashes off in quick low hops along one line, and stops at the edge of a drop. */
    static void cotton(GameTestHelper helper) { in(helper, 2, c -> cotton(helper, c)); }

    private static void cotton(GameTestHelper helper, BlockPos c) {
        BaseSlimeEntity cotton = slime(helper, SlimeSpecies.COTTON, c, 0, 0);
        calm(cotton);
        tick(cotton, 5);
        double best = 0;
        for (int round = 0; round < 6; round++) {
            cotton.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
            cotton.setDeltaMovement(Vec3.ZERO);
            calm(cotton);
            if (!startMove(cotton)) { helper.fail("the Cotton never got ready to dash"); return; }
            Vec3 from = cotton.position(), dir = cotton.behaviour.heading();
            tick(cotton, SlimeBehaviours.WIND_UP - 2);
            if (flatDistance(from, cotton.position()) > 0.4D) { helper.fail("it should wiggle on the spot first"); return; }
            int t = 0;
            while (cotton.behaviour.moving() && t < 100) { tick(cotton, 1); t++; }
            Vec3 way = cotton.position().subtract(from);
            double far = Math.hypot(way.x, way.z), off = Math.abs(way.x * dir.z - way.z * dir.x);
            if (cotton.getY() < c.getY() - 0.5D) { helper.fail("it dashed off the edge"); return; }
            if (off > 1.0D || way.x * dir.x + way.z * dir.z < 3) { helper.fail("not one straight line: " + way + " for " + dir); return; }
            best = Math.max(best, far);
        }
        if (best < 8.0D) { helper.fail("the longest of six dashes was only " + best + " blocks"); return; }
        // Alone, it waits 200 to 400 ticks between two dashes (half that when agitated), a dash takes up to 78 and it may miss its cue
        // a few times, 40 ticks each: 80 on average is plenty. In 6000 ticks that is 10 to 30 dashes, agitated 16 to 60.
        int calmly = dashes(cotton, c, 0), upset = dashes(cotton, c, 80);
        com.pryuan.mcslime.McSlimeMod.LOGGER.info("[slime behaviours] a Cotton alone, 5 minutes: {} dashes calm, {} agitated", calmly, upset);
        if (calmly < 6000 / (400 + 78 + 80) || calmly > 6000 / 200) { helper.fail("calm, it dashed " + calmly + " times in 5 minutes"); return; }
        if (upset < 6000 / (200 + 78 + 80) || upset > 6000 / 100) { helper.fail("agitated, it dashed " + upset + " times in 5 minutes"); return; }
        helper.succeed();
    }

    private static int dashes(BaseSlimeEntity s, BlockPos c, int agitation) {
        int n = 0;
        for (int i = 0; i < 6000; i++) {
            s.setHunger(0);
            s.setAgitation(agitation);
            boolean was = s.behaviour.moving();
            tick(s, 1);
            if (s.behaviour.moving() && !was) n++;
            if (!s.behaviour.moving() && Math.max(Math.abs(s.getX() - c.getX()), Math.abs(s.getZ() - c.getZ())) > R - 3) s.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
        }
        return n;
    }

    /** Hunter: invisible while it wiggles, then a harmless leap onto its target. */
    static void pounce(GameTestHelper helper) { in(helper, 3, c -> pounce(helper, c)); }

    private static void pounce(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        for (SlimeSpecies species : List.of(SlimeSpecies.HUNTER, SlimeSpecies.RINGTAIL, SlimeSpecies.COTTON)) {
            for (double far = 2; far <= 5; far += 1.5D) {   // POUNCE_RANGE
                BaseSlimeEntity s = slime(helper, species, c, -4, 0);
                calm(s);
                BaseSlimeEntity prey = slime(helper, SlimeSpecies.PINK, c, -4 + far, 0);
                float health = prey.getHealth();
                SlimeBehaviours.pounce(s, level, prey);
                if (species == SlimeSpecies.HUNTER && !s.hasEffect(MobEffects.INVISIBILITY)) { helper.fail("a Hunter should vanish while it wiggles"); return; }
                double nearest = 99;
                for (int i = 0; i < SlimeBehaviours.WIND_UP + SlimeBehaviours.POUNCE_TICKS; i++) {
                    s.tickCount++;
                    s.travel(Vec3.ZERO);   // movement without the wandering goals
                    SlimeBehaviours.tick(s, level);
                    nearest = Math.min(nearest, flatDistance(s.position(), prey.position()));
                }
                if (nearest > 1.3D) { helper.fail(species + " pouncing at " + far + " blocks only came within " + nearest); return; }
                if (s.behaviour.moving()) { helper.fail(species + " is still pouncing"); return; }
                if (prey.getHealth() < health) { helper.fail("a pounce should not hurt"); return; }
                s.discard();
                prey.discard();
            }
        }
        helper.succeed();
    }

    /** Angler: the flash dazes slimes, other Anglers too, and hens; once dazed they are safe from flashes for a while. */
    static void flash(GameTestHelper helper) { in(helper, 4, c -> flash(helper, c)); }

    private static void flash(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity angler = slime(helper, SlimeSpecies.ANGLER, c, 0, 0);
        BaseSlimeEntity other = slime(helper, SlimeSpecies.ANGLER, c, 2, 2);
        BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, -3, 0);
        BaseSlimeEntity far = slime(helper, SlimeSpecies.PINK, c, 9, 0);
        SRChickenEntity hen = put(helper, McSlimeEntities.HEN_HEN.get().create(level, EntitySpawnReason.EVENT), c, 0, 3);
        for (BaseSlimeEntity s : List.of(angler, other, pink, far)) calm(s);
        SlimeBehaviours.anglerFlash(angler, level);
        if (angler.behaviour.daze > 0) { helper.fail("it should not stun itself"); return; }
        if (other.behaviour.daze <= 0 || pink.behaviour.daze <= 0) { helper.fail("slimes close by, Anglers too, should be stunned"); return; }
        if (far.behaviour.daze > 0) { helper.fail("a slime 9 blocks away should not be stunned"); return; }
        if (!hen.hasEffect(MobEffects.SLOWNESS)) { helper.fail("hens should be stunned"); return; }
        Vec3 at = pink.position();
        tick(pink, SlimeBehaviours.FLASH_DAZE - 2);
        if (flatDistance(at, pink.position()) > 0.05D) { helper.fail("a dazed slime should stay put"); return; }
        SlimeBehaviours.anglerFlash(angler, level);
        tick(pink, 4);
        if (pink.behaviour.daze > 0) { helper.fail("a second flash right after should not stun it again"); return; }
        // it flashes by itself now and then
        angler.behaviour.flashIn = 2;
        pink.behaviour.flashRest = 0;
        for (int i = 0; i < 3; i++) { angler.tickCount++; SlimeAbilities.tick(angler, level); }
        if (pink.behaviour.daze <= 0) { helper.fail("the Angler should flash by itself"); return; }
        helper.succeed();
    }

    /** Flutter: nectar gives it an aura that calms its neighbours. Ringtail: eats on when full, but makes no plorts of it. */
    static void eating(GameTestHelper helper) { in(helper, 5, c -> eating(helper, c)); }

    private static void eating(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity flutter = slime(helper, SlimeSpecies.FLUTTER, c, 0, 0);
        BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, 3, 0);
        pink.setAgitation(60);
        flutter.setHunger(80);
        if (!flutter.feedItem(new ItemStack(McSlimeItems.MOONDEW_NECTAR.get()), null)) { helper.fail("a Flutter should eat nectar"); return; }
        if (flutter.behaviour.aura != SlimeBehaviours.NECTAR_AURA) { helper.fail("nectar should give it its aura"); return; }
        for (int i = 0; i < 400; i++) { flutter.tickCount++; SlimeAbilities.tick(flutter, level); }
        if (pink.getAgitation() > 25) { helper.fail("the aura should have calmed the Pink slime, it is at " + pink.getAgitation()); return; }

        BlockPos corner = c.offset(-9, 0, -9);
        BaseSlimeEntity ring = slime(helper, SlimeSpecies.RINGTAIL, corner, 0, 0);
        BaseSlimeEntity full = slime(helper, SlimeSpecies.PINK, corner, 0, 4);
        ItemStack fruit = new ItemStack(McSlimeItems.POGOFRUIT.get());
        ring.setHunger(0);
        full.setHunger(0);
        if (full.feedItem(fruit, null)) { helper.fail("a full Pink slime should refuse"); return; }
        AABB around = ring.getBoundingBox().inflate(3);
        for (int i = 0; i < 3; i++) if (!ring.feedItem(fruit, null)) { helper.fail("a full Ringtail should eat on"); return; }
        ring.spitPendingPlorts();
        if (!level.getEntitiesOfClass(ItemEntity.class, around).isEmpty()) { helper.fail("a full Ringtail should make no plorts"); return; }
        ring.setHunger(10);   // still full: such a snack must not put off the next real meal, or it would never make a plort again
        if (!ring.isFull() || !ring.feedItem(fruit, null) || ring.getHunger() != 10) { helper.fail("a snack should not change a full Ringtail's hunger: " + ring.getHunger()); return; }
        ring.setHunger(90);
        ring.feedItem(fruit, null);
        ring.spitPendingPlorts();
        if (level.getEntitiesOfClass(ItemEntity.class, around).isEmpty()) { helper.fail("a hungry Ringtail should make plorts"); return; }

        // Hunter: notices food from twice as far
        BaseSlimeEntity hunter = slime(helper, SlimeSpecies.HUNTER, c, 9, 9);
        if (SlimeBehaviours.foodRange(hunter, 6) != 12 || SlimeBehaviours.foodRange(full, 6) != 6) { helper.fail("a Hunter should notice food from further away"); return; }
        helper.succeed();
    }

    /** Batty: hungry twice as fast in the dark. */
    static void batty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = arena(helper, 6), hut = hut(c);
        for (BlockPos p : BlockPos.betweenClosed(hut.offset(-2, 0, -2), hut.offset(2, 4, 2))) {
            boolean shell = Math.abs(p.getX() - hut.getX()) == 2 || Math.abs(p.getZ() - hut.getZ()) == 2 || p.getY() == c.getY() + 4;
            if (shell) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        }
        battyInTheDark(helper, c, 100);
    }

    /** The middle of the hut, all of which stands in the test's own chunk: that one is sure to stay loaded. */
    private static BlockPos hut(BlockPos c) {
        return c.offset(Math.clamp(c.getX() & 15, 2, 13) - (c.getX() & 15), 0, Math.clamp(c.getZ() & 15, 2, 13) - (c.getZ() & 15));
    }

    private static void battyInTheDark(GameTestHelper helper, BlockPos c, int tries) {
        ServerLevel level = helper.getLevel();
        BlockPos hut = hut(c);
        helper.runAfterDelay(10, () -> {
            if (tries > 1 && level.getMaxLocalRawBrightness(hut) >= 8) {   // the light has not settled yet: have it looked at again
                for (BlockPos p : BlockPos.betweenClosed(hut.offset(-2, 0, -2), hut.offset(2, 4, 2))) level.getChunkSource().getLightEngine().checkBlock(p.immutable());
                battyInTheDark(helper, c, tries - 1);
                return;
            }
            int light = level.getMaxLocalRawBrightness(hut);
            if (light >= 8) { helper.fail("the hut never got dark, nothing was tested: light " + light + ", sees the sky " + level.canSeeSky(hut)
                    + ", roof " + level.getBlockState(hut.above(4)) + ", chunk loaded " + level.hasChunkAt(hut)); return; }
            com.pryuan.mcslime.McSlimeMod.LOGGER.info("[slime behaviours] the hut was dark after {} looks", 101 - tries);
            BaseSlimeEntity inside = slime(helper, SlimeSpecies.BATTY, hut, 0, 0);
            BaseSlimeEntity outside = slime(helper, SlimeSpecies.BATTY, hut, (hut.getX() & 15) < 8 ? 5 : -5, 0);
            BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, hut, 0, 0);
            int in = 0, out = 0, other = 0;
            for (int i = 0; i < 40; i++) {
                inside.tickCount++; outside.tickCount++; pink.tickCount++;
                in = SlimeBehaviours.hungerPace(inside, level);
                out = SlimeBehaviours.hungerPace(outside, level);
                other = SlimeBehaviours.hungerPace(pink, level);
            }
            boolean night = level.isDarkOutside();
            for (Entity e : List.of(inside, outside, pink)) e.discard();
            if (in != 2 || other != 1) helper.fail("in the dark (light " + level.getMaxLocalRawBrightness(hut) + "): Batty " + in + ", Pink " + other);
            else if (out != (night ? 2 : 1)) helper.fail("in the open " + (night ? "at night" : "by day") + ": " + out);
            else helper.succeed();
        });
    }

    /** Saber: its roar sends other slimes hopping, and on a leap at a hen it kicks off a wall. */
    static void saber(GameTestHelper helper) { in(helper, 7, c -> saber(helper, c)); }

    private static void saber(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity saber = slime(helper, SlimeSpecies.SABER, c, 0, 0);
        BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, 3, 0);
        BaseSlimeEntity kin = slime(helper, SlimeSpecies.SABER, c, -3, 0);
        SlimeBehaviours.roar(saber, level);
        if (pink.getDeltaMovement().x < 0.2D || pink.getDeltaMovement().y < 0.2D) { helper.fail("the roar should make it hop away: " + pink.getDeltaMovement()); return; }
        if (kin.getDeltaMovement().horizontalDistance() > 0.05D) { helper.fail("other Sabers should not care"); return; }
        pink.discard();
        kin.discard();
        // a wall three high between it and the hen
        for (BlockPos p : BlockPos.betweenClosed(c.offset(2, 0, -4), c.offset(2, 3, 4))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        SRChickenEntity hen = put(helper, McSlimeEntities.HEN_HEN.get().create(level, EntitySpawnReason.EVENT), c, 5, 0);
        SlimeBehaviours.saberLeap(saber, hen);
        double top = 0;
        boolean kicked = false;
        for (int i = 0; i < 40; i++) {
            saber.tickCount++;
            saber.travel(Vec3.ZERO);
            int kicks = saber.behaviour.wallKicks;
            SlimeBehaviours.tick(saber, level);
            kicked |= kicks > saber.behaviour.wallKicks && !saber.onGround();
            top = Math.max(top, saber.getY() - c.getY());
        }
        if (!kicked) { helper.fail("it should kick off the wall, it reached " + top); return; }
        if (top > 1.9D) { helper.fail("it should stay under a basic two-block wall, it reached " + top); return; }
        helper.succeed();
    }

    // ---- Each of these six failed before the behaviours were made safe, unless its comment says otherwise. They count every case and report them all.

    /** Lets it move by its own behaviours only (no wandering goals). */
    private static void drive(GameTestHelper helper, BaseSlimeEntity s, int ticks) {
        for (int i = 0; i < ticks; i++) {
            s.tickCount++;
            s.travel(Vec3.ZERO);
            SlimeBehaviours.tick(s, helper.getLevel());
        }
    }

    private static boolean fell(BaseSlimeEntity s, BlockPos c) { return s.getY() < c.getY() - 0.5D; }

    /** A pen of 9 x 9 with stone walls two blocks high, like a basic corral. */
    private static void pen(GameTestHelper helper, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, 0, -5), c.offset(5, 1, 5))) {
            if (Math.abs(p.getX() - c.getX()) == 5 || Math.abs(p.getZ() - c.getZ()) == 5) helper.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
    }

    private static boolean escaped(BaseSlimeEntity s, BlockPos c) {
        return Math.abs(s.getX() - c.getX() - 0.5D) > 5.0D || Math.abs(s.getZ() - c.getZ() - 0.5D) > 5.0D;
    }

    private static BaseSlimeEntity make(GameTestHelper helper, SlimeSpecies species, boolean large, BlockPos c, double dx, double dz) {
        return large ? largo(helper, SlimeSpecies.PINK, species, c, dx, dz) : slime(helper, species, c, dx, dz);
    }

    private static void report(GameTestHelper helper, List<String> bad) {
        if (bad.isEmpty()) helper.succeed();
        else helper.fail(bad.size() + " bad: " + String.join("; ", bad));
    }

    /** Corral walls are no blocks: whatever dashes, rolls, leaps or is knocked aside next to a corner stays on its side of them all the same. */
    static void rollCorral(GameTestHelper helper) {
        var corrals = CorralZoneSavedData.get(helper.getLevel());
        List<String> mine = new ArrayList<>();
        try {
            in(helper, 12, c -> {
                // three side by side, theirs in the middle: the wall of one neighbour is looked at before their own, that of the other one after it
                for (var zone : List.of(square(c, 3.5D, -3.5D, 10.5D, 3.5D), square(c, -3.5D, -3.5D, 3.5D, 3.5D), square(c, -10.5D, -3.5D, -3.5D, 3.5D))) {
                    corrals.addZone(zone);
                    mine.add(zone.id());
                }
                List<String> bad = new ArrayList<>();
                rollCorral(helper, c, bad);
                leapCorral(helper, c, bad);
                othersCorral(helper, c, bad);
                outsideCorral(helper, c, bad);
                leaveCorral(helper, c, bad);
                report(helper, bad);
            });
        } finally { mine.forEach(corrals::removeZone); }
    }

    private static boolean penned(BlockPos c, Entity e) { return Math.abs(e.getX() - c.getX() - 0.5D) <= 3.5D && Math.abs(e.getZ() - c.getZ() - 0.5D) <= 3.5D; }

    /** Two numbers, both should be 0: ticks somebody stood outside, and how many were still there at the end. */
    private static void tally(List<String> bad, String who, int moves, int least, int out, int gone) {
        org.slf4j.LoggerFactory.getLogger("corral-corners").info("[corners] {}: {} moves, {} ticks outside, {} got away", who, moves, out, gone);
        if (out + gone > 0) bad.add(who + ": " + out + " ticks outside the corral and " + gone + " got away in " + moves + " moves");
        if (moves < least) bad.add(who + " hardly moved: " + moves);
    }

    /** Herds of four with everything they do of their own accord; each starts from next to another corner every 6 seconds. */
    private static void rollCorral(GameTestHelper helper, BlockPos c, List<String> bad) {
        for (String kind : List.of("Rock", "Rock and Pink", "Pink Rock Largo")) {
            List<BaseSlimeEntity> herd = new ArrayList<>();
            for (int i = 0; i < 4; i++) herd.add(make(helper, kind.equals("Rock and Pink") && i > 1 ? SlimeSpecies.PINK : SlimeSpecies.ROCK, kind.endsWith("Largo"), c, i % 2 * 3 - 1.5D, i / 2 * 3 - 1.5D));
            herd.forEach(s -> s.tickCount = 20);   // a corral lets everything through for its first 20 ticks: that is for slimes shot in with the Vacpack
            int rolls = 0, out = 0, gone = 0, longest = 0;
            int[] atWall = new int[4];
            boolean[] was = new boolean[4];
            for (int t = 0; t < 2400; t++) {
                for (int i = 0; i < 4; i++) {
                    BaseSlimeEntity s = herd.get(i);
                    if (t % 100 == 0) calm(s);
                    boolean away = t % 120 == i * 30 && !penned(c, s);
                    if (away) gone++;
                    if (away || !s.behaviour.moving() && t % 120 == i * 30) {
                        int corner = t / 120 + i;
                        s.setPos(c.getX() + 0.5D + (corner % 2 * 2 - 1) * 2.0D, c.getY(), c.getZ() + 0.5D + (corner / 2 % 2 * 2 - 1) * 2.0D);
                        s.setDeltaMovement(Vec3.ZERO);
                    }
                    if (!s.behaviour.moving() && t % 10 == 0) s.behaviour.hurry();
                    tick(s, 1);
                    if (s.behaviour.moving() && !was[i]) rolls++;
                    was[i] = s.behaviour.moving();
                    // the wall holds it one hair further away than its own radius; a roll into the wall is gone a tick later (one along it goes on)
                    double x = s.getX() - c.getX() - 0.5D, z = s.getZ() - c.getZ() - 0.5D, edge = 3.5D - Math.max(0.35D, s.getBbWidth() * 0.5D) - 0.025D;
                    Vec3 way = s.behaviour.heading().scale(SlimeBehaviours.ROLL_SPEED);
                    boolean into = Math.abs(x) > edge && way.x * Math.signum(x) > 0.025D || Math.abs(z) > edge && way.z * Math.signum(z) > 0.025D;
                    atWall[i] = s.behaviour.moving() && !s.behaviour.windingUp() && into ? atWall[i] + 1 : 0;
                    longest = Math.max(longest, atWall[i]);
                    if (!penned(c, s)) out++;
                }
            }
            tally(bad, kind, rolls, 60, out, gone);
            if (longest > 2) bad.add(kind + " went on rolling against the wall for " + longest + " ticks");
            herd.forEach(Entity::discard);
        }
    }

    /** A Tarr stays in as well, and only what the Vacpack shoots gets in: for its first 20 ticks. */
    private static void othersCorral(GameTestHelper helper, BlockPos c, List<String> bad) {
        int out = 0, gone = 0;
        for (int k = 0; k < 16; k++) {
            int sx = k % 2 * 2 - 1, sz = k / 2 % 2 * 2 - 1;
            var tarr = put(helper, McSlimeEntities.TARR_SLIME.get().create(helper.getLevel(), EntitySpawnReason.EVENT), c, sx * (2.8D - k / 4 * 0.4D), sz * (2.8D - k / 4 * 0.4D));
            tarr.tickCount = 20;
            for (int t = 0; t < 60; t++) {
                tarr.tickCount++;
                tarr.setDeltaMovement(sx * 0.35D, tarr.getDeltaMovement().y, sz * 0.35D);
                tarr.travel(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(tarr, tarr.tickCount < 20);
                if (!penned(c, tarr)) out++;
            }
            if (!penned(c, tarr)) gone++;
            tarr.discard();
        }
        tally(bad, "Tarr", 16, 16, out, gone);
        for (int side = -1; side <= 1; side += 2) {   // squeezed through a shared wall by a crowd: the neighbour does not keep it
            BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, side * 3.0D, 0);
            pink.tickCount = 20;
            CorralZoneSavedData.enforceForMob(pink, false);
            pink.setPos(pink.getX() + side * 0.7D, pink.getY(), pink.getZ());
            CorralZoneSavedData.enforceForMob(pink, false);
            if (!penned(c, pink)) bad.add("a Pink squeezed through a shared wall was not put back");
            pink.discard();
        }
        for (boolean shot : new boolean[]{true, false}) for (int side = -1; side <= 1; side += 2) {
            BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, 0, side * 5.0D);
            pink.tickCount = shot ? 0 : 20;
            for (int t = 0; t < 12; t++) {
                pink.tickCount++;
                pink.setDeltaMovement(0, 0, side * -0.4D);
                pink.travel(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(pink, pink.tickCount < 20);
            }
            if (penned(c, pink) != shot) bad.add(shot ? "a Pink shot at the corral did not get in" : "a Pink walked into the corral through its wall");
            pink.discard();
        }
    }

    /** What may leave still does, and is not fetched back: over the wall, in the hands of a Vacpack, teleported. And a slow walk is no slower at the wall. */
    private static void leaveCorral(GameTestHelper helper, BlockPos c, List<String> bad) {
        for (String how : List.of("jumped over the wall", "carried by the Vacpack", "teleported", "squeezed")) for (int side = -1; side <= 1; side += 2) for (boolean large : new boolean[]{false, true}) {
            BaseSlimeEntity s = make(helper, SlimeSpecies.PINK, large, c, side * 0.5D, 0);
            s.tickCount = 20;
            tick(s, 1);
            s.setPos(c.getX() + 0.5D + side * 0.5D, c.getY(), c.getZ() + 0.5D);
            CorralZoneSavedData.enforceForMob(s, false);
            for (int t = 0; t < 40; t++) {
                if (how.startsWith("jumped") && t < 12) {   // up, then across
                    s.setPos(s.getX() + (t < 4 ? 0 : side * 0.6D), c.getY() + Math.min(t + 1, 4) * 0.6D, s.getZ());
                    s.setDeltaMovement(t < 4 ? 0 : side * 0.6D, 0, 0);
                } else if (how.startsWith("carried") && t < 15) {
                    s.onVacuumPulled();
                    s.setPos(c.getX() + 0.5D + side * (0.5D + t * 0.35D), c.getY() + 0.5D, s.getZ());
                    s.setDeltaMovement(Vec3.ZERO);
                } else if (how.startsWith("teleported") && t == 5) s.setPos(c.getX() + 0.5D + side * 6.5D, c.getY(), s.getZ());
                else if (how.startsWith("squeezed") && t == 5) s.setPos(c.getX() + 0.5D + side * 3.3D, c.getY(), s.getZ());
                else if (how.startsWith("squeezed") && t == 6) s.setPos(c.getX() + 0.5D + side * 3.7D, c.getY(), s.getZ());
                else if (t >= 15) s.setDeltaMovement(0, s.getDeltaMovement().y, 0);
                s.tickCount++;
                s.travel(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(s, false);
            }
            if (penned(c, s) != how.startsWith("squeezed")) bad.add("a " + (large ? "Largo" : "Pink") + " that was " + how + (penned(c, s) ? " is back in its old corral" : " was not put back"));
            s.discard();
        }
        for (int side = -1; side <= 1; side += 2) for (boolean large : new boolean[]{false, true}) {
            String who = large ? "Largo" : "Pink";
            BaseSlimeEntity shot = make(helper, SlimeSpecies.PINK, large, c, side * 1.5D, 0);   // sucked up and shot into the next corral: that is a new one
            shot.tickCount = 0;
            BaseSlimeEntity pushed = make(helper, SlimeSpecies.PINK, large, c, side * 1.5D, 1.0D);
            pushed.tickCount = 20;
            tick(pushed, 1);
            for (int t = 0; t < 80; t++) {
                if (t < 12) shot.setDeltaMovement(side * 0.5D, 0, 0);
                pushed.push(side * 0.1D, 0, 0);   // a rancher walks against it all the time
                for (BaseSlimeEntity s : List.of(shot, pushed)) {
                    s.tickCount++;
                    s.travel(Vec3.ZERO);
                    CorralZoneSavedData.enforceForMob(s, s.tickCount < 20);
                }
                if (!penned(c, pushed)) { bad.add("a " + who + " was pushed through the wall"); break; }
            }
            if (penned(c, shot)) bad.add("a " + who + " shot into the next corral is back in the old one");
            shot.discard();
            pushed.discard();
            // along the wall at about the speed from which on a step is looked at beforehand
            BaseSlimeEntity walker = make(helper, SlimeSpecies.PINK, large, c, side * 1.5D, -2.0D);
            walker.tickCount = 20;
            tick(walker, 1);
            walker.setPos(c.getX() + 0.5D + side * 1.5D, c.getY(), c.getZ() - 1.5D);
            double jump = 0, back = 0;
            Vec3 last = null;
            for (int t = 0; t < 40 && walker.getZ() < c.getZ() + 2.0D; t++) {
                double speed = 0.2D + (t % 3 - 1) * 0.02D;
                walker.setDeltaMovement(side * speed * 0.8D, walker.getDeltaMovement().y, speed * 0.6D);
                walker.tickCount++;
                walker.travel(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(walker, false);
                if (last != null) {
                    jump = Math.max(jump, Math.abs(walker.getX() - last.x));
                    back = Math.max(back, last.z - walker.getZ());
                }
                if (Math.abs(walker.getX() - c.getX() - 0.5D) > 3.5D - walker.getBbWidth() * 0.5D - 0.03D) last = walker.position();
            }
            if (last == null || jump > 0.03D || back > 0) bad.add("a " + who + " walking along the wall jumps " + jump + " to and from it, " + back + " backwards");
            walker.discard();
        }
        for (double speed : new double[]{0.05D, 0.15D}) {
            BaseSlimeEntity s = make(helper, SlimeSpecies.PINK, false, c, 0, 0);
            s.tickCount = 20;
            tick(s, 1);
            s.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
            double z = s.getZ(), room = 3.5D - s.getBbWidth() * 0.5D;
            int t = 0;
            for (; t < 200 && s.getZ() - z < room - 0.05D; t++) {
                s.setDeltaMovement(0, s.getDeltaMovement().y, speed);
                s.tickCount++;
                s.travel(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(s, false);
            }
            if (t > room / speed + 3) bad.add("a slow walk of " + speed + " to the wall took " + t + " ticks instead of " + (int) (room / speed));
            s.discard();
        }
    }

    /** Longest run of ticks in which somebody went to and fro: every step back against the one before. */
    private static final class Shake {
        private Vec3 at, step = Vec3.ZERO;
        private int run;
        int longest;

        void see(Entity e) {
            Vec3 now = e.position();
            if (at != null) {
                Vec3 d = new Vec3(now.x - at.x, 0, now.z - at.z);
                run = d.length() > 0.01D && step.length() > 0.01D && d.dot(step) < 0 ? run + 1 : 0;
                longest = Math.max(longest, run);
                step = d;
            }
            at = now;
        }
    }

    /** From outside (wild ones, or just put down) they leap or roll at the wall: they bounce off it once, and do not tremble there. */
    private static void outsideCorral(GameTestHelper helper, BlockPos c, List<String> bad) {
        ServerLevel level = helper.getLevel();
        for (String kind : List.of("Rock roll", "Cotton dash", "Cotton pounce", "Ringtail pounce", "Hunter pounce", "Saber leap")) for (boolean large : new boolean[]{false, true}) {
            int moves = 0, in = 0, shaking = 0;
            for (int k = 0; k < 24; k++) {
                int side = k % 2 * 2 - 1;
                BaseSlimeEntity s = make(helper, SlimeSpecies.byId(kind.substring(0, kind.indexOf(' '))), large, c, 0, 0);
                double x = k / 2 % 3 * 1.6D - 1.6D, z = side * (3.5D + Math.max(0.35D, s.getBbWidth() * 0.5D) + 0.03D + k / 6 * 0.6D);
                s.setPos(c.getX() + 0.5D + x, c.getY(), c.getZ() + 0.5D + z);
                s.tickCount = 20;
                BaseSlimeEntity prey = null;
                if (!kind.endsWith("roll") && !kind.endsWith("dash")) {
                    prey = slime(helper, SlimeSpecies.PINK, c, -x / 2, side * 1.5D);
                    prey.setNoAi(true);
                }
                if (kind.startsWith("Saber")) SlimeBehaviours.saberLeap(s, prey);
                else if (prey != null) SlimeBehaviours.pounce(s, level, prey);
                Shake shake = new Shake();
                boolean moved = false;
                for (int t = 0; t < 110; t++) {
                    if (prey == null && !moved) s.behaviour.hurry();
                    if (prey == null && s.behaviour.moving()) s.behaviour.aim(new Vec3(x * 0.2D, 0, -side));
                    s.tickCount++;
                    SlimeBehaviours.tick(s, level);
                    s.travel(Vec3.ZERO);
                    if (CorralZoneSavedData.enforceForMob(s, false)) s.behaviour.atCorralWall();   // as in its tick()
                    shake.see(s);
                    moved |= s.behaviour.moving() || s.getY() > c.getY() + 0.2D;
                }
                if (moved) moves++;
                if (penned(c, s)) in++;
                shaking = Math.max(shaking, shake.longest);
                s.discard();
                if (prey != null) prey.discard();
            }
            org.slf4j.LoggerFactory.getLogger("corral-corners").info("[corners] from outside, {}{}: {} moves, {} got in, to and fro for {} ticks", kind, large ? " (Largo)" : "", moves, in, shaking);
            if (moves < 20 || in > 0 || shaking > 2) bad.add("from outside, " + kind + (large ? " (Largo)" : "") + ": " + moves + " moves, " + in + " got in, to and fro for " + shaking + " ticks");
        }
    }

    /** One move at a time out of every corner, the leaps at somebody who waits outside. */
    private static void leapCorral(GameTestHelper helper, BlockPos c, List<String> bad) {
        ServerLevel level = helper.getLevel();
        for (String kind : List.of("Cotton dash", "Cotton pounce", "Ringtail pounce", "Hunter pounce", "Saber leap", "Rock and a Pink in its way")) for (boolean large : new boolean[]{false, true}) {
            SlimeSpecies species = SlimeSpecies.byId(kind.substring(0, kind.indexOf(' ')));
            int moves = 0, out = 0, gone = 0;
            for (int k = 0; k < 48; k++) {
                int sx = k % 2 * 2 - 1, sz = k / 2 % 2 * 2 - 1;
                double in = k / 4 % 4 * 0.5D, turn = Math.toRadians(new int[]{45, 15, 75}[k / 16]);
                BaseSlimeEntity s = make(helper, species, large, c, 0, 0);
                double at = 3.5D - Math.max(0.35D, s.getBbWidth() * 0.5D) - 0.03D - in;
                s.setPos(c.getX() + 0.5D + sx * at, c.getY(), c.getZ() + 0.5D + sz * at);
                s.tickCount = 20;
                List<BaseSlimeEntity> all = new ArrayList<>(List.of(s));
                Entity prey = null;
                if (kind.endsWith("way")) {
                    BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, sx * 2.9D, sz * 2.9D);
                    pink.tickCount = 20;
                    all.add(pink);
                    s.setPos(c.getX() + 0.5D + sx * (1.0D + in / 2), c.getY(), c.getZ() + 0.5D + sz * (1.0D + in / 2));
                } else if (!kind.endsWith("dash")) {
                    double dx = sx * (at + 3.5D * Math.cos(turn)), dz = sz * (at + 3.5D * Math.sin(turn));
                    prey = kind.startsWith("Saber") ? put(helper, McSlimeEntities.HEN_HEN.get().create(level, EntitySpawnReason.EVENT), c, dx, dz) : slime(helper, SlimeSpecies.PINK, c, dx, dz);
                    ((net.minecraft.world.entity.Mob) prey).setNoAi(true);
                }
                if (kind.startsWith("Saber")) SlimeBehaviours.saberLeap(s, prey);
                else if (prey != null) SlimeBehaviours.pounce(s, level, prey);
                boolean moved = false;
                for (int t = 0; t < 110; t++) {
                    if (prey == null && !moved) s.behaviour.hurry();
                    for (BaseSlimeEntity e : all) {   // the order of a real tick: what it wants, the step, the walls
                        e.tickCount++;
                        SlimeBehaviours.tick(e, level);
                        e.travel(Vec3.ZERO);
                        if (CorralZoneSavedData.enforceForMob(e, false)) e.behaviour.atCorralWall();
                        if (!penned(c, e)) out++;
                    }
                    moved |= s.behaviour.moving() || s.getY() > c.getY() + 0.2D;
                }
                if (moved) moves++;
                for (BaseSlimeEntity e : all) if (!penned(c, e)) gone++;
                all.forEach(Entity::discard);
                if (prey != null) prey.discard();
            }
            tally(bad, kind + (large ? " (Largo)" : ""), moves, 40, out, gone);
        }
    }

    /** No pounce ends beyond the edge of an island or over a two-block wall; on open ground Largos do reach their target. */
    static void pounceSafe(GameTestHelper helper) { in(helper, 0, c -> pounceSafe(helper, c)); }

    private static void pounceSafe(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        List<String> bad = new ArrayList<>();
        int ticks = SlimeBehaviours.WIND_UP + SlimeBehaviours.POUNCE_TICKS + 20;
        for (int round = 0; round < 2; round++) {
            if (round == 1) pen(helper, c);
            for (SlimeSpecies species : List.of(SlimeSpecies.HUNTER, SlimeSpecies.RINGTAIL, SlimeSpecies.COTTON)) for (boolean large : new boolean[]{false, true}) {
                String who = species + (large ? " Largo" : "");
                for (double far = 3; far <= 6; far++) {
                    double from = round == 1 ? 3.0D : R - 1.5D;
                    BaseSlimeEntity s = make(helper, species, large, c, from, 0);
                    BaseSlimeEntity prey = slime(helper, SlimeSpecies.PINK, c, from + far, 0);
                    prey.setNoAi(true);
                    prey.setNoGravity(true);   // hangs in the air past the edge, or waits outside the pen
                    SlimeBehaviours.pounce(s, level, prey);
                    drive(helper, s, ticks);
                    if (round == 0 && fell(s, c)) bad.add(who + " leapt off the island at one " + far + " blocks away");
                    if (round == 1 && escaped(s, c)) bad.add(who + " leapt out of the pen");
                    s.discard();
                    prey.discard();
                }
                if (round == 0) {
                    BaseSlimeEntity s = make(helper, species, large, c, R - 4.5D, 0), prey = slime(helper, SlimeSpecies.PINK, c, R - 0.2D, 0);
                    prey.setNoAi(true);
                    SlimeBehaviours.pounce(s, level, prey);
                    drive(helper, s, ticks);
                    if (fell(s, c)) bad.add(who + " shot past one standing on the edge");
                    s.discard();
                    prey.discard();
                    if (large) {
                        s = make(helper, species, true, c, -4, 0);
                        prey = slime(helper, SlimeSpecies.PINK, c, 0, 0);
                        double nearest = 99;
                        SlimeBehaviours.pounce(s, level, prey);
                        for (int i = 0; i < ticks; i++) { drive(helper, s, 1); nearest = Math.min(nearest, flatDistance(s.position(), prey.position())); }
                        if (nearest > 2.0D) bad.add(who + " only came within " + nearest + " on open ground");
                        s.discard();
                        prey.discard();
                    }
                }
            }
        }
        report(helper, bad);
    }

    /** A Saber's roar chases nobody off an island or out of a pen. */
    static void roarSafe(GameTestHelper helper) { in(helper, 1, c -> roarSafe(helper, c)); }

    private static void roarSafe(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        List<String> bad = new ArrayList<>();
        for (int round = 0; round < 2; round++) {
            if (round == 1) pen(helper, c);
            for (boolean large : new boolean[]{false, true}) for (double in = 0; in <= 3; in += 0.5D) {
                double at = (round == 1 ? 3.4D : R) - in;
                BaseSlimeEntity saber = make(helper, SlimeSpecies.SABER, large, c, at - 3, 0);
                BaseSlimeEntity s = make(helper, SlimeSpecies.TABBY, large, c, at, 0);
                SlimeBehaviours.roar(saber, level);
                if (s.getDeltaMovement().y < 0.2D) bad.add((large ? "Largo" : "Tabby") + " did not even jump");
                drive(helper, s, 40);
                if (round == 0 ? fell(s, c) : escaped(s, c)) bad.add((large ? "Largo " : "Tabby ") + in + (round == 0 ? " blocks from the edge was chased off the island" : " blocks from the wall got out of the pen"));
                saber.discard();
                s.discard();
            }
        }
        report(helper, bad);
    }

    /** Kicking off a two-block wall does not take a Saber over it. */
    static void wallSafe(GameTestHelper helper) { in(helper, 2, c -> wallSafe(helper, c)); }

    private static void wallSafe(GameTestHelper helper, BlockPos c) {
        List<String> bad = new ArrayList<>();
        pen(helper, c);
        for (boolean large : new boolean[]{false, true}) for (double from = 0; from <= 3; from += 0.5D) {
            BaseSlimeEntity saber = make(helper, SlimeSpecies.SABER, large, c, from, 0);
            SRChickenEntity hen = put(helper, McSlimeEntities.HEN_HEN.get().create(helper.getLevel(), EntitySpawnReason.EVENT), c, 7, 0);
            SlimeBehaviours.saberLeap(saber, hen);
            double top = 0;
            boolean out = false;
            for (int i = 0; i < 60; i++) { drive(helper, saber, 1); top = Math.max(top, saber.getY() - c.getY()); out |= escaped(saber, c); }
            if (out || top >= 1.95D) bad.add((large ? "Largo" : "Saber") + " from " + (5 - from) + " blocks: " + top + " high" + (out ? ", out of the pen" : ""));
            saber.discard();
            hen.discard();
        }
        report(helper, bad);
    }

    /** A dash ends before the edge of the island, wherever it starts, and inside a pen. */
    static void dashSafe(GameTestHelper helper) { in(helper, 3, c -> dashSafe(helper, c)); }

    private static void dashSafe(GameTestHelper helper, BlockPos c) {
        List<String> bad = new ArrayList<>();
        for (int round = 0; round < 2; round++) {
            if (round == 1) pen(helper, c);
            for (boolean large : new boolean[]{false, true}) {
                int gone = 0, dashes = 0, longest = 0;
                for (int k = 0; k < (round == 0 ? 60 : 20); k++) {
                    double dx = round == 0 ? (k % 12) * 1.83D - 10 : k % 5 - 2, dz = round == 0 ? (k / 12) * 4.27D - 8.5D : k / 5 - 2;
                    BaseSlimeEntity s = make(helper, SlimeSpecies.COTTON, large, c, dx, dz);
                    for (int i = 0; i < 100 && !s.behaviour.moving(); i++) { s.behaviour.hurry(); drive(helper, s, 1); }
                    if (s.behaviour.moving()) dashes++;
                    for (int i = 0, spot = 0; i < SlimeBehaviours.WIND_UP + SlimeBehaviours.DASH_TICKS + 30; i++) {
                        Vec3 from = s.position();
                        drive(helper, s, 1);
                        spot = s.behaviour.moving() && !s.behaviour.windingUp() && flatDistance(from, s.position()) < 0.05D ? spot + 1 : 0;
                        longest = Math.max(longest, spot);
                    }
                    if (round == 0 ? fell(s, c) : escaped(s, c)) gone++;
                    s.discard();
                }
                if (gone > 0) bad.add((large ? "Largo: " : "Cotton: ") + gone + " of " + dashes + " dashes ended " + (round == 0 ? "off the island" : "outside the pen"));
                if (longest > 25) bad.add((large ? "Largo" : "Cotton") + " hopped on the spot for " + longest + " ticks in front of a fence");
                if (dashes < 10) bad.add((large ? "Largo" : "Cotton") + " hardly dashed: " + dashes);
            }
        }
        report(helper, bad);
    }

    /** The Vacpack takes a dazed slime as fast as any other, and lifts a dazed Largo as well. */
    static void vacDazed(GameTestHelper helper) { in(helper, 4, c -> vacDazed(helper, c)); }

    private static void vacDazed(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        List<String> bad = new ArrayList<>();
        for (boolean large : new boolean[]{false, true}) {
            double[] took = new double[2];
            for (int dazed = 0; dazed < 2; dazed++) {
                BaseSlimeEntity s = make(helper, SlimeSpecies.TABBY, large, c, 5, 0);
                calm(s);
                Player player = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 0, 0);
                player.setYRot(-90.0F);
                player.setXRot(14.0F);
                tick(s, 3);
                s.setPos(c.getX() + 5.5D, c.getY(), c.getZ() + 0.5D);
                s.setDeltaMovement(Vec3.ZERO);
                if (dazed == 1) SlimeBehaviours.daze(s, 60);
                int t = 0;
                for (; t < 50 && s.isAlive() && (!large || flatDistance(s.position(), player.position()) > 3.2D); t++) {
                    com.pryuan.mcslime.item.VacpackItem.vacuumPulse(level, player);
                    tick(s, 1);
                }
                took[dazed] = t;
                s.discard();
                player.discard();
            }
            if (took[0] >= 50) bad.add((large ? "Largo" : "Tabby") + " is not even pulled when awake");
            if (took[1] > took[0] + 3) bad.add((large ? "Largo" : "Tabby") + " took " + took[1] + " ticks dazed, " + took[0] + " awake");
        }
        report(helper, bad);
    }

    /** Flashes now and then do not keep a slime from getting hungry, so it makes as many plorts. */
    static void hungerDazed(GameTestHelper helper) { in(helper, 5, c -> hungerDazed(helper, c)); }

    private static void hungerDazed(GameTestHelper helper, BlockPos c) {
        List<String> bad = new ArrayList<>();
        for (boolean large : new boolean[]{false, true}) {
            int[] hunger = new int[2];
            for (int dazed = 0; dazed < 2; dazed++) {
                BaseSlimeEntity s = make(helper, SlimeSpecies.TABBY, large, c, 0, 0);
                calm(s);
                for (int t = 0; t < 7250; t++) {
                    if (dazed == 1 && t % 300 == 0) SlimeBehaviours.daze(s, SlimeBehaviours.FLASH_DAZE);
                    if (t % 20 == 0) { s.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D); s.setDeltaMovement(Vec3.ZERO); }
                    tick(s, 1);
                }
                hunger[dazed] = s.getHunger();
                s.discard();
            }
            if (hunger[0] < 30) bad.add("not hungry at all: " + hunger[0]);
            if (hunger[1] < hunger[0]) bad.add((large ? "Largo" : "Tabby") + " got to hunger " + hunger[1] + " dazed, " + hunger[0] + " otherwise");
        }
        report(helper, bad);
    }

    /** Dervish: its whirlwind takes a Pink slime along, but no other Dervish. */
    static void dervish(GameTestHelper helper) { in(helper, 8, c -> dervish(helper, c)); }

    private static void dervish(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity dervish = slime(helper, SlimeSpecies.DERVISH, c, 0, 0);
        BaseSlimeEntity kin = slime(helper, SlimeSpecies.DERVISH, c, 2, 0);
        LargoSlimeEntity large = largo(helper, SlimeSpecies.PINK, SlimeSpecies.DERVISH, c, 0, 2);
        BaseSlimeEntity pink = slime(helper, SlimeSpecies.PINK, c, -2, 0);
        SlimeAbilities.dervishWhirl(dervish, level);
        SlimeAbilities.tickTornado(dervish, level);
        if (pink.getDeltaMovement().y <= 0.05D) { helper.fail("the whirlwind should lift the Pink slime"); return; }
        if (kin.getDeltaMovement().length() > 0.05D || large.getDeltaMovement().length() > 0.05D) { helper.fail("other Dervishes should be immune"); return; }
        helper.succeed();
    }

    /** Plorts that do not last: Puddle out of water, Fire away from ash, Phosphor in the sun. */
    static void plorts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = arena(helper, 11);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(5, -2, 5), c.offset(7, -1, 7))) {
            level.setBlock(p, (p.getY() == c.getY() - 2 ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2);
        }
        level.setBlock(c.offset(-6, -1, -6), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        ItemEntity dry = loose(helper, McSlimeItems.PUDDLE_PLORT.get(), c, 0, 0);
        ItemEntity wet = loose(helper, McSlimeItems.PUDDLE_PLORT.get(), c.offset(6, 0, 6), 0, 0);
        wet.setPos(wet.getX(), c.getY() - 0.6D, wet.getZ());
        wet.tick();   // notices that it is in water
        String where = "water " + level.getFluidState(wet.blockPosition()) + ", noticed " + wet.isInWater() + ", at " + (wet.getY() - c.getY()) + " in " + level.getBlockState(wet.blockPosition());
        ItemEntity cold = loose(helper, McSlimeItems.FIRE_PLORT.get(), c, 2, 0);
        ItemEntity warm = loose(helper, McSlimeItems.FIRE_PLORT.get(), c.offset(-6, 0, -6), 0, 0);
        ItemEntity pink = loose(helper, McSlimeItems.PINK_PLORT.get(), c, 0, 3), shown = drop(helper, McSlimeItems.PUDDLE_PLORT.get(), c, 0, -3);
        int d = lasts(dry, 700), w = lasts(wet, 700), k = lasts(cold, 700), h = lasts(warm, 700), p = lasts(pink, 700);
        if (!level.isRaining() && (d < 580 || d > 640)) { helper.fail("a Puddle plort on dry ground should last 30 seconds, it lasted " + d); return; }
        if (w != -1) { helper.fail("a Puddle plort in water should last (" + where + ", lasted " + w + ")"); return; }
        if (k < 580 || k > 640) { helper.fail("a Fire plort on cold stone should last 30 seconds, it lasted " + k); return; }
        if (lasts(shown, 700) != -1) { helper.fail("a plort nobody made or threw here should stay"); return; }
        if (h != -1 || p != -1) { helper.fail("a Fire plort by magma and a Pink plort should last"); return; }
        helper.runAfterDelay(30, () -> {
            ItemEntity sun = loose(helper, McSlimeItems.PHOSPHOR_PLORT.get(), c, 0, 0);
            boolean day = !level.isDarkOutside() && !level.isRaining() && level.canSeeSky(sun.blockPosition());
            int lasted = lasts(sun, 400);
            sun.discard();
            if (day ? lasted < 80 || lasted > 140 : lasted != -1) helper.fail("a Phosphor plort " + (day ? "in the sun" : "without sun") + " lasted " + lasted);
            else helper.succeed();
        });
    }

    /** Boom, Rock and Rad: what they cost by difficulty, nothing in peaceful, creative or spectator, nothing from a companion, and never a block. */
    static void hurting(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Difficulty was = helper.getLevel().getDifficulty();
        try { in(helper, 8, c -> hurting(helper, c)); } finally { server.setDifficulty(was, true); }
    }

    private static void hurting(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        for (int i = -R; i <= R; i++) {   // fragile things all around
            level.setBlock(c.offset(i, 0, -10), Blocks.GLASS.defaultBlockState(), 2);
            level.setBlock(c.offset(i, 0, 10), Blocks.OAK_LEAVES.defaultBlockState(), 2);
            level.setBlock(c.offset(-2, -1, i), Blocks.GLASS.defaultBlockState(), 2);
            level.setBlock(c.offset(2, -1, i), Blocks.DIRT.defaultBlockState(), 2);
        }
        List<BlockState> before = blocks(level, c);
        String[] what = {"a Boom's blast", "a Rock's spikes", "a Rock's roll", "a Rad's aura"};
        float[] normal = {2.0F, 1.0F, 2.0F, 1.0F};
        for (int kind = 0; kind < 4; kind++) {
            for (Difficulty d : Difficulty.values()) {
                level.getServer().setDifficulty(d, true);
                float want = d == Difficulty.PEACEFUL ? 0 : d == Difficulty.HARD ? normal[kind] * 1.5F : normal[kind];
                float lost = lost(helper, c, kind, GameType.SURVIVAL, false);
                if (Math.abs(lost - want) > 0.05F) { helper.fail(what[kind] + " in " + d + " cost " + lost + ", not " + want); return; }
            }
            // on hard, where it would show most
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
                float lost = lost(helper, c, kind, mode, false);
                if (lost != 0) { helper.fail(what[kind] + " cost " + lost + " in " + mode); return; }
            }
            float lost = lost(helper, c, kind, GameType.SURVIVAL, true);
            if (lost != 0) { helper.fail(what[kind] + " cost " + lost + " although it is a companion"); return; }
        }
        if (!blocks(level, c).equals(before)) { helper.fail("a block changed"); return; }
        helper.succeed();
    }

    private static List<BlockState> blocks(ServerLevel level, BlockPos c) {
        List<BlockState> all = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, 5, R))) all.add(level.getBlockState(p));
        return all;
    }

    /** Health one hit costs a fresh mock player (it never ticks, so it stays invulnerable after the first). */
    private static float lost(GameTestHelper helper, BlockPos c, int kind, GameType mode, boolean companion) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity s = slime(helper, kind == 0 ? SlimeSpecies.BOOM : kind == 3 ? SlimeSpecies.RAD : SlimeSpecies.ROCK, c, 0, 0);
        calm(s);
        double dx = 1.0D, dz = 0;
        if (kind == 2) {
            tick(s, 5);
            if (!startMove(s)) { helper.fail("the Rock should start a roll"); return -1; }
            dx = s.getX() - c.getX() - 0.5D + s.behaviour.heading().x * 2;
            dz = s.getZ() - c.getZ() - 0.5D + s.behaviour.heading().z * 2;
        } else if (kind == 1) dx = 0.4D;
        s.setCompanionMode(companion);
        Player p = put(helper, helper.makeMockPlayer(mode), c, dx, dz);
        float full = p.getHealth();
        switch (kind) {
            case 0 -> { s.behaviour.boomFuse = 1; s.tickCount++; SlimeAbilities.tick(s, level); }
            case 1 -> { for (int i = 0; i < 10; i++) { s.tickCount++; SlimeAbilities.tick(s, level); } }
            case 2 -> { for (int i = 0; i < 80 && s.behaviour.moving(); i++) tick(s, 1); }
            default -> { for (int i = 0; i < 20; i++) SlimeBehaviours.radDose(s, level, 2000 + i * 20L); }
        }
        float lost = full - p.getHealth();
        p.discard();
        s.discard();
        return lost;
    }

    /** Only plorts lying about vanish: not what is stored, carried, dropped by a broken chest or a dying rancher, or won from a Gordo. */
    static void plortsKept(GameTestHelper helper) { in(helper, 9, c -> plortsKept(helper, c)); }

    private static void plortsKept(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        AABB all = new AABB(c).inflate(R, 4, R);
        for (Item plort : List.of(McSlimeItems.PUDDLE_PLORT.get(), McSlimeItems.PHOSPHOR_PLORT.get(), McSlimeItems.FIRE_PLORT.get())) {
            // stored: a chest and a Plort Collector, left alone and then broken
            BlockPos chest = c.offset(-6, 0, -6), collector = c.offset(6, 0, -6);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
            level.setBlock(collector, McSlimeBlocks.PLORT_COLLECTOR.get().defaultBlockState(), 2);
            if (!(level.getBlockEntity(chest) instanceof Container box) || !(level.getBlockEntity(collector) instanceof DynamicZoneBlockEntity tank)) { helper.fail("no chest or collector"); return; }
            box.setItem(0, new ItemStack(plort, 5));
            tank.setItem(0, new ItemStack(plort, 5));
            for (int i = 0; i < 1400; i++) DynamicZoneBlockEntity.serverTick(level, collector, level.getBlockState(collector), tank);
            if (box.getItem(0).getCount() != 5 || tank.getItem(0).getCount() != 5) { helper.fail("stored " + plort + " should stay: " + box.getItem(0) + ", " + tank.getItem(0)); return; }
            level.destroyBlock(chest, true);
            net.minecraft.world.Containers.dropContents(level, collector, tank);   // what taking a collector down does (CorralDevices)
            tank.clearContent();
            level.setBlock(collector, Blocks.AIR.defaultBlockState(), 2);
            // carried: the pack and the Vacpack's slots, then lost by dying, and what does not fit in a full pack
            Player player = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 0, 6);
            player.getInventory().setItem(20, new ItemStack(plort, 5));
            if (VacHotbar.tryInsert(player, VacHotbar.entryOf(new ItemStack(plort)), 5) != 5) { helper.fail("the Vacpack should hold " + plort); return; }
            for (int i = 0; i < 1400; i++) player.getInventory().tick();
            if (player.getInventory().countItem(plort) != 10) { helper.fail("carried " + plort + " should stay"); return; }
            player.getInventory().dropAll();
            player.drop(new ItemStack(plort, 5), false, Prediction.SERVER_ONLY);
            List<ItemEntity> kept = level.getEntitiesOfClass(ItemEntity.class, all, e -> e.getItem().is(plort));
            int count = kept.stream().mapToInt(e -> e.getItem().getCount()).sum();
            if (count != 25) { helper.fail(count + " of 25 " + plort + " came out"); return; }
            for (ItemEntity e : kept) if (PlortDecay.isLoose(e) || lasts(e, 1400) != -1) { helper.fail(plort + " from a chest, a collector or a rancher should stay"); return; }
            // one lying about next to them stays a pile of its own, and is the only one to go
            ItemEntity mine = drop(helper, plort, c, 9, 9), other = loose(helper, plort, c, 9, 9.2D), third = loose(helper, plort, c, 9, 9.1D);
            for (int i = 0; i < 45; i++) for (ItemEntity e : List.of(mine, other, third)) if (e.isAlive()) { e.tickCount++; e.tick(); }
            if (!mine.isAlive() || mine.getItem().getCount() != 1) { helper.fail("a kept " + plort + " should not join loose ones"); return; }
            if (other.isAlive() == third.isAlive()) { helper.fail("two loose " + plort + " should make one pile"); return; }
            // thrown away on purpose
            ItemEntity thrown = player.drop(new ItemStack(plort), true, Prediction.SERVER_ONLY);
            if (thrown == null || !PlortDecay.isLoose(thrown)) { helper.fail("a thrown " + plort + " lies about"); return; }
            // an unstable one keeps to its own time limit, even thrown
            ItemStack shaky = new ItemStack(plort);
            PrismaDisruptionManager.markUnstable(shaky, level.getGameTime());
            ItemEntity unstable = player.drop(shaky, true, Prediction.SERVER_ONLY);
            if (unstable == null || PlortDecay.isLoose(unstable) || lasts(unstable, 1400) != -1) { helper.fail("an unstable " + plort + " should not vanish by these rules"); return; }
            clear(helper, c);
        }
        // Fire plorts of a rancher who died in water, against a thrown one
        level.setBlock(c.offset(0, -1, 0), Blocks.WATER.defaultBlockState(), 2);
        ItemEntity lost = drop(helper, McSlimeItems.FIRE_PLORT.get(), c.below(), 0, 0), thrown = loose(helper, McSlimeItems.FIRE_PLORT.get(), c.below(), 0, 0);
        int kept = lasts(lost, 100), gone = lasts(thrown, 100);
        level.setBlock(c.offset(0, -1, 0), Blocks.STONE.defaultBlockState(), 2);
        if (kept != -1 || gone == -1) { helper.fail("water should put out a thrown Fire plort and no other"); return; }
        // a Gordo's reward
        GordoSlimeEntity gordo = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.EVENT);
        gordo.setSpecies(SlimeSpecies.PHOSPHOR);
        put(helper, gordo, c, 0, 5);
        gordo.setFedCount(gordo.getFedGoal());
        GordoSlimeEntity.tickUntilBurst(gordo);
        List<ItemEntity> prize = level.getEntitiesOfClass(ItemEntity.class, all, e -> e.getItem().is(McSlimeItems.PHOSPHOR_PLORT.get()));
        if (prize.isEmpty()) { helper.fail("a Phosphor Gordo should leave plorts"); return; }
        for (ItemEntity e : prize) if (lasts(e, 1400) != -1) { helper.fail("a Gordo's plorts should stay"); return; }
        clear(helper, c);
        // what slimes make does lie about, Largos' second plort too
        for (BaseSlimeEntity s : List.of(slime(helper, SlimeSpecies.PHOSPHOR, c, 4, 4), largo(helper, SlimeSpecies.PINK, SlimeSpecies.PHOSPHOR, c, -4, 4))) {
            s.setHunger(90);
            s.feedItem(new ItemStack(McSlimeItems.POGOFRUIT.get()), null);
            s.spitPendingPlorts();
            List<ItemEntity> made = level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(2), e -> e.getItem().is(McSlimeItems.PHOSPHOR_PLORT.get()));
            if (made.isEmpty() || !made.stream().allMatch(PlortDecay::isLoose)) { helper.fail(s.getSpecies() + " made " + made); return; }
        }
        helper.succeed();
    }

    /** A Gordo that eats meat takes the chickens that are shot at it, a favourite for two, and no chick; one that does not lets them be. */
    static void meatGordoEatsChickens(GameTestHelper helper) {
        in(helper, 9, c -> {
            GordoSlimeEntity tabby = gordo(helper, SlimeSpecies.TABBY, c);
            SRChickenEntity hen = chicken(helper, SRChickenEntity.HEN_HEN, c), stony = chicken(helper, "stony_hen", c), chick = chicken(helper, SRChickenEntity.CHICKADOO, c);
            for (int i = 0; i < 60; i++) { tabby.tickCount++; tabby.tick(); }
            if (!hen.isRemoved() || !stony.isRemoved() || tabby.getFedCount() != 3) { helper.fail("a Tabby Gordo must eat both hens, three of food: " + tabby.getFedCount()); return; }
            if (chick.isRemoved()) { helper.fail("a Gordo must spare the chick"); return; }
            tabby.setFedCount(tabby.getFedGoal() - 1);
            chicken(helper, SRChickenEntity.HEN_HEN, c);
            for (int i = 0; i < 400 && !tabby.isRemoved(); i++) { tabby.tickCount++; tabby.tick(); }
            if (!tabby.isRemoved()) { helper.fail("a Tabby Gordo full of hens must burst"); return; }
            clear(helper, c);
            GordoSlimeEntity rock = gordo(helper, SlimeSpecies.ROCK, c);
            SRChickenEntity safe = chicken(helper, SRChickenEntity.HEN_HEN, c);
            for (int i = 0; i < 40; i++) { rock.tickCount++; rock.tick(); }
            if (safe.isRemoved() || rock.getFedCount() != 0) { helper.fail("a Rock Gordo eats no hens"); return; }
            helper.succeed();
        });
    }

    private static GordoSlimeEntity gordo(GameTestHelper helper, SlimeSpecies species, BlockPos c) {
        GordoSlimeEntity g = McSlimeEntities.GORDO_SLIME.get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        g.setSpecies(species);
        put(helper, g, c, 0, 0);
        return g;
    }

    /** Within the reach of a Gordo in the middle. */
    private static SRChickenEntity chicken(GameTestHelper helper, String variant, BlockPos c) {
        SRChickenEntity h = McSlimeEntities.getChickenType(variant).create(helper.getLevel(), EntitySpawnReason.EVENT);
        h.setNoAi(true);
        put(helper, h, c, 2, 0);
        return h;
    }

    /** A Plort Collector is in time: loose Phosphor and Puddle plorts from every corner of a big corral reach it, none is lost. */
    static void plortsCollected(GameTestHelper helper) {
        var corrals = CorralZoneSavedData.get(helper.getLevel());
        List<String> mine = new ArrayList<>();
        try { in(helper, 7, c -> plortsCollected(helper, c, corrals, mine)); } finally { mine.forEach(corrals::removeZone); }
    }

    private static void plortsCollected(GameTestHelper helper, BlockPos c, CorralZoneSavedData corrals, List<String> mine) {
        ServerLevel level = helper.getLevel();
        var zone = square(c, -9, -9, 9, 9);
        corrals.addZone(zone);
        mine.add(zone.id());
        BlockPos at = c.offset(10, 0, 0);
        level.setBlock(at, McSlimeBlocks.PLORT_COLLECTOR.get().defaultBlockState(), 2);
        if (!(level.getBlockEntity(at) instanceof DynamicZoneBlockEntity tank)) { helper.fail("no collector"); return; }
        List<ItemEntity> out = new ArrayList<>();
        for (int dx = -8; dx <= 8; dx += 8) for (int dz = -8; dz <= 8; dz += 8) {
            out.add(loose(helper, McSlimeItems.PHOSPHOR_PLORT.get(), c, dx, dz));
            out.add(loose(helper, McSlimeItems.PUDDLE_PLORT.get(), c, dx, dz + 0.5D));
        }
        int t = 0;
        while (out.stream().anyMatch(Entity::isAlive) && t < 700) {
            t++;
            DynamicZoneBlockEntity.serverTick(level, at, level.getBlockState(at), tank);
            for (ItemEntity e : out) if (e.isAlive()) lasts(e, 1);
        }
        int stored = 0;
        for (int i = 0; i < tank.getContainerSize(); i++) stored += tank.getItem(i).getCount();
        if (stored != out.size() || t > 40) { helper.fail(stored + " of " + out.size() + " plorts collected in " + t + " ticks"); return; }
        helper.succeed();
    }

    /** On its way to a statue or a machine: a loose Phosphor plort by a statue is taken in, one flying into the market cannot vanish. */
    static void plortsUsed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 2, 2), at = helper.absolutePos(rel);
        helper.setBlock(rel.below(), Blocks.STONE);
        helper.setBlock(rel, McSlimeBlocks.PLORT_STATUE.get());
        if (!(level.getBlockEntity(at) instanceof PlortStatueBlockEntity statue)) { helper.fail("no statue"); return; }
        statue.configure("phosphor", "gate:test_plorts_used", "phosphor", Set.of("phosphor", "never"));
        ItemEntity shot = loose(helper, McSlimeItems.PHOSPHOR_PLORT.get(), at.above(), 0, 0);
        int[] arrived = {0};
        Vec3 from = helper.absoluteVec(new Vec3(5, 4, 2)), to = helper.absoluteVec(new Vec3(5, 4, 6));
        ShotDelivery.launch(level, from, to, new ItemStack(McSlimeItems.PUDDLE_PLORT.get()), st -> arrived[0] += st.getCount());
        List<ItemEntity> flying = level.getEntitiesOfClass(ItemEntity.class, new AABB(from, from).inflate(1), e -> e.getItem().is(McSlimeItems.PUDDLE_PLORT.get()));
        if (flying.size() != 1 || lasts(flying.getFirst(), 1400) != -1) { helper.fail("a plort on its way to a machine should last: " + flying); return; }
        helper.runAfterDelay(30, () -> {
            if (shot.isAlive() || !level.getBlockState(at).getValue(PlortStatueBlock.ACTIVATED)) helper.fail("the statue should have taken the plort");
            else if (arrived[0] != 1) helper.fail("the machine should have got its plort: " + arrived[0]);
            else helper.succeed();
        });
    }

    /** Rad: ten seconds in the aura are free, then it hurts, and a while away empties the meter. */
    static void radiation(GameTestHelper helper) {
        long[] meter = {0, 980, 0};
        long now = 1000;
        int first = -1, hits = 0;
        for (int i = 0; i < 20; i++, now += 20) {
            if (SlimeBehaviours.radDose(meter, now)) { hits++; if (first < 0) first = i; }
        }
        if (first < 9 || first > 11 || hits < 4 || hits > 6) { helper.fail("it should start to hurt after ten seconds, every other second: " + first + ", " + hits); return; }
        now += 400;
        if (SlimeBehaviours.radDose(meter, now) || meter[0] > 60) { helper.fail("20 seconds away should empty the meter, it is at " + meter[0]); return; }
        long[] crowd = {0, 980, 0};   // six Rads, each on its own beat: no faster than one
        first = -1; hits = 0;
        for (int i = 0; i < 400; i++) {
            if (i % 20 % 3 != 0 || i % 20 > 15) continue;
            if (SlimeBehaviours.radDose(crowd, 1000 + i)) { hits++; if (first < 0) first = i; }
        }
        if (first < 180 || hits < 4 || hits > 6) { helper.fail("six Rads should hurt no more than one: after " + first + " ticks, " + hits + " times"); return; }
        in(helper, 9, c -> soakedRad(helper, c));
    }

    private static void soakedRad(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        BaseSlimeEntity rad = slime(helper, SlimeSpecies.RAD, c, 0, 0);
        rad.splashWithWater();
        if (rad.behaviour.waterPause != SlimeBehaviours.WATER_PAUSE) { helper.fail("water should shut the aura off"); return; }
        Player player = put(helper, helper.makeMockPlayer(GameType.SURVIVAL), c, 1.5D, 0);
        for (int i = 0; i < 100; i++) { rad.tickCount++; SlimeAbilities.tick(rad, level); }
        if (player.hasEffect(MobEffects.GLOWING)) { helper.fail("a soaked Rad should not irradiate anyone"); return; }
        helper.succeed();
    }

    /** Water holds a Quantum's swaps and a Mosaic's glints back for exactly 20 seconds, and nobody else's powers; afterwards a Quantum swaps places again. */
    static void water(GameTestHelper helper) { in(helper, 6, c -> water(helper, c)); }

    private static void water(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        for (SlimeSpecies species : List.of(SlimeSpecies.MOSAIC, SlimeSpecies.PINK, SlimeSpecies.BOOM, SlimeSpecies.RAD, SlimeSpecies.QUANTUM)) {
            BaseSlimeEntity s = slime(helper, species, c, 0, 0);
            s.splashWithWater();
            boolean holds = species != SlimeSpecies.PINK;
            if (s.behaviour.waterPause != (holds ? SlimeBehaviours.WATER_PAUSE : 0)) { helper.fail(species + " after a splash: " + s.behaviour.waterPause); return; }
            if (holds) {
                for (int i = 0; i < SlimeBehaviours.WATER_PAUSE - 1; i++) { s.tickCount++; SlimeAbilities.tick(s, level); }
                if (s.behaviour.waterPause != 1) { helper.fail(species + " should still be soaked for one tick: " + s.behaviour.waterPause); return; }
                s.tickCount++;
                SlimeAbilities.tick(s, level);
                if (s.behaviour.waterPause != 0) { helper.fail(species + " should be dry after 20 seconds"); return; }
            }
            if (species == SlimeSpecies.QUANTUM) {
                s.splashWithWater();
                Vec3 at = s.position();
                for (int i = 0; i < SlimeBehaviours.WATER_PAUSE - 1; i++) { s.tickCount++; s.setAgitation(80); SlimeAbilities.tick(s, level); }
                if (flatDistance(at, s.position()) > 0.01D) { helper.fail("a soaked Quantum should not swap places"); return; }
                for (int i = 0; i < 3000 && flatDistance(at, s.position()) < 0.01D; i++) { s.tickCount++; s.setAgitation(80); SlimeAbilities.tick(s, level); }
                if (flatDistance(at, s.position()) < 0.01D) { helper.fail("a dry Quantum should swap places, it did not in 3000 ticks"); return; }
            }
            s.discard();
        }
        helper.succeed();
    }

    /** Quantum: calm it stays, agitated it swaps places, also out of its corral, but never into another one, a wall, lava or over an edge. */
    static void quantum(GameTestHelper helper) {
        var corrals = CorralZoneSavedData.get(helper.getLevel());
        List<String> mine = new ArrayList<>();
        try { in(helper, 12, c -> quantum(helper, c, corrals, mine)); } finally { mine.forEach(corrals::removeZone); }
    }

    private static void quantum(GameTestHelper helper, BlockPos c, CorralZoneSavedData corrals, List<String> mine) {
        ServerLevel level = helper.getLevel();
        double x = c.getX() + 0.5D, z = c.getZ() + 0.5D;
        List<BaseSlimeEntity> kinds = List.of(slime(helper, SlimeSpecies.QUANTUM, c, 0, 0), largo(helper, SlimeSpecies.PINK, SlimeSpecies.QUANTUM, c, 0, 0),
                largo(helper, SlimeSpecies.QUANTUM, SlimeSpecies.PINK, c, 0, 0));
        for (BaseSlimeEntity s : kinds) {
            String who = (s instanceof LargoSlimeEntity ? "Largo " : "") + s.getSpecies();
            Vec3 at = s.position();
            // however hungry, below 20 it stays; feeding takes it back there
            if (swapsWithin(s, level, SlimeAbilities.QUANTUM_UPSET - 1, 3000)) { helper.fail(who + ": calm and hungry, it should stay"); return; }
            if (!swapsWithin(s, level, SlimeAbilities.QUANTUM_UPSET, 3000)) { helper.fail(who + ": agitated, it should swap places"); return; }
            s.setAgitation(35);
            s.setHunger(80);
            if (!s.feedItem(new ItemStack(McSlimeItems.POGOFRUIT.get()), null)) { helper.fail(who + " should eat fruit"); return; }
            if (s.getAgitation() >= SlimeAbilities.QUANTUM_UPSET) { helper.fail(who + ": a meal should settle it, " + s.getAgitation()); return; }

            // its own corral around it, one to the east, a round one to the west
            var own = square(c, -1.6D, -1.6D, 1.6D, 1.6D);
            var east = square(c, 2.0D, -6.0D, 6.0D, 6.0D);
            var west = CorralZoneSavedData.CorralZone.circle(x - 4.6D, z, 2.6D, c.getY(), 1, false, false, false);
            for (var zone : List.of(own, east, west)) { corrals.addZone(zone); mine.add(zone.id()); }
            int out = 0, swaps = 0;
            for (int i = 0; i < 400; i++) {
                s.setPos(at);
                if (!SlimeAbilities.quantumPhase(s, level)) continue;
                swaps++;
                if (inside(east, s) || inside(west, s)) { helper.fail(who + " swapped into another corral at " + s.position().subtract(at)); return; }
                if (!inside(own, s)) out++;
            }
            if (swaps < 100 || out < 20) { helper.fail(who + ": " + swaps + " swaps of 400, " + out + " out of its corral"); return; }
            // once out it stays out: the corral does not fetch it back
            s.setPos(at);
            s.behaviour.waterPause = SlimeBehaviours.WATER_PAUSE;
            s.tickCount = Math.max(s.tickCount, 100);
            tick(s, 5);
            for (int i = 0; i < 400 && inside(own, s); i++) SlimeAbilities.quantumPhase(s, level);
            tick(s, 10);
            if (inside(own, s)) { helper.fail(who + " was put back into its corral"); return; }
            for (String id : mine) corrals.removeZone(id);
            mine.clear();

            // a drop to the east, lava to the north, a wall to the west
            for (int i = -R; i <= R; i++) for (int k = 2; k <= R; k++) {
                level.setBlock(c.offset(k, -1, i), Blocks.AIR.defaultBlockState(), 2);
                if (i < 2) level.setBlock(c.offset(i, -1, -k), Blocks.LAVA.defaultBlockState(), 2);
            }
            for (int i = -1; i <= R; i++) for (int k = 0; k < 4; k++) level.setBlock(c.offset(-2, k, i), Blocks.STONE.defaultBlockState(), 2);
            String bad = null;
            swaps = 0;
            for (int i = 0; i < 400 && bad == null; i++) {
                s.setPos(at);
                if (!SlimeAbilities.quantumPhase(s, level)) continue;
                swaps++;
                AABB box = s.getBoundingBox();
                if (Math.abs(s.getY() - c.getY()) > 0.01D || box.maxX > c.getX() + 2.01D || box.minZ < c.getZ() - 1.01D
                        || !level.noCollision(s, box.deflate(1.0E-3D)) || level.containsAnyLiquid(box)) bad = "came down at " + s.position().subtract(at);
            }
            arena(helper, 12, false);
            if (bad != null || swaps < 100) { helper.fail(who + " " + (bad != null ? bad : "only " + swaps + " swaps of 400 between a drop, lava and a wall")); return; }
            s.setPos(x + 9.0D, c.getY(), z + 9.0D);   // out of the next one's way
        }
        helper.succeed();
    }

    /** Whether it swaps places by itself while it is this agitated; it starts from where it is and ends there. */
    private static boolean swapsWithin(BaseSlimeEntity s, ServerLevel level, int agitation, int ticks) {
        Vec3 at = s.position();
        boolean moved = false;
        for (int i = 0; i < ticks && !moved; i++) {
            s.tickCount++;
            s.setHunger(90);
            s.setAgitation(agitation);
            SlimeAbilities.tick(s, level);
            moved = flatDistance(at, s.position()) > 0.01D;
        }
        s.setPos(at);
        return moved;
    }

    private static CorralZoneSavedData.CorralZone square(BlockPos c, double x0, double z0, double x1, double z1) {
        double x = c.getX() + 0.5D, z = c.getZ() + 0.5D;
        return CorralZoneSavedData.CorralZone.polygon(List.of(vertex(x + x0, z + z0), vertex(x + x1, z + z0),
                vertex(x + x1, z + z1), vertex(x + x0, z + z1)), c.getY(), 1, false, false, false);
    }

    private static CorralZoneSavedData.Vertex2D vertex(double x, double z) {
        return new CorralZoneSavedData.Vertex2D(x, z);
    }

    private static boolean inside(CorralZoneSavedData.CorralZone zone, Entity e) {
        return CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ());
    }

    /** A feral Largo shows the feral face on every tick; it used to change to the angry one and back twice a second. */
    static void feralFace(GameTestHelper helper) { in(helper, 0, c -> feralFace(helper, c)); }

    private static void feralFace(GameTestHelper helper, BlockPos c) {
        List<String> bad = new ArrayList<>();
        for (SlimeSpecies other : List.of(SlimeSpecies.HUNTER, SlimeSpecies.ROCK, SlimeSpecies.TABBY, SlimeSpecies.PHOSPHOR, SlimeSpecies.TANGLE, SlimeSpecies.COTTON)) {
            ItemEntity food = drop(helper, McSlimeItems.POGOFRUIT.get(), c, 5, 0);   // smelling food made it change its face as well
            food.setNoGravity(true);
            LargoSlimeEntity s = largo(helper, SlimeSpecies.PINK, other, c, 0, 0);
            if (other != SlimeSpecies.HUNTER) { s.setHunger(80); s.setAgitation(100); }   // a Hunter Largo turns feral by itself; hungry, or it does not care for the food
            tick(s, 3);
            if (!s.isFeral()) bad.add(other + " Largo is not feral");
            java.util.Map<Object, Integer> faces = new java.util.LinkedHashMap<>();
            for (int i = 0; i < 60; i++) {
                food.setPos(s.getX() + 5, s.getY(), s.getZ());   // always out of its reach
                tick(s, 1);
                faces.merge(s.getExpression(), 1, Integer::sum);
            }
            if (faces.size() != 1 || !faces.containsKey(SlimeExpression.FERAL)) bad.add(other + " Largo showed " + faces);
            s.discard();
            food.discard();
        }
        report(helper, bad);
    }

    /** Every species with a new behaviour, and Largos of them, lives through a minute in company without an error. */
    static void minute(GameTestHelper helper) { in(helper, 10, c -> minute(helper, c)); }

    private static void minute(GameTestHelper helper, BlockPos c) {
        List<SlimeSpecies> all = List.of(SlimeSpecies.BOOM, SlimeSpecies.ROCK, SlimeSpecies.ANGLER, SlimeSpecies.COTTON, SlimeSpecies.HUNTER, SlimeSpecies.RINGTAIL,
                SlimeSpecies.SABER, SlimeSpecies.FLUTTER, SlimeSpecies.BATTY, SlimeSpecies.DERVISH, SlimeSpecies.RAD, SlimeSpecies.MOSAIC);
        List<BaseSlimeEntity> herd = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            herd.add(slime(helper, all.get(i), c, i % 5 * 2 - 4, i / 5 * 2 - 4));
            herd.add(largo(helper, all.get(i), all.get((i + 1) % all.size()), c, i % 5 * 2 - 4, i / 5 * 2 + 3));
        }
        java.util.Map<BaseSlimeEntity, Integer> moves = new java.util.LinkedHashMap<>();
        java.util.Set<BaseSlimeEntity> out = new java.util.HashSet<>();   // dazed at the moment; a flash dazes others in between their own ticks
        int dazed = 0;
        for (int t = 0; t < 1200; t++) {
            if (t == 1000) herd.add(slime(helper, SlimeSpecies.SLOOMBER, c, 0, 0));   // last of all, it puts the others to sleep
            for (BaseSlimeEntity s : herd) {
                if (!s.isAlive()) continue;
                if (t % 300 == 0) s.setAgitation(t % 600 == 0 ? 0 : 80);
                if (s.behaviour.daze <= 0) out.remove(s);
                else if (out.add(s)) dazed++;
                boolean was = s.behaviour.moving();
                s.tickCount++;
                s.tick();
                if (s.behaviour.moving() && !was) moves.merge(s, 1, Integer::sum);
                if (Math.abs(s.getX() - c.getX()) > R - 1 || Math.abs(s.getZ() - c.getZ()) > R - 1 || s.getY() < c.getY() - 1) {
                    s.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
                    s.setDeltaMovement(Vec3.ZERO);
                }
            }
        }
        herd.forEach(Entity::discard);
        // Hunter Largos turn feral at once when nobody feeds them, and a feral Largo only hunts.
        // Only Rocks (every 4.5 to 9 seconds, so two are certain) and Cottons move by themselves here, Hunters and Ringtails need a rancher to leap at. In the 1000 ticks before the Sloomber comes the first
        // dash may take 400 ticks to come, flashes cost up to 60 of every 240 and the crowd its cues: one dash each is certain, two are not.
        List<String> quiet = new ArrayList<>();
        for (BaseSlimeEntity s : herd) {
            int least = s instanceof LargoSlimeEntity && s.hasSpecies(SlimeSpecies.HUNTER) ? 0 : s.hasSpecies(SlimeSpecies.ROCK) ? 2 : s.hasSpecies(SlimeSpecies.COTTON) ? 1 : 0;
            if (moves.getOrDefault(s, 0) < least) quiet.add(s.getSpecies() + " " + moves.getOrDefault(s, 0) + " of " + least);
        }
        int all60 = moves.values().stream().mapToInt(Integer::intValue).sum();
        com.pryuan.mcslime.McSlimeMod.LOGGER.info("[slime behaviours] one minute: {} moves, {} dazed", all60, dazed);
        if (!quiet.isEmpty() || dazed < 2) { helper.fail("too quiet: " + all60 + " moves, " + dazed + " dazed; " + String.join(", ", quiet)); return; }
        helper.succeed();
    }
}
