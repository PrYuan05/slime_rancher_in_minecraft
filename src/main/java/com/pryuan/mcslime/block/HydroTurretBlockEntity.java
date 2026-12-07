package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * BlockEntity for {@link HydroTurretBlock}: scans 12 blocks for Tarr (or feral Largos) and fires water jets.
 */
public class HydroTurretBlockEntity extends BlockEntity {
    public static final double RANGE = 12.0D;

    public HydroTurretBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.HYDRO_TURRET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HydroTurretBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() + pos.asLong()) % 15L != 0L) return;

        Vec3 muzzle = Vec3.atCenterOf(pos).add(0, 0.75, 0);
        AABB box = new AABB(pos).inflate(RANGE, 6.0D, RANGE);

        List<TarrSlimeEntity> tarrs = sl.getEntitiesOfClass(TarrSlimeEntity.class, box, LivingEntity::isAlive);
        if (!tarrs.isEmpty()) {
            TarrSlimeEntity target = tarrs.stream()
                    .min(Comparator.comparingDouble(t -> t.distanceToSqr(muzzle)))
                    .orElse(tarrs.get(0));
            fireWaterJet(sl, pos, muzzle, target, true);
            return;
        }

        List<LargoSlimeEntity> ferals = sl.getEntitiesOfClass(LargoSlimeEntity.class, box,
                l -> l.isAlive() && l.isFeral());
        if (!ferals.isEmpty()) {
            LargoSlimeEntity target = ferals.stream()
                    .min(Comparator.comparingDouble(l -> l.distanceToSqr(muzzle)))
                    .orElse(ferals.get(0));
            fireWaterJet(sl, pos, muzzle, target, false);
        }
    }

    private static void fireWaterJet(ServerLevel sl, BlockPos pos, Vec3 muzzle, LivingEntity target, boolean isTarr) {
        Vec3 dest = target.position().add(0, target.getBbHeight() * 0.5, 0);
        Vec3 diff = dest.subtract(muzzle);
        int steps = 10;
        for (int i = 1; i <= steps; i++) {
            double f = i / (double) steps;
            sl.sendParticles(ParticleTypes.SPLASH,
                    muzzle.x + diff.x * f, muzzle.y + diff.y * f, muzzle.z + diff.z * f,
                    2, 0.08, 0.08, 0.08, 0.02);
        }
        sl.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.65F, 1.25F);

        Vec3 push = diff.normalize();
        target.setDeltaMovement(target.getDeltaMovement().add(push.x * 0.45, 0.25, push.z * 0.45));
        if (isTarr) {
            target.hurtServer(sl, sl.damageSources().drown(), 6.0F);
        } else if (target instanceof LargoSlimeEntity largo) {
            largo.calmDown(30);
        }
    }
}
