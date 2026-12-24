package com.pryuan.mcslime.block;

import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The machine of the last battle that plorts are shot into: {@link #WIDE} x {@link #HIGH} blocks. Part 0 is the lowest one on the left, seen
 * from its front ({@link #FACING}); the parts go to the right, then up. {@link #LIT}: it takes plorts now. {@link #WANT}: the kind on its
 * screen. Its gauge ({@link CorePlortGaugeBlock}) stands to its right.
 */
public class CorePlortIntakeBlock extends Block {
    /** What the screen shows: nothing, or the plorts of one of the slimes that the battle brings ({@code CoreFightRules.KINDS}). */
    public enum Want implements StringRepresentable {
        NONE(null), PINK(SlimeSpecies.PINK), TABBY(SlimeSpecies.TABBY), ROCK(SlimeSpecies.ROCK), PHOSPHOR(SlimeSpecies.PHOSPHOR), COTTON(SlimeSpecies.COTTON);

        public final @Nullable SlimeSpecies kind;

        Want(@Nullable SlimeSpecies kind) { this.kind = kind; }

        public static Want of(@Nullable SlimeSpecies kind) {
            for (Want w : values()) if (w.kind == kind) return w;
            return NONE;
        }

        @Override
        public String getSerializedName() { return kind == null ? "none" : kind.getId(); }
    }

    public static final int WIDE = 2, HIGH = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * HIGH - 1);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<Want> WANT = EnumProperty.create("want", Want.class);

    public CorePlortIntakeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(WANT, Want.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, LIT, WANT);
    }

    /** All its blocks, with part 0 at this spot. */
    public Map<BlockPos, BlockState> cells(BlockPos at, Direction facing, boolean lit, Want want) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < WIDE * HIGH; part++)
            out.put(at.relative(facing.getCounterClockWise(), part % WIDE).above(part / WIDE),
                    defaultBlockState().setValue(PART, part).setValue(FACING, facing).setValue(LIT, lit).setValue(WANT, want));
        return out;
    }

    /** Where the lowest block of its gauge stands. */
    public static BlockPos gaugeOf(BlockPos at, Direction facing) { return at.relative(facing.getCounterClockWise(), WIDE); }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(PART);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(PART, part / WIDE * WIDE + WIDE - 1 - part % WIDE);
    }
}
