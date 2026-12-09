package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A glowing seam of aurora light in the ice between Powderfall's chiseled monoliths: a flat, walk-through strip whose
 * animated texture drifts teal to magenta (self-lit faces, a fixed light level set at worldgen, nothing switches at
 * dusk). At night thin mist rises from it, client side only.
 */
public class AuroraCrackBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public AuroraCrackBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        long t = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (t < 12500L || t > 23500L) return;
        for (int k = 0; k < 2; k++) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + random.nextDouble(), pos.getY() + 0.15,
                    pos.getZ() + random.nextDouble(), 0.0, 0.02 + random.nextDouble() * 0.03, 0.0);
        }
        if (random.nextInt(3) == 0) {   // now and then a slow, larger puff
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                    (random.nextDouble() - 0.5) * 0.01, 0.025, (random.nextDouble() - 0.5) * 0.01);
        }
    }
}
