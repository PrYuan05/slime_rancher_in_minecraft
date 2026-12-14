package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * L6, the Strand court's barred doors and windows (SR2 ALl5YeG1MZw t=2060: tower B's door is an arched grille of bronze
 * bars): a cell of the Sky Shadow doors' bronze grille ({@code shadow_sundial_door_sr2}, its models and texture as
 * they are), standing still. It has no block entity, so unlike a {@link ShadowSundialDoorBlock} it takes no plorts and
 * opens for no flag. {@link #PART} picks the cell of the 5 x 6 picture as the door does (row * 5 + column + 1).
 */
public class LabyrinthBronzeGrilleBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 1, 30);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final VoxelShape PLATE_X = Block.box(0, 0, 6, 16, 16, 10), PLATE_Z = Block.box(6, 0, 0, 10, 16, 16);

    public LabyrinthBronzeGrilleBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.COPPER)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p, box) -> false));
        registerDefaultState(stateDefinition.any().setValue(PART, 18).setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, AXIS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(AXIS) == Direction.Axis.X ? PLATE_X : PLATE_Z;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }
}
