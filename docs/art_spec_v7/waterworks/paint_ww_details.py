"""The small sheets of the Waterworks' steel gates, lamps, corals, nets and planters (see STEP0_設定卡.md). From the root of the repo:
python -X utf8 -I docs/art_spec_v7/waterworks/paint_ww_details.py [folder to write to]

waterworks_steel_smooth             128 px, no joints: the gate's leaf, its sill
waterworks_disc, _glow              the dark round plate over gate 7, the sign on it
waterworks_bronze, _lamp            the round lamps
waterworks_tube_<pink|blue>[_in]    barrel corals, outside and in the mouth
waterworks_wood, _rope, _leaf, _twig, _twig_tip     poles, nets, broad leaves, thin corals and their tips
waterworks_water                    labyrinth_water_stream's moving picture, solid where that is not clear: for water that bends (see ww_detail.pour)
"""
import os
import sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import paint_ww_stones as ww
from paint_ww_stones import noise, ramp, save, steel, STEEL


def specks(base, dl, seed, s=(1.2, .8)):
    """16 px, five tones in small clusters"""
    return ramp(base, dl, 5)[np.clip(np.round(noise(seed, s, 16) * 1.1 + 2), 0, 4).astype(int)]


def main():
    one = np.ones((16, 16, 1))
    y, x = np.mgrid[:16, :16]
    S = steel()
    save('waterworks_steel_smooth', S * 1.02)
    save('waterworks_disc', S[:16, :16] * .62)
    save('waterworks_glow', one * np.array([236, 246, 222]))
    save('waterworks_bronze', np.clip(steel(500) / np.array(STEEL) * np.array([176, 110, 74]), 0, 250)[:16, :16])
    save('waterworks_lamp', one * np.array([250, 166, 92]) - ((x // 3 + y // 2) % 2)[..., None] * np.array([0, 16, 24]))
    for name, c, seed in (('pink', (214, 72, 164), 600), ('blue', (74, 176, 196), 610)):
        I = specks(c, .13, seed)
        I[noise(620, (1.1, 1.1), 16) > 1.5] *= .8
        save('waterworks_tube_' + name, I)
        save(f'waterworks_tube_{name}_in', specks(np.array(c) * .42, .12, 630))
    I = specks((150, 104, 66), .16, 640, (2.6, .6))
    I[:, [3, 9, 14]] *= .86
    save('waterworks_wood', I)
    I = specks((176, 146, 98), .13, 650, (.7, .7))
    I[(x + y) % 4 == 0] *= .8
    save('waterworks_rope', I)
    I = specks((66, 146, 92), .14, 660, (1.8, .8))
    I[:, 4] *= 1.22
    I[:, [1, 7]] *= .84
    save('waterworks_leaf', I)
    save('waterworks_twig', specks((44, 96, 98), .12, 670))
    save('waterworks_twig_tip', specks((112, 196, 196), .1, 680))
    I = np.array(Image.open(ww.T + 'labyrinth_water_stream.png').convert('RGBA'))
    I[..., 3] = np.where(I[..., 3] > 60, 255, 0)
    Image.fromarray(I).save(ww.T + 'waterworks_water.png')
    with open(ww.T + 'labyrinth_water_stream.png.mcmeta', encoding='utf-8') as f, open(ww.T + 'waterworks_water.png.mcmeta', 'w', encoding='utf-8', newline='\n') as g:
        g.write(f.read())


if __name__ == '__main__':
    main()
