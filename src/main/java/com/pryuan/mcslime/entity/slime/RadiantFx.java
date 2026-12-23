package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * What SR2 shows round a radiant slime: stars that twinkle beside it, a splash of stars when it hops, a shining trail while it flies out
 * of the Vacpack, a stain where it lands or hits a wall, and a flash when it is born. Particles only: nothing here changes the slime.
 */
public final class RadiantFx {
    /** Species whose radiant effects are ready; the others keep the plain glow dots until their turn. */
    private static final Set<SlimeSpecies> READY = EnumSet.of(SlimeSpecies.COTTON, SlimeSpecies.TABBY);
    /** The stars of SR2's radiant tutorial picture. */
    private static final int[] STARS = {0x7BD4FF, 0xFFA27B, 0xFFEB5A, 0x65FFA7, 0xBA7CFF};
    /** SR2 RadiantGradient_01: the rainbow along the trail. */
    private static final int[] RAINBOW = {0xE92778, 0xFFA01A, 0x7BE476, 0x257CE3};
    /** Blocks a tick, sideways. A hop stays under 0.4, a shot starts at 1.38; a plain fall has none. */
    private static final double SHOT = 0.5;
    /** Most particles all radiant slimes together may start in one tick. */
    private static final int PER_TICK = 40;
    /** No particles beyond this many blocks from every player: the game would not draw them there. */
    private static final double FAR = 32;

    private static final class Flight {
        private Vec3 at;
        private Vec3 step = Vec3.ZERO;
        private boolean shot;
        private boolean grounded = true;
    }

    private static final Map<BaseSlimeEntity, Flight> FLIGHTS = new WeakHashMap<>();
    private static long budgetTick;
    private static int budget;

    private RadiantFx() {}

    public static boolean ready(BaseSlimeEntity s) {
        return ready(s.isRadiant(), s.getSpecies(), s instanceof LargoSlimeEntity largo ? largo.getSecondarySpecies() : null);
    }

    /** A Largo only when both its species are. */
    public static boolean ready(boolean radiant, SlimeSpecies species, @Nullable SlimeSpecies second) {
        return radiant && READY.contains(species) && (second == null || READY.contains(second));
    }

    /** Whether a slime spawned for this reason is a new one, and not one that was only moved, loaded or changed. */
    static boolean isBirth(EntitySpawnReason reason) {
        return switch (reason) {
            case LOAD, DIMENSION_TRAVEL, BUCKET, CONVERSION -> false;
            default -> true;
        };
    }

    /** Every client tick of a slime that is {@link #ready}. */
    public static void clientTick(BaseSlimeEntity s) {
        if (s.level().getNearestPlayer(s.getX(), s.getY(), s.getZ(), FAR, null) == null) {
            FLIGHTS.remove(s);
            return;
        }
        RandomSource r = s.getRandom();
        double scale = s.getScale();
        Vec3 now = s.position();
        Flight f = FLIGHTS.computeIfAbsent(s, k -> new Flight());
        Vec3 step = f.at == null ? Vec3.ZERO : now.subtract(f.at);
        boolean ground = s.onGround(), was = f.shot;
        if (step.horizontalDistance() >= SHOT && step.length() < 8) f.shot = true;
        if (r.nextInt(6) == 0) {
            double a = r.nextDouble() * Math.PI * 2, d = (0.5 + r.nextDouble() * 0.25) * scale;
            star(s, r, now.x + Math.cos(a) * d, now.y + (0.1 + r.nextDouble()) * scale, now.z + Math.sin(a) * d, 0, 0.012, 0);
        }
        if (f.shot && !ground) {
            int hue = s.tickCount * 2;
            for (int i = 0; i < 2; i++) {
                Vec3 p = now.subtract(step.scale(i * 0.5)).add(0, 0.4 * scale, 0);
                add(s, dot(rainbow(hue + i)), p.x + jitter(r, scale), p.y + jitter(r, scale), p.z + jitter(r, scale), 0, 0, 0);
            }
            if (r.nextInt(2) == 0) star(s, r, now.x + jitter(r, scale) * 2, now.y + 0.4 * scale, now.z + jitter(r, scale) * 2, 0, 0, 0);
        }
        boolean wall = was && !ground && f.step.horizontalDistance() >= SHOT && step.horizontalDistance() < 0.3 * f.step.horizontalDistance();
        if (ground && !f.grounded) {
            splash(s, r, now, scale, was ? 8 : 4, was ? 5 : 2);
            if (was) stain(s, now.add(0, 0.3, 0), new Vec3(0, -1, 0));
            f.shot = false;
        } else if (wall) {
            splash(s, r, now.add(0, 0.3 * scale, 0), scale, 8, 5);
            stain(s, now.add(0, 0.4 * scale, 0), new Vec3(f.step.x, 0, f.step.z).normalize());
            f.shot = false;
        } else if (!ground && f.grounded) {
            splash(s, r, now, scale, 2, 3);
        }
        f.grounded = ground;
        f.at = now;
        f.step = step;
    }

    /** Server: the flash of a radiant slime that has just come into the world. */
    public static void born(ServerLevel level, BaseSlimeEntity s) {
        RandomSource r = level.getRandom();
        double scale = s.getScale(), x = s.getX(), y = s.getY() + 0.45 * scale, z = s.getZ();
        level.sendParticles(ColorParticleOption.create(McSlimeParticles.BURST_HALO.get(), 0xFFFFF4E0), x, y, z, 0, 1.8 * scale, 0, 0, 1.0);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, v = 0.12 + r.nextDouble() * 0.08;
            ColorParticleOption p = i % 2 == 0 ? dot(rainbow(i)) : ColorParticleOption.create(McSlimeParticles.RADIANT_STAR.get(), starColour(r));
            level.sendParticles(p, x, y, z, 0, Math.cos(a) * v, 0.05 + r.nextDouble() * 0.1, Math.sin(a) * v, 1.0);
        }
    }

    private static void splash(BaseSlimeEntity s, RandomSource r, Vec3 at, double scale, int drops, int stars) {
        ColorParticleOption goo = ColorParticleOption.create(McSlimeParticles.GOO.get(), colour(s));
        for (int i = 0; i < drops + stars; i++) {
            double a = r.nextDouble() * Math.PI * 2, c = Math.cos(a), n = Math.sin(a), w = 0.35 * scale;
            if (i < drops) add(s, goo, at.x + c * w, at.y + 0.1, at.z + n * w, c * 0.08, 0.12 + r.nextDouble() * 0.06, n * 0.08);
            else star(s, r, at.x + c * w * 1.3, at.y + 0.15, at.z + n * w * 1.3, c * 0.07, 0.04 + r.nextDouble() * 0.05, n * 0.07);
        }
    }

    /** A stain on the surface that lies in this direction; near an edge it moves onto the block it hit, so none hangs in the air. */
    private static void stain(BaseSlimeEntity s, Vec3 from, Vec3 way) {
        Level level = s.level();
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(way.scale(1.6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        Direction face = hit.getDirection();
        BlockPos pos = hit.getBlockPos();
        if (!level.getBlockState(pos).isFaceSturdy(level, pos, face)) return;
        Vec3 at = hit.getLocation(), out = face.getUnitVec3();
        Vec3 side = face.getAxis() == Direction.Axis.X ? new Vec3(0, 0, 0.48) : new Vec3(0.48, 0, 0);
        Vec3 up = face.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 0.48) : new Vec3(0, 0.48, 0);
        for (int i = 0; i < 4; i++) {
            BlockPos under = BlockPos.containing(at.add(side.scale(i % 2 * 2 - 1)).add(up.scale(i / 2 * 2 - 1)).subtract(out.scale(0.05)));
            if (!level.getBlockState(under).isFaceSturdy(level, under, face) || level.getBlockState(under.relative(face)).isFaceSturdy(level, under.relative(face), face.getOpposite())) {
                Vec3 mid = Vec3.atCenterOf(pos);
                at = mid.add(out.scale(at.subtract(mid).dot(out)));
                break;
            }
        }
        add(s, ColorParticleOption.create(McSlimeParticles.RADIANT_SPLAT.get(), colour(s)), at.x, at.y, at.z, out.x, out.y, out.z);
    }

    private static void star(BaseSlimeEntity s, RandomSource r, double x, double y, double z, double xd, double yd, double zd) {
        add(s, ColorParticleOption.create(McSlimeParticles.RADIANT_STAR.get(), starColour(r)), x, y, z, xd, yd, zd);
    }

    private static ColorParticleOption dot(int rgb) {
        return ColorParticleOption.create(McSlimeParticles.RADIANT_DOT.get(), rgb);
    }

    private static void add(BaseSlimeEntity s, ColorParticleOption p, double x, double y, double z, double xd, double yd, double zd) {
        long tick = s.level().getGameTime();
        if (tick != budgetTick) {
            budgetTick = tick;
            budget = PER_TICK;
        }
        if (budget-- > 0) s.level().addParticle(p, x, y, z, xd, yd, zd);
    }

    private static double jitter(RandomSource r, double scale) {
        return (r.nextDouble() - 0.5) * 0.3 * scale;
    }

    /** Nearly half the stars are white, the others a light tint. */
    private static int starColour(RandomSource r) {
        return r.nextInt(9) < 4 ? 0xFFFFFFFF : ARGB.srgbLerp(0.35F, 0xFF000000 | STARS[r.nextInt(STARS.length)], 0xFFFFFFFF);
    }

    static int rainbow(int step) {
        int i = Mth.positiveModulo(step, RAINBOW.length * 4);
        return ARGB.srgbLerp(i % 4 / 4.0F, 0xFF000000 | RAINBOW[i / 4], 0xFF000000 | RAINBOW[(i / 4 + 1) % RAINBOW.length]);
    }

    private static int colour(BaseSlimeEntity s) {
        return 0xFF000000 | s.getSpecies().getRadiantColor();
    }
}
