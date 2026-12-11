package com.pryuan.mcslime.world.labyrinth.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.List;

/**
 * Where {@link LabyrinthSlimeSpawner} may put a group near a player. Today this is {@link GroundScanPointSource};
 * once L1 lands, an anchor-backed source reading {@code LabyrinthLayout}'s {@code SpawnAnchor} list (position,
 * zone, sub-zone, allowed species) replaces it without touching the spawner.
 */
public interface SpawnPointSource {

    /**
     * A candidate spawn point: {@code pos} is the block the slimes' feet go in. {@code allowed} limits the species
     * at this point (empty = the whole zone table), so anchors can restrict a room to e.g. Yolky only.
     */
    record SpawnPoint(BlockPos pos, LabyrinthSpawnTable.Zone zone, LabyrinthSpawnTable.SubZone subZone,
                      java.util.Set<com.pryuan.mcslime.slime.SlimeSpecies> allowed) {
        public SpawnPoint(BlockPos pos, LabyrinthSpawnTable.Zone zone, LabyrinthSpawnTable.SubZone subZone) {
            this(pos, zone, subZone, java.util.Set.of());
        }
    }

    /** Candidates near {@code player}, best first. They still go through the spawner's distance/view/cap checks. */
    List<SpawnPoint> candidates(ServerLevel level, ServerPlayer player, RandomSource random);
}
