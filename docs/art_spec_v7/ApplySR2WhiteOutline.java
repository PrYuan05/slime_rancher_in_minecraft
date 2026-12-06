import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Applies a crisp SR2-style 1px #FFFFFF sticker outline around all 2D item icons in
 * src/main/resources/assets/mcslime/textures/item/, excluding Vacpack 3D mesh textures
 * and icons that already have a white outer border.
 */
public class ApplySR2WhiteOutline {
    private static final Set<String> SKIP_3D_TEXTURES = Set.of(
            "vacpack_gun.png",
            "vacpack_muzzle.png",
            "vacpack_muzzle_glow.png",
            "vacpack_orange.png",
            "vacpack_stripe.png",
            "vacpack_window.png",
            "vacpack_window_glow.png"
    );

    private static boolean hasWhiteOutline(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int bnd = 0, bright = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) < 128) continue;
                boolean edge = (x == 0 || y == 0 || x == w - 1 || y == h - 1
                        || ((img.getRGB(x - 1, y) >>> 24) & 0xFF) < 128
                        || ((img.getRGB(x + 1, y) >>> 24) & 0xFF) < 128
                        || ((img.getRGB(x, y - 1) >>> 24) & 0xFF) < 128
                        || ((img.getRGB(x, y + 1) >>> 24) & 0xFF) < 128);
                if (edge) {
                    bnd++;
                    int c = img.getRGB(x, y);
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                    if (r >= 220 && g >= 220 && b >= 220) bright++;
                }
            }
        }
        return bnd > 0 && (bright * 100 / bnd) >= 45;
    }

    private static BufferedImage addWhiteOutline(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (((src.getRGB(x, y) >>> 24) & 0xFF) >= 128) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < minX) return src;

        int bw = maxX - minX + 1;
        int bh = maxY - minY + 1;
        BufferedImage inner = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

        // Ensure 1px transparent padding on all 4 edges so the 1px white outline never clips
        if (bw <= w - 2 && bh <= h - 2) {
            int dx = (minX == 0) ? 1 : (maxX == w - 1 ? -1 : 0);
            int dy = (minY == 0) ? 1 : (maxY == h - 1 ? -1 : 0);
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    int argb = src.getRGB(x, y);
                    if (((argb >>> 24) & 0xFF) >= 128) {
                        inner.setRGB(x + dx, y + dy, argb | 0xFF000000);
                    }
                }
            }
        } else {
            // Scale cleanly with nearest-neighbor into (w-2)x(h-2) preserving aspect ratio
            double s = Math.min((w - 2.0) / bw, (h - 2.0) / bh);
            int nw = Math.max(1, (int) Math.round(bw * s));
            int nh = Math.max(1, (int) Math.round(bh * s));
            int ox = (w - nw) / 2;
            int oy = (h - nh) / 2;
            for (int y = 0; y < nh; y++) {
                int sy = minY + Math.min(bh - 1, (int) Math.floor((y + 0.5) * bh / nh));
                for (int x = 0; x < nw; x++) {
                    int sx = minX + Math.min(bw - 1, (int) Math.floor((x + 0.5) * bw / nw));
                    int argb = src.getRGB(sx, sy);
                    if (((argb >>> 24) & 0xFF) >= 128) {
                        inner.setRGB(ox + x, oy + y, argb | 0xFF000000);
                    }
                }
            }
        }

        // Draw crisp 1px #FFFFFF outline on 4-connected neighbors of opaque pixels
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = inner.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) >= 128) {
                    out.setRGB(x, y, argb);
                } else {
                    boolean adj = (x > 0 && ((inner.getRGB(x - 1, y) >>> 24) & 0xFF) >= 128)
                            || (x < w - 1 && ((inner.getRGB(x + 1, y) >>> 24) & 0xFF) >= 128)
                            || (y > 0 && ((inner.getRGB(x, y - 1) >>> 24) & 0xFF) >= 128)
                            || (y < h - 1 && ((inner.getRGB(x, y + 1) >>> 24) & 0xFF) >= 128);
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
        File[] files = dir.listFiles((d, n) -> n.endsWith(".png"));
        Arrays.sort(files, Comparator.comparing(File::getName));

        int updated = 0, already = 0, skipped3d = 0;
        java.util.List<File> previewFiles = new ArrayList<>();
        for (File f : files) {
            if (SKIP_3D_TEXTURES.contains(f.getName())) {
                skipped3d++;
                continue;
            }
            BufferedImage img = ImageIO.read(f);
            if (hasWhiteOutline(img)) {
                already++;
            } else {
                BufferedImage outlined = addWhiteOutline(img);
                ImageIO.write(outlined, "PNG", f);
                updated++;
            }
            previewFiles.add(f);
        }

        // Render preview sheet of all 2D item icons after outline unification
        int cols = 10;
        int rows = (previewFiles.size() + cols - 1) / cols;
        int scale = 4;
        int cellW = 16 * scale + 36;
        int cellH = 16 * scale + 26;
        BufferedImage sheet = new BufferedImage(cols * cellW + 20, rows * cellH + 34, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x1E, 0x20, 0x28));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.setColor(new Color(0xEE, 0xF0, 0xF5));
        g.drawString("All 2D Item Icons — Unified SR2 White Outline (" + previewFiles.size() + " icons)", 12, 20);
        g.setFont(new Font("SansSerif", Font.PLAIN, 10));

        for (int i = 0; i < previewFiles.size(); i++) {
            File f = previewFiles.get(i);
            BufferedImage img = ImageIO.read(f);
            int cx = 10 + (i % cols) * cellW;
            int cy = 28 + (i / cols) * cellH;
            g.setColor(new Color(0x2E, 0x32, 0x3F));
            g.fillRoundRect(cx, cy, cellW - 6, cellH - 6, 6, 6);
            int bx = cx + (cellW - 6 - 16 * scale) / 2;
            int by = cy + 4;
            g.drawImage(img, bx, by, 16 * scale, 16 * scale, null);
            String label = f.getName().replace(".png", "");
            if (label.length() > 16) label = label.substring(0, 15) + "..";
            g.setColor(hasWhiteOutline(img) ? new Color(0x9C, 0xF0, 0xB8) : new Color(0xF6, 0x90, 0x80));
            g.drawString(label, cx + 4, cy + 16 * scale + 15);
        }
        g.dispose();

        File sheetOut = new File("docs/art_spec_v7/items_white_outline_sheet.png");
        ImageIO.write(sheet, "PNG", sheetOut);
        System.out.printf("Done: updated=%d, alreadyWhite=%d, skipped3d=%d | Sheet: %s%n",
                updated, already, skipped3d, sheetOut.getPath());
    }
}
