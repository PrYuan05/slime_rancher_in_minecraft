"""Generates the Slimepedia lang keys (en_us + zh_tw) and merges them into the mod's lang files.

Key layout (read by SlimepediaEntryCatalog / SlimepediaScreen):
  pedia.mcslime.tab.<tab>                 tab label
  pedia.mcslime.ui.<x>                    UI strings / fact labels
  pedia.mcslime.diet.<diet>               diet names
  pedia.mcslime.e.<id>.name               (optional) display name, else the item / entity name
  pedia.mcslime.e.<id>.intro              one-line intro under the name
  pedia.mcslime.e.<id>.<n>.t / .<n>       section n title / body (n = 1, 2, ... until missing)
Templated keys with %s (plorts, foods, toys) live under pedia.mcslime.tpl.*.
Re-run after editing; existing pedia.* keys are replaced, everything else is kept.
"""
import json
import re
from pathlib import Path

LANG = Path(__file__).resolve().parents[3] / "src/main/resources/assets/mcslime/lang"

EN, ZH = {}, {}


def esc(t):
    """A bare % breaks Minecraft's %s formatting: write it as %%."""
    return re.sub(r"%(?![s%])", "%%", t)


def put(key, en, zh):
    EN["pedia.mcslime." + key] = esc(en)
    ZH["pedia.mcslime." + key] = esc(zh)


# Section titles (en, zh)
HAB = ("Habitat", "棲息地")
DIET = ("Diet", "飲食")
TRAIT = ("Traits", "特性")
TIP = ("Rancher's Tip", "牧場主小提示")
HOW = ("How It Works", "運作方式")
UPG = ("Upgrades", "升級")
CRAFT = ("Crafting", "合成")
WHERE = ("Where to Find", "取得方式")
USE = ("Uses", "用途")
NOTE = ("Good to Know", "小知識")


def entry(eid, intro, sections, name=None):
    """intro = (en, zh); sections = [((t_en, t_zh), en, zh), ...]; name = (en, zh) or None."""
    if name:
        put(f"e.{eid}.name", *name)
    put(f"e.{eid}.intro", *intro)
    for i, (t, en, zh) in enumerate(sections, 1):
        put(f"e.{eid}.{i}.t", t[0], t[1])
        put(f"e.{eid}.{i}", en, zh)


# ---------------------------------------------------------------- UI
for k, en, zh in [
    ("tab.slimes", "Slimes", "史萊姆"), ("tab.plorts", "Plorts", "結晶"), ("tab.food", "Food", "食物"),
    ("tab.toys", "Toys", "玩具"), ("tab.chickens", "Chickens", "雞隻"), ("tab.ranch", "Ranch", "牧場"),
    ("tab.tech", "Vacpack", "真空槍"), ("tab.world", "World", "世界"), ("tab.guides", "Guides", "指南"),
    ("ui.title", "SLIMEPEDIA", "史萊姆圖鑑"),
    ("ui.entries", "%s entries", "共 %s 項"),
    ("ui.page", "Page %s / %s", "第 %s / %s 頁"),
    ("ui.close", "ESC", "ESC"),
    ("ui.hint", "Wheel: scroll  ·  ←/→: page  ·  Tab: next tab", "滾輪：捲動 · ←/→：翻頁 · Tab：下一分頁"),
    ("ui.hover_click", "Click to open", "點擊查看"),
    ("ui.facts", "Quick Facts", "快速資料"),
    ("ui.empty", "Pick an entry on the left.", "從左側選擇一個項目。"),
    ("fact.diet", "Diet", "食性"), ("fact.fav_food", "Favorite", "最愛食物"), ("fact.fav_toy", "Toy", "最愛玩具"),
    ("fact.plort", "Plort", "結晶"), ("fact.price", "Base Price", "基準價"), ("fact.buyer", "Buyer", "收購者"),
    ("fact.largo", "Largo", "可混種"), ("fact.made_by", "Made by", "產出者"), ("fact.type", "Type", "種類"),
    ("fact.loved_by", "Loved by", "最愛它的"), ("fact.eaten_by", "Eaten by", "會吃的"),
    ("fact.toy_of", "Favorite of", "最愛它的"), ("fact.hunted_by", "Hunted by", "會獵捕的"),
    ("fact.family", "Family", "家族"), ("fact.category", "Category", "類別"),
    ("fact.yes", "Yes", "可以"), ("fact.no", "No", "不行"), ("fact.none", "None", "無"),
    ("fact.anyone", "Every eater of this kind", "所有同食性史萊姆"),
    ("fact.emeralds", "%s emeralds", "%s 綠寶石"),
    ("fact.rare", "Rare", "稀有"),
    ("fact.hen", "Hen", "母雞"), ("fact.rooster", "Rooster", "公雞"), ("fact.chick", "Chick", "小雞"),
    ("fact.veggie", "Veggie", "蔬菜"), ("fact.fruit", "Fruit", "水果"), ("fact.nectar", "Nectar", "花蜜"),
    ("fact.ash", "Ash", "灰燼"), ("fact.meat", "Meat", "肉"),
    ("fact.facility", "Facility", "設施"), ("fact.upgrade", "Upgrade", "升級"), ("fact.gadget", "Gadget", "工具"),
    ("fact.phenomenon", "Phenomenon", "現象"), ("fact.guide", "Guide", "教學"),
    ("hud.fullness", "Fullness", "飽足"), ("hud.hungry", "Hungry", "飢餓"), ("hud.full", "Full", "吃飽了"),
    ("hud.agitated", "Agitated", "焦躁"), ("hud.calm", "Calm", "平靜"), ("hud.day", "Day %s", "第 %s 天"),
    ("hud.largo", "Largo", "混種"),
    ("hud.fed", "Fed %s / %s", "已餵 %s / %s"), ("hud.tarr", "Spray it with water!", "快用水噴它！"),
    ("hud.petrified", "Petrified (wait for shade)", "石化中（等陰影或夜晚）"),
    ("hud.friend", "Friendship Lv.%s", "親密度 Lv.%s"),
]:
    put(k, en, zh)

for d, en, zh in [("omnivore", "Omnivore", "全雜食"), ("fruit", "Fruit", "水果"), ("veggie", "Veggie", "蔬菜"),
                  ("meat", "Meat", "肉食"), ("water", "Fresh Water", "淡水"), ("ash", "Ash", "灰燼"),
                  ("nectar", "Nectar", "花蜜"), ("none", "Doesn't eat", "不進食")]:
    put("diet." + d, en, zh)

# ---------------------------------------------------------------- templates
put("tpl.plort.intro", "The plort a %s leaves behind after a good meal.", "%s吃飽一餐後留下的結晶。")
put("tpl.plort.1.t", "Selling", "販賣")
put("tpl.plort.1", "Shoot it with the Vacpack into a Plort Market Intake or at a %s villager. Prices drift every day; each matching villager within 24 blocks adds +5% (up to +25%).",
    "用真空槍把它射進結晶市場投入口，或射向%s村民即可賣出。價格每天浮動；24 格內每名對應職業村民加成 +5%（上限 +25%）。")
put("tpl.plort.2.t", "Largos", "混種")
put("tpl.plort.2", "Feed it to a different slime that can form Largos and it grows into a big two-species Largo. Careful: a Largo that eats a third kind turns into the Tarr.",
    "餵給另一種可混種的史萊姆，牠會長成擁有兩種特徵的大型 Largo。小心：Largo 再吃第三種結晶就會變成焦油怪。")
put("tpl.plort.2n", "This plort cannot start a Largo: its slime never fuses with others.",
    "這種結晶無法造出 Largo：牠的史萊姆不會和其他種混種。")
put("tpl.plort.3.t", "Refinery", "精煉爐")
put("tpl.plort.3", "Shoot plorts into the spherical Refinery to bank them, then spend them on Vacpack upgrades and toys.",
    "把結晶射進球形精煉爐即可入庫，之後可用來購買真空槍升級與玩具。")
put("tpl.food.intro.veggie", "A veggie. Veggie and omnivore slimes eat it.", "蔬菜。蔬菜食性與全雜食的史萊姆會吃。")
put("tpl.food.intro.fruit", "A fruit. Fruit and omnivore slimes eat it.", "水果。水果食性與全雜食的史萊姆會吃。")
put("tpl.food.intro.nectar", "A nectar. Flutter slimes and fruit eaters love it.", "花蜜。蝴蝶史萊姆與水果食性的史萊姆都愛它。")
put("tpl.food.intro.ash", "Ash from burnt food. Only Fire slimes eat it.", "食物燒成的灰燼，只有火焰史萊姆吃。")
put("tpl.food.fav", "Feeding it to its fan makes two plorts instead of one.", "餵給最愛它的史萊姆會產出兩顆結晶，而不是一顆。")
put("tpl.toy.intro", "A toy. Slimes love to chase and boop it.", "玩具。史萊姆喜歡追著它跑、用頭頂它。")
put("tpl.toy.1.t", "Playtime", "遊戲時間")
put("tpl.toy.1", "Drop a toy in a corral: nearby slimes play with it and calm down. Its favorite slime plays the most and stays calm longest when the toy is within 6 blocks.",
    "把玩具丟進畜欄：附近的史萊姆會跟它玩並平靜下來。最愛它的史萊姆玩得最起勁，玩具在 6 格內時能維持最久的平靜。")
put("tpl.toy.2.t", "Getting One", "取得方式")
put("tpl.toy.2", "Buy it in the Refinery shop with plorts, crack open a Rainbow Treasure Pod, or burst the matching Gordo.",
    "可在精煉爐商店用結晶購買、打開彩虹寶藏艙，或撐爆對應的 Gordo 取得。")
put("tpl.chicken.1.t", "Breeding", "繁殖")
put("tpl.chicken.1", "A hen near a rooster lays eggs that hatch chicks of the same breed (not when 10+ chickens crowd within 6 blocks). Chicks grow into hens.",
    "母雞附近有公雞時會下蛋，孵出同品種的小雞（6 格內有 10 隻以上就不生）。小雞長大後變成母雞。")
put("tpl.chicken.2.t", "Food Chain", "食物鏈")
put("tpl.chicken.2", "Meat and omnivore slimes hunt chickens; their favorite breed makes them drop two plorts.",
    "肉食與全雜食的史萊姆會獵捕雞；吃到最愛的品種會掉兩顆結晶。")

# ---------------------------------------------------------------- slimes
SLIMES = {
 "pink": (("The friendliest slime around: it eats anything.", "最友善的史萊姆，什麼都吃。"),
   [(HAB, "Rainbow Fields, plains, meadows and flower forests.", "彩虹原野、平原、草甸、繁花森林。"),
    (DIET, "Omnivore: veggies, fruit and chickens all work. The easiest slime to raise.", "全雜食：蔬菜、水果、雞肉都可以，是最容易飼養的史萊姆。"),
    (TRAIT, "As a companion it brings luck and pulls nearby items toward you.", "夥伴模式提供幸運，並把周圍的物品吸到你身邊。")]),
 "honey": (("A sweet, sticky slime that adores fruit.", "甜甜黏黏、熱愛水果的史萊姆。"),
   [(HAB, "Starlight Strand, flower forests, cherry groves and birch forests.", "星光海岸、繁花森林、櫻花林、樺木林。"),
    (DIET, "Fruit only. Mint Mangos make it drop two plorts.", "只吃水果。餵薄荷芒果會掉兩顆結晶。"),
    (TRAIT, "The scent of honey plorts draws other slimes within 8 blocks. As a companion it slowly restores your hunger.", "蜂蜜結晶的香氣會吸引 8 格內的其他史萊姆。夥伴模式會緩慢回復你的飽食度。")]),
 "puddle": (("A shy little slime made of fresh water.", "由淡水組成的害羞小史萊姆。"),
   [(HAB, "Rivers, swamps, mangrove swamps, lush caves and Starlight Strand.", "河流、沼澤、紅樹林沼澤、繁茂洞穴、星光海岸。"),
    (DIET, "It drinks fresh water: sitting in water is how it makes plorts.", "只喝淡水：泡在水裡就會產結晶。"),
    (TRAIT, "It evaporates if it stays out of water too long (a Hydro Bubble accessory lets it go ashore). It cannot form Largos.", "離水太久會蒸發（戴上保濕泡泡就能上岸）。不能混種成 Largo。"),
    (TIP, "Shy: with more than 3 slimes around it blushes and stops producing. A Rubber Ducky raises the limit to 4.", "害羞：周圍超過 3 隻史萊姆就會臉紅不產結晶。放一隻小黃鴨可放寬到 4 隻。")]),
 "tabby": (("A playful cat-eared slime with a striped tail.", "有貓耳和條紋尾巴的頑皮史萊姆。"),
   [(HAB, "Forests, birch forests, plains and Rainbow Fields.", "森林、樺木林、平原、彩虹原野。"),
    (DIET, "Meat. Stony Hens make it drop two plorts.", "肉食。餵石雞會掉兩顆結晶。"),
    (TRAIT, "Loves pouncing, play-fighting and bumping items around.", "喜歡撲跳、玩打架和亂頂東西。")]),
 "rock": (("A tough slime wearing a crown of blue stone spikes.", "頭頂藍色石刺冠的強壯史萊姆。"),
   [(HAB, "Stony shores, windswept hills, stony peaks and basalt deltas.", "石岸、風襲丘陵、石峰、玄武岩三角洲。"),
    (DIET, "Veggies only. Heart Beets make it drop two plorts.", "只吃蔬菜。餵心形甜菜會掉兩顆結晶。"),
    (TRAIT, "Rolls and tumbles around in groups; its spikes sting when it lands on you.", "常成群翻滾跳躍；被牠的尖刺壓到會受傷。")]),
 "phosphor": (("A glowing night slime with tiny wings.", "長著小翅膀、會發光的夜行史萊姆。"),
   [(HAB, "Comes out at night in forests, dark forests, flower forests, Rainbow Fields and the End.", "夜間出沒於森林、黑森林、繁花森林、彩虹原野與終界。"),
    (DIET, "Fruit only. Cuberries make it drop two plorts.", "只吃水果。餵方莓會掉兩顆結晶。"),
    (TRAIT, "Glides on its wings and fears sunlight: give its corral a Solar Shield.", "能用翅膀滑翔，怕陽光：牠的畜欄要裝遮陽護盾。")]),
 "cotton": (("A fluffy, bunny-eared slime that hops sky-high.", "有兔耳、毛茸茸、跳得超高的史萊姆。"),
   [(HAB, "Meadows, sunflower plains, plains and Rainbow Fields.", "草甸、向日葵平原、平原、彩虹原野。"),
    (DIET, "Veggies only. Water Lettuce makes it drop two plorts.", "只吃蔬菜。餵水生萵苣會掉兩顆結晶。"),
    (TRAIT, "Jumps higher than any other slime: build tall walls.", "跳得比任何史萊姆都高：要蓋高牆。")]),
 "angler": (("A deep-sea slime with a glowing lure.", "頭頂發光誘餌的深海史萊姆。"),
   [(HAB, "Beaches, stony shores and Starlight Strand.", "海灘、石岸、星光海岸。"),
    (DIET, "Meat. Sea Hens make it drop two plorts.", "肉食。餵海雞會掉兩顆結晶。"),
    (TRAIT, "Its lantern and fins glow softly at night.", "頭頂燈籠與魚鰭在夜裡發出柔和微光。")]),
 "batty": (("A night-flying slime with leathery wings.", "長著皮革翅膀的夜飛史萊姆。"),
   [(HAB, "Comes out at night in dark forests, swamps, mangrove swamps and Starlight Strand.", "夜間出沒於黑森林、沼澤、紅樹林沼澤、星光海岸。"),
    (DIET, "Fruit only. Pomegranites make it drop two plorts.", "只吃水果。餵石榴會掉兩顆結晶。"),
    (TRAIT, "Glides on its wings, dislikes bright light and is liveliest in the dark.", "能用翅膀滑翔，討厭強光，在暗處最活躍。")]),
 "flutter": (("A butterfly slime that drifts on petal wings.", "拍著花瓣翅膀輕飄飄的蝴蝶史萊姆。"),
   [(HAB, "Flower forests, meadows, cherry groves and Rainbow Fields.", "繁花森林、草甸、櫻花林、彩虹原野。"),
    (DIET, "Fruit and nectar. Moondew Nectar makes it drop two plorts; it forms above flowers at night, and picking flowers can drop it.", "水果與花蜜。餵月露花蜜會掉兩顆結晶；月露花蜜在夜間凝結在花叢上方，採花也有機率掉落。"),
    (TRAIT, "Glides gracefully on monarch-like wings and sheds petal particles.", "用帝王蝶般的翅膀優雅滑翔，飄落花瓣粒子。")]),
 "ringtail": (("A sly raccoon-tailed slime with a huge appetite.", "有浣熊尾巴、食量驚人的狡猾史萊姆。"),
   [(HAB, "Snowy plains, snowy taigas and ice spike plains.", "雪原、雪地針葉林、冰刺平原。"),
    (DIET, "Omnivore: it eats anything, and a lot of it.", "全雜食：什麼都吃，而且吃很多。"),
    (TRAIT, "In daylight it slowly stiffens (about 3.5 s, shedding stone flakes) into a statue. Shade or night brings it back; it never petrifies under a Solar Shield.", "白天曬到太陽會慢慢僵硬（約 3.5 秒，冒出石屑）變成石像。躲進陰影或到了晚上就會恢復；在遮陽護盾下不會石化。")]),
 "boom": (("An explosive slime that crackles with energy.", "全身劈啪作響的爆炸史萊姆。"),
   [(HAB, "Savannas, badlands, nether wastes and soul sand valleys.", "熱帶草原、惡地、下界荒地、靈魂沙峽谷。"),
    (DIET, "Meat. Briar Hens make it drop two plorts.", "肉食。餵荊棘雞會掉兩顆結晶。"),
    (TRAIT, "Now and then it releases a shockwave that knocks creatures back (it doesn't break blocks).", "會週期性放出震波擊退周圍生物（不會破壞方塊）。"),
    (TIP, "Keep it behind high walls, away from fragile neighbours.", "用高牆圍起來，離脆弱的鄰居遠一點。")]),
 "rad": (("A glowing green slime wrapped in a radiation aura.", "散發綠色輻射光環的史萊姆。"),
   [(HAB, "Swamps, mangrove swamps, lush caves and warped forests.", "沼澤、紅樹林沼澤、繁茂洞穴、詭異森林。"),
    (DIET, "Veggies only. Oca Ocas make it drop two plorts.", "只吃蔬菜。餵奧卡薯會掉兩顆結晶。"),
    (TRAIT, "Creatures near it start to glow; when agitated its aura also causes nausea.", "靠近牠的生物會發光；焦躁時光環還會讓人反胃。")]),
 "crystal": (("A slime covered in sharp purple crystals.", "全身長滿紫色尖晶的史萊姆。"),
   [(HAB, "Stony peaks, jagged peaks, dripstone caves and End highlands.", "石峰、尖峭山峰、鐘乳石洞、終界高地。"),
    (DIET, "Veggies only. Odd Onions make it drop two plorts.", "只吃蔬菜。餵奇異洋蔥會掉兩顆結晶。"),
    (TRAIT, "Bumping into a wild one pricks you a little. Crystal Spikes may sprout around it.", "撞到野生個體會被輕微刺傷。牠周圍可能長出水晶尖刺。")]),
 "hunter": (("A stealthy, foxy predator slime.", "像狐狸一樣隱密的掠食史萊姆。"),
   [(HAB, "Taigas and old-growth pine and spruce taigas.", "針葉林、原始松木與雲杉針葉林。"),
    (DIET, "Meat. Roostros make it drop two plorts.", "肉食。餵公雞會掉兩顆結晶。"),
    (TRAIT, "A master of ambush; when hungry it turns feral quickly.", "擅長隱匿埋伏；肚子餓時很快就會野化焦躁。")]),
 "fire": (("A blazing slime that lives off ash.", "靠吃灰燼過活的熊熊烈焰史萊姆。"),
   [(HAB, "Badlands, nether wastes, basalt deltas and crimson forests.", "惡地、下界荒地、玄武岩三角洲、緋紅森林。"),
    (DIET, "Ash only. Burn fruit, veggies or chickens in an Incinerator; the ash goes into an Ash Trough and hungry Fire slimes help themselves.", "只吃灰燼。把水果、蔬菜或雞丟進焚化爐燒成灰，灰燼會倒進灰燼槽，餓了的火焰史萊姆會自己去吃。"),
    (TRAIT, "Immune to fire and lava. It must stay near an Ash Trough, Incinerator, lava, magma, fire or a campfire (or in its home biome or the Nether); after about 2 minutes away it smokes, dims and goes out.", "完全免疫火焰與岩漿。牠必須待在灰燼槽、焚化爐、岩漿、岩漿塊、火或營火附近（或原生生態域、下界）；離開約 2 分鐘就會冒煙變暗，最後熄滅消失。"),
    (TIP, "Food and chicks that touch it burn up, and other slimes bounce off it angry. Water from the Vacpack, rain or a swim puts its flame out for 30 s. It cannot form Largos.", "碰到牠的食物和小雞會燒掉，其他史萊姆被燙到會彈開變暴躁。真空槍噴水、淋雨或泡水會讓牠熄火 30 秒。不能混種成 Largo。")]),
 "quantum": (("A slime that flickers between places.", "會在不同位置間閃爍的史萊姆。"),
   [(HAB, "Mushroom fields, cherry groves and the End highlands and midlands.", "蘑菇島、櫻花林、終界高地與中地。"),
    (DIET, "Fruit only. Phase Lemons make it drop two plorts.", "只吃水果。餵相位檸檬會掉兩顆結晶。"),
    (TRAIT, "Leaves translucent afterimages as it hops; when hungry or agitated it phases a short distance away.", "跳躍時留下半透明殘影；飢餓或焦躁時會短距離相位瞬移。")]),
 "dervish": (("A whirlwind slime with a ring like Saturn.", "有土星環的旋風史萊姆。"),
   [(HAB, "Deserts.", "沙漠。"),
    (DIET, "Fruit only. Prickle Pears make it drop two plorts.", "只吃水果。餵刺梨會掉兩顆結晶。"),
    (TRAIT, "Spins up tornadoes that lift itself, nearby creatures and dropped items into the air.", "會捲起龍捲風，把自己、周圍生物和掉落物一起轉上天。")]),
 "tangle": (("A flowery slime that reels in food with vines.", "頂著大花冠、用藤蔓拉食物的史萊姆。"),
   [(HAB, "Jungles, bamboo jungles, sparse jungles and Starlight Strand.", "叢林、竹林、稀疏叢林、星光海岸。"),
    (DIET, "Meat. Painted Hens make it drop two plorts.", "肉食。餵彩繪雞會掉兩顆結晶。"),
    (TRAIT, "When hungry it pulls food within 6.5 blocks toward itself from afar.", "肚子餓時會從遠處把 6.5 格內的食物拉到自己身邊。")]),
 "mosaic": (("A glassy slime with a many-coloured core.", "玻璃外殼包著繽紛核心的史萊姆。"),
   [(HAB, "Cherry groves and badlands.", "櫻花林、惡地。"),
    (DIET, "Veggies only. Silver Parsnips make it drop two plorts.", "只吃蔬菜。餵銀防風草會掉兩顆結晶。"),
    (TRAIT, "Its faceted shell sparkles with rainbow glints.", "多面體外殼閃耀著彩虹般的星火。")]),
 "saber": (("An ancient, walrus-tusked slime from the cold.", "來自冰原、有海象長牙的遠古史萊姆。"),
   [(HAB, "Snowy slopes, snowy taigas and frozen peaks.", "雪坡、雪林、冰封山峰。"),
    (DIET, "Meat. Thunderclucks make it drop two plorts.", "肉食。餵雷鳴雞會掉兩顆結晶。"),
    (TRAIT, "A domed head, curved ivory sabers and a low growling call.", "圓頂頭、彎曲的象牙劍齒，叫聲帶著低沉咆哮。")]),
 "yolky": (("A sunny-side-up slime that gets along with chickens.", "像太陽蛋一樣、和雞處得很好的史萊姆。"),
   [(HAB, "Sunflower plains and Rainbow Fields (rare).", "向日葵平原、彩虹原野（稀有）。"),
    (DIET, "It doesn't eat. Its plorts only come from Giant Eggs.", "不進食，結晶只能從巨蛋取得。"),
    (TRAIT, "Near a hen that can breed, it sometimes makes her lay a glowing Giant Egg. Crack it fresh for 5 chicks of that breed and 1-3 Yolky plorts; after about 3 minutes it loses its glow and hatches only 1 chick. It cannot form Largos.", "附近有能繁殖的母雞時，偶爾會讓母雞下一顆發光的巨蛋。新鮮時敲開可得 5 隻同品種小雞和 1～3 顆蛋黃結晶；放約 3 分鐘後失去光芒，只孵出 1 隻小雞。不能混種成 Largo。")]),
 "twin": (("An egg-shaped slime that swaps between pink and blue.", "會在粉紅與湛藍間切換的蛋形史萊姆。"),
   [(HAB, "Birch forests and old-growth birch forests.", "樺木林、原始樺木林。"),
    (DIET, "Fruit only. Polaricherries make it drop two plorts.", "只吃水果。餵極光櫻桃會掉兩顆結晶。"),
    (TRAIT, "Orbiting light balls, sparks and a mid-air double jump. Every portal it opens fades it to its other colour; Twin Gordos and Twin Largos fade too (about every 15 s).", "環繞光球、冒出電弧粒子，能在空中二段跳。每開一次傳送門就漸變成另一種顏色；Twin Gordo 和含 Twin 的 Largo 也會漸變（約每 15 秒）。"),
    (NOTE, "About every 15 s it opens a pair of portals and moves ripe fruit (or loose items) within 8 blocks, usually to its feet, but 25% of the time far away as a prank.", "約每 15 秒開一對傳送門，把 8 格內的熟果（或散落物品）搬走，多半放在自己腳邊，但有 25% 機率丟到遠處搗蛋。")]),
 "sloomber": (("A dreamy jellyfish slime that makes everyone sleepy.", "讓大家昏昏欲睡的夢幻水母史萊姆。"),
   [(HAB, "Comes out at night in dark forests and old-growth spruce taigas.", "夜間出沒於黑森林、原始雲杉針葉林。"),
    (DIET, "Meat. Candied Hens make it drop two plorts.", "肉食。餵糖果雞會掉兩顆結晶。"),
    (TRAIT, "A bell-shaped dome with a skirt of cloud puffs that leak soft mist; it dozes off and lets dream notes float away.", "鐘形水母圓頂配上一圈雲球裙邊，縫隙不斷冒出柔軟雲霧；常打瞌睡，飄散夢境音符。"),
    (NOTE, "Sleep aura: other slimes within 5 blocks (even Sloombers) fall asleep for 10-15 s and stop moving, eating and making plorts. Holding a Sloomber plort slows you and darkens your view; after about 8 s you fall asleep for 8 s.", "睡眠光環：5 格內的其他史萊姆（連 Sloomber 也是）會睡 10～15 秒，不動、不吃、不產結晶。手拿夢境結晶會變慢、視線變暗，握超過約 8 秒會直接睡著 8 秒。")]),
 "shadow": (("A nearly black, staring slime made of unstable shadow.", "幾乎全黑、一直盯著你的不穩定暗影史萊姆。"),
   [(HAB, "Overworld nights, in groups of 2-5. (Its SR2 home, the Grey Labyrinth, is not in this mod.)", "主世界夜晚，2～5 隻成群出沒（原作的灰色迷宮本模組沒有）。"),
    (DIET, "It doesn't eat.", "不進食。"),
    (TRAIT, "A bubbling grey outline, white eyes and constant black smoke. It runs when you approach and vanishes in a black swirl when cornered. Largos keep the smoke.", "身邊包著一圈不斷冒泡的灰色外框，白色眼睛，持續飄出黑煙。你一靠近就逃跑，被逼近時化成黑色漩渦消失。混成 Largo 後也會帶有黑霧。"),
    (WHERE, "Right-click it with any item (one is used up): it drops a Shadow plort and teleports away.", "拿任何物品對它右鍵（會消耗 1 個）：它會掉 1 顆暗影結晶，然後瞬移到別處。")]),
 "hyper": (("A restless orange slime crackling with energy.", "停不下來、全身電光的橘色史萊姆。"),
   [(HAB, "Hills, savannas and meadows. (Its SR2 home, the Conservatory, is not in this mod.)", "丘陵、熱帶草原、草甸（原作的溫室區本模組沒有）。"),
    (DIET, "Veggies. Turbo Taters make it drop two plorts. Docile, like the Cotton slime.", "蔬菜。餵渦輪馬鈴薯會掉兩顆結晶。和棉花史萊姆一樣溫馴。"),
    (TRAIT, "Wears orange V-goggles and a jagged yellow halo. It never stops dashing: sometimes it hovers, trembles, then shoots 3-5 blocks like a bullet, trailing sparks. Slimes within 10 blocks stop to stare.", "戴橘黃色 V 形護目鏡、頭頂黃色鋸齒光暈。牠停不下來：有時懸空顫抖蓄力，然後像子彈一樣衝出 3～5 格，沿途拖著電光。10 格內的史萊姆會停下來看牠。"),
    (NOTE, "Its plort shakes in your hand. Largos keep the goggles and halo.", "手拿亢奮結晶會抖。混成 Largo 後護目鏡和光暈都會保留。")]),
 "gold": (("A shimmering, very rare slime that runs from ranchers.", "金光閃閃、看到牧場主就逃的超稀有史萊姆。"),
   [(HAB, "Plains, sunflower plains, flower forests, meadows, beaches, savannas, badlands, snowy plains and snowy taigas (very rare, one at a time).", "平原、向日葵平原、繁花森林、草甸、海灘、熱帶草原、惡地、雪原、雪林（非常稀有，一次一隻）。"),
    (DIET, "It doesn't eat.", "不進食。"),
    (TRAIT, "Chimes as it moves. When it spots a rancher within about 16 blocks ahead, it shrieks, bounces away and vanishes in golden light a few seconds later.", "移動時叮叮作響。發現前方約 16 格內的牧場主就會驚叫、拚命跳開，幾秒後化成金光消失。"),
    (WHERE, "Hit it with any item (shot from the Vacpack, thrown or handed over) for a Gold plort; food or plorts that roll onto it turn into Gold plorts too. It can't be vacuumed, the Tarr can't eat it, and it never forms Largos. Gold plorts are the most valuable (base 60 emeralds, bought by armorers).", "用任何物品打中它（真空槍射出、丟出或直接遞給它）會掉 1 顆黃金結晶；滾到它身上的食物或結晶也會變成黃金結晶。吸不進真空槍、焦油怪吃不了它、不會混種。黃金結晶最值錢（基準 60 綠寶石，盔甲匠收購）。")]),
 "lucky": (("A coin-topped cat slime that sprays emeralds.", "頭頂金幣、會噴綠寶石的貓咪史萊姆。"),
   [(HAB, "Same rare spots as the Gold slime (very rare, one at a time).", "與黃金史萊姆相同的稀有地點（非常稀有，一次一隻）。"),
    (DIET, "Meat, but it makes no plorts.", "吃肉，但不產結晶。"),
    (TRAIT, "A pale grey cat slime that jingles as it walks. Unnoticed, it looks for meat; once it sees a rancher it freezes and pops away a few seconds later.", "淡灰色的貓咪史萊姆，走路叮噹響。沒注意到你時會自己找肉吃；看到牧場主就僵住，幾秒後噗一聲消失。"),
    (WHERE, "Each time it eats meat it bounces up spraying coins: 2-3 the first time, double the second, then 6 every time. Each coin is 10 emeralds, paid straight into a nearby rancher's Emerald Pouch.", "每次吃肉都會整隻彈上天噴出錢幣：第一次 2～3 枚，第二次加倍，之後每次 6 枚。每枚 10 綠寶石，直接存進附近牧場主的綠寶石錢包。")]),
}
for sp, (intro, secs) in SLIMES.items():
    entry("slime_" + sp, intro, secs)

# Extra plort notes (appended as section 4 after the templated ones)
PLORT_NOTES = {
 "gold": ("The most valuable plort. It only comes from hitting a Gold slime.", "最值錢的結晶，只能靠打中黃金史萊姆取得。"),
 "shadow": ("Only Shadow slimes give it: hand one any item at night.", "只有暗影史萊姆會給：夜裡遞給它任何物品。"),
 "yolky": ("Found inside fresh Giant Eggs, never from eating.", "藏在新鮮的巨蛋裡，不是吃出來的。"),
 "puddle": ("Made by Puddle slimes sitting in fresh water.", "水窪史萊姆泡在淡水裡就會產出。"),
 "fire": ("Fire slimes make it from ash. It survives the Incinerator.", "火焰史萊姆吃灰燼產出。丟進焚化爐也不會被燒掉。"),
 "sloomber": ("Holding it makes you drowsy: don't carry it in your hand too long.", "拿在手上會想睡：別握太久。"),
 "hyper": ("It shakes in your hand.", "拿在手上會抖。"),
 "honey": ("Its sweet scent attracts slimes within 8 blocks.", "甜甜的香氣會吸引 8 格內的史萊姆。"),
}
for sp, (en, zh) in PLORT_NOTES.items():
    put(f"e.plort_{sp}.note", en, zh)
put("tpl.plort.note.t", "Good to Know", "小知識")

# ---------------------------------------------------------------- food (intro line = where / what)
FOOD = {
 "slime_carrot": ("A crunchy carrot grown on ranches everywhere.", "各地牧場都會種的爽脆胡蘿蔔。"),
 "water_lettuce": ("A leafy veggie that loves wet soil.", "喜歡濕潤土壤的葉菜。"),
 "heart_beet": ("A heart-shaped beet, sweet and deep red.", "心形的深紅甜菜，又甜又脆。"),
 "oca_oca": ("A knobbly purple tuber.", "表面凹凸不平的紫色塊根。"),
 "odd_onion": ("A pointy onion with a strange shimmer.", "尖尖的、帶著奇異光澤的洋蔥。"),
 "silver_parsnip": ("A pale, shiny root with a silver sheen.", "閃著銀光的淺色根菜。"),
 "gilded_ginger": ("A golden root. As snare bait it can lure the Gold Gordo.", "金色的根菜。當作陷阱誘餌可能引來黃金 Gordo。"),
 "turbo_tater": ("A potato packed with energy.", "充滿能量的馬鈴薯。"),
 "pogofruit": ("A bouncy fruit that grows on slender trees.", "長在細幹果樹上、彈彈的水果。"),
 "mint_mango": ("A cool, minty mango.", "帶著薄荷清涼味的芒果。"),
 "cuberry": ("A perfectly cube-shaped berry.", "長成完美方塊的莓果。"),
 "phase_lemon": ("A lemon that seems to flicker in and out.", "好像會忽隱忽現的檸檬。"),
 "polaricherry": ("A twin cherry, one half pink and one half blue.", "一半粉紅一半湛藍的雙生櫻桃。"),
 "pomegranite": ("A rock-hard pomegranate full of juicy seeds.", "外殼堅硬、裡面滿是多汁籽粒的石榴。"),
 "prickle_pear": ("A spiky desert fruit.", "長滿刺的沙漠水果。"),
 "kookadoba": ("A tropical fruit from a pineapple-leafed bush.", "長在鳳梨葉叢上的熱帶水果。"),
 "moondew_nectar": ("Nectar that condenses above flowers at night; picking flowers can drop it too.", "夜晚凝結在花叢上方的花蜜，採花也有機率掉落。"),
 "ash": ("What's left after the Incinerator burns food.", "焚化爐燒掉食物後留下的灰燼。"),
}
for f, (en, zh) in FOOD.items():
    put(f"e.food_{f}.intro", en, zh)
put("tpl.food.grow.t", "Growing", "種植")
put("tpl.food.grow.veggie", "Veggies grow wild in matching biomes. Plant them in a Garden (right-click its corner dome with the veggie): ripe crops pop out on their own, and Nutrient Soil upgrades speed them up.",
    "蔬菜會在對應的生態域野生生長。種在菜園（拿著蔬菜右鍵角落的投放圓頂）：成熟後會自動彈出，升級營養土可以加快生長。")
put("tpl.food.grow.fruit", "Fruit trees grow wild in matching biomes. Plant the sapling in a Garden: ripe fruit drops by itself, and a Lv.3 Sprinkler shakes it loose.",
    "果樹會在對應的生態域野生生長。把樹苗種在菜園：熟果會自己掉落，Lv.3 灑水器還會把它搖下來。")
put("tpl.food.grow.nectar", "Look above flowers at night, or break flowers for a chance to get it.", "晚上到花叢上方找，或採花碰運氣。")
put("tpl.food.grow.ash", "Burn fruit, veggies or chickens in an Incinerator or Incinerator Space. Ash flows into an Ash Trough (64 max).",
    "在焚化爐或焚化空間燒掉水果、蔬菜或雞。灰燼會流進灰燼槽（最多 64 份）。")

# ---------------------------------------------------------------- toys (flavour lines)
TOYS = {
 "beach_ball": (("Beach Ball", "海灘球"), ("A bright, bouncy beach ball.", "鮮豔又會彈的海灘球。")),
 "buzzy_bee": (("Buzzy Bee", "嗡嗡蜂"), ("A fuzzy bee plush that hums when booped.", "被頂一下就會嗡嗡叫的毛絨蜜蜂。")),
 "rubber_ducky": (("Rubber Ducky", "小黃鴨"), ("A squeaky duck. Puddles relax around it.", "會吱吱叫的小鴨，水窪史萊姆在它旁邊比較放鬆。")),
 "yarn_ball": (("Yarn Ball", "毛線球"), ("A ball of yarn that's impossible not to pounce on.", "讓人忍不住撲上去的毛線球。")),
 "big_rock": (("Big Rock", "大石頭"), ("Just a big rock. Rock slimes think it's great.", "就是一顆大石頭，但岩石史萊姆覺得它超棒。")),
 "night_light": (("Night Light", "小夜燈"), ("A cosy light for slimes afraid of the dark... or the sun.", "給怕黑……或怕太陽的史萊姆的溫馨小燈。")),
 "bouncy_ball": (("Bouncy Ball", "彈力球"), ("It bounces almost as high as a Cotton slime.", "幾乎跟棉花史萊姆跳得一樣高。")),
 "pufferfish": (("Pufferfish Plush", "河豚玩偶"), ("A puffed-up fish plush, safe to cuddle.", "鼓鼓的河豚玩偶，可以放心抱。")),
 "full_moon": (("Full Moon", "滿月燈"), ("A glowing moon for night owls.", "給夜貓子的發光月亮。")),
 "glow_worm": (("Glow Worm", "螢光蟲"), ("A soft worm that glows gently.", "會柔柔發光的軟蟲。")),
 "trash_can": (("Trash Can", "垃圾桶"), ("Ringtails can't resist digging through it.", "環尾史萊姆忍不住想翻它。")),
 "bomb_ball": (("Bomb Ball", "炸彈球"), ("Looks dangerous, is perfectly harmless.", "看起來很危險，其實完全無害。")),
 "power_cell": (("Power Cell", "能量核心"), ("A humming cell that Rad slimes love to hug.", "嗡嗡作響的電池，輻射史萊姆最愛抱著它。")),
 "crystal_ball": (("Crystal Ball", "水晶球"), ("A shiny glass sphere.", "閃亮的玻璃球。")),
 "stuffed_chicken": (("Stuffed Chicken", "絨毛雞"), ("A chicken that can't run away.", "跑不掉的雞。")),
 "charcoal_brick": (("Charcoal Brick", "木炭磚"), ("A warm brick that never burns out.", "永遠燒不完的溫暖磚塊。")),
 "puzzle_cube": (("Puzzle Cube", "魔術方塊"), ("A twisty cube that never seems solved.", "怎麼轉都好像轉不完的方塊。")),
 "gyro_top": (("Gyro Top", "陀螺"), ("It spins and spins, just like a Dervish.", "轉個不停，就像旋風史萊姆。")),
 "sol_mate": (("Sol Mate", "太陽花玩偶"), ("A smiling sunflower plush.", "笑咪咪的向日葵玩偶。")),
 "disco_ball": (("Disco Ball", "迪斯可球"), ("Scatters sparkles everywhere.", "把光點灑得到處都是。")),
 "stego_buddy": (("Stego Buddy", "劍龍夥伴"), ("A spiky dino plush with a big smile.", "笑得很開心的劍龍玩偶。")),
 "happy_plush_bread_loaf": (("Happy Bread Loaf", "快樂吐司玩偶"), ("A smiling plush loaf of bread.", "笑咪咪的吐司絨毛玩偶。")),
 "spinner_toy": (("Spinner Toy", "旋轉陀螺"), ("A two-tone spinner, pink on one side and blue on the other.", "一面粉紅、一面湛藍的旋轉玩具。")),
 "stuffed_sheep": (("Stuffed Sheep", "絨毛羊"), ("Count it before bed.", "睡前可以數一數。")),
 "rocket_ship": (("Rocket Ship", "火箭"), ("Ready for lift-off at any moment.", "隨時準備升空。")),
}
for t, (name, intro) in TOYS.items():
    put(f"e.toy_{t}.name", *name)
    put(f"e.toy_{t}.intro", *intro)

# ---------------------------------------------------------------- chickens
CHICKENS = {
 "hen_hen": ("The everyday ranch chicken. Hens, Roostros and Chickadoos.", "最常見的牧場雞：母雞、Roostro 公雞和 Chickadoo 小雞。"),
 "stony": ("A grey hen with a pebbly comb.", "雞冠像小石子的灰色母雞。"),
 "sea": ("A sea-blue hen found near the coast.", "海岸附近的海藍色母雞。"),
 "briar": ("A thorny, red-feathered hen.", "長著刺、羽毛紅紅的母雞。"),
 "painted": ("A hen with colourful painted plumage.", "羽毛像彩繪一樣繽紛的母雞。"),
 "candied": ("A pastel hen as sweet as candy.", "像糖果一樣粉嫩的母雞。"),
 "thunder": ("A stormy hen crackling with static.", "身上劈啪帶電的暴風母雞。"),
 "elder": ("An old chicken. Elders no longer lay eggs.", "年老的雞，長老雞不再下蛋。"),
}
for b, (en, zh) in CHICKENS.items():
    put(f"e.chicken_{b}.intro", en, zh)
put("e.chicken_elder.1.t", "Ageing", "變老")
put("e.chicken_elder.1", "Adult chickens become Elders after two days. An Elder Collector on a coop gathers them; release them from the coop menu to feed meat eaters.",
    "成年雞活兩天後會變成長老雞。雞舍的長老收集器會把牠們收進去；從雞舍選單放出來就能拿去餵肉食史萊姆。")
put("e.chicken_hen_hen.name", "Hen Hen", "母雞")
put("e.chicken_stony.name", "Stony Hen", "石雞")
put("e.chicken_sea.name", "Sea Hen", "海雞")
put("e.chicken_briar.name", "Briar Hen", "荊棘雞")
put("e.chicken_painted.name", "Painted Hen", "彩繪雞")
put("e.chicken_candied.name", "Candied Hen", "糖果雞")
put("e.chicken_thunder.name", "Thundercluck", "雷鳴雞")
put("e.chicken_elder.name", "Elder Hen", "長老雞")

# ---------------------------------------------------------------- ranch
RANCH = {
 "corral": (("Corral", "畜欄"), ("Walls that keep your slimes home.", "讓史萊姆乖乖待在家的圍牆。"), [
    (HOW, "Right-click with the Ranch Zoning Wrench to open the menu, then drag out a 3-12 point polygon or a round corral. Its laser walls block every creature except players, Tarr included.",
     "手持牧場規劃工具右鍵開啟選單，拉出 3～12 頂點的多邊形或圓形畜欄。雷射牆會擋住除玩家以外的所有生物，焦油怪也一樣。"),
    (UPG, "High Walls Lv.1-3 (1.8 → 3.5 → 5.0 blocks), Air Net (stops gliders and jumpers going over) and Solar Shield (shade for Phosphors and Ringtails).",
     "高牆 Lv.1～3（1.8 → 3.5 → 5.0 格）、空氣網（擋住滑翔和高跳的史萊姆）、遮陽護盾（給螢光與環尾史萊姆遮陽）。"),
    (TIP, "Pond, Coop and Incinerator Space each turn a corral into a special pen; a corral can be only one of them. Removing a facility refunds 50% of its emeralds.",
     "池塘、雞舍、焚化空間都會把畜欄改成特殊圍欄，一個畜欄只能選其中一種。拆除設施會退還 50% 的綠寶石。")]),
 "auto_feeder": (("Auto-Feeder", "自動餵食器"), ("Feeds your slimes while you're away.", "你不在時也會幫你餵史萊姆。"), [
    (HOW, "Mounts on a corral post. Right-click with food (or feed it with a hopper) to load it; the screen shows the stored food and count.",
     "安裝在圍欄柱上。拿食物右鍵（或用漏斗）裝填；螢幕會顯示存放的食物與數量。"),
    (UPG, "Lv.2 and Lv.3 feed faster; Lv.3 only feeds slimes that are actually hungry.", "Lv.2、Lv.3 餵得更快；Lv.3 只餵真的餓了的史萊姆。")]),
 "plort_collector": (("Plort Collector", "結晶收集器"), ("Vacuums up plorts inside the corral.", "把畜欄裡的結晶自動吸走。"), [
    (HOW, "Mounts on a corral post. Each face shows one plort type and its count; right-click a face to collect.", "安裝在圍欄柱上。每一面顯示一種結晶和數量，右鍵該面即可收取。"),
    (UPG, "Lv.1 holds 1 type, Lv.2 holds 2, Lv.3 holds 4.", "Lv.1 可存 1 種、Lv.2 存 2 種、Lv.3 存 4 種。")]),
 "music_box": (("Slime Music Box", "史萊姆音樂盒"), ("Soothing tunes for nervous slimes.", "給緊張的史萊姆聽的舒緩音樂。"), [
    (HOW, "Mounts on a corral post and plays melodies that calm agitation.", "安裝在圍欄柱上，播放的旋律能平息焦躁。"),
    (UPG, "Lv.2 and up also raise friendship.", "Lv.2 以上還會提升親密度。")]),
 "garden": (("Garden", "菜園"), ("A 9×9 plot for veggies and fruit trees.", "種蔬菜與果樹的 9×9 菜園。"), [
    (HOW, "The Zoning Wrench builds it in one click: 7×7 Nutrient Soil, low rails and a depositor dome in the corner. Right-click the dome with a veggie or sapling to plant.",
     "用規劃工具一鍵建造：7×7 營養土、矮欄杆和角落的投放圓頂。拿蔬菜或樹苗右鍵圓頂就會自動播種。"),
    (UPG, "New gardens start at soil Lv.0 (no bonus). Right-click with the wrench to upgrade Nutrient Soil to Lv.1 / Lv.2 for faster growth.",
     "新菜園土壤為 Lv.0（沒有加速）。用工具右鍵可升級營養土到 Lv.1／Lv.2 加快成長。")]),
 "sprinkler": (("Sprinkler", "灑水器"), ("Waters the whole garden.", "幫整座菜園澆水。"), [
    (HOW, "Mounts on a garden corner and waters the 9×9 plot.", "安裝在菜園角落，灌溉整片 9×9 田地。"),
    (UPG, "Lv.1-3; at Lv.3 it also shakes ripe fruit loose.", "Lv.1～3；Lv.3 還會把熟果搖下來。")]),
 "scarecrow": (("Slime Scarecrow", "史萊姆稻草人"), ("Keeps hungry wild slimes off your crops.", "趕走想偷吃作物的野生史萊姆。"), [
    (HOW, "Mounts on a garden corner. Lv.1-2 drive wild slimes away from crops and fruit.", "安裝在菜園角落。Lv.1～2 會把野生史萊姆趕離作物和果樹。")]),
 "harvester": (("Crop Harvester", "作物採收器"), ("Collects your harvest for you.", "幫你把收成收好。"), [
    (HOW, "Mounts on a garden corner. Lv.1 gathers dropped produce; Lv.2 harvests ripe crops by itself and shows the stored count.",
     "安裝在菜園角落。Lv.1 收集掉落的農產；Lv.2 會自動收割熟成作物並顯示存量。")]),
 "incinerator": (("Incinerator", "焚化爐"), ("Turns food into ash for Fire slimes.", "把食物燒成灰餵火焰史萊姆。"), [
    (HOW, "Incinerator Space (35 emeralds, from the corral menu) turns any corral into an ember pit with an SR2 incinerator pillar in the middle. Food dropped inside burns into 1 ash, chickens into 2; plorts burn too (except Fire plorts) and the Tarr is destroyed.",
     "焚化空間（畜欄選單，35 綠寶石）會把任何畜欄改成餘燼火坑，正中央立起 SR2 焚化爐柱。掉進去的食物燒成 1 份灰，雞燒成 2 份；結晶也會燒掉（火焰結晶除外），焦油怪會被消滅。"),
    (USE, "A standalone Incinerator works too: right-click with food to burn one, sneak-right-click to burn the stack. Ash flows into a nearby Ash Trough (64 max), which hungry Fire slimes within 2 blocks eat from.",
     "也能單獨放焚化爐：拿食物右鍵燒一個，蹲下右鍵燒整組。灰燼會流進旁邊的灰燼槽（最多 64 份），周圍 2 格內餓了的火焰史萊姆會自己吃。"),
    (CRAFT, "Incinerator = 6 Polished Blackstone Bricks + Magma Block + Furnace. Ash Trough = 5 Polished Basalt.", "焚化爐 = 磨製黑石磚 ×6 + 岩漿塊 + 熔爐。灰燼槽 = 磨製玄武岩 ×5。")]),
 "pond": (("Pond", "池塘"), ("A home for water-loving slimes.", "愛水史萊姆的家。"), [
    (HOW, "Pond (45 emeralds, corral menu) turns the floor into water with a stone rim and a pump; walls drop to a 1-block blue laser. Only plain blocks like dirt, grass and sand are dug out.",
     "池塘（畜欄選單，45 綠寶石）會把地板變成水，四周鋪上石頭池緣並裝上抽水機；牆降為 1 格高的藍色雷射。只會挖掉泥土、草、沙這類普通方塊。"),
    (TIP, "Perfect for Puddle slimes. Removing it drains the water, lays grass back and refunds half.", "最適合水窪史萊姆。拆除會抽乾水、鋪回草地並退還一半費用。")]),
 "coop": (("Coop", "雞舍"), ("Raise chickens for your meat eaters.", "幫肉食史萊姆養雞。"), [
    (HOW, "Coop (25 emeralds) adds a log-and-straw nest and low SR2 coop walls. With at least one (non-Elder) rooster inside, hens keep laying chicks, up to 12.",
     "雞舍（25 綠寶石）會加上木樁草窩和 SR2 風格矮牆。裡面只要有一隻（非長老）公雞，母雞就會一直生小雞，最多 12 隻。"),
    (UPG, "Spring Grass (60): chicks grow twice as fast. Vitamizer (70): hens have a 50% chance of twins. Elder Collector (130): gathers Elder chickens; release them from the menu.",
     "春草（60）：小雞成長快一倍。維他命燈（70）：母雞有一半機率生雙胞胎。長老收集器（130）：收集長老雞，可從選單放出。")]),
 "silo": (("Silo", "筒倉"), ("Bulk storage you can shoot items into.", "可以直接射東西進去的大型倉庫。"), [
    (HOW, "Shoot plorts, food or resources at it with the Vacpack (or drop them on it) to store them; right-click with an item works too. Empty hand: take the selected slot. Sneak + empty hand: next slot.",
     "用真空槍把結晶、食物、資源射到筒倉上（或丟上去）就會收進去；拿著東西右鍵也行。空手右鍵：取出選中的那格。蹲下空手右鍵：切到下一格。"),
    (UPG, "Starts with 1 port (3 slots of 100). Sneak-right-click with an emerald to add ports from your pouch: 2nd 50, 3rd 58, 4th 65.",
     "一開始 1 個埠口（3 格，每格 100 個）。蹲下拿綠寶石右鍵，用錢包的錢加裝埠口：第 2 個 50、第 3 個 58、第 4 個 65。"),
    (CRAFT, "7 Iron Ingots + Chest + Barrel. Only plain (unenchanted, unrenamed) items fit; breaking it drops everything.", "鐵錠 ×7 + 箱子 + 木桶。只收沒附魔、沒改名的物品；打掉時內容物會全部掉出。")]),
 "refinery": (("Refinery", "精煉爐"), ("A 3×3×3 machine that banks plorts and sells upgrades.", "能存結晶、賣升級的 3×3×3 機器。"), [
    (HOW, "Layer 1: 9 Refinery Bases. Layer 2: 7 Casings + 1 terminal at the front (centre empty). Layer 3: 5 Casings in a cross. Right-click the terminal with an empty hand to assemble it into a 16-sided sphere.",
     "第 1 層：9 塊精煉爐底座。第 2 層：7 塊外殼 + 正面 1 塊終端（中心留空）。第 3 層：十字 5 塊外殼。空手右鍵終端即可組裝成 16 面球形精煉爐。"),
    (USE, "Shoot plorts into the sphere to bank them. Right-click to open the shop: Water Tank, Tank Booster, Jetpack, Pulse Wave and every slime toy.",
     "用真空槍把結晶射進球體入庫。右鍵打開商店：水箱、儲槽擴充、噴射背包、脈衝波以及全套史萊姆玩具。")]),
 "market": (("Plort Market", "結晶市場"), ("Where plorts become emeralds.", "把結晶換成綠寶石的地方。"), [
    (HOW, "A market board (shows all prices), price signs and an intake. /mcslime stall can generate a stall. Shoot plorts into the intake or at the matching villager.",
     "包含行情看板（顯示所有價格）、價格牌與投入口，也能用 /mcslime stall 生成攤位。把結晶射進投入口或射向對應職業村民即可賣出。"),
    (TIP, "Prices drift daily and drop when you flood one plort. Each matching villager within 24 blocks adds +5% (max +25%). Emeralds go into your Emerald Pouch (P).",
     "價格每天浮動，一次賣太多同種會降價。24 格內每名對應職業村民加成 +5%（上限 +25%）。綠寶石會存進綠寶石錢包（P 鍵）。")]),
}
for r, (name, intro, secs) in RANCH.items():
    entry("ranch_" + r, intro, secs, name)

# ---------------------------------------------------------------- tech
TECH = {
 "vacpack": (("Vacpack", "真空槍"), ("Your trusty vacuum: suck up, store and shoot.", "可靠的吸塵器：吸、存、射。"), [
    (HOW, "Hotbar slots 6-9 (teal frame) are the Vacpack's tanks, 32 per slot by default. Press V to equip it: wheel picks a tank, Alt + wheel flips the page, left click shoots, right click vacuums.",
     "快捷欄 6～9 格（青色外框）是真空槍的儲槽，預設每格 32。按 V 裝備：滾輪選槽、Alt + 滾輪翻頁、左鍵發射、右鍵吸取。"),
    (USE, "Vacuum slimes, plorts, food, chickens and toys. Sneak + right click slowly pulls in a block (not chests, machines or bedrock). Shoot plorts into intakes, refineries and silos.",
     "可以吸史萊姆、結晶、食物、雞和玩具。蹲下右鍵可慢慢吸起方塊（箱子、機器、基岩除外）。把結晶射進投入口、精煉爐和筒倉。")]),
 "water_tank": (("Water Tank", "水箱"), ("Spray water from your Vacpack.", "讓真空槍能噴水。"), [
    (HOW, "Bought at the Refinery. Right-click water to fill it; the 5th card on the HUD shows the level. Spraying knocks creatures and items back, waters crops and puts out fires.",
     "在精煉爐購買。對著水右鍵補水，HUD 的第 5 張卡顯示水量。噴水能擊退生物和物品、澆作物、滅火。"),
    (TIP, "Water destroys the Tarr, refills Puddle Gordos and douses Fire slimes for 30 s.", "水能消滅焦油怪、幫 Puddle Gordo 補水，還能讓火焰史萊姆熄火 30 秒。")]),
 "tank_booster": (("Tank Booster", "儲槽擴充"), ("Bigger tanks for longer trips.", "更大的儲槽，跑更遠。"), [
    (UPG, "Slot capacity 32 → 48 → 64 → 99; the Water Tank grows 32 → 48 → 64 → 128.", "每格容量 32 → 48 → 64 → 99；水箱 32 → 48 → 64 → 128。")]),
 "jetpack": (("Jetpack", "噴射背包"), ("Hover over walls and cliffs.", "飛越圍牆和懸崖。"), [
    (HOW, "Hold Space in mid-air to climb up to 24 blocks. The HUD bar shows the remaining energy; it recharges on the ground.", "在空中按住空白鍵最多可爬升 24 格。HUD 的能量條顯示剩餘能量，落地會充能。")]),
 "pulse_wave": (("Pulse Wave", "脈衝波"), ("A shockwave that pushes everything away.", "把周圍東西全部推開的震波。"), [
    (HOW, "Press G (rebindable) to blast nearby creatures and items away. It recharges in 2.5 s; the HUD bar shows READY.", "按 G（可在按鍵設定修改）把附近的生物與物品震開。2.5 秒充能，HUD 的能量條會顯示 READY。")]),
 "emerald_pouch": (("Emerald Coin Pouch", "綠寶石錢包"), ("Your ranch wallet.", "你的牧場錢包。"), [
    (HOW, "Press P to open it, deposit and withdraw emeralds. Market sales and Lucky slime coins go straight in. The balance shows in the top-right corner.", "按 P 開啟，可存入或提領綠寶石。市場收入與幸運史萊姆的錢幣會直接存進去。餘額顯示在右上角。"),
    (USE, "Facilities, upgrades and silo ports are paid from it.", "設施、升級和筒倉埠口都從這裡扣款。")]),
 "zoning_tool": (("Ranch Zoning Wrench", "牧場規劃工具"), ("The tool that builds your whole ranch.", "蓋整座牧場用的工具。"), [
    (HOW, "Right-click to open the ranch menu: build corrals and gardens, add walls, facilities and post devices, or tear them down for a 50% refund.", "右鍵開啟牧場選單：建造畜欄和菜園、加裝圍牆、設施與柱上設備，或拆除並退還 50%。")]),
 "slimepedia": (("Slimepedia", "史萊姆圖鑑"), ("You're reading it!", "你正在看的就是它！"), [
    (HOW, "Right-click to open. Tabs at the top, entries on the left, details on the right. Hover an icon for a quick card; scroll the details with the mouse wheel.", "右鍵開啟。上方是分頁、左邊是項目、右邊是詳細資料。滑鼠停在圖示上會浮出小卡片；用滾輪捲動詳細資料。")]),
}
for t, (name, intro, secs) in TECH.items():
    entry("tech_" + t, intro, secs, name)

# ---------------------------------------------------------------- world
WORLD = {
 "gordo": (("Gordo Slimes", "Gordo 史萊姆"), ("Giant slimes that never move, waiting to be fed.", "一動也不動、等著被餵的巨大史萊姆。"), [
    (WHERE, "Gordo Shrines appear in every biome: the ground sinks around a huge Gordo with a Rainbow Treasure Pod beside it. Plains: Pink, Cotton, Mosaic, Yolky. Forest: Honey, Tabby, Flutter, Hunter, Twin, Sloomber. Mountains: Rock, Crystal, Rad. Desert & badlands: Dervish, Boom, Quantum, Batty, Fire. Jungle: Tangle. Snow: Saber. Coast: Angler, Puddle, Phosphor, Ringtail.",
     "各生態域都有 Gordo 神殿：地面凹陷一圈，中間是巨大的 Gordo，旁邊有彩虹寶藏艙。平原：Pink、Cotton、Mosaic、Yolky。森林：Honey、Tabby、Flutter、Hunter、Twin、Sloomber。山地：Rock、Crystal、Rad。沙漠與惡地：Dervish、Boom、Quantum、Batty、Fire。叢林：Tangle。雪原：Saber。海岸：Angler、Puddle、Phosphor、Ringtail。"),
    (HOW, "Feed it until it bursts (favorite food counts double): Flutter 15, Tangle 25, Pink / Cotton / Phosphor / Saber / Sloomber / Hyper 30, most others 50. It pops into plorts, its favorite toy and accessories. Refill a Puddle Gordo with a water bucket, bottle or the Water Tank.",
     "一直餵直到撐爆（最愛食物算 2 份）：Flutter 15、Tangle 25、Pink／Cotton／Phosphor／Saber／Sloomber／Hyper 30，其他大多 50。爆開會掉出結晶、牠最愛的玩具與飾品。Puddle Gordo 可用水桶、水瓶或水箱補水。"),
    (NOTE, "A Ringtail Gordo turns to stone in sunlight and can't be fed until night or shade.", "環尾 Gordo 白天曬到太陽會石化，要等晚上或陰影下才能餵。")]),
 "gordo_snare": (("Gordo Snare", "Gordo 捕捉器"), ("Bait it and a Gordo turns up.", "放上誘餌就會有 Gordo 出現。"), [
    (HOW, "Place a snare and right-click with any slime food. After 2 minutes it springs: a Gordo that eats that food appears on top and the snare is used up.",
     "放下捕捉器，拿任何史萊姆食物右鍵當誘餌。2 分鐘後觸發：會吃這種食物的 Gordo 出現在上面，捕捉器用完消失。"),
    (UPG, "Novice: only early ranch slimes. Advanced: half the time the food's biggest fan. Master: always the fan if there is one. Advanced and Master with Gilded Ginger lure the Gold Gordo.",
     "初階：只會引來早期牧場史萊姆。進階：一半機率引來最愛這種食物的。大師：有最愛它的就一定是牠。進階與大師用黃金薑當誘餌會引來黃金 Gordo。")]),
 "treasure_pod": (("Rainbow Treasure Pod", "彩虹寶藏艙"), ("A colourful capsule hiding goodies.", "藏著好東西的繽紛膠囊。"), [
    (HOW, "Found beside Gordo Shrines. Open it for a random slime toy and a handful of Honey plorts.", "在 Gordo 神殿旁邊。打開可得一個隨機史萊姆玩具和幾顆蜂蜜結晶。")]),
 "largo": (("Largos", "混種 Largo"), ("Two slimes in one big body.", "兩種史萊姆合成一個大身體。"), [
    (HOW, "When a slime eats another species' plort it grows into a Largo twice the size, with both looks, both diets and both abilities. It makes both kinds of plorts.",
     "史萊姆吃下別種的結晶就會長成 2 倍大的 Largo，同時擁有雙方的外型、食性與能力，也會產出兩種結晶。"),
    (NOTE, "Puddle, Fire, Yolky and the rare slimes can't form Largos. A Largo that eats a third plort becomes the Tarr!", "Puddle、Fire、Yolky 與稀有史萊姆不能混種。Largo 再吃第三種結晶就會變成焦油怪！")]),
 "tarr": (("The Tarr", "焦油怪"), ("A ravenous rainbow goo that eats everything.", "什麼都吃的貪婪彩虹黏液。"), [
    (HOW, "Born when a Largo eats a third kind of plort. It devours slimes and chickens and multiplies.", "當 Largo 吃下第三種結晶時誕生。它會吞掉史萊姆和雞，並不斷繁殖。"),
    (TIP, "Spray it with the Water Tank to destroy it, or shoot it into an Incinerator Space. Corral walls keep it out.", "用水箱噴水就能消滅它，或把它射進焚化空間燒掉。畜欄的牆擋得住它。")]),
 "radiant": (("Radiant Slimes", "★ 光輝史萊姆"), ("Rare shimmering colour variants.", "閃閃發亮的稀有色違變體。"), [
    (HOW, "Every species has a rare Radiant variant with a special colour and sparkles. A ★ marks it in the Vacpack.", "每種史萊姆都有稀有的光輝變體，顏色特殊並帶有閃光。在真空槍裡會標上 ★。"),
    (NOTE, "Largos made from a Radiant slime stay Radiant.", "由光輝史萊姆混成的 Largo 仍然是光輝的。")]),
 "liquid": (("Liquid Slimes", "液態史萊姆"), ("Puddle, Fire and Yolky slimes.", "水窪、火焰、蛋黃史萊姆。"), [
    (HOW, "They have no mouth and show feelings only with their eyes (blushing pink when shy). They don't hop: they slide along like snails, stretching as they go.",
     "牠們沒有嘴巴，只靠眼睛表達情緒（害羞時會臉紅）。牠們不會跳，而是像蝸牛一樣滑行，身體順著前進方向拉長。"),
    (NOTE, "None of them can form Largos. Puddles evaporate out of water; Fire slimes fear it.", "都不能混種。水窪離水會蒸發；火焰怕水。")]),
 "rare": (("Rare Slimes", "稀有史萊姆"), ("Gold, Lucky and Shadow slimes.", "黃金、幸運、暗影史萊姆。"), [
    (HOW, "They can't be vacuumed, the Tarr can't eat them and they never form Largos. They flee or vanish when they notice you, so approach carefully.",
     "牠們吸不進真空槍、焦油怪吃不了、也不會混種。發現你就會逃跑或消失，接近時要小心。"),
    (USE, "Gold: hit it with an item for a Gold plort. Lucky: let it eat meat for emerald coins. Shadow: hand it an item at night for a Shadow plort.", "黃金：用物品打中它得到黃金結晶。幸運：讓它吃肉噴出綠寶石錢幣。暗影：夜裡遞物品給它得到暗影結晶。")]),
 "giant_egg": (("Giant Egg", "巨蛋"), ("A glowing egg laid with a little help from Yolky slimes.", "在蛋黃史萊姆幫忙下產出的發光巨蛋。"), [
    (HOW, "A breeding hen near a Yolky slime sometimes lays one. Crack it while it glows for 5 chicks and 1-3 Yolky plorts; after about 3 minutes it dims and hatches only 1 chick.",
     "能繁殖的母雞靠近蛋黃史萊姆時偶爾會下巨蛋。趁它還在發光時敲開，可得 5 隻小雞和 1～3 顆蛋黃結晶；約 3 分鐘後光芒消失，只孵出 1 隻小雞。")]),
}
for w, (name, intro, secs) in WORLD.items():
    entry("world_" + w, intro, secs, name)

# ---------------------------------------------------------------- guides
GUIDES = {
 "start": (("Getting Started", "新手上路"), ("Your first day as a rancher.", "牧場主的第一天。"), [
    (("1. Catch", "1. 捕捉"), "Equip the Vacpack (V) and vacuum up a few Pink slimes. They eat anything, so they're the perfect first pets.", "裝備真空槍（V），吸幾隻粉紅史萊姆。牠們什麼都吃，是最適合的第一批寵物。"),
    (("2. Build", "2. 建造"), "Use the Ranch Zoning Wrench to build a corral and a garden. Shoot your slimes into the corral.", "用牧場規劃工具蓋一座畜欄和一座菜園，把史萊姆射進畜欄。"),
    (("3. Feed", "3. 餵食"), "Plant veggies or fruit trees and feed the harvest to your slimes. Each meal makes a plort.", "種蔬菜或果樹，把收成餵給史萊姆。每吃一餐就會產一顆結晶。"),
    (("4. Sell", "4. 販賣"), "Shoot plorts into a Plort Market Intake to earn emeralds, then spend them on upgrades.", "把結晶射進結晶市場投入口換綠寶石，再拿去升級。")]),
 "feeding": (("Feeding & Plorts", "餵食與結晶"), ("How slimes eat and what they give back.", "史萊姆怎麼吃、會回報什麼。"), [
    (HOW, "A slime eats food that fits its diet and drops one plort. Its favorite food drops two!", "史萊姆吃下符合食性的食物會掉一顆結晶，吃到最愛的食物會掉兩顆！"),
    (NOTE, "Once full, a slime stops eating until it gets hungry again. Slimes never starve, but hungry ones get agitated.", "吃飽之後要等再次餓了才會吃。史萊姆不會餓死，但肚子餓會變得焦躁。")]),
 "happiness": (("Agitation & Calm", "焦躁與平靜"), ("Keeping your slimes happy.", "讓史萊姆保持開心。"), [
    (HOW, "Hunger, crowding and missing comforts make slimes agitated: they bounce hard, push others and may try to escape.", "飢餓、擁擠和缺少安撫會讓史萊姆焦躁：牠們會用力亂跳、推擠其他史萊姆，甚至想逃跑。"),
    (TIP, "Feed them, give them their favorite toy, add a Music Box and pet them (empty-hand right click).", "餵飽牠們、給牠們最愛的玩具、裝一台音樂盒，再空手右鍵摸摸頭。")]),
 "bonding": (("Pets & Accessories", "寵物與飾品"), ("Make a slime your travel buddy.", "讓史萊姆成為你的旅伴。"), [
    (HOW, "Pet a slime (empty-hand right click) to calm it and raise friendship. At friendship Lv.3, sneak + empty-hand right click toggles companion mode, giving a species-specific travel buff.",
     "空手右鍵摸摸頭可以安撫並提升親密度。親密度 Lv.3 後，蹲下空手右鍵可切換夥伴跟隨模式，獲得物種專屬的旅途增益。"),
    (USE, "Slimes can wear a bow, sunglasses, a mini crown, a flower wreath, a top hat, or a Hydro Bubble that lets Puddles explore on land.", "史萊姆可以戴蝴蝶結、墨鏡、迷你皇冠、花環、紳士帽，或讓水窪能上岸冒險的保濕泡泡。")]),
 "economy": (("Making Money", "賺錢之道"), ("Turn plorts into a fortune.", "把結晶變成財富。"), [
    (HOW, "Each plort has a base price that drifts every day. Selling lots of one kind lowers its price, so spread your sales.", "每種結晶都有每天浮動的基準價。一次賣太多同種會降價，分散販賣比較划算。"),
    (TIP, "Largos make two kinds of plorts per meal stream, and rare plorts (Gold, Shadow) are worth the most.", "Largo 會產兩種結晶，稀有結晶（黃金、暗影）最值錢。")]),
 "controls": (("Controls", "操作按鍵"), ("Every key at a glance.", "所有按鍵一覽。"), [
    (("Vacpack", "真空槍"), "V equip / put away · Wheel pick tank · Alt + wheel next page · Left click shoot · Right click vacuum · Sneak + right click pull a block · G Pulse Wave · Space (in air) Jetpack.",
     "V 裝備／收起 · 滾輪 選槽 · Alt + 滾輪 翻頁 · 左鍵 發射 · 右鍵 吸取 · 蹲下 + 右鍵 吸方塊 · G 脈衝波 · 空中按住空白鍵 噴射背包。"),
    (("Ranch", "牧場"), "P Emerald Pouch · Right click with the Zoning Wrench: ranch menu · Empty-hand right click: pet a slime · Sneak + empty-hand right click: companion mode.",
     "P 綠寶石錢包 · 手持規劃工具右鍵：牧場選單 · 空手右鍵：摸摸頭 · 蹲下 + 空手右鍵：夥伴模式。")]),
}
for gid, (name, intro, secs) in GUIDES.items():
    entry("guide_" + gid, intro, secs, name)


# ---------------------------------------------------------------- merge
def merge(fn, new):
    p = LANG / fn
    d = json.loads(p.read_text(encoding="utf-8"))
    d = {k: v for k, v in d.items() if not k.startswith("pedia.mcslime.")}
    d.update(new)
    p.write_text(json.dumps(d, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return len(d)


assert set(EN) == set(ZH), set(EN) ^ set(ZH)
print("pedia keys:", len(EN), "en total:", merge("en_us.json", EN), "zh total:", merge("zh_tw.json", ZH))
