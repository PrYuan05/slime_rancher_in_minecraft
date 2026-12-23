package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock.Press;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * SR2's round button in the floor (textures/models 2026-12-23, MCSLIME_CAPTURE_STAGE=floor_button): on sky paving, one as it is
 * placed and one that has been pressed, by day and by night; the same two with the sign; one of each of the four ways it can face, two of
 * them half way down.
 */
final class FloorButtonStage {
    private FloorButtonStage() {}

    private static final int START = 300, STEP = 120;
    /** The middles of the two that are looked at closely, and of the four that face different ways. */
    private static final BlockPos UP = new BlockPos(0, 150, 72), DOWN = UP.east(8), FACING = UP.south(12), RUNE_UP = UP.east(16), RUNE_DOWN = UP.east(24);

    /** The eye and the point looked at, from the middle of the button (on the floor). */
    private record Shot(String name, BlockPos of, double ex, double ey, double ez, double y, boolean night) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("up_side", UP, -1.9, 2.0, -3.8, 0.6, false), new Shot("down_side", DOWN, -1.9, 2.0, -3.8, 0.6, false),
            new Shot("up_top", UP, 0, 6.2, -3.3, 0.3, false), new Shot("down_top", DOWN, 0, 3.4, -0.7, 0.2, false),
            new Shot("both_night", UP.east(4), 0, 2.6, -7.5, 0.6, true), new Shot("down_night", DOWN, -1.9, 2.0, -3.8, 0.6, true),
            new Shot("size", UP, 2.6, 1.6, -6.0, 0.8, false), new Shot("four_ways", FACING.east(4), 0, 9.5, 9.0, 0, false),
            new Shot("rune_up_side", RUNE_UP, -1.9, 2.0, -3.8, 0.6, false), new Shot("rune_down_side", RUNE_DOWN, -1.9, 2.0, -3.8, 0.6, false),
            new Shot("rune_down_night", RUNE_DOWN, -1.9, 2.0, -3.8, 0.6, true));

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> build(server));
        if (t == 200) server.execute(() -> McSlimeMod.LOGGER.info("[FloorButtonStage] pressed: {}", LabyrinthFloorButtonBlock.press(server.overworld(), DOWN) && LabyrinthFloorButtonBlock.press(server.overworld(), RUNE_DOWN)));
        if (t < START) return;
        int i = (t - START) / STEP, local = (t - START) % STEP;
        if (i >= SHOTS.size()) {
            if (local == 0 && mc.player != null) mc.gui.setScreen(items(mc));
            if (local == 40) grab(mc, SHOTS.size() + 1, "items");
            if (local == 60) mc.stop();
            return;
        }
        Shot shot = SHOTS.get(i);
        if (local == 0 || local == 40) server.execute(() -> look(server, shot));
        if (local == 40) server.execute(() -> relight(server.overworld(), shot.of));
        if (local == 70 && mc.level != null) relight(mc.level, shot.of);
        if (local == STEP - 10) grab(mc, i + 1, shot.name);
    }

    private static void grab(Minecraft mc, int number, String name) {
        Screenshot.grab(mc.gameDirectory, String.format("floor_button_%02d_%s.png", number, name), mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[FloorButtonStage] {}", msg.getString()));
    }

    /** The light is worked out once more when the camera is there, on both sides (see SkyLampStage). */
    private static void relight(Level level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-14, -1, -10), o.offset(14, 3, 10)))
            if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    private static void command(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(IntegratedServer server, Shot s) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        double dy = s.y - s.ey;
        command(server, "time set " + (s.night ? 18000 : 6000));
        player.connection.teleport(s.of.getX() + s.ex, s.of.getY() + s.ey - player.getEyeHeight(), s.of.getZ() + s.ez,
                (float) Math.toDegrees(Math.atan2(s.ex, -s.ez)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(s.ex, s.ez))));
    }

    private static void place(ServerLevel level, BlockPos middle, Direction facing, Press press, boolean rune) {
        McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(middle.offset(-2, 0, -2), facing, rune).forEach((p, s) -> level.setBlock(p, s.setValue(LabyrinthFloorButtonBlock.PRESS, press), 2));
    }

    private static void build(IntegratedServer server) {
        for (String line : List.of("gamemode spectator @a", "weather clear", "gamerule advance_time false")) command(server, line);
        ServerLevel level = server.overworld();
        for (BlockPos p : BlockPos.betweenClosed(UP.offset(-9, -1, -9), UP.offset(33, -1, 20))) level.setBlock(p, McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState(), 2);
        place(level, UP, Direction.NORTH, Press.UP, false);
        place(level, DOWN, Direction.NORTH, Press.UP, false);
        place(level, RUNE_UP, Direction.NORTH, Press.UP, true);
        place(level, RUNE_DOWN, Direction.NORTH, Press.UP, true);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int n = d.get2DDataValue();
            place(level, FACING.offset(5 * n - 4, 0, 0), d, n % 2 == 0 ? Press.UP : Press.HALF, false);
        }
        command(server, "summon minecraft:armor_stand " + (UP.getX() - 3.0) + " " + UP.getY() + " " + (UP.getZ() + 0.5) + " {Rotation:[180f,0f]}");
    }

    private static ContainerScreen items(Minecraft mc) {
        SimpleContainer chest = new SimpleContainer(54);
        int slot = 0;
        for (String name : List.of("labyrinth_floor_button", "labyrinth_floor_button_rune", "labyrinth_copper_gate", "labyrinth_arch_lamp"))
            chest.setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
        return new ContainerScreen(ChestMenu.sixRows(0, mc.player.getInventory(), chest), mc.player.getInventory(), Component.literal("floor_button"));
    }
}
