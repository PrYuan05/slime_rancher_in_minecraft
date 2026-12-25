package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GordoSnareBlock;
import com.pryuan.mcslime.block.GordoSnareBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=snare_baits: a snare for every food there is, each with that food on its plate, one picture of each; then all together, by night,
 * from low down along the plates, two films for flicker, and the plate after the food is gone. Pictures snare_baits_*.png.
 */
final class SnareBaitStage {
    private SnareBaitStage() {}

    private static final int GRASS = 120, G = GRASS + 1, COLUMNS = 6, APART = 4;
    private static final List<String> FOODS = SlimeFoodRegistry.foodPaths();

    private static final ShotList SHOTS = new ShotList("snare_baits_", shots());

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot[] shots() {
        List<Shot> all = new ArrayList<>();
        all.add(Shot.late("00_all", 220, s -> { build(s); from(s, 10, 9.5, 17.5, 10, 0, 4); }));
        for (int i = 0; i < FOODS.size(); i++) {
            BlockPos at = place(i);
            all.add(at(String.format("%02d_%s", i + 1, FOODS.get(i)), at, 0.75, 1.15, 1.35, 0.42));
        }
        for (String food : List.of("polaricherry", "phase_lemon", "slime_carrot", "water_lettuce", "ash")) all.add(at("low_" + food, place(FOODS.indexOf(food)), 0.25, 0.42, 1.25, 0.38));
        for (String food : List.of("pogofruit", "turbo_tater", "ash")) all.add(at("side_" + food, place(FOODS.indexOf(food)), 1.45, 0.8, 0.0, 0.42));
        all.add(new Shot("slide_near", 40, 24, 1, CameraType.FIRST_PERSON, false, s -> along(s, 0), SnareBaitStage::along));
        all.add(new Shot("slide_far", 40, 24, 1, CameraType.FIRST_PERSON, false, s -> away(s, 0), SnareBaitStage::away));
        all.add(Shot.late("night", 60, s -> { run(s, "time set 18000"); from(s, 10, 9.5, 17.5, 10, 0, 4); }));
        all.add(at("night_near", place(FOODS.indexOf("mint_mango")), 0.75, 1.15, 1.35, 0.42));
        all.add(Shot.late("gone", 60, s -> { run(s, "time set 6000"); empty(s); from(s, 10, 9.5, 17.5, 10, 0, 4); }));
        return all.toArray(Shot[]::new);
    }

    /** The snares stand in rows of six, the three kinds in turn. */
    private static BlockPos place(int i) { return new BlockPos(i % COLUMNS * APART, G, i / COLUMNS * APART); }

    private static Shot at(String name, BlockPos snare, double right, double up, double out, double height) {
        return new Shot(name, 40, 1, 0, CameraType.FIRST_PERSON, false, s -> {
            Vec3 middle = Vec3.atBottomCenterOf(snare);
            look(s, middle.add(right, up, out), middle.add(0, height, 0));
        }, (s, i) -> {});
    }

    private static void from(IntegratedServer s, double x, double y, double z, double toX, double toY, double toZ) { look(s, new Vec3(x, G + y, z), new Vec3(toX, G + toY, toZ)); }

    private static void along(IntegratedServer s, int i) { from(s, 6 + i * 0.05, 2.0, 7.2, 8 + i * 0.05, 0.2, 2); }

    private static void away(IntegratedServer s, int i) { from(s, 10 + i * 0.05, 7, 26 - i * 0.05, 10, 0, 4); }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.overworld();
        run(s, "gamerule spawn_mobs false");
        run(s, "time set 6000");
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
        for (int x = -1; x <= 2; x++) for (int z = -1; z <= 1; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        for (int x = -12; x <= 32; x++) for (int z = -14; z <= 28; z++) {
            level.setBlock(new BlockPos(x, GRASS - 1, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, GRASS, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        List<GordoSnareBlock> kinds = List.of(McSlimeBlocks.NOVICE_GORDO_SNARE.get(), McSlimeBlocks.ADVANCED_GORDO_SNARE.get(), McSlimeBlocks.MASTER_GORDO_SNARE.get());
        for (int i = 0; i < FOODS.size(); i++) {
            level.setBlock(place(i), kinds.get(i % 3).defaultBlockState().setValue(GordoSnareBlock.BAITED, true), Block.UPDATE_ALL);
            if (level.getBlockEntity(place(i)) instanceof GordoSnareBlockEntity snare) snare.bait(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(FOODS.get(i))), level.getGameTime() + 72000);
        }
        player(s).setGameMode(GameType.SPECTATOR);
        McSlimeMod.LOGGER.info("[SHOTS] foods: {}", FOODS);
    }

    /** The first row springs (a Gordo comes, or the food is gone for nothing), the second is broken, the third keeps its food. */
    private static void empty(IntegratedServer s) {
        ServerLevel level = s.overworld();
        for (int i = 0; i < COLUMNS; i++) {
            if (level.getBlockEntity(place(i)) instanceof GordoSnareBlockEntity snare) snare.spring(level);
            level.destroyBlock(place(i + COLUMNS), false);
        }
    }
}
