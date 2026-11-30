package com.pryuan.mcslime.item;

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
    public enum DrawMode { POLYGON, CIRCLE }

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

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                UUID id = player.getUUID();
                BOUND_DEVICES.remove(id);
                DRAFT_VERTICES.remove(id);
                DrawMode next = DRAW_MODES.getOrDefault(id, DrawMode.POLYGON) == DrawMode.POLYGON
                        ? DrawMode.CIRCLE : DrawMode.POLYGON;
                DRAW_MODES.put(id, next);
                player.sendOverlayMessage(Component.literal(
                        next == DrawMode.POLYGON
                                ? "§b圍欄規劃模式：多邊形（右鍵地面加頂點，點回第一點封閉）"
                                : "§b圍欄規劃模式：圓形（第一點設圓心，第二點設半徑）"));
                player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        // Right-click (not sneaking) while standing in / next to a corral: open the corral management UI
        if (level.isClientSide() && com.pryuan.mcslime.client.ClientScreenOpener.openNearestCorral.getAsBoolean()) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos clicked = context.getClickedPos();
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
                            zoneBe.getTier().getLevel(), zoneBe.getTier().getMaxRadius()));
                }
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.3F);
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
                player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 1.2F);
                return InteractionResult.SUCCESS;
            }
        }

        // 2. Custom Polygon / Circle Corral Drawing (machines_plan.md §3.3)
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        UUID id = player.getUUID();
        DrawMode mode = DRAW_MODES.getOrDefault(id, DrawMode.POLYGON);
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
                    player.playSound(SoundEvents.BEACON_ACTIVATE, 0.8F, 1.3F);
                }
            }
            return InteractionResult.SUCCESS;
        }

        // POLYGON mode
        if (pts.size() >= 3) {
            CorralZoneSavedData.Vertex2D first = pts.getFirst();
            if (Math.hypot(vx - first.x(), vz - first.z()) <= 1.25) {
                if (CorralZoneSavedData.isSelfIntersecting(pts)) {
                    player.sendOverlayMessage(Component.literal("§c多邊形邊線自交，已重置草稿！"));
                    pts.clear();
                    return InteractionResult.SUCCESS;
                }
                double area = CorralZoneSavedData.polygonArea(pts);
                if (area < 4.0 || area > 225.0) {
                    player.sendOverlayMessage(Component.literal("§c多邊形面積需介於 4 ～ 225 格²（目前 " + String.format("%.1f", area) + " 格²），已重置草稿"));
                    pts.clear();
                    return InteractionResult.SUCCESS;
                }
                int tier = area <= 49.0 ? 1 : (area <= 121.0 ? 2 : 3);
                var zone = CorralZoneSavedData.CorralZone.polygon(pts, DRAFT_BASE_Y.getOrDefault(id, baseY), tier, false, false, false);
                CorralZoneSavedData.get(serverLevel).addZone(zone);
                McSlimeNetwork.syncCorralZones(serverLevel);
                pts.clear();
                player.sendOverlayMessage(Component.literal("§a多邊形圍欄已建立（面積 " + String.format("%.1f", area) + " 格²，T" + tier + "）！"));
                player.playSound(SoundEvents.BEACON_ACTIVATE, 0.8F, 1.3F);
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
        return InteractionResult.SUCCESS;
    }
}
