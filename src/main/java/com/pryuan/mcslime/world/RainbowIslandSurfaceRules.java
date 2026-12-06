package com.pryuan.mcslime.world;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.placement.CaveSurface;

/**
 * Terralith-inspired multi-layered MC 26.3 MaterialRules for all 5 Rainbow Island biomes,
 * using pure vanilla block strata (steep cliff exposure, underwater protection, and noise-driven splits).
 */
public final class RainbowIslandSurfaceRules {
    private RainbowIslandSurfaceRules() {}

    private static MaterialRule block(Block b) {
        return MaterialRules.state(b.defaultBlockState());
    }

    public static MaterialRule makeRules(RegistryAccess registries) {
        HolderGetter<Biome> biomes = registries.lookupOrThrow(Registries.BIOME);
        return makeRules(biomes);
    }

    public static MaterialRule makeRules(HolderGetter<Biome> biomes) {
        MaterialCondition onFloor = MaterialRules.stoneDepthCheck(0, false, CaveSurface.FLOOR);
        MaterialCondition underFloor = MaterialRules.stoneDepthCheck(0, true, 3, CaveSurface.FLOOR);
        MaterialCondition aboveWater = MaterialRules.waterBlockCheck(-1, 0);
        MaterialCondition steep = MaterialRules.steep();

        // 1. Rainbow Fields: lush grass + moss patches + pale calcite cliffs on steep slopes
        MaterialRule rainbowFields = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.RAINBOW_FIELDS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, block(Blocks.CALCITE)),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.25, 1.0), block(Blocks.MOSS_BLOCK)),
                                block(Blocks.GRASS_BLOCK)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 2. Starlight Strand: dual-toned sunset (moss/grass) vs sunrise (sculk/mycelium + calcite cliffs)
        MaterialRule starlightStrand = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, block(Blocks.CALCITE)),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.05, 1.0), block(Blocks.MOSS_BLOCK)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, -0.35, 0.05), block(Blocks.GRASS_BLOCK)),
                                block(Blocks.MYCELIUM)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 3. Ember Valley: basalt/blackstone canyons, smooth basalt floor, sparse magma cracks
        MaterialRule emberValley = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, block(Blocks.BASALT)),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.45, 1.0), block(Blocks.MAGMA_BLOCK)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, -0.1, 0.45), block(Blocks.SMOOTH_BASALT)),
                                block(Blocks.BLACKSTONE)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.BLACKSTONE))
                )
        );

        // 4. Powderfall Bluffs: Terralith-style blue/packed ice steep cliffs + snow/powder snow slopes
        MaterialRule powderfallBluffs = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.POWDERFALL_BLUFFS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.1, 1.0), block(Blocks.BLUE_ICE)),
                                block(Blocks.PACKED_ICE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.35, 1.0), block(Blocks.POWDER_SNOW)),
                                block(Blocks.SNOW_BLOCK)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.PACKED_ICE))
                )
        );

        // 5. The Grey Labyrinth: ancient tuff/deepslate megastructure rock with gilded gold-shift veins
        MaterialRule greyLabyrinth = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.GREY_LABYRINTH),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.42, 1.0), block(Blocks.GILDED_BLACKSTONE)),
                                block(Blocks.DEEPSLATE_BRICKS)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.48, 1.0), block(Blocks.RAW_GOLD_BLOCK)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE, 0.0, 0.48), block(Blocks.POLISHED_TUFF)),
                                block(Blocks.TUFF)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DEEPSLATE))
                )
        );

        return MaterialRules.ifTrue(
                MaterialRules.abovePreliminarySurface(),
                MaterialRules.sequence(rainbowFields, starlightStrand, emberValley, powderfallBluffs, greyLabyrinth)
        );
    }
}
