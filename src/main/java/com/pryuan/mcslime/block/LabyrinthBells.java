package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** The bells whose chunks are loaded, great and small, and the lights that show their progress, so that nobody has to look for one block by block. Server thread only. */
public final class LabyrinthBells {
    private static final Map<ServerLevel, Set<BlockPos>> LOADED = new WeakHashMap<>();

    private LabyrinthBells() {}

    static void loaded(ServerLevel level, BlockPos pos) {
        LOADED.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
    }

    static void gone(ServerLevel level, BlockPos pos) {
        Set<BlockPos> bells = LOADED.get(level);
        if (bells != null) bells.remove(pos);
    }

    /** A colour has been rung at {@code by}: its other bells look at their progress again, as they do when they are loaded. */
    static void rung(ServerLevel level, String color, BlockPos by) {
        for (BlockPos p : List.copyOf(LOADED.getOrDefault(level, Set.of()))) {
            if (!p.equals(by) && level.isLoaded(p) && color.equals(colorOf(level.getBlockState(p)))) level.scheduleTick(p, level.getBlockState(p).getBlock(), 1);
        }
    }

    private static @Nullable String colorOf(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof BellProgressBlock) return state.getValue(BellProgressBlock.COLOR).getSerializedName();
        return block instanceof HarmonizerBlock small ? small.getColorId() : block instanceof LabyrinthBigBellBlock ? state.getValue(LabyrinthBigBellBlock.COLOR).getSerializedName() : null;
    }

    /** The great bell that something met on its way {@code from} here {@code to} there, by its main block, or null. Looks at nothing where no bell is. */
    public static @Nullable BlockPos struck(ServerLevel level, AABB from, AABB to) {
        Set<BlockPos> bells = LOADED.get(level);
        if (bells == null || bells.isEmpty()) return null;
        AABB swept = from.minmax(to);
        for (BlockPos p : bells) {
            AABB whole = new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + LabyrinthBigBellBlock.HIGH, p.getZ() + 2).inflate(0.2);
            if (!whole.intersects(swept) || !(level.getBlockState(p).getBlock() instanceof LabyrinthBigBellBlock)) continue;
            Vec3 way = to.getCenter().subtract(from.getCenter());
            int steps = Math.max(1, (int) Math.ceil(way.length() / 0.2));
            for (int i = 0; i <= steps; i++) if (LabyrinthBigBellBlock.touches(p, from.move(way.scale((double) i / steps)))) return p;
        }
        return null;
    }
}
