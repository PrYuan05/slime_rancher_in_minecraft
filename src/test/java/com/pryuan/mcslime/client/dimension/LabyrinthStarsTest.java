package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The Impossible Sky's night stars: fine stars plus a few coloured bright ones, only at night, never at the horizon. */
class LabyrinthStarsTest {
    @Test
    void starsOnlyAtNightComingOutAtDuskAndGoneByDay() {
        assertEquals(0.0F, LabyrinthStars.amount(LabyrinthNight.nightFactor(6000)), 1e-6F, "noon");
        assertEquals(0.0F, LabyrinthStars.amount(LabyrinthNight.nightFactor(12000)), 1e-6F, "early dusk");
        float dusk = LabyrinthStars.amount(LabyrinthNight.nightFactor(12800));
        assertTrue(dusk > 0.05F && dusk < 0.6F, "late dusk, coming out: " + dusk);
        assertEquals(1.0F, LabyrinthStars.amount(LabyrinthNight.nightFactor(18000)), 1e-6F, "midnight");
        assertTrue(LabyrinthStars.amount(LabyrinthNight.nightFactor(23700)) < 0.05F, "gone before the day is back");
    }

    @Test
    void theyThinOutTowardTheHorizon() {
        assertEquals(0.0F, LabyrinthStars.horizon(0.0F), 1e-6F);
        assertEquals(0.0F, LabyrinthStars.horizon(-0.5F), 1e-6F);
        assertTrue(LabyrinthStars.horizon(0.15F) > 0.0F && LabyrinthStars.horizon(0.15F) < 0.6F);
        assertEquals(1.0F, LabyrinthStars.horizon(0.5F), 1e-6F);
    }

    @Test
    void mostlyFineStarsWithAFewColouredBrightOnes() {
        float share = LabyrinthStars.brightShare();
        assertTrue(share >= 0.03F && share <= 0.05F, "bright stars 3-5% of all: " + share);
        assertTrue(LabyrinthStars.FINE_SIZE / LabyrinthStars.FINE_SCALE < LabyrinthStars.BRIGHT_SIZE / LabyrinthStars.BRIGHT_SCALE,
                "a fine star is smaller on the sky than a bright one");
        assertTrue(LabyrinthStars.NEBULA_ALPHA <= 0.12F, "the nebula stays faint");
    }

    @Test
    void shaderConstantsMatchTheJavaMirror() throws IOException {
        String src;
        try (InputStream in = LabyrinthStarsTest.class.getResourceAsStream("/assets/mcslime/shaders/core/labyrinth_stars.fsh")) {
            src = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(LabyrinthStars.FINE_SCALE, constant(src, "FINE_SCALE"), 1e-6F);
        assertEquals(LabyrinthStars.FINE_CHANCE, constant(src, "FINE_CHANCE"), 1e-6F);
        assertEquals(LabyrinthStars.FINE_SIZE, constant(src, "FINE_SIZE"), 1e-6F);
        assertEquals(LabyrinthStars.BRIGHT_SCALE, constant(src, "BRIGHT_SCALE"), 1e-6F);
        assertEquals(LabyrinthStars.BRIGHT_CHANCE, constant(src, "BRIGHT_CHANCE"), 1e-6F);
        assertEquals(LabyrinthStars.BRIGHT_SIZE, constant(src, "BRIGHT_SIZE"), 1e-6F);
        assertEquals(LabyrinthStars.HORIZON_LOW, constant(src, "HORIZON_LOW"), 1e-6F);
        assertEquals(LabyrinthStars.HORIZON_HIGH, constant(src, "HORIZON_HIGH"), 1e-6F);
        assertEquals(LabyrinthStars.TWINKLE_SPEED, constant(src, "TWINKLE_SPEED"), 1e-6F);
        assertEquals(LabyrinthStars.TWINKLE_DEPTH, constant(src, "TWINKLE_DEPTH"), 1e-6F);
        assertEquals(LabyrinthStars.NEBULA_ALPHA, constant(src, "NEBULA_ALPHA"), 1e-6F);
    }

    private static float constant(String src, String name) {
        Matcher m = Pattern.compile("const float " + name + " = ([-0-9.]+);").matcher(src);
        assertTrue(m.find(), name + " in the shader");
        return Float.parseFloat(m.group(1));
    }
}
