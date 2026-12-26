package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthStreamBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/** The Waterworks' sloping round tube (ww_lower_a): a player walks and runs down and up it, in the middle and on the benches along its curved sides, without sticking or falling out. */
final class WaterworksLiningGameTests {
    private WaterworksLiningGameTests() {}

    /** The building's lowest corner in its own coordinates (origin_mod_y100 in ww_lower_a_mechs.json). */
    private static final BlockPos ORIGIN = new BlockPos(-187, 66, 149);
    /** The tube alone, with the level floor at both ends: no water in there. */
    private static final BlockPos FROM = new BlockPos(-160, 66, 173), TO = new BlockPos(-120, 96, 189);
    private static final double HIGH = -158.5, LOW = -121.5, MIDDLE = 181.5;

    static void walkTheTube(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var template = level.getServer().getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/ww_lower_a"));
        if (template.isEmpty()) { helper.fail("no structure sr2_bld/ww_lower_a"); return; }
        BlockPos shift = helper.absolutePos(new BlockPos(0, 150, 0)).subtract(FROM);
        BlockPos a = FROM.offset(shift), b = TO.offset(shift), at = ORIGIN.offset(shift);
        for (int cx = a.getX() >> 4; cx <= b.getX() >> 4; cx++) for (int cz = a.getZ() >> 4; cz <= b.getZ() >> 4; cz++) level.getChunk(cx, cz);
        template.get().placeInWorld(level, at, at, new StructurePlaceSettings().setBoundingBox(BoundingBox.fromCorners(a, b)).setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        int lining = 0;
        for (BlockPos p : BlockPos.betweenClosed(a, b)) if (level.getBlockState(p).is(McSlimeBlocks.LABYRINTH_WATERWORKS_LINING.get())) lining++;
        String wrong = lining < 500 ? "only " + lining + " cells of round lining in the tube" : null;
        for (double speed : new double[]{0.1, 0.216, 0.28})
            for (double side : new double[]{0, -2.1, 2.1, -3.4, 3.4})
                for (int way = -1; way <= 1; way += 2)
                    if (wrong == null) wrong = walk(helper, Vec3.atLowerCornerOf(shift), speed, side, way);
        for (BlockPos p : BlockPos.betweenClosed(a, b)) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (wrong != null) helper.fail(wrong); else helper.succeed();
    }

    /** null if somebody who walks {@code side} blocks beside the middle comes from one end to the other, never lower than the floor. */
    private static String walk(GameTestHelper helper, Vec3 shift, double speed, double side, int way) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        double from = way > 0 ? HIGH : LOW, to = way > 0 ? LOW : HIGH;
        // on the benches the way begins and ends where they do
        if (Math.abs(side) > 2.5) {
            from = way > 0 ? -155.5 : -125.5;
            to = way > 0 ? -125.5 : -155.5;
        }
        String who = "speed " + speed + ", " + side + " beside the middle, " + (way > 0 ? "down" : "up");
        player.setPos(shift.add(from, floor(from) + (Math.abs(side) > 2.5 ? 1 : 0) + 0.6, MIDDLE + side));
        if (!level.noCollision(player)) return who + ": no room to begin at " + player.position().subtract(shift);
        for (int i = 0; i < 4; i++) player.move(MoverType.SELF, new Vec3(0, -0.4, 0));
        int ticks = (int) Math.ceil(Math.abs(to - from) / speed);
        for (int i = 0; i < ticks; i++) {
            double before = player.getX();
            player.move(MoverType.SELF, new Vec3(way * speed, -0.6, 0));
            Vec3 is = player.position().subtract(shift);
            if (Math.abs(player.getX() - before) < speed * 0.9) return who + ": stuck at " + is;
            if (is.y < floor(is.x) - 0.51) return who + ": fell through at " + is;
            if (is.y > floor(is.x) + 2.1) return who + ": too high at " + is;
        }
        double end = player.getX() - shift.x;
        return Math.abs(end - to) < 0.5 ? null : who + ": ended at " + end + ", not " + to;
    }

    /** The falling sand and water: only the lowest cell is a foot, also after one more is put below; nothing collides. */
    static void streams(GameTestHelper helper) {
        for (LabyrinthStreamBlock stream : new LabyrinthStreamBlock[]{McSlimeBlocks.LABYRINTH_SAND_STREAM.get(), McSlimeBlocks.LABYRINTH_WATER_STREAM.get()}) {
            BlockPos top = new BlockPos(1, 3, 1);
            helper.setBlock(top, stream.defaultBlockState().setValue(LabyrinthStreamBlock.PART, LabyrinthStreamBlock.Part.LIP));
            for (int i = 1; i < 3; i++) helper.setBlock(top.below(i), stream.defaultBlockState().setValue(LabyrinthStreamBlock.PART, LabyrinthStreamBlock.Part.FOOT));
            LabyrinthStreamBlock.Part[] want = {LabyrinthStreamBlock.Part.LIP, LabyrinthStreamBlock.Part.FALL, LabyrinthStreamBlock.Part.FOOT};
            for (int i = 0; i < 3; i++) {
                var state = helper.getBlockState(top.below(i));
                if (!state.is(stream) || state.getValue(LabyrinthStreamBlock.PART) != want[i]) { helper.fail(stream + ", cell " + i + " from the top is " + state); return; }
                if (!state.getCollisionShape(helper.getLevel(), helper.absolutePos(top.below(i))).isEmpty()) { helper.fail(stream + " collides"); return; }
            }
            for (int i = 0; i < 3; i++) helper.setBlock(top.below(i), Blocks.AIR);
        }
        helper.succeed();
    }

    /** The floor in the middle there, half a block a step: 84 above, 69 below. */
    private static double floor(double x) {
        return Math.max(69, Math.min(84, 84 - (x + 156) / 2));
    }
}
