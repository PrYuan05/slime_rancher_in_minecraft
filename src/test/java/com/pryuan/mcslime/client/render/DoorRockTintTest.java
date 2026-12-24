package com.pryuan.mcslime.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A plort door takes the colour of the rock beside it in every zone, its turning stone a little darker than its frame (the mean colours of the zones' stones). */
class DoorRockTintTest {
    private static final float[] PICTURE = {0.562F, 0.545F, 0.610F}, FRAME = {0.604F, 0.597F, 0.621F};

    @Test
    void theDoorFollowsTheRock() {
        int[][] rocks = {{104, 93, 120}, {87, 76, 108}, {58, 50, 82}, {156, 153, 181}, {175, 158, 191}, {125, 125, 125}};   // Ember Valley's gate and caves, Starlight Strand's, Rainbow Fields', the labyrinth's bricks, vanilla stone
        for (int[] rock : rocks) {
            float[] colour = {rock[0] / 255.0F, rock[1] / 255.0F, rock[2] / 255.0F}, stone = DoorRockTint.turning(colour), frame = DoorRockTint.framing(colour);
            String name = "rock " + rock[0] + " " + rock[1] + " " + rock[2];
            for (int i = 0; i < 3; i++) {
                assertEquals(colour[i] * 0.713F, stone[i] * PICTURE[i], 0.002F, name + ": stone");
                assertEquals(colour[i] * 0.84F, frame[i] * FRAME[i], 0.002F, name + ": frame");
            }
        }
    }

    @Test
    void besideNothingItKeepsItsOwnColour() {
        assertArrayEquals(new float[]{0.92F, 0.92F, 0.92F}, DoorRockTint.turning(null));
        assertArrayEquals(new float[]{0.84F, 0.84F, 0.84F}, DoorRockTint.framing(null));
    }
}
