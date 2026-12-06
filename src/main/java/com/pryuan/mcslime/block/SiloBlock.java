package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Silo. Shoot or hand items in; empty hand takes the selected slot out, sneak + empty hand picks the next slot,
 * sneak + right-click holding an Emerald buys the next port from the ranch pouch (up to 4 ports, 3 slots each).
 */
public class SiloBlock extends Block implements EntityBlock {
    public static final IntegerProperty PORTS = IntegerProperty.create("ports", 1, SiloBlockEntity.MAX_PORTS);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 21, 14);

    public SiloBlock(BlockBehaviour.Properties props) {
        super(props.strength(2.5F).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(PORTS, 1).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PORTS, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    private static void report(Player player, SiloBlockEntity be) {
        int sel = be.selected();
        Component what = be.countAt(sel) > 0
                ? Component.translatable("message.mcslime.silo.slot", sel + 1, be.slotCount(), new ItemStack(be.itemAt(sel)).getHoverName(), be.countAt(sel), SiloBlockEntity.SLOT_CAPACITY)
                : Component.translatable("message.mcslime.silo.slot_empty", sel + 1, be.slotCount());
        player.sendOverlayMessage(what);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown() && stack.is(Items.EMERALD)) {
            int ports = state.getValue(PORTS);
            if (ports >= SiloBlockEntity.MAX_PORTS) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.silo.max_ports"));
                return InteractionResult.SUCCESS;
            }
            int cost = SiloBlockEntity.PORT_COST[ports + 1];
            if (!player.getAbilities().instabuild) {
                EmeraldPouchModel pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
                if (pouch.getBalance() < cost) {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.corral.no_money", cost));
                    return InteractionResult.SUCCESS;
                }
                pouch.withdraw(cost);
                player.syncData(McSlimeAttachments.EMERALD_POUCH);
            }
            level.setBlock(pos, state.setValue(PORTS, ports + 1), 3);
            sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.port_added", ports + 1, SiloBlockEntity.MAX_PORTS));
            return InteractionResult.SUCCESS;
        }
        int n = be.insert(stack);
        if (n > 0) {
            if (!player.getAbilities().instabuild) stack.shrink(n);
            sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.SILO_DEPOSIT.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.stored", n, be.totalStored()));
        } else {
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.full"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            be.cycleSelected();
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
        } else {
            ItemStack out = be.extract(be.selected(), 64);
            if (!out.isEmpty()) {
                if (!player.getInventory().add(out)) net.minecraft.world.Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), out);
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.SILO_WITHDRAW.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            }
        }
        report(player, be);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof SiloBlockEntity be) be.dropAll(sl);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SiloBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.SILO.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof SiloBlockEntity s) s.serverTick((ServerLevel) lvl); };
    }
}
