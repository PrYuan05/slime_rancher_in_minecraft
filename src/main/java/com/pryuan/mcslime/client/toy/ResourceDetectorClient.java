package com.pryuan.mcslime.client.toy;

import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.toy.ResourceDetector;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The local player's Resource Detector: while it is held in the main hand it locks onto the nearest charged resource
 * node ({@link ResourceDetector.Lock}), pings faster as you close in (the SR2 far / medium / close pings), draws a
 * dotted trail from the antenna toward the node and shows a small pointer with the node's resource under the
 * crosshair. Client only: every player locks on their own; a node someone else harvests drops the lock (CHARGED).
 */
public final class ResourceDetectorClient {
    private ResourceDetectorClient() {}

    private static final ResourceDetector.Lock LOCK = new ResourceDetector.Lock();
    private static int ticks, nextPing;
    private static boolean held;

    /**
     * "Holding" it, per the user's choice (B'): in the main hand, or stored in one of the equipped Vacpack's slots
     * (hotbar slots 6-9, more with the extra tank). Shooting it out empties the slot and drops the lock; vacuuming it
     * back starts a fresh search, which is SR2's "drop it and pick it back up to reset".
     */
    static boolean holding(Player player) {
        net.minecraft.world.item.Item detector = McSlimeItems.RESOURCE_DETECTOR.get();
        if (player.getMainHandItem().is(detector)) return true;
        var vac = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        if (!vac.isEquipped()) return false;
        var inv = player.getInventory();
        for (int i = com.pryuan.mcslime.vacpack.VacHotbar.firstVacSlot(vac); i <= com.pryuan.mcslime.vacpack.VacHotbar.LAST; i++) {
            if (inv.getItem(i).is(detector)) return true;
        }
        return false;
    }

    public static void onClientTick(Minecraft mc) {
        Player player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            if (player == null) {
                LOCK.reset();
                held = false;
            }
            return;
        }
        ticks++;
        boolean now = holding(player);
        if (!now) {
            if (held) LOCK.step(mc.level, player.position(), false);
            held = false;
            return;
        }
        // picking it up searches at once; then once a second
        if (!held || ticks % ResourceDetector.SEARCH_TICKS == 0) {
            ResourceDetector.Lock.Event e = LOCK.step(mc.level, player.getEyePosition(), true);
            if (e == ResourceDetector.Lock.Event.LOST) e = LOCK.step(mc.level, player.getEyePosition(), true);
            if (e == ResourceDetector.Lock.Event.LOCKED) {
                play(mc, McSlimeSounds.RESOURCE_DETECTOR_LOCK.get(), 0.7F);
                play(mc, McSlimeSounds.RESOURCE_DETECTOR_DISPLAY_TARGET.get(), 0.5F);
                nextPing = ticks + 20;
            }
        }
        held = true;
        BlockPos target = LOCK.target();
        if (target == null) return;
        Vec3 node = Vec3.atCenterOf(target).add(0.0D, 0.4D, 0.0D);
        double dist = node.distanceTo(player.getEyePosition());
        ResourceDetector.Ping ping = ResourceDetector.Ping.at(dist);
        if (ticks >= nextPing) {
            play(mc, switch (ping) {
                case FAR -> McSlimeSounds.RESOURCE_DETECTOR_PING_FAR.get();
                case MEDIUM -> McSlimeSounds.RESOURCE_DETECTOR_PING_MEDIUM.get();
                case CLOSE -> McSlimeSounds.RESOURCE_DETECTOR_PING_CLOSE.get();
            }, 0.55F);
            nextPing = ticks + ping.interval;
        }
        if (ticks % 3 == 0) trail(mc, player, node);
    }

    /** A few glow motes from the antenna toward the node, drifting along the line (the first 6 blocks of it). */
    private static void trail(Minecraft mc, Player player, Vec3 node) {
        Vec3 from = antenna(player);
        Vec3 dir = node.subtract(from);
        double len = dir.length();
        if (len < 0.5D) return;
        dir = dir.scale(1.0D / len);
        double reach = Math.min(6.0D, len);
        for (int i = 0; i < 2; i++) {
            double t = 0.4D + mc.level.getRandom().nextDouble() * reach;
            Vec3 p = from.add(dir.scale(t));
            mc.level.addParticle(McSlimeParticles.GLOW.get(), p.x, p.y, p.z, dir.x * 0.06D, dir.y * 0.06D, dir.z * 0.06D);
        }
    }

    /** About where the antenna ball sits in first person: in front of the main hand, a little up. */
    private static Vec3 antenna(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 0.35D : -0.35D;
        return player.getEyePosition().add(look.scale(0.6D)).add(right.scale(side)).add(0.0D, -0.15D, 0.0D);
    }

    private static void play(Minecraft mc, SoundEvent sound, float volume) {
        Player p = mc.player;
        mc.level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(), sound, SoundSource.PLAYERS, volume, 1.0F, false);
    }

    /** Under the crosshair: an arrow toward the node, its resource and the distance. */
    public static void render(GuiGraphicsExtractor gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        BlockPos target = LOCK.target();
        if (player == null || mc.level == null || target == null || !held || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        Vec3 node = Vec3.atCenterOf(target);
        Vec3 to = node.subtract(player.getEyePosition());
        int dist = (int) Math.round(to.length());
        // the node's bearing against where you face: 0 ahead, + to the right
        double yawTo = Math.toDegrees(Math.atan2(-to.x, to.z));
        double rel = net.minecraft.util.Mth.wrapDegrees(yawTo - player.getYRot());
        String arrow = arrow(rel, to.y, Math.hypot(to.x, to.z));

        int cx = gui.guiWidth() / 2, y = gui.guiHeight() / 2 + 14;
        int w = 64, x0 = cx - w / 2;
        gui.fill(x0, y, x0 + w, y + 20, 0x88101824);
        gui.fill(x0, y, x0 + 2, y + 20, 0xFFB7F23A);
        gui.text(mc.font, arrow, x0 + 6, y + 6, 0xFFB7F23A, true);
        Item res = ResourceDetector.resourceAt(mc.level, target);
        if (res != null) gui.item(new ItemStack(res), x0 + 18, y + 2);
        else gui.text(mc.font, "?", x0 + 23, y + 6, 0xFFFDE68A, true);
        gui.text(mc.font, Component.translatable("hud.mcslime.resource_detector.distance", dist), x0 + 38, y + 6, 0xFFFDE68A, true);
    }

    /** Eight-way arrow for a bearing (degrees, + right), or up / down when the node is mostly above or below. */
    static String arrow(double rel, double dy, double flat) {
        if (flat < 3.0D && Math.abs(dy) > 1.5D) return dy > 0 ? "↑" : "↓";
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        int i = Math.floorMod((int) Math.round(rel / 45.0D), 8);
        return arrows[i];
    }
}
