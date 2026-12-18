package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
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
 *       by side, 22 m apart in SR2 = 13 blocks: here on the arrival hall's south end wall), the Hub (here the
 *       Waterworks hub hall) and Main_B (one upright and one upside down: our Waterworks has no hall like it with room,
 *       so the hub hall's gate gets an upside-down one beside it). Which of our halls stands for SR2's is our reading.</li>
 *   <li>Our round gate (not in SR2): one on a wall of the Waterworks hub hall, the Waterworks' main hall.</li>
 * </ul>
 * Each stands in a wall's front layer that is open over its whole face, with the wall within two blocks behind it,
 * clear of every other gate, the pipe fittings, the valves and the forage.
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
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        Set<Long> taken = new HashSet<>();
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) taken.add(BlockPos.asLong(f.x(), f.y(), f.z()));
        for (LabyrinthValvePlacer.Valve v : LabyrinthValvePlacer.valves())
            for (int d = -1; d <= 1; d++) for (int e = -1; e <= 1; e++) for (int h = -1; h <= 1; h++)
                taken.add(BlockPos.asLong(v.x() + d, v.y() + h, v.z() + e));
        for (LabyrinthForage.Spot sp : LabyrinthForage.get())
            for (int d = -sp.kind().r - 1; d <= sp.kind().r + 1; d++) for (int e = -sp.kind().r - 1; e <= sp.kind().r + 1; e++)
                for (int h = -1; h <= 8; h++) taken.add(BlockPos.asLong(sp.x() + d, sp.y() + h, sp.z() + e));
        List<Gate> out = new ArrayList<>();
        entryHall(s, taken, out);
        find(layout, s, taken, out, new String[]{"water_hub"}, true, false);
        // the hub hall's upright gate is SR2's Hub one, and with an upside-down one beside it SR2's Main_B pair: our
        // Waterworks has no hall like Main_B with room (the gatehouse and the junction are 9-13 wide, with pillars)
        find(layout, s, taken, out, new String[]{"water_hub"}, false, false);
        find(layout, s, taken, out, new String[]{"water_hub", "corridor_6_waterworks"}, false, true);
        return out;
    }

    /**
     * The Waterworks arrival hall (LabyrinthLayout.waterHall, frame (-140, 450) north, floor = arrival - 1): SR2's pair
     * stand side by side, centres 13 apart, on its south end wall (frame u 6, z 444), looking north down the hall. Its
     * west wall has the aqua glass geyser in the way of a pair. The pair nearest the hall's middle (x -140) that fits:
     * the faces may run into the rock under the ceiling and the coral at the foot a little (12 %).
     */
    private static void entryHall(LabyrinthLayout.Sampler s, Set<Long> taken, List<Gate> out) {
        int[] e = LabyrinthLayout.WATER_ENTRY;
        Gate[] best = null;
        double bestOff = 1e9;
        for (int z = e[2] - 8; z <= e[2] - 5; z++)
            for (int y = e[1] - 1; y <= e[1] + 1; y++)
                for (int a = e[0] - 15; a + 13 <= e[0] + 15; a++) {
                    Gate g1 = new Gate(a, y, z, Direction.NORTH, false, false), g2 = new Gate(a + 13, y, z, Direction.NORTH, false, false);
                    double off = Math.abs(a + 6.5 - e[0]) + (y - e[1] + 1) * 0.5;
                    if (off >= bestOff || backing(s, g1) < 0.8 || backing(s, g2) < 0.8
                            || !fits(s, taken, g1, 0.12) || !fits(s, taken, g2, 0.12)) continue;
                    best = new Gate[]{g1, g2};
                    bestOff = off;
                }
        if (best != null) for (Gate g : best) claim(taken, g, out);
    }

    /** The best wall in the first of {@code modules} that has room, for one gate. */
    private static void find(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Set<Long> taken, List<Gate> out,
                             String[] modules, boolean disc, boolean flip) {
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
                            double back = backing(s, g);
                            if (back < 0.8 || !fits(s, taken, g, 0.06)) continue;
                            double score = back * 100 - Math.hypot(x - m.cx(), z - m.cz()) * 0.3 - (y - m.y0()) * 0.2;
                            if (score > bestScore) { bestScore = score; best = g; }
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
            for (int d = 0; d <= 2; d++)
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
     *   <li>a dark passage {@link #PASSAGE} deep behind the face, cut into the wall and seen through the glass; its
     *       back, sides, floor and roof lined with the labyrinth's dark brick (the halls' walls are thin, with rooms or
     *       open air behind: the lining keeps it shut);</li>
     *   <li>a brass frame in front of the wall: a post each side and a lintel three high over the face, which the upper
     *       piece rises into (SR2's gate has a recess the lower piece sinks into: here a slot one deep in the floor along
     *       its foot); the round gate gets a brass ring instead;</li>
     *   <li>an invisible wall in the face itself, so the gate stops the player like a shut gate.</li>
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
        int top = GATE_H - 1;                                              // face rows 0..16
        for (int a = -GATE_HALF - 1; a <= GATE_HALF + 1; a++)
            for (int b = -1; b <= top + 1; b++) {
                int[] ab = {a, b};
                boolean edge = Math.abs(a) == GATE_HALF + 1 || b == -1 || b == top + 1;
                for (int k = 1; k <= PASSAGE; k++) out.put(at.apply(ab, k), edge ? Edit.LINING : Edit.AIR);
                out.put(at.apply(ab, PASSAGE + 1), Edit.LINING);
                if (!edge && (a != 0 || b != 0)) out.put(at.apply(ab, 0), Edit.WALL);
            }
        for (int b = 0; b <= top + 3; b++)
            for (int a : new int[]{-GATE_HALF - 1, GATE_HALF + 1}) out.put(at.apply(new int[]{a, b}, 0), Edit.FRAME);
        for (int a = -GATE_HALF; a <= GATE_HALF; a++) {
            for (int b = top + 1; b <= top + 3; b++) out.put(at.apply(new int[]{a, b}, 0), Edit.FRAME);
            out.put(at.apply(new int[]{a, -1}, 0), Edit.AIR);              // the slot in the floor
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
