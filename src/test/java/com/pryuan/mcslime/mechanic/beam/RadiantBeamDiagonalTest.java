package com.pryuan.mcslime.mechanic.beam;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Radiant beams 45 degrees across (2026-12-20): a diagonal step is stopped only when solid blocks stand on both of its
 * sides; one solid side lets it through, and a straight step never squeezes.
 */
class RadiantBeamDiagonalTest {
    private static final BlockPos FROM = new BlockPos(10, 64, 10);

    @Test
    void bothSidesSolidStopsADiagonalStep() {
        Set<BlockPos> solid = Set.of(FROM.east(), FROM.south());
        assertTrue(RadiantBeamNetwork.squeezed(FROM, 1, 1, solid::contains), "south-east between two walls");
        assertTrue(RadiantBeamNetwork.squeezed(FROM, 1, -1, Set.of(FROM.east(), FROM.north())::contains), "north-east");
        assertTrue(RadiantBeamNetwork.squeezed(FROM, -1, -1, Set.of(FROM.west(), FROM.north())::contains), "north-west");
    }

    @Test
    void oneSolidSideLetsItThrough() {
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 1, 1, Set.of(FROM.east())::contains), "wall on the x side only");
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 1, 1, Set.of(FROM.south())::contains), "wall on the z side only");
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 1, 1, Set.of(FROM.west(), FROM.north())::contains), "walls behind it");
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 1, 1, p -> false), "open ground");
    }

    @Test
    void straightStepsNeverSqueeze() {
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 1, 0, p -> true));
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 0, -1, p -> true));
        assertFalse(RadiantBeamNetwork.squeezed(FROM, 0, 0, p -> true));
    }
}
