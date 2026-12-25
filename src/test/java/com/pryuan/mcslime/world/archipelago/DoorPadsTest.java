package com.pryuan.mcslime.world.archipelago;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.datagen.StoryStructureBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * SR2's plort doors out in the open ({@code StoryDoorSites}): each building's data names the chunk and the height its level
 * pad has, the pad is level in every world, the room behind the door is shut, and a player on foot gets to the door and to
 * the statue.
 */
class DoorPadsTest {
    private static final List<String> IDS = List.of("ev_batty_door", "ev_angler_door", "ss_honey_door", "ss_pink_door", "ss_angler_door", "ss_flutter_wall",
            "ss_hunter_door", "ss_rock_door");
    private static final int BASE = 4;

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static JsonObject json(String path) throws Exception {
        Path root = Path.of(System.getProperty("user.dir"));
        while (!Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        return JsonParser.parseString(Files.readString(root.resolve("src/main/resources/data/mcslime/worldgen/" + path))).getAsJsonObject();
    }

    @Test
    void theDataStandsEachBuildingOnItsPad() throws Exception {
        assertEquals(IDS.size(), ArchipelagoTerrain.DOOR_PADS.length);
        for (int i = 0; i < IDS.size(); i++) {
            int[] p = ArchipelagoTerrain.DOOR_PADS[i];
            JsonObject at = json("structure_set/story_" + IDS.get(i) + ".json").getAsJsonObject("placement"), st = json("structure/story_" + IDS.get(i) + ".json");
            assertEquals(p[0], at.get("chunk_x").getAsInt(), IDS.get(i));
            assertEquals(p[1], at.get("chunk_z").getAsInt(), IDS.get(i));
            // a single piece lands one under its start height, its ground block BASE over that
            assertEquals(p[2], st.getAsJsonObject("start_height").get("absolute").getAsInt() - 1 + BASE, IDS.get(i));
            assertFalse(st.has("project_start_to_heightmap"), IDS.get(i) + " would stand on the shared height, not on its pad");
            assertTrue(StoryStructureBuilder.gridForTest(IDS.get(i), 0).sx() == 33 && StoryStructureBuilder.gridForTest(IDS.get(i), 0).sz() == 33);
            for (int j = 0; j < i; j++) assertTrue(Math.hypot(p[0] - ArchipelagoTerrain.DOOR_PADS[j][0], p[1] - ArchipelagoTerrain.DOOR_PADS[j][1]) * 16 > 2 * ArchipelagoTerrain.PAD_END, IDS.get(i) + " and " + IDS.get(j));
        }
    }

    @Test
    void thePadsAreLevelInEveryWorld() {
        for (long seed : new long[]{777, 1, 42}) {
            ArchipelagoTerrain.bind(seed);
            for (int i = 0; i < IDS.size(); i++) {
                int[] p = ArchipelagoTerrain.DOOR_PADS[i];
                int cx = p[0] * 16, cz = p[1] * 16;
                for (int x = cx - 38; x <= cx + 38; x += 2) for (int z = cz - 38; z <= cz + 38; z += 2) {
                    if (Math.hypot(x - cx, z - cz) > 38) continue;
                    assertEquals(p[2], ground(x, z), IDS.get(i) + " seed " + seed + " at " + x + ", " + z);
                }
                // it runs out into the zone's ground: no wall round its inner half (a canyon of the zone may start beyond)
                int steep = 0;
                for (int a = 0; a < 360; a += 5) for (int d = ArchipelagoTerrain.PAD_LEVEL; d < (ArchipelagoTerrain.PAD_LEVEL + ArchipelagoTerrain.PAD_END) / 2; d++) {
                    int h0 = ground(cx + (int) Math.round(d * Math.cos(Math.toRadians(a))), cz + (int) Math.round(d * Math.sin(Math.toRadians(a))));
                    int h1 = ground(cx + (int) Math.round((d + 1) * Math.cos(Math.toRadians(a))), cz + (int) Math.round((d + 1) * Math.sin(Math.toRadians(a))));
                    if (Math.abs(h1 - h0) > 2) steep++;
                }
                System.out.println("pad " + IDS.get(i) + " seed " + seed + " steep " + steep);
                assertTrue(steep <= 6, IDS.get(i) + " seed " + seed + ": " + steep + " steep steps round the pad");
            }
        }
    }

    private static int ground(int x, int z) {
        return ArchipelagoTerrain.kitGround(x, z);
    }

    @Test
    void theRoomIsShutAndTheStatueCanBeWalkedTo() {
        for (String id : IDS) for (int layout = 0; layout < 3; layout++) {
            var g = StoryStructureBuilder.gridForTest(id, layout);
            String at = id + " layout " + layout;
            int[] door = g.cellsOf("mcslime:plort_door[").getFirst(), statue = g.cellsOf("mcslime:plort_statue[").getFirst(), pod = g.cellsOf("mcslime:treasure_pod").getFirst();
            // the slab shuts its five by five: from the pod nothing leads out
            Set<Long> in = new HashSet<>();
            ArrayDeque<int[]> q = new ArrayDeque<>(List.of(pod));
            while (!q.isEmpty()) {
                int[] c = q.poll();
                if (!in.add(key(c[0], c[1], c[2]))) continue;
                assertTrue(in.size() < 250, at + ": the room is open to the outside");
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                    if (z == door[2] && Math.abs(x - door[0]) <= 2 && y >= door[1] && y <= door[1] + 4) continue;
                    if (open(g, x, y, z)) q.add(new int[]{x, y, z});
                }
            }
            // on foot from the grass before it: up one at a time, down three
            Set<Long> on = new HashSet<>();
            q.add(new int[]{16, BASE + 1, 0});
            boolean toDoor = false, toStatue = false;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                if (!on.add(key(c[0], c[1], c[2]))) continue;
                if (c[1] == door[1] && Math.abs(c[0] - door[0]) <= 2 && door[2] - c[2] == 1) toDoor = true;
                if (Math.abs(c[1] - statue[1]) <= 1 && Math.hypot(c[0] - statue[0], c[2] - statue[2]) <= 4.3) toStatue = true;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], z = c[2] + d[1];
                    if (x < -2 || z < -2 || x > 34 || z > 34 || z == door[2] && Math.abs(x - door[0]) <= 2 && c[1] >= door[1] && c[1] <= door[1] + 4) continue;
                    for (int y = c[1] + 1; y >= c[1] - 3; y--) {
                        if (y > c[1] && !open(g, c[0], c[1] + 2, c[2])) continue;
                        if (open(g, x, y, z) && open(g, x, y + 1, z) && !open(g, x, y - 1, z) && open(g, x, Math.max(y, c[1]) + 1, z)) q.add(new int[]{x, y, z});
                    }
                }
            }
            assertTrue(toDoor, at + ": no way to the door on foot");
            assertTrue(toStatue, at + ": no way to the statue on foot");
        }
    }

    @Test
    void theBuildingStandsOnThePadAndNoTreeInIt() {
        for (long seed : new long[]{777, 1, 42}) {
            ArchipelagoTerrain.bind(seed);
            for (int i = 0; i < IDS.size(); i++) {
                int[] p = ArchipelagoTerrain.DOOR_PADS[i];
                int cx = p[0] * 16, cz = p[1] * 16;
                var zone = ArchipelagoTerrain.kitZone(cx, cz);
                var land = ArchipelagoTerrain.window(zone, cx - 34, cz - 34, cx + 34, cz + 34);
                int hollow = 0, deepest = 0, trees = 0;
                // it may turn any way about the pad's middle
                for (int layout = 0; layout < 3; layout++) {
                    var g = StoryStructureBuilder.gridForTest(IDS.get(i), layout);
                    for (int tx = 0; tx < 33; tx++) for (int tz = 0; tz < 33; tz++) {
                        int low = 0;
                        while (low < g.sy() && open(g, tx, low, tz)) low++;
                        boolean stands = low < g.sy();
                        for (int turn = 0; turn < 4; turn++) {
                            int x = cx + new int[]{tx, -tz, -tx, tz}[turn], z = cz + new int[]{tz, tx, -tz, -tx}[turn];
                            if (stands) {
                                int gap = p[2] - BASE + low - 1 - ground(x, z);
                                if (gap > 0) hollow++;
                                deepest = Math.max(deepest, ground(x, z) - p[2]);
                            }
                            for (int y = p[2] + 3; y < p[2] + 24; y++) if (stands && land.get(x, y - ArchipelagoTerrain.BASE_Y, z).solid()) trees++;
                        }
                    }
                }
                for (int gx = (cx >> 4) - 3; gx <= (cx >> 4) + 3; gx++) for (int gz = (cz >> 4) - 3; gz <= (cz >> 4) + 3; gz++)
                    ArchipelagoTerrain.fruitTrees(gx, gz, t -> assertTrue(Math.hypot(t.x() - cx, t.z() - cz) > 48, "a fruit tree at " + t.x() + ", " + t.z()));
                System.out.println("pad fit " + IDS.get(i) + " seed " + seed + " hollow " + hollow + " buried " + deepest + " trees " + trees);
                assertEquals(0, hollow, IDS.get(i) + " seed " + seed + ": columns hang over the ground");
                assertTrue(deepest <= 2, IDS.get(i) + " seed " + seed + " stands " + deepest + " deep in the ground");
                assertEquals(0, trees, IDS.get(i) + " seed " + seed + ": a tree stands in it");
            }
        }
    }

    private static long key(int x, int y, int z) {
        return (x + 100L) << 40 | (y + 100L) << 20 | z + 100L;
    }

    /** Room to stand or pass: outside the template and where it leaves the world alone, everything over the pad. */
    private static boolean open(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String s = g.idAt(x, y, z);
        if (s == null) return y > BASE;
        return s.endsWith("air") || s.contains("tuft") || s.contains("shroom") || s.contains("daisy") || s.contains("bell");
    }
}
