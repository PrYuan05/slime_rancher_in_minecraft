package com.pryuan.mcslime.world;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * The vanilla monsters stay in the four overworld zones (user, 2026-12-23: 原版怪物不能拿掉，但可以規劃). Which ones live
 * where is in the biome files; this holds the two rules a biome file can't express. Both only refuse natural spawns:
 * spawn eggs, spawners and monsters walking in from outside work as always. The mod's one MONSTER of its own, the Tarr,
 * is untouched: it only ever comes from a Largo (CONVERSION) or another Tarr (REINFORCEMENT), never by itself.
 */
public final class OverworldMonsterRules {
    /** No monster spawns by itself this close (blocks, any height) to the middle of the spawn plateau. */
    public static final double SAFE_RADIUS = TerrainKits.RainbowFields.PLATEAU_FLAT;

    private OverworldMonsterRules() {}

    /** True when this overworld spawn has to be refused; the other dimensions are left alone. */
    public static boolean refuses(EntityType<?> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!isNatural(reason) || level.getLevel().dimension() != Level.OVERWORLD) return false;
        if (ArchipelagoTerrain.isBound() && inSafeZone(type.getCategory(), reason, pos.getX(), pos.getZ())) return true;
        // vanilla lets Magma Cubes spawn in any light (they are Nether mobs): on the volcano they wait for the dark
        return type == EntityTypes.MAGMA_CUBE && !Monster.isDarkEnoughToSpawn(level, pos, random);
    }

    /** The spawn plateau's part of {@link #refuses}: a monster spawning by itself on (or under) the plateau. */
    public static boolean inSafeZone(MobCategory category, EntitySpawnReason reason, int x, int z) {
        return category == MobCategory.MONSTER && isNatural(reason) && Math.hypot(x + 0.5 - ArchipelagoTopology.PLATEAU_X, z + 0.5 - ArchipelagoTopology.PLATEAU_Z) <= SAFE_RADIUS;
    }

    private static boolean isNatural(EntitySpawnReason reason) {
        return reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION;
    }
}
