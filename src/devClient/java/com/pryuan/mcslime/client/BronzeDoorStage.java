package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=bronze_door: the bronze door in its place at the foot of the switch room's well, out in the labyrinth's empty sky: shut,
 * going down, open, from both sides; then four more in walls of other stone, one between two different walls under a course that juts out, a
 * plort door with other stone over it, and the item. Pictures bronze_door_*.png.
 */
final class BronzeDoorStage {
    private BronzeDoorStage() {}

    /** The room's lowest corner; its door's middle and the first of the four walls, as the room's own blocks are counted. */
    private static final BlockPos ROOM = new BlockPos(3600, 66, 3200), DOOR = ROOM.offset(33, 54, 6), WALLS = ROOM.offset(-40, 54, 0);
    private static final List<String> STONES = List.of("labyrinth_indigo_brick", "labyrinth_wine_brick", "labyrinth_lilac_brick", "labyrinth_pale_brick");

    private static final ShotList SHOTS = new ShotList("bronze_door_",
            still("go", 59, s -> { build(s); look(s, 0.6, -0.9, 6.5, 0, -0.1, 0); }), still("wait0", 59, s -> {}), still("wait1", 59, s -> {}), still("wait2", 59, s -> {}),
            still("01_shut_front", 59, s -> look(s, 0.6, -0.9, 6.5, 0, -0.1, 0)),
            still("02_shut_near", 40, s -> look(s, 1.6, -0.9, 2.9, 0.2, -0.5, 0)),
            still("03_shut_askew", 40, s -> look(s, -4.2, -0.9, 5.2, 0.3, -0.2, 0)),
            still("04_shut_corner", 40, s -> look(s, 0.4, -0.4, 1.9, 2.2, 1.6, 0)),
            still("05_shut_sill", 40, s -> look(s, -1.2, -0.7, 2.2, 0.4, -2.4, 0.5)),
            still("06_shut_8_blocks_a", 40, s -> look(s, 0.6, -0.9, 8.0, 0, -0.1, 0)),
            still("07_shut_8_blocks_b", 40, s -> look(s, 0.7, -0.9, 8.1, 0, -0.1, 0)),
            still("08_shut_from_the_well", 40, s -> look(s, 0.7, -0.9, -9.5, 0, -0.3, -1)),
            new Shot("film", 40, 30, 2, CameraType.FIRST_PERSON, false, s -> look(s, -2.6, -0.9, 5.2, 0, -0.3, 0), (s, frame) -> { if (frame == 2) open(s, DOOR); }),
            still("09_open_front", 40, s -> look(s, 0.6, -0.9, 6.5, 0, -0.1, 0)),
            still("10_open_askew", 40, s -> look(s, -4.2, -0.9, 5.2, 0.3, -0.2, 0)),
            still("11_open_under_the_arch", 40, s -> look(s, 0.9, -0.5, 1.4, -1.2, 1.2, -1.2)),
            still("12_open_from_the_well", 40, s -> look(s, 1.2, -0.9, -7.0, 0, -0.5, -1)),
            still("wall_go", 59, s -> look(s, 17, 0.5, 13, WALLS, 13.5, 0, 0)),
            still("13_walls_of_other_stone", 59, s -> look(s, 13.5, 0.5, 14, WALLS, 13.5, 0, 0)),
            still("14_wall_wine", 40, s -> look(s, 9.6, -0.6, 6.0, WALLS, 9.0, 0, 0)),
            still("15_wall_pale_corner", 40, s -> look(s, 26.6, -0.2, 2.2, WALLS, 28.6, 1.7, 0)),
            still("18_left_and_right_differ", 40, s -> look(s, 36.0, -0.4, 6.5, WALLS, 36.0, 0, 0)),
            still("19_left_and_right_differ_near", 40, s -> look(s, 35.2, 0.4, 2.6, WALLS, 36.4, 1.9, 0)),
            still("20_plort_door_under_other_stone", 40, s -> look(s, -9.0, -0.4, 6.5, WALLS, -9.0, 0, 0)),
            still("21_plort_door_corner", 40, s -> look(s, -9.6, 0.4, 2.6, WALLS, -7.4, 1.9, 0)),
            new Shot("16_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { hold(s); look(s, 13.5, 0.5, 14, WALLS, 13.5, 0, 0); }, (s, i) -> {}),
            new Shot("17_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, s -> ShotList.player(s).setGameMode(GameType.CREATIVE), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static void open(IntegratedServer s, BlockPos middle) {
        McSlimeMod.LOGGER.info("[SHOTS] the bronze door opens: {}", LabyrinthRoundDoorBlock.open(s.getLevel(LabyrinthDimension.LEVEL), middle));
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        for (int x = (WALLS.getX() - 16) >> 4; x <= (ROOM.getX() + 80) >> 4; x++) for (int z = (ROOM.getZ() - 24) >> 4; z <= (ROOM.getZ() + 96) >> 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        s.getStructureTemplateManager().getOrCreate(McSlimeMod.id("sr2_bld/switchroom"))
                .placeInWorld(level, ROOM, ROOM, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        put(level, DOOR);
        BlockState paving = McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState();
        for (int x = -13; x <= 40; x++) for (int z = -16; z <= 6; z++) level.setBlock(WALLS.offset(x, -3, z), paving, 2);
        for (int i = 0; i < STONES.size(); i++) {
            BlockState stone = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(STONES.get(i))).defaultBlockState();
            for (int x = -4; x <= 4; x++) for (int y = -2; y <= 5; y++) for (int z = 0; z < 2; z++) level.setBlock(WALLS.offset(9 * i + x, y, z), stone, 2);
            put(level, WALLS.offset(9 * i, 0, 0));
        }
        BlockPos last = WALLS.offset(9 * STONES.size(), 0, 0);
        for (int x = -4; x <= 4; x++) for (int y = -2; y <= 5; y++) for (int z = y > 2 ? -1 : 0; z < 2; z++) {
            String stone = z < 0 ? "labyrinth_indigo_brick" : x < 0 ? "labyrinth_wine_brick" : "labyrinth_sky_smooth";
            level.setBlock(last.offset(x, y, z), BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(stone)).defaultBlockState(), 2);
        }
        put(level, last);
        BlockPos plort = WALLS.offset(-9, -2, 0);
        for (int x = -4; x <= 4; x++) for (int y = 0; y < 8; y++) if (Math.abs(x) > 2 || y >= 5) {
            level.setBlock(plort.offset(x, y, 0), BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(y < 5 ? "labyrinth_pale_brick" : "labyrinth_stone_brick")).defaultBlockState(), 2);
        }
        level.setBlock(plort, McSlimeBlocks.PLORT_DOOR.get().defaultBlockState(), 3);
        if (level.getBlockEntity(plort) instanceof PlortDoorBlockEntity door) {
            door.setGateId("gate:shot_under_other_stone");
            door.setSize(PlortDoorBlockEntity.STORY_SIZE, PlortDoorBlockEntity.STORY_SIZE);
        }
    }

    private static void put(ServerLevel level, BlockPos middle) {
        McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get().cells(middle, Direction.NORTH).forEach((p, state) -> level.setBlock(p, state, 3));
        McSlimeMod.LOGGER.info("[SHOTS] a bronze door at {}: {}", middle, level.getBlockEntity(middle.below(2)));
    }

    /** From the picture of the item on: what is in the hand shows only outside spectator mode. */
    private static boolean holding;

    private static void hold(IntegratedServer s) {
        holding = true;
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().mayfly = true;
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        int slot = 0;
        for (String name : List.of("labyrinth_bronze_door", "labyrinth_round_door", "labyrinth_copper_gate", "labyrinth_floor_button")) {
            p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
        }
        p.getInventory().setSelectedSlot(0);
    }

    /** The eye, in blocks from the door's middle: to the right as one sees it from outside, up, and out before the wall; then what it looks at. */
    private static void look(IntegratedServer s, double right, double up, double out, double toRight, double toUp, double toOut) {
        look(s, right, up, out, DOOR, toRight, toUp, toOut);
    }

    private static void look(IntegratedServer s, double right, double up, double out, BlockPos middle, double toRight, double toUp, double toOut) {
        ServerPlayer p = ShotList.player(s);
        if (!holding) p.setGameMode(GameType.SPECTATOR);       // the new world starts in survival, where the eye would fall off the island
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        int way = middle == DOOR ? -1 : 1;                                                 // outside, one looks south: the door's right is the west
        Vec3 from = new Vec3(middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ()), eye = from.add(way * right, up, -out), d = from.add(way * toRight, toUp, -toOut).subtract(eye);
        p.teleportTo(s.getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }
}
