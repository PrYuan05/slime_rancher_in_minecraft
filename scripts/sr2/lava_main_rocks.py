"""The height of the red rocks in the Lava Prisma Main Room, column by column -> lava_main_room_rocks.npz.
python -I lava_main_rocks.py <pts.npz: S points in the mod's frame, k their class> <out>"""
import sys
import numpy as np
from scipy import ndimage as nd
d = np.load(sys.argv[1]); S, k = d['S'], d['k']
X0, Z0, NX, NZ = 200, 50, 80, 76
q = S[(k == 'R') & (S[:, 1] < 118) & (S[:, 1] > 80)]
top = np.zeros((NX, NZ)); x, z = np.floor(q[:, 0]).astype(int) - X0, np.floor(q[:, 2]).astype(int) - Z0
ok = (x >= 0) & (z >= 0) & (x < NX) & (z < NZ)
np.maximum.at(top, (x[ok], z[ok]), q[ok, 1])
top = np.maximum(nd.median_filter(top, 3), nd.grey_erosion(top, 3))
np.savez_compressed(sys.argv[2], top=np.floor(top).astype(np.uint8), x0=X0, z0=Z0)
