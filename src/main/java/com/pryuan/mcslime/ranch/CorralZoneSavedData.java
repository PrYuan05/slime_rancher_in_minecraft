package com.pryuan.mcslime.ranch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.server.level.ServerLevel;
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
            int wallLevel
    ) {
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
                Codec.INT.optionalFieldOf("wall_level", 0).forGetter(CorralZone::wallLevel)
        ).apply(inst, CorralZone::new));

        /** Wall upgrade level 1..3 (old saves: highWalls -> 2). */
        public int effectiveWallLevel() {
            if (wallLevel > 0) return Math.min(MAX_WALL_LEVEL, wallLevel);
            return highWalls ? 2 : 1;
        }

        /** Wall height in blocks per level: 2 / 3.5 / 5 (winged slimes hop over 2-block walls). */
        public double wallHeight() {
            return switch (effectiveWallLevel()) {
                case 2 -> 3.5;
                case 3 -> 5.0;
                default -> 2.0;
            };
        }

        public CorralZone withWallLevel(int level) {
            int lv = Math.max(1, Math.min(MAX_WALL_LEVEL, level));
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, lv >= 2, airNet, solarShield, tierLevel, lv);
        }

        public CorralZone withAirNet(boolean on) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, on, solarShield, tierLevel, effectiveWallLevel());
        }

        public CorralZone withSolarShield(boolean on) {
            return new CorralZone(id, circle, vertices, centerX, centerZ, radius, baseY, highWalls, airNet, on, tierLevel, effectiveWallLevel());
        }

        /** Emeralds spent on this corral's upgrades (refund base when removing). */
        public int upgradeValue() {
            int v = 0;
            for (int lv = 2; lv <= effectiveWallLevel(); lv++) v += wallUpgradeCost(lv);
            if (airNet) v += AIR_NET_COST;
            if (solarShield) v += SOLAR_SHIELD_COST;
            return v;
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
        if (vacShotGrace) {
            return new BarrierResult(false, x, z, vx, vz);
        }
        // SR2 jump-over rule: if entity's feet are above wall top (or well below base), do not block horizontally
        if (y < zone.baseY() - 0.5 || y >= zone.baseY() + zone.wallHeight()) {
            return new BarrierResult(false, x, z, vx, vz);
        }

        double nx = x + vx;
        double nz = z + vz;

        if (zone.circle()) {
            double rInner = Math.max(0.5, zone.radius() - entityRadius);
            double rOuter = zone.radius() + entityRadius;
            double curDist = Math.hypot(x - zone.centerX(), z - zone.centerZ());
            double nextDist = Math.hypot(nx - zone.centerX(), nz - zone.centerZ());
            boolean crossingOut = curDist <= rInner + 0.25 && nextDist > rInner;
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
                return new BarrierResult(true, clampedX, clampedZ, newVx, newVz);
            }
        }
        return new BarrierResult(false, x, z, vx, vz);
    }

    /**
     * Server-side enforcement called each tick by BaseSlimeEntity and TarrSlimeEntity.
     */
    public static void enforceForMob(Mob mob, boolean vacShotGrace) {
        if (!(mob.level() instanceof ServerLevel serverLevel)) return;
        CorralZoneSavedData data = get(serverLevel);
        if (data.zones.isEmpty()) return;

        Vec3 vel = mob.getDeltaMovement();
        double radius = Math.max(0.35, mob.getBbWidth() * 0.5);
        for (CorralZone zone : data.zones) {
            // Air Net ceiling bounce
            if (zone.airNet() && mob.getY() >= zone.baseY() + zone.wallHeight() - 0.3
                    && mob.getY() <= zone.baseY() + zone.wallHeight() + 0.8 && vel.y > 0) {
                if (isInsideHorizontally(zone, mob.getX(), mob.getZ())) {
                    mob.setDeltaMovement(vel.x * 0.8, -Math.max(0.25, vel.y * 0.6), vel.z * 0.8);
                }
            }
            BarrierResult res = enforceZone(zone, mob.getX(), mob.getY(), mob.getZ(), vel.x, vel.z, radius, vacShotGrace);
            if (res.blocked()) {
                mob.setPos(res.newX(), mob.getY(), res.newZ());
                mob.setDeltaMovement(res.newVx(), vel.y, res.newVz());
                return;
            }
        }
    }

    public static boolean isUnderSolarShield(ServerLevel level, Mob mob) {
        for (CorralZone z : get(level).zones) {
            if (z.solarShield() && mob.getY() >= z.baseY() - 1 && mob.getY() <= z.baseY() + z.wallHeight() + 1
                    && isInsideHorizontally(z, mob.getX(), mob.getZ())) return true;
        }
        return false;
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
