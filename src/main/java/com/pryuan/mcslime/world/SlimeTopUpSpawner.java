package com.pryuan.mcslime.world;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps slimes around players: vanilla only refills the "creature" pool rarely (most animals come with new chunks),
 * so every 15 s, if a player has fewer than 6 slimes within 64 blocks, one small group of a species that lives in
 * the biome there (from our biome spawn lists, same spawn rules) is placed 24-48 blocks away. Puddle slimes are
 * looked for in nearby water.
 */
public final class SlimeTopUpSpawner {
    private static final int INTERVAL = 300, WANTED = 6;   // every 15 s, up to 6 slimes near a player

    @SuppressWarnings("unchecked")
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % INTERVAL != 0 || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS)) return;
        if ("grey_labyrinth".equals(level.dimension().identifier().getPath())) return;
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            int near = level.getEntitiesOfClass(BaseSlimeEntity.class, p.getBoundingBox().inflate(64)).size();
            if (near >= WANTED) continue;
            for (int attempt = 0; attempt < 10; attempt++) {
                double a = r.nextDouble() * Math.PI * 2, d = 16 + r.nextDouble() * 24;
                int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (level.dimensionType().hasCeiling()) pos = findNetherFloor(level, x, z, (int) p.getY());
                if (pos == null) continue;
                if (com.pryuan.mcslime.block.SlimeSeaFluid.SlimeSeaLiquidBlock.isSlimeSea(level.getBlockState(pos.below()))) continue;
                boolean water = level.getFluidState(pos.below()).is(FluidTags.WATER);
                MobCategory cat = water ? MobCategory.WATER_CREATURE : MobCategory.CREATURE;
                BlockPos at = water ? pos.below() : pos;
                List<Weighted<MobSpawnSettings.SpawnerData>> ours = new ArrayList<>();
                for (var w : level.getChunkSource().getGenerator().getMobsAt(level, level.structureManager(), cat, at).unwrap()) {
                    var key = BuiltInRegistries.ENTITY_TYPE.getKey(w.value().type());
                    if (McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_slime")) {
                        EntityType<? extends Mob> type = (EntityType<? extends Mob>) w.value().type();
                        if (SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, at, r)) {
                            ours.add(w);
                        }
                    }
                }
                if (ours.isEmpty()) continue;
                int total = 0;
                for (var w : ours) total += w.weight();
                int pick = r.nextInt(Math.max(1, total));
                MobSpawnSettings.SpawnerData data = ours.get(0).value();
                for (var w : ours) { pick -= w.weight(); if (pick < 0) { data = w.value(); break; } }
                if (spawnGroup(level, data, at, r) > 0) break;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static int spawnGroup(ServerLevel level, MobSpawnSettings.SpawnerData data, BlockPos at, RandomSource r) {
        EntityType<? extends Mob> type = (EntityType<? extends Mob>) data.type();
        int n = data.count().sample(r), made = 0;
        for (int i = 0; i < n; i++) {
            BlockPos p = at.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2);
            if (!SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, p, r)) continue;
            Mob m = type.create(level, EntitySpawnReason.NATURAL);
            if (m == null) continue;
            m.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360F, 0F);
            if (!level.noCollision(m)) continue;
            level.addFreshEntity(m);
            made++;
        }
        return made;
    }

    /** Nether: a free spot on solid ground near the player's height. */
    private static BlockPos findNetherFloor(ServerLevel level, int x, int z, int y0) {
        for (int y = y0 + 8; y > y0 - 16; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                    && level.getBlockState(p.below()).isSolidRender()) return p;
        }
        return null;
    }

    private SlimeTopUpSpawner() {}
}
