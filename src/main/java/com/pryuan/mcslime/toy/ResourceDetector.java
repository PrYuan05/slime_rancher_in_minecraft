package com.pryuan.mcslime.toy;

import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 v1.2's Resource Detector toy: "walk around holding it, it locks onto the nearest unharvested resource in range and
 * shows you the way; drop it and pick it back up to reset". This half is the search and the lock, shared by the client
 * (which runs it for the local player) and the GameTests.
 *
 * <p>Every resource node, Sun Sap included, is a {@link ResourceNodeBlock} with a {@code RESOURCE_NODE} block entity
 * on its lower half, so the search walks the block-entity lists of the loaded chunks in range (7 x 7 chunks for a
 * 48-block radius) instead of scanning blocks.
 */
public final class ResourceDetector {
    private ResourceDetector() {}

    /** Search radius in blocks. */
    public static final int RANGE = 48;
    /** The ping gets quicker: far beyond {@link #MEDIUM}, close inside {@link #CLOSE}. */
    public static final double MEDIUM = 32.0D, CLOSE = 16.0D;
    /** Re-search (and check the lock) this often, in ticks. */
    public static final int SEARCH_TICKS = 20;

    public enum Ping {
        FAR(60), MEDIUM(40), CLOSE(25);

        /** Ticks between pings (the SR2 pings are about 2 s long; the close one overlaps a little). */
        public final int interval;

        Ping(int interval) {
            this.interval = interval;
        }

        public static Ping at(double distance) {
            return distance > ResourceDetector.MEDIUM ? FAR : distance > ResourceDetector.CLOSE ? MEDIUM : CLOSE;
        }
    }

    /** True for the lower half of a charged (unharvested) resource node. */
    public static boolean isTarget(BlockState state) {
        return state.getBlock() instanceof ResourceNodeBlock
                && state.getValue(ResourceNodeBlock.HALF) == DoubleBlockHalf.LOWER
                && state.getValue(ResourceNodeBlock.CHARGED);
    }

    /** The nearest charged resource node within {@link #RANGE} of {@code from} in loaded chunks, or null. */
    public static @Nullable BlockPos nearest(Level level, Vec3 from) {
        return nearest(level, from, RANGE);
    }

    public static @Nullable BlockPos nearest(Level level, Vec3 from, int range) {
        int cx = net.minecraft.util.Mth.floor(from.x) >> 4, cz = net.minecraft.util.Mth.floor(from.z) >> 4, r = (range >> 4) + 1;
        double best = (double) range * range;
        BlockPos found = null;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (!(level.getChunkSource().getChunk(x, z, false) instanceof LevelChunk chunk)) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.getType() != McSlimeBlockEntities.RESOURCE_NODE.get()) continue;
                    BlockPos p = be.getBlockPos();
                    double d = Vec3.atCenterOf(p).distanceToSqr(from);
                    if (d > best || !isTarget(level.getBlockState(p))) continue;
                    best = d;
                    found = p.immutable();
                }
            }
        }
        return found;
    }

    /** What the node at {@code pos} will give (its resource item), or null when it has not picked yet. */
    public static @Nullable Item resourceAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ResourceNodeBlock)) return null;
        return state.getValue(ResourceNodeBlock.RESOURCE).item();
    }

    /**
     * One holder's lock: keeps the nearest node until it is harvested (by anyone: the node's CHARGED goes false) or the
     * detector is put away, then looks again. Stepped once a second by {@link #step(Level, Vec3, boolean)}.
     */
    public static final class Lock {
        private final int range;
        private @Nullable BlockPos target;

        public Lock() {
            this(RANGE);
        }

        /** A shorter range is for the GameTests, so nodes of the tests running beside them stay out of reach. */
        public Lock(int range) {
            this.range = range;
        }

        public enum Event { NONE, LOCKED, LOST, RELEASED }

        public @Nullable BlockPos target() {
            return target;
        }

        public void reset() {
            target = null;
        }

        /** One search step: {@code held} false drops the lock (the SR2 "drop it to reset"). */
        public Event step(Level level, Vec3 from, boolean held) {
            if (!held) {
                if (target == null) return Event.NONE;
                target = null;
                return Event.RELEASED;
            }
            if (target != null) {
                if (isTarget(level.getBlockState(target))) return Event.NONE;
                target = null;
                return Event.LOST;
            }
            target = nearest(level, from, range);
            return target == null ? Event.NONE : Event.LOCKED;
        }
    }
}
