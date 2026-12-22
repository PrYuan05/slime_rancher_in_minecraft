package com.pryuan.mcslime.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Which geysers are heard, and how loud: the nearest {@link #MAX} running jets within {@link #RANGE}, each fading in
 * and out, and turned down together when several run at once. A heard jet that stops gives one sputter; walking away
 * from it only fades it. Pure Java, so it is tested without a game.
 */
public final class GeyserMix {
    public static final int MAX = 3;
    /** Blocks; a sound of volume 1 is silent at 16. */
    public static final double RANGE = 16.0;
    /** A jet already heard keeps its place against one this much nearer, so two at like distances don't swap. */
    static final double KEEP = 2.0;
    static final int FADE_IN = 6, FADE_OUT = 8;

    private static final class Jet {
        final AudioEnvelope envelope = new AudioEnvelope(FADE_IN, FADE_OUT);
        double distance;
        boolean spouting, heard;
        float gain;
    }

    private final Map<Long, Jet> jets = new HashMap<>();
    private float duck = 1.0F;

    /** This tick's state of the geyser {@code key}; call for every known geyser, then {@link #tick}. */
    public void report(long key, double distance, boolean spouting) {
        Jet j = jets.computeIfAbsent(key, k -> new Jet());
        j.distance = distance;
        j.spouting = spouting;
    }

    /** Moves every fade on by a tick. Returns the geysers whose jet stopped while heard: each sputters once. */
    public List<Long> tick() {
        List<Jet> running = new ArrayList<>();
        for (Jet j : jets.values()) if (j.spouting && j.distance < RANGE) running.add(j);
        running.sort(Comparator.comparingDouble(j -> j.heard ? j.distance - KEEP : j.distance));
        List<Jet> chosen = running.subList(0, Math.min(MAX, running.size()));
        float wanted = AudioEnvelope.overlapGain(chosen.size());
        duck += Math.clamp(wanted - duck, -0.1F, 0.1F);
        List<Long> stopped = new ArrayList<>();
        for (Iterator<Map.Entry<Long, Jet>> it = jets.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Jet> e = it.next();
            Jet j = e.getValue();
            boolean on = chosen.contains(j);
            if (j.heard && !j.spouting && j.distance < RANGE) stopped.add(e.getKey());
            j.heard = on;
            j.gain = j.envelope.tick(on) * duck;
            if (!on && j.envelope.isFinished()) it.remove();
        }
        return stopped;
    }

    /** The loudness of the geyser {@code key}, 0 to 1; 0 once its loop should end. */
    public float gain(long key) {
        Jet j = jets.get(key);
        return j == null ? 0.0F : j.gain;
    }

    /** Whether the geyser's loop is still wanted (running, or fading out). */
    public boolean playing(long key) {
        return jets.containsKey(key);
    }

    public void clear() {
        jets.clear();
        duck = 1.0F;
    }
}
