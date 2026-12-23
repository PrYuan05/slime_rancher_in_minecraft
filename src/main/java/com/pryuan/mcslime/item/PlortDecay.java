package com.pryuan.mcslime.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.function.Predicate;

/**
 * Plorts that do not last where they do not belong (SR2 Slimepedia): Phosphor plorts in the sun, Puddle plorts out of the water,
 * Fire plorts away from ash. The time is kept on the item entity, so it survives a reload. Items laid out for good
 * ({@link ItemEntity#setUnlimitedLifetime()}) stay.
 */
final class PlortDecay {
    /** wiki: a Puddle plort is gone after 30 in-game minutes out of water; one in-game hour is one minute here. */
    static final int HOMELESS = 600;
    private static final String KEY = "mcslime_plort_decay";

    /** Looks once a second whether the place is wrong; true when it has been wrong for this long. A good place undoes it twice as fast. */
    static boolean gone(ItemEntity e, int limit, Predicate<ServerLevel> wrong) {
        if (!(e.level() instanceof ServerLevel level) || e.tickCount % 20 != 0 || e.getAge() == Short.MIN_VALUE) return false;
        var data = e.getPersistentData();
        int t = data.getIntOr(KEY, 0);
        t = wrong.test(level) ? t + 20 : Math.max(0, t - 40);
        data.putInt(KEY, t);
        return t >= limit;
    }

    private PlortDecay() {}
}
