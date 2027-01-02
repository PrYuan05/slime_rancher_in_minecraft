package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LightOrbBlock;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Leaf;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Lift;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Orb;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Sink;
import com.pryuan.mcslime.mechanic.rising.RisingRoute.Slide;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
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
 * Lets the platform of a {@link Sink} or a {@link Leaf} down, that of a {@link Slide} out of its wall, or a {@link Lift} up or down, a block at a time,
 * when its flag is unlocked and all of it is loaded. Otherwise, and after the server was stopped on the way, each chunk gets the platform as it is in the end, at the next look.
 * Of what else is in those places nothing is touched.
 */
final class Sinking {
    /** Ticks for a block, and how long after it has come down a fall beside it does not hurt either. */
    static final int STEP = 4, CALM = 40;
    /** How long after a {@link Lift} has arrived its geyser wakes: time to step off, or it would throw whoever came with it straight back. */
    static final int WAKE = 60;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<Record, Sinking> ALL = new HashMap<>();

    private final Identifier structure;
    private final BlockPos low;
    private final int steps;
    private final @Nullable BlockPos geyser;
    /** The kind of geyser, how far it throws one up if that is not as usual, and the light orb that goes along. */
    private final LabyrinthGeyserBlock spout;
    private final boolean onCorner;
    private final int push;
    private final @Nullable Orb orb;
    /** The way it goes, and the structure's own box: nothing of it is to be seen outside that. */
    private final Direction towards;
    private final BoundingBox seen;
    /** Whether the structure is how it stands in the end, and not at first; whether it is the leaf of a door, seen only in its own hole; and whether it goes whole through the open air. */
    private final boolean comes, leaf, whole;
    /** The structure's blocks, with what is on it, and every place that a block of it is ever at. */
    private final Map<BlockPos, BlockState> up = new HashMap<>();
    private final Set<BlockPos> ever = new HashSet<>();
    private final BoundingBox box;
    private final Set<ChunkPos> done = new HashSet<>();
    /** How far down it is while it moves, and the tick of its next step; -1 when it stands. */
    private int down = -1;
    private long next;
    private int calm;

    private Sinking(ServerLevel level, Record way, Identifier structure, BlockPos low, Direction towards, int steps, @Nullable BlockPos geyser) {
        this.structure = structure;
        this.low = low;
        this.towards = towards;
        this.geyser = geyser;
        comes = way instanceof Slide;
        leaf = way instanceof Leaf;
        whole = way instanceof Lift;
        spout = (whole ? McSlimeBlocks.LABYRINTH_GEYSER : McSlimeBlocks.LABYRINTH_GEYSER_SMALL).get();
        push = way instanceof Lift l && l.geyser() != null ? l.geyser().push() : 0;
        onCorner = way instanceof Lift l && l.geyser() != null && l.geyser().onCorner();
        orb = way instanceof Lift l ? l.orb() : null;
        var template = level.getServer().getStructureTemplateManager().get(structure);
        if (template.isEmpty()) McSlimeMod.LOGGER.error("[RisingRoute] no structure {}", structure);
        else read(template.get().save(new CompoundTag()));
        if (geyser != null) up.putAll(spout.cells(geyser, onCorner));
        if (orb != null) {
            up.put(orb.at(), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
            up.put(orb.at().above(), McSlimeBlocks.PRISMA_UPPER.get().defaultBlockState());
        }
        // down to the low corner: what hangs higher than that comes down to it whole
        Set<BlockPos> corners = new HashSet<>(up.keySet());
        corners.add(low);
        if (whole) up.keySet().forEach(p -> corners.add(p.relative(towards, steps)));
        seen = BoundingBox.encapsulatingPositions(corners).orElseThrow();
        this.steps = leaf ? seen.getYSpan() : steps;
        for (int k = 0; k <= this.steps; k++) ever.addAll(at(k).keySet());
        box = seen;
    }

    private void read(CompoundTag tag) {
        List<BlockState> palette = new ArrayList<>();
        for (var t : tag.getListOrEmpty("palette")) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, (CompoundTag) t));
        for (var t : tag.getListOrEmpty("blocks")) {
            CompoundTag b = (CompoundTag) t;
            ListTag at = b.getListOrEmpty("pos");
            BlockState state = palette.get(b.getIntOr("state", 0));
            if (!state.isAir()) up.put(low.offset(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), state);
        }
    }

    static Sinking of(ServerLevel level, Sink s) {
        return ALL.computeIfAbsent(s, k -> new Sinking(level, k, s.structure(), s.low(), Direction.DOWN, s.drop(), s.geyser()));
    }

    static Sinking of(ServerLevel level, Leaf l) {
        return ALL.computeIfAbsent(l, k -> new Sinking(level, k, l.structure(), l.low(), Direction.DOWN, 0, null));
    }

    static Sinking of(ServerLevel level, Slide s) {
        return ALL.computeIfAbsent(s, k -> new Sinking(level, k, s.structure(), s.low(), s.towards(), s.steps(), null));
    }

    static Sinking of(ServerLevel level, Lift l) {
        return ALL.computeIfAbsent(l, k -> new Sinking(level, k, l.structure(), l.low(), l.by() > 0 ? Direction.UP : Direction.DOWN, Math.abs(l.by()), l.geyser() == null ? null : l.geyser().at()));
    }

    static void forget(Record platform) {
        ALL.remove(platform);
    }

    static void clear() {
        ALL.clear();
    }

    /** The blocks when it has gone {@code k} blocks. */
    private Map<BlockPos, BlockState> at(int k) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        up.forEach((p, s) -> {
            BlockPos to = p.relative(towards, comes ? k - steps : k);
            if (leaf ? up.containsKey(to) : seen.isInside(to)) out.put(to, s);
        });
        return out;
    }

    /** Whether it has that block there at some step of its way. */
    private boolean was(BlockPos p, BlockState is) {
        if (!ever.contains(p)) return false;
        for (int k = 0; k <= steps; k++) if (same(is, up.get(p.relative(towards, (comes ? steps : 0) - k)))) return true;
        return false;
    }

    /** A light orb is the same whether it shines or not, and so is a bell; and everything is whether it stands in water or not. */
    private static boolean same(BlockState is, @Nullable BlockState its) {
        return is == its || its != null && in(is, false) == in(its, false) || its != null && (is.getBlock() instanceof LightOrbBlock || is.getBlock() instanceof LabyrinthBigBellBlock) && its.is(is.getBlock());
    }

    /** Nothing in its way: air, or the water of the pool that it comes up through. */
    private static boolean open(BlockState is) {
        return is.isAir() || is.is(Blocks.WATER);
    }

    private static BlockState in(BlockState is, boolean water) {
        return is.trySetValue(BlockStateProperties.WATERLOGGED, water);
    }

    /** What moves through the water has it in its cells as well, or one would see a box of air about it. */
    private static void put(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s.hasProperty(BlockStateProperties.WATERLOGGED) ? in(s, level.getFluidState(p).isSourceOfType(Fluids.WATER)) : s, QUIET);
    }

    /** What closes behind it: water, if it stands beside there. */
    private BlockState behind(ServerLevel level, BlockPos p) {
        BlockPos beside = new BlockPos(box.minX() - 1, p.getY(), p.getZ());
        return (whole && level.isLoaded(beside) && level.getFluidState(beside).isSourceOfType(Fluids.WATER) ? Blocks.WATER : Blocks.AIR).defaultBlockState();
    }

    /** Rings of drops round it where it comes through the water. */
    private void ripple(ServerLevel level) {
        for (int y = box.maxY(); y >= box.minY(); y--) {
            BlockPos beside = new BlockPos(box.minX() - 1, y, box.getCenter().getZ());
            if (!level.getFluidState(beside).isSourceOfType(Fluids.WATER)) continue;
            if (y == box.maxY() || !level.getBlockState(beside.above()).isAir()) return;
            Vec3 at = AABB.of(box).getCenter();
            level.sendParticles(ParticleTypes.SPLASH, at.x, y + 1, at.z, 40, box.getXSpan() / 2.0, 0.05, box.getZSpan() / 2.0, 0.1);
            return;
        }
    }

    /** Whether it may put a block there, or take one away. What goes through the open air goes past whatever else there is; the others clear their ground. */
    private boolean free(ServerLevel level, BlockPos p, Map<BlockPos, BlockState> before) {
        if (!whole) return true;
        BlockState is = level.getBlockState(p);
        return open(is) || same(is, before.get(p));
    }

    private boolean loaded(ServerLevel level) {
        return RisingRoutes.chunks(box).allMatch(c -> level.hasChunk(c.x(), c.z()));
    }

    /** Whether it stands where it goes to, all of it. */
    boolean arrived() {
        return down < 0 && RisingRoutes.chunks(box).allMatch(done::contains);
    }

    void start(ServerLevel level) {
        if (!loaded(level)) return;
        down = 0;
        next = level.getGameTime() + STEP;
        Vec3 at = AABB.of(whole ? BoundingBox.encapsulatingPositions(up.keySet()).orElse(box) : box).getCenter();
        if (leaf) level.playSound(null, at.x, at.y, at.z, McSlimeSounds.PLORT_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
        else level.playSound(null, at.x, at.y, at.z, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 0.8F);
        McSlimeMod.LOGGER.info("[RisingRoute] {} goes {} blocks {} at {}", structure, steps, towards, low.toShortString());
    }

    void tick(ServerLevel level, boolean unlocked, boolean look) {
        if (!unlocked) {
            if (look && (geyser != null || orb != null) && loaded(level)) {
                geyser(level, 0, false);
                orb(level, 0);
            }
            if (look && leaf && loaded(level)) shut(level);
            return;
        }
        if (down >= 0) {
            if (loaded(level)) {
                ease(level);
                if (level.getGameTime() >= next) step(level);
                return;
            }
            down = -1;
        }
        if (calm > 0 && loaded(level)) {
            ease(level);
            if (--calm == 0) geyser(level, steps, true);
        }
        if (look) settle(level);
    }

    /** Puts the leaf in its hole, but never on somebody. A block that stands there already stays. */
    private void shut(ServerLevel level) {
        if (!level.getEntities((Entity) null, AABB.of(box), e -> !e.isSpectator() && !e.noPhysics).isEmpty()) return;
        up.forEach((p, s) -> { if (level.getBlockState(p).isAir()) level.setBlock(p, s, QUIET); });
    }

    private void step(ServerLevel level) {
        Map<BlockPos, BlockState> before = at(down), now = at(++down);
        List<Entity> riders = towards.getAxis() != Direction.Axis.Y ? List.of() : level.getEntities((Entity) null, AABB.of(box).expandTowards(0, 2, 0), e -> !e.isSpectator() && !e.isPassenger() && rides(e, before));
        for (BlockPos p : before.keySet()) if (!now.containsKey(p) && free(level, p, before)) level.setBlock(p, behind(level, p), QUIET);
        now.forEach((p, s) -> { if (free(level, p, before)) put(level, p, s); });
        geyser(level, down, down == steps && !whole);
        orb(level, down);
        shine(level, now);
        for (Entity e : riders) {
            if (towards == Direction.DOWN) carry(level, e);
            else along(level, e);
        }
        push(level, now);
        if (comes || now.size() < before.size()) dust(level, up);
        if (whole) ripple(level);
        next = level.getGameTime() + STEP;
        if (down < steps) return;
        down = -1;
        calm = whole ? WAKE : CALM;
        RisingRoutes.chunks(box).forEach(done::add);
    }

    /** The beam of a light source that comes down with it: at once, for the one it had is gone with every step. */
    private static void shine(ServerLevel level, Map<BlockPos, BlockState> now) {
        now.forEach((p, s) -> {
            if (s.getBlock() instanceof LightSourceBlock) RadiantBeamNetwork.traceAndCharge(level, p.above(), s.getValue(LightSourceBlock.FACING), 0);
        });
    }

    /** Crumbs of it where it goes into the ground, or comes out of the wall. */
    private void dust(ServerLevel level, Map<BlockPos, BlockState> now) {
        if (now.isEmpty()) return;   // its structure is missing
        Vec3 at = AABB.of(box).getCenter().add(Vec3.atLowerCornerOf(towards.getUnitVec3i()).multiply(box.getXSpan() / 2.0, box.getYSpan() / 2.0, box.getZSpan() / 2.0).scale(comes ? -1 : 1));
        double x = towards.getAxis() == Direction.Axis.X ? 0.1 : 1.2, y = towards.getAxis() == Direction.Axis.Y ? 0.1 : 1.2, z = towards.getAxis() == Direction.Axis.Z ? 0.1 : 1.2;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, now.values().iterator().next()), at.x, at.y + (towards == Direction.DOWN ? 0.2 : 0), at.z, 24, x, y, z, 0.05);
    }

    /** Puts the platform down in the chunks that do not have it so. A block that is no part of it, a player's for one, stays. */
    private void settle(ServerLevel level) {
        List<ChunkPos> todo = RisingRoutes.chunks(box).filter(c -> !done.contains(c) && level.hasChunk(c.x(), c.z())).toList();
        if (todo.isEmpty()) return;
        Map<BlockPos, BlockState> end = at(steps);
        for (BlockPos p : ever) {
            if (!todo.contains(ChunkPos.containing(p))) continue;
            BlockState is = level.getBlockState(p), to = end.containsKey(p) ? end.get(p) : behind(level, p);
            if (!same(is, to) && (end.containsKey(p) && (!whole || open(is)) || was(p, is))) put(level, p, to);
        }
        done.addAll(todo);
        if (geyser != null && level.isLoaded(geyser)) geyser(level, steps, true);
        if (orb != null && level.isLoaded(orb.at())) orb(level, steps);
        if (loaded(level)) push(level, end);
    }

    /** The geyser where it is after {@code k} steps, there and awake only at the end. */
    private void geyser(ServerLevel level, int k, boolean awake) {
        if (geyser == null) return;
        BlockPos middle = geyser.relative(towards, k);
        if (!(level.getBlockEntity(middle) instanceof LabyrinthGeyserBlockEntity)) spout.cells(middle, onCorner).forEach((p, s) -> level.setBlock(p, s, QUIET));
        if (!(level.getBlockEntity(middle) instanceof LabyrinthGeyserBlockEntity be)) return;
        if (push > 0 && be.lift() != push) be.setLift(push);
        be.setAsleep(!awake);
    }

    /** The light orb where it is after {@code k} steps. Its upper half comes by itself. */
    private void orb(ServerLevel level, int k) {
        if (orb == null) return;
        BlockPos at = orb.at().relative(towards, k);
        if (level.getBlockState(at).isAir()) level.setBlock(at, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), QUIET);
        if (level.getBlockEntity(at) instanceof LightOrbBlockEntity be && !be.getGateId().equals(orb.gate())) be.setGateId(orb.gate());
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

    /** Whoever the platform has come down on is set beside it, as near as there is room, or else on top. One that comes out of a wall, or goes through the open air, pushes them on before it. */
    private void push(ServerLevel level, Map<BlockPos, BlockState> now) {
        int floor = now.keySet().stream().mapToInt(BlockPos::getY).max().orElse(box.minY()) + 1;
        for (Entity e : level.getEntities((Entity) null, AABB.of(box), e -> !e.isSpectator() && !e.isPassenger() && !e.noPhysics)) {
            AABB is = e.getBoundingBox().deflate(1.0E-3);
            if (BlockPos.betweenClosedStream(is).noneMatch(now::containsKey) || level.noBlockCollision(e, is)) continue;
            e.resetFallDistance();
            if ((comes || whole) && along(level, e)) continue;
            Vec3 to = beside(level, e, is);
            if (to == null) to = new Vec3(e.getX(), floor, e.getZ());
            e.teleportTo(to.x, to.y, to.z);
        }
    }

    /** Takes them a block on, and up to a block more where that is no room yet: who stands a little in the ring on the floor stands in it a block further too. */
    private boolean along(ServerLevel level, Entity e) {
        AABB is = e.getBoundingBox().deflate(1.0E-3);
        for (int more = 0; more < 16; more++) {
            Vec3 on = Vec3.atLowerCornerOf(towards.getUnitVec3i()).scale(1 + more / 16.0);
            if (!level.noBlockCollision(e, is.move(on))) continue;
            e.teleportRelative(on.x, on.y, on.z);
            return true;
        }
        return false;
    }

    private static @Nullable Vec3 beside(ServerLevel level, Entity e, AABB is) {
        for (double r = 0.25; r <= 8; r += 0.25) for (int i = 0; i < 16; i++) {
            double x = r * Math.cos(i * Math.PI / 8), z = r * Math.sin(i * Math.PI / 8);
            if (level.noBlockCollision(e, is.move(x, 0, z))) return e.position().add(x, 0, z);
        }
        return null;
    }
}
