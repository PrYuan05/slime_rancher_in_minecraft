package com.pryuan.mcslime.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The mod's own particle: pixel-art sprite frames (textures/particle/*.png) played over its life,
 * with a motion style per kind. Glowing kinds ignore world light.
 */
public class SlimeFxParticle extends SingleQuadParticle {
    public enum Kind { EMBER, BOOM_SPARK, SHOCKWAVE, RAD_MOTE, CRYSTAL_GLINT, PETAL, WIND, QUANTUM, DREAM, HONEY_DRIP, GLOW, LED_GLINT, FEATHER, GOO, WATER_SPRAY, SPARK, WISP, CLOUD, HALO, DUST, CHIP }

    private static final int FULL_BRIGHT = 15728880;

    private final SpriteSet sprites;
    private final Kind kind;
    private float baseSize;
    private final float spin;
    private final float phase;

    protected SlimeFxParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                              SpriteSet sprites, Kind kind) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.kind = kind;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.phase = random.nextFloat() * 6.28F;
        this.hasPhysics = false;
        this.friction = 0.96F;
        this.gravity = 0.0F;
        float s = 0.1F;
        int life = 20;
        float sp = 0.0F;
        switch (kind) {
            case EMBER -> { s = 0.07F + random.nextFloat() * 0.04F; life = 14 + random.nextInt(10); this.yd += 0.02; }
            case BOOM_SPARK -> { s = 0.08F; life = 8 + random.nextInt(6); this.gravity = 0.35F; this.hasPhysics = true; }
            case SHOCKWAVE -> { s = 0.4F; life = 10; this.xd = this.yd = this.zd = 0; }
            case RAD_MOTE -> { s = 0.07F + random.nextFloat() * 0.05F; life = 30 + random.nextInt(20); this.yd += 0.008; }
            case CRYSTAL_GLINT -> { s = 0.09F + random.nextFloat() * 0.05F; life = 10 + random.nextInt(6); this.xd = this.yd = this.zd = 0; }
            case PETAL -> { s = 0.08F; life = 40 + random.nextInt(20); this.gravity = 0.02F; sp = 0.15F; }
            case WIND -> { s = 0.22F + random.nextFloat() * 0.1F; life = 14 + random.nextInt(8); }
            case QUANTUM -> { s = 0.12F; life = 14 + random.nextInt(6); }
            case DREAM -> { s = 0.1F + random.nextFloat() * 0.04F; life = 45 + random.nextInt(20); this.yd = 0.012 + random.nextFloat() * 0.01; }
            case HONEY_DRIP -> { s = 0.06F; life = 26 + random.nextInt(10); this.gravity = 0.25F; this.hasPhysics = true; }
            case GLOW -> { s = 0.06F + random.nextFloat() * 0.05F; life = 30 + random.nextInt(20); }
            case LED_GLINT -> { s = 0.04F + random.nextFloat() * 0.03F; life = 14 + random.nextInt(10); }
            case FEATHER -> { s = 0.1F; life = 30 + random.nextInt(16); this.gravity = 0.03F; sp = 0.2F; }
            case WATER_SPRAY -> { s = 0.16F + random.nextFloat() * 0.1F; life = 12 + random.nextInt(8); this.gravity = 0.45F; this.hasPhysics = true; this.friction = 0.94F; sp = 0.1F; }
            case SPARK -> { s = 0.09F + random.nextFloat() * 0.05F; life = 8 + random.nextInt(6); this.friction = 0.9F; }
            case WISP -> { s = 0.16F + random.nextFloat() * 0.08F; life = 34 + random.nextInt(16); this.yd += 0.012; this.friction = 0.97F; }
            case CLOUD -> { s = 0.38F + random.nextFloat() * 0.20F; life = 36 + random.nextInt(18); this.friction = 0.96F; }
            case HALO -> { s = 1.0F; life = 8; this.xd = this.yd = this.zd = 0; this.friction = 1.0F; }
            case DUST -> { s = 0.11F + random.nextFloat() * 0.07F; life = 10 + random.nextInt(7); this.friction = 0.86F; this.yd = Math.abs(yd) * 0.6 + 0.012; setAlpha(0.6F); }
            case CHIP -> { s = 0.05F + random.nextFloat() * 0.03F; life = 12 + random.nextInt(8); this.gravity = 0.7F; this.hasPhysics = true; sp = 0.2F; }
            case GOO -> { s = 0.07F + random.nextFloat() * 0.05F; life = 14 + random.nextInt(8); this.gravity = 0.6F; this.hasPhysics = true; }
        }
        this.baseSize = s;
        this.quadSize = s;
        this.lifetime = life;
        this.spin = sp * (random.nextBoolean() ? 1 : -1);
        this.roll = random.nextFloat() * 6.28F;
        this.oRoll = this.roll;
        setSpriteFromAge(sprites);
    }

    /** Sets the size the particle starts from (HALO grows from it). */
    SlimeFxParticle sized(float size) {
        this.baseSize = size;
        this.quadSize = size;
        return this;
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        setSpriteFromAge(sprites);
        float t = (float) age / (float) lifetime;
        this.oRoll = this.roll;
        switch (kind) {
            case EMBER, GLOW, LED_GLINT, RAD_MOTE -> {
                this.xd += Mth.sin(age * 0.35F + phase) * 0.002;
                this.zd += Mth.cos(age * 0.31F + phase) * 0.002;
                this.quadSize = baseSize * (1.0F - t * 0.6F);
                setAlpha(kind == Kind.RAD_MOTE ? 0.55F + 0.45F * Mth.sin(age * 0.5F + phase) : 1.0F - t * t);
            }
            case SHOCKWAVE -> {
                this.quadSize = 0.4F + 2.6F * (1.0F - (1.0F - t) * (1.0F - t));
                setAlpha(1.0F - t);
            }
            case CRYSTAL_GLINT, QUANTUM -> {
                this.quadSize = baseSize * Mth.sin(t * 3.1416F) * 1.4F;
            }
            case PETAL, FEATHER -> {
                this.xd += Mth.sin(age * 0.2F + phase) * 0.004;
                this.zd += Mth.cos(age * 0.17F + phase) * 0.004;
                this.roll += spin;
                setAlpha(t > 0.8F ? (1.0F - t) * 5.0F : 1.0F);
            }
            case WIND -> {
                this.roll += 0.35F;
                this.quadSize = baseSize * (0.6F + t);
                setAlpha(1.0F - t);
            }
            case DREAM -> {
                this.xd = Mth.sin(age * 0.15F + phase) * 0.008;
                setAlpha(t > 0.7F ? (1.0F - t) / 0.3F : 1.0F);
            }
            case SPARK -> {
                this.quadSize = baseSize * Mth.sin(t * 3.1416F) * 1.5F;
                this.roll += 0.4F;
            }
            case WISP -> {
                this.xd += Mth.sin(age * 0.22F + phase) * 0.004;
                this.zd += Mth.cos(age * 0.19F + phase) * 0.004;
                this.roll += 0.04F;
                this.quadSize = baseSize * (0.7F + t * 0.9F);
                setAlpha(0.85F * (1.0F - t));
            }
            case CLOUD -> {
                this.xd += Mth.sin(age * 0.12F + phase) * 0.0015;
                this.zd += Mth.cos(age * 0.10F + phase) * 0.0015;
                this.roll += spin * 0.15F;
                this.quadSize = baseSize * (0.75F + 0.55F * t);
                setAlpha(0.95F * Math.min(t * 5.0F, 1.0F) * (1.0F - t));
            }
            case HALO -> {   // swells out over 0.4 s: up quickly, then fades as it spreads (alpha is in the sprite: 0.6 at the heart)
                float u = Math.min(1.0F, (age + 0.5F) / (float) lifetime);
                this.quadSize = baseSize * (0.9F + 1.5F * (1.0F - (1.0F - u) * (1.0F - u)));
                setAlpha(u < 0.2F ? u / 0.2F : (float) Math.pow(1.0F - (u - 0.2F) / 0.8F, 1.5));
            }
            case DUST -> {
                this.quadSize = baseSize * (0.7F + 0.8F * t);
                setAlpha(0.6F * (1.0F - t));
            }
            case CHIP -> {
                if (!onGround) this.roll += spin;
                setAlpha(t > 0.75F ? (1.0F - t) * 4.0F : 1.0F);
            }
            case BOOM_SPARK, HONEY_DRIP, GOO -> setAlpha(t > 0.75F ? (1.0F - t) * 4.0F : 1.0F);
        }
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return switch (kind) {
            case EMBER, BOOM_SPARK, SHOCKWAVE, RAD_MOTE, CRYSTAL_GLINT, QUANTUM, GLOW, LED_GLINT, DREAM, SPARK, CLOUD, HALO -> FULL_BRIGHT;
            default -> super.getLightCoords(partialTick);
        };
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final Kind kind;

        public Provider(SpriteSet sprites, Kind kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new SlimeFxParticle(level, x, y, z, xd, yd, zd, sprites, kind);
        }
    }

    /** Species-coloured jelly droplet. */
    public static class GooProvider implements ParticleProvider<ColorParticleOption> {
        private final SpriteSet sprites;

        public GooProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(ColorParticleOption opt, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            SlimeFxParticle p = new SlimeFxParticle(level, x, y, z, xd, yd, zd, sprites, Kind.GOO);
            p.setColor(opt.getRed(), opt.getGreen(), opt.getBlue());
            return p;
        }
    }

    /** Any kind in the colour it is sent with. */
    public static class TintedProvider implements ParticleProvider<ColorParticleOption> {
        private final SpriteSet sprites;
        private final Kind kind;

        public TintedProvider(SpriteSet sprites, Kind kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Override
        public Particle createParticle(ColorParticleOption opt, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            SlimeFxParticle p = new SlimeFxParticle(level, x, y, z, xd, yd, zd, sprites, kind);
            p.setColor(opt.getRed(), opt.getGreen(), opt.getBlue());
            return p;
        }
    }

    /** A Gordo burst's glow: species colour, size (in blocks, about the Gordo's width) carried in the speed x. */
    public static class HaloProvider implements ParticleProvider<ColorParticleOption> {
        private final SpriteSet sprites;

        public HaloProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(ColorParticleOption opt, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            SlimeFxParticle p = new SlimeFxParticle(level, x, y, z, 0, 0, 0, sprites, Kind.HALO);
            p.setColor(opt.getRed(), opt.getGreen(), opt.getBlue());
            return p.sized(xd > 0 ? (float) xd : 1.5F);
        }
    }
}
