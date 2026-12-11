package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Lava Depths' potted lava plant (spec 4.7, the Slimepedia page at video 11:23): a basalt pot with a copper band
 * and a glowing succulent that now and then spits a small burst of fire straight up. Only a decoration: the fire is
 * particles and does not burn anything.
 */
public class LavaPlantPotBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(5.0, 0.0, 5.0, 11.0, 6.0, 11.0);

    public LavaPlantPotBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.45;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0) {   // a little smoke and the odd flame over the leaves all the time
            level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.3, y + 0.4,
                    z + (random.nextDouble() - 0.5) * 0.3, 0.0, 0.02, 0.0);
        }
        if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.2, y + 0.3,
                    z + (random.nextDouble() - 0.5) * 0.2, 0.0, 0.01, 0.0);
        }
        if (random.nextInt(14) == 0) {  // the spit: a column of fire and a couple of lava drops
            for (int k = 0; k < 8; k++) {
                level.addParticle(ParticleTypes.FLAME, x + (random.nextDouble() - 0.5) * 0.12, y + 0.2,
                        z + (random.nextDouble() - 0.5) * 0.12, (random.nextDouble() - 0.5) * 0.02,
                        0.10 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.02);
            }
            level.addParticle(ParticleTypes.LAVA, x, y + 0.3, z, 0.0, 0.0, 0.0);
            level.playLocalSound(x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.25F,
                    1.4F + random.nextFloat() * 0.3F, false);
        }
    }
}
