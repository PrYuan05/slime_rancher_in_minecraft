package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGateBlock;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.WaterworksGateBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Aim;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.All;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Ball;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Clouds;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Door;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Gate;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Leaf;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Lift;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Rise;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Sink;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Slide;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Switch;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Target;
import com.pryuan.mcslime.mechanic.safety.CloudSeaSafetyHandler;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Opens the ways of {@link RisingRoute}. Only the flags are saved: a part of a way that lay in an unloaded chunk when its switch was
 * pressed is put there once that chunk is loaded.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class RisingRoutes {
    /** The ways of the Grey Labyrinth, once their buildings are on the map: {@code RisingRoute.FROM_SWITCH_ROOM_TO_CORE.moved(...)}, {@code WATERWORKS_PIT.moved(...)}.
     * Until then only a tryout world has one, that of the gold room: with MCSLIME_TRYOUT set in the environment. Set to "all" it is for the world that has every building, and they all work. */
    public static final List<RisingRoute> ON_THE_MAP = onTheMap(System.getenv("MCSLIME_TRYOUT"));

    private static List<RisingRoute> onTheMap(@Nullable String tryout) {
        if (tryout == null) return List.of();
        if (!tryout.equals("all")) return List.of(RisingRoute.TERRARIUM_GOLD_PILLAR);
        return List.of(RisingRoute.FROM_SWITCH_ROOM_TO_CORE, RisingRoute.WATERWORKS_PIT, RisingRoute.WATERWORKS_TOWER, RisingRoute.SKY_PUZZLE_TOWER,
                RisingRoute.DREAM_PATHWAY, RisingRoute.DREAM_GATE, RisingRoute.DREAM_LIGHTHOUSE_GATE, RisingRoute.DREAM_ROTUNDA, RisingRoute.DREAM_CENTRAL_TOWER,
                RisingRoute.LAVA_MAZE, RisingRoute.LAVA_FLOOR_SWITCH,
                RisingRoute.TERRARIUM_PILLARS, RisingRoute.TERRARIUM_BEAM_DOOR, RisingRoute.TERRARIUM_JUNGLE, RisingRoute.TERRARIUM_HUNTER_DOOR,
                RisingRoute.TERRARIUM_ANGLER_DOOR, RisingRoute.TERRARIUM_GOLD_PILLAR);
    }

    /** A way for a test, in the level that runs it. */
    @VisibleForTesting
    public record Trial(ServerLevel level, RisingRoute route) {}

    @VisibleForTesting
    public static final List<Trial> TEST = new CopyOnWriteArrayList<>();

    /** How far a switch may stand from where its route has it, in blocks, and how often the ways are looked over, in ticks. */
    private static final int NEAR = 3, LOOK = 20;
    /** How far a door's cells may lie from where its route has it, in blocks, and how far from there the cell that holds its block entity. */
    private static final int ASIDE = 2, OWN = 6;
    /** How far the Vacpack's jet of water carries, and how many ticks a walkway that comes up from its foot takes for a row. */
    private static final double JET = 8;
    private static final int SLOW = 2;

    /** How far a walkway has come up, in rows, and the chunks that have their part of it. Of this run of the server only. */
    private static final class Progress {
        private int row = Integer.MAX_VALUE;
        private final Set<ChunkPos> done = new HashSet<>();
    }

    private static final Map<Rise, Progress> PROGRESS = new HashMap<>();

    private RisingRoutes() {}

    static {
        LinkNodeManager.addUnlockListener(RisingRoutes::unlocked);
    }

    /** However a flag was unlocked, by a switch of the route or by a light orb of the building: what it moves starts to. */
    private static void unlocked(ServerLevel level, String flag) {
        for (RisingRoute route : in(level)) {
            for (Rise r : route.rises()) if (r.flag().equals(flag)) PROGRESS.computeIfAbsent(r, k -> new Progress()).row = 0;
            for (Sink s : route.sinks()) if (s.flag().equals(flag)) Sinking.of(level, s).start(level);
            for (Slide s : route.slides()) if (s.flag().equals(flag)) Sinking.of(level, s).start(level);
            for (Leaf l : route.leaves()) if (l.flag().equals(flag)) Sinking.of(level, l).start(level);
            for (Lift l : route.lifts()) if (l.flag().equals(flag)) Sinking.of(level, l).start(level);
            for (Gate g : route.gates()) if (g.flag().equals(flag) && level.isLoaded(g.at())) LabyrinthTowerGateBlock.open(level, g.at());
            for (Door d : route.doors()) if (d.flag().equals(flag)) open(level, d);
            for (Clouds c : route.clouds()) if (c.flag().equals(flag)) {
                com.pryuan.mcslime.network.SyncProgressionPayload.syncToAll(level);   // each player's own game draws them and lets them down
                for (Switch s : route.switches()) if (s.flag().equals(flag))          // heard all over the road
                    level.playSound(null, s.at(), McSlimeSounds.LABYRINTH_CLOUDS_SINK.get(), SoundSource.BLOCKS, 8.0F, 1.0F);
            }
            for (All a : route.all()) if (a.of().contains(flag)) together(level, a);
        }
    }

    private static void together(ServerLevel level, All a) {
        if (a.of().stream().allMatch(f -> LinkNodeManager.isUnlocked(level, f))) LinkNodeManager.unlock(level, a.flag());
    }

    /** Opens the round door or the barred gate of which a cell is there, or next to there. */
    private static void open(ServerLevel level, Door d) {
        for (BlockPos p : BlockPos.withinBoxByManhattanDistance(d.at(), ASIDE, ASIDE, ASIDE)) {
            if (!level.isLoaded(p)) continue;
            Block is = level.getBlockState(p).getBlock();
            if (is instanceof LabyrinthRoundDoorBlock) LabyrinthRoundDoorBlock.open(level, p);
            else if (is instanceof LabyrinthCopperGateBlock) LabyrinthCopperGateBlock.open(level, p);
            else if (is instanceof WaterworksGateBlock) WaterworksGateBlock.open(level, p);
            else continue;
            return;
        }
    }

    /** Whether the door or gate whose block entity is at {@code at} is one of a route: then it opens with its own flag, and not with any switch near it. */
    public static boolean paired(ServerLevel level, BlockPos at) {
        for (RisingRoute route : in(level)) for (Door d : route.doors()) if (d.at().closerThan(at, OWN)) return true;
        return false;
    }

    /** As if the server had been stopped and started again: only the flags are left. */
    @VisibleForTesting
    public static void forget(RisingRoute route) {
        route.rises().forEach(PROGRESS::remove);
        route.sinks().forEach(Sinking::forget);
        route.slides().forEach(Sinking::forget);
        route.leaves().forEach(Sinking::forget);
        route.lifts().forEach(Sinking::forget);
    }

    /** The sea of clouds of the labyrinth, for the client; null if the map has none. */
    public static @Nullable Clouds clouds() {
        for (RisingRoute route : ON_THE_MAP) if (!route.clouds().isEmpty()) return route.clouds().getFirst();
        for (Trial t : TEST) if (LabyrinthDimension.isLabyrinth(t.level()) && !t.route().clouds().isEmpty()) return t.route().clouds().getFirst();
        return null;
    }

    private static List<RisingRoute> in(ServerLevel level) {
        List<RisingRoute> own = LabyrinthDimension.isLabyrinth(level) ? ON_THE_MAP : List.of();
        if (TEST.isEmpty()) return own;
        List<RisingRoute> all = new ArrayList<>(own);
        for (Trial t : TEST) if (t.level() == level) all.add(t.route());
        return all;
    }

    /** A switch at this spot has been pressed. Returns the flag it stands for, or null if it is no route's. */
    public static @Nullable String pressed(ServerLevel level, BlockPos at) {
        for (RisingRoute route : in(level)) {
            for (Switch s : route.switches()) {
                if (!s.at().closerThan(at, NEAR)) continue;
                LinkNodeManager.unlock(level, s.flag());
                return s.flag();
            }
        }
        return null;
    }

    // --- targets

    /** Presses the targets that {@code met} picks. True if one of them had not been pressed before. */
    private static boolean press(ServerLevel level, Predicate<AABB> met) {
        boolean first = false;
        for (RisingRoute route : in(level)) {
            for (Target t : route.targets()) {
                if (!met.test(t.box()) || !LinkNodeManager.unlock(level, t.flag())) continue;
                first = true;
                Vec3 at = t.box().getCenter();
                level.playSound(null, at.x, at.y, at.z, McSlimeSounds.LABYRINTH_SWITCH_PRESS.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                McSlimeMod.LOGGER.info("[RisingRoute] {} unlocked by its target at {}", t.flag(), BlockPos.containing(at).toShortString());
            }
        }
        return first;
    }

    /** The Vacpack's jet of water, from the player's eye. A wall before the target stops it. */
    public static boolean jet(ServerLevel level, Player by, Vec3 eye, Vec3 look) {
        Vec3 end = eye.add(look.scale(JET));
        return press(level, box -> {
            Optional<Vec3> hit = box.contains(eye) ? Optional.of(eye) : box.clip(eye, end);
            // the target lies in the blocks of its wall: what is hit half a block before it is that wall
            return hit.isPresent() && level.clip(new ClipContext(eye, hit.get(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getLocation().closerThan(hit.get(), 0.5);
        });
    }

    /** Something shot by the Vacpack, on its way {@code from} here {@code to} there within a tick. */
    public static boolean struck(ServerLevel level, AABB from, AABB to) {
        Vec3 start = from.getCenter(), end = to.getCenter();
        return press(level, box -> {
            AABB wide = box.inflate(to.getXsize() / 2 + 0.05, to.getYsize() / 2 + 0.05, to.getZsize() / 2 + 0.05);
            return wide.contains(start) || wide.contains(end) || wide.clip(start, end).isPresent();
        });
    }

    @VisibleForTesting
    public static boolean touched(ServerLevel level, Player p) {
        return !p.isSpectator() && press(level, box -> box.inflate(0.05).intersects(p.getBoundingBox()));
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity().isSpectator()) return;
        Vec3 at = event.getHitVec().getLocation();
        if (!press(level, box -> box.inflate(0.05).contains(at))) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    // --- every tick

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        List<RisingRoute> routes = in(level);
        if (routes.isEmpty()) return;
        boolean look = level.getGameTime() % LOOK == 0;
        for (ServerPlayer p : level.players()) touched(level, p);
        for (RisingRoute route : routes) {
            for (ServerPlayer p : level.players()) soften(route, p);
            for (Clouds c : route.clouds()) if (!LinkNodeManager.isUnlocked(level, c.flag())) for (ServerPlayer p : List.copyOf(level.players())) lostIn(level, c, p);
            for (Rise r : route.rises()) if (LinkNodeManager.isUnlocked(level, r.flag())) rise(level, r, look);
            for (Sink s : route.sinks()) {
                Sinking.of(level, s).tick(level, LinkNodeManager.isUnlocked(level, s.flag()), look);
                if (look && s.then() != null && Sinking.of(level, s).arrived()) LinkNodeManager.unlock(level, s.then());
            }
            for (Slide s : route.slides()) Sinking.of(level, s).tick(level, LinkNodeManager.isUnlocked(level, s.flag()), look);
            for (Leaf l : route.leaves()) Sinking.of(level, l).tick(level, LinkNodeManager.isUnlocked(level, l.flag()), look);
            for (Lift l : route.lifts()) Sinking.of(level, l).tick(level, LinkNodeManager.isUnlocked(level, l.flag()), look);
            if (!look) continue;
            for (Ball b : route.balls()) if (LinkNodeManager.isUnlocked(level, b.flag())) show(level, b);
            for (All a : route.all()) together(level, a);
            for (Door d : route.doors()) if (level.isLoaded(d.at()) && LinkNodeManager.isUnlocked(level, d.flag())) open(level, d);
            for (Gate g : route.gates()) if (level.isLoaded(g.at())) gate(level, g, LinkNodeManager.isUnlocked(level, g.flag()));
            for (Aim a : route.aims()) if (level.isLoaded(a.source()) && LinkNodeManager.isUnlocked(level, a.flag())) aim(level, route, a);
        }
    }

    /** Whoever falls through a soft place lands unhurt, as from a Labyrinth geyser. */
    @VisibleForTesting
    public static boolean soften(RisingRoute route, Player p) {
        if (p.fallDistance <= 2 || p.isSpectator()) return false;
        for (AABB box : route.soft()) {
            if (!box.contains(p.position())) continue;
            p.setIgnoreFallDamageFromCurrentImpulse(true, new Vec3(p.getX(), p.level().getMinY() - 1, p.getZ()));
            return true;
        }
        return false;
    }

    /** Whoever sinks into a sea of clouds that still hides its way is brought back to where they last stood, as from the clouds under the labyrinth. */
    @VisibleForTesting
    public static boolean lostIn(ServerLevel level, Clouds c, ServerPlayer p) {
        if (p.isSpectator() || p.isCreative() || !p.isAlive() || !CloudSea.CORE_ROAD.swallows(p.getX() - c.by().getX(), p.getY() - c.by().getY(), p.getZ() - c.by().getZ())) return false;
        CloudSeaSafetyHandler.rescueFromCloudSea(level, p, p.getData(McSlimeAttachments.SAFE_ANCHOR));
        return true;
    }

    /** Shut there until its flag is unlocked. Unlocked while it was not loaded it opens when it is. */
    private static void gate(ServerLevel level, Gate g, boolean unlocked) {
        if (unlocked) LabyrinthTowerGateBlock.open(level, g.at());
        else if (level.getBlockState(g.at()).isAir()) level.setBlock(g.at(), McSlimeBlocks.LABYRINTH_TOWER_GATE.get().defaultBlockState()
                .setValue(LabyrinthTowerGateBlock.FACING, g.facing()).setValue(LabyrinthTowerGateBlock.TALL, g.tall()), Block.UPDATE_CLIENTS);
    }

    private static void aim(ServerLevel level, RisingRoute route, Aim a) {
        for (Door d : route.doors()) {
            if (!d.flag().equals(a.flag())) continue;
            if (!level.isLoaded(d.at()) || level.getBlockState(d.at()).getValueOrElse(LabyrinthCopperGateBlock.GATE, LabyrinthCopperGateBlock.Gate.OPEN) != LabyrinthCopperGateBlock.Gate.OPEN) return;
        }
        if (level.getBlockEntity(a.source()) instanceof LightSourceBlock.LightSourceBlockEntity source && !a.at().equals(source.aim())) source.setAim(a.at());
    }

    private static void show(ServerLevel level, Ball b) {
        if (!level.isLoaded(b.at()) || level.getBlockState(b.at()).getBlock() instanceof PortalSwitchBlock) return;
        level.setBlock(b.at(), McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState().setValue(PortalSwitchBlock.FACING, Direction.SOUTH)
                .setValue(PortalSwitchBlock.ACTIVE, LinkNodeManager.isUnlocked(level, b.pressed())), Block.UPDATE_ALL);
    }

    private static void rise(ServerLevel level, Rise r, boolean look) {
        Progress now = PROGRESS.computeIfAbsent(r, k -> new Progress());
        if (now.row == Integer.MAX_VALUE && !look) return;
        Optional<StructureTemplate> template = level.getServer().getStructureTemplateManager().get(r.structure());
        if (template.isEmpty()) return;
        Vec3i size = template.get().getSize();
        BoundingBox all = BoundingBox.fromCorners(r.low(), r.low().offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1));
        if (now.row != Integer.MAX_VALUE) {
            boolean up = r.towards() == Direction.UP;
            if (up && level.getGameTime() % SLOW != 0) return;
            boolean first = now.row == 0;
            BoundingBox row = row(all, r.towards(), now.row++);
            if (row != null) {
                if (first && in(level).stream().flatMap(o -> o.clouds().stream()).noneMatch(c -> c.flag().equals(r.flag()))) sound(level, AABB.of(all).getCenter(), up);   // under clouds the clouds are what one hears
                chunks(row).filter(c -> level.hasChunk(c.x(), c.z())).forEach(c -> put(level, template.get(), r.low(), within(row, c)));
                if (up) lift(level, row);
                return;
            }
            now.row = Integer.MAX_VALUE;
        }
        chunks(all).filter(c -> !now.done.contains(c) && level.hasChunk(c.x(), c.z())).forEach(c -> {
            put(level, template.get(), r.low(), within(all, c));
            now.done.add(c);
        });
    }

    /** One sound for the whole way up, as long as that takes: 40 and 46 ticks for the bridges, 62 for the walkway. */
    private static void sound(ServerLevel level, Vec3 at, boolean up) {
        level.playSound(null, at.x, at.y, at.z, (up ? McSlimeSounds.LABYRINTH_WALKWAY_RISE : McSlimeSounds.LABYRINTH_BRIDGE_RISE).get(), SoundSource.BLOCKS, up ? 2.0F : 3.0F, 1.0F);
    }

    /** Whoever stands on a walkway that comes up goes up with it, and is not walled in. */
    private static void lift(ServerLevel level, BoundingBox row) {
        for (Entity e : level.getEntities((Entity) null, AABB.of(row), e -> !e.isSpectator() && !e.isPassenger())) {
            if (level.noBlockCollision(e, e.getBoundingBox().deflate(1.0E-3))) continue;
            AABB up = e.getBoundingBox().move(0, row.maxY() + 1 - e.getY(), 0);
            if (level.noBlockCollision(e, up.deflate(1.0E-3))) e.teleportTo(e.getX(), row.maxY() + 1, e.getZ());
        }
    }

    /** The {@code n}th row of a box on the way {@code towards} its far end; null past that. */
    private static @Nullable BoundingBox row(BoundingBox all, Direction towards, int n) {
        if (towards == Direction.UP) return n >= all.getYSpan() ? null : new BoundingBox(all.minX(), all.minY() + n, all.minZ(), all.maxX(), all.minY() + n, all.maxZ());
        boolean x = towards.getAxis() == Direction.Axis.X;
        if (n >= (x ? all.getXSpan() : all.getZSpan())) return null;
        int at = switch (towards) {
            case EAST -> all.minX() + n;
            case WEST -> all.maxX() - n;
            case SOUTH -> all.minZ() + n;
            case NORTH -> all.maxZ() - n;
            default -> throw new IllegalArgumentException("a walkway comes up sideways or from its foot, not " + towards);
        };
        return x ? new BoundingBox(at, all.minY(), all.minZ(), at, all.maxY(), all.maxZ()) : new BoundingBox(all.minX(), all.minY(), at, all.maxX(), all.maxY(), at);
    }

    static Stream<ChunkPos> chunks(BoundingBox box) {
        return ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4));
    }

    private static BoundingBox within(BoundingBox box, ChunkPos c) {
        return new BoundingBox(Math.max(box.minX(), c.getMinBlockX()), box.minY(), Math.max(box.minZ(), c.getMinBlockZ()),
                Math.min(box.maxX(), c.getMaxBlockX()), box.maxY(), Math.min(box.maxZ(), c.getMaxBlockZ()));
    }

    private static void put(ServerLevel level, StructureTemplate template, BlockPos low, BoundingBox only) {
        template.placeInWorld(level, low, low, new StructurePlaceSettings().setBoundingBox(only).setKnownShape(true), level.getRandom(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PROGRESS.clear();
        Sinking.clear();
    }
}
