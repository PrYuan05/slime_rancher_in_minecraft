package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The cloud slices only draw over the cloud blocks' mounds ({@link LabyrinthCloudTops}); the valleys stay clear. */
class LabyrinthCloudTopsTest {
    private static float sliceY(int i) {
        return LabyrinthSkyLighting.CLOUD_SURFACE_Y + LabyrinthCloudLight.sliceOffset(i);
    }

    @Test
    void aColumnsTopIsItsHighestCloudBlockInTheBand() {
        assertEquals(34, LabyrinthCloudTops.surfaceOf(y -> y >= 26 && y <= 33));
        assertEquals(0, LabyrinthCloudTops.surfaceOf(y -> false));
        // the upper banks (39 up) are over the band: a bank alone is no mound
        assertEquals(0, LabyrinthCloudTops.surfaceOf(y -> y >= LabyrinthLayout.CLOUD_BANK_MIN));
        // the band reaches past the highest slice
        assertTrue(LabyrinthCloudTops.SCAN_TOP + 1 >= sliceY(LabyrinthCloudLight.SLICES - 1));
    }

    @Test
    void theValleysFlatFloorShowsNoSlices() {
        int floor = LabyrinthLayout.CLOUD_MAX + 1;
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++)
            assertFalse(LabyrinthCloudTops.shows(floor, sliceY(i)), "slice " + i + " over the flat floor");
        assertFalse(LabyrinthCloudTops.shows(0, sliceY(0)), "no slices over a gap in the sea");
    }

    @Test
    void slicesHugEachMoundUpToABlockOverItsTop() {
        for (int top = LabyrinthLayout.CLOUD_MAX + 2; top <= LabyrinthLayout.CLOUD_MOUND_MAX + 1; top++) {
            int shown = 0;
            for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
                float y = sliceY(i);
                boolean over = y > top;
                if (!over) continue;   // under the mound's top the blocks hide it anyway
                if (LabyrinthCloudTops.shows(top, y)) {
                    shown++;
                    assertTrue(y <= top + 1.0F, "slice at " + y + " floats over a mound topped at " + top);
                }
            }
            assertTrue(shown >= 1, "a mound topped at " + top + " gets at least one slice over it");
        }
    }

    @Test
    void theMinTopSurvivesTheNormalsByte() {
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            int minTop = LabyrinthCloudTops.minTop(sliceY(i));
            float stored = LabyrinthCloudTops.encodeMinTop(minTop);
            assertTrue(stored >= 0.0F && stored <= 1.0F);
            assertEquals(minTop, LabyrinthCloudTops.decodeMinTop(stored));
        }
    }

    @Test
    void theSlicesFadeOutInsideTheMappedWindow() {
        assertEquals(1.0F, LabyrinthCloudTops.edgeFade(0, 0), 1e-6F);
        assertEquals(1.0F, LabyrinthCloudTops.edgeFade(LabyrinthCloudTops.FADE_START, 0), 1e-6F);
        assertEquals(0.0F, LabyrinthCloudTops.edgeFade(LabyrinthCloudTops.FADE_END, 0), 1e-6F);
        assertTrue(LabyrinthCloudTops.FADE_END < LabyrinthCloudTops.SIZE / 2.0F - 1.0F);
        assertTrue(Integer.bitCount(LabyrinthCloudTops.SIZE) == 1, "texels wrap with a bit mask");
    }

    @Test
    void shaderConstantsMatch() throws IOException {
        String fsh;
        try (InputStream in = LabyrinthCloudTopsTest.class.getResourceAsStream("/assets/mcslime/shaders/core/labyrinth_cloud.fsh")) {
            fsh = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(LabyrinthCloudTops.SIZE, (int) constant(fsh, "int", "TOPS_SIZE"));
        assertEquals(LabyrinthCloudTops.TOP_BASE, constant(fsh, "float", "TOP_BASE"), 1e-6);
        assertEquals(LabyrinthCloudTops.TOP_RANGE, constant(fsh, "float", "TOP_RANGE"), 1e-6);
        assertEquals(LabyrinthCloudTops.FADE_START, constant(fsh, "float", "FADE_START"), 1e-6);
        assertEquals(LabyrinthCloudTops.FADE_END, constant(fsh, "float", "FADE_END"), 1e-6);
    }

    private static double constant(String src, String type, String name) {
        Matcher m = Pattern.compile("const " + type + " " + name + " = ([-0-9.]+);").matcher(src);
        assertTrue(m.find(), name + " in the shader");
        return Double.parseDouble(m.group(1));
    }
}
