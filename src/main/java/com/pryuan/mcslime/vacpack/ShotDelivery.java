package com.pryuan.mcslime.vacpack;

import com.pryuan.mcslime.registry.McSlimeParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * A shot item that visibly flies from the Vacpack nozzle into a machine's opening (market intake, refinery):
 * a no-gravity, un-pickable ItemEntity steered along a slight spiral; on arrival it disappears into the hole with a
 * little burst and the machine's action runs (sell / deposit).
 */
public final class ShotDelivery {
    private record Flight(ServerLevel level, ItemEntity item, Vec3 from, Vec3 to, int total, int[] age, Consumer<ItemStack> onArrive) {}

    private static final List<Flight> FLIGHTS = new ArrayList<>();

    public static void launch(ServerLevel level, Vec3 from, Vec3 to, ItemStack stack, Consumer<ItemStack> onArrive) {
        ItemEntity e = new ItemEntity(level, from.x, from.y, from.z, stack.copy());
        e.setNoGravity(true);
        e.setNeverPickUp();
        e.noPhysics = true;
        e.setUnlimitedLifetime();
        level.addFreshEntity(e);
        int total = Math.max(6, (int) Math.ceil(from.distanceTo(to) / 0.45D));
        FLIGHTS.add(new Flight(level, e, from, to, total, new int[]{0}, onArrive));
    }

    /** Server tick (once per tick). */
    public static void tick() {
        Iterator<Flight> it = FLIGHTS.iterator();
        while (it.hasNext()) {
            Flight f = it.next();
            if (!f.item().isAlive()) { it.remove(); continue; }
            int a = ++f.age()[0];
            double t = Math.min(1.0D, a / (double) f.total());
            Vec3 dir = f.to().subtract(f.from());
            Vec3 side = dir.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
            side = side.normalize();
            Vec3 up = side.cross(dir).normalize();
            double r = 0.18D * Math.sin(Math.PI * t);                // spiral that tightens into the hole
            double ang = t * Math.PI * 4;
            Vec3 p = f.from().add(dir.scale(t)).add(side.scale(Math.cos(ang) * r)).add(up.scale(Math.sin(ang) * r));
            Vec3 prev = f.item().position();
            f.item().setPos(p.x, p.y, p.z);
            f.item().setDeltaMovement(p.subtract(prev));
            f.level().sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, 0, 0, 0, 1.0D);
            if (t >= 1.0D) {
                f.level().sendParticles(McSlimeParticles.GLOW.get(), f.to().x, f.to().y, f.to().z, 8, 0.12, 0.08, 0.12, 0.02);
                f.onArrive().accept(f.item().getItem());
                f.item().discard();
                it.remove();
            }
        }
    }

    private ShotDelivery() {}
}
