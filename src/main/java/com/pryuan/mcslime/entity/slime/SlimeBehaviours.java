package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * SR2 behaviours the slimes still lacked (wiki copy in docs/reference, docs/SLIME_COMPENDIUM.md): Cotton's straight-line dash,
 * Rock's rolls and spikes, pounces, dazing flashes and blasts, water that holds a power back, the Ringtail that never stops eating...
 * Server side only; it plays the animations and sounds that were already there. One SR hour is one minute here.
 * "wiki" marks a number the wiki gives, the others are ours.
 */
public final class SlimeBehaviours {
    /** wiki: water halts Boom explosions, Rad auras and Quantum swaps for 20 seconds. */
    public static final int WATER_PAUSE = 400;
    /** wiki: a well fed Boom takes up to three times as long to explode as a starved one. */
    public static final int BOOM_STARVED = 200, BOOM_FED = 600;
    public static final int BOOM_DAZE = 50, FLASH_DAZE = 60;
    /** After a flash a slime's eyes are used to it for a while, or a corral of Anglers would never wake up again. */
    public static final int FLASH_REST = 240;
    public static final int WIND_UP = 18, DASH_TICKS = 60, REV_TICKS = 11, ROLL_TICKS = 33, POUNCE_TICKS = 30;
    /** Blocks per tick: about what two turns of the rolling animation cover. */
    public static final double ROLL_SPEED = 0.28D;
    /** From further away than this a pounce would fall short of its target. */
    public static final double POUNCE_RANGE = 5.0D;
    /** How high above its start a leap with wall kicks may take a Saber. */
    public static final double MAX_CLIMB = 1.5D;
    public static final int NECTAR_AURA = 1200;
    /** Ticks in Rad auras before it starts to hurt. */
    public static final int RAD_LIMIT = 200;

    private enum Move { NONE, DASH, ROLL, POUNCE }

    /** What one slime is in the middle of (server side, not saved). */
    public static final class State {
        /** Dazed: it neither hops nor eats nor uses its powers. */
        public int daze = 0;
        /** Soaked: its power is held back. */
        public int waterPause = 0;
        /** Boom: ticks to the next explosion (-1 = not counting yet). */
        public int boomFuse = -1;
        /** Angler: ticks to the next flash (-1 = not counting yet). */
        public int flashIn = -1;
        /** No flash dazes it again before this has run out. */
        public int flashRest = 0;
        /** Flutter: ticks of rainbow aura left after a meal of nectar. */
        public int aura = 0;
        /** Saber: how often it may still kick off a wall in this leap. */
        public int wallKicks = 0;
        private int prey = -1, leapAge = 0, roarRest = 0;
        private double leapY = 0.0D;
        private boolean dark = false;
        private Move move = Move.NONE;
        private int next = -1, wind = 0, left = 0, clock = 0, target = -1;
        private boolean touched = false;
        /** Where its last dash hop began (null = none yet). */
        private Vec3 hopFrom = null;
        /** Who this roll has knocked aside already. */
        private final java.util.Set<Entity> bumped = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        private Vec3 dir = Vec3.ZERO;
        private int gazeAt = -1, gazeTicks = 0, gazeRest = 60;
        /** Ticks since it left the ground in a move that raises dust when it comes down (-1 = none). */
        private int air = -1;
        private boolean hidden = false;

        /** Winding up for, or in the middle of, a dash, a roll or a pounce. */
        public boolean moving() { return move != Move.NONE; }
        public boolean windingUp() { return wind > 0; }
        /** For tests: start the next move at once. */
        public void hurry() { next = 1; }
        /** A dash or a roll ends where a corral wall stops it, in the air as well: or it would hop at the wall once more after landing. */
        public void atCorralWall() { if ((move == Move.DASH || move == Move.ROLL) && wind <= 0) left = Math.min(left, 1); }
        /** Tests: the way it dashes or rolls. */
        public void aim(Vec3 way) { dir = way.normalize(); }
        public Vec3 heading() { return dir; }
    }

    private static boolean every(BaseSlimeEntity s, int period) {
        return (s.tickCount + s.getId() * 7) % period == 0;
    }

    private static boolean upset(BaseSlimeEntity s) { return s.getAgitation() >= 50; }

    /** Pushes someone; a player moves on their own client, which has to be told. */
    static void shove(Entity e, double x, double y, double z) {
        e.push(x, y, z);
        e.needsSync = true;
        if (e instanceof Player) e.syncVelocity = true;
    }

    /** A corral wall is no block, so a roll or a dash never sees it: true when one is in the way of the step it was just given, which then ends there. */
    private static boolean held(BaseSlimeEntity s) {
        return s.tickCount >= 20 && CorralZoneSavedData.shortenStep(s, false);
    }

    // ------------------------------------------------------------------ called by SlimeAbilities / BaseSlimeEntity

    public static void tick(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (b.waterPause > 0) {
            b.waterPause--;
            if (every(s, 15)) level.sendParticles(ParticleTypes.DRIPPING_WATER, s.getX(), s.getY() + s.getBbHeight(), s.getZ(), 1, 0.25, 0.1, 0.25, 0);
        }
        if (s.hasSpecies(SlimeSpecies.BOOM)) tickBoom(s, level);
        if (s.hasSpecies(SlimeSpecies.ROCK) && every(s, 10)) rockSpikes(s, level);
        if (b.flashRest > 0) b.flashRest--;
        if (s.hasSpecies(SlimeSpecies.ANGLER)) tickFlash(s, level);
        if (s.hasSpecies(SlimeSpecies.SABER)) tickSaber(s, level);
        if (s.hasSpecies(SlimeSpecies.RAD) && b.waterPause <= 0 && every(s, 20)) radDose(s, level, level.getGameTime());
        if (b.aura > 0) tickAura(s, level);
        tickMoves(s, level);
    }

    /** Still dazed? Then it sits there and does nothing this tick. */
    static boolean tickDaze(BaseSlimeEntity s) {
        State b = s.behaviour;
        if (b.daze <= 0) return false;
        b.daze--;
        stop(b);
        s.getNavigation().stop();
        s.setExpression(SlimeExpression.SURPRISED);
        if (s.hasWings()) s.setNoGravity(false);   // drops out of the air
        Vec3 v = s.getDeltaMovement();
        if (s.onGround()) s.setDeltaMovement(0.0D, v.y, 0.0D);
        return true;
    }

    public static void daze(BaseSlimeEntity s, int ticks) {
        if (s.isNoAi() || s.isPetrified()) return;
        s.behaviour.daze = Math.max(s.behaviour.daze, ticks);
        if (s.level() instanceof ServerLevel level) level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_SLIME_SHOCK);
    }

    /** The Vacpack pulls it along: no daze and no move of its own holds against that. */
    static void vacuumed(BaseSlimeEntity s) {
        s.behaviour.daze = 0;
        s.behaviour.wallKicks = 0;
        stop(s.behaviour);
    }

    /** Fresh water: explosions, auras, swaps and glints stop for 20 seconds, a rolling Rock slime stops at once. */
    static void splashed(BaseSlimeEntity s) {
        State b = s.behaviour;
        if (b.move == Move.ROLL) stop(b);
        if (!s.hasSpecies(SlimeSpecies.BOOM) && !s.hasSpecies(SlimeSpecies.RAD) && !s.hasSpecies(SlimeSpecies.QUANTUM) && !s.hasSpecies(SlimeSpecies.MOSAIC)) return;
        boolean dry = b.waterPause <= WATER_PAUSE - 20;
        b.waterPause = WATER_PAUSE;
        b.boomFuse = -1;
        if (dry && s.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, s.getX(), s.getY() + 0.6, s.getZ(), 6, 0.3, 0.25, 0.3, 0.02);
            level.sendParticles(ParticleTypes.SPLASH, s.getX(), s.getY() + 0.6, s.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /** wiki: Batty slimes get hungry twice as fast in the dark (a cave, or the night). */
    public static int hungerPace(BaseSlimeEntity s, ServerLevel level) {
        if (!s.hasSpecies(SlimeSpecies.BATTY)) return 1;
        if (every(s, 20)) {
            BlockPos at = s.blockPosition();
            s.behaviour.dark = level.isDarkOutside() || (!level.canSeeSky(at) && level.getMaxLocalRawBrightness(at) < 8);
        }
        return s.behaviour.dark ? 2 : 1;
    }

    /** Out and about at night, when the others sleep: Ringtails are stone by day, Phosphors evaporate in the sun, Batties live in the dark. */
    public static boolean nocturnal(BaseSlimeEntity s) {
        return s.hasSpecies(SlimeSpecies.RINGTAIL) || s.hasSpecies(SlimeSpecies.PHOSPHOR) || s.hasSpecies(SlimeSpecies.BATTY);
    }

    /** wiki: Hunters notice food from further away than other slimes. */
    public static double foodRange(BaseSlimeEntity s, double usual) {
        return s.hasSpecies(SlimeSpecies.HUNTER) ? usual * 2.0D : usual;
    }

    /** wiki: a full Ringtail goes on eating, but makes no plorts from it. */
    static boolean neverFull(BaseSlimeEntity s) { return s.hasSpecies(SlimeSpecies.RINGTAIL); }

    static void ate(BaseSlimeEntity s, ItemStack food) {
        if (!s.hasSpecies(SlimeSpecies.FLUTTER) || food.isEmpty()) return;
        var key = BuiltInRegistries.ITEM.getKey(food.getItem());
        if (SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath()) == SlimeDiet.NECTAR) s.behaviour.aura = NECTAR_AURA;
    }

    // ------------------------------------------------------------------ Boom

    /** Ticks from one explosion to the next, by how well fed it is. */
    public static int boomDelay(BaseSlimeEntity s) {
        return (int) (BOOM_FED - (BOOM_FED - BOOM_STARVED) * s.getHunger() / 100.0D);
    }

    private static void tickBoom(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (b.waterPause > 0) return;
        if (b.boomFuse < 0) b.boomFuse = (int) (boomDelay(s) * (0.85F + s.getRandom().nextFloat() * 0.3F));
        int before = b.boomFuse;
        b.boomFuse -= before > BaseSlimeEntity.BOOM_CHARGE_TICKS && upset(s) && s.tickCount % 3 != 0 ? 2 : 1;   // agitated: 0.6 of the time
        if (before > BaseSlimeEntity.BOOM_CHARGE_TICKS && b.boomFuse <= BaseSlimeEntity.BOOM_CHARGE_TICKS) {
            level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_BOOM_CHARGE);   // 爆炸前預警：裂紋漸亮
        }
        if (b.boomFuse > 0) return;
        b.boomFuse = -1;
        SlimeAbilities.boomShockwave(s, level);
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(4.0D))) {   // wiki: everything in the blast radius flies
            Vec3 d = flat(it.position().subtract(s.position())).scale(0.35D);
            shove(it, d.x, 0.3D, d.z);
        }
        if (s.isCompanionMode()) return;   // it keeps up with its rancher
        for (Player p : level.getEntitiesOfClass(Player.class, s.getBoundingBox().inflate(3.0D))) blast(s, level, p);
        b.daze = BOOM_DAZE;   // wiki: "stunning itself in the process"
    }

    /** At most one heart, less further out; no block is ever broken. */
    private static void blast(BaseSlimeEntity s, ServerLevel level, Player p) {
        float hurt = (float) Mth.clamp((3.4D - p.distanceTo(s)) / 2.2D, 0.0D, 1.0D) * 2.0F;
        if (hurt > 0.2F) hurt(s, level, p, s.damageSources().mobAttack(s), hurt);
    }

    /**
     * Everything a Boom, Rock or Rad costs a rancher goes through here: nothing from a companion, nothing in creative or
     * spectator mode, and by difficulty like a vanilla monster's hit, so nothing in peaceful (cactus and magic damage do
     * not look at the difficulty by themselves).
     */
    private static void hurt(BaseSlimeEntity s, ServerLevel level, Player p, DamageSource source, float amount) {
        if (s.isCompanionMode() || p.isCreative() || p.isSpectator() || p.getAbilities().instabuild) return;
        if (!source.scalesWithDifficulty()) amount = byDifficulty(level.getDifficulty(), amount);
        if (amount > 0) p.hurtServer(level, source, amount);
    }

    /** Vanilla's rule for a monster's hit: up to a heart is the same on easy and normal, half as much again on hard. */
    private static float byDifficulty(Difficulty difficulty, float amount) {
        return switch (difficulty) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(amount / 2.0F + 1.0F, amount);
            case NORMAL -> amount;
            case HARD -> amount * 1.5F;
        };
    }

    // ------------------------------------------------------------------ Rock

    /** Touching its crown pricks the rancher (compendium: half a heart, like a cactus). */
    private static void rockSpikes(BaseSlimeEntity s, ServerLevel level) {
        if (s.isCompanionMode() || s.getVacPullerId() >= 0 || s.behaviour.move == Move.ROLL) return;
        for (Player p : level.getEntitiesOfClass(Player.class, s.getBoundingBox().inflate(0.12D))) hurt(s, level, p, s.damageSources().cactus(), 1.0F);
    }

    // ------------------------------------------------------------------ dust, crumbs, smoke and stars (looks only)

    private static final int DUST = 0xFFD8D2C6, SMOKE = 0xFF8A82A0;

    private static void puff(BaseSlimeEntity s, ServerLevel level, int colour, int count, double up) {
        double w = s.getBbWidth() * 0.3D;
        level.sendParticles(ColorParticleOption.create(McSlimeParticles.DUST.get(), colour), s.getX(), s.getY() + up, s.getZ(), count, w, up * 0.5D, w, 0.03D);
    }

    /** Every tick, dazed or not: tells the clients about a daze, dust where a move comes down, smoke where a Hunter shows itself again. */
    static void tickFx(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (s.isDazed() != b.daze > 0) s.setDazed(b.daze > 0);
        if (b.air >= 0 && ++b.air > 2 && s.onGround()) {
            b.air = -1;
            puff(s, level, DUST, 4, 0.06D);
        }
        if (s.hasSpecies(SlimeSpecies.HUNTER) && b.hidden != s.hasEffect(MobEffects.INVISIBILITY)) {   // vanishes or shows itself again
            b.hidden = !b.hidden;
            puff(s, level, SMOKE, 8, s.getBbHeight() * 0.5D);
        }
    }

    /** Client: the stars of a daze look after themselves once they are there. */
    static void clientFx(BaseSlimeEntity s) {
        if (s.isDazed() && !s.isInvisible() && s.tickCount - s.clientStarsSeen > 3) {
            s.clientStarsSeen = s.tickCount;
            for (int i = 0; i < 3; i++) s.level().addParticle(McSlimeParticles.DAZED_STAR.get(), s.getX(), s.getY() + s.getBbHeight(), s.getZ(), s.getId(), i, 0.0D);
        }
        if (s.clientRockRollTicks > 0 && s.onGround() && s.tickCount % 3 == 0) {   // rolling along, not revving up on the spot
            Vec3 v = s.position().subtract(s.xo, s.yo, s.zo);
            if (v.horizontalDistanceSqr() > 0.01D) {
                s.level().addParticle(ColorParticleOption.create(McSlimeParticles.DUST.get(), DUST), s.getX() - v.x * 1.5D, s.getY() + 0.08D, s.getZ() - v.z * 1.5D, -v.x * 0.1D, 0.02D, -v.z * 0.1D);
            }
        }
    }

    /** Crumbs off the wall it kicks, in that wall's colour. */
    private static void crumbs(BaseSlimeEntity s, ServerLevel level, Vec3 towards) {
        Direction side = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = BlockPos.containing(wallPoint(s, d));
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) continue;
            if (side == null || towards.dot(d.getUnitVec3()) > towards.dot(side.getUnitVec3())) side = d;
        }
        if (side == null) return;
        Vec3 p = wallPoint(s, side);
        BlockPos at = BlockPos.containing(p);
        int colour = level.getBlockState(at).getMapColor(level, at).col;
        Vec3 out = p.subtract(side.getUnitVec3().scale(0.18D));   // on the near side of the wall
        level.sendParticles(ColorParticleOption.create(McSlimeParticles.CHIP.get(), 0xFF000000 | (colour == 0 ? 0xC8C8C8 : colour)), out.x, out.y, out.z, 7, 0.06D, 0.12D, 0.06D, 0.07D);
    }

    private static Vec3 wallPoint(BaseSlimeEntity s, Direction d) {
        return s.position().add(d.getStepX() * (s.getBbWidth() * 0.5D + 0.1D), s.getBbHeight() * 0.4D, d.getStepZ() * (s.getBbWidth() * 0.5D + 0.1D));
    }

    // ------------------------------------------------------------------ Angler

    private static void tickFlash(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (b.flashIn < 0) b.flashIn = 300 + s.getRandom().nextInt(200);
        boolean eager = s.getAgitation() >= 35 || s.hurtTime > 0;
        b.flashIn -= eager ? 3 : 1;
        // its lure is for hunting: hungry and a hen close by, it does not wait
        if (b.flashIn > 20 && b.flashIn < 160 && s.isHungry() && every(s, 20)
                && !level.getEntitiesOfClass(SRChickenEntity.class, s.getBoundingBox().inflate(4.0D)).isEmpty()) b.flashIn = 20;
        if (b.flashIn > 0) return;
        b.flashIn = -1;
        if (!s.isCompanionMode() || eager) anglerFlash(s, level);
    }

    /** wiki: a blinding flash stuns nearby slimes, other Anglers too, and chickens. Monsters are slowed and blinded as before. */
    public static void anglerFlash(BaseSlimeEntity s, ServerLevel level) {
        var box = s.getBoundingBox().inflate(4.5D);
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, box,
                o -> o != s && !o.isAuraAsleep() && !o.isCompanionMode() && o.behaviour.flashRest <= 0)) {
            daze(o, FLASH_DAZE);
            o.behaviour.flashRest = FLASH_REST;
        }
        for (SRChickenEntity hen : level.getEntitiesOfClass(SRChickenEntity.class, box)) {
            hen.getNavigation().stop();
            hen.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FLASH_DAZE, 9, false, false));
        }
        for (Monster m : level.getEntitiesOfClass(Monster.class, box)) {
            m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, true));
            m.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
        }
        level.sendParticles(McSlimeParticles.GLOW.get(), s.getX(), s.getY() + 0.9, s.getZ(), 10, 0.5, 0.4, 0.5, 0.03);
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_ANGLER_FLASH);
        s.playSound(McSlimeSounds.SLIME_ANGLER_CHARGE.get(), 0.5F, 1.0F);
        s.playSound(McSlimeSounds.SLIME_ANGLER_FLASH.get(), 0.75F, 1.0F);
    }

    // ------------------------------------------------------------------ Saber

    private static void tickSaber(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (b.roarRest > 0) b.roarRest--;
        if (every(s, s.isHungry() || s.getAgitation() >= 45 ? 160 : 400) && !s.isCompanionMode()) roar(s, level);
        // wiki: bounces off walls to change direction in midair towards its target
        if (b.wallKicks <= 0) return;
        Entity prey = level.getEntity(b.prey);
        if (prey == null || !prey.isAlive() || ++b.leapAge > 4 && s.onGround()) { b.wallKicks = 0; return; }
        if (s.horizontalCollision && !s.onGround()) {
            b.wallKicks--;
            // like every other hop it stays under a basic 2-block corral wall: only as much jump as is left of 1.5 blocks
            double room = MAX_CLIMB - (s.getY() - b.leapY);
            if (room < 0.2D) { b.wallKicks = 0; return; }
            crumbs(s, level, flat(prey.position().subtract(s.position())));
            leap(s, prey.position(), Math.min(0.40D, Math.sqrt(room / 7.1D)));   // a jump of v goes about 7.1 v² blocks high
            s.playSound(McSlimeSounds.SLIME_BOUNCE.get(), 0.6F, 1.15F);
        }
    }

    /** A leap at prey: it may kick off a wall twice on the way. */
    public static void saberLeap(BaseSlimeEntity s, Entity prey) {
        if (!(s.level() instanceof ServerLevel level) || !groundAlong(s, level, prey.position())) return;
        s.behaviour.prey = prey.getId();
        s.behaviour.wallKicks = 2;
        s.behaviour.leapAge = 0;
        s.behaviour.leapY = s.getY();
        leap(s, prey.position(), 0.42D);
    }

    /** wiki: its roar startles other slimes; they hop away from it and forget the food they were after. */
    public static void roar(BaseSlimeEntity s, ServerLevel level) {
        if (s.behaviour.roarRest > 0) return;
        s.behaviour.roarRest = 80;
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_SABER_ROAR);
        s.playSound(McSlimeSounds.SLIME_SABER_ROAR.get(), 0.75F, 0.95F + s.getRandom().nextFloat() * 0.1F);
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(6.0D),
                o -> o != s && !o.hasSpecies(SlimeSpecies.SABER) && !o.isAuraAsleep() && !o.isPetrified() && !o.isNoAi())) {
            level.broadcastEntityEvent(o, BaseSlimeEntity.EVENT_SLIME_SHOCK);
            o.startSurprised(30);
            o.getNavigation().stop();
            if (!o.onGround() || o.isLiquid()) continue;
            Vec3 away = flat(o.position().subtract(s.position()));
            double k = groundAlong(o, level, o.position().add(away.scale(3.0D))) ? 0.38D : 0.0D;   // at the edge of a drop it only jumps up
            o.setDeltaMovement(away.x * k, 0.34D, away.z * k);
            o.needsSync = true;
        }
    }

    // ------------------------------------------------------------------ Rad

    /** Rancher -> {ticks soaked up, when}. */
    private static final Map<Player, long[]> RAD_DOSE = new WeakHashMap<>();

    /** SR1 wiki: long enough in the aura and it hurts again and again; more Rads fill the meter faster. */
    public static void radDose(BaseSlimeEntity s, ServerLevel level, long now) {
        if (s.isCompanionMode()) return;
        for (Player p : level.getEntitiesOfClass(Player.class, s.getBoundingBox().inflate(3.0D), p -> !p.isSpectator() && !p.getAbilities().instabuild)) {
            if (radDose(RAD_DOSE.computeIfAbsent(p, k -> new long[]{0, now - 20, now - 40}), now)) hurt(s, level, p, s.damageSources().magic(), 1.0F);
        }
    }

    /**
     * One meter per rancher {dose, last time in an aura, last time it hurt}: it fills by the time spent in auras, however many
     * Rads there are, and empties again outside; true when it hurts, every other second at most.
     */
    public static boolean radDose(long[] meter, long now) {
        long since = now - meter[1];
        if (since > 20) meter[0] = Math.max(0, meter[0] - since);
        meter[0] = Math.min(RAD_LIMIT + 200, meter[0] + Math.min(20, since));
        meter[1] = now;
        if (meter[0] < RAD_LIMIT || now - meter[2] < 40) return false;
        meter[2] = now;
        return true;
    }

    // ------------------------------------------------------------------ Flutter

    private static final int[] RAINBOW = {0xFFFF6B6B, 0xFFFFB347, 0xFFFFE66D, 0xFF7BE07B, 0xFF6FD3FF, 0xFFC79BFF};

    /** wiki: after a meal of nectar a rainbow aura takes the agitation out of the slimes around it. */
    private static void tickAura(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (--b.aura % 40 != 0) return;
        s.calmDown(4);
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(6.0D), o -> o != s)) o.calmDown(4);
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_FLUTTER_CALM);
        double turn = b.aura * 0.05D;
        for (int i = 0; i < RAINBOW.length; i++) {
            double a = turn + i * Math.PI * 2 / RAINBOW.length;
            level.sendParticles(ColorParticleOption.create(McSlimeParticles.GOO.get(), RAINBOW[i]),
                    s.getX() + Math.cos(a) * 1.1D, s.getY() + 0.7D, s.getZ() + Math.sin(a) * 1.1D, 0, 0.0D, 0.06D, 0.0D, 1.0D);
        }
    }

    /** wiki: "will occasionally stare at food, a slime, a plort, or the player while flying in place". Where it wants to look, or null. */
    @Nullable
    static Vec3 gaze(BaseSlimeEntity s) {
        if (!s.hasSpecies(SlimeSpecies.FLUTTER) || s.isCompanionMode() || !(s.level() instanceof ServerLevel level)) return null;
        State b = s.behaviour;
        if (b.gazeTicks > 0) {
            b.gazeTicks--;
            Entity e = level.getEntity(b.gazeAt);
            if (e != null && e.isAlive() && e.distanceToSqr(s) < 144.0D) return e.position().add(0.0D, e.getBbHeight() * 0.7D, 0.0D);
            b.gazeTicks = 0;
            return null;
        }
        if (--b.gazeRest > 0) return null;
        b.gazeRest = 60 + s.getRandom().nextInt(80);
        List<Entity> seen = level.getEntities(s, s.getBoundingBox().inflate(7.0D),
                e -> e instanceof Player p ? !p.isSpectator() : e instanceof BaseSlimeEntity || e instanceof ItemEntity);
        if (seen.isEmpty()) return null;
        b.gazeAt = seen.get(s.getRandom().nextInt(seen.size())).getId();
        b.gazeTicks = 80 + s.getRandom().nextInt(40);
        return null;
    }

    // ------------------------------------------------------------------ dashes, rolls, pounces

    private static void stop(State b) {
        b.move = Move.NONE;
        b.wind = 0;
        b.left = 0;
        b.bumped.clear();
    }

    private static int nextMove(BaseSlimeEntity s) {
        var r = s.getRandom();
        double k = upset(s) ? 0.5D : s.isHungry() ? 0.75D : 1.0D;
        int t = Integer.MAX_VALUE;
        if (s.hasSpecies(SlimeSpecies.ROCK)) t = Math.min(t, upset(s) ? 90 : 180);                       // wiki: rolls more often when agitated
        if (s.hasSpecies(SlimeSpecies.COTTON)) t = Math.min(t, (int) (k * (200 + r.nextInt(200))));
        if (s.hasSpecies(SlimeSpecies.HUNTER)) t = Math.min(t, (int) (k * (240 + r.nextInt(200))));
        if (s.hasSpecies(SlimeSpecies.RINGTAIL)) t = Math.min(t, (int) (k * (400 + r.nextInt(400))));
        return t;
    }

    private static void tickMoves(BaseSlimeEntity s, ServerLevel level) {
        State b = s.behaviour;
        if (b.move == Move.NONE) {
            if (!s.hasSpecies(SlimeSpecies.COTTON) && !s.hasSpecies(SlimeSpecies.ROCK) && !s.hasSpecies(SlimeSpecies.HUNTER) && !s.hasSpecies(SlimeSpecies.RINGTAIL)) return;
            if (b.next < 0) b.next = nextMove(s);
            if (--b.next > 0) return;
            boolean free = s.onGround() && !s.isInWater() && !s.chasingFood && s.getGulpItem().isEmpty() && s.getVacPullerId() < 0
                    && !s.isCompanionMode() && !s.isFeral() && !s.isPetrified() && s.getTangleGrab() < 0 && s.hyperChargeTicks <= 0 && s.hyperFlightTicks <= 0;
            b.next = free && choose(s, level) ? -1 : 40;
            return;
        }
        if (s.getVacPullerId() >= 0 || s.isInWater() || s.isPetrified()) { stop(b); return; }
        s.getNavigation().stop();
        s.hopCooldown = Math.max(s.hopCooldown, 8);   // no ordinary hop in between
        b.clock++;
        if (b.move == Move.ROLL && b.clock == REV_TICKS * 2) level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_ROCK_ROLL);   // the animation lasts 22 ticks
        Entity target = b.target < 0 ? null : level.getEntity(b.target);
        if (b.wind > 0) {
            if (b.move == Move.POUNCE && target != null) b.dir = flat(target.position().subtract(s.position()));
            face(s, b.dir);
            Vec3 v = s.getDeltaMovement();
            s.setDeltaMovement(0.0D, v.y, 0.0D);
            if (--b.wind > 0) return;
            if (b.move == Move.POUNCE) {
                if (target == null || !target.isAlive() || !canReach(s, level, target)) { stop(b); return; }
                puff(s, level, DUST, 5, 0.06D);
                b.air = 0;
                leap(s, target.position(), 0.40D);
                s.playSound(McSlimeSounds.SLIME_JUMP.get(), 0.5F, 1.0F);
            } else if (b.move == Move.DASH) {
                s.playSound(McSlimeSounds.SLIME_COTTON_LEAPAWAY.get(), 0.6F, 0.96F + s.getRandom().nextFloat() * 0.08F);
            }
            return;
        }
        if (--b.left <= 0) { stop(b); return; }
        switch (b.move) {
            case DASH -> dash(s, level, b);
            case ROLL -> roll(s, level, b);
            case POUNCE -> {
                if (!b.touched && target != null && s.getBoundingBox().inflate(0.2D).intersects(target.getBoundingBox())) {
                    b.touched = true;   // a playful bump, it does not hurt
                    shove(target, b.dir.x * 0.22D, 0.12D, b.dir.z * 0.22D);
                    s.startHappy(40);
                }
                if (b.left < POUNCE_TICKS - 4 && s.onGround()) stop(b);
            }
            default -> stop(b);
        }
    }

    /** Fast low hops in one straight line; a wall or the edge of a drop ends it. */
    private static void dash(BaseSlimeEntity s, ServerLevel level, State b) {
        if (!s.onGround()) return;
        boolean step = s.blockAhead(b.dir);
        if ((s.horizontalCollision && !step) || !groundAhead(s, level, b.dir)) { stop(b); return; }
        // the last hop got nowhere: too high to climb. Not horizontalCollision: the wall has taken its speed by then, so it is false again on landing.
        if (b.hopFrom != null && s.getY() - b.hopFrom.y < 0.4D && s.position().subtract(b.hopFrom).dot(b.dir) < 0.5D) { stop(b); return; }
        b.hopFrom = s.position();
        b.air = 0;
        s.setDeltaMovement(b.dir.x * 0.48D, step ? BaseSlimeEntity.CLIMB_VY : 0.26D, b.dir.z * 0.48D);
        if (held(s)) { stop(b); return; }
        s.needsSync = true;
        face(s, b.dir);
        s.playSound(McSlimeSounds.SLIME_COTTON_HOP.get(), 0.4F, 1.0F + s.getRandom().nextFloat() * 0.1F);
    }

    /** Rolls along the ground; whoever stands in the way is knocked aside, and a rancher loses a heart. */
    private static void roll(BaseSlimeEntity s, ServerLevel level, State b) {
        if ((s.horizontalCollision && b.left < ROLL_TICKS - 3) || !groundAhead(s, level, b.dir)) { stop(b); return; }
        s.setDeltaMovement(b.dir.x * ROLL_SPEED, s.getDeltaMovement().y, b.dir.z * ROLL_SPEED);
        if (held(s)) { stop(b); return; }
        s.needsSync = true;
        face(s, b.dir);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(0.3D), e -> e != s && e.isAlive() && !e.isSpectator())) {
            if (!b.bumped.add(e)) continue;   // once a roll: a push every tick would add up and throw it over the corral wall
            double lift = e.onGround() ? Math.max(0.0D, 0.22D - Math.max(0.0D, e.getDeltaMovement().y)) : 0.0D;   // aside, never higher than its own hop: two Rocks threw it over a 2-block wall
            shove(e, b.dir.x * 0.45D, lift, b.dir.z * 0.45D);
            if (e instanceof Player p) hurt(s, level, p, s.damageSources().cactus(), 2.0F);
        }
    }

    private static boolean choose(BaseSlimeEntity s, ServerLevel level) {
        List<Move> can = new ArrayList<>();
        Entity prey = null;
        if (s.hasSpecies(SlimeSpecies.ROCK)) can.add(Move.ROLL);
        if (s.hasSpecies(SlimeSpecies.COTTON)) can.add(s.getRandom().nextInt(4) > 0 || (prey = playmate(s, level)) == null ? Move.DASH : Move.POUNCE);
        if (s.hasSpecies(SlimeSpecies.HUNTER) || s.hasSpecies(SlimeSpecies.RINGTAIL)) {
            Player p = level.getNearestPlayer(s, 8.0D);
            if (p != null && !p.isSpectator() && s.hasLineOfSight(p)) {
                if (prey == null) prey = p;
                can.add(Move.POUNCE);
            }
        }
        if (can.isEmpty()) return false;
        Move m = can.get(s.getRandom().nextInt(can.size()));
        if (m == Move.POUNCE && (s.distanceTo(prey) < 1.2F || s.distanceTo(prey) > POUNCE_RANGE || !canReach(s, level, prey))) return false;
        start(s, level, m, prey);
        return true;
    }

    private static void start(BaseSlimeEntity s, ServerLevel level, Move m, @Nullable Entity prey) {
        State b = s.behaviour;
        b.move = m;
        b.clock = 0;
        b.touched = false;
        b.hopFrom = null;
        b.target = m == Move.POUNCE && prey != null ? prey.getId() : -1;
        b.dir = m == Move.POUNCE && prey != null ? flat(prey.position().subtract(s.position())) : clearestHeading(s, level);
        b.wind = m == Move.ROLL ? REV_TICKS : WIND_UP;
        b.left = m == Move.ROLL ? ROLL_TICKS : m == Move.DASH ? DASH_TICKS : POUNCE_TICKS;
        if (m == Move.ROLL) {
            level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_ROCK_ROLL);
            level.sendParticles(ColorParticleOption.create(McSlimeParticles.CHIP.get(), 0xFF8FA0BC), s.getX(), s.getY() + s.getBbHeight() * 0.6D, s.getZ(), 9, 0.22D, 0.15D, 0.22D, 0.09D);   // SR2's FX RockSlimeTransform: fragments
            s.playSound(McSlimeSounds.SLIME_SPIN_ATTACK.get(), 0.70F, 0.92F + s.getRandom().nextFloat() * 0.12F);
            return;
        }
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_TABBY_BOOP);   // the wiggle
        s.setExpression(SlimeExpression.EXCITED);
        SoundEvent wiggle = s.hasSpecies(SlimeSpecies.RINGTAIL) ? McSlimeSounds.SLIME_RINGTAIL_WIGGLE.get() : null;
        if (m == Move.POUNCE && s.hasSpecies(SlimeSpecies.HUNTER)) {   // wiki: invisible while it wiggles
            s.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, WIND_UP + 12, 0, true, false));
            wiggle = McSlimeSounds.SLIME_HUNTER_VANISH.get();
        }
        if (wiggle != null) s.playSound(wiggle, 0.6F, 1.0F);
    }

    /** Wiggles, then leaps at {@code prey}. */
    public static void pounce(BaseSlimeEntity s, ServerLevel level, Entity prey) {
        start(s, level, Move.POUNCE, prey);
    }

    /** Someone to leap at in play: the rancher or another slime. */
    @Nullable
    private static Entity playmate(BaseSlimeEntity s, ServerLevel level) {
        Player p = level.getNearestPlayer(s, 6.0D);
        if (p != null && !p.isSpectator() && s.hasLineOfSight(p)) return p;
        List<BaseSlimeEntity> others = level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(6.0D), o -> o != s && s.distanceTo(o) > 1.5F);
        return others.isEmpty() ? null : others.get(s.getRandom().nextInt(others.size()));
    }

    /** The heading with the most room out of a few random ones (so it does not just smack into the next wall). */
    private static Vec3 clearestHeading(BaseSlimeEntity s, ServerLevel level) {
        Vec3 best = new Vec3(1, 0, 0);
        int most = -1;
        for (int k = 0; k < 6; k++) {
            double a = s.getRandom().nextDouble() * Math.PI * 2.0D;
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            int free = 0;
            for (int i = 1; i <= 8; i++) {
                BlockPos at = BlockPos.containing(s.getX() + d.x * i, s.getY() + 0.5D, s.getZ() + d.z * i);
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !groundBelow(level, at)) break;
                free = i;
            }
            if (free > most) { most = free; best = d; }
        }
        return best;
    }

    /** A pounce at this one comes down on solid ground: no leaps at a rancher in the air or across a gap. */
    private static boolean canReach(BaseSlimeEntity s, ServerLevel level, Entity target) {
        return Math.abs(target.getY() - s.getY()) < 3.0D && groundAlong(s, level, target.position());
    }

    /** Ground all the way to {@code to} and a little further (a leap carries on when it lands). */
    private static boolean groundAlong(BaseSlimeEntity s, ServerLevel level, Vec3 to) {
        Vec3 d = new Vec3(to.x - s.getX(), 0, to.z - s.getZ());
        double far = d.length();
        if (far < 1e-3) return true;
        for (double r = 1.0D; ; r += 1.0D) {
            double at = Math.min(r, far + 1.0D) / far;
            if (!groundBelow(level, BlockPos.containing(s.getX() + d.x * at, s.getY() + 0.5D, s.getZ() + d.z * at))) return false;
            if (r >= far + 1.0D) return true;
        }
    }

    private static boolean groundAhead(BaseSlimeEntity s, ServerLevel level, Vec3 dir) {
        for (double r = 1.2D; r < 2.5D; r += 1.2D) {   // one dash hop is about 1.8 blocks long
            if (!groundBelow(level, BlockPos.containing(s.getX() + dir.x * r, s.getY() + 0.5D, s.getZ() + dir.z * r))) return false;
        }
        return true;
    }

    /** Something to stand on within four blocks below: slimes do not race off an island's edge. */
    private static boolean groundBelow(ServerLevel level, BlockPos at) {
        for (int i = 0; i <= 4; i++) {
            BlockPos p = at.below(i);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return true;
        }
        return false;
    }

    /** One jump that comes down about where the target stands. */
    private static void leap(BaseSlimeEntity s, Vec3 to, double up) {
        Vec3 d = new Vec3(to.x - s.getX(), 0, to.z - s.getZ());
        double far = d.length();
        Vec3 v = far < 1e-3 ? Vec3.ZERO : d.scale(Math.min(0.85D, far / 4.4D) / far);
        s.setDeltaMovement(v.x, up, v.z);
        s.needsSync = true;
        face(s, v);
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : f.normalize();
    }

    static void face(BaseSlimeEntity s, Vec3 dir) {
        if (dir.horizontalDistanceSqr() < 1e-6) return;
        float yaw = (float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90.0F;
        s.setYRot(yaw);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
    }

    private SlimeBehaviours() {}
}
