package com.pryuan.mcslime.mixin;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;

/**
 * Surface rules only run above the "preliminary surface", which vanilla estimates from its own terrain noise.
 * The archipelago re-sculpts that terrain afterwards, so wherever it lowered the land (the y=72 Conservatory
 * plateau, coasts, valleys) the real surface sat below vanilla's estimate and no surface rule ran: bare stone
 * instead of grass. Inside the archipelago this lowers the threshold to the sculpted height as well.
 */
@Mixin(MaterialRuleContext.class)
public abstract class MaterialRuleContextMixin {
    @Shadow private int blockX;
    @Shadow private int blockZ;
    @Shadow private int surfaceDepth;

    @Inject(method = "getMinSurfaceLevel", at = @At("RETURN"), cancellable = true)
    private void mcslime$archipelagoMinSurface(CallbackInfoReturnable<Integer> cir) {
        Holder<Biome> here = ((MaterialRuleContext) (Object) this).getBiome();
        boolean archipelago = false;                                               // overworld archipelago biomes only
        for (var key : RainbowIslandBiomes.OVERWORLD_ARCHIPELAGO) {
            if (here.is(key)) { archipelago = true; break; }
        }
        if (!archipelago) return;
        boolean infiniteSea = McSlimeConfig.isInfiniteSlimeSeaOutside();
        if (!infiniteSea && Math.hypot(this.blockX, this.blockZ) >= ArchipelagoTopology.CORE_BLEND_START) return;
        OptionalInt target = ArchipelagoTopology.targetSurfaceY(this.blockX, this.blockZ, infiniteSea);
        if (target.isEmpty()) return;
        int sculpted = target.getAsInt() + this.surfaceDepth - 8;
        if (sculpted < cir.getReturnValueI()) {
            cir.setReturnValue(sculpted);
        }
    }
}
