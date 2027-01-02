package com.pryuan.mcslime.world.labyrinth;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * What the labyrinth's buildings stand on: the mountains and shafts that go down into the cloud sea. {@code scripts/sr2/outer_base.py} makes
 * the file (data/mcslime/labyrinth/base.bin): upright runs of one block, the insides filled, so that the game draws nothing in there and need
 * not draw what is behind.
 */
final class LabyrinthBase {
    static final String FILE = "/data/mcslime/labyrinth/base.bin";

    private final BlockState[] states;
    /** Per chunk its runs: x and z in the chunk (4 bits each), lowest y (8 bits), height (8 bits), the number of the state (8 bits). */
    private final Map<Long, int[]> chunks = new HashMap<>();

    private LabyrinthBase(BlockState[] states) {
        this.states = states;
    }

    static LabyrinthBase read() {
        try (InputStream file = LabyrinthBase.class.getResourceAsStream(FILE)) {
            if (file == null) throw new IllegalStateException("no " + FILE);
            DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(file, 1 << 16), 1 << 16));
            BlockState[] states = new BlockState[in.readUnsignedByte()];
            for (int i = 0; i < states.length; i++) states[i] = LabyrinthBuilding.state(in.readUTF());
            LabyrinthBase base = new LabyrinthBase(states);
            for (int n = in.readInt(); n > 0; n--) {
                int cx = in.readShort(), cz = in.readShort();
                int[] runs = new int[in.readInt()];
                for (int i = 0; i < runs.length; i++) runs[i] = in.readInt();
                base.chunks.put(ChunkPos.pack(cx, cz), runs);
            }
            return base;
        } catch (IOException | CommandSyntaxException e) {
            throw new IllegalStateException(FILE, e);
        }
    }

    void forEach(int cx, int cz, LabyrinthMap.Cell to) {
        int[] runs = chunks.get(ChunkPos.pack(cx, cz));
        if (runs == null) return;
        for (int r : runs) {
            int x = (cx << 4) + (r & 15), z = (cz << 4) + (r >> 4 & 15), y = r >> 8 & 255;
            BlockState state = states[r >>> 24];
            for (int h = r >> 16 & 255; h > 0; h--, y++) to.at(x, y, z, state);
        }
    }

    boolean has(int x, int y, int z) {
        int[] runs = chunks.get(ChunkPos.pack(x >> 4, z >> 4));
        if (runs == null) return false;
        int at = x & 15 | (z & 15) << 4;
        for (int r : runs) if ((r & 255) == at && y >= (r >> 8 & 255) && y < (r >> 8 & 255) + (r >> 16 & 255)) return true;
        return false;
    }
}
