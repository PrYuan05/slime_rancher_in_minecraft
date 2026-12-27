package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Incinerator: an open-topped furnace bowl. Food (fruit, veggies, meat) and chickens that land in it
 * burn to Ash, which piles up on the floor around it as ash layers (extra pops out on top).
 * Plorts thrown in just burn away. Right-click with food to burn it from your hand.
 */
public class IncineratorBlock extends Block implements EntityBlock, SneakClickBlock {
    /** The SR2 column: legs + core in this block, the flame tube and cap rise ~2 blocks above it (drawn by IncineratorRenderer). */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(3, 2, 3, 13, 16, 13));

    public IncineratorBlock(BlockBehaviour.Properties props) {
        super(props.strength(3.5F).requiresCorrectToolForDrops().sound(SoundType.NETHER_BRICKS).lightLevel(s -> 15).noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return IncineratorBlockEntity.ashFor(stack) > 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        int ash = IncineratorBlockEntity.ashFor(stack);
        if (ash <= 0) return InteractionResult.TRY_WITH_EMPTY_HAND;   // only things that make ash are burnt from the hand
        if (level instanceof ServerLevel sl) {
            int n = player.isShiftKeyDown() ? stack.getCount() : 1;
            if (!player.getAbilities().instabuild) stack.shrink(n);
            IncineratorBlockEntity.burnEffects(sl, pos);
            IncineratorBlockEntity.outputAsh(sl, pos, ash * n);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof IncineratorBlockEntity be) {
            int got = be.takeAsh(64);
            if (got > 0) {
                ItemStack out = new ItemStack(com.pryuan.mcslime.registry.McSlimeItems.ASH.get(), got);
                player.getInventory().add(out);
                if (!out.isEmpty()) IncineratorBlockEntity.dropAsh(sl, pos, out.getCount());
                sl.playSound(null, pos, net.minecraft.sounds.SoundEvents.SAND_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.9F);
            }
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.incinerator.ash", be.getAshStored(), IncineratorBlockEntity.MAX_ASH));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IncineratorBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.INCINERATOR.get()) return null;
        return (lvl, pos, st, be) -> IncineratorBlockEntity.serverTick((ServerLevel) lvl, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
        if (r.nextInt(3) == 0) {   // sparks licking out of the flame tube
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.FLAME, pos.getX() + 0.5 + Math.cos(a) * 0.45,
                    pos.getY() + 1.35 + r.nextDouble() * 1.35, pos.getZ() + 0.5 + Math.sin(a) * 0.45, Math.cos(a) * 0.01, 0.02, Math.sin(a) * 0.01);
        }
        if (r.nextInt(5) == 0) {   // glowing embers drifting off the base
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 1.4,
                    pos.getY() + 0.15, pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 1.4, 0, 0.03, 0);
        }
        if (r.nextInt(6) == 0) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 3.5, pos.getZ() + 0.5, 0, 0.04, 0);   // above the dome (top at 3.375)
        }
        if (r.nextInt(40) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE,
                    SoundSource.BLOCKS, 0.6F, 1.0F, false);
        }
    }
}
