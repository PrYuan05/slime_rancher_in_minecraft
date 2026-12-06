package com.pryuan.mcslime.ranch;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * SR2 Incinerator as a corral upgrade: the whole corral (any shape and size the player drew) becomes a
 * hot ember pit with the incinerator column in the middle.
 * <ul>
 *   <li>Food (fruit / veggies / meat) and chickens that land anywhere on the floor burn to Ash.</li>
 *   <li>Plorts and other slime goods just burn away; the Tarr is destroyed on contact.</li>
 *   <li>Other slimes burn while they stand in it; Fire slimes are at home (it counts as their habitat).</li>
 *   <li>Ash piles up on the incinerator floor as layers (max 8), then pops out as Ash items.</li>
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
                if (level.getBlockEntity(q) instanceof IncineratorBlockEntity be) { IncineratorBlockEntity.dropAsh(level, q, be.takeAsh(IncineratorBlockEntity.MAX_ASH)); syncAsh(level, q, zone); }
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
            level.playSound(null, t.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.INCINERATOR_BURN.get(), SoundSource.HOSTILE, 1.0F, 0.85F);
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
        level.playSound(null, BlockPos.containing(x, y, z), com.pryuan.mcslime.registry.McSlimeSounds.INCINERATOR_BURN.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
    }

    /** Ash settles on the incinerator floor (up to its maximum); whatever doesn't fit pops out as Ash items. */
    public static void outputAsh(ServerLevel level, BlockPos center, CorralZoneSavedData.CorralZone zone, int amount) {
        // 先落在焚化爐地板（燒東西就要看得到灰燼層堆起來），地板滿了才溢到灰燼槽
        amount = IncineratorBlockEntity.store(level, center, amount);
        if (amount <= 0) return;
        IncineratorBlockEntity.dropAsh(level, center, amount);
    }

    /**
     * The ash the incinerator holds is real Ash Layer blocks on its floor: every ash is one layer, spread over the cells with a
     * little unevenness (about 55%..105% of the level, a few bare cells while it is thin). Called whenever the store changes.
     * The blocks are ignored when the corral measures its ground, so the walls never rise with the pile.
     */
    public static void syncAsh(ServerLevel level, BlockPos center) {
        syncAsh(level, center, CorralZoneSavedData.incineratorZoneAt(level, center.getX() + 0.5, center.getY(), center.getZ() + 0.5));
    }

    public static void syncAsh(ServerLevel level, BlockPos center, CorralZoneSavedData.CorralZone zone) {
        if (zone == null || !(level.getBlockEntity(center) instanceof IncineratorBlockEntity be)) return;
        int lv = be.getAshLayers();
        var layer = McSlimeBlocks.ASH_LAYER.get();
        AABB b = bounds(zone);
        for (int x = (int) Math.floor(b.minX); x <= (int) Math.floor(b.maxX); x++) {
            for (int z = (int) Math.floor(b.minZ); z <= (int) Math.floor(b.maxZ); z++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                if (x == center.getX() && z == center.getZ()) continue;
                boolean fits = ashCellFits(zone, x, z);
                if (be.isDug(new BlockPos(x, (int) Math.floor(CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY())), z))) continue;
                int gy = (int) Math.floor(CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY()));
                BlockPos pos = new BlockPos(x, gy, z);
                BlockPos under = pos.below();
                if (!level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP)) continue;
                float f = 0.55F + 0.5F * (0.6F * cellNoise(x, z, 0) + 0.4F * cellNoise(x >> 1, z >> 1, 7));
                float want = Math.min((float) IncineratorBlockEntity.MAX_ASH, lv * f);
                int target = !fits || lv <= 0 || want < 0.5F ? 0 : Math.max(1, Math.round(want));
                BlockState cur = level.getBlockState(pos);
                boolean isAsh = cur.is(layer);
                int have = isAsh ? cur.getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) : 0;
                if (target == have) continue;
                if (target == 0) {
                    ReplacedBlocks.restore(level, pos, st -> st.is(layer), Blocks.AIR.defaultBlockState());
                    continue;
                }
                if (!isAsh) {
                    if (!cur.canBeReplaced() || !cur.getFluidState().isEmpty()) continue;
                    ReplacedBlocks.record(level, pos);
                }
                BlockState put = ((com.pryuan.mcslime.block.AshLayerBlock) layer).withNeighbours(
                        layer.defaultBlockState().setValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS, target), level, pos);
                level.setBlock(pos, put, Block.UPDATE_ALL);
            }
        }
    }

    /** A player broke an Ash Layer on an incinerator floor: that cell stays empty and the incinerator's store shrinks by what it dropped. */
    public static void onAshMined(ServerLevel level, BlockPos pos, int layers) {
        var zone = CorralZoneSavedData.incineratorZoneAt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (zone == null) return;
        BlockPos c = CorralZoneSavedData.incineratorPos(level, zone);
        if (!(level.getBlockEntity(c) instanceof IncineratorBlockEntity be)) return;
        if (Math.abs(pos.getY() - zone.baseY()) > 2) return;
        be.markDug(pos);
        be.takeAsh(layers);
    }

    /** Clearance between the pile and the corral's curb (the curb is ~0.26 thick and stands on the edge). */
    private static final double ASH_MARGIN = 0.35;

    /**
     * A whole-block ash cell is only placed when the full block, grown by a margin, lies inside the corral. Cells cut by the
     * edge (non-integer or slanted walls, concave corners) stay bare embers instead of poking over the curb.
     */
    public static boolean ashCellFits(CorralZoneSavedData.CorralZone zone, int x, int z) {
        double[] xs = {x - ASH_MARGIN, x + 0.5, x + 1 + ASH_MARGIN}, zs = {z - ASH_MARGIN, z + 0.5, z + 1 + ASH_MARGIN};
        for (double px : xs) for (double pz : zs) if (!CorralZoneSavedData.isInsideHorizontally(zone, px, pz)) return false;
        return true;
    }

    public static float cellNoise(int x, int z, int salt) {
        int h = x * 374761393 + z * 668265263 + salt * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xffff) / 65535F;
    }

    private IncineratorSpace() {}
}
