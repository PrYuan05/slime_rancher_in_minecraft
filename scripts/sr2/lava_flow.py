"""Where Minecraft's lava runs to: vanilla's rule for a flowing fluid (FlowingFluid, lava outside the Nether: two less a block, looks two blocks
ahead for a way down), so that a building's lava is laid as it stays and does not start to move when a player comes near.

settle(solid, sources) -> {cell: level}, level 0 a source, 2, 4, 6 running, 8 falling
"""
FLAT = ((1, 0), (-1, 0), (0, 1), (0, -1))
DROP, AHEAD = 2, 2


def settle(solid, sources, low=-99):
    """low: under this row there is nothing left to land on"""
    fluid = {p: (8, False) for p in sources}                                            # amount, falling
    fixed = set(sources)
    under = lambda p: (p[0], p[1] - 1, p[2])

    def comes(p):
        """what a cell that is no source should hold (getNewLiquid)"""
        x, y, z = p
        if (x, y + 1, z) in fluid:
            return 8, True
        most = max((fluid[q][0] for a, b in FLAT if (q := (x + a, y, z + b)) in fluid), default=0) - DROP
        return (most, False) if most > 0 else None

    hole = lambda p: under(p) not in solid

    def far(p, gone, came):
        best = 1000
        for d in FLAT:
            if d == came:
                continue
            q = (p[0] + d[0], p[1], p[2] + d[1])
            if q in solid or q in fixed:
                continue
            if hole(q):
                return gone
            if gone < AHEAD:
                best = min(best, far(q, gone + 1, (-d[0], -d[1])))
        return best

    def spread(p):
        x, y, z = p
        amount, falling = fluid[p]
        down = under(p)
        if down not in solid and down not in fluid:
            return [(down, (8, True))] if y > low else []
        if p not in fixed and down in fluid:                                            # it runs into more of its own
            return []
        if (7 if falling else amount - DROP) <= 0:
            return []
        least, to = 1000, []
        for d in FLAT:
            q = (x + d[0], y, z + d[1])
            if q in solid or q in fixed:
                continue
            k = 0 if hole(q) else far(q, 1, (-d[0], -d[1]))
            if k < least:
                to = []
            if k <= least:
                to.append(q)
                least = k
        return [(q, comes(q)) for q in to if q not in fluid]

    for _ in range(400):
        before = dict(fluid)
        for p in sorted(fluid, key=lambda p: -p[1]):
            if p in fixed or p not in fluid:
                continue
            new = comes(p)
            if new is None:
                del fluid[p]
            else:
                fluid[p] = new
        for p in sorted(fluid, key=lambda p: -p[1]):
            for q, v in spread(p):
                if v:
                    fluid[q] = v
        if fluid == before:
            return {p: 0 if p in fixed else 8 if falling else 8 - amount for p, (amount, falling) in fluid.items()}
    raise AssertionError(('the lava does not come to rest', sorted(set(fluid.items()) ^ set(before.items()))[:12]))
