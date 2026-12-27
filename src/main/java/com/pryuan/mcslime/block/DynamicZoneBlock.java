package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Modular Create-style Dynamic Zone Ranch Device block.
 * - Upgrade Towers (Plort Collector, Auto-Feeder, Slime Music Box) automatically assemble into
 *   Partner's 1x1x3 16-sided SR2 towers (LOWER = BE host, MIDDLE = 36-element 3D model, UPPER = cap).
 * - Right-click with Ranch Zoning Wrench to dynamically resize its bounding zone.
 * - Right-click with an Emerald Block to upgrade Tier Lv.1 -> Lv.2 -> Lv.3.
 */
public class DynamicZoneBlock extends Block implements EntityBlock {
    public enum TowerPart implements StringRepresentable {
        SINGLE("single"),
        LOWER("lower"),
        MIDDLE("middle"),
        UPPER("upper");

        private final String id;

        TowerPart(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<TowerPart> PART = EnumProperty.create("part", TowerPart.class);
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 1, 3);
    /**
     * Plort Collector only: true = the two capsules side by side (fallback for a corral with no right-angle corner
     * that fits), false = the L wrapped around a corner. Other devices ignore it (their blockstates don't name it).
     */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty TWIN =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("twin");
    /**
     * Auto-Feeder / Music Box only: true = hung on a right-angle corner post turned 45° (SR2: a single device sits on
     * the corner, facing diagonally out). It then faces FACING + its right-hand side (FACING.getCounterClockWise()),
     * i.e. the model is turned a further +45° about the block centre (models *_diag, elements rotated 45° about y).
     */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty DIAG =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("diag");

    /** The way the device faces out, as a unit x/z vector (diagonal when {@link #DIAG}). */
    public static double[] outward(BlockState state) {
        Direction f = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.SOUTH;
        if (state.hasProperty(DIAG) && state.getValue(DIAG)) {
            Direction r = f.getCounterClockWise();
            double k = Math.sqrt(0.5);
            return new double[]{(f.getStepX() + r.getStepX()) * k, (f.getStepZ() + r.getStepZ()) * k};
        }
        return new double[]{f.getStepX(), f.getStepZ()};
    }

    private static final VoxelShape TOWER_BASE_SHAPE = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0),
            Block.box(1.5, 4.0, 1.5, 14.5, 16.0, 14.5)
    );
    private static final VoxelShape TOWER_SHAFT_SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 16.0, 14.5);
    private static final VoxelShape TOWER_TOP_SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 14.0, 14.5);
    /** SR2 Scareslime (model scarecrow.json): white foot, black spring, round black Tarr-like head (radius 6, centre y 18). */
    private static final VoxelShape SCARECROW_SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(6, 2, 6, 10, 12, 10),
            Block.box(3, 12, 3, 13, 24, 13),
            Block.box(2, 14, 2, 14, 22, 14)
    );
    /**
     * Garden sprinkler on a garden corner (model sprinkler*.json, facing south): the corner joint and spray head at
     * x/z 2..8, the two pipes leaving it along the rails toward -z and -x. Rotated with FACING like the blockstate.
     */
    private static final double[][] SPRINKLER_BOXES = {
            {2, 0, 2, 8, 9, 8}, {3, 9, 3, 7, 13, 7}, {3, 0, 0, 7, 4, 2}, {0, 0, 3, 2, 4, 7}};
    private static final java.util.Map<Direction, VoxelShape> SPRINKLER_SHAPES = new java.util.EnumMap<>(Direction.class);
    static {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : SPRINKLER_BOXES) shape = Shapes.or(shape, rotateBox(b, f));
            SPRINKLER_SHAPES.put(f, shape);
        }
    }

    /** A model-space box (facing south) turned the way the blockstate turns the model for {@code facing}. */
    private static VoxelShape rotateBox(double[] b, Direction facing) {
        double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
        return switch (facing) {
            case WEST -> Block.box(16 - z1, b[1], x0, 16 - z0, b[4], x1);      // y=90: (x, z) -> (16 - z, x)
            case NORTH -> Block.box(16 - x1, b[1], 16 - z1, 16 - x0, b[4], 16 - z0);
            case EAST -> Block.box(z0, b[1], 16 - x1, z1, b[4], 16 - x0);      // y=270: (x, z) -> (z, 16 - x)
            default -> Block.box(x0, b[1], z0, x1, b[4], z1);
        };
    }

    private final DynamicZoneBlockEntity.DeviceKind deviceKind;

    public DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind deviceKind, Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.deviceKind = deviceKind;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(PART, TowerPart.SINGLE)
                .setValue(TIER, 1)
                .setValue(TWIN, false)
                .setValue(DIAG, false));
    }

    public DynamicZoneBlockEntity.DeviceKind getDeviceKind() {
        return deviceKind;
    }

    public boolean isThreeBlockTower() {
        return deviceKind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX;
    }

    /** Mounted on the outside of a corral post with a clamp around it (SR2 twin-capsule look), not standing on the post. */
    public boolean mountsOutsidePost() {
        return deviceKind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, TIER, TWIN, DIAG);
    }

    /** Updates the TIER blockstate across all parts of a 3-block tower so Lv.1/2/3 multi-panel models swap live. */
    public static void syncTowerTier(Level level, BlockPos basePos, int tierLevel) {
        int clamped = Math.max(1, Math.min(3, tierLevel));
        BlockState base = level.getBlockState(basePos);
        if (!(base.getBlock() instanceof DynamicZoneBlock dzb)) return;
        int maxDy = dzb.isThreeBlockTower() ? 2 : 0;
        for (int dy = 0; dy <= maxDy; dy++) {
            BlockPos p = basePos.above(dy);
            BlockState st = level.getBlockState(p);
            if (st.is(dzb) && st.getValue(TIER) != clamped) {
                level.setBlock(p, st.setValue(TIER, clamped), 3);
            }
        }
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (isThreeBlockTower()) {
            BlockPos pos = context.getClickedPos();
            Level level = context.getLevel();
            if (level.getBlockState(pos.above(1)).canBeReplaced(context)
                    && level.getBlockState(pos.above(2)).canBeReplaced(context)) {
                return this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.LOWER);
            }
            return null;
        }
        return this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.SINGLE);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && isThreeBlockTower() && state.getValue(PART) == TowerPart.LOWER) {
            Direction facing = state.getValue(FACING);
            int tier = state.getValue(TIER);
            if (level instanceof net.minecraft.server.level.ServerLevel sl) {   // tall grass / snow the tower grows through
                com.pryuan.mcslime.ranch.ReplacedBlocks.record(sl, pos.above(1));
                com.pryuan.mcslime.ranch.ReplacedBlocks.record(sl, pos.above(2));
            }
            boolean twin = state.getValue(TWIN), diag = state.getValue(DIAG);
            level.setBlock(pos.above(1), this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.MIDDLE).setValue(TIER, tier).setValue(TWIN, twin).setValue(DIAG, diag), 3);
            level.setBlock(pos.above(2), this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.UPPER).setValue(TIER, tier).setValue(TWIN, twin).setValue(DIAG, diag), 3);
        }
    }

    public static void placeTower(Level level, BlockPos basePos, DynamicZoneBlock block, Direction facing) {
        level.setBlock(basePos, block.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.LOWER), 3);
        level.setBlock(basePos.above(1), block.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.MIDDLE), 3);
        level.setBlock(basePos.above(2), block.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.UPPER), 3);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (!level.isClientSide() && isThreeBlockTower()) {
            TowerPart part = state.getValue(PART);
            BlockPos base = switch (part) {
                case LOWER -> pos;
                case MIDDLE -> pos.below(1);
                case UPPER -> pos.below(2);
                case SINGLE -> null;
            };
            if (base != null) {
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos p = base.above(dy);
                    if (!p.equals(pos) && level.getBlockState(p).is(this)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 35);
                    }
                }
                if (level instanceof net.minecraft.server.level.ServerLevel sl) {   // put back what the upper parts replaced
                    for (int dy = 1; dy <= 2; dy++) com.pryuan.mcslime.ranch.ReplacedBlocks.restore(sl, base.above(dy), BlockState::isAir, null);
                }
            }
        }
    }

    /**
     * Plort Collector slime-eye LEDs (their middles in model px, x/z, and their outward normal nx/nz in the model frame; all of
     * them {@link #EYES_Y} over the ground): the L on a corner (body A faces +z, body B faces +x) and the side-by-side
     * fallback. Their texture ranch_led_eye.png blinks; {@link #animateTick} adds a green sparkle now and then.
     */
    private static final double[][] COLLECTOR_EYES = {{3.95, 11.76, 0, 1}, {12.05, 11.76, 0, 1}, {27.76, -3.95, 1, 0}, {27.76, -12.05, 1, 0}};
    private static final double[][] TWIN_EYES = {{-5.05, 11.76, 0, 1}, {3.05, 11.76, 0, 1}, {12.95, 11.76, 0, 1}, {21.05, 11.76, 0, 1}};
    private static final double EYES_Y = 18.91 / 16.0;

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            // the harvester's twin slime-eye LEDs (model px (3.95, 23.91, 12.76) and (12.05, 23.91, 12.76); model +z faces the garden,
            // model +x is FACING's clockwise side)
            Direction f = state.getValue(FACING), cw = f.getClockWise(), in = f.getOpposite();
            for (double ex : new double[]{3.95, 12.05}) {
                if (random.nextFloat() < 0.6F) continue;
                double lx = (ex - 8) / 16.0, lz = (13.5 - 8) / 16.0;
                level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(),
                        pos.getX() + 0.5 + cw.getStepX() * lx + in.getStepX() * lz, pos.getY() + 24.2 / 16.0,
                        pos.getZ() + 0.5 + cw.getStepZ() * lx + in.getStepZ() * lz, in.getStepX() * 0.004, 0.004, in.getStepZ() * 0.004);
            }
            return;
        }
        if (deviceKind != DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR || state.getValue(PART) != TowerPart.LOWER) return;
        Direction f = state.getValue(FACING), r = f.getCounterClockWise();
        for (double[] e : state.getValue(TWIN) ? TWIN_EYES : COLLECTOR_EYES) {
            if (random.nextFloat() < 0.6F) continue;
            double lx = (e[0] - 8) / 16.0 + e[2] * 0.04, lz = (e[1] - 8) / 16.0 + e[3] * 0.04;
            double x = pos.getX() + 0.5 + lx * r.getStepX() + lz * f.getStepX();
            double z = pos.getZ() + 0.5 + lx * r.getStepZ() + lz * f.getStepZ();
            double nx = e[2] * r.getStepX() + e[3] * f.getStepX(), nz = e[2] * r.getStepZ() + e[3] * f.getStepZ();
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(), x, pos.getY() + EYES_Y, z,
                    nx * 0.006, 0.01 + random.nextFloat() * 0.01, nz * 0.006);
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        TowerPart part = state.getValue(PART);
        if (part == TowerPart.LOWER || part == TowerPart.UPPER) {
            return RenderShape.INVISIBLE;
        }
        return RenderShape.MODEL;
    }

    /** Lets daylight through, also where the outline fills the whole cell (at 45 degrees, one block high): a machine is equally bright whichever way it stands. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.SPRINKLER) {
            return SPRINKLER_SHAPES.get(state.getValue(FACING));
        }
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.SCARECROW) {
            return SCARECROW_SHAPE;
        }
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            return RanchShapes.HARVESTER.get(state.getValue(FACING));
        }
        if (mountsOutsidePost()) {
            Direction f = state.getValue(FACING);
            boolean music = deviceKind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX, diag = state.getValue(DIAG);
            return switch (state.getValue(PART)) {
                case SINGLE -> Shapes.block();
                case LOWER -> music && !diag ? RanchShapes.MUSIC_LOW.get(f) : Shapes.block();
                case MIDDLE -> diag ? Shapes.block() : (music ? RanchShapes.MUSIC_MIDDLE : RanchShapes.SLAB_MIDDLE).get(f);
                case UPPER -> diag ? (music ? RanchShapes.MUSIC_TOP_DIAGONAL : RanchShapes.SLAB_TOP_DIAGONAL) : (music ? RanchShapes.MUSIC_TOP : RanchShapes.SLAB_TOP).get(f);
            };
        }
        if (isThreeBlockTower()) {
            return switch (state.getValue(PART)) {
                case LOWER -> TOWER_BASE_SHAPE;
                case MIDDLE -> TOWER_SHAFT_SHAPE;
                case UPPER -> TOWER_TOP_SHAPE;
                case SINGLE -> TOWER_BASE_SHAPE;
            };
        }
        return Shapes.block();
    }

    private BlockPos resolveBasePos(BlockState state, BlockPos pos) {
        return switch (state.getValue(PART)) {
            case MIDDLE -> pos.below(1);
            case UPPER -> pos.below(2);
            default -> pos;
        };
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        TowerPart part = state.getValue(PART);
        if (part == TowerPart.MIDDLE || part == TowerPart.UPPER) {
            return null;
        }
        return new DynamicZoneBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        TowerPart part = state.getValue(PART);
        if (part == TowerPart.MIDDLE || part == TowerPart.UPPER) {
            return null;
        }
        if (level.isClientSide() || type != McSlimeBlockEntities.DYNAMIC_ZONE_DEVICE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof DynamicZoneBlockEntity dz) {
                DynamicZoneBlockEntity.serverTick(lvl, pos, st, dz);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos basePos = resolveBasePos(state, pos);
        if (!(level.getBlockEntity(basePos) instanceof DynamicZoneBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (stack.is(Items.EMERALD_BLOCK)) {
            if (!level.isClientSide()) {
                int cost = be.getTier().getLevel() * 15;
                var pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
                if (be.getTier().getLevel() >= 3) {
                    player.sendOverlayMessage(Component.literal("Already at Max Tier (Lv.3)!"));
                } else if (pouch.spend(cost) || player.getAbilities().instabuild) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    be.upgradeTier();
                    player.syncData(McSlimeAttachments.EMERALD_POUCH);
                    level.playSound(null, basePos, com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
                    player.sendOverlayMessage(Component.literal(
                            "Upgraded to Lv." + be.getTier().getLevel() + "! Max zone radius: " + be.getTier().getMaxRadius()));
                } else {
                    player.sendOverlayMessage(Component.literal("Need " + cost + " Emeralds in Emerald Pouch + 1 Emerald Block to upgrade!"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        // Insert food into Auto-Feeder (stacks cleanly into existing food slots & syncs display immediately)
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER && !stack.isEmpty()) {
            if (!level.isClientSide()) {
                ItemStack toInsert = player.getAbilities().instabuild ? stack.copy() : stack;
                if (be.insertFood(toInsert)) {
                    level.playSound(null, basePos.above(), com.pryuan.mcslime.registry.McSlimeSounds.SILO_DEPOSIT.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                    player.sendOverlayMessage(Component.literal("Loaded food into Auto-Feeder!"));
                    return InteractionResult.SUCCESS;
                } else {
                    player.sendOverlayMessage(Component.literal("Auto-Feeder is full!"));
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos basePos = resolveBasePos(state, pos);
        if (!level.isClientSide() && level.getBlockEntity(basePos) instanceof DynamicZoneBlockEntity be) {
            if ((deviceKind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR || deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER)) {
                boolean isHarvester = deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER;
                // Match the clicked face to the active panel order (Lv.1: front; Lv.2: front/back; Lv.3: front/CW/back/CCW)
                var entries = be.getDisplayEntries();
                Direction front = state.getValue(FACING);
                Direction clicked = hit.getDirection();
                int tierLv = be.getTier().getLevel();
                Direction[] faces = tierLv >= 3
                        ? new Direction[]{front, front.getClockWise(), front.getOpposite(), front.getCounterClockWise()}
                        : (tierLv == 2 ? new Direction[]{front, front.getOpposite()} : new Direction[]{front});
                int faceIdx = isHarvester ? 0 : -1;   // whichever side one clicks, it gives what its one screen shows
                for (int f = 0; f < faces.length && !isHarvester; f++) {
                    if (faces[f] == clicked) { faceIdx = f; break; }
                }
                int extracted = 0;
                if (faceIdx >= 0 && faceIdx < entries.size()) {
                    var targetItem = entries.get(faceIdx).icon().getItem();
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        ItemStack st = be.getItem(i);
                        if (!st.isEmpty() && st.is(targetItem)) {
                            extracted += st.getCount();
                            player.addItem(st);   // what the inventory has no room for stays inside
                            extracted -= st.getCount();
                            be.setItem(i, st);
                        }
                    }
                } else {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        ItemStack st = be.getItem(i);
                        if (!st.isEmpty()) {
                            extracted += st.getCount();
                            player.addItem(st);   // what the inventory has no room for stays inside
                            extracted -= st.getCount();
                            be.setItem(i, st);
                        }
                    }
                }
                if (extracted > 0) {
                    be.syncToClients();
                    level.playSound(null, basePos.above(), com.pryuan.mcslime.registry.McSlimeSounds.SILO_WITHDRAW.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                }
                player.sendOverlayMessage(Component.literal(
                        extracted > 0
                                ? "Collected " + extracted + (isHarvester ? " crops!" : " plorts!")
                                : (isHarvester
                                    ? "Crop Harvester is empty (Lv." + be.getTier().getLevel() + ")"
                                    : "Plort Collector is empty (Lv." + be.getTier().getLevel() + ", " + be.getMaxPlortTypes() + " types)")));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.literal(
                    getName().getString() + " [Lv." + be.getTier().getLevel() + "] Zone: "
                            + (be.getRadiusX() * 2 + 1) + "×" + be.getZoneHeight() + "×" + (be.getRadiusZ() * 2 + 1)));
        }
        return InteractionResult.SUCCESS;
    }
}
