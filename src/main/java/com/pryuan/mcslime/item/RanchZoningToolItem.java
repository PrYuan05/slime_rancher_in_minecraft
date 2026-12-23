package com.pryuan.mcslime.item;

import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Create-inspired Ranch Zoning Wrench + Custom Polygon/Circle Corral Builder (machines_plan.md §3.3):
 * - Right-click any DynamicZoneBlockEntity to bind & resize its active zone.
 * - Sneak + Right-click air to toggle Corral Drawing Mode: POLYGON (3-12 vertices) / CIRCLE (center + radius).
 * - Right-click ground to place vertices (clicks snap to 0.5-block grid; sneak for free diagonal angles!).
 * - Click back near vertex #1 (with >=3 vertices) to close & create a real SR2 glass-walled Corral!
 */
public class RanchZoningToolItem extends Item {
    public enum DrawMode { POLYGON, CIRCLE, GARDEN }

    public static final int GARDEN_COST = 15;

    private static final Map<UUID, BlockPos> BOUND_DEVICES = new ConcurrentHashMap<>();
    private static final Map<UUID, DrawMode> DRAW_MODES = new ConcurrentHashMap<>();
    private static final Map<UUID, List<CorralZoneSavedData.Vertex2D>> DRAFT_VERTICES = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> DRAFT_BASE_Y = new ConcurrentHashMap<>();

    public RanchZoningToolItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static BlockPos getBoundDevice(UUID playerUuid) {
        return BOUND_DEVICES.get(playerUuid);
    }

    /** Right-click the air: open the SR2-style ranch menu (upgrade the corral you stand in, or pick what to build). */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            com.pryuan.mcslime.client.ClientScreenOpener.openRanchMenu.run();
        }
        return InteractionResult.SUCCESS;
    }

    public static DrawMode getMode(UUID id) {
        return DRAW_MODES.getOrDefault(id, DrawMode.POLYGON);
    }

    /** Menu actions: 0 polygon, 1 circle, 2 garden (switch mode, clears the draft), 3 undo last point, 4 cancel draft, 5 remove the garden you stand in. */
    public static void handleToolAction(net.minecraft.server.level.ServerPlayer player, int action) {
        UUID id = player.getUUID();
        switch (action) {
            case 0, 1, 2 -> {
                DRAW_MODES.put(id, DrawMode.values()[action]);
                DRAFT_VERTICES.remove(id);
                BOUND_DEVICES.remove(id);
                player.sendOverlayMessage(Component.translatable("message.mcslime.ranch.mode_" + DrawMode.values()[action].name().toLowerCase(java.util.Locale.ROOT)));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUTTON_PRESS.get(), 0.7F, 1.05F);
            }
            case 3 -> {
                List<CorralZoneSavedData.Vertex2D> pts = DRAFT_VERTICES.get(id);
                if (pts != null && !pts.isEmpty()) pts.removeLast();
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUTTON_PRESS.get(), 0.7F, 0.95F);
            }
            case 4 -> {
                DRAFT_VERTICES.remove(id);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUTTON_PRESS.get(), 0.7F, 0.85F);
            }
            case 5 -> removeGardenAt(player);
            case 6 -> upgradeGardenSoil(player);
            case 7 -> upgradeGardenDevice(player, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SPRINKLER);
            case 8 -> upgradeGardenDevice(player, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SCARECROW);
            case 9 -> upgradeGardenDevice(player, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.HARVESTER);
            default -> { }
        }
        syncDraft(player);
    }

    public static void syncDraft(net.minecraft.server.level.ServerPlayer player) {
        UUID id = player.getUUID();
        List<CorralZoneSavedData.Vertex2D> pts = DRAFT_VERTICES.getOrDefault(id, List.of());
        McSlimeNetwork.sendDraft(player, getMode(id).ordinal(), new ArrayList<>(pts), DRAFT_BASE_Y.getOrDefault(id, player.getY()));
    }

    /** 9x9 garden plot centred on the clicked block: rail ring around a 7x7 nutrient-soil bed + Garden Dome on the corner closest to the player. */
    public static boolean buildGarden(ServerLevel level, Player player, BlockPos center) {
        var pouch = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        if (!player.getAbilities().instabuild && pouch.getBalance() < GARDEN_COST) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.corral.no_money", GARDEN_COST));
            return false;
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos p = center.offset(dx, 0, dz);
                if (level.getBlockEntity(p) != null) {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.ranch.garden_blocked"));
                    return false;
                }
            }
        }

        // Pick the 9x9 corner rail closest to the player for the Garden Depositor Dome!
        BlockPos[] corners = {
                center.offset(-4, 0, -4),
                center.offset(4, 0, -4),
                center.offset(-4, 0, 4),
                center.offset(4, 0, 4)
        };
        BlockPos bestCorner = corners[0];
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos c : corners) {
            double d = player.distanceToSqr(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5);
            if (d < bestDistSq) {
                bestDistSq = d;
                bestCorner = c;
            }
        }
        BlockPos domePos = bestCorner.above();

        // Record EVERY original BlockState before placing so canceling/removing restores the exact terrain!
        List<com.pryuan.mcslime.ranch.GardenPlotSavedData.ReplacedBlock> replaced = new ArrayList<>();
        var rail = com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_RAIL.get().defaultBlockState();
        var soil = com.pryuan.mcslime.registry.McSlimeBlocks.NUTRIENT_SOIL.get().defaultBlockState();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos p = center.offset(dx, 0, dz);
                replaced.add(new com.pryuan.mcslime.ranch.GardenPlotSavedData.ReplacedBlock(p.immutable(), level.getBlockState(p)));
                boolean edgeX = Math.abs(dx) == 4, edgeZ = Math.abs(dz) == 4;
                net.minecraft.world.level.block.state.BlockState st;
                if (edgeX || edgeZ) {
                    net.minecraft.core.Direction f;
                    if (edgeX && edgeZ) {
                        f = dz < 0 ? (dx < 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.WEST)
                                : (dx < 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.NORTH);
                    } else if (edgeZ) {
                        f = dz < 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH;
                    } else {
                        f = dx < 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST;
                    }
                    st = rail.setValue(com.pryuan.mcslime.block.GardenRailBlock.FACING, f);
                } else {
                    st = soil;
                }
                level.setBlock(p, st, 3);
                BlockPos up = p.above();
                var upState = level.getBlockState(up);
                if (up.equals(domePos)) {
                    replaced.add(new com.pryuan.mcslime.ranch.GardenPlotSavedData.ReplacedBlock(up.immutable(), upState));
                } else if (!upState.isAir() && upState.canBeReplaced()) {
                    replaced.add(new com.pryuan.mcslime.ranch.GardenPlotSavedData.ReplacedBlock(up.immutable(), upState));
                    level.setBlock(up, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // Resolve stair-like auto-connected corner shapes once the entire ring is placed
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(dx) == 4 || Math.abs(dz) == 4) {
                    BlockPos p = center.offset(dx, 0, dz);
                    var cur = level.getBlockState(p);
                    if (cur.getBlock() instanceof com.pryuan.mcslime.block.GardenRailBlock) {
                        level.setBlock(p, cur.setValue(
                                com.pryuan.mcslime.block.GardenRailBlock.SHAPE,
                                com.pryuan.mcslime.block.GardenRailBlock.computeShape(cur, level, p)), 3);
                    }
                }
            }
        }

        // Place Garden Dome on the corner closest to the player, facing outward toward the player
        double pdx = player.getX() - (center.getX() + 0.5);
        double pdz = player.getZ() - (center.getZ() + 0.5);
        net.minecraft.core.Direction domeFacing = Math.abs(pdx) >= Math.abs(pdz)
                ? (pdx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                : (pdz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
        level.setBlock(domePos, com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_DOME.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.GardenDomeBlock.FACING, domeFacing), 3);

        com.pryuan.mcslime.ranch.GardenPlotSavedData.get(level).addGarden(
                new com.pryuan.mcslime.ranch.GardenPlotSavedData.GardenRecord(center.immutable(), domePos.immutable(), replaced));

        if (!player.getAbilities().instabuild) {
            pouch.spend(GARDEN_COST);
            player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        }
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.CRYSTAL_GLINT.get(),
                center.getX() + 0.5, center.getY() + 1.2, center.getZ() + 0.5, 30, 2.5, 0.3, 2.5, 0);
        player.sendOverlayMessage(Component.translatable("message.mcslime.ranch.garden_built"));
        player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.85F, 1.05F);
        player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUILD_SPECIAL.get(), 0.70F, 1.0F);
        return true;
    }

    /** Remove the garden plot the player stands in, restoring every original block it replaced and refunding half. */
    private static void removeGardenAt(net.minecraft.server.level.ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        var soil = com.pryuan.mcslime.registry.McSlimeBlocks.NUTRIENT_SOIL.get();
        var railB = com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_RAIL.get();
        var domeB = com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_DOME.get();
        BlockPos start = null;
        for (int dy = 0; dy <= 2 && start == null; dy++) {
            BlockPos p = player.blockPosition().below(dy);
            var st = level.getBlockState(p);
            if (st.is(soil) || st.is(railB) || st.is(domeB)) start = p;
        }
        if (start == null) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.ranch.no_garden"));
            return;
        }

        var gardenData = com.pryuan.mcslime.ranch.GardenPlotSavedData.get(level);
        var record = gardenData.findContaining(start);
        if (record != null) {
            BlockPos center = record.center();
            // Drop any planted crops/saplings cleanly first
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos up = center.offset(dx, 1, dz);
                    var upState = level.getBlockState(up);
                    if (upState.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock
                            || upState.getBlock() instanceof com.pryuan.mcslime.block.FruitTreeSaplingBlock) {
                        level.destroyBlock(up, true);
                    }
                }
            }
            if (level.getBlockState(record.domePos()).is(domeB)) {
                level.setBlock(record.domePos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            // Restore all original replaced blocks (floor first, then any y+1 foliage/air)
            for (var rb : record.replacedBlocks()) {
                if (rb.pos().getY() == center.getY()) {
                    level.setBlock(rb.pos(), rb.state(), 3);
                }
            }
            for (var rb : record.replacedBlocks()) {
                if (rb.pos().getY() > center.getY()) {
                    level.setBlock(rb.pos(), rb.state(), 3);
                }
            }
            gardenData.removeGarden(record);
        } else {
            // Fallback for older gardens built before block-history recording
            int[] ext = new int[4];
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int d = 0; d < 4; d++) {
                for (int k = 0; k <= 9; k++) {
                    BlockPos p = start.offset(dirs[d][0] * k, 0, dirs[d][1] * k);
                    if (level.getBlockState(p).is(railB)) { ext[d] = k; break; }
                    ext[d] = k;
                }
            }
            BlockPos center = start.offset((ext[0] - ext[1]) / 2, 0, (ext[2] - ext[3]) / 2);
            var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos p = center.offset(dx, 0, dz);
                    var st = level.getBlockState(p);
                    if (st.is(soil) || st.is(railB)) level.setBlock(p, dirt, 3);
                    var up = level.getBlockState(p.above());
                    if (up.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock) level.destroyBlock(p.above(), true);
                    if (up.is(domeB)) level.setBlock(p.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        if (!player.getAbilities().instabuild) {
            player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).deposit(GARDEN_COST / 2);
            player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        }
        player.sendOverlayMessage(Component.translatable("message.mcslime.ranch.garden_removed"));
        player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_REMOVE.get(), 0.8F, 1.0F);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos clicked = context.getClickedPos();
        var clickedSt = level.getBlockState(clicked);
        if (clickedSt.is(com.pryuan.mcslime.registry.McSlimeBlocks.NUTRIENT_SOIL.get())
                || clickedSt.is(com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_RAIL.get())
                || clickedSt.is(com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_DOME.get())) {
            if (level.isClientSide()) {
                com.pryuan.mcslime.client.ClientScreenOpener.openRanchMenu.run();
            }
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(clicked);

        // 1. Existing DynamicZoneBlock binding & resizing
        if (be instanceof DynamicZoneBlockEntity zoneBe) {
            BOUND_DEVICES.put(player.getUUID(), clicked.immutable());
            DRAFT_VERTICES.remove(player.getUUID());
            if (!level.isClientSide()) {
                if (player.isShiftKeyDown()) {
                    zoneBe.cycleRadius();
                    player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.updated",
                            zoneBe.getBlockState().getBlock().getName(),
                            zoneBe.getRadiusX() * 2 + 1, zoneBe.getZoneHeight(), zoneBe.getRadiusZ() * 2 + 1));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.bound",
                            zoneBe.getBlockState().getBlock().getName(),
                            zoneBe.getTier().getLevel(), zoneBe.getTier().getMaxRadius(),
                            KeyHint.use(), KeyHint.sneak(), KeyHint.use()));
                }
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_READY.get(), 0.7F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }

        BlockPos boundPos = BOUND_DEVICES.get(player.getUUID());
        if (boundPos != null && !level.isClientSide() && level.getBlockEntity(boundPos) instanceof DynamicZoneBlockEntity zoneBe) {
            int dx = Math.abs(clicked.getX() - boundPos.getX());
            int dz = Math.abs(clicked.getZ() - boundPos.getZ());
            if (dx <= 16 && dz <= 16) {
                zoneBe.setZoneRadii(dx, dz);
                player.sendOverlayMessage(Component.translatable("message.mcslime.zoning.updated",
                        zoneBe.getBlockState().getBlock().getName(),
                        zoneBe.getRadiusX() * 2 + 1, zoneBe.getZoneHeight(), zoneBe.getRadiusZ() * 2 + 1));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_READY.get(), 0.7F, 1.1F);
                return InteractionResult.SUCCESS;
            }
        }

        // 2. Custom Polygon / Circle Corral Drawing (machines_plan.md §3.3)
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        UUID id = player.getUUID();
        DrawMode mode = DRAW_MODES.getOrDefault(id, DrawMode.POLYGON);
        if (mode == DrawMode.GARDEN) {
            buildGarden(serverLevel, player, clicked);
            return InteractionResult.SUCCESS;
        }
        double vx = context.getClickLocation().x;
        double vz = context.getClickLocation().z;
        if (!player.isShiftKeyDown()) {
            vx = Math.round(vx * 2.0) / 2.0;
            vz = Math.round(vz * 2.0) / 2.0;
        }
        double baseY = clicked.getY() + 1.0;

        List<CorralZoneSavedData.Vertex2D> pts = DRAFT_VERTICES.computeIfAbsent(id, k -> new ArrayList<>());
        if (pts.isEmpty()) {
            DRAFT_BASE_Y.put(id, baseY);
        }

        if (mode == DrawMode.CIRCLE) {
            if (pts.isEmpty()) {
                pts.add(new CorralZoneSavedData.Vertex2D(vx, vz));
                player.sendOverlayMessage(Component.literal("§a已設定圓心，請點擊邊緣設定半徑（上限 8.5 格）"));
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.2F);
            } else {
                CorralZoneSavedData.Vertex2D c = pts.getFirst();
                double r = Math.hypot(vx - c.x(), vz - c.z());
                if (r < 2.0 || r > 8.5) {
                    player.sendOverlayMessage(Component.literal("§c圓形半徑需介於 2.0 ～ 8.5 格（目前 " + String.format("%.1f", r) + " 格）"));
                } else {
                    int tier = r <= 4.0 ? 1 : (r <= 6.0 ? 2 : 3);
                    var zone = CorralZoneSavedData.CorralZone.circle(c.x(), c.z(), r, DRAFT_BASE_Y.getOrDefault(id, baseY), tier, false, false, false);
                    CorralZoneSavedData.get(serverLevel).addZone(zone);
                    McSlimeNetwork.syncCorralZones(serverLevel);
                    pts.clear();
                    player.sendOverlayMessage(Component.literal("§a圓形圍欄已建立（半徑 " + String.format("%.1f", r) + " 格，T" + tier + "）！"));
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.85F, 1.0F);
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUILD_PEN.get(), 0.75F, 1.0F);
                }
            }
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) syncDraft(sp);
            return InteractionResult.SUCCESS;
        }

        // POLYGON mode
        if (pts.size() >= 3) {
            CorralZoneSavedData.Vertex2D first = pts.getFirst();
            if (Math.hypot(vx - first.x(), vz - first.z()) <= 1.25) {
                if (CorralZoneSavedData.isSelfIntersecting(pts)) {
                    player.sendOverlayMessage(Component.literal("§c多邊形邊線自交，已重置草稿！"));
                    pts.clear();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) syncDraft(sp);
                    return InteractionResult.SUCCESS;
                }
                double area = CorralZoneSavedData.polygonArea(pts);
                if (area < 4.0 || area > 225.0) {
                    player.sendOverlayMessage(Component.literal("§c多邊形面積需介於 4 ～ 225 格²（目前 " + String.format("%.1f", area) + " 格²），已重置草稿"));
                    pts.clear();
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) syncDraft(sp);
                    return InteractionResult.SUCCESS;
                }
                int tier = area <= 49.0 ? 1 : (area <= 121.0 ? 2 : 3);
                var zone = CorralZoneSavedData.CorralZone.polygon(pts, DRAFT_BASE_Y.getOrDefault(id, baseY), tier, false, false, false);
                CorralZoneSavedData.get(serverLevel).addZone(zone);
                McSlimeNetwork.syncCorralZones(serverLevel);
                pts.clear();
                player.sendOverlayMessage(Component.literal("§a多邊形圍欄已建立（面積 " + String.format("%.1f", area) + " 格²，T" + tier + "）！"));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.85F, 1.0F);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_BUILD_PEN.get(), 0.75F, 1.0F);
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) syncDraft(sp);
                return InteractionResult.SUCCESS;
            }
        }
        if (pts.size() >= 12) {
            player.sendOverlayMessage(Component.literal("§c最多 12 個頂點，請點回第一個頂點封閉！"));
            return InteractionResult.SUCCESS;
        }
        pts.add(new CorralZoneSavedData.Vertex2D(vx, vz));
        player.sendOverlayMessage(Component.literal("§a已新增圍欄頂點 #" + pts.size() + (pts.size() >= 3 ? "（點回頂點 #1 即可封閉）" : "")));
        player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.1F + pts.size() * 0.05F);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) syncDraft(sp);
        return InteractionResult.SUCCESS;
    }

    @org.jetbrains.annotations.Nullable
    private static com.pryuan.mcslime.ranch.GardenPlotSavedData.GardenRecord findStandingGarden(net.minecraft.server.level.ServerPlayer player, ServerLevel level) {
        var data = com.pryuan.mcslime.ranch.GardenPlotSavedData.get(level);
        BlockPos feet = player.blockPosition();
        for (int dy = 0; dy <= 2; dy++) {
            var rec = data.findContaining(feet.below(dy));
            if (rec != null) return rec;
        }
        // Also allow standing just outside the rail or aiming at the garden
        com.pryuan.mcslime.ranch.GardenPlotSavedData.GardenRecord best = null;
        double bestDist = 49.0D; // 7 blocks from center (radius 4.5 + 2.5 reach)
        for (var g : data.getGardens()) {
            if (Math.abs(feet.getY() - g.center().getY()) > 4) continue;
            double dSq = g.center().distSqr(feet);
            if (dSq <= bestDist) {
                bestDist = dSq;
                best = g;
            }
        }
        return best;
    }

    private static void upgradeGardenSoil(net.minecraft.server.level.ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        var rec = findStandingGarden(player, level);
        if (rec == null) return;
        int cur = com.pryuan.mcslime.ranch.GardenDevices.soilLevelOf(level, rec.center());
        if (cur >= com.pryuan.mcslime.block.NutrientSoilBlock.MAX_SOIL_LEVEL) return;
        int next = cur + 1;
        int cost = com.pryuan.mcslime.ranch.GardenDevices.soilUpgradeCost(next);
        var pouch = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        if (!player.getAbilities().instabuild && !pouch.spend(cost)) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.corral.no_money", cost));
            return;
        }
        player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        com.pryuan.mcslime.ranch.GardenDevices.applySoilLevel(level, rec, next);
        level.playSound(null, rec.center(), com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.garden.soil_upgraded", next));
    }

    private static void upgradeGardenDevice(net.minecraft.server.level.ServerPlayer player,
                                            com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind kind) {
        if (!(player.level() instanceof ServerLevel level)) return;
        var rec = findStandingGarden(player, level);
        if (rec == null) return;
        BlockPos existing = com.pryuan.mcslime.ranch.GardenDevices.find(level, rec.center(), kind);
        int cur = com.pryuan.mcslime.ranch.GardenDevices.tierOf(level, rec.center(), kind);
        int max = com.pryuan.mcslime.ranch.GardenDevices.maxTier(kind);
        if (cur >= max) return;
        int target = cur + 1;
        int cost = cur == 0 ? com.pryuan.mcslime.ranch.GardenDevices.installCost(kind)
                : com.pryuan.mcslime.ranch.GardenDevices.upgradeCost(kind, target);
        var pouch = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        if (!player.getAbilities().instabuild && !pouch.spend(cost)) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.corral.no_money", cost));
            return;
        }
        boolean ok = existing == null
                ? com.pryuan.mcslime.ranch.GardenDevices.place(level, rec, kind)
                : com.pryuan.mcslime.ranch.GardenDevices.upgrade(level, existing, kind);
        if (!ok) {
            if (!player.getAbilities().instabuild) pouch.deposit(cost);
            player.sendOverlayMessage(Component.translatable("message.mcslime.garden.no_corner"));
            return;
        }
        player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        level.playSound(null, rec.center(), com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_PLACE.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
    }
}
