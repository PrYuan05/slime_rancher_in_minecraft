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
        MaterialCondition aboveWater = MaterialRules.waterBlockCheck(-1, 0);
        MaterialCondition steep = MaterialRules.steep();

        MaterialCondition aboveY95 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(95), 0);
        MaterialCondition aboveY72 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(72), 0);
        MaterialCondition aboveY65 = MaterialRules.yBlockCheck(VerticalAnchor.absolute(65), 0);

        // 1. Rainbow Fields: clean open grass meadows, smooth quartz + calcite cliffs, sandy shores
        MaterialRule rainbowFields = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.RAINBOW_FIELDS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY72, block(Blocks.CALCITE)),
                                block(Blocks.SMOOTH_QUARTZ)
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

        // 2. Starlight Strand: bold macro split between peach-pink half and sky-blue half + white calcite/quartz cliffs
        MaterialRule starlightStrand = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.STARLIGHT_STRAND),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY95, block(Blocks.SMOOTH_QUARTZ)),
                                block(Blocks.CALCITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.not(aboveY65), block(Blocks.SAND)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.0, 1.0),
                                        block(McSlimeBlocks.STARLIGHT_PINK_GRASS.get())),
                                block(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.DIRT))
                )
        );

        // 3. Ember Valley (SR2 Artwork 1 & 2): earthy burnt-orange grass over stacked pale-tan/warm-grey rock
        MaterialRule emberValley = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.EMBER_VALLEY),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.15, 1.0), block(Blocks.SMOOTH_SANDSTONE)),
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

        // 4. Powderfall Bluffs (SR2 Artwork 3 & 4): frozen-stone dominant ground + icy glacier stone steep faces
        MaterialRule powderfallBluffs = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.POWDERFALL_BLUFFS),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY95, block(McSlimeBlocks.ICY_GLACIER_STONE.get())),
                                block(McSlimeBlocks.FROZEN_STONE.get())
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CALCITE, 0.30, 1.0), block(McSlimeBlocks.ICY_GLACIER_STONE.get())),
                                block(McSlimeBlocks.FROZEN_STONE.get())
                        ))),
                        MaterialRules.ifTrue(underFloor, block(McSlimeBlocks.FROZEN_STONE.get()))
                )
        );

        // 5. The Grey Labyrinth: 100% natural stone (tuff, andesite, deepslate, gravel) — NO bricks or polished blocks!
        //    All ancient masonry ruins are generated cleanly via editable Jigsaw .nbt structures.
        MaterialRule greyLabyrinth = MaterialRules.ifTrue(
                MaterialRules.isBiome(biomes, RainbowIslandBiomes.GREY_LABYRINTH),
                MaterialRules.sequence(
                        MaterialRules.ifTrue(steep, MaterialRules.sequence(
                                MaterialRules.ifTrue(aboveY95, block(Blocks.DEEPSLATE)),
                                block(Blocks.ANDESITE)
                        )),
                        MaterialRules.ifTrue(onFloor, MaterialRules.ifTrue(aboveWater, MaterialRules.sequence(
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.GRAVEL, 0.35, 1.0), block(Blocks.GRAVEL)),
                                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(Noises.CLAY_BANDS_OFFSET, 0.10, 1.0), block(Blocks.ANDESITE)),
                                block(Blocks.TUFF)
                        ))),
                        MaterialRules.ifTrue(underFloor, block(Blocks.TUFF))
                )
        );

        return MaterialRules.ifTrue(
                MaterialRules.abovePreliminarySurface(),
                MaterialRules.sequence(rainbowFields, starlightStrand, emberValley, powderfallBluffs, greyLabyrinth)
        );
    }
}
