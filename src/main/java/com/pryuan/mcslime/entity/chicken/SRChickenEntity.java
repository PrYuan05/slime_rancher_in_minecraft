package com.pryuan.mcslime.entity.chicken;

import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * Slime Rancher 2 Chickens: Hen Hen, Roostro, Chickadoo and the other SR2 breeds ({@link SRChickenBreed}).
 * - A hen automatically lays a chick of its own breed when any rooster is nearby (and coop isn't overcrowded < 10)
 * - Players can also feed seeds to speed up breeding
 * - Chicks grow into their breed's hen, or (Hen Hen breed only) a Roostro 25% of the time
 */
public class SRChickenEntity extends PathfinderMob {
    public static final String HEN_HEN = "hen_hen";
    public static final String ROOSTRO = "roostro";
    public static final String CHICKADOO = "chickadoo";

    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(SRChickenEntity.class, EntityDataSerializers.STRING);

    /** Entity id of the player whose Vacpack is pulling this chicken (-1 = none); drives the suction look. */
    private static final EntityDataAccessor<Integer> DATA_VAC_PULLER =
            SynchedEntityData.defineId(SRChickenEntity.class, EntityDataSerializers.INT);

    /** Turned by a Prisma Disruption: drawn as the one unstable meat, gone at {@link #unstableUntil}. */
    private static final EntityDataAccessor<Boolean> DATA_UNSTABLE =
            SynchedEntityData.defineId(SRChickenEntity.class, EntityDataSerializers.BOOLEAN);

    private long unstableUntil;
    private int vacPullTicks = 0;
    private int breedTimer = 0;
    private int growTimer = 0;
    /** Ticks lived as an adult; Elder at CoopSpace.ELDER_AGE. */
    private int ageTicks = 0;
    private com.pryuan.mcslime.ranch.CorralZoneSavedData.@org.jetbrains.annotations.Nullable CorralZone cachedCoop;
    /** False until the first look: a null {@link #cachedCoop} then only means nobody has looked yet. */
    private boolean coopLookedUp;
    /** The player's own, see {@link #setRanch}. */
    private boolean ranch;

    public SRChickenEntity(EntityType<? extends SRChickenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createChickenAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, HEN_HEN);
        builder.define(DATA_VAC_PULLER, -1);
        builder.define(DATA_UNSTABLE, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.35D));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    public String getVariant() { return entityData.get(DATA_VARIANT); }
    public void setVariant(String variant) { entityData.set(DATA_VARIANT, variant); }

    public boolean isUnstable() { return entityData.get(DATA_UNSTABLE); }
    /** The tick it pops out of existence, or null for an ordinary chicken; the same time its Vacpack stack carries. */
    @org.jetbrains.annotations.Nullable
    public Long unstableUntil() { return isUnstable() ? unstableUntil : null; }
    public void setUnstableUntil(@org.jetbrains.annotations.Nullable Long tick) {
        entityData.set(DATA_UNSTABLE, tick != null);
        unstableUntil = tick != null ? tick : 0L;
    }

    /** What a slime that eats this chicken has eaten. */
    public ItemStack asFood() {
        ItemStack meat = new ItemStack(Items.CHICKEN);
        if (isUnstable()) PrismaDisruptionManager.setExpiry(meat, unstableUntil);
        return meat;
    }

    /** Turns unstable in a disrupted area; vanishes when its time is up. Returns false when it is gone. */
    public boolean checkUnstable(ServerLevel level, long now) {
        if (!isUnstable()) {
            if (PrismaDisruptionManager.turnsUnstable(level, this)) {
                setUnstableUntil(PrismaDisruptionManager.bucketedExpireTick(now));
                level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.4, getZ(), 6, 0.25, 0.25, 0.25, 0.03);
            }
            return true;
        }
        if (now < unstableUntil) return true;
        if (!PrismaDisruptionManager.UNSTABLE_VANISHES) {
            setUnstableUntil(null);
            return true;
        }
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.FEATHER.get(), getX(), getY() + 0.4, getZ(), 6, 0.25, 0.25, 0.25, 0.05);
        level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.4, getZ(), 8, 0.25, 0.25, 0.25, 0.03);
        discard();
        return false;
    }

    @Override
    protected Component getTypeName() {
        return isUnstable() ? Component.translatable("item.mcslime.unstable_name", super.getTypeName()) : super.getTypeName();
    }

    /** Called every Vacpack suction pulse while this chicken is being pulled toward the nozzle. */
    public void markVacPulled(Player puller) {
        this.vacPullTicks = com.pryuan.mcslime.vacpack.VacSuction.PULL_TICKS;
        this.entityData.set(DATA_VAC_PULLER, puller.getId());
    }

    /**
     * Makes it the player's own: shot or let out of the Vacpack, hatched, picked off a Tangle, laid by one of these, or
     * seen in a coop. The game no longer removes it when the player is far away. Wild ones are left as they are: the
     * natural spawner does not count mobs that stay, so they would pile up.
     */
    public void setRanch() {
        ranch = true;
        setPersistenceRequired();
    }

    private void lookUpCoop(ServerLevel level) {
        cachedCoop = com.pryuan.mcslime.ranch.CoopSpace.coopAt(level, this);
        coopLookedUp = true;
        if (cachedCoop != null) setRanch();
    }

    /** Asked before the first tick, so a coop's chicken from an older save is safe from the start. Looks the coop up only that once. */
    @Override
    public boolean requiresCustomPersistence() {
        if (!coopLookedUp && level() instanceof ServerLevel level) lookUpCoop(level);
        return cachedCoop != null || super.requiresCustomPersistence();
    }

    public int getVacPullerId() { return this.entityData.get(DATA_VAC_PULLER); }

    public SRChickenBreed getBreed() { return SRChickenBreed.of(getVariant()); }
    /** True for every breed's chick (Chickadoo, Stony Chick, Sea Chick, ...). */
    public boolean isBabyChickadoo() { return SRChickenBreed.stageOf(getVariant()) == SRChickenBreed.Stage.CHICK; }
    /** True for every rooster (Roostro, Elder Roostro). */
    public boolean isRoostro() { return SRChickenBreed.stageOf(getVariant()) == SRChickenBreed.Stage.ROOSTER; }
    /** True for every breed's hen (Hen Hen, Stony Hen, Thundercluck, ...). */
    public boolean isHen() { return SRChickenBreed.stageOf(getVariant()) == SRChickenBreed.Stage.HEN; }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.WHEAT_SEEDS) && !this.level().isClientSide()) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (isBabyChickadoo()) {
                growTimer += 600;
            } else if (isHen()) {
                breedTimer += 800;
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.5, getZ(), 4, 0.2, 0.2, 0.2, 0.02);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        if (!this.onGround() && this.getDeltaMovement().y < -0.05D && this.tickCount % 12 == 0) {
            playSound(McSlimeSounds.CHICKEN_FLAP.get(), 0.45F, 0.95F + random.nextFloat() * 0.15F);
        }
        ServerLevel serverLevel = (ServerLevel) this.level();
        if (vacPullTicks > 0 && --vacPullTicks == 0) this.entityData.set(DATA_VAC_PULLER, -1);

        long now = serverLevel.getGameTime();
        if ((now + getId()) % 20L == 0L && !checkUnstable(serverLevel, now)) return;   // each on its own tick, not all at once
        if (isUnstable()) return;   // neither grows, ages nor breeds

        // Coop membership is looked up once a second (cheap enough for a flock)
        if (this.tickCount % 20 == 0) lookUpCoop(serverLevel);
        if (cachedCoop != null && com.pryuan.mcslime.ranch.CoopSpace.isElder(this)
                && cachedCoop.has(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR) && this.tickCount % 40 == 0) {
            var fresh = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(serverLevel).find(cachedCoop.id()).orElse(cachedCoop);
            com.pryuan.mcslime.ranch.CoopSpace.collectElder(serverLevel, this, fresh);
            return;
        }
        if (!isBabyChickadoo() && !com.pryuan.mcslime.ranch.CoopSpace.isElder(this) && ++ageTicks >= com.pryuan.mcslime.ranch.CoopSpace.ELDER_AGE) {
            setVariant(isRoostro() ? SRChickenBreed.ELDER.rooster : SRChickenBreed.ELDER.hen);   // grows old
            ageTicks = 0;
            playSound(McSlimeSounds.HEN_IDLE.get(), 0.8F, 0.7F);
        }
        if (isBabyChickadoo()) {
            growTimer++;
            if (cachedCoop != null && cachedCoop.has(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.SPRING_GRASS)) growTimer++;   // Spring Grass: 2x
            if (growTimer >= 2400) {
                SRChickenBreed breed = getBreed();
                setVariant(breed.rooster != null && random.nextFloat() < 0.25F ? breed.rooster : breed.hen);
                growTimer = 0;
                playSound(com.pryuan.mcslime.registry.McSlimeSounds.HEN_IDLE.get(), 0.8F, 1.0F);
            }
        } else if (isHen()) {
            breedTimer++;
            if (breedTimer >= 2400) {
                breedTimer = 0;
                tryAutoBreed(serverLevel);
            }
        }
    }

    public boolean tryAutoBreed(ServerLevel level) {
        if (!isHen()) return false;
        SRChickenBreed breed = getBreed();
        if (breed.chick == null) return false; // Elder hens no longer lay
        var coop = com.pryuan.mcslime.ranch.CoopSpace.coopAt(level, this);
        if (coop != null) return com.pryuan.mcslime.ranch.CoopSpace.coopBreed(level, this, coop);
        List<SRChickenEntity> nearby = level.getEntitiesOfClass(SRChickenEntity.class, getBoundingBox().inflate(6.0D));
        if (nearby.size() >= 10) return false; // SR2 overcrowding check
        boolean hasRoostro = nearby.stream().anyMatch(c -> c.isRoostro() && !com.pryuan.mcslime.ranch.CoopSpace.isElder(c));
        if (!hasRoostro) return false;

        SRChickenEntity chick = McSlimeEntities.getChickenType(breed.chick).create(level, EntitySpawnReason.BREEDING);
        if (chick != null) {
            chick.setVariant(breed.chick);
            if (ranch) chick.setRanch();   // a wild hen's chick stays wild
            chick.setPos(getX() + (random.nextDouble() - 0.5), getY(), getZ() + (random.nextDouble() - 0.5));
            level.addFreshEntity(chick);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.5, getZ(), 5, 0.25, 0.25, 0.25, 0.02);
            playSound(com.pryuan.mcslime.registry.McSlimeSounds.CHICK_IDLE.get(), 0.8F, 1.0F);
            return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Variant", getVariant());
        out.putInt("BreedTimer", breedTimer);
        out.putInt("GrowTimer", growTimer);
        out.putInt("AgeTicks", ageTicks);
        out.putBoolean("Ranch", ranch);
        if (isUnstable()) out.putLong("UnstableUntil", unstableUntil);
    }

    public void boostBreedTimer(int ticks) {
        if (isHen()) {
            this.breedTimer += ticks;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (isBabyChickadoo()) {
            return McSlimeSounds.CHICK_IDLE.get();
        }
        if (isRoostro()) {
            return McSlimeSounds.ROOSTER_IDLE.get();
        }
        if (getBreed() == SRChickenBreed.SEA) {
            return McSlimeSounds.SEA_HEN_IDLE.get();
        }
        if (getBreed() == SRChickenBreed.THUNDER) {
            return McSlimeSounds.THUNDERCLUCK_IDLE.get();
        }
        return McSlimeSounds.HEN_IDLE.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        if (getBreed() == SRChickenBreed.SEA) {
            return McSlimeSounds.SEA_HEN_DEATH.get();
        }
        if (getBreed() == SRChickenBreed.THUNDER) {
            return McSlimeSounds.THUNDERCLUCK_DEATH.get();
        }
        return super.getDeathSound();
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setVariant(in.getStringOr("Variant", HEN_HEN));
        breedTimer = in.getIntOr("BreedTimer", 0);
        growTimer = in.getIntOr("GrowTimer", 0);
        ageTicks = in.getIntOr("AgeTicks", 0);
        ranch = in.getBooleanOr("Ranch", false);
        long until = in.getLongOr("UnstableUntil", 0L);
        setUnstableUntil(until > 0L ? until : null);
    }
}
