package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.KeptPlaces;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Places that stay as they were built (2026-12-25): the long road from the switch room to the core. */
final class KeptPlacesGameTests {
    private KeptPlacesGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static BoundingBox box(BlockPos c) {
        return BoundingBox.fromCorners(c.offset(-6, -3, -6), c.offset(6, 6, 6));
    }

    private static void clear(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, -4, -7), c.offset(7, 8, 7))) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
    }

    /** A dirt floor, the top of it at {@code c}'s feet. */
    private static void floor(ServerLevel level, BlockPos c) {
        clear(level, c);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, -1, 5))) level.setBlock(p, Blocks.DIRT.defaultBlockState(), QUIET);
    }

    /** What a player does to a floor of its own at {@code c}, one thing after another, and whether each of them did change it. */
    private static Map<String, Boolean> deeds(ServerLevel level, BlockPos c, GameType mode) {
        floor(level, c);
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "RoadDigger"));
        p.setGameMode(mode);
        Map<String, Boolean> did = new LinkedHashMap<>();

        BlockPos stone = c.offset(-4, -1, -4), flower = c.offset(-2, 0, -4), log = c.offset(0, 0, -4), pond = c.offset(2, -1, -4), dirt = c.offset(4, -1, -4), leaves = c.offset(-4, 0, 0);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), QUIET);
        level.setBlock(flower, Blocks.DANDELION.defaultBlockState(), QUIET);
        level.setBlock(log, Blocks.OAK_LOG.defaultBlockState(), QUIET);
        level.setBlock(pond, Blocks.WATER.defaultBlockState(), QUIET);
        level.setBlock(leaves, Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true), QUIET);

        did.put("dig a stone", change(level, stone, () -> p.gameMode.destroyBlock(stone)));
        did.put("pick a flower", change(level, flower, () -> p.gameMode.destroyBlock(flower)));
        did.put("make a crack", level.getBlockState(dirt).getDestroyProgress(p, level, dirt) > 0);
        did.put("strip a log", change(level, log, () -> use(level, p, new ItemStack(Items.IRON_AXE), log, Direction.NORTH)));
        did.put("put a block down", change(level, dirt.above(), () -> use(level, p, new ItemStack(Items.COBBLESTONE), dirt, Direction.UP)));
        did.put("put a door down", change(level, dirt.offset(0, 1, 2), () -> use(level, p, new ItemStack(Items.OAK_DOOR), dirt.south(2), Direction.UP)));
        did.put("light a fire", change(level, dirt.offset(0, 1, 5), () -> use(level, p, new ItemStack(Items.FLINT_AND_STEEL), dirt.south(5), Direction.UP)));
        did.put("fill a bucket", change(level, pond, () -> over(level, p, pond, new ItemStack(Items.BUCKET))));
        level.setBlock(pond, Blocks.WATER.defaultBlockState(), QUIET);
        did.put("put a lily pad down", change(level, pond.above(), () -> over(level, p, pond, new ItemStack(Items.LILY_PAD))));
        BlockPos dry = c.offset(0, -1, 0);
        did.put("empty a bucket", change(level, dry.above(), () -> over(level, p, dry, new ItemStack(Items.WATER_BUCKET))));
        level.setBlock(dry.above(), Blocks.AIR.defaultBlockState(), QUIET);
        p.snapTo(leaves.getX() + 0.5, leaves.getY() + 1, leaves.getZ() + 0.5, 0, 90);
        did.put("suck a block up", change(level, leaves, () -> {
            for (int i = 0; i < 30 && !level.getBlockState(leaves).isAir(); i++)
                VacpackItem.suckBlock(level, p, p.getData(McSlimeAttachments.VACPACK_DATA), new BlockHitResult(Vec3.atCenterOf(leaves), Direction.UP, leaves, false));
        }));
        return did;
    }

    private static boolean change(ServerLevel level, BlockPos at, Runnable deed) {
        BlockState was = level.getBlockState(at);
        deed.run();
        return level.getBlockState(at) != was;
    }

    private static void use(ServerLevel level, FakePlayer p, ItemStack stack, BlockPos on, Direction side) {
        p.snapTo(on.getX() + 0.5, on.getY() + 3, on.getZ() + 2.5, 180, 45);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(side, 0.5), side, on, false));
    }

    /** Uses the item while looking straight down at {@code on}. */
    private static void over(ServerLevel level, FakePlayer p, BlockPos on, ItemStack stack) {
        p.snapTo(on.getX() + 0.5, on.getY() + 2, on.getZ() + 0.5, 0, 90);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItem(p, level, stack, InteractionHand.MAIN_HAND);
    }

    /** In a kept place none of it comes off; next to it, and there in Creative Mode, all of it does. */
    static void nothingIsDug(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos kept = helper.absolutePos(new BlockPos(0, 200, 0)), open = kept.above(20);
        KeptPlaces.Trial trial = new KeptPlaces.Trial(level, box(kept));
        KeptPlaces.TEST.add(trial);
        List<String> wrong = new ArrayList<>();
        try {
            deeds(level, kept, GameType.SURVIVAL).forEach((deed, did) -> { if (did) wrong.add("could " + deed + " in the kept place"); });
            deeds(level, open, GameType.SURVIVAL).forEach((deed, did) -> { if (!did) wrong.add("could not " + deed + " outside it"); });
            deeds(level, kept, GameType.CREATIVE).forEach((deed, did) -> { if (!did) wrong.add("could not " + deed + " in Creative Mode"); });
            for (BlockPos c : List.of(kept, open)) {
                floor(level, c);
                level.explode(null, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 4, true, Level.ExplosionInteraction.TNT);
                long left = BlockPos.betweenClosedStream(c.offset(-5, -2, -5), c.offset(5, -1, 5)).filter(p -> level.getBlockState(p).is(Blocks.DIRT)).count();
                boolean fire = BlockPos.betweenClosedStream(c.offset(-5, 0, -5), c.offset(5, 1, 5)).anyMatch(p -> !level.getBlockState(p).isAir());
                if (c == kept ? left != 242 || fire : left == 242) wrong.add("the explosion left " + left + " of 242 blocks" + (fire ? " and a fire" : "") + (c == kept ? " in the kept place" : " outside it"));
                Entity thief = EntityTypes.ENDERMAN.create(level, EntitySpawnReason.COMMAND);
                thief.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
                if (EventHooks.canEntityGrief(level, thief) == (c == kept)) wrong.add("an enderman " + (c == kept ? "may" : "may not") + " take blocks at " + c);
            }
        } finally {
            KeptPlaces.TEST.remove(trial);
            clear(level, kept);
            clear(level, open);
        }
        if (wrong.isEmpty()) helper.succeed(); else helper.fail(String.join("; ", wrong));
    }

    /** A piston outside pushes nothing in, and a sticky one pulls nothing out. */
    static void pistonsOutside(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos kept = helper.absolutePos(new BlockPos(0, 200, 0)), open = kept.above(20);
        KeptPlaces.Trial trial = new KeptPlaces.Trial(level, box(kept));
        KeptPlaces.TEST.add(trial);
        // the place begins at x - 6: the one pushes a stone from x - 7 into it, another has its head at x - 7 and a stone within,
        // and a third holds that stone by a slime block at x - 7
        for (BlockPos c : List.of(kept, open)) {
            clear(level, c);
            level.setBlock(c.offset(-7, 0, 0), Blocks.STONE.defaultBlockState(), QUIET);
            level.setBlock(c.offset(-8, 0, 0), Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
            level.setBlock(c.offset(-8, 0, 4), Blocks.STICKY_PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
            level.setBlock(c.offset(-9, 0, -4), Blocks.STICKY_PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
            level.setBlock(c.offset(-10, 0, -4), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            for (int z : new int[]{0, 4}) level.setBlock(c.offset(-9, 0, z), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.runAfterDelay(10, () -> {
            for (BlockPos c : List.of(kept, open)) {
                level.setBlock(c.offset(-6, 0, 4), Blocks.STONE.defaultBlockState(), QUIET);
                level.setBlock(c.offset(-9, 0, 4), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(c.offset(-6, 0, -4), Blocks.STONE.defaultBlockState(), QUIET);
                level.setBlock(c.offset(-7, 0, -4), Blocks.SLIME_BLOCK.defaultBlockState(), QUIET);
                level.setBlock(c.offset(-10, 0, -4), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        });
        helper.runAfterDelay(20, () -> {
            boolean in = level.getBlockState(kept.offset(-6, 0, 0)).is(Blocks.STONE), there = level.getBlockState(kept.offset(-6, 0, 4)).is(Blocks.STONE);
            boolean openIn = level.getBlockState(open.offset(-6, 0, 0)).is(Blocks.STONE), openThere = level.getBlockState(open.offset(-6, 0, 4)).is(Blocks.STONE);
            boolean held = level.getBlockState(kept.offset(-6, 0, -4)).is(Blocks.STONE), openHeld = level.getBlockState(open.offset(-6, 0, -4)).is(Blocks.STONE);
            KeptPlaces.TEST.remove(trial);
            clear(level, kept);
            clear(level, open);
            if (in) helper.fail("a piston pushed a stone into the kept place");
            else if (!there) helper.fail("a sticky piston pulled a stone out of the kept place");
            else if (!held) helper.fail("a slime block pulled a stone out of the kept place");
            else if (!openIn || openThere || openHeld) helper.fail("the pistons should work elsewhere: pushed " + openIn + ", pulled " + !openThere + ", pulled by slime " + !openHeld);
            else helper.succeed();
        });
    }

    /** Every block of the road, its ground and its bridges lies in the kept boxes, and has some air over it that does too. */
    static void theWholeRoad(GameTestHelper helper) {
        Map<String, BlockPos> parts = Map.of("core_road", new BlockPos(-60, 20, -447), "core_road_scenery", new BlockPos(-60, 20, -560),
                "core_road_bridge1", new BlockPos(61, 68, -233), "core_road_bridge2", new BlockPos(59, 70, -309));
        for (var part : parts.entrySet()) {
            List<BlockPos> out = RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/" + part.getKey()), part.getValue()).keySet().stream()
                    .filter(p -> KeptPlaces.CORE_ROAD.stream().noneMatch(b -> b.isInside(p) && b.isInside(p.above(4)))).toList();
            if (!out.isEmpty()) {
                helper.fail(out.size() + " blocks of " + part.getKey() + " are not kept, one at " + out.getFirst());
                return;
            }
        }
        BlockPos by = new BlockPos(100, -30, 7);
        BoundingBox was = KeptPlaces.CORE_ROAD.getFirst(), now = KeptPlaces.moved(KeptPlaces.CORE_ROAD, by).getFirst();
        if (now.minX() != was.minX() + 100 || now.maxY() != was.maxY() - 30 || now.minZ() != was.minZ() + 7) helper.fail("moved to the wrong place: " + now);
        else helper.succeed();
    }
}
