package com.pryuan.mcslime.block;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Grey Labyrinth's warp pad: a glowing ring set into the floor that links sub-zones, like the SR2 labyrinth's
 * teleporters. Stand on it for {@link #DWELL_TICKS} (so walking across it does nothing) and it sends you to its
 * partner: the Impossible Sky's plaza and the Dream Land gate landing or the Waterworks gatehouse both ways, and the
 * far Dream islands one way back to the central island (never past a puzzle door). The links come from
 * {@link LabyrinthLayout#warps()}; it reuses the gadget teleporter's sounds and portal particles.
 */
public class LabyrinthWarpPadBlock extends Block {
    public static final int DWELL_TICKS = 30;
    public static final int COOLDOWN_TICKS = 60;
    /** Per player: {pad pos, ticks stood on it, last game time seen}. */
    private static final Map<UUID, long[]> DWELL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    /** Extra links outside the labyrinth (GameTests). */
    private static final Map<Long, BlockPos> EXTRA = new ConcurrentHashMap<>();

    public LabyrinthWarpPadBlock(Properties properties) {
        super(properties.lightLevel(s -> 9));
    }

    /** Links the pad at {@code from} to an arrival point {@code to} (the block the player lands on top of). */
    public static void link(BlockPos from, BlockPos to) { EXTRA.put(from.asLong(), to.immutable()); }

    public static void unlink(BlockPos from) { EXTRA.remove(from.asLong()); }

    /** Where the pad at {@code pad} sends a player (the floor block they land on), or null. */
    public static BlockPos target(Level level, BlockPos pad) {
        BlockPos extra = EXTRA.get(pad.asLong());
        if (extra != null) return extra;
        if (!level.dimension().equals(LabyrinthDimension.LEVEL)) return null;
        for (LabyrinthLayout.Warp w : LabyrinthLayout.get().warps())
            if (w.x() == pad.getX() && w.y() == pad.getY() && w.z() == pad.getZ()) return new BlockPos(w.tx(), w.ty(), w.tz());
        return null;
    }

    /**
     * Called every server tick for each player in the labyrinth (and by the GameTest): counts the ticks the player has
     * stood on one pad and warps them once it reaches {@link #DWELL_TICKS}. Returns whether this call warped them.
     */
    public static boolean playerTick(ServerLevel level, Player player) {
        UUID id = player.getUUID();
        long now = level.getGameTime();
        if (now < COOLDOWN_UNTIL.getOrDefault(id, 0L)) return false;
        BlockPos pad = player.blockPosition().below();
        if (!(level.getBlockState(pad).getBlock() instanceof LabyrinthWarpPadBlock) || !player.onGround()) {
            DWELL.remove(id);
            return false;
        }
        long[] d = DWELL.get(id);
        if (d == null || d[0] != pad.asLong() || now - d[2] > 2) d = new long[]{pad.asLong(), 0, now};
        d[1]++;
        d[2] = now;
        DWELL.put(id, d);
        if (d[1] % 6 == 1)
            level.sendParticles(ParticleTypes.PORTAL, pad.getX() + 0.5, pad.getY() + 1.1, pad.getZ() + 0.5, 10, 0.35, 0.5, 0.35, 0.3);
        if (d[1] < DWELL_TICKS) return false;
        DWELL.remove(id);
        BlockPos to = target(level, pad);
        if (to == null) return false;
        COOLDOWN_UNTIL.put(id, now + COOLDOWN_TICKS);
        level.playSound(null, pad.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
        player.teleportTo(level, to.getX() + 0.5, to.getY() + 1.05, to.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), false);
        player.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.PORTAL, to.getX() + 0.5, to.getY() + 1.0, to.getZ() + 0.5, 24, 0.4, 0.6, 0.4, 0.1);
        level.playSound(null, to.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendOverlayMessage(Component.translatable("message.mcslime.labyrinth_warp.warped"));
        return true;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0)
            level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(),
                    0, 0.15, 0);
    }
}
