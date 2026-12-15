package com.pryuan.mcslime.client.overworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.client.dimension.LabyrinthSoftLight.Profile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The overworld's soft light and god rays: per island biome, by the real sun, off at night / in rain / in fluids. */
class OverworldLightTest {
    private static final float[] ON_SCREEN = {0.5F, 0.6F, 1.0F};

    @Test
    void sunIsWhereTheSkyRendererDrawsIt() {
        for (float deg = -180; deg <= 180; deg += 15) {
            float a = (float) Math.toRadians(deg);
            Vector3f v = new Matrix4f().rotateY((float) Math.toRadians(-90)).rotateX(a).transformDirection(new Vector3f(0, 1, 0));
            float[] d = OverworldGodRays.sunDir(a);
            assertEquals(v.x, d[0], 1e-5F, "x at " + deg);
            assertEquals(v.y, d[1], 1e-5F, "y at " + deg);
            assertEquals(v.z, d[2], 1e-5F, "z at " + deg);
        }
        assertEquals(1.0F, OverworldGodRays.sunDir(0)[1], 1e-6F, "overhead at noon");
        assertEquals(-1.0F, OverworldGodRays.sunDir((float) Math.toRadians(90))[0], 1e-6F, "west at sunset");
    }

    @Test
    void sunProjectsTowardItsDirection() {
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9F, 0.05F, 1000);
        float[] west = OverworldGodRays.sunDir((float) Math.toRadians(80));
        // looking west, a little up: the low sun is on screen, near the middle, a little above it
        Matrix4f view = new Matrix4f().lookAlong(new Vector3f(-1, 0.15F, 0), new Vector3f(0, 1, 0));
        float[] s = OverworldGodRays.sunScreen(proj, view, west);
        assertEquals(1.0F, s[2], "in front");
        assertTrue(Math.abs(s[0] - 0.5F) < 0.05F && s[1] > 0.5F && s[1] < 1.0F, "u " + s[0] + " v " + s[1]);
        // looking east: behind the camera
        Matrix4f back = new Matrix4f().lookAlong(new Vector3f(1, 0, 0), new Vector3f(0, 1, 0));
        assertEquals(0.0F, OverworldGodRays.sunScreen(proj, back, west)[2], "behind");
    }

    @Test
    void goldenAtSunriseAndSunsetNotAtNoonOrNight() {
        assertEquals(0.0F, OverworldSoftLight.golden(1.0F), 1e-6F, "noon");
        assertTrue(OverworldSoftLight.golden(0.05F) > 0.6F, "sun on the horizon");
        assertEquals(0.0F, OverworldSoftLight.golden(-0.5F), 1e-6F, "night");
        assertEquals(0.0F, OverworldSoftLight.night(0.3F), 1e-6F);
        assertEquals(1.0F, OverworldSoftLight.night(-0.5F), 1e-6F);
        float[] noon = OverworldGodRays.tint(1.0F), dusk = OverworldGodRays.tint(0.05F);
        assertTrue(dusk[2] < noon[2] - 0.2F && dusk[0] >= noon[0] - 1e-6F, "gold at sunset");
    }

    @Test
    void raysByDayNotAtNightInRainOrInAFluid() {
        assertEquals(OverworldGodRays.STRENGTH, OverworldGodRays.amount(0.5F, 0.0F, false, ON_SCREEN), 1e-6F);
        assertTrue(OverworldGodRays.STRENGTH <= 0.7F, "soft, like the labyrinth's");
        assertEquals(0.0F, OverworldGodRays.amount(-0.2F, 0.0F, false, ON_SCREEN), 1e-6F, "sun down");
        assertEquals(0.0F, OverworldGodRays.amount(0.5F, 1.0F, false, ON_SCREEN), 1e-6F, "rain");
        assertEquals(0.0F, OverworldGodRays.amount(0.5F, 0.0F, true, ON_SCREEN), 1e-6F, "fog barrier / fluid");
        assertEquals(0.0F, OverworldGodRays.amount(0.5F, 0.0F, false, new float[]{0.5F, 0.5F, 0.0F}), 1e-6F, "behind");
        float low = OverworldGodRays.amount(0.04F, 0.0F, false, ON_SCREEN);
        assertTrue(low > 0.1F && low < OverworldGodRays.STRENGTH, "fading in at sunrise: " + low);
    }

    @Test
    void everyIslandBiomeHasALightHandedProfile() throws Exception {
        var url = OverworldLightTest.class.getResource("/data/mcslime/worldgen/biome/rainbow_fields.json");
        assertNotNull(url);
        Path dir = Path.of(url.toURI()).getParent();
        List<String> island;
        try (Stream<Path> files = Files.list(dir)) {
            island = files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json") && !n.startsWith("labyrinth"))
                    .map(n -> "mcslime:" + n.substring(0, n.length() - 5)).collect(Collectors.toList());
        }
        assertFalse(island.isEmpty());
        for (String b : island) assertTrue(OverworldSoftLight.PROFILES.containsKey(b), "no profile for " + b);
        for (var e : OverworldSoftLight.PROFILES.entrySet()) {
            assertTrue(island.contains(e.getKey()), "profile for a biome that is gone: " + e.getKey());
            Profile p = e.getValue();
            assertTrue(p.highlightAmount() <= 0.12F && p.shadowAmount() <= 0.15F, e.getKey());
            assertTrue(p.saturation() >= 1.0F && p.saturation() <= 1.12F, e.getKey());
            assertTrue(p.vignette() <= 0.12F && p.bloom() <= 0.3F, e.getKey());
        }
        assertEquals(OverworldSoftLight.DEFAULT, OverworldSoftLight.profile("minecraft:plains"));
    }

    @Test
    void nightAndRainWinOutright() {
        assertEquals(OverworldSoftLight.NIGHT, OverworldSoftLight.at("mcslime:rainbow_fields", -0.8F, 0.0F));
        assertEquals(OverworldSoftLight.RAIN, OverworldSoftLight.at("mcslime:ember_valley_basin", 1.0F, 1.0F));
        assertEquals(OverworldSoftLight.profile("mcslime:slime_sea"), OverworldSoftLight.at("mcslime:slime_sea", 1.0F, 0.0F), "noon, clear");
        Profile dusk = OverworldSoftLight.at("mcslime:rainbow_fields", 0.05F, 0.0F);
        assertTrue(dusk.highlightAmount() > OverworldSoftLight.profile("mcslime:rainbow_fields").highlightAmount(), "warmer at sunset");
    }

    @Test
    void easesAcrossBiomeLines() {
        Profile a = OverworldSoftLight.profile("mcslime:rainbow_fields"), b = OverworldSoftLight.profile("mcslime:ember_valley_basin");
        assertEquals(a, OverworldSoftLight.mix(a, b, 0.0F));
        assertEquals(b, OverworldSoftLight.mix(a, b, 1.0F));
        Profile half = OverworldSoftLight.mix(a, b, 0.5F);
        assertEquals((a.shadowDesaturate() + b.shadowDesaturate()) / 2, half.shadowDesaturate(), 1e-6F, "desaturation eases too");
        assertEquals(0x808080, OverworldSoftLight.mixRgb(0x000000, 0xFFFFFF, 0.5F) & 0xFEFEFE);
        assertEquals(0.0F, OverworldSoftLight.ease(0.0F, 0.7F), 1e-6F);
        float oneFrame = OverworldSoftLight.ease(1 / 60F, 0.7F);
        assertTrue(oneFrame > 0.01F && oneFrame < 0.05F, "a frame moves a little: " + oneFrame);
        assertTrue(OverworldSoftLight.ease(2.0F, 0.7F) > 0.9F, "about there in two seconds");
    }

    @Test
    void shaderConstantsMatchTheJavaMirror() throws IOException {
        String mask = read("overworld_rays_mask.fsh"), blur = read("overworld_rays_blur.fsh"), comp = read("overworld_rays_composite.fsh");
        assertEquals(OverworldGodRays.SKY_DEPTH, constant(mask, "SKY_DEPTH"), 1e-12F);
        assertEquals(OverworldGodRays.GLOW_RADIUS, constant(mask, "GLOW_RADIUS"), 1e-6F);
        assertEquals(OverworldGodRays.GLOW_FLOOR, constant(mask, "GLOW_FLOOR"), 1e-6F);
        assertEquals(OverworldGodRays.DENSITY, constant(blur, "DENSITY"), 1e-6F);
        assertEquals(OverworldGodRays.DECAY, constant(blur, "DECAY"), 1e-6F);
        assertEquals(OverworldGodRays.WEIGHT, constant(blur, "WEIGHT"), 1e-6F);
        assertEquals(OverworldGodRays.EXPOSURE, constant(blur, "EXPOSURE"), 1e-6F);
        assertEquals(OverworldGodRays.SHAFT_GAMMA, constant(comp, "SHAFT_GAMMA"), 1e-6F);
        assertEquals(OverworldGodRays.SHAFT_GAIN, constant(comp, "SHAFT_GAIN"), 1e-6F);
        assertEquals(OverworldGodRays.BRIGHT_LO, constant(comp, "BRIGHT_LO"), 1e-6F);
        assertEquals(OverworldGodRays.BRIGHT_HI, constant(comp, "BRIGHT_HI"), 1e-6F);
        assertEquals(OverworldGodRays.BRIGHT_KEEP, constant(comp, "BRIGHT_KEEP"), 1e-6F);
        Matcher n = Pattern.compile("const int SAMPLES = (\\d+);").matcher(blur);
        assertTrue(n.find());
        assertEquals(OverworldGodRays.SAMPLES, Integer.parseInt(n.group(1)));
        for (String src : new String[]{mask, blur}) {
            assertEquals(OverworldGodRays.UV_MIN, constant(src, "UV_MIN"), 1e-6F);
            assertEquals(OverworldGodRays.UV_RANGE, constant(src, "UV_RANGE"), 1e-6F);
        }
    }

    /** The grading and the parameter layouts are the labyrinth's (they share its encoders): the code must match. */
    @Test
    void copiedPassesMatchTheLabyrinthsCode() throws IOException {
        for (String pass : new String[]{"bright", "grade", "rays_blur", "rays_composite"})
            assertEquals(code(read("labyrinth_" + pass + ".fsh")), code(read("overworld_" + pass + ".fsh")), pass);
        assertEquals(code(read("labyrinth_rays_mask.fsh")).replace("GLOW_RADIUS = 0.13;", "GLOW_RADIUS = 0.10;"),
                code(read("overworld_rays_mask.fsh")), "mask: only the glow is smaller");
    }

    @Test
    void postEffectUsesOnlyTheOverworldInputsAtALowResolution() throws IOException {
        String json;
        try (InputStream in = OverworldLightTest.class.getResourceAsStream("/assets/mcslime/post_effect/overworld_light.json")) {
            assertNotNull(in);
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertFalse(json.contains("labyrinth"), "no labyrinth shader or texture");
        assertTrue(json.contains("\"mcslime:overworld_soft_light\"") && json.contains("\"mcslime:overworld_god_rays\""));
        Matcher w = Pattern.compile("\"width\": (\\d+),\\s*\"height\": (\\d+)").matcher(json);
        int targets = 0;
        while (w.find()) {
            int width = Integer.parseInt(w.group(1));
            if (width <= 4) continue;   // the parameter textures
            assertTrue(width <= 480 && Integer.parseInt(w.group(2)) <= 270, "bloom / rays targets at a low resolution");
            targets++;
        }
        assertEquals(4, targets);
    }

    private static String code(String src) {
        return src.lines().filter(l -> !l.trim().startsWith("//")).collect(Collectors.joining("\n"));
    }

    private static String read(String name) throws IOException {
        try (InputStream in = OverworldLightTest.class.getResourceAsStream("/assets/mcslime/shaders/post/" + name)) {
            assertNotNull(in, name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static float constant(String src, String name) {
        Matcher m = Pattern.compile("const float " + name + " = ([-0-9.eE]+);").matcher(src);
        assertTrue(m.find(), name);
        return Float.parseFloat(m.group(1));
    }
}
