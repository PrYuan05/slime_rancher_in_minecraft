package com.pryuan.mcslime.mechanic.disruption;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.VisibleForTesting;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Where SR2 has its walls of rainbow flames, in the buildings of the Labyrinth's map: {@code flame_walls.json}, read alike by
 * the server and the client. {@code scripts/sr2/flame_walls.py} writes it: heights are SR2's, feet stand on our floors.
 */
public final class FlameWalls {
    record Place(String building, Identifier zone, FlameWall wall) {}

    static final List<Place> PLACES = read();

    /** The buildings with flames: all of them stand on the Labyrinth's map (FlameWallsTest). */
    public static final Set<String> ON_THE_MAP = PLACES.stream().map(Place::building).collect(Collectors.toUnmodifiableSet());

    private FlameWalls() {}

    /** The walls that burn while this area is disrupted. */
    public static List<FlameWall> of(Identifier zone) {
        return of(zone, ON_THE_MAP);
    }

    @VisibleForTesting
    public static List<FlameWall> of(Identifier zone, Set<String> buildings) {
        return PLACES.stream().filter(p -> p.zone.equals(zone) && buildings.contains(p.building)).map(Place::wall).toList();
    }

    private static List<Place> read() {
        try (var in = FlameWalls.class.getResourceAsStream("/data/mcslime/labyrinth/flame_walls.json")) {
            if (in == null) throw new IOException("flame_walls.json is missing");
            JsonArray all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
            List<Place> out = new ArrayList<>();
            for (JsonElement e : all) {
                JsonObject o = e.getAsJsonObject();
                out.add(new Place(o.get("building").getAsString(), Identifier.parse(o.get("zone").getAsString()),
                        new FlameWall(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(), o.get("yaw").getAsFloat(),
                                o.get("width").getAsFloat(), o.get("height").getAsFloat(), o.get("radius").getAsFloat(), o.get("seed").getAsInt())));
            }
            return List.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
