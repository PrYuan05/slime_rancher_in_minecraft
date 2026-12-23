package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Moondew flower (route A M3, SR2's Starlight Strand): a closed bud by day that opens at night and holds one drop of
 * Moondew Nectar, the Flutter Gordo's only food. Using an open flower picks the nectar; the flower closes at dawn and
 * fills again the next night. It grows on rock, grass and tree crowns and cannot be farmed: breaking it drops nothing.
 */
public class MoondewFlowerBlock extends VegetationBlock {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final BooleanProperty NECTAR = BooleanProperty.create("nectar");
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 11.0, 12.0);

    public MoondewFlowerBlock(BlockBehaviour.Properties properties) {
        super(properties.randomTicks().lightLevel(s -> s.getValue(OPEN) ? (s.getValue(NECTAR) ? 10 : 5) : 0));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(NECTAR, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, NECTAR);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Rock, grass and soil tops, and tree crowns (SR2 grows it "on the top of trees but also on sides of cliffs"). */
    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, Direction.UP) || state.is(BlockTags.LEAVES);
    }

    /** Night opens the bud with a fresh drop of nectar; day closes it again. */
    public static BlockState forTime(BlockState state, boolean night) {
        if (state.getValue(OPEN) == night) return state;
        return state.setValue(OPEN, night).setValue(NECTAR, night);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState next = forTime(state, level.isDarkOutside());
        if (next != state) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(OPEN) || !state.getValue(NECTAR)) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) {
            popResource(sl, pos, com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(sl, pos, new ItemStack(McSlimeItems.MOONDEW_NECTAR.get())));
            sl.setBlock(pos, state.setValue(NECTAR, false), Block.UPDATE_CLIENTS);
            sl.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.8F, 1.4F);
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN) && state.getValue(NECTAR) && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.75,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.01, 0);
        }
    }
}
