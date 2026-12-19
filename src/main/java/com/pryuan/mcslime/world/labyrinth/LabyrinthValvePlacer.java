package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.block.LabyrinthPipeValveBlock;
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
 * Where the Grey Labyrinth's handwheel valves go (SR2 labyPipeDecoValve_01; {@link LabyrinthPipeValveBlock}), worked out
 * from the finished layout the first time they are asked for, the way the pipe fittings are. The labyrinth's own pieces
 * do not know them; the chunk generator sets them with {@link #place}.
 * <ul>
 *   <li>Waterworks arrival hall: three on the side of the pipe across the hall that faces the portal, each on the
 *       pipe's centre line between two of its rings (SR2 puts four on the Waterworks entrance's pipe wall).</li>
 *   <li>Lava Depths arrival cave: one on the east rock wall at head height, just north of the spout's brass frame.</li>
 * </ul>
 * Each keeps clear of the pipe fittings (LabyrinthLayout.pipeFittings: caps, grates, flanges) and the forage.
 */
public final class LabyrinthValvePlacer {
    /** A valve: its block, the way it points (out of its pipe or wall) and its half-block offset. */
    public record Valve(int x, int y, int z, Direction facing, LabyrinthPipeValveBlock.Offset offset) {}

    /** Blocks along the Waterworks pipe from its west end where the valves go: between its rings (every 8th, at 4). */
    private static final int[] WATER_ALONG = {8, 16, 24};
    /** How far a valve keeps from a pipe fitting's block and a forage spot's centre. */
    private static final int FITTING_CLEAR = 3, FORAGE_CLEAR = 4;

    private static volatile List<Valve> valves;

    private LabyrinthValvePlacer() {}

    public static List<Valve> valves() {
        List<Valve> v = valves;
        if (v == null) synchronized (LabyrinthValvePlacer.class) {
            if (valves == null) valves = Collections.unmodifiableList(build(LabyrinthLayout.get()));
            v = valves;
        }
        return v;
    }

    static List<Valve> build(LabyrinthLayout layout) {
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        Set<Long> taken = new HashSet<>();
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) taken.add(BlockPos.asLong(f.x(), f.y(), f.z()));
        List<Valve> out = new ArrayList<>();
        waterworks(layout, s, taken, out);
        lava(layout, s, taken, out);
        return out;
    }

    /** The Waterworks arrival hall's pipe across it: the one plain horizontal run inside the hall's module box. */
    private static void waterworks(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Set<Long> taken, List<Valve> out) {
        LabyrinthLayout.Module hall = module(layout, "water_entry_cave");
        if (hall == null) return;
        for (LabyrinthLayout.PipeRun p : layout.pipes()) {
            if (p.core() || p.axis() == 1 || !inside(hall, p.x(), p.z())) continue;
            // the side toward the portal: the pipe runs across the hall, so the portal is off one of its long sides
            int[] e = LabyrinthLayout.WATER_ENTRY;
            for (int i : WATER_ALONG) {
                if (i >= p.len() - 2 || p.ring(i)) continue;
                Direction face;
                int x, z;
                if (p.axis() == 0) {
                    x = p.x() + i;
                    boolean south = e[2] > p.z();
                    face = south ? Direction.SOUTH : Direction.NORTH;
                    z = south ? p.z() + 2 : p.z() - 1;
                } else {
                    z = p.z() + i;
                    boolean east = e[0] > p.x();
                    face = east ? Direction.EAST : Direction.WEST;
                    x = east ? p.x() + 2 : p.x() - 1;
                }
                // centred on the pipe's 2-tall side: the block at its lower row, half a block up
                add(s, taken, out, new Valve(x, p.y(), z, face, LabyrinthPipeValveBlock.Offset.Y));
            }
            return;
        }
    }

    /**
     * The Lava Depths arrival cave: the east wall a few blocks north of the spout, its centre at head height over the
     * cave floor in front of it (the floor rises and falls: measured there, not at the arrival point).
     */
    private static void lava(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Set<Long> taken, List<Valve> out) {
        int[] e = LabyrinthLayout.LAVA_ENTRY;
        int floor = e[1] - 1;
        // the cave's frame runs north (u = -z) from the arrival point, v = +x; the spout is at u 14-15 on the east wall
        for (int u = 21; u <= 27; u++)
            for (int probe = floor + 3; probe <= floor + 6; probe++) {
                int z = e[2] - u;
                for (int v = 1; v < 20; v++) {
                    int x = e[0] + v;
                    if (s.at(x, probe, z) == null) continue;
                    // the first rock going east: the valve stands a block out from it (a short pipe and a brass plate
                    // behind, in the model), two over the ground there
                    int g = probe;
                    while (g > floor - 4 && s.at(x - 2, g, z) == null) g--;
                    int y = g + 2;
                    if (s.at(x - 2, g, z) != null && s.at(x, y, z) != null
                            && add(s, taken, out, new Valve(x - 2, y, z, Direction.WEST, LabyrinthPipeValveBlock.Offset.NONE))) return;
                    break;
                }
            }
    }

    /** Adds the valve if its block and the ring of blocks round it in its plane are air with something solid behind it. */
    private static boolean add(LabyrinthLayout.Sampler s, Set<Long> taken, List<Valve> out, Valve v) {
        Direction f = v.facing();
        int ox = v.offset() == LabyrinthPipeValveBlock.Offset.X ? 1 : 0, oy = v.offset() == LabyrinthPipeValveBlock.Offset.Y ? 1 : 0,
                oz = v.offset() == LabyrinthPipeValveBlock.Offset.Z ? 1 : 0;
        // the drum's face (two blocks across, three with no offset) and the cell in front of it must be clear
        for (int a = -1; a <= 1; a++)
            for (int b = -1; b <= 1; b++)
                for (int d = 0; d <= 1; d++) {
                    int[] c = plane(f, a, b);
                    if (oy == 1 && c[1] < 0 || ox == 1 && c[0] < 0 || oz == 1 && c[2] < 0) continue;   // offset: one side only
                    int x = v.x() + c[0] + f.getStepX() * d, y = v.y() + c[1] + f.getStepY() * d, z = v.z() + c[2] + f.getStepZ() * d;
                    if (d == 0 && a == 0 && b == 0) {
                        if (s.at(x, y, z) != null) return false;
                        continue;
                    }
                    if (d == 0 && Math.abs(a) + Math.abs(b) > 1) continue;    // the drum is round: its corners may touch rock
                    if (s.at(x, y, z) != null && s.at(x, y, z) != LabyrinthLayout.Mat.WATER) return false;
                }
        if (v.offset() == LabyrinthPipeValveBlock.Offset.NONE
                && (s.at(v.x() - f.getStepX(), v.y() - f.getStepY(), v.z() - f.getStepZ()) != null
                    || s.at(v.x() - 2 * f.getStepX(), v.y() - 2 * f.getStepY(), v.z() - 2 * f.getStepZ()) == null))
            return false;   // a wall valve: its short pipe's cell open, its wall behind that (a pipe valve's pipe is drawn by the generator, not in the layout)
        for (int dx = -FITTING_CLEAR; dx <= FITTING_CLEAR; dx++)
            for (int dy = -FITTING_CLEAR; dy <= FITTING_CLEAR; dy++)
                for (int dz = -FITTING_CLEAR; dz <= FITTING_CLEAR; dz++)
                    if (taken.contains(BlockPos.asLong(v.x() + dx, v.y() + dy, v.z() + dz))) return false;
        for (LabyrinthForage.Spot sp : LabyrinthForage.get())
            if (Math.abs(sp.x() - v.x()) <= FORAGE_CLEAR + sp.kind().r && Math.abs(sp.z() - v.z()) <= FORAGE_CLEAR + sp.kind().r
                    && v.y() >= sp.y() - 2 && v.y() <= sp.y() + 9) return false;
        out.add(v);
        taken.add(BlockPos.asLong(v.x(), v.y(), v.z()));
        return true;
    }

    /** Offset {@code (a, b)} in the plane square to {@code f}, as {x, y, z}. */
    private static int[] plane(Direction f, int a, int b) {
        return switch (f.getAxis()) {
            case X -> new int[]{0, a, b};
            case Y -> new int[]{a, 0, b};
            case Z -> new int[]{a, b, 0};
        };
    }

    private static LabyrinthLayout.Module module(LabyrinthLayout layout, String name) {
        for (LabyrinthLayout.Module m : layout.modules()) if (m.name().equals(name)) return m;
        return null;
    }

    private static boolean inside(LabyrinthLayout.Module m, int x, int z) {
        return x >= m.x0() && x <= m.x1() && z >= m.z0() && z <= m.z1();
    }

    /** Sets this chunk's valves (with the DUMMY block entity entry a proto chunk needs to make the entity). */
    public static void place(ChunkAccess chunk, int bx, int bz) {
        BlockState base = McSlimeBlocks.LABYRINTH_PIPE_VALVE.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Valve v : valves()) {
            if (v.x() - bx < 0 || v.x() - bx > 15 || v.z() - bz < 0 || v.z() - bz > 15) continue;
            pos.set(v.x(), v.y(), v.z());
            chunk.setBlockState(pos, base.setValue(LabyrinthPipeValveBlock.FACING, v.facing()).setValue(LabyrinthPipeValveBlock.OFFSET, v.offset()));
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", v.x()); tag.putInt("y", v.y()); tag.putInt("z", v.z());
            tag.putString("id", "DUMMY");
            chunk.setBlockEntityNbt(tag);
        }
    }
}
