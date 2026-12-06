package com.pryuan.mcslime.ranch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Remembers the blocks a ranch build swapped out (pond water over the ground and the plants on it, the incinerator
 * column, the upper parts of a device tower) so taking the build away puts the original blocks back instead of
 * a stock grass block or air. Only the first swap at a position is kept, so rebuilding never records the
 * build's own blocks.
 */
public final class ReplacedBlocks extends SavedData {
    private record Entry(long pos, BlockState state) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Entry::state)
        ).apply(i, Entry::new));
    }

    public static final Codec<ReplacedBlocks> CODEC = Entry.CODEC.listOf().xmap(list -> {
        ReplacedBlocks d = new ReplacedBlocks();
        for (Entry e : list) d.saved.put(e.pos(), e.state());
        return d;
    }, d -> d.saved.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList());

    public static final SavedDataType<ReplacedBlocks> TYPE = new SavedDataType<>(McSlimeMod.id("replaced_blocks"), ReplacedBlocks::new, CODEC);

    private final Map<Long, BlockState> saved = new HashMap<>();

    public static ReplacedBlocks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Remembers what stands at pos right now (unless something is already remembered there, or it is air). */
    public static void record(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.isAir()) return;
        ReplacedBlocks d = get(level);
        if (d.saved.putIfAbsent(pos.asLong(), st) == null) d.setDirty();
    }

    /** The remembered block at pos, or null. */
    public static BlockState peek(ServerLevel level, BlockPos pos) {
        return get(level).saved.get(pos.asLong());
    }

    /**
     * Puts the remembered block back at pos when what stands there now still belongs to the build ({@code isBuild}),
     * otherwise places {@code fallback} under the same condition (null = leave it). Forgets the entry either way.
     */
    public static void restore(ServerLevel level, BlockPos pos, Predicate<BlockState> isBuild, BlockState fallback) {
        ReplacedBlocks d = get(level);
        BlockState old = d.saved.remove(pos.asLong());
        if (old != null) d.setDirty();
        if (!isBuild.test(level.getBlockState(pos))) return;
        BlockState put = old != null ? old : fallback;
        if (put != null) level.setBlock(pos, put, Block.UPDATE_ALL);
    }

    public int size() { return saved.size(); }
}
