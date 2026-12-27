package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The blocks of the Prisma Core by themselves. */
class PrismaCoreBlockTest {
    private static final EmptyBlockGetter NOWHERE = EmptyBlockGetter.INSTANCE;

    @Test
    void theSkinIsAsHighAsItSaysAndStaysPut() {
        for (BlockState state : McSlimeBlocks.PRISMA_CORE_SKIN.get().getStateDefinition().getPossibleStates()) {
            state.initCache();
            assertEquals(state.getValue(PrismaCoreSkinBlock.TOP) / 8.0, state.getCollisionShape(NOWHERE, BlockPos.ZERO).max(Direction.Axis.Y), 1e-9);
            assertEquals(state.getValue(PrismaCoreSkinBlock.LEVEL), state.getLightEmission());
            stays(state);
        }
        for (BlockState state : McSlimeBlocks.PRISMA_CORE.get().getStateDefinition().getPossibleStates()) {
            state.initCache();
            assertEquals(0, state.getLightEmission(), "the hall's light comes from its hidden lights alone");
            stays(state);
        }
    }

    private static void stays(BlockState state) {
        assertFalse(state.canBeReplaced(Fluids.WATER), state + " would give way to a bucket");
        assertTrue(state.getDestroySpeed(NOWHERE, BlockPos.ZERO) < 0, state + " could be broken");
        assertTrue(state.getLightDampening() == 0 && !state.isSolidRender() && !state.isSuffocating(NOWHERE, BlockPos.ZERO), state + " should let light through and choke nobody");
    }

    @Test
    void itTurnsWithTheHall() {
        BlockState heart = McSlimeBlocks.PRISMA_CORE.get().defaultBlockState();
        assertEquals(Direction.WEST, heart.setValue(PrismaCoreBlock.FACING, Direction.SOUTH).rotate(Rotation.CLOCKWISE_90).getValue(PrismaCoreBlock.FACING));
        assertEquals(Direction.NORTH, heart.setValue(PrismaCoreBlock.FACING, Direction.SOUTH).mirror(Mirror.LEFT_RIGHT).getValue(PrismaCoreBlock.FACING));
        for (Direction front : Direction.Plane.HORIZONTAL) {
            assertEquals(0, front.getUnitVec3().distanceTo(PrismaCoreBlock.turned(front, new Vec3(1, 0, 0))), 1e-9, "ahead of a heart that faces " + front);
            assertEquals(0, front.getClockWise().getUnitVec3().distanceTo(PrismaCoreBlock.turned(front, new Vec3(0, 0, 1))), 1e-9, "to the right of it");
            AABB room = PrismaCoreBlock.room(BlockPos.ZERO, front);
            assertTrue(room.getXsize() + room.getZsize() > 41.8 && room.getXsize() + room.getZsize() < 42 && room.contains(0.5, 0.5, 0.5), front + ": " + room);
        }
    }
}
