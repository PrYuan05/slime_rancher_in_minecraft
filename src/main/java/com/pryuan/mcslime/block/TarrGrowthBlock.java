package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Dark iridescent Tarr infestation growth spawned during the Prisma Core Purification Battle.
 * Cleansed via Vacpack water tank spray ({@link com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager#tryWashTarrGrowth}).
 */
public class TarrGrowthBlock extends Block {
    public TarrGrowthBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.SLIME_BLOCK)
                .lightLevel(s -> 5));
    }
}
