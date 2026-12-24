package com.pryuan.mcslime.client.particle;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * One of the stars that circle a dazed slime's head. It stays with its slime and lasts exactly as long as the daze:
 * nothing has to be sent or spawned again in between, so nothing flickers.
 */
public class DazedStarParticle extends SingleQuadParticle {
    public static final int STARS = 3;
    private static final int FULL_BRIGHT = 15728880;

    private final BaseSlimeEntity slime;
    private final int star;

    protected DazedStarParticle(ClientLevel level, BaseSlimeEntity slime, int star, SpriteSet sprites) {
        super(level, slime.getX(), slime.getY(), slime.getZ(), sprites.first());
        this.slime = slime;
        this.star = star;
        this.hasPhysics = false;
        this.lifetime = Integer.MAX_VALUE;
        this.xd = this.yd = this.zd = 0;
        this.quadSize = 0.0F;
        this.roll = this.oRoll = (star - 1) * 0.26F;   // the picture is upright: one leans left, one stands, one leans right
        circle();
        this.xo = x;
        this.yo = y;
        this.zo = z;
    }

    private void circle() {
        double a = slime.tickCount * 0.21D + star * (Math.PI * 2.0D / STARS);   // once round in a second and a half
        double r = slime.getBbWidth() * 0.42D;
        setPos(slime.getX() + Math.cos(a) * r, slime.getY() + slime.getBbHeight() + 0.16D + Math.sin(a * 2.0D) * 0.03D, slime.getZ() + Math.sin(a) * r);
    }

    @Override
    public void tick() {
        if (slime.isRemoved() || !slime.isDazed() || slime.isInvisible()) {
            remove();
            return;
        }
        age++;
        xo = x;
        yo = y;
        zo = z;
        slime.clientStarsSeen = slime.tickCount;
        circle();
        quadSize = (0.075F + 0.03F * slime.getBbWidth()) * Math.min(1.0F, age / 4.0F);
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return FULL_BRIGHT;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return level.getEntity((int) xd) instanceof BaseSlimeEntity s && s.isDazed() ? new DazedStarParticle(level, s, (int) yd, sprites) : null;
        }
    }
}
