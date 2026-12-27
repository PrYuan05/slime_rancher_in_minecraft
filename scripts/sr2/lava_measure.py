"""dream_measure.py / trim_measure.py / stone_measure.py for the Lava Depths scene, which stands in the hub's frame.

Note: zoneLabValleyEntrance uses zoneLabyrinthHub's frame; zoneLabValleyEntrance_B uses default TB (do NOT register _B).

Usage (from the root of the repo):
  python -I -X utf8 scripts/sr2/lava_measure.py <SceneHierarchyObject> <scene> <cell[,cell]> <name> [pattern of more rocks]
  python -I -X utf8 scripts/sr2/lava_measure.py --trims <SceneHierarchyObject> <scene> <cell> <name>
  python -I -X utf8 scripts/sr2/lava_measure.py --stones <SceneHierarchyObject> <scene> <cell> <name>
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import dream_measure
import sr2_building as B

B.SCENE_FRAME['zoneLabValleyEntrance'] = B.SCENE_FRAME['zoneLabyrinthHub']


def main():
    if len(sys.argv) > 1 and sys.argv[1] == '--trims':
        import trim_measure
        sys.argv = [sys.argv[0]] + sys.argv[2:]
        trim_measure.main()
    elif len(sys.argv) > 1 and sys.argv[1] == '--stones':
        import stone_measure
        sys.argv = [sys.argv[0]] + sys.argv[2:]
        stone_measure.main()
    else:
        dream_measure.main()


if __name__ == '__main__':
    main()
