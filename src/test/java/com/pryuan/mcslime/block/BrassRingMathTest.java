package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

/** The Java ring cells must match the generated blockstates (paint_brass_frame.py), cell for cell. */
class BrassRingMathTest {
    private static final Path STATES = root().resolve("src/main/resources/assets/mcslime/blockstates");
    private static final Path MODELS = root().resolve("src/main/resources/assets/mcslime/models/block/brass_ring");

    private static Path root() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    /** A frame's size, how wide it is, and what its models are called. */
    private record Ring(int d, int w, String name) {}

    private static List<Ring> rings() {
        List<Ring> out = new ArrayList<>();
        for (int d : BrassRingMath.SIZES) out.add(new Ring(d, BrassRingMath.RING_WIDTH[d], "labyrinth_brass_ring_d" + d));
        for (int[] r : BrassRingMath.WIDE) out.add(new Ring(r[0], r[1], "labyrinth_brass_ring_d" + r[0] + "w" + r[1]));
        return out;
    }

    @Test
    void cellsMatchGeneratedBlockstates() throws Exception {
        for (Ring ring : rings()) {
            String d = ring.name.substring("labyrinth_brass_ring_d".length());
            String json = Files.readString(STATES.resolve(ring.name + ".json"));
            List<int[]> cells = BrassRingMath.cells(ring.d, ring.w);
            for (int i = 0; i < cells.size(); i++) {
                int at = json.indexOf("\"cell=" + i + ",facing=north\"");
                assertTrue(at >= 0, "d" + d + " cell " + i + " missing from the blockstate");
                String key = "labyrinth_brass_ring_d" + d + "_c";
                int m = json.indexOf(key, at) + key.length();
                int sep = json.indexOf('_', m);
                int end = json.indexOf('"', sep);
                assertEquals(cells.get(i)[0], Integer.parseInt(json.substring(m, sep)), "d" + d + " cell " + i + " x");
                assertEquals(cells.get(i)[1], Integer.parseInt(json.substring(sep + 1, end)), "d" + d + " cell " + i + " y");
            }
            assertTrue(!json.contains("\"cell=" + cells.size() + ","), "d" + d + " blockstate has extra cells");
        }
    }

    /** How many faces of that model carry each tint number; -1: none. */
    private static Map<Integer, Integer> marks(Path model) throws Exception {
        Map<Integer, Integer> out = new TreeMap<>();
        for (JsonElement e : JsonParser.parseString(Files.readString(model)).getAsJsonObject().getAsJsonArray("elements"))
            for (JsonElement f : e.getAsJsonObject().getAsJsonObject("faces").asMap().values()) {
                JsonObject face = f.getAsJsonObject();
                out.merge(face.has("tintindex") ? face.get("tintindex").getAsInt() : -1, 1, Integer::sum);
            }
        return out;
    }

    /** What client/render/BrassRingModels reads from the models: each end of a cell's piece has a short and a longer way on, with one end face each, to a cell that leads back. */
    @Test
    void everyEndOfARingsPieceKnowsHowTheRingGoesOn() throws Exception {
        for (Ring ring : rings()) {
            Map<String, Set<Integer>> ends = new TreeMap<>();
            for (int[] c : BrassRingMath.cells(ring.d, ring.w)) {
                String name = ring.name + "_c" + c[0] + "_" + c[1];
                Map<Integer, Integer> marks = marks(MODELS.resolve(name + ".json"));
                Set<Integer> to = new TreeSet<>();
                for (int n = 0; n < 9; n++) if (marks.containsKey(n)) to.add(n);
                assertEquals(marks.isEmpty() ? 0 : 2, to.size(), name + " has a beginning and an end, or nothing at all");
                for (int n : marks.keySet()) assertTrue(n < 36 && (n < 0 || to.contains(n % 9)), name + " number " + n);
                for (int n : to) {
                    assertTrue(marks.containsKey(n + 9), name + " has no longer piece " + n);
                    assertEquals(1, marks.getOrDefault(n + 18, 0), name + " end face of the short piece " + n);
                    assertEquals(1, marks.getOrDefault(n + 27, 0), name + " end face of the longer piece " + n);
                }
                ends.put(c[0] + "," + c[1], to);
            }
            ends.forEach((at, to) -> {
                String[] c = at.split(",");
                for (int n : to) {
                    String next = Integer.parseInt(c[0]) + n % 3 - 1 + "," + (Integer.parseInt(c[1]) + n / 3 - 1);
                    assertTrue(ends.getOrDefault(next, Set.of()).contains(8 - n), ring.name + " cell " + at + " leads to " + next + ", which does not lead back");
                }
            });
        }
    }

    /** The corners between two bands: a state and a model for every way they lie and every width of a band. */
    @Test
    void cornersComeInEveryWidthOfABand() throws Exception {
        JsonObject states = JsonParser.parseString(Files.readString(STATES.resolve("labyrinth_brass_corner.json"))).getAsJsonObject().getAsJsonObject("variants");
        assertEquals(6 * 4 * 11, states.size());
        for (String facing : List.of("down", "up", "north", "south", "west", "east")) for (int turn = 0; turn < 4; turn++) for (int width = 4; width <= 14; width++) {
            String model = states.getAsJsonObject("facing=" + facing + ",turn=" + turn + ",width=" + width).get("model").getAsString();
            assertTrue(model.endsWith("_t" + turn) && Files.exists(MODELS.resolveSibling("brass_corner").resolve(model.substring(model.lastIndexOf('/') + 1) + ".json")), model);
        }
    }

    /** A straight leg goes on from the outermost cell in the middle of each side; that cell has a model with the half before the leg straight. */
    @Test
    void ringsHaveAStraightHalfWhereALegCanGoOn() throws Exception {
        int[][] sides = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        String[] names = {"down", "up", "left", "right"};
        for (Ring ring : rings()) {
            int legs = 0, d = ring.d;
            for (int[] c : BrassRingMath.cells(d, ring.w)) {
                for (int i = 0; i < 4; i++) {
                    Path half = MODELS.resolve(ring.name + "_c" + c[0] + "_" + c[1] + "_" + names[i] + ".json");
                    boolean leg = BrassRingMath.legTurn(d, c[0], c[1], sides[i][0], sides[i][1]) >= 0;
                    assertEquals(leg, Files.exists(half), half.getFileName().toString());
                    if (!leg) continue;
                    legs++;
                    assertEquals(Set.of(-1), marks(half).keySet(), half.getFileName() + " is drawn as it is");
                }
            }
            assertEquals(d % 2 == 0 ? 0 : 8, legs, ring.name);
        }
    }

    @Test
    void hoopMeasuresTheDiameterOfARoundTowerFromAnySide() {
        for (int d = 2; d <= BrassRingMath.MAX_DIAMETER; d++) {
            final int dd = d;
            final double r = d / 2.0;
            BrassRingMath.Cells disc = (x, z) -> x >= 0 && z >= 0 && x < dd && z < dd
                    && (x + 0.5 - r) * (x + 0.5 - r) + (z + 0.5 - r) * (z + 0.5 - r) <= r * r;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int x = 0; x < d; x++) {
                for (int z = 0; z < d; z++) {
                    if (!disc.wall(x, z)) continue;
                    for (int[] dir : dirs) {
                        if (disc.wall(x - dir[0], z - dir[1])) continue;     // only cells on the outline, walking inward
                        assertEquals(d, BrassRingMath.measureDiameter(disc, x, z, dir[0], dir[1]),
                                "d" + d + " from (" + x + "," + z + ") going " + dir[0] + "," + dir[1]);
                    }
                }
            }
        }
    }

    @Test
    void hoopIsOneWidthRoundAPilasteredTower() {
        // a 7 x 7 square with a 1-block pilaster in the middle of each side: every outline cell must measure the same
        BrassRingMath.Cells tower = (x, z) -> (x >= 0 && z >= 0 && x < 7 && z < 7)
                || (x == 3 && (z == -1 || z == 7)) || (z == 3 && (x == -1 || x == 7));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        java.util.Set<Integer> seen = new java.util.TreeSet<>();
        for (int x = -1; x <= 7; x++) {
            for (int z = -1; z <= 7; z++) {
                if (!tower.wall(x, z)) continue;
                for (int[] dir : dirs) {
                    if (tower.wall(x - dir[0], z - dir[1])) continue;
                    seen.add(BrassRingMath.measureDiameter(tower, x, z, dir[0], dir[1]));
                }
            }
        }
        assertEquals(java.util.Set.of(9), seen, "one width all round, across the pilasters");
    }

    @Test
    void hoopWidthFollowsTheCrestRingTable() {
        for (int d : BrassRingMath.SIZES) {
            assertEquals(BrassRingMath.RING_WIDTH[d], BrassRingMath.hoopWidth(d), "d" + d);
        }
        assertEquals(BrassRingMath.RING_WIDTH[9], BrassRingMath.hoopWidth(10));
        assertEquals(BrassRingMath.RING_WIDTH[2], BrassRingMath.hoopWidth(1));
        assertEquals(BrassRingMath.RING_WIDTH[17], BrassRingMath.hoopWidth(40));
    }

    @Test
    void ringIsOpenInTheMiddleAndClosedAround() {
        for (int d : BrassRingMath.SIZES) {
            int n = 16 * d;
            assertTrue(!BrassRingMath.inRing(d, n / 2, n / 2), "d" + d + " centre is open");
            for (int a = 0; a < 360; a += 5) {      // every ray from the centre crosses the ring
                double rad = Math.toRadians(a);
                boolean hit = false;
                for (double r = 0; r < 8 * d; r += 0.25) {
                    int x = (int) Math.floor(n / 2.0 + r * Math.cos(rad));
                    int y = (int) Math.floor(n / 2.0 + r * Math.sin(rad));
                    hit |= x >= 0 && y >= 0 && x < n && y < n && BrassRingMath.inRing(d, x, y);
                }
                assertTrue(hit, "d" + d + " ring has a gap at " + a + "°");
            }
        }
    }
}
