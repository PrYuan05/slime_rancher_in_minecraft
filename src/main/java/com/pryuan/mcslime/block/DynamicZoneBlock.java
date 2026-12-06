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

    private static final VoxelShape TOWER_BASE_SHAPE = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0),
            Block.box(1.5, 4.0, 1.5, 14.5, 16.0, 14.5)
    );
    private static final VoxelShape TOWER_SHAFT_SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 16.0, 14.5);
    private static final VoxelShape TOWER_TOP_SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 14.0, 14.5);
    private static final VoxelShape SCARECROW_SHAPE = Shapes.or(
            Block.box(6, 0, 6, 10, 12, 10),
            Block.box(3, 12, 3, 13, 22, 13)
    );
    private static final VoxelShape HARVESTER_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 5, 15),
            Block.box(2, 5, 2, 14, 15, 14)
    );
    private static final VoxelShape SPRINKLER_SHAPE = Shapes.or(
            Block.box(3.0, 0.0, 3.0, 13.0, 3.0, 13.0),
            Block.box(7.0, 3.0, 7.0, 9.0, 16.0, 9.0)
    );

    private final DynamicZoneBlockEntity.DeviceKind deviceKind;

    public DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind deviceKind, Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.deviceKind = deviceKind;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(PART, TowerPart.SINGLE)
                .setValue(TIER, 1));
    }

    public DynamicZoneBlockEntity.DeviceKind getDeviceKind() {
        return deviceKind;
    }

    public boolean isThreeBlockTower() {
        return deviceKind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                || deviceKind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, TIER);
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
            level.setBlock(pos.above(1), this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.MIDDLE).setValue(TIER, tier), 3);
            level.setBlock(pos.above(2), this.defaultBlockState().setValue(FACING, facing).setValue(PART, TowerPart.UPPER).setValue(TIER, tier), 3);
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

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        TowerPart part = state.getValue(PART);
        if (part == TowerPart.LOWER || part == TowerPart.UPPER) {
            return RenderShape.INVISIBLE;
        }
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.SPRINKLER) {
            return SPRINKLER_SHAPE;
        }
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.SCARECROW) {
            return SCARECROW_SHAPE;
        }
        if (deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            return HARVESTER_SHAPE;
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
                // Match the clicked face to the active panel order (Lv.1: front; Lv.2: front/back; Lv.3: front/CW/back/CCW)
                var entries = be.getDisplayEntries();
                Direction front = state.getValue(FACING);
                Direction clicked = hit.getDirection();
                int tierLv = be.getTier().getLevel();
                Direction[] faces = tierLv >= 3
                        ? new Direction[]{front, front.getClockWise(), front.getOpposite(), front.getCounterClockWise()}
                        : (tierLv == 2 ? new Direction[]{front, front.getOpposite()} : new Direction[]{front});
                int faceIdx = -1;
                for (int f = 0; f < faces.length; f++) {
                    if (faces[f] == clicked) { faceIdx = f; break; }
                }
                int extracted = 0;
                if (faceIdx >= 0 && faceIdx < entries.size()) {
                    var targetItem = entries.get(faceIdx).icon().getItem();
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        ItemStack st = be.getItem(i);
                        if (!st.isEmpty() && st.is(targetItem)) {
                            extracted += st.getCount();
                            player.addItem(st.copy());
                            be.setItem(i, ItemStack.EMPTY);
                        }
                    }
                } else {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        ItemStack st = be.getItem(i);
                        if (!st.isEmpty()) {
                            extracted += st.getCount();
                            player.addItem(st.copy());
                            be.setItem(i, ItemStack.EMPTY);
                        }
                    }
                }
                if (extracted > 0) {
                    be.syncToClients();
                    level.playSound(null, basePos.above(), com.pryuan.mcslime.registry.McSlimeSounds.SILO_WITHDRAW.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                }
                boolean isHarvester = deviceKind == DynamicZoneBlockEntity.DeviceKind.HARVESTER;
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
