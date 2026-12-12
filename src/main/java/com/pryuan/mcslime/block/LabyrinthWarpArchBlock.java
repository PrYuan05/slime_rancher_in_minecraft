package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * The upright gate over a {@link LabyrinthWarpPadBlock} 3 x 3 portal (user #91 round 4: 「傳送台和 SR2 不一樣就修一下」,
 * after SR2's labyrinth teleporter, docs/sr2_recon/frames/gl_27700.jpg): two lilac-stone columns, an indigo door frame
 * with a stepped round top, a lintel and crown with a glowing keystone, and a swirling oval of light filling the door.
 *
 * <p>The {@link Part#ARCH} block sits two blocks above the portal's middle pad and its model draws the whole gate (3
 * blocks wide, 3 tall over the floor); it has no collision, so you walk into the light and stand on the pad. Its
 * {@link #FACING} is the way the door opens (the columns stand across it). The four {@link Part#PILLAR} blocks (one and
 * two above the side pads) draw nothing and only make the columns solid; their {@link #FACING} points away from the
 * middle. Worldgen places all five (no block entity), like the pads.
 */
public class LabyrinthWarpArchBlock extends Block {
    public enum Part implements StringRepresentable {
        ARCH, PILLAR;

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** A column, in the outer part of its block: 6 px across the gate, 8 px deep (the model's column base). */
    private static final Map<Direction, VoxelShape> PILLARS = new EnumMap<>(Direction.class);

    static {
        PILLARS.put(Direction.WEST, box(0, 0, 4, 6, 16, 12));
        PILLARS.put(Direction.EAST, box(10, 0, 4, 16, 16, 12));
        PILLARS.put(Direction.NORTH, box(4, 0, 0, 12, 16, 6));
        PILLARS.put(Direction.SOUTH, box(4, 0, 10, 12, 16, 16));
    }

    public LabyrinthWarpArchBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(PART) == Part.ARCH ? 11 : 0));
        registerDefaultState(stateDefinition.any().setValue(PART, Part.ARCH).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING);
    }

    /** The gate block over a portal whose door opens toward {@code open} (and away from it). */
    public static BlockState arch(Block block, Direction open) {
        return block.defaultBlockState().setValue(PART, Part.ARCH).setValue(FACING, open);
    }

    /** A column block on the {@code side} of the portal's middle. */
    public static BlockState pillar(Block block, Direction side) {
        return block.defaultBlockState().setValue(PART, Part.PILLAR).setValue(FACING, side);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == Part.PILLAR ? PILLARS.get(state.getValue(FACING)) : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    /** Motes drift up the door's light. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != Part.ARCH) return;
        boolean alongX = state.getValue(FACING).getAxis() == Direction.Axis.Z;   // the door spans x when it opens north/south
        for (int i = 0; i < 2; i++) {
            double across = (random.nextDouble() - 0.5) * 1.4, up = -0.9 + random.nextDouble() * 1.8;
            double x = pos.getX() + 0.5 + (alongX ? across : 0), z = pos.getZ() + 0.5 + (alongX ? 0 : across);
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.PORTAL, x, pos.getY() + up, z,
                    0, 0.02 + random.nextDouble() * 0.03, 0);
        }
    }
}
