package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A carved stone slime that wants nothing (SR2's ruinSlimeStatue01..06, all over the labyrinth): no plort, no gate, only
 * decor. User 2026-12-22: 「然後你也多做幾個不用丟plort的statue」. One block per {@link Face}; its size and forward tilt are in
 * {@link RuinSlimeStatueBlockEntity}, drawn by RuinSlimeStatueRenderer.
 */
public class RuinSlimeStatueBlock extends Block implements EntityBlock {
    /** The six carvings, with SR2's mesh each follows. */
    public enum Face {
        LAUGHING,    // 01
        SMILING,     // 02
        SLEEPING,    // 03
        STARTLED,    // 04
        SHATTERED,   // 05
        CRACKED;     // 06

        public String id() { return "ruin_slime_statue_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /**
     * How it is set, after the 135 whole ones in SR2's labyrinth scenes (user 2026-12-22: 「各種不同放置方式的樣子」): 57 stand upright, 71
     * lean, in rock or in a wall (Tower E's four look down out of theirs), 6 lie on their backs, one hangs head down. The block entity's tilt
     * comes on top.
     */
    public enum Pose implements StringRepresentable {
        /** Upright on the floor. */
        FLOOR,
        /** Leaning back, its foot sunk in the floor. */
        SUNK,
        /** Half in the wall behind it, looking down out of it. */
        WALL,
        /** Head down from the ceiling. */
        CEILING;

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
    public static final EnumProperty<Pose> POSE = EnumProperty.create("pose", Pose.class);
    private static final VoxelShape FLOOR = Block.box(1, 0, 1, 15, 15, 15), SUNK = Block.box(1, 0, 1, 15, 11, 15), CEILING = Block.box(1, 1, 1, 15, 16, 15);
    private static final VoxelShape[] WALL = {Block.box(1, 0, 0, 15, 16, 10), Block.box(6, 0, 1, 16, 16, 15), Block.box(1, 0, 6, 15, 16, 16), Block.box(0, 0, 1, 10, 16, 15)};
    private final Face face;

    public RuinSlimeStatueBlock(Properties properties, Face face) {
        super(properties);
        this.face = face;
        registerDefaultState(stateDefinition.any().setValue(ROTATION, 0).setValue(POSE, Pose.FLOOR));
    }

    public Face face() { return face; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(ROTATION, POSE); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(POSE)) {
            case FLOOR -> FLOOR;
            case SUNK -> SUNK;
            case CEILING -> CEILING;
            case WALL -> WALL[(state.getValue(ROTATION) + 2) / 4 & 3];
        };
    }

    /**
     * On a wall it looks straight out of it, elsewhere at whoever places it; sneaking on a floor sinks it. Rotation r looks along yaw 22.5 r (0 south, 4 west), as an entity's yaw.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction on = ctx.getClickedFace();
        if (on.getAxis().isHorizontal()) return defaultBlockState().setValue(POSE, Pose.WALL).setValue(ROTATION, on.get2DDataValue() * 4);
        Pose pose = on == Direction.DOWN ? Pose.CEILING : ctx.isSecondaryUseActive() ? Pose.SUNK : Pose.FLOOR;
        return defaultBlockState().setValue(POSE, pose).setValue(ROTATION, Mth.floor((ctx.getRotation() + 180.0F) * 16.0F / 360.0F + 0.5) & 15);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new RuinSlimeStatueBlockEntity(pos, state); }
}
