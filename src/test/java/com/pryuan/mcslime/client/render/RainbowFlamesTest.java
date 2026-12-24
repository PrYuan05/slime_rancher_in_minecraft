package com.pryuan.mcslime.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RainbowFlamesTest {
    private static final List<FlameWall> WALLS = List.of(
            new FlameWall(0.5, 64, 0.5, 0, 6, 3.4F, 0, 0), new FlameWall(-20.3, 64, 7.1, 131, 9, 4, 0, 17), new FlameWall(4, 64, -9, -40, 8, 3, 7.5F, 250));

    /** The shader finds out again from a place on the floor how far along the wall and before it that is; both have to mean the same. */
    @Test
    void theFloorIsMeasuredAsTheWallRuns() {
        for (FlameWall w : WALLS) for (double along = -w.width() / 2; along <= w.width() / 2; along += 0.5) for (double before = -4; before <= 4; before += 0.5) {
            Vec3 p = w.at(along, before, 0);
            double turn = w.turn() / 256.0 * 2 * Math.PI, x = p.x - w.x(), z = p.z - w.z();
            double a = x * Math.cos(turn) + z * Math.sin(turn), b = z * Math.cos(turn) - x * Math.sin(turn);
            if (w.radius() > 0) {
                double r = Math.hypot(a, b + w.radius());
                a = Math.atan2(a, b + w.radius()) * w.radius();
                b = r - w.radius();
            }
            assertEquals(along, a, 1.0E-4, w + " along");
            assertEquals(before, b, 1.0E-4, w + " before");
        }
    }

    /** What goes to the shader as bytes is kept exactly. */
    @Test
    void sizesFitIntoBytes() {
        FlameWall w = new FlameWall(1.03, 2, 3, 725, 5.17F, 30.99F, 7.51F, 3);
        assertEquals(1.0, w.x());
        assertEquals(5.125F, w.width());
        assertEquals(31.0F, w.height());
        assertEquals(7.5F, w.radius());
        assertEquals(w.yaw(), w.turn() * 360 / 256F);
        assertTrue(Math.abs(w.yaw() - 5) <= 180 / 256F);
        assertEquals(w, new FlameWall(w.x(), w.y(), w.z(), w.yaw(), w.width(), w.height(), w.radius(), w.seed()));
        assertThrows(IllegalArgumentException.class, () -> new FlameWall(0, 0, 0, 0, 40, 3, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new FlameWall(0, 0, 0, 0, 4, 3, 0, 251));
    }

    /** from() undoes at(), for straight walls and round ones. */
    @Test
    void bothWaysRound() {
        for (FlameWall w : WALLS) for (double along = -w.width() / 2; along <= w.width() / 2; along += 0.5) for (double before = -2; before <= 2; before += 0.5) {
            var back = w.from(w.at(along, before, 1.5));
            assertEquals(along, back.x, 1.0E-6, w.toString());
            assertEquals(1.5, back.y, 1.0E-6);
            assertEquals(before, back.z, 1.0E-6);
        }
    }

    /** Its light lies on every floor in reach and on nothing else. */
    @Test
    void lightLiesOnTheFloorOnly() {
        for (FlameWall w : WALLS) {
            BlockPos hole = BlockPos.containing(w.at(0.5, 1.5, 0));
            Set<BlockPos> lit = new HashSet<>();
            for (int[] run : RainbowFlames.floor(w, pos -> !pos.equals(hole))) for (int x = run[0]; x < run[1]; x++) assertTrue(lit.add(new BlockPos(x, 64, run[2])), "twice");
            assertTrue(!lit.contains(hole));
            for (double along = -w.width() / 2; along <= w.width() / 2; along += 0.25) for (double before = -4.2; before <= 4.2; before += 0.3) {
                BlockPos at = BlockPos.containing(w.at(along, before, 0));
                assertTrue(at.equals(hole) || lit.contains(at), w + " misses " + at);
            }
            assertTrue(lit.size() < (w.width() + 11) * 11, "far too much: " + lit.size());
        }
    }
}
