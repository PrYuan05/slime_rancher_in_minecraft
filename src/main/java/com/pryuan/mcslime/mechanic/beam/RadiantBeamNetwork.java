package com.pryuan.mcslime.mechanic.beam;

import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.PrismaUpperBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic radiant light-beam raycaster: up to 48 blocks per segment, up to 8 reflections
 * through {@link RadiantProjectorBlock}, charging {@link LightOrbBlockEntity} to 20 ticks for
 * permanent {@code ProgressionSavedData} gate unlock.
 * <p>
 * A leg runs straight along an axis or, from a diagonal projector, 45 degrees across, one block in x and z each step.
 * Only the blocks it steps into are hit (devices, orbs, walls); a diagonal step squeezing between two solid blocks at
 * its sides is stopped, one solid side lets it through ({@link #squeezed}).
 */
public final class RadiantBeamNetwork {
    public static final int MAX_SEGMENT_LENGTH = 48;
    public static final int MAX_BOUNCES = 8;

    public record BeamSegment(BlockPos from, BlockPos to) {}

    private static final Map<BlockPos, List<BeamSegment>> ACTIVE_BY_SOURCE = new ConcurrentHashMap<>();

    private RadiantBeamNetwork() {}

    /**
     * Whether a diagonal step from {@code from} by ({@code dx}, {@code dz}) is wedged between solid blocks on both of
     * its sides (the x neighbour and the z neighbour). A straight step never is.
     */
    public static boolean squeezed(BlockPos from, int dx, int dz, java.util.function.Predicate<BlockPos> solid) {
        if (dx == 0 || dz == 0) return false;
        return solid.test(from.offset(dx, 0, 0)) && solid.test(from.offset(0, 0, dz));
    }

    private static boolean blocks(BlockState state) {
        return state.isSolidRender() && !state.isAir();
    }

    public static List<BeamSegment> traceAndCharge(ServerLevel level, BlockPos sourcePos, Direction initialDir, int chargeStepTicks) {
        return traceAndCharge(level, sourcePos, new int[]{initialDir.getStepX(), initialDir.getStepY(), initialDir.getStepZ()}, chargeStepTicks);
    }

    /** As {@link #traceAndCharge(ServerLevel, BlockPos, Direction, int)}, starting along {@code step} = {dx, dy, dz}. */
    public static List<BeamSegment> traceAndCharge(ServerLevel level, BlockPos sourcePos, int[] initialStep, int chargeStepTicks) {
        List<BeamSegment> segments = new ArrayList<>();
        Set<BlockPos> visitedProjectors = new HashSet<>();

        BlockPos origin = sourcePos;
        int[] dir = initialStep;

        for (int bounce = 0; bounce <= MAX_BOUNCES; bounce++) {
            // the leg starts here: origin moves on to the projector it hits before the leg is recorded, so keep it
            BlockPos legStart = origin;
            BlockPos endPos = origin;
            boolean reflected = false;

            for (int step = 1; step <= MAX_SEGMENT_LENGTH; step++) {
                BlockPos prev = origin.offset(dir[0] * (step - 1), dir[1] * (step - 1), dir[2] * (step - 1));
                BlockPos cur = origin.offset(dir[0] * step, dir[1] * step, dir[2] * step);
                if (!level.hasChunkAt(cur)) {
                    endPos = cur;
                    break;
                }
                if (squeezed(prev, dir[0], dir[2], p -> blocks(level.getBlockState(p)))) {
                    endPos = prev;
                    break;
                }
                BlockState state = level.getBlockState(cur);
                // 兩格高機關的鏡盤／靶心球在上半格（光束高度）：打到上半格等於打到下面的機關
                BlockPos devicePos = cur;
                BlockState device = state;
                if (state.getBlock() instanceof PrismaUpperBlock) {
                    devicePos = cur.below();
                    device = level.getBlockState(devicePos);
                }
                if (device.getBlock() instanceof RadiantProjectorBlock) {
                    endPos = cur;
                    if (visitedProjectors.add(devicePos.immutable())) {
                        origin = cur;
                        dir = RadiantProjectorBlock.beamStep(device);
                        reflected = true;
                    }
                    break;
                }
                if (level.getBlockEntity(devicePos) instanceof LightOrbBlockEntity orb) {
                    endPos = cur;
                    orb.addCharge(level, chargeStepTicks);
                    break;
                }
                if (blocks(state)) {
                    endPos = cur;
                    break;
                }
                endPos = cur;
            }
            if (!endPos.equals(legStart) || segments.isEmpty()) {
                segments.add(new BeamSegment(legStart, endPos));
            }
            if (!reflected) break;
        }

        ACTIVE_BY_SOURCE.put(sourcePos.immutable(), segments);
        return segments;
    }

    public static void clearSource(BlockPos sourcePos) {
        ACTIVE_BY_SOURCE.remove(sourcePos);
    }

    public static List<BeamSegment> getAllActiveSegments() {
        List<BeamSegment> out = new ArrayList<>();
        for (var list : ACTIVE_BY_SOURCE.values()) {
            out.addAll(list);
        }
        return out;
    }
}
