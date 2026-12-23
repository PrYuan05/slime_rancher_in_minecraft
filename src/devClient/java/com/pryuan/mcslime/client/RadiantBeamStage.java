package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=radiant_beam: the radiant beam on a floor over the Overworld, by day and by night. Lane 1 (z 0):
 * a projector two blocks beside the beam, put there while the camera looks, throws it on to a wall. Lane 2 (z 8): a
 * diagonal one to an orb. Lane 3 (z -8): nothing in its way. Shots radiant_beam_*.png, log lines [BEAM].
 */
final class RadiantBeamStage {
    private RadiantBeamStage() {}

    private static final BlockPos O = new BlockPos(0, 200, 0);

    private static int held, drawn, shotAt;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        int t = now - held;
        // the game may tick several times before it draws: in the row of pictures the clock waits for a new one
        if (t > 520 && t < 570 || t > 720 && t < 820 || t > 915 && t < 945) {
            if (drawn == shotAt) { held++; return; }
            shotAt = drawn;
        }
        if (t == 40) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> drawn++);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            server.execute(() -> build(server));
        }
        // the same view, one step aside at a time: a beam that flickers changes from one to the next
        for (int i = 0; i < 4; i++) {
            double x = 3.0D + i * 0.05D;
            if (t == 160 + 10 * i) server.execute(() -> look(server, x, 3.6, 6.0, 9.0, 1.4, 0.5));
            if (t == 168 + 10 * i) shot(mc, "radiant_beam_1_before_" + i);
        }
        if (t == 210) server.execute(() -> set(server, 8, 2, projector(Direction.EAST, false)));
        for (int k = 0; k < 6; k++) if (t == 212 + 2 * k) shot(mc, "radiant_beam_2_takes_hold_" + k);
        if (t == 240) shot(mc, "radiant_beam_3_held");
        view(mc, server, t, 250, "radiant_beam_4_projector", 6.0, 2.6, 4.6, 8.5, 1.5, 2.0);
        view(mc, server, t, 270, "radiant_beam_5_wall", 13.0, 2.6, 5.0, 16.0, 1.5, 2.5);
        view(mc, server, t, 290, "radiant_beam_6_diagonal_orb", 3.0, 4.6, 15.5, 7.0, 1.0, 11.0);
        view(mc, server, t, 310, "radiant_beam_7_open_whole", 10.0, 9.0, 8.0, 26.0, 1.0, -8.0);
        view(mc, server, t, 330, "radiant_beam_8_open_end", 38.0, 3.0, -3.0, 44.0, 1.5, -8.0);
        view(mc, server, t, 350, "radiant_beam_9_along", -2.5, 2.3, 0.9, 8.0, 1.5, 1.2);
        view(mc, server, t, 370, "radiant_beam_10_source", 1.6, 2.2, 3.0, 0.5, 1.4, 0.5);
        if (t == 389) time(server, 18000);
        view(mc, server, t, 410, "radiant_beam_11_night", 3.0, 3.6, 6.0, 9.0, 1.4, 0.5);
        view(mc, server, t, 430, "radiant_beam_12_night_open", 10.0, 9.0, 8.0, 26.0, 1.0, -8.0);
        // from inside the beam, looking along it: a hand's breadth off its line, and exactly on it
        if (t == 445) time(server, 6000);
        view(mc, server, t, 450, "radiant_beam_13_in_it_near", 6.0, 2.6, -7.4, 30.0, 2.5, -7.5);
        view(mc, server, t, 470, "radiant_beam_14_in_it_exactly", 6.0, 2.5, -7.5, 30.0, 2.5, -7.5);
        view(mc, server, t, 490, "radiant_beam_15_behind_lamp", -3.5, 3.6, -7.5, 30.0, 2.5, -7.5);
        // stepping into it, looking along: 0.75, 0.6, 0.45, 0.3 and 0.15 blocks off its middle
        for (int i = 0; i < 5; i++) view(mc, server, t, 600 + 20 * i, "radiant_beam_16_step_in_" + i, 6.0, 2.5, -6.75 - 0.15 * i, 30.0, 2.5, -7.0);
        // a slow walk past it, a picture every time the game draws: what flickers shows from one to the next
        if (t >= 510 && t < 570) server.execute(() -> look(server, 3.0D + (t - 510) * 0.04D, 3.0, 5.0, 9.0D + (t - 510) * 0.04D, 1.5, 1.0));
        if (t >= 520 && t < 570) shot(mc, "radiant_beam_seq_" + (t - 500));
        // along it from behind, slowly in from one side, through its middle and out at the other: the band gives way to the glow and comes back
        if (t >= 710 && t < 820) {
            double u = Math.max(0, t - 719) / 100.0D, x = 4.0D + 6.0D * u, off = 1.2D * Math.cos(Math.PI * u);
            server.execute(() -> look(server, x, 2.5D + 0.4D * Math.abs(off), -7.5D + off, x + 12.0D, 2.4D, -7.5D));
        }
        if (t >= 720 && t < 820) shot(mc, "radiant_beam_walk_" + (t - 620));
        // a second beam across it, and the eye where they cross
        if (t == 822) server.execute(() -> set(server, 10, -12, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.SOUTH)));
        view(mc, server, t, 835, "radiant_beam_17_crossing", 6.0, 4.6, -3.5, 10.5, 2.3, -7.5);
        view(mc, server, t, 855, "radiant_beam_18_in_the_crossing", 10.5, 2.5, -7.5, 30.0, 2.5, -7.5);
        view(mc, server, t, 875, "radiant_beam_19_in_the_crossing_aslant", 10.5, 2.5, -7.5, 20.0, 2.3, 2.0);
        // from far off, where the pattern is finer than the screen: a slow walk again
        if (t >= 895 && t < 945) server.execute(() -> look(server, 2.0D + (t - 895) * 0.04D, 9.0, 38.0, 9.0D + (t - 895) * 0.04D, 2.0, 1.0));
        if (t >= 915 && t < 945) shot(mc, "radiant_beam_far_" + (t - 905));
        if (t == 955) mc.stop();
    }

    private static void view(Minecraft mc, IntegratedServer server, int t, int at, String name, double x, double y, double z, double tx, double ty, double tz) {
        if (t == at) server.execute(() -> look(server, x, y, z, tx, ty, tz));
        if (t == at + 15) shot(mc, name);
    }

    private static BlockState projector(Direction facing, boolean diagonal) {
        return McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, facing).setValue(RadiantProjectorBlock.DIAGONAL, diagonal);
    }

    private static void set(IntegratedServer server, int x, int z, BlockState state) {
        server.overworld().setBlock(O.offset(x, 1, z), state, 3);
        server.execute(() -> report(server));
    }

    private static void report(IntegratedServer server) {
        RadiantBeamNetwork.activeIn(server.overworld()).forEach((source, legs) -> McSlimeMod.LOGGER.info("[BEAM] {}: {}", source.toShortString(), legs));
    }

    private static void time(IntegratedServer server, int time) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set " + time));
    }

    private static void build(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        ServerLevel over = server.overworld();
        time(server, 6000);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
        for (int x = -4; x <= 52; x++) for (int z = -12; z <= 18; z++) over.setBlock(O.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        for (int z = -4; z <= 5; z++) for (int y = 1; y <= 4; y++) over.setBlock(O.offset(16, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        BlockState source = McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.EAST);
        over.setBlock(O.offset(0, 1, 0), source, 3);
        over.setBlock(O.offset(0, 1, 8), source, 3);
        over.setBlock(O.offset(0, 1, -8), source, 3);
        over.setBlock(O.offset(5, 1, 8), projector(Direction.EAST, true), 3);
        over.setBlock(O.offset(11, 1, 14), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), 3);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.teleportTo(over, 3.0, O.getY() + 3.6, 6.0, Set.of(), 180F, 20F, true);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    /** The eye at one point, looking at another; both from the corner of the floor. */
    private static void look(IntegratedServer server, double x, double y, double z, double tx, double ty, double tz) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        double dx = tx - x, dy = ty - y, dz = tz - z;
        p.connection.teleport(O.getX() + x, O.getY() + y - 1.62D, O.getZ() + z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[BEAM] {}", msg.getString()));
    }
}
