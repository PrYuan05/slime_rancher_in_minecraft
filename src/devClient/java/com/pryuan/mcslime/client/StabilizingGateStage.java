package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=stabilizing_gate: the walk-through stabilizing gate before a wall of the Sky zone, from the same places as in sheet 63, and
 * another in a dark hall. Pictures stabilizing_gate_*.png, films stabilizing_gate_film_*_000.png …
 */
final class StabilizingGateStage {
    private StabilizingGateStage() {}

    /** The middles of the two gates; both have their front to the south. */
    private static final BlockPos DAY = new BlockPos(0, 100, 0), DARK = new BlockPos(60, 100, 0);

    private static final ShotList SHOTS = new ShotList("stabilizing_gate_",
            Shot.late("01_askew", 200, s -> { build(s); see(s, DAY, 4.1, 3.4, 8.9, 0, 2.7, 0); }),
            new Shot("02_near", s -> see(s, DAY, -2.1, 2.7, 4.9, 0.1, 2.2, 0)),
            new Shot("03_front", s -> see(s, DAY, 0, 2.6, 8, 0, 2.7, 0)),
            new Shot("04_front_a_step_on", s -> see(s, DAY, 0.1, 2.7, 8.1, 0, 2.7, 0)),
            new Shot("05_side", s -> see(s, DAY, 8.2, 2.4, 1.2, 0, 2.2, 0)),
            new Shot("06_behind", s -> see(s, DAY, -4.2, 2.6, -5.4, 0, 2.6, 0)),
            new Shot("07_from_above", s -> see(s, DAY, 3.2, 8.4, 5.6, 0, 1.6, 0)),
            new Shot("08_before_the_step", s -> see(s, DAY, 0, 1.62, 3.4, 0, 2.2, 0)),
            new Shot("09_in_the_ring", s -> see(s, DAY, 0, 1.13 + 1.62, 0.9, 1.6, 2.4, -0.3)),
            new Shot("10_the_ring_from_near", s -> see(s, DAY, 2.2, 3.4, 2.2, 1.7, 3.9, 0)),
            new Shot("11_the_roller_from_near", s -> see(s, DAY, 1.2, 1.9, 4.0, 1.0, 0.7, 1.4)),
            Shot.late("12_improved_transparency", 60, s -> { improved(true); see(s, DAY, 4.1, 3.4, 8.9, 0, 2.7, 0); }),
            Shot.late("13_night", 60, s -> { improved(false); run(s, "time set 18000"); see(s, DAY, 4.1, 3.4, 8.9, 0, 2.7, 0); }),
            Shot.late("14_dark_hall", 100, s -> see(s, DARK, -3.6, 2.6, 7.4, 0, 2.6, 0)),
            new Shot("15_dark_hall_near", s -> see(s, DARK, 1.4, 1.9, 4.2, 0, 2.4, 0)),
            new Shot("film_1_turns", 100, 120, 3, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); see(s, DAY, 3.0, 2.9, 7.0, 0, 2.6, 0); }, (s, i) -> {}),
            new Shot("film_2_walks_through", 25, 96, 1, CameraType.FIRST_PERSON, false, s -> walk(s, 0), StabilizingGateStage::walk),
            new Shot("film_3_thrown_through", 25, 80, 1, CameraType.FIRST_PERSON, false, s -> see(s, DAY, 6.4, 3.0, 5.0, 0.4, 2.2, -0.6), (s, i) -> {
                if (i % 20 == 4) thrown(s);
            }),
            new Shot("16_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> {
                player(s).getInventory().setItem(0, new ItemStack(McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get()));
                see(s, DAY, 0, 2.6, 8, 0, 2.7, 0);
            }, (s, i) -> {}),
            new Shot("17_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** The eye so far right of a gate's middle, over the floor and before it, looking at another such place. */
    private static void see(IntegratedServer s, BlockPos gate, double x, double y, double z, double atX, double atY, double atZ) {
        Vec3 o = Vec3.atBottomCenterOf(gate);
        look(s, o.add(x, y, z), o.add(atX, atY, atZ));
    }

    /** Frame {@code i} of the way over the rollers and through the ring, with the feet where the steps carry them. */
    private static void walk(IntegratedServer s, int i) {
        double z = 5.2 - 0.1 * i, out = Math.abs(z), feet = out > 2.6 ? 0 : out > 2.2 ? 0.5 : out > 1.9 ? 0.81 : out > 0.9 ? 1 : 1.19;
        see(s, DAY, 0, feet + 1.62, z, 0, 2.5, z - 6);
    }

    private static void thrown(IntegratedServer s) {
        ServerLevel level = s.overworld();
        ItemStack plort = new ItemStack(McSlimeItems.PINK_PLORT.get());
        PrismaDisruptionManager.markUnstable(plort, level.getGameTime());
        ItemEntity e = new ItemEntity(level, 0.5, 102.4, 5.5, plort);
        e.setDeltaMovement(0, 0.16, -0.5);
        e.setPickUpDelay(400);
        level.addFreshEntity(e);
    }

    private static void improved(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.options.improvedTransparency().set(on));
    }

    private static void build(IntegratedServer s) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(s, c);
        player(s).setGameMode(GameType.CREATIVE);
        player(s).getInventory().clearContent();
        ServerLevel level = s.overworld();
        for (int x = -14; x <= 14; x++) for (int z = -9; z <= 14; z++) {
            put(level, new BlockPos(x, 99, z), Math.abs(x) <= 5 ? McSlimeBlocks.LABYRINTH_SKY_PAVING.get() : McSlimeBlocks.LABYRINTH_TEAL_MOSS.get());
            if (z < -7) for (int y = 100; y < 109; y++) put(level, new BlockPos(x, y, z), y == 100 || y == 108 ? McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get() : McSlimeBlocks.LABYRINTH_SKY_ASHLAR.get());
        }
        for (int x = -10; x <= 10; x++) for (int z = -8; z <= 11; z++) for (int y = 99; y <= 109; y++) {
            if (y == 99 || y == 109 || Math.abs(x) == 10 || z == -8 || z == 11) put(level, DARK.offset(x, y - 100, z), (y == 99 ? McSlimeBlocks.LABYRINTH_SKY_PAVING : McSlimeBlocks.LABYRINTH_WINE_BRICK).get());
        }
        for (BlockPos p : List.of(DAY, DARK)) McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get().cells(p, Direction.SOUTH).forEach((q, is) -> level.setBlock(q, is, 3));
    }

    private static void put(ServerLevel level, BlockPos at, Block what) {
        level.setBlock(at, what.defaultBlockState(), 2);
    }
}
