"""The labyrinth's white stones in one tone (the user, 2027-01-02: check that the walls' colours agree). Run after paint_sky_smooth.py.

The small courses (labyrinth_sky_coursing) take the colours of the big stones (labyrinth_sky_smooth), darkest for darkest: they were a
step darker and greyer. The round corners' two pictures are cut anew out of the big stones, as build_round_corners.py does it: one is
the top of a stone, one its foot with the joint.
"""
from pathlib import Path

import numpy as np
from PIL import Image

T = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime/textures/block'
OLD = [(116, 114, 123), (140, 138, 146), (163, 161, 169), (176, 173, 180), (184, 182, 189), (193, 190, 197), (202, 199, 205)]
NEW = [(118, 114, 132), (138, 134, 150), (176, 173, 183), (189, 186, 195), (201, 199, 205), (210, 208, 212), (219, 217, 220)]


def main():
    for name in ('labyrinth_sky_coursing', 'labyrinth_sky_coursing_ctm'):
        a = np.array(Image.open(T / f'{name}.png').convert('RGBA'))
        b = a.copy()
        for o, n in zip(OLD, NEW):
            b[(a[..., :3] == o).all(-1), :3] = n
        assert {tuple(c) for c in b[..., :3].reshape(-1, 3).tolist()} <= set(NEW), name
        Image.fromarray(b).save(T / f'{name}.png', optimize=True)
    wall = np.array(Image.open(T / 'labyrinth_sky_smooth_ctm.png').convert('RGBA'))
    light = wall[..., :3] @ (.3, .59, .11)
    best = None
    for y in range(0, 128, 32):                                     # the piece of a stone that has no upright joint, and is the most even
        for x in range(0, 113):
            p = light[y + 3:y + 28, x:x + 16]
            if p.min() > 170 and (best is None or p.std() < best[0]) and p.std() > 4:
                best = (p.std(), x, y)
    _, x, y = best
    Image.fromarray(wall[y:y + 16, x:x + 16]).save(T / 'labyrinth_sky_round_corner_top.png', optimize=True)
    Image.fromarray(wall[y + 16:y + 32, x:x + 16]).save(T / 'labyrinth_sky_round_corner_low.png', optimize=True)
    print('round corners from', x, y)


if __name__ == '__main__':
    main()
