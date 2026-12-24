package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
public class TarrSlimeEntity extends PathfinderMob implements SlimeHopMoveControl.Hopper, SlimeRoom.Body {
    public static final int BITE_DURATION_TICKS = 14;
    private static final EntityDataAccessor<Integer> DATA_BITE_TICKS =
            SynchedEntityData.defineId(TarrSlimeEntity.class, EntityDataSerializers.INT);

    private int hungerDecayTicks = 0;
    private int prevBiteTicks = 0;
    private net.minecraft.world.phys.Vec3 hopTarget = null;
    private double hopSpeed = 0.0D;
    private int hopCooldown = 10;

    public TarrSlimeEntity(EntityType<? extends TarrSlimeEntity> type, Level level) {
        super(type, level);
        this.moveControl = new SlimeHopMoveControl(this, this);
        this.refreshDimensions();   // the default SCALE counts for the hitbox too (see BaseSlimeEntity)
    }

    private boolean cramped;
    @Override public boolean cramped() { return cramped; }
    @Override public void setCramped(boolean cramped) { this.cramped = cramped; }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var d = super.getDefaultDimensions(pose);
        return cramped ? d.scale(1.0F / getScale()) : d;   // getDimensions multiplies by the scale: this leaves the bare size
    }

    @Override
    public void setHopTarget(net.minecraft.world.phys.Vec3 target, double speed) {
        this.hopTarget = target;
        this.hopSpeed = speed;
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

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, BaseSlimeEntity.class, true,
                (target, lvl) -> !(target instanceof BaseSlimeEntity b && (b.getSpecies().isRareWild() || b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW))));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, SRChickenEntity.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Slimes are bouncy: no fall damage, heavy splat on high drops. */
    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        if (!this.level().isClientSide() && fallDistance > 1.8D) {
            playSound(McSlimeSounds.SLIME_SPLAT_HEAVY.get(), 0.75F, 0.82F + random.nextFloat() * 0.12F);
        }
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
            playSound(McSlimeSounds.TARR_FEAR.get(), 1.0F, 1.0F);
        }
    }

    @Override
    public void tick() {
        prevBiteTicks = getBiteTicks();
        if (this.level() instanceof ServerLevel here) SlimeRoom.tick(this, here);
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

        // Hop-driven movement (no horizontal sliding): aggressive leaps when chasing, bouncy hops when wandering
        if (this.onGround() && !isNoAi()) {
            if (--hopCooldown <= 0) {
                performTarrHop();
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
            List<BaseSlimeEntity> victims = serverLevel.getEntitiesOfClass(BaseSlimeEntity.class, getBoundingBox().inflate(1.1D),
                    b -> !b.getSpecies().isRareWild() && b.getSpecies() != com.pryuan.mcslime.slime.SlimeSpecies.SHADOW);   // Tarr can't eat Gold, Lucky or Shadow slimes (SR2)
            if (!victims.isEmpty()) {
                LivingEntity victim = victims.getFirst();
                victim.discard();
                triggerBite();
                hungerDecayTicks = 0;
                playSound(McSlimeSounds.TARR_CHOMP.get(), 1.1F, 1.0F);
                int nearbyTarrs = serverLevel.getEntitiesOfClass(TarrSlimeEntity.class, getBoundingBox().inflate(16.0D)).size();
                if (nearbyTarrs < 6) {
                    TarrSlimeEntity clone = McSlimeEntities.TARR_SLIME.get().create(serverLevel, EntitySpawnReason.REINFORCEMENT);
                    if (clone != null) {
                        clone.setPos(getX() + (random.nextDouble() - 0.5), getY() + 0.3, getZ() + (random.nextDouble() - 0.5));
                        serverLevel.addFreshEntity(clone);
                        playSound(McSlimeSounds.TARR_INFECT.get(), 0.95F, 1.0F);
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

    private void performTarrHop() {
        LivingEntity chase = getTarget();
        net.minecraft.world.phys.Vec3 dir = null;
        double distSq = 0.0D;
        boolean chasing = chase != null && chase.isAlive();
        if (chasing) {
            net.minecraft.world.phys.Vec3 d = new net.minecraft.world.phys.Vec3(chase.getX() - getX(), 0.0D, chase.getZ() - getZ());
            distSq = d.lengthSqr();
            if (distSq > 0.04D) {
                dir = d.normalize();
            }
        } else if (hopTarget != null) {
            net.minecraft.world.phys.Vec3 d = new net.minecraft.world.phys.Vec3(hopTarget.x - getX(), 0.0D, hopTarget.z - getZ());
            distSq = d.lengthSqr();
            if (distSq > 0.09D) {
                dir = d.normalize();
            }
        }
        if (dir == null) {
            double ang = random.nextDouble() * Math.PI * 2.0D;
            dir = new net.minecraft.world.phys.Vec3(Math.cos(ang), 0.0D, Math.sin(ang));
        }

        float yaw = (float) (net.minecraft.util.Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;

        boolean climb = this.horizontalCollision || blockAhead(dir);
        double vy;
        double dash;
        if (chasing) {
            vy = climb ? 0.56D : (0.42D + random.nextDouble() * 0.06D);
            dash = Math.min(0.56D, Math.max(0.36D, Math.sqrt(distSq) * 0.16D));
            if (distSq < 36.0D) {
                triggerBite();
                playSound(McSlimeSounds.TARR_LUNGE.get(), 0.8F, 0.95F + random.nextFloat() * 0.1F);
            }
            playSound(McSlimeSounds.TARR_JUMP.get(), 0.80F, 0.94F + random.nextFloat() * 0.14F);
            hopCooldown = 9 + random.nextInt(6);
        } else {
            vy = climb ? 0.52D : (0.35D + random.nextDouble() * 0.05D);
            dash = (hopTarget != null ? 0.30D : 0.22D) * Math.max(0.85D, hopSpeed);
            playSound(McSlimeSounds.SLIME_BOUNCE.get(), 0.55F, 0.72F + random.nextFloat() * 0.10F);
            hopCooldown = 14 + random.nextInt(12);
        }
        this.setDeltaMovement(dir.x * dash, vy, dir.z * dash);
        this.needsSync = true;
    }

    private boolean blockAhead(net.minecraft.world.phys.Vec3 dir) {
        double reach = getBbWidth() * 0.5D + 0.45D;
        net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(getX() + dir.x * reach, getY() + 0.1D, getZ() + dir.z * reach);
        return !this.level().getBlockState(feet).getCollisionShape(this.level(), feet).isEmpty()
                && this.level().getBlockState(feet.above()).getCollisionShape(this.level(), feet.above()).isEmpty();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return random.nextInt(3) == 0 ? McSlimeSounds.TARR_ALARM.get() : McSlimeSounds.TARR_IDLE.get();
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return McSlimeSounds.TARR_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return McSlimeSounds.TARR_DEATH.get();
    }
}
