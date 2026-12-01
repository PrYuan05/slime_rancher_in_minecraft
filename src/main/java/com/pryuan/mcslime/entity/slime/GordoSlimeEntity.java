package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * Giant stationary Gordo Slime! Feed it its strict SR2 diet (favorites count 2x) until it POPs
 * into pure slimes, plorts, and a bonus Slime Toy / Fashion Accessory reward!
 */
public class GordoSlimeEntity extends Mob {
    private static final EntityDataAccessor<String> DATA_SPECIES =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_FED =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GOAL =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.INT);

    public GordoSlimeEntity(EntityType<? extends GordoSlimeEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoAi(true);
    }

    public static AttributeSupplier.Builder createGordoAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.SCALE, 3.2D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIES, SlimeSpecies.PINK.getId());
        builder.define(DATA_FED, 0);
        builder.define(DATA_GOAL, 30);
    }

    public SlimeSpecies getSpecies() { return SlimeSpecies.byId(entityData.get(DATA_SPECIES)); }
    public void setSpecies(SlimeSpecies species) { entityData.set(DATA_SPECIES, species.getId()); }
    public int getFedCount() { return entityData.get(DATA_FED); }
    public void setFedCount(int fed) { entityData.set(DATA_FED, fed); }
    public int getFedGoal() { return entityData.get(DATA_GOAL); }
    public void setFedGoal(int goal) { entityData.set(DATA_GOAL, Math.max(1, goal)); }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || this.tickCount % 10 != 0) return;

        // Automatically consume nearby dropped SR2 food matching diet
        List<ItemEntity> foods = this.level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(2.5D));
        for (ItemEntity itemEntity : foods) {
            if (tryFeed(itemEntity.getItem(), null)) {
                itemEntity.getItem().shrink(1);
                if (itemEntity.getItem().isEmpty()) itemEntity.discard();
                break;
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.isEmpty() && !this.level().isClientSide()) {
            if (tryFeed(stack, player)) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    public boolean tryFeed(ItemStack stack, Player feeder) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!SlimeFoodRegistry.isSlimeEdibleItem(getSpecies().getDiet(), key.getNamespace(), key.getPath())) {
            return false;
        }
        boolean fav = McSlimeMod.MODID.equals(key.getNamespace()) && getSpecies().isFavoriteFood(key.getPath());
        int nextFed = getFedCount() + (fav ? 2 : 1);
        setFedCount(nextFed);
        playSound(SoundEvents.GENERIC_EAT.value(), 1.2F, 0.7F);
        playSound(McSlimeSounds.GORDO_ECHO_AURA.get(), 0.55F, 0.95F + random.nextFloat() * 0.1F);

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.5, getZ(), 8, 0.8, 0.6, 0.8, 0.05);
            if (feeder != null) {
                feeder.sendOverlayMessage(Component.literal(
                        getSpecies().getId().toUpperCase() + " Gordo: " + Math.min(nextFed, getFedGoal()) + " / " + getFedGoal()));
            }
            if (nextFed >= getFedGoal()) {
                popGordo(serverLevel);
            }
        }
        return true;
    }

    private void popGordo(ServerLevel level) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
        playSound(McSlimeSounds.GORDO_ECHO_BURST.get(), 1.1F, 1.0F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.2, getZ(), 6, 0.8, 0.8, 0.8, 0.1);

        // Spawn 4 pure slimes
        EntityType<BaseSlimeEntity> slimeType = McSlimeEntities.getSlimeType(getSpecies());
        for (int i = 0; i < 4; i++) {
            BaseSlimeEntity slime = slimeType.create(level, EntitySpawnReason.EVENT);
            if (slime != null) {
                slime.setSpecies(getSpecies());
                slime.setPos(getX() + (random.nextDouble() - 0.5) * 2.0, getY() + 0.5, getZ() + (random.nextDouble() - 0.5) * 2.0);
                slime.setDeltaMovement((random.nextDouble() - 0.5) * 0.4, 0.45, (random.nextDouble() - 0.5) * 0.4);
                level.addFreshEntity(slime);
            }
        }
        // Drop 6 plorts + species favorite toy reward!
        Item plort = McSlimeItems.getPlortItem(getSpecies());
        if (plort != null) {
            level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.0, getZ(), new ItemStack(plort, 6)));
        }
        Item rewardToy = McSlimeItems.getToyItem(getSpecies().getFavoriteToyId());
        level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.2, getZ(), new ItemStack(rewardToy)));

        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Species", getSpecies().getId());
        out.putInt("Fed", getFedCount());
        out.putInt("Goal", getFedGoal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setSpecies(SlimeSpecies.byId(in.getStringOr("Species", "pink")));
        setFedCount(in.getIntOr("Fed", 0));
        setFedGoal(in.getIntOr("Goal", 30));
    }
}
