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
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/**
 * Ticks SR2 dynamic weather on the Overworld. As in SR2, every Rainbow Island zone runs its own weather:
 * <ul>
 *   <li>each zone cycles clear -> a pattern from its own table -> clear ({@link #ZONE_TABLES}),</li>
 *   <li>a pattern builds from intensity 1 up to its rolled peak (1-3) and eases back down before it ends
 *       ({@link #currentIntensity}); peak forms are SR2's: Thunderstorm 3 throws lightning, Wind 3 is a Cyclone
 *       with Dervish Slimes, Pollen 3 is a Vine Tangle with Tangle Slimes,</li>
 *   <li>players get the weather of the zone they stand in (islandless / sea biomes follow Rainbow Fields, the
 *       Grey Labyrinth has none); the client draws rain / snow / sky from the synced pattern and intensity and
 *       plays its audio ({@code WeatherAudioClient}, {@code WeatherSkyClient}).</li>
 * </ul>
 * Manual trigger: /mcslime weather &lt;type&gt; [intensity] sets the caller's zone at its peak.
 */
public final class SlimeWeatherManager {
    private static final int[] SLIMEFALL_GOO_COLORS = {
            0xFFFF7AA8, // Pink
            0xFF5CE1E6, // Puddle / Angler cyan
            0xFFFFB347, // Honey amber
            0xFFB89BFF  // Starlight lavender
    };

    private record Weighted(SlimeWeatherType type, int weight) {}

    /** Which patterns each zone gets (and how often): Ember Valley stays dry, Powderfall Bluffs snows. */
    private static final Map<String, Weighted[]> ZONE_TABLES = new HashMap<>();
    static {
        ZONE_TABLES.put(IslandZone.RAINBOW_FIELDS, new Weighted[]{
                new Weighted(SlimeWeatherType.RAIN, 4), new Weighted(SlimeWeatherType.THUNDER_CYCLONE, 2),
                new Weighted(SlimeWeatherType.WIND, 3), new Weighted(SlimeWeatherType.POLLEN_STORM, 3),
                new Weighted(SlimeWeatherType.SLIMEFALL, 2)});
        ZONE_TABLES.put(IslandZone.EMBER_VALLEY, new Weighted[]{
                new Weighted(SlimeWeatherType.WIND, 4), new Weighted(SlimeWeatherType.THUNDER_CYCLONE, 2),
                new Weighted(SlimeWeatherType.SLIMEFALL, 2)});
        ZONE_TABLES.put(IslandZone.STARLIGHT_STRAND, new Weighted[]{
                new Weighted(SlimeWeatherType.RAIN, 4), new Weighted(SlimeWeatherType.THUNDER_CYCLONE, 3),
                new Weighted(SlimeWeatherType.WIND, 2), new Weighted(SlimeWeatherType.POLLEN_STORM, 2),
                new Weighted(SlimeWeatherType.SLIMEFALL, 2)});
        ZONE_TABLES.put(IslandZone.POWDERFALL_BLUFFS, new Weighted[]{
                new Weighted(SlimeWeatherType.SNOW, 5), new Weighted(SlimeWeatherType.AURORA_BREEZE, 2),
                new Weighted(SlimeWeatherType.WIND, 3), new Weighted(SlimeWeatherType.SLIMEFALL, 1)});
    }

    /** Last (pattern, intensity) each zone announced, so a rise to the peak form is announced once. */
    private static final Map<String, Integer> ANNOUNCED = new HashMap<>();

    private SlimeWeatherManager() {}

    // ------------------------------------------------------------------ zones

    /** The zone whose weather applies to a biome zone: itself, Rainbow Fields for sea / foreign biomes, null indoors. */
    public static String weatherZoneFor(String zone) {
        if (IslandZone.GREY_LABYRINTH.equals(zone)) return null;
        return IslandZone.hasWeather(zone) ? zone : IslandZone.RAINBOW_FIELDS;
    }

    public static String weatherZoneOf(ServerPlayer sp) {
        return weatherZoneFor(IslandZone.zoneAt(sp.level(), sp.blockPosition()));
    }

    /**
     * The intensity right now: a pattern opens at 1, builds to its peak over the first third and eases back to 1
     * for its last fifth. 0 when clear.
     */
    public static int currentIntensity(SlimeWeatherSavedData.ZoneWeather w) {
        if (w.type == SlimeWeatherType.CLEAR) return 0;
        int peak = Math.clamp(w.intensity, 1, 3);
        float p = 1.0F - w.remainingTicks / (float) Math.max(1, w.totalTicks);
        if (p < 0.15F || p > 0.92F) return 1;
        if (p < 0.33F || p > 0.80F) return Math.min(2, peak);
        return peak;
    }

    // ------------------------------------------------------------------ triggers

    /** Sets every zone's weather at its peak (dev / capture helper). */
    public static void applyWeather(ServerLevel level, SlimeWeatherType type, int durationTicks) {
        for (String z : IslandZone.WEATHER_ZONES) applyZoneWeather(level, z, type, 3, durationTicks);
    }

    /** Sets one zone's weather, already at its peak intensity. */
    public static void applyZoneWeather(ServerLevel level, String zone, SlimeWeatherType type, int intensity, int durationTicks) {
        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(level);
        data.setZoneWeather(zone, type, intensity, durationTicks);
        SlimeWeatherSavedData.ZoneWeather w = data.zone(zone);
        if (type != SlimeWeatherType.CLEAR) {
            // skip the build-up: start just past the ramp so the requested intensity shows at once
            w.totalTicks = Math.round(w.remainingTicks / 0.65F);
        }
        ANNOUNCED.remove(zone);
        announce(level, zone, w);
        syncAll(level, data);
    }

    // ------------------------------------------------------------------ sync

    public static void syncToPlayer(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) {
            McSlimeNetwork.syncWeatherToPlayer(sp, SlimeWeatherType.CLEAR.getId(), 0, 0);
            return;
        }
        String zone = weatherZoneOf(sp);
        if (zone == null) {
            McSlimeNetwork.syncWeatherToPlayer(sp, SlimeWeatherType.CLEAR.getId(), 0, 0);
            return;
        }
        SlimeWeatherSavedData.ZoneWeather w = SlimeWeatherSavedData.get(sl).zone(zone);
        McSlimeNetwork.syncWeatherToPlayer(sp, w.type.getId(), currentIntensity(w), w.remainingTicks);
    }

    private static void syncAll(ServerLevel level, SlimeWeatherSavedData data) {
        for (ServerPlayer sp : level.players()) syncToPlayer(sp);
    }

    private static void announce(ServerLevel level, String zone, SlimeWeatherSavedData.ZoneWeather w) {
        int intensity = currentIntensity(w);
        int key = w.type.ordinal() * 4 + (intensity >= 3 ? 1 : 0);
        Integer last = ANNOUNCED.put(zone, key);
        if (last != null && last == key) return;
        if (w.type == SlimeWeatherType.CLEAR) return;
        String msgKey = "message.mcslime.weather." + w.type.getId();
        if (intensity >= 3 && hasPeakForm(w.type)) msgKey += ".peak";
        else if (last != null && last / 4 == w.type.ordinal()) return;   // eased down from the peak: no message
        Component msg = Component.translatable(msgKey);
        for (ServerPlayer sp : level.players()) {
            if (zone.equals(weatherZoneOf(sp))) sp.sendOverlayMessage(msg);
        }
    }

    private static boolean hasPeakForm(SlimeWeatherType t) {
        return t == SlimeWeatherType.THUNDER_CYCLONE || t == SlimeWeatherType.WIND || t == SlimeWeatherType.POLLEN_STORM;
    }

    // ------------------------------------------------------------------ tick

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        long gameTime = level.getGameTime();
        if (gameTime % 4L != 0L) return;

        SlimeWeatherSavedData data = SlimeWeatherSavedData.get(level);
        RandomSource rng = level.getRandom();
        boolean everySecond = (gameTime % 20L == 0L);

        if (everySecond) {
            for (String zone : IslandZone.WEATHER_ZONES) {
                SlimeWeatherSavedData.ZoneWeather w = data.zone(zone);
                if (data.advanceZone(zone, 20)) {
                    SlimeWeatherType next = pickNextWeather(zone, w.type, rng);
                    int duration = next == SlimeWeatherType.CLEAR ? 6000 + rng.nextInt(6000) : 3600 + rng.nextInt(2400);
                    data.setZoneWeather(zone, next, rollPeak(rng), duration);
                }
                announce(level, zone, w);
            }
            syncAll(level, data);
        }

        for (ServerPlayer sp : level.players()) {
            String zone = weatherZoneOf(sp);
            if (zone == null) continue;
            SlimeWeatherSavedData.ZoneWeather w = data.zone(zone);
            int intensity = currentIntensity(w);
            switch (w.type) {
                case RAIN -> tickRainAround(level, sp, rng, everySecond, intensity);
                case THUNDER_CYCLONE -> tickStormAround(level, sp, rng, everySecond, intensity);
                case WIND -> tickWindAround(level, sp, rng, everySecond, intensity);
                case POLLEN_STORM -> tickPollenAround(level, sp, rng, everySecond, intensity);
                case AURORA_BREEZE -> tickAuroraAround(level, sp, rng, everySecond);
                case SLIMEFALL -> tickSlimefallAround(level, sp, rng, everySecond, intensity);
                case SNOW -> tickSnowAround(level, sp, rng, everySecond, intensity);
                default -> {}
            }
        }
    }

    /** Peak intensity of a new pattern: mild most of the time, severe a quarter of the time. */
    private static int rollPeak(RandomSource rng) {
        int r = rng.nextInt(20);
        return r < 8 ? 1 : r < 15 ? 2 : 3;
    }

    /** Rainbow Fields' table (kept for callers that predate zones). */
    public static SlimeWeatherType pickNextWeather(SlimeWeatherType current, RandomSource rng) {
        return pickNextWeather(IslandZone.RAINBOW_FIELDS, current, rng);
    }

    public static SlimeWeatherType pickNextWeather(String zone, SlimeWeatherType current, RandomSource rng) {
        if (current != SlimeWeatherType.CLEAR) return SlimeWeatherType.CLEAR;
        Weighted[] table = ZONE_TABLES.getOrDefault(zone, ZONE_TABLES.get(IslandZone.RAINBOW_FIELDS));
        int total = 0;
        for (Weighted w : table) total += w.weight();
        int r = rng.nextInt(total);
        for (Weighted w : table) {
            r -= w.weight();
            if (r < 0) return w.type();
        }
        return table[0].type();
    }

    /** The patterns a zone can roll. */
    public static java.util.List<SlimeWeatherType> zonePatterns(String zone) {
        Weighted[] table = ZONE_TABLES.get(zone);
        if (table == null) return java.util.List.of();
        return java.util.Arrays.stream(table).map(Weighted::type).toList();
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

    // ------------------------------------------------------------------ per-pattern effects

    private static boolean underSky(ServerLevel level, BlockPos pos) {
        return level.canSeeSky(pos.above());
    }

    /** Rain: calms slimes, waters crops, and burns Tarr that are caught out in it. */
    private static void tickRainAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        if (!everySecond) return;
        AABB box = sp.getBoundingBox().inflate(24.0D, 8.0D, 24.0D);
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, box)) {
            if (underSky(level, slime.blockPosition())) slime.calmDown(2 + intensity);
        }
        for (TarrSlimeEntity tarr : level.getEntitiesOfClass(TarrSlimeEntity.class, box)) {
            if (underSky(level, tarr.blockPosition())) {
                tarr.hurtServer(level, level.damageSources().drown(), 0.5F + intensity * 0.75F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                        tarr.getX(), tarr.getY() + 0.6, tarr.getZ(), 4, 0.3, 0.3, 0.3, 0.01);
            }
        }
        if (rng.nextInt(7 - intensity * 2) == 0) growNearby(level, sp, rng, false);
    }

    /** Bonemeals one growable block near the player (crop watering / vine tangle growth). */
    private static void growNearby(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean tangle) {
        BlockPos p = sp.blockPosition().offset(rng.nextInt(13) - 6, rng.nextInt(5) - 2, rng.nextInt(13) - 6);
        BlockState st = level.getBlockState(p);
        if (st.getBlock() instanceof BonemealableBlock growable
                && growable.isValidBonemealTarget(level, p, st, net.minecraft.world.level.block.BonemealSource.MOB)) {
            growable.performBonemeal(level, rng, p, st, net.minecraft.world.level.block.BonemealSource.MOB);
            if (tangle && rng.nextInt(4) == 0) {
                level.playSound(null, p, McSlimeSounds.WEATHER_POLLEN_GROW.get(), SoundSource.BLOCKS, 0.5F, 0.9F + rng.nextFloat() * 0.2F);
            }
            level.sendParticles(McSlimeParticles.GLOW.get(), p.getX() + 0.5, p.getY() + 0.7, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private static void windParticles(ServerLevel level, ServerPlayer sp, RandomSource rng, int count) {
        for (int i = 0; i < count; i++) {
            level.sendParticles(McSlimeParticles.WIND.get(),
                    sp.getX() + (rng.nextDouble() - 0.5) * 20.0,
                    sp.getY() + 1.5 + rng.nextDouble() * 5.0,
                    sp.getZ() + (rng.nextDouble() - 0.5) * 20.0,
                    5, 3.0, 1.5, 3.0, 0.14);
        }
    }

    /** Wind direction drifts slowly over the day. */
    private static Vec3 windDir(ServerLevel level) {
        double a = (level.getGameTime() * 0.0005) % (Math.PI * 2.0);
        return new Vec3(Math.cos(a), 0.0, Math.sin(a));
    }

    /** Gusts push slimes and loose items downwind; airborne ranchers (jetpacking) drift too. */
    private static void gust(ServerLevel level, ServerPlayer sp, double strength) {
        Vec3 d = windDir(level);
        AABB box = sp.getBoundingBox().inflate(18.0D, 6.0D, 18.0D);
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, box)) {
            slime.push(d.x * strength, 0.02, d.z * strength);
        }
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.push(d.x * strength * 0.8, 0.01, d.z * strength * 0.8);
        }
        if (!sp.onGround() && !sp.isSpectator() && !sp.getAbilities().flying) {
            sp.push(d.x * strength * 0.6, 0.0, d.z * strength * 0.6);
            sp.needsSync = true;
        }
    }

    /** Wind: 1-2 breezes and gusts; 3 is a Cyclone that whirls Dervish Slimes in. */
    private static void tickWindAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        windParticles(level, sp, rng, intensity);
        if (intensity >= 3) {
            double a = level.getGameTime() * 0.3;
            for (int i = 0; i < 2; i++) {
                double r = 1.0 + i * 1.2;
                level.sendParticles(McSlimeParticles.WIND.get(),
                        sp.getX() + 9.0 + Math.cos(a + i) * r, sp.getY() + 1.0 + i * 2.5, sp.getZ() + Math.sin(a + i) * r,
                        3, 0.3, 1.2, 0.3, 0.2);
            }
        }
        if (!everySecond) return;
        gust(level, sp, 0.03 * intensity);
        if (intensity >= 3 && rng.nextInt(14) == 0) {
            spawnWeatherSlime(level, sp, SlimeSpecies.DERVISH, rng, false);
        }
    }

    /** Thunderstorm: rain + thunder; at 3, lightning strikes that leave Lightning Motes or Storm Glass. */
    private static void tickStormAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        tickRainAround(level, sp, rng, everySecond, Math.min(3, intensity + 1));
        windParticles(level, sp, rng, intensity - 1);
        level.sendParticles(McSlimeParticles.SPARK.get(),
                sp.getX() + (rng.nextDouble() - 0.5) * 18.0,
                sp.getY() + 4.0 + rng.nextDouble() * 4.0,
                sp.getZ() + (rng.nextDouble() - 0.5) * 18.0,
                intensity, 2.0, 1.0, 2.0, 0.08);

        if (!everySecond) return;
        if (intensity >= 2) gust(level, sp, 0.025 * intensity);

        // ~every 12 seconds per player at the storm's peak, a bolt lands nearby and leaves 1-2 Motes / Storm Glass
        if (intensity >= 3 && rng.nextInt(12) == 0) {
            int x = sp.getBlockX() + rng.nextInt(25) - 12;
            int z = sp.getBlockZ() + rng.nextInt(25) - 12;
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
            int drops = 1 + rng.nextInt(2);
            for (int i = 0; i < drops; i++) {
                Item drop = rng.nextBoolean() ? McSlimeItems.LIGHTNING_MOTE.get() : McSlimeItems.STORM_GLASS.get();
                level.addFreshEntity(new ItemEntity(level, x + 0.5, y + 0.5, z + 0.5, new ItemStack(drop)));
            }
            // nearby slimes are startled and shoved away from the strike
            AABB near = new AABB(x - 4, y - 2, z - 4, x + 5, y + 4, z + 5);
            for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, near)) {
                Vec3 away = slime.position().subtract(x + 0.5, y, z + 0.5).normalize().scale(0.6);
                slime.push(away.x, 0.35, away.z);
            }
            level.sendParticles(McSlimeParticles.SPARK.get(), x + 0.5, y + 0.6, z + 0.5, 16, 0.5, 0.5, 0.5, 0.08);
            level.sendParticles(McSlimeParticles.SHOCKWAVE.get(), x + 0.5, y + 0.2, z + 0.5, 4, 0.4, 0.1, 0.4, 0.05);
        }
    }

    /** Pollen: drifting petals, sneezing slimes; at 3 a Vine Tangle that grows plants and brings Tangle Slimes. */
    private static void tickPollenAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        for (int i = 0; i < intensity + 1; i++) {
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
                intensity, 2.0, 1.0, 2.0, 0.01);

        if (!everySecond) return;

        // slimes sneeze: a little hop and a puff of pollen
        if (rng.nextInt(3) == 0) {
            var slimes = level.getEntitiesOfClass(BaseSlimeEntity.class, sp.getBoundingBox().inflate(16.0D, 6.0D, 16.0D));
            if (!slimes.isEmpty()) {
                BaseSlimeEntity s = slimes.get(rng.nextInt(slimes.size()));
                s.push(0.0, 0.25, 0.0);
                level.sendParticles(McSlimeParticles.PETAL.get(), s.getX(), s.getY() + s.getBbHeight() * 0.6, s.getZ(), 8, 0.25, 0.15, 0.25, 0.08);
            }
        }

        if (intensity >= 3) {
            if (rng.nextInt(3) == 0) growNearby(level, sp, rng, true);
            if (rng.nextInt(14) == 0) spawnWeatherSlime(level, sp, SlimeSpecies.TANGLE, rng, false);
        } else if (rng.nextInt(6) == 0) {
            growNearby(level, sp, rng, false);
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

    private static void tickSlimefallAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        int gooColor = SLIMEFALL_GOO_COLORS[rng.nextInt(SLIMEFALL_GOO_COLORS.length)];
        for (int i = 0; i < intensity + 1; i++) {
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

        if (rng.nextInt(7 - intensity * 2) == 0) {
            ResourceKey<Biome> biomeKey = level.getBiome(sp.blockPosition()).unwrapKey().orElse(RainbowIslandBiomes.RAINBOW_FIELDS);
            SlimeSpecies species = pickSlimefallSpecies(biomeKey, rng);
            spawnWeatherSlime(level, sp, species, rng, true);
            level.playSound(null, sp.blockPosition(), McSlimeSounds.SLIME_SPLAT.get(), SoundSource.AMBIENT, 0.45F, 1.1F);
        }
    }

    /** Snow (Powderfall Bluffs): the client draws the snowfall; snowball piles build up as it thickens. */
    private static void tickSnowAround(ServerLevel level, ServerPlayer sp, RandomSource rng, boolean everySecond, int intensity) {
        if (!everySecond || intensity < 2 || rng.nextInt(12) != 0) return;
        AABB box = sp.getBoundingBox().inflate(16.0D, 6.0D, 16.0D);
        if (level.getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Items.SNOWBALL)).size() >= 6) return;
        int x = sp.getBlockX() + rng.nextInt(15) - 7;
        int z = sp.getBlockZ() + rng.nextInt(15) - 7;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (!underSky(level, new BlockPos(x, y, z))) return;
        level.addFreshEntity(new ItemEntity(level, x + 0.5, y + 0.3, z + 0.5, new ItemStack(Items.SNOWBALL, 1 + rng.nextInt(3))));
    }
}
