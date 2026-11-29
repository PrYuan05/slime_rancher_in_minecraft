package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Modular Create-style Dynamic Zone Ranch Device block.
 * - Right-click with Ranch Zoning Wrench to dynamically resize its bounding zone
 * - Right-click with an Emerald Block (or sneak-click with Diamond + Emerald Pouch balance) to upgrade Tier Lv.1 -> Lv.2 -> Lv.3!
 * - For Auto-Feeder / Plort Collector, right-click inserts food or withdraws stored plorts (also works with Vanilla Hoppers!).
 */
public class DynamicZoneBlock extends Block implements EntityBlock {
    private final DynamicZoneBlockEntity.DeviceKind deviceKind;

    public DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind deviceKind, Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.deviceKind = deviceKind;
    }

    public DynamicZoneBlockEntity.DeviceKind getDeviceKind() {
        return deviceKind;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DynamicZoneBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.DYNAMIC_ZONE_DEVICE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof DynamicZoneBlockEntity dz) {
                DynamicZoneBlockEntity.serverTick(lvl, pos, st, dz);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DynamicZoneBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (stack.is(Items.EMERALD_BLOCK)) {
            if (!level.isClientSide()) {
                int cost = be.getTier().getLevel() * 15;
                var pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
                if (be.getTier().getLevel() >= 3) {
                    player.sendOverlayMessage(Component.literal("Already at Max Tier (Lv.3)!"));
                } else if (pouch.spend(cost) || player.getAbilities().instabuild) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    be.upgradeTier();
                    player.syncData(McSlimeAttachments.EMERALD_POUCH);
                    level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.3F);
                    player.sendOverlayMessage(Component.literal(
                            "Upgraded to Lv." + be.getTier().getLevel() + "! Max zone radius: " + be.getTier().getMaxRadius()));
                } else {
                    player.sendOverlayMessage(Component.literal("Need " + cost + " Emeralds in Emerald Pouch + 1 Emerald Block to upgrade!"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        // Insert food into Auto-Feeder
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER && !stack.isEmpty()) {
            if (!level.isClientSide()) {
                for (int i = 0; i < be.getContainerSize(); i++) {
                    if (be.getItem(i).isEmpty()) {
                        be.setItem(i, stack.copy());
                        if (!player.getAbilities().instabuild) stack.setCount(0);
                        player.sendOverlayMessage(Component.literal("Loaded food into Auto-Feeder!"));
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DynamicZoneBlockEntity be) {
            if (deviceKind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR) {
                int extracted = 0;
                for (int i = 0; i < be.getContainerSize(); i++) {
                    ItemStack st = be.getItem(i);
                    if (!st.isEmpty()) {
                        extracted += st.getCount();
                        player.addItem(st.copy());
                        be.setItem(i, ItemStack.EMPTY);
                    }
                }
                player.sendOverlayMessage(Component.literal(
                        extracted > 0 ? "Collected " + extracted + " plorts!" : "Plort Collector is empty (Lv." + be.getTier().getLevel() + ")"));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.literal(
                    getName().getString() + " [Lv." + be.getTier().getLevel() + "] Zone: "
                            + (be.getRadiusX() * 2 + 1) + "×" + be.getZoneHeight() + "×" + (be.getRadiusZ() * 2 + 1)));
        }
        return InteractionResult.SUCCESS;
    }
}
