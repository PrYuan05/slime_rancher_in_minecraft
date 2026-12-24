package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=beam_devices: the light puzzle's emitter, projector and receiver, close: lit and unlit, at all eight turns, aimed up, by day
 * and by night, in the hand and in the inventory; and two projectors that light up and go out again. Pictures beam_devices_*.png, the film
 * beam_devices_film_*_000.png … ({@code radiant_beam} is the stage for the beams themselves.)
 */
final class BeamDevicesStage {
    private BeamDevicesStage() {}

    private static final BlockPos O = new BlockPos(0, 150, 0);
    /**
     * Lane 1: an emitter, a projector straight behind it, one that turns the light aside, a receiver that gets it. Lane 2, without light: a row of
     * eight projectors, one for every turn, and a receiver. Lane 3: an emitter and a projector aimed up.
     */
    private static final BlockPos EMITTER = O, STRAIGHT = O.east(5), CORNER = O.east(10), RECEIVER = CORNER.south(5), ROW = O.offset(-4, 0, -6), DARK = ROW.east(17),
            LIFT = O.offset(0, 0, 9), UP = LIFT.east(5);
    private static final BlockState SHINING = McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.EAST);

    private static final ShotList SHOTS = new ShotList("beam_devices_",
            Shot.late("01_puzzle", 160, s -> { build(s); see(s, new Vec3(4.0, 4.4, 8.0), new Vec3(6.5, 1.0, 0.5)); }),
            new Shot("02_emitter_front", s -> see(s, new Vec3(3.4, 1.9, 1.6), new Vec3(0.5, 1.4, 0.5))),
            new Shot("03_emitter_side", s -> see(s, new Vec3(-0.9, 2.2, 3.4), new Vec3(0.5, 1.2, 0.5))),
            new Shot("04_emitter_back", s -> see(s, new Vec3(-2.6, 2.4, -0.6), new Vec3(0.5, 1.2, 0.5))),
            new Shot("05_projector_lit_ball", s -> see(s, new Vec3(3.2, 2.2, 2.6), new Vec3(5.5, 1.4, 0.5))),
            new Shot("06_projector_lit_dish", s -> see(s, new Vec3(7.8, 2.2, 2.4), new Vec3(5.5, 1.4, 0.5))),
            new Shot("07_corner", s -> see(s, new Vec3(8.0, 2.6, 3.4), new Vec3(10.5, 1.4, 0.8))),
            new Shot("08_receiver_lit", s -> see(s, new Vec3(8.2, 2.0, 7.4), new Vec3(10.5, 1.2, 5.5))),
            new Shot("09_projectors_unlit", s -> see(s, new Vec3(3.6, 3.6, -1.4), new Vec3(3.6, 0.9, -5.5))),
            new Shot("10_projector_unlit_ball", s -> see(s, new Vec3(-2.3, 2.3, -7.8), new Vec3(-3.5, 1.4, -5.5))),
            new Shot("11_receiver_unlit", s -> see(s, new Vec3(11.6, 2.0, -3.4), new Vec3(13.5, 1.2, -5.5))),
            new Shot("12_aimed_up", s -> see(s, new Vec3(3.2, 2.6, 12.4), new Vec3(5.3, 1.6, 9.5))),
            new Shot("13_aimed_up_from_above", s -> see(s, new Vec3(3.8, 4.0, 11.4), new Vec3(5.5, 1.8, 9.5))),
            new Shot("14_8_blocks_a", s -> see(s, new Vec3(5.6, 2.4, 8.5), new Vec3(5.5, 1.2, 0.5))),
            new Shot("15_8_blocks_b", s -> see(s, new Vec3(5.7, 2.4, 8.6), new Vec3(5.6, 1.2, 0.5))),
            new Shot("16_night_puzzle", s -> { run(s, "time set 18000"); see(s, new Vec3(4.0, 4.4, 8.0), new Vec3(6.5, 1.0, 0.5)); }),
            new Shot("17_night_emitter", s -> see(s, new Vec3(3.4, 1.9, 1.6), new Vec3(0.5, 1.4, 0.5))),
            new Shot("18_night_unlit", s -> see(s, new Vec3(3.6, 3.6, -1.4), new Vec3(3.6, 0.9, -5.5))),
            // the emitter is put down at the fourth picture and taken away at the fifteenth: gold within a quarter of a second, red again within three quarters
            new Shot("film_1_lights_up", 60, 30, 2, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); put(s, EMITTER, null); see(s, new Vec3(3.0, 3.0, 4.6), new Vec3(7.4, 1.2, 0.5)); }, (s, i) -> {
                if (i == 3) put(s, EMITTER, SHINING);
                if (i == 14) put(s, EMITTER, null);
            }),
            new Shot("19_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { hold(s); see(s, new Vec3(3.6, 2.6, -1.4), new Vec3(3.6, 1.6, -5.5)); }, (s, i) -> {}),
            new Shot("20_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));       // in creative the other inventory opens

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** The eye at one place, looking at another; both from the emitter's corner. */
    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        Vec3 o = Vec3.atLowerCornerOf(O);
        look(server, o.add(eye), o.add(at));
    }

    private static BlockState projector(Direction facing, boolean diagonal, boolean up) {
        return McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, facing)
                .setValue(RadiantProjectorBlock.DIAGONAL, diagonal).setValue(RadiantProjectorBlock.AIM_UP, up);
    }

    /** A device there, or none. */
    private static void put(IntegratedServer server, BlockPos at, BlockState device) {
        ServerLevel level = server.overworld();
        if (device == null) level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, device == null ? Blocks.AIR.defaultBlockState() : device, 3);
    }

    private static void hold(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        p.getInventory().setItem(0, new ItemStack(McSlimeBlocks.RADIANT_PROJECTOR.get()));
        p.getInventory().setItem(1, new ItemStack(McSlimeBlocks.LIGHT_SOURCE.get()));
        p.getInventory().setItem(2, new ItemStack(McSlimeBlocks.LIGHT_ORB.get()));
        p.getInventory().setSelectedSlot(0);
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        BlockState floor = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id("labyrinth_sky_paving")).defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(O.offset(-8, -1, -10), O.offset(18, -1, 14))) level.setBlock(p, floor, 2);
        put(server, STRAIGHT, projector(Direction.EAST, false, false));
        put(server, CORNER, projector(Direction.SOUTH, false, false));
        put(server, RECEIVER, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        for (int i = 0; i < 8; i++) put(server, ROW.east(2 * i), projector(Direction.from2DDataValue(i / 2), i % 2 == 1, false));
        put(server, DARK, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        put(server, UP, projector(Direction.EAST, false, true));
        put(server, EMITTER, SHINING);
        put(server, LIFT, SHINING);
    }
}
