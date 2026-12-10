package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * SR2 environment emitters around the player:
 * <ul>
 *   <li>a waterfall loop at the nearest falling water column (3+ blocks of falling water), and a lava-fall loop
 *       at the nearest falling lava column, fading in and out as they come and go;</li>
 *   <li>SR2 water drips from the ceiling now and then while underground;</li>
 *   <li>vanilla's occasional lava ambience becomes an SR2 lava burst (at most one every few seconds).</li>
 * </ul>
 */
public final class EnvironmentAudioClient {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int SCAN_EVERY = 20;
    private static final int SCAN_RADIUS = 14;
    private static final int MIN_COLUMN = 3;
    private static final float FALL_VOLUME = 1.0F;
    private static final int FADE_TICKS = 30;
    /** Average ticks between cave drips while underground. */
    private static final int DRIP_CHANCE = 90;
    private static final int LAVA_BURST_GAP = 100;
    private static final Identifier VANILLA_LAVA_AMBIENT = Identifier.withDefaultNamespace("block.lava.ambient");

    private static Emitter waterfall;
    private static Emitter lavaFall;
    private static long lastLavaBurst = -LAVA_BURST_GAP;
    private static int tick;

    private EnvironmentAudioClient() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            waterfall = stopped(waterfall);
            lavaFall = stopped(lavaFall);
            return;
        }
        if (mc.isPaused()) return;
        tick++;
        if (tick % SCAN_EVERY == 0) {
            Vec3 at = mc.player.position();
            waterfall = steer(mc, waterfall, nearestFall(mc.level, at, true), McSlimeSounds.AMBIENT_WATERFALL.get());
            lavaFall = steer(mc, lavaFall, nearestFall(mc.level, at, false), McSlimeSounds.AMBIENT_LAVA_FALL.get());
        }
        if (ZoneAmbienceClient.outdoor() < 0.1F && !mc.player.isEyeInFluid(FluidTags.WATER) && RANDOM.nextInt(DRIP_CHANCE) == 0) {
            drip(mc);
        }
    }

    /** Vanilla lava ambience: swapped for an SR2 burst, or dropped if one played moments ago. */
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null || !VANILLA_LAVA_AMBIENT.equals(s.getIdentifier())) return;
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0L : mc.level.getGameTime();
        if (now - lastLavaBurst < LAVA_BURST_GAP) {
            event.setSound(null);
            return;
        }
        lastLavaBurst = now;
        event.setSound(new SimpleSoundInstance(McSlimeSounds.AMBIENT_LAVA_BURST.get(), SoundSource.AMBIENT, 0.6F,
                0.9F + RANDOM.nextFloat() * 0.2F, RANDOM, s.getX(), s.getY(), s.getZ()));
    }

    private static Emitter stopped(Emitter e) {
        if (e != null) e.stopNow();
        return null;
    }

    /** Moves the emitter to the new source (or fades it out when there is none), starting one when needed. */
    private static Emitter steer(Minecraft mc, Emitter e, BlockPos source, SoundEvent event) {
        if (e != null && (e.isStopped() || !mc.getSoundManager().isActive(e))) e = null;
        if (source == null) {
            if (e != null) e.target = 0.0F;
            return e;
        }
        if (e == null) {
            e = new Emitter(event, source);
            mc.getSoundManager().play(e);
        }
        e.moveTo(source);
        e.target = FALL_VOLUME;
        return e;
    }

    /** The closest block of a falling fluid column at least {@link #MIN_COLUMN} tall, or null. */
    public static BlockPos nearestFall(Level level, Vec3 at, boolean water) {
        BlockPos centre = BlockPos.containing(at);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                for (int dy = -8; dy <= 12; dy++) {
                    p.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
                    if (!isFalling(level.getFluidState(p), water)) continue;
                    int column = 1;
                    while (column < MIN_COLUMN && isFalling(level.getFluidState(p.below(column)), water)) column++;
                    if (column < MIN_COLUMN) continue;
                    double d = p.distToCenterSqr(at);
                    if (d < bestD) {
                        bestD = d;
                        best = p.immutable();
                    }
                }
            }
        }
        return best;
    }

    private static boolean isFalling(FluidState f, boolean water) {
        if (f.isEmpty() || f.isSource() || !f.is(water ? FluidTags.WATER : FluidTags.LAVA)) return false;
        return f.hasProperty(FlowingFluid.FALLING) && f.getValue(FlowingFluid.FALLING);
    }

    /** One SR2 drip from a spot on the ceiling near the player (a few spots are tried; open sky never drips). */
    private static void drip(Minecraft mc) {
        BlockPos base = mc.player.blockPosition();
        for (int attempt = 0; attempt < 4; attempt++) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(
                    base.getX() + RANDOM.nextInt(13) - 6, base.getY() + 1, base.getZ() + RANDOM.nextInt(13) - 6);
            for (int up = 0; up < 8; up++, p.move(0, 1, 0)) {
                if (mc.level.getBlockState(p).isSolidRender()) {
                    mc.getSoundManager().play(new SimpleSoundInstance(McSlimeSounds.AMBIENT_CAVE_DRIP.get(), SoundSource.AMBIENT,
                            0.35F + RANDOM.nextFloat() * 0.25F, 0.9F + RANDOM.nextFloat() * 0.2F, RANDOM,
                            p.getX() + 0.5D, p.getY() - 0.1D, p.getZ() + 0.5D));
                    return;
                }
            }
        }
    }

    /** A positional SR2 loop parked on a waterfall; eases its volume toward {@link #target}, stops once silent. */
    private static final class Emitter extends AbstractTickableSoundInstance {
        private float target = 0.0F;

        private Emitter(SoundEvent event, BlockPos at) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            moveTo(at);
        }

        private void moveTo(BlockPos at) {
            this.x = at.getX() + 0.5D;
            this.y = at.getY() + 0.5D;
            this.z = at.getZ() + 0.5D;
        }

        private void stopNow() {
            stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float step = FALL_VOLUME / FADE_TICKS;
            if (volume < target) volume = Math.min(target, volume + step);
            else if (volume > target) volume = Math.max(target, volume - step);
            if (target <= 0.0F && volume <= 0.0F) stop();
        }
    }
}
