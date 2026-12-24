package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Deterministic polar + noise archipelago topology centered at Overworld spawn (0, 0) within
 * radius 2,400 blocks:
 * <ul>
 *   <li>Center {@code rainbow_fields} (r &lt;= ~{@value #RAINBOW_COAST_R}) with flattened Y=72 Conservatory plateau (r &lt;= 48)</li>
 *   <li>Iridescent {@code slime_sea} straits (r ~ 450..580 and cross-island corridors)</li>
 *   <li>Northwest {@code ember_valley_basin} + {@code ember_valley_volcano}</li>
 *   <li>Far-North isolated {@code powderfall_bluffs} glacier highland</li>
 *   <li>Southeast {@code starlight_strand_blue} + {@code starlight_strand_pink} twin woodlands</li>
 *   <li>Beyond r &gt; 2,400: delegates to vanilla/TerraBlender by default, or extends {@code slime_sea}</li>
 * </ul>
 */
public final class ArchipelagoTopology {
    public static final int CORE_RADIUS = 2400;
    public static final int SEA_LEVEL = 62;
    public static final int CONSERVATORY_PLATEAU_Y = 72;
    /** The middle of the spawn plateau (x, z): the terrain lays it here, and no monster spawns by itself round it. */
    public static final int PLATEAU_X = 0, PLATEAU_Z = 0;
    /** Rainbow Fields' coast radius: route A pushed it out 30 (was 420) so the straits are 140-180 wide (blueprint 7-e). */
    public static final double RAINBOW_COAST_R = 450.0;
    public static final int CONSERVATORY_FLAT_RADIUS = 48;
    public static final int CONSERVATORY_BLEND_RADIUS = 84;
    /** The Starlight Strand's great tree: fixed at the strand's centre; the pink / blue split radiates from it. */
    public static final int STARLIGHT_TREE_X = 1240, STARLIGHT_TREE_Z = 1020;

    private ArchipelagoTopology() {}

    public static boolean isWithinCore(int blockX, int blockZ) {
        return (long) blockX * blockX + (long) blockZ * blockZ <= (long) CORE_RADIUS * CORE_RADIUS;
    }

    public static Optional<ResourceKey<Biome>> biomeAt(int blockX, int blockZ, boolean infiniteSlimeSeaOutside) {
        double r = Math.hypot(blockX, blockZ);
        if (r > CORE_RADIUS) {
            return infiniteSlimeSeaOutside ? Optional.of(RainbowIslandBiomes.SLIME_SEA) : Optional.empty();
        }

        double coastWarp = fbm2D(blockX * 0.0045 + 17.3, blockZ * 0.0045 - 29.1, 3) * 28.0;
        if (r + coastWarp <= RAINBOW_COAST_R) {
            return Optional.of(RainbowIslandBiomes.RAINBOW_FIELDS);
        }

        double innerChannelMax = 570.0 + fbm2D(blockX * 0.005 - 11.7, blockZ * 0.005 + 43.2, 2) * 20.0;
        if (r <= innerChannelMax) {
            return Optional.of(RainbowIslandBiomes.SLIME_SEA);
        }

        double outerCoast = 2285.0 + coastWarp;
        if (r >= outerCoast) {
            return Optional.of(RainbowIslandBiomes.SLIME_SEA);
        }

        // Far-north isolated glacier island: Powderfall Bluffs (anchored around x=0, z=-1720)
        double pfWarpX = fbm2D(blockX * 0.004 - 5.1, blockZ * 0.004 + 19.7, 3) * 34.0;
        double pfWarpZ = fbm2D(blockX * 0.004 + 31.4, blockZ * 0.004 - 13.8, 3) * 34.0;
        if (Math.abs(blockX + pfWarpX) <= 500.0
                && blockZ + pfWarpZ >= -2180.0
                && blockZ + pfWarpZ <= -1220.0) {
            return Optional.of(RainbowIslandBiomes.POWDERFALL_BLUFFS);
        }

        // Northwest quadrant: Ember Valley (basin on east/north waterfall side, volcano west of x ~ -1220)
        double evEastBound = emberEastBound(blockZ) + coastWarp;
        double evSouthBound = 160.0 + coastWarp;
        if (blockX <= evEastBound && blockZ <= evSouthBound) {
            double twinWarp = fbm2D(blockX * 0.0038 + 71.0, blockZ * 0.0038 + 19.0, 3) * 40.0;
            if (blockX < -1220.0 + twinWarp) {
                return Optional.of(RainbowIslandBiomes.EMBER_VALLEY_VOLCANO);
            }
            return Optional.of(RainbowIslandBiomes.EMBER_VALLEY_BASIN);
        }

        // Southeast quadrant: Starlight Strand split along main diagonal (blue NW side, pink SE/south side)
        double ssWestBound = 540.0 + coastWarp;
        double ssNorthBound = 220.0 + coastWarp;
        if (blockX >= ssWestBound && blockZ >= ssNorthBound) {
            if (starlightSide(blockX, blockZ) >= 0.0) {
                return Optional.of(RainbowIslandBiomes.STARLIGHT_STRAND_PINK);
            }
            return Optional.of(RainbowIslandBiomes.STARLIGHT_STRAND_BLUE);
        }

        return Optional.of(RainbowIslandBiomes.SLIME_SEA);
    }

    /**
     * Starlight Strand's pink / blue split: blue on the west, pink on the east, divided by a winding north-south
     * seam that runs through the great tree's trunk. Away from the tree the seam meanders and each colour spills
     * into the other in patches. Positive = pink; roughly blocks from the seam.
     *
     * <p>South of the tree it follows the walk to the Labyrinth's gate and ends in the gate itself, as in SR2 (the user's
     * recording 2026-12-20 030758, 0-6 s): everything west of the gate is blue, everything east of it pink.
     */
    public static double starlightSide(double x, double z) {
        double dx = x - seamX(z), dz = z - STARLIGHT_TREE_Z;
        if (z > STARLIGHT_TREE_Z) {
            double gate = Math.hypot(x - SEAM[SEAM.length - 1][0], z - SEAM[SEAM.length - 1][1]);
            double calm = (1 - 0.6 * smoothstep01((z - STARLIGHT_TREE_Z - 30) / 200)) * smoothstep01((gate - 30) / 200);
            double t = smoothstep01((Math.hypot(dx, dz) - 30.0) / 150.0);
            return dx + t * calm * seamNoise(x, z);
        }
        double t = Math.max(0.0, Math.min(1.0, (Math.hypot(dx, dz) - 30.0) / 150.0));
        double away = t * t * (3 - 2 * t);   // 0 at the trunk: the seam passes straight through the tree
        return dx + away * seamNoise(x, z);
    }

    private static double seamNoise(double x, double z) {
        double meander = 260.0 * fbm2D(x * 0.0026 + 12.1, z * 0.0026 - 7.7, 3);
        double patches = 200.0 * fbm2D(x * 0.011 - 3.3, z * 0.011 + 5.9, 3);
        return meander + patches;
    }

    /** Where the seam ends: the middle of the gate's garden where the garden is not moved (ArchipelagoTerrain.gateShift). */
    public static final int STARLIGHT_SEAM_END_X = 1552;
    /** The seam from the great tree to the middle of the garden before the Labyrinth's gate (world x, z). */
    private static final double[][] SEAM = {{STARLIGHT_TREE_X, STARLIGHT_TREE_Z}, {1330, 1250}, {1450, 1440}, {STARLIGHT_SEAM_END_X, 1535}, {STARLIGHT_SEAM_END_X, 1580}};

    private static double seamX(double z) {
        if (z <= SEAM[0][1]) return SEAM[0][0];
        for (int i = 1; i < SEAM.length; i++) {
            if (z < SEAM[i][1]) return SEAM[i - 1][0] + (SEAM[i][0] - SEAM[i - 1][0]) * (z - SEAM[i - 1][1]) / (SEAM[i][1] - SEAM[i - 1][1]);
        }
        return SEAM[SEAM.length - 1][0];
    }

    /** Ember Valley: 0 on the basin side, 1 on the western volcanic highland (the biome split, eased over ~120 blocks). */
    public static double emberVolcanoT(double blockX, double blockZ) {
        double twinWarp = fbm2D(blockX * 0.0038 + 71.0, blockZ * 0.0038 + 19.0, 3) * 40.0;
        return smoothstep01(((-1220.0 + twinWarp) - blockX + 60.0) / 120.0);
    }

    /** Sea-floor shelf width outside each coastline before the land starts rising (blocks). */
    private static final double SHELF = 24.0;
    /** Width over which each land mass climbs from the shelf to its inland height (blocks). */
    private static final double COAST_RAINBOW = 70.0, COAST_STARLIGHT = 80.0, COAST_EMBER = 100.0, COAST_POWDERFALL = 130.0;
    /** Ring inside the core radius where heights ease into vanilla terrain (VANILLA_OVERWORLD mode). */
    public static final double CORE_BLEND_START = CORE_RADIUS - 150.0;

    /**
     * Terrain surface height. Instead of giving each biome its own fixed height band (which left sheer cliffs
     * wherever a land biome met the sea), every land mass has a signed distance to its coastline and its height
     * eases from the sea floor, over a shelf and a coast slope, up to its inland height. Neighbouring land masses
     * take the higher of their profiles, and Ember's basin/volcano heights blend across their split, so no
     * biome edge produces a step. Biome assignment ({@link #biomeAt}) is unchanged.
     */
    public static OptionalInt targetSurfaceY(int blockX, int blockZ, boolean infiniteSlimeSeaOutside) {
        Optional<ResourceKey<Biome>> biomeOpt = biomeAt(blockX, blockZ, infiniteSlimeSeaOutside);
        if (biomeOpt.isEmpty()) {
            return OptionalInt.empty();
        }
        double r = Math.hypot(blockX, blockZ);
        if (r > CORE_RADIUS) {
            return OptionalInt.of((int) Math.round(seaBed(blockX, blockZ, 400.0)));
        }

        double coastWarp = fbm2D(blockX * 0.0045 + 17.3, blockZ * 0.0045 - 29.1, 3) * 28.0;
        double innerChannelMax = 570.0 + fbm2D(blockX * 0.005 - 11.7, blockZ * 0.005 + 43.2, 2) * 20.0;
        double outerCoast = 2285.0 + coastWarp;
        // Distance into the outer ring of islands (positive between the inner channel and the outer coast)
        double ringDist = Math.min(r - innerChannelMax, outerCoast - r);

        double mediumNoise = fbm2D(blockX * 0.009 + 11.2, blockZ * 0.009 - 7.6, 3);
        double detailNoise = fbm2D(blockX * 0.028 - 41.9, blockZ * 0.028 + 23.4, 2);

        // Signed distance to every coastline (positive inland), worked out first: the sea floor deepens with the
        // distance from the nearest one.
        double dRainbow = RAINBOW_COAST_R - (r + coastWarp);
        double pfWarpX = fbm2D(blockX * 0.004 - 5.1, blockZ * 0.004 + 19.7, 3) * 34.0;
        double pfWarpZ = fbm2D(blockX * 0.004 + 31.4, blockZ * 0.004 - 13.8, 3) * 34.0;
        double dPowder = Math.min(ringDist, Math.min(500.0 - Math.abs(blockX + pfWarpX),
                Math.min((blockZ + pfWarpZ) + 2180.0, -1220.0 - (blockZ + pfWarpZ))));
        double evEastBound = emberEastBound(blockZ) + coastWarp;
        double evSouthBound = 160.0 + coastWarp;
        double dEmber = Math.min(ringDist, Math.min(evEastBound - blockX, evSouthBound - blockZ));
        double ssWestBound = 540.0 + coastWarp;
        double ssNorthBound = 220.0 + coastWarp;
        double dStar = Math.min(ringDist, Math.min(blockX - ssWestBound, blockZ - ssNorthBound));
        double nearest = Math.max(Math.max(dRainbow, dPowder), Math.max(dEmber, dStar));
        double seaFloor = seaBed(blockX, blockZ, -nearest);

        double height = seaFloor;

        // --- Rainbow Fields (centre island) ---
        if (dRainbow > -SHELF) {
            double inland = 71 + mediumNoise * 5.0 + detailNoise * 2.0;
            if (r <= CONSERVATORY_FLAT_RADIUS) {
                inland = CONSERVATORY_PLATEAU_Y;
            } else if (r < CONSERVATORY_BLEND_RADIUS) {
                double blend = smoothstep01((r - CONSERVATORY_FLAT_RADIUS) / (double) (CONSERVATORY_BLEND_RADIUS - CONSERVATORY_FLAT_RADIUS));
                inland = CONSERVATORY_PLATEAU_Y + (inland - CONSERVATORY_PLATEAU_Y) * blend;
            }
            height = Math.max(height, coastProfile(seaFloor, Math.min(82, inland), dRainbow, COAST_RAINBOW));
        }

        // --- Powderfall Bluffs (far north glacier island) ---
        if (dPowder > -SHELF) {
            double inland = 112 + mediumNoise * 16.0 + detailNoise * 5.0;
            double dSaber = Math.hypot(blockX - 8.0, blockZ + 1720.0);   // flat shelf around pb_saber_return
            if (dSaber < 64.0) inland += (108 - inland) * (1.0 - smoothstep01(dSaber / 64.0));
            height = Math.max(height, coastProfile(seaFloor, Math.min(138, inland), dPowder, COAST_POWDERFALL));
        }

        // --- Ember Valley (north-west): basin and volcano heights blend across their split ---
        if (dEmber > -SHELF) {
            double basin = 78 + mediumNoise * 12.0 + detailNoise * 4.0;
            double dWaterfall = Math.hypot(blockX + 1016.0, blockZ + 1208.0);   // ridge at ev_waterfall_vault
            if (dWaterfall < 140.0) basin = Math.max(basin, 76 + (1.0 - smoothstep01(dWaterfall / 140.0)) * 14.0);
            basin = Math.min(96, basin);
            double ridge = 1.0 - Math.abs(fbm2D(blockX * 0.008 - 3.3, blockZ * 0.008 + 9.1, 2));
            double volcano = Math.min(122, 84 + ridge * 24.0 + mediumNoise * 9.0 + detailNoise * 3.0);
            double twinWarp = fbm2D(blockX * 0.0038 + 71.0, blockZ * 0.0038 + 19.0, 3) * 40.0;
            double toVolcano = smoothstep01(((-1220.0 + twinWarp) - blockX + 60.0) / 120.0);   // 0 = basin, 1 = volcano
            double inland = basin + (volcano - basin) * toVolcano;
            height = Math.max(height, coastProfile(seaFloor, inland, dEmber, COAST_EMBER));
        }

        // --- Starlight Strand (south-east): one shared height field for the blue and pink halves ---
        if (dStar > -SHELF) {
            double inland = 76 + mediumNoise * 14.0 + detailNoise * 4.0;
            double dRift = Math.hypot(blockX - 1544.0, blockZ - 1576.0);
            if (dRift < 96.0) inland += (78 - inland) * (1.0 - smoothstep01(dRift / 96.0));
            height = Math.max(height, coastProfile(seaFloor, Math.min(102, inland), dStar, COAST_STARLIGHT));
        }

        return OptionalInt.of((int) Math.round(height));
    }

    /**
     * The Slime Sea's floor {@code offshore} blocks out from the nearest coast: a shallow shelf by the shore (about
     * 9 blocks of water) that slopes down to a deep floor (24-34 blocks) in the open straits, as SR2's sea darkens
     * away from every island. The distance is bent by noise so the depth contours wander in lobes and tongues
     * instead of running parallel to the coast, and a fine ripple keeps the bed from reading as flat terraces.
     */
    static double seaBed(double x, double z, double offshore) {
        double bend = fbm2D(x * 0.0085 + 5.3, z * 0.0085 - 8.1, 3) * 34.0 + fbm2D(x * 0.021 - 2.7, z * 0.021 + 6.4, 2) * 9.0;
        double t = smoothstep01((Math.max(0.0, offshore) - SHELF + bend) / 130.0);
        double shore = 51.0 + fbm2D(x * 0.012, z * 0.012, 2) * 3.0;
        double deep = SEA_LEVEL - 29.0 - fbm2D(x * 0.0032 + 3.9, z * 0.0032 - 1.4, 2) * 6.0;
        double ripple = fbm2D(x * 0.055 + 1.1, z * 0.055 - 4.2, 2) * 1.3;
        return shore + (deep - shore) * t + ripple;
    }

    /**
     * Height of a land mass at signed coast distance {@code d} (positive inland): sea floor out on the
     * shelf, then a smooth climb across {@code coastWidth} blocks to the inland height. The beach (sea
     * level) falls a little inside the coastline, so every island gets a natural shore instead of a wall.
     */
    private static double coastProfile(double seaFloor, double inland, double d, double coastWidth) {
        double t = smoothstep01((d + SHELF) / coastWidth);
        return seaFloor + (inland - seaFloor) * t;
    }

    /** Smoothstep in [0, 1]; shared with the height shaper for the core-edge blend. */
    public static double smoothstep(double x) {
        return smoothstep01(x);
    }

    /** Ember Valley's east coastline: -590 in the south easing to -660 north of z=-600 (was a 70-block jump). */
    private static double emberEastBound(int blockZ) {
        return -590.0 - 70.0 * smoothstep01((-blockZ - 570.0) / 60.0);
    }

    private static int lerpInt(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }

    private static double smoothstep01(double x) {
        double c = Math.max(0.0, Math.min(1.0, x));
        return c * c * (3.0 - 2.0 * c);
    }

    public static double fbm2D(double x, double z, int octaves) {
        double sum = 0.0;
        double amp = 0.5;
        double freq = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * valueNoise2D(x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.03;
        }
        return norm > 0.0 ? (sum / norm) * 2.0 - 1.0 : 0.0;
    }

    private static double valueNoise2D(double x, double z) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        double ux = quintic(fx);
        double uz = quintic(fz);
        double n00 = hash01(ix, iz);
        double n10 = hash01(ix + 1, iz);
        double n01 = hash01(ix, iz + 1);
        double n11 = hash01(ix + 1, iz + 1);
        double nx0 = n00 + (n10 - n00) * ux;
        double nx1 = n01 + (n11 - n01) * ux;
        return nx0 + (nx1 - nx0) * uz;
    }

    private static double quintic(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double hash01(int x, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return (double) (h & 0xFFFFFFL) / (double) 0xFFFFFFL;
    }
}
