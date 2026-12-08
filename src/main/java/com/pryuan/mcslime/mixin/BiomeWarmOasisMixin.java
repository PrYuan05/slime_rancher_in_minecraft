package com.pryuan.mcslime.mixin;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Powderfall Bluffs' sunken hot-spring oasis is thawed ground: inside it the cold biome counts as warm, so
 * snow does not settle on the ruby grass, the hot springs do not freeze (neither at generation, through the
 * freeze_top_layer feature, nor later in the weather) and precipitation falls as rain.
 */
@Mixin(Biome.class)
public abstract class BiomeWarmOasisMixin {
    @Inject(method = "warmEnoughToRain", at = @At("HEAD"), cancellable = true)
    private void mcslime$warmOasis(BlockPos pos, int seaLevel, CallbackInfoReturnable<Boolean> cir) {
        if (ArchipelagoTerrain.isWarmOasis(pos.getX(), pos.getZ())) cir.setReturnValue(true);
    }
}
