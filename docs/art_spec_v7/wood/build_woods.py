"""木板、階梯、半磚、柵欄、柵欄門的所有資料檔：照原版橡木那一套改名字，貼圖由 planks.py 畫。
用法：python -I docs/art_spec_v7/wood/build_woods.py <原版 jar>    （重跑不會重複加；木頭清單在下面，Java 的 McSlimeWoods 要一起加）
"""
import json
import re
import runpy
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3] / "src/main/resources"
PLANKS = runpy.run_path(str(Path(__file__).with_name("planks.py")))
KINDS = ("planks", "stairs", "slab", "fence", "fence_gate")
WOODS = {   # 名稱: (原木, 英文, 中文)
    "rf_cypress": (["rf_cypress_log"], "Cypress", "柏樹"),
    "ev_amber": (["ev_amber_log"], "Amber Cypress", "琥珀柏"),
    "ss_mangrove": (["ss_mangrove_wood"], "Strand Mangrove", "星光紅樹林"),
    "redwood": (["redwood_log"], "Powderfall Redwood", "飄雪紅杉"),
    "rf_bonsai": (["rf_bonsai_log"], "Bonsai", "盆景樹"),
    "ev_charwood": (["ev_charwood_log"], "Charred Ashwood", "焦紅灰木"),
    "ev_palm": (["ev_palm_log", "magma_palm_log"], "Palm", "棕櫚"),
    "crimson_spruce": (["crimson_spruce_log"], "Crimson Spruce", "紅葉冰杉"),
    "ss_puffball": (["ss_puffball_log"], "Puffball", "泡芙樹"),
    "aurora_pine": (["aurora_pine_log"], "Aurora Pine", "極光松"),
    "pogofruit": (["pogofruit_log"], "Pogofruit", "波哥果"),
    "mint_mango": (["mint_mango_log"], "Mint Mango", "薄荷芒果"),
    "cuberry": (["cuberry_log"], "Cuberry", "立方莓"),
    "phase_lemon": (["phase_lemon_log"], "Phase Lemon", "相位檸檬"),
    "pomegranite": (["pomegranite_log"], "Pomegranite", "花崗石榴"),
    "prickle_pear": (["prickle_pear_log"], "Prickle Pear", "刺梨"),
    "polaricherry": (["polaricherry_log"], "Polaricherry", "極地櫻桃"),
}
EN = ("Planks", "Stairs", "Slab", "Fence", "Fence Gate")
ZH = ("木板", "階梯", "半磚", "柵欄", "柵欄門")
TAGS = (("planks", 0), ("wooden_stairs", 1), ("wooden_slabs", 2), ("wooden_fences", 3), ("fence_gates", 4))


def write(path, data):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2).replace("\n", "\r\n") + "\r\n", encoding="utf-8", newline="")


def append(path, lines):
    """往檔案最後一個括號前面加，原來的內容一個字都不動。"""
    p = ROOT / path
    s = p.read_bytes().decode("utf-8")
    lines = [x for x in lines if x.split(": ")[0].strip() not in s]
    if lines:
        i = max(s.rindex("}") if path.startswith("assets") else s.rindex("]"), 0)
        pad = "" if path.startswith("assets") else "  "
        s = s[:i].rstrip() + "".join(",\r\n" + x for x in lines) + "\r\n" + pad + s[i:]
        p.write_bytes(s.encode("utf-8"))
    json.loads(s)


def main():
    z = zipfile.ZipFile(sys.argv[1])
    files = [f for f in z.namelist() if re.search(r"^(assets/minecraft/(blockstates|models/block|items)|data/minecraft/(recipe|loot_table/blocks|advancement/recipes/\w+))/oak_(planks|stairs|slab|fence|fence_gate)(_\w+)?\.json$", f)]
    assert len(files) == 38, len(files)
    for name, (logs, en, zh) in WOODS.items():
        for f in files:
            s = z.read(f).decode("utf-8").replace("#minecraft:oak_logs", "@LOGS@").replace("minecraft:block/oak_", f"mcslime:block/{name}_")
            s = s.replace("minecraft:oak_", f"mcslime:{name}_").replace("minecraft:blocks/oak_", f"mcslime:blocks/{name}_").replace("minecraft:recipes/oak_", f"mcslime:recipes/{name}_")
            d = json.loads(s)
            ids = ["mcslime:" + x for x in logs]

            def fill(v):
                if isinstance(v, dict):
                    return {k: fill(x) for k, x in v.items()}
                if isinstance(v, list):
                    return [fill(x) for x in v]
                return (ids if len(ids) > 1 else ids[0]) if v == "@LOGS@" else v
            d = fill(d)
            assert "oak" not in json.dumps(d), (f, d)
            write(f.replace("/minecraft/", "/mcslime/", 1).replace("oak_", name + "_"), d)
        PLANKS["paint"](*PLANKS["WOODS"][name]).save(ROOT / f"assets/mcslime/textures/block/{name}_planks.png")
        for lang, words, who in (("en_us", EN, en + " "), ("zh_tw", ZH, zh)):
            append(f"assets/mcslime/lang/{lang}.json", [f'  "block.mcslime.{name}_{k}": "{who}{w}"' for k, w in zip(KINDS, words)])
    for side in ("block", "item"):
        for tag, k in TAGS:
            path, ids = f"data/minecraft/tags/{side}/{tag}.json", [f"mcslime:{n}_{KINDS[k]}" for n in WOODS]
            if (ROOT / path).exists():
                append(path, [f'    "{i}"' for i in ids])
            else:
                write(path, {"replace": False, "values": ids})


if __name__ == "__main__":
    main()
