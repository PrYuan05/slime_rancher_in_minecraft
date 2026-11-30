package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Tarr: hostile rainbow-tar slime formed when a Largo eats a 3rd distinct plort.
 * - Never destroys player blocks!
 * - Largo-sized (1.8x normal slime) with wide-open chomping bite animation when lunging/attacking/devouring
 * - Weak to water (Vacpack water stream or water contact quickly extinguishes it)
 */
public class TarrSlimeEntity extends PathfinderMob {
    public static final int BITE_DURATION_TICKS = 14;
    private static final EntityDataAccessor<Integer> DATA_BITE_TICKS =
            SynchedEntityData.defineId(TarrSlimeEntity.class, EntityDataSerializers.INT);

    private int hungerDecayTicks = 0;
    private int prevBiteTicks = 0;

    public TarrSlimeEntity(EntityType<? extends TarrSlimeEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BITE_TICKS, 0);
    }

    public void triggerBite() {
        this.entityData.set(DATA_BITE_TICKS, BITE_DURATION_TICKS);
    }

    public void setBiteTicks(int ticks) {
        this.entityData.set(DATA_BITE_TICKS, Math.max(0, ticks));
    }

    public int getBiteTicks() {
        return this.entityData.get(DATA_BITE_TICKS);
    }

    /**
     * Smooth 0..1 chomping jaw openness: opens wide fast, holds gaping maw, snaps shut.
     */
    public float getBiteOpen01(float partialTick) {
        int cur = getBiteTicks();
        if (cur <= 0 && prevBiteTicks <= 0) return 0.0F;
        float t = prevBiteTicks + (cur - prevBiteTicks) * partialTick;
        float elapsed = BITE_DURATION_TICKS - t;
        if (elapsed <= 0.0F || elapsed >= BITE_DURATION_TICKS) return 0.0F;
        if (elapsed < 3.5F) {
            float u = elapsed / 3.5F;
            return u * u * (3.0F - 2.0F * u);
        }
        if (elapsed < 9.5F) {
            return 1.0F;
        }
        float u = 1.0F - (elapsed - 9.5F) / (BITE_DURATION_TICKS - 9.5F);
        return Math.max(0.0F, u * u * (3.0F - 2.0F * u));
    }

    public static AttributeSupplier.Builder createTarrAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 18.0D)
                .add(Attributes.SCALE, 1.8D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2D, true));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, BaseSlimeEntity.class, true));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, SRChickenEntity.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Slimes are bouncy: no fall damage. */
    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        triggerBite();
        return super.doHurtTarget(level, target);
    }

    /**
     * Called when splashed by Vacpack Water Tank or water bottles.
     */
    public void splashWithWater() {
        if (this.level() instanceof ServerLevel serverLevel) {
            this.hurtServer(serverLevel, damageSources().drown(), 12.0F);
            serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.6, getZ(), 12, 0.4, 0.4, 0.4, 0.08);
            playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.1F);
        }
    }

    @Override
    public void tick() {
        prevBiteTicks = getBiteTicks();
        super.tick();
        if (this.level().isClientSide()) {
            if (random.nextInt(4) == 0) {
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.9, getZ(), 0, 0.03, 0);
            }
            return;
        }
        if (!this.isNoAi()) {
            com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceForMob(this, this.tickCount < 20);
        }

        // pounce: when chasing a target on the ground, lunge forward with a hop now and then
        LivingEntity chase = getTarget();
        if (chase != null && chase.isAlive() && this.onGround() && !isNoAi() && this.tickCount % 24 == 0) {
            double dsq = distanceToSqr(chase);
            if (dsq > 2.0D && dsq < 64.0D) {
                net.minecraft.world.phys.Vec3 d = chase.position().subtract(this.position());
                double len = Math.sqrt(dsq);
                this.setDeltaMovement(d.x / len * 0.5D, 0.42D, d.z / len * 0.5D);
                this.needsSync = true;
                triggerBite();
            }
        }

        int bt = getBiteTicks();
        if (bt > 0 && !isNoAi()) {
            this.entityData.set(DATA_BITE_TICKS, bt - 1);
        } else if (bt == 0 && !isNoAi()) {
            LivingEntity tgt = getTarget();
            if (tgt != null && tgt.isAlive() && distanceToSqr(tgt) < 12.25D && this.tickCount % 22 == 0) {
                triggerBite();
            }
        }

        ServerLevel serverLevel = (ServerLevel) this.level();

        // Water rapidly destroys The Tarr
        if (this.isInWaterOrRain() && this.tickCount % 10 == 0) {
            splashWithWater();
        }

        // Devour adjacent pure/largo slimes and replicate (capped at 6 nearby Tarrs)
        if (this.tickCount % 15 == 0) {
            List<BaseSlimeEntity> victims = serverLevel.getEntitiesOfClass(BaseSlimeEntity.class, getBoundingBox().inflate(1.1D));
            if (!victims.isEmpty()) {
                LivingEntity victim = victims.getFirst();
                victim.discard();
                triggerBite();
                hungerDecayTicks = 0;
                playSound(SoundEvents.GENERIC_EAT.value(), 1.1F, 0.6F);
                int nearbyTarrs = serverLevel.getEntitiesOfClass(TarrSlimeEntity.class, getBoundingBox().inflate(16.0D)).size();
                if (nearbyTarrs < 6) {
                    TarrSlimeEntity clone = McSlimeEntities.TARR_SLIME.get().create(serverLevel, EntitySpawnReason.REINFORCEMENT);
                    if (clone != null) {
                        clone.setPos(getX() + (random.nextDouble() - 0.5), getY() + 0.3, getZ() + (random.nextDouble() - 0.5));
                        serverLevel.addFreshEntity(clone);
                    }
                }
            }
        }

        // Slowly decays in direct sunlight if unfed
        hungerDecayTicks++;
        if (serverLevel.canSeeSky(blockPosition()) && !serverLevel.isDarkOutside() && hungerDecayTicks > 400 && this.tickCount % 40 == 0) {
            this.hurtServer(serverLevel, damageSources().onFire(), 2.0F);
        }
    }
}
