package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 資源節點下格的方塊實體：只為了讓 ResourceNodeRenderer 畫會動的部分（間歇泉液柱、吊著的蜂巢與滴蜜）。 */
public class ResourceNodeBlockEntity extends BlockEntity {
    public ResourceNodeBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.RESOURCE_NODE.get(), pos, state);
    }
}
