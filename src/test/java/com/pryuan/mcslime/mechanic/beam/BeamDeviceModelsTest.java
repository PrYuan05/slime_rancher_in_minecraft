package com.pryuan.mcslime.mechanic.beam;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The light puzzle's models against the numbers its beams are drawn with: light meets the part that takes it in and comes out of the one that sends it. */
class BeamDeviceModelsTest {
    private static final Vec3 NORTH = new Vec3(0, 0, -1), SOUTH = new Vec3(0, 0, 1);

    /** The projector's glass ball sticks out behind it, just as far as a beam from there runs; so it does at 45 degrees and with the dish turned up. */
    @Test
    void lightEndsInTheProjectorsBall() throws IOException {
        for (String light : new String[]{"off", "on"}) for (String pose : new String[]{"level", "up"}) {
            assertEquals(RadiantBeamNetwork.PROJECTOR_DISC + 0.0125, surface(NORTH, "beam_projector/" + pose + "_" + light), 0.0125, pose + " " + light);
            assertEquals(RadiantBeamNetwork.PROJECTOR_DISC + 0.0125, surface(new Vec3(1, 0, -1), "beam_projector/" + pose + "_diagonal_" + light), 0.0125, pose + " diagonal " + light);
        }
    }

    /** It starts between the dish's floor and its rim; one that goes up starts under the floor, where it cannot be seen. */
    @Test
    void lightComesOutOfTheDish() throws IOException {
        double floor = surface(SOUTH, "beam_projector/level_on"), up = surface(new Vec3(0, -1, 0), "beam_projector/up_on");
        assertEquals(floor, up, 1.0E-3, "one dish, turned");
        assertTrue(floor < RadiantBeamNetwork.PROJECTOR_LENS && RadiantBeamNetwork.PROJECTOR_LENS - floor < 0.03, "floor " + floor);
        assertTrue(up > RadiantBeamNetwork.PROJECTOR_TOP, "floor " + up);
    }

    @Test
    void lightComesOutOfTheEmittersFace() throws IOException {
        assertTrue(surface(SOUTH, "beam_emitter") > RadiantBeamNetwork.SOURCE_LENS, "it starts inside the face");
    }

    @Test
    void lightEndsAtTheReceiversBall() throws IOException {
        for (int a = 0; a < 360; a += 15) {
            Vec3 way = new Vec3(Math.sin(Math.toRadians(a)), 0, Math.cos(Math.toRadians(a)));
            assertEquals(RadiantBeamNetwork.ORB, surface(way, "beam_receiver/on", "beam_receiver/glass_on"), 0.03, a + " degrees");
        }
    }

    /** How far from the middle of the upper block, in blocks, a ray along {@code way} through it first meets a face that looks towards it. */
    private static double surface(Vec3 way, String... models) throws IOException {
        Vector3d dir = new Vector3d(way.x, way.y, way.z).normalize(), start = new Vector3d(8, 24, 8).fma(-64, dir);
        double first = Double.MAX_VALUE;
        for (String model : models) for (JsonElement j : JsonParser.parseString(Files.readString(models().resolve(model + ".json"))).getAsJsonObject().getAsJsonArray("elements")) {
            JsonObject e = j.getAsJsonObject();
            Vector3d from = vec(e.getAsJsonArray("from")), to = vec(e.getAsJsonArray("to")), p = new Vector3d(start), d = new Vector3d(dir);
            if (e.has("rotation")) {                                      // the ray turned back, in place of the box turned
                JsonObject r = e.getAsJsonObject("rotation");
                Vector3d origin = vec(r.getAsJsonArray("origin"));
                Matrix3d back = new Matrix3d();
                if (r.has("axis")) back.rotate(Math.toRadians(r.get("angle").getAsDouble()), vec(r.get("axis").getAsString()));
                else back.rotateZ(turn(r, "z")).rotateY(turn(r, "y")).rotateX(turn(r, "x"));
                back.transpose();
                back.transform(p.sub(origin)).add(origin);
                back.transform(d);
            }
            for (String face : e.getAsJsonObject("faces").keySet()) {
                int axis = switch (face) { case "west", "east" -> 0; case "down", "up" -> 1; default -> 2; };
                boolean far = face.equals("east") || face.equals("up") || face.equals("south");
                if (d.get(axis) * (far ? 1 : -1) > -1.0E-9) continue;     // looks away
                double t = ((far ? to : from).get(axis) - p.get(axis)) / d.get(axis);
                boolean in = t > 0;
                for (int i = 0; i < 3; i++) if (i != axis) in &= p.get(i) + t * d.get(i) >= from.get(i) - 1.0E-6 && p.get(i) + t * d.get(i) <= to.get(i) + 1.0E-6;
                if (in) first = Math.min(first, t);
            }
        }
        return (64 - first) / 16;
    }

    private static Vector3d vec(JsonArray a) { return new Vector3d(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()); }

    private static Vector3d vec(String axis) { return new Vector3d(axis.equals("x") ? 1 : 0, axis.equals("y") ? 1 : 0, axis.equals("z") ? 1 : 0); }

    private static double turn(JsonObject r, String axis) { return r.has(axis) ? Math.toRadians(r.get(axis).getAsDouble()) : 0; }

    /** The models' folder; the tests may run from below the project's own. */
    private static Path models() {
        Path cur = Path.of("").toAbsolutePath();
        while (!Files.exists(cur.resolve("build.gradle"))) cur = cur.getParent();
        return cur.resolve("src/main/resources/assets/mcslime/models/block");
    }
}
