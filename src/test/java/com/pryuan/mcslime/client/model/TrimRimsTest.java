package com.pryuan.mcslime.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.math.Quadrant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.CuboidRotation;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The common bronze's edge lies along the sides of a bar's broad faces, begins on their edge and looks the way they do. */
class TrimRimsTest {
    private static final Map<String, List<String>> RIMS = Map.of("bronze_mid", List.of("lit", "dark"), "bronze_deep", List.of("lit"));

    private static CuboidModelElement bar(Vector3f from, Vector3f to, CuboidRotation rotation, String slot, Direction... sides) {
        Map<Direction, CuboidFace> faces = new EnumMap<>(Direction.class);
        for (Direction side : sides) faces.put(side, new CuboidFace(null, -1, "#" + slot, null, Quadrant.R0));
        return new CuboidModelElement(from, to, faces, rotation, Direction.UP, 0);
    }

    /** x0, y0, z0, x1, y1, z1 in pixels, and the slot. */
    private static String place(TrimRims.Rim rim) {
        Vector3f low = new Vector3f(Float.MAX_VALUE), high = new Vector3f(-Float.MAX_VALUE);
        for (Vector3f c : rim.corners()) {
            low.min(c);
            high.max(c);
        }
        low.mul(16);
        high.mul(16);
        return low.x + " " + low.y + " " + low.z + " " + high.x + " " + high.y + " " + high.z + " " + rim.slot();
    }

    @Test
    void aWallsBarIsLitAboveAndDarkBelow() {
        List<TrimRims.Rim> rims = TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 4, 14), null, "bronze_mid", Direction.SOUTH), RIMS);
        assertEquals(List.of("0.0 0.0 14.0 16.0 1.0 14.1875 dark", "0.0 3.0 14.0 16.0 4.0 14.1875 lit"), rims.stream().map(TrimRimsTest::place).toList());
    }

    @Test
    void aLevelFaceIsLitOnBothSides() {
        List<TrimRims.Rim> rims = TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 4, 14), null, "bronze_mid", Direction.UP), RIMS);
        assertEquals(List.of("0.0 4.0 6.0 16.0 4.1875 7.0 lit", "0.0 4.0 13.0 16.0 4.1875 14.0 lit"), rims.stream().map(TrimRimsTest::place).toList());
    }

    /** A piece of a tall ring, higher than it is long: its missing faces tell where the next pieces go on, its lines are not to cross the ring there. */
    @Test
    void aShortPieceOfARingKeepsItsLines() {
        CuboidModelElement piece = bar(new Vector3f(6, 0, 4), new Vector3f(9, 16, 12), null, "bronze_mid", Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN);
        List<String> rims = TrimRims.of(piece, RIMS).stream().map(TrimRimsTest::place).toList();
        assertTrue(rims.contains("9.0 0.0 4.0 9.1875 1.0 12.0 dark") && rims.contains("9.0 15.0 4.0 9.1875 16.0 12.0 lit") && rims.size() == 4, rims.toString());
        CuboidModelElement whole = bar(new Vector3f(6, 0, 4), new Vector3f(9, 16, 12), null, "bronze_mid", Direction.values());
        assertTrue(TrimRims.of(whole, RIMS).stream().map(TrimRimsTest::place).anyMatch("9.0 0.0 4.0 9.1875 16.0 5.0 lit"::equals), "a post of its own runs upwards");
    }

    @Test
    void endsNarrowFacesAndOtherSlotsHaveNone() {
        assertTrue(TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 4, 14), null, "bronze_mid", Direction.EAST, Direction.WEST), RIMS).isEmpty(), "the ends of a bar: its strips would cross every joint");
        assertTrue(TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 3, 14), null, "bronze_mid", Direction.SOUTH), RIMS).isEmpty(), "three pixels are too narrow");
        assertTrue(TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 4, 14), null, "copper_mid", Direction.values()), RIMS).isEmpty(), "the greenhouse's copper has none");
        assertEquals(1, TrimRims.of(bar(new Vector3f(0, 0, 6), new Vector3f(16, 4, 14), null, "bronze_deep", Direction.SOUTH), RIMS).size(), "no dark strip on the darkest bronze");
    }

    @Test
    void onATurnedBarTheyLieOnItsFacesAndLookOutwards() {
        Random random = new Random(11);
        int seen = 0;
        for (int i = 0; i < 400; i++) {
            Vector3f half = new Vector3f(1 + random.nextFloat() * 7, 1 + random.nextFloat() * 7, 1 + random.nextFloat() * 7), middle = new Vector3f(8, 8, 8);
            CuboidRotation turn = new CuboidRotation(new Vector3f(middle).div(16), new CuboidRotation.EulerXYZRotation(random.nextFloat() * 180 - 90, random.nextFloat() * 180 - 90, random.nextFloat() * 180 - 90), false);
            for (Direction side : Direction.values()) {
                for (TrimRims.Rim rim : TrimRims.of(bar(new Vector3f(middle).sub(half), new Vector3f(middle).add(half), turn, "bronze_mid", side), RIMS)) {
                    seen++;
                    List<Vector3f> back = new ArrayList<>();
                    for (Vector3f c : rim.corners()) back.add(turn.transform().transpose(new org.joml.Matrix4f()).transformDirection(new Vector3f(c).sub(turn.origin())).mul(16));
                    int out = side.getAxis().ordinal(), step = side.getAxisDirection().getStep(), low = 0;
                    Vector3f outer = new Vector3f(), inner = new Vector3f();
                    for (Vector3f c : back) {
                        float rise = c.get(out) * step - half.get(out);
                        boolean onEdge = Math.abs(rise) < 1e-3;
                        assertTrue(onEdge || Math.abs(rise - TrimRims.LIFT) < 1e-3, "on its face or close before it: " + rise);
                        if (onEdge) low++;
                        (onEdge ? outer : inner).add(c);
                        for (int k = 0; k < 3; k++) if (k != out) assertTrue(Math.abs(c.get(k)) < half.get(k) + 1e-3, "not past the bar");
                    }
                    assertEquals(2, low, "one side of it lies on the face");
                    assertTrue(outer.setComponent(out, 0).length() > inner.setComponent(out, 0).length(), "the one on the edge");
                    float longest = 0;
                    for (int k = 0; k < 3; k++) if (k != out) longest = Math.max(longest, half.get(k) * 2);
                    Vector3f normal = new Vector3f(back.get(1)).sub(back.get(0)).cross(new Vector3f(back.get(3)).sub(back.get(0)));
                    assertEquals(longest, normal.get(out) * step, 1e-2, "one pixel wide, as long as the bar, seen from outside");
                    Vector3f edge = new Vector3f(rim.corners().get(0)).add(rim.corners().get(1)).add(rim.corners().get(2)).add(rim.corners().get(3)).div(4);
                    Vector3f front = turn.transform().transformDirection(side.getUnitVec3f().get(new Vector3f())).mul((half.get(out) + TrimRims.LIFT / 2) / 16).add(turn.origin());
                    if (Math.abs(edge.y - front.y) * 16 > 1) assertEquals(edge.y > front.y ? "lit" : "dark", rim.slot(), "lit above, dark below");
                }
            }
        }
        assertTrue(seen > 500, "faces with an edge: " + seen);
    }
}
