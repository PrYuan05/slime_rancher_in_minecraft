"""Route A M3: opens a skylight over the Ringtail Gordo in the generated ss_gordo_caves template.

SR2's Ringtail Gordo turns to stone by day and wakes at dusk; GordoSlimeEntity.tickPetrify only petrifies it when it
can see the sky, which it never could inside the calcite cave. Mirrors StoryStructureBuilder.buildSsGordoCaves (keep
the two in step) so the .nbt is updated without a full runData. Idempotent.

Run from the repo root:  python docs/art_spec_v7/terrain/patch_gordo_caves_skylight.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from patch_vault_template import read, write  # noqa: E402

PATH = 'src/generated/resources/data/mcslime/structure/story/ss_gordo_caves.nbt'
SHAFT = (12, 8, 9, 16, 10, 13)   # x0, y0, z0, x1, y1, z1: through the roof (y 8..10) above the Gordo at (14, 1, 11)


def main():
    name, root = read(PATH)
    palette = root['palette'][1][1]
    blocks = root['blocks'][1][1]
    key = 'id' if 'id' in palette[0] else 'Name'
    air = next(i for i, p in enumerate(palette) if p[key][1] == 'minecraft:air' and 'Properties' not in p)
    x0, y0, z0, x1, y1, z1 = SHAFT
    changed = 0
    for b in blocks:
        x, y, z = b['pos'][1][1]
        if x0 <= x <= x1 and y0 <= y <= y1 and z0 <= z <= z1 and b['state'][1] != air:
            assert 'nbt' not in b, 'skylight would remove a block entity at %s' % ((x, y, z),)
            b['state'] = (3, air)
            changed += 1
    write(PATH, name, root)
    print('%s: %d cells opened' % (PATH, changed))


if __name__ == '__main__':
    main()
