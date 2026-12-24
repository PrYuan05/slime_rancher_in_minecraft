package com.pryuan.mcslime.item;

import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** SR2 Phosphor Plort: like the slime it "will quickly vanish if exposed to sunlight": five seconds of open sky by day. */
public class PhosphorPlortItem extends Item {
    static final int SUN_LIMIT = 100;

    public PhosphorPlortItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!PlortDecay.gone(entity, SUN_LIMIT, sl -> inSunlight(entity, sl))) return false;
        ServerLevel level = (ServerLevel) entity.level();
        level.sendParticles(McSlimeParticles.GLOW.get(), entity.getX(), entity.getY() + 0.25, entity.getZ(), 8, 0.12, 0.12, 0.12, 0.02);
        level.playSound(null, entity.blockPosition(), McSlimeSounds.PHOSPHOR_SIZZLE.get(), SoundSource.NEUTRAL, 0.5F, 1.3F);
        entity.discard();
        return true;
    }

    private static boolean inSunlight(ItemEntity e, ServerLevel level) {
        return !level.isDarkOutside() && !level.isRaining() && !e.isInWater()
                && level.canSeeSky(BlockPos.containing(e.getX(), e.getY() + 0.25D, e.getZ()))
                && !CorralZoneSavedData.isUnderSolarShield(level, e);
    }
}
