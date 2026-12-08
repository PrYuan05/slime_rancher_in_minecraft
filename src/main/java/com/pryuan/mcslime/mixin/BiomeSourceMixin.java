package com.pryuan.mcslime.mixin;

import com.google.common.collect.ImmutableSet;
import com.pryuan.mcslime.world.archipelago.ArchipelagoBiomeCache;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * Ensures Overworld {@link BiomeSource#possibleBiomes()} always includes every Rainbow Archipelago
 * biome so {@code ChunkGeneratorStructureState} retains all 11 unique story structures even if a
 * biome is placed by polar topology rather than random climate noise.
 */
@Mixin(BiomeSource.class)
public abstract class BiomeSourceMixin {

    @Inject(method = "possibleBiomes", at = @At("RETURN"), cancellable = true)
    private void mcslime$appendArchipelagoBiomes(CallbackInfoReturnable<Set<Holder<Biome>>> cir) {
        if ((Object) this instanceof MultiNoiseBiomeSource mnbs) {
            Set<Holder<Biome>> base = cir.getReturnValue();
            // decide from the set we already have: calling isOverworld() here would re-enter possibleBiomes()
            if (!mnbs.stable(net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists.OVERWORLD)
                    && !ArchipelagoBiomeCache.containsOverworldMarker(base)) {
                return;
            }
            Set<Holder<Biome>> extra = ArchipelagoBiomeCache.overworldHolders();
            if (!extra.isEmpty() && !base.containsAll(extra)) {
                cir.setReturnValue(ImmutableSet.<Holder<Biome>>builder()
                        .addAll(base)
                        .addAll(extra)
                        .build());
            }
        }
    }
}
