package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Gordo Snare (Novice / Advanced / Master): bait it with a slime food and some time later a Gordo that eats
 * that food shows up on it. Novice only lures the common ranch Gordos, Advanced lures any Gordo of the bait's
 * diet (and the Gold Gordo with Gilded Ginger), Master is guaranteed to lure the Gordo whose favourite food it is.
 * The snare is used up when it springs.
 */
public class GordoSnareBlock extends Block implements EntityBlock {
    public static final BooleanProperty BAITED = BooleanProperty.create("baited");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 7, 15);
    public final int tier;   // 0 novice, 1 advanced, 2 master

    public GordoSnareBlock(BlockBehaviour.Properties props, int tier) {
        super(props.strength(1.5F).sound(tier == 0 ? SoundType.WOOD : SoundType.METAL).noOcclusion());
        this.tier = tier;
        registerDefaultState(defaultBlockState().setValue(BAITED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BAITED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(BAITED) || !GordoSnareBlockEntity.isBait(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof GordoSnareBlockEntity be) {
            be.bait(stack.getItem(), level.getGameTime());
            level.setBlock(pos, state.setValue(BAITED, true), 3);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GORDO_SNARE_BAIT.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.gordo_snare.baited",
                    new ItemStack(be.baitItem()).getHoverName()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof GordoSnareBlockEntity be) {
            if (be.baitItem() == null) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.gordo_snare.empty", com.pryuan.mcslime.mechanic.KeyHint.use()));
            } else {
                int left = Math.max(0, (int) ((GordoSnareBlockEntity.SPRING_TICKS - (level.getGameTime() - be.baitedAt())) / 20));
                player.sendOverlayMessage(Component.translatable("message.mcslime.gordo_snare.waiting",
                        new ItemStack(be.baitItem()).getHoverName(), left));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GordoSnareBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.GORDO_SNARE.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof GordoSnareBlockEntity s) s.serverTick((ServerLevel) lvl); };
    }

    static String idOf(net.minecraft.world.item.Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }
}
