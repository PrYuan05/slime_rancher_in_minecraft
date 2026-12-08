package com.pryuan.mcslime.registry;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.world.structure.UniqueRegionPlacement;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers custom worldgen structure placements for unique Rainbow Archipelago story structures.
 */
public final class McSlimeStructures {
    public static final DeferredRegister<MapCodec<? extends StructurePlacement>> STRUCTURE_PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, McSlimeMod.MODID);

    public static final DeferredHolder<MapCodec<? extends StructurePlacement>, MapCodec<UniqueRegionPlacement>> UNIQUE_REGION =
            STRUCTURE_PLACEMENTS.register("unique_region", () -> UniqueRegionPlacement.CODEC);

    public static final DeferredRegister<MapCodec<? extends net.minecraft.world.level.biome.BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, McSlimeMod.MODID);

    public static final DeferredHolder<MapCodec<? extends net.minecraft.world.level.biome.BiomeSource>, MapCodec<com.pryuan.mcslime.world.labyrinth.LabyrinthBiomeSource>> LABYRINTH_BIOME_SOURCE =
            BIOME_SOURCES.register("labyrinth", () -> com.pryuan.mcslime.world.labyrinth.LabyrinthBiomeSource.CODEC);

    public static final DeferredRegister<MapCodec<? extends net.minecraft.world.level.chunk.ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, McSlimeMod.MODID);

    public static final DeferredHolder<MapCodec<? extends net.minecraft.world.level.chunk.ChunkGenerator>, MapCodec<com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator>> LABYRINTH_CHUNK_GENERATOR =
            CHUNK_GENERATORS.register("labyrinth", () -> com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.CODEC);

    private McSlimeStructures() {}
}
