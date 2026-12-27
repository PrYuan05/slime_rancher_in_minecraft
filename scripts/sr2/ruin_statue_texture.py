"""The carved stone slimes' stone: ss_ruin_stone's own texels laid out anew over 4 x 4 blocks (16 texels a block).

On a body several blocks wide the 16 x 16 texture lined its dark patches up into upright stripes, block after block. Here
every 16 x 4 piece is some 4 rows of that texture, pushed sideways by its own amount, so no two blocks line up. No new colour.
The gold room's statues have the same picture in old gold: each grey takes the place of one tone of brass_gilt (materials.json).
Usage: python scripts/sr2/ruin_statue_texture.py
"""
import json

import numpy as np
from PIL import Image

T = 'src/main/resources/assets/mcslime/textures/'
N, ROWS = 4, 4


def main():
    src = np.array(Image.open(T + 'block/ss_ruin_stone.png').convert('RGBA'))
    assert src.shape[:2] == (16, 16), src.shape
    rng, out = np.random.default_rng(7), np.zeros((16 * N, 16 * N, 4), np.uint8)
    for y in range(0, 16 * N, ROWS):
        # each piece of 4 rows once in a row of pieces, so a block and the next never show the same one side by side
        for x, g in enumerate(rng.permutation(16 // ROWS)[:N]):
            p = np.roll(src[g * ROWS:(g + 1) * ROWS], int(rng.integers(16)), 1)
            out[y:y + ROWS, x * 16:(x + 1) * 16] = p[:, ::-1] if rng.integers(2) else p
    Image.fromarray(out).save(T + 'entity/ruin_slime_statue.png')
    gilt = json.load(open('docs/art_spec_v7/labyrinth/materials.json', encoding='utf-8'))['ramps']['brass_gilt']['tones'].split()[4:]
    greys = sorted(map(tuple, np.unique(out[..., :3].reshape(-1, 3), axis=0).tolist()), key=sum)
    assert len(greys) == len(gilt) == 5, (greys, gilt)
    gold = out.copy()
    for g, h in zip(greys, gilt):
        gold[(out[..., :3] == g).all(-1), :3] = [int(h[i:i + 2], 16) for i in (1, 3, 5)]
    Image.fromarray(gold).save(T + 'entity/ruin_slime_statue_gold.png')
    print('colours', len(np.unique(src.reshape(-1, 4), axis=0)), '->', len(np.unique(out.reshape(-1, 4), axis=0)))


if __name__ == '__main__':
    main()
