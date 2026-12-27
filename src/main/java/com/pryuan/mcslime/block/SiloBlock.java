package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * SR2 Silo, built like the SR2 one (user 2026-12-10: "SR2 tower + side panels"; 2026-12-26: as large as SR2's). A full-size one takes up the cells of
 * {@link SiloCells}: this block is its middle column, with the block entity in the lowest row, the core; {@link SiloPartBlock} is all the rest.
 * In worlds from before that it is a small one of two blocks, LOWER with the block entity and UPPER. A small one works as it always has and grows by
 * itself once there is room for it ({@link #tend}). Whichever cell is broken, the whole silo goes and leaves one silo and what was stored.
 * The small one (models silo_p1..p4.json, made by docs/art_spec_v7/facilities/build_ranch_machines.py) is a navy domed tank on a white base
 * with legs; UPPER is only a collision/click box. Each port is a white panel on a side of the tank
 * (port 0 faces FACING, then clockwise) whose dark screen shows its 3 slots. The one in the middle, in the green frame, is the one in use
 * (user 2026-12-26): the button under the screen brings the next one there, a click on the cell above or below that one, and neither takes
 * anything out. An empty hand on the tank or the Vacpack takes only from the slot in the frame of the port one stands before; on a side without
 * a port from that of the port where one has chosen last. An item in the hand goes into the cell it is clicked on or, anywhere else, into any slot.
 * Sneak + empty hand: the next slot. Sneak + right-click holding an Emerald buys the next port from the ranch pouch (up to 4 ports, 3 slots
 * each); every port also makes the tank taller.
 */
public class SiloBlock extends Block implements EntityBlock, SneakClickBlock {
    public static final IntegerProperty PORTS = IntegerProperty.create("ports", 1, SiloBlockEntity.MAX_PORTS);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /** The two halves of a small silo, and the rows of a full-size one's middle column from the core up. */
    public enum Cell implements StringRepresentable {
        LOWER(0), UPPER(1), ROW_0(0), ROW_1(1), ROW_2(2), ROW_3(3), ROW_4(4), ROW_5(5), ROW_6(6), ROW_7(7);

        final int row;

        Cell(int row) {
            this.row = row;
        }

        static Cell row(int row) {
            return values()[ROW_0.ordinal() + row];
        }

        boolean small() {
            return this == LOWER || this == UPPER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Which cell this block is. Saved worlds know it as "half", with lower and upper for the small silos. */
    public static final EnumProperty<Cell> CELL = EnumProperty.create("half", Cell.class);

    /** For a silo's own cells: told to the players, but no other cell hears of it and nothing drops, until all are in place ({@link #settle}). */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Port panel on the north side in model px (x0, y0, z0, x1, y1, z1); other ports are this turned clockwise. The model's front stands half a px out. */
    public static final double[] PANEL = {4, 0, 0, 12, 20, 3.2};
    /** The screen's rows (bottom y in model px, 2 px tall, 1 px between them) from the top; a cell spans x 5..11. */
    public static final int[] BUTTON_Y = {15, 12, 9};

    /** Model px where the tank's straight wall ends and its dome begins: every port more makes the tank 2.25 px taller. */
    private static double wallTop(int ports) {
        return 15.4 + 2.25 * (ports - 1);
    }

    private static final VoxelShape[][][] SHAPES = new VoxelShape[2][4][SiloBlockEntity.MAX_PORTS + 1];

    public SiloBlock(BlockBehaviour.Properties props) {
        super(built(props).randomTicks());
        registerDefaultState(defaultBlockState().setValue(PORTS, 1).setValue(FACING, Direction.NORTH).setValue(CELL, Cell.LOWER));
    }

    /**
     * What both blocks of a silo have in common. They count as solid whatever little of the silo a cell holds, or a bucket of water would wash it away.
     * Redstone does not go through it, though the cells inside the tank are full: it did not go through the small one either.
     */
    static BlockBehaviour.Properties built(BlockBehaviour.Properties props) {
        return props.strength(2.5F).sound(SoundType.METAL).noOcclusion().forceSolidOn().pushReaction(PushReaction.IMMOVEABLE).isRedstoneConductor((state, level, pos) -> false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PORTS, FACING, CELL);
    }

    /** The cell that is clicked becomes the front port, so the silo stands behind it as the player sees it; {@link SiloPartBlock#setPlacedBy} puts up the rest. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos port = BlockPos.ZERO.relative(facing, SiloCells.REACH);
        Component wrong = inTheWay(ctx.getLevel(), ctx.getClickedPos().subtract(port), facing, 1, false);
        if (wrong == null) return McSlimeBlocks.SILO_PART.get().at(port);
        if (ctx.getLevel() instanceof ServerLevel && ctx.getPlayer() != null) ctx.getPlayer().sendOverlayMessage(Component.translatable("message.mcslime.silo.no_room", wrong));
        return null;
    }

    /** Puts up a small silo of two blocks, as they stand in older worlds. With room around it, it soon grows ({@link #tend}). */
    public static void placeWhole(Level level, BlockPos pos, Direction facing, int ports) {
        BlockState lo = McSlimeBlocks.SILO.get().defaultBlockState().setValue(FACING, facing).setValue(PORTS, ports);
        level.setBlock(pos, lo, 3);
        level.setBlock(pos.above(), lo.setValue(CELL, Cell.UPPER), 3);
    }

    /** Puts up a full-size silo round its core, or what is missing of it. It does not look whether there is room ({@link #inTheWay}). */
    public static void placeBig(Level level, BlockPos core, Direction facing, int ports) {
        List<BlockPos> put = new ArrayList<>();
        for (BlockPos cell : SiloCells.of(ports, facing)) {
            BlockPos p = core.offset(cell);
            BlockState state = SiloCells.state(cell, facing, ports);
            if (level.getBlockState(p) != state && level.setBlock(p, state, QUIET)) put.add(p);
        }
        settle(level, put);
    }

    /** Hoppers, pipes and the blocks around hear that these cells have changed, once all of them have. */
    private static void settle(Level level, List<BlockPos> cells) {
        for (BlockPos p : cells) {
            level.invalidateCapabilities(p);
            level.updateNeighborsAt(p, McSlimeBlocks.SILO.get());
            level.getBlockState(p).updateNeighbourShapes(level, p, Block.UPDATE_ALL);
        }
    }

    /** Which cell of a silo a block is, counted from the core: by its state alone. Null for any other block. */
    private static @Nullable BlockPos cellOf(BlockState state) {
        if (state.getBlock() instanceof SiloPartBlock) return SiloPartBlock.cell(state);
        return state.getBlock() instanceof SiloBlock ? new BlockPos(0, state.getValue(CELL).row, 0) : null;
    }

    /** Whether the silo with this core has this block as one of its cells. */
    private static boolean holds(BlockState core, BlockState state) {
        if (!(core.getBlock() instanceof SiloBlock) || cellOf(state) == null) return false;
        if (core.getValue(CELL) == Cell.LOWER) return state.getBlock() instanceof SiloBlock && state.getValue(CELL).small();
        return core.getValue(CELL) == Cell.ROW_0 && !(state.getBlock() instanceof SiloBlock && state.getValue(CELL).small())
                && SiloCells.has(core.getValue(PORTS), core.getValue(FACING), cellOf(state));
    }

    /** The core of the silo that has a cell here, small or full-size; null where there is none. */
    public static @Nullable BlockPos coreOf(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockPos cell = cellOf(state);
        if (cell == null) return null;
        BlockPos core = pos.subtract(cell);
        return holds(level.getBlockState(core), state) ? core : null;
    }

    /** The cells of the silo with this core, small or full-size, counted from it. */
    private static List<BlockPos> cells(BlockState core) {
        return big(core) ? SiloCells.of(core.getValue(PORTS), core.getValue(FACING)) : List.of(BlockPos.ZERO, BlockPos.ZERO.above());
    }

    /** Where all the cells of the silo with this core are, the core first. */
    public static List<BlockPos> cells(BlockGetter level, BlockPos core) {
        return cells(level.getBlockState(core)).stream().map(core::offset).toList();
    }

    /** The silo's block entity, looked up from any of its cells (clicks, hoppers, the Vacpack). */
    public static @Nullable SiloBlockEntity entityAt(BlockGetter level, BlockPos pos) {
        BlockPos core = coreOf(level, pos);
        return core != null && level.getBlockEntity(core) instanceof SiloBlockEntity be ? be : null;
    }

    /** Whether this is the core of a full-size silo. */
    public static boolean big(BlockState core) {
        return core.getBlock() instanceof SiloBlock && core.getValue(CELL) == Cell.ROW_0;
    }

    /** Whoever could be shut in or knocked off by a silo that comes to stand where they are. */
    static boolean minds(Entity e) {
        return !e.isSpectator() && !(e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile || e instanceof Display);
    }

    /**
     * What keeps a full-size silo with this many ports from standing here: the name of a block or of somebody in one of its cells, or null when there is room.
     * A silo that grows {@code byItself} needs air; for one that a player puts up, what a block may be put on, such as short grass, is no hindrance, but water is.
     */
    static @Nullable Component inTheWay(Level level, BlockPos core, Direction facing, int ports, boolean byItself) {
        List<BlockPos> cells = SiloCells.of(ports, facing);
        int top = 0;
        for (BlockPos cell : cells) top = Math.max(top, cell.getY());
        if (core.getY() < level.getMinY() || core.getY() + top > level.getMaxY()) return Component.translatable("message.mcslime.silo.world_end");
        if (!level.hasChunksAt(core.offset(-SiloCells.REACH, 0, -SiloCells.REACH), core.offset(SiloCells.REACH, 0, SiloCells.REACH))) return Component.translatable("message.mcslime.silo.not_loaded");
        BlockState own = level.getBlockState(core);
        List<AABB> fresh = new ArrayList<>();
        for (BlockPos cell : cells) {
            BlockPos p = core.offset(cell);
            BlockState there = level.getBlockState(p);
            if (cell.equals(cellOf(there)) && holds(own, there)) continue;
            if (!(byItself ? there.isAir() : there.canBeReplaced() && there.getFluidState().isEmpty())) return there.getBlock().getName();
            for (AABB box : SiloCells.shape(ports, cell).toAabbs()) fresh.add(box.move(p));
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(core).inflate(SiloCells.REACH, 0, SiloCells.REACH).expandTowards(0, top, 0), SiloBlock::minds)) {
            for (AABB box : fresh) if (box.intersects(e.getBoundingBox())) return e.getDisplayName();
        }
        return null;
    }

    /**
     * Looks after a silo every other second. A small one becomes full-size as soon as every cell for that is free, and until then works as it always has:
     * it breaks nothing and shuts nobody in. A full-size one gets back what it has lost without having been broken; where something else has come to
     * stand in its cells it is a small one again.
     */
    public static void tend(ServerLevel level, BlockPos core) {
        BlockState state = level.getBlockState(core);
        if (!(state.getBlock() instanceof SiloBlock) || state.getValue(CELL).row != 0
                || !level.hasChunksAt(core.offset(-SiloCells.REACH, 0, -SiloCells.REACH), core.offset(SiloCells.REACH, 0, SiloCells.REACH))) return;
        Direction facing = state.getValue(FACING);
        int ports = state.getValue(PORTS);
        if (!big(state)) {
            if (inTheWay(level, core, facing, ports, true) == null) placeBig(level, core, facing, ports);
            else if (level.getBlockState(core.above()).isAir()) level.setBlock(core.above(), state.setValue(CELL, Cell.UPPER), 3);
            return;
        }
        boolean lost = false, taken = false;
        for (BlockPos cell : SiloCells.of(ports, facing)) {
            BlockState there = level.getBlockState(core.offset(cell));
            if (there == SiloCells.state(cell, facing, ports)) continue;
            if (there.isAir() || cell.equals(cellOf(there))) lost = true;
            else taken = true;
        }
        if (taken) shrink(level, core, state);
        else if (lost) placeBig(level, core, facing, ports);
    }

    private static void shrink(ServerLevel level, BlockPos core, BlockState state) {
        List<BlockPos> changed = new ArrayList<>();
        for (BlockPos cell : SiloCells.of(state.getValue(PORTS), state.getValue(FACING))) {
            BlockPos p = core.offset(cell);
            BlockState there = level.getBlockState(p);
            boolean column = cell.getX() == 0 && cell.getZ() == 0, own = cell.equals(cellOf(there));
            BlockState now = column && cell.getY() < 2 ? state.setValue(CELL, cell.getY() == 0 ? Cell.LOWER : Cell.UPPER) : Blocks.AIR.defaultBlockState();
            if ((own || there.isAir()) && level.setBlock(p, now, QUIET)) changed.add(p);
        }
        settle(level, changed);
    }

    /**
     * A cell is gone, whoever took it away: so goes all the rest. The rest leaves nothing behind but what was stored, for the first cell has already given its
     * one silo, or none, as the player's game mode and the rules have it.
     */
    static void removed(ServerLevel level, BlockPos pos, BlockState was) {
        BlockPos core = pos.subtract(cellOf(was));
        BlockState state = core.equals(pos) ? was : level.getBlockState(core);
        if (!holds(state, was)) return;
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos cell : cells(state)) {
            BlockPos p = core.offset(cell);
            BlockState there = level.getBlockState(p);
            if (cell.equals(cellOf(there)) && holds(state, there) && level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET)) gone.add(p);
        }
        settle(level, gone);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        removed(level, pos, state);
    }

    /** A cell without its core goes a moment later: while a silo is being put up or taken down the others may not be there yet. */
    static void checkSoon(LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Block block) {
        if (coreOf(level, pos) == null) ticks.scheduleTick(pos, block, 1);
    }

    /** Takes away a cell whose core is gone, as when only a part of the silo was saved, or a command took the core. */
    static void clearLeftover(ServerLevel level, BlockPos pos) {
        BlockPos cell = cellOf(level.getBlockState(pos));
        if (cell != null && level.isLoaded(pos.subtract(cell)) && coreOf(level, pos) == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        checkSoon(level, ticks, pos, this);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        clearLeftover(level, pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        clearLeftover(level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    /** Turns a north-side model box (x0, y0, z0, x1, y1, z1 in px) clockwise k times about the block centre. */
    private static double[] turn(double[] b, int k) {
        double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
        for (int i = 0; i < k; i++) {
            double nx0 = 16 - z1, nz0 = x0, nx1 = 16 - z0, nz1 = x1;
            x0 = nx0; z0 = nz0; x1 = nx1; z1 = nz1;
        }
        return new double[]{x0, b[1], z0, x1, b[4], z1};
    }

    static int quarter(Direction d) {
        return switch (d) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(CELL).small()) return SiloCells.shape(state.getValue(PORTS), cellOf(state));
        int h = state.getValue(CELL).row, f = quarter(state.getValue(FACING)), n = state.getValue(PORTS);
        VoxelShape shape = SHAPES[h][f][n];
        if (shape != null) return shape;
        double top = wallTop(n) - 16.0;   // the dome: three rings leaning in more and more, a cap on them
        shape = h == 0 ? RanchShapes.round(7.5, 0, 16)
                : Shapes.or(RanchShapes.round(7.3, 0, top + 1), RanchShapes.round(6.7, top + 1, top + 3.2), RanchShapes.round(4.8, top + 3.2, top + 5.6),
                        Block.box(5.5, top + 5.6, 5.5, 10.5, top + 7.8, 10.5));
        for (int k = 0; k < n; k++) {
            double[] b = turn(PANEL, f + k);
            double y0 = Math.max(0, b[1] - 16 * h), y1 = Math.min(16, b[4] - 16 * h);
            if (y1 > y0) shape = Shapes.or(shape, Block.box(b[0], y0, b[2], b[3], y1, b[5]));
        }
        return SHAPES[h][f][n] = shape;
    }

    /** What somebody points at: a port's screen with the slot before the chosen one, the chosen one and the next, the button under it, or anything else. */
    public enum Part { BEFORE, CHOSEN, NEXT, BUTTON, TANK }

    /** A part of the silo and the port it belongs to, or that is on this side: -1 where there is none. */
    public record Spot(int port, Part part) {
        /** Clicking here chooses another slot. */
        public boolean chooses() {
            return part == Part.BEFORE || part == Part.NEXT || part == Part.BUTTON;
        }
    }

    private static final Part[] ROWS = {Part.BEFORE, Part.CHOSEN, Part.NEXT};

    /** Which part of the silo with a cell there a click or a look hits. */
    public static Spot spotAt(BlockGetter level, BlockHitResult hit, Vec3 eye) {
        BlockPos pos = hit.getBlockPos(), core = coreOf(level, pos);
        if (core == null) return new Spot(-1, Part.TANK);
        BlockState state = level.getBlockState(core);
        if (!big(state)) return spot(level.getBlockState(pos), pos, hit, eye);
        Vec3 axis = Vec3.atBottomCenterOf(core);
        return SiloCells.spot(state.getValue(FACING), state.getValue(PORTS), pos.subtract(core), hit.getLocation().subtract(axis), hit.getDirection(), eye.subtract(axis));
    }

    /** Which part of a small silo a click or a look hits. On top of the dome the port is the one the eye is nearest to. */
    public static Spot spot(BlockState state, BlockPos pos, BlockHitResult hit, Vec3 eye) {
        Vec3 axis = Vec3.atBottomCenterOf(pos.below(state.getValue(CELL).row)), at = hit.getLocation().subtract(axis);
        boolean top = hit.getDirection().getAxis() == Direction.Axis.Y;
        Direction side = top ? Direction.getApproximateNearest(eye.x - axis.x, 0, eye.z - axis.z) : hit.getDirection();
        int port = Math.floorMod(quarter(side) - quarter(state.getValue(FACING)), 4);
        if (port >= state.getValue(PORTS)) return new Spot(-1, Part.TANK);
        double out = at.x * side.getStepX() + at.z * side.getStepZ(), across = at.x * side.getStepZ() - at.z * side.getStepX(), y = at.y * 16;
        if (top || out < 0.47 || Math.abs(across) > 0.25) return new Spot(port, Part.TANK);   // not on the panel's front
        for (int row = 0; row < ROWS.length; row++) if (y >= BUTTON_Y[row] - 0.5 && y < BUTTON_Y[row] + 2.5) return new Spot(port, ROWS[row]);
        return new Spot(port, y < BUTTON_Y[2] ? Part.BUTTON : Part.TANK);
    }

    /** Moves another slot of the port into its green frame. */
    private static void choose(Level level, Player player, SiloBlockEntity be, Spot spot) {
        int port = spot.port() < 0 ? be.lastPort() : spot.port();
        be.select(be.slotInRow(port, spot.part() == Part.BEFORE ? 0 : 2));
        level.playSound(null, be.getBlockPos(), McSlimeSounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
        report(player, be, port);
    }

    /** Tells what the port's green frame holds. */
    private static void report(Player player, SiloBlockEntity be, int port) {
        int slot = be.chosenSlot(port);
        player.sendOverlayMessage(be.countAt(slot) > 0
                ? Component.translatable("message.mcslime.silo.slot", port + 1, new ItemStack(be.itemAt(slot)).getHoverName(), be.countAt(slot), SiloBlockEntity.SLOT_CAPACITY)
                : Component.translatable("message.mcslime.silo.slot_empty", port + 1));
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return stack.is(Items.EMERALD);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        return use(stack, level, player, hit);
    }

    /** A click with something in the hand on any cell of a silo. */
    static InteractionResult use(ItemStack stack, Level level, Player player, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        BlockPos pos = hit.getBlockPos();
        Spot spot = spotAt(level, hit, player.getEyePosition());
        if (stack.getItem() instanceof VacpackItem) {   // it presses what chooses; pointed at anything else it sucks
            if (!spot.chooses()) return InteractionResult.PASS;
            if (!level.isClientSide() && entityAt(level, pos) instanceof SiloBlockEntity be) choose(level, player, be, spot);
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel sl) || !(entityAt(level, pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        BlockPos low = be.getBlockPos();
        if (player.isShiftKeyDown() && stack.is(Items.EMERALD)) {
            int ports = be.ports();
            if (ports >= SiloBlockEntity.MAX_PORTS) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.silo.max_ports"));
                return InteractionResult.SUCCESS;
            }
            BlockState core = be.getBlockState();
            Component wrong = big(core) ? inTheWay(level, low, core.getValue(FACING), ports + 1, false) : null;
            if (wrong != null) {   // before anything is paid
                player.sendOverlayMessage(Component.translatable("message.mcslime.silo.no_room_port", wrong));
                return InteractionResult.SUCCESS;
            }
            int cost = SiloBlockEntity.PORT_COST[ports + 1];
            if (!player.getAbilities().instabuild) {
                EmeraldPouchModel pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
                if (pouch.getBalance() < cost) {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.corral.no_money", cost));
                    return InteractionResult.SUCCESS;
                }
                pouch.withdraw(cost);
                player.syncData(McSlimeAttachments.EMERALD_POUCH);
            }
            setPorts(level, low, ports + 1);
            sl.playSound(null, low, McSlimeSounds.UI_UPGRADE_CHIME.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.port_added", ports + 1, SiloBlockEntity.MAX_PORTS));
            return InteractionResult.SUCCESS;
        }
        int row = List.of(ROWS).indexOf(spot.part());   // a cell of a screen takes the item if it can, else any slot does; what is chosen stays chosen
        int n = row >= 0 ? be.insertInto(be.slotInRow(spot.port(), row), stack) : 0;
        if (n == 0) n = be.insert(stack);
        if (n > 0) {
            if (!player.getAbilities().instabuild) stack.shrink(n);
            sl.playSound(null, low, McSlimeSounds.SILO_DEPOSIT.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.stored", n, be.totalStored()));
        } else {
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.full"));
        }
        return InteractionResult.SUCCESS;
    }

    /** A full-size silo gets its new port and a taller tank; both halves of a small one get the new port count. */
    private static void setPorts(Level level, BlockPos core, int ports) {
        BlockState lo = level.getBlockState(core), up = level.getBlockState(core.above());
        if (big(lo)) {
            placeBig(level, core, lo.getValue(FACING), ports);
            return;
        }
        level.setBlock(core, lo.setValue(PORTS, ports), 3);
        if (up.getBlock() instanceof SiloBlock) level.setBlock(core.above(), up.setValue(PORTS, ports), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return useEmptyHand(level, player, hit);
    }

    /** A click with an empty hand on any cell of a silo. */
    static InteractionResult useEmptyHand(Level level, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(entityAt(level, hit.getBlockPos()) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        Spot spot = spotAt(level, hit, player.getEyePosition());
        if (spot.chooses() || player.isShiftKeyDown()) {   // choosing only chooses: nothing comes out
            choose(level, player, be, spot);
            return InteractionResult.SUCCESS;
        }
        int port = spot.port() < 0 ? be.lastPort() : spot.port();
        ItemStack out = spot.part() == Part.CHOSEN ? ItemStack.EMPTY : be.extract(be.chosenSlot(port), 64);
        if (!out.isEmpty()) {
            player.getInventory().add(out);
            if (!out.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), out);   // what the inventory has no room for
            level.playSound(null, be.getBlockPos(), McSlimeSounds.SILO_WITHDRAW.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        report(player, be, port);
        return InteractionResult.SUCCESS;
    }

    /** The green eyes of every port's little body (north panel: px (9.76, 7.24, -2.16) and (6.24, 7.24, -2.16)) and the antenna light sparkle now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (state.getValue(CELL).row != 0) return;
        boolean big = state.getValue(CELL) != Cell.LOWER;
        int f = quarter(state.getValue(FACING)), ports = state.getValue(PORTS);
        for (int k = 0; k < ports; k++) {
            if (random.nextFloat() < 0.65F) continue;
            double eye = 8 + (random.nextBoolean() ? 1 : -1) * (big ? 4.05 : 1.76), out = big ? -27.9 : -2.8;
            double[] e = turn(new double[]{eye, 0, out, eye, 0, out}, f + k);
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(),
                    pos.getX() + e[0] / 16.0, pos.getY() + (big ? 19.7 : 7.3) / 16.0, pos.getZ() + e[2] / 16.0, 0, 0.004, 0);
        }
        if (random.nextFloat() < 0.35F) {
            double[] a = turn(big ? new double[]{8, 0, -4.2, 8, 0, -4.2} : new double[]{11.25, 0, 11.25, 11.25, 0, 11.25}, f);
            double lamp = big ? 68.2 + new int[] {0, 28, 58, 58}[ports - 1] : wallTop(ports) + 9.2;   // just over the green lamp on the dome
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(),
                    pos.getX() + a[0] / 16.0, pos.getY() + lamp / 16.0, pos.getZ() + a[2] / 16.0, 0, 0.004, 0);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL).row == 0 ? new SiloBlockEntity(pos, state) : null;
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.SILO.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof SiloBlockEntity s) s.serverTick((ServerLevel) lvl); };
    }
}
