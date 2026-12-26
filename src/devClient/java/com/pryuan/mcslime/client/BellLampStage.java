package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.BellProgressBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** The five bell lamps and, over them, the five lights of the core's wall of pipes: dark, two lit, all lit, and as items (MCSLIME_CAPTURE_STAGE=bell_lamp). */
final class BellLampStage {
    private BellLampStage() {}

    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            server.execute(() -> look(server));
        }
        if (t == 180) server.execute(() -> lay(server));
        if (t == 200) { shot(mc, "bell_lamp_1_dark"); server.execute(() -> report(server, "laid")); }
        if (t == 205) server.execute(() -> ring(server, BellColor.BLUE, BellColor.RED));
        if (t == 300) { shot(mc, "bell_lamp_2_two_lit"); server.execute(() -> report(server, "two rung", BellColor.BLUE, BellColor.RED)); }
        if (t == 305) server.execute(() -> ring(server, BellColor.GOLD, BellColor.VIOLET, BellColor.EMERALD));
        if (t == 400) { shot(mc, "bell_lamp_3_all_lit"); server.execute(() -> report(server, "all rung", BellColor.values())); }
        if (t == 405) {
            mc.gui.hud.toggle();
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getInventory().clearContent();
                for (int i = 0; i < 9; i++) p.getInventory().setItem(i, (i < 5 ? McSlimeBlocks.LABYRINTH_BELL_LAMP.get() : McSlimeBlocks.LABYRINTH_PIPE_LIGHT.get()).stack(BellColor.values()[i % 5]));
            });
        }
        if (t == 430) shot(mc, "bell_lamp_4_items");
        if (t == 450) mc.stop();
    }

    private static ServerLevel lab(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static BlockPos lamp(BellColor c) {
        return new BlockPos(LabyrinthLayout.CX - 4 + 2 * c.ordinal(), LabyrinthLayout.CORE_FLOOR + 3, LabyrinthLayout.CZ - 5);
    }

    private static BlockPos light(BellColor c) { return lamp(c).above(3); }

    private static void look(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 at = Vec3.atBottomCenterOf(lamp(BellColor.RED));
        p.teleportTo(lab(server), at.x, at.y + 0.4, at.z + 7, Set.of(), 180, 0, true);
    }

    private static void lay(IntegratedServer server) {
        for (BellColor c : BellColor.values()) {
            for (BlockPos p : new BlockPos[]{lamp(c), lamp(c).above(), light(c)}) if (!lab(server).getBlockState(p).isAir()) stop("no room at " + p.toShortString() + ": " + lab(server).getBlockState(p));
            lab(server).setBlock(lamp(c), McSlimeBlocks.LABYRINTH_BELL_LAMP.get().defaultBlockState().setValue(BellProgressBlock.COLOR, c), Block.UPDATE_ALL);
            lab(server).setBlock(light(c), McSlimeBlocks.LABYRINTH_PIPE_LIGHT.get().defaultBlockState().setValue(BellProgressBlock.COLOR, c), Block.UPDATE_ALL);
        }
    }

    /** By the small resonators that hang in the core. */
    private static void ring(IntegratedServer server, BellColor... colors) {
        for (BellColor c : colors) for (LabyrinthLayout.Mech m : LabyrinthLayout.get().mechs()) {
            if (m.kind() != LabyrinthLayout.MechKind.HARMONIZER || !m.id().equals(c.getSerializedName())) continue;
            BlockPos at = new BlockPos(m.x(), m.y(), m.z());
            BlockState s = lab(server).getBlockState(at);
            if (s.getBlock() instanceof HarmonizerBlock small) small.ring(lab(server), at, s, null);
        }
    }

    private static void report(IntegratedServer server, String when, BellColor... lit) {
        Set<BellColor> should = Set.of(lit);
        for (BellColor c : BellColor.values()) for (BlockPos p : new BlockPos[]{lamp(c), light(c)}) {
            BlockState s = lab(server).getBlockState(p);
            if (!(s.getBlock() instanceof BellProgressBlock) || s.getValue(BellProgressBlock.ACTIVE) != should.contains(c)) stop(when + ": " + s);
        }
        McSlimeMod.LOGGER.info("[BELLLAMP] {}: lit {}", when, should);
    }

    private static void stop(String why) {
        McSlimeMod.LOGGER.error("[BELLLAMP] STOPPED: {}", why);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[BELLLAMP] {}", msg.getString()));
    }
}
