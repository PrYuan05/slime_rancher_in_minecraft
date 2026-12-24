package com.pryuan.mcslime.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The film of an unstable wall: one sheet over all its blocks, whatever the doorway. */
class UnstableFilmTest {
    private static final BlockPos AT = new BlockPos(-188, 59, 225);

    private static Set<BlockPos> box(BlockPos from, int x, int y, int z) {
        Set<BlockPos> all = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(from, from.offset(x - 1, y - 1, z - 1))) all.add(p.immutable());
        return all;
    }

    /** One wall is one film, all its faces look outwards, and where two faces of one side meet, the film goes on. */
    private static UnstableFilm.Film one(Set<BlockPos> blocks, float width, float height, int faces) {
        List<UnstableFilm.Film> films = UnstableFilm.films(List.of(AT), blocks::contains, (p, d) -> true);
        assertEquals(1, films.size());
        UnstableFilm.Film film = films.getFirst();
        assertEquals(width, film.width());
        assertEquals(height, film.height());
        float[] v = film.vertices();
        assertEquals(faces * 6 * UnstableFilm.VERTEX, v.length);
        Map<String, String> places = new HashMap<>();
        for (int t = 0; t < v.length; t += 3 * UnstableFilm.VERTEX) {
            Vector3f[] p = new Vector3f[3];
            for (int i = 0; i < 3; i++) p[i] = new Vector3f(v[t + 5 * i], v[t + 5 * i + 1], v[t + 5 * i + 2]);
            Vector3f normal = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[2]).sub(p[0]));
            assertEquals(1.0F, normal.length(), 1.0E-6F);
            Vector3f middle = new Vector3f(p[0]).add(p[1]).add(p[2]).div(3.0F);
            Vector3f in = new Vector3f(middle).fma(-0.5F, normal), out = new Vector3f(middle).fma(0.5F, normal);
            assertTrue(blocks.contains(film.low().offset((int) Math.floor(in.x), (int) Math.floor(in.y), (int) Math.floor(in.z))), "the block is behind its face");
            assertTrue(!blocks.contains(film.low().offset((int) Math.floor(out.x), (int) Math.floor(out.y), (int) Math.floor(out.z))), "no face inside the wall");
            for (int i = 0; i < 3; i++) {
                String place = v[t + 5 * i + 3] + " " + v[t + 5 * i + 4], other = places.putIfAbsent(normal + " " + p[i], place);
                assertTrue(other == null || other.equals(place), () -> "the film breaks off: " + other + " and " + place);
            }
        }
        return film;
    }

    @Test
    void oneSheetOnEveryDoorway() {
        one(box(AT, 1, 6, 6), 6, 6, 2 * 36 + 24);                  // the Waterworks courtyard's, one layer, facing east and west
        one(box(AT, 2, 3, 3), 3, 3, 2 * 9 + 2 * 12);              // the bell room's, two layers
        Set<BlockPos> arched = box(AT, 3, 4, 2);                  // round at the top: the fifth row is only its middle block
        arched.addAll(box(AT.offset(1, 4, 0), 1, 1, 2));
        one(arched, 3, 5, 2 * 13 + 2 * (2 * 5 + 3) + 2 * 3);
        one(box(AT, 4, 1, 5), 4, 5, 2 * 20 + 18);                 // lying, over a shaft
        one(box(AT, 1, 1, 1), 1, 1, 6);
    }

    @Test
    void theMiddleOfTheFilmIsTheMiddleOfTheWall() {
        UnstableFilm.Film film = one(box(AT, 1, 6, 6), 6, 6, 96);
        assertEquals(AT, film.low());
        float[] v = film.vertices();
        for (int i = 0; i < v.length; i += UnstableFilm.VERTEX) {
            boolean broad = v[i + 3] >= -3 && v[i + 3] <= 3 && v[i + 4] >= -3 && v[i + 4] <= 3;
            if (broad && v[i] == 0) {
                assertEquals(v[i + 2] - 3, v[i + 3]);
                assertEquals(v[i + 1] - 3, v[i + 4]);
            }
        }
    }

    @Test
    void wallsApartHaveFilmsOfTheirOwnAndHiddenFacesNone() {
        Set<BlockPos> two = box(AT, 1, 3, 3);
        two.addAll(box(AT.offset(5, 0, 0), 1, 3, 3));
        List<UnstableFilm.Film> films = UnstableFilm.films(two, two::contains, (p, d) -> d.getAxis() == Direction.Axis.X);
        assertEquals(2, films.size());
        for (UnstableFilm.Film f : films) assertEquals(2 * 9 * 6 * UnstableFilm.VERTEX, f.vertices().length);
        assertTrue(UnstableFilm.films(two, p -> false, (p, d) -> true).isEmpty(), "an open wall has none");
    }
}
