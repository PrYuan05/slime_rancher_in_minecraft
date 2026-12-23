package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.exploration.ExplorationHudOverlay;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/**
 * The floating beacon marker (MCSLIME_CAPTURE_STAGE=beacon_marker), 1920x1080 at GUI scale 4: in view, held at each edge,
 * giving way to a message, close to the beacon, in third person and with other views. Every frame of the turn and of the
 * walk is logged with the place the game's own projection gives.
 */
final class BeaconMarkerStage {
    private BeaconMarkerStage() {}

    private static final int START = 100, STEP = 60, GRAB = 45;
    /** The nearest beacon from here is the hub's, at (8, 72, 8), to the south. */
    private static final BlockPos FLOOR = new BlockPos(8, 95, -82);
    private static final Vec3 BEACON = new Vec3(8.5, 74.0, 8.5);
    private static final Component MESSAGE = Component.literal("身上有不穩定的東西，無法傳送。先丟掉，或用穩定門變成 Prisma Plort。");

    private enum With { NOTHING, RIGHT_BARS, WIDE, NARROW, THIRD_PERSON, SCALE_2, SCALE_3, HIDDEN, NEAR, OLD_PLACE, MESSAGE, WEATHER, TURN, WALK }

    private record Shot(String name, float yaw, float pitch, With with) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("same_place_as_before", 0, 4, With.OLD_PLACE), new Shot("ahead", 0, 8, With.NOTHING), new Shot("ahead_left", 28, 10, With.NOTHING),
            new Shot("edge_right", -80, 5, With.NOTHING), new Shot("edge_left", 80, 5, With.NOTHING), new Shot("behind", 172, 5, With.NOTHING),
            new Shot("edge_bottom", 0, -50, With.NOTHING), new Shot("edge_top", 0, 75, With.NOTHING), new Shot("right_bars", -80, 5, With.RIGHT_BARS),
            new Shot("fov_110", 25, 8, With.WIDE), new Shot("fov_30", 5, 10, With.NARROW), new Shot("third_person", 15, 10, With.THIRD_PERSON),
            new Shot("scale_2", 15, 10, With.SCALE_2), new Shot("scale_3", 15, 10, With.SCALE_3), new Shot("hidden", 0, 8, With.HIDDEN),
            new Shot("near", 0, 20, With.NEAR), new Shot("weather", 0, 35, With.WEATHER), new Shot("message", 0, 35, With.MESSAGE),
            new Shot("message_elsewhere", -80, 5, With.MESSAGE), new Shot("turn", 0, 8, With.TURN), new Shot("walk", 10, 8, With.WALK));

    private static Shot current;
    private static int frame, sinceShown = -1;

    private static void onFrame(RenderFrameEvent.Post event) {
        if (current == null) return;
        Minecraft mc = Minecraft.getInstance();
        frame++;
        if (current.with == With.TURN || current.with == With.WALK) {
            Vec3 p = mc.gameRenderer.projectPointToScreen(BEACON);
            int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            McSlimeMod.LOGGER.info(String.format(java.util.Locale.ROOT, "[BeaconMarker] FRAME %s %d: %s, game x %.2f, y %.2f, z %.4f, yaw %.2f",
                    current.name, frame, ExplorationHudOverlay.state(), (p.x + 1) / 2 * w, (1 - p.y) / 2 * h, p.z, mc.gameRenderer.mainCamera().yRot()));
        }
        // one picture per tick while the message comes and the marker goes, and while it comes back
        if (current.with == With.MESSAGE && current.pitch == 35 && sinceShown >= 0 && sinceShown <= 14) {
            McSlimeMod.LOGGER.info("[BeaconMarker] fade tick {}: {}, {}", sinceShown, ExplorationHudOverlay.state(), MessagePopup.state());
            grab(mc, String.format("beacon_marker_fade_%02d.png", sinceShown));
            sinceShown = -1;
        }
    }

    private static int broken = -1;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        int i = Math.floorDiv(t - START, STEP);
        if (i >= 0 && i == broken) return;
        try {
            step(mc, server, t);
        } catch (Throwable e) {
            McSlimeMod.LOGGER.error("[BeaconMarker] FAILED at tick {}: {}", t, i >= 0 && i < SHOTS.size() ? SHOTS.get(i).name : "start or end", e);
            current = null;
            broken = i;
            if (i < 0 || i >= SHOTS.size()) mc.stop();
        }
    }

    private static void onServer(IntegratedServer server, Runnable work) {
        server.execute(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[BeaconMarker] FAILED on the server", e);
            }
        });
    }

    private static void step(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            NeoForge.EVENT_BUS.addListener(BeaconMarkerStage::onFrame);
            mc.getWindow().setWindowed(1920, 1080);
            onServer(server, () -> build(server));
        }
        if (t < START) return;
        int i = (t - START) / STEP, local = (t - START) % STEP;
        if (i >= SHOTS.size()) {
            if (local == 0) mc.options.guiScale().set(0);
            if (local == 10) mc.stop();
            return;
        }
        Shot shot = SHOTS.get(i);
        if (local == 0) prepare(mc, server, shot);
        if (local == 10) {
            current = shot;
            frame = 0;
        }
        if (shot.with == With.MESSAGE) {
            if (local == 20) mc.gui.hud.setOverlayMessage(MESSAGE, false);
            sinceShown = shot.pitch == 35 && local >= 20 && local < 35 ? local - 20 : -1;
        }
        if (shot.with == With.WEATHER && local == 20) WeatherAlertClient.show("message.mcslime.weather.storm", "storm", 2);
        if (shot.with == With.TURN && local >= 10 && local < 55) mc.player.setYRot(mc.player.getYRot() + 8.0F);
        if (shot.with == With.WALK) {
            mc.options.keyUp.setDown(local >= 10 && local < 50);
            mc.options.keySprint.setDown(local >= 25 && local < 50);
        }
        if (local == GRAB) {
            Vec3 p = mc.gameRenderer.projectPointToScreen(BEACON);
            McSlimeMod.LOGGER.info(String.format(java.util.Locale.ROOT, "[BeaconMarker] SHOT %s at %dx%d: %s, game x %.2f, y %.2f, z %.4f", shot.name,
                    mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), ExplorationHudOverlay.state(),
                    (p.x + 1) / 2 * mc.getWindow().getGuiScaledWidth(), (1 - p.y) / 2 * mc.getWindow().getGuiScaledHeight(), p.z));
            grab(mc, String.format("beacon_marker_%02d_%s.png", i + 1, shot.name));
        }
        if (local == STEP - 2) {
            current = null;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        }
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[BeaconMarker] {}", msg.getString()));
    }

    private static void prepare(Minecraft mc, IntegratedServer server, Shot shot) {
        if (mc.gui.hud.isHidden() != (shot.with == With.HIDDEN)) mc.gui.hud.toggle();
        int scale = shot.with == With.SCALE_2 ? 2 : shot.with == With.SCALE_3 ? 3 : 4;
        if (mc.options.guiScale().get() != scale) mc.options.guiScale().set(scale);
        mc.options.fov().set(shot.with == With.WIDE ? 110 : shot.with == With.NARROW ? 30 : 70);
        mc.options.setCameraType(shot.with == With.THIRD_PERSON ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        McSlimeClientConfig.VAC_HUD_SIDE.set(shot.with == With.RIGHT_BARS ? McSlimeClientConfig.Side.RIGHT : McSlimeClientConfig.Side.LEFT);
        onServer(server, () -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            if (!p.getData(McSlimeAttachments.VACPACK_DATA).isEquipped()) VacpackItem.toggleEquip(p);
            Vec3 at = switch (shot.with) {
                case OLD_PLACE -> new Vec3(0.5, 171, 0.5);
                case NEAR -> new Vec3(8.5, 76, 0.5);
                default -> Vec3.atBottomCenterOf(FLOOR.above());
            };
            p.connection.teleport(at.x, at.y, at.z, shot.yaw, shot.pitch);
        });
    }

    private static void build(IntegratedServer server) {
        ServerLevel level = server.overworld();
        var source = server.createCommandSourceStack();
        server.getCommands().performPrefixedCommand(source, "time set 6000");
        server.getCommands().performPrefixedCommand(source, "weather clear");
        // a narrow walkway to the south, a place where the message card's pictures were taken, and one step near the beacon
        for (BlockPos pos : BlockPos.betweenClosed(FLOOR.offset(-1, 0, -1), FLOOR.offset(3, 0, 18))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-4, 170, -4), new BlockPos(4, 170, 5))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(8, 75, 0), Blocks.SMOOTH_STONE.defaultBlockState());
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
        p.getInventory().setItem(5, new ItemStack(McSlimeItems.SLIME_CARROT.get(), 9));
        p.getInventory().setItem(6, new ItemStack(McSlimeItems.PINK_PLORT.get(), 12));
        p.getInventory().setSelectedSlot(0);
        p.connection.teleport(FLOOR.getX() + 0.5, FLOOR.getY() + 1, FLOOR.getZ() + 0.5, 0.0F, 8.0F);
        p.getData(McSlimeAttachments.VACPACK_DATA).setSelectedSlot(0);
        p.syncData(McSlimeAttachments.VACPACK_DATA);
    }
}
