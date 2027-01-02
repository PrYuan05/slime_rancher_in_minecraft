package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.CorePlortGaugeBlock;
import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.block.CoreWaterStandBlock;
import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.corefight.CoreFight;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.corefight.CoreFightHall;
import com.pryuan.mcslime.mechanic.corefight.CoreFightPlaces;
import com.pryuan.mcslime.mechanic.corefight.CoreFightRules;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk.Talk;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The last battle in the core hall, played on a small ground of its own high over the other tests: a whole one, a lost one, some that
 * the world was closed on, who may start one, and what the Vacpack does in it. Each brings its own progress; the world's is not touched.
 */
final class CoreFightGameTests {
    private CoreFightGameTests() {}

    private static final String ALL_RUNG = "\"unlocked_flags\":[\"harmonizer:gold\",\"harmonizer:blue\",\"harmonizer:red\",\"harmonizer:violet\",\"harmonizer:emerald\"]";

    private static final CoreFightPlaces SMALL = new CoreFightPlaces(new CoreFightPlaces.Hall(10, 0, 10), new CoreFightPlaces.Barrier(0, 0, 1, 1, 6),
            spots(new int[][] {{3, 3}, {3, -3}, {-3, 3}, {-3, -3}, {0, 3}, {0, -3}, {3, 0}, {-3, 0}}),
            List.of(new BlockPos(0, 2, -7)),
            List.of(new CoreFightPlaces.Intake(new BlockPos(-7, 2, 1), Direction.EAST), new CoreFightPlaces.Intake(new BlockPos(7, 2, -1), Direction.WEST)),
            new BlockPos(0, 10, 0), new BlockPos(-1, 2, 7), new BlockPos(1, 4, 7), new CoreFightPlaces.Slimes(2, 3, 5));

    /** Between the halls of the tests one over the other: beside each other they would overlap. */
    private static final int WHOLE = 206, LOST = 220, LEFT = 234, SHOTS = 248, VACPACK = 262, CHAIN = 276;

    private static List<BlockPos> spots(int[][] xz) {
        List<BlockPos> out = new ArrayList<>();
        for (int[] p : xz) out.add(new BlockPos(p[0], 2, p[1]));
        return out;
    }

    private static ProgressionSavedData saved(String json) {
        return ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    /** One small ground with its players. */
    private static final class Ground {
        final GameTestHelper helper;
        final ServerLevel level;
        final Arena arena;
        final List<ServerPlayer> players = new ArrayList<>();
        CoreFight fight;

        Ground(GameTestHelper helper, BlockPos middle, boolean practice) {
            this.helper = helper;
            level = helper.getLevel();
            arena = new Arena(middle, Rotation.CLOCKWISE_90, practice);
        }

        void build() {
            for (BlockPos p : BlockPos.betweenClosed(-8, 1, -8, 8, 1, 8)) level.setBlock(at(p), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (BlockPos p : SMALL.waterStands()) McSlimeBlocks.CORE_WATER_STAND.get().cells(at(p)).forEach((q, st) -> level.setBlock(q, st, Block.UPDATE_ALL));
            for (var i : SMALL.intakes()) {
                Direction facing = arena.facing(i.facing());
                McSlimeBlocks.CORE_PLORT_INTAKE.get().cells(at(i.at()), facing, false, CorePlortIntakeBlock.Want.NONE).forEach((p, st) -> level.setBlock(p, st, Block.UPDATE_ALL));
                McSlimeBlocks.CORE_PLORT_GAUGE.get().cells(CorePlortIntakeBlock.gaugeOf(at(i.at()), facing), facing, 0).forEach((p, st) -> level.setBlock(p, st, Block.UPDATE_ALL));
            }
            level.setBlock(at(SMALL.sprinkler()), McSlimeBlocks.CORE_SPRINKLER.get().defaultBlockState(), Block.UPDATE_ALL);
        }

        void tearDown() {
            CoreFight.stop(level, arena);
            CoreFight.clear(level, arena, SMALL);
            for (Entity e : inside(Entity.class)) if (!(e instanceof Player)) e.discard();
            for (BlockPos p : BlockPos.betweenClosed(-9, 0, -9, 9, 10, 9)) level.setBlock(at(p), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        BlockPos at(BlockPos p) { return arena.at(p.immutable()); }

        FakePlayer joins(String name) {
            FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
            Vec3 at = Vec3.atBottomCenterOf(at(new BlockPos(1, 2, 1)));
            p.setPos(at.x, at.y, at.z);
            players.add(p);
            return p;
        }

        void start(ProgressionSavedData data) {
            fight = CoreFight.start(level, arena, SMALL, data, l -> players);
            helper.assertTrue(fight != null, "the battle did not start");
        }

        <T extends Entity> List<T> inside(Class<T> what) { return level.getEntitiesOfClass(what, new AABB(arena.middle()).inflate(10, 0, 10).expandTowards(0, 10, 0), e -> e.isAlive() && arena.holds(SMALL.hall(), e.position())); }

        List<BlockPos> growths() { return SMALL.growths().stream().map(this::at).filter(p -> level.getBlockState(p).is(McSlimeBlocks.CORE_TARR_GROWTH.get())).toList(); }

        int seals() {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(SMALL.exitFrom(), SMALL.exitTo())) if (level.getBlockState(at(p)).is(McSlimeBlocks.CORE_EXIT_SEAL.get())) n++;
            return n;
        }

        /** What the gauge of an intake shows, 0 to 6. */
        int gauge(int intake) {
            CoreFightPlaces.Intake in = SMALL.intakes().get(intake);
            BlockState st = level.getBlockState(CorePlortIntakeBlock.gaugeOf(at(in.at()), arena.facing(in.facing())).above());
            return st.is(McSlimeBlocks.CORE_PLORT_GAUGE.get()) ? st.getValue(CorePlortGaugeBlock.FILL) : -1;
        }

        int size(BlockPos growth) { return level.getBlockState(growth).getValue(CoreTarrGrowthBlock.SIZE); }

        BlockState machine(int intake) { return level.getBlockState(at(SMALL.intakes().get(intake).at())); }

        boolean lit(int intake) { return machine(intake).is(McSlimeBlocks.CORE_PLORT_INTAKE.get()) && machine(intake).getValue(CorePlortIntakeBlock.LIT); }

        /** What the screen of an intake shows. */
        SlimeSpecies screen(int intake) { return machine(intake).getValue(CorePlortIntakeBlock.WANT).kind; }

        boolean sprinklerRuns() { return level.getBlockState(at(SMALL.sprinkler())).getValue(CoreSprinklerBlock.ON); }

        void steps(int n) { for (int i = 0; i < n && CoreFight.in(level, arena) == fight; i++) fight.step(level); }

        /** Water from straight above. */
        void sprayDown(BlockPos on) { CoreFight.spray(level, players.getFirst(), Vec3.atCenterOf(on).add(0, 3, 0), new Vec3(0, -1, 0)); }

        void wash(BlockPos growth) { for (int i = 0; i < CoreFightRules.SPRAYS_PER_GROWTH; i++) sprayDown(growth); }

        void toSecondPart() {
            for (int i = 0; i < 5000 && fight.score().part() == Part.GROWTHS; i++) {
                if (!growths().isEmpty()) wash(growths().getFirst());
                else fight.step(level);
            }
            helper.assertTrue(fight.score().part() == Part.BARRIER, "still in the first part, cleared " + fight.score().cleared());
        }

        /** Something right in front of an intake, shot there or not. */
        <T extends Entity> T before(int intake, T e, boolean shot) {
            var in = SMALL.intakes().get(intake);
            Vec3 p = Vec3.atBottomCenterOf(at(in.at())).add(arena.facing(in.facing()).getUnitVec3().scale(0.8D));
            e.setPos(p.x, p.y + 1, p.z);
            level.addFreshEntity(e);
            if (shot) CoreFight.shot(level, players.getFirst(), e, "test");
            fight.step(level);
            return e;
        }

        ItemEntity drop(Item item) { return new ItemEntity(level, 0, 0, 0, new ItemStack(item), 0, 0, 0); }

        ItemEntity plort(SlimeSpecies kind) { return drop(McSlimeItems.getPlortItem(kind)); }

        SlimeSpecies other() { return CoreFightRules.KINDS.stream().filter(k -> k != fight.score().want()).findFirst().orElseThrow(); }

        BaseSlimeEntity slime(SlimeSpecies kind) {
            BaseSlimeEntity s = McSlimeEntities.getSlimeType(kind).create(level, EntitySpawnReason.EVENT);
            s.setSpecies(kind);
            return s;
        }

        void open(int intake) {
            for (int i = 0; i < CoreFightRules.PLORTS_TO_OPEN; i++) helper.assertFalse(before(intake, plort(fight.score().want()), true).isAlive(), "the intake left plort " + i + " outside");
            helper.assertTrue(fight.score().isOpen(), "six plorts must start the sprinkler");
        }

        void sprayBarrier(int times) { for (int i = 0; i < times; i++) sprayDown(at(new BlockPos(0, 2, 0))); }

        void win() {
            toSecondPart();
            for (int round = 0; round < 9 && fight.score().part() == Part.BARRIER; round++) {
                open(0);
                sprayBarrier(CoreFightRules.SPRAYS_PER_BARRIER);
            }
            helper.assertTrue(fight.score().part() == Part.WON, "not won");
        }

        /** Nothing of a battle is left in the hall. */
        void isClear(String when) {
            helper.assertTrue(growths().isEmpty() && seals() == 0, when + ": growths " + growths().size() + ", exit seals " + seals());
            helper.assertTrue(!lit(0) && !lit(1) && !sprinklerRuns(), when + ": a machine is still on");
            helper.assertTrue(inside(TarrSlimeEntity.class).isEmpty(), when + ": Tarr are left");
            helper.assertTrue(inside(Entity.class).stream().noneMatch(CoreFight::brought), when + ": the battle's own slimes or plorts are left");
        }

        void isOver(String when) {
            isClear(when);
            helper.assertTrue(CoreFight.in(level, arena) == null && !CoreFightArenas.get(level).fighting().contains(arena), when + ": the battle still goes on");
            helper.assertTrue(fight.bossBar().getPlayers().isEmpty(), when + ": the bar is still shown");
        }
    }

    private static void on(GameTestHelper helper, int y, boolean practice, Consumer<Ground> test) {
        BlockPos rel = new BlockPos(2, y, 2);
        Ground g = new Ground(helper, helper.absolutePos(rel), practice);
        PrismaPlortGameTests.whenLive(helper, rel, g::build, (t, done) -> {
            if (t != 1) return;
            try {
                test.accept(g);
            } finally {
                g.tearDown();
            }
            done.run();
        });
    }

    private static int trophies(Player p) { return p.getInventory().countItem(McSlimeItems.PRISMA_CORE_TROPHY_ITEM.get()); }

    /** Both parts from the start to the win, then a second win, which brings no second trophy. */
    static void wholeBattle(GameTestHelper helper) {
        on(helper, WHOLE, false, g -> {
            ProgressionSavedData data = saved("{" + ALL_RUNG + ",\"purification_active\":true,\"purification_clears\":7}");   // an old save in the middle of the battle of 18
            FakePlayer p = g.joins("CoreFighter");
            g.start(data);
            helper.assertFalse(data.isPurificationActive(), "the battle of 18 growths must stop");
            helper.assertTrue(CoreFight.start(g.level, g.arena, SMALL, data, l -> g.players) == null, "a second battle started in the same hall");
            helper.assertTrue(g.seals() == 9, "the way out must be shut, seals " + g.seals());
            helper.assertTrue(g.growths().size() == CoreFightRules.GROWTHS_AT_START, "growths at the start: " + g.growths().size());
            BlockPos young = g.growths().getFirst();
            helper.assertTrue(g.size(young) == 0, "it starts small");
            p.setPos(Vec3.atBottomCenterOf(young).add(1.2D, 0, 0));
            g.steps(20);
            helper.assertTrue(g.size(young) == 0, "it must not grow into a player");
            p.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(0, 2, 0))));
            g.steps(20);
            helper.assertTrue(g.size(young) == CoreTarrGrowthBlock.GROWN, "after a second it is big, not " + g.size(young));
            for (int part = 0; part < 18; part++) helper.assertTrue(g.level.getBlockState(young.offset(part % 3 - 1, part / 9, part / 3 % 3 - 1)).getValue(CoreTarrGrowthBlock.PART) == part, "block " + part + " of a growth");
            helper.assertTrue(g.fight.bossBar().getPlayers().contains(p) && g.fight.bossBar().getProgress() == 1.0F, "a full bar for who is in the hall");

            for (int i = 0; i < 900; i++) {
                g.steps(1);
                helper.assertTrue(g.growths().size() <= CoreFightRules.GROWTHS_AT_ONCE, "too many growths: " + g.growths().size());
                helper.assertTrue(g.inside(TarrSlimeEntity.class).size() <= CoreFightRules.TARR_AT_ONCE, "too many Tarr");
            }
            helper.assertTrue(g.growths().size() == CoreFightRules.GROWTHS_AT_ONCE && g.inside(TarrSlimeEntity.class).size() == CoreFightRules.TARR_AT_ONCE,
                    "after 900 ticks: " + g.growths().size() + " growths, " + g.inside(TarrSlimeEntity.class).size() + " Tarr");
            int everywhere = 0;
            for (BlockPos q : BlockPos.betweenClosed(-9, 0, -9, 9, 9, 9)) if (g.level.getBlockState(g.at(q)).is(McSlimeBlocks.CORE_TARR_GROWTH.get())) everywhere++;
            helper.assertTrue(everywhere == 18 * g.growths().size(), "growths outside their fixed spots, or not whole: " + everywhere + " blocks");
            TarrSlimeEntity fifth = McSlimeEntities.TARR_SLIME.get().create(g.level, EntitySpawnReason.EVENT);
            fifth.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(0, 5, 0))));
            helper.assertTrue(CoreFight.refuses(g.level, fifth), "a Tarr that splits must not make a fifth");

            BlockPos one = g.growths().getFirst();
            for (int i = 1; i < CoreFightRules.SPRAYS_PER_GROWTH; i++) g.sprayDown(one);
            helper.assertTrue(g.level.getBlockState(one).is(McSlimeBlocks.CORE_TARR_GROWTH.get()) && g.level.getBlockState(one).getValue(CoreTarrGrowthBlock.RED), "it must turn red and stay");
            helper.assertTrue(g.fight.score().cleared() == 0, "it only counts once it bursts");
            g.sprayDown(one);
            g.fight.step(g.level);
            helper.assertTrue(g.fight.score().cleared() == 1 && Math.abs(g.fight.bossBar().getProgress() - 17 / 18.0F) < 1e-5, "one growth takes 1/18, bar " + g.fight.bossBar().getProgress());

            g.toSecondPart();
            g.steps(1);
            helper.assertTrue(g.growths().isEmpty() && g.fight.bossBar().getProgress() == 1.0F, "the second part starts with a full bar and no growths");
            helper.assertTrue(g.fight.bossBar().getName().toString().contains("core_fight.barrier"), "the bar's name: " + g.fight.bossBar().getName());
            SlimeSpecies want = g.fight.score().want();
            helper.assertTrue(g.lit(0) && g.lit(1) && g.gauge(0) == 0 && g.gauge(1) == 0, "both intakes wait for plorts");
            helper.assertTrue(want != null && g.screen(0) == want && g.screen(1) == want, "both screens show " + want + ": " + g.screen(0) + ", " + g.screen(1));
            Vec3 away = g.arena.facing(Direction.WEST).getUnitVec3();
            p.setDeltaMovement(Vec3.ZERO);
            p.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(0, 2, 0))).add(away.scale(0.6D)));
            g.steps(1);
            helper.assertTrue(p.getDeltaMovement().dot(away) > 0.4D, "the barrier must throw out who is in it, moves " + p.getDeltaMovement());
            p.setDeltaMovement(Vec3.ZERO);
            p.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(2, 2, 2))));
            g.steps(1);
            helper.assertTrue(p.getDeltaMovement().equals(Vec3.ZERO), "but nobody beside it, moves " + p.getDeltaMovement());
            g.sprayBarrier(20);
            helper.assertTrue(g.fight.score().bar() == 1.0F, "a shut barrier must not be hurt");

            helper.assertTrue(g.before(0, g.plort(want), false).isAlive(), "a plort that only lies there must stay outside");
            for (Entity e : List.of(g.plort(g.other()), g.drop(McSlimeItems.SLIME_CARROT.get()), g.slime(want), McSlimeEntities.LARGO_SLIME.get().create(g.level, EntitySpawnReason.EVENT))) {
                g.before(0, e, true);
                Vec3 back = g.arena.facing(SMALL.intakes().getFirst().facing()).getUnitVec3();
                helper.assertTrue(e.isAlive() && e.getDeltaMovement().dot(back) > 0.2D, "it must come back out: " + e + ", moves " + e.getDeltaMovement());
                e.discard();
            }
            helper.assertTrue(g.fight.score().plorts() == 0 && g.lit(0) && g.lit(1), "plorts in: " + g.fight.score().plorts());
            helper.assertFalse(g.before(1, g.plort(want), true).isAlive(), "the first plort must go in");
            helper.assertTrue(!g.lit(0) && g.lit(1) && g.screen(0) == want, "the first intake shot into is the one that counts");
            helper.assertTrue(g.gauge(1) == 1 && g.gauge(0) == 0, "the gauges show " + g.gauge(0) + " and " + g.gauge(1));
            helper.assertTrue(g.before(0, g.plort(want), true).isAlive(), "the other intake must take none");
            for (int i = 1; i < CoreFightRules.PLORTS_TO_OPEN; i++) {
                helper.assertFalse(g.fight.score().isOpen(), "opened with " + i);
                g.before(1, g.plort(want), true);
            }
            helper.assertTrue(g.fight.score().isOpen() && g.sprinklerRuns() && g.fight.bossBar().getColor() == BossEvent.BossBarColor.RED, "six plorts start the sprinkler and the barrier turns red");
            helper.assertTrue(g.gauge(1) == 6 && g.screen(0) == null && g.screen(1) == null, "it is full and asks for nothing");
            helper.assertTrue(g.before(1, g.plort(want), true).isAlive(), "a seventh must stay outside");
            g.sprayBarrier(10);
            float left = g.fight.score().bar();
            helper.assertTrue(left < 1.0F, "an open barrier must be hurt");
            g.steps(CoreFightRules.OPEN_TICKS);
            helper.assertTrue(!g.fight.score().isOpen() && !g.sprinklerRuns() && g.lit(0) && g.lit(1) && g.gauge(0) == 0 && g.gauge(1) == 0 && g.fight.bossBar().getColor() == BossEvent.BossBarColor.PURPLE, "it shuts after 10 seconds");
            helper.assertTrue(g.fight.score().want() != null && g.fight.score().want() != want && g.screen(0) == g.fight.score().want(), "then it asks for another kind than " + want + ", not " + g.fight.score().want());
            g.sprayBarrier(10);
            helper.assertTrue(g.fight.score().bar() == left, "shut again, it must not be hurt");
            g.steps(300);
            long own = g.inside(BaseSlimeEntity.class).stream().filter(CoreFight::brought).count();
            helper.assertTrue(own > 0 && own <= CoreFightRules.SLIMES_AT_ONCE, "slimes of the hall: " + own);

            helper.assertTrue(trophies(p) == 0 && !data.isLabyrinthStabilized(), "won too early");
            FakePlayer friend = g.joins("CoreFriend");
            g.win();
            g.isOver("won");
            helper.assertTrue(data.isLabyrinthStabilized() && trophies(p) == 1 && trophies(friend) == 1, "a win stabilizes the labyrinth and gives one trophy to each who is there, got " + trophies(p) + " and " + trophies(friend));

            g.start(data);
            g.win();
            g.isOver("won again");
            helper.assertTrue(data.isLabyrinthStabilized() && trophies(p) == 1 && trophies(friend) == 1, "no second trophy, got " + trophies(p) + " and " + trophies(friend));
        });
    }

    /** Shared by all in the hall; lost once the last one is gone, with nothing taken, and to be fought from the beginning again. */
    static void lostBattle(GameTestHelper helper) {
        on(helper, LOST, false, g -> {
            ProgressionSavedData data = saved("{" + ALL_RUNG + "}");
            FakePlayer a = g.joins("CoreA"), b = g.joins("CoreB");
            g.start(data);
            g.wash(g.growths().getFirst());
            helper.assertTrue(CoreFight.keepsPack(a), "who is knocked out in the battle keeps the Vacpack's load");
            a.setPos(a.getX() + 40, a.getY(), a.getZ());
            helper.assertFalse(CoreFight.keepsPack(a), "outside the hall the usual rule holds");
            g.steps(CoreFightRules.NOBODY_TICKS * 3);
            helper.assertTrue(CoreFight.in(g.level, g.arena) == g.fight && g.fight.score().cleared() == 1, "one is still in there");
            helper.assertTrue(List.copyOf(g.fight.bossBar().getPlayers()).equals(List.of(b)), "the bar is for those in the hall");
            b.setHealth(0);
            g.steps(CoreFightRules.NOBODY_TICKS - 1);
            helper.assertTrue(CoreFight.in(g.level, g.arena) == g.fight, "lost too early");
            g.steps(1);
            g.isOver("lost");
            helper.assertTrue(!data.isLabyrinthStabilized() && trophies(a) + trophies(b) == 0, "a lost battle must not count");
            helper.assertTrue(CoreFightTalk.state(g.level, withTank(g.joins("CoreC")), g.arena, data) == Talk.READY, "Gigi must offer it again");
            g.start(data);
            helper.assertTrue(g.fight.score().cleared() == 0 && g.fight.score().bar() == 1.0F, "it starts from the beginning");
        });
    }

    /** Closes the world and opens it again: the battle is taken up from what the file says. */
    private static void reopen(Ground g, ProgressionSavedData data) {
        CoreFight.State was = g.fight.state();
        var file = CoreFightArenas.CODEC.encodeStart(JsonOps.INSTANCE, CoreFightArenas.get(g.level)).getOrThrow();
        CoreFight.forget(g.level, g.arena);
        CoreFight.State read = CoreFightArenas.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow().battle(g.arena).orElse(null);
        g.helper.assertTrue(was.equals(read), "saved " + was + ", read " + read);
        g.fight = CoreFight.resume(g.level, g.arena, SMALL, data, l -> g.players, read);
        g.helper.assertTrue(g.fight != null && g.fight.state().equals(was), "it must stand as it did, not " + (g.fight == null ? null : g.fight.state()));
    }

    /** The world is closed in both parts of a battle: it goes on where it was, but not before a player is in the hall. */
    static void leftBattle(GameTestHelper helper) {
        on(helper, LEFT, false, g -> {
            ProgressionSavedData data = saved("{" + ALL_RUNG + "}");
            FakePlayer p = g.joins("CoreLeaver");
            g.start(data);
            g.steps(400);
            g.wash(g.growths().getFirst());
            g.sprayDown(g.growths().getFirst());
            List<BlockPos> there = g.growths();
            int tarr = g.inside(TarrSlimeEntity.class).size();
            helper.assertTrue(tarr > 0, "no Tarr yet");
            g.players.clear();
            reopen(g, data);
            helper.assertFalse(CoreFight.refuses(g.level, g.inside(TarrSlimeEntity.class).getFirst()), "a Tarr of the battle must load again");
            helper.assertTrue(CoreFightTalk.state(g.level, withTank(g.joins("CoreAsker")), g.arena, data) == Talk.RUNNING, "it is still the same battle");
            g.players.clear();
            CoreFight.State waits = g.fight.state();
            g.steps(CoreFightRules.NOBODY_TICKS * 5);
            helper.assertTrue(CoreFight.in(g.level, g.arena) == g.fight && g.fight.state().equals(waits), "with nobody there yet it must wait, not be lost");
            g.level.removeBlock(there.getFirst(), false);   // the blocks were saved a moment earlier than the rest
            g.level.removeBlock(g.at(SMALL.exitFrom()), false);
            g.players.add(p);
            g.steps(1);
            helper.assertTrue(g.growths().containsAll(there) && g.seals() == 9 && g.inside(TarrSlimeEntity.class).size() >= tarr, "growths " + g.growths().size() + " of " + there.size() + ", seals " + g.seals());
            helper.assertTrue(g.fight.score().cleared() == 1 && g.fight.bossBar().getPlayers().contains(p) && Math.abs(g.fight.bossBar().getProgress() - 17 / 18.0F) < 1e-5, "the bar goes on");

            g.toSecondPart();
            SlimeSpecies want = g.fight.score().want();
            for (int i = 0; i < 2; i++) g.before(1, g.plort(want), true);
            reopen(g, data);
            g.steps(1);
            helper.assertTrue(g.fight.score().plorts() == 2 && g.fight.score().want() == want && g.lit(1) && !g.lit(0) && g.gauge(1) == 2 && g.screen(0) == want, "two plorts of " + want + " are in, now " + g.fight.score().state());
            helper.assertTrue(g.fight.bossBar().getName().toString().contains("core_fight.barrier"), "the bar's name: " + g.fight.bossBar().getName());
            for (int i = 2; i < CoreFightRules.PLORTS_TO_OPEN; i++) g.before(1, g.plort(want), true);
            g.sprayBarrier(5);
            reopen(g, data);
            int open = g.fight.score().openTicks();
            helper.assertTrue(open > 0 && g.fight.bossBar().getColor() == BossEvent.BossBarColor.RED, "the sprinkler still runs");
            g.steps(open);
            helper.assertTrue(!g.fight.score().isOpen() && !g.sprinklerRuns() && g.fight.score().want() != want, "it stops when its time is up, and asks for another kind");
            g.win();
            g.isOver("won after it was closed three times");
            helper.assertTrue(data.isLabyrinthStabilized() && trophies(p) == 1, "it counts, trophies " + trophies(p));

            // a file that is broken: no battle, and nobody is shut in
            g.start(saved("{" + ALL_RUNG + "}"));
            var file = CoreFightArenas.CODEC.encodeStart(JsonOps.INSTANCE, CoreFightArenas.get(g.level)).getOrThrow().toString();
            for (String[] change : new String[][] {{"\"part\":\"GROWTHS\"", "\"part\":\"DANCE\""}, {"\"next_tarr\":", "\"next\":"}}) {
                helper.assertTrue(file.contains(change[0]), "the file has no " + change[0] + ": " + file);
                var broken = CoreFightArenas.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(file.replace(change[0], change[1]))).getOrThrow();
                helper.assertTrue(broken.fighting().contains(g.arena) && broken.battle(g.arena).isEmpty(), "it must know that there was a battle, but not go on with it");
            }
            CoreFight.State s = g.fight.state();
            CoreFight.forget(g.level, g.arena);
            helper.assertTrue(CoreFight.resume(g.level, g.arena, SMALL, data, l -> g.players, new CoreFight.State(s.score(), s.left().subList(1, 8), s.red(), s.since(), 1, 1, 1, 1, 1, List.of(), java.util.Map.of())) == null, "a battle of another hall must not go on here");
            helper.assertTrue(CoreFightArenas.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow().fighting().isEmpty(), "an older world has none");
            CoreFightArenas.get(g.level).remove(g.arena);
            helper.assertTrue(g.growths().isEmpty() || CoreFight.in(g.level, g.arena) == null, "it is gone");
            CoreFight.clear(g.level, g.arena, SMALL);
            g.isClear("cleared away");
        });
    }

    /** Without a plort of one's own: the slimes asked for are always there and drop six within a minute, which they do not eat themselves. */
    static void plortsFromTheHall(GameTestHelper helper) {
        on(helper, SHOTS, true, g -> {
            FakePlayer p = g.joins("CoreGatherer");
            g.start(saved("{}"));
            g.toSecondPart();
            for (int round = 0; round < 2; round++) {
                SlimeSpecies want = g.fight.score().want();
                int ticks = 0;
                while (!g.fight.score().isOpen()) {
                    helper.assertTrue(++ticks <= 1200, "after a minute only " + g.fight.score().plorts() + " plorts of " + want);
                    g.steps(1);
                    g.inside(TarrSlimeEntity.class).forEach(Entity::discard);
                    if (ticks > 200) helper.assertTrue(g.inside(BaseSlimeEntity.class).stream().filter(s -> CoreFight.brought(s) && s.getSpecies() == want).count() >= CoreFightRules.WANTED_AT_LEAST, "too few " + want);
                    for (ItemEntity i : g.inside(ItemEntity.class)) if (CoreFight.brought(i) && i.getItem().is(McSlimeItems.getPlortItem(want))) {
                        i.discard();
                        g.before(0, g.plort(want), true);
                    }
                }
                helper.assertTrue(ticks >= 600, "six plorts in " + ticks + " ticks is too fast");
                g.steps(CoreFightRules.OPEN_TICKS);
            }

            g.steps(3000);
            g.inside(TarrSlimeEntity.class).forEach(Entity::discard);
            List<ItemEntity> lying = g.inside(ItemEntity.class).stream().filter(CoreFight::brought).toList();
            helper.assertTrue(lying.size() == CoreFightRules.PLORTS_AT_ONCE, "nobody picks them up: " + lying.size() + " lie there");
            SlimeSpecies want = g.fight.score().want();
            g.open(1);
            g.steps(CoreFightRules.OPEN_TICKS);
            g.steps(3000);
            SlimeSpecies next = g.fight.score().want();
            helper.assertTrue(g.inside(ItemEntity.class).stream().filter(i -> CoreFight.brought(i) && i.getItem().is(McSlimeItems.getPlortItem(next))).count() >= CoreFightRules.PLORTS_TO_OPEN, "those of " + want + " must make room for " + next);
            BaseSlimeEntity own = g.inside(BaseSlimeEntity.class).stream().filter(CoreFight::brought).findFirst().orElseThrow();
            helper.assertFalse(own.canEatItem(new ItemStack(McSlimeItems.getPlortItem(own.getSpecies() == SlimeSpecies.PINK ? SlimeSpecies.ROCK : SlimeSpecies.PINK))), "a slime of the battle must eat no plorts");

            // one that the Vacpack takes and shoots again stays the battle's; the player's own stays theirs, and none of them pile up
            ItemEntity mine = g.plort(next), theirs = g.inside(ItemEntity.class).stream().filter(CoreFight::brought).findFirst().orElseThrow();
            helper.assertTrue(CoreFight.apart(mine, theirs) && !CoreFight.apart(mine, g.plort(next)), "only the battle's own keep apart");
            mine.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(5, 2, 5))));
            g.level.addFreshEntity(mine);
            CoreFight.taken(g.level, p, theirs, "item:mcslime:pink_plort", 1);
            for (int i = 0; i < 2; i++) {
                ItemEntity again = g.drop(McSlimeItems.PINK_PLORT.get());
                again.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(5, 2, -5))));
                g.level.addFreshEntity(again);
                CoreFight.shot(g.level, p, again, "item:mcslime:pink_plort");
                helper.assertTrue(CoreFight.brought(again) == (i == 0), "shot " + i + " of one that was taken");
            }
            CoreFight.stop(g.level, g.arena);
            g.isOver("stopped");
            helper.assertTrue(mine.isAlive() && g.inside(ItemEntity.class).size() >= 2, "the player's own plorts stay, there are " + g.inside(ItemEntity.class).size());
        });
    }

    private static FakePlayer withTank(FakePlayer p) {
        var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
        vac.setHasWaterTank(true);
        vac.setWaterAmount(10);
        return p;
    }

    /** Who may start one, in new and old worlds; without a hall for it Gigi keeps to the battle there is. */
    static void whoMayStart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena real = new Arena(helper.absolutePos(new BlockPos(2, 100, 2)), Rotation.NONE, false), practice = new Arena(real.middle(), Rotation.NONE, true);
        FakePlayer dry = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "CoreDry"));
        FakePlayer wet = withTank(new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "CoreWet")));
        ProgressionSavedData none = saved("{}"), rung = saved("{" + ALL_RUNG + "}"), won = saved("{" + ALL_RUNG + ",\"labyrinth_stabilized\":true}"), wonLongAgo = saved("{\"labyrinth_stabilized\":true}");
        Object[][] cases = {{real, wet, none, Talk.HARMONIZERS_MISSING}, {real, dry, rung, Talk.NO_WATER_TANK}, {real, wet, rung, Talk.READY}, {real, wet, won, Talk.READY_AGAIN},
                {real, wet, wonLongAgo, Talk.READY_AGAIN}, {real, dry, won, Talk.NO_WATER_TANK}, {practice, wet, none, Talk.READY}, {practice, dry, none, Talk.NO_WATER_TANK}};
        for (Object[] c : cases) {
            Talk was = CoreFightTalk.state(level, (ServerPlayer) c[1], (Arena) c[0], (ProgressionSavedData) c[2]);
            helper.assertTrue(was == c[3], "expected " + c[3] + ", was " + was);
        }
        helper.assertTrue(won.isLabyrinthStabilized() && !won.isPurificationActive(), "asking must not touch an old win");
        helper.assertTrue(CoreFightTalk.talk(level, wet, Vec3.atCenterOf(real.middle()), rung) == null, "no hall there, so no such battle");
        helper.succeed();
    }

    /** A hall that stands in the world makes itself known by its core: a battle can be fought there, Gigi is in her room and talks through its window. */
    static void theHallItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Direction front : Direction.Plane.HORIZONTAL) {
            BlockPos heart = helper.absolutePos(new BlockPos(2, 220, 2));
            Arena hall = CoreFightHall.of(heart, front);
            helper.assertTrue(hall.at(CoreFightHall.HEART).equals(heart) && hall.facing(Direction.EAST) == front, "the hall of a core that looks " + front + ": " + hall);
            BlockPos sprinkler = hall.at(CoreFightPlaces.HALL.sprinkler()), gigi = hall.at(CoreFightHall.GIGI), pane = hall.at(new BlockPos(1, 8, 32)), frame = hall.at(new BlockPos(3, 8, 31));
            try {
                AABB box = new AABB(hall.middle()).inflate(46, 0, 46);
                for (int x = (int) box.minX >> 4; x <= (int) box.maxX >> 4; x++) for (int z = (int) box.minZ >> 4; z <= (int) box.maxZ >> 4; z++) level.getChunk(x, z);
                helper.assertFalse(CoreFightHall.settle(level, heart, front), "a core without its hall is no hall");
                level.setBlock(sprinkler, McSlimeBlocks.CORE_SPRINKLER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                helper.assertTrue(CoreFightHall.settle(level, heart, front) && CoreFightArenas.get(level).arenas().contains(hall), "the hall is not known");
                helper.assertTrue(CoreFightHall.settle(level, heart, front), "nor is it a second time");
                List<com.pryuan.mcslime.entity.npc.GigiEntity> her = level.getEntitiesOfClass(com.pryuan.mcslime.entity.npc.GigiEntity.class, new AABB(gigi).inflate(6));
                helper.assertTrue(her.size() == 1 && her.getFirst().blockPosition().equals(gigi), "one Gigi in her room, there are " + her.size());

                level.setBlock(pane, McSlimeBlocks.LABYRINTH_DOME_GLASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(frame, McSlimeBlocks.LABYRINTH_GIGI_WINDOW.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                Direction out = hall.facing(Direction.NORTH);
                for (BlockPos glass : List.of(pane, frame)) {
                    helper.assertTrue(CoreFightHall.behind(level, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(glass), out, glass, false)) == her.getFirst(), "she must hear a click on " + level.getBlockState(glass));
                    helper.assertTrue(CoreFightHall.behind(level, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(glass), out.getOpposite(), glass, false)) == null, "nobody stands on the other side");
                }
                helper.assertTrue(CoreFightHall.behind(level, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(sprinkler), out, sprinkler, false)) == null, "she hears no click on a machine");

                List<CoreFightHall.Plant> plants = CoreFightHall.plants(level, heart, front);
                helper.assertTrue(plants.size() > 2900, "plants for a purified hall: " + plants.size());
                Set<BlockPos> lawn = new java.util.HashSet<>(), drawn = new java.util.HashSet<>();   // the grass as the file has it, which stands with its lowest corner at 62, -2, -56 of the hall and looks south
                level.getStructureTemplateManager().get(com.pryuan.mcslime.McSlimeMod.id("sr2_bld/core_hall_after")).orElseThrow().filterBlocks(BlockPos.ZERO, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), McSlimeBlocks.RAINBOW_GRASS_BLOCK.get())
                        .forEach(c -> drawn.add(hall.at(new BlockPos(c.pos().getZ() - 56, c.pos().getY() - 2, 62 - c.pos().getX()))));
                for (CoreFightHall.Plant q : plants) if (q.state().is(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get())) lawn.add(q.at());
                helper.assertTrue(lawn.equals(drawn), "the grass comes in another place than where the hall has its beds, looking " + front);
                Set<BlockPos> taken = new java.util.HashSet<>(com.pryuan.mcslime.mechanic.corefight.CoreFightGround.machinesAt(hall).keySet());
                for (BlockPos g : CoreFightPlaces.HALL.growths()) taken.addAll(McSlimeBlocks.CORE_TARR_GROWTH.get().cells(hall.at(g), 0, false).keySet());
                for (CoreFightHall.Plant q : plants) helper.assertTrue(!taken.contains(q.at()) && hall.holds(CoreFightPlaces.HALL.hall(), Vec3.atBottomCenterOf(q.at())), q + " is in the way, or outside");
                CoreFightHall.leave(level, heart, front);
                helper.assertFalse(CoreFightArenas.get(level).arenas().contains(hall), "without its core it is no hall any more");
            } finally {
                CoreFightArenas.get(level).remove(hall);
                level.getEntitiesOfClass(com.pryuan.mcslime.entity.npc.GigiEntity.class, new AABB(gigi).inflate(6)).forEach(Entity::discard);
                for (BlockPos b : List.of(sprinkler, pane, frame)) level.setBlock(b, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        helper.succeed();
    }

    /** With the Vacpack itself: water washes a growth, the stand and its ball of water fill the tank, a plort that is shot goes into the intake. */
    static void withTheVacpack(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, VACPACK, 2);
        Ground g = new Ground(helper, helper.absolutePos(rel), true);
        PrismaPlortGameTests.whenLive(helper, rel, 8, g::build, (t, done) -> {
            if (t == 1) {
                FakePlayer p = withTank(g.joins("CoreShooter"));
                var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
                g.start(saved("{}"));
                for (int i = 0; i < 8 && !vac.isWaterSlotSelected(); i++) vac.cycleSlot(1);
                BlockPos growth = g.growths().getFirst();
                look(p, growth.above(3), 90, 0);
                for (int i = 0; i < CoreFightRules.SPRAYS_PER_GROWTH; i++) VacpackItem.shootFromVacpack(g.level, p);
                helper.assertTrue(g.fight.score().cleared() == 1 && vac.getWaterAmount() == 10 - CoreFightRules.SPRAYS_PER_GROWTH, "washed " + g.fight.score().cleared() + ", water " + vac.getWaterAmount());
                g.toSecondPart();
                BlockPos stand = g.at(SMALL.waterStands().getFirst());
                look(p, stand.above(1), 90, 0);
                int before = vac.getWaterAmount();
                VacpackItem.vacuumPulse(g.level, p, false);
                helper.assertTrue(vac.getWaterAmount() > before, "the stand must fill the tank, still " + vac.getWaterAmount());
                g.level.setBlock(stand.above(1), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);   // as the purified hall grows it
                helper.assertTrue(VacpackItem.waterAhead(g.level, p, p.getEyePosition(), p.getEyePosition().add(0, -6, 0)), "grass before the stand must not hold the water back");
                g.level.setBlock(stand.above(1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                Vec3 ball = Vec3.atBottomCenterOf(stand).add(0, 1.9D, 0);
                helper.assertTrue(CoreWaterStandBlock.ballBetween(g.level, ball.add(4, 0, 0), ball.add(-4, 0, 0)), "it fills at the ball of water too");
                helper.assertFalse(CoreWaterStandBlock.ballBetween(g.level, ball.add(4, 1, 0), ball.add(-4, 1, 0)), "but not over it");

                g.inside(TarrSlimeEntity.class).forEach(Entity::discard);   // they would eat it
                var in = SMALL.intakes().getFirst();
                Direction front = g.arena.facing(in.facing());
                while (vac.isWaterSlotSelected()) vac.cycleSlot(1);
                helper.assertTrue(VacHotbar.tryInsert(p, "item:mcslime:" + g.fight.score().want().getPlortId(), 1) == 1, "no plort to shoot");
                look(p, g.at(in.at()).relative(front, 3), 0, front.getOpposite().toYRot());
                for (int i = 0; i < 8 && p.getInventory().getItem(VacHotbar.selectedHotbarIndex(p, vac)).isEmpty(); i++) vac.cycleSlot(1);
                VacpackItem.shootFromVacpack(g.level, p);
                return;
            }
            if (g.fight.score().plorts() == 0) {
                helper.assertTrue(t < 60, "the plort that was shot did not go in; there are: " + g.inside(ItemEntity.class).stream().map(s -> s.position().subtract(Vec3.atLowerCornerOf(g.arena.middle())).toString()).toList());
                return;
            }
            g.tearDown();
            done.run();
        });
    }

    /**
     * Shots that miss: a slime out of the Vacpack is a new one, but as many as the battle's own that went in are the battle's again and go with
     * it. The one the player had brought stays.
     */
    static void missedShots(GameTestHelper helper) {
        on(helper, VACPACK - 100, true, g -> {
            FakePlayer p = withTank(g.joins("CoreMisser"));
            g.start(saved("{}"));
            g.toSecondPart();
            for (Entity e : g.inside(Entity.class)) if (!(e instanceof Player)) e.discard();
            var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
            helper.assertTrue(VacHotbar.tryInsert(p, "slime:pink", 1) == 1, "the player brings one");
            BlockPos before = g.at(new BlockPos(5, 2, 5));
            for (int i = 0; i < 2; i++) {
                BaseSlimeEntity own = McSlimeEntities.PINK_SLIME.get().create(g.level, EntitySpawnReason.EVENT);
                own.addTag("core_fight");
                own.setPos(Vec3.atBottomCenterOf(before));
                g.level.addFreshEntity(own);
                look(p, before, 90, 0);
                p.setPos(p.getX(), p.getY() + 0.5D, p.getZ());   // within the Vacpack's reach: nothing moves within a tick
                for (int k = 0; k < 40 && own.isAlive(); k++) VacpackItem.vacuumPulse(g.level, p, false);
                helper.assertFalse(own.isAlive(), "the Vacpack did not take slime " + i);
            }
            for (int i = 0; i < 8 && !"slime:pink".equals(VacHotbar.entryOf(p.getInventory().getItem(VacHotbar.selectedHotbarIndex(p, vac)))); i++) vac.cycleSlot(1);
            for (int i = 1; i <= 3; i++) {
                VacpackItem.shootFromVacpack(g.level, p);
                List<BaseSlimeEntity> out = g.inside(BaseSlimeEntity.class);
                long own = out.stream().filter(s -> s.entityTags().contains("core_fight")).count();
                helper.assertTrue(out.size() == i && own == Math.min(i, 2), "after " + i + " shots: " + out.size() + " slimes, the battle's own " + own);
            }
            CoreFight.stop(g.level, g.arena);
            g.isOver("stopped");
            helper.assertTrue(g.inside(BaseSlimeEntity.class).size() == 1, "just the player's own slime stays, there are " + g.inside(BaseSlimeEntity.class).size());
        });
    }

    /**
     * The way to the battle from one end to the other: three statues take the plorts that lie before them, only the third opens the gem door
     * and one can walk through, all five bells are rung, and then a player with a water tank may start the battle. It is fought on a copy of
     * the progress, so the world's own is not won or lost.
     */
    static void fromTheStatuesToTheBattle(GameTestHelper helper) {
        String gate = "gate:gametest_statues_to_battle";
        SlimeSpecies[] kinds = {SlimeSpecies.TWIN, SlimeSpecies.SLOOMBER, SlimeSpecies.SHADOW};
        BlockPos rel = new BlockPos(2, CHAIN, 2);
        Ground g = new Ground(helper, helper.absolutePos(rel), false);
        ServerLevel level = helper.getLevel();
        BlockPos middle = g.arena.middle(), door = middle.offset(0, 2, 0);
        int last = 30 + GemDoorMove.DOWN + 12;
        PrismaPlortGameTests.whenLive(helper, rel, () -> {
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-5, 1, -5), middle.offset(5, 1, 6))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(door, McSlimeBlocks.PLORT_DOOR.get().defaultBlockState(), Block.UPDATE_ALL);
            PlortDoorBlockEntity stone = (PlortDoorBlockEntity) level.getBlockEntity(door);
            stone.setGateId(gate);
            stone.setSize(5, 5);
            for (int i = 0; i < 3; i++) {
                BlockPos at = door.offset(2 * i - 2, 0, 4);
                level.setBlock(at, McSlimeBlocks.PLORT_STATUE.get().defaultBlockState(), Block.UPDATE_ALL);
                String kind = kinds[i].name().toLowerCase(java.util.Locale.ROOT);
                ((PlortStatueBlockEntity) level.getBlockEntity(at)).configure(kind, gate, kind, Set.of("twin", "sloomber", "shadow"));
            }
        }, (t, done) -> {
            ProgressionSavedData world = ProgressionSavedData.get(level);
            if (t == 6 || t == 14 || t == 22) {
                int i = (t - 6) / 8;
                helper.assertTrue(world.getGateParts(gate).size() == i && !world.isFlagUnlocked(gate), "fed before plort " + i + ": " + world.getGateParts(gate));
                helper.assertTrue(walksTo(level, door) > door.getZ() + 1, "after " + i + " statues the door must still be shut");
                Vec3 before = Vec3.atBottomCenterOf(door.offset(2 * i - 2, 0, 4)).add(0, 0, -0.9D);
                level.addFreshEntity(new ItemEntity(level, before.x, before.y + 0.1D, before.z, new ItemStack(McSlimeItems.getPlortItem(kinds[i])), 0, 0, 0));
            }
            if (t == 30) helper.assertTrue(world.isFlagUnlocked(gate), "three statues fed, but the gate has just " + world.getGateParts(gate));
            if (t != last) return;
            try {
                helper.assertTrue(walksTo(level, door) < door.getZ() - 1, "one must be able to walk through the open door");
                helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(door).inflate(6)).isEmpty(), "each statue takes its plort");
                clearChain(level, middle);

                FakePlayer p = withTank(g.joins("CoreChain"));
                for (LabyrinthBigBellBlock.BellColor color : LabyrinthBigBellBlock.BellColor.values()) {
                    if (!PurificationBattleManager.missingHarmonizers(world).isEmpty())
                        helper.assertTrue(CoreFightTalk.state(level, p, g.arena, copy(world)) == Talk.HARMONIZERS_MISSING, "not all bells are rung, but the battle may begin");
                    LabyrinthBigBellBlock.cells(middle.above(2), color, Direction.EAST).forEach((q, st) -> level.setBlock(q, st, Block.UPDATE_ALL));
                    helper.assertTrue(LabyrinthBigBellBlock.ring(level, middle.above(2), new Vec3(1, 0, 0), null), color + " should ring");
                    clearChain(level, middle);
                }
                ProgressionSavedData data = copy(world);
                boolean wonBefore = world.isLabyrinthStabilized();
                helper.assertTrue(PurificationBattleManager.missingHarmonizers(data).isEmpty(), "still missing: " + PurificationBattleManager.missingHarmonizers(data));
                Talk talk = CoreFightTalk.state(level, p, g.arena, data);
                helper.assertTrue(talk == Talk.READY, "all bells rung, but Gigi says " + talk);

                g.build();
                g.start(data);
                helper.assertTrue(g.growths().size() == CoreFightRules.GROWTHS_AT_START && g.seals() == 9, "growths " + g.growths().size() + ", exit seals " + g.seals());
                helper.assertTrue(g.fight.bossBar().getPlayers().contains(p), "who is in the hall should see the bar");
                helper.assertTrue(CoreFightTalk.state(level, p, g.arena, data) == Talk.RUNNING, "the battle should go on");
                g.win();
                helper.assertTrue(data.isLabyrinthStabilized() && world.isLabyrinthStabilized() == wonBefore, "won in the copy, and only there");
            } finally {
                clearChain(level, middle);
                g.tearDown();
            }
            done.run();
        });
    }

    /** The world's progress as it stands, but for the battle: another test may have fought or won one in the same world. */
    private static ProgressionSavedData copy(ProgressionSavedData data) {
        ProgressionSavedData out = ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, ProgressionSavedData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
        out.setLabyrinthStabilized(false);
        out.setPurificationState(false, 0);
        return out;
    }

    private static void clearChain(ServerLevel level, BlockPos middle) {
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-5, 1, -5), middle.offset(5, 10, 6)))
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** How far north one gets who walks straight at the door from two blocks before it. */
    private static double walksTo(ServerLevel level, BlockPos door) {
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "CoreWalker"));
        p.setPos(door.getX() + 0.5D, door.getY(), door.getZ() + 2.5D);
        for (int i = 0; i < 50; i++) {
            p.setOnGround(true);
            p.move(MoverType.SELF, new Vec3(0, 0, -0.1D));
        }
        return p.getZ();
    }

    private static void look(FakePlayer p, BlockPos feet, float down, float turn) {
        p.setPos(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
        p.setXRot(down);
        p.setYRot(turn);
        p.setYHeadRot(turn);
    }
}
