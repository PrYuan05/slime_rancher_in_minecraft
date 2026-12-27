package com.pryuan.mcslime.block;

import com.pryuan.mcslime.client.ClientScreenOpener;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 3x3x3 Multiblock Large Refinery Terminal (per Partner's docs/collab/machines_plan.md):
 * - Layer 1 (y-1): 9x refinery_base
 * - Layer 2 (y  ): 7x refinery_casing + 1x refinery (front center) + AIR center hearth
 * - Layer 3 (y+1): 5x refinery_casing cross + 4x AIR corners
 * When formed, it becomes SR2's round refinery (docs/art_spec_v7/facilities/build_ranch_machines.py): stand and ball fill the 3x3x3, the chimneys end at 3.5 blocks.
 * Breaking any block cleanly restores all 22 unformed blocks while preserving Terminal storage.
 */
public class RefineryBlock extends Block implements EntityBlock, SneakClickBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** Where the chimneys end, in blocks: over the terminal's own floor, and out from the refinery's middle. */
    static final double SMOKE_UP = 2.42, SMOKE_OUT = 1.07;

    public RefineryBlock(Properties properties) {
        super(properties.strength(3.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(FORMED, false);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FORMED) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(FORMED) ? 1.0F : super.getShadeBrightness(state, level, pos);
    }

    /** Formed, daylight reaches the refinery's body, as it does the other ranch machines. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return state.getValue(FORMED) || super.propagatesSkylightDown(state);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RefineryBlockEntity(pos, state);
    }

    public record ValidationResult(boolean valid, int missingBases, int missingCasings, int blockedAir) {}

    /**
     * Validates the exact 3x3x3 SR2 Refinery structure anchored behind this Terminal.
     */
    public static ValidationResult validateStructure(Level level, BlockPos terminalPos, Direction facing) {
        Direction back = facing.getOpposite();
        BlockPos center = terminalPos.relative(back, 1);

        int missingBases = 0;
        int missingCasings = 0;
        int blockedAir = 0;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // Layer 1 (y - 1): 9x refinery_base
                BlockPos pBase = center.offset(dx, -1, dz);
                if (!level.getBlockState(pBase).is(McSlimeBlocks.REFINERY_BASE.get())) {
                    missingBases++;
                }

                // Layer 2 (y): center must be AIR (or CORE if already formed), front-center is Terminal, other 7 are refinery_casing
                BlockPos pMid = center.offset(dx, 0, dz);
                if (dx == 0 && dz == 0) {
                    BlockState midState = level.getBlockState(pMid);
                    boolean isCore = midState.is(McSlimeBlocks.REFINERY_CASING.get())
                            && midState.getValue(RefineryPartBlock.VISUAL) == RefineryPartBlock.FormedVisual.CORE;
                    if (!midState.isAir() && !isCore) {
                        blockedAir++;
                    }
                } else if (!pMid.equals(terminalPos)) {
                    if (!level.getBlockState(pMid).is(McSlimeBlocks.REFINERY_CASING.get())) {
                        missingCasings++;
                    }
                }

                // Layer 3 (y + 1): cross (|dx|+|dz| <= 1) = 5x refinery_casing, 4 corners = AIR
                BlockPos pTop = center.offset(dx, 1, dz);
                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    if (!level.getBlockState(pTop).is(McSlimeBlocks.REFINERY_CASING.get())) {
                        missingCasings++;
                    }
                } else {
                    if (!level.getBlockState(pTop).isAir()) {
                        blockedAir++;
                    }
                }
            }
        }
        boolean ok = missingBases == 0 && missingCasings == 0 && blockedAir == 0;
        return new ValidationResult(ok, missingBases, missingCasings, blockedAir);
    }

    /**
     * Transforms all 22 blocks + center hearth into the 3D SR2 spherical Refinery!
     */
    public static void formStructure(Level level, BlockPos terminalPos, Direction facing) {
        BlockPos center = terminalPos.relative(facing.getOpposite(), 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // Layer 1: 9x refinery_base -> HIDDEN
                BlockPos pBase = center.offset(dx, -1, dz);
                BlockState bState = level.getBlockState(pBase);
                if (bState.is(McSlimeBlocks.REFINERY_BASE.get())) {
                    level.setBlock(pBase, bState
                            .setValue(RefineryPartBlock.FACING, facing)
                            .setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.HIDDEN), 3);
                }

                // Layer 2: center -> CORE (hosts 3D sphere model), 7 casings -> HIDDEN
                BlockPos pMid = center.offset(dx, 0, dz);
                if (dx == 0 && dz == 0) {
                    level.setBlock(pMid, McSlimeBlocks.REFINERY_CASING.get().defaultBlockState()
                            .setValue(RefineryPartBlock.FACING, facing)
                            .setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.CORE), 3);
                } else if (!pMid.equals(terminalPos)) {
                    BlockState cState = level.getBlockState(pMid);
                    if (cState.is(McSlimeBlocks.REFINERY_CASING.get())) {
                        level.setBlock(pMid, cState
                                .setValue(RefineryPartBlock.FACING, facing)
                                .setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.HIDDEN), 3);
                    }
                }

                // Layer 3: top-center -> CHIMNEY (hosts 3 chimneys), other 4 cross casings -> HIDDEN
                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    BlockPos pTop = center.offset(dx, 1, dz);
                    BlockState tState = level.getBlockState(pTop);
                    if (tState.is(McSlimeBlocks.REFINERY_CASING.get())) {
                        RefineryPartBlock.FormedVisual vis = (dx == 0 && dz == 0)
                                ? RefineryPartBlock.FormedVisual.CHIMNEY
                                : RefineryPartBlock.FormedVisual.HIDDEN;
                        level.setBlock(pTop, tState
                                .setValue(RefineryPartBlock.FACING, facing)
                                .setValue(RefineryPartBlock.VISUAL, vis), 3);
                    }
                }
            }
        }
        BlockState termState = level.getBlockState(terminalPos);
        if (termState.getBlock() instanceof RefineryBlock) {
            level.setBlock(terminalPos, termState.setValue(FORMED, true), 3);
        }
    }

    /**
     * Restores all remaining blocks of a formed 3x3x3 Refinery back to unformed cubes & clears center CORE to AIR.
     */
    public static void unformStructure(Level level, BlockPos terminalPos, Direction facing) {
        BlockPos center = terminalPos.relative(facing.getOpposite(), 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pBase = center.offset(dx, -1, dz);
                BlockState bState = level.getBlockState(pBase);
                if (bState.is(McSlimeBlocks.REFINERY_BASE.get()) && bState.getValue(RefineryPartBlock.VISUAL) != RefineryPartBlock.FormedVisual.NONE) {
                    level.setBlock(pBase, bState.setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.NONE), 3);
                }

                BlockPos pMid = center.offset(dx, 0, dz);
                if (dx == 0 && dz == 0) {
                    BlockState midState = level.getBlockState(pMid);
                    if (midState.is(McSlimeBlocks.REFINERY_CASING.get())
                            && midState.getValue(RefineryPartBlock.VISUAL) == RefineryPartBlock.FormedVisual.CORE) {
                        level.setBlock(pMid, Blocks.AIR.defaultBlockState(), 3);
                    }
                } else if (!pMid.equals(terminalPos)) {
                    BlockState cState = level.getBlockState(pMid);
                    if (cState.is(McSlimeBlocks.REFINERY_CASING.get()) && cState.getValue(RefineryPartBlock.VISUAL) != RefineryPartBlock.FormedVisual.NONE) {
                        level.setBlock(pMid, cState.setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.NONE), 3);
                    }
                }

                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    BlockPos pTop = center.offset(dx, 1, dz);
                    BlockState tState = level.getBlockState(pTop);
                    if (tState.is(McSlimeBlocks.REFINERY_CASING.get()) && tState.getValue(RefineryPartBlock.VISUAL) != RefineryPartBlock.FormedVisual.NONE) {
                        level.setBlock(pTop, tState.setValue(RefineryPartBlock.VISUAL, RefineryPartBlock.FormedVisual.NONE), 3);
                    }
                }
            }
        }
        BlockState termState = level.getBlockState(terminalPos);
        if (termState.getBlock() instanceof RefineryBlock && termState.getValue(FORMED)) {
            level.setBlock(terminalPos, termState.setValue(FORMED, false), 3);
        }
    }

    @Nullable
    public static BlockPos findNearbyFormedTerminal(Level level, BlockPos pos) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.getBlock() instanceof RefineryBlock && st.getValue(FORMED)) {
                        return p;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Unforms any formed Refinery Terminal within 2 blocks whose 3x3x3 structure is no longer intact.
     */
    public static void unformNearbyTerminals(Level level, BlockPos brokenPos) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = brokenPos.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.getBlock() instanceof RefineryBlock && st.getValue(FORMED)) {
                        ValidationResult res = validateStructure(level, p, st.getValue(FACING));
                        if (!res.valid()) {
                            unformStructure(level, p, st.getValue(FACING));
                        }
                    }
                }
            }
        }
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof Level world && !world.isClientSide() && state.getValue(FORMED)) {
            unformStructure(world, pos, state.getValue(FACING));
        }
    }

    /** Plorts, and an old world's matrix: worth 3 Prisma Plorts. */
    static boolean takes(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "mcslime".equals(key.getNamespace()) && (key.getPath().endsWith("_plort") || com.pryuan.mcslime.economy.RefinerySavedData.MATRIX.equals(key.toString()));
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return takes(stack);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (takes(stack)) {
            if (!level.isClientSide()) {
                boolean formed = state.getValue(FORMED);
                if (!formed) {
                    ValidationResult check = validateStructure(level, pos, state.getValue(FACING));
                    if (check.valid()) {
                        formStructure(level, pos, state.getValue(FACING));
                        formed = true;
                    } else {
                        player.sendOverlayMessage(Component.literal(
                                "§c請先組裝 3×3×3 精煉爐結構再投入結晶（缺底座 " + check.missingBases()
                                        + "、缺外殼 " + check.missingCasings()
                                        + (check.blockedAir() > 0 ? "、需清空 " + check.blockedAir() + " 格空氣" : "") + "）"));
                        return InteractionResult.SUCCESS;
                    }
                }
                if (formed && level.getBlockEntity(pos) instanceof RefineryBlockEntity refinery) {
                    int amt = player.isShiftKeyDown() ? stack.getCount() : 1;
                    String name = stack.getHoverName().getString();   // a stack that is used up has none
                    refinery.depositMaterial(key.toString(), amt);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(amt);
                    }
                    level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.UI_SELL_CHIME.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
                    if (level instanceof ServerLevel sl) {
                        BlockPos center = pos.relative(state.getValue(FACING).getOpposite(), 1);
                        double front = Math.toRadians(state.getValue(FACING).toYRot());
                        for (int i = 0; i < 3; i++) {   // from each of the three slanted chimneys: one over the front, the others a third of a turn on
                            double a = front + i * 2.0 * Math.PI / 3.0;
                            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                    center.getX() + 0.5 - SMOKE_OUT * Math.sin(a), center.getY() + SMOKE_UP, center.getZ() + 0.5 + SMOKE_OUT * Math.cos(a), 3, 0.05, 0.05, 0.05, 0.02);
                        }
                    }
                    player.sendOverlayMessage(Component.literal(
                            "§a投入 " + amt + "× " + name
                                    + "（精煉爐庫存：" + refinery.getStoredCount(key.toString()) + "）"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FORMED) && !player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                ValidationResult check = validateStructure(level, pos, state.getValue(FACING));
                if (check.valid()) {
                    formStructure(level, pos, state.getValue(FACING));
                    level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.REFINERY_OPEN.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
                    if (level instanceof ServerLevel sl) {
                        BlockPos center = pos.relative(state.getValue(FACING).getOpposite(), 1);
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5, 28, 1.2, 1.0, 1.2, 0.05);
                    }
                    player.sendOverlayMessage(Component.translatable("message.mcslime.refinery.assembled", KeyHint.use()).withStyle(ChatFormatting.GREEN));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.refinery.incomplete",
                            check.missingBases(), check.missingCasings(),
                            check.blockedAir() > 0 ? Component.translatable("message.mcslime.refinery.incomplete.blocked", check.blockedAir()) : Component.empty(),
                            KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.YELLOW));
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (level.isClientSide()) {
            ClientScreenOpener.openRefineryScreen(pos);
        }
        return InteractionResult.SUCCESS;
    }
}
