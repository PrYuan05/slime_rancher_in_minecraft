package com.pryuan.mcslime.client.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.CuboidRotation;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The edge of the labyrinth's common bronze: a strip one pixel wide along both sides of a trim's broad faces, lit along the side that looks up and dark
 * along the one that looks down. A face's own picture lies on the world ({@link LaidQuad}) and does not know where its bar ends.
 *
 * <p>A strip begins on the edge of its face and rises from there. So nobody sees between the two, not even from beside the bar, and wherever it meets the
 * face of another piece it cuts through it instead of lying in it.
 *
 * <p>Blockstate JSON ({@link PartsBlockDefinition}): {@code "rims": {"bronze_mid": ["bronze_flat_hi", "bronze_low"]}} names for the faces of a slot the
 * slot of the lit strip and that of the dark one. Without the second a side that looks down has no strip.
 */
final class TrimRims {
    /** Pixels that a strip's inner side stands before its face. Trims lie on eighths of a pixel, and those of two colours at least a quarter apart. */
    static final float LIFT = 3 / 16F;
    /** A face narrower than 4 pixels has no edge, there would be little left of it. (Turned bars are cut to an eighth of a pixel, hence not quite 4.) */
    private static final float BROAD = 3.9F;

    /** One strip: its four corners in blocks, round against the clock for someone who looks at it, and the slot of its picture. */
    record Rim(List<Vector3f> corners, String slot) {}

    static List<Rim> of(CuboidModelElement bar, Map<String, List<String>> rims) {
        List<Rim> strips = new ArrayList<>();
        bar.faces().forEach((side, face) -> {
            List<String> slots = rims.get(face.texture().substring(1));
            if (slots != null) add(bar, side, slots, strips);
        });
        return strips;
    }

    private static void add(CuboidModelElement bar, Direction side, List<String> slots, List<Rim> strips) {
        int out = side.getAxis().ordinal(), along = out == 0 ? 1 : 0, across = out == 2 ? 1 : 2;
        boolean joined = open(bar, along) != open(bar, across);
        if (joined ? open(bar, across) : size(bar, along) < size(bar, across)) {
            int other = along;
            along = across;
            across = other;
        }
        if (!joined && size(bar, out) > size(bar, along) || size(bar, across) < BROAD) return;          // the end of a bar, or a narrow face
        boolean ahead = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        float front = ahead ? bar.to().get(out) : bar.from().get(out);
        for (int way = -1; way <= 1; way += 2) {
            Vector3f towards = new Vector3f().setComponent(across, way);
            if (bar.rotation() != null) bar.rotation().transform().transformDirection(towards);
            int look = towards.y > -0.1F ? 0 : 1;                                                       // level: both sides are lit
            if (look >= slots.size()) continue;
            float edge = way > 0 ? bar.to().get(across) : bar.from().get(across);
            List<Vector3f> corners = new ArrayList<>(4);
            for (int i = 0; i < 4; i++) {
                Vector3f at = new Vector3f();
                at.setComponent(out, i < 2 ? front : ahead ? front + LIFT : front - LIFT);
                at.setComponent(along, i == 0 || i == 3 ? bar.from().get(along) : bar.to().get(along));
                at.setComponent(across, i < 2 ? edge : edge - way);
                corners.add(turned(at.div(16), bar.rotation()));
            }
            Vector3f outwards = side.getUnitVec3f().get(new Vector3f());
            if (bar.rotation() != null) bar.rotation().transform().transformDirection(outwards);
            Vector3f normal = new Vector3f(corners.get(1)).sub(corners.get(0)).cross(new Vector3f(corners.get(3)).sub(corners.get(0)));
            strips.add(new Rim(normal.dot(outwards) > 0 ? List.copyOf(corners) : List.copyOf(corners.reversed()), slots.get(look)));
        }
    }

    /** Whether a bar has no face at either end of {@code axis}: there the next pieces of the same strip or ring go on, however short this one is. */
    private static boolean open(CuboidModelElement bar, int axis) {
        return bar.faces().keySet().stream().noneMatch(side -> side.getAxis().ordinal() == axis);
    }

    private static float size(CuboidModelElement bar, int axis) {
        return bar.to().get(axis) - bar.from().get(axis);
    }

    /** As the game turns the corners of the bar itself. */
    private static Vector3f turned(Vector3f at, CuboidRotation rotation) {
        if (rotation == null) return at;
        Vector3fc middle = rotation.origin();
        return rotation.transform().transformPosition(at.sub(middle)).add(middle);
    }

    private TrimRims() {}
}
