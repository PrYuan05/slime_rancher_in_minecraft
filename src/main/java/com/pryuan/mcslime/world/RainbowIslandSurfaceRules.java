package com.pryuan.mcslime.world;

import com.pryuan.mcslime.registry.McSlimeBlocks;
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
 * SR2-faithful MC 26.3 MaterialRules for all 5 Rainbow Island biomes:
 * - Rainbow Fields: sunlit open meadows, smooth quartz + calcite coastal cliffs, sandy shores.
 * - Starlight Strand: bold macro two-half split (peach-pink vs sky-blue grass) + pale white cliffs.
 * - Ember Valley: earthy burnt-orange grass ledges + stacked warm-tan sandstone/dripstone rock cliffs.
 * - Powderfall Bluffs: frozen-stone dominant terrain + icy glacier stone cliffs (thin snow via freeze_top_layer).
 * - The Grey Labyrinth: 100% natural stone (tuff, andesite, deepslate, gravel) — ZERO artificial bricks in terrain.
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
        MaterialCondition onCeiling = MaterialRules.stoneDepthCheck(0, false, CaveSurface.CEILING);
        MaterialCondition aboveWater = MaterialRules.waterBlockCheck(-1, 0);
        MaterialCondition steep = MaterialRules.steep();

        MaterialCondition aboveY72 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(72), 0);
        MaterialCondition belowY95Grad = MaterialRules.verticalGradient("mcslime:high_cliff", VerticalAnchor.absolute(89), VerticalAnchor.absolute(101));
        MaterialCondition belowY74Grad = MaterialRules.verticalGradient("mcslime:mid_cliff", VerticalAnchor.absolute(68), VerticalAnchor.absolute(78));
        MaterialCondition belowY66Grad = MaterialRules.verticalGradient("mcslime:shore_grad", VerticalAnchor.absolute(63), VerticalAnchor.absolute(68));

        // 1. Rainbow Fields: clean open grass meadows, dirt/rooted_dirt soil transitions, undulating quartz + calcite cliffs
        MaterialRule rainbowFields = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.RAINBOW_FIELDS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.ANDESITE)),
                                MaterialRules.ifTrue(MaterialRules.not(belowY74Grad), block(Blocks.CALCITE)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.25, 1.0), block(Blocks.CALCITE)),
                                block(Blocks.SMOOTH_QUARTZ)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.SAND)),
                                block(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.SANDSTONE)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.05, 1.0), block(Blocks.ROOTED_DIRT)),
                                block(Blocks.DIRT)
                        ))
                )
        );

        // 1b. Slime Sea seabed: smooth sunlit sand & clay floor
        MaterialRule slimeSea = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.SLIME_SEA),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(onFloor, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.35, 1.0), block(Blocks.CLAY)),
                                block(Blocks.SAND)
                        )),
                        MaterialRules.ifTrue(underFloor, block(Blocks.SANDSTONE))
                )
        );

        // 2a. Starlight Strand Blue: sky-blue woodland turf + feathered white calcite/quartz cliffs
        MaterialRule starlightBlue = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND_BLUE),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.ANDESITE)),
                                MaterialRules.ifTrue(MaterialRules.not(belowY95Grad), block(Blocks.SMOOTH_QUARTZ)),
                                block(Blocks.CALCITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.SAND)),
                                block(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 2b. Starlight Strand Pink: coral-pink woodland turf + feathered white calcite/quartz cliffs
        MaterialRule starlightPink = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND_PINK),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.ANDESITE)),
                                MaterialRules.ifTrue(MaterialRules.not(belowY95Grad), block(Blocks.SMOOTH_QUARTZ)),
                                block(Blocks.CALCITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(belowY66Grad, block(Blocks.SAND)),
                                block(McSlimeBlocks.STARLIGHT_PINK_GRASS.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 3a. Ember Valley Basin: burnt-orange grass over stacked pale-tan sandstone/dripstone/andesite rock
        MaterialRule emberBasin = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY_BASIN),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.15, 1.0), block(Blocks.SMOOTH_SANDSTONE)),
                                MaterialRules.ifTrue(aboveY72, block(Blocks.DRIPSTONE_BLOCK)),
                                block(Blocks.ANDESITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, block(McSlimeBlocks.EMBER_GRASS.get()))),
                        MaterialRules.ifTrue(underFloor, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY72, block(Blocks.SANDSTONE)),
                                block(Blocks.DRIPSTONE_BLOCK)
                        ))
                )
        );

        // 3b. Ember Valley Volcano: dark volcanic basalt & blackstone slopes with ember grass terraces
        MaterialRule emberVolcano = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY_VOLCANO),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.25, 1.0), block(Blocks.BLACKSTONE)),
                                block(Blocks.SMOOTH_BASALT)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.15, 1.0), block(Blocks.SMOOTH_BASALT)),
                                block(McSlimeBlocks.EMBER_GRASS.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.SMOOTH_BASALT))
                )
        );

        // 4. Powderfall Bluffs (SR2 Artwork 3 & 4): broad macro regions of frozen stone vs glacier stone + feathered cliffs
        MaterialRule powderfallBluffs = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.POWDERFALL_BLUFFS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.not(belowY95Grad), block(McSlimeBlocks.ICY_GLACIER_STONE.get())),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.18, 1.0), block(McSlimeBlocks.ICY_GLACIER_STONE.get())),
                                block(McSlimeBlocks.FROZEN_STONE.get())
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.18, 1.0), block(McSlimeBlocks.ICY_GLACIER_STONE.get())),
                                block(McSlimeBlocks.FROZEN_STONE.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(McSlimeBlocks.FROZEN_STONE.get()))
                )
        );

        // Subterranean cave contrast: distinct underground cavern palettes beneath each biome
        MaterialRule subterraneanCaves = MaterialRules.sequence(
                MaterialRules.ifTrue(
                        MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND_BLUE, RainbowIslandBiomes.STARLIGHT_STRAND_PINK),
                        MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.45, 1.0), block(Blocks.AMETHYST_BLOCK)),
                                MaterialRules.ifTrue(onFloor, block(Blocks.CALCITE)),
                                MaterialRules.ifTrue(onCeiling, block(Blocks.CALCITE))
                        )
                ),
                MaterialRules.ifTrue(
                        MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY_BASIN, RainbowIslandBiomes.EMBER_VALLEY_VOLCANO),
                        MaterialRules.sequence(
                                MaterialRules.ifTrue(onFloor, MaterialRules.sequence(
                                        MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.20, 1.0), block(Blocks.DRIPSTONE_BLOCK)),
                                        block(Blocks.SMOOTH_BASALT)
                                )),
                                MaterialRules.ifTrue(onCeiling, block(Blocks.DRIPSTONE_BLOCK))
                        )
                ),
                MaterialRules.ifTrue(
                        MaterialRules.isBiome(biomes, RainbowIslandBiomes.POWDERFALL_BLUFFS),
                        MaterialRules.sequence(
                                MaterialRules.ifTrue(onFloor, block(McSlimeBlocks.FROZEN_STONE.get())),
                                MaterialRules.ifTrue(onCeiling, block(McSlimeBlocks.ICY_GLACIER_STONE.get()))
                        )
                )
        );

        return MaterialRules.sequence(
                MaterialRules.ifTrue(
                        MaterialRules.abovePreliminarySurface(),
                        MaterialRules.sequence(rainbowFields, slimeSea, starlightBlue, starlightPink, emberBasin, emberVolcano, powderfallBluffs)
                ),
                MaterialRules.ifTrue(
                        MaterialRules.not(MaterialRules.abovePreliminarySurface()),
                        subterraneanCaves
                )
        );
    }
}
