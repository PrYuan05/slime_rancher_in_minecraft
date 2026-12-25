package com.pryuan.mcslime.world.archipelago;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.GordoGeyserBlock;
import com.pryuan.mcslime.datagen.StoryStructureBuilder;
import com.pryuan.mcslime.world.terrain.IceSculpture;
import com.pryuan.mcslime.world.terrain.Mat;
import com.pryuan.mcslime.world.terrain.Sculpt;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * SR2 keeps the Saber Gordo and its portal home apart from the cave you arrive in: they are on the table over the hot
 * springs. A player on foot gets from the cave down to the springs and up to the Gordo, by day (the aurora bridges are
 * there only at night) and without the jetpack, and the table stands clear of all that was in the basin before.
 */
class SaberSpringTest {
    private static final long[] SEEDS = {777, 42, 90125};
    /** The land from the cave to the springs. */
    private static final int X0 = -176, Z0 = -1760, X1 = 128, Z1 = -1360;
    private static final int GX = -107, GZ = -1445;

    private static StoryStructureBuilder.TemplateGrid saber, cave, node;

    @BeforeAll
    static void load() {
        net.minecraft.SharedConstants.tryDetectVersion();
        saber = StoryStructureBuilder.gridForTest("pb_saber_spring", 0);
        cave = StoryStructureBuilder.gridForTest("pb_saber_return", 0);
        node = StoryStructureBuilder.gridForTest("pb_map_node", 0);
    }

    /** A building's lowest corner in the world, from its worldgen files. */
    private static int[] corner(String name) throws Exception {
        JsonObject st = json("structure/story_" + name + ".json"), at = json("structure_set/story_" + name + ".json").getAsJsonObject("placement");
        assertEquals("mcslime:fixed_template", st.get("type").getAsString());
        assertEquals("mcslime:story/" + name, st.get("template").getAsString());
        int y = st.getAsJsonObject("start_height").get("absolute").getAsInt();
        assertEquals(y, at.get("locate_y").getAsInt());
        return new int[]{at.get("chunk_x").getAsInt() * 16 + st.get("offset_x").getAsInt(), y, at.get("chunk_z").getAsInt() * 16 + st.get("offset_z").getAsInt()};
    }

    private static JsonObject json(String path) throws Exception {
        Path root = Path.of(System.getProperty("user.dir"));
        while (!Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        return JsonParser.parseString(Files.readString(root.resolve("src/main/resources/data/mcslime/worldgen/" + path))).getAsJsonObject();
    }

    /** The land of one seed with the three buildings in it. */
    private static final class Land {
        final Sculpt s;
        final StoryStructureBuilder.TemplateGrid[] grids = {saber, cave, node};
        final int[][] at;

        Land(long seed) throws Exception {
            ArchipelagoTerrain.bind(seed);
            s = ArchipelagoTerrain.window(TerrainKits.Zone.POWDERFALL_BLUFFS, X0, Z0, X1, Z1);
            at = new int[][]{corner("pb_saber_spring"), corner("pb_saber_return"), corner("pb_map_node")};
        }

        String built(int x, int y, int z) {
            for (int i = 0; i < grids.length; i++) {
                int gx = x - at[i][0], gy = y - at[i][1], gz = z - at[i][2];
                if (gx < 0 || gy < 0 || gz < 0 || gx >= grids[i].sx() || gy >= grids[i].sy() || gz >= grids[i].sz()) continue;
                String id = grids[i].idAt(gx, gy, gz);
                if (id != null) return id;
            }
            return null;
        }

        boolean open(int x, int y, int z) {
            String id = built(x, y, z);
            if (id != null) return id.endsWith("air") || id.contains("frost_") || id.startsWith("minecraft:snow[") || id.contains("portal_ring") || id.startsWith("minecraft:light[");
            Mat m = s.get(x, y - ArchipelagoTerrain.BASE_Y, z);
            return m == null || !m.solid() && !m.fluid();
        }

        boolean wet(int x, int y, int z) {
            Mat m = s.get(x, y - ArchipelagoTerrain.BASE_Y, z);
            return built(x, y, z) == null && m != null && m.fluid();
        }

        boolean stands(int x, int y, int z) {
            return open(x, y, z) && open(x, y + 1, z) && !open(x, y - 1, z) && !wet(x, y - 1, z);
        }

        /** Whether a player walks from one place to another: one block up at a time, never more than three down, not through water. */
        boolean walks(BlockPos from, BlockPos to, double near) {
            assertTrue(stands(from.getX(), from.getY(), from.getZ()), "nowhere to stand at " + from);
            java.util.BitSet on = new java.util.BitSet();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{from.getX(), from.getY(), from.getZ()});
            while (!q.isEmpty()) {
                int[] c = q.poll();
                int key = ((c[0] - X0) * (Z1 - Z0 + 1) + c[2] - Z0) * 256 + c[1];
                if (on.get(key)) continue;
                on.set(key);
                if (Math.hypot(c[0] - to.getX(), c[2] - to.getZ()) <= near && Math.abs(c[1] - to.getY()) <= 2) return true;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], z = c[2] + d[1];
                    if (x < X0 || z < Z0 || x > X1 || z > Z1) continue;
                    for (int y = c[1] + 1; y >= c[1] - 3; y--) {
                        if (y > c[1] && !open(c[0], c[1] + 2, c[2])) continue;
                        if (stands(x, y, z) && open(x, Math.max(y, c[1]) + 1, z)) {
                            q.add(new int[]{x, y, z});
                            break;
                        }
                    }
                }
            }
            return false;
        }
    }

    @Test
    void theGordoIsWhereEveryoneThinksItIs() throws Exception {
        int[] c = corner("pb_saber_spring");
        assertEquals(new BlockPos(GX, 98, GZ), PortalNetwork.NICHE_SABER.fallback());
        assertEquals(new BlockPos(GX, 98, GZ), new BlockPos(c[0] + 10, c[1] + 1, c[2] + 10));
        assertEquals("mcslime:story_portal", saber.idAt(10, 0, 10), "the hidden portal under the dais");
        int[] m = node.cellsOf("mcslime:map_data_node").getFirst(), n = corner("pb_map_node");
        var spec = com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES.stream().filter(s -> s.id().equals("node:powderfall")).findFirst().orElseThrow();
        assertEquals(new BlockPos(n[0] + m[0], n[1] + m[1], n[2] + m[2]), spec.pos());
        assertTrue(cave.cellsOf("mcslime:map_data_node").isEmpty() && cave.toNbt().getListOrEmpty("entities").isEmpty(), "the cave still holds a Gordo or a map node");
        assertEquals(1, saber.toNbt().getListOrEmpty("entities").size());
    }

    @Test
    void theGroundUnderTheGordoAndTheMapNodeIsLevel() throws Exception {
        for (long seed : SEEDS) {
            Land l = new Land(seed);
            for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
                if (Math.hypot(dx, dz) > 10) continue;
                int top = l.s.top(GX + dx, GZ + dz) + ArchipelagoTerrain.BASE_Y;
                assertTrue(top == 97 || top == 96 && l.wet(GX + dx, 97, GZ + dz), "seed " + seed + ": " + top + " beside the Gordo at " + dx + ", " + dz);
            }
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
                assertEquals(62, l.s.top(95 + dx, -1391 + dz) + ArchipelagoTerrain.BASE_Y, "seed " + seed + " by the map node at " + dx + ", " + dz);
        }
    }

    @Test
    void aPlayerWalksFromTheCaveToTheGordoAndBack() throws Exception {
        BlockPos mouth = new BlockPos(8, 109, -1698), springs = new BlockPos(8, 63, -1470), gordo = new BlockPos(GX, 99, GZ), map = new BlockPos(95, 63, -1391);
        for (long seed : SEEDS) {
            Land l = new Land(seed);
            assertTrue(l.walks(mouth, springs, 6), "seed " + seed + ": no way down from the cave to the springs");
            assertTrue(l.walks(springs, gordo, 6), "seed " + seed + ": no way up to the Gordo");
            assertTrue(l.walks(new BlockPos(GX + 9, 98, GZ), springs, 6), "seed " + seed + ": no way down from the Gordo");
            assertTrue(l.walks(springs, mouth, 6), "seed " + seed + ": no way back up to the cave");
            assertTrue(l.walks(springs, map, 4), "seed " + seed + ": no way to the map node");
        }
    }

    /** SR2's own way up: in at the east cliff, and the geyser in the cave throws you out of the round hole. */
    @Test
    void theGeyserThrowsAPlayerOutOfTheHole() throws Exception {
        for (long seed : SEEDS) {
            Land l = new Land(seed);
            int gx = 0, gy = 0, gz = 0, found = 0;
            for (int x = -110; x <= -60; x++) for (int z = -1450; z <= -1405; z++) for (int y = 60; y < 100; y++)
                if (l.s.get(x, y - ArchipelagoTerrain.BASE_Y, z) == Mat.GORDO_GEYSER) {
                    found++;
                    gx = x;
                    gy = y;
                    gz = z;
                }
            assertEquals(1, found, "seed " + seed);
            for (int y = gy + 1; y <= 104; y++) for (int dx = 0; dx <= 1; dx++) assertTrue(l.open(gx - dx, y, gz), "seed " + seed + ": the jet hits something " + (y - gy) + " up");
            assertTrue(gy + 1 + GordoGeyserBlock.apex(GordoGeyserBlock.LAUNCH_VELOCITY_Y) > 98 + 2, "it does not reach the table");
            assertTrue(l.walks(new BlockPos(-30, 63, -1428), new BlockPos(gx, gy + 1, gz), 9), "seed " + seed + ": no way in to the geyser");
            // who misses the edge falls back into water
            for (int[] d : new int[][]{{2, 0}, {3, 1}, {2, 2}, {3, -2}}) assertTrue(l.wet(gx + d[0], gy, gz + d[1]) && l.wet(gx + d[0], gy - 1, gz + d[1]), "seed " + seed + ": no water under the hole");
        }
    }

    @Test
    void theTableStandsClearOfTheBridgesAndTheIce() throws Exception {
        for (long seed : SEEDS) {
            ArchipelagoTerrain.bind(seed);
            for (IceSculpture q : ArchipelagoTerrain.powderfall().skyline())
                assertFalse(q.maxX >= -150 && q.minX <= -28 && q.maxZ >= -1492 && q.minZ <= -1378, "seed " + seed + ": " + q.name() + " stands in the table");
            Land l = new Land(seed);
            for (BlockPos p : ArchipelagoTerrain.auroraBridgeCells()) {
                if (p.getX() < X0 || p.getX() > X1 || p.getZ() < Z0 || p.getZ() > Z1) continue;
                assertTrue(p.getX() > -28 || p.getZ() < -1500, "seed " + seed + ": a bridge runs over the table at " + p);
                if (p.getZ() > -1623 && p.getZ() < -1600)   // where the way down runs in under the south bridge; further on the bridge comes down to the ground
                    assertTrue(p.getY() - 1 - l.s.top(p.getX(), p.getZ()) - ArchipelagoTerrain.BASE_Y >= 3,
                        "seed " + seed + ": the way down touches the bridge at " + p);
            }
        }
    }
}
