package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.OverworldMonsterRules;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The monsters' safe zone is the flat floor of the spawn plateau: the same middle, the same radius. */
class SpawnPlateauSafeZoneTest {
    @Test
    void safeZoneIsThePlateausFlatFloor() {
        int x = ArchipelagoTopology.PLATEAU_X, z = ArchipelagoTopology.PLATEAU_Z;
        var kit = new TerrainKits.RainbowFields(777L).withLayout().withSpawnPlateau(x, z, 73);
        for (int dx = -60; dx <= 60; dx += 5) for (int dz = -60; dz <= 60; dz += 5) {
            boolean safe = OverworldMonsterRules.inSafeZone(MobCategory.MONSTER, EntitySpawnReason.NATURAL, x + dx, z + dz);
            assertEquals(kit.plateauDist(x + dx + 0.5, z + dz + 0.5) <= TerrainKits.RainbowFields.PLATEAU_FLAT, safe, dx + ", " + dz);
        }
    }
}
