package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The swirling rainbow in a Grey Labyrinth gateway arch (SR2: the rainbow arch behind the beam door). A thin sheet
 * across the arch's opening ({@link #AXIS} is the axis it spans), one block of it per cell. Its texture is one picture
 * for an 8 x 8 block patch of the plane; {@link #COL} and {@link #ROW} pick the cell's tile of it (the cell's place
 * across and up, mod 8, set by the gateway's datagen), so the rainbow runs on across the cells and repeats only every
 * eight blocks. It shows and glows
 * only while its gate is open ({@link #LIT}, kept by {@link RainbowArchVeilBlockEntity}). In the opening nothing
 * collides with it (the 3 x 3 portal it stands in does the travelling); the {@link #SIDE} panels that carry the curtain
 * on past the frame to the hall's walls are a thin wall.
 */
public class RainbowArchVeilBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** The cell's tile row in the 8 x 8 picture: its height above the opening's foot, less one, mod 8 (0 at the foot). */
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 7);
    /** The cell's tile column in the 8 x 8 picture: minus its x (its z on a Z sheet), mod 8, so u follows the models' u = 16 - x. */
    public static final IntegerProperty COL = IntegerProperty.create("col", 0, 7);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** A side panel of the curtain (beside the gate's frame): it walls the gate's plane off, so only the opening lets you through. */
    public static final BooleanProperty SIDE = BooleanProperty.create("side");
    private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

    public RainbowArchVeilBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .lightLevel(s -> s.getValue(LIT) ? 15 : 0));
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(ROW, 0).setValue(COL, 0).setValue(LIT, false).setValue(SIDE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, ROW, COL, LIT, SIDE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(LIT)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    /**
     * A rotated structure turns the sheet with it (the arch spans the other axis after a quarter turn), and where the
     * turn runs the cells the other way along the world axis, the tile columns run back too, so the picture stays whole.
     */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        if (flipsColumns(x, rotation)) state = state.setValue(COL, 7 - state.getValue(COL));
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, x ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return flipsColumns(state.getValue(AXIS) == Direction.Axis.X, mirror) ? state.setValue(COL, 7 - state.getValue(COL)) : state;
    }

    /**
     * Whether turning a sheet that spans x ({@code alongX}) or z runs its cells backward along the world axis it then
     * spans (x becomes -x, or z, or -z...), so the tile columns ({@link #COL}) have to be counted the other way.
     */
    static boolean flipsColumns(boolean alongX, net.minecraft.world.level.block.Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_180 -> true;
            case CLOCKWISE_90 -> !alongX;          // (x, z) -> (-z, x): x runs on as z, z runs back as -x
            case COUNTERCLOCKWISE_90 -> alongX;    // (x, z) -> (z, -x): x runs back as -z
            default -> false;
        };
    }

    static boolean flipsColumns(boolean alongX, net.minecraft.world.level.block.Mirror mirror) {
        return switch (mirror) {
            case FRONT_BACK -> alongX;             // x -> -x
            case LEFT_RIGHT -> !alongX;            // z -> -z
            default -> false;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(SIDE)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    /** The veil's seven bands, red to violet up each eight rows (the halo's motes take roughly the band they rise from). */
    private static final int[] HALO = {0xFF8A9A, 0xFFB07A, 0xFFE27A, 0x9CF0A0, 0x86E6F0, 0x93A8FF, 0xC59BFF};

    /**
     * The halo while it is lit: soft rainbow motes drifting off both faces of the sheet, and now and then a bright
     * mote rising, so the opening shimmers and its light spills into the room (client only).
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        int row = state.getValue(ROW);
        for (int i = 0; i < 2; i++) {
            if (random.nextFloat() > 0.55F) continue;
            double side = random.nextBoolean() ? 1 : -1, across = random.nextDouble(), off = 0.5 + side * (0.12 + 0.35 * random.nextDouble());
            double x = pos.getX() + (alongX ? across : off), z = pos.getZ() + (alongX ? off : across), y = pos.getY() + random.nextDouble();
            double push = side * (0.006 + 0.012 * random.nextDouble());
            int c = HALO[Math.min(HALO.length - 1, row * 7 / 8 + (random.nextFloat() < 0.3F ? 1 : 0))];
            level.addParticle(new DustParticleOptions(c, 1.1F + random.nextFloat() * 0.7F), x, y, z,
                    alongX ? 0 : push, 0.01, alongX ? push : 0);
        }
        if (random.nextFloat() < 0.12F) {
            double side = random.nextBoolean() ? 0.62 : 0.38, across = random.nextDouble();
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + (alongX ? across : side), pos.getY() + random.nextDouble(),
                    pos.getZ() + (alongX ? side : across), 0, 0.015 + random.nextDouble() * 0.01, 0);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RainbowArchVeilBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.RAINBOW_ARCH_VEIL.get()
                ? (l, p, s, be) -> RainbowArchVeilBlockEntity.serverTick((ServerLevel) l, p, s, (RainbowArchVeilBlockEntity) be)
                : null;
    }
}
