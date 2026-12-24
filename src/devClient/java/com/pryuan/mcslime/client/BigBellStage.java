package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=big_bell: five great bells hung in the Prisma Core, the violet one after its small bell was rung. Shots
 * big_bell_*.png, and one picture a tick for two short films: film1, an apple shot at it for the first time; film2, struck again, from the
 * side. Log lines [BELL].
 */
final class BigBellStage {
    private BigBellStage() {}

    private static final int FILM = 80;
    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            server.execute(() -> { server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"); look(server, front(14), middle(BellColor.RED)); });
        }
        if (t == 180) server.execute(() -> hang(server));
        if (t == 200) { shot(mc, "big_bell_1_five"); server.execute(() -> report(server, "hung", BellColor.VIOLET)); }
        if (t == 205) server.execute(() -> look(server, middle(BellColor.BLUE).add(0, -0.4, 7), middle(BellColor.BLUE)));
        if (t == 225) { shot(mc, "big_bell_2_dark"); server.execute(() -> shoot(server)); }
        if (t > 225 && t <= 225 + FILM) shot(mc, "big_bell_film1_%03d".formatted(t - 226));
        if (t == 310) { shot(mc, "big_bell_3_lit"); server.execute(() -> report(server, "struck by an apple", BellColor.VIOLET, BellColor.BLUE)); }
        if (t == 315) server.execute(() -> look(server, middle(BellColor.BLUE).add(0, -0.4, 6), middle(BellColor.BLUE)));
        if (t == 335) server.execute(() -> LabyrinthBigBellBlock.ring(lab(server), main(BellColor.BLUE), new Vec3(1, 0, 0), null));
        if (t > 335 && t <= 335 + FILM) shot(mc, "big_bell_film2_%03d".formatted(t - 336));
        if (t == 420) server.execute(() -> {
            for (BellColor c : BellColor.values()) LabyrinthBigBellBlock.ring(lab(server), main(c), new Vec3(0, 0, -1), null);
            look(server, front(14), middle(BellColor.RED));
        });
        if (t == 500) { shot(mc, "big_bell_4_five_lit"); server.execute(() -> report(server, "all rung", BellColor.values())); }
        if (t == 520) mc.stop();
    }

    private static ServerLevel lab(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    /** In a row from west to east, north of the console, their signs to the south. */
    private static BlockPos main(BellColor c) {
        return new BlockPos(LabyrinthLayout.CX - 8 + 4 * c.ordinal(), LabyrinthLayout.CORE_FLOOR + 3, LabyrinthLayout.CZ - 5);
    }

    private static Vec3 middle(BellColor c) { return Vec3.atBottomCenterOf(main(c)).add(0, 3.6, 0); }

    private static Vec3 front(double off) { return middle(BellColor.RED).add(0, 1.5, off); }

    private static void look(IntegratedServer server, Vec3 eye, Vec3 at) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.CREATIVE);
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(lab(server), eye.x, eye.y - 1.62D, eye.z, Set.of(),
                (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    private static void hang(IntegratedServer server) {
        ServerLevel level = lab(server);
        for (LabyrinthLayout.Mech m : LabyrinthLayout.get().mechs()) {
            if (m.kind() != LabyrinthLayout.MechKind.HARMONIZER || !m.id().equals("violet")) continue;
            BlockPos at = new BlockPos(m.x(), m.y(), m.z());
            BlockState s = level.getBlockState(at);
            if (s.getBlock() instanceof HarmonizerBlock small) small.ring(level, at, s, null);
        }
        for (BellColor c : BellColor.values()) {
            var cells = LabyrinthBigBellBlock.cells(main(c), c, Direction.SOUTH);
            for (BlockPos p : cells.keySet()) if (!level.getBlockState(p).isAir()) stop("no room for the " + c + " bell: " + p.toShortString() + " is " + level.getBlockState(p));
            cells.forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_ALL));
        }
    }

    /** As a player does, with an apple in the Vacpack. */
    private static void shoot(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(McSlimeItems.VACPACK.get()));
        VacHotbar.tryInsert(p, "item:minecraft:apple", 1);
        VacpackItem.shootFromVacpack(lab(server), p);
    }

    /** Says which bells are lit, and stops when they are not these. */
    private static void report(IntegratedServer server, String when, BellColor... lit) {
        Set<BellColor> should = Set.of(lit), is = new java.util.HashSet<>();
        for (BellColor c : BellColor.values()) {
            BlockState s = lab(server).getBlockState(main(c));
            if (s.getBlock() instanceof LabyrinthBigBellBlock && s.getValue(LabyrinthBigBellBlock.ACTIVE)) is.add(c);
        }
        McSlimeMod.LOGGER.info("[BELL] {}: lit {}", when, is);
        if (!is.equals(should)) stop(when + ": lit should be " + should);
    }

    private static void stop(String why) {
        McSlimeMod.LOGGER.error("[BELL] STOPPED: {}", why);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[BELL] {}", msg.getString()));
    }
}
