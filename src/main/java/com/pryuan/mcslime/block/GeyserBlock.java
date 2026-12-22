package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * Unmineable hydrothermal geyser vent that launches players and slimes upward
 * to reach cliff terraces (Ember Valley, Powderfall Bluffs, Waterworks).
 */
public class GeyserBlock extends Block {
    public static final BooleanProperty ERUPTING = BooleanProperty.create("erupting");
    public static final double LAUNCH_VELOCITY_Y = 1.25D;

    public GeyserBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .lightLevel(s -> s.getValue(ERUPTING) ? 8 : 2));
        registerDefaultState(stateDefinition.any().setValue(ERUPTING, true).setValue(GeyserGround.PROPERTY, GeyserGround.STONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ERUPTING, GeyserGround.PROPERTY);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(GeyserGround.PROPERTY,
                GeyserGround.around(ctx.getLevel(), ctx.getClickedPos(), GeyserGround.STONE));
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
        return GeyserGround.GEYSER_SHAPE;
    }

    /** The jet's rumble (client only, about every few ticks near the player): the sound side keeps asking from then on. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockPos p = pos.immutable();
        GeyserSounds.near(level, p, () -> level.getBlockState(p).is(this) && level.getBlockState(p).getValue(ERUPTING));
    }

    private static final java.util.Map<Long, Long> LAST_BOOST_SOUND = new java.util.HashMap<>();

    /** The SR2 launch clip runs 1-2 s: one per geyser per second, however often something lands on it. */
    static boolean boostSoundReady(ServerLevel sl, BlockPos pos) {
        long now = sl.getGameTime();
        Long last = LAST_BOOST_SOUND.get(pos.asLong());
        if (last != null && now - last < 20L && now >= last) return false;
        LAST_BOOST_SOUND.put(pos.asLong(), now);
        return true;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!state.getValue(ERUPTING)) return;
        if (entity instanceof LivingEntity living) {
            Vec3 cur = living.getDeltaMovement();
            if (cur.y < LAUNCH_VELOCITY_Y * 0.85D) {
                living.setDeltaMovement(cur.x, LAUNCH_VELOCITY_Y, cur.z);
                living.fallDistance = 0.0F;
                if (level instanceof ServerLevel sl) {
                    if (boostSoundReady(sl, pos)) sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
                    sl.sendParticles(ParticleTypes.SPLASH,
                            pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                            14, 0.25, 0.45, 0.25, 0.15);
                    sl.sendParticles(ParticleTypes.CLOUD,
                            pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                            6, 0.2, 0.35, 0.2, 0.08);
                }
            }
        }
    }
}
