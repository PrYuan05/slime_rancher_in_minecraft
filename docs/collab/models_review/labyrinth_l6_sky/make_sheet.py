"""L6 review sheet: SR2 | before | after for the Impossible Sky (spec 8.2), plus before | after for the shots SR2's
reference row has no match for. Run: python -I make_sheet.py <before_dir> <after_dir> (the labyrinth_l1_NN_l6_*.png
captures). Writes sheet_sr2.jpg and sheet_extra.jpg next to this script."""
import glob
import os
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
REF = os.path.join(HERE, "..", "..", "grey_labyrinth", "zones_ref.jpg")
W, H = 640, 360
# SR2 sky row tiles (zones_ref.jpg: 4 tiles of ~427 x 240 at y 288) and the shot that answers each
PAIRS = [(0, "8:14 Shadow 門（日月，30）", "l6_sundial_gate"), (1, "8:17 奶油色廢墟（雕像大道）", "l6_statue_avenue"),
         (2, "10:06 白塔與綠柏", "l6_white_tower"), (3, "10:09 圓形鋪面廣場", "l6_twin_island")]
EXTRA = [("整區俯視（東南）", "l6_overview_se"), ("整區俯視（西南）", "l6_overview_sw"), ("Twin Gordo 與回程台", "l6_twin_gordo"),
         ("Grey Labyrinth Portal 落地平台", "l6_portal_landing"), ("從 Twin 島看廣場", "l6_plaza_from_twin"),
         ("Shadow 門（東，20）", "l6_shadow_door_east"), ("Shadow 門（南，25）", "l6_shadow_door_south"), ("Shadow 門（西，40）", "l6_shadow_door_west"),
         ("Twin 雕像（大道上）", "l6_statue_twin")]

# round 2 (the user's review of #94): every Sky Shadow door straight on, and the avenue statue beside a villager
ROUND2 = [(0, "Shadow 門（日月，30）正面", "l6_door_front_sun"), (0, "Shadow 門（東，20）正面", "l6_door_front_east"),
          (0, "Shadow 門（南，25）正面", "l6_door_front_south"), (0, "Shadow 門（西，40）正面", "l6_door_front_west"),
          (None, "Twin 雕像與村民（人的高度）", "l6_statue_scale")]

# round 3 (LOOK_SPEC 0): the ring wall, against the peer's frames from the 43:25 walkthrough (sr2_labyrinth_walls_ref.jpg:
# 4 x 6 tiles of 800 x 450, numbered #1.. left to right)
WALL_REF = os.path.join(HERE, "sr2_labyrinth_walls_ref.jpg")
ROUND3 = [(6, "內側高牆：奶油石層、銅帶、雙層拱窗、常春藤（SR2 #7）", "l6_wall_inner_north"),
          (13, "橋穿過高牆的圓拱開口（SR2 #14）", "l6_wall_opening_north"),
          (8, "高牆圍出的區域（SR2 #9）", "l6_wall_east"),
          (17, "銅環圓塔（SR2 #18）", "l6_wall_corner_tower"),
          (22, "整圈高牆與淺藍天空（SR2 #23）", "l6_wall_ring"),
          (23, "整區俯視（東南）（SR2 #24）", "l6_overview_se")]

# round 4 (NIGHT_PLAN A): the user circled SR2 #23 and #18; the Sky frames from the 43:25 walkthrough
# (sr2_sky_frames_ref.jpg: frames 92, 95, 98, 101 / 102, 103, 104, 105, tiles of 960 x 540) for the cloud sea's pillars
# and the distant arcades. ("w", k): a tile of sr2_labyrinth_walls_ref.jpg; ("f", k): a tile of the frames strip.
FRAMES_REF = os.path.join(HERE, "sr2_sky_frames_ref.jpg")
ROUND4 = [(("w", 6), "內側高牆：粉奶油石、細淡銅帶、雙層圓拱廊、盲拱、壁柱、簷口（SR2 #7）", "l6_wall_inner_north"),
          (("w", 17), "粗圓塔（SR2 #18）", "l6_wall_corner_tower"),
          (("w", 22), "整圈高牆（SR2 #23）", "l6_wall_ring"),
          (("f", 7), "雲海裡的深色柱子與頂上的拱（SR2 105）", "l6_cloud_sea_pillars"),
          (("f", 6), "遠方的巨型拱廊（南）（SR2 104）", "l6_distant_south"),
          (("w", 23), "遠方的巨型拱廊（北）（SR2 #24）", "l6_distant_north"),
          (("f", 0), "走道兩側矮牆、常春藤、草地、青苔巨石（SR2 92）", "l6_path_walls"),
          (("f", 4), "Shadow 門前庭：圓拱窗、流動的金（SR2 102）", "l6_shadow_forecourt"),
          (("w", 13), "橋穿過高牆的圓拱開口（SR2 #14）", "l6_wall_opening_north"),
          (("w", 23), "整區俯視（東南）（SR2 #24）", "l6_overview_se")]


def font(size):
    for f in ("C:/Windows/Fonts/msjh.ttc", "C:/Windows/Fonts/msyh.ttc", "C:/Windows/Fonts/arial.ttf"):
        if os.path.exists(f):
            return ImageFont.truetype(f, size)
    return ImageFont.load_default()


def shot(d, name):
    hits = sorted(glob.glob(os.path.join(d, "*_" + name + ".png")))
    if not hits:
        im = Image.new("RGB", (W, H), (40, 40, 48))
        ImageDraw.Draw(im).text((20, 20), "（沒有這張）", fill=(200, 200, 200), font=font(28))
        return im
    im = Image.open(hits[-1]).convert("RGB")
    cw = min(im.width, round(im.height * W / H))   # round 9: 1920 x 1009 shots, centre-cropped to the sheet's 16:9
    im = im.crop(((im.width - cw) // 2, 0, (im.width - cw) // 2 + cw, im.height))
    return im.resize((W, H), Image.LANCZOS)


def sheet(rows, cols, out):
    f, small = font(30), font(24)
    top = 50
    img = Image.new("RGB", (len(cols) * (W + 10) + 10, top + len(rows) * (H + 46) + 10), (24, 24, 30))
    d = ImageDraw.Draw(img)
    for i, c in enumerate(cols):
        d.text((10 + i * (W + 10) + 8, 10), c, fill=(255, 230, 160), font=f)
    for r, (label, tiles) in enumerate(rows):
        y = top + r * (H + 46)
        d.text((18, y + 4), label, fill=(235, 235, 235), font=small)
        for i, t in enumerate(tiles):
            img.paste(t, (10 + i * (W + 10), y + 38))
    img.save(out, quality=90)
    print(out, img.size)


def main():
    before, after = sys.argv[1], sys.argv[2]
    ref = Image.open(REF).convert("RGB")
    rows = []
    for k, label, name in PAIRS:
        x0 = round(k * 1708 / 4)
        sr2 = ref.crop((x0 + 2, 290, x0 + 425, 528)).resize((W, H), Image.LANCZOS)
        rows.append((label, [sr2, shot(before, name), shot(after, name)]))
    sheet(rows, ["SR2", "改之前", "改之後"], os.path.join(HERE, "sheet_sr2.jpg"))
    sheet([(label, [shot(before, n), shot(after, n)]) for label, n in EXTRA], ["改之前", "改之後"], os.path.join(HERE, "sheet_extra.jpg"))
    if len(sys.argv) > 3:
        # python -I make_sheet.py <before> <after> <before_round2> <after_round2>
        b2, a2 = sys.argv[3], sys.argv[4]
        rows = []
        for k, label, name in ROUND2:
            if k is None:
                sr2 = Image.new("RGB", (W, H), (40, 40, 48))
                ImageDraw.Draw(sr2).text((20, 20), "（SR2 沒有這個角度）", fill=(200, 200, 200), font=font(28))
            else:
                x0 = round(k * 1708 / 4)
                sr2 = ref.crop((x0 + 2, 290, x0 + 425, 528)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b2, name), shot(a2, name)]))
        sheet(rows, ["SR2", "改之前（#94 第一版）", "改之後"], os.path.join(HERE, "sheet_round2.jpg"))
    if len(sys.argv) > 5:
        # ... <before_round3> <after_round3>
        b3, a3 = sys.argv[5], sys.argv[6]
        wref = Image.open(WALL_REF).convert("RGB")
        rows = []
        for k, label, name in ROUND3:
            x0, y0 = (k % 4) * 800, (k // 4) * 450
            sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b3, name), shot(a3, name)]))
        sheet(rows, ["SR2", "改之前（沒有高牆）", "改之後"], os.path.join(HERE, "sheet_round3.jpg"))
    if len(sys.argv) > 7:
        # ... <before_round4> <after_round4>
        b4, a4 = sys.argv[7], sys.argv[8]
        wref, fref = Image.open(WALL_REF).convert("RGB"), Image.open(FRAMES_REF).convert("RGB")
        rows = []
        for (src, k), label, name in ROUND4:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b4, name), shot(a4, name)]))
        sheet(rows, ["SR2", "改之前（第三輪）", "改之後"], os.path.join(HERE, "sheet_round4.jpg"))
    if len(sys.argv) > 9:
        # ... <before_round5> <after_round5>: the same rows once the walls are built in the sky stone (#98)
        b5, a5 = sys.argv[9], sys.argv[10]
        rows = []
        for (src, k), label, name in ROUND4:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b5, name), shot(a5, name)]))
        sheet(rows, ["SR2", "第四輪（原版代用方塊）", "第五輪（天空石材）"], os.path.join(HERE, "sheet_round5.jpg"))
    if len(sys.argv) > 11:
        # ... <before_round6> <after_round6>: round 5 against round 6, plus a close-up of one window bay
        b6, a6 = sys.argv[11], sys.argv[12]
        rows = []
        for (src, k), label, name in ROUND4 + [(("w", 6), "一個窗間的近景：窗的形狀、窗邊的常春藤（SR2 #7）", "l6_wall_window_bay"), (("w", 6), "基座的盲拱（每個窗間一個）與牆腳半埋在雲裡的小盲拱", "l6_wall_blind_arches")]:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b6, name), shot(a6, name)]))
        sheet(rows, ["SR2", "第五輪", "第六輪"], os.path.join(HERE, "sheet_round6.jpg"))
    if len(sys.argv) > 13:
        # ... <before_round7> <after_round7>: round 6 against round 7, the paths at eye level and close up
        b7, a7 = sys.argv[13], sys.argv[14]
        extra = [(("w", 6), "一個窗間的近景：窗的形狀、窗邊的常春藤（SR2 #7）", "l6_wall_window_bay"),
                 (("w", 6), "基座的盲拱（每個窗間一個）與牆腳半埋在雲裡的小盲拱", "l6_wall_blind_arches"),
                 (("f", 0), "走道（眼睛高度）：灰石矮牆、植栽牆頭、牆腳草叢、常春藤（SR2 92）", "l6_path_eye"),
                 (("f", 0), "走道上的草地（粉、白、藍花）和青苔巨石近景（SR2 92）", "l6_path_patch_boulder")]
        rows = []
        for (src, k), label, name in ROUND4 + extra:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b7, name), shot(a7, name)]))
        sheet(rows, ["SR2", "第六輪", "第七輪"], os.path.join(HERE, "sheet_round7.jpg"))
    if len(sys.argv) > 15:
        # ... <before_round8> <after_round8>: round 7 against round 8 (the paths' boulders and grass patches)
        b8, a8 = sys.argv[15], sys.argv[16]
        rows = []
        for (src, k), label, name in ROUND4 + extra:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b8, name), shot(a8, name)]))
        sheet(rows, ["SR2", "第七輪", "第八輪"], os.path.join(HERE, "sheet_round8.jpg"))
    if len(sys.argv) > 17:
        # ... <before_round9> <after_round9>: round 8 against round 9 - grey-blue paving and teal greenery, the stone
        # shading up to pink-cream, the layered cloud sea, all under #97's light
        b9, a9 = sys.argv[17], sys.argv[18]
        r9 = [(("w", 23), "整區俯視（東南），#97 的光：上方偏粉、雲海有層次（SR2 #24）", "l6_overview_se"),
              (("f", 7), "雲海中距離：白色雲頂、灰藍雲側、藍紫陰影，上面一層薄雲帶（SR2 105）", "l6_cloud_sea_pillars"),
              (("f", 7), "雲海近景：雲丘與上層雲帶（SR2 105）", "l6_cloud_close"),
              (("f", 4), "橋和神殿門側面：石頭由灰藍（橋面）往上漸變成粉奶油", "l6_bridge_gradient"),
              (("f", 0), "走道（眼睛高度）：灰藍偏青的鋪石、青綠苔嵌在邊上和接縫（SR2 92）", "l6_path_eye"),
              (("f", 0), "大廣場的鋪石步道（眼睛高度）", "l6_plaza_eye"),
              (("f", 0), "草地和青苔巨石近景（SR2 92）", "l6_path_patch_boulder")]
        rows = []
        for (src, k), label, name in r9:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b9, name), shot(a9, name)]))
        sheet(rows, ["SR2", "第八輪", "第九輪"], os.path.join(HERE, "sheet_round9.jpg"))
    if len(sys.argv) > 19:
        # ... <before> <after>: round 9 against round 9b - the Sky's moss half again as large, no old stone left in its
        # walls and arches, the upper cloud banks domed
        b, a = sys.argv[19], sys.argv[20]
        r9b = [(("f", 0), "走道（眼睛高度）：矮牆換成漸層磚、青苔變大（SR2 92）", "l6_path_eye"),
               (("f", 0), "大廣場步道：牆換成漸層磚", "l6_plaza_eye"),
               (("f", 0), "草地變長、兩端有零碎苔蘚（SR2 92）", "l6_path_patch_boulder"),
               (("f", 0), "走道兩側矮牆（舊灰磚、原版苔石磚 → 漸層磚）（SR2 92）", "l6_path_walls"),
               (("f", 4), "橋下的拱和神殿門", "l6_bridge_gradient"),
               (("f", 4), "Shadow 門前庭：窗邊壁柱（原版方解石 → 天空壁柱）（SR2 102）", "l6_shadow_forecourt"),
               (("w", 6), "高牆的盲拱和窗（本來就是天空石材，沒變）（SR2 #7）", "l6_wall_blind_arches"),
               (("f", 6), "遠方的巨型拱廊（本來就是天空石材）（SR2 104）", "l6_distant_south"),
               (("f", 7), "上層雲帶改成圓頂（鏡頭拉高）（SR2 105）", "l6_cloud_close"),
               (("f", 7), "雲海中距離（SR2 105）", "l6_cloud_sea_pillars")]
        rows = []
        for (src, k), label, name in r9b:
            if src == "w":
                x0, y0 = (k % 4) * 800, (k // 4) * 450
                sr2 = wref.crop((x0 + 4, y0 + 20, x0 + 796, y0 + 380)).resize((W, H), Image.LANCZOS)
            else:
                x0, y0 = (k % 4) * 960, (k // 4) * 540
                sr2 = fref.crop((x0, y0, x0 + 960, y0 + 540)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b, name), shot(a, name)]))
        sheet(rows, ["SR2", "第九輪", "第九輪 B"], os.path.join(HERE, "sheet_round9b.jpg"))


if __name__ == "__main__":
    main()
