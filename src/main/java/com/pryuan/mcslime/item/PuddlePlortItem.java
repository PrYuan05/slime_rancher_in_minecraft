package com.pryuan.mcslime.item;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** SR2 Puddle Plort: evaporates with a little splash after 30 seconds away from water (rain counts as water). */
public class PuddlePlortItem extends Item {
    public PuddlePlortItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!PlortDecay.gone(entity, PlortDecay.HOMELESS, sl -> !entity.isInWaterOrRain())) return false;
        ServerLevel level = (ServerLevel) entity.level();
        level.sendParticles(ParticleTypes.SPLASH, entity.getX(), entity.getY() + 0.2, entity.getZ(), 10, 0.15, 0.1, 0.15, 0.05);
        level.sendParticles(ParticleTypes.CLOUD, entity.getX(), entity.getY() + 0.25, entity.getZ(), 4, 0.12, 0.1, 0.12, 0.01);
        level.playSound(null, entity.blockPosition(), McSlimeSounds.PHOSPHOR_SIZZLE.get(), SoundSource.NEUTRAL, 0.4F, 1.2F);
        entity.discard();
        return true;
    }
}
