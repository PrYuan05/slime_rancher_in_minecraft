package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The curtain of water in front of the three-statue vault: chunk generation drains water that would leak off a height
 * ({@code ArchipelagoTerrain.perchedLeaks}), and the vault's own spring, whose water is meant to fall, has to stay.
 */
class VaultWaterfallTest {
    @Test
    void theVaultsSpringIsNotDrainedAsALeak() {
        ArchipelagoTerrain.bind(777L);
        int z = ArchipelagoTerrain.VAULT_PIVOT_Z - 25, left = 0;
        TerrainKits.Field ember = ArchipelagoTerrain.field(TerrainKits.Zone.EMBER_VALLEY);
        for (int x = ArchipelagoTerrain.VAULT_PIVOT_X - 3; x <= ArchipelagoTerrain.VAULT_PIVOT_X + 3; x++) {
            Set<Long> drained = ArchipelagoTerrain.drainedWater(TerrainKits.Zone.EMBER_VALLEY, Math.floorDiv(x, 16) * 16, Math.floorDiv(z, 16) * 16);
            for (int y = ArchipelagoTerrain.VAULT_FLOOR_Y; y < ArchipelagoTerrain.VAULT_FLOOR_Y + 40; y++) {
                if (!ember.feedsFall(x, y - ArchipelagoTerrain.BASE_Y, z)) continue;
                assertFalse(drained.contains(BlockPos.asLong(x, y, z)), "the spring is drained at " + x + ", " + y + ", " + z);
                left++;
            }
        }
        assertEquals(7, left, "the spring is seven blocks wide");
    }
}
