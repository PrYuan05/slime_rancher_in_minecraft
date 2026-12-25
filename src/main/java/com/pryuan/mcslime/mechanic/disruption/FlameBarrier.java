package com.pryuan.mcslime.mechanic.disruption;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What a burning wall of rainbow flames does (user 2026-12-24: 「彈開，扣 1 顆心，但彈開太多次會短暫接受人穿過去」). It throws a player
 * back to the side they came from and costs a heart; after {@link #BOUNCES} of those within {@link #WITHIN} it lets that player
 * through for {@link #FREE}. Radiant beams end at it, as in SR2. Slimes and everything else pass.
 */
public final class FlameBarrier {
    /** Provisional, until the user has played with them: a heart; three times in 10 s; 3 s of free passage. */
    public static final float DAMAGE = 2.0F;
    public static final int BOUNCES = 3, WITHIN = 200, FREE = 60;
    /** For so long after a disruption starts there are only crumbs of light, as RainbowFlames draws it. */
    public static final int RISES = 20;
    private static final double AWAY = 0.8, UP = 0.35;

    /** The two sheets stand at 0 and 0.45 behind; a player, 0.6 wide, meets them so far before and behind the middle of the two. */
    private static final double BACK = -0.45, MIDDLE = BACK / 2, REACH = 0.625, SIDEWAYS = 0.2;
    /** Whoever is farther off than this a tick later did not walk or fly there. */
    private static final double JUMPED = 8;

    /** Walls that burn for a test, in whatever level it runs. */
    @VisibleForTesting
    public static final List<FlameWall> TEST = new CopyOnWriteArrayList<>();

    private static final class Visitor {
        /** Where the player last stood outside every wall; null if that is not known, or no longer counts. */
        private @Nullable Vec3 outside;
        private final ArrayDeque<Long> bounces = new ArrayDeque<>();
        /** The tick free passage ends, 0 without it; then the wall the player is in, and from which side. */
        private long freeUntil;
        private @Nullable FlameWall in;
        private double side;

        private void startAgain() {
            bounces.clear();
            freeUntil = 0;
            in = null;
        }
    }

    private static final Map<ServerPlayer, Visitor> VISITORS = new WeakHashMap<>();
    private static Identifier zone = ProgressionSavedData.NO_ZONE;
    private static long since;

    private FlameBarrier() {}

    /** Every tick of every level. */
    static void tick(ServerLevel level) {
        if (LabyrinthDimension.isLabyrinth(level)) {
            ProgressionSavedData data = ProgressionSavedData.get(level);
            Identifier now = data.isDisruptionActive() ? data.getActiveZoneId() : ProgressionSavedData.NO_ZONE;
            if (!now.equals(zone) || since > level.getGameTime()) {
                zone = now;
                since = level.getGameTime();
            }
        }
        List<FlameWall> walls = burning(level);
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (walls.isEmpty()) VISITORS.remove(player);
            else visit(level, player, walls, level.getGameTime());
        }
    }

    /** The walls that stop anyone now. */
    static List<FlameWall> burning(ServerLevel level) {
        List<FlameWall> own = LabyrinthDimension.isLabyrinth(level) ? burning(zone, level.getGameTime() - since, FlameWalls.ON_THE_MAP) : List.of();
        if (TEST.isEmpty()) return own;
        List<FlameWall> all = new ArrayList<>(own);
        all.addAll(TEST);
        return all;
    }

    @VisibleForTesting
    public static List<FlameWall> burning(Identifier zone, long ticks, Set<String> buildings) {
        return ticks < RISES ? List.of() : FlameWalls.of(zone, buildings);
    }

    @VisibleForTesting
    public static void visit(ServerLevel level, ServerPlayer player, List<FlameWall> walls, long now) {
        if (!player.isAlive() || player.isSpectator()) {
            VISITORS.remove(player);
            return;
        }
        Visitor v = VISITORS.computeIfAbsent(player, p -> new Visitor());
        Vec3 at = player.position();
        if (v.outside != null && v.outside.distanceToSqr(at) > JUMPED * JUMPED) v.outside = null;
        if (v.freeUntil > 0 && now >= v.freeUntil) {
            if (v.in != null) v.outside = null;   // still in it: out to the nearer side, without harm
            v.startAgain();
        }
        double tall = player.getBbHeight();
        if (v.freeUntil > 0) {
            pass(v, walls, at, tall);
            return;
        }
        for (FlameWall wall : walls) {
            if (!meets(wall, v.outside == null ? at : v.outside, at, tall)) continue;
            if (v.outside == null) v.outside = sendOut(level, player, wall, walls);
            else throwBack(level, player, v, wall, now);
            return;
        }
        v.outside = at;
    }

    /** With free passage: it is over once the player has come out on the other side. */
    private static void pass(Visitor v, List<FlameWall> walls, Vec3 at, double tall) {
        Vec3 before = v.outside == null ? at : v.outside;
        if (v.in == null) for (FlameWall wall : walls) {
            if (!meets(wall, before, at, tall)) continue;
            v.in = wall;
            v.side = side(wall, before);
            break;
        }
        if (v.in != null && touches(v.in, at, tall)) return;
        if (v.in != null && side(v.in, at) != v.side) v.startAgain();
        v.in = null;
        v.outside = at;
    }

    private static void throwBack(ServerLevel level, ServerPlayer player, Visitor v, FlameWall wall, long now) {
        v.bounces.addLast(now);
        while (now - v.bounces.getFirst() > WITHIN) v.bounces.removeFirst();
        if (v.bounces.size() >= BOUNCES) v.freeUntil = now + FREE;
        Vec3 back = v.outside, place = wall.from(back), away = wall.at(place.x, place.z + side(wall, back), place.y).subtract(back);
        put(player, back, new Vec3(away.x * AWAY, UP, away.z * AWAY));
        level.playSound(null, back.x, back.y, back.z, McSlimeSounds.RAINBOW_FLAMES_BURN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.hurtServer(level, level.damageSources().magic(), DAMAGE);
    }

    /** To the nearer side with room for the player, else to the other; null if there is none, and then nothing happens to them. */
    private static @Nullable Vec3 sendOut(ServerLevel level, ServerPlayer player, FlameWall wall, List<FlameWall> walls) {
        Vec3 at = player.position(), place = wall.from(at);
        double near = side(wall, at);
        AABB box = player.getBoundingBox().deflate(1.0E-4);
        for (double side : new double[]{near, -near}) for (double more = 0.05; more < 1.6; more += 0.5) for (double up = 0; up <= 1; up += 0.5) {
            Vec3 to = wall.at(place.x, MIDDLE + side * (REACH + more), place.y + up), way = to.subtract(at);
            if (walls.stream().anyMatch(w -> touches(w, to, player.getBbHeight()))) continue;
            if (!level.noCollision(player, box.expandTowards(0, up, 0)) || !level.noCollision(player, box.move(0, up, 0).expandTowards(way.x, 0, way.z))) continue;
            put(player, to, Vec3.ZERO);
            return to;
        }
        return null;
    }

    private static void put(ServerPlayer player, Vec3 to, Vec3 motion) {
        if (player.isPassenger()) player.stopRiding();
        player.setPos(to);
        player.setDeltaMovement(motion);
        player.connection.teleport(new PositionMoveRotation(to, motion, 0, 0), Set.of(Relative.X_ROT, Relative.Y_ROT));
    }

    /** 1 before the wall, -1 behind it. */
    private static double side(FlameWall wall, Vec3 at) {
        return wall.from(at).z >= MIDDLE ? 1 : -1;
    }

    private static boolean touches(FlameWall wall, Vec3 at, double tall) {
        Vec3 p = wall.from(at);
        return Math.abs(p.z - MIDDLE) < REACH && Math.abs(p.x) < wall.width() / 2 + SIDEWAYS && p.y < wall.height() && p.y + tall > 0;
    }

    /** Whether anyone going straight from one place to the other touches it, however fast. */
    private static boolean meets(FlameWall wall, Vec3 from, Vec3 to, double tall) {
        double far = from.distanceTo(to);
        if (far(wall, to, far)) return false;
        int steps = Math.max(1, Mth.ceil(far / 0.4));
        for (int i = 1; i <= steps; i++) if (touches(wall, from.lerp(to, (double) i / steps), tall)) return true;
        return false;
    }

    private static boolean far(FlameWall wall, Vec3 at, double more) {
        double reach = wall.width() / 2 + 2 + more;
        return Mth.lengthSquared(at.x - wall.x(), at.z - wall.z()) > reach * reach;
    }

    /** Where a beam from one place to the other ends at burning flames; null if none stand in its way. */
    public static @Nullable Vec3 stops(ServerLevel level, Vec3 from, Vec3 to) {
        List<FlameWall> walls = burning(level);
        if (walls.isEmpty()) return null;
        double length = from.distanceTo(to);
        List<FlameWall> near = walls.stream().filter(w -> !far(w, from, length)).toList();
        int steps = near.isEmpty() ? 0 : Math.max(1, Mth.ceil(length / 0.1));
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) Math.max(1, steps));
            for (FlameWall wall : near) {
                Vec3 p = wall.from(at);
                if (p.z > BACK - 0.05 && p.z < 0.05 && Math.abs(p.x) <= wall.width() / 2 && p.y >= 0 && p.y <= wall.height()) return at;
            }
        }
        return null;
    }
}
