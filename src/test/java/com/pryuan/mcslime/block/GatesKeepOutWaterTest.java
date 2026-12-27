package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** A bucket or a dispenser does not wash away a gate of the Labyrinth, which nobody can break. What is poured into a cell removes a block that is not solid. */
class GatesKeepOutWaterTest {
    private static void staysPut(Block block) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            state.initCache();
            for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA)) assertFalse(state.canBeReplaced(fluid), state + " would give way to a bucket");
        }
    }

    @Test
    void theGatesStayPut() {
        for (var gate : List.of(McSlimeBlocks.STABILIZING_GATE, McSlimeBlocks.LABYRINTH_STABILIZING_GATE, McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL, McSlimeBlocks.LABYRINTH_TOWER_GATE)) staysPut(gate.get());
    }

    /** The game cannot know a shape that changes, and takes such a block for one that is not solid unless it is told: {@code forceSolidOn}. */
    @Test
    void soDoesWhateverChangesItsShape() {
        int found = 0;
        for (var block : McSlimeBlocks.BLOCKS.getEntries()) if (block.get().hasDynamicShape()) {
            staysPut(block.get());
            found++;
        }
        assertTrue(found >= 2, "the thin gate and the water gate change their shapes");
    }

    /** Solid only for what is poured: drops and slimes go through the thin gate, and light goes through all of them. */
    @Test
    void nothingElseIsStopped() {
        var nowhere = EmptyBlockGetter.INSTANCE;
        for (BlockState state : McSlimeBlocks.STABILIZING_GATE.get().getStateDefinition().getPossibleStates()) {
            state.initCache();
            assertTrue(state.getCollisionShape(nowhere, BlockPos.ZERO).isEmpty(), state + " should let through whatever is no player");
            assertEquals(12, state.getLightEmission());
        }
        for (var gate : List.of(McSlimeBlocks.STABILIZING_GATE, McSlimeBlocks.LABYRINTH_STABILIZING_GATE, McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL, McSlimeBlocks.LABYRINTH_TOWER_GATE)) {
            for (BlockState state : gate.get().getStateDefinition().getPossibleStates()) {
                state.initCache();
                assertFalse(state.isSolidRender(), state + " should not hide what is behind it");
                assertTrue(state.getLightDampening() <= 1, state + " should let light through");
            }
        }
    }
}
