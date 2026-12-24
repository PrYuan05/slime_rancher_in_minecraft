package com.pryuan.mcslime.mechanic.disruption;

import com.pryuan.mcslime.block.UnstablePortalBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.world.labyrinth.spawn.GroundScanPointSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Makes unstable portals ({@link UnstablePortalBlock}) turn up near players in the disrupted area of the Labyrinth.
 * There is always one to be found during a disruption: an Unstable Plort lasts a minute, and not every area has a
 * Stabilizing Gate, so this is what keeps the Nullifier (and with it the Prisma Plorts it costs) within reach.
 */
public final class UnstablePortals {
    /** Ticks between tries, and the chance a try makes one: about 10 s on average. */
    public static final int INTERVAL_TICKS = 100;
    public static final float CHANCE = 0.5F;
    /** None is made while another stands this close to the player. */
    public static final double SPACING = 32.0D;
    /** How far from the player, and how far up or down. */
    public static final double MIN_DIST = 4.0D, MAX_DIST = 14.0D;
    public static final int UP_DOWN = 3;
    private static final int TRIES = 24;

    /** Lower halves of the portals made this session. Only spaces them out: each portal ends by itself. */
    private static final Set<BlockPos> MADE = new HashSet<>();

    private UnstablePortals() {}

    static void tick(ServerLevel level) {
        if (!LabyrinthDimension.isLabyrinth(level) || level.getGameTime() % INTERVAL_TICKS != 0) return;
        MADE.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(McSlimeBlocks.UNSTABLE_PORTAL.get()));
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !PrismaDisruptionManager.isDisruptedAt(level, player.blockPosition())) continue;
            if (MADE.stream().anyMatch(p -> p.closerToCenterThan(player.position(), SPACING))) continue;
            if (level.getRandom().nextFloat() >= CHANCE) continue;
            BlockPos at = findSpot(level, player, level.getRandom());
            if (at != null) open(level, at);
        }
    }

    /**
     * A free two-high spot on a floor in the disrupted area that the player can see, or null. One with room all round is taken
     * first: the portal's golden ring is wider than its block, and a wall right beside it cuts a piece off.
     */
    @Nullable
    public static BlockPos findSpot(ServerLevel level, ServerPlayer player, RandomSource r) {
        BlockPos tight = null;
        for (int i = 0; i < TRIES; i++) {
            double a = r.nextDouble() * Math.PI * 2.0D, d = MIN_DIST + r.nextDouble() * (MAX_DIST - MIN_DIST);
            BlockPos at = BlockPos.containing(player.getX() + Math.cos(a) * d, player.getY(), player.getZ() + Math.sin(a) * d);
            for (int dy = 0; dy <= UP_DOWN; dy++) {
                for (int s : dy == 0 ? new int[]{0} : new int[]{dy, -dy}) {
                    BlockPos p = at.above(s);
                    if (level.isLoaded(p) && fits(level, p) && PrismaDisruptionManager.isDisruptedAt(level, p) && sees(level, player, p)) {
                        if (roomy(level, p)) return p;
                        if (tight == null) tight = p;
                    }
                }
            }
        }
        return tight;
    }

    private static boolean fits(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && GroundScanPointSource.isStandable(level, p);
    }

    /** Nothing solid in the three by three blocks round it, three high: the ring is 2.3 wide, turns to the viewer and ends 2.6 over the floor. */
    public static boolean roomy(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 2, 1)))
            if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) return false;
        return true;
    }

    /** In sight, so never inside a locked vault next door. */
    private static boolean sees(ServerLevel level, ServerPlayer player, BlockPos p) {
        return level.clip(new ClipContext(player.getEyePosition(), Vec3.atBottomCenterOf(p.above()),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    public static void open(ServerLevel level, BlockPos at) {
        BlockState portal = McSlimeBlocks.UNSTABLE_PORTAL.get().defaultBlockState();
        level.setBlock(at, portal, Block.UPDATE_ALL);
        level.setBlock(at.above(), portal, Block.UPDATE_ALL);
        MADE.add(at.immutable());
        level.playSound(null, at, McSlimeSounds.PRISMA_POP.get(), SoundSource.BLOCKS, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.WAX_ON, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 24, 0.4, 0.8, 0.4, 0.05);
    }
}
