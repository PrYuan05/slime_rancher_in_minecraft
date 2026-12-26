package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * SR2 Silo, built like the SR2 one (user 2026-12-10: "SR2 tower + side panels"): a 2-block navy domed tank on a white base
 * with legs. LOWER hosts the block entity and draws the whole silo (models silo_p1..p4.json, made by
 * docs/art_spec_v7/facilities/build_ranch_machines.py); UPPER is only a collision/click box. Each port is a white panel on a side of the tank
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
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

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
        super(props.strength(2.5F).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(PORTS, 1).setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PORTS, FACING, HALF);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        if (pos.getY() >= ctx.getLevel().getMaxY() || !ctx.getLevel().getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    /** Places a whole silo (both halves) without a player, e.g. tests and capture scenes. */
    public static void placeWhole(Level level, BlockPos pos, Direction facing, int ports) {
        BlockState lo = com.pryuan.mcslime.registry.McSlimeBlocks.SILO.get().defaultBlockState().setValue(FACING, facing).setValue(PORTS, ports);
        level.setBlock(pos, lo, 3);
        level.setBlock(pos.above(), lo.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    /** The lower block (block entity host) of the silo this half belongs to. */
    public static BlockPos lowerPos(BlockState state, BlockPos pos) {
        return state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    /** The silo's block entity, looked up from either half (the Vacpack and clicks on the upper half use it). */
    public static @Nullable SiloBlockEntity entityAt(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof SiloBlock)) return null;
        return level.getBlockEntity(lowerPos(st, pos)) instanceof SiloBlockEntity be ? be : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (dir == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)
                && !(neighbor.is(this) && neighbor.getValue(HALF) != half)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level.isClientSide()) return;
        BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        if (level.getBlockState(other).is(this)) level.setBlock(other, Blocks.AIR.defaultBlockState(), 35);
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

    private static int quarter(Direction d) {
        return switch (d) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int h = state.getValue(HALF) == DoubleBlockHalf.LOWER ? 0 : 1, f = quarter(state.getValue(FACING)), n = state.getValue(PORTS);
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

    /** Which part of the silo a click or a look hits. On top of the dome the port is the one the eye is nearest to. */
    public static Spot spot(BlockState state, BlockPos pos, BlockHitResult hit, Vec3 eye) {
        Vec3 axis = Vec3.atBottomCenterOf(lowerPos(state, pos)), at = hit.getLocation().subtract(axis);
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
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        Spot spot = spot(state, pos, hit, player.getEyePosition());
        if (stack.getItem() instanceof VacpackItem) {   // it presses what chooses; pointed at anything else it sucks
            if (!spot.chooses()) return InteractionResult.PASS;
            if (!level.isClientSide() && entityAt(level, pos) instanceof SiloBlockEntity be) choose(level, player, be, spot);
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel sl) || !(entityAt(level, pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        BlockPos low = be.getBlockPos();
        if (player.isShiftKeyDown() && answersSneaking(stack)) {
            int ports = state.getValue(PORTS);
            if (ports >= SiloBlockEntity.MAX_PORTS) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.silo.max_ports"));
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

    /** Both halves get the new port count (the tank grows; the upper half's box follows it). */
    private void setPorts(Level level, BlockPos low, int ports) {
        BlockState lo = level.getBlockState(low), up = level.getBlockState(low.above());
        level.setBlock(low, lo.setValue(PORTS, ports), 3);
        if (up.is(this)) level.setBlock(low.above(), up.setValue(PORTS, ports), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(entityAt(level, pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        Spot spot = spot(state, pos, hit, player.getEyePosition());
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

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && entityAt(level, pos) instanceof SiloBlockEntity be) be.dropAll(sl);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The green eyes of every port's little body (north panel: px (9.76, 7.24, -2.16) and (6.24, 7.24, -2.16)) and the antenna light sparkle now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        int f = quarter(state.getValue(FACING)), ports = state.getValue(PORTS);
        for (int k = 0; k < ports; k++) {
            if (random.nextFloat() < 0.65F) continue;
            double eye = random.nextBoolean() ? 9.76 : 6.24;
            double[] e = turn(new double[]{eye, 0, -2.8, eye, 0, -2.8}, f + k);
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(),
                    pos.getX() + e[0] / 16.0, pos.getY() + 7.3 / 16.0, pos.getZ() + e[2] / 16.0, 0, 0.004, 0);
        }
        if (random.nextFloat() < 0.35F) {
            double[] a = turn(new double[]{11.25, 0, 11.25, 11.25, 0, 11.25}, f);
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(),
                    pos.getX() + a[0] / 16.0, pos.getY() + (wallTop(ports) + 9.2) / 16.0, pos.getZ() + a[2] / 16.0, 0, 0.004, 0);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SiloBlockEntity(pos, state) : null;
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.SILO.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof SiloBlockEntity s) s.serverTick((ServerLevel) lvl); };
    }
}
