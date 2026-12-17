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
}
