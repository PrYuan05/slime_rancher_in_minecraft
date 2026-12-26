package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Silo, built like the SR2 one (user 2026-12-10: "SR2 tower + side panels"): a 2-block navy domed tank on a white base
 * with legs. LOWER hosts the block entity and draws the whole silo (models silo_p1..p4.json, made by
 * docs/art_spec_v7/facilities/build_ranch_machines.py); UPPER is only a collision/click box. Each port is a white panel on a side of the tank
 * (port 0 faces FACING, then clockwise) whose dark screen holds 3 slot buttons: clicking a button picks that slot
 * (holding an item puts it in there, an empty hand takes a stack out). Clicking the tank itself: items go in anywhere,
 * an empty hand takes the selected slot out, sneak + empty hand picks the next slot. Sneak + right-click holding an
 * Emerald buys the next port from the ranch pouch (up to 4 ports, 3 slots each); every port also makes the tank taller.
 */
public class SiloBlock extends Block implements EntityBlock {
    public static final IntegerProperty PORTS = IntegerProperty.create("ports", 1, SiloBlockEntity.MAX_PORTS);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    /** Port panel on the north side in model px (x0, y0, z0, x1, y1, z1); other ports are this turned clockwise. The model's front stands half a px out. */
    public static final double[] PANEL = {4, 0, 0, 12, 20, 3.2};
    /** Slot button rows (bottom y in model px, 2 px tall, 1 px between them) from slot 1 (top) to slot 3; the button spans x 5..11. */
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

    /** Which slot button a click hit: port * 3 + button, or -1 for the tank or a panel's frame. */
    public static int clickedSlot(BlockState state, BlockPos pos, BlockHitResult hit) {
        Direction face = hit.getDirection();
        if (face.getAxis() == Direction.Axis.Y) return -1;
        BlockPos low = lowerPos(state, pos);
        Direction f = state.getValue(FACING);
        int ports = state.getValue(PORTS);
        for (int k = 0; k < ports; k++) {
            Direction d = f;
            for (int i = 0; i < k; i++) d = d.getClockWise();
            if (d != face) continue;
            double lx = hit.getLocation().x - low.getX(), ly = (hit.getLocation().y - low.getY()) * 16.0, lz = hit.getLocation().z - low.getZ();
            // distance out along the face and the across-face coordinate (model px, 8 = centre)
            double out = lx * face.getStepX() + lz * face.getStepZ() - (face.getStepX() + face.getStepZ() > 0 ? 1 : 0);
            if (out < -0.03) return -1;   // not on the panel's front
            double across = (face.getAxis() == Direction.Axis.X ? lz : lx) * 16.0;
            if (across < 4 || across > 12) return -1;
            for (int s = 0; s < BUTTON_Y.length; s++) {
                if (ly >= BUTTON_Y[s] - 0.5 && ly < BUTTON_Y[s] + 2.5) return k * SiloBlockEntity.SLOTS_PER_PORT + s;
            }
            return -1;
        }
        return -1;
    }

    private static void report(Player player, SiloBlockEntity be) {
        int sel = be.selected();
        Component what = be.countAt(sel) > 0
                ? Component.translatable("message.mcslime.silo.slot", sel + 1, be.slotCount(), new ItemStack(be.itemAt(sel)).getHoverName(), be.countAt(sel), SiloBlockEntity.SLOT_CAPACITY)
                : Component.translatable("message.mcslime.silo.slot_empty", sel + 1, be.slotCount());
        player.sendOverlayMessage(what);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel sl) || !(entityAt(level, pos) instanceof SiloBlockEntity be)) return InteractionResult.SUCCESS;
        BlockPos low = lowerPos(state, pos);
        if (player.isShiftKeyDown() && stack.is(Items.EMERALD)) {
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
            sl.playSound(null, low, com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.silo.port_added", ports + 1, SiloBlockEntity.MAX_PORTS));
            return InteractionResult.SUCCESS;
        }
        int slot = clickedSlot(state, pos, hit);
        int n = slot >= 0 ? be.insertInto(slot, stack) : 0;
        if (n == 0) n = be.insert(stack);
        if (n > 0) {
            if (slot >= 0) be.select(slot);
            if (!player.getAbilities().instabuild) stack.shrink(n);
            sl.playSound(null, low, com.pryuan.mcslime.registry.McSlimeSounds.SILO_DEPOSIT.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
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
        BlockPos low = lowerPos(state, pos);
        int slot = clickedSlot(state, pos, hit);
        if (slot >= 0) {
            be.select(slot);
            level.playSound(null, low, com.pryuan.mcslime.registry.McSlimeSounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
        } else if (player.isShiftKeyDown()) {
            be.cycleSelected();
            level.playSound(null, low, com.pryuan.mcslime.registry.McSlimeSounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
            report(player, be);
            return InteractionResult.SUCCESS;
        }
        ItemStack out = be.extract(be.selected(), 64);
        if (!out.isEmpty()) {
            if (!player.getInventory().add(out)) net.minecraft.world.Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), out);
            level.playSound(null, low, com.pryuan.mcslime.registry.McSlimeSounds.SILO_WITHDRAW.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        report(player, be);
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
