#!/usr/bin/env python3
"""
非立方體模型的貼圖密度（texel density）與 UV 檢核 —— 找出「材質拉伸」的根源。

原版方塊每一面都是 16 texel / 格（1 個模型單位 = 1 px，16×16 貼圖剛好鋪滿一格）。
模組的自訂模型（elements）只要某一面的 UV 大小和那一面的實際大小不成 1:1，
或貼圖不是 16×16 卻照 16×16 的 UV 寫，就會出現：
  - 拉伸（stretch）   ：像素被放大，比旁邊的方塊粗；
  - 擠壓（squeeze）   ：像素被縮小，同一格出現兩種解析度（mixels）；
  - 不等比（aniso）   ：同一面橫向、縱向放大倍率不同，像素變長方形；
  - 超出 0~16（oob）  ：UV 跑出貼圖，遊戲會取到圖集裡別張貼圖的像素；
  - 未對齊（subpx）   ：UV 邊界落在半格像素上，邊緣出現半個像素或模糊條紋；
  - 旋轉縮放（rescale）：元素旋轉 22.5°/45° 且 rescale=true，貼圖被拉長 1/cos(角度) 倍；
  - 非 2 的次方（pot）：貼圖尺寸不是 16/32/64…，會讓整個方塊圖集的 mipmap 降級。

用法（在專案根目錄或 worktree 根目錄執行）：
  python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py               # 掃全部 mcslime 方塊與物品模型
  python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py incinerator     # 只看名稱含 incinerator 的模型
  python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py path/to/model.json --faces
  選項：--assets <assets 目錄>  --ns mcslime  --target 16（目標 texel/格）  --tol 0.15  --json out.json  --top 30

輸出：每個模型一行摘要（問題面數），最嚴重的面逐一列出，並附「1:1 建議 UV」（vanilla 自動 UV）。
刻意的單色取樣面（UV ≤ 1 texel，例如只取一個顏色的小零件）不算問題。
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

try:
    from PIL import Image
except ImportError:  # 只讀尺寸，沒有 Pillow 時退回讀 PNG 檔頭
    Image = None

SPAN = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}


def auto_uv(f, t, face):
    """原版在 face 沒寫 uv 時的自動 UV（依元素在世界中的位置）。"""
    fx, fy, fz = f
    tx, ty, tz = t
    return {"north": [16 - tx, 16 - ty, 16 - fx, 16 - fy], "south": [fx, 16 - ty, tx, 16 - fy],
            "west": [fz, 16 - ty, tz, 16 - fy], "east": [16 - tz, 16 - ty, 16 - fz, 16 - fy],
            "up": [fx, fz, tx, tz], "down": [fx, 16 - tz, tx, 16 - fz]}[face]


def png_size(path: Path) -> tuple[int, int] | None:
    if not path.is_file():
        return None
    if Image is not None:
        with Image.open(path) as im:
            return im.size
    data = path.read_bytes()[:24]
    return int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")


def find_assets(start: Path) -> Path | None:
    for p in [start, *start.parents]:
        cand = p / "src" / "main" / "resources" / "assets"
        if cand.is_dir():
            return cand
    return None


class Models:
    def __init__(self, assets: Path, ns: str):
        self.assets, self.ns = assets, ns
        self.cache: dict[str, dict | None] = {}

    def path_of(self, ref: str) -> Path | None:
        ns, _, name = ref.partition(":") if ":" in ref else ("minecraft", "", ref)   # 沒寫命名空間 = minecraft
        if ns == "minecraft":
            return None  # 原版父模型不展開（cube、cube_all 等都是標準 16 texel/格）
        return self.assets / ns / "models" / (name + ".json")

    def load(self, ref_or_path) -> dict | None:
        key = str(ref_or_path)
        if key in self.cache:
            return self.cache[key]
        p = ref_or_path if isinstance(ref_or_path, Path) else self.path_of(ref_or_path)
        m = None
        if p is not None and p.is_file():
            try:
                m = json.loads(p.read_text(encoding="utf-8"))
            except json.JSONDecodeError as e:
                m = {"__error__": str(e)}
        self.cache[key] = m
        return m

    def resolved(self, path: Path) -> tuple[dict[str, str], list | None, str | None]:
        """回傳（合併後的 textures 對照表、elements、最上層原版父模型）。"""
        textures: dict[str, str] = {}
        elements = None
        vanilla_parent = None
        m = self.load(path)
        seen = 0
        while m is not None and seen < 16:
            for k, v in (m.get("textures") or {}).items():
                textures.setdefault(k, v)
            if elements is None and "elements" in m:
                elements = m["elements"]
            parent = m.get("parent")
            if not parent:
                break
            if self.path_of(parent) is None:   # 原版父模型
                vanilla_parent = parent
                break
            nxt = self.load(parent)
            if nxt is None:
                vanilla_parent = parent
                break
            m = nxt
            seen += 1
        return textures, elements, vanilla_parent

    def texture_file(self, ref: str, textures: dict[str, str]) -> str | None:
        hops = 0
        while ref.startswith("#") and hops < 10:
            ref = textures.get(ref[1:], "")
            hops += 1
        return ref or None

    def texture_path(self, tex: str) -> Path:
        ns, _, name = tex.partition(":") if ":" in tex else ("minecraft", "", tex)
        return self.assets / ns / "textures" / (name + ".png")

    def texture_size(self, tex: str) -> tuple[int, int] | None:
        """模組貼圖讀檔；原版貼圖（minecraft:）讀原版 jar，找不到 jar 時當作 16×16。"""
        size = png_size(self.texture_path(tex))
        if size is not None:
            return size
        ns, _, name = tex.partition(":") if ":" in tex else ("minecraft", "", tex)
        if ns != "minecraft":
            return None
        jar = vanilla_jar(self.assets)
        if jar is None:
            return 16, 16
        import io
        import zipfile
        entry = f"assets/minecraft/textures/{name}.png"
        with zipfile.ZipFile(jar) as z:
            if entry not in z.namelist():
                return None
            data = z.read(entry)
        if Image is not None:
            with Image.open(io.BytesIO(data)) as im:
                return im.size
        return int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")


_JAR: list = []


def vanilla_jar(assets: Path) -> Path | None:
    """原版 client jar：MC_CLIENT_JAR、本專案 build/moddev、NeoForm 快取、Fabric Loom 快取。"""
    if _JAR:
        return _JAR[0]
    import os
    cands = []
    if os.environ.get("MC_CLIENT_JAR"):
        cands.append(Path(os.environ["MC_CLIENT_JAR"]).expanduser())
    for p in [assets, *assets.parents]:
        moddev = p / "build" / "moddev" / "artifacts"
        if moddev.exists():
            cands += [j for j in sorted(moddev.glob("minecraft-patched-26.3*.jar")) if not j.name.endswith("-sources.jar")]
    home = Path.home() / ".gradle" / "caches"
    cands.append(home / "neoformruntime" / "artifacts" / "minecraft_26.3_client.jar")
    cands += sorted((home / "fabric-loom" / "26.3").glob("minecraft-client*.jar")) if (home / "fabric-loom" / "26.3").exists() else []
    _JAR.append(next((c for c in cands if c.is_file()), None))
    return _JAR[0]


def analyse(models: Models, path: Path, target: float, tol: float) -> dict:
    textures, elements, vparent = models.resolved(path)
    rep = {"model": path.stem, "file": str(path), "faces": 0, "issues": [], "vanilla_parent": vparent}
    if elements is None:
        return rep  # 沒有自訂 elements：用原版方塊形狀，密度天生正確
    for ei, el in enumerate(elements):
        f, t = el.get("from"), el.get("to")
        if not f or not t:
            continue
        rot = el.get("rotation") or {}
        rescale_k = 1.0
        if rot.get("rescale") and rot.get("angle"):
            rescale_k = 1 / math.cos(math.radians(abs(rot["angle"])))
        for face, fc in (el.get("faces") or {}).items():
            if face not in SPAN:
                continue
            a, b = SPAN[face]
            fw, fh = abs(t[a] - f[a]), abs(t[b] - f[b])
            if fw < 1e-6 or fh < 1e-6:
                continue
            rep["faces"] += 1
            tex = models.texture_file(fc.get("texture", ""), textures)
            size = models.texture_size(tex) if tex and not tex.startswith("#") else None
            uv = fc.get("uv") or auto_uv(f, t, face)
            explicit = "uv" in fc
            uw, uh = abs(uv[2] - uv[0]), abs(uv[3] - uv[1])
            if fc.get("rotation", 0) in (90, 270):
                uw, uh = uh, uw
            issue = {"element": ei, "face": face, "texture": tex, "uv": uv, "size": [fw, fh], "kinds": []}
            if size is None:
                issue["kinds"].append("missing_texture")
                rep["issues"].append(issue)
                continue
            tw, th = size
            if tw & (tw - 1) or th & (th - 1):
                issue["kinds"].append("pot")
            # 動畫貼圖（高度是寬度整數倍）一幀是 tw×tw
            frame_h = tw if th > tw and th % tw == 0 else th
            px_u, px_v = uw * tw / 16, uh * frame_h / 16      # 這一面實際用到的貼圖像素
            if px_u * px_v <= 1.01:
                continue                                       # 單色取樣，刻意的
            du = px_u / (fw * rescale_k) * 16                  # texel / 格
            dv = px_v / fh * 16
            issue["density"] = [round(du, 2), round(dv, 2)]
            lo, hi = target * (1 - tol), target * (1 + tol)
            if du < lo or dv < lo:
                issue["kinds"].append("stretch")
            if du > hi or dv > hi:
                issue["kinds"].append("squeeze")
            if abs(du / dv - 1) > tol:
                issue["kinds"].append("aniso")
            if min(uv) < -0.001 or max(uv) > 16.001:
                issue["kinds"].append("oob")
            edges_px = [uv[0] * tw / 16, uv[2] * tw / 16, uv[1] * frame_h / 16, uv[3] * frame_h / 16]
            if any(abs(e - round(e)) > 0.05 for e in edges_px):
                issue["kinds"].append("subpx")
            if rescale_k > 1.001:
                issue["kinds"].append("rescale")
            if issue["kinds"]:
                issue["explicit_uv"] = explicit
                issue["suggest_uv"] = [round(v, 3) for v in auto_uv(f, t, face)] if tw == 16 else None
                rep["issues"].append(issue)
    return rep


LABEL = {"stretch": "拉伸", "squeeze": "擠壓", "aniso": "不等比", "oob": "超出0~16", "subpx": "半像素",
         "rescale": "旋轉縮放", "pot": "非2次方", "missing_texture": "找不到貼圖"}
SEVERITY = {"oob": 5, "missing_texture": 5, "stretch": 4, "squeeze": 3, "aniso": 3, "rescale": 2, "pot": 2, "subpx": 1}


def main() -> int:
    ap = argparse.ArgumentParser(description="非立方體模型的貼圖密度與 UV 檢核")
    ap.add_argument("targets", nargs="*", help="模型 JSON、資料夾，或模型名稱關鍵字（預設全部 block＋item 模型）")
    ap.add_argument("--assets", help="assets 目錄（預設自動往上找 src/main/resources/assets）")
    ap.add_argument("--ns", default="mcslime")
    ap.add_argument("--target", type=float, default=16.0, help="目標 texel/格（原版 16）")
    ap.add_argument("--tol", type=float, default=0.15, help="容許誤差比例")
    ap.add_argument("--top", type=int, default=25, help="列出最嚴重的面數")
    ap.add_argument("--faces", action="store_true", help="列出每個有問題的面")
    ap.add_argument("--json", help="把完整結果寫成 JSON")
    args = ap.parse_args()
    for stream in (sys.stdout, sys.stderr):   # Windows 主控台預設 cp950，中文會變亂碼
        try:
            stream.reconfigure(encoding="utf-8")
        except (AttributeError, ValueError):
            pass

    assets = Path(args.assets) if args.assets else find_assets(Path.cwd().resolve())
    if assets is None or not assets.is_dir():
        print("找不到 src/main/resources/assets，請用 --assets 指定", file=sys.stderr)
        return 2
    models = Models(assets, args.ns)
    model_root = assets / args.ns / "models"
    files: list[Path] = []
    keywords: list[str] = []
    for tgt in args.targets:
        p = Path(tgt)
        if p.is_file():
            files.append(p)
        elif p.is_dir():
            files += sorted(p.rglob("*.json"))
        else:
            keywords.append(tgt.lower())
    if not files:
        for sub in ("block", "item"):
            files += sorted((model_root / sub).rglob("*.json"))
        if keywords:
            files = [f for f in files if any(k in f.stem.lower() for k in keywords)]

    reports = [analyse(models, f.resolve(), args.target, args.tol) for f in files]
    custom = [r for r in reports if r["faces"]]
    bad = [r for r in custom if r["issues"]]
    counts: dict[str, int] = {}
    for r in bad:
        for i in r["issues"]:
            for k in i["kinds"]:
                counts[k] = counts.get(k, 0) + 1

    print(f"模型 {len(reports)} 個，其中自訂形狀 {len(custom)} 個，有問題 {len(bad)} 個（目標 {args.target:g} texel/格，容差 ±{args.tol:.0%}）")
    if counts:
        print("問題面數：" + "、".join(f"{LABEL[k]} {v}" for k, v in sorted(counts.items(), key=lambda kv: -SEVERITY[kv[0]])))
    print()
    bad.sort(key=lambda r: -sum(max(SEVERITY[k] for k in i["kinds"]) for i in r["issues"]))
    for r in bad:
        kinds: dict[str, int] = {}
        for i in r["issues"]:
            for k in i["kinds"]:
                kinds[k] = kinds.get(k, 0) + 1
        ds = [v for i in r["issues"] for v in i.get("density", [])]
        span = f"{min(ds):g}~{max(ds):g} texel/格" if ds else ""
        mixed = "  ⚠ 同模型混合解析度" if ds and max(ds) / max(1e-6, min(ds)) > 1 + args.tol else ""
        print(f"  {r['model']:<36} {len(r['issues']):>3}/{r['faces']:<3} 面  {span:<20}" + " ".join(f"{LABEL[k]}×{v}" for k, v in kinds.items()) + mixed)
        if args.faces:
            for i in r["issues"]:
                d = i.get("density")
                dtxt = f"{d[0]:g}×{d[1]:g} texel/格" if d else ""
                print(f"      e{i['element']:<3} {i['face']:<5} {i['size'][0]:g}×{i['size'][1]:g}  uv={i['uv']}  {dtxt}  "
                      f"{i['texture']}  [{', '.join(LABEL[k] for k in i['kinds'])}]"
                      + (f"  → 1:1 建議 uv {i['suggest_uv']}" if i.get("suggest_uv") and set(i['kinds']) & {'stretch', 'squeeze', 'aniso', 'oob'} else ""))

    worst = sorted((dict(i, model=r["model"]) for r in bad for i in r["issues"]),
                   key=lambda i: (-max(SEVERITY[k] for k in i["kinds"]),
                                  -abs(math.log(max(1e-3, min(i.get('density', [args.target])) / args.target)))))
    if worst and not args.faces:
        print(f"\n最嚴重的 {min(args.top, len(worst))} 個面：")
        for i in worst[: args.top]:
            d = i.get("density")
            dtxt = f"{d[0]:g}×{d[1]:g} texel/格" if d else ""
            print(f"  {i['model']:<30} e{i['element']:<3} {i['face']:<5} {i['size'][0]:g}×{i['size'][1]:g}  {dtxt:<18} "
                  f"{(i['texture'] or '').split(':')[-1]:<28} [{', '.join(LABEL[k] for k in i['kinds'])}]")

    if args.json:
        Path(args.json).write_text(json.dumps(reports, ensure_ascii=False, indent=1), encoding="utf-8")
        print(f"\n完整結果：{args.json}")
    return 1 if any(k in counts for k in ("oob", "missing_texture")) else 0


if __name__ == "__main__":
    sys.exit(main())
