package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 兩格高的 Prisma 機關（投射器、光球、和諧鐘、Nullifier）。下格是機關本體（有方塊狀態、方塊實體），
 * 上格是隱形的 {@link PrismaUpperBlock}，只負責碰撞、選取框，並把互動轉給下格（做法同兩格高資源點）。
 * 模型從下格畫到 y=32；大小依據見 docs/art_spec_v7/audit/size_table.md。
 */
public interface TallPrismaDevice {
    /** 上格的碰撞／選取形狀（上格自己的座標 0..16）。 */
    VoxelShape upperShape(BlockState lower);

    /** 放置時上方要有空間（和門一樣）；放不下就不放。 */
    static boolean hasRoomAbove(BlockPlaceContext ctx) {
        BlockPos up = ctx.getClickedPos().above();
        return up.getY() <= ctx.getLevel().getMaxY() && ctx.getLevel().getBlockState(up).canBeReplaced(ctx);
    }

    /** 補上上格（玩家放置、指令、setBlock 都會經過 onPlace）。上方被佔用時只留下格，機關照常運作。 */
    static void ensureUpper(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockPos up = pos.above();
        BlockState above = level.getBlockState(up);
        if (up.getY() <= level.getMaxY() && above.canBeReplaced() && !above.is(com.pryuan.mcslime.registry.McSlimeBlocks.PRISMA_UPPER.get())) {
            level.setBlock(up, com.pryuan.mcslime.registry.McSlimeBlocks.PRISMA_UPPER.get().defaultBlockState(), 3);
        }
    }
}
