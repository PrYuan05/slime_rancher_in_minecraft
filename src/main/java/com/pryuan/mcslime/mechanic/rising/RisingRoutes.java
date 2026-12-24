package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Ball;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Door;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Rise;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Switch;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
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
import java.util.stream.Stream;

/**
 * Opens the ways of {@link RisingRoute}. Only the flags are saved: a part of a way that lay in an unloaded chunk when its switch was
 * pressed is put there once that chunk is loaded.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class RisingRoutes {
    /** The ways of the Grey Labyrinth, once their buildings are on the map: {@code RisingRoute.FROM_SWITCH_ROOM_TO_CORE.moved(...)}. */
    public static final List<RisingRoute> ON_THE_MAP = List.of();

    /** A way for a test, in the level that runs it. */
    @VisibleForTesting
    public record Trial(ServerLevel level, RisingRoute route) {}

    @VisibleForTesting
    public static final List<Trial> TEST = new CopyOnWriteArrayList<>();

    /** How far a switch may stand from where its route has it, in blocks, and how often the ways are looked over, in ticks. */
    private static final int NEAR = 3, LOOK = 20;

    /** How far a walkway has come up, in rows, and the chunks that have their part of it. Of this run of the server only. */
    private static final class Progress {
        private int row = Integer.MAX_VALUE;
        private final Set<ChunkPos> done = new HashSet<>();
    }

    private static final Map<Rise, Progress> PROGRESS = new HashMap<>();

    private RisingRoutes() {}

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
                if (!LinkNodeManager.isUnlocked(level, s.flag())) {
                    for (Rise r : route.rises()) if (r.flag().equals(s.flag())) PROGRESS.computeIfAbsent(r, k -> new Progress()).row = 0;
                    LinkNodeManager.unlock(level, s.flag());
                }
                return s.flag();
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        List<RisingRoute> routes = in(level);
        if (routes.isEmpty()) return;
        boolean look = level.getGameTime() % LOOK == 0;
        for (RisingRoute route : routes) {
            for (ServerPlayer p : level.players()) soften(route, p);
            for (Rise r : route.rises()) if (LinkNodeManager.isUnlocked(level, r.flag())) rise(level, r, look);
            if (!look) continue;
            for (Ball b : route.balls()) if (LinkNodeManager.isUnlocked(level, b.flag())) show(level, b);
            for (Door d : route.doors()) if (level.isLoaded(d.at()) && LinkNodeManager.isUnlocked(level, d.flag())) LabyrinthRoundDoorBlock.open(level, d.at());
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
            BoundingBox row = row(all, r.towards(), now.row++);
            if (row != null) {
                chunks(row).filter(c -> level.hasChunk(c.x(), c.z())).forEach(c -> put(level, template.get(), r.low(), within(row, c)));
                return;
            }
            now.row = Integer.MAX_VALUE;
        }
        chunks(all).filter(c -> !now.done.contains(c) && level.hasChunk(c.x(), c.z())).forEach(c -> {
            put(level, template.get(), r.low(), within(all, c));
            now.done.add(c);
        });
    }

    /** The {@code n}th row of a box on the way {@code towards} its far end; null past that. */
    private static @Nullable BoundingBox row(BoundingBox all, Direction towards, int n) {
        boolean x = towards.getAxis() == Direction.Axis.X;
        if (n >= (x ? all.getXSpan() : all.getZSpan())) return null;
        int at = switch (towards) {
            case EAST -> all.minX() + n;
            case WEST -> all.maxX() - n;
            case SOUTH -> all.minZ() + n;
            case NORTH -> all.maxZ() - n;
            default -> throw new IllegalArgumentException("a walkway comes up sideways, not " + towards);
        };
        return x ? new BoundingBox(at, all.minY(), all.minZ(), at, all.maxY(), all.maxZ()) : new BoundingBox(all.minX(), all.minY(), at, all.maxX(), all.maxY(), at);
    }

    private static Stream<ChunkPos> chunks(BoundingBox box) {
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
    }
}
