package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A stand with a ball of water in the Prisma Core hall: the Vacpack fills its tank there as from a water source ({@code VacpackItem}). */
public class CoreWaterStandBlock extends Block {
    private static final VoxelShape STAND = Block.box(0, 0, 0, 16, 6, 16), WITH_WATER = Shapes.or(STAND, Block.box(3, 6, 3, 13, 16, 13));

    public CoreWaterStandBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return WITH_WATER; }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return STAND; }
}
