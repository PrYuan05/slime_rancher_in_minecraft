"""dream_measure.py for the Terrarium's scenes, which all stand in the hub's frame.

Run from the root of the repo: python -I scripts/sr2/terr_measure.py <SceneHierarchyObject> <scene> <cell> <name>
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import dream_measure
import sr2_building as B

for scene in ('zoneLabyrinthTerrarium_Entry', 'zoneLabyrinthTerrarium_FoyerGazebo', 'zoneLabyrinthTerrarium_JungleGlacier', 'zoneLabyrinthHub_Vista'):
    B.SCENE_FRAME[scene] = B.SCENE_FRAME['zoneLabyrinthHub']

if __name__ == '__main__':
    dream_measure.main()
