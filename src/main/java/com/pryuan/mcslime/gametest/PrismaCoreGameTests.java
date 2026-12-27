package com.pryuan.mcslime.gametest;

import com.mojang.authlib.GameProfile;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PrismaCoreBlock;
import com.pryuan.mcslime.block.PrismaCoreBlockEntity;
import com.pryuan.mcslime.block.PrismaCoreSkinBlock;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** The Prisma Core: it becomes the round, floating one once the labyrinth is purified, whole and with nobody inside, and stays so in a saved world (2026-12-27). */
final class PrismaCoreGameTests {
    private PrismaCoreGameTests() {}

    /** A core in the air over the test, with what its two structure files say of it. */
    private record Core(ServerLevel level, PrismaCoreBlockEntity heart, Map<BlockPos, BlockState> splashed, Map<BlockPos, BlockState> calm) {
        BlockState at(BlockPos p) { return level.getBlockState(p); }

        boolean isCalm() { return at(heart.getBlockPos()).getValue(PrismaCoreBlock.CALM); }

        /** Null when exactly this shape stands there, or what is wrong. */
        String differs(Map<BlockPos, BlockState> shape) {
            for (Map<BlockPos, BlockState> each : List.of(splashed, calm)) for (BlockPos p : each.keySet()) {
                BlockState should = shape.getOrDefault(p, Blocks.AIR.defaultBlockState());
                if (at(p) != should) return p + " is " + at(p) + ", not " + should;
            }
            return null;
        }
    }

    private static StructureTemplate file(ServerLevel level, String name) {
        return level.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).orElseThrow();
    }

    private static Map<BlockPos, BlockState> cells(ServerLevel level, String name, BlockPos corner, StructurePlaceSettings turned) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (Block kind : List.of(McSlimeBlocks.PRISMA_CORE.get(), McSlimeBlocks.PRISMA_CORE_SKIN.get(), Blocks.LIGHT))
            for (StructureTemplate.StructureBlockInfo cell : file(level, name).filterBlocks(corner, turned, kind)) out.put(cell.pos(), cell.state());
        return out;
    }

    /** Puts the splashed core up as a hall's file does, and lets {@code test} play with it; afterwards nothing is left of it, and the labyrinth is as it was. */
    private static void with(GameTestHelper helper, int height, Rotation turn, Consumer<Core> test) {
        ServerLevel level = helper.getLevel();
        ProgressionSavedData data = ProgressionSavedData.get(level);
        boolean was = data.isLabyrinthStabilized();
        StructurePlaceSettings turned = new StructurePlaceSettings().setRotation(turn);
        BlockPos in = file(level, "core_hall_core").filterBlocks(BlockPos.ZERO, turned, McSlimeBlocks.PRISMA_CORE.get()).getFirst().pos();
        // it reaches further to the hall's far end than to its way in: its middle stands over the test's
        BlockPos at = helper.absolutePos(new BlockPos(2, height, 2)).offset(new BlockPos(-5, 9, -1).rotate(turn)), corner = at.subtract(in);
        Map<BlockPos, BlockState> splashed = cells(level, "core_hall_core", corner, turned), calm = cells(level, "core_hall_core_after", corner, turned);
        try {
            data.setLabyrinthStabilized(false);
            for (Map<BlockPos, BlockState> each : List.of(splashed, calm)) for (BlockPos p : each.keySet()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertTrue(file(level, "core_hall_core").placeInWorld(level, corner, corner, turned, level.getRandom(), Block.UPDATE_CLIENTS), "the file is empty");
            test.accept(new Core(level, (PrismaCoreBlockEntity) level.getBlockEntity(at), splashed, calm));
        } finally {
            data.setLabyrinthStabilized(was);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (Map<BlockPos, BlockState> each : List.of(splashed, calm)) for (BlockPos p : each.keySet())
            helper.assertTrue(level.getBlockState(p).isAir(), "without its heart nothing should be left, but at " + p + " is " + level.getBlockState(p));
    }

    static void followsTheLabyrinth(GameTestHelper helper) {
        for (Rotation turn : List.of(Rotation.NONE, Rotation.CLOCKWISE_90)) with(helper, 232, turn, core -> {
            ProgressionSavedData data = ProgressionSavedData.get(core.level);
            core.heart.tend(core.level);
            helper.assertTrue(!core.isCalm() && core.differs(core.splashed) == null, "before the labyrinth is purified the splashed one should stay: " + core.differs(core.splashed));

            data.setLabyrinthStabilized(true);
            core.heart.tend(core.level);
            helper.assertTrue(core.isCalm() && core.differs(core.calm) == null, "then the round one should stand there whole, turned " + turn + ": " + core.differs(core.calm));
            helper.assertTrue(core.level.getBlockEntity(core.heart.getBlockPos()) == core.heart, "it should still be the same heart");
            // somebody makes a hole in it, and puts the hall's own lights over it: it closes again
            List<BlockPos> skin = core.calm.keySet().stream().filter(p -> core.calm.get(p).getBlock() instanceof PrismaCoreSkinBlock).sorted().toList();
            core.level.setBlock(skin.getFirst(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            core.level.setBlock(skin.getLast(), Blocks.LIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
            // but a block of somebody's own beside it stays
            BlockPos own = core.splashed.keySet().stream().filter(p -> !core.calm.containsKey(p)).min(Comparator.naturalOrder()).orElseThrow();
            core.level.setBlock(own, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            core.heart.tend(core.level);
            helper.assertTrue(core.at(own).is(Blocks.STONE), "it took away a block that is not its own");
            core.level.setBlock(own, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertTrue(core.differs(core.calm) == null, "the holes should be closed: " + core.differs(core.calm));

            data.setLabyrinthStabilized(false);
            core.heart.tend(core.level);
            helper.assertTrue(!core.isCalm() && core.differs(core.splashed) == null, "and back, should the labyrinth be as before: " + core.differs(core.splashed));
        });
        helper.succeed();
    }

    /** Whoever is where the skin comes to be is put beside it, and who stood on what is gone floats down. */
    static void letsEveryoneOut(GameTestHelper helper) {
        with(helper, 232, Rotation.NONE, core -> {
            ServerLevel level = core.level;
            BlockPos heart = core.heart.getBlockPos();
            // the first free place in the splashed one that lies in the round one, and the other way about: with a cell of the skin to come at the feet and at the head
            Mob inRound = zombie(helper, core, core.calm, core.splashed);
            FakePlayer onTop = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "core_climber")), far = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "core_guest"));
            BlockPos top = core.splashed.keySet().stream().filter(p -> core.splashed.get(p).getBlock() instanceof PrismaCoreSkinBlock).max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            for (FakePlayer p : List.of(onTop, far)) p.setGameMode(GameType.SURVIVAL);
            onTop.setPos(Vec3.atBottomCenterOf(top.above()));
            far.setPos(Vec3.atBottomCenterOf(heart.offset(0, 0, 30)));
            level.addNewPlayer(onTop);
            level.addNewPlayer(far);
            try {
                Vec3 before = inRound.position();
                ProgressionSavedData.get(level).setLabyrinthStabilized(true);
                core.heart.tend(level);
                isOut(helper, core, inRound, before);
                helper.assertTrue(onTop.hasEffect(MobEffects.SLOW_FALLING), "who stood on the splashed core should float down");
                helper.assertFalse(far.hasEffect(MobEffects.SLOW_FALLING), "nobody else should");

                Mob inSplashed = zombie(helper, core, core.splashed, core.calm);
                before = inSplashed.position();
                ProgressionSavedData.get(level).setLabyrinthStabilized(false);
                core.heart.tend(level);
                isOut(helper, core, inSplashed, before);
                // and who gets into it by other ways, a pearl or by coming back into the world
                inSplashed.setPos(Vec3.atBottomCenterOf(heart));
                core.heart.tend(level);
                isOut(helper, core, inSplashed, Vec3.atBottomCenterOf(heart));
            } finally {
                for (FakePlayer p : List.of(onTop, far)) level.removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        });
        helper.succeed();
    }

    private static Mob zombie(GameTestHelper helper, Core core, Map<BlockPos, BlockState> comes, Map<BlockPos, BlockState> is) {
        BlockPos at = comes.keySet().stream().filter(p -> skin(comes, p) && skin(comes, p.above()) && !is.containsKey(p) && !is.containsKey(p.above())).min(Comparator.naturalOrder()).orElseThrow();
        Mob mob = EntityTypes.ZOMBIE.create(core.level, EntitySpawnReason.COMMAND);
        mob.setBaby(false);
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(at));
        core.level.addFreshEntity(mob);
        helper.assertTrue(core.level.noBlockCollision(mob, mob.getBoundingBox()), "the place for this test is not free: " + at);
        return mob;
    }

    private static boolean skin(Map<BlockPos, BlockState> cells, BlockPos p) {
        return cells.containsKey(p) && cells.get(p).getBlock() instanceof PrismaCoreSkinBlock && cells.get(p).getValue(PrismaCoreSkinBlock.TOP) == 8;
    }

    private static void isOut(GameTestHelper helper, Core core, Mob mob, Vec3 before) {
        double way = mob.position().distanceTo(before);
        helper.assertTrue(core.level.noBlockCollision(mob, mob.getBoundingBox()), "it is still stuck, at " + mob.position());
        helper.assertTrue(way > 0.5 && way < 8 && mob.getY() >= core.heart.getBlockPos().getY() - 9, "it was put from " + before + " to " + mob.position());
    }

    /** A purified world that is saved and opened again: the chunk still holds the round one, and it asks nothing new of the labyrinth. */
    static void staysInTheSavedWorld(GameTestHelper helper) {
        with(helper, 232, Rotation.NONE, core -> {
            ServerLevel level = core.level;
            BlockPos heart = core.heart.getBlockPos();
            ProgressionSavedData data = ProgressionSavedData.get(level);
            data.setLabyrinthStabilized(true);
            core.heart.tend(level);
            CompoundTag saved = SerializableChunkData.copyOf(level, level.getChunkAt(heart)).write();
            ChunkAccess opened = SerializableChunkData.parse(level, PalettedContainerFactory.create(level.registryAccess()), saved)
                    .read(level, level.getPoiManager(), new RegionStorageInfo("test", level.dimension(), "chunk"), level.getChunkAt(heart).getPos());
            helper.assertTrue(opened.getBlockState(heart).is(McSlimeBlocks.PRISMA_CORE) && opened.getBlockState(heart).getValue(PrismaCoreBlock.CALM), "the opened chunk holds " + opened.getBlockState(heart));
            int cells = 0;
            for (BlockPos p : core.calm.keySet()) if (level.getChunkAt(p) == level.getChunkAt(heart)) {
                helper.assertTrue(opened.getBlockState(p) == core.calm.get(p), "the opened chunk holds " + opened.getBlockState(p) + " at " + p);
                cells++;
            }
            helper.assertTrue(cells > 50, "only " + cells + " cells of it lie in the heart's chunk");
            helper.assertTrue(saved.getListOrEmpty("block_entities").stream().anyMatch(b -> b instanceof CompoundTag t && t.getStringOr("id", "").equals("mcslime:prisma_core") && t.getIntOr("y", 0) == heart.getY()), "its heart is not in the saved chunk");
            ProgressionSavedData again = ProgressionSavedData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, ProgressionSavedData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow()).getOrThrow();
            helper.assertTrue(again.isLabyrinthStabilized(), "the saved world forgot that the labyrinth is purified");
        });
        helper.succeed();
    }
}
