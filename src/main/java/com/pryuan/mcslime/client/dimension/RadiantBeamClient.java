package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The radiant beams this player's game knows of, by level and light source, as the server sends them. A leg comes and
 * goes in {@link #FADE_MS}; one that takes hold of a device while the player is there shows it with a ring and sparks.
 */
public final class RadiantBeamClient {
    static final long FADE_MS = 150L, RING_MS = 500L;

    static final class Leg {
        final BeamSegment seg;
        final long born;
        /** When it went, or 0 while it is there. */
        long gone;
        /** It took hold of a device while the player was there: a ring opens at its end, with sparks. */
        final boolean ring;
        boolean sparked;
        /** What is see-through and may stand before it, as {@link RadiantBeamRenderer} found it last, and from where and when. */
        List<AABB> still = List.of(), blocks = List.of();
        List<BaseSlimeEntity> shadows = List.of();
        @Nullable Vec3 lookedFrom;
        long lookedAt;
        /** The ones that do not move and, where it is in this frame, the mist about the Shadow slimes. */
        List<AABB> devices = List.of();
        /** The parts of its way in this frame, by which of those they stand behind ({@link RadiantBeamRenderer#DEVICES}): from, to, from, to. */
        double[][] parts = {{}, {}, {0, 1}};

        Leg(BeamSegment seg, long born, boolean ring) {
            this.seg = seg;
            this.born = born;
            this.ring = ring;
        }

        /** 0..1, how much of it is there. */
        float shown(long now) {
            float in = born == 0L ? 1.0F : Mth.clamp((now - born) / (float) FADE_MS, 0.0F, 1.0F);
            return gone == 0L ? in : in * Mth.clamp(1.0F - (now - gone) / (float) FADE_MS, 0.0F, 1.0F);
        }
    }

    private static final Map<ResourceKey<Level>, Map<BlockPos, List<Leg>>> BEAMS = new HashMap<>();

    private RadiantBeamClient() {}

    public static void apply(SyncBeamsPayload payload) {
        apply(payload, net.minecraft.util.Util.getMillis());
    }

    static void apply(SyncBeamsPayload payload, long now) {
        Map<BlockPos, List<Leg>> here = BEAMS.computeIfAbsent(payload.level(), k -> new HashMap<>());
        if (payload.all()) here.keySet().retainAll(payload.beams().keySet());
        payload.beams().forEach((source, segs) -> {
            List<Leg> old = here.get(source);
            List<Leg> next = new ArrayList<>();
            Set<BeamSegment> kept = new HashSet<>();
            if (old != null) for (Leg leg : old) {
                if (leg.gone == 0L && segs.contains(leg.seg)) kept.add(leg.seg);
                else if (payload.all() || leg.shown(now) <= 0.0F) continue;
                else if (leg.gone == 0L) leg.gone = now;
                next.add(leg);
            }
            for (BeamSegment seg : segs)
                if (!kept.contains(seg)) next.add(new Leg(seg, payload.all() ? 0L : now, !payload.all() && old != null && seg.end() == End.LINK));
            if (next.isEmpty()) here.remove(source);
            else here.put(source, next);
        });
    }

    /** The legs to draw in a level; the ones that have faded away are dropped. */
    static List<Leg> legsIn(ResourceKey<Level> level, long now) {
        Map<BlockPos, List<Leg>> here = BEAMS.get(level);
        if (here == null || here.isEmpty()) return List.of();
        List<Leg> out = new ArrayList<>();
        here.values().removeIf(legs -> {
            legs.removeIf(leg -> leg.gone != 0L && leg.shown(now) <= 0.0F);
            out.addAll(legs);
            return legs.isEmpty();
        });
        return out;
    }

    /** As {@link #legsIn}, with sparks where one has just taken hold. */
    static List<Leg> legs(@Nullable ClientLevel level, long now) {
        if (level == null) return List.of();
        List<Leg> out = legsIn(level.dimension(), now);
        for (Leg leg : out) {
            if (!leg.ring || leg.sparked) continue;
            leg.sparked = true;
            var at = leg.seg.tip();
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0D;
                level.addParticle(ParticleTypes.WAX_ON, at.x, at.y, at.z, Math.cos(a) * 4.0D, Math.sin(a) * 4.0D, Math.cos(a + 1.0D) * 4.0D);
            }
        }
        return out;
    }

    /** Leaving a world. */
    public static void reset() { BEAMS.clear(); }
}
