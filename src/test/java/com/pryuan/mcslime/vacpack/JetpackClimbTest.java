package com.pryuan.mcslime.vacpack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.block.GeyserBlock;
import com.pryuan.mcslime.block.GordoGeyserBlock;
import com.pryuan.mcslime.block.LabyrinthBounceBloomBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import org.junit.jupiter.api.Test;

/** Flies a player tick by tick as VacpackEquipClient does, with the game's gravity (0.08) and drag (0.98). */
class JetpackClimbTest {
    private static final double CAP = 12;

    private static double top(double start, boolean holdAllTheWay) {
        JetpackClimb climb = new JetpackClimb();
        climb.tick(0, 0, true);
        double y = 0, v = start, top = 0;
        boolean fell = false;
        for (int i = 0; i < 800; i++) {
            climb.tick(y, v, false);
            fell |= v <= 0;
            if ((holdAllTheWay || fell) && !climb.carried(v)) {
                if (climb.climbed(y) < CAP) {
                    climb.push();
                    v = JetpackClimb.pushed(v);
                } else if (v > 0) v = 0;
            }
            y += v;
            v = (v - 0.08) * 0.98;
            top = Math.max(top, y);
        }
        return top;
    }

    @Test
    void fromTheGroundItClimbsItsCap() {
        assertEquals(CAP, top(0.42, true), 0.5);
        assertEquals(CAP, top(0.42, false), 0.5, "a jump first, the jetpack at the top of it");
    }

    @Test
    void afterAThrowItClimbsItsCapFromTheTop() {
        for (double v : new double[]{LabyrinthBounceBloomBlock.LAUNCH_VELOCITY_Y, GeyserBlock.LAUNCH_VELOCITY_Y, GordoGeyserBlock.LAUNCH_VELOCITY_Y, LabyrinthGeyserBlockEntity.speedFor(42)}) {
            double thrown = LabyrinthGeyserBlockEntity.rise(v);
            assertEquals(thrown + CAP, top(v, false), 1, "pressed at the top of a throw of " + thrown);
            assertEquals(thrown + CAP, top(v, true), 2, "held all the way through a throw of " + thrown);
        }
    }
}
