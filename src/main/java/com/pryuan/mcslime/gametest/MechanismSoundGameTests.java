package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthAmbientSound;
import com.pryuan.mcslime.block.LabyrinthSoundBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWheelDoorBlock;
import com.pryuan.mcslime.block.LabyrinthWheelDoorBlockEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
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
    private static List<Vec3> listen(GameTestHelper helper, SoundEvent sound, Vec3 at, double reach, List<Consumer<PlayLevelSoundEvent.AtPosition>> made) {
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

    /** Which running sound a block in the world makes: its tag's, the one a sound block is set to, or none. */
    static void ambientSources(GameTestHelper helper) {
        BlockPos p = new BlockPos(2, 2, 2);
        Map<Block, LabyrinthAmbientSound> tagged = Map.of(McSlimeBlocks.LABYRINTH_PIPE.get(), LabyrinthAmbientSound.PIPE,
                McSlimeBlocks.LABYRINTH_PIPE_LARGE.get(), LabyrinthAmbientSound.PIPE, McSlimeBlocks.LABYRINTH_PIPE_THIN.get(), LabyrinthAmbientSound.PIPE_THIN,
                McSlimeBlocks.LABYRINTH_PIPE_GRATE.get(), LabyrinthAmbientSound.PIPE_GRATE, McSlimeBlocks.LABYRINTH_CAPSULE_LAMP.get(), LabyrinthAmbientSound.LAMP_HUM);
        for (Map.Entry<Block, LabyrinthAmbientSound> e : tagged.entrySet()) {
            if (!heard(e.getKey().defaultBlockState()).equals(List.of(e.getValue()))) { helper.fail(e.getKey() + " makes " + heard(e.getKey().defaultBlockState())); return; }
        }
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
