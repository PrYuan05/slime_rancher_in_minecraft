package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SR2's round button in the floor (objLabySwitchSimple) at 70 %: a low round platform of stone 4 blocks wide that you can walk
 * onto, with a stone bell in its middle. Using it sinks the disc on the bell's top for good, lights the ring round that disc, and
 * opens what its route has for it ({@link RisingRoutes}), or if it is no route's the copper gates and the round doors near it
 * ({@link LabyrinthCopperGateBlock#openNear}, {@link LabyrinthRoundDoorBlock#openNear}).
 * User 2026-12-23, of the switch below Tower A: 「塔Ａ下面用的應該是圓按鈕」. With {@link #RUNE} it is the one that opens the Waterworks'
 * rune gate: dark steel for the copper, and a sign on its three plates that lights up when it is down. {@link RuneItem} places that one.
 *
 * <p>It has {@link #PARTS} cells: 4 x 4 on the floor, and over their middle the 2 x 2 that hold the bell's top. {@link #PART}
 * counts them along x, then z, then up, as they lie when it faces north; {@link #FACING} turns the whole of it clockwise.
 */
public class LabyrinthFloorButtonBlock extends Block {
    public static final int WIDE = 4;
    /** The cells of its lower layer; the four of the upper one come after them. */
    public static final int LOWER = WIDE * WIDE;
    public static final int PARTS = LOWER + 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Press> PRESS = EnumProperty.create("press", Press.class);
    public static final BooleanProperty RUNE = BooleanProperty.create("rune");
    /** How long the disc stands half way down, in ticks, and how far it sinks, in pixels. */
    public static final int SINK_TICKS = 2;
    public static final int SINK = 2;

    /** Not pressed yet; its disc half way down; down, where it stays. */
    public enum Press implements StringRepresentable {
        UP, HALF, DOWN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Radius and top, in pixels: the platform, the bell from its foot to its shoulder, the disc. */
    private static final double[][] DISCS = {{29.2, 2}, {17, 3}, {13, 8}, {10.7, 15}, {8.7, 21}, {6, 23}};
    private static final VoxelShape[][] SHAPES = {shapes(0), shapes(SINK / 2), shapes(SINK)};

    public LabyrinthFloorButtonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH).setValue(PRESS, Press.UP).setValue(RUNE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, PRESS, RUNE);
    }

    // --- its cells

    /** Where a part lies from the low corner of a button that faces {@code facing}: x, y, z. */
    static BlockPos offset(int part, Direction facing) {
        boolean top = part >= LOWER;
        int x = top ? 1 + (part - LOWER) % 2 : part % WIDE, z = top ? 1 + (part - LOWER) / 2 : part / WIDE;
        for (int i = 0; i < turns(facing); i++) {
            int was = x;
            x = WIDE - 1 - z;
            z = was;
        }
        return new BlockPos(x, top ? 1 : 0, z);
    }

    /** Quarter turns clockwise from north. */
    private static int turns(Direction facing) {
        return (facing.get2DDataValue() + 2) % 4;
    }

    /** The low corner (north-west, on the floor) of the button that has {@code state} at {@code pos}. */
    public static BlockPos originOf(BlockState state, BlockPos pos) {
        return pos.subtract(offset(state.getValue(PART), state.getValue(FACING)));
    }

    /** All its cells, not pressed, from its low corner. */
    public Map<BlockPos, BlockState> cells(BlockPos origin, Direction facing, boolean rune) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < PARTS; part++) out.put(origin.offset(offset(part, facing)), defaultBlockState().setValue(PART, part).setValue(FACING, facing).setValue(RUNE, rune));
        return out;
    }

    /** Those of its cells that are there, however far the button is pressed. */
    private List<BlockPos> standing(BlockGetter level, BlockState state, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>();
        cells(originOf(state, pos), state.getValue(FACING), state.getValue(RUNE)).forEach((p, up) -> {
            BlockState found = level.getBlockState(p);
            if (found.is(this) && found.setValue(PRESS, Press.UP) == up) out.add(p);
        });
        return out;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** Its cells change places from left to right; seen from its front it is the same on both sides. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(PART), other = part >= LOWER ? part % 2 == 0 ? part + 1 : part - 1 : part / WIDE * WIDE + WIDE - 1 - part % WIDE;
        Direction facing = state.getValue(FACING);
        return state.setValue(PART, other).setValue(FACING, mirror.getRotation(facing).rotate(facing));
    }

    // --- shape: round whichever way it faces, in strips 2 pixels wide

    private static VoxelShape[] shapes(int sunk) {
        VoxelShape[] out = new VoxelShape[PARTS];
        for (int part = 0; part < PARTS; part++) {
            BlockPos at = offset(part, Direction.NORTH);
            VoxelShape s = Shapes.empty();
            for (int d = 0; d < DISCS.length; d++) {
                double r = DISCS[d][0], top = Math.min(16, DISCS[d][1] - (d == DISCS.length - 1 ? sunk : 0) - 16 * at.getY());
                for (int x = 0; x < 16; x += 2) {
                    double mid = 16 * at.getX() + x + 1 - 8 * WIDE;
                    if (top <= 0 || Math.abs(mid) >= r) continue;
                    double half = Math.sqrt(r * r - mid * mid), z0 = Math.max(0, 8 * WIDE - half - 16 * at.getZ()), z1 = Math.min(16, 8 * WIDE + half - 16 * at.getZ());
                    if (z1 - z0 > 0.25) s = Shapes.joinUnoptimized(s, Block.box(x, 0, z0, x + 2, top, z1), BooleanOp.OR);
                }
            }
            out[part] = s.optimize();
        }
        return out;
    }

    /** The part that lies where this one does on a button that faces north. */
    private static int place(BlockState state) {
        BlockPos at = offset(state.getValue(PART), state.getValue(FACING));
        return at.getY() == 0 ? at.getX() + WIDE * at.getZ() : LOWER + at.getX() - 1 + 2 * (at.getZ() - 1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PRESS).ordinal()][place(state)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    /** The seam round the bell's foot glows always, the ring round the disc once that is down. */
    public static int light(BlockState state) {
        int part = state.getValue(PART);
        if (part >= LOWER) return state.getValue(PRESS) == Press.DOWN ? 9 : 0;
        return part % WIDE % (WIDE - 1) != 0 && part / WIDE % (WIDE - 1) != 0 ? 4 : 0;
    }

    // --- pressing

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PRESS) != Press.UP) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) press(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Presses the button that the cell at {@code pos} is part of: it opens its route ({@link RisingRoutes}), or if it has none the copper gates and round doors near it. False if there is none, or it is down already. */
    public static boolean press(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LabyrinthFloorButtonBlock button) || state.getValue(PRESS) != Press.UP) return false;
        button.set(level, state, pos, Press.HALF);
        level.scheduleTick(pos, button, SINK_TICKS);
        BlockPos middle = originOf(state, pos).offset(WIDE / 2, 0, WIDE / 2);
        level.playSound(null, middle.getX(), middle.getY() + 1.5, middle.getZ(), McSlimeSounds.LABYRINTH_SWITCH_PRESS.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        String route = RisingRoutes.pressed(level, middle);
        if (route != null) McSlimeMod.LOGGER.info("[FloorButton] {} pressed: {} unlocked", middle.toShortString(), route);
        else McSlimeMod.LOGGER.info("[FloorButton] {} pressed: {} copper gates, {} round doors", middle.toShortString(),
                LabyrinthCopperGateBlock.openNear(level, middle), LabyrinthRoundDoorBlock.openNear(level, middle));
        return true;
    }

    private void set(ServerLevel level, BlockState state, BlockPos pos, Press press) {
        for (BlockPos p : standing(level, state, pos)) level.setBlock(p, level.getBlockState(p).setValue(PRESS, press), Block.UPDATE_ALL);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PRESS) == Press.HALF) set(level, state, pos, Press.DOWN);
    }

    // --- by hand: the whole button or nothing, away from the player or the wall, its front to the player

    private Map<BlockPos, BlockState> planned(BlockPlaceContext ctx) {
        Direction look = ctx.getHorizontalDirection(), face = ctx.getClickedFace(), into = face.getAxis().isVertical() ? look : face;
        BlockPos a = ctx.getClickedPos().relative(into.getClockWise(), -1);
        return cells(BlockPos.min(a, a.relative(into.getClockWise(), WIDE - 1).relative(into, WIDE - 1)), look.getOpposite(), ctx.getItemInHand().getItem() instanceof RuneItem);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, planned(context));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(originOf(state, pos), state.getValue(FACING), state.getValue(RUNE)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        HandPlacement.breakRest(level, pos, standing(level, state, pos));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Places the button with the sign. */
    public static final class RuneItem extends BlockItem {
        public RuneItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        /** The block's own item stays the plain button. */
        @Override
        public void registerBlocks(Map<Block, Item> map, Item item) {}
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return state.getValue(RUNE) ? new ItemStack(McSlimeItems.LABYRINTH_FLOOR_BUTTON_RUNE_ITEM.get()) : super.getCloneItemStack(level, pos, state, includeData);
    }
}
