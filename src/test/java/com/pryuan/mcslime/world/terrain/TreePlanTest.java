package com.pryuan.mcslime.world.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 種樹規劃：樹冠不會碰到別棵樹、果園一片只有一種果樹、每個區塊算出來都一樣。 */
class TreePlanTest {
    private static final int R = 400;

    private static List<TreePlan.Site> fruits(TreePlan p, int x0, int z0, int x1, int z1) {
        List<TreePlan.Site> out = new ArrayList<>();
        p.fruits(x0, z0, x1, z1, out::add);
        return out;
    }

    private static List<TreePlan.Site> woods(TreePlan p, int x0, int z0, int x1, int z1) {
        List<TreePlan.Site> out = new ArrayList<>();
        p.woods(x0, z0, x1, z1, (x, z) -> 9, out::add);
        return out;
    }

    /** 果樹和果樹隔一個樹冠寬，和樹林的樹隔兩種樹冠的半徑；靠在一起的果樹是同一種。 */
    @Test
    void crownsKeepApartAndOrchardsAreOfOneFruit() {
        for (TreePlan.Style style : TreePlan.Style.values()) {
            TreePlan plan = new TreePlan(777L, style);
            List<TreePlan.Site> f = fruits(plan, -R, -R, R, R), w = woods(plan, -R, -R, R, R);
            Set<String> seen = new HashSet<>();
            int near = 0, same = 0;
            for (int i = 0; i < f.size(); i++) {
                TreePlan.Site a = f.get(i);
                seen.add(a.fruit());
                for (int j = 0; j < i; j++) {
                    TreePlan.Site b = f.get(j);
                    double d = Math.hypot(a.x() - b.x(), a.z() - b.z());
                    assertTrue(d >= TreePlan.FRUIT_SPACING, style + " fruit trees " + a + " " + b);
                    if (d < 14) {
                        near++;
                        if (a.fruit().equals(b.fruit())) same++;
                    }
                }
                for (TreePlan.Site b : w) {
                    assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) >= 4.5 + 3.4, style + " fruit tree in a wood " + a + " " + b);
                }
            }
            for (int i = 0; i < w.size(); i++) for (int j = 0; j < i; j++) {
                TreePlan.Site a = w.get(i), b = w.get(j);
                assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) >= 9, style + " trees " + a + " " + b);
            }
            assertEquals(new HashSet<>(style.fruits()), seen, style + " fruit");
            assertTrue(same > near * 0.85, style + " mixed orchards: " + same + " of " + near + " neighbours are of one fruit");
            assertTrue(f.size() > 1200 * style.orchards * 2, style + " fruit trees " + f.size());   // no fewer to find than the old scatter left
            assertTrue(style == TreePlan.Style.RAINBOW || w.size() > 50, style + " woods " + w.size());
        }
    }

    /** 一個區塊一個區塊看，和一次看一大片，是同一批樹。 */
    @Test
    void everyChunkReadsTheSamePlan() {
        for (TreePlan.Style style : TreePlan.Style.values()) {
            Set<TreePlan.Site> all = new HashSet<>(fruits(new TreePlan(5L, style), -96, -96, 95, 95)), parts = new HashSet<>();
            all.addAll(woods(new TreePlan(5L, style), -96, -96, 95, 95));
            for (int x = -96; x < 96; x += 16) {
                for (int z = -96; z < 96; z += 16) {
                    TreePlan p = new TreePlan(5L, style);
                    parts.addAll(fruits(p, x, z, x + 15, z + 15));
                    parts.addAll(woods(p, x, z, x + 15, z + 15));
                }
            }
            assertEquals(all, parts, style.name());
        }
    }

    /** 種出來的樹（四區各一片）：沒有一棵的木頭或樹葉碰到另一棵。 */
    @Test
    void grownTreesDoNotTouch() {
        ArchipelagoTerrain.bind(777L);
        apart(ArchipelagoTerrain.rainbow(), -350, -310);
        apart(ArchipelagoTerrain.ember(), -1120, -1000);
        apart(ArchipelagoTerrain.starlight(), 1180, 960);
        apart(ArchipelagoTerrain.powderfall(), 60, -1700);
    }

    private static final int[][] TURN = {{1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0}};

    private static void apart(TerrainKits.Field f, int x0, int z0) {
        Sculpt s = f.sculpt(x0, z0, x0 + 111, z0 + 111, null);
        Map<List<Integer>, List<int[]>> trees = new HashMap<>();   // foot and kind -> its cells
        for (int x = s.x0; x <= s.x1; x++) for (int z = s.z0; z <= s.z1; z++) for (int y = 1; y < s.height; y++) {
            if (s.get(x, y, z) != Mat.TREE_WOOD) continue;
            int c = s.tree(x, y, z), part = TreeShapes.part(c);
            int[] r = TURN[TreeShapes.facing(c)];
            for (TreeShapes.Shape t : TreeShapes.kind(c).shapes()) {
                if (part < t.first() || part >= t.first() + t.wood().length) continue;
                TreeShapes.Wood w = t.wood()[part - t.first()];
                if (w.y() < -90) continue;   // a big tree's shared filling: it does not say where its tree stands
                int fx = x - r[0] * w.x() - r[1] * w.z(), fy = y - w.y(), fz = z - r[2] * w.x() - r[3] * w.z();
                trees.computeIfAbsent(List.of(fx, fy, fz, c >> 12, t.first()), k -> {
                    List<int[]> cells = new ArrayList<>();
                    for (int[] l : t.leaves()) cells.add(new int[]{fx + r[0] * l[0] + r[1] * l[2], fy + l[1], fz + r[2] * l[0] + r[3] * l[2]});
                    for (TreeShapes.Wood l : t.wood()) if (l.y() > -90) cells.add(new int[]{fx + r[0] * l.x() + r[1] * l.z(), fy + l.y(), fz + r[2] * l.x() + r[3] * l.z()});
                    int shape = List.of(TreeShapes.kind(c).shapes()).indexOf(t);
                    for (double[] b : TreeShapes.crown(TreeShapes.kind(c), shape, TreeShapes.facing(c), fx, fy, fz))   // the big trees' clouds of leaves
                        for (int bx = (int) Math.floor(b[0] - b[3]); bx <= b[0] + b[3]; bx++) for (int by = (int) Math.floor(b[1] - b[4]); by <= b[1] + b[4]; by++)
                            for (int bz = (int) Math.floor(b[2] - b[5]); bz <= b[2] + b[5]; bz++) {
                                double ex = (bx + 0.5 - b[0]) / b[3], ey = (by + 0.5 - b[1]) / b[4], ez = (bz + 0.5 - b[2]) / b[5];
                                if (ex * ex + ey * ey + ez * ez <= 1) cells.add(new int[]{bx, by, bz});
                            }
                    return cells;
                });
            }
        }
        assertTrue(trees.size() > 1, "only " + trees.size() + " trees at " + x0 + " " + z0);
        for (List<Integer> a : trees.keySet()) for (List<Integer> b : trees.keySet()) {
            if (a != b && palm(a) && palm(b)) assertTrue(Math.hypot(a.get(0) - b.get(0), a.get(2) - b.get(2)) >= 15, "fronds meet: " + a + " and " + b);
        }
        Map<List<Integer>, List<Integer>> owner = new HashMap<>();
        trees.forEach((id, cells) -> cells.forEach(c -> owner.put(List.of(c[0], c[1], c[2]), id)));
        trees.forEach((id, cells) -> {
            for (int[] c : cells) for (int[] d : new int[][]{{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                List<Integer> o = owner.get(List.of(c[0] + d[0], c[1] + d[1], c[2] + d[2]));
                assertTrue(o == null || o.equals(id), "trees touch: " + id + " and " + o);
            }
        });
    }

    /** 棕櫚的葉子不在樹形資料裡：從樹腳最遠伸出 7.9 格（樹幹歪 1.4、葉子 6.5）。 */
    private static boolean palm(List<Integer> tree) {
        TreeShapes.Kind k = TreeShapes.Kind.values()[tree.get(3) >> 4];
        return k == TreeShapes.Kind.EV_PALM || k == TreeShapes.Kind.MAGMA_PALM;
    }

    /** 規劃裡的果樹，就是這一區本來會長的野生果樹。 */
    @Test
    void orchardsGrowTheZonesOwnFruit() throws IOException {
        Map<TreePlan.Style, String> biome = Map.of(TreePlan.Style.RAINBOW, "rainbow_fields", TreePlan.Style.EMBER, "ember_valley_basin",
                TreePlan.Style.STRAND, "starlight_strand_blue", TreePlan.Style.POWDER, "powderfall_bluffs");
        for (String fruit : List.of("cuberry", "pogofruit", "pomegranite", "prickle_pear", "mint_mango", "phase_lemon", "polaricherry")) {
            String tag = "/data/mcslime/tags/worldgen/biome/has_flora_" + fruit + ".json";
            try (var in = new InputStreamReader(TreePlanTest.class.getResourceAsStream(tag), StandardCharsets.UTF_8)) {
                String values = JsonParser.parseReader(in).toString();
                biome.forEach((style, b) -> assertEquals(values.contains("mcslime:" + b), style.fruits().contains(fruit), fruit + " in " + b));
            }
        }
    }
}
