"""Fruit-tree root textures (brief: fruit_tree_roots_brief.md): each species' bark turned so its grain runs along the
root, with light and shade baked in by band (skill G-2 point 6). Writes textures/block/<species>_log_root.png (new files)."""
import colorsys, os, sys
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'block')
SPECIES = ['pogofruit', 'mint_mango', 'cuberry', 'phase_lemon', 'pomegranite', 'prickle_pear', 'polaricherry', 'kookadoba']

def shade(c, k):
    """k > 0: lighter, hue a little toward yellow, less saturated; k < 0: darker, hue a little toward red-purple, a little more saturated."""
    r, g, b, a = c
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    if k > 0:
        h = (h + 0.015 * k) % 1.0; s *= 1 - 0.10 * k; v = min(0.95, v * (1 + 0.16 * k))
    else:
        h = (h + 0.012 * k) % 1.0; s = min(0.9, s * (1 - 0.06 * k)); v *= 1 + 0.17 * k
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)

# per row of the 32 x 32 texture (texels 16 a block: a uv unit is 2 pixels): how many steps lighter (+) or darker (-) the bark is drawn there
BANDS = ([-1, 0, 1, 1, 1, 1, 0, -1]          # rows 0-7: tops (a 4/6/8 wide top takes the middle rows)
         + [1, 1, 0, 0, -1, -1, -2, -2]      # rows 8-15: sides of the sloping foot, light edge on top, shade at the ground
         + [1, 0, -2]                        # rows 16-18: sides of the ground part
         + [1, 0, -2]                        # rows 19-21: sides of the tip (a 2 high tip takes rows 19, 21)
         + [0] * 10)                         # rows 22-31: unused


def paint(species):
    bark = Image.open(os.path.join(ROOT, species + '_log.png')).convert('RGBA')
    turned = bark.transpose(Image.Transpose.ROTATE_90)      # grain now runs left-right, along the root
    out = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32):
            out.putpixel((x, y), shade(turned.getpixel((x % 16, y % 16)), BANDS[y]))
    path = os.path.join(ROOT, species + '_log_root.png')
    if os.path.exists(path) and '--force' not in sys.argv:
        print('exists, skipped (pass --force to repaint):', path); return
    out.save(path)
    print('wrote', path)

if __name__ == '__main__':
    for s in SPECIES: paint(s)
