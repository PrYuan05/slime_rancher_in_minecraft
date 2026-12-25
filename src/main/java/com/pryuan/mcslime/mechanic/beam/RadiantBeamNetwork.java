package com.pryuan.mcslime.mechanic.beam;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightOrbBlock;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.PrismaUpperBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.disruption.FlameBarrier;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic radiant light-beam raycaster: up to 48 blocks per segment, up to 8 reflections
 * through {@link RadiantProjectorBlock}, charging {@link LightOrbBlockEntity} to 20 ticks for
 * permanent {@code ProgressionSavedData} gate unlock.
 * <p>
 * A leg runs straight along an axis or, from a diagonal projector, 45 degrees across, one block in x and z each step.
 * Only the blocks it steps into are hit (devices, orbs, walls); a diagonal step squeezing between two solid blocks at
 * its sides is stopped, one solid side lets it through ({@link #squeezed}). A leg that meets no device that way takes
 * hold of the nearest one beside it ({@link BeamSnap}), if no wall stands between them.
 * <p>
 * The beams are kept per level and sent to every player in it, on arrival and whenever one changes.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class RadiantBeamNetwork {
    public static final int MAX_SEGMENT_LENGTH = 48;
    public static final int MAX_BOUNCES = 8;

    /** What a leg ends on: a device, a wall square to it, a wall facing along x or z (a leg 45 degrees across), or nothing. */
    public enum End {
        LINK, WALL, WALL_X, WALL_Z, AIR;

        public boolean isWall() { return this == WALL || this == WALL_X || this == WALL_Z; }
    }

    /** One leg: the blocks it runs between, and the points it is drawn between, from a lens to the surface it meets. */
    public record BeamSegment(BlockPos from, BlockPos to, End end, Vec3 start, Vec3 tip) {}

    private static final Map<ResourceKey<Level>, Map<BlockPos, List<BeamSegment>>> ACTIVE = new ConcurrentHashMap<>();

    private RadiantBeamNetwork() {}

    /**
     * Whether a diagonal step from {@code from} by ({@code dx}, {@code dz}) is wedged between solid blocks on both of
     * its sides (the x neighbour and the z neighbour). A straight step never is.
     */
    public static boolean squeezed(BlockPos from, int dx, int dz, java.util.function.Predicate<BlockPos> solid) {
        if (dx == 0 || dz == 0) return false;
        return solid.test(from.offset(dx, 0, 0)) && solid.test(from.offset(0, 0, dz));
    }

    private static boolean blocks(BlockState state) {
        return state.isSolidRender() && !state.isAir();
    }

    private static boolean isDevice(BlockState state) {
        return state.getBlock() instanceof RadiantProjectorBlock || state.getBlock() instanceof LightOrbBlock;
    }

    public static List<BeamSegment> traceAndCharge(ServerLevel level, BlockPos sourcePos, Direction initialDir, int chargeStepTicks) {
        return traceAndCharge(level, sourcePos, new int[]{initialDir.getStepX(), initialDir.getStepY(), initialDir.getStepZ()}, chargeStepTicks);
    }

    /** As {@link #traceAndCharge(ServerLevel, BlockPos, Direction, int)}, starting along {@code step} = {dx, dy, dz}. */
    public static List<BeamSegment> traceAndCharge(ServerLevel level, BlockPos sourcePos, int[] initialStep, int chargeStepTicks) {
        List<BeamSegment> segments = new ArrayList<>();
        Set<BlockPos> visitedProjectors = new HashSet<>();

        BlockPos origin = sourcePos;
        int[] dir = initialStep;

        for (int bounce = 0; bounce <= MAX_BOUNCES; bounce++) {
            Vec3 start = Vec3.atCenterOf(origin).add(unit(dir).scale(bounce == 0 ? SOURCE_LENS : dir[1] != 0 ? PROJECTOR_TOP : PROJECTOR_DISH));
            Leg leg = straight(level, origin, dir);
            if (leg.device == null) {
                BeamSnap.Target t = BeamSnap.pick(origin, dir, devicesNear(level, origin, visitedProjectors), clearFrom(level, origin, start));
                if (t != null) leg = new Leg(t.aim(), End.LINK, null, t.device());
            }
            BlockState device = leg.device != null ? level.getBlockState(leg.device) : null;
            Vec3 tip = device != null ? surface(device, leg.to, start) : leg.tip;
            if (!leg.to.equals(origin) || segments.isEmpty()) segments.add(new BeamSegment(origin, leg.to, leg.end, start, tip));

            if (device == null) break;
            if (device.getBlock() instanceof RadiantProjectorBlock) {
                if (!visitedProjectors.add(leg.device)) break;
                RadiantProjectorBlock.reached(level, leg.device, device);
                origin = leg.to;
                dir = RadiantProjectorBlock.beamStep(device);
            } else {
                if (level.getBlockEntity(leg.device) instanceof LightOrbBlockEntity orb) orb.addCharge(level, chargeStepTicks);
                break;
            }
        }

        BlockPos key = sourcePos.immutable();
        List<BeamSegment> now = List.copyOf(segments);
        List<BeamSegment> before = ACTIVE.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(key, now);
        if (!now.equals(before)) {
            PacketDistributor.sendToPlayersInDimension(level, new SyncBeamsPayload(level.dimension(), false, Map.of(key, now)));
            if (before != null) sound(level, held(before), held(now));
        }
        return now;
    }

    /** Where a beam has hold of its devices, in the order it comes to them. */
    private static List<BlockPos> held(List<BeamSegment> beam) {
        return beam.stream().filter(leg -> leg.end == End.LINK).map(BeamSegment::to).toList();
    }

    /** One sound for the first device a beam has let go of and one for the first it has newly taken hold of, however many follow behind them. */
    private static void sound(ServerLevel level, List<BlockPos> before, List<BlockPos> now) {
        before.stream().filter(p -> !now.contains(p)).findFirst()
                .ifPresent(p -> level.playSound(null, p, McSlimeSounds.ENERGY_LINK_DISCONNECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F));
        now.stream().filter(p -> !before.contains(p) && !charging(level, p)).findFirst()
                .ifPresent(p -> level.playSound(null, p, McSlimeSounds.ENERGY_LINK_CONNECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F));
    }

    /** An orb that has yet to be charged is heard once it is ({@link LightOrbBlockEntity#addCharge}), not before. */
    private static boolean charging(ServerLevel level, BlockPos aim) {
        BlockState state = level.getBlockState(aim);
        if (state.getBlock() instanceof PrismaUpperBlock) state = level.getBlockState(aim.below());
        return state.getBlock() instanceof LightOrbBlock && !state.getValue(LightOrbBlock.ACTIVATED);
    }

    /** Where a leg ends: the block, on what, the point (null at a device, see {@link #surface}) and the device there. */
    private record Leg(BlockPos to, End end, @Nullable Vec3 tip, @Nullable BlockPos device) {}

    /** The leg straight along {@code dir}: to the first device or wall, or as far as a beam goes. */
    private static Leg straight(ServerLevel level, BlockPos origin, int[] dir) {
        BlockPos end = origin;
        Vec3 half = new Vec3(dir[0] * 0.5D, dir[1] * 0.5D, dir[2] * 0.5D);
        for (int step = 1; step <= MAX_SEGMENT_LENGTH; step++) {
            BlockPos prev = end;
            BlockPos cur = origin.offset(dir[0] * step, dir[1] * step, dir[2] * step);
            if (!level.hasChunkAt(cur)) return new Leg(cur, End.AIR, Vec3.atCenterOf(cur), null);
            if (squeezed(prev, dir[0], dir[2], p -> blocks(level.getBlockState(p))))
                return new Leg(prev, End.WALL, Vec3.atCenterOf(prev).add(half), null);
            Vec3 flames = FlameBarrier.stops(level, Vec3.atCenterOf(prev), Vec3.atCenterOf(cur));
            if (flames != null) return new Leg(cur, End.AIR, flames, null);
            BlockState state = level.getBlockState(cur);
            // 兩格高機關的鏡盤／靶心球在上半格（光束高度）：打到上半格等於打到下面的機關
            BlockPos devicePos = state.getBlock() instanceof PrismaUpperBlock ? cur.below() : cur;
            if (isDevice(level.getBlockState(devicePos))) return new Leg(cur, End.LINK, null, devicePos);
            if (blocks(state)) {
                End wall = End.WALL;
                if (dir[0] != 0 && dir[2] != 0) {
                    // the wall goes on beside the block it meets: it faces the way it does there
                    if (blocks(level.getBlockState(prev.offset(dir[0], 0, 0)))) wall = End.WALL_X;
                    else if (blocks(level.getBlockState(prev.offset(0, 0, dir[2])))) wall = End.WALL_Z;
                }
                return new Leg(cur, wall, Vec3.atCenterOf(cur).subtract(half), null);
            }
            end = cur;
        }
        return new Leg(end, End.AIR, Vec3.atCenterOf(end), null);
    }

    /** Every device a beam from {@code origin} could turn to; the projectors it has been through already are not among them. */
    private static List<BeamSnap.Target> devicesNear(ServerLevel level, BlockPos origin, Set<BlockPos> visited) {
        List<BeamSnap.Target> out = new ArrayList<>();
        int r = (int) BeamSnap.RANGE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int cx = origin.getX() - r >> 4; cx <= origin.getX() + r >> 4; cx++) for (int cz = origin.getZ() - r >> 4; cz <= origin.getZ() + r >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            // one lower: a device whose upper half is in range may stand below it
            int low = Math.max(level.getMinSectionY(), origin.getY() - r - 1 >> 4), high = Math.min(level.getMaxSectionY(), origin.getY() + r >> 4);
            for (int cy = low; cy <= high; cy++) {
                LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                if (section.hasOnlyAir() || !section.maybeHas(RadiantBeamNetwork::isDevice)) continue;
                for (int i = 0; i < 4096; i++) {
                    BlockState st = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                    if (!isDevice(st)) continue;
                    p.set(SectionPos.sectionToBlockCoord(cx, i & 15), SectionPos.sectionToBlockCoord(cy, i >> 8), SectionPos.sectionToBlockCoord(cz, i >> 4 & 15));
                    if (visited.contains(p)) continue;
                    BlockPos device = p.immutable();
                    BlockPos aim = level.getBlockState(device.above()).getBlock() instanceof PrismaUpperBlock ? device.above() : device;
                    if (aim.equals(origin)) continue;
                    boolean up = st.getBlock() instanceof LightOrbBlock || st.getValue(RadiantProjectorBlock.AIM_UP);
                    out.add(new BeamSnap.Target(device, aim, up ? null : RadiantProjectorBlock.beamStep(st)));
                }
            }
        }
        return out;
    }

    /** Whether no wall and no rainbow flames stand between a lens and a device. */
    private static java.util.function.Predicate<BeamSnap.Target> clearFrom(ServerLevel level, BlockPos origin, Vec3 start) {
        return t -> BlockGetter.traverseBlocks(start, Vec3.atCenterOf(t.aim()), t, (target, q) ->
                q.equals(origin) || q.equals(target.aim()) || level.hasChunkAt(q) && !blocks(level.getBlockState(q)) ? null : Boolean.FALSE, target -> Boolean.TRUE)
                && FlameBarrier.stops(level, start, Vec3.atCenterOf(t.aim())) == null;
    }

    // How far from the middle of its block a beam leaves or meets a device. BeamDeviceModelsTest holds the models against them.
    static final double SOURCE_LENS = 0.375D, PROJECTOR_DISH = 0.5D, PROJECTOR_TOP = 0.3D, PROJECTOR_BALL = 0.85D, PROJECTOR_BODY = 0.3D, ORB = 0.42D;

    private static Vec3 unit(int[] step) { return new Vec3(step[0], step[1], step[2]).normalize(); }

    /** Where a beam from {@code start} meets the device: the disc on a projector's back, if it comes from there, else its near side. */
    private static Vec3 surface(BlockState device, BlockPos aim, Vec3 start) {
        Vec3 mid = Vec3.atCenterOf(aim), way = mid.subtract(start).normalize();
        if (!(device.getBlock() instanceof RadiantProjectorBlock)) return mid.subtract(way.scale(ORB));
        int[] step = RadiantProjectorBlock.beamStep(device);
        Vec3 facing = unit(step);
        return step[1] == 0 && way.dot(facing) > 0.35D ? mid.subtract(facing.scale(PROJECTOR_BALL)) : mid.subtract(way.scale(PROJECTOR_BODY));
    }

    public static void clearSource(@Nullable Level level, BlockPos sourcePos) {
        if (!(level instanceof ServerLevel server)) return;
        Map<BlockPos, List<BeamSegment>> here = ACTIVE.get(server.dimension());
        if (here != null && here.remove(sourcePos) != null)
            PacketDistributor.sendToPlayersInDimension(server, new SyncBeamsPayload(server.dimension(), false, Map.of(sourcePos.immutable(), List.of())));
    }

    /** Whether some source's beam ends at the projector standing at {@code pos}, or did when it was last traced. */
    public static boolean reaches(Level level, BlockPos pos) {
        BlockPos up = pos.above();
        boolean tall = level.getBlockState(up).getBlock() instanceof PrismaUpperBlock;
        for (List<BeamSegment> legs : ACTIVE.getOrDefault(level.dimension(), Map.of()).values())
            for (BeamSegment leg : legs)
                if (leg.end == End.LINK && (leg.to.equals(pos) || tall && leg.to.equals(up))) return true;
        return false;
    }

    /** The beams of every level on this server. */
    public static List<BeamSegment> getAllActiveSegments() {
        List<BeamSegment> out = new ArrayList<>();
        for (var level : ACTIVE.values()) level.values().forEach(out::addAll);
        return out;
    }

    /** The beams of one level, by source. */
    public static Map<BlockPos, List<BeamSegment>> activeIn(Level level) {
        return Map.copyOf(ACTIVE.getOrDefault(level.dimension(), Map.of()));
    }

    /** What a player arriving in {@code level} is sent. */
    public static SyncBeamsPayload allIn(Level level) { return new SyncBeamsPayload(level.dimension(), true, activeIn(level)); }

    private static void sendAll(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer()) PacketDistributor.sendToPlayer(sp, allIn(sp.level()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { sendAll(event); }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) { sendAll(event); }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { sendAll(event); }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { ACTIVE.clear(); }
}
