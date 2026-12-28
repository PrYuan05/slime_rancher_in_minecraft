"""The shared bronze parts (labyrinth_brass_band, labyrinth_brass_ring_d*) for buildings that a script puts together, so a room needs no parts of its own.

hoop(): a band round a tower of blocks. It follows the steps of the wall like the hoops on the towers of the Strand, and picks the same states as the game
does (LabyrinthBrassBandBlock.hoopState). An arch out of d7w14 and two straight bands: door_arch() in lava_river_70.py.
"""
SIDE = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
ORDER = list(SIDE)
RING_WIDTH = {2: 4, 3: 4, 4: 5, 5: 6, 6: 7, 7: 8, 8: 8, 9: 9, 11: 10, 13: 11, 15: 12, 17: 14}      # px, as BrassRingMath.RING_WIDTH


def turned(side, quarters):
    return ORDER[(ORDER.index(side) + quarters) % 4]


def hoop_width(across):
    """how wide the hoop on a tower that many blocks across is: as the frame of the largest ring that fits (BrassRingMath.hoopWidth)"""
    return RING_WIDTH[max(d for d in RING_WIDTH if d <= across)]


def hoop_state(wall, x, z, width, turn, block=lambda x, z: False):
    """the band for the empty cell (x, z) beside a wall; None where it touches none. wall(x, z) tells whether the
    band goes round that block, block(x, z) whether anything stands there: a wall that only goes on past the end of the band is no corner."""
    at = lambda *sides: wall(x + sum(SIDE[s][0] for s in sides), z + sum(SIDE[s][1] for s in sides))
    left = 1 if turn == 0 else -1                                              # which way "left" lies, by the edge the band hugs (LabyrinthBrassBandBlock.leftSide)
    sides, facing, shape = [s for s in ORDER if at(s)], None, 'straight'
    if sides:
        facing = turned(sides[0], 2)
        for other in sides[1:]:
            shape = {turned(facing, left): 'inner_left', turned(facing, -left): 'inner_right'}.get(other, shape)
    else:
        for a in ORDER:
            b = turned(a, 1)
            if at(a, b) and not any(block(x + SIDE[s][0], z + SIDE[s][1]) for s in (a, b)):
                facing = turned(a, 2)
                shape = 'outer_left' if b == turned(facing, left) else 'outer_right'
                break
    return facing and f'mcslime:labyrinth_brass_band[facing={facing},shape={shape},turn={turn},width={width}]'


def hoop(G, wall, y, box, across, turn=2, free=lambda x, z: True):
    """Puts the band into the empty cells round a wall in the row y; box is (x0, x1, z0, z1), turn 2 hugs the top of the row and 0 its foot.
    free(x, z) can keep it out of more cells, such as those inside a hollow tower. Returns how many."""
    width, band = hoop_width(across), {}
    for x in range(box[0], box[1] + 1):
        for z in range(box[2], box[3] + 1):
            if not wall(x, z) and (x, y, z) not in G and free(x, z):
                band[x, y, z] = hoop_state(wall, x, z, width, turn, lambda i, k: (i, y, k) in G)
    band = {p: s for p, s in band.items() if s}
    G.update(band)
    return len(band)
