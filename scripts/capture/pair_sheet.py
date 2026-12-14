"""Before/after sheet: pairs of (label, before path, after path), one pair per line in a text file.
usage: python -I pair_sheet.py <pairs.txt> <out.jpg>   (pairs.txt lines: label|before.png|after.png)"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

pairs_file, out = Path(sys.argv[1]), Path(sys.argv[2])
pairs = [l.split('|') for l in pairs_file.read_text(encoding='utf-8').splitlines() if l.strip()]
W, H = 427, 240
sheet = Image.new('RGB', (W * 2 + 8, (H + 22) * len(pairs) + 4), (24, 24, 24))
d = ImageDraw.Draw(sheet)
for i, (label, b, a) in enumerate(pairs):
    y = i * (H + 22) + 4
    d.text((6, y), 'BEFORE  ' + label, fill=(255, 230, 120))
    d.text((W + 14, y), 'AFTER  ' + label, fill=(140, 255, 170))
    sheet.paste(Image.open(b).convert('RGB').resize((W, H)), (0, y + 16))
    sheet.paste(Image.open(a).convert('RGB').resize((W, H)), (W + 8, y + 16))
out.parent.mkdir(parents=True, exist_ok=True)
sheet.save(out, quality=88)
print(out)
