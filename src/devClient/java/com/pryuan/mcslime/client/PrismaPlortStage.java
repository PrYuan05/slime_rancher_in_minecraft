package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.world.labyrinth.LabyrinthForage;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import com.pryuan.mcslime.world.labyrinth.spawn.GroundScanPointSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=prisma_plort: the whole way to a Prisma Plort in the real Waterworks during a disruption. Picks
 * its crops with the Vacpack, feeds a Pink slime, takes up its plorts, waits for an unstable portal to turn up by itself
 * and walks into it. Shots prisma_plort_*.png, log lines [PRISMA].
 */
final class PrismaPlortStage {
    private PrismaPlortStage() {}

    private static volatile BlockPos crop, portal;
    private static volatile BaseSlimeEntity slime;
    private static volatile int portalSeen = -1;
    private static int portalShot = -1, waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        // the trip into the Labyrinth takes as long as it takes: the clock stands still until the player sees it
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            server.execute(() -> arrive(server));
        }
        if (t == 260) server.execute(() -> standByCrop(server));
        if (t == 300) server.execute(() -> pick(server));
        if (t == 310) shot(mc, "prisma_plort_1_food");
        if (t == 315) server.execute(() -> feed(server));
        if (t == 365) shot(mc, "prisma_plort_2_plorts");
        if (t == 370) server.execute(() -> take(server));
        if (t == 380) shot(mc, "prisma_plort_3_carried");
        if (t < 390) return;
        if (portalSeen < 0 && t % 10 == 0) server.execute(() -> look(server, t));
        if (portalSeen >= 0 && portalShot < 0) portalShot = t;
        if (portalShot >= 0) {
            if (t == portalShot + 1 || t == portalShot + 40) server.execute(() -> facePortal(server));
            if (t == portalShot + 60) shot(mc, "prisma_plort_4_portal");
            if (t == portalShot + 62) server.execute(() -> report(server, "just before"));
            if (t == portalShot + 64) server.execute(() -> cross(server));
            if (t == portalShot + 84) shot(mc, "prisma_plort_5_prisma");
            if (t == portalShot + 84) server.execute(() -> report(server, "crossed"));
            if (t == portalShot + 200) server.execute(() -> report(server, "later"));
            if (t == portalShot + 210) mc.stop();
        } else if (t > 1600) {
            McSlimeMod.LOGGER.error("[PRISMA] no portal turned up");
            mc.stop();
        }
    }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void arrive(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = server.getLevel(LabyrinthDimension.LEVEL);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        ProgressionSavedData.get(lab).setDisruptionState(true, RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier(), 4800);
        LabyrinthForage.Spot s = LabyrinthForage.get().stream()
                .filter(x -> x.zone() == LabyrinthZone.WATER && x.what().startsWith("slime_carrot_crop")).findFirst().orElseThrow();
        crop = new BlockPos(s.x(), s.y(), s.z());
        p.getInventory().clearContent();
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(lab, s.x() + 0.5, s.y() + 2.0, s.z() + 0.5, Set.of(), 0F, 60F, true);
        McSlimeMod.LOGGER.info("[PRISMA] crops at {}", crop);
    }

    private static void standByCrop(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        BlockPos stand = null;
        for (BlockPos q : BlockPos.withinManhattan(crop, 5)) {
            if (q.distManhattan(crop) >= 2 && lab.getBlockState(q).isAir() && GroundScanPointSource.isStandable(lab, q)) { stand = q.immutable(); break; }
        }
        if (stand == null) stand = crop.above();
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        lookAt(p, Vec3.atBottomCenterOf(stand), Vec3.atBottomCenterOf(crop));
        if (!p.getData(McSlimeAttachments.VACPACK_DATA).isEquipped()) {
            p.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
            VacpackItem.toggleEquip(p);
        }
    }

    private static void lookAt(ServerPlayer p, Vec3 feet, Vec3 at) {
        Vec3 d = at.subtract(feet.add(0, 1.62, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
    }

    /** Every ripe crop of the patch, with the Vacpack's own harvest. */
    private static void pick(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(crop.offset(-1, -1, -1), crop.offset(1, 1, 1))) {
            BlockState st = lab.getBlockState(q);
            if (!(st.getBlock() instanceof SlimeCropBlock)) continue;
            st = st.setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE);
            lab.setBlock(q, st, 3);
            if (n < 3 && VacpackItem.harvestBySuction(lab, p, q.immutable(), st)) n++;
        }
        McSlimeMod.LOGGER.info("[PRISMA] disrupted here {}, picked {} plants: {}", PrismaDisruptionManager.isDisruptedAt(lab, crop), n,
                p.getInventory().getItem(VacHotbar.FIRST));
    }

    private static void feed(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        slime = McSlimeEntities.getSlimeType(SlimeSpecies.PINK).create(lab, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        slime.setSpecies(SlimeSpecies.PINK);
        slime.setPos(crop.getX() + 0.5, crop.getY(), crop.getZ() + 0.5);
        slime.setNoAi(true);
        lab.addFreshEntity(slime);
        ItemStack food = p.getInventory().getItem(VacHotbar.FIRST);
        for (int i = 0; i < 4 && !food.isEmpty(); i++) {
            slime.setHunger(100);
            if (slime.feedItem(food, p)) food.shrink(1);
        }
        slime.spitPendingPlorts();
    }

    /** What the suction does with each drop, then the slime goes so it does not eat them. */
    private static void take(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        for (ItemEntity e : lab.getEntitiesOfClass(ItemEntity.class, new AABB(crop).inflate(6))) {
            ItemStack st = e.getItem();
            McSlimeMod.LOGGER.info("[PRISMA] drop {} unstable {}", st, PrismaDisruptionManager.isUnstable(st));
            if (VacHotbar.tryInsert(p, VacHotbar.entryOf(st), st.getCount(), PrismaDisruptionManager.expiryOf(st)) > 0) e.discard();
        }
        slime.discard();
    }

    private static void look(IntegratedServer server, int t) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        for (BlockPos q : BlockPos.withinManhattan(p.blockPosition(), 26)) {
            if (!lab.getBlockState(q).is(McSlimeBlocks.UNSTABLE_PORTAL.get()) || lab.getBlockState(q.below()).is(McSlimeBlocks.UNSTABLE_PORTAL.get())) continue;
            portal = q.immutable();
            McSlimeMod.LOGGER.info("[PRISMA] a portal turned up at {} after {} ticks, {} blocks away", portal, t - 390, Math.sqrt(p.distanceToSqr(Vec3.atBottomCenterOf(portal))));
            report(server, "before");
            portalSeen = t;
            return;
        }
    }

    /** From a free spot a few blocks off, so that the whole portal is in the picture. */
    private static void facePortal(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        Vec3 mid = Vec3.atBottomCenterOf(portal.above());
        for (BlockPos q : BlockPos.withinManhattan(portal, 6)) {
            Vec3 feet = Vec3.atBottomCenterOf(q);
            if (feet.distanceTo(mid) < 3.5D || !lab.getBlockState(q).isAir() || !lab.getBlockState(q.above()).isAir() || !GroundScanPointSource.isStandable(lab, q)) continue;
            if (lab.clip(new ClipContext(feet.add(0, 1.62, 0), mid, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
            lookAt(p, feet, mid);
            McSlimeMod.LOGGER.info("[PRISMA] looking at the portal from {}", q);
            return;
        }
        McSlimeMod.LOGGER.warn("[PRISMA] nowhere to look at the portal from");
    }

    private static void cross(IntegratedServer server) {
        ServerPlayer p = player(server);
        Vec3 c = Vec3.atBottomCenterOf(portal);
        p.connection.teleport(c.x, c.y, c.z, p.getYRot(), 20F);
    }

    private static void report(IntegratedServer server, String when) {
        ServerPlayer p = player(server);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (!st.isEmpty()) b.append(st).append(PrismaDisruptionManager.isUnstable(st) ? " (unstable), " : ", ");
        }
        McSlimeMod.LOGGER.info("[PRISMA] {}: portal there {}, inventory {}", when,
                p.level().getBlockState(portal).is(McSlimeBlocks.UNSTABLE_PORTAL.get()), b);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[PRISMA] {}", msg.getString()));
    }
}
