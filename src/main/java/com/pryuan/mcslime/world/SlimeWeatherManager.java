package com.pryuan.mcslime.world;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Ticks SR2 dynamic weather events on the Overworld every 20 ticks (zero TPS spike):
 * - POLLEN_STORM: golden pollen particles + accelerates nearby crop growth
 * - THUNDER_CYCLONE: wind/spark particles + periodically condenses Lightning Mote / Storm Glass
 * - AURORA_BREEZE: dream particles + calms agitated slimes + periodically condenses Dream Bubble
 */
public final class SlimeWeatherManager {
    private SlimeWeatherManager() {}

    public static void tick(ServerLevel level) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        if (level.getGameTime() % 20L != 0L) return;

        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(level);
        RandomSource rng = level.getRandom();
        if (data.advance(20)) {
            SlimeWeatherType next = pickNextWeather(data.getCurrentWeather(), rng);
            int duration = next == SlimeWeatherType.CLEAR ? 8400 + rng.nextInt(4800) : 3600 + rng.nextInt(2400);
            data.setWeather(next, duration);
            if (next != SlimeWeatherType.CLEAR) {
                Component msg = Component.translatable("message.mcslime.weather." + next.getId());
                for (ServerPlayer sp : level.players()) {
                    sp.sendOverlayMessage(msg);
                }
            }
        }

        SlimeWeatherType weather = data.getCurrentWeather();
        if (weather == SlimeWeatherType.CLEAR || level.players().isEmpty()) return;

        for (ServerPlayer sp : level.players()) {
            switch (weather) {
                case POLLEN_STORM -> tickPollenAround(level, sp, rng);
                case THUNDER_CYCLONE -> tickStormAround(level, sp, rng);
                case AURORA_BREEZE -> tickAuroraAround(level, sp, rng);
                default -> {}
            }
        }
    }

    public static SlimeWeatherType pickNextWeather(SlimeWeatherType current, RandomSource rng) {
        if (current != SlimeWeatherType.CLEAR) return SlimeWeatherType.CLEAR;
        return switch (rng.nextInt(3)) {
            case 0 -> SlimeWeatherType.POLLEN_STORM;
            case 1 -> SlimeWeatherType.THUNDER_CYCLONE;
            default -> SlimeWeatherType.AURORA_BREEZE;
        };
    }

    private static void tickPollenAround(ServerLevel level, ServerPlayer sp, RandomSource rng) {
        level.sendParticles(McSlimeParticles.PETAL.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 14.0,
                sp.getY() + 2.5 + rng.nextDouble() * 3.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 14.0,
                4, 2.0, 1.0, 2.0, 0.02);

        if (rng.nextInt(3) == 0) {
            BlockPos p = sp.blockPosition().offset(rng.nextInt(13) - 6, rng.nextInt(5) - 2, rng.nextInt(13) - 6);
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof BonemealableBlock growable
                    && growable.isValidBonemealTarget(level, p, st, net.minecraft.world.level.block.BonemealSource.MOB)) {
                growable.performBonemeal(level, rng, p, st, net.minecraft.world.level.block.BonemealSource.MOB);
            }
        }
    }

    private static void tickStormAround(ServerLevel level, ServerPlayer sp, RandomSource rng) {
        level.sendParticles(McSlimeParticles.WIND.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 16.0,
                sp.getY() + 2.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 16.0,
                5, 2.5, 1.0, 2.5, 0.08);

        // ~every 18 seconds per player, condense a Lightning Mote or Storm Glass nearby
        if (rng.nextInt(18) == 0) {
            int dx = rng.nextInt(15) - 7;
            int dz = rng.nextInt(15) - 7;
            int x = sp.getBlockX() + dx;
            int z = sp.getBlockZ() + dz;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Item drop = rng.nextBoolean() ? McSlimeItems.LIGHTNING_MOTE.get() : McSlimeItems.STORM_GLASS.get();
            level.addFreshEntity(new ItemEntity(level, x + 0.5, y + 0.5, z + 0.5, new ItemStack(drop)));
            level.sendParticles(McSlimeParticles.SPARK.get(), x + 0.5, y + 0.6, z + 0.5, 10, 0.3, 0.3, 0.3, 0.06);
        }
    }

    private static void tickAuroraAround(ServerLevel level, ServerPlayer sp, RandomSource rng) {
        level.sendParticles(McSlimeParticles.DREAM.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 16.0,
                sp.getY() + 2.5 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 16.0,
                5, 2.5, 1.2, 2.5, 0.02);

        AABB box = sp.getBoundingBox().inflate(24.0D, 8.0D, 24.0D);
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, box)) {
            slime.calmDown(10);
        }

        if (rng.nextInt(22) == 0) {
            int x = sp.getBlockX() + rng.nextInt(15) - 7;
            int z = sp.getBlockZ() + rng.nextInt(15) - 7;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            level.addFreshEntity(new ItemEntity(level, x + 0.5, y + 0.5, z + 0.5,
                    new ItemStack(McSlimeItems.DREAM_BUBBLE.get())));
        }
    }
}
