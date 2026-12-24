package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.datagen.StoryStructureBuilder;
import com.pryuan.mcslime.world.FixedTemplateStructure;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Flutter rift (story_ss_labyrinth_rift) is one never-turned template (mcslime:fixed_template) reaching 198 blocks west
 * from its garden: whichever way the old jigsaw would have turned it, the garden lands on the corner the Starlight kit
 * lays its ground for (so it never moves), and SR2's way to the gate stays under the ground all the way along.
 */
class SsRiftFootprintTest {
    private static final long SEED = 20261208L;
    private static final int PX = ArchipelagoTerrain.RIFT_PIVOT_X, PZ = ArchipelagoTerrain.RIFT_PIVOT_Z;
    private static final int F = ArchipelagoTerrain.RIFT_FLOOR_Y - ArchipelagoTerrain.BASE_Y;
    /** The garden in the template (StrandGate.OX, D), and the world y of the template's foot (start_height). */
    private static final int OX = 198, D = 56, BASE = ArchipelagoTerrain.RIFT_FLOOR_Y - D;

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static StarlightStrand strand(int rotation) {
        return ((StarlightStrand) TerrainKits.Zone.STARLIGHT_STRAND.field(SEED))
                .withSide(ArchipelagoTopology::starlightSide, 1, 0)
                .withHeart(ArchipelagoTopology.STARLIGHT_TREE_X, ArchipelagoTopology.STARLIGHT_TREE_Z)
                .withLayout(220, ArchipelagoTerrain.STARLIGHT_WALL_R, PX + 9, PZ + 9)
                .withRift(PX, PZ, F, rotation)
                .withGordoCaves(ArchipelagoTerrain.GORDO_CAVES_PIVOT_X, ArchipelagoTerrain.GORDO_CAVES_PIVOT_Z,
                        ArchipelagoTerrain.GORDO_CAVES_FLOOR_Y - ArchipelagoTerrain.BASE_Y, 0);
    }

    @Test
    void theRiftNeverTurnsAndItsGardenLandsWhereTheKitLaysItsGround() {
        for (int r = 0; r < 4; r++) {
            double[] corner = strand(r).riftWorld(0, 0);
            int[] off = FixedTemplateStructure.anchorOffset(r, StoryStructureBuilder.RIFT_SIZE);
            assertEquals(PX + off[0], corner[0], 1e-9, "turn " + r + ": the garden's corner x");
            assertEquals(PZ + off[1], corner[1], 1e-9, "turn " + r + ": the garden's corner z");
        }
        assertEquals(Rotation.NONE, FixedTemplateStructure.placeSettings(new StructureProcessorList(List.of())).getRotation());
        // a structure's blocks are only laid within 8 chunks of its start chunk (story_ss_labyrinth_rift: chunk 90)
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift_v2", 0);
        for (int[] c : g.cellsOf("minecraft:cave_air")) for (int r = 0; r < 4; r++) {
            int[] off = FixedTemplateStructure.anchorOffset(r, StoryStructureBuilder.RIFT_SIZE);
            int cx = PX + off[0] - OX + c[0] >> 4, cz = PZ + off[1] + c[2] >> 4;
            assertTrue(Math.abs(cx - 90) <= 8 && Math.abs(cz - (PZ >> 4)) <= 8, "turn " + r + ": out of the structure's reach at " + c[0] + "," + c[2]);
        }
    }

    @Test
    void theWayToTheGateStaysUnderTheGround() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift_v2", 0);
        java.util.BitSet turns = new java.util.BitSet();
        for (long seed = 777L; turns.cardinality() < 4; seed++) {
            int r = StarlightStrand.jigsawRotation(seed, PX >> 4, PZ >> 4);
            if (turns.get(r)) continue;
            turns.set(r);
            ArchipelagoTerrain.bind(seed);
            int[] off = FixedTemplateStructure.anchorOffset(r, StoryStructureBuilder.RIFT_SIZE);
            for (int x = 0; x < OX + StoryStructureBuilder.RIFT_SIZE; x++) for (int z = 0; z < g.sz(); z++) {
                if (Math.hypot(x + 0.5 - OX - 16, z + 0.5 - 20.5) < 3.5) continue;   // the shaft up into the garden
                int wx = PX + off[0] - OX + x, wz = PZ + off[1] + z, top = ArchipelagoTerrain.kitGround(wx, wz);
                if (top == Integer.MIN_VALUE) top = ArchipelagoTopology.targetSurfaceY(wx, wz, true).orElse(0);
                for (int y = 0; y < D - 4; y++) {
                    String id = g.idAt(x, y, z);
                    if (id == null) continue;
                    boolean open = id.equals("minecraft:cave_air") || id.startsWith("minecraft:water");
                    assertTrue(BASE + y <= top - (open ? 3 : 0), "turn " + r + ": the way's " + id + " at " + x + "," + y + "," + z + " is not under the ground (top " + (top - BASE) + ")");
                }
            }
        }
    }
}
