package com.pryuan.mcslime.mechanic.safety;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.block.SlimeSeaFluid;
import com.pryuan.mcslime.item.EmeraldPouchItem;
import com.pryuan.mcslime.item.RanchZoningToolItem;
import com.pryuan.mcslime.item.SlimepediaItem;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.AbstractList;
import java.util.List;
import java.util.Set;

/**
 * Tracks safe Overworld shores and rescues players who touch {@code mcslime:slime_sea},
 * returning them to their last safe shore (or Conservatory courtyard) and optionally clearing
 * dynamic unlocked Vacpack cargo slots while preserving tools, upgrades, and hotbar 1-5.
 */
public final class SlimeSeaHandler {
    public static final Vec3 CONSERVATORY_FALLBACK = new Vec3(0.5D, 73.0D, 18.5D);

    private SlimeSeaHandler() {}

    public static void onPlayerTick(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        SafeAnchorAttachment anchor = player.getData(McSlimeAttachments.SAFE_ANCHOR);

        if (isTouchingSlimeSea(level, player)) {
            if (!player.isCreative() && !player.isSpectator()) {
                rescueFromSlimeSea(level, player, anchor);
            }
            return;
        }

        if (player.tickCount % 10 == 0
                && player.onGround()
                && !player.isSpectator()
                && !player.isInWater()
                && !player.isFallFlying()) {
            BlockPos footPos = player.blockPosition();
            if (isSafeStandingPosition(level, footPos)) {
                anchor.setOverworldAnchor(new Vec3(player.getX(), player.getY(), player.getZ()));
            }
        }
    }

    public static boolean isTouchingSlimeSea(ServerLevel level, ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        if (SlimeSeaFluid.SlimeSeaLiquidBlock.isSlimeSea(level.getBlockState(feet))) {
            return true;
        }
        BlockPos body = BlockPos.containing(player.getX(), player.getY() + 0.5D, player.getZ());
        if (SlimeSeaFluid.SlimeSeaLiquidBlock.isSlimeSea(level.getBlockState(body))) {
            return true;
        }
        return player.getFluidTypeHeight(com.pryuan.mcslime.registry.McSlimeFluids.SLIME_SEA_TYPE.get()) > 0.0D;
    }

    public static void rescueFromSlimeSea(ServerLevel level, ServerPlayer player, SafeAnchorAttachment anchor) {
        Vec3 target = CONSERVATORY_FALLBACK;
        if (anchor.hasOverworldAnchor()) {
            BlockPos candidateFoot = BlockPos.containing(anchor.getOverworldAnchor());
            level.getChunk(candidateFoot.getX() >> 4, candidateFoot.getZ() >> 4);
            if (isSafeStandingPosition(level, candidateFoot)) {
                target = anchor.getOverworldAnchor();
            }
        }
        BlockPos targetFoot = BlockPos.containing(target);
        level.getChunk(targetFoot.getX() >> 4, targetFoot.getZ() >> 4);

        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        boolean penaltyEnabled = McSlimeConfig.isSlimeSeaPenaltyEnabled();
        int lost = penaltyEnabled ? vac.clearVacSlots() : 0;
        lost += clearUnlockedHotbarSlots(vac, hotbarView(player.getInventory()), penaltyEnabled);
        if (lost > 0) {
            player.getInventory().setChanged();
            if (player.connection != null && !player.isFakePlayer()) {
                player.syncData(McSlimeAttachments.VACPACK_DATA);
            }
        }

        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.needsSync = true;
        if (player.connection != null && !player.isFakePlayer()) {
            player.teleportTo(level, target.x, target.y, target.z, Set.of(), player.getYRot(), player.getXRot(), false);
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime_sea_rescued", lost));
        } else {
            player.setPos(target.x, target.y, target.z);
        }
        player.playSound(McSlimeSounds.PLAYER_KNOCKED_OUT.get(), 0.85F, 1.0F);
    }

    public record CargoSlotView(boolean empty, boolean protectedTool, int count) {}

    /**
     * Pure-Java index policy calculating which hotbar indices ({@code VacHotbar.firstVacSlot(vac)..8})
     * are cleared on Slime Sea fall while preserving upgrades and tools.
     */
    public static java.util.List<Integer> indicesToClearForSlimeSea(
            VacpackInventoryModel vac,
            java.util.List<CargoSlotView> hotbar,
            boolean penaltyEnabled
    ) {
        if (!penaltyEnabled || vac == null || hotbar == null) {
            return java.util.List.of();
        }
        int first = VacHotbar.firstVacSlot(vac);
        int last = Math.min(VacHotbar.LAST, hotbar.size() - 1);
        java.util.List<Integer> clear = new java.util.ArrayList<>();
        for (int i = first; i <= last; i++) {
            CargoSlotView slot = hotbar.get(i);
            if (slot != null && !slot.empty() && !slot.protectedTool() && slot.count() > 0) {
                clear.add(i);
            }
        }
        return clear;
    }

    /**
     * Clears dynamic Vacpack cargo slots ({@code VacHotbar.firstVacSlot(vac)..VacHotbar.LAST})
     * when {@code penaltyEnabled} is true, always preserving upgrades and core ranch tools.
     */
    public static int clearUnlockedHotbarSlots(VacpackInventoryModel vac, List<ItemStack> hotbar, boolean penaltyEnabled) {
        if (!penaltyEnabled || vac == null || hotbar == null) {
            return 0;
        }
        java.util.List<CargoSlotView> views = new java.util.ArrayList<>(hotbar.size());
        for (ItemStack st : hotbar) {
            views.add(st == null || st.isEmpty()
                    ? new CargoSlotView(true, false, 0)
                    : new CargoSlotView(false, isProtectedToolOrUpgrade(st), st.getCount()));
        }
        int clearedCount = 0;
        for (int idx : indicesToClearForSlimeSea(vac, views, true)) {
            clearedCount += hotbar.get(idx).getCount();
            hotbar.set(idx, ItemStack.EMPTY);
        }
        return clearedCount;
    }

    public static boolean isProtectedToolOrUpgrade(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof VacpackItem
                || item instanceof EmeraldPouchItem
                || item instanceof RanchZoningToolItem
                || item instanceof SlimepediaItem;
    }

    /**
     * Shared standing-surface validation for Overworld shore anchors and Grey Labyrinth Cloud Sea anchors.
     */
    public static boolean isSafeStandingPosition(ServerLevel level, BlockPos footPos) {
        BlockPos below = footPos.below();
        BlockState ground = level.getBlockState(below);
        if (ground.isAir()
                || !ground.isFaceSturdy(level, below, Direction.UP)
                || ground.getBlock() instanceof LiquidBlock
                || ground.is(Blocks.ICE)
                || ground.is(Blocks.PACKED_ICE)
                || ground.is(Blocks.BLUE_ICE)
                || ground.is(Blocks.SLIME_BLOCK)
                || ground.is(Blocks.MAGMA_BLOCK)
                || ground.is(McSlimeBlocks.ASH_LAYER.get())) {
            return false;
        }
        String blockPath = ground.getBlock().builtInRegistryHolder().key().identifier().getPath();
        if (blockPath.equals("labyrinth_void_crack") || blockPath.equals("unstable_wall")) {
            return false;
        }
        BlockState feetState = level.getBlockState(footPos);
        BlockState headState = level.getBlockState(footPos.above());
        return !isHazardousBodyBlock(feetState)
                && !isHazardousBodyBlock(headState)
                && feetState.getCollisionShape(level, footPos).isEmpty()
                && headState.getCollisionShape(level, footPos.above()).isEmpty();
    }

    private static boolean isHazardousBodyBlock(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        return state.getBlock() instanceof LiquidBlock
                || state.is(BlockTags.FIRE)
                || state.is(Blocks.LAVA)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || SlimeSeaFluid.SlimeSeaLiquidBlock.isSlimeSea(state);
    }

    private static List<ItemStack> hotbarView(Inventory inv) {
        return new AbstractList<>() {
            @Override
            public ItemStack get(int index) {
                return inv.getItem(index);
            }

            @Override
            public ItemStack set(int index, ItemStack element) {
                ItemStack prev = inv.getItem(index);
                inv.setItem(index, element);
                return prev;
            }

            @Override
            public int size() {
                return 9;
            }
        };
    }
}
