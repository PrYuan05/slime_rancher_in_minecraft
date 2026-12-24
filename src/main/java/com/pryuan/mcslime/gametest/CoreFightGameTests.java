package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.CoreSlimeIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.corefight.CoreFight;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.corefight.CoreFightPlaces;
import com.pryuan.mcslime.mechanic.corefight.CoreFightRules;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk.Talk;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The last battle in the core hall, played on a small ground of its own high over the other tests: a whole one, a lost one, one that was left by
 * closing the world, who may start one, and what the Vacpack does in it. Each brings its own progress; the world's is not touched.
 */
final class CoreFightGameTests {
    private CoreFightGameTests() {}

    private static final String ALL_RUNG = "\"unlocked_flags\":[\"harmonizer:gold\",\"harmonizer:blue\",\"harmonizer:red\",\"harmonizer:violet\",\"harmonizer:emerald\"]";

    private static final CoreFightPlaces SMALL = new CoreFightPlaces(new CoreFightPlaces.Hall(8, 0, 9), new CoreFightPlaces.Barrier(0, 0, 1, 1, 6),
            spots(new int[][] {{3, 3}, {3, -3}, {-3, 3}, {-3, -3}, {0, 3}, {0, -3}, {3, 0}, {-3, 0}, {2, 4}, {-2, 4}, {2, -4}, {-2, -4}, {1, -2}}),
            List.of(new BlockPos(-5, 2, 3)),
            List.of(new CoreFightPlaces.Intake(new BlockPos(-5, 2, 0), Direction.EAST), new CoreFightPlaces.Intake(new BlockPos(5, 2, 0), Direction.WEST)),
            new BlockPos(0, 9, 0), new BlockPos(-1, 2, 5), new BlockPos(1, 4, 5), new CoreFightPlaces.Slimes(2, 3, 4));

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
            for (BlockPos p : BlockPos.betweenClosed(-5, 1, -5, 5, 1, 5)) level.setBlock(at(p), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (BlockPos p : SMALL.waterStands()) level.setBlock(at(p), McSlimeBlocks.CORE_WATER_STAND.get().defaultBlockState(), Block.UPDATE_ALL);
            for (var i : SMALL.intakes()) McSlimeBlocks.CORE_SLIME_INTAKE.get().cells(at(i.at()), arena.facing(i.facing()), false, 0).forEach((p, st) -> level.setBlock(p, st, Block.UPDATE_ALL));
            level.setBlock(at(SMALL.sprinkler()), McSlimeBlocks.CORE_SPRINKLER.get().defaultBlockState(), Block.UPDATE_ALL);
        }

        void tearDown() {
            CoreFight.stop(level, arena);
            CoreFight.clear(level, arena, SMALL);
            for (Entity e : inside(Entity.class)) if (!(e instanceof Player)) e.discard();
            for (BlockPos p : BlockPos.betweenClosed(-6, 0, -6, 6, 10, 6)) level.setBlock(at(p), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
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

        <T extends Entity> List<T> inside(Class<T> what) { return level.getEntitiesOfClass(what, new AABB(arena.middle()).inflate(9), Entity::isAlive); }

        List<BlockPos> growths() { return SMALL.growths().stream().map(this::at).filter(p -> level.getBlockState(p).is(McSlimeBlocks.CORE_TARR_GROWTH.get())).toList(); }

        int seals() {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(SMALL.exitFrom(), SMALL.exitTo())) if (level.getBlockState(at(p)).is(McSlimeBlocks.CORE_EXIT_SEAL.get())) n++;
            return n;
        }

        /** What the gauge of an intake shows, 0 to 6. */
        int gauge(int intake) {
            CoreFightPlaces.Intake in = SMALL.intakes().get(intake);
            for (BlockPos p : McSlimeBlocks.CORE_SLIME_INTAKE.get().cells(at(in.at()), arena.facing(in.facing()), false, 0).keySet()) {
                BlockState st = level.getBlockState(p);
                if (st.getValue(CoreSlimeIntakeBlock.PART) == CoreSlimeIntakeBlock.GAUGE) return st.getValue(CoreSlimeIntakeBlock.FILL);
            }
            return -1;
        }

        int size(BlockPos growth) { return level.getBlockState(growth).getValue(CoreTarrGrowthBlock.SIZE); }

        boolean lit(int intake) {
            BlockState st = level.getBlockState(at(SMALL.intakes().get(intake).at()));
            return st.is(McSlimeBlocks.CORE_SLIME_INTAKE.get()) && st.getValue(CoreSlimeIntakeBlock.LIT);
        }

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

        /** A slime right in front of an intake, shot there or not. */
        <T extends BaseSlimeEntity> T before(int intake, EntityType<T> type, boolean shot) {
            T s = type.create(level, EntitySpawnReason.EVENT);
            var in = SMALL.intakes().get(intake);
            Vec3 p = Vec3.atBottomCenterOf(at(in.at())).add(arena.facing(in.facing()).getUnitVec3().scale(0.8D));
            s.setPos(p.x, p.y, p.z);
            level.addFreshEntity(s);
            if (shot) CoreFight.slimeShot(level, players.getFirst(), s, "slime:pink");
            fight.step(level);
            return s;
        }

        void open(int intake) {
            for (int i = 0; i < CoreFightRules.SLIMES_TO_OPEN; i++) helper.assertFalse(before(intake, McSlimeEntities.PINK_SLIME.get(), true).isAlive(), "the intake left slime " + i + " outside");
            helper.assertTrue(fight.score().isOpen(), "six slimes must start the sprinkler");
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
            helper.assertTrue(inside(BaseSlimeEntity.class).stream().noneMatch(s -> s.entityTags().contains("core_fight")), when + ": the battle's own slimes are left");
        }

        void isOver(String when) {
            isClear(when);
            helper.assertTrue(CoreFight.in(level, arena) == null && !CoreFightArenas.get(level).fighting().contains(arena), when + ": the battle still goes on");
            helper.assertTrue(fight.bossBar().getPlayers().isEmpty(), when + ": the bar is still shown");
        }
    }

    private static void on(GameTestHelper helper, boolean practice, Consumer<Ground> test) {
        BlockPos rel = new BlockPos(2, 160, 2);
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
        on(helper, false, g -> {
            ProgressionSavedData data = saved("{" + ALL_RUNG + ",\"purification_active\":true,\"purification_clears\":7}");   // an old save in the middle of the battle of 18
            FakePlayer p = g.joins("CoreFighter");
            g.start(data);
            helper.assertFalse(data.isPurificationActive(), "the battle of 18 growths must stop");
            helper.assertTrue(CoreFight.start(g.level, g.arena, SMALL, data, l -> g.players) == null, "a second battle started in the same hall");
            helper.assertTrue(g.seals() == 9, "the way out must be shut, seals " + g.seals());
            helper.assertTrue(g.growths().size() == CoreFightRules.GROWTHS_AT_START, "growths at the start: " + g.growths().size());
            BlockPos young = g.growths().getFirst();
            helper.assertTrue(g.size(young) == 0, "it starts small");
            g.steps(20);
            helper.assertTrue(g.size(young) == CoreTarrGrowthBlock.GROWN, "after a second it is big, not " + g.size(young));
            helper.assertTrue(g.fight.bossBar().getPlayers().contains(p) && g.fight.bossBar().getProgress() == 1.0F, "a full bar for who is in the hall");

            for (int i = 0; i < 900; i++) {
                g.steps(1);
                helper.assertTrue(g.growths().size() <= CoreFightRules.GROWTHS_AT_ONCE, "too many growths: " + g.growths().size());
                helper.assertTrue(g.inside(TarrSlimeEntity.class).size() <= CoreFightRules.TARR_AT_ONCE, "too many Tarr");
            }
            helper.assertTrue(g.growths().size() == CoreFightRules.GROWTHS_AT_ONCE && g.inside(TarrSlimeEntity.class).size() == CoreFightRules.TARR_AT_ONCE,
                    "after 900 ticks: " + g.growths().size() + " growths, " + g.inside(TarrSlimeEntity.class).size() + " Tarr");
            int everywhere = 0;
            for (BlockPos q : BlockPos.betweenClosed(-6, 0, -6, 6, 9, 6)) if (g.level.getBlockState(g.at(q)).is(McSlimeBlocks.CORE_TARR_GROWTH.get())) everywhere++;
            helper.assertTrue(everywhere == g.growths().size(), "growths outside their fixed spots");
            TarrSlimeEntity fifth = McSlimeEntities.TARR_SLIME.get().create(g.level, EntitySpawnReason.EVENT);
            fifth.setPos(Vec3.atBottomCenterOf(g.at(new BlockPos(0, 4, 0))));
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
            helper.assertTrue(g.lit(0) && g.lit(1) && g.gauge(0) == 0 && g.gauge(1) == 0, "both intakes wait for slimes");
            g.sprayBarrier(20);
            helper.assertTrue(g.fight.score().bar() == 1.0F, "a shut barrier must not be hurt");

            helper.assertTrue(g.before(0, McSlimeEntities.PINK_SLIME.get(), false).isAlive(), "a slime that only stands there must stay outside");
            helper.assertTrue(g.before(0, McSlimeEntities.LARGO_SLIME.get(), true).isAlive(), "a Largo must stay outside");
            helper.assertTrue(g.fight.score().slimes() == 0, "slimes in: " + g.fight.score().slimes());
            helper.assertFalse(g.before(1, McSlimeEntities.PINK_SLIME.get(), true).isAlive(), "the first slime must go in");
            helper.assertTrue(!g.lit(0) && g.lit(1), "the first intake shot into is the one that counts");
            helper.assertTrue(g.gauge(1) > 0 && g.gauge(0) == 0, "the gauges show " + g.gauge(0) + " and " + g.gauge(1));
            helper.assertTrue(g.before(0, McSlimeEntities.PINK_SLIME.get(), true).isAlive(), "the other intake must take none");
            for (int i = 1; i < CoreFightRules.SLIMES_TO_OPEN; i++) {
                helper.assertFalse(g.fight.score().isOpen(), "opened with " + i);
                g.before(1, McSlimeEntities.PINK_SLIME.get(), true);
            }
            helper.assertTrue(g.fight.score().isOpen() && g.sprinklerRuns() && g.fight.bossBar().getColor() == BossEvent.BossBarColor.RED, "six slimes start the sprinkler and the barrier turns red");
            g.sprayBarrier(10);
            float left = g.fight.score().bar();
            helper.assertTrue(left < 1.0F, "an open barrier must be hurt");
            g.steps(CoreFightRules.OPEN_TICKS);
            helper.assertTrue(!g.fight.score().isOpen() && !g.sprinklerRuns() && g.lit(0) && g.lit(1) && g.gauge(0) == 0 && g.gauge(1) == 0 && g.fight.bossBar().getColor() == BossEvent.BossBarColor.PURPLE, "it shuts after 10 seconds");
            g.sprayBarrier(10);
            helper.assertTrue(g.fight.score().bar() == left, "shut again, it must not be hurt");
            g.steps(300);
            long own = g.inside(BaseSlimeEntity.class).stream().filter(s -> s.entityTags().contains("core_fight")).count();
            helper.assertTrue(own > 0 && own <= CoreFightRules.SLIMES_AT_ONCE, "slimes of the hall: " + own);

            helper.assertTrue(trophies(p) == 0 && !data.isLabyrinthStabilized(), "won too early");
            g.win();
            g.isOver("won");
            helper.assertTrue(data.isLabyrinthStabilized() && trophies(p) == 1, "a win stabilizes the labyrinth and gives one trophy, got " + trophies(p));

            g.start(data);
            g.win();
            g.isOver("won again");
            helper.assertTrue(data.isLabyrinthStabilized() && trophies(p) == 1, "no second trophy, got " + trophies(p));
        });
    }

    /** Shared by all in the hall; lost once the last one is gone, with nothing taken, and to be fought from the beginning again. */
    static void lostBattle(GameTestHelper helper) {
        on(helper, false, g -> {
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

    /** The world was closed in the middle of a battle: it knows that much, and what is left in the hall goes. */
    static void leftBattle(GameTestHelper helper) {
        on(helper, false, g -> {
            ProgressionSavedData data = saved("{" + ALL_RUNG + "}");
            g.joins("CoreLeaver");
            g.start(data);
            g.steps(400);
            helper.assertFalse(g.inside(TarrSlimeEntity.class).isEmpty(), "no Tarr to leave behind");
            CoreFightArenas saved = CoreFightArenas.get(g.level);
            var file = CoreFightArenas.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
            CoreFight.forget(g.level, g.arena);
            helper.assertTrue(CoreFightArenas.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow().fighting().contains(g.arena), "the file must know of the battle");
            helper.assertTrue(CoreFightArenas.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow().fighting().isEmpty(), "an older world has none");
            TarrSlimeEntity late = g.inside(TarrSlimeEntity.class).getFirst();
            helper.assertTrue(CoreFight.refuses(g.level, late), "a Tarr of the old battle must not load again");
            CoreFight.clear(g.level, g.arena, SMALL);
            saved.setFighting(g.arena, false);
            g.isClear("opened again");
            helper.assertTrue(!data.isLabyrinthStabilized() && CoreFight.in(g.level, g.arena) == null, "it counts as not fought");
            helper.assertTrue(CoreFightTalk.state(g.level, withTank(g.joins("CoreBack")), g.arena, data) == Talk.READY, "Gigi must offer it again");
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
        Arena real = new Arena(helper.absolutePos(new BlockPos(2, 160, 2)), Rotation.NONE, false), practice = new Arena(real.middle(), Rotation.NONE, true);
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

    /** With the Vacpack itself: water washes a growth, the stand fills the tank, a slime that is shot goes into the intake. */
    static void withTheVacpack(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 160, 2);
        Ground g = new Ground(helper, helper.absolutePos(rel), true);
        PrismaPlortGameTests.whenLive(helper, rel, g::build, (t, done) -> {
            if (t == 1) {
                FakePlayer p = withTank(g.joins("CoreShooter"));
                var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
                g.start(saved("{}"));
                for (int i = 0; i < 8 && !vac.isWaterSlotSelected(); i++) vac.cycleSlot(1);
                BlockPos growth = g.growths().getFirst();
                look(p, growth.above(2), 90, 0);
                for (int i = 0; i < CoreFightRules.SPRAYS_PER_GROWTH; i++) VacpackItem.shootFromVacpack(g.level, p);
                helper.assertTrue(g.fight.score().cleared() == 1 && vac.getWaterAmount() == 10 - CoreFightRules.SPRAYS_PER_GROWTH, "washed " + g.fight.score().cleared() + ", water " + vac.getWaterAmount());
                g.toSecondPart();
                BlockPos stand = g.at(SMALL.waterStands().getFirst());
                look(p, stand.above(1), 90, 0);
                int before = vac.getWaterAmount();
                VacpackItem.vacuumPulse(g.level, p, false);
                helper.assertTrue(vac.getWaterAmount() > before, "the stand must fill the tank, still " + vac.getWaterAmount());

                g.inside(TarrSlimeEntity.class).forEach(Entity::discard);   // they would eat it
                var in = SMALL.intakes().getFirst();
                Direction front = g.arena.facing(in.facing());
                while (vac.isWaterSlotSelected()) vac.cycleSlot(1);
                helper.assertTrue(VacHotbar.tryInsert(p, "slime:pink", 1) == 1, "no slime to shoot");
                look(p, g.at(in.at()).relative(front, 3), 0, front.getOpposite().toYRot());
                for (int i = 0; i < 8 && p.getInventory().getItem(VacHotbar.selectedHotbarIndex(p, vac)).isEmpty(); i++) vac.cycleSlot(1);
                VacpackItem.shootFromVacpack(g.level, p);
                return;
            }
            if (g.fight.score().slimes() == 0) {
                helper.assertTrue(t < 60, "the slime that was shot did not go in; slimes there: " + g.inside(BaseSlimeEntity.class).stream().map(s -> s.position().subtract(Vec3.atLowerCornerOf(g.arena.middle())).toString()).toList());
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
        on(helper, true, g -> {
            FakePlayer p = withTank(g.joins("CoreMisser"));
            g.start(saved("{}"));
            g.toSecondPart();
            for (Entity e : g.inside(Entity.class)) if (!(e instanceof Player)) e.discard();
            var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
            helper.assertTrue(VacHotbar.tryInsert(p, "slime:pink", 1) == 1, "the player brings one");
            BlockPos before = g.at(new BlockPos(3, 2, 3));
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

    private static void look(FakePlayer p, BlockPos feet, float down, float turn) {
        p.setPos(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
        p.setXRot(down);
        p.setYRot(turn);
        p.setYHeadRot(turn);
    }
}
