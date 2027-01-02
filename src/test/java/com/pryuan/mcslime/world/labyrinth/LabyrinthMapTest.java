package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The map of the rebuilt labyrinth: that its parts fit together where they stand. */
public class LabyrinthMapTest {
    private static LabyrinthMap map;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        map = LabyrinthMap.get();
    }

    private static final Map<Long, BlockState[]> CHUNKS = new HashMap<>();

    /** The block the generator lays there. */
    public static BlockState at(int x, int y, int z) {
        BlockState s = CHUNKS.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(x >> 4, z >> 4), k -> {
            BlockState[] out = new BlockState[256 * 256];
            LabyrinthMap.get().blocks(x >> 4, z >> 4, (bx, by, bz, state) -> out[(bx & 15) + 16 * ((bz & 15) + 16 * by)] = state);
            return out;
        })[(x & 15) + 16 * ((z & 15) + 16 * y)];
        return s == null ? Blocks.AIR.defaultBlockState() : s;
    }

    private static boolean free(int x, int y, int z) { return at(x, y, z).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(); }

    /** A spot deep in a zone, where its colours are all its own. */
    public static double[] deepIn(LabyrinthZone zone) {
        if (zone == LabyrinthZone.CORE) return new double[]{60.5, 120, -539.5};
        for (SpawnAnchor a : LabyrinthMap.get().anchors())
            if (a.zone() == zone && LabyrinthZones.weights(a.x() + 0.5, a.y() + 1.6, a.z() + 0.5)[zone.ordinal()] >= 0.9999F) return new double[]{a.x() + 0.5, a.y() + 1.6, a.z() + 0.5};
        throw new AssertionError("nowhere deep in " + zone);
    }

    @Test
    void aBuildingIsReadAsVanillaReadsIt() throws Exception {
        LabyrinthMap.Building b = map.buildings().stream().filter(x -> x.name().equals("terr_gold")).findFirst().orElseThrow();
        CompoundTag file;
        try (var in = LabyrinthMapTest.class.getResourceAsStream(LabyrinthBuilding.path(b.name()))) { file = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()); }
        LabyrinthBuilding read = LabyrinthBuilding.read(b.name(), 0, 0, 0);
        Map<BlockPos, BlockState> got = new HashMap<>();
        for (int cx = -1; cx < 20; cx++) for (int cz = -1; cz < 20; cz++) read.forEach(cx, cz, (x, y, z, s) -> got.put(new BlockPos(x, y, z), s));
        var blocks = file.getListOrEmpty("blocks");
        var palette = file.getListOrEmpty("palette");
        assertEquals(blocks.size(), got.size());
        int stone = 0;
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag one = blocks.getCompoundOrEmpty(i);
            var p = one.getListOrEmpty("pos");
            CompoundTag want = palette.getCompoundOrEmpty(one.getIntOr("state", -1));
            BlockState s = got.get(new BlockPos(p.getIntOr(0, -1), p.getIntOr(1, -1), p.getIntOr(2, -1)));
            assertEquals(want.getStringOr("Name", ""), BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), "block " + i);
            CompoundTag with = want.getCompoundOrEmpty("Properties");
            for (var v : s.getProperties()) if (with.contains(v.getName())) assertEquals(with.getStringOr(v.getName(), ""), name(s, v), "block " + i + ", " + s);
            if (!s.isAir()) stone++;
        }
        assertTrue(stone > 1000);
        int[] size = LabyrinthBuilding.size(b.name());
        for (int i = 0; i < 3; i++) assertEquals(file.getListOrEmpty("size").getIntOr(i, -1), size[i]);
    }

    private static <T extends Comparable<T>> String name(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> p) { return p.getName(s.getValue(p)); }

    /** A name no block has is laid as air, without a word: a hole in the building. */
    @Test
    void theBuildingsAreMadeOfBlocksThereAre() throws Exception {
        Map<String, Set<String>> unknown = new TreeMap<>();
        for (LabyrinthMap.Building b : map.buildings()) {
            CompoundTag file;
            try (var in = LabyrinthMapTest.class.getResourceAsStream(LabyrinthBuilding.path(b.name()))) {
                file = new CompoundTag();
                var visitor = new net.minecraft.nbt.visitors.CollectFields(new net.minecraft.nbt.visitors.FieldSelector(net.minecraft.nbt.ListTag.TYPE, "palette"));
                NbtIo.parseCompressed(in, visitor, NbtAccounter.unlimitedHeap());
                if (visitor.getResult() instanceof CompoundTag got) file = got;
            }
            var palette = file.getListOrEmpty("palette");
            assertFalse(palette.isEmpty(), b.name());
            for (int i = 0; i < palette.size(); i++) {
                String name = palette.getCompoundOrEmpty(i).getStringOr("Name", "");
                if (BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.Identifier.parse(name)).isEmpty()) unknown.computeIfAbsent(name, k -> new TreeSet<>()).add(b.name());
            }
        }
        assertTrue(unknown.isEmpty(), "no such blocks: " + unknown);
    }

    @Test
    void whoComesInStandsOnTheFloorOfTheirZone() {
        assertEquals(LabyrinthDimension.LAVA_ENTRY_POS, map.arrival("lava").at());
        assertEquals(LabyrinthDimension.WATER_ENTRY_POS, map.arrival("water").at());
        Map<String, LabyrinthZone> want = Map.of("lava", LabyrinthZone.LAVA, "water", LabyrinthZone.WATER, "sky", LabyrinthZone.SKY);
        want.forEach((way, zone) -> {
            LabyrinthMap.Arrival a = map.arrival(way);
            int x = a.at().getX(), y = a.at().getY(), z = a.at().getZ();
            assertEquals(zone, LabyrinthZones.at(x, y, z), way);
            assertFalse(free(x, y - 1, z), "no floor under the way in from " + way + ": " + at(x, y - 1, z));
            assertTrue(free(x, y, z) && free(x, y + 1, z), "the way in from " + way + " is walled up: " + at(x, y, z) + ", " + at(x, y + 1, z));
            int ahead = 0;   // and they do not look at a wall
            double dx = -Math.sin(Math.toRadians(a.yaw())), dz = Math.cos(Math.toRadians(a.yaw()));
            while (ahead < 12 && free((int) Math.floor(x + 0.5 + dx * ahead), y + 1, (int) Math.floor(z + 0.5 + dz * ahead))) ahead++;
            assertTrue(ahead >= 6, "who comes in from " + way + " looks at a wall " + ahead + " blocks away");
        });
    }

    @Test
    void everyZoneIsThereAndTheirColoursRunIntoOneAnother() {
        for (LabyrinthZone zone : LabyrinthZone.values()) {
            double[] p = deepIn(zone);
            assertEquals(1.0F, LabyrinthZones.weights(p[0], p[1], p[2])[zone.ordinal()], 1e-3F, zone.name());
            if (zone == LabyrinthZone.CORE) continue;
            float[] c = LabyrinthZones.fogRgbAt(p[0], p[1], p[2], 0), own = zone.fogRgbF();
            for (int k = 0; k < 3; k++) assertEquals(own[k], c[k], 0.01F, zone + " fog channel " + k);
        }
        double[] core = deepIn(LabyrinthZone.CORE);
        float[] a = LabyrinthZones.fogRgbAt(core[0], core[1], core[2], 0F), b = LabyrinthZones.fogRgbAt(core[0], core[1], core[2], 0.4F);
        assertTrue(Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) > 0.1F, "the core's colours drift");
        // along lines through the whole labyrinth, up and down too: the shares add up to one and never jump
        for (int line = 0; line < 400; line++) {
            java.util.Random r = new java.util.Random(line);
            double x = -650 + r.nextInt(1250), y = 40 + r.nextInt(180), z = -650 + r.nextInt(980);
            double dx = r.nextDouble() - 0.5, dy = (r.nextDouble() - 0.5) * 0.6, dz = r.nextDouble() - 0.5, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float[] before = null;
            for (int i = 0; i < 200; i++, x += dx / l / 2, y += dy / l / 2, z += dz / l / 2) {
                float[] w = LabyrinthZones.weights(x, y, z);
                float sum = 0;
                for (float v : w) sum += v;
                assertEquals(1.0F, sum, 1e-3F);
                if (before != null) for (int k = 0; k < w.length; k++) assertTrue(Math.abs(w[k] - before[k]) < 0.16F, "the share of " + LabyrinthZone.values()[k] + " jumps from " + before[k] + " to " + w[k] + " at " + x + ", " + y + ", " + z);
                before = w;
            }
        }
        assertEquals(LabyrinthZone.SKY, LabyrinthZones.at(5000, 80, -5000));
        assertEquals(1.0F, LabyrinthZones.weights(5000, 80, -5000)[LabyrinthZone.SKY.ordinal()], 0F);
    }

    @Test
    void slimesComeUpWhereTheyCanStand() {
        assertTrue(map.anchors().size() > 600, "spots: " + map.anchors().size());
        Set<LabyrinthZone> zones = EnumSet.noneOf(LabyrinthZone.class);
        List<String> wrong = new ArrayList<>();
        for (SpawnAnchor a : map.anchors()) {
            zones.add(a.zone());
            if (!free(a.x(), a.y(), a.z()) || !free(a.x(), a.y() + 1, a.z()) || free(a.x(), a.y() - 1, a.z())) wrong.add(a.room() + " " + a.x() + ", " + a.y() + ", " + a.z());
        }
        assertTrue(wrong.isEmpty(), wrong.size() + " spots in the air or in a wall: " + wrong);
        assertTrue(zones.containsAll(EnumSet.of(LabyrinthZone.SKY, LabyrinthZone.LAVA, LabyrinthZone.WATER, LabyrinthZone.DREAM, LabyrinthZone.TERRARIUM)), "slimes in " + zones);
    }

    /** Every gate a statue, an orb or a sundial belongs to has its door, and all its statues. */
    @Test
    void everyGateHasItsDoorAndItsKeys() {
        Map<String, Set<String>> keys = new TreeMap<>(), parts = new TreeMap<>(), needs = new TreeMap<>();
        Set<String> doors = new TreeSet<>();
        for (LabyrinthMap.Placed p : map.placed()) {
            if (p.data() == null) continue;
            String block = BuiltInRegistries.BLOCK.getKey(p.state().getBlock()).getPath(), gate = p.data().getStringOr("GateId", "");
            if (gate.isEmpty()) continue;
            if (block.contains("door")) doors.add(gate);
            else keys.computeIfAbsent(gate, k -> new TreeSet<>()).add(block);
            if (p.state().getBlock() instanceof PlortStatueBlock) {
                parts.computeIfAbsent(gate, k -> new TreeSet<>()).add(p.data().getStringOr("PartId", ""));
                for (String part : p.data().getStringOr("RequiredParts", "").split("[,;|]")) if (!part.isBlank()) needs.computeIfAbsent(gate, k -> new TreeSet<>()).add(part.trim());
            }
        }
        for (RisingRoute r : RisingRoutes.ON_THE_MAP) {   // what a flag moves is a door too
            r.doors().forEach(d -> doors.add(d.flag()));
            r.leaves().forEach(d -> doors.add(d.flag()));
            r.sinks().forEach(d -> doors.add(d.flag()));
            r.lifts().forEach(d -> doors.add(d.flag()));
            r.gates().forEach(d -> doors.add(d.flag()));
            r.slides().forEach(d -> doors.add(d.flag()));
            r.all().forEach(d -> doors.addAll(d.of()));
            r.aims().forEach(d -> doors.add(d.flag()));
        }
        System.out.println("[LabyrinthMapTest] keys " + keys + " doors " + doors);
        keys.keySet().forEach(g -> assertTrue(doors.contains(g), g + " opens nothing: " + keys.get(g)));
        needs.forEach((g, want) -> assertEquals(want, parts.get(g), "the statues of " + g));
    }

    /** The switches and doors of the ways that open stand where {@link RisingRoutes} looks for them. */
    @Test
    void theWaysThatOpenFindTheirSwitchesAndDoors() {
        List<String> wrong = new ArrayList<>();
        for (RisingRoute r : RisingRoutes.ON_THE_MAP) {
            // a ball is laid by the way itself once its own flag is up; until then its place must be free
            Set<BlockPos> balls = new HashSet<>();
            for (RisingRoute.Ball b : r.balls()) {
                balls.add(b.at());
                if (!free(b.at().getX(), b.at().getY(), b.at().getZ())) wrong.add("no room for " + b);
            }
            for (RisingRoute.Switch s : r.switches()) if (!balls.contains(s.at()) && !near(s.at(), 3, "button", "switch")) wrong.add("no switch at " + s);
            for (RisingRoute.Door d : r.doors()) if (!near(d.at(), 2, "door", "gate", "portal")) wrong.add("no door at " + d);
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }

    private static boolean near(BlockPos p, int by, String... names) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-by, -by, -by), p.offset(by, by, by))) {
            String n = BuiltInRegistries.BLOCK.getKey(at(q.getX(), q.getY(), q.getZ()).getBlock()).getPath();
            for (String name : names) if (n.contains(name)) return true;
        }
        return false;
    }

    /** The light goes in and out at the upper half of a device: the generator lays what the map says and nothing more, so the map must have it too. */
    @Test
    void whatIsTwoHighHasItsUpperHalf() {
        Set<BlockPos> lifted = new HashSet<>();   // a light orb on a pillar that goes up gets it from there
        for (RisingRoute r : RisingRoutes.ON_THE_MAP) for (RisingRoute.Lift l : r.lifts()) if (l.orb() != null) lifted.add(l.orb().at());
        List<String> without = new ArrayList<>();
        for (LabyrinthMap.Placed p : map.placed()) {
            if (!(p.state().getBlock() instanceof com.pryuan.mcslime.block.TallPrismaDevice) || lifted.contains(p.at())) continue;
            BlockState above = at(p.at().getX(), p.at().getY() + 1, p.at().getZ());
            if (!(above.getBlock() instanceof com.pryuan.mcslime.block.PrismaUpperBlock)) without.add(p.state() + " at " + p.at().toShortString() + " under " + above);
        }
        assertTrue(without.isEmpty(), without.toString());
    }

    /** A collector's drum reaches one block down and round it: it stands on the floor, not in it, and its reward falls on ground. */
    @Test
    void collectorsStandOnTheFloor() {
        List<String> wrong = new ArrayList<>();
        for (LabyrinthMap.Placed p : map.placed()) {
            if (!(p.state().getBlock() instanceof com.pryuan.mcslime.block.ShadowPlortCollectorBlock)) continue;
            int x = p.at().getX(), y = p.at().getY(), z = p.at().getZ(), floor = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!free(x + dx, y - 2, z + dz)) floor++;
            if (floor < 6) wrong.add(p.at().toShortString() + " stands on " + floor + " blocks");
            var f = p.state().getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FACING);
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int up = 0; up <= 1; up++)
                if (!free(x + d.getStepX(), y + up, z + d.getStepZ())) wrong.add(p.at().toShortString() + " has a wall on its " + d);
            if (at(x, y - 1, z).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) wrong.add(p.at().toShortString() + " is sunk into the floor");
            if (free(x + f.getStepX(), y - 2, z + f.getStepZ()) && free(x + f.getStepX(), y - 1, z + f.getStepZ())) wrong.add(p.at().toShortString() + " has no ground before it");
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }

    /** What is not in the buildings' files does not stand in their walls: only air, water and what hangs on walls makes way for it. */
    @Test
    void nothingStandsInAWall() {
        Map<BlockPos, BlockState> own = new HashMap<>();
        for (LabyrinthMap.Placed p : map.placed()) own.put(p.at(), p.state());
        Map<String, Integer> lost = new TreeMap<>();
        Map<BlockPos, BlockState> under = new HashMap<>();
        Set<Long> chunks = new HashSet<>();
        for (BlockPos p : own.keySet()) chunks.add(net.minecraft.world.level.ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4));
        for (long c : chunks) {
            int n[] = {0};
            map.blocks(net.minecraft.world.level.ChunkPos.getX(c), net.minecraft.world.level.ChunkPos.getZ(c), (x, y, z, s) -> {
                BlockPos p = new BlockPos(x, y, z);
                if (own.containsKey(p) && s != own.get(p)) under.put(p, s);
            });
        }
        under.forEach((p, s) -> {
            if (s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !own.get(p).isAir())
                lost.merge(BuiltInRegistries.BLOCK.getKey(own.get(p).getBlock()).getPath() + " in " + BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), 1, Integer::sum);
        });
        System.out.println("[LabyrinthMapTest] set into walls: " + lost);
        for (LabyrinthMap.Bell b : map.bells()) LabyrinthBigBellBlock.cells(b.lies(), b.color(), b.facing()).keySet().forEach(p ->
                assertTrue(under.get(p) == null || under.get(p).isAir() || !under.get(p).getFluidState().isEmpty() || !under.get(p).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), b + " stands in " + under.get(p) + " at " + p));
        for (LabyrinthMap.Gordo g : map.gordos()) assertTrue(free(g.at().getX(), g.at().getY(), g.at().getZ()) && !free(g.at().getX(), g.at().getY() - 1, g.at().getZ()), g + " sits in " + at(g.at().getX(), g.at().getY(), g.at().getZ()));
        assertEquals(5, map.bells().stream().map(LabyrinthMap.Bell::color).distinct().count(), "a bell of each colour");
    }

    /** The mountains and shafts under the buildings are of blocks there are, reach down into the clouds, and nobody comes up in them or is brought back to them. */
    @Test
    void theMountainsStandInTheClouds() {
        LabyrinthBase base = LabyrinthBase.read();
        int[] n = {0, 255};
        for (int cx = -42; cx < 38; cx++) for (int cz = -44; cz < 24; cz++) base.forEach(cx, cz, (x, y, z, s) -> {
            n[0]++;
            n[1] = Math.min(n[1], y);
            assertTrue(y < 256 && !s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(), s + " at " + x + ", " + y + ", " + z);
        });
        assertTrue(n[0] > 1_000_000, "only " + n[0] + " blocks");
        assertTrue(n[1] <= 24, "the lowest lies at " + n[1]);
        for (String way : List.of("lava", "water", "sky")) {
            BlockPos at = map.arrival(way).at();
            assertFalse(map.isOutside(at.getX(), at.getY() - 1, at.getZ()), way);
        }
        for (SpawnAnchor a : map.anchors()) assertFalse(base.has(a.x(), a.y(), a.z()) || base.has(a.x(), a.y() + 1, a.z()), a.toString());
    }

    /** No ore, tree or nest grows in a wall or in the air. */
    @Test
    void forageHasRoom() {
        List<String> wrong = new ArrayList<>();
        Set<LabyrinthForage.Kind> kinds = EnumSet.noneOf(LabyrinthForage.Kind.class);
        for (LabyrinthForage.Spot s : map.forage()) {
            kinds.add(s.kind());
            if (!free(s.x(), s.y(), s.z()) || free(s.x(), s.y() - 1, s.z())) wrong.add(s.toString());
        }
        assertTrue(wrong.isEmpty(), wrong.size() + ": " + wrong);
        assertEquals(EnumSet.allOf(LabyrinthForage.Kind.class), kinds);
    }
}
