package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.archkit.ArchKit;
import com.pryuan.mcslime.world.archkit.ArchSink;
import com.pryuan.mcslime.world.archkit.ClipSink;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The arch kit laid over the Grey Labyrinth's layout (docs/sr2_archkit). {@link LabyrinthLayout} keeps the walkable
 * skeleton the puzzles and tests rely on; these parts dress it during decoration, crisp (no weathering), with
 * undersides closed by keels and corbels since everything floats:
 * <ul>
 *   <li>a gilded temple arch_gate over each bridge's level stretches every 32 blocks
 *       ({@link LabyrinthLayout#bridgeGates()});</li>
 *   <li>a temple pillar on every floating fragment that had a column stump.</li>
 * </ul>
 * (The zone corridors and halls are the layout's own room modules since L1; L4-L8 dress each zone.)
 */
public final class LabyrinthArch {
    private LabyrinthArch() {}

    /** A kit part with its horizontal box (inclusive). */
    record Part(int x0, int z0, int x1, int z1, Consumer<ArchSink> build) {}

    private static volatile List<Part> parts;

    static Direction toward(Dir d) {
        return switch (d) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }

    static List<Part> parts() {
        List<Part> p = parts;
        if (p != null) return p;
        synchronized (LabyrinthArch.class) {
            if (parts == null) parts = build();
            return parts;
        }
    }

    private static List<Part> build() {
        List<Part> out = new ArrayList<>();
        LabyrinthLayout layout = LabyrinthLayout.get();
        for (LabyrinthLayout.BridgeGate g : layout.bridgeGates()) {
            Direction front = toward(g.front());
            int x = g.x(), y = g.y(), z = g.z();
            ArchKit.Palette temple = zoned(x, z);
            // the gate's box runs from 2 behind its front to 6 beyond, 10 to each side
            int ax = -front.getStepX(), az = -front.getStepZ(), sx = -az, sz = ax;
            int[] xs = {x - 2 * ax - 10 * sx, x + 6 * ax - 10 * sx, x - 2 * ax + 10 * sx, x + 6 * ax + 10 * sx};
            int[] zs = {z - 2 * az - 10 * sz, z + 6 * az - 10 * sz, z - 2 * az + 10 * sz, z + 6 * az + 10 * sz};
            int x0 = Math.min(Math.min(xs[0], xs[1]), Math.min(xs[2], xs[3])), x1 = Math.max(Math.max(xs[0], xs[1]), Math.max(xs[2], xs[3]));
            int z0 = Math.min(Math.min(zs[0], zs[1]), Math.min(zs[2], zs[3])), z1 = Math.max(Math.max(zs[0], zs[1]), Math.max(zs[2], zs[3]));
            boolean sky = LabyrinthZone.at(x, z) == LabyrinthZone.SKY;
            out.add(new Part(x0, z0, x1, z1, s -> ArchKit.archGate(new ArchKit.Frame(sky ? skyToned(s) : s, x, y, z, front), temple, g.salt())));
        }
        // a temple pillar on each floating fragment that had a column stump
        for (int[] fr : layout.fragments()) {
            if (fr.length > 4 && fr[4] == 1) continue;
            int x = fr[0], y = fr[1] + 1, z = fr[2], h = 6 + fr[3];
            long salt = 600L + x * 7L + z;
            ArchKit.Palette temple = zoned(x, z);
            boolean sky = LabyrinthZone.at(x, z) == LabyrinthZone.SKY;
            out.add(new Part(x - 5, z - 5, x + 5, z + 5, s -> ArchKit.pillar(sky ? skyToned(s) : s, x, y, z, h, temple, false, salt)));
        }
        return List.copyOf(out);
    }

    /**
     * Round 9 (L6): a sink that writes the arch kit's cream stone in the Sky's tones by height (grey-blue by the decks
     * to the wall's pink-cream up high, as the layout's own stone), so the tall temple gates carry the same transition.
     * Only Sky parts are wrapped; every other user of the kit's cream tier keeps it.
     */
    static ArchSink skyToned(ArchSink s) {
        return new ArchSink() {
            @Override public net.minecraft.world.level.block.state.BlockState get(int x, int y, int z) { return s.get(x, y, z); }
            @Override public void set(int x, int y, int z, net.minecraft.world.level.block.state.BlockState st) { s.set(x, y, z, LabyrinthChunkGenerator.skyToneState(st, x, y, z)); }
            @Override public boolean floating() { return s.floating(); }
            @Override public boolean covers(int x, int z) { return s.covers(x, z); }
        };
    }

    /** The temple palette in the L3 brick of the zone at (x, z), the same family the halls there are built from. */
    static ArchKit.Palette zoned(int x, int z) {
        return ArchKit.labyrinthZoned(switch (LabyrinthZone.at(x, z)) {
            case LAVA -> "lava";
            case WATER -> "water";
            case SKY -> "sky";
            case DREAM -> "dream";
            default -> "core";
        });
    }

    /** Builds the share of every kit part that reaches chunk (cx, cz); called from the labyrinth's decoration. */
    public static void decorate(WorldGenLevel level, int chunkX, int chunkZ) {
        ClipSink sink = null;
        for (Part p : parts()) {
            if (!ClipSink.reaches(chunkX, chunkZ, p.x0, p.z0, p.x1, p.z1)) continue;
            if (sink == null) sink = new ClipSink(level, chunkX, chunkZ, true);
            p.build.accept(sink);
        }
    }

    /** Every part's box centre and size, for the dev capture: {x, z, width}. */
    public static List<int[]> partCentres() {
        List<int[]> out = new ArrayList<>();
        for (Part p : parts()) out.add(new int[]{(p.x0 + p.x1) / 2, (p.z0 + p.z1) / 2, p.x1 - p.x0 + 1});
        return out;
    }
}
