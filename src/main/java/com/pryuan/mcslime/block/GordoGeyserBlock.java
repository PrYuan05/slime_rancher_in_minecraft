package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * Route A Gordo geyser vent (Rainbow Fields grottos): a stronger hydrothermal jet than {@link GeyserBlock}.
 * An upward start speed of 2.1 blocks/tick carries a player about 22 blocks up (vanilla gravity 0.08, drag 0.98),
 * the level-design gate for early highlands that would otherwise need the jetpack. The original geyser block is
 * left untouched.
 */
public class GordoGeyserBlock extends Block {
    public static final double LAUNCH_VELOCITY_Y = 2.1D;

    public GordoGeyserBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .lightLevel(s -> 9)
                .randomTicks());
        registerDefaultState(stateDefinition.any().setValue(GeyserGround.PROPERTY, GeyserGround.SOFT_ROCK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GeyserGround.PROPERTY);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(GeyserGround.PROPERTY,
                GeyserGround.around(ctx.getLevel(), ctx.getClickedPos(), GeyserGround.SOFT_ROCK));
    }

    /** Re-reads the ground when the block below or beside changes (also run after structure templates place it). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return state.setValue(GeyserGround.PROPERTY, GeyserGround.around(level, pos, state.getValue(GeyserGround.PROPERTY)));
    }

    /** Set with {@code setBlock} (commands, templates in loaded chunks): pick the ground up from the neighbours. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level.isClientSide() || old.is(this)) return;
        GeyserGround g = GeyserGround.around(level, pos, state.getValue(GeyserGround.PROPERTY));
        if (g != state.getValue(GeyserGround.PROPERTY)) level.setBlock(pos, state.setValue(GeyserGround.PROPERTY, g), Block.UPDATE_CLIENTS);
    }

    /** Lets daylight through: the rim and the "virtual 3x3" apron are lit with this block's light, not just its glow. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return GeyserGround.GORDO_SHAPE;
    }


    /** Apex height in blocks above the vent for a vertical launch at {@code v0} blocks/tick (vanilla living-entity physics). */
    public static double apex(double v0) {
        double y = 0, v = v0;
        while (v > 0) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!(entity instanceof LivingEntity living)) return;
        Vec3 cur = living.getDeltaMovement();
        if (cur.y >= LAUNCH_VELOCITY_Y * 0.85D) return;
        living.setDeltaMovement(cur.x, LAUNCH_VELOCITY_Y, cur.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            if (GeyserBlock.boostSoundReady(sl, pos)) sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
            sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 24, 0.3, 0.8, 0.3, 0.2);
            sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 10, 0.25, 0.9, 0.25, 0.12);
        }
    }

    /** Falling back on the vent does not hurt (user, 2026-12-22); landing beside it still does. */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
    }

    /** A soft steam plume now and then, so the vent reads from a distance. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.05,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.18 + random.nextDouble() * 0.12, 0.0);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0.0, 0.4, 0.0);
        }
    }
}
