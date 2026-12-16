package com.pryuan.mcslime.item;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Grey Labyrinth Portal warp gadget ({@code mcslime:grey_labyrinth_portal}).
 * <ul>
 *     <li>In Overworld (or other dimensions): right-click warps to Lava Depths entry; Shift + right-click warps to Waterworks entry.</li>
 *     <li>Inside Grey Labyrinth: right-click returns safely to the Overworld plateau/spawn.</li>
 * </ul>
 */
public class GreyLabyrinthPortalItem extends Item {
    private static final int COOLDOWN_TICKS = 100;
    private static final BlockPos OVERWORLD_RETURN = new BlockPos(0, 72, 0);

    public GreyLabyrinthPortalItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (sp.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }

        if (LabyrinthDimension.isLabyrinth(sl)) {
            ServerLevel overworld = sl.getServer().overworld();
            BlockPos dest = overworld.getRespawnData() != null
                    ? overworld.getRespawnData().pos()
                    : OVERWORLD_RETURN;
            overworld.getChunk(dest.getX() >> 4, dest.getZ() >> 4);
            sl.playSound(null, sp.blockPosition(), McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
            sp.fallDistance = 0.0F;
            sp.setDeltaMovement(Vec3.ZERO);
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.teleportTo(overworld, dest.getX() + 0.5, dest.getY() + 0.2, dest.getZ() + 0.5,
                        Set.of(), sp.getYRot(), sp.getXRot(), false);
                sp.sendOverlayMessage(Component.translatable("message.mcslime.grey_labyrinth_portal.to_overworld"));
            } else {
                sp.setPos(dest.getX() + 0.5, dest.getY() + 0.2, dest.getZ() + 0.5);
            }
            overworld.sendParticles(ParticleTypes.PORTAL, dest.getX() + 0.5, dest.getY() + 1.0, dest.getZ() + 0.5,
                    24, 0.4, 0.6, 0.4, 0.08);
            sp.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
            return InteractionResult.SUCCESS;
        }

        boolean toWater = sp.isShiftKeyDown();
        String anchor = toWater ? "portal:labyrinth_water_dim" : "portal:labyrinth_lava_dim";
        sl.playSound(null, sp.blockPosition(), McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        if (LabyrinthDimension.teleportToLabyrinth(sp, anchor)) {
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.sendOverlayMessage(Component.translatable(
                        toWater ? "message.mcslime.grey_labyrinth_portal.to_water"
                                : "message.mcslime.grey_labyrinth_portal.to_lava"));
            }
            sp.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }
}
