package com.pryuan.mcslime.item;

import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Create-inspired Ranch Zoning Wrench!
 * - Right-click any DynamicZoneBlockEntity to bind and inspect its current zone & tier.
 * - Sneak + Right-click a bound device to dynamically cycle its active radius (up to Tier max!).
 * - Right-click another block after binding to expand/shrink X/Z zone directly to that corner (clamped by Tier).
 */
public class RanchZoningToolItem extends Item {
    private static final Map<UUID, BlockPos> BOUND_DEVICES = new ConcurrentHashMap<>();

    public RanchZoningToolItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static BlockPos getBoundDevice(UUID playerUuid) {
        return BOUND_DEVICES.get(playerUuid);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos clicked = context.getClickedPos();
        BlockEntity be = level.getBlockEntity(clicked);

        if (be instanceof DynamicZoneBlockEntity zoneBe) {
            BOUND_DEVICES.put(player.getUUID(), clicked.immutable());
            if (!level.isClientSide()) {
                if (player.isShiftKeyDown()) {
                    zoneBe.cycleRadius();
                    player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.updated",
                            zoneBe.getBlockState().getBlock().getName(),
                            zoneBe.getRadiusX() * 2 + 1, zoneBe.getZoneHeight(), zoneBe.getRadiusZ() * 2 + 1));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.bound",
                            zoneBe.getBlockState().getBlock().getName(),
                            zoneBe.getTier().getLevel(), zoneBe.getTier().getMaxRadius()));
                }
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.3F);
            }
            return InteractionResult.SUCCESS;
        }

        // If already bound to a nearby device, right-clicking a corner sets exact X/Z radius clamped to tier max!
        BlockPos boundPos = BOUND_DEVICES.get(player.getUUID());
        if (boundPos != null && !level.isClientSide() && level.getBlockEntity(boundPos) instanceof DynamicZoneBlockEntity zoneBe) {
            int dx = Math.abs(clicked.getX() - boundPos.getX());
            int dz = Math.abs(clicked.getZ() - boundPos.getZ());
            if (dx <= 16 && dz <= 16) {
                zoneBe.setZoneRadii(dx, dz);
                player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.updated",
                        zoneBe.getBlockState().getBlock().getName(),
                        zoneBe.getRadiusX() * 2 + 1, zoneBe.getZoneHeight(), zoneBe.getRadiusZ() * 2 + 1));
                player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 1.2F);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }
}
