package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock.Lift;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=portal_switch: the portal switches on a floor high over the overworld, the white ones on grass, the Labyrinth's on its paving:
 * standing, pressed, hidden; then coming up, and going down after the press, one picture every two ticks. Pictures portal_switch_*.png.
 */
final class PortalSwitchStage {
    private PortalSwitchStage() {}

    private static final int Y = 200;
    /** The two rows' middles: standing, then 6 blocks apart to the right pressed, hidden, and the one that moves. */
    private static final BlockPos WHITE = new BlockPos(0, Y, 0), BALL = new BlockPos(0, Y, 40);

    private static final ShotList SHOTS = new ShotList("portal_switch_",
            still("go", 59, s -> { build(s); look(s, WHITE, 9, 3.4, 10, 9, 0.9, 0); }), still("wait", 60, s -> {}),
            still("01_white_all", 60, s -> look(s, WHITE, 9, 3.4, 10, 9, 0.9, 0)),
            still("02_white_standing", 40, s -> look(s, WHITE, 1.4, 2.4, 3.6, 0, 0.9, 0)),
            still("03_white_standing_near", 40, s -> look(s, WHITE, 0.7, 1.9, 1.9, 0, 1.4, 0)),
            still("04_white_pressed", 40, s -> look(s, WHITE, 7.4, 2.4, 3.6, 6, 0.9, 0)),
            still("05_white_hidden", 40, s -> look(s, WHITE, 13.4, 2.4, 3.6, 12, 0.2, 0)),
            still("06_white_8_blocks_a", 40, s -> look(s, WHITE, 1.4, 1.62, 8.0, 0, 0.9, 0)),
            still("07_white_8_blocks_b", 40, s -> look(s, WHITE, 1.5, 1.62, 8.1, 0, 0.9, 0)),
            film("film_white", 28, s -> look(s, WHITE, 19.6, 2.4, 4.0, 18, 0.8, 0), (s, i) -> { if (i == 2) up(s, WHITE.offset(18, 0, 0)); }),
            still("ball_go", 60, s -> look(s, BALL, 9, 3.4, 10, 9, 0.9, 0)),
            still("11_ball_all", 60, s -> look(s, BALL, 9, 3.4, 10, 9, 0.9, 0)),
            still("12_ball_standing", 40, s -> look(s, BALL, 1.4, 2.4, 3.6, 0, 0.9, 0)),
            still("13_ball_standing_near", 40, s -> look(s, BALL, 0.7, 1.9, 1.9, 0, 1.4, 0)),
            still("14_ball_pressed", 40, s -> look(s, BALL, 7.4, 2.4, 3.6, 6, 0.9, 0)),
            still("15_ball_hidden", 40, s -> look(s, BALL, 13.4, 2.4, 3.6, 12, 0.2, 0)),
            still("16_ball_8_blocks_a", 40, s -> look(s, BALL, 1.4, 1.62, 8.0, 0, 0.9, 0)),
            still("17_ball_8_blocks_b", 40, s -> look(s, BALL, 1.5, 1.62, 8.1, 0, 0.9, 0)),
            film("film_ball", 58, s -> look(s, BALL, 19.6, 2.4, 4.0, 18, 0.8, 0), (s, i) -> {
                if (i == 2) up(s, BALL.offset(18, 0, 0));
                if (i == 26) PortalSwitchBlock.activate(s.overworld(), BALL.offset(18, 0, 0));
            }),
            new Shot("21_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { hold(s); look(s, WHITE, 3, 1.9, 6, 3, 0.9, 0); }, (s, i) -> {}),
            new Shot("22_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, s -> ShotList.player(s).setGameMode(GameType.CREATIVE), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static Shot film(String name, int frames, Consumer<IntegratedServer> first, ShotList.Film at) {
        return new Shot(name, 40, frames, 2, CameraType.FIRST_PERSON, false, first, at);
    }

    private static void up(IntegratedServer s, BlockPos at) {
        McSlimeMod.LOGGER.info("[SHOTS] the switch at {} comes up: {}", at, PortalSwitchBlock.rise(s.overworld(), at));
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.overworld();
        ShotList.run(s, "time set noon");
        ShotList.run(s, "gamerule spawn_mobs false");
        SlimeWeatherManager.applyWeather(s.overworld(), SlimeWeatherType.CLEAR, 72000);   // no storm over the pictures
        for (BlockPos c : List.of(WHITE, BALL)) {
            boolean white = c == WHITE;
            BlockState floor = white ? Blocks.GRASS_BLOCK.defaultBlockState() : McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-7, -1, -7), c.offset(25, -1, 14))) level.setBlock(p, floor, 2);
            BlockState up = (white ? McSlimeBlocks.PORTAL_SWITCH : McSlimeBlocks.LABYRINTH_PORTAL_SWITCH).get().defaultBlockState().setValue(PortalSwitchBlock.FACING, Direction.SOUTH);
            level.setBlock(c, up, 3);
            level.setBlock(c.offset(6, 0, 0), up.setValue(PortalSwitchBlock.ACTIVE, true), 3);
            for (int x : new int[]{12, 18}) level.setBlock(c.offset(x, 0, 0), up.setValue(PortalSwitchBlock.LIFT, Lift.DOWN), 3);
        }
    }

    private static void hold(IntegratedServer s) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().mayfly = true;
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        int slot = 0;
        for (String name : List.of("labyrinth_portal_switch", "portal_switch", "labyrinth_floor_button", "labyrinth_round_door")) {
            p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
        }
        p.getInventory().setSelectedSlot(0);
    }

    /** The eye and what it looks at, in blocks from the foot of a row's first switch: to the right, up, and out before it. */
    private static void look(IntegratedServer s, BlockPos row, double right, double up, double out, double toRight, double toUp, double toOut) {
        ServerPlayer p = ShotList.player(s);
        if (p.gameMode() != GameType.SURVIVAL) p.setGameMode(GameType.SPECTATOR);
        Vec3 foot = Vec3.atBottomCenterOf(row);
        ShotList.look(s, foot.add(right, up, out), foot.add(toRight, toUp, toOut));
    }
}
