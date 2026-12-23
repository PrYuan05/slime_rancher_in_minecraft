package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.SlimeAbilities;
import com.pryuan.mcslime.entity.slime.SlimeBehaviours;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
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

    /** Makes it start its next dash or pounce as soon as it can. */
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

    // ------------------------------------------------------------------ tests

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
                int gone = 0, dashes = 0;
                for (int k = 0; k < (round == 0 ? 60 : 20); k++) {
                    double dx = round == 0 ? (k % 12) * 1.83D - 10 : k % 5 - 2, dz = round == 0 ? (k / 12) * 4.27D - 8.5D : k / 5 - 2;
                    BaseSlimeEntity s = make(helper, SlimeSpecies.COTTON, large, c, dx, dz);
                    for (int i = 0; i < 100 && !s.behaviour.moving(); i++) { s.behaviour.hurry(); drive(helper, s, 1); }
                    if (s.behaviour.moving()) dashes++;
                    drive(helper, s, SlimeBehaviours.WIND_UP + SlimeBehaviours.DASH_TICKS + 30);
                    if (round == 0 ? fell(s, c) : escaped(s, c)) gone++;
                    s.discard();
                }
                if (gone > 0) bad.add((large ? "Largo: " : "Cotton: ") + gone + " of " + dashes + " dashes ended " + (round == 0 ? "off the island" : "outside the pen"));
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

    /** Water holds a Quantum's swaps and a Mosaic's glints back for exactly 20 seconds, and nobody else's powers; afterwards a Quantum swaps places again. */
    static void water(GameTestHelper helper) { in(helper, 6, c -> water(helper, c)); }

    private static void water(GameTestHelper helper, BlockPos c) {
        ServerLevel level = helper.getLevel();
        for (SlimeSpecies species : List.of(SlimeSpecies.MOSAIC, SlimeSpecies.PINK, SlimeSpecies.BOOM, SlimeSpecies.RAD, SlimeSpecies.QUANTUM)) {
            BaseSlimeEntity s = slime(helper, species, c, 0, 0);
            s.splashWithWater();
            boolean holds = species == SlimeSpecies.QUANTUM || species == SlimeSpecies.MOSAIC;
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

    /** Every species with a new behaviour, and Largos of them, lives through a minute in company without an error. */
    static void minute(GameTestHelper helper) { in(helper, 10, c -> minute(helper, c)); }

    private static void minute(GameTestHelper helper, BlockPos c) {
        List<SlimeSpecies> all = List.of(SlimeSpecies.QUANTUM, SlimeSpecies.ANGLER, SlimeSpecies.COTTON, SlimeSpecies.HUNTER, SlimeSpecies.RINGTAIL,
                SlimeSpecies.SABER, SlimeSpecies.FLUTTER, SlimeSpecies.BATTY, SlimeSpecies.DERVISH, SlimeSpecies.MOSAIC);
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
        // Only Cottons move by themselves here, Hunters and Ringtails need a rancher to leap at. In the 1000 ticks before the Sloomber comes the first
        // dash may take 400 ticks to come, flashes cost up to 60 of every 240 and the crowd its cues: one each is certain, two are not.
        List<String> quiet = new ArrayList<>();
        for (BaseSlimeEntity s : herd) {
            int least = s.hasSpecies(SlimeSpecies.COTTON) ? 1 : 0;
            if (moves.getOrDefault(s, 0) < least) quiet.add(s.getSpecies() + " " + moves.getOrDefault(s, 0) + " of " + least);
        }
        int all60 = moves.values().stream().mapToInt(Integer::intValue).sum();
        com.pryuan.mcslime.McSlimeMod.LOGGER.info("[slime behaviours] one minute: {} moves, {} dazed", all60, dazed);
        if (!quiet.isEmpty() || dazed < 2) { helper.fail("too quiet: " + all60 + " moves, " + dazed + " dazed; " + String.join(", ", quiet)); return; }
        helper.succeed();
    }
}
