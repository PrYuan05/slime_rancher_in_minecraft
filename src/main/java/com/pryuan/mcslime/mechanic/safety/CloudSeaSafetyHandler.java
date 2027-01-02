package com.pryuan.mcslime.mechanic.safety;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Grey Labyrinth cloud-sea fall protection:
 * - Y >= 34.0: samples safe solid ground every 10 ticks into {@link SafeAnchorAttachment}.
 *   The mountains and outer walls under and round the buildings do not count: one is brought back to where one fell from, not to a slope.
 * - 28.0 < Y < 34.0: freezes anchor updates.
 * - Y <= 24.0: double-validates saved anchor (falling back to Labyrinth entry hub if broken),
 *   clears fall damage/velocity, teleports back, deals 4.0F rescue damage, and grants 30 ticks slow falling.
 */
public final class CloudSeaSafetyHandler {
    public static final double SAFE_SAMPLE_MIN_Y = 34.0D;
    public static final double RESCUE_TRIGGER_Y = 24.0D;

    private CloudSeaSafetyHandler() {}

    public static boolean isSafeFloorBlock(ServerLevel level, BlockPos floorPos) {
        BlockState st = level.getBlockState(floorPos);
        if (st.isAir() || !st.isFaceSturdy(level, floorPos, Direction.UP)) return false;
        if (st.is(Blocks.ICE) || st.is(Blocks.PACKED_ICE) || st.is(Blocks.BLUE_ICE)
                || st.is(Blocks.SLIME_BLOCK) || st.is(Blocks.MAGMA_BLOCK)
                || st.is(McSlimeBlocks.LABYRINTH_VOID_CRACK.get())) {
            return false;
        }
        BlockPos feet = floorPos.above();
        BlockPos head = feet.above();
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(head).getCollisionShape(level, head).isEmpty()
                && level.getFluidState(feet).isEmpty();
    }

    public static void onPlayerTick(ServerPlayer player) {
        if (player == null || player.isSpectator()) return;
        if (!(player.level() instanceof ServerLevel sl) || !LabyrinthDimension.isLabyrinth(sl)) return;

        double y = player.getY();
        SafeAnchorAttachment anchor = player.getData(McSlimeAttachments.SAFE_ANCHOR);

        // 1. Sample safe anchor above Y=34 every 10 ticks
        if (y >= SAFE_SAMPLE_MIN_Y && player.tickCount % 10 == 0
                && player.onGround() && !player.isInWater() && !player.isInLava() && !player.isFallFlying()) {
            BlockPos floor = BlockPos.containing(player.getX(), y - 0.1, player.getZ());
            if (isSafeFloorBlock(sl, floor) && !LabyrinthMap.get().isOutside(floor.getX(), floor.getY(), floor.getZ())) {   // from a mountainside one would only fall again
                anchor.setLabyrinthAnchor(new Vec3(floor.getX() + 0.5, floor.getY() + 1.0, floor.getZ() + 0.5));
            }
            return;
        }

        // 2. Rescue when plunging into cloud sea (Y <= 24.0)
        if (y <= RESCUE_TRIGGER_Y) {
            rescueFromCloudSea(sl, player, anchor);
        }
    }

    public static void rescueFromCloudSea(ServerLevel sl, ServerPlayer player, SafeAnchorAttachment anchor) {
        Vec3 dest = anchor.getLabyrinthAnchor();
        boolean anchorValid = false;
        if (dest != null) {
            BlockPos savedFloor = BlockPos.containing(dest.x, dest.y - 0.5, dest.z);
            sl.getChunk(savedFloor.getX() >> 4, savedFloor.getZ() >> 4);
            anchorValid = isSafeFloorBlock(sl, savedFloor);
        }
        if (!anchorValid) {
            BlockPos fallback = LabyrinthDimension.ensureHubLoaded(sl, LabyrinthDimension.LAVA_ENTRY_POS);
            dest = new Vec3(fallback.getX() + 0.5, fallback.getY() + 0.1, fallback.getZ() + 0.5);
            anchor.setLabyrinthAnchor(dest);
        }

        player.fallDistance = 0.0F;
        player.setDeltaMovement(Vec3.ZERO);
        if (player.connection != null && !player.isFakePlayer()) {
            player.teleportTo(sl, dest.x, dest.y + 0.1, dest.z, Set.of(), player.getYRot(), player.getXRot(), false);
            player.sendOverlayMessage(Component.translatable("message.mcslime.cloud_sea_rescued"));
        } else {
            player.setPos(dest.x, dest.y + 0.1, dest.z);
        }
        if (!player.isCreative()) {
            player.hurtServer(sl, sl.damageSources().fall(), 4.0F);
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false));
        sl.playSound(null, BlockPos.containing(dest), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.85F, 1.15F);
        sl.sendParticles(ParticleTypes.CLOUD, dest.x, dest.y + 0.5, dest.z, 24, 0.6, 0.4, 0.6, 0.05);
    }
}
