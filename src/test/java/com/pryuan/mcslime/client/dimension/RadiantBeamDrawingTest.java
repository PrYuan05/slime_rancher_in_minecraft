package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The radiant beam as the player's game keeps and draws it. */
class RadiantBeamDrawingTest {
    private static final BlockPos SOURCE = new BlockPos(1, 70, 1);

    private static BeamSegment leg(int x, End end) {
        BlockPos to = new BlockPos(x, 70, 1);
        return new BeamSegment(SOURCE, to, end, Vec3.atCenterOf(SOURCE), Vec3.atCenterOf(to));
    }

    private static SyncBeamsPayload beams(boolean all, BeamSegment... legs) { return new SyncBeamsPayload(Level.OVERWORLD, all, Map.of(SOURCE, List.of(legs))); }

    @AfterEach
    void leave() { RadiantBeamClient.reset(); }

    @Test
    void aLinkedBeamIsThinInTheMiddleAndAnOpenOneAtItsEnd() {
        assertEquals(0.8D, RadiantBeamRenderer.width(End.LINK, 0), 1e-9);
        assertEquals(0.42D, RadiantBeamRenderer.width(End.LINK, 0.5D), 1e-9);
        assertEquals(0.8D, RadiantBeamRenderer.width(End.LINK, 1), 1e-9);
        for (End end : End.values()) for (int i = 0; i < 100; i++)
            assertEquals(RadiantBeamRenderer.width(end, i / 100.0D), RadiantBeamRenderer.width(end, (i + 1) / 100.0D), 0.02D, "no step in " + end + " at " + i);
        for (int i = 0; i < 100; i++) assertTrue(RadiantBeamRenderer.width(End.AIR, i / 100.0D) >= RadiantBeamRenderer.width(End.AIR, (i + 1) / 100.0D));
    }

    @Test
    void onlyABeamInTheOpenFadesAndOnlyOverItsLastBlocks() {
        assertEquals(1.0D, RadiantBeamRenderer.fadeFrom(End.LINK, 20));
        assertEquals(1.0D, RadiantBeamRenderer.fadeFrom(End.WALL, 20));
        assertEquals(40.0D, RadiantBeamRenderer.fadeFrom(End.AIR, 48) * 48, 1e-9);
        assertEquals(0.5D, RadiantBeamRenderer.fadeFrom(End.AIR, 4));
    }

    @Test
    void aBeamOpensFromTheLensItComesOutOf() {
        for (double length : new double[]{1, 7.3, 48}) {
            assertEquals(RadiantBeamRenderer.OPENING, RadiantBeamRenderer.open(0, length), 1e-9);
            assertEquals(1.0D, RadiantBeamRenderer.open(RadiantBeamRenderer.openBy(length), length), 1e-9);
            assertEquals(1.0D, RadiantBeamRenderer.open(1, length), 1e-9);
            for (int i = 0; i < 100; i++) assertTrue(RadiantBeamRenderer.open(i / 100.0D, length) <= RadiantBeamRenderer.open((i + 1) / 100.0D, length));
        }
        assertEquals(RadiantBeamRenderer.OPENING_BLOCKS, RadiantBeamRenderer.openBy(48) * 48, 1e-9);
    }

    @Test
    void steppingIntoABeamTurnsItIntoAGlowBitByBit() {
        assertEquals(0.0F, RadiantBeamRenderer.beside(0));
        assertEquals(1.0F, RadiantBeamRenderer.beside(RadiantBeamRenderer.BESIDE));
        for (int i = 0; i < 100; i++) {
            float a = RadiantBeamRenderer.beside(i / 100.0D), b = RadiantBeamRenderer.beside((i + 1) / 100.0D);
            assertTrue(b >= a && b - a < 0.04F, "a jump at " + i);
        }
    }

    @Test
    void fewerVerticesThanTheOldNinetySix() {
        for (End end : End.values()) for (double length : new double[]{1, 7.3, 16, 24, 48}) {
            double[] cuts = RadiantBeamRenderer.cuts(end, length);
            assertEquals(0.0D, cuts[0]);
            assertEquals(1.0D, cuts[cuts.length - 1]);
            int vertices = (cuts.length - 1) * 4 + (end.isWall() ? 4 : 0);
            assertTrue(vertices <= 68, end + " " + length + ": " + vertices);
            for (int i = 0; i + 1 < cuts.length; i++) {
                int strip = RadiantBeamRenderer.strip(end, (cuts[i] + cuts[i + 1]) / 2);
                assertTrue(end == End.LINK ? strip >= 0 && strip < 4 : strip >= 4 && strip < 16, end + " strip " + strip);
            }
        }
    }

    @Test
    void aNewLegFadesInAndTheOldOneOut() {
        RadiantBeamClient.apply(beams(true, leg(20, End.AIR)), 1000);
        var legs = RadiantBeamClient.legsIn(Level.OVERWORLD, 1000);
        assertEquals(1, legs.size());
        assertEquals(1.0F, legs.get(0).shown(1000), "a player arriving sees the beams that are there at once");

        RadiantBeamClient.apply(beams(false, leg(9, End.LINK)), 2000);
        legs = RadiantBeamClient.legsIn(Level.OVERWORLD, 2075);
        assertEquals(2, legs.size());
        for (var l : legs) assertEquals(0.5F, l.shown(2075), 0.01F);
        assertTrue(legs.get(1).ring, "it took hold of something");
        assertEquals(1, RadiantBeamClient.legsIn(Level.OVERWORLD, 2200).size());

        RadiantBeamClient.apply(beams(false, leg(9, End.LINK)), 3000);
        assertEquals(1.0F, RadiantBeamClient.legsIn(Level.OVERWORLD, 3000).get(0).shown(3000), "the same leg again changes nothing");
    }

    @Test
    void oneLevelsBeamsAreNotInAnother() {
        RadiantBeamClient.apply(beams(true, leg(20, End.LINK)), 1000);
        assertFalse(RadiantBeamClient.legsIn(Level.OVERWORLD, 1000).get(0).ring, "no ring for what was there before");
        assertTrue(RadiantBeamClient.legsIn(Level.NETHER, 1000).isEmpty());
        RadiantBeamClient.apply(new SyncBeamsPayload(Level.OVERWORLD, true, Map.of()), 1100);
        assertTrue(RadiantBeamClient.legsIn(Level.OVERWORLD, 1100).isEmpty());
    }

    @Test
    void theBeamGoesOutWithItsSource() {
        RadiantBeamClient.apply(beams(true, leg(20, End.LINK)), 1000);
        RadiantBeamClient.apply(beams(false), 2000);
        assertEquals(1, RadiantBeamClient.legsIn(Level.OVERWORLD, 2050).size());
        assertTrue(RadiantBeamClient.legsIn(Level.OVERWORLD, 2200).isEmpty());
    }
}
