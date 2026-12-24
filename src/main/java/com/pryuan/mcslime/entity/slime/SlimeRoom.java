package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Room for a slime's whole hitbox (EntityType size × Attributes.SCALE). In worlds from before the scale counted, and wherever a slime turns
 * into a Largo, the hitbox grows on the spot and may reach into a wall: then the slime steps out by itself, and it only suffocates when its
 * middle (the unscaled size) is in a wall.
 */
final class SlimeRoom {
    /** For this long after it appears (made, loaded or turned into a Largo) a slime looks whether it fits, every {@link #EVERY} ticks. */
    private static final int LOOK_TICKS = 40, EVERY = 5;
    /** How many blocks it may squeeze along a passage that is too narrow for it. */
    private static final int SQUEEZE = 8;

    private SlimeRoom() {}

    static void tick(Mob mob, ServerLevel level) {
        if (mob.tickCount <= LOOK_TICKS && mob.tickCount % EVERY == 1) settle(mob, level);
    }

    /** Moves it to the nearest spot where all of it fits, never through a wall or out of its corral. False if it still does not fit. */
    static boolean settle(Mob mob, ServerLevel level) {
        if (mob.isNoAi() || mob.isPassenger() || fits(mob, level)) return true;
        EntityDimensions core = mob.getType().getDimensions();
        Vec3 from = mob.position();
        if (blocked(mob, level, core.makeBoundingBox(from))) return false;   // walled in for real
        if (stepOut(mob, level, core, from)) return true;
        // too narrow here: along the passage, a block at a time, wherever its middle fits
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        BlockPos start = mob.blockPosition();
        next.add(start);
        seen.add(start);
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos to = at.relative(d);
                if (to.distManhattan(start) > SQUEEZE || !seen.add(to)) continue;
                Vec3 spot = new Vec3(to.getX() + 0.5D, from.y, to.getZ() + 0.5D);
                if (blocked(mob, level, core.makeBoundingBox(spot))) continue;
                if (CorralZoneSavedData.wallBetween(level, from, spot)) continue;
                if (stepOut(mob, level, core, spot)) return true;
                next.add(to);
            }
        }
        mob.setPos(from);
        return false;
    }

    private static boolean stepOut(Mob mob, ServerLevel level, EntityDimensions core, Vec3 at) {
        Vec3 from = mob.position();
        mob.setPos(at);
        if (mob.fudgePositionAfterSizeChange(core) && fits(mob, level) && !CorralZoneSavedData.wallBetween(level, at, mob.position())) return true;
        mob.setPos(from);
        return false;
    }

    private static boolean fits(Mob mob, ServerLevel level) {
        return !blocked(mob, level, mob.getBoundingBox());
    }

    /** Blocks only: other slimes in the way are pushed aside anyway. */
    private static boolean blocked(Mob mob, ServerLevel level, AABB box) {
        return level.getBlockCollisions(mob, box.deflate(1.0E-3D)).iterator().hasNext();
    }

    /** Vanilla's Entity.isInWall for the unscaled body: half a Largo's side in a wall squeezes it, it does not choke it. */
    static boolean coreInWall(Mob mob) {
        if (mob.noPhysics) return false;
        EntityDimensions core = mob.getType().getDimensions();
        double w = core.width() * 0.8D;
        AABB eyes = AABB.ofSize(mob.position().add(0.0D, core.eyeHeight(), 0.0D), w, 1.0E-6D, w);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(eyes.minX, eyes.minY, eyes.minZ), BlockPos.containing(eyes.maxX, eyes.maxY, eyes.maxZ))) {
            BlockState state = mob.level().getBlockState(p);
            if (!state.isAir() && state.isSuffocating(mob.level(), p)
                    && Shapes.joinIsNotEmpty(state.getCollisionShape(mob.level(), p).move(p), Shapes.create(eyes), BooleanOp.AND)) return true;
        }
        return false;
    }
}
