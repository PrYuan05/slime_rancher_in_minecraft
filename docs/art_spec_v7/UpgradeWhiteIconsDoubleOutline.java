import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Upgrades the 28 existing white-only-outlined icons (17 chicken spawn eggs + 11 SR2 crops):
 * 1) Replaces their existing 1px outer white border pixels with a matching hue-shifted dark colored outline
 *    derived from adjacent interior pixels.
 * 2) Cleanly pads/insets to [1..14] (nearest-neighbor if touching canvas edges) and wraps a fresh 1px #FFFFFF
 *    SR2 sticker outline around the colored outline.
 */
public class UpgradeWhiteIconsDoubleOutline {
    private static final String[] TARGETS = {
            // 17 chicken spawn eggs
            "briar_chick_spawn_egg.png",
            "briar_hen_spawn_egg.png",
            "candied_chick_spawn_egg.png",
            "candied_hen_spawn_egg.png",
            "chickadoo_spawn_egg.png",
            "elder_hen_spawn_egg.png",
            "elder_roostro_spawn_egg.png",
            "hen_hen_spawn_egg.png",
            "painted_chick_spawn_egg.png",
            "painted_hen_spawn_egg.png",
            "roostro_spawn_egg.png",
            "sea_chick_spawn_egg.png",
            "sea_hen_spawn_egg.png",
            "stony_chick_spawn_egg.png",
            "stony_hen_spawn_egg.png",
            "thunder_chick_spawn_egg.png",
            "thundercluck_spawn_egg.png",
            // 11 SR2 crops
            "heart_beet.png",
            "mint_mango.png",
            "moondew_nectar.png",
            "oca_oca.png",
            "odd_onion.png",
            "phase_lemon.png",
            "pogofruit.png",
            "polaricherry.png",
            "pomegranite.png",
            "prickle_pear.png",
            "water_lettuce.png"
    };

    private static boolean isOpaque(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) >= 128;
    }

    private static boolean isWhitePixel(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return r >= 232 && g >= 232 && b >= 232;
    }

    private static int deriveColoredOutline(int neighborRgb, boolean topLeft) {
        int r = (neighborRgb >> 16) & 0xFF;
        int g = (neighborRgb >> 8) & 0xFF;
        int b = neighborRgb & 0xFF;
        float[] hsb = Color.RGBtoHSB(r, g, b, null);
        float h = hsb[0] * 360.0f;
        float s = hsb[1];
        float v = hsb[2];

        float outH, outS, outV;
        if (s < 0.14f) {
            // White / pale neutral feathers or bulb -> cool slate-taupe outline
            outH = 225.0f;
            outS = 0.18f;
            outV = topLeft ? 0.44f : 0.34f;
        } else {
            // Shift hue ~14 deg toward cool 250 deg
            float diff = ((250.0f - h + 540.0f) % 360.0f) - 180.0f;
            float shift = Math.max(-14.0f, Math.min(14.0f, diff * 0.25f));
            outH = (h + shift + 360.0f) % 360.0f;
            outS = Math.min(0.88f, s * 1.18f + 0.08f);
            outV = Math.max(0.18f, Math.min(0.48f, v * (topLeft ? 0.54f : 0.42f)));
        }
        return 0xFF000000 | (Color.HSBtoRGB(outH / 360.0f, outS, outV) & 0xFFFFFF);
    }

    private static BufferedImage upgrade(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        boolean[][] whiteBorder = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!isOpaque(src, x, y)) continue;
                int c = src.getRGB(x, y);
                boolean touchesBg = !isOpaque(src, x - 1, y) || !isOpaque(src, x + 1, y)
                        || !isOpaque(src, x, y - 1) || !isOpaque(src, x, y + 1);
                if (touchesBg && isWhitePixel(c)) {
                    whiteBorder[y][x] = true;
                }
            }
        }

        // Step 1: Recolor outer white border pixels to matching darker Sel-Out color from adjacent interior
        BufferedImage colored = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] dirs4 = {{1,0},{-1,0},{0,1},{0,-1}};
        int[][] dirs8 = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1}};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!isOpaque(src, x, y)) continue;
                if (!whiteBorder[y][x]) {
                    colored.setRGB(x, y, src.getRGB(x, y) | 0xFF000000);
                } else {
                    int sr = 0, sg = 0, sb = 0, cnt = 0;
                    for (int[] d : dirs4) {
                        int nx = x + d[0], ny = y + d[1];
                        if (isOpaque(src, nx, ny) && !whiteBorder[ny][nx]) {
                            int nc = src.getRGB(nx, ny);
                            sr += (nc >> 16) & 0xFF;
                            sg += (nc >> 8) & 0xFF;
                            sb += nc & 0xFF;
                            cnt++;
                        }
                    }
                    if (cnt == 0) {
                        for (int[] d : dirs8) {
                            int nx = x + d[0], ny = y + d[1];
                            if (isOpaque(src, nx, ny) && !whiteBorder[ny][nx]) {
                                int nc = src.getRGB(nx, ny);
                                sr += (nc >> 16) & 0xFF;
                                sg += (nc >> 8) & 0xFF;
                                sb += nc & 0xFF;
                                cnt++;
                            }
                        }
                    }
                    if (cnt > 0) {
                        int avg = ((sr / cnt) << 16) | ((sg / cnt) << 8) | (sb / cnt);
                        boolean topLeft = (x + y) < (w + h) / 2;
                        colored.setRGB(x, y, deriveColoredOutline(avg, topLeft));
                    } else {
                        // Stray outer white nub not touching any interior pixel -> drop cleanly
                        colored.setRGB(x, y, 0x00000000);
                    }
                }
            }
        }

        // Step 2: Fit colored sprite (with its colored outline) inside [1..14] so outer 1px white border fits cleanly
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (isOpaque(colored, x, y)) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        int bw = maxX - minX + 1, bh = maxY - minY + 1;
        BufferedImage inner = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        if (bw <= w - 2 && bh <= h - 2) {
            int dx = (minX == 0) ? 1 : (maxX == w - 1 ? -1 : 0);
            int dy = (minY == 0) ? 1 : (maxY == h - 1 ? -1 : 0);
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    if (isOpaque(colored, x, y)) {
                        inner.setRGB(x + dx, y + dy, colored.getRGB(x, y));
                    }
                }
            }
        } else {
            double s = Math.min((w - 2.0) / bw, (h - 2.0) / bh);
            int nw = Math.max(1, (int) Math.round(bw * s));
            int nh = Math.max(1, (int) Math.round(bh * s));
            int ox = (w - nw) / 2;
            int oy = (h - nh) / 2;
            for (int y = 0; y < nh; y++) {
                int sy = minY + Math.min(bh - 1, (int) Math.floor((y + 0.5) * bh / nh));
                for (int x = 0; x < nw; x++) {
                    int sx = minX + Math.min(bw - 1, (int) Math.floor((x + 0.5) * bw / nw));
                    if (isOpaque(colored, sx, sy)) {
                        inner.setRGB(ox + x, oy + y, colored.getRGB(sx, sy));
                    }
                }
            }
        }

        // Step 3: Wrap 4-neighbor 1px #FFFFFF SR2 sticker outline around the colored outline
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (isOpaque(inner, x, y)) {
                    out.setRGB(x, y, inner.getRGB(x, y));
                } else {
                    boolean adj = isOpaque(inner, x - 1, y) || isOpaque(inner, x + 1, y)
                            || isOpaque(inner, x, y - 1) || isOpaque(inner, x, y + 1);
                    if (adj) {
                        out.setRGB(x, y, 0xFFFFFFFF);
                    }
                }
            }
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File("src/main/resources/assets/mcslime/textures/item");
        int scale = 5;
        int cols = 7;
        int rows = (TARGETS.length + cols - 1) / cols;
        int cellW = 16 * scale * 2 + 24;
        int cellH = 16 * scale + 26;
        BufferedImage sheet = new BufferedImage(cols * cellW + 20, rows * cellH + 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x1E, 0x20, 0x28));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.setColor(new Color(0xEE, 0xF0, 0xF5));
        g.drawString("28 Chickens & Crops: White-Only (Left) vs Colored Inner + White Outer Outline (Right)", 12, 22);
        g.setFont(new Font("SansSerif", Font.PLAIN, 10));

        for (int i = 0; i < TARGETS.length; i++) {
            File f = new File(dir, TARGETS[i]);
            BufferedImage before = ImageIO.read(f);
            BufferedImage after = upgrade(before);
            ImageIO.write(after, "PNG", f);

            int gx = 10 + (i % cols) * cellW;
            int gy = 30 + (i / cols) * cellH;
            g.setColor(new Color(0x2E, 0x32, 0x3F));
            g.fillRoundRect(gx, gy, cellW - 8, cellH - 8, 6, 6);
            g.drawImage(before, gx + 6, gy + 4, 16 * scale, 16 * scale, null);
            g.drawImage(after, gx + 6 + 16 * scale + 6, gy + 4, 16 * scale, 16 * scale, null);
            g.setColor(new Color(0x9C, 0xF0, 0xB8));
            String name = TARGETS[i].replace("_spawn_egg.png", "").replace(".png", "");
            g.drawString(name, gx + 6, gy + 16 * scale + 15);
        }
        g.dispose();

        File outSheet = new File("docs/art_spec_v7/chickens_crops_double_outline.png");
        ImageIO.write(sheet, "PNG", outSheet);
        System.out.println("Upgraded " + TARGETS.length + " chicken & crop icons -> " + outSheet.getPath());
    }
}
