package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthRoundCornerBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.List;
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
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=corner_slab: the round platform's low wall of sheet 92, high over the overworld, its coping of plain slabs with the round corner slab at
 * the turns; then the four ways the slab stands, and the slab in the hand. Pictures corner_slab_*.png.
 */
final class CornerSlabStage {
    private CornerSlabStage() {}

    private static final BlockPos WALL = new BlockPos(0, 200, 90), FOUR = new BlockPos(0, 200, 120);

    private static final ShotList SHOTS = new ShotList("corner_slab_",
            still("go", 59, s -> { build(s); look(s, WALL, 5.2, 3.8, 7.2, 0.5, 0.3, 0.5); }), still("wait", 60, s -> {}),
            still("01_whole", 60, s -> look(s, WALL, 5.2, 3.8, 7.2, 0.5, 0.3, 0.5)),
            still("02_near", 40, s -> look(s, WALL, 4.7, 2.3, 6.1, 3.0, 0.9, 3.6)),
            still("03_close", 40, s -> look(s, WALL, 4.55, 1.7, 5.2, 3.4, 1.15, 4.0)),
            still("04_from_within", 40, s -> look(s, WALL, 0.3, 2.2, 0.5, 3.4, 0.9, 3.6)),
            still("05_from_below", 40, s -> look(s, WALL, 5.5, 0.5, 6.1, 3.4, 1.2, 3.8)),
            still("06_from_above", 40, s -> look(s, WALL, 0.5, 9.0, 0.52, 0.5, 0, 0.5)),
            still("07_8_blocks_a", 40, s -> look(s, WALL, 8.0, 1.62, 9.6, 2.6, 0.9, 3.2)),
            still("08_8_blocks_b", 40, s -> look(s, WALL, 8.1, 1.62, 9.7, 2.6, 0.9, 3.2)),
            still("09_four_ways", 60, s -> look(s, FOUR, 0.5, 2.9, 4.6, 0.5, 0.2, 0.4)),
            new Shot("10_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { hold(s); look(s, WALL, 4.7, 2.3, 6.1, 3.0, 0.9, 3.6); }, (s, i) -> {}),
            new Shot("11_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, s -> ShotList.player(s).setGameMode(GameType.CREATIVE), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static boolean within(int x, int z) { return x * x + z * z < 4.6 * 4.6; }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.overworld();
        ShotList.run(s, "time set noon");
        ShotList.run(s, "gamerule spawn_mobs false");
        SlimeWeatherManager.applyWeather(s.overworld(), SlimeWeatherType.CLEAR, 72000);   // no storm over the pictures
        BlockState paving = McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState();
        for (BlockPos c : List.of(WALL, FOUR)) for (BlockPos p : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, -1, 9))) level.setBlock(p, paving, 2);
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            if (!within(x, z) || within(x + 1, z) && within(x - 1, z) && within(x, z + 1) && within(x, z - 1)) continue;
            Direction round = null;
            int free = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {    // the corner north of east is "north", and so on round
                Direction e = d.getClockWise();
                if (!within(x + d.getStepX(), z + d.getStepZ()) && !within(x + e.getStepX(), z + e.getStepZ())) { round = d; free++; }
            }
            boolean corner = free == 1;
            level.setBlock(WALL.offset(x, 0, z), corner ? turned("labyrinth_sky_round_corner", round) : of("labyrinth_sky_smooth").defaultBlockState(), 2);
            level.setBlock(WALL.offset(x, 1, z), corner ? turned("labyrinth_sky_round_corner_slab", round) : of("labyrinth_sky_smooth_slab").defaultBlockState(), 2);
        }
        int at = -4;
        for (Direction d : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) { level.setBlock(FOUR.offset(at, 0, 0), turned("labyrinth_sky_round_corner_slab", d), 2); at += 3; }
    }

    private static Block of(String name) { return BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(name)); }

    private static BlockState turned(String name, Direction way) { return of(name).defaultBlockState().setValue(LabyrinthRoundCornerBlock.FACING, way); }

    private static void hold(IntegratedServer s) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().mayfly = true;
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        int slot = 0;
        for (String name : List.of("labyrinth_sky_round_corner_slab", "labyrinth_sky_round_corner", "labyrinth_sky_smooth_slab", "labyrinth_sky_smooth")) {
            p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
        }
        p.getInventory().setSelectedSlot(0);
    }

    /** The eye and what it looks at, in blocks from a place's corner: along x, up, along z. */
    private static void look(IntegratedServer s, BlockPos of, double x, double y, double z, double atX, double atY, double atZ) {
        ServerPlayer p = ShotList.player(s);
        if (p.gameMode() != GameType.SURVIVAL) p.setGameMode(GameType.SPECTATOR);
        Vec3 corner = Vec3.atLowerCornerOf(of);
        ShotList.look(s, corner.add(x, y, z), corner.add(atX, atY, atZ));
    }
}
