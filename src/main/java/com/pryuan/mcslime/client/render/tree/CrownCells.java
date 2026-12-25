package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.block.FruitTreeLogBlock;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the fruit leaves (or the wild trees' leaves) of one chunk section see round them, and the faces worked out from it. A section is read once each time
 * its mesh is built; when nothing that shapes the leaves has changed (a fruit ripening, a lamp put up) the faces of the last
 * build are used again, so nothing is worked out twice and nothing at all is done between builds.
 */
final class CrownCells {
    /** Farther than {@link LeafShape} ever reads from a block of the section. */
    private static final int MARGIN = 8, SIZE = 16 + 2 * MARGIN, KEPT = 64;
    /** Of one kind of tree (by {@link LeafShape.Style}); also the lock for it. */
    private static final class Kept extends LinkedHashMap<Long, CrownCells> {
        private final ThreadLocal<Reading> reading = new ThreadLocal<>();

        private Kept() {
            super(16, 0.75F, true);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, CrownCells> eldest) {
            return size() > KEPT;
        }
    }

    private static final Kept[] SECTIONS = {new Kept(), new Kept()};
    private static final BlockPos LONE = new BlockPos(8, 8, 8);

    private record Reading(WeakReference<BlockAndTintGetter> region, long section, CrownCells cells) {}

    private final byte[] cells;
    /** Worked on by one thread at a time (synchronized on this). */
    final LeafShape shape;
    /** Kept by {@link FruitLeavesModel}: each block's leaves, and its fruit moved onto them. */
    final Map<Integer, Object> leaves = new ConcurrentHashMap<>(), fruit = new ConcurrentHashMap<>();

    private CrownCells(byte[] cells, LeafShape.Style style) {
        this.cells = cells;
        this.shape = new LeafShape((x, y, z) -> {
            int i = x + MARGIN, j = y + MARGIN, k = z + MARGIN;
            return (i | j | k) < 0 || i >= SIZE || j >= SIZE || k >= SIZE ? LeafShape.Cells.OPEN : cells[(j * SIZE + k) * SIZE + i] & 0xFF;
        }, style);
    }

    static void clear() {
        for (Kept kept : SECTIONS) synchronized (kept) {
            kept.clear();
        }
    }

    /** The cells round {@code pos}'s section as {@code level} has them. */
    static CrownCells at(BlockAndTintGetter level, BlockPos pos, LeafShape.Style style) {
        long key = SectionPos.asLong(pos);
        Kept kept = SECTIONS[style.ordinal()];
        if (level instanceof RenderSectionRegion) {
            Reading last = kept.reading.get();
            if (last != null && last.section == key && last.region.get() == level) return last.cells;
            CrownCells now = keep(key, read(level, pos, style), style);
            kept.reading.set(new Reading(new WeakReference<>(level), key, now));
            return now;
        }
        if (level instanceof Level) {   // the cracks on a block being broken, every frame: as its section was last drawn
            synchronized (kept) {
                CrownCells drawn = kept.get(key);
                if (drawn != null) return drawn;
            }
        }
        if (level == BlockAndTintGetter.EMPTY) {
            byte[] alone = new byte[SIZE * SIZE * SIZE];
            alone[((LONE.getY() + MARGIN) * SIZE + LONE.getZ() + MARGIN) * SIZE + LONE.getX() + MARGIN] = LeafShape.Cells.LEAF;
            return new CrownCells(alone, style);
        }
        return keep(key, read(level, pos, style), style);
    }

    /** A block's place in its section; a block that is nowhere stands by itself. */
    static BlockPos local(BlockAndTintGetter level, BlockPos pos) {
        return level == BlockAndTintGetter.EMPTY ? LONE : new BlockPos(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    private static CrownCells keep(long key, byte[] now, LeafShape.Style style) {
        Kept kept = SECTIONS[style.ordinal()];
        synchronized (kept) {
            CrownCells was = kept.get(key);
            if (was != null && Arrays.equals(was.cells, now)) return was;
            CrownCells made = new CrownCells(now, style);
            kept.put(key, made);
            return made;
        }
    }

    private static byte[] read(BlockAndTintGetter level, BlockPos pos, LeafShape.Style style) {
        byte[] cells = new byte[SIZE * SIZE * SIZE];
        int x0 = (pos.getX() & ~15) - MARGIN, y0 = (pos.getY() & ~15) - MARGIN, z0 = (pos.getZ() & ~15) - MARGIN, i = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = 0; y < SIZE; y++) for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++)
{
            BlockState state = level.getBlockState(at.set(x0 + x, y0 + y, z0 + z));
            cells[i++] = (byte) (style == LeafShape.Style.WILD ? WildTrees.kind(state) : kind(state));
        }
        return cells;
    }

    static int kind(BlockState state) {
        if (state.isAir()) return LeafShape.Cells.OPEN;
        if (state.getBlock() instanceof FruitingLeavesBlock leaves) return leaves.isBush() ? LeafShape.Cells.OPEN : LeafShape.Cells.LEAF;
        if (state.getBlock() instanceof FruitTreeLogBlock) return state.getValue(FruitTreeLogBlock.ROOT) == FruitTreeLogBlock.Root.NONE ? LeafShape.Cells.LOG : LeafShape.Cells.OPEN;
        return state.isSolidRender() ? LeafShape.Cells.SOLID : LeafShape.Cells.OPEN;
    }
}
