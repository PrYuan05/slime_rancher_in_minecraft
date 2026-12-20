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
 * The Flutter rift (story_ss_labyrinth_rift) is one never-turned template (mcslime:fixed_template) reaching 124 x 50
 * from its garden: whichever way the old jigsaw would have turned it, the garden lands on the corner the Starlight kit
 * lays its ground for (so it never moves), and SR2's way down to the gate stays under the ground all the way along.
 */
class SsRiftFootprintTest {
    private static final long SEED = 20261208L;
    private static final int PX = ArchipelagoTerrain.RIFT_PIVOT_X, PZ = ArchipelagoTerrain.RIFT_PIVOT_Z;
    private static final int F = ArchipelagoTerrain.RIFT_FLOOR_Y - ArchipelagoTerrain.BASE_Y;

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
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift", 0);
        assertTrue(g.sx() > StoryStructureBuilder.RIFT_SIZE && g.sx() <= 128 && g.sz() <= 128, "the way reaches on past the garden, within 128");
    }

    @Test
    void theWayToTheGateStaysUnderTheGround() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift", 0);
        final int D = StoryStructureBuilder.SS_RIFT_DEPTH, base = F - D;   // template y 0 stands at base (kit's y)
        for (int r = 0; r < 4; r++) {
            StarlightStrand f = strand(r);
            for (int x = 0; x < g.sx(); x++) for (int z = 0; z < g.sz(); z++) {
                if (Math.hypot(x + 0.5 - 16, z + 0.5 - 20.5) < 3.5) continue;   // the shaft up into the garden
                double[] w = f.riftWorld(x + 0.5, z + 0.5);
                int top = (int) Math.ceil(f.ground(w[0], w[1]) - 0.5) - 1;
                for (int y = 0; y < D - 1; y++) {
                    String id = g.idAt(x, y, z);
                    if (id == null) continue;
                    boolean open = id.equals("minecraft:cave_air") || id.startsWith("minecraft:water");
                    assertTrue(base + y <= top - (open ? 2 : 0), "turn " + r + ": the way's " + id + " at " + x + "," + y + "," + z
                            + " is not under the ground (top " + (top - base) + ")");
                }
            }
        }
    }
}
