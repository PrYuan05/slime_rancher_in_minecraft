package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The Grey Labyrinth, whole: where each of the rebuilt buildings stands and what stands in them. It is all in data/mcslime/labyrinth/map.json,
 * which is made to be read and changed by hand; {@code scripts/sr2/labyrinth_map.py} checks it. {@link LabyrinthChunkGenerator} lays it.
 * <p>
 * The map before this one was worked out by {@link LabyrinthLayout}, which nothing lays any more.
 */
public final class LabyrinthMap {
    /**
     * The map's number. Raise it by one when a change moves ways, doors or Gordos: worlds laid with a lower number then get their labyrinth
     * laid again when they are opened, the old one set aside as a backup ({@link LabyrinthMapUpdate}); what players built in it goes along.
     * So raise it once for a whole batch of changes: every step resets the labyrinth of every world.
     * 1: {@link LabyrinthLayout}'s map. 2: the rebuilt buildings. Worlds from before the number count as 0.
     */
    public static final int MAP_VERSION = 2;
    private static final String FILE = "/data/mcslime/labyrinth/map.json";

    /** A building's file and its lowest corner. */
    public record Building(String name, BlockPos at) {}

    /** A block that is not in the buildings' files, with its data where it has any. */
    public record Placed(BlockPos at, BlockState state, @Nullable CompoundTag data) {}

    public record Gordo(SlimeSpecies species, BlockPos at, String link, Direction facing) {}

    /** @param rises how far under that it lies until a route brings it up (RisingRoute.GOLDEN_BELL); 0 if it hangs there from the first */
    public record Bell(LabyrinthBigBellBlock.BellColor color, BlockPos at, Direction facing, int rises) {
        /** Where it is laid. */
        public BlockPos lies() { return at.below(rises); }
    }

    /** Where somebody who comes into the labyrinth is set down, and which way they look. */
    public record Arrival(BlockPos at, float yaw) {}

    public interface Cell {
        void at(int x, int y, int z, BlockState state);
    }

    private static volatile LabyrinthMap instance;

    private final List<Building> buildings = new ArrayList<>();
    private final Map<Long, List<Placed>> placed = new HashMap<>();
    private final List<Placed> all = new ArrayList<>();
    private final List<Gordo> gordos = new ArrayList<>();
    private final List<Bell> bells = new ArrayList<>();
    private final Map<String, Arrival> arrivals = new LinkedHashMap<>();
    private final List<SpawnAnchor> anchors = new ArrayList<>();
    private final List<LabyrinthForage.Spot> forage = new ArrayList<>();
    /** The buildings' blocks: some 30 MB for all of them, let go when memory runs short. */
    private final SoftReference<LabyrinthBuilding>[] read;
    private final Object[] locks;
    private final LabyrinthBase base = LabyrinthBase.read();

    public static LabyrinthMap get() {
        LabyrinthMap m = instance;
        if (m == null) {
            synchronized (LabyrinthMap.class) {
                if (instance == null) instance = new LabyrinthMap();
                m = instance;
            }
        }
        return m;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private LabyrinthMap() {
        JsonObject json;
        try (InputStream in = LabyrinthMap.class.getResourceAsStream(FILE)) {
            if (in == null) throw new IllegalStateException("no " + FILE);
            json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(FILE, e);
        }
        for (JsonElement e : json.getAsJsonArray("buildings")) {
            JsonObject o = e.getAsJsonObject();
            buildings.add(new Building(o.get("name").getAsString(), pos(o.getAsJsonArray("at"))));
        }
        read = new SoftReference[buildings.size()];
        locks = new Object[read.length];
        java.util.Arrays.setAll(locks, i -> new Object());
        try {
            for (var group : json.getAsJsonObject("blocks").entrySet()) for (JsonElement e : group.getValue().getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                BlockState state = LabyrinthBuilding.state(o.get("state").getAsString());
                CompoundTag data = o.has("data") ? TagParser.parseCompoundFully(o.get("data").getAsString()) : null;
                for (JsonElement at : o.getAsJsonArray("at")) put(new Placed(pos(at.getAsJsonArray()), state, data));
            }
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(FILE, e);
        }
        for (JsonElement e : json.getAsJsonArray("bells")) {
            JsonObject o = e.getAsJsonObject();
            Bell b = new Bell(LabyrinthBigBellBlock.BellColor.valueOf(o.get("color").getAsString().toUpperCase(Locale.ROOT)), pos(o.getAsJsonArray("at")), facing(o), o.has("rises") ? o.get("rises").getAsInt() : 0);
            bells.add(b);
            LabyrinthBigBellBlock.cells(b.lies(), b.color(), b.facing()).forEach((at, state) -> put(new Placed(at, state.setValue(LabyrinthBigBellBlock.WATERLOGGED, b.rises() > 0), null)));   // one that rises lies under water
        }
        for (JsonElement e : json.getAsJsonArray("gordos")) {
            JsonObject o = e.getAsJsonObject();
            gordos.add(new Gordo(SlimeSpecies.byId(o.get("species").getAsString()), pos(o.getAsJsonArray("at")), o.get("link").getAsString(), facing(o)));
        }
        for (var e : json.getAsJsonObject("arrivals").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            arrivals.put(e.getKey(), new Arrival(pos(o.getAsJsonArray("at")), o.get("yaw").getAsFloat()));
        }
        for (JsonElement e : json.getAsJsonArray("slimes")) {
            JsonObject o = e.getAsJsonObject();
            BlockPos at = pos(o.getAsJsonArray("at"));
            LabyrinthZone zone = zone(o);
            LabyrinthZone.Subzone part = subzone(o);
            anchors.add(new SpawnAnchor(at.getX(), at.getY(), at.getZ(), zone, part, zone.speciesFor(part), o.get("building").getAsString(), o.has("water"), o.has("lava")));
        }
        for (JsonElement e : json.getAsJsonArray("forage")) {
            JsonObject o = e.getAsJsonObject();
            BlockPos at = pos(o.getAsJsonArray("at"));
            forage.add(new LabyrinthForage.Spot(at.getX(), at.getY(), at.getZ(), LabyrinthForage.Kind.valueOf(o.get("kind").getAsString().toUpperCase(Locale.ROOT)),
                    o.get("what").getAsString(), zone(o), false));
        }
    }

    private void put(Placed p) {
        all.add(p);
        placed.computeIfAbsent(ChunkPos.pack(p.at().getX() >> 4, p.at().getZ() >> 4), k -> new ArrayList<>()).add(p);
    }

    private static BlockPos pos(JsonArray a) {
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static Direction facing(JsonObject o) {
        return java.util.Objects.requireNonNull(Direction.byName(o.get("facing").getAsString()));
    }

    /** "DREAM_NORTH" and "DREAM_WEST" are parts of the Dream Land. */
    private static LabyrinthZone zone(JsonObject o) {
        String z = o.get("zone").getAsString();
        return z.startsWith("DREAM") ? LabyrinthZone.DREAM : LabyrinthZone.valueOf(z);
    }

    private static LabyrinthZone.Subzone subzone(JsonObject o) {
        String z = o.get("zone").getAsString();
        return !z.startsWith("DREAM") ? LabyrinthZone.Subzone.NONE : z.equals("DREAM") ? LabyrinthZone.Subzone.DREAM_CENTRAL : LabyrinthZone.Subzone.valueOf(z);
    }

    // ------------------------------------------------------------------ what there is

    /** In the order they are laid: where two fill the same place the later one is right. */
    public List<Building> buildings() { return Collections.unmodifiableList(buildings); }

    /** Everything that is not in the buildings' files, the bells' blocks with it. */
    public List<Placed> placed() { return Collections.unmodifiableList(all); }

    public List<Gordo> gordos() { return Collections.unmodifiableList(gordos); }

    public List<Bell> bells() { return Collections.unmodifiableList(bells); }

    /** "lava" and "water", the two ways in from the overworld, and "sky", where the Grey Labyrinth Portal one builds leads. */
    public Arrival arrival(String way) { return java.util.Objects.requireNonNull(arrivals.get(way), way); }

    /** The places slimes come up at. */
    public List<SpawnAnchor> anchors() { return Collections.unmodifiableList(anchors); }

    /** Those no nearer and no farther than this. */
    public List<SpawnAnchor> anchorsNear(double x, double y, double z, double minDist, double maxDist) {
        double lo = minDist * minDist, hi = maxDist * maxDist;
        List<SpawnAnchor> out = new ArrayList<>();
        for (SpawnAnchor a : anchors) {
            double d = a.distanceSq(x, y, z);
            if (d >= lo && d <= hi) out.add(a);
        }
        return out;
    }

    /** Ores, hives, geysers, fruit trees, vegetables and hens' nests. */
    public List<LabyrinthForage.Spot> forage() { return Collections.unmodifiableList(forage); }

    /** The name of a zone's biome. */
    public static String biome(LabyrinthZone zone) {
        return LabyrinthBiomeSource.biomeKey(zone).identifier().getPath();
    }

    private LabyrinthBuilding building(int i) {
        SoftReference<LabyrinthBuilding> r = read[i];
        LabyrinthBuilding b = r == null ? null : r.get();
        if (b != null) return b;
        synchronized (locks[i]) {
            r = read[i];
            b = r == null ? null : r.get();
            if (b == null) {
                Building at = buildings.get(i);
                read[i] = new SoftReference<>(b = LabyrinthBuilding.read(at.name(), at.at().getX(), at.at().getY(), at.at().getZ()));
            }
            return b;
        }
    }

    private static volatile Map<String, int[]> sizes;

    /** Which buildings reach into a chunk, without reading those that do not: their size stands at the head of their files. */
    private boolean mayTouch(int i, int cx, int cz) {
        Building b = buildings.get(i);
        int[] size = sizes().get(b.name());
        int x = b.at().getX(), z = b.at().getZ();
        return x >> 4 <= cx && x + size[0] - 1 >> 4 >= cx && z >> 4 <= cz && z + size[2] - 1 >> 4 >= cz;
    }

    private Map<String, int[]> sizes() {
        Map<String, int[]> s = sizes;
        if (s == null) {
            Map<String, int[]> out = new HashMap<>();
            for (Building b : buildings) out.put(b.name(), LabyrinthBuilding.size(b.name()));
            sizes = s = out;
        }
        return s;
    }

    /** Every block of a chunk in the order they are laid, air too where a building or the list clears a place. */
    public void blocks(int cx, int cz, Cell to) {
        for (int i = 0; i < read.length; i++) if (mayTouch(i, cx, cz)) building(i).forEach(cx, cz, to);
        base.forEach(cx, cz, to);
        for (Placed p : placedIn(cx, cz)) to.at(p.at().getX(), p.at().getY(), p.at().getZ(), p.state());
    }

    /** Whether this block of the map is a mountain or an outer wall: nowhere one is meant to be, so nobody is brought back to it. */
    public boolean isOutside(int x, int y, int z) {
        if (base.has(x, y, z)) return true;
        int cx = x >> 4, cz = z >> 4;
        boolean[] there = {false};
        for (int i = 0; i < read.length && !there[0]; i++) {
            if (!buildings.get(i).name().startsWith("dress_") || !mayTouch(i, cx, cz)) continue;
            building(i).forEach(cx, cz, (bx, by, bz, state) -> there[0] |= bx == x && by == y && bz == z);
        }
        return there[0];
    }

    /** The blocks of a chunk that bring data of their own. */
    public void data(int cx, int cz, BiConsumer<BlockPos, CompoundTag> to) {
        for (int i = 0; i < read.length; i++) if (mayTouch(i, cx, cz)) building(i).data.forEach((at, tag) -> {
            BlockPos p = BlockPos.of(at);
            if (p.getX() >> 4 == cx && p.getZ() >> 4 == cz) to.accept(p, tag);
        });
        for (Placed p : placedIn(cx, cz)) if (p.data() != null) to.accept(p.at(), p.data());
    }

    private List<Placed> placedIn(int cx, int cz) {
        return placed.getOrDefault(ChunkPos.pack(cx, cz), List.of());
    }
}
