"""Walkway routing for SR2 area models (2026-12-21, user: 「挖步道並不是你碰不碰牆的問題 你現在要做好可以用的工具」).

The old walkways were straight lines cut through whatever stood between their ends. route() finds the way a builder
would: along floors that are already there, through SR2's own doorways, over a bridge where there is nothing, up and
down at most one block per step (so it is walked both ways), and through a building's wall only when there is no other
way (a wall block in the way costs as much as a long detour). A 3-wide deck where it is open, narrowing to the middle
lane where the walls close in: the side lanes never cut a building (class in KEEP).

lay(grid, routes, ...) lays routes in two phases, so a route's own ramp never cuts its deck: first every headroom, then
every deck but in a headroom (a side deck not in a diagonal step's corner either). LabyrinthLayout.sr2Walkways lays the exported segments the same way.

segments(path): the route as straight runs that rasterize back to exactly the same cells (round half to even, as
LabyrinthLayout's Math.rint), exported as walkA_i / walkB_i.
"""
import heapq
import numpy as np

AIR = 0
DIRS = [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)]
C_WALL = 30.0      # a building block cut in the middle lane (3 high: a door cut through costs ~90 blocks of detour)
C_ROCK = 2.0       # a rock or soil block cut in the middle lane
C_SIDE = 0.25      # a rock block cut in a side lane
C_BRIDGE = 2.5     # a deck block laid where there is nothing under the middle lane
C_SIDE_DECK = 0.2


def raster(a, b):
    """The cells LabyrinthLayout.sr2Walkways (Math.rint) and lay() put on the line a -> b."""
    (ax, ay, az), (bx, by, bz) = a, b
    n = max(abs(bx - ax), abs(bz - az), 1)
    out = []
    for i in range(n + 1):
        t = i / n
        out.append((int(round(ax + (bx - ax) * t)), int(round(ay + (by - ay) * t)), int(round(az + (bz - az) * t))))
    return out


def segments(path):
    """Greedy straight runs whose raster() is exactly the path's cells."""
    segs = []
    i = 0
    while i < len(path) - 1:
        j = i + 1
        while j + 1 < len(path) and raster(path[i], path[j + 1]) == path[i:j + 2]:
            j += 1
        if raster(path[i], path[j]) != path[i:j + 1]:   # cannot happen for one step, but keep it exact
            j = i + 1
        segs.append((path[i], path[j]))
        i = j
    return segs


def _costs(grid, keep, fluid, lo, hi, reserved=None):
    """Node cost of standing with feet at each cell of the box lo..hi (grid indices, hi exclusive)."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    NX, NY, NZ = grid.shape
    # pad a block round (side lanes) and 1 under / 3 over (deck, headroom)
    X0, X1, Y0, Y1, Z0, Z1 = max(0, x0 - 1), min(NX, x1 + 1), max(0, y0 - 1), min(NY, y1 + 3), max(0, z0 - 1), min(NZ, z1 + 1)
    g = grid[X0:X1, Y0:Y1, Z0:Z1]
    so = g != AIR
    kp = np.isin(g, list(keep))
    fl = np.isin(g, list(fluid))
    floorc = np.isin(g, [7])
    mid = np.where(~so, 0.0, np.where(kp, C_WALL, C_ROCK))
    mid = np.where(fl, C_WALL, mid)
    mid = np.where(floorc, 1e6, mid)          # SR2's marked floors are never cut
    side = np.where(so & ~kp & ~fl & ~floorc, C_SIDE, 0.0)
    deck_mid = np.where(so & ~fl, 0.0, C_BRIDGE)
    if reserved is not None:   # another route's room: no deck of this one goes there
        deck_mid = np.where(reserved[X0:X1, Y0:Y1, Z0:Z1] & ~so, np.inf, deck_mid)
    deck_side = np.where(so & ~fl, 0.0, C_SIDE_DECK)
    sx, sy, sz = g.shape
    cost = np.empty((x1 - x0, y1 - y0, z1 - z0))
    ox, oy, oz = x0 - X0, y0 - Y0, z0 - Z0
    # body: cells y..y+2 of the middle lane, sums by shifted views
    def view(a, dx, dy, dz):
        out = np.full(cost.shape, np.nan)
        xs, ys, zs = ox + dx, oy + dy, oz + dz
        xa, ya, za = max(0, -xs), max(0, -ys), max(0, -zs)
        xb = min(cost.shape[0], sx - xs)
        yb = min(cost.shape[1], sy - ys)
        zb = min(cost.shape[2], sz - zs)
        if xb > xa and yb > ya and zb > za:
            out[xa:xb, ya:yb, za:zb] = a[xs + xa:xs + xb, ys + ya:ys + yb, zs + za:zs + zb]
        return out
    c = view(deck_mid, 0, -1, 0)
    for h in range(3):
        c = c + view(mid, 0, h, 0)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                continue
            c = c + np.nan_to_num(view(deck_side, dx, -1, dz), nan=C_SIDE_DECK)
            for h in range(3):
                c = c + np.nan_to_num(view(side, dx, h, dz), nan=0.0)
    cost = np.where(np.isnan(c), np.inf, c)
    # a lane a side lane leaves standing (building, SR2 floor, water): a diagonal step past it is not walked
    stay = (kp | fl | floorc).astype(np.float64)
    kb = np.nan_to_num(view(stay, 0, 0, 0), nan=1) + np.nan_to_num(view(stay, 0, 1, 0), nan=1) + np.nan_to_num(view(stay, 0, 2, 0), nan=1)
    return cost, kb > 0


def route(grid, a, b, keep, fluid, margin=28, max_nodes=1_500_000, reserved=None):
    """Feet a -> feet b (grid indices): the cheapest walkable way (see the module doc), or None."""
    NX, NY, NZ = grid.shape
    lo = (max(0, min(a[0], b[0]) - margin), max(1, min(a[1], b[1]) - 10), max(0, min(a[2], b[2]) - margin))
    hi = (min(NX, max(a[0], b[0]) + margin + 1), min(NY - 4, max(a[1], b[1]) + 10 + 1), min(NZ, max(a[2], b[2]) + margin + 1))
    cost, kb = _costs(grid, keep, fluid, lo, hi, reserved)
    kb_l = kb.ravel()
    sx, sy, sz = cost.shape
    A = (a[0] - lo[0], a[1] - lo[1], a[2] - lo[2])
    B = (b[0] - lo[0], b[1] - lo[1], b[2] - lo[2])
    if not all(0 <= A[i] < cost.shape[i] for i in range(3)) or not all(0 <= B[i] < cost.shape[i] for i in range(3)):
        return None
    cost_l = cost.ravel()

    def idx(x, y, z):
        return (x * sy + y) * sz + z

    def h(x, y, z):
        dx, dz = abs(x - B[0]), abs(z - B[2])
        return max(max(dx, dz) + 0.4142 * min(dx, dz), abs(y - B[1]))

    # the state is the cell and the way the last step went (8 = none yet): a ramp climbs or drops only straight on, and
    # a turn is at most square, so a route never comes back over itself within its headroom (a ladder of zigzags in
    # two columns would stand each step's deck in the step before's headroom)
    start, goal = idx(*A) * 9 + 8, idx(*B)
    g = {start: 0.0}
    par = {start: -1}
    pq = [(h(*A), 0.0, start)]
    n = 0
    end = None
    while pq:
        f, gc, s_ = heapq.heappop(pq)
        if gc > g.get(s_, np.inf):
            continue
        k, last = divmod(s_, 9)
        if k == goal:
            end = s_
            break
        n += 1
        if n > max_nodes:
            return None
        x, r = divmod(k, sy * sz)
        y, z = divmod(r, sz)
        ldx, ldz = DIRS[last] if last < 8 else (0, 0)
        for di, (dx, dz) in enumerate(DIRS):
            if dx * ldx + dz * ldz < 0:          # never back on itself
                continue
            nx, nz = x + dx, z + dz
            if not (0 <= nx < sx and 0 <= nz < sz):
                continue
            step = 1.4142 if dx and dz else 1.0
            for dy in (0, 1, -1):
                if dy and last < 8 and di != last:   # up or down only straight on
                    continue
                ny = y + dy
                if not (0 <= ny < sy):
                    continue
                kk = idx(nx, ny, nz)
                c = cost_l[kk]
                if not np.isfinite(c):
                    continue
                if dx and dz:   # LabyrinthLayoutTest.walk steps 4 ways: both corners must open as side lanes
                    if kb_l[idx(nx, y, z)] or kb_l[idx(x, y, nz)] or kb_l[idx(nx, ny, z)] or kb_l[idx(x, ny, nz)]:
                        continue
                # never back over its own way within a headroom (a loop round to climb its own start)
                back, a_ = False, s_
                for _ in range(14):
                    if a_ == -1:
                        break
                    ak = a_ // 9
                    axx, ar = divmod(ak, sy * sz)
                    ayy, azz = divmod(ar, sz)
                    if axx == nx and azz == nz and abs(ayy - ny) < 4:
                        back = True
                        break
                    a_ = par[a_]
                if back:
                    continue
                ng = gc + step + c + (0.3 if dy else 0.0)
                ss = kk * 9 + di
                if ng < g.get(ss, np.inf):
                    g[ss] = ng
                    par[ss] = s_
                    heapq.heappush(pq, (ng + h(nx, ny, nz), ng, ss))
    if end is None:
        return None
    path = []
    s_ = end
    while s_ != -1:
        k = s_ // 9
        x, r = divmod(k, sy * sz)
        y, z = divmod(r, sz)
        path.append((x + lo[0], y + lo[1], z + lo[2]))
        s_ = par[s_]
    path.reverse()
    return path


def rooms(shape, paths):
    """The feet-and-head cells (and the third over a climb) of laid routes, as lay() keeps them free."""
    r = np.zeros(shape, bool)
    for p in paths:
        for i, (x, y, z) in enumerate(p):
            r[x, y, z] = r[x, y + 1, z] = True
            if (i > 0 and p[i - 1][1] != y) or (i + 1 < len(p) and p[i + 1][1] != y):
                r[x, y + 2, z] = True
    return r


def lay(grid, paths, keep, deck_cls, protect=None):
    """Lay routes (lists of feet cells, grid indices) in two phases: every headroom, then every deck not in a
    middle lane's headroom. Side lanes leave a building (keep) or SR2 floor standing. protect: cells never touched."""
    NX, NY, NZ = grid.shape
    keep_l = set(keep) | {7}
    # the room a walker needs (LabyrinthLayoutTest.walk): feet and head over every cell, and a third block where a
    # step climbs from it or drops into it; no deck goes there. (The headroom cuts 3 everywhere; a deck of a later
    # stretch passing over a level stretch may close the third.)
    # (route by route; one that starts where the last ended goes on from it, as LabyrinthLayout.sr2Walkways reads the
    # runs: a run that starts where the last ended goes on from it)
    mid_body = set()
    chains = []
    for p in paths:
        if chains and chains[-1] and p and chains[-1][-1] == p[0]:
            chains[-1] = chains[-1] + list(p[1:])
        else:
            chains.append(list(p))
    for sq in chains:
        for i, (x, y, z) in enumerate(sq):
            mid_body.add((x, y, z))
            mid_body.add((x, y + 1, z))
            if (i > 0 and sq[i - 1][1] != y) or (i + 1 < len(sq) and sq[i + 1][1] != y):
                mid_body.add((x, y + 2, z))
    # a diagonal step is walked through its corners (LabyrinthLayoutTest.walk steps 4 ways): no side deck of any route
    # goes in a corner's way, from the lower end's feet to over the higher's head (a deck right under a route's feet
    # still goes: the step keeps its other corner); the routes taken as one sequence, as LabyrinthLayout.sr2Walkways
    # reads the exported runs
    corner = set()
    for (x, y, z), (x2, y2, z2) in ((a, b) for sq in chains for a, b in zip(sq, sq[1:])):
        if abs(x2 - x) == 1 and abs(z2 - z) == 1 and abs(y2 - y) <= 1:
            for cx, cz in ((x2, z), (x, z2)):
                for yy in range(min(y, y2), max(y, y2) + 3):
                    corner.add((cx, yy, cz))
    for p in paths:
        for x, y, z in p:
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    xx, zz = x + dx, z + dz
                    if not (0 <= xx < NX and 0 <= zz < NZ):
                        continue
                    for hh in range(3):
                        yy = y + hh
                        if not (0 <= yy < NY):
                            continue
                        c = grid[xx, yy, zz]
                        if c == AIR or (protect is not None and protect[xx, yy, zz]):
                            continue
                        if (dx or dz) and c in keep_l:
                            continue
                        if c == 7:
                            continue
                        grid[xx, yy, zz] = AIR
    for p in paths:
        for x, y, z in p:
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    xx, zz, yy = x + dx, z + dz, y - 1
                    if not (0 <= xx < NX and 0 <= zz < NZ and 0 <= yy < NY):
                        continue
                    if (xx, yy, zz) in mid_body or ((dx or dz) and (xx, yy, zz) in corner):
                        continue
                    if grid[xx, yy, zz] == AIR or grid[xx, yy, zz] in (5, 6):
                        grid[xx, yy, zz] = deck_cls


def _stand(grid, c, fluid):
    x, y, z = c
    NX, NY, NZ = grid.shape
    if not (0 <= x < NX and 0 <= z < NZ and 1 <= y < NY - 2):
        return False
    u = grid[x, y - 1, z]
    return u != AIR and u not in fluid and grid[x, y, z] == AIR and grid[x, y + 1, z] == AIR


def _step(grid, p, q, fluid):
    """LabyrinthLayoutTest.walk's one step p -> q (4-adjacent): level, up 1 with room over the head, down up to 3."""
    if not _stand(grid, q, fluid):
        return False
    dy = q[1] - p[1]
    if dy == 0:
        return True
    if dy == 1:
        return grid[p[0], p[1] + 2, p[2]] == AIR
    if -3 <= dy < 0:
        return grid[q[0], p[1], q[2]] == AIR and grid[q[0], p[1] + 1, q[2]] == AIR
    return False


def check(grid, path, fluid=(5, 6)):
    """Where a laid route is not walked both ways (LabyrinthLayoutTest.walk's rules): indices i with path[i] -> path[i+1]
    or back broken. A diagonal step is walked through either corner, at either end's height."""
    bad = []
    for i in range(len(path) - 1):
        p, q = path[i], path[i + 1]
        if not (_stand(grid, p, fluid) and _stand(grid, q, fluid)):
            bad.append(i)
            continue
        if abs(p[0] - q[0]) + abs(p[2] - q[2]) == 1:
            ok = _step(grid, p, q, fluid) and _step(grid, q, p, fluid)
        else:
            ok = False
            for m in ((q[0], p[2]), (p[0], q[2])):
                for my in {p[1], q[1]}:
                    mm = (m[0], my, m[1])
                    if _step(grid, p, mm, fluid) and _step(grid, mm, q, fluid) and _step(grid, q, mm, fluid) and _step(grid, mm, p, fluid):
                        ok = True
        if not ok:
            bad.append(i)
    return bad


def why(grid, p, q, fluid=(5, 6)):
    """In words, why the step p -> q (or back) is not walked."""
    out = []
    for c, nm in ((p, 'from'), (q, 'to')):
        x, y, z = c
        if grid[x, y - 1, z] == AIR or grid[x, y - 1, z] in fluid:
            out.append(f'{nm}: nothing under ({grid[x, y - 1, z]})')
        if grid[x, y, z] != AIR or grid[x, y + 1, z] != AIR:
            out.append(f'{nm}: no room ({grid[x, y, z]}, {grid[x, y + 1, z]})')
    if not out:
        out.append('the corner / climb rule')
    return '; '.join(out)


def report(npz, limit=20):
    """python sr2_route.py <area>_grid.npz: every route of a converted area checked, the broken steps explained."""
    d = np.load(npz)
    grid, RT, o = d['grid'], d['routes'], d['origin']
    paths = {}
    for ri, x, y, z in RT:
        paths.setdefault(int(ri), []).append((int(x), int(y), int(z)))
    nb = 0
    for ri, pth in sorted(paths.items()):
        bad = check(grid, pth)
        if bad:
            nb += 1
            if nb <= limit:
                i = bad[0]
                p, q = pth[i], pth[i + 1]
                print(f'route {ri}: {len(bad)} broken of {len(pth) - 1}; first at {tuple(int(v) for v in np.add(p, o))} -> '
                      f'{tuple(int(v) for v in np.add(q, o))}: {why(grid, p, q)}')
    print(f'{nb} of {len(paths)} routes not walked both ways')
    return nb


if __name__ == '__main__':
    import sys
    if len(sys.argv) > 1:
        sys.exit(1 if report(sys.argv[1]) else 0)
    # self-check: a room with one 1-wide door; the route goes through the door, not the wall
    G = np.zeros((40, 12, 30), np.int16)
    G[:, 0:3, :] = 1                 # ground
    G[20, 3:9, :] = 2                # a wall across x = 20 (BRICK)
    G[20, 3:6, 22] = 0               # its door at z = 22
    p = route(G, (5, 3, 5), (35, 3, 5), keep={2}, fluid={5, 6})
    assert p is not None
    through = [q for q in p if q[0] == 20]
    print('path', len(p), 'crosses x=20 at', through)
    assert all(q[2] == 22 for q in through), 'cut the wall instead of using the door'
    seg = segments(p)
    rebuilt = [seg[0][0]]
    for a_, b_ in seg:
        rebuilt += raster(a_, b_)[1:]
    assert rebuilt == p, 'segments do not rebuild the path'
    lay(G, [p], keep={2}, deck_cls=2)
    assert all(G[20, 3:9, z] .all() for z in range(30) if z != 22), 'a side lane cut the wall'
    assert check(G, p) == [], check(G, p)
    # a climb over a ridge and down into a pit, diagonally: walked both ways
    G2 = np.zeros((40, 20, 40), np.int16)
    G2[:, 0:3, :] = 1
    G2[15:25, 3:8, 15:25] = 1        # a rock mound 5 high
    G2[28:36, 0:3, 28:36] = 0        # a pit
    p2 = route(G2, (5, 3, 5), (34, 3, 34), keep={2}, fluid={5, 6})
    lay(G2, [p2], keep={2}, deck_cls=2)
    assert check(G2, p2) == [], check(G2, p2)
    print('mound route', len(p2), 'max y', max(q[1] for q in p2))
    G3 = np.zeros((50, 24, 20), np.int16)
    G3[:, 0:3, :] = 1
    for i in range(6):                 # a ridge across the whole way, stepped 1 a block on both faces, 6 high
        G3[18 + i:32 - i, 3 + i, :] = 1
    G3[30:50, 0:3, :] = 0              # and then a gap to bridge, to the far ledge
    G3[42:50, 0:3, :] = 1
    p3 = route(G3, (3, 3, 10), (46, 3, 10), keep={2}, fluid={5, 6})
    lay(G3, [p3], keep={2}, deck_cls=2)
    assert check(G3, p3) == [], check(G3, p3)
    print('ridge route', len(p3), 'max y', max(q[1] for q in p3), 'bridge blocks', int((G3[30:42, 2, :] == 2).sum()))
    # straight up a cliff to a ledge 6 over: no ladder of zigzags, a ramp; walked both ways
    G4 = np.zeros((40, 20, 40), np.int16)
    G4[:, 0:3, :] = 1
    G4[20:40, 3:9, :] = 1               # a cliff 6 high at x = 20
    p4 = route(G4, (18, 3, 20), (21, 9, 20), keep={2}, fluid={5, 6})
    lay(G4, [p4], keep={2}, deck_cls=2)
    assert check(G4, p4) == [], check(G4, p4)
    print('cliff route', len(p4))
    print('ok, segments', len(seg))
