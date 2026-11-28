package com.pryuan.mcslime.entity.chicken;

import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * Slime Rancher 2 Chickens: Hen Hen, Roostro, and Chickadoo!
 * - Hen Hen automatically breeds a Chickadoo when a Roostro is nearby (and coop isn't overcrowded < 10)
 * - Players can also feed seeds to speed up breeding
 * - Chickadoos grow naturally into Hen Hens (75%) or Roostros (25%)
 */
public class SRChickenEntity extends PathfinderMob {
    public static final String HEN_HEN = "hen_hen";
    public static final String ROOSTRO = "roostro";
    public static final String CHICKADOO = "chickadoo";

    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(SRChickenEntity.class, EntityDataSerializers.STRING);

    private int breedTimer = 0;
    private int growTimer = 0;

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
    public boolean isBabyChickadoo() { return CHICKADOO.equals(getVariant()); }
    public boolean isRoostro() { return ROOSTRO.equals(getVariant()); }
    public boolean isHen() { return HEN_HEN.equals(getVariant()); }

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
        ServerLevel serverLevel = (ServerLevel) this.level();

        if (isBabyChickadoo()) {
            growTimer++;
            if (growTimer >= 2400) {
                setVariant(random.nextFloat() < 0.25F ? ROOSTRO : HEN_HEN);
                growTimer = 0;
                playSound(SoundEvents.CHICKEN_EGG, 0.8F, 1.2F);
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
        List<SRChickenEntity> nearby = level.getEntitiesOfClass(SRChickenEntity.class, getBoundingBox().inflate(6.0D));
        if (nearby.size() >= 10) return false; // SR2 overcrowding check
        boolean hasRoostro = nearby.stream().anyMatch(SRChickenEntity::isRoostro);
        if (!hasRoostro) return false;

        SRChickenEntity chick = McSlimeEntities.CHICKADOO.get().create(level, EntitySpawnReason.BREEDING);
        if (chick != null) {
            chick.setVariant(CHICKADOO);
            chick.setPos(getX() + (random.nextDouble() - 0.5), getY(), getZ() + (random.nextDouble() - 0.5));
            level.addFreshEntity(chick);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.5, getZ(), 5, 0.25, 0.25, 0.25, 0.02);
            playSound(SoundEvents.CHICKEN_EGG, 0.8F, 1.4F);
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setVariant(in.getStringOr("Variant", HEN_HEN));
        breedTimer = in.getIntOr("BreedTimer", 0);
        growTimer = in.getIntOr("GrowTimer", 0);
    }
}
