package com.pryuan.mcslime.entity.slime;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/**
 * Slimes don't walk: this move control only turns the slime toward where navigation wants it to go
 * and remembers that point; the slime then gets there by hopping (see {@link Hopper#performSlimeHop}).
 * Ground walking speed is always zero, so slimes never slide along the ground.
 */
public class SlimeHopMoveControl extends MoveControl<PathfinderMob> {
    public interface Hopper {
        /** Where the slime currently wants to hop to (null = nowhere, hop in place), and how eagerly. */
        void setHopTarget(Vec3 target, double speed);
    }

    private final Hopper hopper;

    public SlimeHopMoveControl(PathfinderMob mob, Hopper hopper) {
        super(mob);
        this.hopper = hopper;
    }

    @Override
    public void tick() {
        if (this.operation == Operation.MOVE_TO) {
            double dx = this.wantedX - this.mob.getX();
            double dz = this.wantedZ - this.mob.getZ();
            if (dx * dx + dz * dz < 0.09D) {
                this.operation = Operation.WAIT;
                hopper.setHopTarget(null, 0.0D);
            } else {
                float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
                this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 30.0F));
                this.mob.yBodyRot = this.mob.getYRot();
                this.mob.yHeadRot = this.mob.getYRot();
                hopper.setHopTarget(new Vec3(this.wantedX, this.wantedY, this.wantedZ), this.speedModifier);
            }
        } else {
            hopper.setHopTarget(null, 0.0D);
        }
        // no ground walking at all: movement only comes from hops
        this.mob.setSpeed(0.0F);
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
    }
}
