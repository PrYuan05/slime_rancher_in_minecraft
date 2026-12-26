package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCoralBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The Waterworks' seaweeds and finger corals (textures/models 2026-12-23, MCSLIME_CAPTURE_STAGE=sea_plants): the six in a row on pink
 * sand, by day and by night, each of them close; the same in a tank of water; the seaweeds with the GPU grass on and off, and from far
 * off, where they stop swaying. Then six seconds of film of both sets: every frame is kept with its time in milliseconds in its name.
 */
final class SeaPlantStage {
    private SeaPlantStage() {}

    private static final int START = 300, STEP = 120, FILM = 120;
    private static final BlockPos DRY = new BlockPos(0, 150, 72), WET = DRY.east(48);

    /** The eye and the point looked at, from the middle of the set's floor. */
    private record Shot(String name, BlockPos of, double ex, double ey, double ez, double x, double y, double z, boolean night, boolean gpu) {
        Shot(String name, BlockPos of, double ex, double ey, double ez, double x, double y, double z) {
            this(name, of, ex, ey, ez, x, y, z, false, true);
        }
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("all_day", DRY, 0.5, 3, 11.5, 0.5, 0.6, 0), new Shot("all_night", DRY, 0.5, 3, 11.5, 0.5, 0.6, 0, true, true),
            new Shot("broad", DRY, -10.6, 1.7, 4.6, -9.5, 0.5, 0.8), new Shot("bubble", DRY, -6.6, 1.7, 4.6, -5.5, 0.6, 0.8), new Shot("tall", DRY, -2.6, 1.7, 4.8, -1.5, 0.8, 0.8),
            new Shot("blue", DRY, 1.4, 1.7, 4.6, 2.5, 0.6, 0.8), new Shot("pink", DRY, 5.4, 1.7, 4.6, 6.5, 0.6, 0.8), new Shot("yellow", DRY, 9.4, 1.7, 4.6, 10.5, 0.6, 0.8),
            new Shot("top", DRY, 0.5, 9, 5, 0.5, 0, 0.8),
            new Shot("seaweeds", DRY, -5.5, 2, 6.8, -5.5, 0.6, 0.8), new Shot("seaweeds_gpu_off", DRY, -5.5, 2, 6.8, -5.5, 0.6, 0.8, false, false),
            new Shot("water_all", WET, 0.5, 2.6, 8.5, 0.5, 0.8, 0), new Shot("water_seaweeds", WET, -5.5, 1.8, 6, -5.5, 0.7, 0.8), new Shot("water_corals", WET, 6.5, 1.8, 6, 6.5, 0.7, 0.8),
            new Shot("far_40", DRY, 0.5, 6, 48, 0.5, 0.6, 0), new Shot("far_60", DRY, 0.5, 8, 68, 0.5, 0.6, 0));
    private static final List<Shot> FILMS = List.of(new Shot("dry", DRY, -5.5, 1.7, 5.4, -5.5, 0.75, 0.8), new Shot("water", WET, -5.5, 1.7, 5.4, -5.5, 0.75, 0.8));

    private static String filming;
    private static long filmFrom, lastFrame;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            System.setProperty("mcslime.grassBlades", "1");
            server.execute(() -> build(server));
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> frame(mc));
        }
        if (t < START) return;
        int i = (t - START) / STEP, local = (t - START) % STEP;
        if (i < SHOTS.size()) {
            Shot shot = SHOTS.get(i);
            if (local == 0) System.setProperty("mcslime.grassBlades", shot.gpu ? "1" : "0");
            settle(mc, server, shot, local);
            if (local == STEP - 10) grab(mc, String.format("sea_plants_%02d_%s.png", i + 1, shot.name));
            return;
        }
        t -= START + STEP * SHOTS.size();
        i = t / (STEP + FILM);
        local = t % (STEP + FILM);
        if (i < FILMS.size()) {
            settle(mc, server, FILMS.get(i), local);
            if (local == STEP) {
                filmFrom = Util.getMillis();
                filming = FILMS.get(i).name;
            }
            if (local == STEP + FILM - 1) filming = null;
            return;
        }
        if (local == 0) mc.gui.setScreen(items(mc));
        if (local == 10) mc.getWindow().setWindowed(1708, 960);
        if (local == 70) grab(mc, "sea_plants_items.png");
        if (local == 85) mc.stop();
    }

    private static void settle(Minecraft mc, IntegratedServer server, Shot shot, int local) {
        if (local == 0 || local == 40) server.execute(() -> look(server, shot));
        if (local == 40) server.execute(() -> relight(server.overworld(), shot.of));
        if (local == 70 && mc.level != null) relight(mc.level, shot.of);
    }

    /** About twenty frames a second of what is being filmed: the swaying runs by the clock, so each frame carries its own time. */
    private static void frame(Minecraft mc) {
        long now = Util.getMillis();
        if (filming == null || now - lastFrame < 48) return;
        lastFrame = now;
        Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "sea_plants_film_%s_%05d.png", filming, now - filmFrom), mc.gameRenderer.mainRenderTarget(), 1, msg -> {});
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[SeaPlantStage] {}", msg.getString()));
    }

    /** The light is worked out once more when the camera is there, on both sides (see SkyLampStage). */
    private static void relight(Level level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-13, -1, -4), o.offset(13, 7, 12)))
            if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    private static void command(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(IntegratedServer server, Shot s) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        double dx = s.x - s.ex, dy = s.y - s.ey, dz = s.z - s.ez;
        command(server, "time set " + (s.night ? 18000 : 6000));
        player.connection.teleport(s.of.getX() + s.ex, s.of.getY() + s.ey - player.getEyeHeight(), s.of.getZ() + s.ez,
                (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void build(IntegratedServer server) {
        for (String line : List.of("gamemode spectator @a", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) command(server, line);
        ServerLevel level = server.overworld();
        BlockState sand = McSlimeBlocks.SS_PINK_SAND.get().defaultBlockState(), wall = McSlimeBlocks.LABYRINTH_LILAC_BRICK.get().defaultBlockState();
        for (BlockPos o : List.of(DRY, WET)) {
            boolean wet = o == WET;
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-13, -1, -4), o.offset(13, 5, 12))) {
                BlockPos d = p.subtract(o);
                boolean edge = d.getZ() == -4 || wet && (d.getZ() == 12 || Math.abs(d.getX()) == 13);
                if (d.getY() < 0) level.setBlock(p, sand, 2);
                else if (edge) level.setBlock(p, wall, 2);
                else if (wet) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
            }
            List<Supplier<LabyrinthCoralBlock>> plants = List.of(McSlimeBlocks.LABYRINTH_BROAD_SEAWEED, McSlimeBlocks.LABYRINTH_BUBBLE_SEAWEED, McSlimeBlocks.LABYRINTH_TALL_BUBBLE_SEAWEED,
                    McSlimeBlocks.LABYRINTH_BLUE_FINGER_CORAL, McSlimeBlocks.LABYRINTH_PINK_FINGER_CORAL, McSlimeBlocks.LABYRINTH_YELLOW_FINGER_CORAL);
            for (int i = 0; i < plants.size(); i++) for (int k = 0; k < 3; k++)
                level.setBlock(o.offset(4 * i - 10 + (k == 1 ? 1 : k == 2 ? -1 : 0), 0, k == 0 ? -1 : k == 1 ? 1 : 2), plants.get(i).get().defaultBlockState().setValue(LabyrinthCoralBlock.WATERLOGGED, wet), 2);
        }
        command(server, "summon minecraft:armor_stand " + (DRY.getX() + 0.5) + " " + DRY.getY() + " " + (DRY.getZ() + 0.5));
    }

    /** The six, and the game's own corals and sea plants under them for the size. */
    private static ContainerScreen items(Minecraft mc) {
        SimpleContainer chest = new SimpleContainer(54);
        int slot = 0;
        for (String name : List.of("broad_seaweed", "bubble_seaweed", "tall_bubble_seaweed", "blue_finger_coral", "pink_finger_coral", "yellow_finger_coral", "broad_grass", "plume_grass"))
            chest.setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id("labyrinth_" + name))));
        slot = 45;
        for (var item : List.of(net.minecraft.world.item.Items.KELP, net.minecraft.world.item.Items.SEAGRASS, net.minecraft.world.item.Items.TUBE_CORAL, net.minecraft.world.item.Items.FIRE_CORAL)) chest.setItem(slot++, new ItemStack(item));
        return new ContainerScreen(ChestMenu.sixRows(0, mc.player.getInventory(), chest), mc.player.getInventory(), Component.literal("sea_plants"));
    }
}
