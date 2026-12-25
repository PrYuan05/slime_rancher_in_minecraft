package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GiantLilyPadBlock;
import com.pryuan.mcslime.block.LabyrinthWallMountBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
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
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=labyrinth_ornaments: the labyrinth's wall lamp and medallion on a wall and on all four sides of a post, the giant lily pad on its
 * pool, the plant under glass and the trophy, by day and by night, close and from 8 blocks, in the hand and in the inventory. Pictures
 * labyrinth_ornaments_*.png, the film labyrinth_ornaments_film_*_000.png … (the trophy's gem turning between its claws).
 */
final class LabyrinthOrnamentsStage {
    private LabyrinthOrnamentsStage() {}

    private static final BlockPos O = new BlockPos(0, 150, 0);
    /** What stands in the row in front of the wall: the glass jar twice, the trophy; and the post with the things that hang on walls on its four sides. */
    private static final BlockPos JAR = O.offset(13, 0, 2), JAR_2 = O.offset(16, 0, 3), TROPHY = O.offset(19, 0, 2), POST = O.offset(-5, 0, 5), PAD = O.offset(3, 0, 6);

    private static final ShotList SHOTS = new ShotList("labyrinth_ornaments_",
            Shot.late("01_wall", 160, s -> { build(s); see(s, new Vec3(3.5, 2.4, 6.5), new Vec3(3.5, 2.6, 0)); }),
            new Shot("02_lamp_front", s -> see(s, new Vec3(1.5, 2.6, 2.2), new Vec3(1.5, 2.5, 0))),
            new Shot("03_lamp_side", s -> see(s, new Vec3(3.1, 3.1, 1.6), new Vec3(1.5, 2.5, 0.2))),
            new Shot("04_lamp_from_below", s -> see(s, new Vec3(0.4, 0.6, 1.5), new Vec3(1.5, 2.5, 0.2))),
            new Shot("05_medallion_front", s -> see(s, new Vec3(5.5, 2.6, 2.2), new Vec3(5.5, 2.5, 0))),
            new Shot("06_medallion_side", s -> see(s, new Vec3(7.0, 3.3, 1.4), new Vec3(5.5, 2.5, 0.1))),
            new Shot("07_post_south_east", s -> see(s, new Vec3(-2.0, 2.8, 8.4), new Vec3(-4.5, 1.9, 5.5))),
            new Shot("08_post_north_west", s -> see(s, new Vec3(-7.2, 2.8, 2.4), new Vec3(-4.5, 1.9, 5.5))),
            new Shot("09_lily_pad", s -> see(s, new Vec3(8.6, 2.6, 11.6), new Vec3(4.5, 0.1, 7.5))),
            new Shot("10_lily_pad_close", s -> see(s, new Vec3(6.4, 1.3, 10.0), new Vec3(4.6, 0.1, 7.8))),
            new Shot("11_lily_pad_from_above", s -> see(s, new Vec3(4.4, 6.5, 8.6), new Vec3(4.5, 0.1, 7.5))),
            new Shot("12_jars_and_trophy", s -> see(s, new Vec3(16.5, 2.2, 7.0), new Vec3(16.5, 0.7, 2.5))),
            new Shot("13_jar", s -> see(s, new Vec3(14.6, 1.6, 4.4), new Vec3(13.5, 0.5, 2.5))),
            new Shot("14_jar_from_above", s -> see(s, new Vec3(13.1, 2.7, 3.7), new Vec3(13.5, 0.5, 2.5))),
            new Shot("15_trophy", s -> see(s, new Vec3(20.6, 1.4, 4.0), new Vec3(19.5, 0.5, 2.5))),
            new Shot("16_trophy_from_above", s -> see(s, new Vec3(18.6, 2.3, 3.8), new Vec3(19.5, 0.5, 2.5))),
            new Shot("17_8_blocks_wall", s -> see(s, new Vec3(3.6, 2.4, 8.5), new Vec3(3.5, 2.5, 0))),
            new Shot("18_8_blocks_jars", s -> see(s, new Vec3(16.4, 2.4, 10.4), new Vec3(16.5, 0.6, 2.5))),
            new Shot("19_night_wall", s -> { run(s, "time set 18000"); see(s, new Vec3(3.5, 2.4, 6.5), new Vec3(3.5, 2.6, 0)); }),
            new Shot("20_night_lamp", s -> see(s, new Vec3(3.1, 3.1, 1.6), new Vec3(1.5, 2.5, 0.2))),
            new Shot("21_night_jars_and_trophy", s -> see(s, new Vec3(16.5, 2.2, 7.0), new Vec3(16.5, 0.7, 2.5))),
            new Shot("film_1_gem_turns", 60, 24, 2, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); see(s, new Vec3(20.4, 1.5, 3.7), new Vec3(19.5, 0.6, 2.5)); }, (s, i) -> {}),
            held("22_in_the_hand_lamp", 0), held("23_in_the_hand_medallion", 1), held("24_in_the_hand_lily_pad", 2), held("25_in_the_hand_jar", 3), held("26_in_the_hand_trophy", 4),
            new Shot("27_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));       // in creative the other inventory opens

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** The eye at one place, looking at another; both from the wall's corner. */
    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        Vec3 o = Vec3.atLowerCornerOf(O);
        look(server, o.add(eye), o.add(at));
    }

    private static Shot held(String name, int slot) {
        return new Shot(name, 40, 1, 0, CameraType.FIRST_PERSON, true, s -> {
            ServerPlayer p = player(s);
            p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
            List<ItemLike> things = List.of(McSlimeBlocks.LABYRINTH_CAPSULE_LAMP.get(), McSlimeBlocks.LABYRINTH_SWIRL_MEDALLION.get(), McSlimeBlocks.GIANT_LILY_PAD.get(),
                    McSlimeBlocks.TERRARIUM_DISPLAY.get(), McSlimeBlocks.PRISMA_CORE_TROPHY.get());
            for (int i = 0; i < things.size(); i++) p.getInventory().setItem(i, new ItemStack(things.get(i)));
            p.getInventory().setSelectedSlot(slot);
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> mc.player.getInventory().setSelectedSlot(slot));   // the window chooses the slot, not the server
            see(s, new Vec3(10.5, 2.4, 3.0), new Vec3(10.5, 2.6, 0));
        }, (s, i) -> {});
    }

    private static BlockState stone(String name) { return BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(name)).defaultBlockState(); }

    private static void hang(ServerLevel level, BlockPos wall, Direction out, Block thing) {
        level.setBlock(wall.relative(out), thing.defaultBlockState().setValue(LabyrinthWallMountBlock.FACING, out), 3);
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        ServerLevel level = server.overworld();
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        BlockState floor = stone("labyrinth_sky_paving"), wall = stone("labyrinth_lilac_brick");
        for (BlockPos p : BlockPos.betweenClosed(O.offset(-9, -3, -1), O.offset(23, -1, 13))) level.setBlock(p, floor, 2);
        for (BlockPos p : BlockPos.betweenClosed(O.offset(-9, 0, -1), O.offset(23, 5, -1))) level.setBlock(p, wall, 2);
        for (BlockPos p : BlockPos.betweenClosed(O.offset(1, -2, 4), O.offset(9, -1, 11))) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        Block lamp = McSlimeBlocks.LABYRINTH_CAPSULE_LAMP.get(), medallion = McSlimeBlocks.LABYRINTH_SWIRL_MEDALLION.get();
        hang(level, O.offset(1, 2, -1), Direction.SOUTH, lamp);
        hang(level, O.offset(5, 2, -1), Direction.SOUTH, medallion);
        for (int y = 0; y < 4; y++) level.setBlock(POST.above(y), wall, 2);
        for (Direction out : Direction.Plane.HORIZONTAL) {
            hang(level, POST.above(2), out, lamp);
            hang(level, POST.above(1), out, medallion);
        }
        GiantLilyPadBlock.place(level, PAD, McSlimeBlocks.GIANT_LILY_PAD.get(), 3);
        level.setBlock(JAR, McSlimeBlocks.TERRARIUM_DISPLAY.get().defaultBlockState(), 3);
        level.setBlock(JAR_2, McSlimeBlocks.TERRARIUM_DISPLAY.get().defaultBlockState(), 3);
        level.setBlock(TROPHY, McSlimeBlocks.PRISMA_CORE_TROPHY.get().defaultBlockState(), 3);
    }
}
