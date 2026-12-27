package com.pryuan.mcslime.client.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.PrismaCoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The Prisma Core's two bodies: whole meshes, the unseen cells that one bumps into right under their skin, and the colours of the one shared table. */
class PrismaCoreBodyTest {
    private static PrismaCoreMesh mesh(String name) throws IOException {
        try (InputStream in = PrismaCoreBodyTest.class.getResourceAsStream("/assets/mcslime/meshes/prisma_core_" + name + ".bin")) {
            PrismaCoreMesh mesh = PrismaCoreMesh.read(in);
            assertEquals(0, in.available(), "nothing should be left in the file");
            return mesh;
        }
    }

    private static Vec3 place(PrismaCoreMesh mesh, int corner) {
        return new Vec3(mesh.place(corner, 0), mesh.place(corner, 1), mesh.place(corner, 2));
    }

    @Test
    void theSkinIsWholeAndNotTooFine() throws IOException {
        for (String name : List.of("splashed", "calm")) theSkinIsWholeAndNotTooFine(name);
    }

    private static void theSkinIsWholeAndNotTooFine(String name) throws IOException {
        PrismaCoreMesh mesh = mesh(name);
        assertTrue(mesh.indexCount() % 3 == 0 && mesh.indexCount() / 3 <= 40_000, mesh.indexCount() / 3 + " triangles");
        AABB room = PrismaCoreBlock.room(BlockPos.ZERO, Direction.EAST).move(-0.5, -0.5, -0.5);
        for (int c = 0; c < mesh.cornerCount(); c++) {
            assertTrue(room.contains(place(mesh, c)), "corner " + c + " at " + place(mesh, c) + " lies outside the room that the core says it takes");
            assertEquals(1, Math.sqrt(mesh.way(c, 0) * mesh.way(c, 0) + mesh.way(c, 1) * mesh.way(c, 1) + mesh.way(c, 2) * mesh.way(c, 2)), 0.02, "where corner " + c + " faces");
        }
        // every edge belongs to two triangles, or to four where the skin touches itself, and they run along it both ways: there is no hole in it, and no triangle is
        // turned round. Only the outside is drawn, so all of them have to run counterclockwise as seen from there.
        Map<Long, Integer> edges = new HashMap<>();
        double volume = 0;
        for (int i = 0; i < mesh.indexCount(); i++) {
            int a = mesh.index(i), b = mesh.index(i % 3 == 2 ? i - 2 : i + 1);
            assertTrue(a < mesh.cornerCount());
            edges.merge((long) Math.min(a, b) << 32 | Math.max(a, b), a < b ? 1 : -1, Integer::sum);
            if (i % 3 == 0) volume += place(mesh, a).dot(place(mesh, b).cross(place(mesh, mesh.index(i + 2)))) / 6;
        }
        assertEquals(0, edges.values().stream().filter(n -> n != 0).count(), "edges with a hole beside them, or with a triangle that is turned round");
        assertTrue(volume > 100, name + " is turned inside out: " + volume);
    }

    /** What stands where in a structure file: the name of the block by place, and its properties. */
    private static Map<BlockPos, CompoundTag> file(String name) throws IOException {
        try (InputStream in = PrismaCoreBodyTest.class.getResourceAsStream("/data/mcslime/structure/sr2_bld/" + name + ".nbt")) {
            CompoundTag all = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            ListTag kinds = all.getListOrEmpty("palette");
            Map<BlockPos, CompoundTag> out = new HashMap<>();
            for (var block : all.getListOrEmpty("blocks")) {
                CompoundTag b = (CompoundTag) block;
                ListTag at = b.getListOrEmpty("pos");
                out.put(new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), kinds.getCompoundOrEmpty(b.getIntOr("state", 0)));
            }
            return out;
        }
    }

    private static Set<BlockPos> of(Map<BlockPos, CompoundTag> file, String kind) {
        Set<BlockPos> out = new HashSet<>();
        file.forEach((p, block) -> { if (block.getStringOr("Name", "").equals(kind)) out.add(p); });
        return out;
    }

    /** One bumps into what one sees, turned as the hall is turned; and neither shape fills a cell of the hall's own. */
    @Test
    void whatOneBumpsIntoIsUnderTheSkin() throws IOException {
        for (String name : List.of("splashed", "calm")) whatOneBumpsIntoIsUnderTheSkin(name);
    }

    private static void whatOneBumpsIntoIsUnderTheSkin(String name) throws IOException {
        Map<BlockPos, CompoundTag> file = file(name.equals("calm") ? "core_hall_core_after" : "core_hall_core"), hall = file("core_hall");
        BlockPos heart = of(file, "mcslime:prisma_core").iterator().next();
        CompoundTag state = file.get(heart).getCompoundOrEmpty("Properties");
        assertEquals(String.valueOf(name.equals("calm")), state.getStringOr("calm", ""));
        Direction front = Direction.byName(state.getStringOr("facing", ""));
        Set<BlockPos> body = of(file, "mcslime:prisma_core_skin");
        body.add(heart);
        assertTrue(body.stream().noneMatch(hall::containsKey), "the core stands in the hall's own blocks");

        PrismaCoreMesh mesh = mesh(name);
        int seen = 0, near = 0, floor = heart.getY() - 9;
        Set<BlockPos> touched = new HashSet<>();
        for (int c = 0; c < mesh.cornerCount(); c++) {
            Vec3 at = Vec3.atCenterOf(heart).add(PrismaCoreBlock.turned(front, place(mesh, c)));
            BlockPos cell = BlockPos.containing(at);
            for (BlockPos p : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) touched.add(p.immutable());
            if (at.y < floor || BlockPos.betweenClosedStream(cell.offset(-1, -1, -1), cell.offset(1, 1, 1)).anyMatch(hall::containsKey)) continue;
            seen++;
            if (BlockPos.betweenClosedStream(cell.offset(-1, -1, -1), cell.offset(1, 1, 1)).anyMatch(body::contains)) near++;
        }
        assertTrue(near > 0.97 * seen, "of " + seen + " places of the skin only " + near + " have a cell under them that one bumps into");
        // and the outermost cells lie at the skin
        List<BlockPos> loose = new ArrayList<>();
        for (BlockPos p : body) if (java.util.Arrays.stream(Direction.values()).anyMatch(d -> !body.contains(p.relative(d)) && !hall.containsKey(p.relative(d))) && !touched.contains(p)) loose.add(p);
        assertTrue(loose.size() < body.size() / 100, "unseen cells away from the skin: " + loose);
    }

    /** The heart and the hidden lights stand in the same places in both, the lights brighter in the calm one. */
    @Test
    void theHeartAndTheLightsStay() throws IOException {
        Map<BlockPos, CompoundTag> splashed = file("core_hall_core"), calm = file("core_hall_core_after");
        assertEquals(of(splashed, "mcslime:prisma_core"), of(calm, "mcslime:prisma_core"));
        assertEquals(1, of(calm, "mcslime:prisma_core").size());
        assertEquals(lights(splashed, "13"), lights(calm, "15"));
        assertEquals(35, lights(calm, "15").size());
    }

    private static Set<BlockPos> lights(Map<BlockPos, CompoundTag> file, String level) {
        Set<BlockPos> out = new HashSet<>();
        file.forEach((p, block) -> {
            String is = block.getCompoundOrEmpty("Properties").getStringOr("level", "0");
            if (!is.equals("0")) {
                assertEquals(level, is, "the light at " + p);
                out.add(p);
            }
        });
        return out;
    }

    /** When it changes there is always something to see, and nothing jumps at either end. */
    @Test
    void theOneGrowsOutOfTheOther() throws IOException {
        for (boolean calm : new boolean[]{false, true}) {
            assertEquals(1, PrismaCoreRenderer.size(calm, calm, Float.MAX_VALUE));
            assertEquals(0, PrismaCoreRenderer.size(!calm, calm, Float.MAX_VALUE));
            float before = -1;
            for (float t = 0; t <= PrismaCoreRenderer.CHANGES; t += 0.5F) {
                float splashed = PrismaCoreRenderer.size(false, calm, t), round = PrismaCoreRenderer.size(true, calm, t);
                assertTrue(splashed >= 0 && splashed <= 1 && round >= 0 && round <= 1 && Math.max(splashed, round) > 0.4, "after " + t + " ticks: " + splashed + ", " + round);
                float now = calm ? round : 1 - round;
                assertTrue(now >= before, "it grows and shrinks by turns");
                before = now;
            }
        }
        // the small splashed one lies wholly inside the round one when it goes
        Vec3 middle = new Vec3(PrismaCoreRenderer.MIDDLE);
        PrismaCoreMesh splashed = mesh("splashed"), calm = mesh("calm");
        double far = 0, skin = Double.MAX_VALUE;
        for (int c = 0; c < splashed.cornerCount(); c++) far = Math.max(far, place(splashed, c).distanceTo(middle) * PrismaCoreRenderer.HIDDEN);
        for (int c = 0; c < calm.cornerCount(); c++) skin = Math.min(skin, place(calm, c).distanceTo(middle));
        assertTrue(far < skin * PrismaCoreRenderer.size(true, true, PrismaCoreRenderer.CHANGES - 0.01F), "the splashed one still reaches " + far + " blocks when it goes, and the round one's skin is only " + skin + " away");
    }

    /** The shader's colours are those of docs/art_spec_v7/labyrinth/materials.json. */
    @Test
    void theColoursAreTheSharedOnes() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        JsonObject ramps = JsonParser.parseString(Files.readString(root.resolve("docs/art_spec_v7/labyrinth/materials.json"))).getAsJsonObject().getAsJsonObject("ramps");
        String shader;
        try (InputStream in = PrismaCoreBodyTest.class.getResourceAsStream("/assets/mcslime/shaders/core/prisma_core.fsh")) { shader = new String(in.readAllBytes(), StandardCharsets.UTF_8); }
        for (String[] pair : new String[][]{{"BODY", ""}, {"SIDE", "_side"}, {"FILM", "_film"}}) {
            Matcher table = Pattern.compile("const vec3 " + pair[0] + "\\[\\d+] = vec3\\[\\d+]\\((.*?)\\);", Pattern.DOTALL).matcher(shader);
            assertTrue(table.find(), pair[0]);
            StringBuilder there = new StringBuilder();
            Matcher colour = Pattern.compile("vec3\\((\\d+), (\\d+), (\\d+)\\)").matcher(table.group(1));
            while (colour.find()) there.append(String.format("#%02x%02x%02x ", Integer.parseInt(colour.group(1)), Integer.parseInt(colour.group(2)), Integer.parseInt(colour.group(3))));
            assertEquals(ramps.getAsJsonObject("core_splashed" + pair[1]).get("tones").getAsString() + " " + ramps.getAsJsonObject("core_calm" + pair[1]).get("tones").getAsString(), there.toString().trim(), pair[0]);
        }
    }
}
