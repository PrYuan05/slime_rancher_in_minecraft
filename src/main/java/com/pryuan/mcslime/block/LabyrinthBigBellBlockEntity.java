package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.CameraShake;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.phys.Vec3;

/**
 * The great bell's block entity. It saves nothing: the block knows whether it has been rung. On the client it keeps the strokes that still
 * swing it, on the server when it was last struck, and it is in {@link LabyrinthBells} while its chunk is loaded.
 */
public class LabyrinthBigBellBlockEntity extends BlockEntity {
    public static final int EVENT_RING = 1;
    /** Struck again sooner than this many ticks later it does not sound again, so that its tones do not pile up. */
    static final int REST = 5;

    /** When, and which way the thing that struck it went, in radians from east to south. */
    private record Stroke(long time, double way) {}

    private final Deque<Stroke> strokes = new ArrayDeque<>();
    private long struck = Long.MIN_VALUE / 2;

    public LabyrinthBigBellBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_BIG_BELL.get(), pos, state);
    }

    /** Server: false if it was struck only just now. */
    boolean strike(long now) {
        if (now - struck < REST && now >= struck) return false;
        struck = now;
        return true;
    }

    /** As the Harmonizer: rung in an older world, or by its small bell, it lights up when its chunk is loaded. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel sl)) return;
        LabyrinthBells.loaded(sl, worldPosition);
        sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel sl) LabyrinthBells.gone(sl, worldPosition);
    }

    @Override
    public boolean triggerEvent(int b0, int b1) {
        if (b0 != EVENT_RING) return super.triggerEvent(b0, b1);
        if (level != null && level.isClientSide()) {
            strokes.addLast(new Stroke(level.getGameTime(), Math.toRadians(b1 * 360 / 256.0)));
            CameraShake.add(Vec3.atCenterOf(worldPosition.above(3)), 8, 32, 1, 30, level.getGameTime());
        }
        return true;
    }

    /** How far its body {@code part}, 0 the upper one to 2 the lowest, leans east and south, in degrees. */
    public double[] lean(int part, float partialTick) {
        if (level == null || strokes.isEmpty()) return new double[2];
        double now = level.getGameTime() + partialTick;
        strokes.removeIf(s -> now - s.time > BellSwing.TICKS + 10);
        return BellSwing.lean(part, strokes.stream().map(s -> new double[]{now - s.time, s.way}).toList());
    }
}
