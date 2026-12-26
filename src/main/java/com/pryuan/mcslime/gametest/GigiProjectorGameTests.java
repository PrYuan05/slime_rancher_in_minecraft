package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.GigiProjectorBlock;
import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/** Gigi's projector: who makes it shine, the one picture over it, and all that picture does not do (2026-12-27). */
final class GigiProjectorGameTests {
    private GigiProjectorGameTests() {}

    private static GigiProjectorBlockEntity lamp(ServerLevel level, BlockPos p, Direction front) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 3, 1))) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(p, McSlimeBlocks.GIGI_PROJECTOR.get().defaultBlockState().setValue(GigiProjectorBlock.FACING, front), Block.UPDATE_ALL);
        return (GigiProjectorBlockEntity) level.getBlockEntity(p);
    }

    private static List<GigiEntity> pictures(ServerLevel level, BlockPos p) {
        return level.getEntitiesOfClass(GigiEntity.class, new AABB(p).inflate(2));
    }

    /** Lets her live so many ticks, here: a test keeps only the chunk it begins in loaded, and in the next one blocks work but nobody moves. */
    private static void pass(GigiEntity gigi, int ticks) {
        for (int i = 0; i < ticks && !gigi.isRemoved(); i++) {
            gigi.tickCount++;
            gigi.tick();
        }
    }

    private static boolean lit(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getValue(GigiProjectorBlock.LIT);
    }

    /** Someone near makes it shine, one picture stands on its lens, and she goes out when they leave, when the lens is covered and with the lamp. */
    static void shines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos p = helper.absolutePos(new BlockPos(2, 232, 2));
        GigiProjectorBlockEntity lamp = lamp(level, p, Direction.EAST);
        Vec3 lens = GigiProjectorBlock.lens(p, Direction.EAST);
        Player guest = helper.makeMockPlayer(GameType.SURVIVAL), ghost = helper.makeMockPlayer(GameType.SPECTATOR);
        ghost.setPos(lens);
        guest.setPos(lens.add(GigiProjectorBlockEntity.NEAR + 0.5, 0, 0));
        helper.assertFalse(lamp.watched(List.of(ghost, guest)), "a ghost, or somebody this far away, must not light it");
        guest.setPos(lens.add(GigiProjectorBlockEntity.NEAR - 0.5, 0, 0));
        helper.assertTrue(lamp.watched(List.of(ghost, guest)), "somebody near should light it");
        helper.assertTrue(!lit(level, p) && pictures(level, p).isEmpty(), "nobody is there yet, but it shines");

        lamp.shine(level, true);
        lamp.shine(level, true);
        List<GigiEntity> shown = pictures(level, p);
        helper.assertTrue(lit(level, p) && level.getBlockState(p).getLightEmission() == GigiProjectorBlock.LIGHT, "it should shine now: " + level.getBlockState(p));
        helper.assertTrue(shown.size() == 1 && lamp.shown() == shown.getFirst() && shown.getFirst().position().distanceTo(lens) < 1e-6, "one picture should stand on the lens, but there are " + shown);
        guest.setPos(lens.add(GigiProjectorBlockEntity.NEAR + 0.5, 0, 0));
        helper.assertTrue(lamp.watched(List.of(guest)), "one step back should not put it out");
        guest.setPos(lens.add(GigiProjectorBlockEntity.FAR + 0.5, 0, 0));
        helper.assertFalse(lamp.watched(List.of(guest)), "somebody this far away should not keep it lit");

        helper.runAfterDelay(14, () -> {   // the level itself has no player here: the lamp's own look puts it out, and she fades
            helper.assertTrue(!lit(level, p) && lamp.shown() == null, "with nobody near it should go out: " + level.getBlockState(p));
            pass(shown.getFirst(), GigiEntity.FADE);
            helper.assertTrue(pictures(level, p).isEmpty(), "she should have faded, but there are " + pictures(level, p));
            level.setBlock(p.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            lamp.shine(level, true);
            helper.assertTrue(!lit(level, p) && pictures(level, p).isEmpty(), "she must not stand in a block");
            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            lamp.shine(level, true);
            helper.assertTrue(pictures(level, p).size() == 1, "she should be back once the lens is free");
            GigiEntity back = lamp.shown();
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            pass(back, 5 + GigiEntity.FADE);
            helper.assertTrue(pictures(level, p).isEmpty(), "she should be gone with her lamp");
            helper.succeed();
        });
    }

    /** She is only a picture: no plorts, no blueprint and no battle even in the core's hall, never in a save, in nobody's way and not to be moved. */
    static void onlyShows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos p = helper.absolutePos(new BlockPos(2, 250, 2));
        GigiProjectorBlockEntity lamp = lamp(level, p, Direction.NORTH);
        lamp.shine(level, true);
        GigiEntity picture = lamp.shown(), other = McSlimeEntities.GIGI.get().create(level, EntitySpawnReason.COMMAND);
        FakePlayer sp = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "TestProjector"));
        ItemStack plorts = new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 4);
        ProgressionSavedData data = new ProgressionSavedData();
        var hall = new CoreFightArenas.Arena(p.below(2), Rotation.NONE, false);
        CoreFightArenas.get(level).add(hall);
        try {
            for (int twice = 0; twice < 2; twice++) picture.interactWithPlayer(level, sp, plorts, data);
            helper.assertFalse(data.isFlagUnlocked(GigiEntity.FLAG_MET), "a talk with a picture is not the meeting in the core");
            data.unlockFlag(GigiEntity.FLAG_MET);
            for (int twice = 0; twice < 2; twice++) picture.interactWithPlayer(level, sp, plorts, data);
        } finally {
            CoreFightArenas.get(level).remove(hall);
        }
        helper.assertTrue(plorts.getCount() == 4 && !data.isFlagUnlocked(GigiEntity.FLAG_NULLIFIER_UNLOCKED) && !data.isPurificationActive(),
                "a picture must take no plorts, give no blueprint and start no battle; plorts left " + plorts.getCount());

        helper.assertFalse(picture.save(TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess())), "a picture must not be saved");
        helper.assertTrue(other.save(TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess())), "a Gigi without a lamp is saved as before");
        helper.assertTrue(level.isUnobstructed(null, Shapes.block().move(p.above())), "a block can be put where the picture is");
        Vec3 at = picture.position();
        picture.setPos(at.add(1, 0, 1));
        picture.tick();
        helper.assertTrue(picture.position().distanceTo(at) < 1e-6, "she stays over her lamp, but stands at " + picture.position().subtract(at));
        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        pass(picture, 5 + GigiEntity.FADE);
        helper.assertTrue(pictures(level, p).isEmpty(), "she should be gone with her lamp");
        helper.succeed();
    }
}
