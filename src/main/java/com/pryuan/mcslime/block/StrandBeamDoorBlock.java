package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 星光海岸圓形光束門的門框（SR2 {@code labyDoorEnergyBeam_bronze} 加 {@code labyTrim_ring01} 的 70%）：厚銅環、石拱、拱頂的圓牌，貼在門前後兩面的牆上。
 * {@link #PART} 是 {@link StrandBeamDoorData#CELLS} 裡的第幾格，{@link #FACING} 是正面朝哪裡。會動的銅柵門和圓牌上的晶體由
 * {@code PlortDoorRenderer} 畫（{@link PlortDoorBlockEntity#bronze()}）。只有石拱的兩腳擋人。只有結構會放，沒有物品。
 * 模型由 {@code docs/art_spec_v7/strand_gate/build_beam_door.py} 產生。
 */
public class StrandBeamDoorBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, StrandBeamDoorData.CELLS.length - 1);

    public StrandBeamDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int[] c = StrandBeamDoorData.CELLS[state.getValue(PART)];
        return Math.abs(c[0]) == 3 && c[1] < 4 ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 門框左右對稱，但各格編號不對稱，鏡射時只轉方向；結構都照原樣放，不會用到。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
