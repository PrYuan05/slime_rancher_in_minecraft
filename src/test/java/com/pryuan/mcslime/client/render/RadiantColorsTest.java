package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 光輝版只換顏色：形狀、位置、光照和普通版一樣；還沒有光輝色的種類跟普通版完全相同。 */
class RadiantColorsTest {
    /** 手繪貼圖的配件：光輝版換成 X_radiant.png（頂點是白的，換色表染不了）。 */
    private static final List<String> PAINTED = List.of("tabby_parts");

    /** 一層飾件：用哪張貼圖、哪個順序、每個頂點的數字（SlimeDrawCullTest.Rec：第 3、4 個是顏色）。 */
    private record Layer(RenderType type, int order, float[][] v) {
        float[][] places() { return Arrays.stream(v).map(a -> { float[] b = a.clone(); b[3] = b[4] = 0; return b; }).toArray(float[][]::new); }
    }

    private static List<Layer> parts(SlimeSpecies first, SlimeSpecies second, boolean radiant, float statue) {
        List<Layer> out = new ArrayList<>();
        int[] order = {0};
        SubmitNodeCollector c = (SubmitNodeCollector) Proxy.newProxyInstance(RadiantColorsTest.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, (self, m, a) -> {
            if (m.getName().equals("order")) {
                order[0] = (int) a[0];
                return self;
            }
            assertEquals("submitCustomGeometry", m.getName());
            SlimeDrawCullTest.Rec r = new SlimeDrawCullTest.Rec();
            ((SubmitNodeCollector.CustomGeometryRenderer) a[2]).render(((PoseStack) a[0]).last(), r);
            out.add(new Layer((RenderType) a[1], order[0], r.all()));
            return null;
        });
        SlimeTraitMeshes.nextStatue = statue;
        SlimeTraitMeshes.submitAll(c, new PoseStack(), first, second, radiant, false, SlimeBodyMesh.Params.REST, 0.05F, 1.37F, 0xF000F0, 0xA0000, null);
        return out;
    }

    private static void assertSameButColours(List<Layer> normal, List<Layer> radiant, String who) {
        assertEquals(normal.size(), radiant.size(), who);
        for (int i = 0; i < normal.size(); i++) {
            assertSame(repainted(normal.get(i).type), radiant.get(i).type, who);
            assertEquals(normal.get(i).order, radiant.get(i).order, who);
            assertArrayEquals(normal.get(i).places(), radiant.get(i).places(), who);
        }
    }

    private static RenderType repainted(RenderType t) {
        for (String name : PAINTED) if (t == RenderTypes.entityCutout(McSlimeMod.id("textures/entity/slime/" + name + ".png")))
            return RenderTypes.entityCutout(McSlimeMod.id("textures/entity/slime/" + name + "_radiant.png"));
        return t;
    }

    private static boolean sameColours(List<Layer> a, List<Layer> b) {
        for (int i = 0; i < a.size(); i++) if (a.get(i).type != b.get(i).type || !Arrays.deepEquals(a.get(i).v, b.get(i).v)) return false;
        return true;
    }

    private static int off(int a, int b) {
        return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
    }

    /** 表裡的每個普通版顏色，換出來就是 SR2 光輝版的那個顏色（差 12/255 以內）；透明度不動。 */
    @Test
    void theTablesColoursComeOut() {
        for (SlimeSpecies s : RadiantColors.DONE) for (boolean body : new boolean[]{true, false}) {
            int[] rows = body ? RadiantColors.body(s) : RadiantColors.parts(s);
            RadiantColors c = body ? RadiantColors.ofBody(s) : RadiantColors.of(s, null);
            assertNotNull(c, s.getId());
            for (int i = 0; i < rows.length; i += 3) {
                int got = c.turn(0x5A000000 | rows[i]);
                assertEquals(0x5A, got >>> 24);
                assertTrue(off(got, rows[i + 1]) <= 12, "%s %06x -> %06x, SR2 has %06x".formatted(s.getId(), rows[i], got & 0xFFFFFF, rows[i + 1]));
            }
        }
    }

    /** 光輝版的飾件：同樣的圖層、同樣的頂點，只有顏色可以不同；還沒有光輝色的種類連顏色都一樣。Largo 也是。 */
    @Test
    void radiantPartsDifferOnlyInColour() {
        for (SlimeSpecies a : SlimeSpecies.values()) for (SlimeSpecies b : SlimeSpecies.values()) {
            boolean done = RadiantColors.DONE.contains(a) || RadiantColors.DONE.contains(b);
            if (a != b && !done) {
                assertNull(RadiantColors.of(a, b));     // nothing to turn: the drawing takes the normal slime's way
                continue;
            }
            String who = a.getId() + "+" + b.getId();
            List<Layer> normal = parts(a, a == b ? null : b, false, 0), radiant = parts(a, a == b ? null : b, true, 0);
            assertSameButColours(normal, radiant, who);
            if (!done) assertTrue(sameColours(normal, radiant), who);
        }
        for (SlimeSpecies s : new SlimeSpecies[]{SlimeSpecies.COTTON, SlimeSpecies.TABBY})
            assertFalse(sameColours(parts(s, null, false, 0), parts(s, null, true, 0)), s.getId());
    }

    /** 換色表不會留到下一隻：畫過光輝版之後，普通版和石像還是原來的顏色。 */
    @Test
    void aNormalSlimeAfterARadiantOneKeepsItsColours() {
        for (SlimeSpecies s : new SlimeSpecies[]{SlimeSpecies.COTTON, SlimeSpecies.TABBY}) for (float statue : new float[]{0, 1}) {
            List<Layer> before = parts(s, null, false, statue);
            parts(s, null, true, 0);
            assertTrue(sameColours(before, parts(s, null, false, statue)), s.getId());
        }
    }

    /** 光輝版的身體：形狀、蜂巢一樣，貼圖同尺寸、透明處相同，顏色真的不同。 */
    @Test
    void radiantBodiesDifferOnlyInColour() throws Exception {
        for (SlimeSpecies s : SlimeSpecies.values()) {
            SlimeBodyMesh.Style normal = SlimeBodyMesh.Style.forSpecies(s, false), radiant = SlimeBodyMesh.Style.forSpecies(s, true);
            assertSame(normal.shape(), radiant.shape(), s.getId());
            assertEquals(normal.hasHoneycombCrown(), radiant.hasHoneycombCrown(), s.getId());
            if (!RadiantColors.DONE.contains(s) || s == SlimeSpecies.PINK) continue;     // 粉紅的光輝版貼圖是最早那一版，半透明
            assertOnlyOtherColours(texture(normal.tex()), texture(radiant.tex()), s.getId());
        }
    }

    /** 手繪配件的光輝版貼圖：和普通版同尺寸、透明處相同，顏色真的不同。 */
    @Test
    void repaintedPartsDifferOnlyInColour() throws Exception {
        for (String name : PAINTED) assertOnlyOtherColours(texture(McSlimeMod.id("textures/entity/slime/" + name + ".png")),
                texture(McSlimeMod.id("textures/entity/slime/" + name + "_radiant.png")), name);
    }

    private static void assertOnlyOtherColours(BufferedImage a, BufferedImage b, String who) {
        assertEquals(a.getWidth(), b.getWidth(), who);
        assertEquals(a.getHeight(), b.getHeight(), who);
        int seen = 0, other = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            assertEquals(a.getRGB(x, y) >>> 24, b.getRGB(x, y) >>> 24, who + " " + x + "," + y);
            if (a.getRGB(x, y) >>> 24 == 0) continue;
            seen++;
            if (a.getRGB(x, y) != b.getRGB(x, y)) other++;
        }
        assertTrue(other > seen * 0.9, who + " looks like the normal one");
    }

    private static BufferedImage texture(Identifier id) throws Exception {
        String path = "/assets/" + id.getNamespace() + "/" + id.getPath();
        try (InputStream in = RadiantColorsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return ImageIO.read(in);
        }
    }
}
