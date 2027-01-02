package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.CorePlortGaugeBlock;
import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.corefight.CoreFight;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.corefight.CoreFightGround;
import com.pryuan.mcslime.mechanic.corefight.CoreFightPlaces;
import com.pryuan.mcslime.mechanic.corefight.CoreFightRules;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=core_fight: the last battle, played through on its test ground, which counts as the real hall here: who may not start it,
 * a lost one, a won one and its trophy, and one more that gives none. The player is put before each target, but aims, shoots, sucks and answers
 * Gigi as one does: with the mouse buttons held down and her own dialog. Shots core_fight_*.png, log lines [CORE FIGHT], each check PASS or FAIL.
 * With MCSLIME_CORE_FIGHT_HALL=1 it is played in the Prisma Core hall itself ({@link CoreHallStage}), which has to make itself known, bring Gigi, and
 * come into leaf after the win; she is talked to by a click on her window.
 */
final class CoreFightStage {
    private CoreFightStage() {}

    private static final CoreFightPlaces HALL = CoreFightPlaces.HALL;
    private static final int WATER = 4;
    private static final boolean IN_HALL = System.getenv("MCSLIME_CORE_FIGHT_HALL") != null;

    private interface Step { boolean done(int t); }

    private record Named(String name, int limit, Step step) {}

    private record Later(int at, Runnable what) {}

    private static final List<Named> STEPS = new ArrayList<>();
    private static final List<Later> LATER = new ArrayList<>();
    private static final Set<String> SHOT = new HashSet<>();
    private static Minecraft mc;
    private static ServerLevel level;
    private static ServerPlayer p;
    private static Arena arena;
    private static int now, step, since, passed, failed;
    private static boolean over;

    /** From the client's tick; all but the pictures and the mouse runs on the server. */
    static void tick(Minecraft client, IntegratedServer server, int t) {
        if (t < 50 || over) return;
        mc = client;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            StageCaptureHelper.setLanguage(mc, "zh_tw");
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(80);
        }
        if (t == 100) server.execute(() -> setUp(server));
        if (t > 110) server.execute(CoreFightStage::run);
    }

    private static long clock;
    private static int lastTick = -1;

    private static void run() {
        int tick = p == null ? -1 : level.getServer().getTickCount();
        if (over || tick == lastTick) return;   // while the server is behind, the window's ticks wait in a row: once for each of its own is enough
        lastTick = tick;
        now++;
        long at = System.nanoTime(), gap = (at - clock) / 1_000_000L;
        if (clock != 0 && gap > 1500) check(false, "the game stood still for " + gap + " ms in step " + step + ", " + since + " ticks into it");
        clock = at;
        for (Later l : List.copyOf(LATER)) if (l.at() <= now) { LATER.remove(l); l.what().run(); }
        if (step >= STEPS.size()) { finish("all steps done"); return; }
        Named s = STEPS.get(step);
        try {
            if (s.step().done(since++)) {
                McSlimeMod.LOGGER.info("[CORE FIGHT] step '{}' took {} ticks", s.name(), since);
                step++;
                since = 0;
            } else if (since > s.limit()) {
                shot("stuck_" + step);
                check(false, "step '" + s.name() + "' is not over after " + s.limit() + " ticks: " + how());
                later(5, () -> finish("stuck"));
                over = false;
                step = STEPS.size() - 1;
                since = Integer.MIN_VALUE / 2;
            }
        } catch (RuntimeException e) {
            McSlimeMod.LOGGER.error("[CORE FIGHT] step '{}'", s.name(), e);
            check(false, "step '" + s.name() + "' threw " + e);
            finish("error");
        }
    }

    private static void finish(String why) {
        if (over) return;
        over = true;
        hold(false, false);
        McSlimeMod.LOGGER.info("[CORE FIGHT] END ({}): {} PASS, {} FAIL", why, passed, failed);
        mc.execute(mc::stop);
    }

    private static void check(boolean ok, String what) {
        if (ok) passed++; else failed++;
        McSlimeMod.LOGGER.info("[CORE FIGHT] {} {}", ok ? "PASS" : "FAIL", what);
    }

    private static void then(String name, int limit, Step s) { STEPS.add(new Named(name, limit, s)); }

    private static void once(String name, int limit, Runnable r) { then(name, limit, t -> { if (t == 0) r.run(); return t >= limit - 1; }); }

    private static void later(int ticks, Runnable r) { LATER.add(new Later(now + ticks, r)); }

    // --- the course

    private static void setUp(IntegratedServer server) {
        p = server.getPlayerList().getPlayers().getFirst();
        level = p.level();
        for (String c : new String[] {"time set 6000", "weather clear", "difficulty normal", "gamerule spawn_mobs false", "gamerule doMobSpawning false", "gamerule advance_time false"})
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
        p.getInventory().clearContent();
        if (IN_HALL) CoreHallStage.look(server, new Vec3(60.5, 120, -520), new Vec3(60.5, 118, -545));
        else p.teleportTo(level, 0.5D, 100, 600.5D, Set.of(), 90, 0, true);
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        course();
    }

    private static void course() {
        then("ground", 200, t -> {
            if (t < 60) return false;
            if (IN_HALL) {
                if (t == 60) { level = p.level(); CoreHallStage.build((IntegratedServer) level.getServer()); }
                arena = CoreFightArenas.get(level).at(p.position());
                if (t < 140 || arena == null) return false;
                check(!arena.practice() && level.getEntitiesOfClass(GigiEntity.class, new AABB(arena.middle()).inflate(44, 47, 44)).size() == 1, "the hall makes itself known, with one Gigi in it: " + arena);
                check(CoreFightGround.machinesAt(arena).entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()) == e.getValue()), "its machines stand where the battle looks for them");
                ready();
                return true;
            }
            if (t == 60) level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withEntity(p).withPosition(p.position()).withLevel(level), "mcslime corefight build");
            if (t < 100) return false;
            Arena built = CoreFightArenas.get(level).at(p.position());
            if (built == null) return false;
            CoreFightArenas.get(level).remove(built);   // from here on it is the hall itself: bells, trophy and all
            arena = new Arena(built.middle(), Rotation.NONE, false);
            CoreFightArenas.get(level).add(arena);
            ready();
            return true;
        });
        if ("leaf".equals(System.getenv("MCSLIME_CORE_FIGHT_HALL"))) {   // no battle, only what comes after it
            once("purified", 5, () -> data().setLabyrinthStabilized(true));
            leaf();
            return;
        }
        fightAll();
    }

    private static void ready() {
        p.setGameMode(GameType.SURVIVAL);
        VacpackInventoryModel vac = vac();
        vac.setHasWaterTank(false);
        p.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
        p.getInventory().setSelectedSlot(0);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(0));
        VacpackItem.toggleEquip(p);
        LinkNodeManager.unlock(level, GigiEntity.FLAG_MET);
        LinkNodeManager.unlock(level, GigiEntity.FLAG_NULLIFIER_UNLOCKED);   // her other lines are not what this is about
        check(PurificationBattleManager.missingHarmonizers(data()).size() == 5 && !data().isLabyrinthStabilized(), "a new world: no bell rung, not purified");
        toGigi();
    }

    private static void fightAll() {
        // --- who may not start it
        once("no bells", 30, () -> later(15, CoreFightStage::talk));
        once("no bells, seen", 12, () -> { shot("01_no_bells"); refused("without a bell rung"); });
        for (int i = 0; i < 5; i++) {
            String colour = PurificationBattleManager.HARMONIZER_COLORS.get(i);
            once("bell " + colour, 6, () -> LinkNodeManager.unlock(level, PurificationBattleManager.harmonizerFlag(colour)));
            if (i == 3) {
                once("four bells", 15, CoreFightStage::talk);
                once("four bells, seen", 12, () -> { shot("02_four_bells"); refused("with four bells rung"); });
            }
        }
        once("no tank", 15, CoreFightStage::talk);
        once("no tank, seen", 12, () -> { shot("03_no_tank"); refused("without a water tank"); });
        once("tank", 30, () -> { vac().setHasWaterTank(true); vac().fillWater(999); p.syncData(McSlimeAttachments.VACPACK_DATA); });
        // --- a lost one
        ask("04_question", "the first");
        then("Tarr come", 400, t -> {
            if (t == 0) {
                check(CoreFight.in(level, arena) != null, "a yes starts the battle");
                check(sealed(), "the way out is shut");
                stand(new BlockPos(28, 12, 2), Vec3.atCenterOf(arena.at(new BlockPos(0, 5, 0))));
                p.getInventory().setItem(VacHotbar.hotbarIndex(p, vac(), 1), new ItemStack(McSlimeItems.getPlortItem(SlimeSpecies.HUNTER), 7));
                later(25, () -> shot("05_start"));
            }
            return t > 30 && !tarr().isEmpty();
        });
        then("lost", 200, t -> {
            if (t == 0) { TarrSlimeEntity by = tarr().getFirst(); stand(by.position().add(3, 0, 0), by.position().add(0, 0.6, 0)); }
            if (t == 12) { shot("06_tarr"); p.hurtServer(level, level.damageSources().mobAttack(tarr().getFirst()), 1000); }
            if (t == 40) shot("07_knocked_out");
            if (t < 100) return false;
            check(CoreFight.in(level, arena) == null, "the battle is lost once nobody is left in the hall");
            check(p.getInventory().getItem(VacHotbar.hotbarIndex(p, vac(), 1)).getCount() == 7 && vac().getWaterAmount() > 0, "who is knocked out keeps plorts and water");
            check(!data().isLabyrinthStabilized() && trophies() == 0, "a lost battle gives nothing");
            shot("08_lost");
            return true;
        });
        once("back", 100, () -> {
            p.getInventory().setItem(VacHotbar.hotbarIndex(p, vac(), 1), ItemStack.EMPTY);
            stand(new BlockPos(20, 2, 1), Vec3.atCenterOf(arena.at(new BlockPos(28, 5, 0))));   // the hall is loaded again first
            later(80, CoreFightStage::toGigi);
        });
        once("clean", 5, () -> check(clean(), "the hall is cleared after a lost battle"));
        // --- a won one
        ask("09_again", "after a lost one");
        then("battle 1", 14000, t -> fight(t, true));
        then("won", 90, t -> {
            if (t == 0) {
                check(data().isLabyrinthStabilized(), "won: the labyrinth is purified");
                check(trophies() == 1, "one trophy, there are " + trophies());
                check(clean(), "the hall is cleared and the way out open after a win");
            }
            if (t == 6) shot("20_won");
            if (t == 20) stand(new BlockPos(20, 2, 1), Vec3.atCenterOf(arena.at(new BlockPos(28, 5, 0))));
            if (t == 40) shot("21_way_out");
            return t > 80;
        });
        if (IN_HALL) leaf();
        // --- one more, for nothing
        once("to Gigi", 40, CoreFightStage::toGigi);
        ask("22_ready_again", "again after the win");
        then("battle 2", 14000, t -> fight(t, false));
        then("won again", 60, t -> {
            if (t == 0) {
                check(trophies() == 1, "no second trophy, there are " + trophies());
                check(data().isLabyrinthStabilized() && clean(), "still purified, and the hall is clear");
            }
            if (t == 6) shot("23_won_again");
            return t > 20;
        });
    }

    private static void ask(String picture, String which) {
        once("ask " + which, 25, () -> { toGigi(); later(15, CoreFightStage::talk); });
        then("answer " + which, 60, t -> {
            if (t == 12) shot(picture);
            if (t == 18) mc.execute(() -> {
                String label = Component.translatable("dialogue.mcslime.gigi.answer.start").getString();
                if (mc.gui.screen() instanceof DialogScreen<?> s) for (Button b : buttons(s)) if (b.getMessage().getString().equals(label)) { b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)); return; }
                McSlimeMod.LOGGER.info("[CORE FIGHT] no button {} on {}", label, mc.gui.screen());
            });
            return t > 18 && CoreFight.in(level, arena) != null;
        });
    }

    private static List<Button> buttons(ContainerEventHandler in) {
        List<Button> out = new ArrayList<>();
        for (var c : in.children()) {
            if (c instanceof Button b) out.add(b);
            else if (c instanceof ContainerEventHandler more) out.addAll(buttons(more));
        }
        return out;
    }

    private static void refused(String when) {
        boolean none = CoreFight.in(level, arena) == null;
        mc.execute(() -> { boolean asked = mc.gui.screen() instanceof DialogScreen<?>; level.getServer().execute(() -> check(none && !asked, "no battle, and no question, " + when)); });
    }

    // --- the player in the battle

    private static int wait, healed, bounced, lastPicture, sprayed;
    private static boolean filling, drew, wrongTried, uselessTried;
    private static BlockPos target;
    private static Part was;

    /** One tick of playing; true once the battle is over. {@code first}: takes its pictures, tries what does not work, and uses only what the hall gives. */
    private static boolean fight(int t, boolean first) {
        CoreFight f = CoreFight.in(level, arena);
        if (f == null) {
            hold(false, false);
            McSlimeMod.LOGGER.info("[CORE FIGHT] battle over after {} ticks ({} s), healed {} times", t, t / 20, healed);
            return true;
        }
        if (t == 0) { wait = 10; healed = 0; filling = false; target = null; was = null; lastPicture = t; }
        if (t > 0 && t % 100 == 0 && level.getServer().getAverageTickTimeNanos() > 100_000_000L) McSlimeMod.LOGGER.info("[CORE FIGHT] slow: {} ms a tick", level.getServer().getAverageTickTimeNanos() / 1_000_000L);
        if (t - lastPicture > 1200) { lastPicture = t; shot("z_progress_" + (first ? 1 : 2) + "_" + t); }   // so that the watchdog sees it go on
        if (t % 200 == 0) McSlimeMod.LOGGER.info("[CORE FIGHT] {} {}", t, how());
        if (p.getHealth() < 6) { p.setHealth(p.getMaxHealth()); healed++; }
        Part part = f.score().part();
        if (part != was) {
            McSlimeMod.LOGGER.info("[CORE FIGHT] {} begins at {} ticks", part, t);
            hold(false, false);
            was = part;
            wait = 6;
            target = null;
            if (part == Part.BARRIER && first) { stand(new BlockPos(28, 12, 2), Vec3.atCenterOf(arena.at(new BlockPos(0, 9, 0)))); picture("13_barrier", 20); wait = 26; }
        }
        if (wait > 0) { wait--; return false; }
        if (part == Part.GROWTHS) growths(first);
        else if (f.score().isOpen()) barrier(first);
        else plorts(f, first);
        return false;
    }

    private static void growths(boolean first) {
        if (first && f().score().cleared() >= 6) picture("11_fiercer", 2);
        if (water()) return;
        if (target == null || !isGrowth(target)) {
            target = HALL.growths().stream().map(arena::at).filter(CoreFightStage::isGrowth).min(Comparator.comparingDouble(b -> b.distToCenterSqr(p.position()))).orElse(null);
            hold(false, false);
            if (target == null || !near(Vec3.atCenterOf(target), 3.5, 6)) { target = null; wait = 5; return; }
            if (first) picture("10_growth", 3);
            wait = 5;
            return;
        }
        if (first && level.getBlockState(target).getValue(CoreTarrGrowthBlock.SIZE) == CoreTarrGrowthBlock.GROWN) picture("10b_grown", 1);
        if (first && sprayed++ > 6) picture("12_spraying", 0);
        if (!select(WATER)) return;
        face(Vec3.atCenterOf(target).add(0, 0.2, 0));
        hold(true, false);
    }

    private static void barrier(boolean first) {
        Vec3 at = Vec3.atCenterOf(arena.at(new BlockPos(12, 3, 0)));
        feeding = false;
        waited = 0;
        if (vac().getWaterAmount() < 1 || filling) { water(); return; }
        if (p.position().distanceTo(at) > 5.5) { hold(false, false); stand(new BlockPos(16, 2, 0), at); wait = 3; return; }
        if (first) picture("18_open", 12);
        if (!select(WATER)) return;
        face(at);
        hold(true, false);
    }

    private static void plorts(CoreFight f, boolean first) {
        SlimeSpecies want = f.score().want();
        if (first && !uselessTried) {   // the barrier is shut: water does nothing
            if (target == null) { target = BlockPos.ZERO; stand(new BlockPos(16, 2, 0), Vec3.atCenterOf(arena.at(new BlockPos(12, 3, 0)))); select(WATER); drew = false; wait = 5; since0 = f.score().bar(); return; }
            if (!drew) { drew = true; hold(true, false); picture("14_shut_spray", 8); wait = 14; return; }
            hold(false, false);
            uselessTried = true;
            target = null;
            check(f.score().bar() == since0, "water does nothing to the shut barrier");
            return;
        }
        var in = HALL.intakes().get(f.score().intake() < 0 ? 1 : f.score().intake());
        Direction out = arena.facing(in.facing());
        Vec3 mouth = Vec3.atCenterOf(arena.at(in.at())).add(out.getCounterClockWise().getUnitVec3().scale(0.5)).add(0, 0.7, 0), before = mouth.add(out.getUnitVec3().scale(3.5));
        if (first && !wrongTried) {     // one of another kind comes back
            int card = 2;
            SlimeSpecies other = CoreFightRules.KINDS.stream().filter(k -> k != want).findFirst().orElseThrow();
            if (bounced == 0) { p.getInventory().setItem(VacHotbar.hotbarIndex(p, vac(), card), new ItemStack(McSlimeItems.getPlortItem(other))); standAt(new Vec3(before.x, arena.at(in.at()).getY(), before.z), mouth); bounced = 1; wait = 8; return; }
            if (bounced == 1) { if (!select(card)) return; hold(true, false); bounced = 2; wait = 2; return; }
            if (bounced == 2) { hold(false, false); picture("15_wrong_kind", 8); bounced = 3; wait = 20; return; }
            wrongTried = true;
            long lying = level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(mouth)).inflate(9), e -> e.getItem().is(McSlimeItems.getPlortItem(other))).size();
            check(f.score().plorts() == 0 && lying > 0, "a " + other + " plort is thrown back when " + want + " is asked for (lying about: " + lying + ")");
            return;
        }
        int card = cardOf(want), have = card < 0 ? 0 : p.getInventory().getItem(VacHotbar.hotbarIndex(p, vac(), card)).getCount(), need = CoreFightRules.PLORTS_TO_OPEN - f.score().plorts();
        if (!first && have < need) {    // the second time with plorts of one's own
            p.getInventory().setItem(VacHotbar.hotbarIndex(p, vac(), 0), new ItemStack(McSlimeItems.getPlortItem(want), need));
            for (int i = 1; i < 4; i++) p.getInventory().setItem(VacHotbar.hotbarIndex(p, vac(), i), ItemStack.EMPTY);
            wait = 4;
            return;
        }
        if (have >= need) {
            if (!feeding && vac().getWaterAmount() < vac().getWaterCapacity()) { filling = true; water(); return; }   // full first: the sprinkler runs for ten seconds only
            if (!feeding) { feeding = true; hold(false, false); standAt(new Vec3(before.x, arena.at(in.at()).getY(), before.z), mouth); wait = 5; return; }
            waited = 0;
            if (!select(card)) return;
            face(mouth);
            hold(true, false);
            if (first && f.score().plorts() == 3) { picture("16_three_in", 0); checkGauge(f); }
            if (first && f.score().plorts() >= 5) picture("17_last_one", 0);
            return;
        }
        if (feeding) { hold(false, false); if (++waited > 60) { feeding = false; waited = 0; } return; }   // the last ones are still in the air
        if (card < 0 && java.util.stream.IntStream.range(0, 4).noneMatch(i -> p.getInventory().getItem(VacHotbar.hotbarIndex(p, vac(), i)).isEmpty())) {   // slimes came in with them: out again
            if (!select(3)) return;
            face(p.getEyePosition().add(4, 3, 0));
            hold(true, false);
            return;
        }
        if (++trying > 80) { trying = 0; given.clear(); }
        ItemEntity drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(arena.middle()).inflate(33, 30, 33), e -> e.isAlive() && !given.contains(e.getId()) && e.getItem().is(McSlimeItems.getPlortItem(want)))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        if (drop == null) { hold(false, false); return; }
        if (drop.getId() != going) { going = drop.getId(); after = 0; }
        if (++after > 40) { given.add(drop.getId()); near(drop.position().add(6, 0, 0), 2, 6); return; }   // out of reach: another one
        if (drop.distanceTo(p) > 5) { hold(false, false); if (!near(drop.position(), 2, 4)) { given.add(drop.getId()); wait = 5; } else wait = 2; return; }
        if (card >= 0 && !select(card)) return;
        if (card < 0 && vac().isWaterSlotSelected() && !select(0)) return;
        face(drop.position().add(0, 0.1, 0));
        hold(false, true);
        if (first) picture("16_collecting", 4);
    }

    /** Plorts left alone for a while, the one it is after, and how long. */
    private static final Set<Integer> given = new HashSet<>();
    private static int trying, going, after;
    private static boolean feeding;
    private static int waited;
    private static float since0;

    private static void checkGauge(CoreFight f) {
        if (!SHOT.add("gauge")) return;
        var in = HALL.intakes().get(f.score().intake());
        BlockState g = level.getBlockState(CorePlortIntakeBlock.gaugeOf(arena.at(in.at()), arena.facing(in.facing())));
        check(g.is(McSlimeBlocks.CORE_PLORT_GAUGE.get()) && g.getValue(CorePlortGaugeBlock.FILL) == 3, "the gauge shows three of six: " + g);
    }

    /** At a water stand with the right button held until the tank is full; true while it is busy with that. */
    private static boolean water() {
        VacpackInventoryModel vac = vac();
        if (!filling && vac.getWaterAmount() > 0) return false;
        if (!filling || stand == null) {
            hold(false, false);
            filling = true;
            feeding = false;
            target = null;
            stand = HALL.waterStands().stream().map(arena::at).sorted(Comparator.comparingDouble(s -> s.distToCenterSqr(p.position()))).filter(s -> near(Vec3.atBottomCenterOf(s).add(0, 1.9, 0), 1.8, 3.4)).findFirst().orElseThrow();
            wait = 4;
            return true;
        }
        if (vac.getWaterAmount() >= vac.getWaterCapacity()) { filling = false; stand = null; hold(false, false); wait = 3; return true; }
        face(Vec3.atBottomCenterOf(stand).add(0, 1.9, 0));
        hold(false, true);
        if (vac.getWaterAmount() > 5) picture("12b_water_stand", 0);
        return true;
    }

    private static BlockPos stand;

    // --- small things

    private static VacpackInventoryModel vac() { return p.getData(McSlimeAttachments.VACPACK_DATA); }

    private static ProgressionSavedData data() { return ProgressionSavedData.get(level); }

    private static CoreFight f() { return CoreFight.in(level, arena); }

    private static String how() {
        CoreFight f = arena == null ? null : f();
        return f == null ? "no battle, player at " + p.position() : "%s cleared %d, plorts %d of %s, open %d, bar %.2f, Tarr %d, water %d, health %.0f, at %s".formatted(f.score().part(), f.score().cleared(), f.score().plorts(),
                f.score().want(), f.score().openTicks(), f.score().bar(), tarr().size(), vac().getWaterAmount(), p.getHealth(), p.blockPosition().subtract(arena.middle()).toShortString());
    }

    private static int trophies() { return p.getInventory().countItem(McSlimeItems.PRISMA_CORE_TROPHY_ITEM.get()); }

    private static List<TarrSlimeEntity> tarr() { return level.getEntitiesOfClass(TarrSlimeEntity.class, new AABB(arena.middle()).inflate(44, 47, 44)); }

    private static boolean isGrowth(BlockPos b) { return level.getBlockState(b).is(McSlimeBlocks.CORE_TARR_GROWTH.get()); }

    private static boolean sealed() {
        for (BlockPos q : BlockPos.betweenClosed(HALL.exitFrom(), HALL.exitTo())) if (level.getBlockState(arena.at(q.immutable())).isAir()) return false;
        return true;
    }

    private static boolean clean() {
        for (BlockPos q : BlockPos.betweenClosed(HALL.exitFrom(), HALL.exitTo())) if (level.getBlockState(arena.at(q.immutable())).is(McSlimeBlocks.CORE_EXIT_SEAL.get())) return false;
        return CoreFight.in(level, arena) == null && tarr().isEmpty() && HALL.growths().stream().map(arena::at).noneMatch(CoreFightStage::isGrowth)
                && level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(arena.middle()).inflate(44, 47, 44), CoreFight::brought).isEmpty();
    }

    /** The card with these plorts; -1 if there is none. */
    private static int cardOf(SlimeSpecies kind) {
        for (int i = 0; i < 4; i++) if (kind != null && p.getInventory().getItem(VacHotbar.hotbarIndex(p, vac(), i)).is(McSlimeItems.getPlortItem(kind))) return i;
        return -1;
    }

    /** As the wheel does; true once that card is the one in use. */
    private static boolean select(int card) {
        if (vac().getSelectedSlot() == card) return true;
        hold(false, false);
        mc.execute(() -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.pryuan.mcslime.network.McSlimeNetwork.VacpackActionPayload(10 + card)));
        wait = 3;
        return false;
    }

    private static void hold(boolean left, boolean right) { mc.execute(() -> { mc.options.keyAttack.setDown(left); mc.options.keyUse.setDown(right); }); }

    /** Purified, the hall comes into leaf. */
    private static void leaf() {
        then("in leaf", 900, t -> {
            if (t == 0) stand(new BlockPos(28, 12, 2), Vec3.atCenterOf(arena.at(new BlockPos(0, 6, 0))));
            if (t == 20) shot("21b_growing");
            if (t < 560) return false;
            if (t == 560) {
                var plants = com.pryuan.mcslime.mechanic.corefight.CoreFightHall.plants(level, arena.at(com.pryuan.mcslime.mechanic.corefight.CoreFightHall.HEART), arena.facing(Direction.EAST));
                plants.removeIf(q -> q.state().isSolidRender() && level.getBlockState(q.at().above()).isSolidRender());   // 22 blocks of grass lie under stone, where no one sees them turn into dirt
                long there = plants.stream().filter(q -> level.getBlockState(q.at()).is(q.state().getBlock())).count();
                check(plants.size() > 2900 && there >= plants.size() - 5, "the hall has come into leaf: " + there + " of " + plants.size() + plants.stream().filter(q -> !level.getBlockState(q.at()).is(q.state().getBlock())).limit(12)
                        .map(q -> "; " + q.at().subtract(arena.middle()).toShortString() + " " + q.state().getBlock().getDescriptionId() + " not " + level.getBlockState(q.at()).getBlock().getDescriptionId()).collect(java.util.stream.Collectors.joining()));
                shot("21c_in_leaf");
                stand(new BlockPos(-20, 7, -12), Vec3.atCenterOf(arena.at(new BlockPos(0, 8, 4))));
            }
            if (t == 590) shot("21d_in_leaf");
            return t > 620;
        });
    }

    private static void toGigi() {
        GigiEntity g = gigi();
        if (IN_HALL) stand(new BlockPos(1, 7, 29), g.position().add(0, 1.1, 0));
        else stand(g.position().add(-3, 0, -1.5), g.position().add(0, 1.1, 0));
    }

    private static GigiEntity gigi() { return level.getEntitiesOfClass(GigiEntity.class, new AABB(arena.middle()).inflate(44, 47, 44)).getFirst(); }

    private static void talk() {
        GigiEntity g = gigi();
        if (!IN_HALL) { p.interactOn(g, net.minecraft.world.InteractionHand.MAIN_HAND, g.position()); return; }
        // as the right button does, on what the crosshair is on: her window
        mc.execute(() -> {
            if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && mc.hitResult.getType() == HitResult.Type.BLOCK) mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            else McSlimeMod.LOGGER.info("[CORE FIGHT] no window before the player but {}", mc.hitResult);
        });
    }

    /** On a free spot from which {@code at} is seen, so far from it. False if there is none. */
    private static boolean near(Vec3 at, double from, double to) {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-7, -4, -7), BlockPos.containing(at).offset(7, 5, 7))) {
            Vec3 eye = Vec3.atBottomCenterOf(b).add(0, 1.62, 0);
            double d = Math.abs(eye.distanceTo(at) - (from + to) / 2) + Math.abs(eye.y - 1.2 - at.y) * 0.5;
            if (d >= least || eye.distanceTo(at) < from || eye.distanceTo(at) > to) continue;
            if (Math.hypot(b.getX() - arena.middle().getX(), b.getZ() - arena.middle().getZ()) > 32) continue;
            if (!IN_HALL && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, b) == 0) continue;   // the ground is hollow under its platforms
            if (!level.getBlockState(b).isAir() || !level.getBlockState(b.above()).isAir() || !level.getBlockState(b.below()).isCollisionShapeFullBlock(level, b.below())) continue;
            var hit = level.clip(new ClipContext(eye, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceTo(at) > 1.9) continue;
            least = d;
            best = b.immutable();
        }
        if (best != null) standAt(Vec3.atBottomCenterOf(best), at);
        return best != null;
    }

    private static void stand(BlockPos inHall, Vec3 at) { standAt(Vec3.atBottomCenterOf(arena.at(inHall)), at); }

    private static void stand(Vec3 feet, Vec3 at) { standAt(feet, at); }

    private static void standAt(Vec3 feet, Vec3 at) {
        Vec3 d = at.subtract(feet.add(0, 1.62D, 0));
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** Turns the head only: Tarr may push the player about. */
    private static void face(Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        mc.execute(() -> { if (mc.player != null) { mc.player.setYRot(yaw); mc.player.setXRot(pitch); } });
    }

    private static void picture(String name, int ticks) { if (SHOT.add(name)) later(ticks, () -> shot(name)); }

    private static void shot(String name) {
        mc.execute(() -> Screenshot.grab(mc.gameDirectory, "core_fight_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[CORE FIGHT] {}", msg.getString())));
    }
}
