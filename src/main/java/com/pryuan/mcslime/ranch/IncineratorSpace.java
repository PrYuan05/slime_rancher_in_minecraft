package com.pryuan.mcslime.ranch;

import com.pryuan.mcslime.block.AshTroughBlockEntity;
import com.pryuan.mcslime.block.IncineratorBlockEntity;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * SR2 Incinerator as a corral upgrade: the whole corral (any shape and size the player drew) becomes a
 * hot ember pit with the incinerator column in the middle.
 * <ul>
 *   <li>Food (fruit / veggies / meat) and chickens that land anywhere on the floor burn to Ash.</li>
 *   <li>Plorts and other slime goods just burn away; the Tarr is destroyed on contact.</li>
 *   <li>Other slimes burn while they stand in it; Fire slimes are at home (it counts as their habitat).</li>
 *   <li>Ash fills the Ash Troughs inside the corral, or piles up next to the incinerator.</li>
 * </ul>
 */
public final class IncineratorSpace {
    /** Items must rest on the embers this long before they catch (so a thrown item visibly lands first). */
    private static final int ITEM_BURN_AGE = 15;

    public static boolean placeCenter(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        BlockPos p = CorralZoneSavedData.incineratorPos(level, zone);
        for (int dy = 0; dy < 3; dy++) {
            var st = level.getBlockState(p.above(dy));
            if (!st.canBeReplaced() && !st.is(McSlimeBlocks.INCINERATOR.get())) return false;
        }
        if (!level.getBlockState(p).is(McSlimeBlocks.INCINERATOR.get())) ReplacedBlocks.record(level, p);
        level.setBlock(p, McSlimeBlocks.INCINERATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        IncineratorBlockEntity.burnEffects(level, p);
        return true;
    }

    public static void removeCenter(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        BlockPos p = CorralZoneSavedData.incineratorPos(level, zone);
        for (int dy = -3; dy <= 3; dy++) {
            BlockPos q = p.above(dy);
            if (level.getBlockState(q).is(McSlimeBlocks.INCINERATOR.get())) {
                ReplacedBlocks.restore(level, q, st -> st.is(McSlimeBlocks.INCINERATOR.get()), Blocks.AIR.defaultBlockState());
                level.sendParticles(ParticleTypes.LARGE_SMOKE, q.getX() + 0.5, q.getY() + 1.0, q.getZ() + 0.5, 20, 0.3, 0.8, 0.3, 0.02);
            }
        }
    }

    /** Box around the corral's floor (filtered further by {@link CorralZoneSavedData#isInsideHorizontally}). */
    public static AABB bounds(CorralZoneSavedData.CorralZone zone) {
        double minX, maxX, minZ, maxZ;
        if (zone.circle()) {
            minX = zone.centerX() - zone.radius(); maxX = zone.centerX() + zone.radius();
            minZ = zone.centerZ() - zone.radius(); maxZ = zone.centerZ() + zone.radius();
        } else {
            minX = minZ = Double.MAX_VALUE; maxX = maxZ = -Double.MAX_VALUE;
            for (var v : zone.vertices()) {
                minX = Math.min(minX, v.x()); maxX = Math.max(maxX, v.x());
                minZ = Math.min(minZ, v.z()); maxZ = Math.max(maxZ, v.z());
            }
        }
        return new AABB(minX, zone.baseY() - 4, minZ, maxX, zone.baseY() + zone.wallHeight() + 3, maxZ);
    }

    /** Runs every 5 ticks from the central incinerator. */
    public static void tick(ServerLevel level, BlockPos center, CorralZoneSavedData.CorralZone zone) {
        tick(level, center, zone, false);
    }

    /** @param instant burn items right away, without waiting for them to land (used by tests). */
    public static void tick(ServerLevel level, BlockPos center, CorralZoneSavedData.CorralZone zone, boolean instant) {
        AABB box = bounds(zone);
        int ash = 0;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, box,
                e -> e.isAlive() && (instant || (e.getAge() >= ITEM_BURN_AGE && (e.onGround() || e.isInLava())))
                        && CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ()))) {
            int per = IncineratorBlockEntity.ashFor(it.getItem());
            if (per < 0 || it.getItem().is(McSlimeItems.ASH.get())) continue;
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem().getItem()).getPath().equals("fire_plort")) continue;   // the residents' own plorts survive
            ash += per * it.getItem().getCount();
            puff(level, it.getX(), it.getY(), it.getZ());
            it.discard();
        }
        for (SRChickenEntity c : level.getEntitiesOfClass(SRChickenEntity.class, box,
                e -> e.isAlive() && CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ()))) {
            ash += IncineratorBlockEntity.ASH_PER_CHICKEN;
            puff(level, c.getX(), c.getY(), c.getZ());
            c.discard();
        }
        for (TarrSlimeEntity t : level.getEntitiesOfClass(TarrSlimeEntity.class, box,
                e -> e.isAlive() && CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ()))) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, t.getX(), t.getY() + 0.5, t.getZ(), 25, 0.4, 0.4, 0.4, 0.03);
            level.sendParticles(ParticleTypes.FLAME, t.getX(), t.getY() + 0.3, t.getZ(), 20, 0.4, 0.3, 0.4, 0.05);
            level.playSound(null, t.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.9F, 0.7F);
            t.discard();
        }
        if (level.getGameTime() % 20 == 0) {
            for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, box,
                    e -> e.isAlive() && !e.hasSpecies(SlimeSpecies.FIRE)
                            && CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ()))) {
                s.igniteForSeconds(2.0F);
                s.hurtServer(level, level.damageSources().inFire(), 2.0F);
            }
        }
        if (ash > 0) outputAsh(level, center, zone, ash);
    }

    private static void puff(ServerLevel level, double x, double y, double z) {
        level.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 8, 0.15, 0.15, 0.15, 0.03);
        level.sendParticles(ParticleTypes.SMOKE, x, y + 0.4, z, 5, 0.12, 0.15, 0.12, 0.02);
        level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.3F);
    }

    /** Ash goes into the Ash Troughs standing in the corral; whatever doesn't fit piles up beside the incinerator. */
    public static void outputAsh(ServerLevel level, BlockPos center, CorralZoneSavedData.CorralZone zone, int amount) {
        AABB b = bounds(zone);
        int y0 = (int) Math.floor(zone.baseY()) - 3, y1 = (int) Math.floor(zone.baseY()) + 3;
        outer:
        for (int x = (int) Math.floor(b.minX); x <= (int) Math.floor(b.maxX); x++) {
            for (int z = (int) Math.floor(b.minZ); z <= (int) Math.floor(b.maxZ); z++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                for (int y = y0; y <= y1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockEntity(p) instanceof AshTroughBlockEntity trough) {
                        int took = trough.addAsh(amount);
                        if (took > 0) {
                            amount -= took;
                            level.sendParticles(ParticleTypes.ASH, x + 0.5, y + 0.6, z + 0.5, 12, 0.3, 0.1, 0.3, 0.0);
                        }
                        if (amount <= 0) break outer;
                    }
                }
            }
        }
        while (amount > 0) {
            int n = Math.min(64, amount);
            amount -= n;
            double ang = level.getRandom().nextDouble() * Math.PI * 2;
            ItemEntity drop = new ItemEntity(level, center.getX() + 0.5 + Math.cos(ang) * 0.9, center.getY() + 0.4,
                    center.getZ() + 0.5 + Math.sin(ang) * 0.9, new ItemStack(McSlimeItems.ASH.get(), n));
            drop.setDeltaMovement(Math.cos(ang) * 0.12, 0.2, Math.sin(ang) * 0.12);
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);
        }
    }

    private IncineratorSpace() {}
}
