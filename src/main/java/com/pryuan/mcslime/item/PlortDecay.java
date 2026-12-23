package com.pryuan.mcslime.item;

import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;

import java.util.function.Predicate;

/**
 * Plorts that do not last where they do not belong (SR2 Slimepedia): Phosphor plorts in the sun, Puddle plorts out of the water,
 * Fire plorts away from ash or in water. Only {@link #loose} ones: those a slime has just made, and those a rancher threw or
 * shot onto the ground. Whatever else ends up on the ground (a broken chest, silo or Plort Collector, a rancher's belongings
 * after dying, a Gordo's reward) stays like any other item. Mark and time are kept on the item entity, so they survive a
 * reload, and are gone once the plort is picked up, collected or stored.
 */
public final class PlortDecay {
    /** wiki: a Puddle plort is gone after 30 in-game minutes out of water; one in-game hour is one minute here. */
    static final int HOMELESS = 600;
    private static final String KEY = "mcslime_plort_decay", LOOSE = "mcslime_plort_loose";

    /** Marks a plort as lying about: from now on it may vanish. Does nothing to items that always last. */
    public static void loose(ItemEntity e) {
        if (fleeting(e)) e.getPersistentData().putBoolean(LOOSE, true);
    }

    public static boolean isLoose(ItemEntity e) {
        return fleeting(e) && e.getPersistentData().getBooleanOr(LOOSE, false);
    }

    /** Unstable plorts have a time limit of their own ({@link PrismaDisruptionManager}), long enough to reach a stabilizing gate. */
    private static boolean fleeting(ItemEntity e) {
        Item item = e.getItem().getItem();
        return (item instanceof PuddlePlortItem || item instanceof PhosphorPlortItem || item instanceof FirePlortItem)
                && !PrismaDisruptionManager.isUnstable(e.getItem());
    }

    /** Whether two plorts must not become one pile, since only one of them may vanish. A pile of loose ones gets the longer time left. */
    public static boolean apart(ItemEntity a, ItemEntity b) {
        if (a.getItem().getItem() != b.getItem().getItem() || !fleeting(a)) return false;
        if (isLoose(a) != isLoose(b)) return true;
        if (isLoose(a)) {
            int t = Math.min(a.getPersistentData().getIntOr(KEY, 0), b.getPersistentData().getIntOr(KEY, 0));
            a.getPersistentData().putInt(KEY, t);
            b.getPersistentData().putInt(KEY, t);
        }
        return false;
    }

    /** Looks once a second whether the place is wrong; true when it has been wrong for this long. A good place undoes it twice as fast. */
    static boolean gone(ItemEntity e, int limit, Predicate<ServerLevel> wrong) {
        if (!(e.level() instanceof ServerLevel level) || e.tickCount % 20 != 0 || !isLoose(e)) return false;
        var data = e.getPersistentData();
        int t = data.getIntOr(KEY, 0);
        t = wrong.test(level) ? t + 20 : Math.max(0, t - 40);
        data.putInt(KEY, t);
        return t >= limit;
    }

    private PlortDecay() {}
}
