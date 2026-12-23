package com.pryuan.mcslime.block;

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

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Unmineable shimmering Prisma barrier wall inside the Grey Labyrinth. A {@link NullifierBlock} within {@link #REACH}
 * of any block of it makes the whole wall (every connected block, up to {@link #MAX_BFS_BLOCKS}) {@link #OPEN}: nothing
 * to see, to touch or to click. With the last one gone it closes again, once nobody stands in it.
 */
public class UnstableWallBlock extends Block {
    public static final int MAX_BFS_BLOCKS = 64;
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
        // part of it, or of where a Nullifier could be, is not loaded: leave it for later
        if (!level.hasChunksAt(BlockPos.containing(box.minX - REACH, box.minY - REACH, box.minZ - REACH), BlockPos.containing(box.maxX + REACH, box.maxY + REACH, box.maxZ + REACH))) return 0;
        boolean open = wall.stream().anyMatch(p -> nullifierBy(level, p));
        List<BlockPos> change = wall.stream().filter(p -> level.getBlockState(p).getValue(OPEN) != open).toList();
        if (change.isEmpty()) return 0;
        if (!open && !level.getEntitiesOfClass(LivingEntity.class, box, e -> !e.isSpectator()).isEmpty()) {
            level.scheduleTick(start, level.getBlockState(start).getBlock(), 10);   // not on top of somebody
            return 0;
        }
        for (BlockPos p : change) {
            level.setBlock(p, level.getBlockState(p).setValue(OPEN, open), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.WITCH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.04);
        }
        level.playSound(null, start, com.pryuan.mcslime.registry.McSlimeSounds.UNSTABLE_WALL_CRUMBLE.get(), SoundSource.BLOCKS, 1.0F, open ? 0.95F : 0.7F);
        return change.size();
    }

    private static boolean isWall(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof UnstableWallBlock;
    }

    private static boolean nullifierBy(ServerLevel level, BlockPos wall) {
        for (BlockPos p : BlockPos.betweenClosed(wall.offset(-REACH, -REACH, -REACH), wall.offset(REACH, REACH, REACH)))
            if (level.getBlockState(p).getBlock() instanceof NullifierBlock) return true;
        return false;
    }

    /** The wall block at {@code start} and those it touches, one through another, up to {@link #MAX_BFS_BLOCKS}. */
    private static Set<BlockPos> connected(ServerLevel level, BlockPos start) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        if (!isWall(level, start)) return seen;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.immutable());
        queue.add(start.immutable());
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            for (Direction d : Direction.values()) {
                if (seen.size() >= MAX_BFS_BLOCKS) return seen;
                BlockPos next = cur.relative(d);
                if (!seen.contains(next) && isWall(level, next)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
