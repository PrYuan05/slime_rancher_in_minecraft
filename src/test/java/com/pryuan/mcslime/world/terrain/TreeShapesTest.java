package com.pryuan.mcslime.world.terrain;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The outdoor trees of the four zones ({@link TreeShapes}): whole, in vanilla widths, and the same from every chunk. */
class TreeShapesTest {
    @Test
    void codesComeBack() {
        for (TreeShapes.Kind k : TreeShapes.Kind.values())
            for (int f = 0; f < 4; f++)
                for (int p = 0; p < k.parts().length; p++) {
                    int code = TreeShapes.code(k, f, p);
                    assertEquals(k, TreeShapes.kind(code));
                    assertEquals(f, TreeShapes.facing(code));
                    assertEquals(p, TreeShapes.part(code));
                }
    }

    /** The user, 2026-12-23: a block, half a block or a fence post wide, nothing else; later that day the palms got SR2's own ringed trunk and thin leaves. */
    @Test
    void woodIsAsWideAsVanillaWood() {
        for (TreeShapes.Kind k : TreeShapes.Kind.values())
            for (TreeShapes.Wood w : k.parts()) {
                boolean palm = k == TreeShapes.Kind.EV_PALM || k == TreeShapes.Kind.MAGMA_PALM;
                assertTrue(palm ? w.frond() || w.width() > 4 && w.width() <= 20 : w.width() == 16 || w.width() == 8 || w.width() == 4, k + " " + w);
            }
    }

    /** From the foot, wood holds to wood over faces, edges and corners, leaves to wood or leaves over faces. */
    @Test
    void everyShapeIsInOnePiece() {
        for (TreeShapes.Kind k : TreeShapes.Kind.values())
            for (TreeShapes.Shape t : k.shapes()) {
                Set<List<Integer>> wood = new HashSet<>(), leaves = new HashSet<>(), on = new HashSet<>();
                for (TreeShapes.Wood w : t.wood()) if (w.y() > -90) wood.add(List.of(w.x(), w.y(), w.z()));   // the big trees' last pieces are no cells of their own
                for (int[][] more : new int[][][]{t.core(), t.fill()}) for (int[] c : more) wood.add(List.of(c[0], c[1], c[2]));
                for (int[] c : t.leaves()) leaves.add(List.of(c[0], c[1], c[2]));
                ArrayDeque<List<Integer>> q = new ArrayDeque<>();
                for (List<Integer> c : wood) if (c.get(1) <= 0 && on.add(c)) q.add(c);
                assertFalse(q.isEmpty(), k + " " + t.name() + " has no foot");
                while (!q.isEmpty()) {
                    List<Integer> c = q.poll();
                    for (int i = 0; i < 27; i++) {
                        int dx = i % 3 - 1, dy = i / 3 % 3 - 1, dz = i / 9 - 1;
                        List<Integer> n = List.of(c.get(0) + dx, c.get(1) + dy, c.get(2) + dz);
                        boolean side = Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1;
                        if ((wood.contains(n) && (side || wood.contains(c)) || side && leaves.contains(n)) && on.add(n)) q.add(n);
                    }
                }
                wood.addAll(leaves);
                wood.removeAll(on);
                assertTrue(wood.isEmpty(), k + " " + t.name() + ": loose " + wood);
            }
    }

    @Test
    void blockstatesHaveEveryPart() throws Exception {
        for (TreeShapes.Kind k : TreeShapes.Kind.values()) {
            JsonObject v = JsonParser.parseString(new String(TreeShapesTest.class.getResourceAsStream("/assets/mcslime/blockstates/" + k.id + ".json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("variants");
            assertEquals((k.turns() ? 4 : 1) * k.parts().length, v.size(), k.id);
            for (String f : k.turns() ? new String[]{"facing=north,", "facing=east,", "facing=south,", "facing=west,"} : new String[]{""})
                for (int p = 0; p < k.parts().length; p++) assertTrue(v.has(f + "part=" + p), k.id + " " + f + " " + p);
        }
    }

    /** Chunk by chunk or in one window, the same wood stands in the same cells. */
    @Test
    void everyChunkDrawsTheSameTrees() {
        ArchipelagoTerrain.bind(777L);
        same(ArchipelagoTerrain.rainbow(), -304, -240);
        same(ArchipelagoTerrain.ember(), -1184, -944);
        same(ArchipelagoTerrain.starlight(), 1136, 1152);
        same(ArchipelagoTerrain.powderfall(), 0, -1456);
    }

    private static void same(TerrainKits.Field f, int x0, int z0) {
        Sculpt all = f.sculpt(x0, z0, x0 + 47, z0 + 47, null);
        int wood = 0;
        for (int i = 0; i < 9; i++) {
            Sculpt s = f.sculpt(x0 + i % 3 * 16, z0 + i / 3 * 16, x0 + i % 3 * 16 + 15, z0 + i / 3 * 16 + 15, null);
            for (int x = s.x0; x <= s.x1; x++)
                for (int z = s.z0; z <= s.z1; z++)
                    for (int y = 0; y < s.height; y++) {
                        boolean a = s.get(x, y, z) == Mat.TREE_WOOD, b = all.get(x, y, z) == Mat.TREE_WOOD;
                        assertTrue(a == b && s.tree(x, y, z) == all.tree(x, y, z), "tree cut at " + x + " " + y + " " + z);
                        if (a) wood++;
                    }
        }
        assertTrue(wood > 0, "no tree near " + x0 + " " + z0);
    }

    /** Every palm leaf hangs on one log at the top of its trunk (it falls with it), and no other tree has any. */
    @Test
    void palmLeavesHangOnTheTopOfTheTrunk() {
        for (TreeShapes.Kind k : TreeShapes.Kind.values()) {
            int leaves = 0, held = 0, hubs = 0;
            for (int p = 0; p < k.parts().length; p++) {
                if (k.parts()[p].frond()) leaves++;
                int n = TreeShapes.held(k, p, 1).size();
                held += n;
                if (n > 0) hubs++;
            }
            assertEquals(leaves, held, k.id);
            assertEquals(leaves > 0 ? k.shapes().length : 0, hubs, k.id);
        }
    }

    /** The labyrinth's straight trunks come after the wild cypresses: those keep their numbers (old saves), and nothing in the wild takes the new ones. */
    @Test
    void theStraightTrunksAreTheLabyrinths() {
        TreeShapes.Kind cypress = TreeShapes.Kind.RF_CYPRESS;
        assertEquals(3, cypress.count());
        assertEquals(List.of("cypress_1", "cypress_2", "cypress_3", "straight_1", "straight_2", "laby_1", "laby_2"), java.util.Arrays.stream(cypress.shapes()).map(TreeShapes.Shape::name).toList());
        String[] boxes = {"4 0 1 15 16 15", "2 0 1 16 16 15"};   // the third shape's two pieces, the last ones there were
        for (int p = 0; p < 2; p++) assertEquals(boxes[p], String.join(" ", java.util.Arrays.stream(cypress.parts()[4 + p].box()).mapToObj(String::valueOf).toList()));
        assertTrue(cypress.parts().length > 11);
        for (int p = 6; p < 11; p++) {
            TreeShapes.Wood w = cypress.parts()[p];
            assertTrue(w.x() == 0 && w.z() == 0 && w.width() == 8 && w.box()[0] + w.box()[3] == 16 && w.box()[2] + w.box()[5] == 16, "piece " + p + " is not upright in the middle of its block: " + w);
        }
        for (TreeShapes.Kind k : TreeShapes.Kind.values()) if (k != cypress && k != TreeShapes.Kind.AURORA_PINE) assertEquals(k.shapes().length, k.count(), k.id);
    }

    /** The labyrinth's round trees have SR2's own trunks. They too come last, so the wild pines and what the old worlds hold stay as they were. */
    @Test
    void theRoundTrunksAreTheLabyrinths() {
        TreeShapes.Kind pine = TreeShapes.Kind.AURORA_PINE;
        assertEquals(List.of("aurora_1", "laby_3"), java.util.Arrays.stream(pine.shapes()).map(TreeShapes.Shape::name).toList());
        assertEquals(1, pine.count());
        for (TreeShapes.Kind k : TreeShapes.Kind.values()) {
            for (int i = 0; i < k.shapes().length; i++) assertEquals(i >= k.count(), k.shapes()[i].name().matches("(laby|straight)_.*"), k.id + " " + i);
        }
    }
}
