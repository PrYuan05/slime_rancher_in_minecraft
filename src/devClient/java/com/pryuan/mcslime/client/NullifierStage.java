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
 * closed, open with a Nullifier put down beside it, and closed again without; the Nullifier in the hand and in the inventory. Shots nullifier_*.png, log lines [NULLIFIER].
 */
final class NullifierStage {
    private NullifierStage() {}

    private static int waited;
    private static BlockPos wall, placed;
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
        if (t == 170) server.execute(() -> gigi(server));   // now that the hall is there: from a side where nothing stands before Gigi
        if (t == 200) shot(mc, "nullifier_1_gigi");
        if (t == 205) server.execute(() -> give(server));
        if (t == 210) hud(mc, true);
        if (t == 235) shot(mc, "nullifier_2_in_hand");
        if (t == 236) server.execute(() -> openFloor(server));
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
        if (t == 432) server.execute(() -> {
            ServerLevel lab = player(server).level();
            int all = mechs(MechKind.UNSTABLE_WALL).size();
            if (lab.getBlockState(placed).is(com.pryuan.mcslime.registry.McSlimeBlocks.NULLIFIER.get()) && openBlocks(lab) == all) return;
            McSlimeMod.LOGGER.error("[NULLIFIER] STOPPED: {} stands at {}, {} of {} wall blocks open", lab.getBlockState(placed), placed.toShortString(), openBlocks(lab), all);
            mc.execute(mc::stop);
        });
        if (t == 434) shot(mc, "nullifier_7_opening");
        if (t == 440) server.execute(() -> toWall(server, 5.0D));
        if (t == 480) shot(mc, "nullifier_8_open");
        if (t == 485) { hud(mc, false); server.execute(() -> close(server)); }
        if (t == 505) shot(mc, "nullifier_9_placed");
        if (t == 507) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); server.execute(() -> inTheGap(server)); }
        if (t == 527) shot(mc, "nullifier_9b_in_the_gap");
        if (t == 530) { mc.options.setCameraType(CameraType.FIRST_PERSON); hud(mc, true); server.execute(() -> { toWall(server, 5.0D); take(server); }); }
        if (t == 565) shot(mc, "nullifier_10_closed_again");
        if (t == 575) mc.stop();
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
        BlockPos g = new BlockPos(m.x(), m.y(), m.z());
        ServerLevel lab = server.getLevel(LabyrinthDimension.LEVEL);
        Vec3 way = new Vec3(0, 0, 1);
        if (lab.isLoaded(g)) for (Direction d : Direction.Plane.HORIZONTAL) if (clear(lab, g, d, 4)) { way = d.getUnitVec3(); break; }
        look(p, at.add(way.scale(3.0D)).add(0, 0.4D, 0), at);
    }

    /** Nothing but air over the next {@code n} blocks, as high as a player. */
    private static boolean clear(ServerLevel lab, BlockPos feet, Direction d, int n) {
        for (int i = 1; i <= n; i++) if (!lab.getBlockState(feet.relative(d, i)).isAir() || !lab.getBlockState(feet.relative(d, i).above()).isAir()) return false;
        return true;
    }

    /** The nearest place in Gigi's hall with room before and behind the player for the camera. */
    private static void openFloor(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        Mech m = mechs(MechKind.GIGI).getFirst();
        BlockPos g = new BlockPos(m.x(), m.y(), m.z());
        for (BlockPos at : BlockPos.withinManhattan(g, 14)) {
            if (at.getY() != g.getY() || at.distSqr(g) < 25 || !lab.getBlockState(at).isAir() || !lab.getBlockState(at.above()).isAir() || !lab.getBlockState(at.below()).isSolidRender()) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) if (clear(lab, at, d, 5) && clear(lab, at, d.getOpposite(), 5)) {
                Vec3 eye = Vec3.atBottomCenterOf(at).add(0, 1.62D, 0);
                look(p, eye, eye.add(d.getUnitVec3().scale(5)));
                McSlimeMod.LOGGER.info("[NULLIFIER] carried at {} facing {}", at.toShortString(), d);
                return;
            }
        }
        McSlimeMod.LOGGER.info("[NULLIFIER] no open floor near Gigi");
    }

    /** A first talk with Gigi, three Prisma Plorts to her, then a Nullifier in hand. */
    private static void give(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        var near = lab.getEntitiesOfClass(com.pryuan.mcslime.entity.npc.GigiEntity.class, p.getBoundingBox().inflate(8));
        McSlimeMod.LOGGER.info("[NULLIFIER] {} Gigi here", near.size());
        var data = com.pryuan.mcslime.progression.ProgressionSavedData.get(lab);
        for (int i = 0; i < 2 && !near.isEmpty(); i++) near.getFirst().interactWithPlayer(lab, p, new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 3), data);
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

    private static long openBlocks(ServerLevel lab) {
        return mechs(MechKind.UNSTABLE_WALL).stream().map(m -> lab.getBlockState(new BlockPos(m.x(), m.y(), m.z())))
                .filter(s -> s.getBlock() instanceof UnstableWallBlock && s.getValue(UnstableWallBlock.OPEN)).count();
    }

    /** As a right click would, on the lowest block at one side of the wall's outer layer (it is two thick): the Nullifier stands before it, out of the way. */
    private static void use(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        Direction face = Direction.getApproximateNearest(out);
        Mech c = mechs(MechKind.UNSTABLE_WALL).stream().filter(m -> lab.getBlockState(new BlockPos(m.x(), m.y(), m.z()).relative(face)).isAir())
                .min(java.util.Comparator.comparingInt((Mech m) -> m.y()).thenComparingInt(m -> m.x() + m.z())).orElseThrow();
        BlockPos at = new BlockPos(c.x(), c.y(), c.z());
        placed = at.relative(face);
        ItemStack held = p.getMainHandItem();
        var result = held.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(face.getUnitVec3().scale(0.5D)), face, at, false)));
        McSlimeMod.LOGGER.info("[NULLIFIER] put down at {} ({}): {}, {} of {} wall blocks open", placed.toShortString(), lab.getBlockState(placed).getBlock(), result, openBlocks(lab), mechs(MechKind.UNSTABLE_WALL).size());
    }

    private static void close(IntegratedServer server) {
        Vec3 at = Vec3.atCenterOf(placed);
        look(player(server), at.add(out.scale(2.2D)).add(0, 0.9D, 0), at);
    }

    /** On the floor where the wall stands when it is closed, looking on into the vault. */
    private static void inTheGap(IntegratedServer server) {
        List<Mech> cells = mechs(MechKind.UNSTABLE_WALL);
        Vec3 eye = new Vec3(cells.stream().mapToInt(Mech::x).average().orElseThrow() + 0.5D, cells.stream().mapToInt(Mech::y).min().orElseThrow() + 1.62D, cells.stream().mapToInt(Mech::z).average().orElseThrow() + 0.5D);
        look(player(server), eye, eye.subtract(out.scale(5.0D)));
    }

    private static void take(IntegratedServer server) {
        ServerLevel lab = player(server).level();
        if (lab.getBlockState(placed).is(com.pryuan.mcslime.registry.McSlimeBlocks.NULLIFIER.get())) lab.destroyBlock(placed, true);
        McSlimeMod.LOGGER.info("[NULLIFIER] taken away: {} wall blocks open", openBlocks(lab));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[NULLIFIER] {}", msg.getString()));
    }
}
