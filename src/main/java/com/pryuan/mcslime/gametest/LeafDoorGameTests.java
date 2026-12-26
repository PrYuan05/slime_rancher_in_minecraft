package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** The doors whose leaf is built of blocks ({@link RisingRoute.Leaf}, 2026-12-27), in the wall of the buildings they belong to, with those buildings' blocks round them. */
final class LeafDoorGameTests {
    private LeafDoorGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** How close together the places are that {@link Leaf#through} tries. */
    private static final double FINE = 0.125;
    /** The ways through the doors: the Hunter's stands askew. */
    private static final Vec3 HUNTER = new Vec3(1, 0, -1), BEAM = new Vec3(-0.917, 0, 0.398);

    /** One of them at its place, moved by {@code by}, with a flag of its own; {@code round} is what the buildings have within {@code reach} blocks of its leaf, {@code across} the way through it. */
    record Leaf(ServerLevel level, BlockPos by, RisingRoute route, String flag, Map<BlockPos, BlockState> cells, Map<BlockPos, BlockState> round, BoundingBox box, Vec3 across) {
        static Leaf of(GameTestHelper helper, BlockPos rel, RisingRoute real, String name, Vec3 across, int reach, String... buildings) {
            ServerLevel level = helper.getLevel();
            RisingRoute.Leaf was = real.leaves().getFirst();
            BlockPos by = helper.absolutePos(rel).subtract(was.low());
            String flag = "gate:test_" + name + "_" + level.getGameTime();
            RisingRoute route = new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(new RisingRoute.Leaf(was.structure(), was.low().offset(by), flag)));
            Map<BlockPos, BlockState> cells = RisingRouteGameTests.blocks(was.structure(), was.low().offset(by)), round = new HashMap<>();
            BoundingBox box = BoundingBox.encapsulatingPositions(cells.keySet()).orElseThrow(), all = box.inflatedBy(reach);
            for (String b : buildings) RisingRouteGameTests.blocks(McSlimeMod.id("sr2_bld/" + b), origin(b).offset(by)).forEach((p, s) -> { if (all.isInside(p)) round.put(p, s); });
            return new Leaf(level, by, route, flag, cells, round, all, across.normalize());
        }

        /**
         * The Angler's. The gazebo's wall behind it (x 534 to 539, y 157 to 162, z -123) is not there: it only shuts that building off as long as it stands
         * alone, and the ice hall's table has the map take it away.
         */
        static Leaf angler(GameTestHelper helper, BlockPos rel, String name) {
            Leaf door = of(helper, rel, RisingRoute.TERRARIUM_ANGLER_DOOR, name, new Vec3(0, 0, 1), 4, "terr_ice_hall", "terr_gazebo");
            BoundingBox shut = new BoundingBox(534, 157, -123, 539, 162, -123).moved(door.by.getX(), door.by.getY(), door.by.getZ());
            door.round.keySet().removeIf(shut::isInside);
            return door;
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

        /**
         * Whether a player in this pose gets from one side of the leaf to the other through its hole. A flood over the places the player fits in, from
         * two blocks before it to two behind, as wide as the hole and as high as one jumps: some of the doors stand askew, so to fit into the box round one is not enough.
         */
        boolean through(GameTestHelper helper, Pose pose) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            EntityDimensions size = player.getDimensions(pose);
            AABB hole = AABB.of(BoundingBox.encapsulatingPositions(cells.keySet()).orElseThrow());
            Vec3 mid = hole.getBottomCenter(), along = new Vec3(-across.z, 0, across.x);
            int wide = (int) Math.ceil((cells.keySet().stream().mapToDouble(p -> Math.abs(Vec3.atBottomCenterOf(p).subtract(mid).dot(along))).max().orElse(0) + 0.5) / FINE), far = (int) (2 / FINE), high = (int) (2.25 / FINE);
            Set<Vec3i> seen = new HashSet<>();
            ArrayDeque<Vec3i> next = new ArrayDeque<>();
            for (int s = -wide; s <= wide; s++) for (int h = 0; h <= high; h++) next.add(new Vec3i(-far, h, s));
            while (!next.isEmpty()) {
                Vec3i c = next.poll();
                if (Math.abs(c.getX()) > far || c.getY() < 0 || c.getY() > high || Math.abs(c.getZ()) > wide || !seen.add(c)) continue;
                Vec3 at = mid.add(across.scale(c.getX() * FINE)).add(along.scale(c.getZ() * FINE)).add(0, c.getY() * FINE, 0);
                if (!level.noBlockCollision(player, size.makeBoundingBox(at))) continue;
                if (c.getX() == far) return true;
                for (Direction d : Direction.values()) next.add(c.relative(d));
            }
            return false;
        }
    }

    /** A fed statue lets its own door down, heard once, seen on its way, and gone for good after; the wall round it stays whole and the other door shut. */
    static void byTheStatue(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2100);
        Leaf hunter = Leaf.of(helper, rel, RisingRoute.TERRARIUM_HUNTER_DOOR, "leaf_hunter", HUNTER, 4, "terr_weeds", "terr_museum");
        Leaf angler = Leaf.angler(helper, rel.offset(0, 0, 24), "leaf_angler");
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
                if (wrong[0] == null && (hunter.through(helper, Pose.CROUCHING) || angler.through(helper, Pose.CROUCHING))) wrong[0] = "nobody should get through a shut door";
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
            if (wrong[0] == null && !hunter.through(helper, Pose.STANDING)) wrong[0] = "a player should get through the open door";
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

    /** The beam door in the outer wall is shut until the light has filled the orb far off on the fourth pillar, and then goes. */
    static void byTheBeam(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2500);
        Leaf door = Leaf.of(helper, rel, RisingRoute.TERRARIUM_BEAM_DOOR, "leaf_beam", BEAM, 4, "terr_wall");
        ServerLevel level = helper.getLevel();
        BlockPos orb = PairedGateGameTests.place(PairedGateGameTests.one("terr_pillars_up", "light_orb"), "mod").offset(door.by);
        String[] wrong = {null};
        PrismaPlortGameTests.whenLive(helper, rel, 40, () -> {
            door.build();
            level.setBlock(orb, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), Block.UPDATE_ALL);
            ((LightOrbBlockEntity) level.getBlockEntity(orb)).setGateId(door.flag);
        }, (t, done) -> {
            LightOrbBlockEntity light = (LightOrbBlockEntity) level.getBlockEntity(orb);
            if (t == 25) {
                light.addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS - 1);
                wrong[0] = door.wrong(false);
                if (wrong[0] == null && door.through(helper, Pose.CROUCHING)) wrong[0] = "nobody should get through a shut door";
            }
            if (t == 50 && wrong[0] == null) {
                if (door.wrong(false) != null) wrong[0] = "an orb that is not full should not open it";
                light.addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
            }
            if (t < 105 && wrong[0] == null) return;
            if (wrong[0] == null) wrong[0] = door.wrong(true);
            if (wrong[0] == null && !door.through(helper, Pose.STANDING)) wrong[0] = "a player should get through the open door";
            level.setBlock(orb.above(), Blocks.AIR.defaultBlockState(), QUIET);
            level.setBlock(orb, Blocks.AIR.defaultBlockState(), QUIET);
            door.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }

    /** A leaf is not put on who stands in its hole, only once they are gone; and a world where it was unlocked long ago, or was stopped halfway, has none. */
    static void ofAnOldWorld(GameTestHelper helper) {
        BlockPos rel = new BlockPos(0, 100, 2300);
        Leaf door = Leaf.angler(helper, rel, "leaf_old_world");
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
            if (wrong[0] == null && !door.through(helper, Pose.STANDING)) wrong[0] = "a player should get through the open door";
            cow[0].discard();
            door.end();
            if (wrong[0] != null) helper.fail(wrong[0]);
            else done.run();
        });
    }
}
