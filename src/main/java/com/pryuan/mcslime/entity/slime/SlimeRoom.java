package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Room for a slime's whole hitbox (EntityType size × Attributes.SCALE). In worlds from before the scale counted, and wherever a slime turns
 * into a Largo, the hitbox grows on the spot and may reach into a wall: then the slime steps out by itself. Where there is no room at all
 * it is cramped, with the hitbox of its unscaled middle, and gets its full size back as soon as it stands somewhere wider.
 */
final class SlimeRoom {
    /** A slime that has just appeared (made, loaded or turned into a Largo) looks often whether it fits, later now and then. */
    private static final int NEW_TICKS = 40, NEW_EVERY = 5, EVERY = 10;

    interface Body {
        boolean cramped();
        void setCramped(boolean cramped);
    }

    private SlimeRoom() {}

    /** Before the slime's own tick, or it would be hurt by the wall first. */
    static <T extends Mob & Body> void tick(T mob, ServerLevel level) {
        if (mob.tickCount % (mob.tickCount <= NEW_TICKS ? NEW_EVERY : EVERY) == 1) settle(mob, level);
    }

    /** At most half its width aside, never through the wall of a corral. */
    static <T extends Mob & Body> void settle(T mob, ServerLevel level) {
        if (mob.isNoAi() || mob.isPassenger() || !mob.cramped() && fits(mob, level)) return;
        Vec3 from = mob.position();
        if (mob.cramped()) {
            mob.setCramped(false);
            mob.refreshDimensions();
        }
        if (!fits(mob, level)) mob.fudgePositionAfterSizeChange(mob.getType().getDimensions());
        if (fits(mob, level) && !CorralZoneSavedData.wallBetween(level, from, mob.position())) return;
        mob.setPos(from);
        mob.setCramped(true);
        mob.refreshDimensions();
    }

    /** Blocks only: other slimes in the way are pushed aside anyway. */
    private static boolean fits(Mob mob, ServerLevel level) {
        return !level.getBlockCollisions(mob, mob.getBoundingBox().deflate(1.0E-3D)).iterator().hasNext();
    }
}
