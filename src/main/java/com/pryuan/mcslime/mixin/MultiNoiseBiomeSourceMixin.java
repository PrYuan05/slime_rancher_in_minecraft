package com.pryuan.mcslime.mixin;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.world.archipelago.ArchipelagoBiomeCache;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Dynamically overrides Overworld biome resolution inside the 2,400-block Rainbow Archipelago
 * radius while seamlessly delegating outside to TerraBlender / vanilla noise biomes.
 */
@Mixin(MultiNoiseBiomeSource.class)
public abstract class MultiNoiseBiomeSourceMixin {

    @Inject(method = "createResolver", at = @At("RETURN"), cancellable = true)
    private void mcslime$wrapCreateResolver(Climate.Sampler sampler, CallbackInfoReturnable<BiomeResolver> cir) {
        BiomeResolver wrapped = mcslime$wrapResolver(cir.getReturnValue());
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }

    @Inject(method = "createResolverForChunk", at = @At("RETURN"), cancellable = true)
    private void mcslime$wrapCreateResolverForChunk(
            Climate.Sampler sampler,
            int minQuartX,
            int minQuartY,
            int minQuartZ,
            int quartSizeX,
            int quartSizeY,
            int quartSizeZ,
            CallbackInfoReturnable<BiomeResolver> cir
    ) {
        BiomeResolver wrapped = mcslime$wrapResolver(cir.getReturnValue());
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }

    @Unique
    private BiomeResolver mcslime$wrapResolver(BiomeResolver original) {
        MultiNoiseBiomeSource self = (MultiNoiseBiomeSource) (Object) this;
        if (!ArchipelagoBiomeCache.isOverworld(self)) {
            return null;
        }
        return (quartX, quartY, quartZ) -> {
            int blockX = QuartPos.toBlock(quartX) + 2;
            int blockZ = QuartPos.toBlock(quartZ) + 2;
            Optional<ResourceKey<Biome>> keyOpt = ArchipelagoTopology.biomeAt(
                    blockX, blockZ, McSlimeConfig.isInfiniteSlimeSeaOutside());
            if (keyOpt.isPresent()) {
                Holder<Biome> resolved = ArchipelagoBiomeCache.resolve(keyOpt.get());
                if (resolved != null) {
                    return resolved;
                }
            }
            return original.getNoiseBiome(quartX, quartY, quartZ);
        };
    }
}
