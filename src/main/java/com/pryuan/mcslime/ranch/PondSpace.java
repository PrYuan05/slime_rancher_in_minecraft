package com.pryuan.mcslime.ranch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * SR2 Pond as a corral upgrade: the top layer of ground inside the corral becomes still water (real water
 * source blocks), giving Puddle slimes a home, a water source for the Vacpack tank and a place to calm slimes
 * or defeat the Tarr. The corral's Plort Collector picks up the Puddle plorts. Removing it puts grass back.
 */
public final class PondSpace {
    /** Cells (ground block positions that become water) of this corral's floor. */
    static List<BlockPos> floorCells(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        AABB b = IncineratorSpace.bounds(zone);
        List<BlockPos> out = new ArrayList<>();
        for (int x = (int) Math.floor(b.minX); x <= (int) Math.floor(b.maxX); x++) {
            for (int z = (int) Math.floor(b.minZ); z <= (int) Math.floor(b.maxZ); z++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                // keep a thin dry rim along the walls (the stone rim covers it) so the water never spills out under the wall
                if (CorralZoneSavedData.distanceToWall(zone, x + 0.5, z + 0.5) < 0.35) continue;
                double gy = CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY());
                out.add(BlockPos.containing(x, gy - 1, z));
            }
        }
        return out;
    }

    private static boolean diggable(ServerLevel level, BlockPos p, BlockState st) {
        if (st.hasBlockEntity() || st.getDestroySpeed(level, p) < 0) return false;
        if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) return false;
        return !st.isAir() && st.getFluidState().isEmpty();
    }

    private static boolean isWildReplaceablePlant(BlockState st) {
        return st.is(Blocks.SHORT_GRASS) || st.is(Blocks.TALL_GRASS) || st.is(Blocks.FERN)
                || st.is(Blocks.LARGE_FERN) || st.is(Blocks.SNOW)
                || st.is(net.minecraft.tags.BlockTags.REPLACEABLE_BY_TREES);
    }

    /** Fills the floor with water. Returns how many blocks became water (0 = nowhere to put a pond). */
    public static int fill(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        int n = 0;
        for (BlockPos p : floorCells(level, zone)) {
            BlockState st = level.getBlockState(p);
            if (st.is(Blocks.WATER) || !st.getFluidState().isEmpty()) { n++; continue; }
            if (!diggable(level, p, st)) continue;
            BlockState above = level.getBlockState(p.above());
            if (!above.isAir() && isWildReplaceablePlant(above)) {
                ReplacedBlocks.record(level, p.above());   // wild grass, ferns, snow: back after draining (preserves player decor)
                level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            ReplacedBlocks.record(level, p);
            level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            n++;
        }
        if (n > 0) {
            level.playSound(null, BlockPos.containing(zone.midX(), zone.baseY(), zone.midZ()), com.pryuan.mcslime.registry.McSlimeSounds.POND_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.SPLASH, zone.midX(), zone.baseY() + 0.2, zone.midZ(), 60, 1.5, 0.1, 1.5, 0.1);
        }
        return n;
    }

    /**
     * Drains the pond: every water block the pond made gets back the block it replaced (sand, stone, dirt...) and the
     * plant that stood on it; cells with nothing remembered (ponds from older saves) fall back to grass / dirt.
     * Only still water sources on the floor layer are touched.
     */
    public static void drain(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        java.util.function.Predicate<BlockState> water = st -> st.is(Blocks.WATER) && st.getFluidState().isSource();
        for (BlockPos p : floorCells(level, zone)) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos q = p.above(dy);
                ReplacedBlocks.restore(level, q, water, (dy == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState());
            }
        }
        for (BlockPos p : floorCells(level, zone)) {   // then the plants, now that their ground is back
            for (int dy = 1; dy >= 0; dy--) ReplacedBlocks.restore(level, p.above(dy), BlockState::isAir, null);
        }
        level.playSound(null, BlockPos.containing(zone.midX(), zone.baseY(), zone.midZ()), com.pryuan.mcslime.registry.McSlimeSounds.POND_DRAIN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private PondSpace() {}
}
