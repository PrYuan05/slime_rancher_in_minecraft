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
 */
public final class RadiantBeamNetwork {
    public static final int MAX_SEGMENT_LENGTH = 48;
    public static final int MAX_BOUNCES = 8;

    public record BeamSegment(BlockPos from, BlockPos to) {}

    private static final Map<BlockPos, List<BeamSegment>> ACTIVE_BY_SOURCE = new ConcurrentHashMap<>();

    private RadiantBeamNetwork() {}

    public static List<BeamSegment> traceAndCharge(ServerLevel level, BlockPos sourcePos, Direction initialDir, int chargeStepTicks) {
        List<BeamSegment> segments = new ArrayList<>();
        Set<BlockPos> visitedProjectors = new HashSet<>();

        BlockPos origin = sourcePos;
        Direction dir = initialDir;

        for (int bounce = 0; bounce <= MAX_BOUNCES; bounce++) {
            // the leg starts here: origin moves on to the projector it hits before the leg is recorded, so keep it
            BlockPos legStart = origin;
            BlockPos endPos = origin;
            boolean reflected = false;

            for (int step = 1; step <= MAX_SEGMENT_LENGTH; step++) {
                BlockPos cur = origin.relative(dir, step);
                if (!level.hasChunkAt(cur)) {
                    endPos = cur;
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
                        dir = RadiantProjectorBlock.beamDirection(device);
                        reflected = true;
                    }
                    break;
                }
                if (level.getBlockEntity(devicePos) instanceof LightOrbBlockEntity orb) {
                    endPos = cur;
                    orb.addCharge(level, chargeStepTicks);
                    break;
                }
                if (state.isSolidRender() && !state.isAir()) {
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
