package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Species abilities and ambient particles. Uses {@link BaseSlimeEntity#hasSpecies} so Largos get both
 * halves' abilities. All particles are the mod's own (McSlimeParticles), not vanilla ones.
 */
public final class SlimeAbilities {

    private static boolean every(BaseSlimeEntity s, int period) {
        return (s.tickCount + s.getId() * 7) % period == 0;
    }

    // ------------------------------------------------------------------ server
    public static void tick(BaseSlimeEntity s, ServerLevel level) {
        if (s.hasSpecies(SlimeSpecies.BOOM) && every(s, 260)) boomShockwave(s, level);
        if (s.hasSpecies(SlimeSpecies.RAD) && every(s, 100)) radGlow(s, level);
        if (s.hasSpecies(SlimeSpecies.CRYSTAL) && !s.isCompanionMode() && every(s, 10)) crystalPrick(s, level);
        if (s.hasSpecies(SlimeSpecies.TANGLE) && s.isHungry() && every(s, 8)) tanglePull(s, level);
        if (s.hasSpecies(SlimeSpecies.DERVISH) && every(s, 120)) dervishWhirl(s, level);
        if (every(s, 100) && s.getAgitation() > 0 && com.pryuan.mcslime.ranch.CorralZoneSavedData.isUnderSolarShield(level, s)) {
            s.setAgitation(s.getAgitation() - 2);   // Solar Shield: shaded slimes calm down
        }
        if (s.hasSpecies(SlimeSpecies.QUANTUM) && (s.isHungry() || s.getAgitation() >= 50) && every(s, 70)
                && s.getRandom().nextInt(3) == 0) quantumPhase(s, level);
    }

    /** Boom: harmless shockwave that knocks nearby creatures back (no block damage). */
    public static void boomShockwave(BaseSlimeEntity s, ServerLevel level) {
        Vec3 c = s.position().add(0, 0.4, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(4.0D), e -> e != s)) {
            Vec3 d = e.position().subtract(s.position());
            double len = Math.max(0.3D, d.length());
            double k = (4.5D - len) / 4.5D;
            if (k <= 0) continue;
            e.push(d.x / len * 0.9D * k, 0.35D * k, d.z / len * 0.9D * k);
            e.needsSync = true;
        }
        level.sendParticles(McSlimeParticles.SHOCKWAVE.get(), c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(McSlimeParticles.BOOM_SPARK.get(), c.x, c.y, c.z, 14, 0.3, 0.2, 0.3, 0.25);
        s.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.5F);
    }

    /** Rad: nearby creatures glow for a moment; agitated Rads also make players queasy. */
    private static void radGlow(BaseSlimeEntity s, ServerLevel level) {
        boolean agitated = s.getAgitation() >= 50;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(4.0D),
                e -> e != s && !(e instanceof BaseSlimeEntity))) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
            if (agitated && e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, true));
        }
        level.sendParticles(McSlimeParticles.RAD_MOTE.get(), s.getX(), s.getY() + 0.5, s.getZ(), 10, 1.2, 0.5, 1.2, 0.01);
    }

    /** Crystal: bumping into a (non-companion) Crystal slime pricks. */
    private static void crystalPrick(BaseSlimeEntity s, ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(0.15D),
                e -> e != s && !(e instanceof BaseSlimeEntity))) {
            e.hurtServer(level, s.damageSources().cactus(), 1.0F);
            level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), e.getX(), e.getY() + 0.6, e.getZ(), 5, 0.25, 0.3, 0.25, 0);
        }
    }

    /** Tangle: when hungry, its vines reel edible items within 6.5 blocks toward it. */
    private static void tanglePull(BaseSlimeEntity s, ServerLevel level) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(6.5D),
                it -> s.canEatItem(it.getItem()));
        for (ItemEntity it : items) {
            Vec3 d = s.position().add(0, 0.3, 0).subtract(it.position());
            double len = d.length();
            if (len < 0.8D) continue;
            it.setDeltaMovement(it.getDeltaMovement().add(d.scale(0.11D / len)).add(0, 0.04, 0));
            Vec3 mid = it.position().add(d.scale(0.5D));
            level.sendParticles(McSlimeParticles.PETAL.get(), mid.x, mid.y + 0.2, mid.z, 1, 0.1, 0.1, 0.1, 0);
        }
    }

    /** Dervish: spins up a little whirlwind that lifts nearby loose items. */
    public static void dervishWhirl(BaseSlimeEntity s, ServerLevel level) {
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(4.0D))) {
            Vec3 d = it.position().subtract(s.position());
            Vec3 tangent = new Vec3(-d.z, 0, d.x).normalize().scale(0.18D);
            it.setDeltaMovement(it.getDeltaMovement().add(tangent).add(0, 0.32D, 0));
        }
        TORNADO.put(s, 40);                       // the tornado keeps spinning for 2 s (tickTornado)
        s.playSound(SoundEvents.BREEZE_WHIRL, 0.8F, 1.1F);
    }

    private static final java.util.Map<BaseSlimeEntity, Integer> TORNADO = new java.util.WeakHashMap<>();

    /**
     * Dervish tornado: three interleaved helices of wind streaks (like a twisted rope) climbing ~4 blocks,
     * narrow at the ground and flaring at the top, rotating every tick; dense at the bottom, gusts flung outward.
     */
    public static void tickTornado(BaseSlimeEntity s, ServerLevel level) {
        Integer left = TORNADO.get(s);
        if (left == null) return;
        if (left <= 0) { TORNADO.remove(s); return; }
        TORNADO.put(s, left - 1);
        double spin = (40 - left) * 0.45D;
        double sc = s.getScale();
        for (int strand = 0; strand < 3; strand++) {
            for (int i = 0; i < 16; i++) {
                double h = i * 0.25D * sc;
                double a = spin + strand * (Math.PI * 2 / 3) + h * 2.2D;
                double r = (0.35D + h * 0.38D) * sc;
                double x = s.getX() + Math.cos(a) * r, z = s.getZ() + Math.sin(a) * r;
                // tangential + upward motion: streaks swirl round and climb
                level.sendParticles(McSlimeParticles.WIND.get(), x, s.getY() + 0.1 + h, z, 0,
                        -Math.sin(a) * 0.22, 0.09, Math.cos(a) * 0.22, 1.0);
            }
        }
        // the funnel lifts: the Dervish rides up its own tornado, nearby creatures get swept round and up
        double base = s.getY();
        Vec3 sv = s.getDeltaMovement();
        double lift = left > 12 ? 0.12D : 0.0D;                  // last 0.6 s: let go, drift back down
        s.setDeltaMovement(sv.x * 0.6D, Math.max(sv.y, lift), sv.z * 0.6D);
        s.setYRot(s.getYRot() + 25.0F);
        s.yBodyRot = s.getYRot();
        s.resetFallDistance();
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                s.getBoundingBox().inflate(3.5D, 3.0D, 3.5D), e -> e != s && e.isAlive() && !e.isSpectator())) {
            if (e instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() && pl.getAbilities().flying)) continue;
            Vec3 d = e.position().subtract(s.position());
            double dist = Math.max(0.5D, Math.sqrt(d.x * d.x + d.z * d.z));
            Vec3 tangent = new Vec3(-d.z, 0, d.x).scale(1.0D / dist);
            Vec3 inward = new Vec3(-d.x, 0, -d.z).scale(1.0D / dist);
            boolean player = e instanceof net.minecraft.world.entity.player.Player;
            double up = left > 12 && e.getY() < base + 3.0D ? (player ? 0.08D : 0.11D) : 0.0D;
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.7D + tangent.x * 0.22D + inward.x * 0.05D, Math.max(v.y, up), v.z * 0.7D + tangent.z * 0.22D + inward.z * 0.05D);
            e.needsSync = true;
            e.resetFallDistance();
            if (left == 1 && !(e instanceof BaseSlimeEntity)) {   // set them down gently
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 50, 0, false, false));
            }
        }
        s.needsSync = true;

        if (left % 4 == 0) {                      // dust kicked up at the base, gusts thrown off the top
            level.sendParticles(McSlimeParticles.WIND.get(), s.getX(), s.getY() + 0.15, s.getZ(), 6, 0.5 * sc, 0.05, 0.5 * sc, 0.06);
            level.sendParticles(McSlimeParticles.WIND.get(), s.getX(), s.getY() + 3.8 * sc, s.getZ(), 4, 1.2 * sc, 0.2, 1.2 * sc, 0.12);
        }
    }

    /** Quantum: when hungry or agitated, phases a few blocks away (leaves its afterimage behind). */
    private static void quantumPhase(BaseSlimeEntity s, ServerLevel level) {
        Vec3 from = s.position();
        for (int tries = 0; tries < 8; tries++) {
            double x = s.getX() + (s.getRandom().nextDouble() - 0.5D) * 6.0D;
            double z = s.getZ() + (s.getRandom().nextDouble() - 0.5D) * 6.0D;
            if (s.randomTeleport(x, s.getY(), z, false, st -> true)) {
                level.sendParticles(McSlimeParticles.QUANTUM.get(), from.x, from.y + 0.4, from.z, 10, 0.3, 0.3, 0.3, 0.02);
                level.sendParticles(McSlimeParticles.QUANTUM.get(), s.getX(), s.getY() + 0.4, s.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
                s.playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 0.4F, 1.6F);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ client ambience
    /** Called every client tick: species ambience + jelly splat on landing. */
    public static void clientTick(BaseSlimeEntity s, boolean justLanded) {
        Level level = s.level();
        var r = s.getRandom();
        double scale = s.getScale();
        double x = s.getX(), y = s.getY(), z = s.getZ();
        double top = y + 0.75D * scale;
        double w = 0.35D * scale;
        if (justLanded) {
            ColorParticleOption goo = ColorParticleOption.create(McSlimeParticles.GOO.get(), s.getSpecies().getOuterColor());
            for (int i = 0; i < 4; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                level.addParticle(goo, x + Math.cos(a) * w, y + 0.1, z + Math.sin(a) * w,
                        Math.cos(a) * 0.08, 0.12 + r.nextDouble() * 0.06, Math.sin(a) * 0.08);
            }
        }
        if (s.isRadiant() && r.nextInt(5) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * 0.9 * scale, y + r.nextDouble() * scale,
                    z + (r.nextDouble() - 0.5) * 0.9 * scale, 0, 0.015, 0);
        }
        if (s.hasSpecies(SlimeSpecies.FIRE) && r.nextInt(3) == 0) {
            level.addParticle(McSlimeParticles.EMBER.get(), x + (r.nextDouble() - 0.5) * w * 2, top, z + (r.nextDouble() - 0.5) * w * 2,
                    0, 0.03 + r.nextDouble() * 0.02, 0);
        }
        if (s.hasSpecies(SlimeSpecies.BOOM) && r.nextInt(18) == 0) {
            level.addParticle(McSlimeParticles.BOOM_SPARK.get(), x + (r.nextDouble() - 0.5) * w * 2, y + 0.5 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2, (r.nextDouble() - 0.5) * 0.1, 0.1, (r.nextDouble() - 0.5) * 0.1);
        }
        if (s.hasSpecies(SlimeSpecies.RAD) && r.nextInt(6) == 0) {
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(McSlimeParticles.RAD_MOTE.get(), x + Math.cos(a) * w * 1.8, y + r.nextDouble() * scale,
                    z + Math.sin(a) * w * 1.8, 0, 0.01, 0);
        }
        if (s.hasSpecies(SlimeSpecies.CRYSTAL) && r.nextInt(12) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * w * 2.2, y + r.nextDouble() * 0.9 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.2, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.MOSAIC) && r.nextInt(9) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * 1.1 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.TWIN) && r.nextInt(14) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * w * 3, y + 0.4 * scale + r.nextDouble() * 0.6 * scale,
                    z + (r.nextDouble() - 0.5) * w * 3, 0, 0.005, 0);
        }
        if (s.hasSpecies(SlimeSpecies.TANGLE) && r.nextInt(45) == 0) {
            level.addParticle(McSlimeParticles.PETAL.get(), x, top + 0.1, z, (r.nextDouble() - 0.5) * 0.05, 0.02, (r.nextDouble() - 0.5) * 0.05);
        }
        if (s.hasSpecies(SlimeSpecies.DERVISH)) {
            // a constant little cyclone around its base: three strands per tick spiralling up
            for (int k = 0; k < 3; k++) {
                double a = (s.tickCount * 0.55D + k * Math.PI * 2 / 3) % (Math.PI * 2);
                double h = r.nextDouble() * 0.9D * scale;
                double rad = w * (1.6D + h * 1.2D);
                level.addParticle(McSlimeParticles.WIND.get(), x + Math.cos(a) * rad, y + 0.05 + h, z + Math.sin(a) * rad,
                        -Math.sin(a) * 0.09, 0.035, Math.cos(a) * 0.09);
            }
        }
        if (s.hasSpecies(SlimeSpecies.QUANTUM) && r.nextInt(10) == 0) {
            level.addParticle(McSlimeParticles.QUANTUM.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.SLOOMBER) && s.getExpression() == SlimeExpression.SLEEPING && r.nextInt(25) == 0) {
            level.addParticle(McSlimeParticles.DREAM.get(), x + 0.2 * scale, top + 0.1, z, 0, 0.012, 0);
        }
        if (s.hasSpecies(SlimeSpecies.HONEY) && r.nextInt(30) == 0) {
            level.addParticle(McSlimeParticles.HONEY_DRIP.get(), x + (r.nextDouble() - 0.5) * w * 1.6, y + 0.3 * scale,
                    z + (r.nextDouble() - 0.5) * w * 1.6, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.PHOSPHOR) && r.nextInt(level.isDarkOutside() ? 4 : 12) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * 1.1 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0.01, 0);
        }
    }

    private SlimeAbilities() {}
}
