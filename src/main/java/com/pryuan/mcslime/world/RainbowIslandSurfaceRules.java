package com.pryuan.mcslime.world;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.placement.CaveSurface;

/**
 * Terralith-inspired, height-tiered and macro-noise MC 26.3 MaterialRules for all 5 Rainbow Island biomes.
 * Eliminates high-frequency checkerboard clutter in favor of clean geological strata, sheer cliff faces,
 * smooth shorelines, and cohesive macro palettes.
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

        // Reusable altitude anchors for clean Terralith-style elevation strata
        MaterialCondition aboveY110 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(110), 0);
        MaterialCondition aboveY98 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(98), 0);
        MaterialCondition aboveY82 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(82), 0);
        MaterialCondition aboveY72 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(72), 0);
        MaterialCondition aboveY65 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(65), 0);

        // 1. Rainbow Fields (Terralith Blooming Plateau):
        //    Clean expansive grass meadows, white calcite/diorite coastal cliffs, smooth sandy beaches near sea level.
        MaterialRule rainbowFields = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.RAINBOW_FIELDS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY72, block(Blocks.CALCITE)),
                                block(Blocks.DIORITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.not(aboveY65), block(Blocks.SAND)),
                                block(Blocks.GRASS_BLOCK)
                        ))),
                        MaterialRules.ifTrue(underFloor, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.not(aboveY65), block(Blocks.SANDSTONE)),
                                block(Blocks.DIRT)
                        ))
                )
        );

        // 2. Starlight Strand (Terralith Lavender Valley + Amethyst Rainforest):
        //    Macro dual-zone split via low-frequency CLAY_BANDS_OFFSET (Dawn grass vs Dusk moss; NO messy mycelium),
        //    with calcite cliff bands and subtle amethyst mineral seams on steep faces.
        MaterialRule starlightStrand = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.42, 0.56), block(Blocks.AMETHYST_BLOCK)),
                                block(Blocks.CALCITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.not(aboveY65), block(Blocks.SAND)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.0, 1.0), block(Blocks.MOSS_BLOCK)),
                                block(Blocks.GRASS_BLOCK)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 3. Ember Valley (Terralith Yellowstone + Volcanic Peaks):
        //    Height-tiered strata:
        //    - Y >= 98: dark volcanic blackstone/basalt peaks
        //    - Y 72..97: Yellowstone stratified terracotta bands + white calcite mineral shelves
        //    - Y <= 71: smooth basalt canyon floors with very sparse magma seams
        MaterialRule emberValley = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(aboveY98, MaterialRules.sequence(
                                MaterialRules.ifTrue(steep, block(Blocks.BASALT)),
                                MaterialRules.ifTrue(onFloor, block(Blocks.BLACKSTONE)),
                                MaterialRules.ifTrue(underFloor, block(Blocks.BASALT))
                        )),
                        MaterialRules.ifTrue(aboveY72, MaterialRules.sequence(
                                MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                        MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.25, 1.0), block(Blocks.CALCITE)),
                                        MaterialRules.bandlands()
                                )),
                                MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                        MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.35, 1.0), block(Blocks.CALCITE)),
                                        MaterialRules.bandlands()
                                ))),
                                MaterialRules.ifTrue(underFloor, block(Blocks.TERRACOTTA))
                        )),
                        MaterialRules.ifTrue(steep, block(Blocks.BASALT)),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.SURFACE_SECONDARY, 0.62, 0.72), block(Blocks.MAGMA_BLOCK)),
                                block(Blocks.SMOOTH_BASALT)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.BLACKSTONE))
                )
        );

        // 4. Powderfall Bluffs (Terralith Frozen Cliffs + Glacial Chasm):
        //    Three-tier sheer glacial cliffs (Blue Ice high -> Packed Ice mid -> Calcite base),
        //    clean walkable snow slopes with only tiny rare powder snow pockets.
        MaterialRule powderfallBluffs = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.POWDERFALL_BLUFFS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY110, block(Blocks.BLUE_ICE)),
                                MaterialRules.ifTrue(aboveY82, block(Blocks.PACKED_ICE)),
                                block(Blocks.CALCITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.POWDER_SNOW, 0.65, 1.0), block(Blocks.POWDER_SNOW)),
                                block(Blocks.SNOW_BLOCK)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.PACKED_ICE))
                )
        );

        // 5. The Grey Labyrinth (Terralith Stony Spires + Ancient Megastructure):
        //    Monumental grey tuff/deepslate brick walls with restrained, narrow gilded prism veins on cliffs
        //    and clean tuff / polished tuff paving on plateaus (NO raw gold ore blocks!).
        MaterialRule greyLabyrinth = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.GREY_LABYRINTH),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.62, 0.68), block(Blocks.GILDED_BLACKSTONE)),
                                MaterialRules.ifTrue(aboveY98, block(Blocks.DEEPSLATE_BRICKS)),
                                block(Blocks.TUFF_BRICKS)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.15, 1.0), block(Blocks.POLISHED_TUFF)),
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
