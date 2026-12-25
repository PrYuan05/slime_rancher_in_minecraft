package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Portal flow type A's switches (docs/collab/portal_flow.md): what a portal switch ({@link PortalSwitchBlock}, the
 * texture session's block and art) unlocks. The switch itself stores nothing but its look; the portal it wakes is the
 * nearest story portal whose flag is a switch flag ({@code switch:...}), up to {@link #REACH} blocks away (the switch
 * and its portal stand a walk apart in the same structure: SR2's switch room and the portal on its platform). Pressing
 * it runs {@link PortalSwitchBlock#activate} (the lit state, SR2's switch sound) and then unlocks that flag, which
 * lights both ends of the link.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class PortalSwitchFlow {
    /** How far from a switch its portal may stand (blocks, horizontally). */
    public static final int REACH = 48;
    /** Flags a switch can unlock: the switch portals' own. */
    public static final String SWITCH_PREFIX = "switch:";

    private PortalSwitchFlow() {}

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        BlockState state = sl.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof PortalSwitchBlock) || state.getValue(PortalSwitchBlock.ACTIVE)) return;
        if (event.getEntity().isSecondaryUseActive() && !event.getItemStack().isEmpty()) return;   // placing against it
        press(sl, event.getPos());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /**
     * Presses the switch at {@code pos}: switches it on and unlocks its portal's flag. Returns the flag unlocked, or
     * null when the switch was on already or has no switch portal near it (the switch still lights). A switch with
     * copper gates or round doors near it ({@link LabyrinthCopperGateBlock}, {@link LabyrinthRoundDoorBlock}, the Grey
     * Labyrinth's) opens those and unlocks no portal; one of a {@link RisingRoutes} route unlocks that route's flag.
     */
    public static @Nullable String press(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortalSwitchBlock) || state.getValue(PortalSwitchBlock.ACTIVE)) return null;
        String route = RisingRoutes.pressed(level, pos);
        if (route != null) {
            PortalSwitchBlock.activate(level, pos);
            McSlimeMod.LOGGER.info("[PortalSwitch] {} pressed: {} unlocked", pos.toShortString(), route);
            return route;
        }
        int gates = LabyrinthCopperGateBlock.openNear(level, pos) + LabyrinthRoundDoorBlock.openNear(level, pos);
        PortalSwitchBlock.activate(level, pos, (gates > 0 ? McSlimeSounds.LABYRINTH_SWITCH_PRESS : McSlimeSounds.PORTAL_SWITCH_ACTIVATE).get());
        if (gates > 0) {
            McSlimeMod.LOGGER.info("[PortalSwitch] {} pressed: {} gates and doors", pos.toShortString(), gates);
            return null;
        }
        String flag = flagFor(level, pos);
        if (flag == null) {
            McSlimeMod.LOGGER.warn("[PortalSwitch] no switch portal within {} of {}", REACH, pos.toShortString());
            return null;
        }
        LinkNodeManager.unlock(level, flag);
        McSlimeMod.LOGGER.info("[PortalSwitch] {} pressed: {} unlocked", pos.toShortString(), flag);
        return flag;
    }

    /** The flag of the nearest switch portal within {@link #REACH} of {@code pos}, or null. */
    public static @Nullable String flagFor(ServerLevel level, BlockPos pos) {
        String best = null;
        double bestD = (double) REACH * REACH;
        int r = (REACH >> 4) + 1;
        for (int cx = (pos.getX() >> 4) - r; cx <= (pos.getX() >> 4) + r; cx++) {
            for (int cz = (pos.getZ() >> 4) - r; cz <= (pos.getZ() >> 4) + r; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                var chunk = level.getChunk(cx, cz);
                for (BlockPos p : chunk.getBlockEntitiesPos()) {
                    if (!(chunk.getBlockEntity(p) instanceof StoryPortalBlockEntity be) || !be.getUnlockFlag().startsWith(SWITCH_PREFIX)) continue;
                    double d = p.distToCenterSqr(pos.getX() + 0.5, p.getY() + 0.5, pos.getZ() + 0.5);
                    if (d < bestD) {
                        bestD = d;
                        best = be.getUnlockFlag();
                    }
                }
            }
        }
        return best;
    }
}
