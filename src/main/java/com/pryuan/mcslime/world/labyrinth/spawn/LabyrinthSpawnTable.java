package com.pryuan.mcslime.world.labyrinth.spawn;

import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Grey Labyrinth wild slime table (GREY_LABYRINTH_SPEC 5.1). This is the single source of truth for which slimes
 * live in which labyrinth zone: the labyrinth biome JSONs carry no slime spawners, because the conditions here
 * (night only, beside water, beside lava, dark corners, Dream Land sub-zones, rare rolls) can't be written as
 * vanilla biome spawners, and the vanilla natural spawner would bypass them.
 */
public final class LabyrinthSpawnTable {

    /** The six labyrinth zones, one per labyrinth biome. */
    public enum Zone {
        IMPOSSIBLE_SKY(RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY),
        WATERWORKS(RainbowIslandBiomes.LABYRINTH_WATERWORKS),
        LAVA_DEPTHS(RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS),
        DREAM_LAND(RainbowIslandBiomes.LABYRINTH_DREAM_LAND),
        TERRARIUM(RainbowIslandBiomes.LABYRINTH_TERRARIUM),
        PRISMACORE(RainbowIslandBiomes.LABYRINTH_PRISMACORE);

        public final ResourceKey<Biome> biome;

        Zone(ResourceKey<Biome> biome) { this.biome = biome; }

        /** The zone matching L1's layout zone. */
        public static Zone of(com.pryuan.mcslime.world.labyrinth.LabyrinthZone z) {
            return switch (z) {
                case SKY -> IMPOSSIBLE_SKY;
                case WATER -> WATERWORKS;
                case LAVA -> LAVA_DEPTHS;
                case DREAM -> DREAM_LAND;
                case TERRARIUM -> TERRARIUM;
                case CORE -> PRISMACORE;
            };
        }

        public static Zone ofBiome(ResourceKey<Biome> key) {
            for (Zone z : values()) if (z.biome.equals(key)) return z;
            return null;
        }
    }

    /** Dream Land is split into central / north / west (spec 4.4); every other zone is {@link #NONE}. */
    public enum SubZone {
        NONE, DREAM_CENTRAL, DREAM_NORTH, DREAM_WEST;

        public static SubZone of(com.pryuan.mcslime.world.labyrinth.LabyrinthZone.Subzone s) {
            return switch (s) {
                case NONE -> NONE;
                case DREAM_CENTRAL -> DREAM_CENTRAL;
                case DREAM_NORTH -> DREAM_NORTH;
                case DREAM_WEST -> DREAM_WEST;
            };
        }

        /** The sub-zone there on the map. */
        public static SubZone at(net.minecraft.core.BlockPos p) {
            return of(com.pryuan.mcslime.world.labyrinth.LabyrinthZones.subzoneAt(p.getX(), p.getY(), p.getZ()));
        }
    }

    /** Extra spot conditions checked at the chosen spawn point. */
    public enum Condition {
        /** No extra condition. */
        ANY,
        /** Only while it is night on the Rainbow Island clock (the labyrinth itself has a fixed sky). */
        NIGHT,
        /** Only beside water; the group is placed in the water itself. */
        NEAR_WATER,
        /** Only beside lava. */
        NEAR_LAVA,
        /** Only where the light level is {@value #DARK_MAX_LIGHT} or less. */
        DARK;

        public static final int DARK_MAX_LIGHT = 7;
    }

    /** One table line: species, relative weight, group size, spot condition, and the sub-zones it is limited to. */
    public record Entry(SlimeSpecies species, int weight, int min, int max, Condition condition, Set<SubZone> onlyIn) {
        public Entry {
            if (weight <= 0 || min < 1 || max < min) throw new IllegalArgumentException("bad entry " + species);
            onlyIn = onlyIn.isEmpty() ? Set.of() : EnumSet.copyOf(onlyIn);
        }

        /** True if this line may spawn in {@code sub}. */
        public boolean allowedIn(SubZone sub) {
            return onlyIn.isEmpty() || onlyIn.contains(sub);
        }
    }

    /** Chance per group for a Gold / Lucky slime instead of the zone table (each). */
    public static final float GOLD_CHANCE = 0.01F, LUCKY_CHANCE = 0.01F;
    /** Shadow slimes everywhere except the Prismacore, in the dark only. */
    public static final Entry SHADOW = new Entry(SlimeSpecies.SHADOW, 6, 2, 5, Condition.DARK, Set.of());

    /** A fixed Yolky point (spec 5.1: one or two per zone) spawns a single Yolky and nothing else. */
    public static final Entry YOLKY_POINT = new Entry(SlimeSpecies.YOLKY, 1, 1, 1, Condition.ANY, Set.of());
    /** Candied Hens live only in Dream Land's north and west sub-zones (spec 5.1). */
    public static final Set<SubZone> CANDIED_HEN_SUBZONES = EnumSet.of(SubZone.DREAM_NORTH, SubZone.DREAM_WEST);

    private static final Map<Zone, List<Entry>> TABLE = new EnumMap<>(Zone.class);

    static {
        Set<SubZone> none = Set.of();
        TABLE.put(Zone.LAVA_DEPTHS, List.of(
                new Entry(SlimeSpecies.BOOM, 12, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.ROCK, 12, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.FIRE, 10, 1, 2, Condition.NEAR_LAVA, none),
                new Entry(SlimeSpecies.BATTY, 6, 1, 2, Condition.DARK, none),
                new Entry(SlimeSpecies.CRYSTAL, 4, 1, 2, Condition.ANY, none),
                SHADOW));
        TABLE.put(Zone.WATERWORKS, List.of(
                new Entry(SlimeSpecies.ANGLER, 12, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.PUDDLE, 10, 1, 2, Condition.NEAR_WATER, none),
                new Entry(SlimeSpecies.PINK, 8, 2, 4, Condition.ANY, none),
                new Entry(SlimeSpecies.TABBY, 6, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT, none),
                SHADOW));
        TABLE.put(Zone.IMPOSSIBLE_SKY, List.of(
                new Entry(SlimeSpecies.TWIN, 14, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.PINK, 8, 2, 4, Condition.ANY, none),
                new Entry(SlimeSpecies.COTTON, 8, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.RINGTAIL, 6, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.HUNTER, 4, 1, 1, Condition.ANY, none),
                new Entry(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT, none),
                SHADOW));
        TABLE.put(Zone.DREAM_LAND, List.of(
                new Entry(SlimeSpecies.SLOOMBER, 14, 1, 2, Condition.ANY, EnumSet.of(SubZone.DREAM_NORTH, SubZone.DREAM_WEST)),
                new Entry(SlimeSpecies.COTTON, 8, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.FLUTTER, 6, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.PHOSPHOR, 6, 1, 3, Condition.NIGHT, none),
                SHADOW));
        TABLE.put(Zone.TERRARIUM, List.of(
                new Entry(SlimeSpecies.HYPER, 14, 1, 3, Condition.ANY, none),
                new Entry(SlimeSpecies.FLUTTER, 8, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.HUNTER, 6, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.ANGLER, 4, 1, 2, Condition.ANY, none),
                new Entry(SlimeSpecies.PINK, 6, 2, 3, Condition.ANY, none),
                SHADOW));
        TABLE.put(Zone.PRISMACORE, List.of());   // no natural spawns: the finale brings its own Tarr
    }

    public static List<Entry> entries(Zone zone) {
        return TABLE.getOrDefault(zone, List.of());
    }

    /** All species that may spawn naturally anywhere in the labyrinth (zone tables, Shadow, Gold, Lucky, Yolky points). */
    public static Set<SlimeSpecies> allSpecies() {
        Set<SlimeSpecies> out = EnumSet.of(SlimeSpecies.GOLD, SlimeSpecies.LUCKY, SlimeSpecies.YOLKY);
        for (List<Entry> l : TABLE.values()) for (Entry e : l) out.add(e.species());
        return out;
    }

    /**
     * Weighted pick among the lines of {@code zone} that are allowed in {@code sub} and whose condition holds at the
     * spot ({@code conditionHolds}). Returns null when nothing fits.
     */
    public static Entry pick(Zone zone, SubZone sub, Predicate<Condition> conditionHolds, RandomSource r) {
        return pick(zone, sub, conditionHolds, Set.of(), r);
    }

    /** As {@link #pick(Zone, SubZone, Predicate, RandomSource)}, limited to {@code allowed} species (empty = all). */
    public static Entry pick(Zone zone, SubZone sub, Predicate<Condition> conditionHolds, Set<SlimeSpecies> allowed, RandomSource r) {
        List<Entry> ok = new ArrayList<>();
        int total = 0;
        for (Entry e : entries(zone)) {
            if (!e.allowedIn(sub) || !conditionHolds.test(e.condition())) continue;
            if (!allowed.isEmpty() && !allowed.contains(e.species())) continue;
            ok.add(e);
            total += e.weight();
        }
        if (ok.isEmpty()) return null;
        int roll = r.nextInt(total);
        for (Entry e : ok) {
            roll -= e.weight();
            if (roll < 0) return e;
        }
        return ok.get(ok.size() - 1);
    }

    /** The rare roll made before the zone table: Gold, Lucky, or null for a normal group. */
    public static SlimeSpecies rollRare(Zone zone, RandomSource r) {
        if (zone == Zone.PRISMACORE) return null;
        float f = r.nextFloat();
        if (f < GOLD_CHANCE) return SlimeSpecies.GOLD;
        if (f < GOLD_CHANCE + LUCKY_CHANCE) return SlimeSpecies.LUCKY;
        return null;
    }

    private LabyrinthSpawnTable() {}
}
