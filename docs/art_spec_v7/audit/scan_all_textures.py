"""全部 mcslime 方塊／物品貼圖的檢核掃描（2026-12-08，使用者：「繼續好好去修現在的所有材質」）。

對 textures/block、textures/item 每張貼圖跑 inspect_vanilla_texture.py（方塊 --kind auto，物品 --kind item），
收集 ⚠️ 項目，再依「玩家最常看到的優先」排序：
  1. 世界生成會放的方塊（結構 NBT 或 worldgen 程式碼裡出現的 id）
  2. 玩家放置的設施與機關方塊（有 blockstate 的其他方塊）
  3. 物品欄與手持（textures/item）
每類裡再依引用數（被多少模型引用）與警告數排序。地表與植被（已移交地形 session）另外列出、不修。

輸出：build/audit/texture_scan.json、docs/art_spec_v7/audit/texture_scan.md
用法：python -I docs/art_spec_v7/audit/scan_all_textures.py [--jobs 8]
"""
from __future__ import annotations

import gzip
import json
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path('.')
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
GEN = ROOT / 'src/generated/resources/assets/mcslime'
SCRIPT = ROOT / '.claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py'
OUT_JSON = ROOT / 'build/audit/texture_scan.json'
OUT_MD = ROOT / 'docs/art_spec_v7/audit/texture_scan.md'

# 已移交地形 session（COORDINATION.md、handover_terrain_textures.md）：只列出、不修
TERRAIN = re.compile(r'(grass|dirt|soil|leaves|_log|redwood|aurora_pine|aurora_flower|star_bloom|ember_spike|'
                     r'glow_shroom|giant_lilypad|frozen_stone|icy_glacier|sandstone|starlight_sand|ember_cypress)')

WARN = re.compile(r'\[(\d+)\][^⚠\n]*⚠️\s*(.*)')


def run(path: Path, kind: str):
    env = dict(os.environ, PYTHONIOENCODING='utf-8')
    out = subprocess.run([sys.executable, '-I', str(SCRIPT), str(path), '--kind', kind,
                          '--output', str(ROOT / 'build/audit/previews' / f'{path.parent.name}_{path.stem}.png')],
                         capture_output=True, text=True, encoding='utf-8', errors='replace', env=env)
    warns = []
    for line in out.stdout.splitlines():
        m = WARN.search(line)
        if m:
            warns.append((int(m.group(1)), m.group(2).strip()[:90]))
    return warns


def worldgen_ids():
    """結構 NBT（gzip）與 worldgen／structure 程式碼裡出現的 mcslime 方塊 id。"""
    ids = set()
    for f in (ROOT / 'src/main/resources/data').rglob('*.nbt'):
        try:
            raw = gzip.decompress(f.read_bytes())
        except OSError:
            raw = f.read_bytes()
        ids.update(m.decode() for m in re.findall(rb'mcslime:([a-z0-9_]+)', raw))
    for f in (ROOT / 'src/main/java/com/pryuan/mcslime/world').rglob('*.java'):
        txt = f.read_text(encoding='utf-8', errors='replace')
        ids.update(m.lower() for m in re.findall(r'McSlimeBlocks\.([A-Z0-9_]+)', txt))
    for f in (ROOT / 'src/main/resources/data/mcslime/worldgen').rglob('*.json') if (ROOT / 'src/main/resources/data/mcslime/worldgen').exists() else []:
        ids.update(re.findall(r'mcslime:([a-z0-9_]+)', f.read_text(encoding='utf-8')))
    return ids


def texture_refs():
    """貼圖名稱 → 引用它的模型（block/item 模型，含 generated）。"""
    refs = {}
    for base in (ASSETS, GEN):
        for f in (base / 'models').rglob('*.json'):
            txt = f.read_text(encoding='utf-8', errors='replace')
            for kind, name in re.findall(r'mcslime:(block|item)/([a-z0-9_/]+)', txt):
                refs.setdefault(f'{kind}/{name}', set()).add(f.stem)
    return refs


def main():
    jobs = int(sys.argv[sys.argv.index('--jobs') + 1]) if '--jobs' in sys.argv else 8
    (ROOT / 'build/audit/previews').mkdir(parents=True, exist_ok=True)
    targets = [(p, 'auto') for p in sorted((ASSETS / 'textures/block').glob('*.png'))]
    targets += [(p, 'item') for p in sorted((ASSETS / 'textures/item').glob('*.png'))]
    with ThreadPoolExecutor(jobs) as ex:
        results = list(ex.map(lambda t: run(*t), targets))
    wg = worldgen_ids()
    refs = texture_refs()
    rows = []
    for (p, kind), warns in zip(targets, results):
        cat = p.parent.name
        name = p.stem
        key = f'{cat}/{name}'
        users = sorted(refs.get(key, ()))
        base_names = {re.sub(r'_(top|side|bottom|front|on|off|glow|overlay|inner|outer|end)$', '', name), name}
        if cat == 'block' and TERRAIN.search(name):
            tier = 'terrain'
        elif cat == 'block' and (base_names & wg or any(u in wg for u in users)):
            tier = '1_world'
        elif cat == 'block':
            tier = '2_placed'
        else:
            tier = '3_item'
        rows.append({'texture': key, 'tier': tier, 'warns': warns, 'refs': len(users), 'users': users[:6],
                     'unused': not users})
    rows.sort(key=lambda r: (r['tier'], -r['refs'], -len(r['warns']), r['texture']))
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding='utf-8')
    write_md(rows)
    print(f'掃描 {len(rows)} 張；有警告 {sum(1 for r in rows if r["warns"])} 張')


TIER_NAME = {'1_world': '① 世界生成會放的方塊', '2_placed': '② 玩家放置的設施與機關', '3_item': '③ 物品欄與手持',
             'terrain': '地表與植被（已移交地形 session，只列出）'}


def write_md(rows):
    from collections import Counter
    lines = ['# 全部貼圖檢核掃描（2026-12-08）', '',
             '由 [`scan_all_textures.py`](scan_all_textures.py) 產生（`inspect_vanilla_texture.py`，方塊 `--kind auto`、物品 `--kind item`）。',
             '排序：玩家最常看到的優先 → 同類裡被越多模型引用、警告越多的越前面。「沒用到」＝沒有任何模型引用（可能是舊貼圖）。', '']
    c = Counter(n for r in rows for n, _ in r['warns'])
    lines.append('警告編號出現次數：' + '、'.join(f'[{k}]×{v}' for k, v in sorted(c.items())))
    lines.append('')
    for tier in ('1_world', '2_placed', '3_item', 'terrain'):
        sub = [r for r in rows if r['tier'] == tier]
        bad = [r for r in sub if r['warns']]
        lines += [f'## {TIER_NAME[tier]}：{len(bad)} / {len(sub)} 張有 ⚠', '',
                  '| # | 貼圖 | 引用 | ⚠ 項目 |', '|---|---|---|---|']
        for i, r in enumerate(bad, 1):
            w = '、'.join(f'[{n}]' for n, _ in r['warns'])
            ref = '沒用到' if r['unused'] else str(r['refs'])
            lines.append(f'| {i} | `{r["texture"]}` | {ref} | {w} |')
        lines.append('')
    OUT_MD.parent.mkdir(parents=True, exist_ok=True)
    OUT_MD.write_text('\n'.join(lines) + '\n', encoding='utf-8')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
