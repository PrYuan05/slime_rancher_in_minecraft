package com.pryuan.mcslime.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * SR2 Fire Plort: a loose one ({@link PlortDecay}) vanishes in a puff of smoke and a hiss whenever it touches water, and
 * snuffs out when it lies away from ash or heat for {@link PlortDecay#HOMELESS} ticks.
 */
public class FirePlortItem extends Item {
    public FirePlortItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide() && PlortDecay.isLoose(entity)
                && (entity.isInWater() || entity.level().getFluidState(entity.blockPosition()).is(FluidTags.WATER)
                || PlortDecay.gone(entity, PlortDecay.HOMELESS, sl -> !com.pryuan.mcslime.entity.slime.SlimeAbilities.fireHasHabitat(entity, sl)))) {
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                        entity.getX(), entity.getY() + 0.15, entity.getZ(),
                        8, 0.15, 0.12, 0.15, 0.02);
                sl.sendParticles(ParticleTypes.SMOKE,
                        entity.getX(), entity.getY() + 0.1, entity.getZ(),
                        6, 0.12, 0.1, 0.12, 0.03);
                sl.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                        SoundSource.NEUTRAL, 0.65F, 1.3F + sl.getRandom().nextFloat() * 0.3F);
            }
            entity.discard();
            return true;
        }
        return false;
    }
}
