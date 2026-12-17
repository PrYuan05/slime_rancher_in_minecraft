# 改前／改後對照圖：上排 SR2 圖示＋模型四視圖，中間改前、下面改後（都疊 SR2 同機位輪廓），最下面 Largo、Gordo 前後。
# 用法：python -I -X utf8 make_beforeafter.py <改前截圖資料夾> <改後截圖資料夾> <輸出資料夾> <物種,...> [改前標籤] [改後標籤]
# 截圖資料夾裡要有 trait_look 拍的 trait_<物種>_<角度>.png；背景板取同資料夾裡別隻的截圖（至少要有 2~3 隻別的物種）。
import sys, os, importlib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFont

BEFORE, AFTER, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
SPS = sys.argv[4].split(',')
LB = sys.argv[5] if len(sys.argv) > 5 else '改前'
LA = sys.argv[6] if len(sys.argv) > 6 else '改後'
NOTES = {}   # 物種 → 這次改了什麼（幾行字），用 MCSLIME_BA_NOTE_<物種> 環境變數給，換行用 |
for sp in SPS:
    v = os.environ.get('MCSLIME_BA_NOTE_' + sp.upper())
    if v:
        NOTES[sp] = v.split('|')
VIEWS = ['front', 'q34', 'side', 'back', 'top']


def tiles_from(folder):
    sys.argv = ['make_review.py', folder, OUT] + [','.join(SPS)]
    if 'make_review' in sys.modules:   # make_review 在載入時就算好背景板，換資料夾要重新載入
        M = importlib.reload(sys.modules['make_review'])
    else:
        import make_review as M
    res = {}
    for sp in SPS:
        parts = M.sr2_parts(sp)
        row, meas = [], []
        for v in VIEWS:
            if M.shot(sp, v) is None:
                row.append(None); continue
            t, m = M.persp_tile(sp, v, parts)
            row.append(t); meas.append(m)
        extra = {v: (M.pil(M.shot(sp, v)) if M.shot(sp, v) is not None else None) for v in ('largo', 'gordo')}
        res[sp] = (row, meas, extra)
    return M, res


Mb, before = tiles_from(BEFORE)
Ma, after = tiles_from(AFTER)
M = Ma
os.makedirs(OUT, exist_ok=True)
for sp in SPS:
    parts = M.sr2_parts(sp)
    Wd, Hd = 2080, 1470
    sheet = Image.new('RGB', (Wd, Hd), (18, 18, 20)); d = ImageDraw.Draw(sheet)
    d.text((16, 10), f'{M.ZH[sp]}　{LB} → {LA}', font=M.f30, fill=(255, 255, 255))
    d.text((16, 52), '上排：SR2 遊戲圖示和原檔模型四視圖（16 格/方塊，粗線 4 格）。中間兩排：我們的實機截圖，疊上 SR2 在同一機位、同一比例的輪廓'
                     '（白＝SR2 身體，彩色＝SR2 特徵；紅＝SR2 有、我們沒有，黃＝我們多出來）。數字：我們的輪廓比 SR2 多出去幾格（負＝少）。',
           font=M.f14, fill=(200, 200, 200))
    y = 84
    d.text((16, y), 'SR2 圖示', font=M.f16, fill=(255, 220, 120))
    pth = os.path.join(M.ICON, 'iconSlime' + sp.capitalize() + '.png')
    if os.path.exists(pth):
        ic = Image.open(pth).convert('RGBA').resize((180, 180))
        bg = Image.new('RGBA', ic.size, (40, 40, 46, 255)); bg.alpha_composite(ic); sheet.paste(bg.convert('RGB'), (16, y + 22))
    ox = 210
    d.text((ox, y), 'SR2 模型（sr2_resource/Assets/Mesh）', font=M.f16, fill=(255, 220, 120))
    for i, v in enumerate(['front', 'side', 'top', 'back']):
        sheet.paste(M.ortho_tile(parts, v), (ox + i * 296, y + 22))
    tx = ox + 4 * 296 + 14
    d.text((tx, y), '這次改了什麼', font=M.f16, fill=(255, 220, 120))
    yy = y + 28
    for line in NOTES.get(sp, []):
        d.text((tx, yy), line, font=M.f14, fill=(230, 230, 230)); yy += 22
    for r, (label, data, col) in enumerate([(LB, before, (255, 170, 120)), (LA, after, (140, 230, 140))]):
        y2 = 420 + r * 350
        row, meas, extra = data[sp]
        d.text((16, y2), f'{label}（實機 trait_look 截圖）＋ SR2 同機位疊圖', font=M.f20, fill=col)
        for i, t in enumerate(row):
            if t is not None:
                sheet.paste(t, (16 + i * 410, y2 + 30))
    y3 = 420 + 2 * 350 + 4
    d.text((16, y3), f'Largo（左：本種×Pink，右：Pink×本種）與 Gordo：{LB}／{LA}', font=M.f16, fill=(140, 220, 255))
    k = 0
    for v in ('largo', 'gordo'):
        for label, data in ((LB, before), (LA, after)):
            im = data[sp][2][v]
            if im is None:
                continue
            x = 16 + k * 516
            sheet.paste(im.resize((500, 281)), (x, y3 + 50))
            d.text((x, y3 + 26), f'{label}・{"Largo" if v == "largo" else "Gordo"}', font=M.f14, fill=(220, 220, 220))
            k += 1
    sheet.save(os.path.join(OUT, f'beforeafter_{sp}.jpg'), quality=90)
    for label, data in ((LB, before), (LA, after)):
        print(sp, label, ' '.join(f"{m['view']}:上{m['top']:+.1f}/左{m['left']:+.1f}/右{m['right']:+.1f}/下{m['bottom']:+.1f}/面積{m['area']:.2f}" for m in data[sp][1]))
