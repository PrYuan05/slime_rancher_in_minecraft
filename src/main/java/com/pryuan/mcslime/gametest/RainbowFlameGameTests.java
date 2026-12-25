package com.pryuan.mcslime.gametest;

import com.mojang.authlib.GameProfile;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.mechanic.disruption.FlameBarrier;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import com.pryuan.mcslime.mechanic.disruption.FlameWalls;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import java.util.function.Consumer;

/** What burning rainbow flames do (user 2026-12-24: 「彈開，扣 1 顆心，但彈開太多次會短暫接受人穿過去」); numbers in FlameBarrier. */
final class RainbowFlameGameTests {
    private RainbowFlameGameTests() {}

    /** A player who can be hurt, moved by hand; one {@link #to} is one tick. */
    private static final class Walker extends FakePlayer {
        private final FlameWall wall;
        private long now = 1000;

        private Walker(GameTestHelper helper, FlameWall wall, String name) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
            this.wall = wall;
            getAbilities().invulnerable = false;
        }

        @Override
        public boolean isInvulnerableTo(ServerLevel l, DamageSource s) { return false; }

        /** Go so far before the wall (behind it if less than 0); returns the health that cost. */
        private float to(double along, double before) {
            damageCooldownTime = 0;
            setHealth(getMaxHealth());
            setPos(wall.at(along, before, 0));
            setDeltaMovement(Vec3.ZERO);
            FlameBarrier.visit((ServerLevel) level(), this, List.of(wall), now++);
            return getMaxHealth() - getHealth();
        }

        private double before() { return wall.from(position()).z; }

        /** Three times into it from the front, all within ten seconds. */
        private void bounceThrice(GameTestHelper helper) {
            for (int i = 1; i <= FlameBarrier.BOUNCES; i++) {
                to(0, 2);
                helper.assertTrue(to(0, 0.2) == FlameBarrier.DAMAGE && before() > 1.9, "bounce " + i + " should throw back, now at " + before());
            }
        }
    }

    private static FlameWall wall(GameTestHelper helper, float yaw, float radius) {
        BlockPos at = helper.absolutePos(new BlockPos(7, 2, 7));
        return new FlameWall(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 6, 3.5F, radius, 0);
    }

    /** From either side, straight or round, slow or fast: back to that side, away from it, and a heart less. Beside and over it nothing. */
    static void throwsBack(GameTestHelper helper) {
        for (FlameWall wall : List.of(wall(helper, 0, 0), wall(helper, 131, 0), wall(helper, 45, 7.5F))) for (int side : new int[]{1, -1}) for (double step : new double[]{0.3, 3.5}) {
            Walker p = new Walker(helper, wall, "TestFlame");
            float lost = p.to(1, 2 * side);
            double before = 2;
            while (lost == 0 && before > -4) lost = p.to(1, side * (before -= step));
            String what = wall + " from " + side + " by " + step + ": ";
            helper.assertTrue(lost == 2.0F, what + "lost " + lost);
            helper.assertTrue(p.before() * side > 0.4, what + "stands " + p.before());
            Vec3 motion = p.getDeltaMovement();
            double away = (wall.from(p.position().add(motion)).z - p.before()) * side;
            helper.assertTrue(away > 0.5 && motion.y > 0.2, what + "thrown " + motion);
        }
        FlameWall wall = wall(helper, 0, 0);
        Walker p = new Walker(helper, wall, "TestFlameBeside");
        for (double before = 2; before > -2; before -= 0.3) helper.assertTrue(p.to(3.6, before) == 0, "hurt beside the wall");
        p.to(0, 2);
        p.setPos(wall.at(0, 0, 3.6));
        p.setHealth(p.getMaxHealth());
        FlameBarrier.visit(helper.getLevel(), p, List.of(wall), p.now++);
        helper.assertTrue(p.getHealth() == p.getMaxHealth(), "hurt above the wall");
        helper.succeed();
    }

    /** One sound each time they throw somebody back, and none while nobody is in them. */
    static void heardOnce(GameTestHelper helper) {
        FlameWall wall = wall(helper, 0, 0);
        Walker p = new Walker(helper, wall, "TestFlameHeard");
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = MechanismSoundGameTests.listen(helper, McSlimeSounds.RAINBOW_FLAMES_BURN.get(), wall.at(0, 0, 0), 8, made);
        try {
            p.to(0, 2);
            helper.assertTrue(heard.isEmpty(), "heard before anyone was in them");
            p.to(0, 0.2);
            p.to(0, 2);
            helper.assertTrue(heard.size() == 1, "thrown back once, heard " + heard.size() + " times");
        } finally {
            made.forEach(NeoForge.EVENT_BUS::unregister);
        }
        helper.succeed();
    }

    /** The third bounce within 10 s lets that player, and no other, through once or for 3 s; then the count starts again. */
    static void letsThrough(GameTestHelper helper) {
        FlameWall wall = wall(helper, 0, 0);
        Walker p = new Walker(helper, wall, "TestFlameFree"), other = new Walker(helper, wall, "TestFlameOther");
        p.bounceThrice(helper);
        other.to(0, 2);
        helper.assertTrue(other.to(0, 0.2) == 2.0F, "another player's bounces should not count");
        for (double before = 2; before > -2; before -= 0.25) helper.assertTrue(p.to(0, before) == 0 && Math.abs(p.before() - before) < 0.1, "stopped on free passage at " + before);
        helper.assertTrue(p.to(0, -0.4) == 2.0F && p.before() < -1.5, "through once, the flames should burn again");
        p.to(0, -2);
        helper.assertTrue(p.to(0, -0.4) == 2.0F, "the count should have started again");

        Walker late = new Walker(helper, wall, "TestFlameLate");
        late.bounceThrice(helper);
        helper.assertTrue(late.to(0, 0.2) == 0 && late.to(0, 2) == 0 && late.to(0, 0.2) == 0 && late.to(0, 2) == 0, "in and out again on the same side is still free");
        late.now += FlameBarrier.FREE;
        late.to(0, 2);
        helper.assertTrue(late.to(0, 0.2) == 2.0F, "free for longer than 3 s");
        late.to(0, 2);
        helper.assertTrue(late.to(0, 0.2) == 2.0F, "time running out should start the count again");

        Walker slow = new Walker(helper, wall, "TestFlameSlow");
        for (int i = 0; i < 6; i++) {
            slow.to(0, 2);
            helper.assertTrue(slow.to(0, 0.2) == 2.0F, "bounces more than 10 s apart should never add up");
            slow.now += FlameBarrier.WITHIN / 2 + 1;
        }
        helper.succeed();
    }

    /** Still in it when the time runs out, or in it when it flares up: out to the nearer side with room, unhurt, never into a block. */
    static void sendsOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FlameWall wall = wall(helper, 0, 0);
        Walker p = new Walker(helper, wall, "TestFlameOut");
        p.bounceThrice(helper);
        p.to(0, 0.1);
        p.now += FlameBarrier.FREE;
        helper.assertTrue(p.to(0, 0.1) == 0 && p.before() > 0.4, "time ran out in front: now at " + p.before());
        for (double before : new double[]{0.2, -0.6}) {
            Walker q = new Walker(helper, wall, "TestFlameFlares");
            helper.assertTrue(q.to(0, before) == 0 && (before > 0 ? q.before() > 0.4 : q.before() < -0.8), "from " + before + " to " + q.before());
        }
        // a wall of stone right before the flames: out behind them, and with one there too, nothing happens at all
        for (int x = 4; x <= 10; x++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(x, y, 8), Blocks.STONE);
        Walker q = new Walker(helper, wall, "TestFlameStone");
        helper.assertTrue(q.to(0, 0.1) == 0 && q.before() < -0.8 && level.noCollision(q), "stone before it: now at " + q.before());
        for (int x = 4; x <= 10; x++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
        Walker shut = new Walker(helper, wall, "TestFlameShutIn");
        for (int i = 0; i < 40; i++) helper.assertTrue(shut.to(0, 0) == 0 && Math.abs(shut.before()) < 0.01, "shut in: at " + shut.before() + ", health " + shut.getHealth());
        helper.succeed();
    }

    /** A beam ends at burning flames, straight ahead and to a device beside its line, and goes on once they are out. */
    static void stopsBeams(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = new BlockPos(1, 2, 3), abs = helper.absolutePos(source);
        FlameWall wall = new FlameWall(abs.getX() + 5.5, abs.getY(), abs.getZ() + 0.5, 90, 8, 3.5F, 0, 0);
        for (BlockPos orb : new BlockPos[]{new BlockPos(10, 2, 3), new BlockPos(10, 2, 5)}) {
            helper.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get());
            FlameBarrier.TEST.add(wall);
            try {
                List<BeamSegment> legs = RadiantBeamNetwork.traceAndCharge(level, abs, Direction.EAST, 0);
                helper.assertTrue(legs.size() == 1 && legs.get(0).end() == End.AIR && Math.abs(legs.get(0).tip().x - wall.x()) < 0.6, "should end at the flames: " + legs);
            } finally {
                FlameBarrier.TEST.remove(wall);
            }
            List<BeamSegment> legs = RadiantBeamNetwork.traceAndCharge(level, abs, Direction.EAST, 0);
            helper.assertTrue(legs.size() == 1 && legs.get(0).end() == End.LINK, "no flames, no stop: " + legs);
            RadiantBeamNetwork.clearSource(level, abs);
            helper.setBlock(orb.above(), Blocks.AIR);
            helper.setBlock(orb, Blocks.AIR);
        }
        helper.succeed();
    }

    /** Only in the area that is disrupted, a second after it starts, and only at buildings that stand on the map. */
    static void burnsInItsArea(GameTestHelper helper) {
        Set<String> both = Set.of("tower_c", "ww_courtyard");
        Identifier sky = RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY.identifier(), water = RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier();
        helper.assertTrue(FlameBarrier.burning(sky, 100, both).size() == 5 && FlameBarrier.burning(water, 100, both).size() == 8, "5 in tower C and 8 in the courtyard");
        helper.assertTrue(FlameBarrier.burning(sky, 100, Set.of("ww_courtyard")).isEmpty(), "tower C's burn without tower C");
        helper.assertTrue(FlameBarrier.burning(sky, FlameBarrier.RISES - 1, both).isEmpty(), "they stop people before they burn");
        helper.assertTrue(FlameBarrier.burning(ProgressionSavedData.NO_ZONE, 100, both).isEmpty(), "they burn without a disruption");
        for (Identifier zone : PrismaDisruptionManager.ELIGIBLE_ZONES) for (FlameWall w : FlameWalls.of(zone, both))
            helper.assertTrue(w.height() >= 3 && w.height() <= 25 && w.y() == Math.rint(w.y()), "not on its floor, or not as high as in SR2: " + w);
        helper.succeed();
    }
}
