package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The burst end of a Grey Labyrinth 2 x 2 pipe (SR2 labyPipe01_burst): the pipe's last block torn open, the shell's
 * shards bent out at its mouth. No water source runs out of it (coordinator: particles or a still look only): its lower
 * blocks drip water from the torn lip. The part, axis and way the mouth faces are a {@link LabyrinthPipeFittingBlock}'s.
 */
public class LabyrinthPipeBurstBlock extends LabyrinthPipeFittingBlock {
    public LabyrinthPipeBurstBlock(Properties properties) {
        super(properties, 16, 0);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction.Axis axis = state.getValue(AXIS);
        int part = state.getValue(PART), a = part % 4, b = part / 4;
        // the cross axis that is up: y is the first cross axis of an x pipe, the second of a z pipe
        int up = axis == Direction.Axis.X ? a : b, side = axis == Direction.Axis.X ? b : a;
        if (up != 1 || random.nextInt(3) != 0) return;   // only the lower half drips
        double along = state.getValue(POSITIVE) ? 0.85 : 0.15;
        double across = side == 1 ? 0.55 + random.nextDouble() * 0.4 : 0.05 + random.nextDouble() * 0.4;
        double x = pos.getX() + (axis == Direction.Axis.X ? along : across);
        double z = pos.getZ() + (axis == Direction.Axis.Z ? along : across);
        level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.FALLING_WATER : ParticleTypes.DRIPPING_WATER,
                x, pos.getY() + 0.2, z, 0, 0, 0);
    }
}
