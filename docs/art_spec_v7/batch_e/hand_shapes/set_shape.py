"""python -I set_shape.py name rows.txt : replace HIRES[name] shape rows in sr2_icons.py"""
import sys
from pathlib import Path
name, f = sys.argv[1], sys.argv[2]
rows = Path(f).read_text().split()
assert len(rows) == 32 and all(len(r) == 32 for r in rows)
p = Path('docs/art_spec_v7/batch_e/sr2_icons.py')
s = p.read_text(encoding='utf-8')
k = s.index(f"    '{name}': dict(", s.index('HIRES = {'))
i0 = s.index("shape=[\n", k) + len("shape=[\n")
i1 = s.index("],", i0)
s = s[:i0] + ',\n'.join(f"                             '{r}'" for r in rows) + s[i1:]
p.write_text(s, encoding='utf-8')
