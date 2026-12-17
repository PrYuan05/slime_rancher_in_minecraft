package com.pryuan.mcslime.world.labyrinth.spawn;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.SlimeDensityManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * Wild slimes for the Grey Labyrinth (GREY_LABYRINTH_SPEC 5.2). {@code SlimeTopUpSpawner} skips the labyrinth and
 * its chunk generator spawns nothing, so without this the labyrinth stays almost empty.
 *
 * Every 15 s, for each player with fewer than 8 slimes within 48 blocks, one group from the zone table is placed at
 * a spawn point 16-48 blocks away, outside the player's forward view, on a floor with two blocks of headroom, with
 * at most 4 slimes around the point. Each group first rolls Gold / Lucky (1 % each); during a Prisma Disruption in
 * the point's zone, 20 % of groups come out unstable. {@link SlimeDensityManager} caps still apply.
 */
public final class LabyrinthSlimeSpawner {
    /** Entity tag on slimes spawned unstable by a Prisma Disruption. */
    public static final String UNSTABLE_TAG = "mcslime.unstable";
    /** An unstable slime fades after this long (same life as unstable items). */
    public static final int UNSTABLE_LIFE_TICKS = (int) PrismaDisruptionManager.UNSTABLE_LIFETIME_TICKS * 2;

    /** L1's spawn anchors; GameTests swap in fixed pads through {@link #setPointSource}. */
    private static SpawnPointSource source = new AnchorPointSource();

    public static void setPointSource(SpawnPointSource s) { source = s; }

    public static SpawnPointSource pointSource() { return source; }

    public static void tick(ServerLevel level) {
        if (!LabyrinthDimension.isLabyrinth(level) || level.getGameTime() % LabyrinthSpawnRules.INTERVAL_TICKS != 0) return;
        if (!level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            topUp(level, p, level.getRandom());
        }
    }

    /** One top-up attempt for {@code player}; returns how many slimes were spawned. */
    public static int topUp(ServerLevel level, ServerPlayer player, RandomSource r) {
        int near = level.getEntitiesOfClass(BaseSlimeEntity.class, player.getBoundingBox().inflate(LabyrinthSpawnRules.COUNT_RADIUS),
                s -> s.distanceToSqr(player) <= LabyrinthSpawnRules.COUNT_RADIUS * LabyrinthSpawnRules.COUNT_RADIUS).size();
        if (!LabyrinthSpawnRules.needsTopUp(near)) return 0;
        for (SpawnPointSource.SpawnPoint pt : source.candidates(level, player, r)) {
            if (rejectReason(level, player, pt) != null) continue;
            int atPoint = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pt.pos()).inflate(LabyrinthSpawnRules.POINT_RADIUS)).size();
            int made = spawnAt(level, pt, atPoint, r);
            if (made > 0) return made;
        }
        return 0;
    }

    /** Why {@code pt} can't take a group for {@code player} right now, or null if it can (also used by tests and stats). */
    public static String rejectReason(ServerLevel level, ServerPlayer player, SpawnPointSource.SpawnPoint pt) {
        BlockPos pos = pt.pos();
        Vec3 look = player.getLookAngle();
        if (!LabyrinthSpawnRules.inSpawnRing(player.getX(), player.getZ(), pos.getX() + 0.5, pos.getZ() + 0.5)) return "distance";
        if (LabyrinthSpawnRules.inFrontView(player.getX(), player.getZ(), look.x, look.z, pos.getX() + 0.5, pos.getZ() + 0.5)) return "in view";
        if (!GroundScanPointSource.isStandable(level, pos)) return "not standable";
        if (SlimeDensityManager.isAreaOverpopulated(level, pos, EntitySpawnReason.NATURAL)) return "density cap";
        int atPoint = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pos).inflate(LabyrinthSpawnRules.POINT_RADIUS)).size();
        if (LabyrinthSpawnRules.groupRoom(1, atPoint) == 0) return "point full";
        return null;
    }

    /** Picks and spawns a group at {@code pt}. Exposed for GameTests. */
    public static int spawnAt(ServerLevel level, SpawnPointSource.SpawnPoint pt, int alreadyAtPoint, RandomSource r) {
        BlockPos pos = pt.pos();
        SlimeSpecies rare = LabyrinthSpawnTable.rollRare(pt.zone(), r);
        LabyrinthSpawnTable.Entry entry;
        if (pt.allowed().equals(AnchorPointSource.YOLKY_ONLY)) {
            entry = LabyrinthSpawnTable.YOLKY_POINT;   // a fixed Yolky point: one Yolky, no rare roll
        } else if (rare != null && (pt.allowed().isEmpty() || pt.allowed().contains(rare))) {
            entry = new LabyrinthSpawnTable.Entry(rare, 1, 1, 1, LabyrinthSpawnTable.Condition.ANY, java.util.Set.of());
        } else {
            entry = LabyrinthSpawnTable.pick(pt.zone(), pt.subZone(), c -> conditionHolds(level, pos, c), pt.allowed(), r);
        }
        if (entry == null) { lastFailure = "no table entry fits"; return 0; }
        if (entry == LabyrinthSpawnTable.YOLKY_POINT && !level.getEntitiesOfClass(BaseSlimeEntity.class,
                new AABB(pos).inflate(LabyrinthSpawnRules.POINT_RADIUS), s -> s.getSpecies() == SlimeSpecies.YOLKY).isEmpty()) {
            lastFailure = "yolky already home";   // one Yolky per fixed point
            return 0;
        }
        lastFailure = "";
        int n = LabyrinthSpawnRules.groupRoom(entry.min() + r.nextInt(entry.max() - entry.min() + 1), alreadyAtPoint);
        boolean unstable = PrismaDisruptionManager.isDisruptedLabyrinthBiome(level, pt.zone().biome.identifier())
                && r.nextFloat() < LabyrinthSpawnRules.UNSTABLE_CHANCE;
        BlockPos anchor = entry.condition() == LabyrinthSpawnTable.Condition.NEAR_WATER ? findFluidNear(level, pos, true) : pos;
        if (anchor == null) { lastFailure = "no water"; return 0; }
        EntityType<BaseSlimeEntity> type = McSlimeEntities.getSlimeType(entry.species());
        int made = 0;
        for (int i = 0; i < n * 3 && made < n; i++) {
            BlockPos p = i == 0 ? anchor : anchor.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2);
            boolean water = entry.condition() == LabyrinthSpawnTable.Condition.NEAR_WATER;
            if (water ? !isWaterSurface(level, p) : !GroundScanPointSource.isStandable(level, p)) { lastFailure = "member spot"; continue; }
            if (entry.condition() == LabyrinthSpawnTable.Condition.DARK && !isDark(level, p)) { lastFailure = "member lit"; continue; }
            BaseSlimeEntity m = type.create(level, EntitySpawnReason.NATURAL);
            if (m == null) { lastFailure = "create"; continue; }
            m.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360F, 0F);
            if (!level.noCollision(m)) { lastFailure = "collision"; continue; }
            if (unstable) makeUnstable(level, m);
            if (!level.addFreshEntity(m)) { lastFailure = "join refused"; continue; }
            made++;
        }
        return made;
    }

    /** Why the last {@link #spawnAt} made nothing (for tests and stats). */
    /** Why the last group spawn stopped short; only the GameTests read it, for their logs. */
    @com.google.common.annotations.VisibleForTesting
    public static String lastFailure = "";

    static boolean conditionHolds(ServerLevel level, BlockPos pos, LabyrinthSpawnTable.Condition c) {
        return switch (c) {
            case ANY -> true;
            case NIGHT -> isNight(level);
            case DARK -> isDark(level, pos);
            case NEAR_WATER -> findFluidNear(level, pos, true) != null;
            case NEAR_LAVA -> findFluidNear(level, pos, false) != null;
        };
    }

    /** The labyrinth sky is fixed, so night follows the Rainbow Island (overworld) clock. */
    public static boolean isNight(ServerLevel level) {
        return level.getServer().overworld().isDarkOutside();
    }

    /**
     * A dark corner: block light {@value LabyrinthSpawnTable.Condition#DARK_MAX_LIGHT} or less, under a roof. The labyrinth
     * has no sky light, so without the roof every open-air ruin and the Terrarium's lawns read as dark and Shadows came
     * out in the open (SR2: dark corners only).
     */
    public static boolean isDark(ServerLevel level, BlockPos pos) {
        return level.getMaxLocalRawBrightness(pos) <= LabyrinthSpawnTable.Condition.DARK_MAX_LIGHT && underRoof(level, pos);
    }

    /** How far up {@link #underRoof} looks for a ceiling. */
    public static final int ROOF_SCAN = 24;

    /** Something solid within {@value #ROOF_SCAN} blocks above the spot (a cave, hall or room, not the open sky). */
    public static boolean underRoof(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int k = 2; k <= ROOF_SCAN; k++) {
            p.setY(pos.getY() + k);
            if (p.getY() >= level.getMaxY()) return false;
            if (level.getBlockState(p).isSolidRender()) return true;
        }
        return false;
    }

    /** Nearest water surface block (water with air above) or lava block within 4 blocks, or null. */
    static BlockPos findFluidNear(ServerLevel level, BlockPos pos, boolean water) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 1, 4))) {
            boolean hit = water ? isWaterSurface(level, p) : level.getFluidState(p).is(FluidTags.LAVA);
            if (!hit) continue;
            double d = p.distSqr(pos);
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        return best;
    }

    private static boolean isWaterSurface(ServerLevel level, BlockPos p) {
        return level.getFluidState(p).is(FluidTags.WATER) && level.getBlockState(p.above()).isAir();
    }

    public static void makeUnstable(ServerLevel level, BaseSlimeEntity slime) {
        slime.addTag(UNSTABLE_TAG);
        slime.setData(com.pryuan.mcslime.registry.McSlimeAttachments.SLIME_BORN_AT, level.getGameTime());
    }

    /**
     * Ticks since this slime was born, by saved game time (tickCount resets on reload, game time doesn't).
     * The first call on a slime with no birth time stamps it now.
     */
    public static long ageTicks(ServerLevel level, BaseSlimeEntity slime) {
        long born = slime.getData(com.pryuan.mcslime.registry.McSlimeAttachments.SLIME_BORN_AT);
        if (born == Long.MIN_VALUE) {
            born = level.getGameTime();
            slime.setData(com.pryuan.mcslime.registry.McSlimeAttachments.SLIME_BORN_AT, born);
        }
        return level.getGameTime() - born;
    }

    public static boolean isUnstable(BaseSlimeEntity slime) {
        return slime.entityTags().contains(UNSTABLE_TAG);
    }

    /** Per-tick upkeep for unstable slimes: a shimmer, and they fade once their life runs out. */
    public static void tickUnstable(ServerLevel level, BaseSlimeEntity slime) {
        if (!isUnstable(slime)) return;
        if (slime.tickCount % 10 == 0) {
            level.sendParticles(ParticleTypes.WITCH, slime.getX(), slime.getY() + 0.5, slime.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
        }
        if (ageTicks(level, slime) >= UNSTABLE_LIFE_TICKS && !slime.hasCustomName()) {
            level.sendParticles(ParticleTypes.WITCH, slime.getX(), slime.getY() + 0.4, slime.getZ(), 14, 0.35, 0.35, 0.35, 0.05);
            slime.discard();
        }
    }

    /** Matches {@link Predicate} for tests that want the live condition check. */
    public static Predicate<LabyrinthSpawnTable.Condition> conditionsAt(ServerLevel level, BlockPos pos) {
        return c -> conditionHolds(level, pos, c);
    }

    private LabyrinthSlimeSpawner() {}
}
