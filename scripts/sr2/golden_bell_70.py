"""The Golden Bell as it lies in the pool under the switch room, before its button is pressed: what RisingRoute.GOLDEN_BELL brings up.

SR2: CorePath/cellTheGoldenBell has MovingBell_DOWN and _UP, and labySwitchSimple_GoldenBell for the button in the tower's floor. The map has the bell
down there (its entry in map.json: "rises"); the 54 cells here are the same, so that the game can move them.

    python -I -X utf8 scripts/sr2/golden_bell_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import dream_kit as kit

UP, RISES = (63, 78, -57), 11          # the middle of its lowest layer, hanging; and how far down it lies: four blocks of water over its top


def main():
    x, y, z = UP[0], UP[1] - RISES, UP[2]
    kit.G.clear()
    for j in range(6):
        for k in range(3):
            for i in range(3):
                kit.G[x + i - 1, y + j, z + k - 1] = f'mcslime:labyrinth_big_bell_part[x={i},y={j},z={k}]'
    kit.G[x, y, z] = 'mcslime:labyrinth_big_bell[active=false,color=gold,facing=south]'
    kit.write('core_road_bell', {'sr2_cell': 'zoneLabyrinthCorePath/cellTheGoldenBell', 'build_note': 'scripts/sr2/golden_bell_70.py',
                                 'note': '金鐘沉在鐘塔水池底的樣子（RisingRoute.GOLDEN_BELL 的 Lift，按下地板的圓按鈕後升 11 格）。地圖另外放一份，不要把這個檔放進地圖。'})


if __name__ == '__main__':
    main()
