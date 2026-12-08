package com.pryuan.mcslime.world;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ticks SR2 dynamic weather events on the Overworld:
 * - Natural triggers: cycles automatically when remainingTicks reaches 0 (CLEAR -> active weather -> CLEAR).
 * - Manual triggers: /mcslime weather <clear|pollen|storm|aurora|slimefall> (with Tab completion).
 * - Visual/gameplay effects: dense 4-tick particles, ambient SFX, wind push, visual lightning strikes,
 *   client HUD weather thumbnail + end-only countdown, crop acceleration, and weather-matched slime spawning.
 */
public final class SlimeWeatherManager {
    private static final int[] SLIMEFALL_GOO_COLORS = {
            0xFFFF7AA8, // Pink
            0xFF5CE1E6, // Puddle / Angler cyan
            0xFFFFB347, // Honey amber
            0xFFB89BFF  // Starlight lavender
    };

    private SlimeWeatherManager() {}

    public static void applyWeather(ServerLevel level, SlimeWeatherType type, int durationTicks) {
        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(level);
        data.setWeather(type, durationTicks);
        announceWeather(level, data.getCurrentWeather());
        syncWeatherHud(level, data);
    }

    public static void syncToPlayer(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) {
            McSlimeNetwork.syncWeatherToPlayer(sp, SlimeWeatherType.CLEAR.getId(), 0);
            return;
        }
        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(sl);
        McSlimeNetwork.syncWeatherToPlayer(sp, data.getCurrentWeather().getId(), data.getRemainingTicks());
    }

    private static void announceWeather(ServerLevel level, SlimeWeatherType weather) {
        if (weather == SlimeWeatherType.CLEAR) return;
        Component msg = Component.translatable("message.mcslime.weather." + weather.getId());
        for (ServerPlayer sp : level.players()) {
            sp.sendOverlayMessage(msg);
        }
    }

    private static void syncWeatherHud(ServerLevel level, SlimeWeatherSavedData data) {
        if (level.players().isEmpty()) return;
        McSlimeNetwork.syncWeather(level, data.getCurrentWeather().getId(), data.getRemainingTicks());
    }

    public static void tick(ServerLevel level) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        long gameTime = level.getGameTime();
        if (gameTime % 4L != 0L) return;

        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(level);
        RandomSource rng = level.getRandom();
        boolean everySecond = (gameTime % 20L == 0L);

        if (everySecond) {
            if (data.advance(20)) {
                SlimeWeatherType next = pickNextWeather(data.getCurrentWeather(), rng);
                int duration = next == SlimeWeatherType.CLEAR ? 8400 + rng.nextInt(4800) : 3600 + rng.nextInt(2400);
                data.setWeather(next, duration);
                announceWeather(level, next);
            }
            syncWeatherHud(level, data);
        }

        SlimeWeatherType weather = data.getCurrentWeather();
        if (weather == SlimeWeatherType.CLEAR || level.players().isEmpty()) return;

        for (ServerPlayer sp : level.players()) {
            switch (weather) {
                case POLLEN_STORM -> tickPollenAround(level, sp, rng, everySecond);
                case THUNDER_CYCLONE -> tickStormAround(level, sp, rng, everySecond);
                case AURORA_BREEZE -> tickAuroraAround(level, sp, rng, everySecond);
                case SLIMEFALL -> tickSlimefallAround(level, sp, rng, everySecond);
                default -> {}
            }
        }
    }

    public static SlimeWeatherType pickNextWeather(SlimeWeatherType current, RandomSource rng) {
        if (current != SlimeWeatherType.CLEAR) return SlimeWeatherType.CLEAR;
        return switch (rng.nextInt(4)) {
            case 0 -> SlimeWeatherType.POLLEN_STORM;
            case 1 -> SlimeWeatherType.THUNDER_CYCLONE;
            case 2 -> SlimeWeatherType.AURORA_BREEZE;
            default -> SlimeWeatherType.SLIMEFALL;
        };
    }

    /** Wiki-accurate Slimefall species table per Rainbow Island biome. */
    public static SlimeSpecies pickSlimefallSpecies(ResourceKey<Biome> biomeKey, RandomSource rng) {
        if (RainbowIslandBiomes.EMBER_VALLEY_BASIN.equals(biomeKey)
                || RainbowIslandBiomes.EMBER_VALLEY_VOLCANO.equals(biomeKey)) {
            return rng.nextBoolean() ? SlimeSpecies.TABBY : SlimeSpecies.ROCK;
        }
        if (RainbowIslandBiomes.STARLIGHT_STRAND_BLUE.equals(biomeKey)
                || RainbowIslandBiomes.STARLIGHT_STRAND_PINK.equals(biomeKey)) {
            return rng.nextBoolean() ? SlimeSpecies.ANGLER : SlimeSpecies.HONEY;
        }
        if (RainbowIslandBiomes.POWDERFALL_BLUFFS.equals(biomeKey)) {
            return rng.nextBoolean() ? SlimeSpecies.COTTON : SlimeSpecies.SABER;
        }
        return SlimeSpecies.PINK;
    }

    private static void spawnWeatherSlime(ServerLevel level, ServerPlayer sp, SlimeSpecies species, RandomSource rng, boolean fromSky) {
        EntityType<BaseSlimeEntity> type = McSlimeEntities.getSlimeType(species);
        if (type == null) return;
        int nearbySame = level.getEntitiesOfClass(BaseSlimeEntity.class, sp.getBoundingBox().inflate(48.0D),
                e -> e.getSpecies() == species).size();
        if (nearbySame >= (fromSky ? 8 : 3)) return;

        int x;
        int z;
        if (fromSky) {
            // Bias in front of player's gaze so falling slimes are clearly visible in the sky
            Vec3 look = sp.getLookAngle();
            double len = Math.hypot(look.x, look.z);
            double fx = len > 0.05 ? look.x / len : 0.0;
            double fz = len > 0.05 ? look.z / len : 1.0;
            double rx = -fz;
            double rz = fx;
            double aheadDist = 7.0 + rng.nextDouble() * 10.0;
            double sideDist = (rng.nextDouble() - 0.5) * 14.0;
            x = (int) Math.floor(sp.getX() + fx * aheadDist + rx * sideDist);
            z = (int) Math.floor(sp.getZ() + fz * aheadDist + rz * sideDist);
        } else {
            int dx = (rng.nextBoolean() ? 1 : -1) * (8 + rng.nextInt(14));
            int dz = (rng.nextBoolean() ? 1 : -1) * (8 + rng.nextInt(14));
            x = sp.getBlockX() + dx;
            z = sp.getBlockZ() + dz;
        }
        if (!level.hasChunkAt(new BlockPos(x, 0, z))) return;
        int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (surfY <= level.getMinY() + 2) return;
        double spawnY = fromSky ? (surfY + 22.0 + rng.nextDouble() * 6.0) : (surfY + 0.1);
        BaseSlimeEntity slime = type.create(level, EntitySpawnReason.EVENT);
        if (slime == null) return;
        slime.snapTo(x + 0.5, spawnY, z + 0.5, rng.nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(slime)) return;
        if (fromSky) {
            slime.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 180, 0, false, false));
            slime.fallDistance = 0.0F;
            slime.setDeltaMovement(0.0, -0.05, 0.0);
            int gooColor = SLIMEFALL_GOO_COLORS[rng.nextInt(SLIMEFALL_GOO_COLORS.length)];
            level.sendParticles(ColorParticleOption.create(McSlimeParticles.GOO.get(), gooColor),
                    x + 0.5, spawnY + 0.3, z + 0.5, 14, 0.6, 0.6, 0.6, 0.05);
            level.sendParticles(McSlimeParticles.WATER_SPRAY.get(),
                    x + 0.5, spawnY + 0.3, z + 0.5, 8, 0.5, 0.4, 0.5, 0.04);
        } else if (species == SlimeSpecies.DERVISH) {
            slime.setDeltaMovement((rng.nextDouble() - 0.5) * 0.25, 0.35, (rng.nextDouble() - 0.5) * 0.25);
        }
        level.addFreshEntity(slime);
    }

    private static void tickPollenAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond) {
        for (int i = 0; i < 3; i++) {
            level.sendParticles(McSlimeParticles.PETAL.get(),
                    sp.getX() + (rng.nextDouble() - 0.5) * 18.0,
                    sp.getY() + 1.5 + rng.nextDouble() * 5.0,
                    sp.getZ() + (rng.nextDouble() - 0.5) * 18.0,
                    4, 2.5, 1.2, 2.5, 0.03);
        }
        level.sendParticles(McSlimeParticles.HONEY_DRIP.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 14.0,
                sp.getY() + 2.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 14.0,
                2, 2.0, 1.0, 2.0, 0.01);

        if (!everySecond) return;

        if (rng.nextInt(8) == 0) {
            level.playSound(null, sp.blockPosition(), McSlimeSounds.SLIME_TANGLE_AURA.get(), SoundSource.AMBIENT, 0.35F, 1.05F);
        }

        if (rng.nextInt(3) == 0) {
            BlockPos p = sp.blockPosition().offset(rng.nextInt(13) - 6, rng.nextInt(5) - 2, rng.nextInt(13) - 6);
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof BonemealableBlock growable
                    && growable.isValidBonemealTarget(level, p, st, net.minecraft.world.level.block.BonemealSource.MOB)) {
                growable.performBonemeal(level, rng, p, st, net.minecraft.world.level.block.BonemealSource.MOB);
                level.sendParticles(McSlimeParticles.GLOW.get(), p.getX() + 0.5, p.getY() + 0.7, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
            }
        }

        // Level 3 Pollen / Vine Tangle spawns Tangle Slimes
        if (rng.nextInt(14) == 0) {
            spawnWeatherSlime(level, sp, SlimeSpecies.TANGLE, rng, false);
        }
    }

    private static void tickStormAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond) {
        for (int i = 0; i < 3; i++) {
            level.sendParticles(McSlimeParticles.WIND.get(),
                    sp.getX() + (rng.nextDouble() - 0.5) * 20.0,
                    sp.getY() + 1.5 + rng.nextDouble() * 5.0,
                    sp.getZ() + (rng.nextDouble() - 0.5) * 20.0,
                    5, 3.0, 1.5, 3.0, 0.14);
        }
        level.sendParticles(McSlimeParticles.SPARK.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 18.0,
                sp.getY() + 4.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 18.0,
                2, 2.0, 1.0, 2.0, 0.08);

        if (!everySecond) return;

        if (rng.nextInt(6) == 0) {
            level.playSound(null, sp.blockPosition(), McSlimeSounds.SLIME_DERVISH_CYCLONE.get(), SoundSource.AMBIENT, 0.4F, 0.9F + rng.nextFloat() * 0.2F);
        }

        // Wind gusts gently push nearby slimes & dropped items
        double windAngle = (level.getGameTime() * 0.01) % (Math.PI * 2.0);
        double wx = Math.cos(windAngle) * 0.08;
        double wz = Math.sin(windAngle) * 0.08;
        AABB windBox = sp.getBoundingBox().inflate(18.0D, 6.0D, 18.0D);
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, windBox)) {
            slime.push(wx, 0.02, wz);
        }

        // ~every 18 seconds per player, strike visual lightning & condense a Lightning Mote or Storm Glass nearby
        if (rng.nextInt(18) == 0) {
            int dx = rng.nextInt(15) - 7;
            int dz = rng.nextInt(15) - 7;
            int x = sp.getBlockX() + dx;
            int z = sp.getBlockZ() + dz;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            @SuppressWarnings("unchecked")
            EntityType<LightningBolt> boltType = (EntityType<LightningBolt>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getValue(net.minecraft.resources.Identifier.withDefaultNamespace("lightning_bolt"));
            LightningBolt bolt = boltType != null ? boltType.create(level, EntitySpawnReason.EVENT) : null;
            if (bolt != null) {
                bolt.setVisualOnly(true);
                bolt.snapTo(x + 0.5, y, z + 0.5);
                level.addFreshEntity(bolt);
            }
            Item drop = rng.nextBoolean() ? McSlimeItems.LIGHTNING_MOTE.get() : McSlimeItems.STORM_GLASS.get();
            level.addFreshEntity(new ItemEntity(level, x + 0.5, y + 0.5, z + 0.5, new ItemStack(drop)));
            level.sendParticles(McSlimeParticles.SPARK.get(), x + 0.5, y + 0.6, z + 0.5, 16, 0.5, 0.5, 0.5, 0.08);
            level.sendParticles(McSlimeParticles.SHOCKWAVE.get(), x + 0.5, y + 0.2, z + 0.5, 4, 0.4, 0.1, 0.4, 0.05);
        }

        // Peak Cyclone spawns Dervish Slimes
        if (rng.nextInt(14) == 0) {
            spawnWeatherSlime(level, sp, SlimeSpecies.DERVISH, rng, false);
        }
    }

    private static void tickAuroraAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond) {
        for (int i = 0; i < 3; i++) {
            level.sendParticles(McSlimeParticles.DREAM.get(),
                    sp.getX() + (rng.nextDouble() - 0.5) * 18.0,
                    sp.getY() + 2.0 + rng.nextDouble() * 5.0,
                    sp.getZ() + (rng.nextDouble() - 0.5) * 18.0,
                    4, 2.5, 1.2, 2.5, 0.03);
        }
        level.sendParticles(McSlimeParticles.WISP.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 16.0,
                sp.getY() + 3.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 16.0,
                2, 2.0, 1.0, 2.0, 0.02);

        if (!everySecond) return;

        if (rng.nextInt(8) == 0) {
            level.playSound(null, sp.blockPosition(), McSlimeSounds.SLIME_AURA_SHIMMER.get(), SoundSource.AMBIENT, 0.35F, 1.0F);
        }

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
            level.sendParticles(McSlimeParticles.GLOW.get(), x + 0.5, y + 0.6, z + 0.5, 10, 0.4, 0.4, 0.4, 0.04);
        }
    }

    private static void tickSlimefallAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond) {
        int gooColor = SLIMEFALL_GOO_COLORS[rng.nextInt(SLIMEFALL_GOO_COLORS.length)];
        for (int i = 0; i < 3; i++) {
            level.sendParticles(ColorParticleOption.create(McSlimeParticles.GOO.get(), gooColor),
                    sp.getX() + (rng.nextDouble() - 0.5) * 18.0,
                    sp.getY() + 7.0 + rng.nextDouble() * 5.0,
                    sp.getZ() + (rng.nextDouble() - 0.5) * 18.0,
                    4, 2.5, 1.5, 2.5, 0.06);
        }
        level.sendParticles(McSlimeParticles.WATER_SPRAY.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 16.0,
                sp.getY() + 6.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 16.0,
                3, 2.0, 1.0, 2.0, 0.04);

        if (!everySecond) return;

        if (rng.nextInt(3) == 0) {
            ResourceKey<Biome> biomeKey = level.getBiome(sp.blockPosition()).unwrapKey().orElse(RainbowIslandBiomes.RAINBOW_FIELDS);
            SlimeSpecies species = pickSlimefallSpecies(biomeKey, rng);
            spawnWeatherSlime(level, sp, species, rng, true);
            level.playSound(null, sp.blockPosition(), McSlimeSounds.SLIME_SPLAT.get(), SoundSource.AMBIENT, 0.45F, 1.1F);
        }
    }
}
