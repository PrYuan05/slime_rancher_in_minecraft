package com.pryuan.mcslime.world.labyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Three more fittings on the Grey Labyrinth's 2 x 2 pipes, worked out from the finished layout the first time they are
 * asked for (as {@link LabyrinthLayout#pipeFittings()}); the chunk generator lays them after the pipes and fittings.
 * <ul>
 *   <li>Clamp (SR2 labyPipeSupport_01, 29 in SR2's labyrinth): the labyrinth's level pipes run along walls, so the clamp
 *       is turned to the wall: a brass strap round the pipe's open side, its legs to feet pinned on the wall, a 45-degree
 *       brace each side; at least 12 apart.</li>
 *   <li>Window (SR2 labyPipe01_glassPort, 28): four blocks of a level Waterworks pipe's top cut open between its rings,
 *       glass over it, the water inside showing; at most one each 24 blocks of pipe.</li>
 *   <li>Burst end (SR2 labyPipe01_burst, 9): a level Waterworks pipe's blind end hanging over open air torn open instead
 *       of capped, its shards bent out, dripping (no water source).</li>
 * </ul>
 * All keep off the Waterworks arrival hall's pipe (the light session's handwheel valves, LabyrinthValvePlacer) and the
 * Lava Depths arrival cave (its valve), and off every pipe fitting's block. Models:
 * docs/art_spec_v7/labyrinth/gen_pipe_support_port_burst.py (round parts from 22.5 / 45 degree bars).
 */
public final class LabyrinthPipeExtras {
    public enum Kind { SUPPORT, PORT, BURST }

    /**
     * One block: (x, y, z), its pipe's {@code axis} (0 x, 2 z) and, by kind: a clamp's and a burst end's {@code part}
     * (a + 4 b in the fitting grid round the pipe, LabyrinthPipeFittingBlock) and {@code positive} (a burst's mouth toward
     * +); a window's place in the pipe's 2 x 2 ({@code a}, {@code b} in 0..1, LabyrinthPipeBlock.state) and its
     * {@code section} 0 first, 1 middle, 2 last.
     */
    public record Cell(int x, int y, int z, Kind kind, int axis, boolean positive, int part, int a, int b, int section) {}

    static final int SUPPORT_EVERY = 12, PORT_EVERY = 24;
    /** How far from the Lava Depths' arrival point nothing goes (its valve on the cave's east wall). */
    static final int LAVA_ENTRY_CLEAR = 48;

    private static volatile List<Cell> cells;
    private static volatile Set<Long> capsReplaced;

    private LabyrinthPipeExtras() {}

    public static List<Cell> cells() {
        if (cells == null) build();
        return cells;
    }

    /** The cap blocks (LabyrinthLayout.pipeFittings) a burst end takes the place of: the generator skips them. */
    public static Set<Long> capsReplaced() {
        if (capsReplaced == null) build();
        return capsReplaced;
    }

    public static long key(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y; }

    private static synchronized void build() {
        if (cells != null) return;
        LabyrinthLayout layout = LabyrinthLayout.get();
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        Set<Long> taken = new HashSet<>();
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.core()) continue;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] c = r.at(i, a, b);
                taken.add(key(c[0], c[1], c[2]));
            }
        }
        for (LabyrinthLayout.PipeJoint j : layout.pipeJoints())
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++)
                taken.add(key(j.x() + dx, j.y() + dy, j.z() + dz));
        Set<Long> fittings = new HashSet<>();
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) fittings.add(key(f.x(), f.y(), f.z()));
        taken.addAll(fittings);
        LabyrinthLayout.Module entry = null;
        for (LabyrinthLayout.Module m : layout.modules()) if (m.name().equals("water_entry_cave")) entry = m;

        List<Cell> out = new ArrayList<>();
        Set<Long> caps = new HashSet<>();
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.core() || r.axis() == 1 || kept(r, entry)) continue;
            boolean water = LabyrinthZone.at(r.x(), r.z()) == LabyrinthZone.WATER;
            Set<Integer> portSlices = new HashSet<>();
            if (water) {
                int last = -PORT_EVERY;
                for (int i0 = 2; i0 + 3 <= r.len() - 2; i0++) {
                    if (Math.floorMod(i0, 8) != 6 || i0 - last < PORT_EVERY || !portFits(s, r, i0, taken)) continue;
                    for (int k = 0; k < 4; k++) {
                        portSlices.add(i0 + k);
                        for (int h = 0; h < 2; h++) {
                            int[] ab = ab(r, h, 1), c = r.at(i0 + k, ab[0], ab[1]);
                            out.add(new Cell(c[0], c[1], c[2], Kind.PORT, r.axis(), true, 0, ab[0], ab[1], k == 0 ? 0 : k == 3 ? 2 : 1));
                        }
                    }
                    last = i0;
                }
            }
            int last = -SUPPORT_EVERY;
            for (int i = 3; i <= r.len() - 4; i++) {
                if (i - last < SUPPORT_EVERY || r.ring(i) || portSlices.contains(i) || portSlices.contains(i - 1)
                        || portSlices.contains(i + 1)) continue;
                int side = supportFits(s, r, i, -1, taken) ? -1 : supportFits(s, r, i, 1, taken) ? 1 : 0;
                if (side == 0) continue;
                int wall = side < 0 ? -1 : 2;
                for (int h = -1; h <= 2; h++) for (int u = -1; u <= 2; u++) {
                    if (h == wall || (h >= 0 && h <= 1 && u >= 0 && u <= 1)) continue;   // the wall, the pipe's own 2 x 2
                    int[] ab = ab(r, h, u), c = r.at(i, ab[0], ab[1]);
                    out.add(new Cell(c[0], c[1], c[2], Kind.SUPPORT, r.axis(), side > 0, (ab[0] + 1) + 4 * (ab[1] + 1), 0, 0, 0));
                    taken.add(key(c[0], c[1], c[2]));
                }
                last = i;
            }
        }
        // burst ends: a level Waterworks pipe's capped blind end with open air under it
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) {
            if (f.kind() != LabyrinthLayout.FittingKind.CAP || f.axis() == 1) continue;
            if (LabyrinthZone.at(f.x(), f.z()) != LabyrinthZone.WATER || nearLavaEntry(f.x(), f.z())) continue;
            if (entry != null && inside(entry, f.x(), f.z())) continue;
            int[] end = {f.x(), f.y(), f.z()};
            end[f.axis()] += f.positive() ? -1 : 1;   // the pipe's last block, behind the cap
            out.add(new Cell(end[0], end[1], end[2], Kind.BURST, f.axis(), f.positive(), f.part(), 0, 0, 0));
            caps.add(key(f.x(), f.y(), f.z()));
        }
        // only the ends whose whole mouth hangs over open air keep their burst (the rest stay capped)
        List<Cell> keep = new ArrayList<>();
        Set<Long> keptCaps = new HashSet<>();
        java.util.Map<String, List<Cell>> ends = new java.util.LinkedHashMap<>();
        for (Cell c : out) {
            if (c.kind() != Kind.BURST) { keep.add(c); continue; }
            int[] p = {c.x(), c.y(), c.z()};
            int a = c.part() % 4 - 1, b = c.part() / 4 - 1;
            int[] cross = c.axis() == 0 ? new int[]{1, 2} : new int[]{0, 1};
            p[cross[0]] -= a;
            p[cross[1]] -= b;
            ends.computeIfAbsent(p[0] + "," + p[1] + "," + p[2], k -> new ArrayList<>()).add(c);
        }
        for (List<Cell> end : ends.values()) {
            int low = Integer.MAX_VALUE;
            for (Cell c : end) low = Math.min(low, c.y());
            boolean open = true;
            for (Cell c : end) {
                if (c.y() != low) continue;
                for (int d = 1; d <= 2; d++) {   // room for the drips to fall (a coral fan or a plant further down is fine)
                    LabyrinthLayout.Mat m = s.at(c.x(), low - d, c.z());
                    if (m != null && m.supports()) open = false;
                }
            }
            if (!open) continue;
            keep.addAll(end);
            for (Cell c : end) {
                int[] cap = {c.x(), c.y(), c.z()};
                cap[c.axis()] += c.positive() ? 1 : -1;
                keptCaps.add(key(cap[0], cap[1], cap[2]));
            }
        }
        capsReplaced = Collections.unmodifiableSet(keptCaps);
        cells = Collections.unmodifiableList(keep);
    }

    /** The run's offsets (a, b) for a block {@code h} across and {@code u} up from the pipe's low corner (level pipes only). */
    static int[] ab(LabyrinthLayout.PipeRun r, int h, int u) {
        return r.axis() == 0 ? new int[]{u, h} : new int[]{h, u};   // an x pipe's first cross axis is y, a z pipe's x
    }

    private static boolean open(LabyrinthLayout.Sampler s, int[] c) {
        LabyrinthLayout.Mat m = s.at(c[0], c[1], c[2]);
        return m == null || m == LabyrinthLayout.Mat.AIR;
    }

    private static boolean solid(LabyrinthLayout.Sampler s, int[] c) {
        LabyrinthLayout.Mat m = s.at(c[0], c[1], c[2]);
        return m != null && m.supports();
    }

    /**
     * The clamp's slice with the wall on {@code side} (-1 the pipe's low side across, +1 its high side): the whole pipe
     * shows, the wall stands all along that side (the clamp's feet are pinned to it), the eight blocks round the rest of
     * the pipe are free.
     */
    static boolean supportFits(LabyrinthLayout.Sampler s, LabyrinthLayout.PipeRun r, int i, int side, Set<Long> taken) {
        int wall = side < 0 ? -1 : 2;
        for (int h = -1; h <= 2; h++) for (int u = -1; u <= 2; u++) {
            int[] ab = ab(r, h, u), c = r.at(i, ab[0], ab[1]);
            boolean pipe = h >= 0 && h <= 1 && u >= 0 && u <= 1;
            if (h == wall) { if (!solid(s, c)) return false; continue; }
            if (pipe) { if (!open(s, c)) return false; continue; }
            if (!open(s, c) || taken.contains(key(c[0], c[1], c[2]))) return false;
        }
        return true;
    }

    /** The window's four slices from {@code i0}: the pipe's top half shows, with open air over it, nothing taken there. */
    static boolean portFits(LabyrinthLayout.Sampler s, LabyrinthLayout.PipeRun r, int i0, Set<Long> taken) {
        for (int k = 0; k < 4; k++) {
            if (r.ring(i0 + k)) return false;
            for (int h = 0; h < 2; h++) {
                int[] t = ab(r, h, 1), c = r.at(i0 + k, t[0], t[1]);
                if (!open(s, c)) return false;
                int[] o = ab(r, h, 2), a = r.at(i0 + k, o[0], o[1]);
                if (!open(s, a) || taken.contains(key(a[0], a[1], a[2]))) return false;
                int[] lo = ab(r, h, 0), l = r.at(i0 + k, lo[0], lo[1]);
                if (!open(s, l)) return false;   // the lower half shows too: a whole pipe, not one half sunk
            }
        }
        return true;
    }

    private static boolean kept(LabyrinthLayout.PipeRun r, LabyrinthLayout.Module entry) {
        int[] e = r.at(r.len() - 1, 1, 1);
        if (nearLavaEntry(r.x(), r.z()) || nearLavaEntry(e[0], e[2])) return true;
        return entry != null && (inside(entry, r.x(), r.z()) || inside(entry, e[0], e[2]));
    }

    private static boolean nearLavaEntry(int x, int z) {
        int[] e = LabyrinthLayout.LAVA_ENTRY;
        return Math.abs(x - e[0]) <= LAVA_ENTRY_CLEAR && Math.abs(z - e[2]) <= LAVA_ENTRY_CLEAR;
    }

    private static boolean inside(LabyrinthLayout.Module m, int x, int z) {
        return x >= Math.min(m.x0(), m.x1()) && x <= Math.max(m.x0(), m.x1()) && z >= Math.min(m.z0(), m.z1()) && z <= Math.max(m.z0(), m.z1());
    }
}
