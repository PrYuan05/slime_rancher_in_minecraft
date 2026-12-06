package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Rainbow Treasure Pod found across Rainbow Fields & Starlight Strand!
 * Right-click pops it open to reward Fashion Accessories, Slime Toys, Plorts, and Emerald Pouch coins!
 */
public class TreasurePodBlock extends Block {
    /** The window side. The model's window is on +z (SOUTH); shrines turn it to face the same way as their Gordo. */
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction> FACING =
            net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

    public TreasurePodBlock(Properties properties) {
        super(properties.strength(2.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            RandomSource rng = serverLevel.getRandom();
            List<Item> lootPool = new ArrayList<>();
            McSlimeItems.getAllToyItems().forEach(t -> lootPool.add(t.get()));
            Item reward = lootPool.get(rng.nextInt(lootPool.size()));
            popResource(serverLevel, pos, new ItemStack(reward));
            popResource(serverLevel, pos, new ItemStack(McSlimeItems.HONEY_PLORT.get(), 2 + rng.nextInt(3)));

            int bonusEmeralds = 8 + rng.nextInt(12);
            player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(bonusEmeralds);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);

            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                    18, 0.4, 0.4, 0.4, 0.06);
            serverLevel.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.TREASURE_POD_OPEN.get(),
                    SoundSource.BLOCKS, 0.90F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.pod.opened")
                    .append(" (+" + bonusEmeralds + " Emeralds)"));
            serverLevel.removeBlock(pos, false);
        }
        return InteractionResult.SUCCESS;
    }
}
