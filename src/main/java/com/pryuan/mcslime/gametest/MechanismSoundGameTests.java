package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthAmbientSound;
import com.pryuan.mcslime.block.LabyrinthSoundBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWheelDoorBlock;
import com.pryuan.mcslime.block.LabyrinthWheelDoorBlockEntity;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.block.UnstableWallBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The Grey Labyrinth's doors are heard once a move, from their middle, however many blocks they are made of. */
final class MechanismSoundGameTests {
    private MechanismSoundGameTests() {}

    /** Where {@code sound} was played within {@code reach} of {@code at}, from now on. */
    static List<Vec3> listen(GameTestHelper helper, SoundEvent sound, Vec3 at, double reach, List<Consumer<PlayLevelSoundEvent.AtPosition>> made) {
        List<Vec3> out = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> l = e -> {
            if (e.getLevel() == helper.getLevel() && e.getSound() != null && e.getSound().value() == sound && e.getPosition().distanceTo(at) < reach) out.add(e.getPosition());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, l);
        made.add(l);
        return out;
    }

    /** A 5 x 5 door two blocks deep opens with one sound, from its middle; one found already open makes none. */
    static void wheelDoor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ProgressionSavedData flags = ProgressionSavedData.get(level);
        String gate = "mcslime:test_wheel_door_sound_" + level.getGameTime(), open = gate + "_open";
        flags.unlockFlag(open);
        door(helper, new BlockPos(1, 2, 2), gate);
        door(helper, new BlockPos(9, 2, 2), open);
        Vec3 middle = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 2))).add(0, 0, 0.5);
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = listen(helper, McSlimeSounds.LABYRINTH_WHEEL_DOOR_OPEN.get(), middle, 16, made);
        helper.runAfterDelay(25, () -> {
            boolean early = !heard.isEmpty();
            boolean gone = helper.getBlockState(new BlockPos(9, 2, 2)).isAir();
            flags.unlockFlag(gate);
            helper.runAfterDelay(25, () -> {
                made.forEach(NeoForge.EVENT_BUS::unregister);
                if (early) helper.fail("the door that was already open was heard");
                else if (!gone || !helper.getBlockState(new BlockPos(1, 2, 2)).isAir()) helper.fail("a door is still shut");
                else if (heard.size() != 1) helper.fail("the door was heard " + heard.size() + " times");
                else if (heard.getFirst().distanceTo(middle) > 0.01) helper.fail("heard from " + heard.getFirst() + ", not " + middle);
                else helper.succeed();
            });
        });
    }

    private static void door(GameTestHelper helper, BlockPos corner, String gate) {
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(4, 4, 1))) {
            BlockPos at = helper.absolutePos(p);
            helper.getLevel().setBlock(at, McSlimeBlocks.LABYRINTH_WHEEL_DOOR.get().defaultBlockState()
                    .setValue(LabyrinthWheelDoorBlock.GLASS, (p.getX() + p.getY()) % 2 == 0), Block.UPDATE_ALL);
            ((LabyrinthWheelDoorBlockEntity) helper.getLevel().getBlockEntity(at)).setGateId(gate);
        }
    }

    /** A water gate that is about to move is heard once, from the middle of its face, and not again while it moves. */
    static void waterGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = null;
        long wait = Long.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(6, 2, 1), new BlockPos(9, 4, 15))) {
            BlockPos at = helper.absolutePos(p);
            for (long t = 5; t < wait; t++) if (LabyrinthWaterGateBlock.startsMoving(at, level.getGameTime() + t)) { wait = t; anchor = at; break; }
        }
        if (anchor == null || wait > 60) { helper.fail("no spot whose gate moves soon (" + wait + ")"); return; }
        level.setBlock(anchor, McSlimeBlocks.LABYRINTH_WATER_GATE.get().defaultBlockState(), Block.UPDATE_ALL);
        Vec3 middle = Vec3.atCenterOf(anchor.above(LabyrinthWaterGateBlock.MIDDLE));
        BlockPos gate = anchor;
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = listen(helper, McSlimeSounds.LABYRINTH_WATER_GATE_MOVE.get(), middle, 12, made);
        helper.runAfterDelay(wait + 30, () -> {
            made.forEach(NeoForge.EVENT_BUS::unregister);
            level.setBlock(gate, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (heard.size() != 1) helper.fail("the gate was heard " + heard.size() + " times");
            else if (heard.getFirst().distanceTo(middle) > 0.01) helper.fail("heard from " + heard.getFirst() + ", not " + middle);
            else helper.succeed();
        });
    }

    /** An unstable wall is heard once when a Nullifier opens it and once when it comes back, however many blocks it has. */
    static void unstableWall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(3, 2, 5), new BlockPos(7, 6, 5))) helper.setBlock(p, McSlimeBlocks.UNSTABLE_WALL.get());
        BlockPos nullifier = new BlockPos(5, 2, 3);
        Vec3 middle = Vec3.atCenterOf(helper.absolutePos(new BlockPos(5, 4, 5)));
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> open = listen(helper, McSlimeSounds.UNSTABLE_WALL_OPEN.get(), middle, 8, made), close = listen(helper, McSlimeSounds.UNSTABLE_WALL_CLOSE.get(), middle, 8, made);
        try {
            helper.setBlock(nullifier, McSlimeBlocks.NULLIFIER.get());
            UnstableWallBlock.refreshAround(level, helper.absolutePos(nullifier));
            helper.assertTrue(open.size() == 1 && close.isEmpty() && open.getFirst().distanceTo(middle) < 0.01, "opening: heard " + open + " and " + close);
            helper.setBlock(nullifier, Blocks.AIR);
            UnstableWallBlock.refreshAround(level, helper.absolutePos(nullifier));
            helper.assertTrue(open.size() == 1 && close.size() == 1, "coming back: heard " + open + " and " + close);
        } finally {
            made.forEach(NeoForge.EVENT_BUS::unregister);
        }
        helper.succeed();
    }

    /** A beam is heard when it takes hold of a device and when it loses it, not while it stays; an orb only once it is charged. */
    static void radiantBeam(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(1, 2, 8)), projector = new BlockPos(7, 2, 8), between = new BlockPos(4, 2, 8);
        Runnable pulse = () -> RadiantBeamNetwork.traceAndCharge(level, source, Direction.EAST, 5);
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> on = listen(helper, McSlimeSounds.ENERGY_LINK_CONNECT.get(), Vec3.atCenterOf(source), 12, made), off = listen(helper, McSlimeSounds.ENERGY_LINK_DISCONNECT.get(), Vec3.atCenterOf(source), 12, made);
        try {
            helper.setBlock(new BlockPos(12, 2, 8), Blocks.STONE);
            pulse.run();
            helper.setBlock(projector, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, Direction.SOUTH));
            for (int i = 0; i < 3; i++) pulse.run();
            helper.assertTrue(on.size() == 1 && off.isEmpty(), "taking hold: heard " + on + " and " + off);
            // a wall as high as what the beam might turn to
            for (int y = 1; y <= 4; y++) for (int z = 6; z <= 10; z++) helper.setBlock(between.atY(y).offset(0, 0, z - 8), Blocks.STONE);
            for (int i = 0; i < 3; i++) pulse.run();
            helper.assertTrue(on.size() == 1 && off.size() == 1, "losing it: heard " + on + " and " + off);
            BlockPos orb = new BlockPos(3, 2, 8);
            helper.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get());
            ((LightOrbBlockEntity) level.getBlockEntity(helper.absolutePos(orb))).setGateId("gate:gametest_beam_sound_" + helper.absolutePos(BlockPos.ZERO).asLong());
            for (int i = 0; i < 3; i++) pulse.run();
            helper.assertTrue(on.size() == 1, "an orb that is not charged yet was heard");
            for (int i = 0; i < 3; i++) pulse.run();
            helper.assertTrue(on.size() == 2 && off.size() == 1, "an orb charged: heard " + on + " and " + off);
        } finally {
            made.forEach(NeoForge.EVENT_BUS::unregister);
            RadiantBeamNetwork.clearSource(level, source);
        }
        helper.succeed();
    }

    /** Which running sound a block in the world makes: its tag's, the one a sound block is set to, or none. */
    static void ambientSources(GameTestHelper helper) {
        BlockPos p = new BlockPos(2, 2, 2);
        Map<Block, LabyrinthAmbientSound> tagged = Map.of(McSlimeBlocks.LABYRINTH_PIPE.get(), LabyrinthAmbientSound.PIPE,
                McSlimeBlocks.UNSTABLE_WALL.get(), LabyrinthAmbientSound.UNSTABLE_WALL, McSlimeBlocks.LIGHT_SOURCE.get(), LabyrinthAmbientSound.LIGHT_BEAM,
                McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get(), LabyrinthAmbientSound.STABILIZING_GATE, McSlimeBlocks.STABILIZING_GATE.get(), LabyrinthAmbientSound.STABILIZING_GATE,
                McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL.get(), LabyrinthAmbientSound.STABILIZING_GATE,
                McSlimeBlocks.LABYRINTH_PIPE_LARGE.get(), LabyrinthAmbientSound.PIPE, McSlimeBlocks.LABYRINTH_PIPE_THIN.get(), LabyrinthAmbientSound.PIPE_THIN,
                McSlimeBlocks.LABYRINTH_PIPE_GRATE.get(), LabyrinthAmbientSound.PIPE_GRATE, McSlimeBlocks.LABYRINTH_CAPSULE_LAMP.get(), LabyrinthAmbientSound.LAMP_HUM);
        for (Map.Entry<Block, LabyrinthAmbientSound> e : tagged.entrySet()) {
            if (!heard(e.getKey().defaultBlockState()).equals(List.of(e.getValue()))) { helper.fail(e.getKey() + " makes " + heard(e.getKey().defaultBlockState())); return; }
        }
        if (!heard(McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState().setValue(UnstableWallBlock.OPEN, true)).isEmpty()) { helper.fail("an unstable wall that is open makes a sound"); return; }
        if (!heard(Blocks.WATER.defaultBlockState()).isEmpty()) { helper.fail("plain water makes a sound"); return; }
        for (LabyrinthAmbientSound s : LabyrinthAmbientSound.values()) {
            helper.setBlock(p, McSlimeBlocks.LABYRINTH_SOUND.get().defaultBlockState().setValue(LabyrinthSoundBlock.SOUND, s).setValue(LabyrinthSoundBlock.WATERLOGGED, true));
            BlockState there = helper.getBlockState(p);
            if (!heard(there).equals(List.of(s))) { helper.fail("a sound block set to " + s + " makes " + heard(there)); return; }
            if (!there.getFluidState().is(Fluids.WATER)) { helper.fail("the water round a sound block is gone"); return; }
            if (!there.getCollisionShape(helper.getLevel(), helper.absolutePos(p)).isEmpty()) { helper.fail("a sound block is in the way"); return; }
        }
        helper.setBlock(p, Blocks.AIR);
        helper.succeed();
    }

    private static List<LabyrinthAmbientSound> heard(BlockState state) {
        return Arrays.stream(LabyrinthAmbientSound.values()).filter(s -> s.from(state)).toList();
    }
}
