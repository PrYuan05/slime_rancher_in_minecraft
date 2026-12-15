# 史萊姆外觀分析（2026-12-15）：每種的 SR2 參考來源、問題與優先順序。
# 優先：A = 花紋在 3D 上斷掉、或和 SR2 差最多；B = 貼圖本身的格線／方塊亮點／盒中盒；C = 小修。
R = 'docs/art_spec_v7/references/'
UI = 'C:/Users/hoeyl/Documents/Minecraft Modding/slime_rancher_in_minecraft/sr2_resource/_UI_Export/01_Icons_Slimes_Gordos/Textures/IconSlimes/'
YT = 'C:/Users/hoeyl/AppData/Local/Temp/claude/s/251630004145/scratchpad/slimes/yt/'

# 遊戲內畫面：(檔案, 裁切比例 x0,y0,x1,y1, 來源說明)。沒有可靠畫面的種族不列，表上標「無」。
INGAME = {
    'pink': (YT + 'pink__1Jnq4IszRnk__34.jpg', (0.40, 0.05, 0.80, 0.65), 'YouTube 1Jnq4IszRnk'),
    'angler': (R + 'ingame/HappyAnglerSlime.png', (0, 0, 1, 1), 'wiki 實機圖'),
    'tabby': (R + 'steam/sr2_steam_06.jpg', (1100 / 1280, 370 / 720, 1275 / 1280, 520 / 720), 'Steam 06'),
    'cotton': (R + 'steam/sr2_steam_06.jpg', (950 / 1280, 330 / 720, 1165 / 1280, 545 / 720), 'Steam 06'),
    'dervish': (R + 'steam/sr2_steam_09.jpg', (0.05, 0.10, 0.40, 0.60), 'Steam 09'),
    'batty': (R + 'steam/sr2_steam_03.jpg', (0.60, 0.15, 1.0, 0.75), 'Steam 03（Batty Largo）'),
    'hunter': (R + 'youtube/hunter_vQ1R8jD2z94.jpg', (0.30, 0.0, 1.0, 1.0), '縮圖 vQ1R8jD2z94（Gordo）'),
    'ringtail': (R + 'youtube/ringtail_rHj-enyAU1k.jpg', (0.30, 0.0, 0.75, 0.65), 'YouTube rHj-enyAU1k'),
    'saber': (R + 'youtube/saber_yevHIZWwBL0.jpg', (0.10, 0.05, 0.62, 0.62), '官方預告 yevHIZWwBL0'),
    'sloomber': (R + 'youtube/sloomber_T7GHqmXT9Vg.jpg', (0.20, 0.35, 0.70, 0.90), 'YouTube T7GHqmXT9Vg'),
    'twin': (R + 'youtube/twin_sNGHsa9tA98.jpg', (0.30, 0.05, 0.95, 0.95), '縮圖 sNGHsa9tA98'),
    'yolky': (R + 'youtube/yolky_KTF6gDR0SiQ.jpg', (0.40, 0.05, 1.0, 0.75), '縮圖 KTF6gDR0SiQ'),
    'tangle': (R + 'youtube/tangle_G_D0GkBS2yw.jpg', (0.15, 0.25, 0.95, 1.0), '縮圖 G_D0GkBS2yw'),
}


def icon(sp):
    import os
    for p in (R + f'icons/{sp}_slime_sr2.png', UI + f'iconSlime{sp.capitalize()}.png', R + f'icons/{sp}_slime_sr1.png'):
        if os.path.exists(p):
            return p
    return None


# (優先, 中文名, 問題清單)
FINDINGS = {
    'hunter': ('A', '獵人', ['臉上的深色眼罩帶只畫在正面和半個側面，轉到側面就斷，背面沒有（SR2 是一圈繞全身）',
                            '每個面邊緣一圈 1 px 外框，圓角上看得到格線']),
    'ringtail': ('A', '環尾', ['深色帶和淺色口鼻只在正面，側面斷掉、背面沒有',
                              'SR2 臉周圍淺色面罩＋肚子淺色，要照立體位置畫']),
    'twin': ('A', '雙子', ['紅藍分界是每個面各畫一條鋸齒斜線，轉個角度就錯開',
                          'SR2 是一個身體同時紅藍兩色（新月形分界繞身體），模組實機只看到藍色交替淡入']),
    'tabby': ('A', '虎斑', ['條紋只是頂面、背面幾條 1 px 細線，從正面完全看不到',
                           'SR2 條紋從背上一路往兩側垂下（原檔 body_stripes_hunterTabby 可參考）']),
    'boom': ('A', '爆炸', ['裂紋每個面各自亂畫，跨面接不起來，49 色、像素雜',
                          'SR2 是連續的發光裂紋網，要在 3D 上畫一張連貫的網']),
    'dervish': ('A', '旋風', ['身體純色，少了 SR2 圖示底部的波浪橫紋（原檔 body_stripes_dervisHunter 有）',
                             '橫紋要繞身體一圈才對']),
    'phosphor': ('A', '磷光', ['少了 SR2 正面肚子那個大的發光圓斑（白天實機看不到）',
                              '殼內核心是一個方盒，看得到盒子邊']),
    'mosaic': ('A', '馬賽克', ['彩色條只貼在稜邊上，看起來像貼紙框',
                              'SR1 是玻璃殼裡面一片片會變色的磁磚，要在 3D 上分塊']),
    'pink': ('B', '粉紅', ['頂面和每面畫了方形亮點，實機看起來一塊一塊（亮光其實已有程式反光層）',
                         '每面外框格線']),
    'puddle': ('B', '水窪', ['和粉紅一樣的方形亮點與格線']),
    'honey': ('B', '蜂蜜', ['方形亮點、格線；殼裡的核心是方盒']),
    'gold': ('B', '黃金', ['方形亮點、格線；核心方盒']),
    'crystal': ('B', '水晶', ['殼太透、核心深色方盒明顯（盒中盒）',
                            '明度跨度只有 0.16，太平；SR2 身體是不透明的藍紫果凍']),
    'quantum': ('B', '量子', ['頂面和側面有幾條不連續的亮線，像破圖',
                            '核心方盒明顯']),
    'angler': ('B', '鮟鱇', ['下巴淺色帶只在正面和側面一半，背面斷掉',
                           'SR2 肚子到下巴是一片連續的青色漸層']),
    'saber': ('B', '劍齒', ['191 色、孤兒像素 44%，是噴槍雜訊（原版同級約 17 色）',
                          '口鼻淺色區要照立體位置畫（原檔 body_stripes_saberHunter 有圓形口鼻）']),
    'cotton': ('B', '棉花', ['243 色的平滑漸層雜訊', 'SR2 有淺色口鼻，模組沒有']),
    'lucky': ('B', '幸運', ['頂面、背面幾條淺色線，看起來像破圖']),
    'batty': ('C', '蝙蝠', ['純色可以，只有每面外框格線']),
    'flutter': ('C', '蝴蝶', ['純色可以，只有外框格線']),
    'rock': ('C', '岩石', ['純色可以，只有外框格線']),
    'tangle': ('C', '藤蔓', ['純色可以，只有外框格線']),
    'fire': ('C', '火焰', ['核心方盒在火焰後面看得到盒子邊']),
    'hyper': ('C', '亢奮', ['核心方盒明顯']),
    'rad': ('C', '輻射', ['核心方盒；明度跨度 0.18 偏平']),
    'shadow': ('C', '暗影', ['核心近黑方盒，背面看是一個黑框']),
    'sloomber': ('C', '瞌睡', ['大致可以，外框格線']),
    'yolky': ('C', '蛋黃', ['大致可以，外框格線']),
}

COMMON = [
    '每張貼圖都是把 6 個面各自畫成平面小圖：花紋到稜邊就斷，背面常常空白。',
    '每個面外圈 1 px 的「外框」顏色不同，包到圓角上變成一條條格線。',
    '頂面畫的方形亮點，在圓滾的身體上變成方塊（亮光其實已經有程式算的反光層）。',
    '半透明殼裡的核心是一個圓角方盒，透過殼看得到盒子的邊（盒中盒）。',
    'Largo 的身體只用主種族的貼圖，副種族的花紋（獵人眼罩、虎斑條紋、爆炸裂紋）不會出現。',
    '沒有用到的檔案：pink／honey／puddle／tarr 的 _halo.png、twin_slime.png。',
]
