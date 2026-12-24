package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The spots of the last battle, and the test ground they stand on. */
class CoreFightPlacesTest {
    private static final CoreFightPlaces P = CoreFightPlaces.HALL;
    private static final Arena HERE = new Arena(BlockPos.ZERO, Rotation.NONE, true);

    /** What stands in the hall for each spot; two in one place would be a mistake in the file. */
    private static Map<BlockPos, String> taken() {
        Map<BlockPos, String> out = new LinkedHashMap<>();
        for (BlockPos g : P.growths()) for (BlockPos p : block(g, 1)) assertNull(out.put(p, "growth"), "twice: " + p);
        for (BlockPos p : CoreFightGround.machines(HERE, P).keySet()) assertNull(out.put(p, "machine"), "twice: " + p);
        for (BlockPos p : BlockPos.betweenClosed(P.exitFrom(), P.exitTo())) assertNull(out.put(p.immutable(), "exit"), "twice: " + p);
        return out;
    }

    /** 3 x 3 blocks round this one, and so many up. */
    private static List<BlockPos> block(BlockPos middle, int up) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, up, 1))) out.add(p.immutable());
        return out;
    }

    @Test
    void asManyAsSr2Has() {
        assertEquals(13, P.growths().size());
        assertEquals(8, P.waterStands().size());
        assertEquals(2, P.intakes().size());
        assertTrue(P.growths().size() >= CoreFightRules.GROWTHS_AT_ONCE);
        for (BlockPos p : taken().keySet()) assertTrue(HERE.holds(P.hall(), net.minecraft.world.phys.Vec3.atCenterOf(p)), p + " is outside the hall");
        for (BlockPos g : P.growths()) assertTrue(Math.hypot(g.getX(), g.getZ()) > P.barrier().radius(), g + " is inside the barrier");
    }

    /** Every spot stands on the ground's floor, in free air, and can be walked to. */
    @Test
    void everySpotIsOnTheTestGround() {
        Set<BlockPos> solid = new HashSet<>(CoreFightGround.floors().keySet());
        List<String> bad = new ArrayList<>();
        Map<BlockPos, List<BlockPos>> goals = new LinkedHashMap<>();
        for (BlockPos g : P.growths()) goals.put(g, block(g, 0));
        for (BlockPos g : P.waterStands()) goals.put(g, block(g, 0));
        for (var i : P.intakes()) goals.put(i.at(), CoreFightGround.intake(HERE, i, false, null, 0).keySet().stream().filter(p -> p.getY() == i.at().getY()).toList());
        taken().keySet().forEach(p -> { if (solid.contains(p)) bad.add(p + " is in a wall"); });
        goals.forEach((g, all) -> all.forEach(p -> { if (!solid.contains(p.below())) bad.add(g + " has no floor at " + p); }));

        solid.addAll(CoreFightGround.machines(HERE, P).keySet());
        BlockPos from = new BlockPos(20, 2, 1);
        Set<BlockPos> been = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> next = new ArrayDeque<>(been);
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (solid.contains(q) && !solid.contains(p.above(2))) q = q.above();
                if (solid.contains(q) || solid.contains(q.above())) continue;
                while (q.getY() > 0 && !solid.contains(q.below())) q = q.below();
                if (q.getY() > 0 && been.add(q)) next.add(q);
            }
        }
        goals.forEach((g, all) -> { if (all.stream().noneMatch(p -> Direction.Plane.HORIZONTAL.stream().anyMatch(d -> been.contains(p.relative(d))))) bad.add(g + " cannot be reached"); });
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void aTurnedHallTurnsItsSpots() {
        Arena turned = new Arena(new BlockPos(100, 60, -200), Rotation.COUNTERCLOCKWISE_90, false);
        assertEquals(new BlockPos(100, 62, -228), turned.at(new BlockPos(28, 2, 0)), "the way in is north");
        assertEquals(Direction.NORTH, turned.facing(Direction.EAST));
        var cells = CoreFightGround.machines(turned, P).keySet();
        CoreFightGround.machines(HERE, P).keySet().forEach(p -> assertTrue(cells.contains(turned.at(p)), p + " is not turned with the hall"));
    }
}
