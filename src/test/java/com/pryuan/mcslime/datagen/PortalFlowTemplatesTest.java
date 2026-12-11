package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The portal flow in every story template, every layout (docs/collab/portal_flow.md):
 * <ul>
 *   <li>every story portal is the approved 3 x 3 (nine pads in a square, all carrying the same link): no lone pad,
 *       which would show as the spare SINGLE model;</li>
 *   <li>both ends of every link carry the link's one flag, so neither lights before the other;</li>
 *   <li>every switch portal (type A) has a portal switch within reach, every beam portal a receiver for its flag;</li>
 *   <li>every hidden pad (type B) lies under a dais with its Gordo, whose link is the pad's flag, sitting on it.</li>
 * </ul>
 */
class PortalFlowTemplatesTest {
    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private record Pad(String structure, int x, int y, int z, CompoundTag nbt) {}

    private static List<String> layoutsOf(String id) {
        return Arrays.asList(StoryStructureBuilder.STATUE_STORY_IDS).contains(id) ? List.of("", "_b", "_c") : List.of("");
    }

    private static Map<String, StoryStructureBuilder.TemplateGrid> grids() {
        Map<String, StoryStructureBuilder.TemplateGrid> out = new LinkedHashMap<>();
        for (String id : StoryStructureBuilder.OVERWORLD_STORY_IDS) {
            List<String> layouts = layoutsOf(id);
            for (int v = 0; v < layouts.size(); v++) out.put(id + layouts.get(v), StoryStructureBuilder.gridForTest(id, v));
        }
        return out;
    }

    private static List<Pad> pads(String name, StoryStructureBuilder.TemplateGrid g) {
        List<Pad> out = new ArrayList<>();
        for (int[] c : g.cellsOf("mcslime:story_portal")) out.add(new Pad(name, c[0], c[1], c[2], g.nbtAt(c[0], c[1], c[2])));
        return out;
    }

    @Test
    void everyPortalIsAFullThreeByThree() {
        for (var e : grids().entrySet()) {
            List<Pad> pads = pads(e.getKey(), e.getValue());
            Set<String> seen = new HashSet<>();
            for (Pad p : pads) {
                assertNotNull(p.nbt(), e.getKey() + ": pad without its link at " + p.x() + "," + p.y() + "," + p.z());
                String link = p.nbt().getStringOr("LinkId", "");
                // the pad's square: the cell whose 3 x 3 (round it) is all pads of this link
                boolean inSquare = false;
                for (int ox = -1; ox <= 1 && !inSquare; ox++) for (int oz = -1; oz <= 1 && !inSquare; oz++) {
                    int cx = p.x() + ox, cz = p.z() + oz;
                    boolean full = true;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        CompoundTag n = e.getValue().nbtAt(cx + dx, p.y(), cz + dz);
                        String id = e.getValue().idAt(cx + dx, p.y(), cz + dz);
                        if (id == null || !id.startsWith("mcslime:story_portal") || n == null || !link.equals(n.getStringOr("LinkId", ""))) full = false;
                    }
                    inSquare = full;
                }
                assertTrue(inSquare, e.getKey() + ": pad of " + link + " at " + p.x() + "," + p.y() + "," + p.z() + " is not part of a full 3 x 3");
                seen.add(link);
            }
            for (String link : seen) {
                long n = pads.stream().filter(p -> link.equals(p.nbt().getStringOr("LinkId", ""))).count();
                assertEquals(9, n, e.getKey() + ": " + link + " should be exactly one 3 x 3 portal");
            }
        }
    }

    @Test
    void bothEndsOfEveryLinkShareItsFlag() {
        Map<String, String> flagOf = new HashMap<>();
        for (var e : grids().entrySet()) for (Pad p : pads(e.getKey(), e.getValue())) {
            String link = p.nbt().getStringOr("LinkId", ""), flag = p.nbt().getStringOr("UnlockFlag", "");
            String before = flagOf.put(link, flag);
            assertTrue(before == null || before.equals(flag), link + " has two flags: " + before + ", " + flag);
            assertFalse(flag.isEmpty(), link + " (" + e.getKey() + ") is open from the start: every end waits for its flag");
        }
        for (PortalNetwork.Pad pad : PortalNetwork.PLATEAU_PADS) flagOf.put(pad.linkId(), pad.unlockFlag());
        for (PortalNetwork.Link l : PortalNetwork.LINKS) {
            for (String end : new String[]{l.a(), l.b()}) {
                if (end.endsWith("_dim")) continue;   // the Grey Labyrinth's side: the labyrinth session's
                assertTrue(flagOf.containsKey(end), "no pad for " + end);
                assertEquals(l.flag(), flagOf.get(end), end + " must share its link's flag");
            }
        }
    }

    @Test
    void switchesBeamsAndHiddenPadsSitWithTheirPortals() {
        Set<String> switchedFlags = new HashSet<>(), switchFlags = new HashSet<>();
        for (var e : grids().entrySet()) {
            var g = e.getValue();
            Set<String> flags = new HashSet<>();
            for (Pad p : pads(e.getKey(), g)) flags.add(p.nbt().getStringOr("UnlockFlag", ""));
            for (String flag : flags) {
                if (flag.startsWith(com.pryuan.mcslime.block.PortalSwitchFlow.SWITCH_PREFIX)) {   // one end has its switch within reach
                    switchFlags.add(flag);
                    for (int[] sw : g.cellsOf("mcslime:portal_switch")) for (Pad p : pads(e.getKey(), g)) {
                        if (flag.equals(p.nbt().getStringOr("UnlockFlag", ""))
                                && Math.hypot(sw[0] - p.x(), sw[2] - p.z()) < com.pryuan.mcslime.block.PortalSwitchFlow.REACH) switchedFlags.add(flag);
                    }
                }
                if (flag.startsWith("gate:") && flag.endsWith("_beam")) {
                    boolean orb = false;
                    for (int[] c : g.cellsOf("mcslime:light_orb")) orb |= flag.equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""));
                    assertTrue(orb, e.getKey() + ": beam portal " + flag + " with no receiver for it");
                }
            }
            for (Pad p : pads(e.getKey(), g)) {
                if (!p.nbt().getBooleanOr("Hidden", false)) continue;
                String flag = p.nbt().getStringOr("UnlockFlag", "");
                assertNotNull(g.idAt(p.x(), p.y() + 1, p.z()), e.getKey() + ": hidden pad with nothing over it");
                assertFalse(g.idAt(p.x(), p.y() + 1, p.z()).contains("air"), e.getKey() + ": hidden pad not under a dais");
                boolean gordo = false;
                for (CompoundTag ent : g.entities()) {
                    CompoundTag n = ent.getCompoundOrEmpty("nbt");
                    var pos = ent.getListOrEmpty("pos");
                    double gx = pos.getDoubleOr(0, 0), gy = pos.getDoubleOr(1, 0), gz = pos.getDoubleOr(2, 0);
                    if (flag.equals(n.getStringOr("LinkId", "")) && Math.abs(gy - (p.y() + 2)) < 0.01
                            && Math.abs(gx - (p.x() + 0.5)) <= 1.5 && Math.abs(gz - (p.z() + 0.5)) <= 1.5) gordo = true;
                }
                assertTrue(gordo, e.getKey() + ": hidden pad of " + flag + " has no Gordo of that link sitting on it");
            }
        }
        assertFalse(switchFlags.isEmpty());
        assertEquals(switchFlags, switchedFlags, "every switch portal has its switch within reach at one end");
    }
}
