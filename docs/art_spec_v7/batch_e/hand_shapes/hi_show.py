"""python -I hi_show.py name out.png : HIRES render, SR2 | ours x2 | 64/32/16"""
import sys
sys.path.insert(0, 'docs/art_spec_v7/batch_e')
import sr2_icons as S
from PIL import Image
name, out = sys.argv[1], sys.argv[2]
big = S.hires(name, S.icons('slimes')[name][0])
src = Image.open(S.icons('slimes')[name][0]).convert('RGBA'); src.thumbnail((512, 512))
sh = Image.new('RGBA', (1200, 530), (52, 54, 64, 255))
sh.alpha_composite(src, (10, 10)); sh.alpha_composite(big.resize((512, 512), Image.NEAREST), (540, 10))
for sz, xy in ((64, (1070, 20)), (32, (1070, 100)), (16, (1110, 108))):
    sh.alpha_composite(big.resize((sz, sz), Image.NEAREST), xy)
sh.save(out)
