package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Slender 6px-wide fruit tree trunk matching Partner's SR2 fruit tree design (paint_foods.py).
 * <p>
 * {@link #ROOT}: a root at the foot of the trunk (user 2026-12-18: 「所有果樹的樹根沒有連著」: a lying log there was a bar
 * floating mid-block, a gap from the thin trunk). A root starts inside the trunk's foot, flares on the ground and slopes
 * away (a 22.5 degree element, skill G-2) into the soil; the value is the way it points from the trunk.
 */
public class FruitTreeLogBlock extends RotatedPillarBlock {
    public enum Root implements net.minecraft.util.StringRepresentable {
        NONE("none"), NORTH("north"), SOUTH("south"), EAST("east"), WEST("west");

        private final String name;

        Root(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }

        public static Root of(Direction d) {
            return switch (d) {
                case NORTH -> NORTH;
                case SOUTH -> SOUTH;
                case EAST -> EAST;
                case WEST -> WEST;
                default -> NONE;
            };
        }
    }

    public static final EnumProperty<Root> ROOT = EnumProperty.create("root", Root.class);
    private static final VoxelShape SHAPE_ROOT = Block.box(0.0, 0.0, 0.0, 16.0, 5.0, 16.0);
    private static final VoxelShape SHAPE_Y = Block.box(5.0, 0.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape SHAPE_X = Block.box(0.0, 5.0, 5.0, 16.0, 11.0, 11.0);
    private static final VoxelShape SHAPE_Z = Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 16.0);

    public FruitTreeLogBlock(Properties properties) {
        super(properties.strength(2.0F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(ROOT, Root.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROOT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(ROOT) != Root.NONE) return SHAPE_ROOT;
        return switch (state.getValue(AXIS)) {
            case X -> SHAPE_X;
            case Z -> SHAPE_Z;
            case Y -> SHAPE_Y;
        };
    }
}
