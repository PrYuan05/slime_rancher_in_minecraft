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

    private static Map<BlockPos, String> file(String name) throws java.io.IOException {
        var root = java.nio.file.Path.of("").toAbsolutePath();
        while (root != null && !java.nio.file.Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        net.minecraft.nbt.CompoundTag tag;
        try (var in = java.nio.file.Files.newInputStream(root.resolve("src/main/resources/data/mcslime/structure/sr2_bld/" + name + ".nbt"))) {
            tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        }
        var palette = tag.getListOrEmpty("palette");
        List<String> names = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            var is = palette.getCompoundOrEmpty(i).getCompoundOrEmpty("Properties");
            names.add(palette.getCompoundOrEmpty(i).getStringOr("Name", "") + new java.util.TreeMap<>(is.keySet().stream().collect(java.util.stream.Collectors.toMap(k -> k, k -> is.getStringOr(k, "")))));
        }
        Map<BlockPos, String> out = new LinkedHashMap<>();
        for (var b : tag.getListOrEmpty("blocks")) {
            var c = (net.minecraft.nbt.CompoundTag) b;
            var at = c.getListOrEmpty("pos");
            out.put(new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), names.get(c.getIntOr("state", 0)));
        }
        return out;
    }

    private static String said(net.minecraft.world.level.block.state.BlockState st) {
        Map<String, String> is = new java.util.TreeMap<>();
        st.getValues().forEach(v -> is.put(v.property().getName(), v.valueName()));
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString() + is;
    }

    /** The hall that is built has its machines where the battle looks for them, and room, with ground under it, for all that the battle brings; also once it is purified. */
    @Test
    void theHallIsBuiltForIt() throws java.io.IOException {
        Map<BlockPos, String> hall = file("core_hall"), after = file("core_hall_after"), core = file("core_hall_core");
        BlockPos heart = core.entrySet().stream().filter(e -> e.getValue().startsWith("mcslime:prisma_core{")).findFirst().orElseThrow().getKey();
        assertTrue(core.get(heart).contains("facing=south"), core.get(heart));
        Arena here = CoreFightHall.of(heart, Direction.SOUTH);
        List<String> bad = new ArrayList<>();
        CoreFightGround.machines(here, P).forEach((p, st) -> { if (!said(st).equals(hall.get(p))) bad.add("at " + p + " stands " + hall.get(p) + ", not " + said(st)); });
        Map<BlockPos, String> free = new LinkedHashMap<>();
        for (BlockPos g : P.growths()) for (BlockPos p : block(g, 1)) free.put(here.at(p), "growth " + g);
        for (BlockPos p : BlockPos.betweenClosed(P.exitFrom(), P.exitTo())) free.put(here.at(p), "the way out");
        for (var i : P.intakes()) for (int up = 0; up < 2; up++) for (int out = 1; out < 4; out++) free.put(here.at(i.at().relative(i.facing(), out).above(up)), "before intake " + i.at());
        free.put(here.at(CoreFightHall.GIGI), "Gigi");
        free.forEach((p, what) -> { if (hall.containsKey(p) || core.containsKey(p) || after.containsKey(p)) bad.add(what + " at " + p + ": " + hall.get(p) + ", " + core.get(p) + ", " + after.get(p)); });
        for (BlockPos g : P.growths()) for (BlockPos p : block(g.below(), 0)) if (!hall.containsKey(here.at(p))) bad.add(g + " has no floor at " + p);
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** Who stands in the way out or behind it when it shuts is put inside; nobody else is moved. */
    @Test
    void nobodyIsShutOut() {
        for (Rotation r : Rotation.values()) {
            Arena a = new Arena(new BlockPos(100, 60, -200), r, false);
            var spot = new net.minecraft.world.phys.Vec3(30.3, 2, -1.2);
            assertTrue(a.inHall(a.inWorld(spot)).distanceTo(spot) < 1e-9, r + ": there and back");
            assertEquals(net.minecraft.world.phys.Vec3.atBottomCenterOf(a.at(new BlockPos(28, 2, 3))), a.inWorld(new net.minecraft.world.phys.Vec3(28, 2, 3)), r + ": the middle of a block");
        }
        double edge = P.exitFrom().getX() - 0.5 - 0.3;
        for (double x : new double[] {edge + 0.1, 28, 31}) {
            var in = P.insideTheExit(new net.minecraft.world.phys.Vec3(x, 2, 1));
            assertTrue(in != null && in.x < edge && in.y == 2 && in.z == 1, x + " goes to " + in);
        }
        for (double[] p : new double[][] {{edge, 2, 1}, {20, 2, 1}, {29, 12, 1}, {29, 2, 8}, {-28, 2, 0}})
            assertNull(P.insideTheExit(new net.minecraft.world.phys.Vec3(p[0], p[1], p[2])), java.util.Arrays.toString(p));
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
