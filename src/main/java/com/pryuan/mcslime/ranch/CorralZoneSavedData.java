package com.pryuan.mcslime.ranch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Per-dimension SavedData storing player-defined Corral Zones (arbitrary Polygons 3-12 vertices OR Circles)
 * per Partner's docs/collab/machines_plan.md §3.
 * Enforces real server-side barrier physics for Slimes and Tarr (with SR2 jump-over rules & 1s VacPack pass-through).
 */
public class CorralZoneSavedData extends SavedData {
    public record Vertex2D(double x, double z) {
        public static final Codec<Vertex2D> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.DOUBLE.fieldOf("x").forGetter(Vertex2D::x),
                Codec.DOUBLE.fieldOf("z").forGetter(Vertex2D::z)
        ).apply(inst, Vertex2D::new));
    }

    public record CorralZone(
            String id,
            boolean circle,
            List<Vertex2D> vertices,
            double centerX,
            double centerZ,
            double radius,
            double baseY,
            boolean highWalls,
            boolean airNet,
            boolean solarShield,
            int tierLevel,
            int wallLevel,
            boolean incinerator,
            int buildFlags,
            int elderStored
    ) {
        /** buildFlags bits: the corral turned into a Pond / Coop, Coop's upgrades, and minimal Decor Mode. */
        public static final int POND = 1, COOP = 2, SPRING_GRASS = 4, VITAMIZER = 8, ELDER_COLLECTOR = 16, DECOR_MODE = 32;

        public CorralZone(String id, boolean circle, List<Vertex2D> vertices, double centerX, double centerZ, double radius,
                          double baseY, boolean highWalls, boolean airNet, boolean solarShield, int tierLevel, int wallLevel) {
            this(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, solarShield, tierLevel, wallLevel, false, 0, 0);
        }

        public boolean has(int flag) { return (buildFlags & flag) != 0; }
        public boolean pond() { return has(POND); }
        public boolean coop() { return has(COOP); }
        public boolean decorMode() { return has(DECOR_MODE); }
        /** A corral can be only one kind of building: plain, Incinerator, Pond or Coop. */
        public boolean isPlainCorral() { return !incinerator && !pond() && !coop(); }

        public CorralZone withFlag(int flag, boolean on) {
            int f = on ? (buildFlags | flag) : (buildFlags & ~flag);
            if (flag == COOP && !on) f &= ~(SPRING_GRASS | VITAMIZER | ELDER_COLLECTOR);
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, solarShield, tierLevel, effectiveWallLevel(), incinerator, f, elderStored);
        }

        public CorralZone withElderStored(int n) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, solarShield, tierLevel, effectiveWallLevel(), incinerator, buildFlags, Math.max(0, n));
        }

        public static final Codec<CorralZone> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("id").forGetter(CorralZone::id),
                Codec.BOOL.fieldOf("circle").forGetter(CorralZone::circle),
                Vertex2D.CODEC.listOf().fieldOf("vertices").forGetter(CorralZone::vertices),
                Codec.DOUBLE.fieldOf("cx").forGetter(CorralZone::centerX),
                Codec.DOUBLE.fieldOf("cz").forGetter(CorralZone::centerZ),
                Codec.DOUBLE.fieldOf("radius").forGetter(CorralZone::radius),
                Codec.DOUBLE.fieldOf("base_y").forGetter(CorralZone::baseY),
                Codec.BOOL.fieldOf("high_walls").forGetter(CorralZone::highWalls),
                Codec.BOOL.fieldOf("air_net").forGetter(CorralZone::airNet),
                Codec.BOOL.fieldOf("solar_shield").forGetter(CorralZone::solarShield),
                Codec.INT.fieldOf("tier").forGetter(CorralZone::tierLevel),
                Codec.INT.optionalFieldOf("wall_level", 0).forGetter(CorralZone::wallLevel),
                Codec.BOOL.optionalFieldOf("incinerator", false).forGetter(CorralZone::incinerator),
                Codec.INT.optionalFieldOf("build_flags", 0).forGetter(CorralZone::buildFlags),
                Codec.INT.optionalFieldOf("elder_stored", 0).forGetter(CorralZone::elderStored)
        ).apply(inst, CorralZone::new));

        /** Wall upgrade level 1..3 (old saves: highWalls -> 2). */
        public int effectiveWallLevel() {
            if (wallLevel > 0) return Math.min(MAX_WALL_LEVEL, wallLevel);
            return highWalls ? 2 : 1;
        }

        /** Wall height in blocks per level: 2 / 3.5 / 5 (winged slimes hop over 2-block walls). */
        public double wallHeight() {
            return wallHeightAt(effectiveWallLevel());
        }

        /**
         * Wall height at a given wall level. SR2 coops and ponds have low fences: a coop is knee-high
         * (1.3 / 2.2 / 3 with High Walls), a pond only has a low stone rim with a 1-block laser.
         */
        public double wallHeightAt(int level) {
            if (pond()) return level >= 3 ? 2.0 : level == 2 ? 1.5 : 1.0;
            if (coop()) return level >= 3 ? 3.0 : level == 2 ? 2.2 : 1.3;
            return switch (level) {
                case 2 -> 3.5;
                case 3 -> 5.0;
                default -> 2.0;
            };
        }

        public CorralZone withWallLevel(int level) {
            int lv = Math.max(1, Math.min(MAX_WALL_LEVEL, level));
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, lv >= 2, airNet, solarShield, tierLevel, lv, incinerator, buildFlags, elderStored);
        }

        public CorralZone withAirNet(boolean on) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, on, solarShield, tierLevel, effectiveWallLevel(), incinerator, buildFlags, elderStored);
        }

        public CorralZone withSolarShield(boolean on) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, on, tierLevel, effectiveWallLevel(), incinerator, buildFlags, elderStored);
        }

        public CorralZone withIncinerator(boolean on) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, solarShield, tierLevel, effectiveWallLevel(), on, buildFlags, elderStored);
        }

        /** Emeralds spent on this corral's upgrades (refund base when removing). */
        public int upgradeValue() {
            int v = 0;
            for (int lv = 2; lv <= effectiveWallLevel(); lv++) v += wallUpgradeCost(lv);
            if (airNet) v += AIR_NET_COST;
            if (solarShield) v += SOLAR_SHIELD_COST;
            if (incinerator) v += INCINERATOR_COST;
            if (pond()) v += POND_COST;
            if (coop()) v += COOP_COST;
            if (has(SPRING_GRASS)) v += SPRING_GRASS_COST;
            if (has(VITAMIZER)) v += VITAMIZER_COST;
            if (has(ELDER_COLLECTOR)) v += ELDER_COLLECTOR_COST;
            return v;
        }

        /** Middle of the corral (circle centre, or the polygon's vertex average). */
        public double midX() {
            return circle ? centerX : vertices.stream().mapToDouble(Vertex2D::x).average().orElse(centerX);
        }

        public double midZ() {
            return circle ? centerZ : vertices.stream().mapToDouble(Vertex2D::z).average().orElse(centerZ);
        }

        public static CorralZone polygon(List<Vertex2D> verts, double baseY, int tier, boolean highWalls, boolean airNet, boolean solarShield) {
            return new CorralZone(UUID.randomUUID().toString(), false, List.copyOf(verts), 0, 0, 0, baseY, highWalls, airNet, solarShield, tier, highWalls ? 2 : 1);
        }

        public static CorralZone circle(double cx, double cz, double radius, double baseY, int tier, boolean highWalls, boolean airNet, boolean solarShield) {
            return new CorralZone(UUID.randomUUID().toString(), true, List.of(), cx, cz, radius, baseY, highWalls, airNet, solarShield, tier, highWalls ? 2 : 1);
        }
    }

    // ---- Corral upgrades (paid from the Emerald Pouch) ----
    public static final int MAX_WALL_LEVEL = 3;
    public static final int AIR_NET_COST = 30;
    public static final int SOLAR_SHIELD_COST = 25;
    /** Turning a corral into an Incinerator space (central incinerator + ember floor). */
    public static final int INCINERATOR_COST = 35;
    /** SR2 prices / 10: Pond 450, Coop 250, Spring Grass 600, Vitamizer 700, Elder Collector 1300. */
    public static final int POND_COST = 45, COOP_COST = 25, SPRING_GRASS_COST = 60, VITAMIZER_COST = 70, ELDER_COLLECTOR_COST = 130;

    /** The Coop / Pond / Incinerator corral containing (x, z) near height y, or null. */
    public static @org.jetbrains.annotations.Nullable CorralZone zoneAt(ServerLevel level, double x, double y, double z,
                                                                       java.util.function.Predicate<CorralZone> kind) {
        for (CorralZone zn : get(level).zones) {
            if (!kind.test(zn) || !isInsideHorizontally(zn, x, z)) continue;
            if (y >= zn.baseY() - 6 && y <= zn.baseY() + zn.wallHeight() + 6) return zn;
        }
        return null;
    }

    public static int wallUpgradeCost(int toLevel) {
        return toLevel == 2 ? 20 : (toLevel == 3 ? 40 : 0);
    }

    public record BarrierResult(boolean blocked, double newX, double newZ, double newVx, double newVz) {}

    public static final Codec<CorralZoneSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            CorralZone.CODEC.listOf().fieldOf("zones").forGetter(d -> d.zones)
    ).apply(inst, zones -> {
        CorralZoneSavedData data = new CorralZoneSavedData();
        data.zones.addAll(zones);
        return data;
    }));

    public static final SavedDataType<CorralZoneSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("corral_zones"),
            CorralZoneSavedData::new,
            CODEC
    );

    private final List<CorralZone> zones = new ArrayList<>();

    public static CorralZoneSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<CorralZone> getZones() {
        return Collections.unmodifiableList(zones);
    }

    public void addZone(CorralZone zone) {
        zones.add(zone);
        setDirty();
    }

    public java.util.Optional<CorralZone> find(String id) {
        return zones.stream().filter(z -> z.id().equals(id)).findFirst();
    }

    public void replaceZone(CorralZone zone) {
        for (int i = 0; i < zones.size(); i++) {
            if (zones.get(i).id().equals(zone.id())) {
                zones.set(i, zone);
                setDirty();
                return;
            }
        }
    }

    /** Horizontal distance from (x, z) to the corral's wall line (0 on the wall). */
    public static double distanceToWall(CorralZone zone, double x, double z) {
        if (zone.circle()) {
            return Math.abs(Math.hypot(x - zone.centerX(), z - zone.centerZ()) - zone.radius());
        }
        double best = Double.MAX_VALUE;
        List<Vertex2D> v = zone.vertices();
        for (int i = 0; i < v.size(); i++) {
            Vertex2D a = v.get(i), b = v.get((i + 1) % v.size());
            double ex = b.x() - a.x(), ez = b.z() - a.z();
            double len2 = ex * ex + ez * ez;
            double t = len2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((x - a.x()) * ex + (z - a.z()) * ez) / len2));
            best = Math.min(best, Math.hypot(x - (a.x() + ex * t), z - (a.z() + ez * t)));
        }
        return best;
    }

    public boolean removeZone(String id) {
        boolean removed = zones.removeIf(z -> z.id().equals(id));
        if (removed) setDirty();
        return removed;
    }

    public static double maxPolygonAreaForTier(int tier) {
        return switch (Math.max(1, Math.min(3, tier))) {
            case 1 -> 49.0;   // 7x7
            case 2 -> 121.0;  // 11x11
            default -> 225.0; // 15x15
        };
    }

    public static double maxCircleRadiusForTier(int tier) {
        return switch (Math.max(1, Math.min(3, tier))) {
            case 1 -> 4.0;
            case 2 -> 6.0;
            default -> 8.5;
        };
    }

    /** Shoelace formula for polygon area in square blocks. */
    public static double polygonArea(List<Vertex2D> verts) {
        int n = verts.size();
        if (n < 3) return 0.0;
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            Vertex2D a = verts.get(i);
            Vertex2D b = verts.get((i + 1) % n);
            sum += (a.x() * b.z()) - (b.x() * a.z());
        }
        return Math.abs(sum) * 0.5;
    }

    /** Checks if any non-adjacent edges of the polygon intersect. */
    public static boolean isSelfIntersecting(List<Vertex2D> verts) {
        int n = verts.size();
        if (n < 4) return false;
        for (int i = 0; i < n; i++) {
            Vertex2D a1 = verts.get(i);
            Vertex2D a2 = verts.get((i + 1) % n);
            for (int j = i + 2; j < n; j++) {
                if (i == 0 && j == n - 1) continue; // adjacent wrap
                Vertex2D b1 = verts.get(j);
                Vertex2D b2 = verts.get((j + 1) % n);
                if (segmentsIntersect(a1.x(), a1.z(), a2.x(), a2.z(), b1.x(), b1.z(), b2.x(), b2.z())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean segmentsIntersect(double ax, double az, double bx, double bz,
                                             double cx, double cz, double dx, double dz) {
        double d1 = cross(cx, cz, dx, dz, ax, az);
        double d2 = cross(cx, cz, dx, dz, bx, bz);
        double d3 = cross(ax, az, bx, bz, cx, cz);
        double d4 = cross(ax, az, bx, bz, dx, dz);
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0))
                && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
    }

    private static double cross(double ax, double az, double bx, double bz, double px, double pz) {
        return (bx - ax) * (pz - az) - (bz - az) * (px - ax);
    }

    // ------------------------------------------------------------------ terrain following
    /** Post positions: the polygon's vertices, or evenly spaced points on the circle. */
    public static List<Vertex2D> postPoints(CorralZone zone) {
        if (!zone.circle()) return zone.vertices();
        int count = Math.max(10, Math.min(20, (int) Math.ceil(2.0 * Math.PI * zone.radius() / 2.2)));
        List<Vertex2D> pts = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double ang = (2.0 * Math.PI * i) / count;
            pts.add(new Vertex2D(zone.centerX() + Math.cos(ang) * zone.radius(), zone.centerZ() + Math.sin(ang) * zone.radius()));
        }
        return pts;
    }

    /** Top of the ground (first solid block or fluid going down) at (x, z), searched within 8 blocks of refY. */
    public static double groundY(BlockGetter level, double x, double z, double refY) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        int start = (int) Math.floor(refY) + 8;
        for (int y = start; y >= (int) Math.floor(refY) - 8; y--) {
            BlockPos below = new BlockPos(bx, y - 1, bz);
            BlockPos at = new BlockPos(bx, y, bz);
            var belowState = level.getBlockState(below);
            var atState = level.getBlockState(at);
            // Ignore DynamicZoneBlock towers mounted on corral posts so the post never gets lifted onto the tower!
            boolean belowSolid = (!(belowState.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock)
                    && !(belowState.getBlock() instanceof com.pryuan.mcslime.block.IncineratorBlock)
                    && !(belowState.getBlock() instanceof com.pryuan.mcslime.block.AshLayerBlock)   // ash piles never raise the corral
                    && !belowState.getCollisionShape(level, below).isEmpty())
                    || !level.getFluidState(below).isEmpty();
            boolean atFree = ((atState.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock)
                    || (atState.getBlock() instanceof com.pryuan.mcslime.block.IncineratorBlock)
                    || (atState.getBlock() instanceof com.pryuan.mcslime.block.AshLayerBlock)
                    || atState.getCollisionShape(level, at).isEmpty())
                    && level.getFluidState(at).isEmpty();
            if (belowSolid && atFree) {
                // a partial block (slab, layers, ...) tops out below the block line: stand the wall on its real surface, not on the block above it
                double h = 1.0;
                if (level.getFluidState(below).isEmpty()) {
                    var shape = belowState.getCollisionShape(level, below);
                    if (!shape.isEmpty()) {
                        double m = shape.max(net.minecraft.core.Direction.Axis.Y);
                        if (m > 0.0 && m < 1.0) h = m;
                    }
                }
                return y - 1 + h;
            }
        }
        return refY;
    }

    private record CachedHeights(double[] ys, long at) {}
    private static final java.util.Map<BlockGetter, java.util.Map<String, CachedHeights>> HEIGHT_CACHE = new java.util.WeakHashMap<>();

    /** Ground height under every post (cached ~2 s per level), so each post stands on the terrain where it is. */
    public static synchronized double[] postBaseYs(BlockGetter level, CorralZone zone) {
        java.util.Map<String, CachedHeights> m = HEIGHT_CACHE.computeIfAbsent(level, k -> new java.util.HashMap<>());
        long now = System.currentTimeMillis();
        CachedHeights c = m.get(zone.id());
        List<Vertex2D> pts = postPoints(zone);
        if (c == null || now - c.at() > 2000L || c.ys().length != pts.size()) {
            double[] ys = new double[pts.size()];
            for (int i = 0; i < ys.length; i++) ys[i] = groundY(level, pts.get(i).x(), pts.get(i).z(), zone.baseY());
            c = new CachedHeights(ys, now);
            m.put(zone.id(), c);
        }
        return c.ys();
    }

    /** Wall bottom height at the wall point nearest to (x, z), interpolated between the two posts of that wall. */
    public static double baseAt(CorralZone zone, double[] ys, double x, double z) {
        List<Vertex2D> pts = postPoints(zone);
        int n = pts.size();
        if (n == 0) return zone.baseY();
        double best = Double.MAX_VALUE, base = zone.baseY();
        for (int i = 0; i < n; i++) {
            Vertex2D a = pts.get(i), b = pts.get((i + 1) % n);
            double ex = b.x() - a.x(), ez = b.z() - a.z();
            double l2 = ex * ex + ez * ez;
            double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((x - a.x()) * ex + (z - a.z()) * ez) / l2));
            double px = a.x() + ex * t, pz = a.z() + ez * t;
            double d = (x - px) * (x - px) + (z - pz) * (z - pz);
            if (d < best) {
                best = d;
                base = ys[i] + (ys[(i + 1) % n] - ys[i]) * t;
            }
        }
        return base;
    }

    public static double minOf(double[] ys) { double m = Double.MAX_VALUE; for (double y : ys) m = Math.min(m, y); return m; }
    public static double maxOf(double[] ys) { double m = -Double.MAX_VALUE; for (double y : ys) m = Math.max(m, y); return m; }

    /**
     * Pure-math barrier check for a slime/Tarr step (x,y,z) + (vx,vz) against a single CorralZone.
     * Projects velocity onto wall tangent + 0.1 inward bounce when blocked!
     */
    public static BarrierResult enforceZone(
            CorralZone zone,
            double x, double y, double z,
            double vx, double vz,
            double entityRadius,
            boolean vacShotGrace) {
        return enforceZone(zone, x, y, z, vx, vz, entityRadius, vacShotGrace, zone.baseY());
    }

    /** As above, with the wall's bottom height at this spot (walls follow the terrain between posts). */
    public static BarrierResult enforceZone(
            CorralZone zone,
            double x, double y, double z,
            double vx, double vz,
            double entityRadius,
            boolean vacShotGrace,
            double localBase) {
        if (vacShotGrace) {
            return new BarrierResult(false, x, z, vx, vz);
        }
        // SR2 jump-over rule: if entity's feet are above wall top (or well below base), do not block horizontally
        // walls reach 1 block under the ground, so nothing can dig / slip underneath
        // an incinerator floor carries up to half a block of ash that slimes hop off, so its barrier stands 0.6 taller
        double wallTop = localBase + zone.wallHeight() + (zone.incinerator() ? 0.6 : 0.0);
        if (y < localBase - 1.5 || y >= wallTop) {
            return new BarrierResult(false, x, z, vx, vz);
        }

        double nx = x + vx;
        double nz = z + vz;

        if (zone.circle()) {
            double rInner = Math.max(0.5, zone.radius() - entityRadius);
            double rOuter = zone.radius() + entityRadius;
            double curDist = Math.hypot(x - zone.centerX(), z - zone.centerZ());
            double nextDist = Math.hypot(nx - zone.centerX(), nz - zone.centerZ());
            boolean crossingOut = curDist <= zone.radius() && nextDist > rInner;
            boolean crossingIn = curDist >= rOuter - 0.25 && nextDist < rOuter;
            if (crossingOut || crossingIn) {
                double rx = (nextDist > 1e-6) ? (nx - zone.centerX()) / nextDist : 1.0;
                double rz = (nextDist > 1e-6) ? (nz - zone.centerZ()) / nextDist : 0.0;
                // Tangent vector perpendicular to radial normal
                double tx = -rz;
                double tz = rx;
                double vTang = vx * tx + vz * tz;
                double bounceDir = crossingOut ? -1.0 : 1.0;
                double targetR = crossingOut ? rInner : rOuter;
                double clampedX = zone.centerX() + rx * targetR;
                double clampedZ = zone.centerZ() + rz * targetR;
                return new BarrierResult(true, clampedX, clampedZ,
                        tx * vTang + rx * bounceDir * 0.1,
                        tz * vTang + rz * bounceDir * 0.1);
            }
            return new BarrierResult(false, x, z, vx, vz);
        }

        List<Vertex2D> verts = zone.vertices();
        int n = verts.size();
        if (n < 3) return new BarrierResult(false, x, z, vx, vz);

        for (int i = 0; i < n; i++) {
            Vertex2D a = verts.get(i);
            Vertex2D b = verts.get((i + 1) % n);
            double ex = b.x() - a.x();
            double ez = b.z() - a.z();
            double len = Math.hypot(ex, ez);
            if (len < 1e-5) continue;
            double ux = ex / len;
            double uz = ez / len;
            // Unit normal pointing perpendicular to edge
            double normX = -uz;
            double normZ = ux;

            // Project next point onto segment
            double px = nx - a.x();
            double pz = nz - a.z();
            double proj = px * ux + pz * uz;
            if (proj < -entityRadius || proj > len + entityRadius) continue;

            double signedDistCur = (x - a.x()) * normX + (z - a.z()) * normZ;
            double signedDistNext = px * normX + pz * normZ;
            boolean crossed = (signedDistCur >= 0 && signedDistNext < entityRadius)
                    || (signedDistCur <= 0 && signedDistNext > -entityRadius);
            if (crossed && Math.abs(signedDistCur) < entityRadius + 1.2) {
                double side = signedDistCur >= 0 ? 1.0 : -1.0;
                // Slide velocity along wall tangent + 0.1 bounce away from wall
                double vTang = vx * ux + vz * uz;
                double newVx = ux * vTang + normX * side * 0.1;
                double newVz = uz * vTang + normZ * side * 0.1;
                double clampedProj = Math.max(0.0, Math.min(len, proj));
                double clampedX = a.x() + ux * clampedProj + normX * side * (entityRadius + 0.02);
                double clampedZ = a.z() + uz * clampedProj + normZ * side * (entityRadius + 0.02);
                BarrierResult one = new BarrierResult(true, clampedX, clampedZ, newVx, newVz);
                return isInsideHorizontally(zone, x, z) ? holdInside(zone, x, z, one, entityRadius) : one;
            }
        }
        return new BarrierResult(false, x, z, vx, vz);
    }

    /**
     * In a corner one wall may push a mob onto the other one, and the next step takes it out there (a rolling Rock did so).
     * So whoever is inside and was just held back by one wall is kept off the others too, also with the speed it has left.
     */
    private static BarrierResult holdInside(CorralZone zone, double x, double z, BarrierResult held, double entityRadius) {
        if (zone.circle()) {
            double dx = held.newX() - zone.centerX(), dz = held.newZ() - zone.centerZ(), far = Math.hypot(dx, dz), most = Math.max(0.5, zone.radius() - entityRadius);
            if (far <= most) {
                double nextX = dx + held.newVx(), nextZ = dz + held.newVz(), next = Math.hypot(nextX, nextZ);
                return next <= most ? held : new BarrierResult(true, held.newX(), held.newZ(), nextX / next * most - dx, nextZ / next * most - dz);
            }
            double out = Math.max(0.0, (held.newVx() * dx + held.newVz() * dz) / far) + 0.1;
            return new BarrierResult(true, zone.centerX() + dx / far * most, zone.centerZ() + dz / far * most, held.newVx() - dx / far * out, held.newVz() - dz / far * out);
        }
        List<Vertex2D> verts = zone.vertices();
        double hx = held.newX(), hz = held.newZ(), hvx = held.newVx(), hvz = held.newVz();
        int n = verts.size();
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < n; i++) {
            Vertex2D a = verts.get(i), b = verts.get((i + 1) % n);
            double len = Math.hypot(b.x() - a.x(), b.z() - a.z());
            if (len < 1e-5) continue;
            double ux = (b.x() - a.x()) / len, uz = (b.z() - a.z()) / len;
            double proj = (hx - a.x()) * ux + (hz - a.z()) * uz;
            if (proj < 0 || proj > len) continue;
            double from = (z - a.z()) * ux - (x - a.x()) * uz;   // distance to the wall, on the side it stands on
            if (Math.abs(from) >= entityRadius + 0.02 + Math.hypot(hx - x, hz - z) + Math.hypot(hvx, hvz)) continue;   // too far to get there with this step
            double side = from >= 0 ? 1.0 : -1.0;
            double off = side * ((hz - a.z()) * ux - (hx - a.x()) * uz);
            double nx = -uz * side, nz = ux * side, push = entityRadius + 0.02 - off, into = hvx * nx + hvz * nz;
            if (off >= entityRadius) {   // clear of it now: what is left of its speed must not take it through in the next step
                if (off + into < entityRadius) { hvx += nx * (entityRadius - off - into); hvz += nz * (entityRadius - off - into); }
                continue;
            }
            hx += nx * push;
            hz += nz * push;
            if (into < 0.1) { hvx += nx * (0.1 - into); hvz += nz * (0.1 - into); }
        }
        return new BarrierResult(true, hx, hz, hvx, hvz);
    }

    /** Neither above the wall nor well below the ground: the wall counts at this height. */
    private static boolean behindWall(CorralZone zone, double localBase, double y) {
        return y >= localBase - 1.5 && y < localBase + zone.wallHeight() + (zone.incinerator() ? 0.6 : 0.0);
    }

    /** Where a mob is, how it moves, and where it last stood safely inside a corral (x, y, z, zone hash; null: in none). */
    public static final class Held {
        public double x, y, z, vx, vy, vz;
        public double[] last;
    }

    /** Height of the ground under the walls of a corral at (x, z). */
    public interface Ground { double at(CorralZone zone, double x, double z); }

    /**
     * Crowd squeeze-out guard: being shoved by other slimes moves a mob without any velocity of its own, so the barrier never sees it
     * cross. If it turns up outside the corral it last stood in (below the wall top, not thrown / sucked out on purpose) it goes straight
     * back. This comes before the walls: they would push it further out, and a neighbouring corral would keep it.
     * A rancher may carry it over into the neighbouring one ({@code carried}).
     */
    private static boolean fetchBack(List<CorralZone> zones, Ground ground, Held m, boolean carried) {
        if (m.last == null) return false;
        for (CorralZone home : zones) {
            if ((long) m.last[3] != home.id().hashCode()) continue;
            if (behindWall(home, ground.at(home, m.x, m.z), m.y)) {
                if (isInsideHorizontally(home, m.x, m.z)) return false;
                if (Math.hypot(m.x - m.last[0], m.z - m.last[2]) < 3.0 && !(carried && inAnother(zones, home, ground, m))) {
                    double dx = home.midX() - m.last[0], dz = home.midZ() - m.last[2], dl = Math.hypot(dx, dz);
                    double nudge = dl > 1e-4 ? 0.12 / dl : 0;   // a hair further in, so the next shove has to start from inside
                    m.x = m.last[0] + dx * nudge;
                    m.y = m.last[1];
                    m.z = m.last[2] + dz * nudge;
                    m.vx = m.vz = 0;
                    return true;
                }
            }
            break;
        }
        m.last = null;   // over the wall, carried far away on purpose (teleport, vac) or the corral is gone: not ours to undo
        return false;
    }

    private static boolean inAnother(List<CorralZone> zones, CorralZone home, Ground ground, Held m) {
        for (CorralZone zone : zones) {
            if (zone != home && (zone.circle() || zone.vertices().size() >= 3) && isInsideHorizontally(zone, m.x, m.z) && behindWall(zone, ground.at(zone, m.x, m.z), m.y)) return true;
        }
        return false;
    }

    /** All the corrals together, for one mob; true when one of them held it back. */
    public static boolean enforce(List<CorralZone> zones, Ground ground, Held m, double radius, boolean vacShotGrace, boolean carried) {
        if (!vacShotGrace && fetchBack(zones, ground, m, carried)) return true;
        double vx = m.vx, vy = m.vy, vz = m.vz;
        for (CorralZone zone : zones) {
            if (Math.abs(m.y - zone.baseY()) > 16) continue;
            if (!zone.circle() && zone.vertices().size() < 3) continue;
            double localBase = ground.at(zone, m.x, m.z);
            // Air Net ceiling follows the terrain: local wall top at this spot
            double netY = localBase + zone.wallHeight();
            if (zone.airNet() && m.y >= netY - 0.3 && m.y <= netY + 0.8 && vy > 0 && isInsideHorizontally(zone, m.x, m.z)) {
                m.vx = vx * 0.8;
                m.vy = -Math.max(0.25, vy * 0.6);
                m.vz = vz * 0.8;
            }
            BarrierResult res = enforceAmong(zones, zone, z -> ground.at(z, m.x, m.z), m.x, m.y, m.z, vx, vz, radius, vacShotGrace, localBase);
            if (res.blocked()) {
                m.x = res.newX();
                m.z = res.newZ();
                m.vx = res.newVx();
                m.vy = vy;
                m.vz = res.newVz();
                // held against its wall it is still inside: or a crowd that keeps it there would make the last spot too old to put it back to
                for (CorralZone own : zones) {
                    if (!vacShotGrace && (own.circle() || own.vertices().size() >= 3) && isInsideHorizontally(own, m.x, m.z) && behindWall(own, ground.at(own, m.x, m.z), m.y)) {
                        m.last = new double[]{m.x, m.y, m.z, own.id().hashCode()};
                        break;
                    }
                }
                return true;
            }
            if (!vacShotGrace && behindWall(zone, localBase, m.y) && isInsideHorizontally(zone, m.x, m.z)) {
                m.last = new double[]{m.x, m.y, m.z, zone.id().hashCode()};
            }
        }
        return false;
    }

    /** enforceZone for one corral out of several: side by side, its wall may push a mob onto another wall of the corral that mob is in. */
    public static BarrierResult enforceAmong(List<CorralZone> all, CorralZone zone, java.util.function.ToDoubleFunction<CorralZone> baseOf,
            double x, double y, double z, double vx, double vz, double entityRadius, boolean vacShotGrace, double localBase) {
        BarrierResult res = enforceZone(zone, x, y, z, vx, vz, entityRadius, vacShotGrace, localBase);
        if (!res.blocked()) return res;
        for (CorralZone own : all) {
            if (own == zone || !own.circle() && own.vertices().size() < 3 || !isInsideHorizontally(own, x, z)) continue;
            double base = baseOf.applyAsDouble(own);
            if (behindWall(own, base, y)) res = holdInside(own, x, z, res, entityRadius);
        }
        return res;
    }

    /**
     * Server-side enforcement called each tick by BaseSlimeEntity and TarrSlimeEntity.
     * True when a corral wall held it back this tick.
     */
    public static boolean enforceForMob(Mob mob, boolean vacShotGrace) {
        if (!(mob.level() instanceof ServerLevel serverLevel)) return false;
        CorralZoneSavedData data = get(serverLevel);
        if (data.zones.isEmpty()) return false;
        Vec3 vel = mob.getDeltaMovement();
        Held m = new Held();
        double x = m.x = mob.getX(), y = m.y = mob.getY(), z = m.z = mob.getZ();
        m.vx = vel.x;
        m.vy = vel.y;
        m.vz = vel.z;
        double[] last = m.last = mob.isAlive() ? LAST_INSIDE.get(mob) : null;
        boolean carried = mob.isPassenger() || mob.isLeashed()
                || mob instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity slime && slime.inVacpackHands();
        boolean held = enforce(data.zones, (zone, px, pz) -> baseAt(zone, postBaseYs(serverLevel, zone), px, pz), m,
                Math.max(0.35, mob.getBbWidth() * 0.5), vacShotGrace, carried);
        if (m.x != x || m.y != y || m.z != z) mob.setPos(clearOfBlocks(serverLevel, mob, new Vec3(m.x, m.y, m.z), last));
        if (m.vx != vel.x || m.vy != vel.y || m.vz != vel.z) mob.setDeltaMovement(m.vx, m.vy, m.vz);
        if (m.last == null) { if (last != null) LAST_INSIDE.remove(mob); }
        else if (m.last != last) LAST_INSIDE.put(mob, m.last);
        return held;
    }

    /**
     * The walls above know nothing of blocks: where a mob slides along one, or is put back a hair further in, there may be a block. Then it
     * goes back to where it last stood, if that is as near, or as far as the blocks let it.
     */
    private static Vec3 clearOfBlocks(ServerLevel level, Mob mob, Vec3 to, double @org.jetbrains.annotations.Nullable [] last) {
        if (fits(level, mob, to) || !fits(level, mob, mob.position())) return to;
        if (last != null) {
            Vec3 stood = new Vec3(last[0], last[1], last[2]);
            if (stood.closerThan(to, 0.13) && fits(level, mob, stood)) return stood;
        }
        return mob.position().add(net.minecraft.world.entity.Entity.collideBoundingBox(mob, to.subtract(mob.position()), mob.getBoundingBox(), level, List.of()));
    }

    private static boolean fits(ServerLevel level, Mob mob, Vec3 at) {
        return level.noBlockCollision(mob, mob.getBoundingBox().move(at.subtract(mob.position())).deflate(1.0E-3));
    }

    /**
     * Before a step: true when a corral wall is in the way, and then the speed is cut so that the step ends at the wall. enforce sees only
     * where a step ended, and one longer than the mob is wide is on the other side by then. ({@link #stepsThrough}: all others are its job.)
     */
    public static boolean shorten(List<CorralZone> zones, Ground ground, Held m, double radius) {
        Held to = new Held();
        to.x = m.x;
        to.y = m.y;
        to.z = m.z;
        to.vx = m.vx;
        to.vz = m.vz;
        if (!enforce(zones, ground, to, radius, false, false)) return false;
        m.vx = to.x - m.x;
        m.vz = to.z - m.z;
        return true;
    }

    /** Whether the way from one spot to the other leads through the wall of a corral. */
    public static boolean stepsThrough(List<CorralZone> zones, double x0, double z0, double x1, double z1) {
        for (CorralZone zone : zones) {
            if (zone.circle()) {
                if (isInsideHorizontally(zone, x0, z0) != isInsideHorizontally(zone, x1, z1)) return true;
                continue;
            }
            List<Vertex2D> verts = zone.vertices();
            for (int i = 0, n = verts.size(); i < n && n >= 3; i++) {
                Vertex2D a = verts.get(i), b = verts.get((i + 1) % n);
                double ex = b.x() - a.x(), ez = b.z() - a.z(), dx = x1 - x0, dz = z1 - z0;
                double from = ex * (z0 - a.z()) - ez * (x0 - a.x()), to = ex * (z1 - a.z()) - ez * (x1 - a.x());
                double start = dx * (a.z() - z0) - dz * (a.x() - x0), end = dx * (b.z() - z0) - dz * (b.x() - x0);
                if (from >= 0 != to >= 0 && start * end <= 0) return true;
            }
        }
        return false;
    }

    /** Whether a corral wall stands between the two spots. */
    public static boolean wallBetween(ServerLevel level, Vec3 from, Vec3 to) {
        return stepsThrough(get(level).zones, from.x, from.z, to.x, to.z);
    }

    /** {@link #shorten} for the step this mob is about to make; {@code through}: only if it would lead through the wall. */
    public static boolean shortenStep(Mob mob, boolean through) {
        if (!(mob.level() instanceof ServerLevel serverLevel)) return false;
        CorralZoneSavedData data = get(serverLevel);
        if (data.zones.isEmpty()) return false;
        Vec3 vel = mob.getDeltaMovement();
        Held m = new Held();
        m.x = mob.getX();
        m.y = mob.getY();
        m.z = mob.getZ();
        m.vx = vel.x;
        m.vz = vel.z;
        if (through && !stepsThrough(data.zones, m.x, m.z, m.x + m.vx, m.z + m.vz)) return false;
        if (!shorten(data.zones, (zone, x, z) -> baseAt(zone, postBaseYs(serverLevel, zone), x, z), m, Math.max(0.35, mob.getBbWidth() * 0.5))) return false;
        mob.setDeltaMovement(m.vx, vel.y, m.vz);
        return true;
    }

    /** A Quantum may swap its way out of the corral it is in, but never into another one, nor onto a wall. */
    public static boolean maySwapTo(ServerLevel level, Mob mob, Vec3 to) {
        double clear = Math.max(0.35, mob.getBbWidth() * 0.5) + 0.1;
        for (CorralZone zone : get(level).zones) {
            if (!zone.circle() && zone.vertices().size() < 3) continue;
            if (Math.abs(to.y - zone.baseY()) > 16) continue;
            if (distanceToWall(zone, to.x, to.z) < clear) return false;
            if (isInsideHorizontally(zone, to.x, to.z) && !isInsideHorizontally(zone, mob.getX(), mob.getZ())) return false;
        }
        return true;
    }

    /** It left its corral by its own powers: do not put it back. */
    public static void forgetInside(Mob mob) { LAST_INSIDE.remove(mob); }

    /** Last safe position (x, y, z, zone hash) of each mob that stood inside a corral. */
    private static final java.util.Map<Mob, double[]> LAST_INSIDE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    public static boolean isUnderSolarShield(ServerLevel level, net.minecraft.world.entity.Entity mob) {
        for (CorralZone z : get(level).zones) {
            double[] ys = z.solarShield() ? postBaseYs(level, z) : null;
            if (z.solarShield() && mob.getY() >= minOf(ys) - 1 && mob.getY() <= maxOf(ys) + z.wallHeight() + 1
                    && isInsideHorizontally(z, mob.getX(), mob.getZ())) return true;
        }
        return false;
    }

    /** The Incinerator-space corral whose floor (x, y, z) stands on, or null. */
    public static @org.jetbrains.annotations.Nullable CorralZone incineratorZoneAt(ServerLevel level, double x, double y, double z) {
        for (CorralZone zn : get(level).zones) {
            if (!zn.incinerator() || !isInsideHorizontally(zn, x, z)) continue;
            if (y >= zn.baseY() - 6 && y <= zn.baseY() + zn.wallHeight() + 6) return zn;
        }
        return null;
    }

    /** Where the central incinerator of an Incinerator-space corral stands (on the ground at the corral's middle). */
    public static BlockPos incineratorPos(BlockGetter level, CorralZone zone) {
        double mx = zone.midX(), mz = zone.midZ();
        // the column stands on a whole block, so the block itself (not just the exact middle point) must lie inside the corral:
        // for L/U shapes and slanted walls the middle can fall in a notch or leave the block half outside
        if (!blockFitsInside(zone, Math.floor(mx), Math.floor(mz)) && !zone.vertices().isEmpty() || zone.circle() && !blockFitsInside(zone, Math.floor(mx), Math.floor(mz))) {
            double best = Double.MAX_VALUE, bx = mx, bz = mz;
            boolean found = false;
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            if (zone.circle()) { minX = zone.centerX() - zone.radius(); maxX = zone.centerX() + zone.radius(); minZ = zone.centerZ() - zone.radius(); maxZ = zone.centerZ() + zone.radius(); }
            else for (Vertex2D v : zone.vertices()) { minX = Math.min(minX, v.x()); maxX = Math.max(maxX, v.x()); minZ = Math.min(minZ, v.z()); maxZ = Math.max(maxZ, v.z()); }
            for (int x = (int) Math.floor(minX); x <= (int) Math.floor(maxX); x++)
                for (int z = (int) Math.floor(minZ); z <= (int) Math.floor(maxZ); z++) {
                    if (!blockFitsInside(zone, x, z)) continue;
                    double d = Math.hypot(x + 0.5 - mx, z + 0.5 - mz);
                    if (d < best) { best = d; bx = x + 0.5; bz = z + 0.5; found = true; }
                }
            if (found) { mx = bx; mz = bz; }
        }
        double gy = groundY(level, mx, mz, zone.baseY());
        return BlockPos.containing(mx, gy, mz);
    }

    /** Whether the whole block at (x, z), with a little clearance for the curb, lies inside the corral. */
    private static boolean blockFitsInside(CorralZone zone, double x, double z) {
        double m = 0.35;
        for (double px : new double[]{x - m, x + 0.5, x + 1 + m})
            for (double pz : new double[]{z - m, z + 0.5, z + 1 + m})
                if (!isInsideHorizontally(zone, px, pz)) return false;
        return true;
    }

    public static boolean isInsideHorizontally(CorralZone zone, double x, double z) {
        if (zone.circle()) {
            return Math.hypot(x - zone.centerX(), z - zone.centerZ()) <= zone.radius();
        }
        List<Vertex2D> verts = zone.vertices();
        boolean inside = false;
        int n = verts.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double xi = verts.get(i).x(), zi = verts.get(i).z();
            double xj = verts.get(j).x(), zj = verts.get(j).z();
            boolean intersect = ((zi > z) != (zj > z))
                    && (x < (xj - xi) * (z - zi) / ((zj - zi) + 1e-12) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }
}
