# 每隻史萊姆的 SR2 零件清單：(標籤, glb, 顏色, 變換)。
# glb 大多已在「身體座標」（身體 y 0..1、半徑 0.5、臉朝 +z），直接疊上身體即可。
# 翅膀、硬幣、花、旋轉環是零件本地座標，要照 prefab 骨架放（slimeHunter.glb 等的 bone_*）：
#   bone_wing_left/right   = (±0.294, 0.767, -0.295)
#   bone_alt_wing_left/right = (±0.482, 0.536, -0.103) + 旋轉
#   bone_ring = 核心 (0,0.5,0)，繞 x 轉 20°
# 這幾個的位置是「照骨架推測」，在 REVIEW.md 標「推測」。
from sr2render import trs

I = None   # 不用變換
BODY = 'slime_default.glb'

# 顏色（只給審核圖分零件用，不是材質）
C_BODY = (235, 140, 175)
C = dict(ear=(90, 200, 255), tail=(255, 200, 60), whisker=(255, 255, 255), fin=(80, 230, 160), bait=(255, 240, 90),
         wing=(170, 120, 255), ant=(255, 130, 60), spike=(200, 200, 210), shades=(60, 60, 70), ring=(120, 255, 230),
         flower=(255, 120, 200), coin=(255, 215, 0), cloud=(200, 210, 255), face=(250, 240, 120), tusk=(255, 250, 230))

WING_L = (0.294, 0.767, -0.295)
WING_R = (-0.294, 0.767, -0.295)
ALT_L = dict(t=(0.482, 0.536, -0.103), q=(0.288, -0.237, -0.195, 0.907))
ALT_R = dict(t=(-0.482, 0.536, -0.103), q=(0.195, -0.907, -0.288, 0.237))


def body(fn=BODY, col=C_BODY):
    return ('身體', fn, col, I)


SPECIES = {
    'pink': [body()],
    'honey': [body(col=(240, 190, 60))],
    # Puddle、Yolky 的身體在綁骨靜止姿勢下底部在 y=0.34（遊戲裡會貼地），整組往下移 0.34
    'puddle': [('身體', 'slime_puddle_LOD0.glb', (90, 190, 255), trs((0, -0.34, 0)))],
    'tabby': [body(col=(180, 180, 185)), ('耳朵', 'tabby_ears_LOD0.glb', C['ear'], I), ('尾巴', 'tabby_tail_LOD0.glb', C['tail'], I)],
    'rock': [body(col=(110, 140, 210)), ('岩刺', 'rocks_spine_LOD0.glb', C['spike'], I)],
    'phosphor': [body(col=(240, 240, 255)), ('翅膀L', 'LF_phosphor_normal_wing_l.glb', C['wing'], trs(ALT_L['t'], q=ALT_L['q'])),
                 ('翅膀R', 'LF_phosphor_normal_wing_r.glb', C['wing'], trs(ALT_R['t'], q=ALT_R['q']))],
    'cotton': [body('LF_slime_cotton_body_LOD0.glb', (235, 235, 240)), ('耳朵', 'LF_cotton_ears_LOD0.glb', C['ear'], I),
               ('鬍鬚', 'LF_cotton_whiskers_LOD0.glb', C['whisker'], I), ('尾巴', 'LF_cotton_tail_LOD0.glb', C['tail'], I)],
    'angler': [body('LF_slime_angler_body_LOD0.glb', (60, 150, 190)), ('誘餌', 'LF_angler_bait_LOD0.glb', C['bait'], I),
               ('背鰭', 'LF_angler_topfin_LOD0.glb', C['fin'], I), ('胸鰭', 'LF_angler_sidefins_LOD0.glb', C['fin'], I),
               ('尾鰭', 'LF_angler_tail_LOD0.glb', C['tail'], I)],
    'batty': [body('LF_bat_body_LOD0.glb', (120, 80, 140)), ('耳朵', 'LF_bat_ears_LOD0.glb', C['ear'], I),
              ('翅膀L', 'LF_bat_wing_L.glb', C['wing'], trs(ALT_L['t'], q=ALT_L['q'])),
              ('翅膀R', 'LF_bat_wing_R.glb', C['wing'], trs(ALT_R['t'], q=ALT_R['q']))],
    'flutter': [body(col=(250, 230, 120)), ('觸角', 'LF_flutter_antennae_LOD0.glb', C['ant'], I),
                ('翅膀L', 'LF_flutterfly_wing_L.glb', C['wing'], trs(WING_L)),
                ('翅膀R', 'LF_flutterfly_wing_R.glb', C['wing'], trs(WING_R))],
    'ringtail': [body(col=(200, 140, 90)), ('耳朵', 'LF_ringtail_ears_LOD0.glb', C['ear'], I), ('尾巴', 'LF_ringtail_tail_LOD0.glb', C['tail'], I)],
    'boom': [body(col=(60, 60, 70))],
    'rad': [body(col=(120, 255, 90))],
    'crystal': [body(col=(240, 240, 250)), ('晶刺', 'crystals_spine_LOD0.glb', C['spike'], I)],
    'hunter': [body(col=(150, 150, 160)), ('耳朵', 'hunter_ears_LOD0.glb', C['ear'], I), ('尾巴', 'hunter_tail_LOD0.glb', C['tail'], I)],
    # Fire：SR2 沒有 Fire 專屬的身體模型。使用者確認過 Fire 跟 Puddle 一樣是液態水窪（#188），
    # SR2 金像也是 Puddle 的扁帽形＋頭頂一撮火，所以用 Puddle 的身體比。火焰沒有模型，不比。
    'fire': [('身體', 'slime_puddle_LOD0.glb', (255, 120, 40), trs((0, -0.34, 0)))],
    'quantum': [body(col=(130, 220, 230))],
    'dervish': [body(col=(160, 120, 230)), ('旋轉環', 'dervishRing_LOD0.glb', C['ring'], trs((0, 0.5, 0), rx=20))],
    'tangle': [body(col=(110, 200, 110)), ('頭頂花', 'tangleFlower_LOD0.glb', C['flower'], trs((0, 0.94, 0)))],
    'mosaic': [body('mosaic_LOD0.glb', (230, 230, 240))],
    'saber': [body('slime_saber.glb', (230, 170, 60))],
    'yolky': [('身體', 'SR2_yolky_body_LOD0.glb', (250, 250, 240), trs((0, -0.34, 0))), ('蛋黃臉', 'SR2_yolky_face_LOD0.glb', C['face'], trs((0, -0.34, 0)))],
    'twin': [body(col=(200, 120, 220))],
    'sloomber': [body(col=(110, 100, 210)), ('雲朵', 'SR2_sloomber_cloud_LOD0.glb', C['cloud'], I)],
    'shadow': [body(col=(50, 30, 60))],
    'hyper': [body(col=(255, 120, 80)), ('墨鏡', 'SR2_hyper_shades_LOD0.glb', C['shades'], I)],
    'gold': [body('slime_gold.glb', (255, 200, 40))],
    'lucky': [body(col=(240, 240, 245)), ('耳朵(Tabby)', 'tabby_ears_LOD0.glb', C['ear'], I),
              ('金幣', 'luckycat_coin_LOD0.glb', C['coin'], trs((0, 1.0, 0.08), rx=70))],   # 照圖示：立在頭頂、略往前傾
}

# 審核圖「檔案」那行的附註（沒寫的照預設：有變換的寫「位置照骨架推測」）
FILE_NOTE = {'puddle': '（整組下移貼地）', 'yolky': '（整組下移貼地）',
             'fire': '（SR2 沒有 Fire 專屬模型，用 Puddle 的；整組下移貼地）'}

# 有 SR2 金色雕像的（姿勢不同，只當第二參考）
STATUE = {
    'angler': 'slime_statue_gold_angler_LOD0.glb', 'batty': 'slime_statue_gold_batty_LOD0.glb', 'boom': 'slime_statue_gold_boom_LOD0.glb',
    'honey': 'slime_statue_gold_honey_LOD0.glb', 'hunter': 'slime_statue_gold_hunter_LOD0.glb', 'hyper': 'slime_statue_gold_hyper_LOD0.glb',
    'pink': 'slime_statue_gold_pink_LOD0.glb', 'sloomber': 'slime_statue_gold_sloomber_LOD0.glb', 'twin': 'slime_statue_gold_twin_LOD0.glb',
    'yolky': 'slime_statue_gold_yolky_LOD0.glb', 'phosphor': 'statue_gold_phosphor_LOD0.glb', 'ringtail': 'statue_gold_ringtail_LOD0.glb',
    'rock': 'statue_gold_rock_LOD0.glb', 'puddle': 'statueGold_puddle_LOD0.glb', 'cotton': 'statue_slime_gold_cotton_LOD0.glb',
    'crystal': 'statue_slime_gold_crystal_LOD0.glb', 'dervish': 'statue_slime_gold_dervish_LOD0.glb', 'flutter': 'statue_slime_gold_flutter_LOD0.glb',
    'tabby': 'statue_slime_gold_tabby_LOD0.glb', 'tangle': 'statue_slime_gold_tangle_LOD0.glb', 'saber': 'statue_slime_gold_saber.glb',
    'fire': 'statue_gold_fire_LOD00.glb',
}
