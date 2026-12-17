package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeDiet;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Universal hybrid Largo Slime combining any two Largo-able species (e.g., Pink-Honey Largo).
 * - Double size, combined diets, double plort yield (2+2 = 4 on either species' favorite food!)
 * - Mutates into The Tarr when consuming a 3rd distinct plort (unless disabled in Cozy Mode config)
 */
public class LargoSlimeEntity extends BaseSlimeEntity {
    private static final EntityDataAccessor<String> DATA_SECONDARY_SPECIES =
            SynchedEntityData.defineId(LargoSlimeEntity.class, EntityDataSerializers.STRING);

    public LargoSlimeEntity(EntityType<? extends LargoSlimeEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createLargoAttributes() {
        return BaseSlimeEntity.createSlimeAttributes()
                .add(Attributes.MAX_HEALTH, 36.0D)
                .add(Attributes.SCALE, 1.85D * BaseSlimeEntity.BODY_SCALE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SECONDARY_SPECIES, SlimeSpecies.HONEY.getId());
    }

    @Override
    public boolean hasSpecies(SlimeSpecies species) {
        return getSpecies() == species || getSecondarySpecies() == species;
    }

    public SlimeSpecies getSecondarySpecies() {
        return SlimeSpecies.byId(this.entityData.get(DATA_SECONDARY_SPECIES));
    }

    public void setSecondarySpecies(SlimeSpecies species) {
        this.entityData.set(DATA_SECONDARY_SPECIES, species.getId());
    }

    @Override
    protected Component getTypeName() {
        Component combined = Component.translatable("species.mcslime." + getSpecies().getId())
                .append("-")
                .append(Component.translatable("species.mcslime." + getSecondarySpecies().getId()))
                .append(" ")
                .append(Component.translatable("entity.mcslime.largo_slime"));
        if (isRadiant()) {
            return Component.translatable("species.mcslime.radiant_prefix").append(" ").append(combined);
        }
        return combined;
    }

    @Override
    public Component getName() {
        if (hasCustomName()) return super.getName();
        return getTypeName();
    }

    @Override
    public boolean canEatItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            SlimeSpecies plortSpecies = SlimeSpecies.byPlortId(key.getPath());
            return canEatPlort(plortSpecies);
        }
        return SlimeFoodRegistry.isSlimeEdibleItem(getSpecies().getDiet(), key.getNamespace(), key.getPath())
                || SlimeFoodRegistry.isSlimeEdibleItem(getSecondarySpecies().getDiet(), key.getNamespace(), key.getPath());
    }

    @Override
    protected boolean canEatPlort(@Nullable SlimeSpecies plortSpecies) {
        if (plortSpecies == null) return false;
        // Eating a 3rd distinct plort triggers Tarr mutation (only if Tarr is enabled)
        return McSlimeConfig.ENABLE_TARR.get()
                && plortSpecies != getSpecies()
                && plortSpecies != getSecondarySpecies();
    }

    @Override
    protected boolean isAboutToMutateTarr(ServerLevel level) {
        if (!McSlimeConfig.ENABLE_TARR.get()) return false;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(6.0D))) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item.getItem().getItem());
            if (McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
                if (canEatPlort(SlimeSpecies.byPlortId(key.getPath()))) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean isFavoriteFoodStack(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!McSlimeMod.MODID.equals(key.getNamespace())) return false;
        return getSpecies().isFavoriteFood(key.getPath()) || getSecondarySpecies().isFavoriteFood(key.getPath());
    }

    @Override
    public boolean canEatChicken() {
        return getSpecies().getDiet().acceptsFoodCategory(SlimeDiet.MEAT)
                || getSecondarySpecies().getDiet().acceptsFoodCategory(SlimeDiet.MEAT);
    }

    @Override
    protected boolean onConsumePlort(SlimeSpecies plortSpecies) {
        if (!canEatPlort(plortSpecies)) return false;
        if (this.level() instanceof ServerLevel serverLevel) {
            TarrSlimeEntity tarr = McSlimeEntities.TARR_SLIME.get().create(serverLevel, EntitySpawnReason.CONVERSION);
            if (tarr != null) {
                tarr.setPos(getX(), getY(), getZ());
                serverLevel.addFreshEntity(tarr);
                serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8, getZ(), 20, 0.5, 0.5, 0.5, 0.06);
                playSound(com.pryuan.mcslime.registry.McSlimeSounds.LARGO_TRANSFORM_TARR.get(), 1.0F, 1.0F);
                this.discard();
                return true;
            }
        }
        return false;
    }

    /** Food calms a feral Largo (Hunter Largos only stay calm for a while). */
    @Override
    protected void onConsumeFood(boolean favorite, @Nullable Player feeder, ItemStack food) {
        if (isFeral()) {
            setFeral(false);
            setAgitation(0);
            feralCalmTicks = SlimeAbilities.FERAL_CALM_TICKS;
            setExpression(com.pryuan.mcslime.slime.SlimeExpression.HAPPY);
            playSound(com.pryuan.mcslime.registry.McSlimeSounds.SLIME_FERAL_RECOVER.get(), 1.0F, 1.0F);
        } else if (hasSpecies(SlimeSpecies.HUNTER)) {
            feralCalmTicks = SlimeAbilities.FERAL_CALM_TICKS;
        }
        super.onConsumeFood(favorite, feeder, food);
    }

    @Override
    protected void producePlorts(int countPerSpecies) {
        super.producePlorts(countPerSpecies);
        Item secondPlort = McSlimeItems.getPlortItem(getSecondarySpecies());
        if (secondPlort != null) {
            for (int i = 0; i < countPerSpecies; i++) {
                spitPlort(secondPlort, 0.15 + i * 0.08);
            }
        }
    }

    @Override
    protected void applyCompanionBuff(Player owner, ServerLevel level) {
        super.applyCompanionBuff(owner, level);
        // Also grant secondary species buff
        SlimeSpecies primary = getSpecies();
        SlimeSpecies secondary = getSecondarySpecies();
        if (secondary != primary) {
            setSpecies(secondary);
            super.applyCompanionBuff(owner, level);
            setSpecies(primary);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("SecondarySpecies", getSecondarySpecies().getId());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setSecondarySpecies(SlimeSpecies.byId(in.getStringOr("SecondarySpecies", "honey")));
    }
}
