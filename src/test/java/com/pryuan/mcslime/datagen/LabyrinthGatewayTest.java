package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SR2's two ways into the Grey Labyrinth (LabyrinthGateway): the beam receiver opens a beam door, and only past that
 * door, in a closed rock chamber, stand the rainbow arch and the portal. Checked in the Ember Valley gate (behind the
 * Boom Gordo) and the Starlight Strand rift (behind the Flutter Gordo).
 */
class LabyrinthGatewayTest {
    private record Gate(String story, String flag, com.pryuan.mcslime.world.gateway.RainbowArch.Style style, int door) {}

    private static final List<Gate> GATES = List.of(
            new Gate("ev_labyrinth_gate_v2", PortalNetwork.BEAM_EMBER_LABYRINTH, com.pryuan.mcslime.world.gateway.RainbowArch.Style.EMBER_WIDE, EmberGate.DOOR),
            new Gate("ss_labyrinth_rift_v2", PortalNetwork.BEAM_STARLIGHT_LABYRINTH, com.pryuan.mcslime.world.gateway.RainbowArch.Style.STRAND_WIDE, StrandGate.DOOR));

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    /** Only the two feet of the Strand door's arch stop anyone, not its ring, its seal or its sill (StrandBeamDoorBlock.getCollisionShape). */
    private static boolean leg(String id) {
        int[] c = com.pryuan.mcslime.block.StrandBeamDoorData.CELLS[Integer.parseInt(id.replaceAll(".*part=(\\d+).*", "$1"))];
        return Math.abs(c[0]) == 3 && c[1] < 4;
    }

    private static boolean passable(String id) {
        return id == null || id.startsWith("mcslime:strand_beam_door") && !leg(id) || id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.startsWith("mcslime:rainbow_arch_veil") || id.startsWith("mcslime:labyrinth_prism_curtain")
                || id.startsWith("minecraft:lantern") || id.startsWith("minecraft:soul_lantern") || id.startsWith("mcslime:labyrinth_capsule_lamp") || id.contains("glow_lichen") || id.startsWith("mcslime:story_portal") || id.startsWith("mcslime:light")
                || id.startsWith("mcslime:radiant") || id.contains("amethyst") || id.startsWith("minecraft:light") || id.contains("torch") || id.contains("vine") || id.contains("grass") || SsRiftPassageTest.soft(id);
    }

    /** Cells a player (2 tall) can reach from {@code start}, walking through passable cells; the door's 3 x 3 shut. */
    private static Set<Long> reach(StoryStructureBuilder.TemplateGrid g, int[] start, Set<Long> shut, int[] size) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] < -1 || c[1] < 0 || c[2] < -1 || c[0] > size[0] || c[1] > size[1] || c[2] > size[2]) continue;
            long k = key(c[0], c[1], c[2]);
            if (seen.contains(k) || shut.contains(k) || !passable(g.idAt(c[0], c[1], c[2]))) continue;
            seen.add(k);
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2]});
        }
        return seen;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
    }

    /** The seam runs into the Strand's gate, so it must stand whichever colour its start chunk is. */
    @Test
    void theStrandGateStandsOnBothSidesOfTheSeam() throws java.io.IOException {
        try (var in = LabyrinthGatewayTest.class.getResourceAsStream("/data/mcslime/worldgen/structure/story_ss_labyrinth_rift.json")) {
            String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(json.contains("mcslime:starlight_strand_pink") && json.contains("mcslime:starlight_strand_blue"), "the gate is bound to one side");
        }
    }

    /** A world whose gate is only half generated goes on with the old template; among the generated files runData would delete it. */
    @Test
    void theOldGatesTemplatesAreKeptForOldWorlds() {
        java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();   // Gradle runs the tests from a folder below the project
        while (root != null && !java.nio.file.Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        assertNotNull(root, "the project's folder");
        for (String old : List.of("ev_labyrinth_gate", "ss_labyrinth_rift")) {
            assertTrue(java.nio.file.Files.exists(root.resolve("src/main/resources/data/mcslime/structure/story/" + old + ".nbt")), old);
            assertFalse(java.nio.file.Files.exists(root.resolve("src/generated/resources/data/mcslime/structure/story/" + old + ".nbt")), old);
        }
    }

    @Test
    void theBeamDoorAloneStandsBetweenTheReceiverAndTheArch() {
        for (Gate gate : GATES) {
            var g = StoryStructureBuilder.gridForTest(gate.story(), 0);
            int[] door = g.cellsOf("mcslime:plort_door[").stream()
                    .filter(c -> gate.flag().equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
            assertNotNull(door, gate.story() + ": no beam door for " + gate.flag());
            assertEquals(gate.door(), g.nbtAt(door[0], door[1], door[2]).getIntOr("Width", 0));
            int[] orb = g.cellsOf("mcslime:light_orb").stream()
                    .filter(c -> gate.flag().equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
            assertNotNull(orb, gate.story() + ": no receiver for " + gate.flag());
            for (int[] p : g.cellsOf("mcslime:radiant_projector[")) {   // turned at the receiver from the start, the puzzle solves itself
                String id = g.idAt(p[0], p[1], p[2]);
                String at = p[0] == orb[0] ? (orb[2] > p[2] ? "south" : "north") : p[2] == orb[2] ? (orb[0] > p[0] ? "east" : "west") : "none";
                assertTrue(!id.contains("facing=" + at), gate.story() + ": the projector already points at the receiver");
            }

            // #128's prism curtain fills the opening now, cell for cell where the rainbow veil was, dark until the beam opens the gate
            assertEquals(0, g.cellsOf("mcslime:rainbow_arch_veil").size(), gate.story() + ": a rainbow veil cell left");
            List<int[]> veil = g.cellsOf("mcslime:labyrinth_prism_curtain[");
            for (int[] v : veil) {
                String id = g.idAt(v[0], v[1], v[2]);
                assertTrue(id.contains("lit=false"), gate.story() + ": the curtain is lit before the beam opens the gate at " + v[0] + "," + v[1] + "," + v[2]);
                assertEquals("mcslime:rainbow_arch_veil", g.nbtAt(v[0], v[1], v[2]).getStringOr("id", ""), gate.story() + ": a curtain cell without the gate's block entity");
            }
            var style = gate.style();
            boolean ember = style == com.pryuan.mcslime.world.gateway.RainbowArch.Style.EMBER_WIDE;
            long veilCells = com.pryuan.mcslime.world.gateway.RainbowArch.cells(style).stream().filter(c -> c.part() == com.pryuan.mcslime.world.gateway.RainbowArch.Part.VEIL).count();
            // Strand (SR2 7:40:36, SR2's size at 70 %): 7 x 8, 5 on the foot and under the top row, 3 on top; Ember (9:10:14, wide and stepped, SR2's size at 70 %): 9 x 9 and 7 + 7
            assertEquals(ember ? 95 : 69, veilCells, gate.story() + ": the whole opening, its corners cut");
            long opening = veil.stream().filter(v -> g.idAt(v[0], v[1], v[2]).contains("side=false")).count();
            assertEquals(3L * style.openH, opening, gate.story() + ": the walk-through is the pads' 3 columns, the opening's height");
            assertTrue(veil.size() >= veilCells, gate.story() + ": the rainbow does not fill the gate's opening");
            List<int[]> stairs = g.cellsOf("mcslime:rainbow_labyrinth_stone_brick_stairs");
            assertEquals(0, stairs.size(), gate.story() + ": the old arch's rounded corners are gone (SR2 7:40:36: the corners are cut)");
            // SR2 7:40:36 and 9:10:14: the prism curtain fills only the frame's opening, it does not run on across the hall
            assertEquals(veilCells - 3L * style.openH, veil.size() - opening, gate.story() + ": the curtain past the walk-through is the opening's outer columns only");
            {   // #122's capsule wall lamps (user): every one on a wall, facing out of it
                List<int[]> lamps = g.cellsOf("mcslime:labyrinth_capsule_lamp");
                assertTrue(lamps.size() >= 17, gate.story() + ": the frame's, the door's and the walls' lamps " + lamps.stream().map(l -> l[0] + "," + l[1] + "," + l[2] + " " + g.idAt(l[0], l[1], l[2]).replace("mcslime:labyrinth_capsule_lamp", "")).toList());
                assertEquals(0, g.cellsOf("minecraft:").stream().filter(c -> g.idAt(c[0], c[1], c[2]).contains("lantern")).count(), gate.story() + ": no lantern left");
                assertEquals(0, g.cellsOf("minecraft:iron_chain").size(), gate.story() + ": no chains");
                for (int[] l : lamps) {
                    String id = g.idAt(l[0], l[1], l[2]);
                    int ox = id.contains("facing=east") ? 1 : id.contains("facing=west") ? -1 : 0, oz = id.contains("facing=south") ? 1 : id.contains("facing=north") ? -1 : 0;
                    String back = g.idAt(l[0] - ox, l[1], l[2] - oz);
                    assertTrue(back != null && !back.equals("minecraft:cave_air") && !back.equals("minecraft:air"), gate.story() + ": a lamp with no wall behind it at " + l[0] + "," + l[1] + "," + l[2] + " " + id + " (" + back + ")");
                }
            }
            if (!ember) assertTrue(g.cellsOf("mcslime:labyrinth_stone_brick_stairs").size() >= 6, gate.story() + ": the lintel's brackets");
            if (ember) assertTrue(g.cellsOf("minecraft:glow_lichen").size() >= 4, gate.story() + ": no glow lichen on the chamber's ceiling");
            assertEquals(0, g.cellsOf("mcslime:chiseled_labyrinth_brick").size(), gate.story() + ": no keystone (SR2's frame has none)");
            if (ember) assertTrue(g.cellsOf("minecraft:").stream().filter(c -> g.idAt(c[0], c[1], c[2]).contains("amethyst")).count() >= 6, gate.story() + ": no glow on the wall behind the gate");
            for (int[] v : veil) assertEquals(gate.flag(), g.nbtAt(v[0], v[1], v[2]).getStringOr("GateId", ""), gate.story() + ": veil on another gate");
            // one 8 x 8 block picture over the plane: the cell above is the next tile row, the cell toward -x (-z) the next column
            for (int[] v : veil) {
                String id = g.idAt(v[0], v[1], v[2]);
                boolean ax = id.contains("axis=x");
                String up = g.idAt(v[0], v[1] + 1, v[2]);
                if (up != null && up.startsWith("mcslime:labyrinth_prism_curtain["))
                    assertEquals((tile(id, "row") + 1) % 8, tile(up, "row"), gate.story() + ": the picture breaks going up at " + v[0] + "," + v[1] + "," + v[2]);
                String back = g.idAt(v[0] - (ax ? 1 : 0), v[1], v[2] - (ax ? 0 : 1));
                if (back != null && back.startsWith("mcslime:labyrinth_prism_curtain["))
                    assertEquals((tile(id, "col") + 1) % 8, tile(back, "col"), gate.story() + ": the picture breaks across at " + v[0] + "," + v[1] + "," + v[2]);
            }
            for (int[] s : stairs) {   // a stair's fill is its column's tile, the veil under it the same column
                String below = g.idAt(s[0], s[1] - 1, s[2]);
                assertTrue(below.startsWith("mcslime:labyrinth_prism_curtain["), gate.story() + ": no veil under a rainbow stair");
                assertEquals(tile(below, "col"), tile(g.idAt(s[0], s[1], s[2]), "col"), gate.story() + ": a rainbow stair's tile is off its column");
            }
            List<int[]> pads = g.cellsOf("mcslime:story_portal");
            assertEquals(9, pads.size(), gate.story() + ": one 3 x 3 portal");
            for (int[] p : pads) assertEquals(gate.flag(), g.nbtAt(p[0], p[1], p[2]).getStringOr("UnlockFlag", ""));
            for (int[] p : pads) assertTrue(g.nbtAt(p[0], p[1], p[2]).getBooleanOr("NoBeam", false), gate.story() + ": the pads draw no light shaft (SR2's curtain has none)");
            int[] mid = pads.get(4);

            boolean alongX = g.idAt(door[0], door[1], door[2]).contains("axis=x");
            Set<Long> shut = new HashSet<>();
            for (int a = -gate.door() / 2; a <= gate.door() / 2; a++) for (int h = 0; h < g.nbtAt(door[0], door[1], door[2]).getIntOr("Height", 0); h++)
                shut.add(key(door[0] + (alongX ? a : 0), door[1] + h, door[2] + (alongX ? 0 : a)));
            int[] size = {g.sx(), g.sy(), g.sz()};
            int[] onPads = {mid[0], mid[1] + 1, mid[2]};
            Set<Long> shutIn = reach(g, onPads, shut, size);
            assertFalse(shutIn.contains(key(orb[0], orb[1] + 1, orb[2])) || shutIn.contains(key(orb[0] + 1, orb[1], orb[2])),
                    gate.story() + ": the arch's chamber reaches the receiver round the shut door");
            for (long k : shutIn) {
                int x = (int) (k >> 40) - 64, z = (int) (k & 0xFFFFF) - 64;
                assertTrue(x >= 0 && z >= 0 && x < g.sx() && z < g.sz(), gate.story() + ": the arch's chamber is open to the outside at " + x + "," + z);
            }
            Set<Long> open = reach(g, onPads, Set.of(), size);
            assertTrue(open.size() > shutIn.size() + 20, gate.story() + ": the open door does not lead anywhere");
        }
    }

    /**
     * L6 routes B3/B4: the Ember gate's face is SR2's arched wall in the volcanic cliff (9:09:24, t=32964: arches
     * stepping back into a round-headed niche, salmon-red bands on lavender stone, vines over it, the small doorway at
     * its foot) and the dark cave past it has charred trees and orange spiky plants (9:09:38, t=32978).
     */
    private static void assertFree(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String id = String.valueOf(g.idAt(x, y, z));
        assertTrue(id.contains("air") || id.contains("light["), "something in the beam at " + x + "," + y + "," + z + ": " + id);
    }

    @Test
    void theStrandGateHasWhatStandsAndGrowsInSr2sCavesEveryThingWhole() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift_v2", 0);
        whole(g, "strand_tree", com.pryuan.mcslime.block.StrandGatePartsData.TREE.length, 5);
        whole(g, "strand_bell_shrooms", com.pryuan.mcslime.block.StrandGatePartsData.BELL.length, 15);
        whole(g, "strand_shelf_shroom", com.pryuan.mcslime.block.StrandGatePartsData.SHELF.length, 9);
        assertTrue(first(g, "strand_roots") >= 12, "roots out of the walls");
        // the four great arches over the void: every bar of the round edge, as deep as the arch
        for (int i = 0; i < com.pryuan.mcslime.block.StrandGatePartsData.ARCH.length; i++)
            assertEquals(4 + 2 + 2 + 9, g.cellsOf("mcslime:strand_arch[part=" + i + ",").size(), "bar " + i + " of the great arches");
        assertEquals(2, first(g, "strand_beam_door"), "a copper ring, an arch and a seal on either side of the beam door");
        whole(g, "strand_beam_door", com.pryuan.mcslime.block.StrandBeamDoorData.CELLS.length, 2);
        int[] door = g.cellsOf("mcslime:plort_door[").getFirst();
        assertTrue(g.nbtAt(door[0], door[1], door[2]).getBooleanOr("Bronze", false), "SR2's copper gate, not the stone slab");
        for (int side : new int[]{-3, 3}) for (int i = 0; i < 3; i++)
            assertEquals("mcslime:labyrinth_niche_lamp[part=" + i + ",rotation=12]", g.idAt(door[0] + 3, door[1] + 1 + i, door[2] + side), "a tall lamp by either foot of the door's arch");
        assertEquals(18, g.cellsOf("mcslime:labyrinth_lilac_arch[").size(), "two round arches of 9 stones on the way to the hall");
        assertTrue(g.cellsOf("mcslime:labyrinth_floating_stone[").size() >= 10, "stones afloat");
        assertTrue(g.cellsOf("mcslime:labyrinth_copper_pendant").size() >= 8, "copper pendants");
        assertTrue(g.cellsOf("mcslime:labyrinth_pot_").size() >= 10, "clay pots");
        for (String s : new String[]{"mcslime:labyrinth_copper_", "mcslime:labyrinth_lamp_chain"}) for (int[] c : g.cellsOf(s)) {
            String over = g.idAt(c[0], c[1] + 1, c[2]);
            assertTrue(over != null && !over.contains("air") && !over.contains("light["), s + " that hangs on nothing at " + c[0] + "," + c[1] + "," + c[2]);
        }
    }

    private static long first(StoryStructureBuilder.TemplateGrid g, String name) {
        return g.cellsOf("mcslime:" + name + "[").stream().filter(c -> g.idAt(c[0], c[1], c[2]).endsWith("part=0]")).count();
    }

    private static void whole(StoryStructureBuilder.TemplateGrid g, String name, int parts, int least) {
        long n = first(g, name);
        assertTrue(n >= least, name + ": " + n);
        assertEquals(n * parts, g.cellsOf("mcslime:" + name + "[").size(), name + ": not every one is whole");
    }

    @Test
    void theEmberGateIsAnArchedWallWithACharredCaveBehindIt() {
        var g = StoryStructureBuilder.gridForTest("ev_labyrinth_gate_v2", 0);
        assertTrue(g.cellsOf(StoryStructureBuilder.EV_WALL_TRIM).size() >= 60, "the arches' trim bands");
        assertTrue(g.cellsOf(StoryStructureBuilder.EV_WALL_PANEL).size() >= 100, "the niche's stone panels");
        assertTrue(g.cellsOf("minecraft:vine").size() >= 3, "vines hang over the arches");
        // what SR2 has in there (user: 太平淡了 沒有裝飾建築也都太方正), and every thing of several cells whole
        long trunks = g.cellsOf("mcslime:ember_dead_tree[").stream().filter(c -> g.idAt(c[0], c[1], c[2]).endsWith("part=0]")).count();
        assertTrue(trunks >= 4, "dead trees in the tunnel, the hall and its bays: " + trunks);
        assertEquals(27, g.cellsOf("mcslime:labyrinth_lilac_arch[").size(), "three round arches of 9 stones in the tunnel");
        assertTrue(g.cellsOf("mcslime:labyrinth_wine_ring[").size() >= 55, "the wall's round rims");
        var vines = com.pryuan.mcslime.block.EmberGatePartsData.VINES;
        for (int v = 0; v < vines.length; v++) for (int i = 0; i < vines[v].length; i++) // one left out is a gap in the vine: add its cell to ROCK in build_gate_parts.py
            assertEquals(1, g.cellsOf("mcslime:ember_red_vine[part=" + i + ",vine=" + v + "]").size(), "vine " + v + " is whole, part " + i);
        assertTrue(g.cellsOf("mcslime:labyrinth_floating_stone[").size() >= 8, "stones afloat in the hall");
        assertTrue(g.cellsOf("mcslime:ember_stalactite").size() >= 8, "stalactites");
        assertTrue(g.cellsOf("mcslime:labyrinth_copper_pendant").size() >= 10, "copper pendants before the beam door and the portal");
        assertTrue(g.cellsOf("mcslime:labyrinth_pot_").size() >= 8, "clay pots");
        assertTrue(g.cellsOf("mcslime:labyrinth_violet_boulder").size() >= 60, "fallen stones");
        for (int[] c : g.cellsOf("mcslime:labyrinth_copper_")) {
            String over = g.idAt(c[0], c[1] + 1, c[2]);
            assertTrue(over != null && !over.contains("air") && !over.contains("light"), "copper that hangs on nothing at " + c[0] + "," + c[1] + "," + c[2]);
        }
        // ivy holds on to a block beside it or to ivy of the same side above it
        for (int[] c : g.cellsOf("mcslime:labyrinth_crimson_ivy[")) {
            String id = g.idAt(c[0], c[1], c[2]), over = String.valueOf(g.idAt(c[0], c[1] + 1, c[2]));
            int[] d = id.contains("east=true") ? new int[]{1, 0} : id.contains("west=true") ? new int[]{-1, 0} : id.contains("south=true") ? new int[]{0, 1} : new int[]{0, -1};
            String side = d[0] > 0 ? "east=true" : d[0] < 0 ? "west=true" : d[1] > 0 ? "south=true" : "north=true", at = String.valueOf(g.idAt(c[0] + d[0], c[1], c[2] + d[1]));
            assertTrue(over.contains("crimson_ivy") && over.contains(side) || at.endsWith("_shrub") || at.endsWith("_brick") || at.contains("rock"), "ivy on nothing at " + c[0] + "," + c[1] + "," + c[2] + " " + at);
        }
        // the puzzle's beams run free: from the lamp across the room, then along it to the receiver
        for (int h = 0; h < 2; h++) {
            for (int w = -6; w <= 8; w++) assertFree(g, EmberGate.CX - w, EmberGate.FLOOR + 1 + h, EmberGate.FACE + 30);
            for (int u = 31; u < 48; u++) assertFree(g, EmberGate.CX + 7, EmberGate.FLOOR + 1 + h, EmberGate.FACE + u);
        }
        assertTrue(g.cellsOf("mcslime:ember_spike_flower").size() >= 4, "orange spike flowers at the cave's walls");
        assertEquals(0, g.cellsOf("minecraft:polished_blackstone_bricks").size(), "the old dark rings round the doorway are gone");
    }

    /** A tile index ("col" / "row") from a block state string. */
    private static int tile(String id, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\\[,]" + name + "=(\\d+)").matcher(id);
        assertTrue(m.find(), id + " has no " + name);
        return Integer.parseInt(m.group(1));
    }
}
