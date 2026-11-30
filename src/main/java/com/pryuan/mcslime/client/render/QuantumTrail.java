package com.pryuan.mcslime.client.render;

import net.minecraft.world.entity.Entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Partner：Quantum 殘影（使用者：只在移動或跳躍後出現，位置是牠之前的位置）。
 * 用戶端記錄：牠每移動 0.6 格、或剛起跳的那一刻，就在「上一個位置」留下一個殘影；
 * 殘影停在世界中的那個位置不動，0.8 秒內淡出。最多同時 4 個。
 */
public final class QuantumTrail {
    public static final float LIFE_SEC = 0.8F;
    static final double STEP = 0.6D;
    static final int MAX = 4;

    /** 一個殘影：世界座標、當時的身體朝向、產生時間（秒）。 */
    public record Ghost(double x, double y, double z, float bodyRot, float bornSec) {}

    /** 給渲染用：相對於實體目前位置的偏移、朝向、淡出進度 0（剛出現）→ 1（消失）。 */
    public record View(double dx, double dy, double dz, float bodyRot, float age01) {}

    private static final class Track {
        double lx, ly, lz;
        float lrot;
        boolean init, wasOnGround = true;
        final ArrayDeque<Ghost> ghosts = new ArrayDeque<>();
    }

    private static final Map<Entity, Track> TRACKS = new WeakHashMap<>();

    private QuantumTrail() {}

    public static List<View> update(Entity e, double x, double y, double z, float bodyRot, float nowSec) {
        Track t = TRACKS.computeIfAbsent(e, k -> new Track());
        if (!t.init) {
            t.lx = x; t.ly = y; t.lz = z; t.lrot = bodyRot; t.init = true;
        }
        boolean onGround = e.onGround();
        double dx = x - t.lx, dy = y - t.ly, dz = z - t.lz;
        boolean jumped = t.wasOnGround && !onGround;
        if (jumped || dx * dx + dy * dy + dz * dz >= STEP * STEP) {
            t.ghosts.addLast(new Ghost(t.lx, t.ly, t.lz, t.lrot, nowSec));
            while (t.ghosts.size() > MAX) t.ghosts.removeFirst();
            t.lx = x; t.ly = y; t.lz = z; t.lrot = bodyRot;
        }
        t.wasOnGround = onGround;
        List<View> out = new ArrayList<>(t.ghosts.size());
        for (Iterator<Ghost> it = t.ghosts.iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            float age = (nowSec - g.bornSec()) / LIFE_SEC;
            if (age >= 1F || age < 0F) { it.remove(); continue; }
            out.add(new View(g.x() - x, g.y() - y, g.z() - z, g.bodyRot(), age));
        }
        return out;
    }
}
