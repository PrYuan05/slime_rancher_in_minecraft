package com.pryuan.mcslime.vacpack;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Applies SR2 Vacpack passive player upgrades:
 * - Heart Module (Lv.1-4): +4 max HP (+2 hearts) per level
 * - Dash Boots (Lv.1-2): +15% movement speed per level
 * - Regenerator (Lv.1-2): passive health regeneration when not recently hurt
 */
public final class VacpackUpgrades {
    public static final Identifier HEART_MODULE_ID = McSlimeMod.id("heart_module");
    public static final Identifier DASH_BOOTS_ID = McSlimeMod.id("dash_boots");

    private VacpackUpgrades() {}

    public static void applyAttributes(ServerPlayer player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);

        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            double bonus = vac.getMaxHealthBonus();
            AttributeModifier existing = maxHealth.getModifier(HEART_MODULE_ID);
            if (bonus <= 0.0D) {
                if (existing != null) maxHealth.removeModifier(HEART_MODULE_ID);
            } else if (existing == null || Math.abs(existing.amount() - bonus) > 1e-6) {
                maxHealth.addOrUpdateTransientModifier(new AttributeModifier(
                        HEART_MODULE_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance moveSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (moveSpeed != null) {
            double bonus = vac.getSpeedBonusMultiplier();
            AttributeModifier existing = moveSpeed.getModifier(DASH_BOOTS_ID);
            if (bonus <= 0.0D) {
                if (existing != null) moveSpeed.removeModifier(DASH_BOOTS_ID);
            } else if (existing == null || Math.abs(existing.amount() - bonus) > 1e-6) {
                moveSpeed.addOrUpdateTransientModifier(new AttributeModifier(
                        DASH_BOOTS_ID, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
    }

    public static void tickRegenerator(ServerPlayer player) {
        if (!player.isAlive() || player.hurtTime > 0 || player.getHealth() >= player.getMaxHealth()) return;
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        int interval = vac.getRegenIntervalTicks();
        if (interval > 0 && player.tickCount % interval == 0) {
            player.heal(1.0F);
        }
    }
}
