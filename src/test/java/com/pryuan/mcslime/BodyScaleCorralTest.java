package com.pryuan.mcslime;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 史萊姆整體放大（BODY_SCALE）之後：碰撞箱寬度、走道通行，以及 Corral 圍欄還關得住 Largo。
 * 碰撞箱 = EntityType 的 0.75 格 × Attributes.SCALE（LivingEntity.getDimensions 會乘 getScale）。
 */
class BodyScaleCorralTest {
    static final double BASE = 0.75;
    static final double NORMAL = BASE * BaseSlimeEntity.BODY_SCALE;
    static final double LARGO = BASE * 1.85 * BaseSlimeEntity.BODY_SCALE;
    static final double GORDO = BASE * 3.2 * BaseSlimeEntity.BODY_SCALE;

    @Test
    void hitboxesFitPassages() {
        assertTrue(NORMAL < 1.0, "一般史萊姆要能過 1 格寬的走道：" + NORMAL);
        assertTrue(NORMAL * 0.85 / 0.75 < 2.0, "最高的一般史萊姆（0.85 高）要能過 2 格高的通道");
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
}
