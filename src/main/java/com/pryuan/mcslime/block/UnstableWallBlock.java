package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Unmineable shimmering Prisma barrier wall inside the Grey Labyrinth. A {@link NullifierBlock} within {@link #REACH}
 * of it, and nearer to it than to any other wall, makes the whole wall (all connected blocks) {@link #OPEN}: nothing to
 * see, to touch or to click. With the last one gone it closes again, once nobody stands in it and no player would be
 * shut in behind it. Blocks that are gone, as in worlds from when the Nullifier dissolved them, stay gone.
 */
public class UnstableWallBlock extends Block {
    /** Far more than any wall has (the map's has 26). A bigger one never changes: never only a part of it. */
    private static final int MAX_BLOCKS = 1024;
    /** How far a player's surroundings are followed to see whether there is a way out. */
    private static final int MAX_ROOM = 8000;
    /** How many blocks away a Nullifier may stand, diagonals included. */
    public static final int REACH = 2;
    /** False by default, so walls saved before it existed load closed. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public UnstableWallBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_MAGENTA)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .randomTicks()
                .lightLevel(s -> s.getValue(OPEN) ? 0 : 10));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    /** Nothing is drawn between two blocks of a wall; over all of them lies one film ({@code UnstableFilm}). */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        return neighbor == state || super.skipRendering(state, neighbor, side);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos);
    }

    /** Puts right what no Nullifier could: one that went while this chunk was away, a wall the map was laid anew with. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos);
    }

    /** The walls near {@code pos}, where a Nullifier was put down or taken away, open or close; how many blocks changed. */
    public static int refreshAround(ServerLevel level, BlockPos pos) {
        Set<BlockPos> done = new HashSet<>();
        int changed = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH))) {
            if (done.contains(p) || !isWall(level, p)) continue;
            done.addAll(connected(level, p));
            changed += refresh(level, p.immutable());
        }
        return changed;
    }

    public static boolean anyOpenAround(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH)))
            if (isWall(level, p) && level.getBlockState(p).getValue(OPEN)) return true;
        return false;
    }

    /** Opens or closes the wall {@code start} is part of, by whether a Nullifier stands near it; how many blocks changed. */
    private static int refresh(ServerLevel level, BlockPos start) {
        Set<BlockPos> wall = connected(level, start);
        if (wall.isEmpty()) return 0;
        AABB box = new AABB(start);
        for (BlockPos p : wall) box = box.minmax(new AABB(p));
        BlockPos min = BlockPos.containing(box.minX - REACH, box.minY - REACH, box.minZ - REACH), max = BlockPos.containing(box.maxX - 1 + REACH, box.maxY - 1 + REACH, box.maxZ - 1 + REACH);
        if (!level.hasChunksAt(min, max)) return 0;   // part of it, or of where a Nullifier could be, is away: leave it for later
        boolean open = false;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof NullifierBlock) || !wall.contains(nearest(level, p))) continue;
            open = true;
            if (!s.getValue(NullifierBlock.LIT)) level.setBlock(p, s.setValue(NullifierBlock.LIT, true), Block.UPDATE_ALL);
        }
        boolean opens = open;
        List<BlockPos> change = wall.stream().filter(p -> level.getBlockState(p).getValue(OPEN) != opens).toList();
        if (change.isEmpty()) return 0;
        if (!open) {
            AABB near = box.inflate(48.0D);
            // not on top of somebody, and not with somebody behind it
            if (!level.getEntitiesOfClass(LivingEntity.class, box, e -> !e.isSpectator() && wall.stream().anyMatch(p -> e.getBoundingBox().intersects(new AABB(p)))).isEmpty()
                    || level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && near.contains(p.position()) && shutIn(level, wall, p.blockPosition()))) {
                level.scheduleTick(start, level.getBlockState(start).getBlock(), 20);
                return 0;
            }
        }
        for (BlockPos p : change) {
            level.setBlock(p, level.getBlockState(p).setValue(OPEN, open), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.WITCH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.04);
        }
        level.playSound(null, BlockPos.containing(box.getCenter()), (open ? McSlimeSounds.UNSTABLE_WALL_OPEN : McSlimeSounds.UNSTABLE_WALL_CLOSE).get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return change.size();
    }

    private static boolean isWall(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof UnstableWallBlock;
    }

    /** The wall block a Nullifier at {@code pos} works on: the nearest within {@link #REACH}, if there is one. */
    private static @Nullable BlockPos nearest(Level level, BlockPos pos) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH))) {
            if (best != null && (p.distSqr(pos) > best.distSqr(pos) || p.distSqr(pos) == best.distSqr(pos) && p.compareTo(best) >= 0)) continue;
            if (isWall(level, p)) best = p.immutable();
        }
        return best;
    }

    /** With {@code wall} closed, is there no way out from {@code from}, and is the wall what stands in the way? */
    private static boolean shutIn(ServerLevel level, Set<BlockPos> wall, BlockPos from) {
        BlockPos start = free(level, from) ? from : from.above();   // standing on half a block
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.immutable());
        queue.add(start.immutable());
        boolean atWall = false;
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = cur.relative(d);
                if (wall.contains(next)) atWall = true;
                else if (!seen.contains(next) && free(level, next)) {
                    if (seen.size() >= MAX_ROOM) return false;
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return atWall;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** The wall block at {@code start} and those it touches, one through another; none if there are more than {@link #MAX_BLOCKS}. */
    private static Set<BlockPos> connected(ServerLevel level, BlockPos start) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        if (!isWall(level, start)) return seen;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.immutable());
        queue.add(start.immutable());
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = cur.relative(d);
                if (!seen.contains(next) && isWall(level, next)) {
                    if (seen.size() >= MAX_BLOCKS) return Set.of();
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
