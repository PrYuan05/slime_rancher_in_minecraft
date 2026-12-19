package com.pryuan.mcslime.world.showcase;

import com.pryuan.mcslime.world.showcase.ShowcaseLayout.Box;
import com.pryuan.mcslime.world.showcase.ShowcaseLayout.Lot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The showcase's sections never overlap, and pens, pads, cells, lots and zone samples stay inside their sections. */
class ShowcaseLayoutTest {
    private static final int PENS = 30, HUB_ROWS = 8, BLOCKS = 420;

    private static List<int[]> sampleLots() {
        List<int[]> sizes = new ArrayList<>();
        int[][] story = {{16, 16}, {17, 17}, {45, 45}, {16, 16}, {21, 21}, {18, 18}, {18, 18}, {61, 61}, {41, 41}, {51, 51},
                {11, 11}, {47, 47}, {33, 33}, {20, 20}, {45, 45}, {45, 45}, {32, 32}, {17, 17}};
        for (int[] s : story) sizes.add(s);
        for (int i = 0; i < 12; i++) sizes.add(new int[]{40, 34});
        sizes.add(new int[]{3, 4});
        for (int i = 0; i < 24; i++) sizes.add(new int[]{13, 13});
        return sizes;
    }

    private static List<Box> boxes() {
        List<Box> b = new ArrayList<>();
        b.add(ShowcaseLayout.PLAZA);
        b.addAll(ShowcaseLayout.paths());
        b.add(ShowcaseLayout.slimes(PENS));
        b.add(ShowcaseLayout.nature());
        b.add(ShowcaseLayout.hub(HUB_ROWS));
        b.add(ShowcaseLayout.gallery(HUB_ROWS, BLOCKS));
        b.add(ShowcaseLayout.buildings(ShowcaseLayout.packLots(sampleLots())));
        return b;
    }

    @Test
    void sectionsDoNotOverlap() {
        List<Box> b = boxes();
        for (int i = 0; i < b.size(); i++)
            for (int k = i + 1; k < b.size(); k++)
                assertFalse(b.get(i).overlaps(b.get(k)), b.get(i) + " overlaps " + b.get(k));
    }

    @Test
    void pensFitTheirSection() {
        Box s = ShowcaseLayout.slimes(PENS);
        for (int i = 0; i < PENS; i++) {
            int x0 = ShowcaseLayout.penX0(i), front = ShowcaseLayout.penFrontZ(i);
            int x1 = x0 + ShowcaseLayout.PEN_SIZE - 1, back = front - ShowcaseLayout.PEN_SIZE + 1;
            assertTrue(s.contains(x0, back) && s.contains(x1, front + 1), "pen " + i + " outside " + s);
            for (int k = 0; k < i; k++) {
                int ox = ShowcaseLayout.penX0(k), of = ShowcaseLayout.penFrontZ(k);
                boolean apart = x1 < ox || ox + ShowcaseLayout.PEN_SIZE - 1 < x0 || front < of - ShowcaseLayout.PEN_SIZE + 1 - 1 || of < back - 1;
                assertTrue(apart, "pens " + k + " and " + i + " touch");
            }
        }
    }

    @Test
    void hubPadsAndGalleryCellsFit() {
        Box hub = ShowcaseLayout.hub(HUB_ROWS), gal = ShowcaseLayout.gallery(HUB_ROWS, BLOCKS);
        for (int r = 0; r < HUB_ROWS; r++)
            for (int c = 0; c < ShowcaseLayout.HUB_COLS; c++) {
                int x = ShowcaseLayout.hubPadX(c), z = ShowcaseLayout.hubPadZ(r);
                assertTrue(hub.contains(x - 1, z - 2) && hub.contains(x + 1, z + 1), "pad " + r + "," + c);
            }
        for (int i = 0; i < BLOCKS; i++) {
            int[] c = ShowcaseLayout.galleryCell(HUB_ROWS, i);
            assertTrue(gal.contains(c[0], c[1]) && gal.contains(c[0] + 1, c[1] + 2), "cell " + i);
        }
    }

    @Test
    void natureRowsStayWestOfTheZoneSamples() {
        Box n = ShowcaseLayout.nature();
        // 8 fruit trees, 12 nodes/nests at most
        int lastTree = ShowcaseLayout.NATURE_X0 + 4 + 7 * ShowcaseLayout.TREE_PITCH + 3;
        int lastPlant = ShowcaseLayout.NATURE_X0 + 2 + (ShowcaseLayout.PLANT_COLS - 1) * ShowcaseLayout.CELL_PITCH_X + 1;
        int lastNest = ShowcaseLayout.NATURE_X0 + 3 + 11 * ShowcaseLayout.NEST_PITCH + 1;
        int firstKit = ShowcaseLayout.kitCentreX(0) - ShowcaseLayout.KIT_R;
        assertTrue(lastTree < firstKit && lastPlant < firstKit && lastNest < firstKit);
        for (int k = 0; k < 2 * ShowcaseLayout.KIT_COLS; k++) {
            int cx = ShowcaseLayout.kitCentreX(k), cz = ShowcaseLayout.kitCentreZ(k), r = ShowcaseLayout.KIT_R;
            assertTrue(n.contains(cx - r, cz - r - 2) && n.contains(cx + r, cz + r), "sample " + k);
        }
    }

    @Test
    void lotsStayInRowsAndApart() {
        List<Lot> lots = ShowcaseLayout.packLots(sampleLots());
        for (int i = 0; i < lots.size(); i++) {
            Lot a = lots.get(i);
            assertTrue(a.x0() >= -ShowcaseLayout.BUILD_HALF_W && a.x0() + a.w() <= ShowcaseLayout.BUILD_HALF_W + 1 || a.x0() == -ShowcaseLayout.BUILD_HALF_W,
                    "lot " + i + " too wide");
            for (int k = 0; k < i; k++) {
                Lot b = lots.get(k);
                boolean apart = a.x0() + a.w() <= b.x0() || b.x0() + b.w() <= a.x0() || a.z0() + a.d() <= b.z0() - 2 || b.z0() + b.d() <= a.z0() - 2;
                assertTrue(apart, "lots " + k + " and " + i + " overlap (sign aisle included)");
            }
        }
    }

    @Test
    void wrapsSignText() {
        assertEquals(List.of("labyrinth_sky_", "coursing_stairs"), ShowcaseLayout.wrap("labyrinth_sky_coursing_stairs", 15, 3));
        assertEquals(List.of("pink_slime"), ShowcaseLayout.wrap("pink_slime", 15, 3));
        assertEquals(List.of("slimes: pink", "tabby rock"), ShowcaseLayout.wrap("slimes: pink tabby rock", 15, 3));
        List<String> cut = ShowcaseLayout.wrap("a_very_long_registry_name_that_goes_on_and_on", 15, 2);
        assertEquals(2, cut.size());
        assertTrue(cut.get(1).endsWith("~"));
        for (String s : ShowcaseLayout.wrap("abcdefghijklmnopqrstuvwxyz0123456789", 15, 3)) assertTrue(s.length() <= 15, s);
    }
}
