package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Prisma 核心獎盃的方塊實體：只為了讓 {@code PrismaCoreTrophyRenderer} 畫旋轉、上下浮的稜鏡鑽石。 */
public class PrismaCoreTrophyBlockEntity extends BlockEntity {
    public PrismaCoreTrophyBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PRISMA_CORE_TROPHY.get(), pos, state);
    }
}
