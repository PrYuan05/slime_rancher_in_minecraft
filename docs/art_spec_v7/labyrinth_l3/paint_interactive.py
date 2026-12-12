"""Grey Labyrinth interactive plants and warp pad (PR #91 follow-up), 16x16, Jappa style.

Material briefs (texture-crafter Step 0):
- labyrinth_bounce_bloom (top): a broad springy flower head lying flat on island grass. Fleshy, matte-satin petals.
  Real analogues: Rafflesia's thick five-lobed bloom, a giant water-lily pad. Vanilla anchors: block/lily_pad (flat
  ground-lying round silhouette), block/spore_blossom (lobed petals round a centre). Pink-magenta (H~320) to sit with
  Dream Land's pink light; shadows to violet, lights to warm pink.
- labyrinth_lamp_bloom (closed / open, cross): a bioluminescent bud that opens into a glowing cup when a player comes
  near. Real analogues: a tulip bud; foxfire / glowing mushroom light. Vanilla anchors: block/torchflower (cross bud
  silhouette), block/pitcher_crop stages. Violet-indigo petals (the Waterworks' hue) with a 20% cyan glow focus.
- labyrinth_warp_pad (top): a carved lilac stone floor tile with an inlaid glowing ring. Real analogues: a marble
  medallion with luminescent enamel inlay. Vanilla anchor: block/chiseled_stone_bricks (1 px bevel, mirrored centre);
  the stone uses labyrinth_lilac_brick's palette, the ring a cyan-violet glow.

New files only (nothing overwritten). Run: python -I docs/art_spec_v7/labyrinth_l3/paint_interactive.py
"""
import math
import os
import sys

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "..", "src", "main", "resources", "assets", "mcslime", "textures", "block")


def hx(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def h(x, y, salt=0):
    v = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v ^ (v >> 16)) / 0xFFFFFFFF


def bounce_bloom():
    pet = [hx(c) for c in ("#5a2a6e", "#8a3d92", "#a84fa6", "#c766b6", "#dd86c4", "#efaecf")]
    ctr = [hx(c) for c in ("#7a3486", "#e6b4cc", "#f4d6e0")]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx) + 0.3
            rim = 6.6 + 1.1 * math.cos(5 * a)
            if r > rim:
                continue
            if r < 2.2:
                im.putpixel((x, y), ctr[2] if dx + dy < -0.5 else ctr[1])
                continue
            if r < 3.2:
                im.putpixel((x, y), ctr[0])
                continue
            if r > rim - 1.0:
                im.putpixel((x, y), pet[0] if dx + dy > -2 else pet[1])
                continue
            crease = math.cos(5 * a) < -0.78
            lit = -(dx + dy) / 10.0             # top-left light
            t = 0.45 + lit * 0.5 - (r - 3.2) / (rim - 3.2) * 0.25 + (0.08 if h(x // 2, y // 2, 3) > 0.6 else 0)
            if crease:
                t -= 0.35
            i = 1 + max(0, min(4, int(t * 5)))
            im.putpixel((x, y), pet[i])
    return im


def lamp_bloom(open_):
    stem = [hx(c) for c in ("#2e3f5a", "#3f5f78", "#5a8496")]
    pet = [hx(c) for c in ("#2c2460", "#40388a", "#5a50b0", "#7670cc", "#9a94e0")]
    glow = [hx(c) for c in ("#5fc8dc", "#9eeef6", "#d6fbff")]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(9, 16):                      # stem
        for x in (7, 8):
            im.putpixel((x, y), stem[1] if x == 7 else stem[0])
    for (x, y, c) in ((5, 12, 2), (6, 12, 1), (6, 11, 2), (4, 13, 1), (5, 13, 1),
                      (10, 11, 1), (9, 12, 1), (10, 12, 0), (11, 12, 0), (9, 11, 2)):
        im.putpixel((x, y), stem[c])            # two leaves
    if not open_:
        for y in range(2, 10):
            for x in range(4, 12):
                e = ((x - 7.5) / 3.0) ** 2 + ((y - 5.8) / 3.8) ** 2
                if e > 1.0:
                    continue
                if e > 0.72:
                    c = pet[0] if x >= 8 or y >= 8 else pet[1]
                else:
                    t = 0.55 - (x - 7.5) / 8.0 - (y - 5.8) / 10.0
                    c = pet[max(1, min(4, int(t * 4) + 1))]
                im.putpixel((x, y), c)
        # seams between the folded petals and a faint glow at the tip
        for y in range(3, 9):
            im.putpixel((7, y), pet[1] if y > 4 else pet[2])
        im.putpixel((7, 2), glow[0])
        im.putpixel((8, 2), glow[0])
        im.putpixel((7, 3), glow[1])
        return im
    # open: four petals splayed out into a cup round a glowing core
    for y in range(1, 11):
        for x in range(1, 15):
            dx, dy = x - 7.5, y - 6.0
            lobe = max(1 - ((abs(dx) - 4.2) / 2.6) ** 2 - ((dy - 0.5) / 4.2) ** 2,
                       1 - (dx / 3.2) ** 2 - ((dy + 1.5) / 4.0) ** 2)
            if lobe <= 0:
                continue
            core = math.hypot(dx, dy + 0.5)
            if core < 1.6:
                c = glow[2]
            elif core < 2.6:
                c = glow[1]
            elif core < 3.3:
                c = glow[0]
            elif lobe < 0.22:
                c = pet[0] if dx > -2 or dy > 2 else pet[1]
            else:
                t = 0.5 - dx / 12.0 - dy / 12.0 + (0.12 if h(x // 2, y // 2, 7) > 0.65 else 0)
                c = pet[max(1, min(4, int(t * 4) + 1))]
            im.putpixel((x, y), c)
    return im


def warp_pad():
    st = [hx(c) for c in ("#7f7a9c", "#9a95b3", "#aba4c4", "#b5accc", "#bfb4d4", "#d3c5e4")]
    ring = [hx(c) for c in ("#4e4490", "#6d5fb0", "#8fd2ee", "#c8f2ff")]
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            mx, my = min(x, 15 - x), min(y, 15 - y)       # mirror symmetric both ways
            r = math.hypot(x - 7.5, y - 7.5)
            if x == 0 or y == 0:
                c = st[5]
            elif x == 15 or y == 15:
                c = st[0]
            elif x == 1 or y == 1:
                c = st[4]
            elif x == 14 or y == 14:
                c = st[1]
            elif 5.6 <= r < 6.4:
                c = ring[1] if x + y > 15 else ring[0] if r >= 6.0 else ring[1]
            elif 4.4 <= r < 5.6:
                c = ring[3] if (x + y < 14 and r < 5.0) else ring[2]
            elif 3.6 <= r < 4.4:
                c = ring[0]
            elif r < 1.3:
                c = ring[3]
            elif r < 2.1:
                c = ring[2] if (mx == my or mx == 7 or my == 7) else st[1]
            else:
                g = h(mx // 2, my // 2, 11)
                c = st[3] if g < 0.4 else st[2] if g < 0.75 else st[4]
                if r < 3.6:
                    c = st[1] if g < 0.5 else st[2]
            im.putpixel((x, y), c)
    return im


def main():
    out = {
        "labyrinth_bounce_bloom.png": bounce_bloom(),
        "labyrinth_lamp_bloom.png": lamp_bloom(False),
        "labyrinth_lamp_bloom_open.png": lamp_bloom(True),
        "labyrinth_warp_pad_top.png": warp_pad(),
    }
    for name, im in out.items():
        p = os.path.join(OUT, name)
        if os.path.exists(p) and "--force" not in sys.argv:
            print("skip (exists, hand-edited?):", name)
            continue
        im.save(p)
        print("wrote", name)
    sheet = Image.new("RGBA", (4 * 170, 170), (60, 60, 60, 255))
    for i, im in enumerate(out.values()):
        sheet.paste(im.resize((160, 160), Image.NEAREST), (i * 170 + 5, 5), im.resize((160, 160), Image.NEAREST))
    sheet.save(os.path.join(os.path.dirname(__file__), "interactive_preview.png"))


if __name__ == "__main__":
    main()
