"""野外樹苗的貼圖、模型、名稱、標籤、掉落，和樹葉的掉落（剪刀拿葉塊，空手和自然消失 5% 掉樹苗）。
用法：python -I docs/art_spec_v7/wood/build_saplings.py    （重跑不會重複加）
圖案：1~4 是葉子由暗到亮，a~c 是樹幹由暗到亮；顏色取自那種樹自己的樹葉和原木貼圖。
"""
import json
import runpy
from pathlib import Path

from PIL import Image

W = runpy.run_path(str(Path(__file__).with_name("build_woods.py")))
write, append, ROOT = W["write"], W["append"], W["ROOT"]
FORM = {
    "pads": ["................", "................", ".....3443.......", "....334432......", "....223321......", ".....1b11..344..", "......b...23443.", "..34..bb..12321.",
             ".34433.bb.b11...", ".23322..bbb.....", "..111a..bb......", ".....aabb.......", ".......ab.......", ".......ab.......", ".......abc......", "......aabc......"],
    "charred": ["................", "....3..34.......", "...343344.43....", "..23433343443...", "..12332233432...", "...1221b22321...", ".34.1b1b.b11.43.", ".2331.bb.b.13432",
                "..12b..bbb.b221.", "....bb.ab.bb1...", ".....bbab.b.....", "......aabb......", ".......ab.......", ".......ab.......", ".......abc......", "......aab.b....."],
    "umbrella": ["................", "................", "......3444......", "....33444443....", "...2334434433...", "..223333333322..", "..112232232211..", "...11.b12b.11...",
                 "......bb.b......", ".......bbb......", ".......ab.......", ".......ab.......", ".......ab.......", ".......abb......", "......aabb......", ".....a.ab.b....."],
    "cone": [".......4........", ".......34.......", "......234.......", "......2344......", ".....12334......", "....11b2344.....", "......233.......", ".....22334......",
             "....1223344.....", "...112b23334....", ".....1233.......", "....12233443....", "...1122323344...", "..11.1b1b2.33...", ".......ab.......", ".......ab......."],
    "column": ["................", "........4.......", ".......34.......", "......2344......", "......2334......", "......1234......", ".....223343.....", ".....122334.....",
               ".....112343.....", ".....122334.....", ".....112233.....", "......1123......", ".......b1.......", ".......ab.......", ".......ab.......", ".......abc......"],
    "palm": ["................", "....33...344....", "..334433344443..", ".33221433412334.", ".21..23b432..23.", ".1..23.b.332..2.", "...22..bb.232...", "...21..ab..12...",
             "...1...ab...1...", ".......bb.......", ".......ab.......", "......ab........", "......bb........", "......ab........", "......abb.......", ".....aabb......."],
    "spire": [".......4........", ".......4........", "......34........", "......234.......", ".....2344.......", "......233.......", ".....22344......", "....1223343.....",
              ".....12b3.......", "....122334......", "...11223344.....", "....112b233.....", "......1b11......", ".......ab.......", ".......ab.......", "......aabc......"],
    "aurora": [".......4........", "......344.......", ".......3........", ".....23344......", "....2223344.....", ".......b........", "....2233444.....", "...222233344....",
               "..11...b...33...", ".......b........", "...2233334443...", "..122223333444..", ".11....ab....33.", ".......ab.......", ".......ab.......", "......aabc......"],
    "stilts": ["................", ".....344........", "...33444433.....", "..2334434344....", ".223332333433...", ".112211b221322..", "...1...b..1.....", ".......bb.......",
               ".......ab.......", ".......ab.......", "......aabb......", ".....ba.abb.....", "....bb..a.bb....", "....b..ab..b....", "...bb..a...bb...", "...a...b....a..."],
}
SAPLINGS = {   # 名稱: (圖案, 樹葉貼圖, 原木貼圖, 英文, 中文)
    "rf_bonsai": ("pads", "rf_bonsai_leaves", "rf_bonsai_log", "Bonsai", "盆景樹"),
    "rf_cypress": ("column", "rf_cypress_leaves", "rf_cypress_log", "Cypress", "柏樹"),
    "ev_amber": ("column", "ember_cypress_leaves", "ev_amber_log", "Amber Cypress", "琥珀柏"),
    "ev_charwood": ("charred", "ember_red_shrub", "ev_charwood_log", "Charred Ashwood", "焦紅灰木"),
    "ev_palm": ("palm", "ev_palm_leaves", "ev_palm_log", "Ember Palm", "熔岩谷棕櫚"),
    "magma_palm": ("palm", "magma_palm_leaves", "magma_palm_log", "Magma Palm", "岩漿棕櫚"),
    "ss_umbrella": ("umbrella", "starlight_pink_leaves", "ss_puffball_log", "Puffball Tree", "泡芙樹"),
    "ss_mangrove": ("stilts", "starlight_blue_leaves", "ss_mangrove_wood", "Strand Mangrove", "星光紅樹林"),
    "crimson_spruce": ("cone", "crimson_spruce_leaves", "crimson_spruce_log", "Crimson Spruce", "紅葉冰杉"),
    "redwood": ("spire", "pb_spire_leaves", "redwood_log", "Powderfall Redwood", "飄雪紅杉"),
    "aurora_pine": ("aurora", "aurora_pine_leaves", "aurora_pine_log", "Aurora Pine", "極光松"),
}
LEAVES = {   # 樹葉: 掉哪種樹苗（星光的葉子是傘樹和紅樹林共用的，兩種各半）
    "rf_bonsai_leaves": ["rf_bonsai"], "rf_cypress_leaves": ["rf_cypress"], "ember_cypress_leaves": ["ev_amber"], "ember_red_shrub": ["ev_charwood"],
    "ev_palm_leaves": ["ev_palm"], "magma_palm_leaves": ["magma_palm"], "crimson_spruce_leaves": ["crimson_spruce"], "pb_spire_leaves": ["redwood"],
    "pb_frost_shrub": ["redwood"], "aurora_pine_leaves": ["aurora_pine"], "starlight_pink_leaves": ["ss_umbrella", "ss_mangrove"],
    "starlight_blue_leaves": ["ss_umbrella", "ss_mangrove"], "starlight_violet_leaves": ["ss_umbrella", "ss_mangrove"],
}


def tones(name, at):
    """貼圖裡由暗到亮排，取幾個位置的顏色。"""
    im = Image.open(ROOT / f"assets/mcslime/textures/block/{name}.png").convert("RGBA")
    px = sorted((p[:3] for p in im.crop((0, 0, min(64, im.width), min(64, im.width))).get_flattened_data() if p[3] > 200), key=lambda c: c[0] * 3 + c[1] * 6 + c[2])
    return [px[int((len(px) - 1) * t)] for t in at]


def main():
    for name, (form, leaf, log, en, zh) in SAPLINGS.items():
        rows = FORM[form]
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), (form, [len(r) for r in rows])
        c = dict(zip("1234", tones(leaf, (.1, .38, .68, .94)))) | dict(zip("abc", tones(log, (.2, .6, .92))))
        im = Image.new("RGBA", (16, 16))
        im.putdata([(*c[v], 255) if v != "." else (0, 0, 0, 0) for r in rows for v in r])
        im.save(ROOT / f"assets/mcslime/textures/block/{name}_sapling.png")
        s, i = f"{name}_sapling", f"mcslime:{name}_sapling"
        write(f"assets/mcslime/blockstates/{s}.json", {"variants": {"": {"model": f"mcslime:block/{s}"}}})
        write(f"assets/mcslime/models/block/{s}.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"mcslime:block/{s}"}})
        write(f"assets/mcslime/models/item/{s}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"mcslime:block/{s}"}})
        write(f"assets/mcslime/items/{s}.json", {"model": {"type": "minecraft:model", "model": f"mcslime:item/{s}"}})
        write(f"data/mcslime/loot_table/blocks/{s}.json", {"type": "minecraft:block", "pools": [{"condition": {"type": "minecraft:survives_explosion"},
              "entries": [{"type": "minecraft:item", "name": i}], "rolls": 1}], "random_sequence": f"mcslime:blocks/{s}"})
        append("assets/mcslime/lang/en_us.json", [f'  "block.mcslime.{s}": "{en} Sapling"'])
        append("assets/mcslime/lang/zh_tw.json", [f'  "block.mcslime.{s}": "{zh}樹苗"'])
    ids = [f"mcslime:{n}_sapling" for n in SAPLINGS]
    append("data/minecraft/tags/block/saplings.json", [f'    "{i}"' for i in ids])
    write("data/minecraft/tags/item/saplings.json", {"replace": False, "values": ids})
    shear = {"type": "minecraft:any_of", "terms": ["minecraft:tool/can_shear", "minecraft:tool/can_silk_touch"]}
    for leaf, give in LEAVES.items():
        write(f"data/mcslime/loot_table/blocks/{leaf}.json", {"type": "minecraft:block", "pools": [
            {"condition": shear, "entries": [{"type": "minecraft:item", "name": f"mcslime:{leaf}"}], "rolls": 1},
            {"condition": {"type": "minecraft:all_of", "terms": [{"type": "minecraft:inverted", "term": shear}, {"type": "minecraft:survives_explosion"},
                                                               {"type": "minecraft:random_chance", "chance": 0.05}]},
             "entries": [{"type": "minecraft:item", "name": f"mcslime:{g}_sapling"} for g in give], "rolls": 1}],
            "random_sequence": f"mcslime:blocks/{leaf}"})


if __name__ == "__main__":
    main()
