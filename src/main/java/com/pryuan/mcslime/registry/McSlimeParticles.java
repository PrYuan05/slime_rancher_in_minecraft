package com.pryuan.mcslime.registry;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own particles (own pixel-art textures in textures/particle/, own motion in
 * client/particle/), used instead of vanilla particle effects.
 */
public final class McSlimeParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, McSlimeMod.MODID);

    /** Vacpack suction stream: spirals from the spawn point into (x + dx, y + dy, z + dz). Send with count 0. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VAC_SWIRL = simple("vac_swirl");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EMBER = simple("ember");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOOM_SPARK = simple("boom_spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHOCKWAVE = simple("shockwave");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RAD_MOTE = simple("rad_mote");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CRYSTAL_GLINT = simple("crystal_glint");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PETAL = simple("petal");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WIND = simple("wind");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> QUANTUM = simple("quantum");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DREAM = simple("dream");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HONEY_DRIP = simple("honey_drip");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GLOW = simple("glow");
    /** Green sparkle from the ranch devices' blinking slime-eye LEDs (garden dome). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LED_GLINT = simple("led_glint");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FEATHER = simple("feather");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPARK = simple("spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WISP = simple("wisp");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CLOUD = simple("cloud");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WATER_SPRAY = simple("water_spray");
    /** Coloured jelly droplet (species colour): landing splats, storing a slime in the Vacpack. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GOO =
            PARTICLE_TYPES.register("goo", () -> new ParticleType<ColorParticleOption>(false) {
                @Override
                public MapCodec<ColorParticleOption> codec() {
                    return ColorParticleOption.codec(this);
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                    return ColorParticleOption.streamCodec(this);
                }
            });
    /** A Gordo burst's soft round glow (species colour; the speed x carries its size). */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> BURST_HALO =
            PARTICLE_TYPES.register("burst_halo", () -> new ParticleType<ColorParticleOption>(false) {
                @Override
                public MapCodec<ColorParticleOption> codec() {
                    return ColorParticleOption.codec(this);
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                    return ColorParticleOption.streamCodec(this);
                }
            });

    /** Radiant slimes: a twinkling four-pointed star (see RadiantFx). */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> RADIANT_STAR = coloured("radiant_star");
    /** Radiant slimes: a soft dot of the trail after a shot. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> RADIANT_DOT = coloured("radiant_dot");
    /** Radiant slimes: the stain on a surface; the speed carries the surface's outward direction. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> RADIANT_SPLAT = coloured("radiant_splat");
    /** Radiant slimes: the ring of light of a birth; the speed x carries half its width in blocks. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> RADIANT_RING = coloured("radiant_ring");

    /** A small puff of dust or smoke in the colour it is given: landings, a rolling Rock slime, a Hunter that vanishes. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> DUST = coloured("dust");
    /** A crumb in the colour of the block (or slime) it came off. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> CHIP = coloured("chip");
    /** One of the stars round a dazed slime's head: speed x carries the slime's id, speed y which star it is. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DAZED_STAR = simple("dazed_star");

    private static DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> coloured(String name) {
        return PARTICLE_TYPES.register(name, () -> new ParticleType<ColorParticleOption>(false) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        });
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLE_TYPES.register(name, () -> new SimpleParticleType(false) { });
    }

    private McSlimeParticles() {}
}
