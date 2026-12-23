package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 粗紅藤的一段（SR2 {@code decoFieldsVines07_Red}），穿過這一格的中心、往 {@link #FACING} 斜下去：{@link #SLOPE} 0 是水平、4 是垂直，
 * 每級 22.5 度；{@link #DIAGONAL} 再往順時針轉 45 度。{@link #ROLL} 沿著藤 0、1、2 輪流，附近幾段的面才不會重疊。
 * 模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class EmberRedVineBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
    public static final IntegerProperty SLOPE = IntegerProperty.create("slope", 0, 4);
    public static final IntegerProperty ROLL = IntegerProperty.create("roll", 0, 2);
    private static final VoxelShape SHAPE = Block.box(2, 2, 2, 14, 14, 14);

    public EmberRedVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DIAGONAL, false).setValue(SLOPE, 4).setValue(ROLL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIAGONAL, SLOPE, ROLL);
    }

    /** 順著玩家看的方向放。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Vec3 look = Vec3.directionFromRotation(context.getPlayer() == null ? 0 : context.getPlayer().getXRot(), context.getRotation());
        if (look.y > 0) look = look.scale(-1);
        BlockPos p = context.getClickedPos();
        return toward(look.x, look.y, look.z).setValue(ROLL, Math.floorMod(p.getX() + p.getY() + p.getZ(), 3));
    }

    private BlockState toward(double x, double y, double z) {
        int yaw = Math.floorMod(Math.round((float) (Math.atan2(-x, z) / (Math.PI / 4))), 8);
        int slope = Math.clamp(Math.round((float) (Math.atan2(-y, Math.hypot(x, z)) / (Math.PI / 8))), 0, 4);
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(yaw / 2)).setValue(DIAGONAL, yaw % 2 == 1).setValue(SLOPE, slope);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
