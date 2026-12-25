package com.pryuan.mcslime.client;

import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=crystal_rock: the four leaning crystals of sheet 78 built of the six steps of labyrinth_crystal_rock, out in the labyrinth's
 * empty sky, the steps side by side as a wall, and the items; then a corner of a hall out of labyrinth_glacier_ice, its right half of the deep one. Pictures crystal_rock_*.png.
 */
final class CrystalRockStage {
    private CrystalRockStage() {}

    private static final BlockPos FOOT = new BlockPos(3600, 120, 3000), WALL = FOOT.offset(-12, 0, 60), ICE = FOOT.offset(-14, 0, -60);

    private static final ShotList SHOTS = new ShotList("crystal_rock_",
            still("go", 59, s -> { build(s); look(s, 5.5, 5.5, 18, 1.8, 7.5, 0); }), still("wait0", 59, s -> {}), still("wait1", 59, s -> {}), still("wait2", 59, s -> {}),
            still("1_crystals", 59, s -> look(s, 5.5, 5.5, 18, 1.8, 7.5, 0)),
            still("2_from_the_left", 40, s -> look(s, -12, 3.5, 11, 1.5, 7.5, 0)),
            still("3_near", 40, s -> look(s, 3.5, 5.0, 8.5, 1.5, 8.0, 0)),
            still("4_from_below", 40, s -> look(s, 6.5, 1.6, 6.5, 2.5, 11, 0)),
            still("5_wall", 59, s -> look(s, 0, 4.0, 69, 0, 4.0, 60)),
            still("6_wall_askew", 40, s -> look(s, -9, 2.6, 64, 3, 4.0, 60)),
            still("7_far", 40, s -> look(s, 16, 9, 40, 1.8, 7.0, 0)),
            still("ice_1_corner", 59, s -> look(s, -8, 3.4, -44, 5, 5.0, -59)),
            still("ice_2_wall", 40, s -> look(s, -1, 6.0, -40, -1, 7.5, -60)),
            still("ice_3_near", 40, s -> look(s, -6, 3.2, -55.5, -4, 4.4, -59)),
            still("ice_4_step", 40, s -> look(s, 7.5, 5.2, -50, 13, 2.6, -57)),
            new Shot("8_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, s -> {
                ServerPlayer p = ShotList.player(s);
                p.setGameMode(GameType.CREATIVE);
                for (int i = 0; i < 6; i++) p.getInventory().setItem(i, new ItemStack(McSlimeItems.LABYRINTH_CRYSTAL_ROCK_ITEMS.get(i).get()));
                p.getInventory().setItem(6, new ItemStack(McSlimeItems.LABYRINTH_GLACIER_ICE_ITEM.get()));
                p.getInventory().setItem(7, new ItemStack(McSlimeItems.LABYRINTH_DEEP_GLACIER_ICE_ITEM.get()));
            }, (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        for (int x = -2; x <= 2; x++) for (int z = -5; z <= 5; z++) {
            level.setChunkForced((FOOT.getX() >> 4) + x, (FOOT.getZ() >> 4) + z, true);
            level.getChunk((FOOT.getX() >> 4) + x, (FOOT.getZ() >> 4) + z);
        }
        Map<BlockPos, Integer> all = new HashMap<>();
        crystal(all, 0, 0, 3.2, 17, 0.22, 0.05, 5.6, 1);
        crystal(all, 6, 2, 2.3, 11, 0.35, 0.10, 4.6, 2);
        crystal(all, -5, 2, 2.4, 9, -0.30, 0.12, 4.2, 3);
        crystal(all, 2, 5, 1.6, 6, 0.10, 0.30, 3.4, 4);
        for (int x = -12; x <= 14; x++) for (int z = -8; z <= 12; z++) level.setBlock(FOOT.offset(x, -1, z), McSlimeBlocks.LABYRINTH_VIOLET_ROCK.get().defaultBlockState(), 3);
        all.forEach((p, step) -> level.setBlock(FOOT.offset(p), McSlimeBlocks.LABYRINTH_CRYSTAL_ROCK.get(step).get().defaultBlockState(), 3));
        for (int x = 0; x < 24; x++) for (int y = 0; y < 8; y++) level.setBlock(WALL.offset(x, y, 0), McSlimeBlocks.LABYRINTH_CRYSTAL_ROCK.get(x / 4).get().defaultBlockState(), 3);
        ice(level);
    }

    /** Two walls of ice that meet, one of them stepping forward as it goes up, a low shelf in front, snow on the ground. */
    private static void ice(ServerLevel level) {
        for (int x = 0; x < 30; x++) for (int z = 0; z < 22; z++) {
            level.setBlock(ICE.offset(x, -1, z), McSlimeBlocks.SR2_SNOW.get().defaultBlockState(), 3);
            for (int y = 0; y < 15; y++) {
                boolean wall = z <= (x < 9 ? y / 5 : 0) || x == 29, shelf = x > 21 && y < 3 && z < 5;
                if (wall || shelf) level.setBlock(ICE.offset(x, y, z), (x < 15 ? McSlimeBlocks.LABYRINTH_GLACIER_ICE : McSlimeBlocks.LABYRINTH_DEEP_GLACIER_ICE).get().defaultBlockState(), 3);
            }
        }
    }

    /** A slanting six-sided crystal that narrows to its tip; its step goes by the height, with a ragged edge between two. */
    private static void crystal(Map<BlockPos, Integer> all, int atX, int atZ, double wide, int high, double leanX, double leanZ, double top, int seed) {
        RandomSource random = RandomSource.create(seed);
        for (int y = 0; y <= high; y++) {
            double cx = atX + leanX * y, cz = atZ + leanZ * y;
            double w = y < high * 0.3 ? wide * Math.min(1, 0.72 + (double) y / high) : wide * Math.min(1, (high - y) / (high * 0.42) + 0.08);
            for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
                double dx = x + Math.floor(cx) - cx + 0.5, dz = z + Math.floor(cz) - cz + 0.5, out = 0;
                for (int side = 0; side < 3; side++) out = Math.max(out, Math.abs(dx * Math.cos(0.26 + side * Math.PI / 3) + dz * Math.sin(0.26 + side * Math.PI / 3)));
                int step = Mth.clamp((int) ((double) y / high * top + random.nextDouble() * 0.55 - 0.2), 0, 5);
                if (out <= w) all.putIfAbsent(new BlockPos(Mth.floor(cx) + x, y, Mth.floor(cz) + z), step);
            }
        }
    }

    /** The player's eye and what it looks at, from the foot of the largest crystal. */
    private static void look(IntegratedServer s, double x, double y, double z, double toX, double toY, double toZ) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SPECTATOR);
        Vec3 eye = Vec3.atBottomCenterOf(FOOT).add(x, y, z), d = Vec3.atBottomCenterOf(FOOT).add(toX, toY, toZ).subtract(eye);
        p.teleportTo(s.getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }
}
