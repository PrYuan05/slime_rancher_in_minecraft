package com.pryuan.mcslime.world.labyrinth;

import java.util.List;

/**
 * The six areas of the Grey Labyrinth as laid out in docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md section 2
 * (origin = centre of the Impossible Sky, north = -Z, east = +X). Pure Java: the biome source, the sky colours, the
 * layout and the slime spawner (L2) all read their areas from here.
 *
 * <p>Each zone has its main body (the table in the spec) and may have extra boxes: the two entry halls stand just
 * outside their zone's body (the Lava Depths hall at z 240, the Waterworks hall at z 450), so they are listed as
 * extensions and count as that zone.
 */
public enum LabyrinthZone {
    //            x0    x1    z0    z1   yMin yMax  floor  fog colour (spec 2: sky table)
    SKY(        -120,  140, -110,  140,  70, 115,  80, 0xB9D7EE),   // L6: a light blue sky over the ring wall (LOOK_SPEC 0)
    CORE(        -70,   90, -300, -130,  59, 110,  59, 0xC6E2E4),   // light round: bright, clear pale teal-white (was 0x2F264E)
    LAVA(        170,  430,  -80,  170,  40, 100,  61, 0xE48A76),   // #93 round 12: SR2 032/034/035 bright salmon haze (round 10 0x6A3A36, before 0x2A0E2E)
    WATER(      -290,   10,  150,  390,  50,  95,  75, 0x5C7C88),   // light round: cool teal-grey (was indigo 0x3E2F6E)
    DREAM(      -910, -150, -490,  130,  80, 135,  92, 0xF0C4B6),   // light round: soft peach haze by day (was 0xDE9CC8)
    TERRARIUM(   150,  390, -340, -110,  75, 120,  86, 0xCCE4E2);   // light round: bright pale teal-white (was 0x8FA8B4)

    /** Main body (inclusive), from the spec table. */
    public final int x0, x1, z0, z1;
    /** Height band the zone's walkways and buildings keep to. */
    public final int yMin, yMax;
    /** Floor block height of the zone's main hall. */
    public final int floor;
    /** Sky and fog colour while standing in the zone. */
    public final int fogRgb;

    LabyrinthZone(int x0, int x1, int z0, int z1, int yMin, int yMax, int floor, int fogRgb) {
        this.x0 = x0; this.x1 = x1; this.z0 = z0; this.z1 = z1;
        this.yMin = yMin; this.yMax = yMax; this.floor = floor; this.fogRgb = fogRgb;
    }

    /** Boxes outside the main body that still belong to a zone: {x0, x1, z0, z1}. The entry halls and their halls' approach. */
    static int[][] extensions(LabyrinthZone z) {
        return switch (z) {
            case LAVA -> new int[][]{{270, 330, 171, 262}};        // Ember arrival hall at (300, 240) and its corridor
            case WATER -> new int[][]{{-170, -110, 391, 472}};     // Starlight arrival hall at (-140, 450) and its corridor
            // L6: the Strand court west of the Waterworks arrival cave, its jump route and windmills (LabyrinthLayout
            // strandCourt), in the Sky's light; it stops one short of the Waterworks hall's box (x -170)
            // L6: and the garden behind the wheel window on the Sky's south wall (LabyrinthLayout skyGarden), in the Sky's
            // light though it lies past the wall over the Waterworks' side
            case SKY -> new int[][]{{-275, -171, 355, 505}, {-89, -51, 147, 185}};
            // 2026-12-20: Dreamland at SR2's 1:1 (LabyrinthLayout DREAM_TOWERS): its glass-domed central tower and the courtyards
            // south of it, west of the Waterworks
            case DREAM -> new int[][]{{-700, -470, 131, 175}};
            default -> new int[0][];
        };
    }

    public boolean inBody(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }

    /** In the body or one of the extensions. */
    public boolean contains(int x, int z) {
        if (inBody(x, z)) return true;
        for (int[] e : extensions(this)) if (x >= e[0] && x <= e[1] && z >= e[2] && z <= e[3]) return true;
        return false;
    }

    /** Horizontal distance from (x, z) to the zone (0 inside). */
    public double distance(int x, int z) {
        double best = boxDistance(x, z, x0, x1, z0, z1);
        for (int[] e : extensions(this)) best = Math.min(best, boxDistance(x, z, e[0], e[1], e[2], e[3]));
        return best;
    }

    private static double boxDistance(int x, int z, int x0, int x1, int z0, int z1) {
        int dx = x < x0 ? x0 - x : x > x1 ? x - x1 : 0, dz = z < z0 ? z0 - z : z > z1 ? z - z1 : 0;
        return Math.sqrt((double) dx * dx + (double) dz * dz);
    }

    public int centreX() { return (x0 + x1) / 2; }
    public int centreZ() { return (z0 + z1) / 2; }

    /**
     * The zone that owns column (x, z). The bodies do not overlap; the strips between them and everything outside
     * belong to the nearest zone within 24 blocks, and beyond that to the Impossible Sky (open sky over the clouds).
     */
    public static LabyrinthZone at(int x, int z) {
        for (LabyrinthZone zn : values()) if (zn.contains(x, z)) return zn;
        LabyrinthZone best = SKY;
        double bd = 24;
        for (LabyrinthZone zn : values()) {
            double d = zn.distance(x, z);
            if (d < bd) { bd = d; best = zn; }
        }
        return best;
    }

    // ------------------------------------------------------------------ sub-zones

    /** Dream Land has three sub-zones (spec 4.4); every other zone is one piece. */
    public enum Subzone { NONE, DREAM_CENTRAL, DREAM_NORTH, DREAM_WEST }

    /** Dream Land's north sub-zone: everything north of this z. */
    public static final int DREAM_NORTH_Z = -110;
    /** Dream Land's west sub-zone: everything west of this x (south of the north line). */
    public static final int DREAM_WEST_X = -320;

    public static Subzone subzoneAt(int x, int z) {
        if (at(x, z) != DREAM) return Subzone.NONE;
        if (z < DREAM_NORTH_Z) return Subzone.DREAM_NORTH;
        if (x < DREAM_WEST_X) return Subzone.DREAM_WEST;
        return Subzone.DREAM_CENTRAL;
    }

    // ------------------------------------------------------------------ colours

    public float[] fogRgbF() {
        return new float[]{((fogRgb >> 16) & 255) / 255F, ((fogRgb >> 8) & 255) / 255F, (fogRgb & 255) / 255F};
    }

    /** The Prisma Core's pale teal-white, drifting through faint prism tints with {@code phase01} (light round; was dark purples). */
    static final int[] CORE_RAINBOW = {0xC6E2E4, 0xD2DAEE, 0xBCE8CC, 0xDAD4EC, 0xE4DAE2};

    static float[] coreRainbow(float phase01) {
        float p = ((phase01 % 1F) + 1F) % 1F * CORE_RAINBOW.length;
        int i = (int) Math.floor(p) % CORE_RAINBOW.length, j = (i + 1) % CORE_RAINBOW.length;
        float t = p - (float) Math.floor(p);
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            int sh = 16 - 8 * c;
            out[c] = (((CORE_RAINBOW[i] >> sh) & 255) * (1 - t) + ((CORE_RAINBOW[j] >> sh) & 255) * t) / 255F;
        }
        return out;
    }

    /**
     * Fog / sky colour at (x, z): each zone pulls with a weight that is 1 inside it and fades out over 48 blocks, so
     * walking from one zone to the next blends the colours instead of snapping. The Prisma Core drifts through faint
     * prism tints on a pale teal-white (the light round's SR2 footage review).
     */
    public static float[] fogRgbAt(double x, double z, float phase01) {
        float[] sum = new float[3];
        double total = 0;
        for (LabyrinthZone zn : values()) {
            double d = zn.distance((int) Math.floor(x), (int) Math.floor(z));
            double w = Math.max(0, 1 - d / 48.0);
            if (w <= 0) continue;
            w = w * w * w;
            float[] c = zn == CORE ? coreRainbow(phase01) : zn.fogRgbF();
            for (int k = 0; k < 3; k++) sum[k] += (float) (c[k] * w);
            total += w;
        }
        if (total <= 0) return SKY.fogRgbF();
        for (int k = 0; k < 3; k++) sum[k] /= (float) total;
        return sum;
    }

    // ------------------------------------------------------------------ slime spawn table (spec 5.1)

    /**
     * One row of a zone's spawn table: species id (as in {@code BaseSlimeEntity} species ids, e.g. "boom"), relative
     * weight, group size, and when it may appear: {@code nightOnly}, {@code nearWater}, {@code nearLava},
     * {@code darkOnly}, and the Dream Land sub-zones it is limited to (empty: everywhere in the zone).
     */
    public record SpawnEntry(String species, int weight, int min, int max, boolean nightOnly, boolean nearWater,
                             boolean nearLava, boolean darkOnly, List<Subzone> onlyIn) {
        static SpawnEntry of(String s, int w, int min, int max) { return new SpawnEntry(s, w, min, max, false, false, false, false, List.of()); }
        SpawnEntry night() { return new SpawnEntry(species, weight, min, max, true, nearWater, nearLava, darkOnly, onlyIn); }
        SpawnEntry water() { return new SpawnEntry(species, weight, min, max, nightOnly, true, nearLava, darkOnly, onlyIn); }
        SpawnEntry lava() { return new SpawnEntry(species, weight, min, max, nightOnly, nearWater, true, darkOnly, onlyIn); }
        SpawnEntry dark() { return new SpawnEntry(species, weight, min, max, nightOnly, nearWater, nearLava, true, onlyIn); }
        SpawnEntry only(Subzone... s) { return new SpawnEntry(species, weight, min, max, nightOnly, nearWater, nearLava, darkOnly, List.of(s)); }

        public boolean allowedIn(Subzone s) { return onlyIn.isEmpty() || onlyIn.contains(s); }
    }

    /** The zone's slime table from spec 5.1 (Shadow and the rare Gold / Lucky / Yolky rules are zone-independent). */
    public List<SpawnEntry> spawnTable() {
        return switch (this) {
            case LAVA -> List.of(SpawnEntry.of("boom", 12, 1, 3), SpawnEntry.of("rock", 12, 1, 3), SpawnEntry.of("fire", 10, 1, 2).lava(),
                    SpawnEntry.of("batty", 6, 1, 2).dark(), SpawnEntry.of("crystal", 4, 1, 2));
            case WATER -> List.of(SpawnEntry.of("angler", 12, 1, 3), SpawnEntry.of("puddle", 10, 1, 2).water(), SpawnEntry.of("pink", 8, 2, 4),
                    SpawnEntry.of("tabby", 6, 1, 2), SpawnEntry.of("phosphor", 6, 1, 3).night());
            case SKY -> List.of(SpawnEntry.of("twin", 14, 1, 2), SpawnEntry.of("pink", 8, 2, 4), SpawnEntry.of("cotton", 8, 1, 3),
                    SpawnEntry.of("ringtail", 6, 1, 2), SpawnEntry.of("hunter", 4, 1, 1), SpawnEntry.of("phosphor", 6, 1, 3).night());
            case DREAM -> List.of(SpawnEntry.of("sloomber", 14, 1, 2).only(Subzone.DREAM_NORTH, Subzone.DREAM_WEST),
                    SpawnEntry.of("cotton", 8, 1, 3), SpawnEntry.of("flutter", 6, 1, 2), SpawnEntry.of("phosphor", 6, 1, 3).night());
            case TERRARIUM -> List.of(SpawnEntry.of("hyper", 14, 1, 3), SpawnEntry.of("flutter", 8, 1, 2), SpawnEntry.of("hunter", 6, 1, 2),
                    SpawnEntry.of("angler", 4, 1, 2), SpawnEntry.of("pink", 6, 2, 3));
            case CORE -> List.of();
        };
    }

    /** Species ids allowed in sub-zone {@code s} of this zone (Shadow excluded: it follows light, not zones). */
    public List<String> speciesFor(Subzone s) {
        return spawnTable().stream().filter(e -> e.allowedIn(s)).map(SpawnEntry::species).toList();
    }
}
