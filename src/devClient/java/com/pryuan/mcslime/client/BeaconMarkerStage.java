package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.exploration.ExplorationClientState;
import com.pryuan.mcslime.client.exploration.ExplorationHudOverlay;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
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

    private static final int START = 200, STEP = 60, GRAB = 45;
    /** The nearest beacon from here is Rainbow Fields' own, near (-11, 75, -59), to the north; the angles of the shots are from there. */
    private static final BlockPos FLOOR = new BlockPos(-11, 95, 31);
    private static final Component MESSAGE = Component.literal("身上有不穩定的東西，無法傳送。先丟掉，或用穩定門變成 Prisma Plort。");
    private static final Component LONGEST = Component.literal("Vacpack equipped (wheel: card, Alt + wheel: next 4 slots, left click: shoot, right click: vacuum, Shift + right click: suck block)");

    private enum With { NOTHING, RIGHT_BARS, WIDE, NARROW, THIRD_PERSON, SCALE_2, SCALE_3, HIDDEN, OLD_PLACE, MESSAGE, MESSAGE_ON_IT, WEATHER, TARGET, NIGHT, TURN, WALK, GROUND, SWITCHED_ON, APPROACH, SNOW_WAIT, SNOW, MAP_WAIT, MAP_BEFORE, MAP_CLEARS, MAP_AFTER }

    private record Shot(String name, float yaw, float pitch, With with) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("same_place_as_before", 180, 4, With.OLD_PLACE), new Shot("ahead", 0, 8, With.NOTHING), new Shot("ahead_left", 28, 10, With.NOTHING),
            new Shot("edge_right", -80, 5, With.NOTHING), new Shot("edge_left", 80, 5, With.NOTHING), new Shot("behind", 172, 5, With.NOTHING),
            new Shot("edge_bottom", 0, -50, With.NOTHING), new Shot("edge_top", 0, 75, With.NOTHING), new Shot("right_bars", -80, 5, With.RIGHT_BARS),
            new Shot("fov_110", 25, 8, With.WIDE), new Shot("fov_30", 5, 10, With.NARROW), new Shot("third_person", 15, 10, With.THIRD_PERSON),
            new Shot("scale_2", 15, 10, With.SCALE_2), new Shot("scale_3", 15, 10, With.SCALE_3), new Shot("hidden", 0, 8, With.HIDDEN),
            new Shot("night", 0, 8, With.NIGHT), new Shot("target", 0, 35, With.TARGET),
            new Shot("message", 0, 8, With.MESSAGE), new Shot("message_on_it", 0, 35, With.MESSAGE_ON_IT), new Shot("turn", 0, 8, With.TURN),
            new Shot("sprint", 10, 8, With.WALK), new Shot("ground", 0, 0, With.GROUND), new Shot("approach", 0, 0, With.APPROACH), new Shot("switched_on", 0, 0, With.SWITCHED_ON), new Shot("weather", 0, 35, With.WEATHER), new Shot("snow_wait", 0, 8, With.SNOW_WAIT),
            new Shot("snow_wait", 0, 8, With.SNOW_WAIT), new Shot("snow_wait", 0, 8, With.SNOW_WAIT), new Shot("snow_wait", 0, 8, With.SNOW_WAIT),
            new Shot("snow", 0, 8, With.SNOW), new Shot("map_wait", 0, 8, With.MAP_WAIT), new Shot("map_before", 0, 8, With.MAP_BEFORE),
            new Shot("map_clears", 0, 8, With.MAP_CLEARS), new Shot("map_after", 0, 8, With.MAP_AFTER));

    private static Shot current;
    private static List<String> flags = List.of();
    /** The real beacon of Rainbow Fields, kept from the walk up to it. */
    private static BlockPos beaconBlock;
    private static int frame, sinceShown = -1;

    private static void onFrame(RenderFrameEvent.Post event) {
        if (current == null) return;
        Minecraft mc = Minecraft.getInstance();
        frame++;
        if (current.with == With.TURN || current.with == With.WALK || current.with == With.SWITCHED_ON) {
            Vec3 p = mc.gameRenderer.projectPointToScreen(ExplorationHudOverlay.shownAt());
            int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            McSlimeMod.LOGGER.info(String.format(java.util.Locale.ROOT, "[BeaconMarker] FRAME %s %d: %s, game x %.2f, y %.2f, z %.4f, yaw %.2f, fov %.2f",
                    current.name, frame, ExplorationHudOverlay.state(), (p.x + 1) / 2 * w, (1 - p.y) / 2 * h, p.z, mc.gameRenderer.mainCamera().yRot(), mc.gameRenderer.mainCamera().getFov()));
        }
        // one picture per tick while the message comes and the marker goes, and while it comes back
        if (sinceShown >= 0) {
            McSlimeMod.LOGGER.info("[BeaconMarker] {} tick {}: {}, {}", current.name, sinceShown, ExplorationHudOverlay.state(), MessagePopup.state());
            grab(mc, String.format("beacon_marker_%s_tick%02d_%03d.png", current.name, sinceShown, frame));
            if (current.with == With.APPROACH) sinceShown = -1;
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
            mc.options.renderDistance().set(10);   // enough frames a second for the fades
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
        if (shot.with == With.MESSAGE && local == 20) mc.gui.hud.setOverlayMessage(MESSAGE, false);
        if (shot.with == With.MESSAGE_ON_IT && local == 20) mc.gui.hud.setOverlayMessage(LONGEST, false);
        // the message covers the marker: out in the first ticks; it lasts 60 ticks, so the marker's return is in the next shot's first ticks
        sinceShown = shot.with == With.MESSAGE_ON_IT && local >= 18 && local < 32 ? local - 18 : shot.with == With.APPROACH && local >= 10 && local < 58 && local % 4 == 2 ? local - 10 : -1;
        if (shot.with == With.WEATHER && local == 20) WeatherAlertClient.show("message.mcslime.weather.storm", "storm", 2);
        if (shot.with == With.SWITCHED_ON) {   // as if the beacon had just been switched on, only on this client
            if (local == 20) {
                flags = List.copyOf(ExplorationClientState.getUnlockedFlags());
                var more = new java.util.ArrayList<>(flags);
                more.add("node:rainbow_fields");
                ExplorationClientState.update(more, ExplorationClientState.isLabyrinthStabilized());
            }
            if (local == STEP - 2) ExplorationClientState.update(flags, ExplorationClientState.isLabyrinthStabilized());
        }
        if (shot.with == With.MAP_WAIT && local == 15) {   // the M map: under its clouds, then after the real beacon is clicked
            com.pryuan.mcslime.client.map.RegionMapClient.markSeen(java.util.Set.of());
            mc.gui.setScreen(new com.pryuan.mcslime.client.map.RegionMapScreen());
        }
        if (shot.with == With.MAP_CLEARS) {
            if (local == 1) {
                mc.gui.setScreen(null);
                onServer(server, () -> click(server));
            }
            if (local == 15) mc.gui.setScreen(new com.pryuan.mcslime.client.map.RegionMapScreen());
        }
        if (shot.with == With.MAP_AFTER && local == STEP - 2) mc.gui.setScreen(null);
        if (shot.with == With.TURN && local >= 10 && local < 55) mc.player.setYRot(mc.player.getYRot() + 8.0F);
        if (shot.with == With.WALK || shot.with == With.APPROACH) {
            mc.options.keyUp.setDown(local >= 10 && local < 57);
            mc.options.keySprint.setDown(shot.with == With.WALK && local >= 25 && local < 57);
        }
        if (local == GRAB && shot.with != With.SNOW_WAIT) {
            Vec3 p = mc.gameRenderer.projectPointToScreen(ExplorationHudOverlay.shownAt());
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
        Vec3 beacon = ExplorationHudOverlay.shownAt();
        onServer(server, () -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            if (!p.getData(McSlimeAttachments.VACPACK_DATA).isEquipped()) VacpackItem.toggleEquip(p);
            Vec3 at = switch (shot.with) {
                case OLD_PLACE -> new Vec3(0.5, 171, 0.5);
                case GROUND, SWITCHED_ON -> onGround(server.overworld(), beacon.add(0, 0, 32));
                case APPROACH -> path(server.overworld(), beacon);
                case SNOW_WAIT, SNOW -> snowField(server.overworld());
                default -> Vec3.atBottomCenterOf(FLOOR.above());
            };
            p.connection.teleport(at.x, at.y, at.z, shot.yaw + 180, shot.pitch);
            command(server, shot.with == With.NIGHT ? "time set 18000" : "time set 6000");
            command(server, "kill @e[tag=beacon_marker]");
            if (shot.with == With.TARGET) {
                var slime = McSlimeEntities.PINK_SLIME.get().create(server.overworld(), EntitySpawnReason.COMMAND);
                slime.setNoAi(true);
                slime.snapTo(at.x, at.y, at.z - 2.2, 0.0F, 0.0F);
                slime.addTag("beacon_marker");
                server.overworld().addFreshEntity(slime);
            }
        });
    }

    private static void click(IntegratedServer server) {
        ServerLevel level = server.overworld();
        var state = level.getBlockState(beaconBlock);
        McSlimeMod.LOGGER.info("[BeaconMarker] clicked {} at {}", state, beaconBlock);
        state.useWithoutItem(level, server.getPlayerList().getPlayers().getFirst(),
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(beaconBlock), net.minecraft.core.Direction.UP, beaconBlock, false));
        server.execute(() -> McSlimeMod.LOGGER.info("[BeaconMarker] flags {}", com.pryuan.mcslime.progression.ProgressionSavedData.get(level).getUnlockedFlags()));
    }

    /** On the real snow, 70 blocks south of the Powderfall beacon (8, 108, -1720). */
    private static Vec3 snowField(ServerLevel level) {
        BlockPos stand = new BlockPos(8, level.getChunk(0, -1650 >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, 8, -1650 & 15) + 4, -1650);
        level.setBlockAndUpdate(stand, Blocks.SNOW_BLOCK.defaultBlockState());
        return Vec3.atBottomCenterOf(stand.above());
    }

    private static Vec3 onGround(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return new Vec3(at.x, level.getChunk(pos).getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15) + 1, at.z);
    }

    /** A cleared path of 13 blocks that ends 4 blocks south of the beacon. */
    private static Vec3 path(ServerLevel level, Vec3 beacon) {
        BlockPos block = beaconBlock = BlockPos.containing(beacon.x, beacon.y - 1.6, beacon.z);
        for (BlockPos pos : BlockPos.betweenClosed(block.offset(-1, 0, 4), block.offset(1, 4, 17)))
            level.setBlockAndUpdate(pos, (pos.getY() == block.getY() ? Blocks.SMOOTH_STONE : Blocks.AIR).defaultBlockState());
        return Vec3.atBottomCenterOf(block.offset(0, 1, 15));
    }

    private static void command(IntegratedServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void build(IntegratedServer server) {
        ServerLevel level = server.overworld();
        command(server, "time set 6000");
        command(server, "weather clear");
        // a walkway to the north, and the place where the message card's pictures were taken
        for (BlockPos pos : BlockPos.betweenClosed(FLOOR.offset(-2, 0, 1), FLOOR.offset(5, 0, -20))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-4, 170, -4), new BlockPos(4, 170, 5))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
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
