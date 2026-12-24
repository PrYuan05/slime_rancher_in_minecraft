package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** A photo stage's pictures and films, taken one after the other. Each picture of a film is drawn while the game stands still (/tick freeze). */
final class ShotList {
    /** One picture, or {@code frames} of a film with so many ticks between two; {@code at} each frame the server may do something first. */
    record Shot(String name, int ready, int frames, int ticks, CameraType camera, boolean hud, Consumer<IntegratedServer> first, Film at) {
        Shot(String name, Consumer<IntegratedServer> first) {
            this(name, 25, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
        }

        /** A picture for which more has to be ready first: the light is worked out once more too. */
        static Shot late(String name, int ready, Consumer<IntegratedServer> first) {
            return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
        }
    }

    interface Film {
        void at(IntegratedServer server, int frame);
    }

    private final String prefix;
    private final List<Shot> shots;
    private int next, waited, frame;
    private boolean started, inventory, still, stepping;
    /** Whether the server has done what comes first for this picture: after the world opens it can be busy for most of a minute, while the window goes on. */
    private volatile boolean placed;
    /** How many frames were drawn; and when the ticks of this picture were over (-1: not yet). */
    private long frames, drawn = -1;

    ShotList(String prefix, Shot... shots) {
        this.prefix = prefix;
        this.shots = List.of(shots);
    }

    void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now < 5 || mc.level == null || mc.player == null) return;
        if (!started) {
            started = true;
            mc.getWindow().setWindowed(1708, 960);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(TutorialSteps.NONE);
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> frames++);
        }
        if (next == shots.size()) {
            if (waited++ == 20) mc.stop();
            return;
        }
        if (!inventory && mc.gui.screen() != null) return;       // on the way there
        Shot s = shots.get(next);
        if (waited == 0) {
            mc.options.setCameraType(s.camera);
            if (mc.gui.hud.isHidden() == s.hud) mc.gui.hud.toggle();
            placed = false;
            server.execute(() -> {
                try {
                    s.first.accept(server);
                } finally {
                    placed = true;
                }
            });
            waited = 1;
            return;
        }
        if (!still && !(placed && arrived(mc, server))) return;
        if (waited == 30 && s.ready >= 60) server.execute(() -> relight(server.overworld(), player(server).blockPosition()));   // the light is worked out once more with the player there
        if (waited == 45 && s.ready >= 60) relight(mc.level, mc.player.blockPosition());
        if (waited == s.ready - 15 && s.name.endsWith("inventory")) {
            inventory = true;
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }
        if (waited < s.ready) { waited++; return; }
        if (s.frames > 1) { film(mc, server, s); return; }
        save(mc, s.name);
        next++;
        waited = 0;
    }

    /** Whether the player in the window is where the server has put it. */
    private static boolean arrived(Minecraft mc, IntegratedServer server) {
        ServerPlayer there = player(server);
        return mc.level.dimension() == there.level().dimension() && mc.player.position().distanceToSqr(there.position()) < 16;
    }

    /** Holds the game, then for every picture: its ticks, two frames drawn, the picture. */
    private void film(Minecraft mc, IntegratedServer server, Shot s) {
        if (!still) {
            still = true;
            server.execute(() -> run(server, "tick freeze"));
        } else if (!stepping) {
            if (!mc.level.tickRateManager().isFrozen() || mc.level.tickRateManager().runsNormally()) return;   // not standing still yet
            int now = frame;
            stepping = true;
            server.execute(() -> {
                s.at.at(server, now);
                run(server, "tick step " + s.ticks);
            });
        } else if (drawn < 0) {
            if (mc.level.tickRateManager().runsNormally()) drawn = frames + 2 * s.ticks;
        } else if (frames >= drawn + 2 && !mc.level.tickRateManager().runsNormally()) {
            save(mc, "%s_%03d".formatted(s.name, frame));
            stepping = false;
            drawn = -1;
            if (++frame < s.frames) return;
            server.execute(() -> run(server, "tick unfreeze"));
            still = false;
            frame = waited = 0;
            next++;
        }
    }

    private void save(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, prefix + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[SHOTS] {}", msg.getString()));
    }

    private static void relight(Level level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-14, -4, -14), at.offset(14, 10, 14))) if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    static void run(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    /** Puts the player's eye there, flying, and lets it look at a place. */
    static void look(IntegratedServer server, Vec3 eye, Vec3 at) {
        ServerPlayer p = player(server);
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(server.overworld(), eye.x, eye.y - 1.62D, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }
}
