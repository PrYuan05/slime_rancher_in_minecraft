package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.archkit.ArchKit;
import com.pryuan.mcslime.world.archkit.ArchSink;
import com.pryuan.mcslime.world.archkit.ClipSink;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Zone;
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
 *   <li>Zone galleries become the 3-layer labyrinth_corridor_module, in the zone's genealogy palette: industrial
 *       Waterworks (water channels, blue glass) and Lava Depths (orange glass, shroomlight), eco Terrarium (lime) and
 *       pastel Dream Land (pink).</li>
 *   <li>Impossible Sky: a gilded temple arch_gate over each bridge every 32 blocks; a temple pillar on every
 *       floating fragment that had a column stump.</li>
 *   <li>Terrarium and Dream Land: two mini ecodome_shells on islets beside each gallery.</li>
 * </ul>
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

    static ArchKit.Palette paletteFor(Zone zn) {
        return switch (zn) {
            case LAVA -> ArchKit.lavaworks();
            case WATER -> ArchKit.waterworks();
            case DREAM -> ArchKit.dreamland();
            case TERRARIUM -> ArchKit.terrarium();
        };
    }

    /** Last gallery slice the corridor module covers: it stops at the hub's outer facade (or short of the dome). */
    static int corridorEnd(Zone zn) {
        return zn == Zone.TERRARIUM ? zn.hubU - 28 : zn.hubU - 25;
    }

    /** Ecodome centres (u, v) beside the Terrarium and Dream Land galleries. */
    static final int[][] DOMES = {{226, -34}, {226, 34}};

    static List<Part> parts() {
        List<Part> p = parts;
        if (p != null) return p;
        synchronized (LabyrinthArch.class) {
            if (parts == null) parts = build();
            return parts;
        }
    }

    private static Part box(LabyrinthLayout.Frame f, int u0, int u1, int v0, int v1, Consumer<ArchSink> build) {
        int xa = f.x(u0, v0), xb = f.x(u1, v1), za = f.z(u0, v0), zb = f.z(u1, v1);
        return new Part(Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb), build);
    }

    private static List<Part> build() {
        List<Part> out = new ArrayList<>();
        LabyrinthLayout layout = LabyrinthLayout.get();
        ArchKit.Palette temple = ArchKit.labyrinth();
        for (Zone zn : Zone.values()) {
            LabyrinthLayout.Frame f = zn.frame();
            Direction front = toward(zn.dir.opposite());
            ArchKit.Palette pal = paletteFor(zn);
            // the gallery as a corridor module from the bridge's end to the hub
            int u0 = LabyrinthLayout.GALLERY_START, len = corridorEnd(zn) - u0;
            int gx = f.x(u0, 0), gz = f.z(u0, 0), F = zn.floor;
            out.add(box(f, u0 - 1, u0 + len + 1, -12, 12,
                    s -> ArchKit.corridor(new ArchKit.Frame(s, gx, F, gz, front), pal, len, false, 300 + zn.ordinal())));
            // temple gates over the bridge
            for (int u = LabyrinthLayout.BRIDGE_START; u < LabyrinthLayout.GALLERY_START; u++) {
                if (!LabyrinthLayout.bridgeGateAt(zn, u)) continue;
                int x = f.x(u, 0), z = f.z(u, 0), y = LabyrinthLayout.bridgeSurface(zn, u) + 1;
                long salt = 400 + zn.ordinal() * 37L + u;
                out.add(box(f, u - 2, u + 6, -10, 10, s -> ArchKit.archGate(new ArchKit.Frame(s, x, y, z, front), temple, salt)));
            }
            // eco-domes on islets beside the Terrarium and Dream Land galleries
            if (zn == Zone.TERRARIUM || zn == Zone.DREAM) {
                for (int[] d : DOMES) {
                    int x = f.x(d[0], d[1]), z = f.z(d[0], d[1]);
                    long salt = 500 + zn.ordinal() * 11L + d[1];
                    out.add(new Part(x - 16, z - 16, x + 16, z + 16, s -> ArchKit.ecodome(s, x, F + 1, z, pal, salt)));
                }
            }
        }
        // a temple pillar on each floating fragment that had a column stump
        for (int[] fr : layout.fragments()) {
            if (fr.length > 4 && fr[4] == 1) continue;
            int x = fr[0], y = fr[1] + 1, z = fr[2], h = 6 + fr[3];
            long salt = 600L + x * 7L + z;
            out.add(new Part(x - 5, z - 5, x + 5, z + 5, s -> ArchKit.pillar(s, x, y, z, h, temple, false, salt)));
        }
        return List.copyOf(out);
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
