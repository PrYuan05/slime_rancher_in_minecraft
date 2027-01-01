package com.pryuan.mcslime.world.labyrinth;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * One of the rebuilt buildings (data/mcslime/structure/sr2_bld) where it stands on the map, its blocks sorted by the chunks they fall in.
 * The files hold up to a million blocks. Vanilla's template reader makes a tag of each and keeps them all; this one reads the file straight
 * through and keeps one number a block.
 */
final class LabyrinthBuilding {
    private static final int END = 0, BYTE = 1, SHORT = 2, INT = 3, LONG = 4, FLOAT = 5, DOUBLE = 6, BYTES = 7, STRING = 8, LIST = 9, COMPOUND = 10, INTS = 11, LONGS = 12;

    private final BlockState[] palette;
    /** Per chunk its blocks: x and z in the chunk (4 bits each), y (8 bits), the number of the state (16 bits). */
    private final Map<Long, int[]> chunks = new HashMap<>();
    /** The blocks that bring data of their own (the stone slimes' size and lean), by where they are. */
    final Map<Long, CompoundTag> data = new HashMap<>();

    private LabyrinthBuilding(BlockState[] palette) {
        this.palette = palette;
    }

    static String path(String name) {
        return "/data/mcslime/structure/sr2_bld/" + name + ".nbt";
    }

    static LabyrinthBuilding read(String name, int ox, int oy, int oz) {
        try (InputStream file = LabyrinthBuilding.class.getResourceAsStream(path(name))) {
            if (file == null) throw new IllegalStateException("the labyrinth's map names a building there is no file of: " + name);
            return new Reader(new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(file, 1 << 16), 1 << 16)), ox, oy, oz).read();
        } catch (IOException e) {
            throw new IllegalStateException("the labyrinth's building " + name + " cannot be read", e);
        }
    }

    /** How far a building reaches from its lowest corner; it stands at the head of the file. */
    static int[] size(String name) {
        try (InputStream file = LabyrinthBuilding.class.getResourceAsStream(path(name))) {
            if (file == null) throw new IllegalStateException("the labyrinth's map names a building there is no file of: " + name);
            Reader r = new Reader(new DataInputStream(new GZIPInputStream(file)), 0, 0, 0);
            r.head();
            for (int type; (type = r.in.readByte()) != END; ) {
                if (type == LIST && r.in.readUTF().equals("size")) {
                    if (r.in.readByte() != INT || r.in.readInt() != 3) break;
                    return new int[]{r.in.readInt(), r.in.readInt(), r.in.readInt()};
                }
                if (type != LIST) r.in.readUTF();
                r.skip(type);
            }
            throw new IOException("no size");
        } catch (IOException e) {
            throw new IllegalStateException("the labyrinth's building " + name + " cannot be read", e);
        }
    }

    void forEach(int cx, int cz, LabyrinthMap.Cell to) {
        int[] blocks = chunks.get(ChunkPos.pack(cx, cz));
        if (blocks == null) return;
        int bx = cx << 4, bz = cz << 4;
        for (int b : blocks) to.at(bx + (b & 15), b >> 8 & 255, bz + (b >> 4 & 15), palette[b >>> 16]);
    }

    private static final class Reader {
        private final DataInputStream in;
        private final int ox, oy, oz;
        private BlockState[] palette = new BlockState[0];
        private final Map<Long, int[]> open = new HashMap<>();
        private final Map<Long, Integer> count = new HashMap<>();
        private final Map<Long, CompoundTag> data = new HashMap<>();

        Reader(DataInputStream in, int ox, int oy, int oz) {
            this.in = in;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
        }

        void head() throws IOException {
            if (in.readByte() != COMPOUND) throw new IOException("not a structure");
            in.readUTF();
        }

        LabyrinthBuilding read() throws IOException {
            head();
            for (int type; (type = in.readByte()) != END; ) {
                String name = in.readUTF();
                if (type == LIST && name.equals("palette")) palette();
                else if (type == LIST && name.equals("blocks")) blocks();
                else if (name.equals("Name") || name.equalsIgnoreCase("properties")) throw new IOException("its palette holds more blocks than it says");
                else skip(type);
            }
            LabyrinthBuilding b = new LabyrinthBuilding(palette);
            open.forEach((chunk, blocks) -> b.chunks.put(chunk, Arrays.copyOf(blocks, count.get(chunk))));
            b.data.putAll(data);
            return b;
        }

        private void palette() throws IOException {
            if (in.readByte() != COMPOUND) throw new IOException("a palette of something else than blocks");
            int n = in.readInt();
            List<BlockState> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                CompoundTag block = new CompoundTag(), with = new CompoundTag();
                for (int type; (type = in.readByte()) != END; ) {
                    String name = in.readUTF();
                    if (type == STRING && (name.equals("Name") || name.equals("id"))) block.putString("id", in.readUTF());   // "Name" before 26.3
                    else if (type == COMPOUND && name.equalsIgnoreCase("properties")) {
                        while (in.readByte() != END) with.putString(in.readUTF(), in.readUTF());
                    } else skip(type);
                }
                if (!with.isEmpty()) block.put("properties", with);
                out.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, block));   // as structures are read: by old names too, and past properties a block has lost
            }
            palette = out.toArray(BlockState[]::new);
        }

        private void blocks() throws IOException {
            if (in.readByte() != COMPOUND) throw new IOException("blocks of another kind");
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                int x = 0, y = 0, z = 0, state = 0;
                CompoundTag own = null;
                for (int type; (type = in.readByte()) != END; ) {
                    String name = in.readUTF();
                    if (type == LIST && name.equals("pos")) {
                        if (in.readByte() != INT || in.readInt() != 3) throw new IOException("a block without a place");
                        x = ox + in.readInt();
                        y = oy + in.readInt();
                        z = oz + in.readInt();
                    } else if (type == INT && name.equals("state")) state = in.readInt();
                    else if (type == COMPOUND && name.equals("nbt")) own = compound();
                    else skip(type);
                }
                if (y < 0 || y > 255) throw new IOException("a block at y " + y);
                long chunk = ChunkPos.pack(x >> 4, z >> 4);
                int[] to = open.computeIfAbsent(chunk, k -> new int[256]);
                int at = count.merge(chunk, 1, Integer::sum) - 1;
                if (at == to.length) open.put(chunk, to = Arrays.copyOf(to, at * 2));
                to[at] = x & 15 | (z & 15) << 4 | y << 8 | state << 16;
                if (own != null) data.put(net.minecraft.core.BlockPos.asLong(x, y, z), own);
            }
        }

        /** The rest of a compound whose type and name are read already. */
        private CompoundTag compound() throws IOException {
            return CompoundTag.TYPE.load(in, NbtAccounter.unlimitedHeap());
        }

        private void skip(int type) throws IOException {
            switch (type) {
                case BYTE -> bytes(1);
                case SHORT -> bytes(2);
                case INT, FLOAT -> bytes(4);
                case LONG, DOUBLE -> bytes(8);
                case STRING -> bytes(in.readUnsignedShort());
                case BYTES -> bytes(in.readInt());
                case INTS -> bytes(4L * in.readInt());
                case LONGS -> bytes(8L * in.readInt());
                case LIST -> {
                    int of = in.readByte(), n = in.readInt();
                    for (int i = 0; i < n; i++) skip(of);
                }
                case COMPOUND -> {
                    for (int t; (t = in.readByte()) != END; ) {
                        bytes(in.readUnsignedShort());
                        skip(t);
                    }
                }
                default -> throw new IOException("a tag of kind " + type);
            }
        }

        private void bytes(long n) throws IOException {
            while (n > 0) {
                long got = in.skip(n);
                if (got <= 0) {
                    if (in.read() < 0) throw new EOFException();
                    got = 1;
                }
                n -= got;
            }
        }
    }

    /** A block as commands write it. */
    static BlockState state(String text) throws CommandSyntaxException {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }
}
