package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
 * - Chases slimes, chickens, and players; replicates when devouring a slime (capped nearby)
 * - Weak to water (Vacpack water stream or water contact quickly extinguishes it)
 */
public class TarrSlimeEntity extends PathfinderMob {
    private int hungerDecayTicks = 0;

    public TarrSlimeEntity(EntityType<? extends TarrSlimeEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createTarrAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 18.0D)
                .add(Attributes.SCALE, 1.5D);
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
        super.tick();
        if (this.level().isClientSide()) {
            if (random.nextInt(4) == 0) {
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.7, getZ(), 0, 0.03, 0);
            }
            return;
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
