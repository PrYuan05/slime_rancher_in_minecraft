package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.BellProgressBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBellLampBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The lamps on the way to the bell rooms and the lights on the core's wall of pipes, which show whose bell has been rung (2026-12-25). */
final class BellLampGameTests {
    private BellLampGameTests() {}

    private static void clear(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(5, 7, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static BlockState lamp(BellColor color) {
        return McSlimeBlocks.LABYRINTH_BELL_LAMP.get().defaultBlockState().setValue(BellProgressBlock.COLOR, color);
    }

    private static BlockState light(BellColor color) {
        return McSlimeBlocks.LABYRINTH_PIPE_LIGHT.get().defaultBlockState().setValue(BellProgressBlock.COLOR, color);
    }

    private static boolean lit(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof BellProgressBlock && s.getValue(BellProgressBlock.ACTIVE);
    }

    /** Dark until its bell is rung; used by hand it stays dark and counts nothing; lit by the great bell, or by the small one where that still hangs. */
    static void litByItsBell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BellColor[] colors = {BellColor.VIOLET, BellColor.RED};
        BlockPos[] at = {helper.absolutePos(new BlockPos(0, 180, 0)), helper.absolutePos(new BlockPos(0, 190, 0))};
        for (int i = 0; i < 2; i++) {
            clear(level, at[i]);
            level.setBlock(at[i].offset(3, 0, 0), lamp(colors[i]), 3);
            level.setBlock(at[i].offset(3, 0, 3), light(colors[i]), 3);
        }
        String[] wrong = {null};
        helper.runAfterDelay(4, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            for (int i = 0; i < 2; i++) {
                String flag = PurificationBattleManager.harmonizerFlag(colors[i].getSerializedName());
                BlockPos lamp = at[i].offset(3, 0, 0), light = at[i].offset(3, 0, 3);
                boolean before = LinkNodeManager.isUnlocked(level, flag);   // another test may have rung this colour, which counts for the whole world
                if (lit(level, lamp) != before || lit(level, light) != before) wrong[0] = colors[i] + " should be " + (before ? "lit" : "dark") + " before its bell is rung";
                for (BlockPos p : List.of(lamp, lamp.above(), light)) level.getBlockState(p).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(p), Direction.NORTH, p, false));
                if (LinkNodeManager.isUnlocked(level, flag) != before || lit(level, lamp) != before) wrong[0] = colors[i] + ": using a lamp must not ring anything";
                if (i == 0) {
                    LabyrinthBigBellBlock.cells(at[i], colors[i], Direction.NORTH).forEach((p, s) -> level.setBlock(p, s, 3));
                    LabyrinthBigBellBlock.ring(level, at[i], new Vec3(1, 0, 0), null);
                } else {
                    HarmonizerBlock small = McSlimeBlocks.HARMONIZER_RED.get();
                    level.setBlock(at[i], small.defaultBlockState(), 3);
                    small.ring(level, at[i], level.getBlockState(at[i]), null);
                }
            }
        });
        helper.runAfterDelay(8, () -> {
            for (int i = 0; i < 2; i++) {
                if (!lit(level, at[i].offset(3, 0, 0)) || !lit(level, at[i].offset(3, 0, 3))) wrong[0] = colors[i] + " should be lit once its bell has been rung";
                clear(level, at[i]);
            }
            if (wrong[0] != null) helper.fail(wrong[0]); else helper.succeed();
        });
    }

    /** Read from an older world's file: each shows what that world's progress says, whatever it was saved as. */
    static void ofAnOldWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 200, 0));
        ProgressionSavedData data = ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"unlocked_flags\":[\"harmonizer:blue\"]}")).getOrThrow();
        clear(level, c);
        for (BellColor color : BellColor.values()) for (boolean saved : new boolean[]{false, true}) for (BlockState s : List.of(lamp(color), light(color))) {
            level.setBlock(c, s.setValue(BellProgressBlock.ACTIVE, saved), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
            BellProgressBlock.look(level, c, data);
            boolean now = lit(level, c);
            if (now != (color == BellColor.BLUE) || now != (level.getBlockState(c).getLightEmission() > 0)) {
                clear(level, c);
                helper.fail(s + " saved as " + (saved ? "lit" : "dark") + " is now " + (now ? "lit" : "dark"));
                return;
            }
        }
        clear(level, c);
        helper.succeed();
    }

    /** The five of the creative tab lay the five colours, facing who lays them; a lamp has its upper half, or is not laid. */
    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 210, 0));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setYRot(Direction.EAST.toYRot());
        for (BellColor color : BellColor.values()) for (BellProgressBlock block : List.of(McSlimeBlocks.LABYRINTH_BELL_LAMP.get(), McSlimeBlocks.LABYRINTH_PIPE_LIGHT.get())) {
            boolean tall = block instanceof LabyrinthBellLampBlock;
            clear(level, c);
            level.setBlock(c.below(), Blocks.STONE.defaultBlockState(), 3);
            use(level, player, block.stack(color), c.below());
            BlockState s = level.getBlockState(c);
            if (!s.is(block) || s.getValue(BellProgressBlock.COLOR) != color) { helper.fail(color + " was laid as " + s); return; }
            if (tall && (s.getValue(LabyrinthBellLampBlock.FACING) != Direction.WEST || !level.getBlockState(c.above()).is(McSlimeBlocks.PRISMA_UPPER.get()))) { helper.fail("a lamp looks at who lays it and is two high: " + s + ", " + level.getBlockState(c.above())); return; }
            if (!ItemStack.isSameItemSameComponents(s.getCloneItemStack(level, c, false), block.stack(color))) { helper.fail("picked up, " + s + " should give its own colour"); return; }
            level.removeBlock(c, false);
            if (tall && !level.getBlockState(c.above()).isAir()) { helper.fail("the upper half should go with the lamp"); return; }
            level.setBlock(c.above(), Blocks.STONE.defaultBlockState(), 3);
            use(level, player, block.stack(color), c.below());
            if (level.getBlockState(c).is(block) == tall) { helper.fail(block + " under a stone: " + level.getBlockState(c)); return; }
        }
        clear(level, c);
        helper.succeed();
    }

    private static void use(ServerLevel level, Player player, ItemStack stack, BlockPos on) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false)));
    }
}
