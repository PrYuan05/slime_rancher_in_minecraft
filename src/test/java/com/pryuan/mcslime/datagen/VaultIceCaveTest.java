package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.VaultSealBlockEntity;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The waterfall vault's way to Powderfall in every layout (SR2: statues, then the floor sinks, then the ice crystal
 * cave): the seal's works under the disc, the shaft it sinks down open, the 3 x 3 portal in the cave carrying the
 * statues' flag, a walk from the foot of the shaft to the portal, and a geyser throw higher than the fall.
 */
class VaultIceCaveTest {
    private static final int V = VaultIceCave.DEPTH, SX = VaultIceCave.SEAL_X, SZ = VaultIceCave.SEAL_Z;

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static boolean open(String id) {
        return id != null && (id.equals("minecraft:cave_air") || id.startsWith("minecraft:light"));
    }

    /** Open, or the great ring (a low stone to step on). */
    private static boolean way(String id) {
        return open(id) || id != null && id.startsWith("mcslime:portal_ring");
    }

    @Test
    void theStatuesSinkTheSealIntoTheIceCaveWithThePortal() {
        for (int layout = 0; layout < 3; layout++) {
            var g = StoryStructureBuilder.gridForTest("ev_waterfall_vault", layout);
            String at = "layout " + layout;
            // the works under the disc
            assertTrue(g.idAt(SX, 0, SZ).startsWith("mcslime:vault_seal_core"), at + ": no seal works under the seal");
            CompoundTag core = g.nbtAt(SX, 0, SZ);
            assertEquals(VaultIceCave.GATE, core.getStringOr("GateId", ""), at);
            assertEquals(V, core.getIntOr("Top", 0), at + ": the works must sit DEPTH under the disc");
            // the disc on the chamber floor, the shaft under it open
            for (int[] c : VaultSealBlockEntity.discCells(VaultIceCave.SEAL_R)) {
                assertTrue(g.idAt(SX + c[0], V, SZ + c[1]).startsWith(c[0] == 0 && c[1] == 0 ? "minecraft:jigsaw" : "mcslime:vault_seal["), at + ": seal disc missing at " + c[0] + "," + c[1]);
                for (int y = 1; y < V; y++) assertTrue(open(g.idAt(SX + c[0], y, SZ + c[1])), at + ": the shaft is blocked at " + c[0] + "," + y + "," + c[1]);
            }
            assertEquals("mcslime:vault_seal[ring=false]", g.nbtAt(SX, V, SZ).getStringOr("final_state", ""), at + ": the room's jigsaw becomes the seal's middle");
            // the 3 x 3 portal in the cave, lit by the statues' flag
            Set<Long> pads = new HashSet<>();
            for (int[] p : g.cellsOf("mcslime:story_portal")) {
                assertTrue(p[1] < V, at + ": a portal above the cave");
                assertEquals(VaultIceCave.GATE, g.nbtAt(p[0], p[1], p[2]).getStringOr("UnlockFlag", ""), at);
                pads.add(((long) p[0] << 32) | (p[2] & 0xFFFFFFFFL));
            }
            assertEquals(9, pads.size(), at + ": the vault's portal is one 3 x 3");
            int py = g.cellsOf("mcslime:story_portal").getFirst()[1] + 1;
            // its great ring whole round it, on the cave floor, and the statues' solid bodies in the chamber
            assertEquals(240, g.cellsOf("mcslime:portal_ring").size(), at + ": the ring");
            assertEquals(3 * 26, g.cellsOf("mcslime:plort_statue_part").size(), at + ": the three statues' bodies");
            assertEquals(3, g.cellsOf("mcslime:plort_statue[").size(), at + ": the three statues");
            // a walk from the sunk seal's edge to the portal: two open cells over the cave floor (the pads lie in it, the ring on it)
            ArrayDeque<int[]> q = new ArrayDeque<>();
            Set<Long> seen = new HashSet<>();
            for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) {
                double d = Math.hypot(x - SX, z - SZ);
                if (d > VaultIceCave.SEAL_R + 0.01 && d < VaultIceCave.SEAL_R + 1.6 && way(g.idAt(x, py, z)) && open(g.idAt(x, py + 1, z))) {
                    q.add(new int[]{x, z});
                    seen.add(((long) x << 32) | (z & 0xFFFFFFFFL));
                }
            }
            assertFalse(q.isEmpty(), at + ": no way off the foot of the shaft");
            boolean reached = false;
            while (!q.isEmpty() && !reached) {
                int[] c = q.poll();
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], z = c[1] + d[1];
                    long k = ((long) x << 32) | (z & 0xFFFFFFFFL);
                    if (pads.contains(k)) { reached = true; break; }
                    if (seen.contains(k) || !way(g.idAt(x, py, z)) || !open(g.idAt(x, py + 1, z))) continue;
                    seen.add(k);
                    q.add(new int[]{x, z});
                }
            }
            assertTrue(reached, at + ": no walk from the foot of the shaft to the portal");
        }
        // the geyser in the sunk seal (one over the works) throws you back up past the chamber floor
        assertTrue(2 + com.pryuan.mcslime.block.GordoGeyserBlock.apex(com.pryuan.mcslime.block.GordoGeyserBlock.LAUNCH_VELOCITY_Y) > V + 2.5,
                "the strong geyser's throw must clear the fall back to the chamber floor");
    }
}
