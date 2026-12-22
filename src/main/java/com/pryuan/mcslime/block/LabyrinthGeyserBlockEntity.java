package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 迷宮噴泉的中心格：沒有資料，只讓 {@code LabyrinthGeyserRenderer} 畫水柱。 */
public class LabyrinthGeyserBlockEntity extends BlockEntity {
    public LabyrinthGeyserBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_GEYSER.get(), pos, state);
    }
}
