package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The door of light in a warp portal's gate (user #91 round 5: 「太小了起碼五格高的拱門所以是實際的方塊拱門」, after SR2's
 * labyrinth teleporter, docs/sr2_recon/frames/gl_27700.jpg). The gate itself is placed bricks (see
 * {@link com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp#gate()}); its 3 x 5 doorway over the portal's middle
 * row is filled with these blocks, each drawing its own piece ({@link #PART}) of one animated arched door, like a nether
 * portal: no collision, so you walk into the light and stand on the {@link LabyrinthWarpPadBlock} under it.
 *
 * <p>Parts 0-11 are the door's lower four rows ({@code column + 3 * (row - 1)}, columns west/north to east/south, rows
 * up from the floor), 12 the door's narrow top, 13 the glowing keystone over it. {@link #AXIS} is the axis the door
 * spans (x when it opens north/south).
 */
public class LabyrinthWarpLightBlock extends Block {
    public static final int KEYSTONE = 13;
    /** Round 10: the door's top row is 3 wide too (its round head is drawn in the texture): 12 middle, 14 west, 15 east. */
    public static final int TOP_WEST = 14, TOP_EAST = 15;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, TOP_EAST);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public LabyrinthWarpLightBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(PART) == KEYSTONE ? 15 : 13));
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, AXIS);
    }

    /** The door piece at column u (-1..1) and row h (1..5) over the floor, or the keystone (h == 6). */
    public static int partAt(int u, int h) {
        if (h >= 6) return KEYSTONE;
        if (h == 5) return u < 0 ? TOP_WEST : u > 0 ? TOP_EAST : 12;
        return (u + 1) + 3 * (h - 1);
    }

    public static BlockState state(Block block, int part, Direction.Axis axis) {
        return block.defaultBlockState().setValue(PART, part).setValue(AXIS, axis);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /**
     * #93 round 12 (user: 「加一點明顯的光暈與粒子提示」): sparkles in the zone's colour drift through the empty doorway,
     * with end-rod motes among them, dense enough to catch the eye from ten blocks off.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == KEYSTONE) return;
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        int rgb = sparkColor(pos.getX(), pos.getZ());
        for (int i = 0; i < 2; i++) {
            double across = random.nextDouble(), up = random.nextDouble(), depth = 0.5 + (random.nextDouble() - 0.5) * 0.5;
            double x = pos.getX() + (alongX ? across : depth), y = pos.getY() + up, z = pos.getZ() + (alongX ? depth : across);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.015, 0);
            else level.addParticle(new net.minecraft.core.particles.DustParticleOptions(rgb, 1.1F), x, y, z, 0, 0.02, 0);
        }
        if (random.nextInt(5) == 0)
            level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + random.nextDouble(), pos.getZ() + 0.5,
                    (random.nextDouble() - 0.5) * 0.6, 0.1, (random.nextDouble() - 0.5) * 0.6);
    }

    /** The doorway's sparkle colour by zone: ember orange, Waterworks teal, Sky gold, Dream pink, else lilac. */
    static int sparkColor(int x, int z) {
        var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(x, z);
        if (zone == null) return 0xC9A6FF;
        return switch (zone) {
            case LAVA -> 0xFF9A52;
            case WATER -> 0x6FF0E6;
            case SKY -> 0xFFE08A;
            case DREAM -> 0xFF9AE6;
            default -> 0xC9A6FF;
        };
    }
}
