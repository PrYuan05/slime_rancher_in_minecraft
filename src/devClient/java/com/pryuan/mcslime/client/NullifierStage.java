package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.UnstableWallBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=nullifier: Gigi, who gives its blueprint for 3 Prisma Plorts, and the real vault's unstable wall
 * before and after the Nullifier is used on it; the Nullifier in the hand and in the inventory. Shots nullifier_*.png, log lines [NULLIFIER].
 */
final class NullifierStage {
    private NullifierStage() {}

    private static int waited;
    private static BlockPos wall;
    private static Vec3 out;
    private static boolean inventory;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || !inventory && mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hud(mc, false);
            mc.options.fov().set(70);
            server.execute(() -> gigi(server));
        }
        if (t == 200) shot(mc, "nullifier_1_gigi");
        if (t == 205) server.execute(() -> give(server));
        if (t == 210) hud(mc, true);
        if (t == 235) shot(mc, "nullifier_2_in_hand");
        if (t == 237) { hud(mc, false); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
        if (t == 250) shot(mc, "nullifier_3_carried_front");
        if (t == 252) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 265) shot(mc, "nullifier_4_carried_back");
        if (t == 267) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hud(mc, true);
            server.execute(() -> player(server).setGameMode(GameType.SURVIVAL));   // in creative the other inventory opens
        }
        if (t == 280) { inventory = true; mc.gui.setScreen(new InventoryScreen(mc.player)); }
        if (t == 295) shot(mc, "nullifier_5_inventory");
        if (t == 297) {
            mc.gui.setScreen(null);
            inventory = false;
            server.execute(() -> { player(server).setGameMode(GameType.CREATIVE); toWall(server, 5.0D); });
        }
        if (t == 390) server.execute(() -> toWall(server, 5.0D));
        if (t == 410) shot(mc, "nullifier_6_wall");
        if (t == 415) server.execute(() -> toWall(server, 3.0D));
        if (t == 430) server.execute(() -> use(server));
        if (t == 434) shot(mc, "nullifier_7_dissolving");
        if (t == 440) server.execute(() -> toWall(server, 5.0D));
        if (t == 480) shot(mc, "nullifier_8_open");
        if (t == 490) mc.stop();
    }

    private static void hud(Minecraft mc, boolean shown) { if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle(); }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static List<Mech> mechs(MechKind kind) { return LabyrinthLayout.get().mechs().stream().filter(m -> m.kind() == kind).toList(); }

    private static void look(ServerPlayer p, Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(p.level().getServer().getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62D, eye.z, Set.of(),
                (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    private static void gigi(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        Mech m = mechs(MechKind.GIGI).getFirst();
        Vec3 at = new Vec3(m.x() + 0.5D, m.y() + 1.2D, m.z() + 0.5D);
        look(p, at.add(0.4D, 0.4D, 3.2D), at);
    }

    /** Three Prisma Plorts to Gigi, then a Nullifier in hand. */
    private static void give(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        var near = lab.getEntitiesOfClass(com.pryuan.mcslime.entity.npc.GigiEntity.class, p.getBoundingBox().inflate(8));
        McSlimeMod.LOGGER.info("[NULLIFIER] {} Gigi here", near.size());
        if (!near.isEmpty()) near.getFirst().interactWithPlayer(lab, p, new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 3));
        McSlimeMod.LOGGER.info("[NULLIFIER] blueprint unlocked: {}", com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(lab, com.pryuan.mcslime.entity.npc.GigiEntity.FLAG_NULLIFIER_UNLOCKED));
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(McSlimeItems.NULLIFIER.get()));
    }

    /** Before the middle of the vault's unstable wall, on whichever side is open. */
    private static void toWall(IntegratedServer server, double far) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        List<Mech> cells = mechs(MechKind.UNSTABLE_WALL);
        double x = cells.stream().mapToInt(Mech::x).average().orElseThrow() + 0.5D, y = cells.stream().mapToInt(Mech::y).average().orElseThrow() + 0.5D,
                z = cells.stream().mapToInt(Mech::z).average().orElseThrow() + 0.5D;
        long xs = cells.stream().mapToInt(Mech::x).distinct().count(), zs = cells.stream().mapToInt(Mech::z).distinct().count();
        Vec3 mid = new Vec3(x, y, z);
        Mech c = cells.stream().min(java.util.Comparator.comparingDouble(m -> mid.distanceToSqr(m.x() + 0.5D, m.y() + 0.5D, m.z() + 0.5D))).orElseThrow();
        wall = new BlockPos(c.x(), c.y(), c.z());
        if (out == null && lab.isLoaded(wall)) {
            int best = -1;
            for (int s : new int[]{1, -1}) {
                Vec3 way = xs < zs ? new Vec3(s, 0, 0) : new Vec3(0, 0, s);
                int open = 0;
                while (open < 8 && !lab.getBlockState(BlockPos.containing(mid.add(way.scale(open + 1)))).isSolidRender()) open++;
                McSlimeMod.LOGGER.info("[NULLIFIER] {} blocks open to {}", open, way);
                if (open > best) { best = open; out = way; }
            }
        }
        Vec3 way = out != null ? out : xs < zs ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1);
        look(p, mid.add(way.scale(far)), mid);
    }

    private static void use(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        long before = mechs(MechKind.UNSTABLE_WALL).stream().filter(m -> lab.getBlockState(new BlockPos(m.x(), m.y(), m.z())).getBlock() instanceof UnstableWallBlock).count();
        ItemStack held = p.getMainHandItem();
        var result = held.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(wall), Direction.UP, wall, false)));
        long after = mechs(MechKind.UNSTABLE_WALL).stream().filter(m -> lab.getBlockState(new BlockPos(m.x(), m.y(), m.z())).getBlock() instanceof UnstableWallBlock).count();
        McSlimeMod.LOGGER.info("[NULLIFIER] used {} on the wall: {}, {} blocks before, {} after, {} left in hand", held.getHoverName().getString(), result, before, after, held.getCount());
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[NULLIFIER] {}", msg.getString()));
    }
}
