package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/**
 * The message card at the top of the screen (MCSLIME_CAPTURE_STAGE=message_popup), 1920x1080 at GUI scale 4: the same
 * message as vanilla drew it and as the card, with each of the things that share the top of the screen, and the cases
 * where the HUD is behind a screen, hidden or a spectator's.
 */
final class MessagePopupStage {
    private MessagePopupStage() {}

    private static final int START = 100, STEP = 90, SHOW = 40, GRAB = 65;
    private static final BlockPos FLOOR = new BlockPos(0, 170, 0);

    private static final Component LONG = Component.literal("Unstable resources block warping. Drop them, or stabilize plorts at a Stabilizing Gate.");
    private static final Component LONG_ZH = Component.literal("身上有不穩定的東西，無法傳送。先丟掉，或用穩定門變成 Prisma Plort。");
    private static final Component LONGEST = Component.literal("Vacpack equipped (wheel: card, Alt + wheel: next 4 slots, left click: shoot, right click: vacuum, Shift + right click: suck block)");
    private static final Component SHORT = Component.literal("已切換至頻道 3");
    private static final Component RED = Component.literal("§c多邊形邊線自交，已重置草稿！");
    private static final Component COLOURS = Component.literal("§a綠 §2深綠 §e黃 §6金 §c紅 §b青 §f白 §7灰 §r一般");

    private enum With { NOTHING, CHAT, WEATHER_AND_BOSS, TARGET, INVENTORY, HIDDEN, SPECTATOR, EVERY_TICK, RECORD }

    private record Shot(String name, boolean before, boolean vacpack, boolean right, Component message, With with) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("long_before", true, true, false, LONG, With.NOTHING), new Shot("long_after", false, true, false, LONG, With.NOTHING),
            new Shot("right_chat_before", true, true, true, LONG_ZH, With.CHAT), new Shot("right_chat_after", false, true, true, LONG_ZH, With.CHAT),
            new Shot("red_before", true, true, false, RED, With.NOTHING), new Shot("red_after", false, true, false, RED, With.NOTHING),
            new Shot("no_vacpack_before", true, false, false, SHORT, With.NOTHING), new Shot("no_vacpack_after", false, false, false, SHORT, With.NOTHING),
            new Shot("weather_boss_after", false, true, false, LONG, With.WEATHER_AND_BOSS), new Shot("target_after", false, true, false, LONG, With.TARGET),
            new Shot("longest_after", false, true, false, LONGEST, With.NOTHING), new Shot("colours_after", false, true, false, COLOURS, With.NOTHING),
            new Shot("every_tick_after", false, true, false, SHORT, With.EVERY_TICK), new Shot("record_after", false, false, false, LONG_ZH, With.RECORD),
            new Shot("inventory_after", false, false, false, SHORT, With.INVENTORY), new Shot("hidden_after", false, false, false, SHORT, With.HIDDEN),
            new Shot("spectator_after", false, false, false, SHORT, With.SPECTATOR));

    /** The burst: every frame drawn while a progress line changes each tick, one picture per frame, so a card that slid in again would show. */
    private static final int BURST_MAX = 40;
    private static boolean burst;
    private static int burstFrames;

    private static void onFrame(RenderFrameEvent.Post event) {
        if (!burst || burstFrames >= BURST_MAX) return;
        burstFrames++;
        McSlimeMod.LOGGER.info("[MessagePopup] burst frame {}: {}", burstFrames, MessagePopup.state());
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("message_popup_burst_%02d.png", burstFrames), mc.gameRenderer.mainRenderTarget(), 1, msg -> {});
    }

    /** An error skips the rest of that picture and goes on with the next one; one before the first picture ends the game at once. */
    private static int broken = -1;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        int i = Math.floorDiv(t - START, STEP);
        if (i >= 0 && i == broken) return;
        try {
            step(mc, server, t);
        } catch (Throwable e) {
            McSlimeMod.LOGGER.error("[MessagePopup] FAILED at tick {}: {}", t, i >= 0 && i < SHOTS.size() ? SHOTS.get(i).name : "start or end", e);
            burst = false;
            broken = i;
            if (i < 0 || i >= SHOTS.size()) mc.stop();
        }
    }

    /** On the server's thread, an error only in the log. */
    private static void onServer(IntegratedServer server, Runnable work) {
        server.execute(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[MessagePopup] FAILED on the server", e);
            }
        });
    }

    private static void step(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            NeoForge.EVENT_BUS.addListener(MessagePopupStage::onFrame);
            mc.getWindow().setWindowed(1920, 1080);
            onServer(server, () -> build(server));
        }
        if (t == 30) hudOn(mc);
        if (t == 60) {   // before anything else, one picture of whatever is there
            McSlimeMod.LOGGER.info("[MessagePopup] test picture: {}", MessagePopup.state());
            Screenshot.grab(mc.gameDirectory, "message_popup_00_test.png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[MessagePopup] {}", msg.getString()));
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
        if (local == SHOW) show(mc, shot);
        if (shot.with == With.EVERY_TICK && local > SHOW && local < STEP - 5) {   // a progress line: new text every tick
            mc.gui.hud.setOverlayMessage(Component.literal("日晷轉動中：" + (local - SHOW) * 2 + "%"), false);
        }
        burst = shot.with == With.EVERY_TICK && local >= SHOW && local < STEP - 5;
        if (local == GRAB) {
            McSlimeMod.LOGGER.info("[MessagePopup] {} at {}x{}: {}", shot.name, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), MessagePopup.state());
            Screenshot.grab(mc.gameDirectory, String.format("message_popup_%02d_%s.png", i + 1, shot.name), mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> McSlimeMod.LOGGER.info("[MessagePopup] {}", msg.getString()));
        }
        if (local == GRAB + 5) clear(mc, server, shot);
    }

    private static void show(Minecraft mc, Shot shot) {
        if (shot.with == With.WEATHER_AND_BOSS) WeatherAlertClient.show("message.mcslime.weather.storm", "storm", 2);
        if (shot.with == With.RECORD) mc.gui.hud.setNowPlaying(Component.literal("C418 - cat"));
        else mc.gui.hud.setOverlayMessage(shot.message, false);
    }

    /** The capture helper hides the HUD for its scenes, and scale 4 is only taken once the window is large enough for it. */
    private static void hudOn(Minecraft mc) {
        if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        if (mc.options.guiScale().get() != 4) mc.options.guiScale().set(4);
    }

    private static void prepare(Minecraft mc, IntegratedServer server, Shot shot) {
        hudOn(mc);
        MessagePopup.debugVanilla = shot.before;
        McSlimeClientConfig.VAC_HUD_SIDE.set(shot.right ? McSlimeClientConfig.Side.RIGHT : McSlimeClientConfig.Side.LEFT);
        if (shot.with == With.INVENTORY) mc.gui.setScreen(new InventoryScreen(mc.player));
        if (shot.with == With.HIDDEN && !mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        onServer(server, () -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.setGameMode(shot.with == With.SPECTATOR ? GameType.SPECTATOR : GameType.SURVIVAL);
            p.connection.teleport(FLOOR.getX() + 0.5, FLOOR.getY() + 1, FLOOR.getZ() + 0.5, 0.0F, shot.with == With.TARGET ? 25.0F : 4.0F);
            if (p.getData(McSlimeAttachments.VACPACK_DATA).isEquipped() != shot.vacpack) VacpackItem.toggleEquip(p);
            if (shot.with == With.CHAT) for (int n = 1; n <= 4; n++) p.sendSystemMessage(Component.literal("<Rancher> 聊天視窗第 " + n + " 行"));
            if (shot.with == With.WEATHER_AND_BOSS) {
                command(server, "bossbar add mcslime:capture \"Boss\"");
                command(server, "bossbar set mcslime:capture players @a");
            }
            if (shot.with == With.TARGET) {
                var slime = McSlimeEntities.PINK_SLIME.get().create(server.overworld(), EntitySpawnReason.COMMAND);
                slime.setNoAi(true);
                slime.snapTo(FLOOR.getX() + 0.5, FLOOR.getY() + 1, FLOOR.getZ() + 2.8, 180.0F, 0.0F);
                slime.addTag("message_popup");
                server.overworld().addFreshEntity(slime);
            }
        });
    }

    private static void clear(Minecraft mc, IntegratedServer server, Shot shot) {
        if (shot.with == With.INVENTORY) mc.gui.setScreen(null);
        if (shot.with == With.HIDDEN && mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        if (shot.with == With.WEATHER_AND_BOSS) command(server, "bossbar remove mcslime:capture");
        if (shot.with == With.TARGET) command(server, "kill @e[tag=message_popup]");
        if (shot.with == With.CHAT) mc.gui.hud.getChat().clearMessages(false);
    }

    private static void command(IntegratedServer server, String command) {
        onServer(server, () -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
    }

    private static void build(IntegratedServer server) {
        ServerLevel level = server.overworld();
        command(server, "time set 6000");
        command(server, "weather clear");
        for (BlockPos pos : BlockPos.betweenClosed(FLOOR.offset(-4, 0, -4), FLOOR.offset(4, 0, 5))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.getInventory().clearContent();
        ItemStack carrot = new ItemStack(McSlimeItems.SLIME_CARROT.get(), 9);
        carrot.set(DataComponents.CUSTOM_NAME, Component.literal("Unstable Ranch Carrot"));
        p.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
        p.getInventory().setItem(5, carrot);
        p.getInventory().setItem(6, new ItemStack(McSlimeItems.PINK_PLORT.get(), 12));
        p.getInventory().setSelectedSlot(0);
        p.connection.teleport(FLOOR.getX() + 0.5, FLOOR.getY() + 1, FLOOR.getZ() + 0.5, 0.0F, 4.0F);
        p.getData(McSlimeAttachments.VACPACK_DATA).setSelectedSlot(0);
        p.syncData(McSlimeAttachments.VACPACK_DATA);
    }
}
