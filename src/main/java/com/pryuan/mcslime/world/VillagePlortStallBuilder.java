package com.pryuan.mcslime.world;

import com.pryuan.mcslime.block.PlortIntakeBlock;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Places Partner's exact 3x2x4 Village Plort Market Stall (docs/collab/machines_plan.md §2, previews/plort_market.png):
 * - Back wall: 3x3 spruce planks + 3 live BER plort_market_board panels
 * - Front counter: stripped spruce log | plort_intake | stripped spruce log + 2 live BER plort_price_sign plaques
 * - Canopy: 2 spruce fence posts + spruce slab roof topped with white / lime / white carpet stripes
 */
public final class VillagePlortStallBuilder {
    public static void placeStall(ServerLevel level, BlockPos frontCenter, Direction facing) {
        Direction back = facing.getOpposite();
        Direction right = facing.getClockWise();
        Direction left = facing.getCounterClockWise();

        BlockPos[] cols = {
                frontCenter.relative(left, 1),
                frontCenter,
                frontCenter.relative(right, 1)
        };

        // 0. Foundation (y=-1) & clear air (y=0..4) across the 3x3 stall + 1-block front apron so it never sinks into dirt
        for (BlockPos col : cols) {
            for (int depth = -1; depth <= 2; depth++) {
                BlockPos cell = depth < 0 ? col.relative(facing, -depth) : col.relative(back, depth);
                if (depth >= 0) {
                    level.setBlock(cell.below(), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                }
                for (int y = 0; y <= 4; y++) {
                    level.setBlock(cell.above(y), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // 1. Back spruce planks wall (2 blocks behind front counter, y=0..2)
        for (BlockPos col : cols) {
            BlockPos wallCol = col.relative(back, 2);
            for (int y = 0; y <= 2; y++) {
                level.setBlock(wallCol.above(y), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
        }

        // 2. Middle row (1 block behind front): 3×2 connected live BER Plort Market Boards at y=1..2 + spruce planks at y=0
        for (int i = 0; i < 3; i++) {
            BlockPos midCol = cols[i].relative(back, 1);
            level.setBlock(midCol, Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            for (int y = 1; y <= 2; y++) {
                BlockPos boardPos = midCol.above(y);
                level.setBlock(boardPos, McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState()
                        .setValue(PlortMarketBoardBlock.FACING, facing), 3);
            }
        }
        PlortMarketBoardBlock.refreshConnectedGroup(level, cols[0].relative(back, 1).above(2));

        // 3. Front counter: stripped spruce | plort_intake | stripped spruce
        level.setBlock(cols[0], Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 3);
        level.setBlock(cols[1], McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState()
                .setValue(PlortIntakeBlock.FACING, facing), 3);
        level.setBlock(cols[2], Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 3);

        // 4. Two live BER Plort Price Signs mounted on the front of the stripped spruce counter
        BlockPos signL = cols[0].relative(facing, 1);
        level.setBlock(signL, McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState()
                .setValue(PlortPriceSignBlock.FACING, facing), 3);
        if (level.getBlockEntity(signL) instanceof PlortMarketDisplayBlockEntity be) {
            be.setPinnedSpecies(SlimeSpecies.PINK, level);
        }
        BlockPos signR = cols[2].relative(facing, 1);
        level.setBlock(signR, McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState()
                .setValue(PlortPriceSignBlock.FACING, facing), 3);
        if (level.getBlockEntity(signR) instanceof PlortMarketDisplayBlockEntity be) {
            be.setPinnedSpecies(SlimeSpecies.HONEY, level);
        }

        // 5. Two front spruce fence posts (y=1..2) supporting the slab roof
        for (int idx : new int[]{0, 2}) {
            level.setBlock(cols[idx].above(1), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            level.setBlock(cols[idx].above(2), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
        }

        // 6. Roof at y=3: spruce slabs + white / lime / white carpet canopy stripes (y=4)
        var limeCarpet = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getValue(net.minecraft.resources.Identifier.withDefaultNamespace("lime_carpet")).defaultBlockState();
        var whiteCarpet = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_carpet")).defaultBlockState();
        for (int i = 0; i < 3; i++) {
            var carpet = (i == 1) ? limeCarpet : whiteCarpet;
            for (int depth = 0; depth <= 2; depth++) {
                BlockPos roofPos = cols[i].relative(back, depth).above(3);
                level.setBlock(roofPos, Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                level.setBlock(roofPos.above(1), carpet, 3);
            }
        }
    }

    private VillagePlortStallBuilder() {}
}
