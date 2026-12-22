"""手繪定稿貼圖的保護清單：使用者手繪、已定稿的圖，任何腳本都不可以覆寫。

清單在同資料夾的 hand_painted.txt（每行：sha256  貼圖路徑，路徑從 textures/ 底下算起）。
  python -I docs/art_spec_v7/hand_painted.py            檢查清單上的圖有沒有被改過（合併貼圖 PR 前跑；有改就回傳 1）
  python -I docs/art_spec_v7/hand_painted.py --update   使用者自己改圖之後，更新清單上的指紋
繪圖腳本寫檔前先呼叫 locked(path)，回傳 True 就跳過。
"""
import hashlib
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / 'src/main/resources/assets/mcslime/textures'
LIST = Path(__file__).resolve().with_name('hand_painted.txt')


def entries():
    rows = (l.split(None, 1) for l in LIST.read_text(encoding='utf-8').splitlines() if l.strip() and not l.startswith('#'))
    return {rel.strip(): sha for sha, rel in rows}


def locked(path):
    p = Path(path).resolve()
    if not p.is_relative_to(TEXTURES) or p.relative_to(TEXTURES).as_posix() not in entries():
        return False
    print('skip (hand-painted):', p.relative_to(TEXTURES).as_posix())
    return True


def digest(rel):
    p = TEXTURES / rel
    return hashlib.sha256(p.read_bytes()).hexdigest() if p.exists() else 'missing'


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    rows = entries()
    changed = [rel for rel, sha in rows.items() if digest(rel) != sha]
    if '--update' in sys.argv:
        head = [l for l in LIST.read_text(encoding='utf-8').splitlines() if l.startswith('#')]
        LIST.write_text('\n'.join(head + [f'{digest(r)}  {r}' for r in sorted(rows)]) + '\n', encoding='utf-8', newline='\n')
        print('updated', len(changed))
        return 0
    for rel in changed:
        print('CHANGED', rel)
    print(f'{len(rows) - len(changed)}/{len(rows)} hand-painted textures unchanged')
    return 1 if changed else 0


if __name__ == '__main__':
    sys.exit(main())
