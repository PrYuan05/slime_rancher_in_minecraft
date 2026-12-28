"""給 BronzeBlockModelTest 的對照答案：幾十組「一顆青銅和它周圍 26 格」，用畫給使用者看的同一套算法（bronze_block.rim）算出每一面每個像素是什麼。

一行一組：27 格（x 最快，再 y，再 z；中間那格是第 14 個），再來每一面 <面><往內幾像素>:<256 個像素的 CRC>。
. 沒有　X 別的實心方塊　B 整塊　s 下半磚　t 上半磚　e 樓梯（朝東，下）　n 樓梯（朝北，上）　p 牆柱

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/bronze_cases.py      -> bronze_cases.txt
"""
import random
import zlib
from pathlib import Path

import numpy as np

import bronze_block as bb
from build_bronze_blocks import SIDES

BOXES = {'B': [((0, 0, 0), (16, 16, 16))], 's': [((0, 0, 0), (16, 8, 16))], 't': [((0, 8, 0), (16, 16, 16))], 'p': [((4, 0, 4), (12, 16, 12))],
         'e': [((0, 0, 0), (16, 8, 16)), ((8, 8, 0), (16, 16, 16))], 'n': [((0, 8, 0), (16, 16, 16)), ((0, 0, 0), (16, 8, 8))]}


def answer(cells):
    g = np.zeros((48, 48, 48), bool)
    for i, c in enumerate(cells):
        for a, b in BOXES.get(c, ()):
            o = (i % 3 * 16, i // 3 % 3 * 16, i // 9 * 16)
            g[tuple(slice(o[k] + a[k], o[k] + b[k]) for k in range(3))] = True
    out = []
    for side, ((n, away), (r, right), (d, down)) in SIDES.items():
        f = g.transpose(n, d, r)[:, ::down, ::right][::-away]
        cell = [1, 1, 1]
        cell[n] += away
        front = cells[cell[0] + 3 * cell[1] + 9 * cell[2]]
        for depth in range(16):
            inside, before, back = f[16 + depth], f[15 + depth], f[32 + depth]
            here = (inside & ~before)[16:32, 16:32]
            if not here.any() or depth == 0 and front == 'X':
                continue
            cover = inside | before
            near, up = bb.rim(cover, cover | back if d == 1 else None)
            tone = np.where(near == 0, np.where(up, 'U', 'L'), np.where(near == 1, 'M', 'S'))
            tone[~here] = '.'
            out.append(f'{side[0]}{depth}:{zlib.crc32("".join(tone.ravel()).encode()):08x}')
    return ' '.join(out)


if __name__ == '__main__':
    r = random.Random(104)
    lines = []
    for k in range(60):
        kinds = '..XB' if k < 24 else '..XBBsten' + 'p'
        cells = [r.choice(kinds) for _ in range(27)]
        cells[13] = 'B' if k < 30 else r.choice('stenp')
        lines.append(''.join(cells) + ' ' + answer(cells))
    (Path(__file__).parent / 'bronze_cases.txt').write_text('\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    print(len(lines), 'cases;', lines[0][:120])
