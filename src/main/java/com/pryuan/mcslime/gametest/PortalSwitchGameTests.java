package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock.Lift;
import com.pryuan.mcslime.block.PortalSwitchBlockEntity;
import com.pryuan.mcslime.block.PortalSwitchFlow;
import com.pryuan.mcslime.block.StoryPortalBlockEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The portal switches that hide under their lids, come up and, in the Labyrinth, go down again once pressed (2026-12-25). */
final class PortalSwitchGameTests {
    private PortalSwitchGameTests() {}

    private static final int RISES = PortalSwitchBlockEntity.LIDS + PortalSwitchBlockEntity.RISE, SINKS = PortalSwitchBlockEntity.SINK + PortalSwitchBlockEntity.LIDS;

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, 0, -3), c.offset(8, 5, 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -1, -3), c.offset(8, -1, 3))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Lift lift(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getValue(PortalSwitchBlock.LIFT);
    }

    private static boolean pressed(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getValue(PortalSwitchBlock.ACTIVE);
    }

    private static boolean top(ServerLevel level, BlockPos p) {
        return level.getBlockState(p.above()).is(McSlimeBlocks.PORTAL_SWITCH_TOP.get());
    }

    /** A player's right click on the block, all the way through the events. */
    private static void click(GameTestHelper helper, BlockPos p) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(p), Direction.UP, p, false);
        var event = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, p, hit));
        if (!event.isCanceled()) helper.getLevel().getBlockState(p).useWithoutItem(helper.getLevel(), player, hit);
    }

    /** Hidden, it is in nobody's way and cannot be pressed; then it comes up, by a call, by redstone or by a progression flag, and takes who stands there with it. */
    static void rises(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 50, 0)), called = c.offset(-6, 0, 0), wired = c, flagged = c.offset(6, 0, 0);
        String flag = "link:gametest_switch_" + Long.toHexString(level.getRandom().nextLong());
        arena(level, c);
        BlockState hidden = McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState().setValue(PortalSwitchBlock.LIFT, Lift.DOWN);
        for (BlockPos p : List.of(called, wired)) level.setBlock(p, hidden, 3);
        level.setBlock(flagged, McSlimeBlocks.LABYRINTH_PORTAL_SWITCH.get().defaultBlockState().setValue(PortalSwitchBlock.LIFT, Lift.DOWN), 3);
        ((PortalSwitchBlockEntity) level.getBlockEntity(flagged)).setRiseOn(flag);
        for (BlockPos p : List.of(called, wired, flagged)) {
            if (top(level, p) || !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) { helper.fail("a hidden switch should be in nobody's way: " + level.getBlockState(p)); return; }
            click(helper, p);
            if (pressed(level, p) || lift(level, p) != Lift.DOWN) { helper.fail("a hidden switch was pressed: " + level.getBlockState(p)); return; }
        }
        Mob pig = EntityTypes.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setNoAi(true);
        pig.setPos(Vec3.atBottomCenterOf(called));
        level.addFreshEntity(pig);
        if (!PortalSwitchBlock.rise(level, called) || PortalSwitchBlock.rise(level, called)) { helper.fail("a hidden switch comes up once"); return; }
        level.setBlock(wired.offset(0, 0, 1), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        if (lift(level, wired) != Lift.RISING) { helper.fail("redstone should bring a hidden switch up: " + level.getBlockState(wired)); return; }
        ProgressionSavedData.get(level).unlockFlag(flag);
        String wakes = "switch:gametest_" + Long.toHexString(level.getRandom().nextLong());
        BlockPos portal = called.offset(0, 0, 3);
        level.setBlock(portal, McSlimeBlocks.STORY_PORTAL.get().defaultBlockState(), 3);
        ((StoryPortalBlockEntity) level.getBlockEntity(portal)).configure("portal:gametest_a", wakes, "portal:gametest_b", "minecraft:overworld", portal);
        helper.runAfterDelay(RISES / 2, () -> {
            if (lift(level, called) != Lift.RISING || top(level, called)) helper.fail("half way up: " + level.getBlockState(called));
            click(helper, called);
            if (pressed(level, called)) helper.fail("a switch was pressed on its way up");
            if (pig.getY() <= called.getY() + 0.2) helper.fail("who stands over it goes up with it, but the pig is " + (pig.getY() - called.getY()) + " up");
        });
        helper.runAfterDelay(RISES + 3, () -> {
            for (BlockPos p : List.of(called, wired)) if (lift(level, p) != Lift.UP || !top(level, p) || pressed(level, p)) helper.fail("it should stand now, with its top part: " + level.getBlockState(p));
            if (pig.getY() < called.getY() + 1.99) helper.fail("the pig should stand on it, but it is " + (pig.getY() - called.getY()) + " up");
            click(helper, called.above());                   // the button is in the upper half
            if (!pressed(level, called)) helper.fail("once up it can be pressed");
            if (!ProgressionSavedData.get(level).isFlagUnlocked(wakes)) helper.fail("a click on the button should wake its portal, not only light the switch");
        });
        helper.runAfterDelay(RISES + 44, () -> {
            if (lift(level, flagged) != Lift.UP || !top(level, flagged)) helper.fail("its progression flag should have brought it up: " + level.getBlockState(flagged));
            if (lift(level, called) != Lift.UP || !pressed(level, called)) helper.fail("the overworld's switch stays up and lit: " + level.getBlockState(called));
            pig.discard();
            arena(level, c);
            helper.succeed();
        });
    }

    /** The Labyrinth's goes down once pressed, drops who stands on it, and goes on where it was when it is read from disk half way. */
    static void sinks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 110, 0)), one = c.offset(-6, 0, 0), stored = c, read = c.offset(6, 0, 0);
        arena(level, c);
        BlockState ball = McSlimeBlocks.LABYRINTH_PORTAL_SWITCH.get().defaultBlockState();
        for (BlockPos p : List.of(one, stored)) level.setBlock(p, ball, 3);
        if (!top(level, one) || lift(level, one) != Lift.UP) { helper.fail("a switch stands from the first, as the old ones do: " + level.getBlockState(one)); return; }
        // somebody stands on it. Not part of the level, which may not let anything move in the next chunk; a mob without AI would not fall at all
        LivingEntity guest = EntityTypes.ARMOR_STAND.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        guest.setPos(Vec3.atBottomCenterOf(one.above(2)));
        for (int i = 0; i < 10; i++) guest.tick();
        if (guest.getY() < one.getY() + 1.99) { helper.fail("it carries who stands on it, but the guest is " + (guest.getY() - one.getY()) + " up"); return; }
        for (BlockPos p : List.of(one, stored)) PortalSwitchFlow.press(level, p);
        if (!pressed(level, one) || lift(level, one) != Lift.UP || !top(level, one)) { helper.fail("just pressed, it stands lit for a moment: " + level.getBlockState(one)); return; }
        int lit = PortalSwitchBlockEntity.LIT;
        helper.runAfterDelay(lit + 6, () -> {
            if (lift(level, one) != Lift.SINKING || top(level, one)) helper.fail("it should be on its way down: " + level.getBlockState(one));
            BlockEntity from = level.getBlockEntity(stored);
            BlockState state = level.getBlockState(stored);
            var tag = from.saveWithFullMetadata(level.registryAccess());
            level.setBlock(stored, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(read, state, 3);
            BlockEntity again = BlockEntity.loadStatic(read, state, tag, level.registryAccess());
            level.setBlockEntity(again);
            float was = ((PortalSwitchBlockEntity) from).ticks(0), is = ((PortalSwitchBlockEntity) again).ticks(0);
            if (is < 1 || is != level.getGameTime() - tag.getLongOr("Since", -1)) helper.fail("read from disk it should go on where it was, " + was + " ticks on its way, not " + is);
        });
        helper.runAfterDelay(lit + SINKS + 3, () -> {
            for (BlockPos p : List.of(one, read)) {
                if (lift(level, p) != Lift.DOWN || !pressed(level, p) || top(level, p)) helper.fail("it should be down with its lids shut: " + level.getBlockState(p));
                if (PortalSwitchBlock.rise(level, p)) helper.fail("a pressed switch does not come back");
                if (level.getBlockState(p).getLightEmission(level, p) != 0) helper.fail("nothing shines through shut lids");
            }
            for (int i = 0; i < 30; i++) guest.tick();
            if (guest.getY() > one.getY() + 0.1) helper.fail("who stood on it should have come down, but the guest is " + (guest.getY() - one.getY()) + " up");
            arena(level, c);
            helper.succeed();
        });
    }

    /** One sound of its own when it begins to come up and one when it begins to go down, each at its pace; pressing it has another, and the copper gate's is not heard. */
    static void heard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos up = helper.absolutePos(new BlockPos(2, 2, 5)), down = helper.absolutePos(new BlockPos(9, 2, 5));
        for (BlockPos p : List.of(up, down)) level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(up, McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState().setValue(PortalSwitchBlock.LIFT, Lift.DOWN), 3);
        level.setBlock(down, McSlimeBlocks.LABYRINTH_PORTAL_SWITCH.get().defaultBlockState(), 3);
        List<String> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> l = e -> {
            if (e.getLevel() != level || e.getSound() == null) return;
            String which = Map.of(McSlimeSounds.PORTAL_SWITCH_RISE.get(), "rise", McSlimeSounds.PORTAL_SWITCH_SINK.get(), "sink", McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), "gate").get(e.getSound().value());
            if (which == null) return;
            for (BlockPos p : List.of(up, down)) if (e.getPosition().distanceTo(Vec3.atCenterOf(p)) < 3) heard.add((p == up ? "up " : "down ") + which + " " + e.getOriginalPitch());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, l);
        PortalSwitchBlock.rise(level, up);
        PortalSwitchFlow.press(level, down);
        List<String> atOnce = List.copyOf(heard);
        helper.runAfterDelay(PortalSwitchBlockEntity.LIT + SINKS + 3, () -> {
            NeoForge.EVENT_BUS.unregister(l);
            Lift one = lift(level, up), other = lift(level, down);
            if (one != Lift.UP || other != Lift.DOWN) helper.fail("one should be up and one down: " + one + ", " + other);
            if (!atOnce.equals(List.of("up rise 1.0")) || !heard.equals(List.of("up rise 1.0", "down sink 1.0"))) helper.fail("heard " + atOnce + " at once and " + heard + " in all");
            helper.succeed();
        });
    }
}
