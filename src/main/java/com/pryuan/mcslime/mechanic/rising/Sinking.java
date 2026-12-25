package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Sink;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lets the platform of a {@link Sink} down, a block at a time, when its flag is unlocked and all of it is loaded. Otherwise, and after the
 * server was stopped on the way, each chunk gets the platform as it is when it is down, at the next look. Of what else is in those places
 * nothing is touched.
 */
final class Sinking {
    /** Ticks for a block, and how long after it has come down a fall beside it does not hurt either. */
    static final int STEP = 4, CALM = 40;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<Sink, Sinking> ALL = new HashMap<>();

    private final Sink sink;
    /** The platform with its geyser as it stands at first, and every block that is ever at a place while it goes down. */
    private final Map<BlockPos, BlockState> up = new HashMap<>();
    private final Map<BlockPos, Set<BlockState>> ever = new HashMap<>();
    private final BoundingBox box;
    private final Set<ChunkPos> done = new HashSet<>();
    /** How far down it is while it moves, and the tick of its next step; -1 when it stands. */
    private int down = -1;
    private long next;
    private int calm;

    private Sinking(ServerLevel level, Sink sink) {
        this.sink = sink;
        var template = level.getServer().getStructureTemplateManager().get(sink.structure());
        if (template.isEmpty()) McSlimeMod.LOGGER.error("[RisingRoute] no structure {}", sink.structure());
        else read(template.get().save(new CompoundTag()));
        if (sink.geyser() != null) up.putAll(McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().cells(sink.geyser()));
        for (int k = 0; k <= sink.drop(); k++) at(k).forEach((p, s) -> ever.computeIfAbsent(p, q -> new HashSet<>()).add(s));
        box = BoundingBox.encapsulatingPositions(ever.keySet()).orElse(new BoundingBox(sink.low()));
    }

    private void read(CompoundTag tag) {
        List<BlockState> palette = new ArrayList<>();
        for (var t : tag.getListOrEmpty("palette")) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, (CompoundTag) t));
        for (var t : tag.getListOrEmpty("blocks")) {
            CompoundTag b = (CompoundTag) t;
            ListTag at = b.getListOrEmpty("pos");
            BlockState state = palette.get(b.getIntOr("state", 0));
            if (!state.isAir()) up.put(sink.low().offset(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), state);
        }
    }

    private static Sinking of(ServerLevel level, Sink sink) {
        return ALL.computeIfAbsent(sink, s -> new Sinking(level, s));
    }

    static void forget(Sink sink) {
        ALL.remove(sink);
    }

    static void clear() {
        ALL.clear();
    }

    /** The blocks when it is {@code k} down. */
    private Map<BlockPos, BlockState> at(int k) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        up.forEach((p, s) -> { if (p.getY() - k >= sink.low().getY()) out.put(p.below(k), s); });
        return out;
    }

    private boolean loaded(ServerLevel level) {
        return RisingRoutes.chunks(box).allMatch(c -> level.hasChunk(c.x(), c.z()));
    }

    static void start(ServerLevel level, Sink sink) {
        Sinking s = of(level, sink);
        if (!s.loaded(level)) return;
        s.down = 0;
        s.next = level.getGameTime() + STEP;
        Vec3 at = AABB.of(s.box).getCenter();
        level.playSound(null, at.x, at.y, at.z, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 0.8F);
        McSlimeMod.LOGGER.info("[RisingRoute] {} sinks {} blocks at {}", sink.structure(), sink.drop(), sink.low().toShortString());
    }

    static void tick(ServerLevel level, Sink sink, boolean unlocked, boolean look) {
        Sinking s = of(level, sink);
        if (!unlocked) {
            if (look && sink.geyser() != null && s.loaded(level)) s.geyser(level, 0);
            return;
        }
        if (s.down >= 0) {
            if (s.loaded(level)) {
                s.ease(level);
                if (level.getGameTime() >= s.next) s.step(level);
                return;
            }
            s.down = -1;
        }
        if (s.calm > 0) {
            s.calm--;
            s.ease(level);
        }
        if (look) s.settle(level);
    }

    private void step(ServerLevel level) {
        Map<BlockPos, BlockState> before = at(down), now = at(++down);
        List<Entity> riders = level.getEntities((Entity) null, AABB.of(box).expandTowards(0, 2, 0), e -> !e.isSpectator() && !e.isPassenger() && rides(e, before));
        for (BlockPos p : before.keySet()) if (!now.containsKey(p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        now.forEach((p, s) -> level.setBlock(p, s, QUIET));
        geyser(level, down);
        riders.forEach(e -> carry(level, e));
        push(level, now);
        double x = (box.minX() + box.maxX() + 1) / 2.0, z = (box.minZ() + box.maxZ() + 1) / 2.0;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState()), x, sink.low().getY() + 0.2, z, 24, 1.2, 0.1, 1.2, 0.05);
        next = level.getGameTime() + STEP;
        if (down < sink.drop()) return;
        down = -1;
        calm = CALM;
        RisingRoutes.chunks(box).forEach(done::add);
    }

    /** Puts the platform down in the chunks that do not have it so. A block that is no part of it, a player's for one, stays. */
    private void settle(ServerLevel level) {
        List<ChunkPos> todo = RisingRoutes.chunks(box).filter(c -> !done.contains(c) && level.hasChunk(c.x(), c.z())).toList();
        if (todo.isEmpty()) return;
        Map<BlockPos, BlockState> end = at(sink.drop());
        ever.forEach((p, states) -> {
            if (!todo.contains(ChunkPos.containing(p))) return;
            BlockState is = level.getBlockState(p), to = end.getOrDefault(p, Blocks.AIR.defaultBlockState());
            if (is != to && (end.containsKey(p) || states.contains(is))) level.setBlock(p, to, QUIET);
        });
        done.addAll(todo);
        if (sink.geyser() != null && level.isLoaded(sink.geyser())) geyser(level, sink.drop());
        if (loaded(level)) push(level, end);
    }

    /** The geyser where it is {@code k} down, there and awake only at the bottom. */
    private void geyser(ServerLevel level, int k) {
        if (sink.geyser() == null) return;
        BlockPos middle = sink.geyser().below(k);
        if (!(level.getBlockEntity(middle) instanceof LabyrinthGeyserBlockEntity))
            McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().cells(middle).forEach((p, s) -> level.setBlock(p, s, QUIET));
        if (level.getBlockEntity(middle) instanceof LabyrinthGeyserBlockEntity geyser) geyser.setAsleep(k < sink.drop());
    }

    private static boolean rides(Entity e, Map<BlockPos, BlockState> platform) {
        if (e instanceof Player p && p.getAbilities().flying) return false;
        AABB is = e.getBoundingBox().deflate(1.0E-3, 0, 1.0E-3);
        double below = e instanceof Player ? 0.4 : 0.1;                       // what the server knows of a player is a little old
        return BlockPos.betweenClosedStream(new AABB(is.minX, is.minY - below, is.minZ, is.maxX, is.minY - 0.01, is.maxZ)).anyMatch(platform::containsKey);
    }

    /**
     * Down with it. By itself one would fall a block behind at every step. A player's own game moves the player, and to be set somewhere is a
     * jerk: so a push, with which a block is fallen in just {@link #STEP} ticks.
     */
    private static void carry(ServerLevel level, Entity e) {
        if (e instanceof Player p) {
            Vec3 v = p.getKnownMovement();
            if (v.y > 0.1) return;                                             // jumps
            p.setDeltaMovement(v.x, -0.15, v.z);
            p.syncVelocity = true;
        } else if (level.noBlockCollision(e, e.getBoundingBox().deflate(1.0E-3).move(0, -1, 0))) {
            e.setPos(e.getX(), e.getY() - 1, e.getZ());
        }
    }

    /** Whoever rides on it, or steps off it on the way, does not get hurt. */
    private void ease(ServerLevel level) {
        AABB around = AABB.of(box).inflate(2, 0, 2).expandTowards(0, 3, 0);
        for (Entity e : level.getEntities((Entity) null, around, e -> !e.isSpectator())) e.resetFallDistance();
    }

    /** Whoever the platform has come down on is set beside it, as near as there is room, or else on top. */
    private void push(ServerLevel level, Map<BlockPos, BlockState> now) {
        int floor = now.keySet().stream().mapToInt(BlockPos::getY).max().orElse(box.minY()) + 1;
        for (Entity e : level.getEntities((Entity) null, AABB.of(box), e -> !e.isSpectator() && !e.isPassenger() && !e.noPhysics)) {
            AABB is = e.getBoundingBox().deflate(1.0E-3);
            if (BlockPos.betweenClosedStream(is).noneMatch(now::containsKey) || level.noBlockCollision(e, is)) continue;
            Vec3 to = beside(level, e, is);
            if (to == null) to = new Vec3(e.getX(), floor, e.getZ());
            e.teleportTo(to.x, to.y, to.z);
            e.resetFallDistance();
        }
    }

    private static @Nullable Vec3 beside(ServerLevel level, Entity e, AABB is) {
        for (double r = 0.25; r <= 8; r += 0.25) for (int i = 0; i < 16; i++) {
            double x = r * Math.cos(i * Math.PI / 8), z = r * Math.sin(i * Math.PI / 8);
            if (level.noBlockCollision(e, is.move(x, 0, z))) return e.position().add(x, 0, z);
        }
        return null;
    }
}
