package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Unmineable Powderfall Bluffs aurora light-bridge: solid and luminous at night
 * ({@code 12500..23500} day ticks, e.g. {@code 18000}), intangible during daytime ({@code 6000}).
 */
public class AuroraBridgeBlock extends Block {
    public static final BooleanProperty SOLID = BooleanProperty.create("solid");
    private static final VoxelShape SLAB_SHAPE = Block.box(0, 10, 0, 16, 16, 16);

    public AuroraBridgeBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .randomTicks()
                // fixed light: a day/night flip must not relight whole bridge spans (M1 freeze guard)
                .lightLevel(s -> 7));
        registerDefaultState(stateDefinition.any().setValue(SOLID, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SOLID);
    }

    public static boolean isAuroraNight(Level level) {
        long timeOfDay = Math.floorMod(level.getOverworldClockTime(), 24000L);
        return timeOfDay >= 12500L && timeOfDay <= 23500L;
    }

    public static boolean isSolidNow(BlockGetter level, BlockState state) {
        if (level instanceof Level l) {
            return isAuroraNight(l);
        }
        return state.hasProperty(SOLID) && state.getValue(SOLID);
    }

    public static void syncSolidState(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof AuroraBridgeBlock) {
            boolean night = isAuroraNight(level);
            if (state.getValue(SOLID) != night) {
                // clients only, no neighbour/shape updates: the flip is purely cosmetic + collision
                level.setBlock(pos, state.setValue(SOLID, night), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        syncSolidState(level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SLAB_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return isSolidNow(level, state) ? SLAB_SHAPE : Shapes.empty();
    }
}
