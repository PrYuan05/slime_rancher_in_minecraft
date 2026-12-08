package com.pryuan.mcslime.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.item.VacpackItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Two-handed Vacpack animation for both first-person and third-person:
 * - Third-person: returns {@link HumanoidModel.ArmPose#CROSSBOW_HOLD} so both arms brace the Vacpack gun.
 * - First-person:
 *   - Main hand holds the Vacpack steady in a braced two-handed stance (no awkward melee swing).
 *   - Off-hand renders the support arm gripping the underside/front of the Vacpack barrel, moving in unison.
 *   - Vacuuming (holding right-click): pulls back into a braced intake stance with tactile turbine vibration.
 *   - Shooting: snappy cannon kickback & muzzle rise decaying smoothly over 8 ticks.
 */
public final class VacpackHandAnimator {
    private static final float RECOIL_DURATION = 8.0F;

    private static float prevSuctionBlend = 0.0F;
    private static float suctionBlend = 0.0F;
    private static float prevRecoilTicks = 0.0F;
    private static float recoilTicks = 0.0F;
    private static int animTick = 0;
    /** Ticks the suction hum takes to ramp down on release instead of hard-cutting. */
    private static final int VAC_LOOP_FADE_TICKS = 4;

    private static ContinuousLoopSound vacLoopSound = null;
    private static boolean vacSoundActive = false;

    private static boolean isVacuuming() {
        Minecraft m = Minecraft.getInstance();
        return m.player != null
                && m.player.isUsingItem()
                && m.player.getUseItem().getItem() instanceof VacpackItem;
    }

    public static void triggerShoot() {
        recoilTicks = RECOIL_DURATION;
        prevRecoilTicks = RECOIL_DURATION;
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        animTick++;
        prevSuctionBlend = suctionBlend;
        prevRecoilTicks = recoilTicks;

        boolean vacuuming = isVacuuming();

        if (vacuuming) {
            suctionBlend = Math.min(1.0F, suctionBlend + 0.25F);
            if (!vacSoundActive) {
                vacSoundActive = true;
                mc.player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_INITIATE.get(), 0.45F, 1.0F);
                // Always a fresh instance: a previous loop may still be fading out and must not be revived.
                vacLoopSound = new ContinuousLoopSound(
                        com.pryuan.mcslime.registry.McSlimeSounds.VAC_SUSTAINED.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        mc.player,
                        0.42F,
                        1.0F,
                        VAC_LOOP_FADE_TICKS,
                        VacpackHandAnimator::isVacuuming
                );
                mc.getSoundManager().play(vacLoopSound);
            }
        } else {
            suctionBlend = Math.max(0.0F, suctionBlend - 0.20F);
            // Track the on/off edge ourselves: by the time this Post tick runs, the SoundManager has already
            // ticked the loop, which notices the release on its own. Checking vacLoopSound.isStopped() here
            // raced the SoundManager tick and hard-cut the hum.
            // No wind-down whoosh (vac_end_01) on release: the hum just fades out quietly.
            if (vacSoundActive) {
                vacSoundActive = false;
                vacLoopSound = null; // releases itself and fades out over VAC_LOOP_FADE_TICKS
            }
        }

        if (recoilTicks > 0.0F) {
            recoilTicks = Math.max(0.0F, recoilTicks - 1.0F);
        }
    }

    private static float suction(float partialTick) {
        return Mth.lerp(partialTick, prevSuctionBlend, suctionBlend);
    }

    private static float recoil(float partialTick) {
        float r = Mth.lerp(partialTick, prevRecoilTicks, recoilTicks) / RECOIL_DURATION;
        // Fast punchy kickback at start, smooth settle back
        return Mth.sin(r * (float) Math.PI * 0.5F) * r;
    }

    /** Shared motion offset applied to BOTH the Vacpack gun and the first-person support off-hand so they stay locked together. */
    private static void applySharedVacpackMotion(PoseStack poseStack, float side, float partialTick) {
        float suc = suction(partialTick);
        float rec = recoil(partialTick);
        float t = animTick + partialTick;

        // 1. Vacuum suction brace + subtle turbine intake vibration
        if (suc > 0.001F) {
            float vibX = Mth.sin(t * 2.5F) * 0.0065F * suc;
            float vibY = Mth.cos(t * 3.1F) * 0.0055F * suc;
            float vibRoll = Mth.sin(t * 2.1F) * 0.9F * suc;
            // Brace slightly closer and centered toward the camera while sucking
            poseStack.translate(-side * 0.04F * suc + vibX, -0.015F * suc + vibY, 0.06F * suc);
            poseStack.rotateDegrees(Axis.XP, 2.5F * suc);
            poseStack.rotateDegrees(Axis.ZP, vibRoll);
        }

        // 2. Shoot kickback recoil (push backward + slight muzzle rise)
        if (rec > 0.001F) {
            poseStack.translate(0.0F, 0.03F * rec, 0.16F * rec);
            poseStack.rotateDegrees(Axis.XP, 11.0F * rec);
        }
    }

    public static final IClientItemExtensions ITEM_EXTENSIONS = new IClientItemExtensions() {
        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack itemStack) {
            // Two-handed braced cannon grip in third-person whenever holding, vacuuming, or shooting the Vacpack
            if (!itemStack.isEmpty() && itemStack.getItem() instanceof VacpackItem) {
                return HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
            return HumanoidModel.ArmPose.EMPTY;
        }

        @Override
        public boolean applyForgeHandTransform(
                PoseStack poseStack,
                PlayerRenderState playerState,
                HumanoidArm arm,
                ItemStack itemInHand,
                float partialTick,
                float equipProcess,
                float swingProcess
        ) {
            float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            // Base braced two-handed Vacpack position (replaces vanilla single-hand swing)
            poseStack.translate(side * 0.46F, -0.48F - equipProcess * 0.6F, -0.70F);
            applySharedVacpackMotion(poseStack, side, partialTick);
            return true;
        }
    };

    /**
     * Renders the player's empty off-hand reaching across to support the front of the Vacpack in first-person,
     * synchronized with the gun's equip, vacuum vibration, and shoot recoil motion.
     */
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.OFF_HAND) return;
        if (!event.getItemStack().isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isInvisible()) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof VacpackItem)) return;

        PlayerRenderState playerState = event.getPlayerState();
        AvatarRenderState avatarState = playerState.avatarRenderState;
        if (avatarState == null || avatarState.isInvisible) return;

        HumanoidArm mainArm = avatarState.mainArm;
        HumanoidArm offArm = mainArm.getOpposite();
        float mainSide = mainArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float offSide = -mainSide;

        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        float partialTick = event.getPartialTick();
        float equip = event.getEquipProgress();

        poseStack.pushPose();
        // Match the Vacpack's equip drop and shared suction/recoil motion so the hand never detaches from the barrel
        poseStack.translate(0.0F, -equip * 0.6F, 0.0F);
        applySharedVacpackMotion(poseStack, mainSide, partialTick);

        // Position off-hand forearm reaching inward from bottom-left (or right) to cradle the Vacpack's front grip
        poseStack.translate(offSide * 0.30F, -0.78F, -0.72F);
        poseStack.rotateDegrees(Axis.YP, offSide * 50.0F);
        poseStack.rotateDegrees(Axis.XP, 132.0F);
        poseStack.rotateDegrees(Axis.ZP, offSide * -24.0F);

        AvatarRenderer<?> avatarRenderer = mc.getEntityRenderDispatcher().getRenderer(avatarState);
        Identifier skinTexture = avatarState.skin.body().texturePath();
        if (offArm == HumanoidArm.LEFT) {
            avatarRenderer.renderLeftHand(poseStack, collector, light, skinTexture, avatarState.showLeftSleeve);
        } else {
            avatarRenderer.renderRightHand(poseStack, collector, light, skinTexture, avatarState.showRightSleeve);
        }
        poseStack.popPose();
        event.setCanceled(true);
    }

    private VacpackHandAnimator() {}
}
