package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.NullifierBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=nullifier_look: the Nullifier's looks in the real vault room. One stands idle out on the floor (front, askew, from
 * above, 8 blocks off, with a player beside it), then one beside the unstable wall opens it: near, 16 pictures over one turn of its ring,
 * 8 blocks off; at last in the hand from both sides and in the inventory. Shots nlook_*.png, log lines [NLOOK].
 */
final class NullifierLookStage {
    private NullifierLookStage() {}

    private static int waited;
    private static BlockPos idle, lit;
    private static Vec3 out, side, mid;
    private static boolean inventory;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || !inventory && mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hud(mc, false);
            mc.options.fov().set(70);
            server.execute(() -> { player(server).setGameMode(GameType.CREATIVE); player(server).getInventory().clearContent(); toWall(server); });
        }
        if (t == 170) server.execute(() -> { toWall(server); putDown(server); });
        if (t == 190) server.execute(() -> at(server, idle, 2.6D, 0.9D, 0.0D));
        if (t == 230) shot(mc, "nlook_01_idle_front");
        if (t == 232) server.execute(() -> at(server, idle, 1.9D, 1.3D, 1.7D));
        if (t == 260) shot(mc, "nlook_02_idle_askew");
        if (t == 262) server.execute(() -> at(server, idle, 0.9D, 2.6D, 0.6D));
        if (t == 290) shot(mc, "nlook_03_idle_from_above");
        if (t == 292) server.execute(() -> at(server, idle, 6.0D, 1.2D, -2.0D));
        if (t == 320) shot(mc, "nlook_04_idle_from_afar");
        if (t == 322) server.execute(() -> open(server));
        if (t == 324) server.execute(() -> at(server, lit, 2.6D, 0.9D, 0.0D));
        if (t == 362) shot(mc, "nlook_05_working_front");
        if (t == 364) server.execute(() -> at(server, lit, 1.9D, 1.3D, 1.7D));
        if (t >= 400 && t < 480 && (t - 400) % 5 == 0) shot(mc, "nlook_06_turn_%02d".formatted((t - 400) / 5));
        if (t == 482) server.execute(() -> at(server, lit, 0.9D, 2.6D, 0.6D));
        if (t == 512) shot(mc, "nlook_07_working_from_above");
        if (t == 514) server.execute(() -> at(server, lit, 6.0D, 1.4D, 2.5D));
        if (t == 545) shot(mc, "nlook_08_working_and_the_open_wall");
        if (t == 547) server.execute(() -> beside(server));
        if (t == 548) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 575) shot(mc, "nlook_09_with_a_player");
        if (t == 577) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hud(mc, true);
            server.execute(() -> { at(server, idle, 3.4D, 1.2D, 1.2D); hold(server); });
        }
        if (t == 610) shot(mc, "nlook_10_in_hand");
        if (t == 612) { hud(mc, false); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
        if (t == 630) shot(mc, "nlook_11_carried_front");
        if (t == 632) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 650) shot(mc, "nlook_12_carried_back");
        if (t == 652) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hud(mc, true);
            server.execute(() -> player(server).setGameMode(GameType.SURVIVAL));   // in creative the other inventory opens
        }
        if (t == 665) { inventory = true; mc.gui.setScreen(new InventoryScreen(mc.player)); }
        if (t == 680) shot(mc, "nlook_13_inventory");
        if (t == 685) mc.stop();
    }

    private static void hud(Minecraft mc, boolean shown) { if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle(); }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void look(ServerPlayer p, Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(p.level().getServer().getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62D, eye.z, Set.of(),
                (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** Before the middle of the vault's unstable wall, on whichever side has more room. */
    private static void toWall(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = server.getLevel(LabyrinthDimension.LEVEL);
        List<Mech> cells = LabyrinthLayout.get().mechs().stream().filter(m -> m.kind() == MechKind.UNSTABLE_WALL).toList();
        mid = new Vec3(cells.stream().mapToInt(Mech::x).average().orElseThrow() + 0.5D, cells.stream().mapToInt(Mech::y).average().orElseThrow() + 0.5D, cells.stream().mapToInt(Mech::z).average().orElseThrow() + 0.5D);
        boolean acrossX = cells.stream().mapToInt(Mech::x).distinct().count() < cells.stream().mapToInt(Mech::z).distinct().count();
        int best = -1;
        for (int s : new int[]{1, -1}) {
            Vec3 way = acrossX ? new Vec3(s, 0, 0) : new Vec3(0, 0, s);
            int open = 0;
            while (open < 12 && lab.isLoaded(BlockPos.containing(mid)) && !lab.getBlockState(BlockPos.containing(mid.add(way.scale(open + 2)))).isSolidRender()) open++;
            if (open > best) { best = open; out = way; }
        }
        side = new Vec3(-out.z, 0, out.x);
        McSlimeMod.LOGGER.info("[NLOOK] wall round {}, {} blocks of room to {}", mid, best, out);
        look(p, mid.add(out.scale(5.0D)), mid);
    }

    /** The cell over the floor under {@code at}. */
    private static BlockPos floor(ServerLevel lab, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        while (p.getY() > lab.getMinY() && lab.getBlockState(p.below()).getCollisionShape(lab, p.below()).isEmpty()) p.move(Direction.DOWN);
        return p.immutable();
    }

    /** One idle, five blocks before the wall, its front to where the camera will be. */
    private static void putDown(IntegratedServer server) {
        ServerLevel lab = server.getLevel(LabyrinthDimension.LEVEL);
        idle = floor(lab, mid.add(out.scale(5.0D)).add(side.scale(-1.0D)));
        lab.setBlock(idle, McSlimeBlocks.NULLIFIER.get().defaultBlockState().setValue(NullifierBlock.FACING, Direction.getApproximateNearest(out)), 3);
        McSlimeMod.LOGGER.info("[NLOOK] idle at {}: {}, over it {}", idle.toShortString(), lab.getBlockState(idle), lab.getBlockState(idle.above()));
    }

    /** One beside the wall: it opens. */
    private static void open(IntegratedServer server) {
        ServerLevel lab = server.getLevel(LabyrinthDimension.LEVEL);
        lit = floor(lab, mid.add(out.scale(1.6D)).add(side.scale(1.0D)));
        lab.setBlock(lit, McSlimeBlocks.NULLIFIER.get().defaultBlockState().setValue(NullifierBlock.FACING, Direction.getApproximateNearest(out)), 3);
        McSlimeMod.LOGGER.info("[NLOOK] working at {}: {}", lit.toShortString(), lab.getBlockState(lit));
    }

    /** The eye so far out before the Nullifier, so high over its floor and so far to the side; it looks at its middle. */
    private static void at(IntegratedServer server, BlockPos pos, double far, double high, double aside) {
        Vec3 foot = Vec3.atBottomCenterOf(pos);
        look(player(server), foot.add(out.scale(far)).add(side.scale(aside)).add(0, high, 0), foot.add(0, 0.95D, 0));
    }

    /** The player on the floor beside the working one, looking at the opened wall. */
    private static void beside(IntegratedServer server) {
        Vec3 foot = Vec3.atBottomCenterOf(lit).add(side.scale(-1.6D)).add(out.scale(0.6D)).add(0, 1.62D, 0);
        look(player(server), foot, foot.subtract(out.scale(5.0D)).add(side.scale(1.2D)).add(0, -0.4D, 0));
    }

    private static void hold(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(McSlimeItems.NULLIFIER.get()));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[NLOOK] {}", msg.getString()));
    }
}
