package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthJarBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** The labyrinth's jars: what breaks them, what falls out, and that the map's own come back. */
final class LabyrinthJarGameTests {
    private LabyrinthJarGameTests() {}

    static void breaksAndComesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState jar = McSlimeBlocks.LABYRINTH_JAR.get().defaultBlockState();
        // by a shot: one that somebody put down is gone
        BlockPos placed = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(placed.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(placed, jar);
        AABB from = new AABB(placed).inflate(-0.4).move(-2, 0, 0);
        LabyrinthJarBlock.struck(level, from, from.move(1, 0, 0), null);
        helper.assertTrue(level.getBlockState(placed) == jar, "a shot that ends before the jar leaves it whole");
        LabyrinthJarBlock.struck(level, from, from.move(2, 0, 0), null);
        helper.assertTrue(level.getBlockState(placed).isAir(), "a jar that was put down is gone once it is shot");
        helper.assertTrue(spilled(level, placed) >= 2, "two or three things fall out of it");
        // by hand: one of the map's leaves a cell one walks through, which fills again
        BlockPos wild = helper.absolutePos(new BlockPos(5, 2, 5));
        level.setBlockAndUpdate(wild.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wild, jar.setValue(LabyrinthJarBlock.WILD, true));
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "JarBreaker"));
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(wild.getX() + 2.5, wild.getY(), wild.getZ() + 0.5);
        player.gameMode.destroyBlock(wild);
        BlockState left = level.getBlockState(wild);
        helper.assertTrue(left.is(McSlimeBlocks.LABYRINTH_JAR.get()) && left.getValue(LabyrinthJarBlock.BROKEN), "one of the map's leaves its place behind, not " + left);
        helper.assertTrue(left.getCollisionShape(level, wild).isEmpty() && left.getShape(level, wild).isEmpty(), "nobody bumps into it");
        helper.assertTrue(spilled(level, wild) >= 2, "what was in it falls out");
        helper.assertTrue(!LabyrinthJarBlock.smash(level, wild, null), "it breaks once");
        var cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(5, 2, 5));
        for (int i = 0; i < 400; i++) left.randomTick(level, wild, level.getRandom());
        helper.assertTrue(level.getBlockState(wild) == left, "it does not come back where somebody stands");
        cow.discard();
        for (int i = 0; i < 400 && level.getBlockState(wild) == left; i++) left.randomTick(level, wild, level.getRandom());
        helper.assertTrue(level.getBlockState(wild) == jar.setValue(LabyrinthJarBlock.WILD, true), "it comes back");
        helper.succeed();
    }

    private static int spilled(ServerLevel level, BlockPos at) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5));
        int n = items.stream().mapToInt(i -> i.getItem().getCount()).sum();
        items.forEach(ItemEntity::discard);
        return n;
    }
}
