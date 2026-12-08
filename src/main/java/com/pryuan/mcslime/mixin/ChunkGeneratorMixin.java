package com.pryuan.mcslime.mixin;

import com.mojang.datafixers.util.Pair;
import com.pryuan.mcslime.world.structure.ExactLocatePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds {@code /locate structure} support for fixed-coordinate singleton story structure
 * placements implementing {@link ExactLocatePlacement}.
 */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {

    @Inject(method = "findNearestMapStructure", at = @At("RETURN"), cancellable = true)
    private void mcslime$locateSingletonPlacements(
            ServerLevel level,
            HolderSet<Structure> wantedStructures,
            BlockPos pos,
            int maxSearchRadius,
            boolean createReference,
            CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir
    ) {
        if (!level.getServer().getWorldGenSettings().options().generateStructures()) {
            return;
        }
        Pair<BlockPos, Holder<Structure>> best = cir.getReturnValue();
        double bestDistSqr = best == null ? Double.MAX_VALUE : pos.distSqr(best.getFirst());
        int chunkRadius = Math.max(maxSearchRadius, 256);
        int originCx = pos.getX() >> 4;
        int originCz = pos.getZ() >> 4;
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();

        for (Holder<Structure> holder : wantedStructures) {
            for (StructurePlacement placement : state.getPlacementsForStructure(holder)) {
                if (placement instanceof ExactLocatePlacement exact) {
                    var anchor = exact.anchorChunk();
                    if (Math.abs(anchor.x() - originCx) <= chunkRadius && Math.abs(anchor.z() - originCz) <= chunkRadius) {
                        BlockPos loc = exact.locateBlockPos();
                        double distSqr = pos.distSqr(loc);
                        if (distSqr < bestDistSqr) {
                            bestDistSqr = distSqr;
                            best = Pair.of(loc, holder);
                        }
                    }
                }
            }
        }
        if (best != cir.getReturnValue()) {
            cir.setReturnValue(best);
        }
    }
}
