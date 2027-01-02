package com.pryuan.mcslime.mechanic.corefight;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the last battle's things stand, seen from the middle of the hall ({@code core_fight.json}, which says how it counts). A hall that is
 * turned in the world turns them with it ({@link CoreFightArenas.Arena}).
 */
public record CoreFightPlaces(Hall hall, Barrier barrier, List<BlockPos> growths, List<BlockPos> waterStands, List<Intake> intakes, BlockPos sprinkler,
                              BlockPos exitFrom, BlockPos exitTo, Slimes slimes) {
    /** Who is in here takes part: Gigi's room belongs to it. */
    public record Hall(int radius, int bottom, int top) {}

    /** Round the core, upright. */
    public record Barrier(int x, int z, int radius, int bottom, int top) {}

    /** The lowest block on its left, seen from the front, and where its front looks; its gauge is one more block to the right. */
    public record Intake(BlockPos at, Direction facing) {}

    /** The arena's own slimes come up on this height, in a ring so far from the middle. */
    public record Slimes(int y, int from, int to) {}

    /** The Prisma Core hall. */
    public static final CoreFightPlaces HALL = read("/data/mcslime/labyrinth/core_fight.json");

    static CoreFightPlaces read(String path) {
        try (var in = CoreFightPlaces.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException(path + " is missing");
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject hall = o.getAsJsonObject("hall"), barrier = o.getAsJsonObject("barrier"), exit = o.getAsJsonObject("exit"), slimes = o.getAsJsonObject("slimes");
            List<Intake> intakes = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("intakes")) {
                String facing = e.getAsJsonObject().get("facing").getAsString();
                Direction to = Direction.byName(facing);
                if (to == null || to.getAxis().isVertical()) throw new IOException(path + ": an intake cannot face " + facing);
                intakes.add(new Intake(pos(e.getAsJsonObject().get("at")), to));
            }
            return new CoreFightPlaces(new Hall(num(hall, "radius"), num(hall, "bottom"), num(hall, "top")),
                    new Barrier(num(barrier, "x"), num(barrier, "z"), num(barrier, "radius"), num(barrier, "bottom"), num(barrier, "top")),
                    all(o.getAsJsonArray("growths")), all(o.getAsJsonArray("water_stands")), List.copyOf(intakes), pos(o.get("sprinkler")),
                    pos(exit.get("from")), pos(exit.get("to")), new Slimes(num(slimes, "y"), num(slimes, "from"), num(slimes, "to")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Where somebody belongs who stands in the way out or beyond it, as the hall counts: just inside. Null for all others. A battle shuts the way
     * out, so who came back to it would be left outside, and who stood in the doorway would be walled in.
     */
    @Nullable Vec3 insideTheExit(Vec3 p) {
        boolean alongX = exitFrom.getX() == exitTo.getX();
        int out = alongX ? exitFrom.getX() : exitFrom.getZ(), from = alongX ? exitFrom.getZ() : exitFrom.getX(), to = alongX ? exitTo.getZ() : exitTo.getX();
        double far = (alongX ? p.x : p.z) * Integer.signum(out), side = alongX ? p.z : p.x;
        if (far < Math.abs(out) - 0.75D || side < Math.min(from, to) - 0.5D || side > Math.max(from, to) + 0.5D || p.y < exitFrom.getY() - 0.5D || p.y > exitTo.getY() + 1) return null;
        double in = (Math.abs(out) - 1.5D) * Integer.signum(out);
        return alongX ? new Vec3(in, p.y, p.z) : new Vec3(p.x, p.y, in);
    }

    private static int num(JsonObject o, String key) { return o.get(key).getAsInt(); }

    private static BlockPos pos(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static List<BlockPos> all(JsonArray a) {
        List<BlockPos> out = new ArrayList<>();
        for (JsonElement e : a) out.add(pos(e));
        return List.copyOf(out);
    }
}
