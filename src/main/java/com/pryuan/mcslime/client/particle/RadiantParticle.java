package com.pryuan.mcslime.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * The radiant slimes' own particles (SR2 RadiantAuraVFX, RadiantJumpVFX, FX Radiant Splat, FX Slime Radiant Spawn): a star that
 * twinkles, the soft dot of the launch trail, the stain where one splats, and the rainbow ring of its birth, whose speed x is half its
 * width. They shine by themselves and take their colour from the option.
 * The stain lies on the surface whose outward direction its speed carries, one texel per 1/16 block.
 */
public final class RadiantParticle extends SingleQuadParticle {
    public enum Kind { STAR, DOT, SPLAT, RING }

    private static final int FULL_BRIGHT = 15728880;
    private static final int SPLAT_FADE = 14;
    /** Stains that overlap each lie on their own height, so they never flicker. */
    private static int layer;

    private final SpriteSet sprites;
    private final Kind kind;
    private final float size;
    private final Quaternionf lying = new Quaternionf();

    private RadiantParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Kind kind) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.kind = kind;
        this.hasPhysics = false;
        this.friction = 0.9F;
        switch (kind) {
            case STAR -> { this.size = 0.09F + random.nextFloat() * 0.08F; this.lifetime = 14 + random.nextInt(9); }
            case DOT -> { this.size = 0.13F + random.nextFloat() * 0.05F; this.lifetime = 9 + random.nextInt(5); }
            case RING -> { this.size = (float) xd; this.lifetime = 10; }
            default -> { this.size = 0.5F; this.lifetime = 50 + random.nextInt(20); }
        }
        if (kind == Kind.SPLAT) {
            double up = 0.012 + 0.002 * (layer++ % 8);
            this.setPos(x + xd * up, y + yd * up, z + zd * up);
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.setSprite(sprites.get(random));
            this.lying.rotationTo(0.0F, 0.0F, 1.0F, (float) xd, (float) yd, (float) zd).rotateZ(random.nextInt(4) * (float) (Math.PI / 2));
        } else {
            if (kind != Kind.RING) this.setParticleSpeed(xd, yd, zd);
            this.setSpriteFromAge(sprites);
        }
        this.quadSize = size;
    }

    @Override
    public void tick() {
        super.tick();
        if (kind == Kind.SPLAT) {
            this.alpha = Math.min(1.0F, (lifetime - age) / (float) SPLAT_FADE);
        } else {
            this.setSpriteFromAge(sprites);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        return kind == Kind.DOT ? size * (1.0F - 0.7F * Math.min(1.0F, (age + partial) / lifetime)) : size;
    }

    @Override
    public FacingCameraMode getFacingCameraMode() {
        return kind == Kind.SPLAT ? (target, camera, partial) -> target.set(lying) : FacingCameraMode.LOOKAT_XYZ;
    }

    @Override
    protected int getLightCoords(float partial) {
        return FULL_BRIGHT;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption colour, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            RadiantParticle p = new RadiantParticle(level, x, y, z, xd, yd, zd, sprites, kind);
            p.setColor(colour.getRed(), colour.getGreen(), colour.getBlue());
            return p;
        }
    }
}
