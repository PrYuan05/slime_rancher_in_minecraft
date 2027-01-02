package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthJarBlock;
import com.pryuan.mcslime.block.WaterworksGateBlock;
import com.pryuan.mcslime.client.exploration.ExplorationClientState;
import com.pryuan.mcslime.client.render.RainbowFlames;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * MCSLIME_CAPTURE_STAGE=labyrinth_guest: a second window that joins the one of MCSLIME_CAPTURE_STAGE=labyrinth_map with MCSLIME_MAP_PART=two, on this
 * computer only. It looks at what its own world shows when the other player works something, walks and presses by itself where it is put for that, and
 * leaves and comes back once. Its lines are [GUEST]; the other window puts it where it has to be and is the one that ends the run.
 */
final class LabyrinthGuestStage {
    private LabyrinthGuestStage() {}

    static final int PORT = 25599;
    /** What tells it to leave and come back, among the flags every player gets. */
    static final String LEAVE = "test:guest_leaves";
    static final BlockPos STEEL = new BlockPos(-256, 77, 228), LOW_BELL = new BlockPos(63, 67, -57), BELL = new BlockPos(63, 78, -57), BUTTON = new BlockPos(62, 79, -50);

    /** Seen once each of its moments has come, in their order. */
    private static final class Want {
        final String name;
        final BooleanSupplier[] moments;
        int at;

        Want(String name, BooleanSupplier... moments) {
            this.name = name;
            this.moments = moments;
        }
    }

    private static final List<Want> WANTS = new ArrayList<>();
    private static Minecraft mc;
    private static int ticks, tried = -1000, left = -1, passed;
    private static boolean in, back;
    private static double high;

    private static BlockState at(BlockPos p) { return mc.level.getBlockState(p); }

    private static boolean walks(double x, double y, double z) { return mc.level.noBlockCollision(mc.player, new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3)); }

    private static boolean near(BlockPos p, double far) { return mc.player.position().distanceTo(Vec3.atCenterOf(p)) < far; }

    private static boolean labyrinth() { return mc.level.dimension() == LabyrinthDimension.LEVEL; }

    private static void wants() {
        WANTS.add(new Want("comes into the labyrinth through the gate", () -> !labyrinth(), LabyrinthGuestStage::labyrinth));
        WANTS.add(new Want("sees the other player there", () -> labyrinth() && mc.level.players().stream().anyMatch(o -> o != mc.player && o.distanceTo(mc.player) < 64)));
        WANTS.add(new Want("sees the statue's door open when the other one feeds the statue", () -> labyrinth() && near(new BlockPos(379, 93, 53), 16) && !walks(379.5, 93.6, 53.5), () -> walks(379.5, 93.6, 53.5)));
        WANTS.add(new Want("walks up to the steel gate, which opens, and through it", () -> labyrinth() && near(STEEL, 14) && at(STEEL).getBlock() instanceof WaterworksGateBlock && at(STEEL).getValue(WaterworksGateBlock.GATE) == LabyrinthCopperGateBlock.Gate.SHUT,
                () -> at(STEEL).getValue(WaterworksGateBlock.GATE) == LabyrinthCopperGateBlock.Gate.OPEN, () -> near(STEEL, 14) && mc.player.getX() < -258.5));
        WANTS.add(new Want("presses the button, and the golden bell comes up", () -> labyrinth() && near(BUTTON, 6) && at(LOW_BELL).getBlock() instanceof LabyrinthBigBellBlock, () -> at(BELL).getBlock() instanceof LabyrinthBigBellBlock && !(at(LOW_BELL).getBlock() instanceof LabyrinthBigBellBlock)));
        WANTS.add(new Want("knows of the bell the other one rings", () -> ExplorationClientState.isUnlocked("harmonizer:gold"), () -> at(BELL).getValueOrElse(LabyrinthBigBellBlock.ACTIVE, false)));
        WANTS.add(new Want("knows of the map device the other one turns on", () -> ExplorationClientState.isUnlocked("node:laby_hub")));
        WANTS.add(new Want("breaks a jar", () -> jar() != null && !at(jar()).getValue(LabyrinthJarBlock.BROKEN), () -> jar() != null && at(jar()).getValue(LabyrinthJarBlock.BROKEN)));
        WANTS.add(new Want("rides the sinking platform down", () -> { high = Math.max(near(new BlockPos(-99, 126, -37), 8) ? mc.player.getY() : 0, high); return high > 126.5; }, () -> near(new BlockPos(-99, 118, -37), 8) && mc.player.getY() < 118.6 && mc.player.onGround()));
        WANTS.add(new Want("sees the rainbow flames while its zone is disrupted, and not after", () -> !RainbowFlames.burning().isEmpty(), () -> RainbowFlames.burning().isEmpty()));
        WANTS.add(new Want("is in the battle with the other one", () -> labyrinth() && near(new BlockPos(60, 114, -540), 60) && bars() > 0, () -> bars() == 0));
        WANTS.add(new Want("leaves, comes back and finds all as it was", () -> back && in && labyrinth(), () -> ExplorationClientState.isUnlocked("harmonizer:gold") && ExplorationClientState.isUnlocked("node:laby_hub")));
    }

    /** How many boss bars it shows; the game keeps them to itself. */
    private static int bars() {
        try {
            var f = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
            f.setAccessible(true);
            return ((java.util.Map<?, ?>) f.get(mc.gui.hud.getBossOverlay())).size();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BlockPos jar() {
        for (BlockPos b : BlockPos.betweenClosed(mc.player.blockPosition().offset(-2, -1, -2), mc.player.blockPosition().offset(2, 1, 2))) if (at(b).getBlock() instanceof LabyrinthJarBlock) return b.immutable();
        return null;
    }

    static void tick(Minecraft client) {
        mc = client;
        ticks++;
        if (WANTS.isEmpty()) {
            wants();
            mc.getWindow().setWindowed(1280, 720);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
        }
        if (mc.level == null || mc.player == null) {
            in = false;
            if (left >= 0 && ticks - left > 40 && mc.gui.screen() instanceof TitleScreen || left < 0 && mc.gui.screen() instanceof TitleScreen && ticks - tried > 100 || mc.gui.screen() instanceof DisconnectedScreen && ticks - tried > 100) {
                if (passed > 0 && left < 0) { end(); return; }   // the other window has ended the run
                tried = ticks;
                if (left >= 0) { left = -1; back = true; }
                ServerData to = new ServerData("labyrinth", "127.0.0.1:" + PORT, ServerData.Type.OTHER);
                McSlimeMod.LOGGER.info("[GUEST] joins");
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(to.ip), to, false, null);
            }
            return;
        }
        if (!in) McSlimeMod.LOGGER.info("[GUEST] is in, at {} in {}", mc.player.blockPosition().toShortString(), mc.level.dimension().identifier());
        in = true;
        if (mc.gui.screen() != null && ticks % 20 == 0) mc.gui.setScreen(null);
        acts();
        for (Want w : WANTS) while (w.at < w.moments.length && w.moments[w.at].getAsBoolean()) if (++w.at == w.moments.length) {
            passed++;
            McSlimeMod.LOGGER.info("[GUEST] PASS {}", w.name);
            Screenshot.grab(mc.gameDirectory, "labyrinth_guest_%02d.png".formatted(WANTS.indexOf(w) + 1), mc.gameRenderer.mainRenderTarget(), 1, m -> {});
        }
        if (!back && left < 0 && ExplorationClientState.isUnlocked(LEAVE)) {
            left = ticks;
            McSlimeMod.LOGGER.info("[GUEST] leaves at {}", mc.player.blockPosition().toShortString());
            mc.disconnectFromWorld(Component.literal("guest leaves"));
        }
    }

    /** What it does by its own hands and feet, through the same calls as the mouse and the keys. */
    private static void acts() {
        boolean walk = labyrinth() && mc.player.getY() < 80 && Math.abs(mc.player.getZ() - 228.5) < 2 && mc.player.getX() < -240 && mc.player.getX() > -259.5;
        mc.options.keyUp.setDown(walk);
        if (!labyrinth() || ticks % 20 != 0) return;
        if (near(BUTTON, 3.5) && at(LOW_BELL).getBlock() instanceof LabyrinthBigBellBlock) mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(BUTTON), Direction.UP, BUTTON, false));
        BlockPos jar = jar();
        if (jar != null && !at(jar).getValue(LabyrinthJarBlock.BROKEN)) mc.gameMode.startDestroyBlock(jar, Direction.UP);
    }

    private static void end() {
        WANTS.stream().filter(w -> w.at < w.moments.length).forEach(w -> McSlimeMod.LOGGER.info("[GUEST] FAIL {}: waits for moment {} of {}", w.name, w.at + 1, w.moments.length));
        McSlimeMod.LOGGER.info("[GUEST] END: {} PASS, {} FAIL", passed, WANTS.size() - passed);
        mc.stop();
    }
}
