package com.pryuan.mcslime.slimepedia;

import java.util.List;

/**
 * Structured entries for the portable in-game Slimepedia book.
 * Entries unlock dynamically as players discover or vac new slimes, foods, and systems.
 */
public final class SlimepediaEntryCatalog {
    public record Entry(
            String id,
            String category,
            String title,
            String subtitle,
            List<String> lines
    ) {}

    private static final List<Entry> ENTRIES = List.of(
            new Entry("basics_vacpack", "Ranching", "真空槍 (Vacpack)", "核心捕獲與互動工具", List.of(
                    "• 獨立 4 格吸儲槽 + 1 格水箱槽（需於精煉廠解鎖水箱）。",
                    "• 長按右鍵吸取史萊姆、結晶、蔬果、雞隻與樹上成熟果實。",
                    "• 按發射鍵（預設 R 或潛行左鍵）噴射出目前槽位內容。",
                    "• 用銅錠、鐵錠、玻璃、紅石於工作台即可合成初階 Mk.I！"
            )),
            new Entry("slime_pink", "Slimes", "粉紅史萊姆 (Pink Slime)", "全雜食｜最愛玩具：海灘球", List.of(
                    "• 生態域：彩虹原野、原版平原與繁花森林。",
                    "• 飲食：嚴格 SR2 全雜食（蔬果肉皆可，無最愛食物）。",
                    "• 收購村民：圖書管理員 / 牧師（萬用鍊金與研究基材）。",
                    "• 夥伴 Buff：開朗拾荒（幸運加持與擴大周圍物品拾取半徑）。"
            )),
            new Entry("slime_honey", "Slimes", "蜂蜜史萊姆 (Honey Slime)", "水果限定｜最愛：薄荷芒果｜玩具：嗡嗡蜂", List.of(
                    "• 生態域：星光海岸、繁花森林與櫻花林。",
                    "• 特性：蜂蜜結晶散發香甜氣味，會強烈吸引附近其他史萊姆！",
                    "• 收購村民：農夫（頂級甜蜜釀造與養蜂素材）。",
                    "• 夥伴 Buff：甜蜜滋養（緩慢補充飽食度，伴你安心探險）。"
            )),
            new Entry("slime_puddle", "Slimes", "水窪史萊姆 (Puddle Slime)", "淡水限定｜玩具：小黃鴨｜不可混種", List.of(
                    "• 生態域：星光海岸淡水池、河流與繁茂洞穴水池。",
                    "• 特性：極度害羞！附近 >3 隻史萊姆會臉紅拒產；放「小黃鴨」可放寬到 4 隻！",
                    "• 離水會蒸發！替牠戴上「保濕泡泡」飾品即可安心帶上陸地冒險！",
                    "• 收購村民：漁夫（頂級純水化合物 H2Ohhhhh）。"
            )),
            new Entry("slime_largo_tarr", "Special", "混種 Largo 與焦油怪", "雙倍產出與牧場警戒", List.of(
                    "• 純種史萊姆吃下別種結晶會膨脹為 2 倍大的 Largo 混種。",
                    "• Largo 兼具雙方外觀、食性，餵任一方最愛食物一次掉 4 顆結晶！",
                    "• 若混種再吃下第 3 種結晶會突變為「焦油怪」（可用水箱噴水消滅）。",
                    "• 想輕鬆養寵物可在設定檔關閉 enableTarr 開啟休閒模式！"
            )),
            new Entry("slime_radiant", "Special", "★ 光輝史萊姆 (Radiant)", "超稀有色違夥伴", List.of(
                    "• 每種可飼養史萊姆皆有稀有的「★ 光輝」色違變體與星光特效。",
                    "• 採用 SR2 保底抽樣（Shuffle Bag），探索夠久必定能邂逅！",
                    "• 光輝史萊姆混種後仍會保留專屬光輝配色！"
            )),
            new Entry("pet_bonding", "Ranching", "深度寵物養成與飾品", "摸頭、親密度與跟隨冒險", List.of(
                    "• 史萊姆永遠不會餓死！空手右鍵「摸摸頭」可降焦躁並提升親密度。",
                    "• 親密度達 Lv.3 後，潛行＋空手右鍵即可切換「夥伴跟隨模式」！",
                    "• 可佩戴蝴蝶結、墨鏡、迷你皇冠、花環、紳士帽與水窪專用「保濕泡泡」。"
            )),
            new Entry("ranch_devices", "Ranching", "動態圈選牧場設備", "Create 風格自由範圍升級", List.of(
                    "• 自由用原版方塊蓋牧場，再以「牧場範圍圈選扳手」框選設備作用區！",
                    "• 支援灑水器、營養土、空氣網投影柱、結晶收集器、自動餵食器與音樂盒。",
                    "• Lv.1 (7×7) → Lv.2 (11×11) → Lv.3 (15×15) 隨等級擴大範圍並解鎖智慧能力！"
            )),
            new Entry("economy_refinery", "Economy", "村民浮動市場 × 錢袋 × 精煉廠", "完整經濟與科技循環", List.of(
                    "• 持結晶右鍵對應職業村民即可依當日浮動價出售，收益自動存入「綠寶石錢袋」。",
                    "• 開啟綠寶石錢袋 UI 可隨時 1:1 提領實體原版綠寶石或存錢！",
                    "• 大型精煉廠支援真空槍直接射入結晶，製造科技同時消耗精煉素材＋錢袋綠寶石！"
            ))
    );

    private SlimepediaEntryCatalog() {}

    public static List<Entry> getAll() {
        return ENTRIES;
    }
}
