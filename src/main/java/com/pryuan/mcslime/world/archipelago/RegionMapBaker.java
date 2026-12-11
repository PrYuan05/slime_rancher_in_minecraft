package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.progression.RegionMap;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 區域地圖的底圖：從世界實際的地形取樣（{@link ArchipelagoTerrain#kitGround}：各區地形套件的地面高度，
 * 套件沒管的欄位用 {@link ArchipelagoTopology#targetSurfaceY}），每 {@link RegionMap#CELL} 格一點，
 * 記下區域、高度帶、陸地上的水。世界載入（{@link ArchipelagoTerrain#bind}）後在背景執行緒算一次，算好才傳給玩家。
 * 結果只看種子，同一個世界每次都一樣，所以不存檔。
 */
public final class RegionMapBaker {
    private record Baked(long seed, byte[] raster) {}

    private static final AtomicReference<Baked> BAKED = new AtomicReference<>();
    private static volatile CompletableFuture<byte[]> pending;
    private static volatile long pendingSeed;

    private RegionMapBaker() {}

    /** The finished raster for this seed, or null while it is still baking (and starts the bake if needed). */
    public static byte[] rasterFor(long seed) {
        Baked b = BAKED.get();
        if (b != null && b.seed == seed) return b.raster;
        start(seed);
        return null;
    }

    /** Starts baking in the background (once per seed). */
    public static synchronized CompletableFuture<byte[]> start(long seed) {
        Baked b = BAKED.get();
        if (b != null && b.seed == seed) return CompletableFuture.completedFuture(b.raster);
        if (pending != null && pendingSeed == seed) return pending;
        pendingSeed = seed;
        pending = CompletableFuture.supplyAsync(() -> {
            long t0 = System.nanoTime();
            byte[] r = bake();
            BAKED.set(new Baked(seed, r));
            McSlimeMod.LOGGER.info("[RegionMap] baked {}x{} in {} ms", RegionMap.SIZE, RegionMap.SIZE, (System.nanoTime() - t0) / 1_000_000);
            return r;
        }, net.minecraft.util.Util.backgroundExecutor());
        return pending;
    }

    public static void clear() {
        BAKED.set(null);
        pending = null;
    }

    /**
     * Samples the bound terrain ({@link ArchipelagoTerrain#bind} must have run for the seed). Height bands are per
     * zone: its dry land split at the 45th, 75th and 92nd height percentiles, so even a flat zone shows SR2's two or
     * three steps of lighter high ground.
     */
    public static byte[] bake() {
        int n = RegionMap.SIZE;
        byte[] out = new byte[n * n];
        int[] ground = new int[n * n];
        java.util.stream.IntStream.range(0, n).parallel().forEach(j -> {
            int z = RegionMap.worldOf(j);
            for (int i = 0; i < n; i++) {
                int[] g = new int[1];
                out[j * n + i] = sample(RegionMap.worldOf(i), z, g);
                ground[j * n + i] = g[0];
            }
        });
        int[][] cut = new int[7][];
        for (int zone = 1; zone <= 6; zone++) {
            int[] hs = new int[n * n];
            int c = 0;
            for (int k = 0; k < out.length; k++)
                if (RegionMap.zone(out[k]) == zone && !RegionMap.water(out[k])) hs[c++] = ground[k];
            if (c == 0) continue;
            int[] s = java.util.Arrays.copyOf(hs, c);
            java.util.Arrays.sort(s);
            cut[zone] = new int[]{s[(int) (c * 0.45)], s[(int) (c * 0.75)], s[Math.min(c - 1, (int) (c * 0.92))]};
        }
        for (int k = 0; k < out.length; k++) {
            byte b = out[k];
            int zone = RegionMap.zone(b);
            if (zone == RegionMap.SEA || RegionMap.water(b) || cut[zone] == null) continue;
            int band = 0;
            for (int q : cut[zone]) if (ground[k] > q) band++;
            out[k] = RegionMap.encode(zone, band, false, false);
        }
        return out;
    }

    /** One map pixel: the region at (x, z), its height band, and whether water or lava lies on the land there. */
    public static byte sample(int x, int z) {
        return sample(x, z, new int[1]);
    }

    private static byte sample(int x, int z, int[] groundOut) {
        var biome = ArchipelagoTopology.biomeAt(x, z, true);
        int zone = biome.map(RegionMapBaker::zoneOf).orElse(RegionMap.SEA);
        boolean water = false, lava = false;
        int ground;
        if (ArchipelagoTerrain.kitZone(x, z) != null) {
            ground = ArchipelagoTerrain.kitGround(x, z);
            if (ground == Integer.MIN_VALUE) {          // a lagoon, a lake or lava on top of the kit's land
                water = true;
                lava = ArchipelagoTerrain.kitTopFluid(x, z) == com.pryuan.mcslime.world.terrain.Mat.LAVA;
                ground = ArchipelagoTopology.SEA_LEVEL;
            }
        } else {
            ground = ArchipelagoTopology.targetSurfaceY(x, z, true).orElse(ArchipelagoTopology.SEA_LEVEL - 10);
            if (ground < ArchipelagoTopology.SEA_LEVEL) zone = RegionMap.SEA;   // the topology's sea floor
        }
        groundOut[0] = ground;
        if (zone == RegionMap.SEA) return RegionMap.encode(RegionMap.SEA, 0, false, false);
        int band = Math.max(0, Math.min(3, (ground - ArchipelagoTopology.SEA_LEVEL - 2) / 14));
        return RegionMap.encode(zone, band, water, lava);
    }

    static int zoneOf(ResourceKey<Biome> key) {
        if (key == RainbowIslandBiomes.RAINBOW_FIELDS) return RegionMap.RAINBOW;
        if (key == RainbowIslandBiomes.EMBER_VALLEY_BASIN) return RegionMap.EMBER_BASIN;
        if (key == RainbowIslandBiomes.EMBER_VALLEY_VOLCANO) return RegionMap.EMBER_VOLCANO;
        if (key == RainbowIslandBiomes.STARLIGHT_STRAND_BLUE) return RegionMap.STARLIGHT_BLUE;
        if (key == RainbowIslandBiomes.STARLIGHT_STRAND_PINK) return RegionMap.STARLIGHT_PINK;
        if (key == RainbowIslandBiomes.POWDERFALL_BLUFFS) return RegionMap.POWDERFALL;
        return RegionMap.SEA;
    }
}
