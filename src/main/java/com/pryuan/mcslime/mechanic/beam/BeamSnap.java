package com.pryuan.mcslime.mechanic.beam;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which device a radiant beam turns to when nothing stands straight in its way (SR2: a projector's beam takes hold of
 * what is within 20 degrees and 24 metres of it, and a projector takes a beam only from its back half). The 24 metres
 * are cut to the Labyrinth's 70 percent. Always the nearest one, then the one most in line, then the lowest position:
 * the same devices give the same answer every time, so a beam never swings between two of them.
 */
public final class BeamSnap {
    public static final double RANGE = 16.0D;
    public static final double ANGLE = 20.0D;
    private static final double MIN_COS = Math.cos(Math.toRadians(ANGLE)) - 1.0E-9D;

    private BeamSnap() {}

    /**
     * A device a beam may take hold of.
     *
     * @param aim    the block the beam runs to (the upper half of a two-block device)
     * @param facing which way a projector throws the beam on, {dx, dy, dz}, if it only takes one from behind; else null
     */
    public record Target(BlockPos device, BlockPos aim, int @Nullable [] facing) {}

    private record Ranked(Target target, int distSqr, double cos) {}

    /** The device a beam leaving {@code origin} along {@code step} takes hold of, or null; {@code clear} is asked nearest first. */
    public static @Nullable Target pick(BlockPos origin, int[] step, List<Target> targets, Predicate<Target> clear) {
        List<Ranked> near = new ArrayList<>();
        double stepLen = Math.sqrt(step[0] * step[0] + step[1] * step[1] + step[2] * step[2]);
        for (Target t : targets) {
            int dx = t.aim.getX() - origin.getX(), dy = t.aim.getY() - origin.getY(), dz = t.aim.getZ() - origin.getZ();
            int distSqr = dx * dx + dy * dy + dz * dz;
            if (distSqr == 0 || distSqr > RANGE * RANGE) continue;
            double cos = (dx * step[0] + dy * step[1] + dz * step[2]) / (stepLen * Math.sqrt(distSqr));
            if (cos < MIN_COS) continue;
            if (t.facing != null && dx * t.facing[0] + dy * t.facing[1] + dz * t.facing[2] < 0) continue;
            near.add(new Ranked(t, distSqr, cos));
        }
        near.sort(Comparator.comparingInt(Ranked::distSqr).thenComparing(Comparator.comparingDouble(Ranked::cos).reversed())
                .thenComparingLong(r -> r.target.device.asLong()));
        for (Ranked r : near) if (clear.test(r.target)) return r.target;
        return null;
    }
}
