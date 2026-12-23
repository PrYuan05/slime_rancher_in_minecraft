package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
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
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=prisma_plort: the whole way to a Prisma Plort in the real Waterworks during a disruption. Picks
 * its crops with the Vacpack, feeds a Pink slime, takes up its plorts, waits for an unstable portal to turn up by itself
 * and walks into it; then hens and dropped food before and in a disruption, a teleporter refusing, and the vault's gate; last the unstable looks by day and by night on a lawn
 * over the Overworld (the Labyrinth has neither). Shots prisma_plort_*.png, log lines [PRISMA].
 */
final class PrismaPlortStage {
    private PrismaPlortStage() {}

    private static volatile BlockPos crop, portal, gate;
    private static String seen = "";
    private static volatile BaseSlimeEntity slime;
    private static volatile int portalSeen = -1;
    private static int portalShot = -1, waited;
    /** Off to the Overworld for the last pictures. */
    private static boolean away;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        // the trip into the Labyrinth takes as long as it takes: the clock stands still until the player sees it
        if (now > 50 && (mc.level == null || mc.level.dimension() != (away ? net.minecraft.world.level.Level.OVERWORLD : LabyrinthDimension.LEVEL) || mc.gui.screen() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            server.execute(() -> arrive(server));
        }
        if (t == 260) server.execute(() -> standByCrop(server));
        if (t >= 290 && !away) server.execute(() -> watch(server));
        if (t == 290) { hud(mc, false); server.execute(() -> byHand(server)); }
        if (t == 300 || t == 325) server.execute(() -> faceDrops(server));
        if (t == 335) shot(mc, "prisma_plort_1_food");
        if (t == 340) server.execute(() -> { take(server); pick(server); feed(server); });
        if (t == 350 || t == 375) server.execute(() -> faceDrops(server));
        if (t == 385) shot(mc, "prisma_plort_2_plorts_slime");
        if (t == 387) server.execute(() -> slime.discard());   // it stands in front of them, and would eat them
        if (t == 400) shot(mc, "prisma_plort_2_plorts");
        if (t == 405) { hud(mc, true); server.execute(() -> take(server)); }
        if (t == 425) shot(mc, "prisma_plort_3_carried");
        if (t < 430) return;
        if (portalSeen < 0 && t % 10 == 0) server.execute(() -> look(server, t));
        if (portalSeen >= 0 && portalShot < 0) portalShot = t;
        if (portalShot >= 0) {
            int u = t - portalShot;
            if (u == 1) hud(mc, false);
            if (u == 1 || u == 40) server.execute(() -> face(server, portal, "the portal"));
            if (u == 60) shot(mc, "prisma_plort_4_portal");
            if (u == 62) { hud(mc, true); server.execute(() -> report(server, "just before")); }
            if (u == 64) server.execute(() -> cross(server));
            if (u == 84) { shot(mc, "prisma_plort_5_prisma"); server.execute(() -> report(server, "crossed")); }
            if (u == 200) server.execute(() -> report(server, "later"));
            if (u == 201) { hud(mc, false); server.execute(() -> hens(server)); }
            if (u == 230) shot(mc, "prisma_plort_7_before");
            if (u == 232) server.execute(() -> disrupt(server, true));
            if (u == 275) shot(mc, "prisma_plort_8_turned");
            if (u == 277) { hud(mc, true); server.execute(() -> tryToTravel(server)); }
            if (u == 285) { shot(mc, "prisma_plort_9_no_travel"); server.execute(() -> report(server, "no travel")); }
            if (u == 301) server.execute(() -> toGate(server));
            if (u == 302) hud(mc, false);
            if (u == 440 || u == 470) server.execute(() -> face(server, gate, "the gate"));
            if (u == 500) shot(mc, "prisma_plort_6_gate");
            if (u == 505) { away = true; server.execute(() -> toLawn(server)); }
            if (u > 505) lawn(mc, server, u - 505);
        } else if (t > 1600) {
            McSlimeMod.LOGGER.error("[PRISMA] no portal turned up");
            mc.stop();
        }
    }

    private static final BlockPos LAWN = new BlockPos(0, 200, 0);

    /** The unstable looks by day and by night: the four of them on the ground, a hen beside an ordinary one, the Vacpack's cards. */
    private static void lawn(Minecraft mc, IntegratedServer server, int v) {
        if (v == 100) { hud(mc, false); time(server, 6000); server.execute(() -> fourOnTheGround(server)); }
        if (v == 140) { shot(mc, "prisma_plort_10_ground_day"); time(server, 18000); }
        if (v == 175) { shot(mc, "prisma_plort_11_ground_night"); time(server, 6000); server.execute(() -> twoHens(server)); }
        if (v == 210) { shot(mc, "prisma_plort_12_hens_day"); time(server, 18000); }
        if (v == 245) { shot(mc, "prisma_plort_13_hens_night"); time(server, 6000); }
        if (v == 247) { hud(mc, true); server.execute(() -> fourInThePack(server)); }
        for (int i = 0; i < 4; i++) {
            int card = i;
            if (v == 250 + 15 * i) server.execute(() -> select(server, card));
            if (v == 262 + 15 * i) shot(mc, "prisma_plort_14_card_" + (card + 1));
        }
        if (v == 315) mc.stop();
    }

    private static void time(IntegratedServer server, int time) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set " + time));
    }

    private static void toLawn(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel over = server.overworld();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
        for (BlockPos q : BlockPos.betweenClosed(LAWN.offset(-9, 0, -9), LAWN.offset(9, 0, 9)))
            over.setBlock(q, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        p.teleportTo(over, 0.5, LAWN.getY() + 1.0, 3.9, Set.of(), 180F, 32F, true);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    /** The four unstable looks, in their order: fruit, veggie, meat, plort. */
    private static ItemStack[] four(ServerLevel level) {
        ItemStack[] out = {new ItemStack(McSlimeItems.POGOFRUIT.get()), new ItemStack(McSlimeItems.SLIME_CARROT.get()),
                VacHotbar.toStack("chicken:" + SRChickenEntity.HEN_HEN, 1), new ItemStack(McSlimeItems.PINK_PLORT.get())};
        for (ItemStack st : out) PrismaDisruptionManager.markUnstable(st, level.getGameTime());
        return out;
    }

    private static void clearLawn(ServerLevel over) {
        for (net.minecraft.world.entity.Entity e : over.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(LAWN).inflate(9)))
            if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
    }

    private static void fourOnTheGround(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel over = p.level();
        clearLawn(over);
        ItemStack[] what = four(over);
        for (int i = 0; i < what.length; i++) {
            ItemEntity e = new ItemEntity(over, 0.5 + (i - 1.5D) * 0.9D, LAWN.getY() + 1.1, 1.2, what[i], 0, 0, 0);
            e.setPickUpDelay(400);
            over.addFreshEntity(e);
        }
        lookAt(p, new Vec3(0.5, LAWN.getY() + 1.0, 3.6), new Vec3(0.5, LAWN.getY() + 1.2, 1.2));
    }

    /** The unstable hen on the left, an ordinary one on the right, both turned so that a front, a side and the top show. */
    private static void twoHens(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel over = p.level();
        clearLawn(over);
        for (int i = 0; i < 2; i++) {
            SRChickenEntity e = McSlimeEntities.getChickenType(SRChickenEntity.HEN_HEN).create(over, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            e.setVariant(SRChickenEntity.HEN_HEN);
            e.setPos(0.5 + (i - 0.5D) * 1.3D, LAWN.getY() + 1.0, 1.3);
            e.setYRot(40F);
            e.setYHeadRot(40F);
            e.setYBodyRot(40F);
            e.setNoAi(true);
            if (i == 0) e.setUnstableUntil(over.getGameTime() + 1200);
            over.addFreshEntity(e);
        }
        lookAt(p, new Vec3(0.5, LAWN.getY() + 1.0, 3.6), new Vec3(0.5, LAWN.getY() + 1.4, 1.3));
    }

    private static void fourInThePack(IntegratedServer server) {
        ServerPlayer p = player(server);
        clearLawn(p.level());
        for (int i = VacHotbar.FIRST; i <= VacHotbar.LAST; i++) p.getInventory().setItem(i, ItemStack.EMPTY);
        for (ItemStack st : four(p.level())) VacHotbar.tryInsert(p, VacHotbar.entryOf(st), 3, PrismaDisruptionManager.expiryOf(st));
    }

    private static void select(IntegratedServer server, int card) {
        ServerPlayer p = player(server);
        var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
        vac.setPage(0);
        vac.setSelectedSlot(card);
        p.syncData(McSlimeAttachments.VACPACK_DATA);
        McSlimeMod.LOGGER.info("[PRISMA] card {}: {}", card + 1, p.getInventory().getItem(VacHotbar.selectedHotbarIndex(p, vac)));
    }

    private static void hud(Minecraft mc, boolean on) {
        if (mc.gui.hud.isHidden() == on) mc.gui.hud.toggle();
    }

    /** Every change in the number of carrots carried, with what could have caused it. */
    private static void watch(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        int n = p.getInventory().countItem(McSlimeItems.SLIME_CARROT.get());
        int ripe = 0, all = 0, lying = 0;
        for (BlockPos q : BlockPos.betweenClosed(crop.offset(-6, -3, -6), crop.offset(6, 3, 6))) {
            BlockState st = lab.getBlockState(q);
            if (st.getBlock() instanceof SlimeCropBlock c) { all++; if (c.isRipe(st)) ripe++; }
        }
        for (ItemEntity e : lab.getEntitiesOfClass(ItemEntity.class, new AABB(crop).inflate(8)))
            if (e.getItem().is(McSlimeItems.SLIME_CARROT.get())) lying += e.getItem().getCount();
        String now = n + " carried, " + lying + " on the ground, " + ripe + " of " + all + " crops ripe";
        if (now.equals(seen)) return;
        seen = now;
        McSlimeMod.LOGGER.info("[PRISMA] carrots: {}; using an item {}, soil {}", now, p.isUsingItem(), lab.getBlockState(crop.below()).getBlock());
    }

    /** Two ripe crops by hand: their food falls on the ground. */
    private static void byHand(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(crop.offset(-1, -1, -1), crop.offset(1, 1, 1))) {
            BlockState st = lab.getBlockState(q);
            if (n >= 2 || !(st.getBlock() instanceof SlimeCropBlock)) continue;
            st = st.setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE);
            lab.setBlock(q, st, 3);
            st.useWithoutItem(lab, p, new BlockHitResult(Vec3.atCenterOf(q), net.minecraft.core.Direction.UP, q.immutable(), false));
            n++;
        }
        McSlimeMod.LOGGER.info("[PRISMA] {} crops picked by hand", n);
    }

    /** Looks down at what lies on the ground, which stays there for the picture. */
    private static void faceDrops(IntegratedServer server) {
        ServerPlayer p = player(server);
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, new AABB(crop).inflate(6))) {
            e.setPickUpDelay(200);
            sum = sum.add(e.position());
            n++;
        }
        McSlimeMod.LOGGER.info("[PRISMA] {} drops on the ground", n);
        if (n > 0) lookAt(p, p.position(), sum.scale(1.0D / n));
    }

    /** To a gate of the real vault (the other place that turns Unstable Plorts into Prisma Plorts). */
    private static void toGate(IntegratedServer server) {
        ServerPlayer p = player(server);
        LabyrinthLayout.Mech m = LabyrinthLayout.get().mechs().stream().filter(x -> x.kind() == LabyrinthLayout.MechKind.STABILIZING_GATE).findFirst().orElseThrow();
        gate = new BlockPos(m.x(), m.y(), m.z());
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.connection.teleport(m.x() + 0.5, m.y() + 1.0, m.z() + 0.5, 0F, 0F);
        McSlimeMod.LOGGER.info("[PRISMA] the vault's gate at {}", gate);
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
        McSlimeMod.LOGGER.info("[PRISMA] fed, {} left", food);
    }

    /** What the suction does with each drop. */
    private static void take(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        for (ItemEntity e : lab.getEntitiesOfClass(ItemEntity.class, new AABB(crop).inflate(6))) {
            ItemStack st = e.getItem();
            McSlimeMod.LOGGER.info("[PRISMA] drop {} unstable {}", st, PrismaDisruptionManager.isUnstable(st));
            if (VacHotbar.tryInsert(p, VacHotbar.entryOf(st), st.getCount(), PrismaDisruptionManager.expiryOf(st)) > 0) e.discard();
        }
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

    /** From a free spot a few blocks off, so that the whole thing is in the picture. */
    private static void face(IntegratedServer server, BlockPos what, String name) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        Vec3 mid = Vec3.atCenterOf(what).add(0, lab.getBlockState(what.above()).is(lab.getBlockState(what).getBlock()) ? 0.5D : 0, 0);
        McSlimeMod.LOGGER.info("[PRISMA] {} is {}", name, lab.getBlockState(what));
        for (BlockPos q : BlockPos.withinManhattan(what, 7)) {
            Vec3 feet = Vec3.atBottomCenterOf(q);
            double far = feet.distanceTo(mid);
            if (far < 3.0D || far > 5.5D || !lab.getBlockState(q).isAir() || !lab.getBlockState(q.above()).isAir() || !GroundScanPointSource.isStandable(lab, q)) continue;
            BlockHitResult hit = lab.clip(new ClipContext(feet.add(0, 1.62, 0), mid, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS && !lab.getBlockState(hit.getBlockPos()).is(lab.getBlockState(what).getBlock())) continue;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            lookAt(p, feet, mid);
            McSlimeMod.LOGGER.info("[PRISMA] looking at {} from {}", name, q);
            return;
        }
        McSlimeMod.LOGGER.warn("[PRISMA] nowhere to look at {} from", name);
    }

    private static void disrupt(IntegratedServer server, boolean on) {
        ProgressionSavedData.get(player(server).level()).setDisruptionState(on, on ? RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier() : ProgressionSavedData.NO_ZONE, 4800);
    }

    /** Before the next disruption: three breeds of hen, a chick and ordinary food on the ground. */
    private static void hens(IntegratedServer server) {
        disrupt(server, false);
        standByCrop(server);
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        Vec3 mid = Vec3.atBottomCenterOf(crop), toMe = p.position().subtract(mid).multiply(1, 0, 1).normalize(), side = new Vec3(-toMe.z, 0, toMe.x);
        String[] kinds = {SRChickenEntity.HEN_HEN, "stony_hen", "briar_hen", SRChickenEntity.CHICKADOO};
        for (int i = 0; i < kinds.length; i++) {
            SRChickenEntity e = McSlimeEntities.getChickenType(kinds[i]).create(lab, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            e.setVariant(kinds[i]);
            Vec3 at = mid.add(side.scale(i - 1.5D));
            e.setPos(at.x, at.y, at.z);
            e.setYRot(p.getYRot() + 180F);
            e.setYHeadRot(p.getYRot() + 180F);
            e.setYBodyRot(p.getYRot() + 180F);
            e.setNoAi(true);
            lab.addFreshEntity(e);
        }
        ItemStack[] food = {new ItemStack(McSlimeItems.SLIME_CARROT.get()), new ItemStack(McSlimeItems.POGOFRUIT.get())};
        for (int i = 0; i < food.length; i++) {
            Vec3 at = mid.add(toMe.scale(0.8D)).add(side.scale(i - 0.5D));
            ItemEntity e = new ItemEntity(lab, at.x, at.y + 0.3D, at.z, food[i], 0, 0, 0);
            e.setPickUpDelay(400);
            lab.addFreshEntity(e);
        }
    }

    /** With the hens in the pack, using a real teleporter: it must only say why not. */
    private static void tryToTravel(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel lab = p.level();
        for (SRChickenEntity e : lab.getEntitiesOfClass(SRChickenEntity.class, new AABB(crop).inflate(4))) {
            McSlimeMod.LOGGER.info("[PRISMA] {} unstable {}", e.getVariant(), e.isUnstable());
            if (e.isUnstable() && VacHotbar.tryInsert(p, "chicken:" + e.getVariant(), 1, e.unstableUntil()) > 0) e.discard();
        }
        Vec3 was = p.position();
        BlockPos a = p.blockPosition().above(12), b = a.above(3);
        BlockState wasA = lab.getBlockState(a), wasB = lab.getBlockState(b);
        lab.setBlock(a, McSlimeBlocks.TELEPORTER.get().defaultBlockState(), 3);
        lab.setBlock(b, McSlimeBlocks.TELEPORTER.get().defaultBlockState(), 3);
        lab.getBlockState(a).useWithoutItem(lab, p, new BlockHitResult(Vec3.atCenterOf(a), net.minecraft.core.Direction.UP, a, false));
        lab.setBlock(a, wasA, 3);
        lab.setBlock(b, wasB, 3);
        McSlimeMod.LOGGER.info("[PRISMA] the teleporter moved the player {} blocks", was.distanceTo(p.position()));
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
