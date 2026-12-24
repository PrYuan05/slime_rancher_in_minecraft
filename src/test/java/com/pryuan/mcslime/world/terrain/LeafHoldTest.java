package com.pryuan.mcslime.world.terrain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Leaves fall once the wood that held them is gone ({@link LeafHold}): never from an uncut tree, all of them from a felled one. */
class LeafHoldTest {
    private final Map<List<Integer>, Integer> wood = new HashMap<>();
    private final Set<List<Integer>> leaves = new HashSet<>();

    private int at(int x, int y, int z) {
        return wood.getOrDefault(List.of(x, y, z), -1);
    }

    /** A tree as the terrain lays it, the big ones' crowns without their ragged edge. Returns its wood. */
    private List<List<Integer>> plant(TreeShapes.Kind kind, int shape, int facing, int x, int y, int z) {
        TreeShapes.Shape t = kind.shapes()[shape];
        int[] r = TreeShapes.TURN[facing];
        List<List<Integer>> mine = new ArrayList<>();
        for (int i = 0; i < t.wood().length; i++) {
            TreeShapes.Wood w = t.wood()[i];
            if (w.frond() || w.y() < -90) continue;
            List<Integer> p = List.of(x + r[0] * w.x() + r[1] * w.z(), y + w.y(), z + r[2] * w.x() + r[3] * w.z());
            wood.put(p, TreeShapes.code(kind, facing, t.first() + i));
            leaves.remove(p);
            mine.add(p);
        }
        for (int[] c : t.leaves()) leaf(List.of(x + r[0] * c[0] + r[1] * c[2], y + c[1], z + r[2] * c[0] + r[3] * c[2]));
        for (double[] c : TreeShapes.crown(kind, shape, facing, x, y, z))
            for (int px = (int) (c[0] - c[3]); px <= c[0] + c[3]; px++)
                for (int py = (int) (c[1] - c[4]); py <= c[1] + c[4]; py++)
                    for (int pz = (int) (c[2] - c[5]); pz <= c[2] + c[5]; pz++)
                        if (Math.pow((px - c[0]) / c[3], 2) + Math.pow((py + 0.5 - c[1]) / c[4], 2) + Math.pow((pz - c[2]) / c[5], 2) < 1) leaf(List.of(px, py, pz));
        return mine;
    }

    private void leaf(List<Integer> p) {
        if (!wood.containsKey(p)) leaves.add(p);
    }

    /** As the game does it: the wood goes, then the leaves it alone held, unless another tree holds them. */
    private int cut(List<Integer> p) {
        int code = wood.remove(p), fell = 0;
        for (int[] c : LeafHold.loosened(code, p.get(0), p.get(1), p.get(2), this::at)) {
            List<Integer> l = List.of(c[0], c[1], c[2]);
            if (leaves.contains(l) && !LeafHold.held(c[0], c[1], c[2], this::at)) {
                leaves.remove(l);
                fell++;
            }
        }
        return fell;
    }

    @Test
    void aFelledTreeLosesEveryLeafAndNoSoonerThanItsWood() {
        for (TreeShapes.Kind kind : TreeShapes.Kind.values()) {
            for (int s = 0; s < kind.shapes().length; s++) {
                for (int facing = 0; facing < (kind.turns() ? 4 : 1); facing++) {
                    if (kind == TreeShapes.Kind.SS_GREAT && facing > 0) continue;
                    wood.clear();
                    leaves.clear();
                    List<List<Integer>> mine = plant(kind, s, facing, 100, 60, -300);
                    int all = leaves.size();
                    String name = kind + "/" + s + " facing " + facing;
                    int step = Math.max(1, all / 200);
                    int i = 0;
                    for (List<Integer> l : leaves)
                        if (i++ % step == 0) assertTrue(LeafHold.held(l.get(0), l.get(1), l.get(2), this::at) || kind == TreeShapes.Kind.SS_GREAT, name + ": nothing holds " + l + " while the tree stands");
                    Collections.shuffle(mine, new Random(s * 31L + facing));
                    for (List<Integer> p : mine) cut(p);
                    assertEquals(0, leaves.size(), name + ": of " + all + " leaves some stay in the air");
                }
            }
        }
    }

    /** One twig cut from a big tree: only the leaves by it go. */
    @Test
    void onlyThePartThatHangsLooseFalls() {
        List<List<Integer>> mine = plant(TreeShapes.Kind.SS_MIDDAY, 0, 0, 0, 0, 0);
        int all = leaves.size();
        for (List<Integer> p : mine.subList(0, 20)) cut(p);
        assertTrue(leaves.size() > all * 0.8, "20 blocks of a big tree's foot took " + (all - leaves.size()) + " of " + all + " leaves");
    }

    @Test
    void theNextTreeKeepsItsLeaves() {
        for (TreeShapes.Kind kind : List.of(TreeShapes.Kind.RF_CYPRESS, TreeShapes.Kind.CRIMSON_SPRUCE, TreeShapes.Kind.RF_BONSAI, TreeShapes.Kind.REDWOOD, TreeShapes.Kind.EV_CHARWOOD)) {
            wood.clear();
            leaves.clear();
            plant(kind, 0, 1, 5, 0, 1);
            Set<List<Integer>> next = new HashSet<>(leaves);
            List<List<Integer>> first = plant(kind, 1, 0, 0, 0, 0);
            next.removeIf(l -> !leaves.contains(l));
            for (List<Integer> p : first) if (wood.containsKey(p)) cut(p);
            assertTrue(leaves.containsAll(next), kind + ": the next tree lost leaves");
            next.forEach(leaves::remove);
            assertEquals(Set.of(), leaves, kind + ": the felled tree's own leaves stay");
        }
    }

    /** In the real terrain: what is marked to fall hangs on a tree that stands there, and nothing but leaves is marked. */
    @Test
    void theTerrainsCrownsKnowTheirTrees() {
        com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.bind(777L);
        crowns(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.rainbow(), -504, -280);
        crowns(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ember(), -1224, -984);
        crowns(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight(), 1136, 1152);
        crowns(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight(), 1072, 1088);   // mangroves with the raggedest edges
        crowns(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.powderfall(), 80, -1376);
    }

    private static void crowns(TerrainKits.Field f, int x0, int z0) {
        Sculpt s = f.sculpt(x0 - 28, z0 - 28, x0 + 107, z0 + 107, null);
        LeafHold.WoodAt wood = (x, y, z) -> s.get(x, y, z) == Mat.TREE_WOOD ? s.tree(x, y, z) : -1;
        int marked = 0, loose = 0;
        for (int x = x0 + 20; x < x0 + 60; x++)   // far enough inside for the whole tree to be in the window
            for (int z = z0 + 20; z < z0 + 60; z++)
                for (int y = 0; y < s.height; y++) {
                    if (!s.falls(x, y, z)) continue;
                    marked++;
                    assertNotEquals(Mat.TREE_WOOD, s.get(x, y, z), "wood marked as leaves");
                    if (!LeafHold.held(x, y, z, wood)) loose++;
                }
        assertTrue(marked > 20, "no crown near " + x0 + " " + z0 + ": " + marked);
        assertEquals(0, loose, loose + " of " + marked + " leaves near " + x0 + " " + z0 + " hang on nothing");
    }
}
