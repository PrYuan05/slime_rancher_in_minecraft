package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.LabyrinthTowerGemBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=gem_doors: the round gem doors, each in a wall of its own: a story cave's 5 x 5 in stone, another in sandstone, the
 * labyrinth's 3 x 3, and tower D's with its three gems. Pictures gem_doors_*.png; the films gem_doors_film_*_000.png … hold every tick of an opening.
 */
final class GemDoorsStage {
    private GemDoorsStage() {}

    /** The lowest middle cell of each door; all have their front to the south. */
    private static final BlockPos CAVE = new BlockPos(0, 100, 0), SAND = new BlockPos(30, 100, 0), SMALL = new BlockPos(60, 100, 0), TOWER = new BlockPos(90, 100, 0);
    private static final String OPENS = "gate:shot_gem_door_", STATUES = "labyrinth:shot_tower_gem_door";
    private static final int FILM = 6 + GemDoorMove.DARK + 9;

    private static final ShotList SHOTS = new ShotList("gem_doors_",
            Shot.late("01_cave", 200, s -> { build(s); see(s, CAVE, 0, 2.2, 7.5, 0, 2.3); }),
            new Shot("02_cave_askew", s -> see(s, CAVE, -3.2, 1.7, 4.6, 0.4, 2.2)),
            new Shot("03_cave_near", s -> see(s, CAVE, 1.4, 1.7, 2.9, 0, 2.0)),
            new Shot("04_cave_behind", s -> see(s, CAVE, 1.6, 2.0, -6.4, 0, 2.2)),
            new Shot("05_sandstone", s -> see(s, SAND, 0.4, 2.2, 7.5, 0, 2.3)),
            new Shot("06_small", s -> see(s, SMALL, -1.2, 1.7, 4.6, 0, 1.4)),
            Shot.late("07_tower", 60, s -> see(s, TOWER, 0, 2.6, 8.4, 0, 3.4)),
            new Shot("08_tower_askew", s -> see(s, TOWER, 2.6, 1.7, 5.4, -0.4, 3.0)),
            Shot.late("09_night_cave", 60, s -> { run(s, "time set 18000"); see(s, CAVE, 0, 2.2, 7.5, 0, 2.3); }),
            Shot.late("10_night_tower", 60, s -> see(s, TOWER, 0, 2.6, 8.4, 0, 3.4)),
            film("film_1_cave", s -> { run(s, "time set 6000"); see(s, CAVE, 0.8, 1.9, 6.2, 0, 2.2); }, (s, i) -> { if (i == 5) unlock(s, "cave"); }),
            film("film_2_small", s -> see(s, SMALL, 0.6, 1.7, 4.2, 0, 1.4), (s, i) -> { if (i == 5) unlock(s, "small"); }),
            new Shot("film_3_tower", 60, 45 + FILM, 1, CameraType.FIRST_PERSON, false, s -> see(s, TOWER, 0.6, 2.3, 7.6, 0, 3.2), (s, i) -> {
                if (i == 5) feed(s, "twin");
                if (i == 25) feed(s, "sloomber");
                if (i == 45) feed(s, "shadow");
            }),
            new Shot("11_cave_open", s -> see(s, CAVE, 0, 2.2, 7.5, 0, 2.3)),
            new Shot("12_cave_open_in_the_hole", s -> see(s, CAVE, -0.9, 1.62, 1.6, 0.6, 1.8)),
            new Shot("13_small_open", s -> see(s, SMALL, -1.2, 1.7, 4.6, 0, 1.4)),
            new Shot("14_tower_open", s -> see(s, TOWER, 1.6, 1.7, 6.4, 0, 2.8)),
            new Shot("15_tower_open_behind", s -> see(s, TOWER, -1.4, 1.7, -5.6, 0, 2.2)),
            new Shot("16_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> {
                int slot = 0;
                player(s).getInventory().setItem(slot++, new ItemStack(McSlimeBlocks.PLORT_DOOR.get()));
                player(s).getInventory().setItem(slot++, new ItemStack(McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get()));
                for (var gem : McSlimeBlocks.LABYRINTH_TOWER_GEMS.values()) player(s).getInventory().setItem(slot++, new ItemStack(gem.get()));
                see(s, SAND, 0.4, 2.2, 7.5, 0, 2.3);
            }, (s, i) -> {}),
            new Shot("17_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot film(String name, java.util.function.Consumer<IntegratedServer> first, ShotList.Film at) {
        return new Shot(name, 60, FILM, 1, CameraType.FIRST_PERSON, false, first, at);
    }

    /** The eye so far right of a door's foot, over the floor and before the door, looking at a point in its front. */
    private static void see(IntegratedServer s, BlockPos door, double x, double y, double z, double atX, double atY) {
        Vec3 o = Vec3.atBottomCenterOf(door);
        look(s, o.add(x, y, z), o.add(atX, atY, 0));
    }

    private static void unlock(IntegratedServer s, String door) {
        ProgressionSavedData.get(s.overworld()).unlockFlag(OPENS + door);
    }

    private static void feed(IntegratedServer s, String slime) {
        LinkNodeManager.submitStatueCondition(s.overworld(), STATUES, slime, Set.of("twin", "sloomber", "shadow"));
    }

    private static void build(IntegratedServer s) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(s, c);
        player(s).setGameMode(GameType.CREATIVE);
        player(s).getInventory().clearContent();
        ServerLevel level = s.overworld();
        wall(level, CAVE, 5, 1, Blocks.STONE, Blocks.STONE);
        wall(level, SAND, 5, 1, Blocks.SANDSTONE, Blocks.SAND);
        wall(level, SMALL, 3, 1, McSlimeBlocks.LABYRINTH_WINE_BRICK.get(), McSlimeBlocks.LABYRINTH_SKY_PAVING.get());
        wall(level, TOWER, 5, 0, McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get(), McSlimeBlocks.LABYRINTH_SKY_PAVING.get());
        plortDoor(level, CAVE, "cave", 5);
        plortDoor(level, SAND, "sand", 5);
        plortDoor(level, SMALL, "small", 3);
        BlockPos middle = TOWER.above(2);
        McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get().cells(middle, Direction.SOUTH).forEach((p, state) -> level.setBlock(p, state, 3));
        ((LabyrinthTowerGemDoorBlockEntity) level.getBlockEntity(TOWER)).setGateId(STATUES);
        for (var kind : LabyrinthTowerGemBlock.Kind.values()) {
            level.setBlock(kind.at(middle, Direction.SOUTH), McSlimeBlocks.LABYRINTH_TOWER_GEMS.get(kind).get().defaultBlockState(), 3);
        }
    }

    private static void plortDoor(ServerLevel level, BlockPos at, String gate, int size) {
        level.setBlock(at, McSlimeBlocks.PLORT_DOOR.get().defaultBlockState(), 3);
        PlortDoorBlockEntity be = (PlortDoorBlockEntity) level.getBlockEntity(at);
        be.setGateId(OPENS + gate);
        be.setSize(size, size);
    }

    /** A wall from one block behind a door to {@code out} before it, with an opening of its size, on a floor. */
    private static void wall(ServerLevel level, BlockPos door, int size, int out, Block stone, Block floor) {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 11; z++) level.setBlock(door.offset(x, -1, z), floor.defaultBlockState(), 2);
            for (int y = 0; y < 9; y++) for (int z = -1; z <= out; z++) {
                if (Math.abs(x) > size / 2 || y >= size) level.setBlock(door.offset(x, y, z), stone.defaultBlockState(), 2);
            }
        }
    }
}
