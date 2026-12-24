package com.pryuan.mcslime;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 史萊姆整體放大（BODY_SCALE）之後：碰撞箱寬度、走道通行，以及 Corral 圍欄還關得住 Largo。
 * 碰撞箱 = EntityType 的 0.75 格 × Attributes.SCALE（LivingEntity.getDimensions 會乘 getScale）。
 * 這裡只用數字算圍欄；真的史萊姆有沒有拿到這個大小，由 GameTest slime_hitbox_* 生出每一種來量（SlimeHitboxGameTests）。
 */
class BodyScaleCorralTest {
    static final double BASE = 0.75;
    static final double NORMAL = BASE * BaseSlimeEntity.BODY_SCALE;
    static final double LARGO = BASE * 1.85 * BaseSlimeEntity.BODY_SCALE;
    static final double GORDO = BASE * 3.2 * BaseSlimeEntity.BODY_SCALE;
    /** 最寬、最高的一般史萊姆（McSlimeEntities 裡寬高都不超過 0.78）。 */
    static final double WIDEST = 0.78 * BaseSlimeEntity.BODY_SCALE;

    @Test
    void hitboxesFitPassages() {
        assertTrue(NORMAL < 1.0 && WIDEST < 1.0, "一般史萊姆要能過 1 格寬、1 格高的走道：" + NORMAL + "、" + WIDEST);
        assertTrue(LARGO < 2.0, "Largo 要能過 2 格寬、2 格高的通道：" + LARGO);
        assertTrue(GORDO <= 3.01, "Gordo 碰撞箱約 3 格：" + GORDO);
    }

    @Test
    void corralStillHoldsLargoAndNormal() {
        var circle = CorralZoneSavedData.CorralZone.circle(0, 0, 4.0, 64.0, 1, false, false, false);
        var square = CorralZoneSavedData.CorralZone.polygon(List.of(
                new CorralZoneSavedData.Vertex2D(0, 0), new CorralZoneSavedData.Vertex2D(7, 0),
                new CorralZoneSavedData.Vertex2D(7, 7), new CorralZoneSavedData.Vertex2D(0, 7)), 64.0, 1, false, false, false);
        for (double w : new double[]{NORMAL, LARGO}) {
            double r = w / 2;
            // 圓形：站在內圈邊緣往外衝 → 被擋回圈內
            double x = 4.0 - r;
            var res = CorralZoneSavedData.enforceZone(circle, x, 64.0, 0, 0.4, 0, r, false);
            assertTrue(res.blocked(), "圓形 Corral 要擋住寬 " + w + " 的史萊姆");
            assertTrue(Math.hypot(res.newX(), res.newZ()) + r <= 4.0 + 1e-6, "擋下後整個碰撞箱要在圍欄內");
            // 方形：從中間往牆衝幾步，每步都套用圍欄，最後仍在圍欄內
            double px = 3.5, pz = 3.5;
            for (int i = 0; i < 40; i++) {
                var s = CorralZoneSavedData.enforceZone(square, px, 64.0, pz, 0.35, 0.0, r, false);
                px = s.blocked() ? s.newX() : px + 0.35;
                pz = s.blocked() ? s.newZ() : pz;
            }
            assertTrue(CorralZoneSavedData.isInsideHorizontally(square, px, pz), "方形 Corral 要關得住寬 " + w + " 的史萊姆");
        }
    }

    /** 直直衝進牆角的史萊姆不能從兩面牆的接點鑽出去（岩石滾動時發生過）。 */
    @Test
    void noCornerLetsARollingSlimeOut() {
        List<List<CorralZoneSavedData.Vertex2D>> shapes = new java.util.ArrayList<>();
        for (int n : new int[]{3, 4, 5, 8}) {
            List<CorralZoneSavedData.Vertex2D> v = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) v.add(new CorralZoneSavedData.Vertex2D(5 * Math.cos(2 * Math.PI * i / n + 0.3), 5 * Math.sin(2 * Math.PI * i / n + 0.3)));
            shapes.add(v);
        }
        // 凹進去的 L 形，邊的方向也反過來
        shapes.add(List.of(new CorralZoneSavedData.Vertex2D(-5, -5), new CorralZoneSavedData.Vertex2D(-5, 5), new CorralZoneSavedData.Vertex2D(0, 5),
                new CorralZoneSavedData.Vertex2D(0, 0), new CorralZoneSavedData.Vertex2D(5, 0), new CorralZoneSavedData.Vertex2D(5, -5)));
        for (var shape : shapes) {
            var zone = CorralZoneSavedData.CorralZone.polygon(shape, 64.0, 1, false, false, false);
            for (double w : new double[]{NORMAL, LARGO}) for (int deg = 0; deg < 360; deg += 3) {
                double x = shape.size() == 6 ? -2.5 : 0, z = shape.size() == 6 ? -2.5 : 0, vx = 0, vz = 0;
                for (int t = 0; t < 80; t++) {   // 遊戲裡的順序：先照上一刻的速度移動，再被圍欄擋
                    x += vx;
                    z += vz;
                    vx = 0.28 * Math.cos(Math.toRadians(deg));
                    vz = 0.28 * Math.sin(Math.toRadians(deg));
                    assertTrue(CorralZoneSavedData.isInsideHorizontally(zone, x, z), shape.size() + " 個角的圍欄，寬 " + w + "，方向 " + deg + "°，第 " + t + " 刻跑出去了");
                    var s = CorralZoneSavedData.enforceZone(zone, x, 64.0, z, vx, vz, w / 2, false);
                    if (s.blocked()) { x = s.newX(); z = s.newZ(); vx = s.newVx(); vz = s.newVz(); }
                }
            }
        }
    }

    /** 圍欄排在一起時，隔壁的牆先擋到也不能把牠推出自己的圍欄；清單順序不該有差。 */
    @Test
    void noCornerLetsASlimeOutBetweenNeighbours() {
        // 兩個、四個圍欄排在一起（正的和斜的），清單順序正反都要；照遊戲的做法：逐個圍欄檢查，第一個擋到的算數
        for (double tilt : new double[]{0.0, 0.4}) for (int many : new int[]{2, 4}) for (boolean turned : new boolean[]{false, true}) {
            List<CorralZoneSavedData.CorralZone> zones = new java.util.ArrayList<>();
            for (int k = 0; k < many; k++) {
                List<CorralZoneSavedData.Vertex2D> v = new java.util.ArrayList<>();
                for (int[] at : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
                    double px = 7.0 * (at[0] + k % 2), pz = 7.0 * (at[1] + k / 2);
                    v.add(new CorralZoneSavedData.Vertex2D(px * Math.cos(tilt) - pz * Math.sin(tilt), px * Math.sin(tilt) + pz * Math.cos(tilt)));
                }
                zones.add(CorralZoneSavedData.CorralZone.polygon(v, 64.0, 1, false, false, false));
            }
            List<CorralZoneSavedData.CorralZone> order = turned ? zones.reversed() : zones;
            for (var own : zones) for (double w : new double[]{NORMAL, LARGO}) for (double speed : new double[]{0.28, 0.85}) for (int deg = 0; deg < 360; deg += 5) {
                double x = own.midX(), z = own.midZ(), vx = 0, vz = 0;
                for (int t = 0; t < 40; t++) {
                    vx = speed * Math.cos(Math.toRadians(deg));
                    vz = speed * Math.sin(Math.toRadians(deg));
                    for (int look = 0; look < 2; look++) {   // 跨出那一步之前看一次，之後再看一次
                        for (var zone : order) {
                            var s = CorralZoneSavedData.enforceAmong(order, zone, q -> 64.0, x, 64.0, z, vx, vz, w / 2, false, 64.0);
                            if (s.blocked()) { x = s.newX(); z = s.newZ(); vx = s.newVx(); vz = s.newVz(); break; }
                        }
                        if (look == 0) { x += vx; z += vz; }
                        assertTrue(CorralZoneSavedData.isInsideHorizontally(own, x, z), many + " 個相鄰圍欄（斜 " + tilt + "，順序反過來 " + turned + "），寬 " + w + "，速度 " + speed + "，方向 " + deg + "°，第 " + t + " 刻跑出自己的圍欄");
                    }
                }
            }
        }
    }

    /** 一隻史萊姆在牆的高度以下會做的事，數字照遊戲：滾 0.28、撞開 0.45、長跳起跳 0.756、互擠每刻 0.05、地面摩擦 0.546。 */
    private static final class Mob {
        final CorralZoneSavedData.Held at = new CorralZoneSavedData.Held();
        double dx, dz;
        int roll, rest;
        boolean ground = true;
        final java.util.Set<Mob> bumped = new java.util.HashSet<>();
    }

    interface Walls { boolean hold(CorralZoneSavedData.Held m, int when); }   // 0 移動後，1 移動前，2 滾的那一步

    /** {在牆外的刻數, 最後跑掉幾隻, 最高跳到多高 ×100}；每 120 刻把一隻放到牆角旁邊。 */
    private static int[] crowd(int many, double width, int rocks, int ticks, long seed, CorralZoneSavedData.CorralZone own, Walls walls) {
        var r = new java.util.Random(seed);
        List<Mob> herd = new java.util.ArrayList<>();
        for (int i = 0; i < many; i++) {
            Mob m = new Mob();
            m.at.x = own.midX() + i % 2 * 3 - 1.5;
            m.at.z = own.midZ() + i / 2 % 2 * 3 - 1.5;
            m.at.y = 64;
            m.rest = r.nextInt(20);
            herd.add(m);
        }
        int out = 0, gone = 0;
        double top = 0;
        for (int t = 0; t < ticks; t++) for (int i = 0; i < many; i++) {
            Mob m = herd.get(i);
            var a = m.at;
            boolean away = !CorralZoneSavedData.isInsideHorizontally(own, a.x, a.z);
            if (t % 120 == i * 120 / many && (away || m.roll == 0)) {
                if (away) gone++;
                int corner = t / 120 + i;
                a.x = own.midX() + (corner % 2 * 2 - 1) * 2.0;
                a.z = own.midZ() + (corner / 2 % 2 * 2 - 1) * 2.0;
                a.y = 64;
                a.vx = a.vy = a.vz = 0;
                if (away) a.last = null;
            }
            // 想做的事
            if (m.roll > 33) { m.roll--; a.vx = a.vz = 0; }
            else if (m.roll > 0) {
                m.roll--;
                a.vx = m.dx * 0.28;
                a.vz = m.dz * 0.28;
                if (walls.hold(a, 2)) m.roll = 0;
                else for (Mob o : herd) if (o != m && Math.abs(o.at.x - a.x) < width + 0.3 && Math.abs(o.at.z - a.z) < width + 0.3 && Math.abs(o.at.y - a.y) < width + 0.3 && m.bumped.add(o)) {
                    if (o.ground) o.at.vy += Math.max(0, 0.22 - Math.max(0, o.at.vy));
                    o.at.vx += m.dx * 0.45;
                    o.at.vz += m.dz * 0.45;
                }
            } else if (m.ground && --m.rest <= 0) {
                double turn = r.nextDouble() * Math.PI * 2;
                m.dx = Math.cos(turn);
                m.dz = Math.sin(turn);
                m.rest = 8 + r.nextInt(14);
                if (i < rocks && r.nextBoolean()) { m.roll = 44; m.bumped.clear(); }
                else {
                    int hop = r.nextInt(5);
                    double dash = new double[]{0.18, 0.324, 0.144, 0.756, 0.576}[hop];
                    a.vx = m.dx * dash;
                    a.vz = m.dz * dash;
                    a.vy = new double[]{0.30, 0.36, 0.47, 0.39, 0.47}[hop];
                }
            }
            // 移動
            if (Math.hypot(a.vx, a.vz) > 0.2) walls.hold(a, 1);
            a.x += a.vx;
            a.y += a.vy;
            a.z += a.vz;
            double slow = m.ground ? 0.546 : 0.91;
            m.ground = a.y <= 64;
            if (m.ground) { a.y = 64; a.vy = 0; }
            a.vx *= slow;
            a.vz *= slow;
            a.vy = (a.vy - 0.08) * 0.98;
            for (Mob o : herd) {   // 原版的互擠
                double x = o.at.x - a.x, z = o.at.z - a.z, d = Math.max(Math.abs(x), Math.abs(z));
                if (o == m || d < 0.01 || d >= width || Math.abs(o.at.y - a.y) >= width) continue;
                double root = Math.sqrt(d), pow = Math.min(1, 1 / root) * 0.05 / root;
                a.vx -= x * pow;
                a.vz -= z * pow;
                o.at.vx += x * pow;
                o.at.vz += z * pow;
            }
            walls.hold(a, 0);
            top = Math.max(top, a.y - 64);
            if (!CorralZoneSavedData.isInsideHorizontally(own, a.x, a.z)) out++;
        }
        for (Mob m : herd) if (!CorralZoneSavedData.isInsideHorizontally(own, m.at.x, m.at.z)) gone++;
        return new int[]{out, gone, (int) (top * 100)};
    }

    private static boolean hold(List<CorralZoneSavedData.CorralZone> zones, CorralZoneSavedData.Held m, double radius, int when) {
        if (when == 0) return CorralZoneSavedData.enforce(zones, (zone, x, z) -> 64.0, m, radius, false, false);
        if (when == 1 && !CorralZoneSavedData.stepsThrough(zones, m.x, m.z, m.x + m.vx, m.z + m.vz)) return false;
        return CorralZoneSavedData.shorten(zones, (zone, x, z) -> 64.0, m, radius);
    }

    private static CorralZoneSavedData.CorralZone pen(double x0, double x1) {
        return CorralZoneSavedData.CorralZone.polygon(List.of(new CorralZoneSavedData.Vertex2D(x0, -3.5), new CorralZoneSavedData.Vertex2D(x1, -3.5),
                new CorralZoneSavedData.Vertex2D(x1, 3.5), new CorralZoneSavedData.Vertex2D(x0, 3.5)), 64.0, 1, false, false, false);
    }

    /** 三個圍欄共用牆，中間那個擠滿會滾的岩石：一刻都不能到牆外。（遊戲裡四隻粉紅岩石 Largo 曾有 2 隻跑到隔壁。） */
    @Test
    void aRollingCrowdStaysInItsOwnCorral() {
        var own = pen(-3.5, 3.5);
        List<CorralZoneSavedData.CorralZone> zones = List.of(pen(3.5, 10.5), own, pen(-10.5, -3.5));
        for (double w : new double[]{NORMAL, LARGO}) for (int many : new int[]{4, 6}) for (int seed = 0; seed < 5; seed++) {
            int[] got = crowd(many, w, many, 2400, seed, own, (m, when) -> hold(zones, m, w / 2, when));
            assertEquals(0, got[0], many + " 隻寬 " + w + " 的岩石，有幾刻在牆外");
            assertEquals(0, got[1], many + " 隻寬 " + w + " 的岩石，跑掉幾隻");
        }
    }

    /** 玩家用真空槍把牠搬進隔壁圍欄，不會被拉回原來那個；被擠過去的才拉回來。 */
    @Test
    void onlyARancherMovesASlimeIntoTheNextCorral() {
        var own = pen(-3.5, 3.5);
        for (var zones : List.of(List.of(own, pen(3.5, 10.5)), List.of(pen(3.5, 10.5), own))) for (boolean carried : new boolean[]{true, false}) {
            var m = new CorralZoneSavedData.Held();
            m.x = 2.4;
            m.y = 64;
            CorralZoneSavedData.enforce(zones, (zone, x, z) -> 64.0, m, NORMAL / 2, false, false);
            m.x = 4.6;
            for (int t = 0; t < 40; t++) CorralZoneSavedData.enforce(zones, (zone, x, z) -> 64.0, m, NORMAL / 2, false, carried && t < 20);
            assertEquals(!carried, CorralZoneSavedData.isInsideHorizontally(own, m.x, m.z), carried ? "玩家搬過去的留在隔壁" : "被擠過去的放回來");
        }
    }

    /** 不管站在圍欄裡哪裡、往哪衝，先看過圍欄再走的那一步都不會到牆外；連走三步也一樣。圍欄有方有圓，旁邊也有圍欄。 */
    @Test
    void noStepLeadsThroughAWall() {
        var own = pen(-3.5, 3.5);
        var round = CorralZoneSavedData.CorralZone.circle(0, 20, 3.5, 64.0, 1, false, false, false);
        List<CorralZoneSavedData.CorralZone> zones = List.of(pen(3.5, 10.5), own, pen(-10.5, -3.5), round);
        var r = new java.util.Random(3);
        for (int i = 0; i < 400000; i++) {
            var in = i % 4 == 0 ? round : own;
            double w = i % 2 == 0 ? NORMAL : LARGO, turn = r.nextDouble() * Math.PI * 2, speed = r.nextDouble() * 1.2;
            var m = new CorralZoneSavedData.Held();
            m.y = 64;
            do {
                m.x = in.midX() + (r.nextDouble() - 0.5) * 7;
                m.z = in.midZ() + (r.nextDouble() - 0.5) * 7;
            } while (!CorralZoneSavedData.isInsideHorizontally(in, m.x, m.z));
            m.vx = Math.cos(turn) * speed;
            m.vz = Math.sin(turn) * speed;
            String from = "寬 " + w + " 從 " + m.x + ", " + m.z + " 以 " + m.vx + ", " + m.vz;
            for (int step = 0; step < 3; step++) {
                if (i % 3 == 0) hold(zones, m, w / 2, 0);
                else hold(zones, m, w / 2, 1);
                m.x += m.vx;
                m.z += m.vz;
                assertTrue(CorralZoneSavedData.isInsideHorizontally(in, m.x, m.z), from + " 第 " + step + " 步到了牆外");
            }
        }
    }

    /** 速度在 0.2 上下貼著牆走，有沒有在移動前先看圍欄，位置都一樣：不會一跳一跳。 */
    @Test
    void walkingAlongTheWallIsSmooth() {
        for (double w : new double[]{NORMAL, LARGO}) for (int deg = 0; deg <= 80; deg += 10) {
            List<CorralZoneSavedData.CorralZone> zones = List.of(pen(3.5, 10.5), pen(-3.5, 3.5));
            var r = new java.util.Random(deg);
            CorralZoneSavedData.Held now = new CorralZoneSavedData.Held(), main = new CorralZoneSavedData.Held();
            now.y = main.y = 64;
            for (int t = 0; t < 200; t++) {
                double speed = 0.2 + (r.nextDouble() - 0.5) * 0.1, vx = speed * Math.cos(Math.toRadians(deg)), vz = speed * Math.sin(Math.toRadians(deg)) * (t / 10 % 2 * 2 - 1);
                for (var m : List.of(now, main)) {
                    m.vx = vx;
                    m.vz = vz;
                    if (m == now && speed > 0.2) hold(zones, m, w / 2, 1);
                    m.x += m.vx;
                    m.z += m.vz;
                    m.vx *= 0.546;
                    m.vz *= 0.546;
                    hold(zones, m, w / 2, 0);
                }
                assertTrue(Math.hypot(now.x - main.x, now.z - main.z) < 1e-6, "寬 " + w + "，方向 " + deg + "°，第 " + t + " 刻：有看和沒看差了 " + Math.hypot(now.x - main.x, now.z - main.z));
            }
        }
    }

    /** 一直被推在牆邊，再被擠過共用牆：放回來，不能因為上次的位置太舊就留在隔壁。 */
    @Test
    void pressedAgainstTheWallItIsStillFetchedBack() {
        var own = pen(-3.5, 3.5);
        List<CorralZoneSavedData.CorralZone> zones = List.of(pen(3.5, 10.5), own);
        for (double w : new double[]{NORMAL, LARGO}) {
            var m = new CorralZoneSavedData.Held();
            m.y = 64;
            hold(zones, m, w / 2, 0);
            m.x = 3.3;   // 一下子到牆邊，之後每一刻都被牆擋著
            for (int t = 0; t < 10; t++) { m.vx = 0.2; hold(zones, m, w / 2, 0); m.x += 0.2; }
            hold(zones, m, w / 2, 0);
            m.x = 3.7;
            hold(zones, m, w / 2, 0);
            assertTrue(CorralZoneSavedData.isInsideHorizontally(own, m.x, m.z), "寬 " + w + " 的被擠過去要放回來，現在在 " + m.x);
        }
    }
}
