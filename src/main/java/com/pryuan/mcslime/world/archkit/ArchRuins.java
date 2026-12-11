package com.pryuan.mcslime.world.archkit;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Overworld ancient ruins built from the arch kit (genealogy 1: weathered ruins). Sites are planned per 128-block
 * cell from the world seed and the zone kits' raw terrain only, so every chunk a ruin crosses agrees on where it
 * stands and how high; each chunk's decoration then builds the ruins that reach it through a {@link ClipSink}.
 * <ul>
 *   <li>Every island zone: about one cell in three holds a gate, a colonnade, or (rarer) an ancient portal seat with
 *       its gate and four pillars, on ground flat enough for it and away from the story set pieces.</li>
 *   <li>Rainbow Fields' north-west highland: its own denser grid of gates and colonnades.</li>
 *   <li>Rainbow Fields' western ravine: one weathered two-span arch bridge.</li>
 * </ul>
 * Palettes follow the zone: overgrown ruins in Rainbow Fields and Starlight Strand, scorched blackstone in Ember
 * Valley, bare weathered stone in Powderfall (its snow layer settles on top).
 */
public final class ArchRuins {
    private ArchRuins() {}

    static final int CELL = 128;
    /** Largest horizontal reach of a site from its centre (the portal seat with its gate behind). */
    static final int REACH = 26 + 8;
    /** How far past its {@code reach} a site writes: the terrace eases out 4 further, the leaf clearing 8. */
    static final int MARGIN = 8;
    /** How far past a ruin's cleared ground its trees are taken out whole (a crown's reach from its trunk). */
    static final int CROWN = 5;

    public enum Kind { GATE, COLONNADE, SEAT, BRIDGE }

    /** A planned ruin: centre, first air layer {@code y}, facing, salt and the palette of its zone. */
    public record Site(Kind kind, int x, int y, int z, Direction front, long salt, ArchKit.Palette palette, int reach) {
        public void build(ArchSink s) {
            clearGrowth(s);
            if (kind != Kind.BRIDGE) terrace(s);
            switch (kind) {
                case GATE -> {
                    // the site centre is the gate's middle layer (d = 2)
                    Direction back = front.getOpposite();
                    ArchKit.archGate(new ArchKit.Frame(s, x - back.getStepX() * 2, y, z - back.getStepZ() * 2, front), palette, salt);
                }
                case COLONNADE -> ArchKit.pillarCluster(s, x, y, z, 3 + (int) (ArchKit.hash(x, 1, z, salt) * 3),
                        6.5 + ArchKit.hash(x, 2, z, salt) * 2, palette, salt);
                case SEAT -> {
                    Direction back = front.getOpposite();
                    ArchKit.portalPlinth(s, x, y, z, palette, salt);
                    ArchKit.archGate(new ArchKit.Frame(s, x + back.getStepX() * 16, y, z + back.getStepZ() * 16, front), palette, salt + 1);
                    int[][] pil = {{8, 8}, {-8, 8}, {8, -8}, {-8, -8}};
                    for (int i = 0; i < 4; i++) {
                        boolean broken = palette.weathered() && ArchKit.hash(i, 9, 0, salt) < 0.5;
                        ArchKit.pillar(s, x + pil[i][0], y, z + pil[i][1], 12 + (int) (ArchKit.hash(i, 8, 0, salt) * 2), palette, broken, salt + 13 + i);
                    }
                }
                case BRIDGE -> ArchKit.ruinBridge(new ArchKit.Frame(s, x, y, z, front), palette, salt);
            }
            if (kind != Kind.BRIDGE) dress(s);
        }

        /** Natural top solid block of a column between y - 16 and y + 16 (plants and snow skipped), or y - 17. */
        int groundAt(ArchSink s, int cx, int cz) {
            for (int yy = y + 16; yy >= y - 16; yy--) {
                var st = s.get(cx, yy, cz);
                if (!st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty()) return yy;
            }
            return y - 17;
        }

        /**
         * Sets the ruin into the land: inside the footprint the ground is levelled to the ruin's floor (filled up
         * with the column's own soil and surface, or cut down), and over the next 7 blocks it eases back to the
         * natural ground, so foundations sink into a low mound or a shallow cut instead of standing on bare stone.
         */
        void terrace(ArchSink s) {
            int r0 = reach - 3, rr = r0 + 7;
            for (int dx = -rr; dx <= rr; dx++)
                for (int dz = -rr; dz <= rr; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r > rr || !s.covers(x + dx, z + dz)) continue;
                    int cx = x + dx, cz = z + dz, g = groundAt(s, cx, cz);
                    if (g < y - 16) continue;
                    double t = r <= r0 ? 0 : (r - r0) / (rr - r0);
                    t = t * t * (3 - 2 * t);
                    // ease from the floor to the natural ground; never step a column a single block off its neighbours
                    int target = (int) Math.round((y - 1) + (g - (y - 1)) * t);
                    if (Math.abs(target - g) <= 1 && t > 0.5) continue;
                    var surface = s.get(cx, g, cz);
                    var soil = s.get(cx, g - 1, cz);
                    if (soil.isAir() || !soil.getFluidState().isEmpty() || soil.canBeReplaced()) soil = surface;
                    if (g < target) {
                        for (int yy = g; yy < target; yy++) s.set(cx, yy, cz, soil);
                        s.set(cx, target, cz, surface);
                    } else if (g > target) {
                        // the grass, flowers and snow on the old surface go with it (they used to hang where the ground was)
                        for (int yy = g + 2; yy > g; yy--) {
                            var above = s.get(cx, yy, cz);
                            if (!above.isAir() && above.canBeReplaced() && above.getFluidState().isEmpty())
                                s.set(cx, yy, cz, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                        // a cut through a cave roof lands in the cave's air: the surface block would hang there, so the
                        // cut just opens the roof instead
                        boolean hollow = s.get(cx, target, cz).isAir();
                        for (int yy = g; yy > target; yy--) s.set(cx, yy, cz, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        if (!hollow) s.set(cx, target, cz, surface);
                    }
                }
        }

        /**
         * Ground dressing round the ruin: trodden coarse earth, moss and gravel patches, fallen stones, ferns and
         * tall grass against the walls (green country only), and moss on the ruin's own top surfaces.
         */
        void dress(ArchSink s) {
            int rr = reach + 3;
            boolean green = palette.overgrown();
            for (int dx = -rr; dx <= rr; dx++)
                for (int dz = -rr; dz <= rr; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r > rr || !s.covers(x + dx, z + dz)) continue;
                    int cx = x + dx, cz = z + dz;
                    double h = ArchKit.hash(cx, 5, cz, salt), h2 = ArchKit.hash(cx, 6, cz, salt);
                    // the ruin's own top: moss and the odd bush on the highest stone of the column
                    int top = Integer.MIN_VALUE;
                    for (int yy = y + 22; yy >= y; yy--) if (!s.get(cx, yy, cz).isAir()) { top = yy; break; }
                    if (green && top > y + 1) {
                        var st = s.get(cx, top, cz);
                        if (st.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO)) {
                            if (h < 0.28) s.set(cx, top + 1, cz, net.minecraft.world.level.block.Blocks.MOSS_CARPET.defaultBlockState());
                            else if (h < 0.34) s.set(cx, top + 1, cz, net.minecraft.world.level.block.Blocks.AZALEA_LEAVES.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                        }
                        continue;
                    }
                    // the ground around it
                    int g = groundAt(s, cx, cz);
                    if (g < y - 16 || !s.get(cx, g + 1, cz).isAir()) continue;
                    var ground = s.get(cx, g, cz);
                    boolean soil = ground.is(net.minecraft.tags.BlockTags.DIRT) || ground.is(net.minecraft.tags.BlockTags.SAND)
                            || ground.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || ground.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD);
                    if (!soil) {
                        // the ruin's own paving: grass and moss creep over it in green country
                        if (green && g >= y - 2 && h < 0.22)
                            s.set(cx, g + 1, cz, (h2 < 0.6 ? net.minecraft.world.level.block.Blocks.MOSS_CARPET
                                    : net.minecraft.world.level.block.Blocks.SHORT_GRASS).defaultBlockState());
                        continue;
                    }
                    double near = 1 - Math.min(1, r / rr);
                    // fallen stones lie in heaps (one 4x4 patch in three), mostly slabs, thickest against the walls
                    boolean heap = ArchKit.hash(cx >> 2, 7, cz >> 2, salt) < 0.34;
                    if (heap && r < reach && h < 0.30 * near + 0.04) {
                        s.set(cx, g + 1, cz, h2 < 0.7 ? ArchKit.slab(palette.mid(), net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
                                : ArchKit.weather(palette, palette.mid(), palette.mid().full(), cx, g + 1, cz, salt));
                    } else if (green && r < reach && h < 0.12 * near + 0.02) {
                        // a trodden patch: moss, the odd coarse earth or gravel
                        s.set(cx, g, cz, (h2 < 0.6 ? net.minecraft.world.level.block.Blocks.MOSS_BLOCK
                                : h2 < 0.85 ? net.minecraft.world.level.block.Blocks.COARSE_DIRT : net.minecraft.world.level.block.Blocks.GRAVEL).defaultBlockState());
                    } else if (green && h < 0.55 * near + 0.05) {
                        s.set(cx, g + 1, cz, (h2 < 0.35 ? net.minecraft.world.level.block.Blocks.FERN : h2 < 0.75
                                ? net.minecraft.world.level.block.Blocks.SHORT_GRASS : net.minecraft.world.level.block.Blocks.MOSS_CARPET).defaultBlockState());
                    } else if (!green && heap && h < 0.18 * near + 0.02) {
                        s.set(cx, g, cz, palette.name().equals("ruin_ember")
                                ? (h2 < 0.5 ? net.minecraft.world.level.block.Blocks.BLACKSTONE : net.minecraft.world.level.block.Blocks.GRAVEL).defaultBlockState()
                                : net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState());
                    }
                }
        }

        /**
         * Clears trees and plants from the footprint (the zone kits draw groves the raw terrain query cannot see):
         * logs, leaves and plants from the ground up, so no ruin stands half inside a canopy.
         */
        void clearGrowth(ArchSink s) {
            int r = kind == Kind.BRIDGE ? 0 : reach - 2;
            // trunks go out to CROWN past the plants, and leaves a crown further still: a trunk cut at r used to leave
            // its crown floating just outside (a tree standing further out only loses the leaves leaning over the ruin)
            int rt = kind == Kind.BRIDGE ? 0 : r + CROWN, rl = kind == Kind.BRIDGE ? 0 : rt + CROWN;
            for (int dx = -rl; dx <= rl; dx++)
                for (int dz = -rl; dz <= rl; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > rl * rl) continue;
                    boolean inner = d2 <= r * r, trunks = d2 <= rt * rt;
                    for (int yy = y - 3; yy <= y + 32; yy++) {
                        var st = s.get(x + dx, yy, z + dz);
                        if (st.isAir()) continue;
                        boolean tree = (trunks && st.is(net.minecraft.tags.BlockTags.LOGS)) || st.is(net.minecraft.tags.BlockTags.LEAVES)
                                || st.is(net.minecraft.world.level.block.Blocks.VINE) || st.getBlock() instanceof net.minecraft.world.level.block.GrowingPlantBlock;
                        if (tree || (inner && yy >= y && st.canBeReplaced() && st.getFluidState().isEmpty()))
                            s.set(x + dx, yy, z + dz, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
        }

        /**
         * True when any part of the site reaches the chunk: the ruin, and the ground it eases back into the land
         * ({@link #terrace} reaches {@link #MARGIN} past {@code reach}). Using {@code reach} alone left the terrace cut
         * off at a chunk border in a straight, vertical step.
         */
        public boolean reaches(int chunkX, int chunkZ) {
            int r = reach + MARGIN;
            return ClipSink.reaches(chunkX, chunkZ, x - r, z - r, x + r, z + r);
        }
    }

    private static volatile long cachedSeed = Long.MIN_VALUE;
    private static final Map<Long, List<Site>> CELLS = new ConcurrentHashMap<>();

    /** Every planned site whose footprint may reach chunk (cx, cz). */
    public static List<Site> sitesNear(long seed, int chunkX, int chunkZ) {
        int bx = chunkX << 4, bz = chunkZ << 4;
        int c0x = Math.floorDiv(bx - REACH, CELL), c1x = Math.floorDiv(bx + 15 + REACH, CELL);
        int c0z = Math.floorDiv(bz - REACH, CELL), c1z = Math.floorDiv(bz + 15 + REACH, CELL);
        List<Site> out = new ArrayList<>();
        for (int i = c0x; i <= c1x; i++)
            for (int j = c0z; j <= c1z; j++)
                for (Site s : cell(seed, i, j)) if (s.reaches(chunkX, chunkZ)) out.add(s);
        return out;
    }

    /** The sites planned in one cell (cached per seed). */
    static List<Site> cell(long seed, int ci, int cj) {
        if (seed != cachedSeed) {
            synchronized (ArchRuins.class) {
                if (seed != cachedSeed) {
                    CELLS.clear();
                    cachedSeed = seed;
                }
            }
        }
        return CELLS.computeIfAbsent(((long) ci << 32) ^ (cj & 0xffffffffL), k -> plan(seed, ci, cj));
    }

    /** All sites planned in the cells within {@code radius} cells of (x, z) (dev capture and census). */
    public static List<Site> sitesAround(long seed, int x, int z, int radius) {
        List<Site> out = new ArrayList<>();
        int ci = Math.floorDiv(x, CELL), cj = Math.floorDiv(z, CELL);
        for (int i = ci - radius; i <= ci + radius; i++)
            for (int j = cj - radius; j <= cj + radius; j++)
                out.addAll(cell(seed, i, j));
        return out;
    }

    static double h(long seed, int i, int j, int k) {
        return ArchKit.hash(i, k, j, seed ^ 0xA2C4L);
    }

    private static List<Site> plan(long seed, int ci, int cj) {
        List<Site> out = new ArrayList<>();
        int ox = ci * CELL, oz = cj * CELL;
        TerrainKits.RainbowFields rf = ArchipelagoTerrain.rainbow();
        // Rainbow Fields' highland ruins
        if (rf != null) {
            rf.ruinSites(ox, oz, ox + CELL - 1, oz + CELL - 1, (x, z, gate, turn) -> {
                int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
                Site s = site(gate ? Kind.GATE : Kind.COLONNADE, ix, iz, Direction.from2DDataValue((int) (turn * 4)),
                        seed ^ (ix * 31L + iz * 17L));
                if (s != null) out.add(s);
            });
            // the ravine bridge, planned in the cell that holds its centre
            double[] b = rf.ruinBridgeSite();
            if (b != null && Math.floorDiv((int) Math.floor(b[0]), CELL) == ci && Math.floorDiv((int) Math.floor(b[1]), CELL) == cj) {
                Site s = bridge(seed, b);
                if (s != null) out.add(s);
            }
        }
        // one scattered ruin in about a third of the cells, on every island zone
        if (h(seed, ci, cj, 0) < 0.36) {
            int x = ox + 24 + (int) (h(seed, ci, cj, 1) * (CELL - 48)), z = oz + 24 + (int) (h(seed, ci, cj, 2) * (CELL - 48));
            double k = h(seed, ci, cj, 3);
            Kind kind = k < 0.2 ? Kind.SEAT : k < 0.6 ? Kind.GATE : Kind.COLONNADE;
            boolean onHighland = rf != null && rf.nearHighland(x, z);
            if (!onHighland) {
                Site s = site(kind, x, z, Direction.from2DDataValue((int) (h(seed, ci, cj, 4) * 4)), seed ^ (ci * 0x9E37L + cj * 0x7F4AL));
                if (s != null) out.add(s);
            }
        }
        return out;
    }

    static ArchKit.Palette paletteFor(TerrainKits.Zone zone) {
        return switch (zone) {
            case EMBER_VALLEY -> ArchKit.ruinEmber();
            case POWDERFALL_BLUFFS -> ArchKit.ruinFrost();
            default -> ArchKit.ruin();
        };
    }

    /** Checks a site's ground: one zone, no water, flat to within {@code tol}; returns null when it does not fit. */
    static Site site(Kind kind, int x, int z, Direction front, long salt) {
        int reach = switch (kind) { case GATE -> 12; case COLONNADE -> 14; case SEAT -> 22; case BRIDGE -> 20; };
        int tol = kind == Kind.SEAT ? 3 : 5;
        TerrainKits.Zone zone = ArchipelagoTerrain.kitZone(x, z);
        if (zone == null || ArchipelagoTerrain.nearSetPiece(x, z, reach + 30)) return null;
        TerrainKits.RainbowFields rf = ArchipelagoTerrain.rainbow();
        if (zone == TerrainKits.Zone.RAINBOW_FIELDS && rf != null && !rf.clearOfLayout(x, z, reach)) return null;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        double sampleR = kind == Kind.SEAT ? 18 : reach - 2;
        for (double rr : new double[]{0, sampleR * 0.5, sampleR})
            for (int k = 0; k < (rr == 0 ? 1 : 8); k++) {
                double a = k * Math.PI / 4;
                int sx = x + (int) Math.round(Math.cos(a) * rr), sz = z + (int) Math.round(Math.sin(a) * rr);
                if (ArchipelagoTerrain.kitZone(sx, sz) != zone) return null;
                int g = ArchipelagoTerrain.kitGround(sx, sz);
                if (g == Integer.MIN_VALUE) return null;
                lo = Math.min(lo, g);
                hi = Math.max(hi, g);
                if (hi - lo > tol) return null;
            }
        // stand on the middle of the ground range: terrace() cuts the high side down and banks the low side up
        return new Site(kind, x, (lo + hi + 1) / 2 + 1, z, front, salt, paletteFor(zone), reach);
    }

    /** The ravine bridge: both banks owned and level enough, the ravine floor at least 7 below the deck. */
    static Site bridge(long seed, double[] b) {
        int x0 = (int) Math.floor(b[0]), z0 = (int) Math.floor(b[1]);
        boolean prefX = Math.abs(b[2]) >= Math.abs(b[3]);
        // the ravine's mid point can sit on a wide pool: look outward ring by ring for the nearest crossing whose
        // banks are both dry, trying the crossing's own axis first
        for (int ring = 0; ring <= 72; ring += 4)
            for (int dx = -ring; dx <= ring; dx += 4)
                for (int dz = -ring; dz <= ring; dz += 4) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    for (boolean alongX : new boolean[]{prefX, !prefX}) {
                        Site s = bridgeAt(seed, x0 + dx, z0 + dz, alongX);
                        if (s != null) return s;
                    }
                }
        return null;
    }

    private static Site bridgeAt(long seed, int x, int z, boolean alongX) {
        // frame a runs across the ravine: front SOUTH puts a on +x, front EAST puts a on -z
        Direction front = alongX ? Direction.SOUTH : Direction.EAST;
        int hi = Integer.MIN_VALUE, lo = Integer.MAX_VALUE;
        for (int u : new int[]{-18, -15, 15, 18})
            for (int d : new int[]{-4, 0, 4}) {
                int sx = alongX ? x + u : x + d, sz = alongX ? z + d : z + u;
                int g = ArchipelagoTerrain.kitGround(sx, sz);
                if (g == Integer.MIN_VALUE) return null;
                hi = Math.max(hi, g);
                lo = Math.min(lo, g);
            }
        if (hi - lo > 6) return null;
        // the middle must be a real gap: water, or ground well below the banks
        int mid = ArchipelagoTerrain.kitGround(x, z);
        if (mid != Integer.MIN_VALUE && mid > hi - 6) return null;
        TerrainKits.Zone zone = ArchipelagoTerrain.kitZone(x, z);
        return new Site(Kind.BRIDGE, x, hi + 1, z, front, seed ^ 0xB81D6EL, paletteFor(zone == null ? TerrainKits.Zone.RAINBOW_FIELDS : zone), 22);
    }

    /** Decoration feature: builds the parts of every planned ruin that reach the decorated chunk. */
    public record RuinFeature() implements net.minecraft.world.level.levelgen.feature.Feature {
        public static final MapCodec<RuinFeature> CODEC = MapCodec.unit(RuinFeature::new);

        @Override
        public MapCodec<? extends net.minecraft.world.level.levelgen.feature.Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!ArchipelagoTerrain.isBound()) return false;
            int cx = origin.getX() >> 4, cz = origin.getZ() >> 4;
            List<Site> sites = sitesNear(level.getSeed(), cx, cz);
            if (sites.isEmpty()) return false;
            ClipSink sink = new ClipSink(level, cx, cz, false);
            for (Site s : sites) s.build(sink);
            return sink.written() > 0;
        }
    }
}
