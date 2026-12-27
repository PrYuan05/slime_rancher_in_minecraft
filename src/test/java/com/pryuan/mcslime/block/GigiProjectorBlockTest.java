package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Gigi's projector: what can be bumped into, and where she stands, turn with the model the blockstate shows. */
class GigiProjectorBlockTest {
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject json(String path) throws IOException {
        try (var in = GigiProjectorBlockTest.class.getResourceAsStream("/assets/mcslime/" + path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static float angle(JsonObject turn, String axis) {
        if (turn.has("axis")) return turn.get("axis").getAsString().equals(axis) ? turn.get("angle").getAsFloat() : 0;
        return turn.has(axis) ? turn.get(axis).getAsFloat() : 0;
    }

    /** The box round a model, in px, turned about the middle of its block as a blockstate's y does it. */
    private static AABB box(String model, int y) throws IOException {
        AABB all = null;
        for (JsonElement e : json("models/block/" + model + ".json").getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            Vector3f a = vec(el.getAsJsonArray("from")), b = vec(el.getAsJsonArray("to"));
            JsonObject turn = el.getAsJsonObject("rotation");
            for (int k = 0; k < 8; k++) {
                Vector3f v = new Vector3f((k & 1) == 0 ? a.x : b.x, (k & 2) == 0 ? a.y : b.y, (k & 4) == 0 ? a.z : b.z);
                if (turn != null) {
                    Vector3f o = vec(turn.getAsJsonArray("origin"));
                    new Matrix3f().rotationZYX((float) Math.toRadians(angle(turn, "z")), (float) Math.toRadians(angle(turn, "y")), (float) Math.toRadians(angle(turn, "x"))).transform(v.sub(o)).add(o);
                }
                v.sub(8, 0, 8).rotateY((float) Math.toRadians(-y)).add(8, 0, 8);
                AABB at = new AABB(v.x, v.y, v.z, v.x, v.y, v.z);
                all = all == null ? at : all.minmax(at);
            }
        }
        return all;
    }

    private static int turn(String model, Direction front) throws IOException {
        for (JsonElement part : json("blockstates/gigi_projector.json").getAsJsonArray("multipart")) {
            JsonObject apply = part.getAsJsonObject().getAsJsonObject("apply");
            if (apply.get("model").getAsString().equals("mcslime:block/" + model) && part.getAsJsonObject().getAsJsonObject("when").get("facing").getAsString().equals(front.getSerializedName()))
                return apply.has("y") ? apply.get("y").getAsInt() : 0;
        }
        throw new AssertionError("no " + model + " for " + front);
    }

    @Test
    void theShapeAndTheLensTurnWithTheModel() throws IOException {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            AABB shown = box("gigi_projector", turn("gigi_projector", front)), solid = GigiProjectorBlock.shape(front).bounds();
            for (Direction.Axis axis : Direction.Axis.values()) {
                assertEquals(shown.min(axis), solid.min(axis) * 16, 1.3, front + ": low end along " + axis);
                assertEquals(shown.max(axis), solid.max(axis) * 16, 1.3, front + ": high end along " + axis);
            }
            assertTrue(shown.minX >= -0.01 && shown.minZ >= -0.01 && shown.maxX <= 16.01 && shown.maxZ <= 16.01 && shown.minY >= 0, front + ": it stands out of its block: " + shown);
            Vec3 feet = GigiProjectorBlock.lens(BlockPos.ZERO, front).scale(16);
            for (String lens : new String[]{"gigi_projector_on", "gigi_projector_off"}) {
                AABB glass = box(lens, turn(lens, front));
                assertEquals(glass.getCenter().x, feet.x, 0.02, front + ": " + lens);
                assertEquals(glass.getCenter().z, feet.z, 0.02, front + ": " + lens);
                assertTrue(feet.y >= glass.maxY - 0.01 && feet.y < glass.maxY + 0.2, front + ": her feet at " + feet.y + ", the glass ends at " + glass.maxY);
            }
        }
    }
}
