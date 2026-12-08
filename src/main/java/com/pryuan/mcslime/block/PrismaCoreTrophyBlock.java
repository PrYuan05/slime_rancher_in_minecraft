package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Commemorative luminous trophy block awarded upon purifying the Grey Labyrinth Prisma Core.
 */
public class PrismaCoreTrophyBlock extends Block {
    public PrismaCoreTrophyBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.GOLD)
                .strength(2.0F, 6.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 15));
    }
}
