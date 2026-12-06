package com.pryuan.mcslime.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Vacpack suction: an air streak that spirals around the line from its spawn point to the nozzle
 * (spawn + (xd, yd, zd)), tightening and speeding up as it nears the nozzle, like a vortex.
 */
public class VacSwirlParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final Vec3 start;
    private final Vec3 disp;
    private final Vec3 u;
    private final Vec3 v;
    private final float r0;
    private final float a0;
    private final float turns;

    protected VacSwirlParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.start = new Vec3(x, y, z);
        this.disp = new Vec3(dx, dy, dz);
        Vec3 axis = disp.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : disp.normalize();
        Vec3 ref = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        this.u = axis.cross(ref).normalize();
        this.v = axis.cross(u).normalize();
        this.r0 = 0.25F + random.nextFloat() * 0.45F;
        this.a0 = random.nextFloat() * 6.2832F;
        this.turns = 1.2F + random.nextFloat() * 0.8F;
        this.lifetime = 12 + random.nextInt(6);
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.quadSize = 0.09F + random.nextFloat() * 0.06F;
        this.xd = this.yd = this.zd = 0;
        setAlpha(0.0F);
        setSpriteFromAge(sprites);
        place(0.0F);
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
    }

    private void place(float t) {
        float ease = t * t * (3.0F - 2.0F * t) * 0.65F + t * 0.35F;      // accelerates toward the nozzle
        float r = r0 * (1.0F - t) * (1.0F - t);
        float a = a0 + turns * 6.2832F * t * t;                          // spins faster near the nozzle
        Vec3 p = start.add(disp.scale(ease)).add(u.scale(Mth.cos(a) * r)).add(v.scale(Mth.sin(a) * r));
        this.setPos(p.x, p.y, p.z);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        float t = (float) age / (float) lifetime;
        place(t);
        setSpriteFromAge(sprites);
        this.oRoll = this.roll;
        this.roll += 0.4F;
        setAlpha(Math.min(1.0F, t * 5.0F) * (t > 0.85F ? (1.0F - t) / 0.15F : 1.0F) * 0.85F);
        this.quadSize *= 0.97F;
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
            return new VacSwirlParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
