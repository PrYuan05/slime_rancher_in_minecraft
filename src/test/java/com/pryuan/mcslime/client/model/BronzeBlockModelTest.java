package com.pryuan.mcslime.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The bronze blocks look in the game as in the pictures that the user chose from (sheet 104): docs/art_spec_v7/labyrinth/bronze_set. */
class BronzeBlockModelTest {
    private static final BakedQuad.MaterialInfo NONE = new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 0, true);
    private static final Path ROOT = root(), SET = ROOT.resolve("docs/art_spec_v7/labyrinth/bronze_set"), ASSETS = ROOT.resolve("src/main/resources/assets/mcslime");
    private static final List<String> BLOCKS = List.of("labyrinth_bronze", "labyrinth_brass_block", "labyrinth_brass_slab", "labyrinth_brass_stairs", "labyrinth_brass_wall", "gilded_labyrinth_brick");

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent()) if (Files.exists(cur.resolve("build.gradle"))) return cur;
        throw new IllegalStateException("project folder not found");
    }

    private static BronzeBlockModel.Filled metal(char c) {
        int[][] boxes = switch (c) {
            case 's' -> new int[][]{{0, 0, 0, 16, 8, 16}};
            case 't' -> new int[][]{{0, 8, 0, 16, 16, 16}};
            case 'p' -> new int[][]{{4, 0, 4, 12, 16, 12}};
            case 'e' -> new int[][]{{0, 0, 0, 16, 8, 16}, {8, 8, 0, 16, 16, 16}};
            case 'n' -> new int[][]{{0, 8, 0, 16, 16, 16}, {0, 0, 0, 16, 8, 8}};
            default -> null;
        };
        if (boxes == null) return c == 'B' ? BronzeBlockModel.Filled.ALL : null;
        boolean[] px = new boolean[4096];
        for (int[] b : boxes) for (int z = b[2]; z < b[5]; z++) for (int y = b[1]; y < b[4]; y++) for (int x = b[0]; x < b[3]; x++) px[x + 16 * y + 256 * z] = true;
        return new BronzeBlockModel.Filled(px, false);
    }

    private static char[] painted(List<BronzeFace.Rect> rects) {
        char[] out = new char[256];
        Arrays.fill(out, '.');
        for (BronzeFace.Rect r : rects) {
            for (int y = r.y0(); y < r.y1(); y++) {
                for (int x = r.x0(); x < r.x1(); x++) {
                    assertEquals('.', out[y * 16 + x], "two pieces on one place would flicker");
                    out[y * 16 + x] = "SULM".charAt(r.tone().ordinal());
                }
            }
        }
        return out;
    }

    @Test
    void everyFaceShowsWhatTheChosenPicturesShow() throws IOException {
        int faces = 0;
        for (String line : Files.readAllLines(SET.resolve("bronze_cases.txt"))) {
            String cells = line.substring(0, 27);
            BronzeBlockModel.Filled[] near = new BronzeBlockModel.Filled[27];
            boolean[] solid = new boolean[27];
            for (int i = 0; i < 27; i++) {
                near[i] = metal(cells.charAt(i));
                solid[i] = cells.charAt(i) == 'B' || cells.charAt(i) == 'X';
            }
            StringJoiner got = new StringJoiner(" ");
            BronzeBlockModel.faces(near, solid, (side, depth, rects) -> {
                CRC32 sum = new CRC32();
                sum.update(new String(painted(rects)).getBytes(StandardCharsets.US_ASCII));
                got.add(side.face.getName().charAt(0) + "" + depth + ":" + String.format("%08x", sum.getValue()));
            });
            assertEquals(line.substring(27).trim(), got.toString(), cells);
            faces += got.length() == 0 ? 0 : got.toString().split(" ").length;
        }
        assertTrue(faces > 150, "only " + faces + " faces compared");
    }

    /** A cube's side as the game bakes it: corner 0 is the picture's top left, then down, right, up. */
    private static BakedQuad side(BronzeBlockModel.Side side) {
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int n = 0; n < 4; n++) {
            int x = n >= 2 ? 1 : 0, y = n == 1 || n == 2 ? 1 : 0;
            Vector3f at = new Vector3f(0.5F);
            at.add(new Vector3f(side.right.getUnitVec3f()).mul(x - 0.5F)).add(new Vector3f(side.down.getUnitVec3f()).mul(y - 0.5F)).add(new Vector3f(side.face.getUnitVec3f()).mul(0.5F));
            p[n] = at;
            uv[n] = UVPair.pack(0.25F + 0.5F * x, 0.125F + 0.5F * y);
        }
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], side.face, NONE);
    }

    @Test
    void aPieceLiesWhereItsPictureLies() {
        BlockPos pos = new BlockPos(-3, 70, 21);
        for (BronzeBlockModel.Side side : BronzeBlockModel.Side.values()) {
            Map<Direction, BakedQuad> sides = new EnumMap<>(Direction.class);
            sides.put(side.face, side(side));
            BronzeFace.Rect r = new BronzeFace.Rect(BronzeFace.Tone.SURFACE, 2, 3, 13, 16);
            int[] tile = side.tile(pos);
            BakedQuad q = new BronzeBlockModel.Picture(sides, 128).cut(side, r, 5, tile);
            Vector3f away = new Vector3f(q.position(1)).sub(q.position(0)).cross(new Vector3f(q.position(2)).sub(q.position(0)));
            assertTrue(away.dot(side.face.getUnitVec3f()) > 0, side + " looks out");
            for (int n = 0; n < 4; n++) {
                Vector3f in = new Vector3f(q.position(n)).sub(0.5F, 0.5F, 0.5F);
                float x = in.dot(side.right.getUnitVec3f()) * 16 + 8, y = in.dot(side.down.getUnitVec3f()) * 16 + 8;
                assertEquals(n >= 2 ? 13 : 2, x, 1e-4, side + " across");
                assertEquals(n == 1 || n == 2 ? 16 : 3, y, 1e-4, side + " down");
                assertEquals(3, in.dot(side.face.getUnitVec3f()) * 16, 1e-4, side + " five in from the side");
                assertEquals(0.25F + 0.5F * (tile[0] * 16 + x) / 128, UVPair.unpackU(q.packedUV(n)), 1e-5, side + " picture across");
                assertEquals(0.125F + 0.5F * (tile[1] * 16 + y) / 128, UVPair.unpackV(q.packedUV(n)), 1e-5, side + " picture down");
            }
            BlockPos next = pos.relative(side.right);
            assertEquals((tile[0] + 1) % 8, side.tile(next)[0], side + ": the block to the right goes on with the picture");
            assertEquals((tile[1] + 1) % 8, side.tile(pos.relative(side.down))[1], side + ": and the one below");
        }
    }

    @Test
    void theSampleWallIsPaintedPixelForPixel() throws IOException {
        String[] shapes = {"########", "########", "##....##", "##....##", "##....##", "........", "########", ".#...#.."};
        Map<BronzeFace.Tone, BufferedImage> pictures = new EnumMap<>(BronzeFace.Tone.class);
        JsonObject state = json("blockstates/labyrinth_bronze.json").getAsJsonObject("variants").getAsJsonObject("");
        for (BronzeFace.Tone t : BronzeFace.Tone.values()) pictures.put(t, picture(state.get(t.name().toLowerCase()).getAsString()));
        BufferedImage want = ImageIO.read(SET.resolve("bronze_outline.png").toFile());
        for (int j = 0; j < 8; j++) {
            for (int i = 0; i < 8; i++) {
                if (shapes[j].charAt(i) != '#') continue;
                int cover = 0;
                for (int b = 0; b < 9; b++) {
                    int y = j + b / 3 - 1, x = i + b % 3 - 1;
                    if (y >= 0 && y < 8 && x >= 0 && x < 8 && shapes[y].charAt(x) == '#') cover |= 1 << b;
                }
                for (BronzeFace.Rect r : BronzeFace.whole(cover, 0)) {
                    BufferedImage from = pictures.get(r.tone());
                    boolean wide = from.getWidth() > 16;
                    for (int y = r.y0(); y < r.y1(); y++) {
                        for (int x = r.x0(); x < r.x1(); x++) {
                            int here = from.getRGB(wide ? i * 16 + x : x, wide ? j * 16 + y : y);
                            assertEquals(Integer.toHexString(want.getRGB(i * 16 + x, j * 16 + y)), Integer.toHexString(here), "block " + i + ", " + j + " px " + x + ", " + y);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theSixBlocksAreOneBronze() throws IOException {
        JsonObject one = json("blockstates/labyrinth_bronze.json");
        for (String block : BLOCKS) {
            assertEquals(one, json("blockstates/" + block + ".json"), block);
            String model = json("items/" + block + ".json").getAsJsonObject("model").get("model").getAsString();
            JsonObject m = json("models/" + model.replace("mcslime:", "") + ".json");
            if (!m.has("elements")) m = json("models/" + m.get("parent").getAsString().replace("mcslime:", "") + ".json");
            for (var t : m.getAsJsonObject("textures").entrySet()) assertTrue(picture(t.getValue().getAsString()).getWidth() >= 16, block);
            assertFalse(m.getAsJsonArray("elements").isEmpty(), block);
        }
    }

    private static BufferedImage picture(String id) throws IOException { return ImageIO.read(ASSETS.resolve("textures/" + id.replace("mcslime:", "") + ".png").toFile()); }

    private static JsonObject json(String path) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject(); }
}
