package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The doors whose leaf is built of blocks ({@link RisingRoute.Leaf}, 2026-12-27), in the wall of the buildings they belong to, with those buildings' blocks round them. */
final class LeafDoorGameTests {
    private LeafDoorGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** One of them at its place, moved by {@code by}, with a flag of its own; {@code round} is what the buildings have within {@code reach} blocks of its leaf. */
    record Leaf(ServerLevel level, BlockPos by, RisingRoute route, String flag, Map<BlockPos, BlockState> cells, Map<BlockPos, BlockState> round, BoundingBox box) {
        static Leaf of(GameTestHelper helper, BlockPos rel, RisingRoute real, String name, int reach, String... buildings) {
            ServerLevel level = helper.getLevel();
            RisingRoute.Leaf was = real.leaves().getFirst();
            BlockPos by = helper.absolutePos(rel).subtract(was.low());
            String flag = "gate:test_" + name + "_" + level.getGameTime();
            RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(new RisingRoute.Leaf(was.structure(), was.low().offset(by), flag)));
            Map<BlockPos, BlockState> cells = RisingRouteGameTests.blocks(was.structure(), was.low().offset(by)), round = new HashMap<>();
            BoundingBox box = BoundingBox.encapsulatingPositions(cells.keySet()).orElseThrow(), all = box.inflatedBy(reach);
            for (String b : buildings) RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/" + b), origin(b).offset(by)).forEach((p, s) -> { if (all.isInside(p)) round.put(p, s); });
            return new Leaf(level, by, route, flag, cells, round, all);
        }

        /** The low corner of a building's file, as its table has it. */
        private static BlockPos origin(String building) {
            try (var in = LeafDoorGameTests.class.getResourceAsStream("/data/mcslime/structure/sr2_bld/" + building + "_mechs.json")) {
                return PairedGateGameTests.place(com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject(), "origin_mod_y100");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(building, e);
            }
        }

        void build() {
            clear();
            round.forEach((p, s) -> level.setBlock(p, s, QUIET));
            RisingRoutes.TEST.add(new RisingRoutes.Trial(level, route));
        }

        private void clear() {
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }

        void end() {
            RisingRoutes.TEST.removeIf(t -> t.route() == route);
            RisingRoutes.forget(route);
            clear();
        }

        /** What is wrong with it as it should be when it is shut, or open; null if nothing is. The wall round it never changes. */
        String wrong(boolean open) {
            for (var e : cells.entrySet()) {
                BlockState is = level.getBlockState(e.getKey());
                if (open ? !is.isAir() : is != e.getValue()) return "the leaf's cell " + e.getKey().subtract(by).toShortString() + " is " + is + " when it should be " + (open ? "open" : "shut");
            }
            return wall();
        }

        String wall() {
            for (var e : round.entrySet()) if (!cells.containsKey(e.getKey()) && level.getBlockState(e.getKey()) != e.getValue()) return "the wall round it was harmed at " + e.getKey().subtract(by).toShortString() + ": " + level.getBlockState(e.getKey()) + ", not " + e.getValue();
            return null;
        }

        /** Whether a player fits somewhere in the hole, on what is under it. */
        boolean through(GameTestHelper helper) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            AABB hole = AABB.of(BoundingBox.encapsulatingPositions(cells.keySet()).orElseThrow());
            for (double y = hole.minY; y <= hole.minY + 1.5; y += 0.25) for (double x = hole.minX; x <= hole.maxX; x += 0.25) for (double z = hole.minZ; z <= hole.maxZ; z += 0.25) {
                AABB is = player.getDimensions(player.getPose()).makeBoundingBox(x, y, z);
                if (hole.inflate(0, 0.01, 0).contains(is.getCenter()) && level.noBlockCollision(player, is)) return true;
            }
            return false;
        }
    }

    /** A fed statue lets its own door down, heard once, seen on its way, and gone for good after; the wall round it stays whole and the other door shut. */
    static void byTheStatue(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2100);
        Leaf hunter = Leaf.of(helper, rel, RisingRoute.TERRARIUM_HUNTER_DOOR, "leaf_hunter", 4, "terr_weeds", "terr_museum");
        Leaf angler = Leaf.of(helper, rel.offset(0, 0, 24), RisingRoute.TERRARIUM_ANGLER_DOOR, "leaf_angler", 4, "terr_ice_hall", "terr_gazebo");
        ServerLevel level = helper.getLevel();
        BlockPos statue = PairedGateGameTests.place(PairedGateGameTests.one("terr_weeds", "plort_statue"), "mod").offset(hunter.by);
        String species = PairedGateGameTests.one("terr_weeds", "plort_statue").get("species").getAsString();
        String[] wrong = {null};
        List<Consumer<PlayLevelSoundEvent.AtPosition>> made = new ArrayList<>();
        List<Vec3> heard = MechanismSoundGameTests.listen(helper, McSlimeSounds.PLORT_DOOR_OPEN.get(), Vec3.atCenterOf(hunter.route.leaves().getFirst().low()), 6, made);
        PrismaPlortGameTests.whenLive(helper, rel, 26, () -> {
            hunter.build();
            angler.build();
            level.setBlock(statue.below(), Blocks.STONE.defaultBlockState(), QUIET);
            level.setBlock(statue, McSlimeBlocks.PLORT_STATUE.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(statue) instanceof PlortStatueBlockEntity be) be.configure(species, hunter.flag, species, java.util.Set.of(species));
            else wrong[0] = "no statue";
        }, (t, done) -> {
            if (t == 25 && wrong[0] == null) {
                wrong[0] = hunter.wrong(false);
                if (wrong[0] == null) wrong[0] = angler.wrong(false);
                if (wrong[0] == null && (hunter.through(helper) || angler.through(helper))) wrong[0] = "nobody should get through a shut door";
                ItemStack plort = new ItemStack(((PlortStatueBlockEntity) level.getBlockEntity(statue)).expectedPlortItem());
                level.addFreshEntity(new ItemEntity(level, statue.getX() + 0.5, statue.getY() + 0.9, statue.getZ() + 0.5, plort, 0, 0, 0));
            }
            if (t == 40 && wrong[0] == null) {
                if (!level.getBlockState(statue).getValue(PlortStatueBlock.ACTIVATED) || !LinkNodeManager.isUnlocked(level, hunter.flag)) wrong[0] = "the statue should have been fed";
                else if (hunter.wrong(false) == null) wrong[0] = "the leaf should be on its way down";
                else wrong[0] = hunter.wall();
            }
            if (t < 80 && wrong[0] == null) return;
            if (wrong[0] == null) wrong[0] = hunter.wrong(true);
            if (wrong[0] == null) wrong[0] = angler.wrong(false);
            if (wrong[0] == null && !hunter.through(helper)) wrong[0] = "a player should get through the open door";
            if (wrong[0] == null && heard.size() != 1) wrong[0] = "the door should be heard once, not " + heard.size() + " times";
            made.forEach(NeoForge.EVENT_BUS::unregister);
            level.setBlock(statue, Blocks.AIR.defaultBlockState(), QUIET);
            level.setBlock(statue.below(), Blocks.AIR.defaultBlockState(), QUIET);
            hunter.end();
            angler.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }

    /** A leaf is not put on who stands in its hole, only once they are gone; and a world where it was unlocked long ago, or was stopped halfway, has none. */
    static void ofAnOldWorld(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2300);
        Leaf door = Leaf.of(helper, rel, RisingRoute.TERRARIUM_ANGLER_DOOR, "leaf_old_world", 4, "terr_ice_hall", "terr_gazebo");
        ServerLevel level = helper.getLevel();
        Cow[] cow = {null};
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 12, () -> {
            door.build();
            cow[0] = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
            cow[0].goalSelector.removeAllGoals(g -> true);
            cow[0].setNoGravity(true);
            Vec3 mid = AABB.of(BoundingBox.encapsulatingPositions(door.cells.keySet()).orElseThrow()).getCenter();
            cow[0].setPos(mid.x, mid.y - 0.7, mid.z);
            level.addFreshEntity(cow[0]);
        }, (t, done) -> {
            if (t == 25) {
                if (door.wrong(true) != null) wrong[0] = "the door should not shut on somebody: " + door.wrong(true);
                cow[0].discard();
            }
            if (t == 50 && wrong[0] == null) {
                wrong[0] = door.wrong(false);
                // as the server leaves it when it stops two blocks down
                for (BlockPos p : door.cells.keySet()) level.setBlock(p, door.cells.getOrDefault(p.above(2), Blocks.AIR.defaultBlockState()), QUIET);
                RisingRoutes.TEST.removeIf(r -> r.route() == door.route);
                RisingRoutes.forget(door.route);
                LinkNodeManager.unlock(level, door.flag);
                RisingRoutes.TEST.add(new RisingRoutes.Trial(level, door.route));
            }
            if (t < 75 && wrong[0] == null) return;
            if (wrong[0] == null) wrong[0] = door.wrong(true);
            if (wrong[0] == null && !door.through(helper)) wrong[0] = "a player should get through the open door";
            cow[0].discard();
            door.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }
}
