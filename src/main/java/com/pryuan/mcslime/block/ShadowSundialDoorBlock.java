package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/**
 * Unmineable Shadow Sundial treasure vault door opened by feeding Shadow Plorts.
 */
public class ShadowSundialDoorBlock extends Block implements EntityBlock {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    /**
     * Which cell of the arched SR2 door picture this block shows (L6's Sky doors): 0 is the plain cube door (Dream
     * Land), 1..30 the cells of a 5 x 6 picture, row by row from the top ({@code row * 5 + column + 1}), the columns
     * running along +{@link #AXIS}. {@link Style#VAULT_SMALL} is a 4 x 4 picture: 1..16, {@code row * 4 + column + 1}.
     */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 30);
    /** The axis a picture door runs along. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /**
     * Which door picture a picture door shows (user: the Strand court's temple and gem doors get grille doors of their
     * own): {@link Style#SKY} the shared SR2 sky door, {@link Style#TEMPLE} brass and green glass, {@link Style#GEM}
     * brass lattice and amethyst. The plain cube door (part 0) ignores it.
     */
    public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);

    /** A door picture, named by the prefix of its layout data ({@code "<prefix>:<part>"}). */
    public enum Style implements StringRepresentable {
        SKY("sky", "sr2"), TEMPLE("temple", "temple"), GEM("gem", "gem"),
        /** The Shadow vaults' bronze door (SR2 labyDoorShadow_bronze), one picture over the 5 x 6 arch before the vault. */
        VAULT("vault", "vault"),
        /** The same bronze door at 70%, for Tower B: 4 x 4 cells, so parts 1..16 only, four to a row. */
        VAULT_SMALL("vault_small", "vault_small");

        private final String name;
        private final String prefix;

        Style(String name, String prefix) {
            this.name = name;
            this.prefix = prefix;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** The layout data prefix for this picture ("sr2", "temple", "gem", "vault", "vault_small"). */
        public String prefix() {
            return prefix;
        }

        /** The picture a layout data string names, or null if it names none (a plain cube door). */
        public static @Nullable Style ofData(@Nullable String data) {
            if (data == null) return null;
            int colon = data.indexOf(':');
            if (colon < 0) return null;
            String p = data.substring(0, colon);
            for (Style s : values()) if (s.prefix.equals(p)) return s;
            return null;
        }
    }

    /** The picture cell a layout data string names ({@code "<prefix>:<part>"}), 0 if it names no picture. */
    public static int partOfData(@Nullable String data) {
        return Style.ofData(data) == null ? 0 : Integer.parseInt(data.substring(data.indexOf(':') + 1));
    }
    private static final VoxelShape OPEN_FRAME = Block.box(0, 13, 0, 16, 16, 16);   // 打開後只剩上方拱楣

    public ShadowSundialDoorBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.DEEPSLATE_BRICKS)
                .noOcclusion()
                .lightLevel(s -> s.getValue(OPEN) ? 10 : 4));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(PART, 0).setValue(AXIS, Direction.Axis.X).setValue(STYLE, Style.SKY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, PART, AXIS, STYLE);
    }

    /** The 30 cells of a whole Shadow vault door, 5 wide and 6 high, whose bottom middle cell is {@code foot}. */
    private java.util.Map<BlockPos, BlockState> wholeDoor(BlockPos foot, Direction.Axis axis) {
        java.util.Map<BlockPos, BlockState> cells = new java.util.LinkedHashMap<>();
        for (int part = 1; part <= 30; part++) {
            cells.put(foot.relative(axis, (part - 1) % 5 - 2).above(5 - (part - 1) / 5),
                    defaultBlockState().setValue(PART, part).setValue(AXIS, axis).setValue(STYLE, Style.VAULT));
        }
        return cells;
    }

    /**
     * By hand a whole vault door goes down, across the player's view and up from the clicked cell, or nothing does. The
     * plain one-block door (part 0) is only the map's.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return HandPlacement.stateIfFits(ctx, wholeDoor(ctx.getClickedPos(), ctx.getHorizontalDirection().getClockWise().getAxis()));
    }

    /**
     * The rest of the door, its cells joined as the map joins them: one door id and count. The id is this door's alone,
     * as opening an id is remembered for good and would open every other door that has it. A copied door keeps its own.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide() || state.getValue(PART) != 28 || !(level.getBlockEntity(pos) instanceof ShadowSundialDoorBlockEntity clicked)) return;
        String id = stack.has(DataComponents.BLOCK_ENTITY_DATA) ? clicked.getDoorId()
                : "sundial:placed_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ() + "_" + level.getGameTime();
        java.util.Map<BlockPos, BlockState> cells = wholeDoor(pos, state.getValue(AXIS));
        HandPlacement.placeRest(level, pos, cells);
        for (BlockPos p : cells.keySet()) {
            if (level.getBlockEntity(p) instanceof ShadowSundialDoorBlockEntity cell) cell.configure(id, clicked.getRequiredCount());
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (state.getValue(OPEN)) return state.getValue(PART) > 0 ? pillarShape(state) : OPEN_FRAME;   // an opened picture door is gone, its side pillars stay
        return closedShape(state);
    }

    /**
     * The temple and gem doors' outer columns carry a 3 px pilaster as deep as the wall (user 2026-12-19 「側面還是要補
     * 柱子」, 「門掉了後還要保留」; 3 px, not 8: 「裡面有點窄」): it stays when the door opens. Model x 0-3 (cells 1, 6, ...) or 13-16 (5, 10, ...);
     * a door along z turns it to z (its blockstate's y 90).
     */
    private static final VoxelShape[] PILLARS = {Block.box(0, 0, 0, 3, 16, 16), Block.box(13, 0, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 16, 3), Block.box(0, 0, 13, 16, 16, 16)};

    private static VoxelShape pillarShape(BlockState state) {
        Style style = state.getValue(STYLE);
        int part = state.getValue(PART), col = (part - 1) % 5;
        if ((style != Style.TEMPLE && style != Style.GEM) || part == 0 || (col != 0 && col != 4)) return Shapes.empty();
        return PILLARS[(state.getValue(AXIS) == Direction.Axis.X ? 0 : 2) + (col == 0 ? 0 : 1)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? pillarShape(state) : closedShape(state);
    }

    /**
     * The vault door is round-topped (user: 「上角改透明」, nothing of it in its corners): its cells at the
     * top follow the outline, pixel row by pixel row, so neither the outline nor the player's step catches on the clear
     * corners. The outline is that of build_shadow_door_big.py's window: a circle of radius 34 px about (40, 40) over the
     * 80 x 96 px picture, 16 px a cell, the square below it.
     */
    private static final VoxelShape[][] VAULT_SHAPES = roundTopped(5, 6, 40, 34);
    /**
     * The small vault door's, 64 x 64 px: a half circle of radius 32 px about (32, 32), the square below it. Its two top
     * corners (parts 1 and 4) draw nothing; an arch's corner stone may stand there instead.
     */
    private static final VoxelShape[][] VAULT_SMALL_SHAPES = roundTopped(4, 4, 32, 32);

    /** The cells of a round-topped door picture along x and along z, by part: a circle of {@code radius} px about (middle, middle), square below. */
    private static VoxelShape[][] roundTopped(int columns, int rows, int middle, int radius) {
        VoxelShape[][] shapes = new VoxelShape[2][columns * rows + 1];
        for (int part = 1; part <= columns * rows; part++) {
            int col = (part - 1) % columns, row = (part - 1) / columns;
            VoxelShape alongX = Shapes.empty(), alongZ = Shapes.empty();
            for (int py = 0; py < 16; py++) {
                int x0 = -1;
                for (int px = 0; px <= 16; px++) {
                    double fx = col * 16 + px + 0.5, fy = row * 16 + py + 0.5;
                    boolean in = px < 16 && (fy >= middle || Math.hypot(fx - middle, fy - middle) <= radius);
                    if (in && x0 < 0) x0 = px;
                    if (!in && x0 >= 0) {
                        alongX = Shapes.or(alongX, Block.box(x0, 15 - py, 0, px, 16 - py, 16));
                        alongZ = Shapes.or(alongZ, Block.box(0, 15 - py, x0, 16, 16 - py, px));
                        x0 = -1;
                    }
                }
            }
            shapes[0][part] = alongX.optimize();
            shapes[1][part] = alongZ.optimize();
        }
        return shapes;
    }

    /** What a shut door's cell fills. A part its picture does not have is a plain block, like the plain door's. */
    static VoxelShape closedShape(Style style, int part, Direction.Axis axis) {
        VoxelShape[][] shapes = style == Style.VAULT ? VAULT_SHAPES : style == Style.VAULT_SMALL ? VAULT_SMALL_SHAPES : null;
        if (shapes == null || part == 0 || part >= shapes[0].length) return Shapes.block();
        return shapes[axis == Direction.Axis.X ? 0 : 1][part];
    }

    private static VoxelShape closedShape(BlockState state) {
        return closedShape(state.getValue(STYLE), state.getValue(PART), state.getValue(AXIS));
    }

    /** A picture door is thinner than its cells: counted as solid blocks they would blacken the doorway's sides and top, which show round it. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PART) > 0 ? 1.0F : super.getShadeBrightness(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShadowSundialDoorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.SHADOW_SUNDIAL_DOOR.get()
                ? (l, p, s, be) -> ShadowSundialDoorBlockEntity.serverTick(l, p, s, (ShadowSundialDoorBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!(sl.getBlockEntity(pos) instanceof ShadowSundialDoorBlockEntity be)) return InteractionResult.PASS;
        if (state.getValue(OPEN)) return InteractionResult.SUCCESS;

        if (stack.is(McSlimeItems.SHADOW_PLORT.get())) {
            int need = be.getRequiredCount() - be.getDepositedCount();
            int take = Math.min(need, stack.getCount());
            if (take > 0) {
                if (!player.isCreative()) stack.shrink(take);
                be.depositShadowPlorts(sl, take);
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer()) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.sundial_progress",
                    be.getDepositedCount(), be.getRequiredCount()));
        }
        return InteractionResult.SUCCESS;
    }
}
