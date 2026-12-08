package com.pryuan.mcslime.mixin;

import com.pryuan.mcslime.world.archipelago.ArchipelagoBiomeCache;
import com.pryuan.mcslime.world.archipelago.ArchipelagoHeightShaper;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;
import java.util.function.Predicate;

/**
 * Synchronizes Overworld terrain sculpting ({@code doFill} + {@code generateCarvers}) and
 * height queries ({@code iterateNoiseColumn}) across the 2,400-block Rainbow Archipelago so
 * islands, sea straits, Conservatory plaza, and {@code /locate} heights agree to the block.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {

    @Shadow
    @Final
    private Holder<NoiseGeneratorSettings> settings;

    @Unique
    private boolean mcslime$isOverworldArchipelago() {
        return ((ChunkGenerator) (Object) this).getBiomeSource() instanceof MultiNoiseBiomeSource mnbs
                && ArchipelagoBiomeCache.isOverworld(mnbs);
    }

    @Inject(method = "doFill", at = @At("RETURN"))
    private void mcslime$sculptArchipelagoFill(NoiseChunk noiseChunk, ChunkAccess chunk, CallbackInfo ci) {
        if (mcslime$isOverworldArchipelago()) {
            ArchipelagoHeightShaper.sculptDoFill(chunk, this.settings.value().defaultBlock());
        }
    }

    @Inject(method = "generateCarvers", at = @At("RETURN"))
    private void mcslime$reinforceArchipelagoAfterCarvers(
            ChunkAccess chunk,
            Blender blender,
            NoiseChunk noiseChunk,
            RandomState randomState,
            BiomeManager biomeManager,
            WorldGenRegion carverBiomeRegion,
            MaterialRule materialRule,
            CallbackInfo ci
    ) {
        if (mcslime$isOverworldArchipelago()) {
            ArchipelagoHeightShaper.reinforcePostCarvers(chunk, this.settings.value().defaultBlock());
        }
    }

    @Inject(method = "iterateNoiseColumn", at = @At("HEAD"), cancellable = true)
    private void mcslime$archipelagoIterateNoiseColumn(
            LevelHeightAccessor heightAccessor,
            RandomState randomState,
            int blockX,
            int blockZ,
            MutableObject<NoiseColumn> columnReference,
            Predicate<BlockState> tester,
            CallbackInfoReturnable<OptionalInt> cir
    ) {
        if (!mcslime$isOverworldArchipelago()) {
            return;
        }
        NoiseSettings clamped = this.settings.value().noiseSettings().clampToHeightAccessor(heightAccessor);
        if (clamped.height() <= 0) {
            return;
        }
        LevelHeightAccessor clampedView = new LevelHeightAccessor() {
            @Override
            public int getHeight() {
                return clamped.height();
            }

            @Override
            public int getMinY() {
                return clamped.minY();
            }
        };
        BlockState[] writeTo = columnReference == null ? null : new BlockState[clamped.height()];
        OptionalInt res = ArchipelagoHeightShaper.iterateColumn(
                clampedView, blockX, blockZ, this.settings.value().defaultBlock(), writeTo, tester);
        if (res != null) {
            if (columnReference != null) {
                columnReference.setValue(new NoiseColumn(clamped.minY(), writeTo));
            }
            cir.setReturnValue(res);
        }
    }
}
