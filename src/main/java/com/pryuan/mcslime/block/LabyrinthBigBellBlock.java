package com.pryuan.mcslime.block;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SR2's great bell of a Labyrinth region (labySwitchBell) at 70 %. Whatever the Vacpack shoots at it rings it, and so does a bare hand. The
 * first time its sign lights up and its region counts as rung: the same progress as the small {@link HarmonizerBlock} of its colour, which
 * older worlds have. It never starts the Purification Battle.
 *
 * <p>This block is the middle of its lowest layer. The rest of its {@link #WIDE} x {@link #HIGH} x {@link #WIDE} cells are
 * {@link LabyrinthBigBellPartBlock}s. Whoever lays one writes all of {@link #cells}: the map's chunks do not call {@code onPlace}. Its
 * renderer draws it whole, with a seat on top that reaches out of its cells to the ceiling it hangs from.
 */
public class LabyrinthBigBellBlock extends Block implements EntityBlock {
    public static final int WIDE = 3, HIGH = 6;
    public static final EnumProperty<BellColor> COLOR = EnumProperty.create("color", BellColor.class);
    public static final BooleanProperty ACTIVE = HarmonizerBlock.ACTIVE;
    /** The golden one lies in its pool at first (RisingRoute.GOLDEN_BELL), and the water is round it then, not in a box about it. */
    public static final BooleanProperty WATERLOGGED = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
    /** The side its sign is on. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Ticks from the stroke to its second tone. */
    static final int SECOND_TONE = 10;
    private static final int LOOK_AGAIN = 40;

    /** The names are those of the progress flags, which older worlds hold; the light is SR2's, so gold is green and emerald yellow. */
    public enum BellColor implements StringRepresentable {
        GOLD(0x59FF4F), BLUE(0x498DFF), RED(0xFB7423), VIOLET(0x964FFF), EMERALD(0xFFD60A);

        public final int light;

        BellColor(int light) {
            this.light = light;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** What is solid, from the clapper up: from and to which height over this block's floor, and how far from the axis, in pixels. */
    private static final double[][] SOLID = {{9.4, 31, 9}, {31, 41, 16}, {41, 45, 19}, {45, 82, 24}, {82, 88, 22}, {88, 96, 18}};
    private static final VoxelShape[] SHAPES = shapes();

    public LabyrinthBigBellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COLOR, BellColor.GOLD).setValue(ACTIVE, false).setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR, ACTIVE, FACING, WATERLOGGED);
    }

    @Override
    protected net.minecraft.world.level.material.FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? net.minecraft.world.level.material.Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    // --- its cells

    /** All the cells of a bell that has not been rung, this block first. */
    public static Map<BlockPos, BlockState> cells(BlockPos main, BellColor color, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        out.put(main, McSlimeBlocks.LABYRINTH_BIG_BELL.get().defaultBlockState().setValue(COLOR, color).setValue(FACING, facing));
        for (int y = 0; y < HIGH; y++) for (int z = 0; z < WIDE; z++) for (int x = 0; x < WIDE; x++) {
            BlockPos p = main.offset(x - 1, y, z - 1);
            if (!p.equals(main)) out.put(p, LabyrinthBigBellPartBlock.at(x, y, z));
        }
        return out;
    }

    /** The main block of the bell that {@code pos} is a cell of, or null. */
    public static @Nullable BlockPos mainAt(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockPos main = s.getBlock() instanceof LabyrinthBigBellPartBlock ? LabyrinthBigBellPartBlock.mainOf(s, pos) : pos;
        return level.getBlockState(main).getBlock() instanceof LabyrinthBigBellBlock ? main : null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // --- shape: round, in strips 2 pixels wide

    private static VoxelShape[] shapes() {
        VoxelShape[] out = new VoxelShape[WIDE * HIGH * WIDE];
        for (int y = 0; y < HIGH; y++) for (int z = 0; z < WIDE; z++) for (int x = 0; x < WIDE; x++) {
            VoxelShape s = Shapes.empty();
            for (double[] d : SOLID) {
                double y0 = Math.max(0, d[0] - 16 * y), y1 = Math.min(16, d[1] - 16 * y), r = d[2];
                if (y1 - y0 < 0.01) continue;
                for (int i = 0; i < 16; i += 2) {
                    double mid = 16 * x + i + 1 - 8 * WIDE;
                    if (Math.abs(mid) >= r) continue;
                    double half = Math.sqrt(r * r - mid * mid), z0 = Math.max(0, 8 * WIDE - half - 16 * z), z1 = Math.min(16, 8 * WIDE + half - 16 * z);
                    if (z1 - z0 > 0.25) s = Shapes.joinUnoptimized(s, Block.box(i, y0, z0, i + 2, y1, z1), BooleanOp.OR);
                }
            }
            out[index(x, y, z)] = s.optimize();
        }
        return out;
    }

    private static int index(int x, int y, int z) {
        return x + WIDE * (z + WIDE * y);
    }

    static VoxelShape shape(int x, int y, int z) {
        return SHAPES[index(x, y, z)];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(1, 0, 1);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    /** Whether something with these bounds touches the bell, or as good as touches it. */
    static boolean touches(BlockPos main, AABB box) {
        double x = main.getX() + 0.5, z = main.getZ() + 0.5;
        double dx = Math.max(0, Math.max(box.minX - x, x - box.maxX)), dz = Math.max(0, Math.max(box.minZ - z, z - box.maxZ)), off = Math.hypot(dx, dz);
        for (double[] d : SOLID) if (box.maxY > main.getY() + d[0] / 16 - 0.1 && box.minY < main.getY() + d[1] / 16 + 0.1 && off < d[2] / 16 + 0.15) return true;
        return false;
    }

    // --- ringing

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return use(level, pos, player);
    }

    static InteractionResult use(Level level, BlockPos main, Player player) {
        if (level instanceof ServerLevel sl) ring(sl, main, player.getLookAngle(), player instanceof ServerPlayer sp ? sp : null);
        return InteractionResult.SUCCESS;
    }

    /**
     * Rings the bell whose main block is at {@code main}, struck by something on its way {@code along}. False if there is none, or it was
     * struck only just now.
     */
    public static boolean ring(ServerLevel level, BlockPos main, Vec3 along, @Nullable ServerPlayer by) {
        if (level.getFluidState(main.above(HIGH)).is(FluidTags.WATER)) return false;   // it still lies in its pool (RisingRoute.GOLDEN_BELL)
        BlockState state = level.getBlockState(main);
        if (!(state.getBlock() instanceof LabyrinthBigBellBlock bell) || !(level.getBlockEntity(main) instanceof LabyrinthBigBellBlockEntity be) || !be.strike(level.getGameTime())) return false;
        String color = state.getValue(COLOR).getSerializedName();
        boolean first = !state.getValue(ACTIVE);
        if (first) level.setBlock(main, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
        level.blockEvent(main, bell, LabyrinthBigBellBlockEntity.EVENT_RING, Mth.floor(Math.toDegrees(Math.atan2(along.z, along.x)) * 256 / 360) & 255);
        double x = main.getX() + 0.5, y = main.getY() + 3.6, z = main.getZ() + 0.5;
        if (first) {
            level.playSound(null, x, y, z, McSlimeSounds.LABYRINTH_BELL_ACTIVATE.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
            level.sendParticles(ParticleTypes.END_ROD, x, y, z, 40, 1.2, 1.6, 1.2, 0.05);
        } else {
            level.playSound(null, x, y, z, McSlimeSounds.LABYRINTH_BELL_RING_PRIMARY.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
            level.scheduleTick(main.above(), McSlimeBlocks.LABYRINTH_BIG_BELL_PART.get(), SECOND_TONE);   // that cell plays the second tone
        }
        if (first || !LinkNodeManager.isUnlocked(level, PurificationBattleManager.harmonizerFlag(color))) {
            HarmonizerBlock.count(level, color, new ItemStack(McSlimeItems.bigBell(state.getValue(COLOR))).getHoverName(), by);
            LabyrinthBells.rung(level, color, main);
        }
        return true;
    }

    /** The second tone of a bell that had been rung before. */
    static void secondTone(ServerLevel level, BlockPos main) {
        level.playSound(null, main.getX() + 0.5, main.getY() + 3.6, main.getZ() + 0.5, McSlimeSounds.LABYRINTH_BELL_RING_SECONDARY.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
    }

    /** Once after it was rung, set down as rung, or loaded with its chunk: as {@link HarmonizerBlock#tick}. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE)) {
            if (!ConduitLines.refreshBell(level, pos)) level.scheduleTick(pos, this, LOOK_AGAIN);
        } else if (LabyrinthDimension.isLabyrinth(level)) recall(level, pos, ProgressionSavedData.get(level));
    }

    /** Lights a dark bell whose region had been rung before it was laid; {@link #tick} then comes for its conduits. */
    public static void recall(ServerLevel level, BlockPos main, ProgressionSavedData data) {
        BlockState state = level.getBlockState(main);
        if (state.getBlock() instanceof LabyrinthBigBellBlock && !state.getValue(ACTIVE) && data.isFlagUnlocked(PurificationBattleManager.harmonizerFlag(state.getValue(COLOR).getSerializedName())))
            level.setBlock(main, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (state.getValue(ACTIVE) && !(oldState.is(this) && oldState.getValue(ACTIVE))) level.scheduleTick(pos, this, 1);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthBigBellBlockEntity(pos, state);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int b0, int b1) {
        super.triggerEvent(state, level, pos, b0, b1);
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(b0, b1);
    }

    // --- put down whole or not at all, and gone whole

    /** The item has moved the spot to where this block goes ({@link ColorItem#updatePlacementContext}). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BellColor color = context.getItemInHand().getItem() instanceof ColorItem item ? item.color : BellColor.GOLD;
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos(), color, context.getHorizontalDirection().getOpposite()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(pos, state.getValue(COLOR), state.getValue(FACING)));
    }

    /** A cell that goes takes this block along ({@link LabyrinthBigBellPartBlock}), and this block all the others. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        cells(pos, state.getValue(COLOR), state.getValue(FACING)).forEach((p, cell) -> {
            if (!p.equals(pos) && level.getBlockState(p) == cell) level.removeBlock(p, false);
        });
        ConduitLines.refreshBell(level, pos);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeItems.bigBell(state.getValue(COLOR)));
    }

    /** The bell of one region. Used on a floor it stands over that spot, on a wall in front of it, under a ceiling it hangs from it. */
    public static final class ColorItem extends BlockItem {
        public final BellColor color;

        public ColorItem(Block block, BellColor color, Item.Properties properties) {
            super(block, properties);
            this.color = color;
        }

        /** One of the five stands for the block itself. */
        @Override
        public void registerBlocks(Map<Block, Item> map, Item item) {
            if (color == BellColor.GOLD) super.registerBlocks(map, item);
        }

        /** To where the main block goes; null, and nothing is placed, if that spot is taken. */
        @Override
        public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            if (face == Direction.UP) return context;
            BlockPos main = face == Direction.DOWN ? context.getClickedPos().below(HIGH - 1) : context.getClickedPos().relative(face);
            return context.getLevel().getBlockState(main).canBeReplaced(context) ? BlockPlaceContext.at(context, main, face) : null;
        }
    }
}
