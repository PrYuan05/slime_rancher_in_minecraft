package com.pryuan.mcslime.block;

import com.pryuan.mcslime.world.archipelago.SeaFog;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Sea fog lamp (Refinery, route A M2): right click switches the world-wide sea-fog barrier on or off
 * ({@link SeaFog}). Meant for the spawn plateau, but works anywhere.
 */
public class SeaFogLampBlock extends Block {
    public SeaFogLampBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(1.5F, 6.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> 13)
                .noOcclusion());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            boolean on = SeaFog.toggle(sl);
            player.sendOverlayMessage(Component.translatable(on ? "message.mcslime.sea_fog.on" : "message.mcslime.sea_fog.off"));
            sl.playSound(null, pos, (on ? com.pryuan.mcslime.registry.McSlimeSounds.SEA_FOG_LAMP_ON : com.pryuan.mcslime.registry.McSlimeSounds.SEA_FOG_LAMP_OFF).get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }
}
