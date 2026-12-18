package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where the Grey Labyrinth's water gates go ({@link LabyrinthWaterGateBlock}), worked out from the finished layout the
 * first time they are asked for; the chunk generator sets their anchors with {@link #place}.
 * <ul>
 *   <li>SR2's rectangular gate (labyWater_gate01), where SR2's scene files have it: the Waterworks entrance (two side
 *       by side, 22 m apart in SR2 = 13 blocks: here in the arrival hall, one when it has no two passages side by side),
 *       the Hub (here the Waterworks hub hall) and Main_B (one upright and one upside down: our Waterworks has no hall
 *       like it with room, so the hub hall's gate gets an upside-down one beside it). Which of our halls stands for
 *       SR2's is our reading. Each shuts a passage the labyrinth already has, as SR2's do ({@link #passage}).</li>
 *   <li>Our round gate (not in SR2): not placed for now (the user: 「圓形水閘先不放」); the block and its creative tab
 *       entry stay. With {@link #PLACE_ROUND} on it goes on a wall of the Waterworks hub hall or another Waterworks
 *       hall, where a wall has room for it clear of the story, the great pipes and the ways through.</li>
 * </ul>
 * Each stands in a wall's front layer that is open over its whole face, clear of every other gate, the pipe
 * fittings, the valves, the forage and the story ({@link #story}).
 */
public final class LabyrinthWaterGatePlacer {
    /** A gate's anchor: the middle of its foot (rectangular) or its centre (round), the way its face looks. */
    public record Gate(int x, int y, int z, Direction facing, boolean disc, boolean flip) {}

    /** The rectangular gate's face in blocks round its anchor: 13 across (it is 11.6), 17 up (16.5). */
    static final int GATE_HALF = 6, GATE_H = 17;
    /** The round gate's face: 17 across and up round its centre (it is 15). */
    static final int DISC_HALF = 8;

    private static volatile List<Gate> gates;

    private LabyrinthWaterGatePlacer() {}

    public static List<Gate> gates() {
        List<Gate> g = gates;
        if (g == null) synchronized (LabyrinthWaterGatePlacer.class) {
            if (gates == null) gates = Collections.unmodifiableList(build(LabyrinthLayout.get()));
            g = gates;
        }
        return g;
    }

    static List<Gate> build(LabyrinthLayout layout) {
        // the round gate first gets the hub hall's best wall; when that leaves no room for the Hub and Main_B pair (the
        // Shadow door's dressing on the west wall can take its old place), SR2's pair go first and the round one after
        List<Gate> roundFirst = build(layout, true), roundLast = build(layout, false);
        return roundLast.size() > roundFirst.size() ? roundLast : roundFirst;
    }

    /** Whether the world gets our round gate; off for now (the user: 「圓形水閘先不放」). */
    static final boolean PLACE_ROUND = false;

    /** The great pipes' cells, while {@link #build} runs. */
    private static Set<Long> pipes = Set.of();

    /** Whether a great pipe runs across the round gate's face or the four cells in front of it. */
    private static boolean piped(Gate g) {
        int fx = g.facing().getStepX(), fz = g.facing().getStepZ();
        for (int[] c : face(g))
            for (int d = 0; d <= 4; d++)
                if (pipes.contains(BlockPos.asLong(c[0] + fx * d, c[1], c[2] + fz * d))) return true;
        return false;
    }

    private static List<Gate> build(LabyrinthLayout layout, boolean roundFirst) {
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        Set<Long> taken = new HashSet<>();
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) taken.add(BlockPos.asLong(f.x(), f.y(), f.z()));
        for (LabyrinthValvePlacer.Valve v : LabyrinthValvePlacer.valves())
            for (int d = -1; d <= 1; d++) for (int e = -1; e <= 1; e++) for (int h = -1; h <= 1; h++)
                taken.add(BlockPos.asLong(v.x() + d, v.y() + h, v.z() + e));
        for (LabyrinthForage.Spot sp : LabyrinthForage.get())
            for (int d = -sp.kind().r - 1; d <= sp.kind().r + 1; d++) for (int e = -sp.kind().r - 1; e <= sp.kind().r + 1; e++)
                for (int h = -1; h <= 8; h++) taken.add(BlockPos.asLong(sp.x() + d, sp.y() + h, sp.z() + e));
        Set<Long> story = story(layout);
        // the great pipes (drawn by their renderer, not in the block grid): the round gate stands clear of them, none
        // across its face (the rectangular gates' passages may have a pipe overhead, as the gatehouse's do)
        Set<Long> pipeCells = new HashSet<>();
        for (LabyrinthLayout.PipeRun r : layout.pipes())
            for (int i = 0; i < r.len(); i++) for (int a = -2; a <= 3; a++) for (int b = -2; b <= 3; b++) {
                int[] c = r.at(i, a, b);
                pipeCells.add(BlockPos.asLong(c[0], c[1], c[2]));
            }
        pipes = pipeCells;
        List<Gate> out = new ArrayList<>();
        entryHall(layout, s, taken, story, out);
        if (PLACE_ROUND && roundFirst) find(layout, s, taken, story, out, new String[]{"water_hub"}, true, false, 0.06);
        // SR2's Hub gate, in the hub hall, and its Main_B pair, one upright and one upside down: each in a passage, and
        // the hub and arrival halls' ways out are wide open ends with no wall round them to shut, so where they have no
        // passage the pair go to the gatehouse, the Waterworks' walled way on to bridge 4, one at each of its ends
        find(layout, s, taken, story, out, new String[]{"water_hub"}, false, false, 0.06);
        find(layout, s, taken, story, out, new String[]{"water_gatehouse", "water_junction"}, false, false, 0.06);
        find(layout, s, taken, story, out, new String[]{"water_gatehouse", "water_junction", "water_hub"}, false, true, 0.06);
        // then the round one: the hub hall if it still has room, else the arrival hall (the big domed pool hall), with a
        // little more rock and dressing in front of it let by (the recess round it is dug out anyway)
        if (PLACE_ROUND && !roundFirst && out.stream().noneMatch(Gate::disc))
            find(layout, s, taken, story, out, new String[]{"water_hub", "water_entry_cave", "water_junction", "water_gatehouse", "water_corridor_entry"}, true, false, 0.12);
        return out;
    }

    /**
     * The cells no gate, doorway or the room in front of one may touch (the user: the arrival hall's pair 「已經完全擋住後面
     * 故事線的東西了」): the ways out (each warp's gate and the room round it), the mechs (doors, consoles, pods, Gigi...),
     * the Shadow collectors and the Shadow doors with their dressing, each with a block or two of margin.
     */
    static Set<Long> story(LabyrinthLayout layout) {
        Set<Long> c = new HashSet<>();
        for (LabyrinthLayout.Warp w : layout.warps()) {
            int ru = w.opensNorthSouth() ? 8 : 4, rf = w.opensNorthSouth() ? 4 : 8;
            box(c, w.x() - ru - 2, w.y() - 1, w.z() - rf - 2, w.x() + ru + 2, w.y() + 13, w.z() + rf + 2);
        }
        for (LabyrinthLayout.Mech m : layout.mechs()) box(c, m.x() - 3, m.y() - 1, m.z() - 3, m.x() + 3, m.y() + 5, m.z() + 3);
        for (LabyrinthLayout.ShadowCollector sc : LabyrinthLayout.SHADOW_COLLECTORS)
            box(c, sc.x() - 4, sc.floor(), sc.z() - 4, sc.x() + 4, sc.floor() + 8, sc.z() + 4);
        for (LabyrinthLayout.ShadowVault sv : LabyrinthLayout.SHADOW_VAULTS)
            box(c, sv.x() - 12, sv.floor() - 1, sv.z() - 12, sv.x() + 12, sv.floor() + 14, sv.z() + 12);
        // the Waterworks landing's round-headed brass doorway (SR2 11:28), the arrival's own way into the hall
        int[] e = LabyrinthLayout.WATER_ENTRY;
        box(c, e[0] - 8, e[1] - 2, e[2] - 8, e[0] + 8, e[1] + 12, e[2] - 2);
        return c;
    }

    private static void box(Set<Long> c, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) c.add(BlockPos.asLong(x, y, z));
    }

    /**
     * Whether a gate leaves the story alone: its doorway (what its setting changes) and the three cells in front of its
     * face touch none of {@link #story}. The round gate's recess also stays inside the wall: where its dark lining
     * would go, at most 12 % was open before, and no room or corridor behind it (at most 50 cells to stand on in the
     * open space it reaches: wall niches and the hollow between the modules have few; the landing the arrival hall's
     * pair once walled in, with the return gate, had 300). The rectangular gate stands in a passage
     * instead ({@link #passage}).
     */
    static boolean clear(LabyrinthLayout.Sampler s, Set<Long> story, Gate g) {
        java.util.Map<Long, Edit> set = setting(s, g);
        int lining = 0, open = 0;
        List<Long> openLining = new ArrayList<>();
        for (var e : set.entrySet()) {
            long p = e.getKey();
            if (story.contains(p)) return false;
            if (g.disc() && e.getValue() == Edit.LINING) {
                lining++;
                int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
                if (open(s, x, y, z)) { open++; openLining.add(p); }
            }
        }
        if (open > lining * 0.12) return false;
        // what the lining would shut must not be a room or a corridor: in the open space it reaches behind the wall (the
        // first 3000 cells: wall niches, the hollow between the modules), at most 50 cells one could stand on (the
        // landing behind the arrival hall's pair had 300)
        Set<Long> seen = new HashSet<>(set.keySet());
        java.util.ArrayDeque<Long> todo = new java.util.ArrayDeque<>();
        for (long p : openLining) for (Direction d : Direction.values()) todo.add(BlockPos.offset(p, d));
        int reached = 0, standing = 0;
        while (!todo.isEmpty() && reached < 3000) {
            long p = todo.poll();
            if (!seen.add(p)) continue;
            int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
            if (!open(s, x, y, z)) continue;
            if (-((x - g.x()) * g.facing().getStepX() + (z - g.z()) * g.facing().getStepZ()) < 1) continue;   // behind the wall's face only
            reached++;
            if (!open(s, x, y - 1, z) && open(s, x, y + 1, z) && ++standing > 50) return false;   // a floor one stands on
            for (Direction d : Direction.values()) todo.add(BlockPos.offset(p, d));
        }
        int fx = g.facing().getStepX(), fz = g.facing().getStepZ();
        Direction side = g.facing().getClockWise();
        for (int[] c : face(g))
            for (int d = 1; d <= 3; d++)
                for (int a = -1; a <= 1; a++)
                    if (story.contains(BlockPos.asLong(c[0] + fx * d + side.getStepX() * a, c[1], c[2] + fz * d + side.getStepZ() * a))) return false;
        return true;
    }

    /** A gate that fits: its face open, nothing taken, the story left alone, and a wall (round) or a passage (rectangular) behind. */
    private static boolean ok(LabyrinthLayout.Sampler s, Set<Long> taken, Set<Long> story, Gate g, double blockedShare) {
        return (g.disc() ? backing(s, g) >= 0.8 : passage(s, g) > 0) && fits(s, taken, g, blockedShare) && clear(s, story, g);
    }

    private static boolean open(LabyrinthLayout.Sampler s, int x, int y, int z) {
        LabyrinthLayout.Mat m = s.at(x, y, z);
        return m == null || m.passable();
    }

    /** The cell a across, b up, k behind the face (k < 0: in front). */
    static int[] cell(Gate g, int a, int b, int k) {
        Direction side = g.facing().getClockWise();
        return new int[]{g.x() + side.getStepX() * a - g.facing().getStepX() * k, g.y() + b, g.z() + side.getStepZ() * a - g.facing().getStepZ() * k};
    }

    /** Whether the way behind face cell (a, b) is already open, through the wall and on (k 1 .. PASSAGE + 2). */
    static boolean through(LabyrinthLayout.Sampler s, Gate g, int a, int b) {
        for (int k = 1; k <= PASSAGE + 2; k++) {
            int[] c = cell(g, a, b, k);
            if (!open(s, c[0], c[1], c[2])) return false;
        }
        return true;
    }

    /**
     * How good a passage the rectangular gate stands in (0: none). SR2's gate shuts a way through (the user:
     * 「照 SR2 放在真正的通道上」): an opening the labyrinth already has (a corridor's mouth, a doorway), so the gate
     * makes no new way. At least two of the face's columns the open gate leaves clear at the foot
     * ({@link LabyrinthWaterGateBlockEntity#clearAt}) lead on, over a floor, at least 20 of its cells lead on, and
     * the rest of the face has the wall behind it, as do 80 % of the cells beside it and over it (the opening is one in
     * a wall, and the gate's: not a stretch of open floor).
     */
    static int passage(LabyrinthLayout.Sampler s, Gate g) {
        int walk = 0, thru = 0, rest = 0, backed = 0;
        for (int a = -GATE_HALF; a <= GATE_HALF; a++) {
            if (LabyrinthWaterGateBlockEntity.clearAt(g.flip(), a, 0, LabyrinthWaterGateBlockEntity.STEPS) && LabyrinthWaterGateBlockEntity.clearAt(g.flip(), a, 1, LabyrinthWaterGateBlockEntity.STEPS)
                    && through(s, g, a, 0) && through(s, g, a, 1)) {
                int[] f = cell(g, a, -1, PASSAGE + 1);
                if (!open(s, f[0], f[1], f[2])) walk++;
            }
            for (int b = 0; b < GATE_H; b++) {
                if (through(s, g, a, b)) { thru++; continue; }
                rest++;
                int[] c1 = cell(g, a, b, 1), c2 = cell(g, a, b, 2);
                if (!open(s, c1[0], c1[1], c1[2]) || !open(s, c2[0], c2[1], c2[2])) backed++;
            }
        }
        // and the wall goes on round it: beside the face and over it, the wall is there behind (the gate shuts an
        // opening in a wall, not a stretch of open floor)
        int ring = 0, ringWall = 0;
        for (int b = 0; b <= GATE_H + 1; b++)
            for (int a : new int[]{-GATE_HALF - 1, GATE_HALF + 1, -GATE_HALF - 2, GATE_HALF + 2}) {
                ring++;
                int[] c = cell(g, a, b, 1);
                if (!open(s, c[0], c[1], c[2])) ringWall++;
            }
        for (int a = -GATE_HALF; a <= GATE_HALF; a++)
            for (int b = GATE_H; b <= GATE_H + 1; b++) {
                ring++;
                int[] c = cell(g, a, b, 1);
                if (!open(s, c[0], c[1], c[2])) ringWall++;
            }
        if (walk < 2 || thru < 20 || backed < rest * 0.85 || ringWall < ring * 0.8) return 0;
        return walk * 10 + thru;
    }

    /**
     * The Waterworks arrival hall (LabyrinthLayout.waterHall): SR2's pair stand side by side, centres 13 apart, each in
     * a passage. Not in the landing's round-headed doorway (the arrival's way in: the pair once covered it and shut the
     * landing and the return gate off); the pair nearest the arrival that leaves the story alone, or one gate when the
     * hall has no two passages side by side. The faces may run into the rock under the ceiling and the dressing at the
     * foot a little (12 %).
     */
    private static void entryHall(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Set<Long> taken, Set<Long> story, List<Gate> out) {
        LabyrinthLayout.Module m = null;
        for (LabyrinthLayout.Module mm : layout.modules()) if (mm.name().equals("water_entry_cave")) m = mm;
        if (m == null) return;
        int[] e = LabyrinthLayout.WATER_ENTRY;
        Gate[] best = null;
        Gate one = null;
        double bestScore = -1e9, oneScore = -1e9;
        for (int x = m.x0() + 1; x < m.x1(); x++)
            for (int z = m.z0() + 1; z < m.z1(); z++)
                for (int y = m.y0() + 1; y < m.y1() - 4; y++) {
                    if (s.at(x, y, z) != null || s.at(x, y - 1, z) == null) continue;
                    for (Direction f : Direction.Plane.HORIZONTAL) {
                        Gate g1 = new Gate(x, y, z, f, false, false);
                        if (!ok(s, taken, story, g1, 0.12)) continue;
                        double score = passage(s, g1) * 0.2 - Math.hypot(x - e[0], z - e[2]) * 0.3 - Math.abs(y - e[1]) * 0.5;
                        if (score > oneScore) { oneScore = score; one = g1; }
                        Direction side = f.getClockWise();
                        Gate g2 = new Gate(x + side.getStepX() * 13, y, z + side.getStepZ() * 13, f, false, false);
                        if (score > bestScore && ok(s, taken, story, g2, 0.12)) { bestScore = score; best = new Gate[]{g1, g2}; }
                    }
                }
        if (best != null) for (Gate g : best) claim(taken, g, out);
        else if (one != null) claim(taken, one, out);
    }

    /** The best wall in the first of {@code modules} that has room, for one gate. */
    private static void find(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Set<Long> taken, Set<Long> story, List<Gate> out,
                             String[] modules, boolean disc, boolean flip, double blockedShare) {
        for (String name : modules) {
            LabyrinthLayout.Module m = null;
            for (LabyrinthLayout.Module mm : layout.modules()) if (mm.name().equals(name)) m = mm;
            if (m == null) continue;
            Gate best = null;
            double bestScore = -1e9;
            for (int x = m.x0() + 1; x < m.x1(); x++)
                for (int z = m.z0() + 1; z < m.z1(); z++)
                    for (int y = m.y0() + 1; y < m.y1() - 4; y++) {
                        // standing cells: air over something solid
                        if (s.at(x, y, z) != null || s.at(x, y - 1, z) == null) continue;
                        for (Direction f : Direction.Plane.HORIZONTAL) {
                            Gate g = new Gate(x, disc ? y + DISC_HALF : y, z, f, disc, flip);
                            double back = disc ? backing(s, g) * 100 : passage(s, g);
                            if (back < (disc ? (blockedShare > 0.1 ? 75 : 80) : 1) || !fits(s, taken, g, blockedShare)) continue;   // the round one's fallback: a little less wall behind
                            double score = back - Math.hypot(x - m.cx(), z - m.cz()) * 0.3 - (y - m.y0()) * 0.2;
                            if (score > bestScore && (!disc || !piped(g)) && clear(s, story, g)) { bestScore = score; best = g; }
                        }
                    }
            if (best != null) { claim(taken, best, out); return; }
        }
    }

    /** The face's cells: {a across, b up} offsets in the gate's plane, as {x, y, z} from its anchor. */
    static List<int[]> face(Gate g) {
        List<int[]> c = new ArrayList<>();
        Direction side = g.facing().getClockWise();
        int half = g.disc() ? DISC_HALF : GATE_HALF;
        int b0 = g.disc() ? -DISC_HALF : 0, b1 = g.disc() ? DISC_HALF : GATE_H - 1;
        for (int a = -half; a <= half; a++)
            for (int b = b0; b <= b1; b++) c.add(new int[]{g.x() + side.getStepX() * a, g.y() + b, g.z() + side.getStepZ() * a});
        return c;
    }

    /** The share of the face with a solid block one or two behind it. */
    static double backing(LabyrinthLayout.Sampler s, Gate g) {
        int n = 0, solid = 0, bx = -g.facing().getStepX(), bz = -g.facing().getStepZ();
        for (int[] c : face(g)) {
            n++;
            if (s.at(c[0] + bx, c[1], c[2] + bz) != null || s.at(c[0] + 2 * bx, c[1], c[2] + 2 * bz) != null) solid++;
        }
        return solid / (double) n;
    }

    /**
     * Whether the face and the three cells in front of it are open (at most {@code blockedShare} of the face and the cell
     * right in front not air, and nothing standing out of the wall further in front: a ledge two or three out would hide
     * the gate) and none of it is taken.
     */
    static boolean fits(LabyrinthLayout.Sampler s, Set<Long> taken, Gate g, double blockedShare) {
        List<int[]> f = face(g);
        int blocked = 0, far = 0, fx = g.facing().getStepX(), fz = g.facing().getStepZ();
        for (int[] c : f) {
            if (taken.contains(BlockPos.asLong(c[0], c[1], c[2])) || taken.contains(BlockPos.asLong(c[0] + fx, c[1], c[2] + fz))) return false;
            if (s.at(c[0], c[1], c[2]) != null) blocked++;
            if (s.at(c[0] + fx, c[1], c[2] + fz) != null) blocked++;
            if (s.at(c[0] + 2 * fx, c[1], c[2] + 2 * fz) != null || s.at(c[0] + 3 * fx, c[1], c[2] + 3 * fz) != null) far++;
        }
        if (s.at(g.x(), g.y(), g.z()) != null) return false;
        return blocked <= f.size() * 2 * blockedShare && far <= f.size() * blockedShare;
    }

    private static void claim(Set<Long> taken, Gate g, List<Gate> out) {
        int fx = g.facing().getStepX(), fz = g.facing().getStepZ();
        Direction side = g.facing().getClockWise();
        for (int[] c : face(g))
            for (int d = g.disc() ? 0 : -PASSAGE - 2; d <= 2; d++)   // and the passage behind a rectangular one: no second gate shuts it
                for (int a = -1; a <= 1; a++)   // a block of margin round it, so two gates never touch
                    taken.add(BlockPos.asLong(c[0] + fx * d + side.getStepX() * a, c[1], c[2] + fz * d + side.getStepZ() * a));
        out.add(g);
    }

    /** What a gate's setting puts in one cell (the doorway round it; see {@link #setting}). */
    public enum Edit { WALL, AIR, LINING, FRAME }   // in rising priority where two gates' settings meet

    private static volatile java.util.Map<Long, java.util.Map<Long, Edit>> settings;

    private static long chunkKey(int cx, int cz) { return ((long) cx << 32) | (cz & 0xFFFFFFFFL); }

    /** Every gate's setting, by chunk (chunkKey) then by cell (BlockPos.asLong). */
    static java.util.Map<Long, java.util.Map<Long, Edit>> settings() {
        java.util.Map<Long, java.util.Map<Long, Edit>> m = settings;
        if (m == null) synchronized (LabyrinthWaterGatePlacer.class) {
            if (settings == null) {
                java.util.Map<Long, java.util.Map<Long, Edit>> all = new java.util.HashMap<>();
                LabyrinthLayout.Sampler smp = new LabyrinthLayout.Sampler(LabyrinthLayout.get());
                for (Gate g : gates())
                    setting(smp, g).forEach((pos, e) -> all.computeIfAbsent(
                            chunkKey(BlockPos.getX(pos) >> 4, BlockPos.getZ(pos) >> 4),
                            k -> new java.util.HashMap<>()).merge(pos, e, (x, y) -> x.ordinal() >= y.ordinal() ? x : y));   // the frame wins (two gates side by side share a post)
                settings = all;
            }
            m = settings;
        }
        return m;
    }

    /** How deep the passage behind a gate goes (its back wall is one further). The halls' walls are 2-3 thick. */
    static final int PASSAGE = 2;

    /**
     * A gate's doorway, so it sits in the wall instead of on it (the user: the building behind it has to go with it):
     * <ul>
     *   <li>the round gate: a recess {@link #PASSAGE} deep behind the face, lined with the labyrinth's dark brick (the
     *       halls' walls are thin: the lining keeps it shut), its stepped rim covered by the renderer's brass collar;</li>
     *   <li>the rectangular gate, in a passage ({@link #passage}): round the passage's mouth the doorway is dug out
     *       {@link #PASSAGE} deep to the face's size and lined, the passage left as it is; a brass frame in front of
     *       the wall (a post each side, a lintel three high), and over it and under the floor the wall made solid
     *       where it is not, for the pieces to go into as they part (their whole height, 17 blocks each way) out of sight;</li>
     *   <li>an invisible wall in the face itself, so the gate stops the player while it is shut (the rectangular one's
     *       block entity opens the cells its pieces leave as it parts).</li>
     * </ul>
     */
    static java.util.Map<Long, Edit> setting(LabyrinthLayout.Sampler s, Gate g) {
        java.util.Map<Long, Edit> out = new java.util.LinkedHashMap<>();
        Direction side = g.facing().getClockWise();
        int fx = g.facing().getStepX(), fz = g.facing().getStepZ();
        // the cell across a, up b, k behind the face
        java.util.function.BiFunction<int[], Integer, Long> at = (ab, k) -> BlockPos.asLong(
                g.x() + side.getStepX() * ab[0] - fx * k, g.y() + ab[1], g.z() + side.getStepZ() * ab[0] - fz * k);
        if (g.disc()) {
            double r0 = DISC_HALF - 0.5;                                   // the disc: 7.5 across from its centre
            for (int a = -DISC_HALF - 1; a <= DISC_HALF + 1; a++)
                for (int b = -DISC_HALF - 1; b <= DISC_HALF + 1; b++) {
                    double r = Math.hypot(a, b);
                    int[] ab = {a, b};
                    if (r <= r0) {
                        for (int k = 1; k <= PASSAGE; k++) out.put(at.apply(ab, k), Edit.AIR);
                        out.put(at.apply(ab, PASSAGE + 1), Edit.LINING);
                        if (a != 0 || b != 0) out.put(at.apply(ab, 0), Edit.WALL);
                    } else if (r <= r0 + 0.95) {                // every such cell's far corner stays inside the collar's 9.1
                        // the hole's stepped edge: left open (barrier) and covered by the renderer's round brass collar
                        // (r 7.0..9.1, sixteen angled bars), with dark lining behind it
                        out.put(at.apply(ab, 0), Edit.WALL);
                        for (int k = 1; k <= PASSAGE + 1; k++) out.put(at.apply(ab, k), Edit.LINING);
                    }
                }
            return out;
        }
        // the rectangular gate, in a passage: the doorway round the passage's mouth dug out to the face's size and lined
        // (the passage itself left as it is, so no new way is made), a brass frame, and the wall the pieces go into
        // as they part (up TRAVEL 17 over the face, down as deep under the floor) made solid so they are hidden
        int top = GATE_H - 1;                                              // face rows 0..16
        for (int a = -GATE_HALF - 1; a <= GATE_HALF + 1; a++)
            for (int b = -1; b <= top + 1; b++) {
                int[] ab = {a, b};
                boolean edge = Math.abs(a) == GATE_HALF + 1 || b == -1 || b == top + 1;
                boolean thru = !edge && through(s, g, a, b);
                if (thru) {
                    if (a != 0 || b != 0) out.put(at.apply(ab, 0), Edit.WALL);
                    continue;
                }
                for (int k = 1; k <= PASSAGE; k++) out.put(at.apply(ab, k), edge ? Edit.LINING : Edit.AIR);
                out.put(at.apply(ab, PASSAGE + 1), Edit.LINING);
                if (!edge && (a != 0 || b != 0)) out.put(at.apply(ab, 0), Edit.WALL);
            }
        for (int b = 0; b <= top + 3; b++)
            for (int a : new int[]{-GATE_HALF - 1, GATE_HALF + 1}) out.put(at.apply(new int[]{a, b}, 0), Edit.FRAME);
        for (int a = -GATE_HALF; a <= GATE_HALF; a++) {
            for (int b = top + 1; b <= top + 3; b++) out.put(at.apply(new int[]{a, b}, 0), Edit.FRAME);
            for (int b = top + 4; b <= top + 3 + (int) LabyrinthWaterGateBlockEntity.TRAVEL; b++) {
                int[] c = cell(g, a, b, 0);
                if (open(s, c[0], c[1], c[2])) out.put(at.apply(new int[]{a, b}, 0), Edit.LINING);
            }
            for (int b = -(int) LabyrinthWaterGateBlockEntity.TRAVEL; b <= -1; b++) {
                int[] c = cell(g, a, b, 0);
                if (open(s, c[0], c[1], c[2])) out.put(at.apply(new int[]{a, b}, 0), Edit.LINING);
            }
        }
        return out;
    }

    /**
     * Sets this chunk's gate anchors (with the DUMMY block entity entry a proto chunk needs to make the entity) and their
     * doorways' cells in this chunk.
     */
    public static void place(ChunkAccess chunk, int bx, int bz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        java.util.Map<Long, Edit> here = settings().get(chunkKey(bx >> 4, bz >> 4));
        if (here != null) {
            BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            BlockState frame = McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState();
            BlockState wall = net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
            BlockState lining = LabyrinthChunkGenerator.state(LabyrinthLayout.Mat.DARK);
            here.forEach((p, e) -> chunk.setBlockState(pos.set(BlockPos.getX(p), BlockPos.getY(p), BlockPos.getZ(p)),
                    e == Edit.AIR ? air : e == Edit.FRAME ? frame : e == Edit.LINING ? lining : wall));
        }
        for (Gate g : gates()) {
            if (g.x() - bx < 0 || g.x() - bx > 15 || g.z() - bz < 0 || g.z() - bz > 15) continue;
            BlockState st = (g.disc() ? McSlimeBlocks.LABYRINTH_WATER_DISC : McSlimeBlocks.LABYRINTH_WATER_GATE).get().defaultBlockState()
                    .setValue(LabyrinthWaterGateBlock.FACING, g.facing()).setValue(LabyrinthWaterGateBlock.FLIP, g.flip());
            chunk.setBlockState(pos.set(g.x(), g.y(), g.z()), st);
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", g.x()); tag.putInt("y", g.y()); tag.putInt("z", g.z());
            tag.putString("id", "DUMMY");
            chunk.setBlockEntityNbt(tag);
        }
    }
}
