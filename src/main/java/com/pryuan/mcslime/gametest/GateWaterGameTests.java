package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.StabilizingGateBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Water poured into the Labyrinth's gates: nobody can break one, so a bucket or a dispenser must not take a cell of it away either. */
final class GateWaterGameTests {
    private GateWaterGameTests() {}

    static void bucketsTakeNothingAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(5, 4, 5));
        BlockState thin = McSlimeBlocks.STABILIZING_GATE.get().defaultBlockState();
        Map<String, Map<BlockPos, BlockState>> gates = new LinkedHashMap<>();
        gates.put("the thin gate, shut", Map.of(o, thin));
        gates.put("the thin gate, open", Map.of(o, thin.setValue(StabilizingGateBlock.OPEN, true)));
        gates.put("the water gate of the tower", Map.of(o, McSlimeBlocks.LABYRINTH_TOWER_GATE.get().defaultBlockState()));
        gates.put("the large walk-through gate", McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get().cells(o, Direction.NORTH));
        gates.put("the small walk-through gate", McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL.get().cells(o, Direction.NORTH));

        BucketItem water = (BucketItem) Items.WATER_BUCKET;
        List<String> wrong = new ArrayList<>();
        if (!water.emptyContents(null, level, o, null) || !level.getBlockState(o).is(Blocks.WATER)) wrong.add("water should go into a cell that is free");
        gates.forEach((name, cells) -> {
            cells.forEach((p, state) -> level.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
            int gone = 0;
            for (var cell : cells.entrySet()) {
                BlockPos p = cell.getKey();
                water.emptyContents(null, level, p, new BlockHitResult(Vec3.atBottomCenterOf(p), Direction.UP, p.below(), false));   // a click on what is under it
                water.emptyContents(null, level, p, null);                                                                           // a dispenser before it
                if (level.getBlockState(p) != cell.getValue()) gone++;
            }
            if (gone > 0) wrong.add(name + ": " + gone + " of " + cells.size() + " cells are washed away");
            for (BlockPos p : cells.keySet()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        if (wrong.isEmpty()) helper.succeed(); else helper.fail(String.join("; ", wrong));
    }
}
