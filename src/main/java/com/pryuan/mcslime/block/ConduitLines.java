package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which energy conduits a rung Harmonizer lights: the line of them that starts at the bell or at the foot of its pedestal. Lines are laid
 * along a slant in the Prisma Core's floor, so two conduits that only touch at a corner still are one line.
 * <p>
 * Nothing here runs by itself. A line is looked at when its bell is rung, set down, taken away or loaded with its chunk, and when one of
 * its own conduits is set down or taken away. Being lit is part of the conduit's block, so it is saved with the world.
 */
public final class ConduitLines {
    /** Longer lines than this are lit only this far. The core's are 9 to 11 long. */
    static final int MAX = 256;

    private ConduitLines() {}

    /** Whether a conduit this far from a bell's lower half hangs on it: beside or above the bell, beside its pedestal or in the floor round that. */
    public static boolean hangsOn(BlockPos conduit, BlockPos bell) {
        int dy = conduit.getY() - bell.getY();
        return Math.abs(conduit.getX() - bell.getX()) <= 1 && Math.abs(conduit.getZ() - bell.getZ()) <= 1 && dy >= -2 && dy <= 2;
    }

    /** The conduits joined to those in {@code from}, one through another, sides, edges and corners all counting. */
    public static Set<BlockPos> line(Collection<BlockPos> from, Predicate<BlockPos> conduit) {
        Set<BlockPos> line = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        for (BlockPos p : from) if (conduit.test(p) && line.add(p.immutable())) todo.add(p.immutable());
        while (!todo.isEmpty()) {
            for (BlockPos p : around(todo.poll())) {
                if (line.size() >= MAX) return line;
                if (!line.contains(p) && conduit.test(p)) { BlockPos next = p.immutable(); line.add(next); todo.add(next); }
            }
        }
        return line;
    }

    private static Iterable<BlockPos> around(BlockPos p) {
        return BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1));
    }

    /** Lights or darkens the lines that hang on this bell, or did before it went. */
    static void refreshBell(ServerLevel level, BlockPos bell) {
        refreshAll(level, BlockPos.betweenClosed(bell.offset(-1, -2, -1), bell.offset(1, 2, 1)));
    }

    /** The same for the lines a conduit joined, or did before it went. */
    static void refreshConduit(ServerLevel level, BlockPos conduit) {
        refreshAll(level, around(conduit));
    }

    private static void refreshAll(ServerLevel level, Iterable<BlockPos> spots) {
        Predicate<BlockPos> conduit = p -> level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof EnergyConduitBlock;
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos p : spots) {
            if (done.contains(p) || !conduit.test(p)) continue;
            Set<BlockPos> line = line(Set.of(p.immutable()), conduit);
            done.addAll(line);
            boolean lit = line.stream().anyMatch(c -> onRungBell(level, c));
            if (!lit && line.size() >= MAX) continue;   // its bell may be further along than was looked
            for (BlockPos c : line) {
                BlockState now = level.getBlockState(c);
                if (now.getValue(EnergyConduitBlock.POWERED) != lit) level.setBlock(c, now.setValue(EnergyConduitBlock.POWERED, lit), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static boolean onRungBell(ServerLevel level, BlockPos conduit) {
        for (BlockPos p : BlockPos.betweenClosed(conduit.offset(-1, -2, -1), conduit.offset(1, 2, 1))) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof HarmonizerBlock && s.getValue(HarmonizerBlock.ACTIVE)) return true;
        }
        return false;
    }
}
