# Plort Market (Slime Rancher 2)

- 來源：https://slimerancher.fandom.com/wiki/Plort_Market_(Slime_Rancher_2)（版本 123724）
- 遊戲：Slime Rancher 2
- wiki 分類：Economy, Facilities, Gameplay Mechanics, Slime Rancher 2

> 文字內容取自 Slime Rancher Wiki (Fandom)，授權 CC BY-SA 3.0，轉用請註明來源；遊戲圖像版權屬 Monomi Park。

This article is about plort prices. For the plorts themselves, see: Plorts

For the gadget which functions as a mobile Plort Market, see: Market Link (Slime Rancher 2)

[Plort Market]

The **Plort Market** is a building located in The Conservatory. As the name suggests, it is a facility for selling plorts earned from ranching slimes. It is the main method of earning Newbucks.

The prices of plorts fluctuate daily, and the change always occurs at midnight in-game time.

## Slimepedia entry

*The plort market is a network of buyers and sellers of plorts across the galaxy. Ranchers use plort market machines on their ranch to send plorts to the market for sale. Ranchers are paid immediately when depositing plorts at the plort's current market value.*

## Algorithm

The market calculates the prices for each type of plort during reset at midnight. The game considers a few main factors to get a final target: the plort's Base Value, the plort's Full Saturation, the plort's Current Saturation, and two layers of Noise (randomness).

A plort types' Current Saturation is a value unique to each 'type' of plort that increases when you sell a plort, for example if you sell two plorts the corresponding saturation value will increase by two. This value **does not** **have a limit**. Every market reset, or at midnight, that saturation value will **decrease by 25%**. For example, if during day 1 you sell 20 pink plorts total, your saturation value would be 20 during the price calculation of the next market reset at midnight. After midnight, your pink plort saturation would be 15 at the beginning of day 2. If during day 1 you sold 1000 pink plorts, your saturation would be 1000, and it would take until day 13 for the Plort's selling value to increase (ignoring Noise), where the current saturation is lower than the full saturation of the pink plort at 31.68/40.

Our two Noise factors, the global Noise and plort-specific Noises, have set amplitudes (set to 30% and 40% respectively), and are what causes a plort's value to increase or decrease randomly.

## Plort Values

This table shows the in-game values for the base prices and the amount of plorts it takes to reach the maximum saturation.

| Plort | Base Price | Full Saturation |
|---|---|---|
| [PlortPinkSR2](plort_market_sr2_plort_values_plort_pink_sr2.png)**Pink** | 7 | 50 |
| [PlortCottonSR2](plort_market_sr2_plort_values_plort_cotton_sr2.png)**Cotton** | 12 | 40 |
| [PlortPhosphorSR2](plort_market_sr2_plort_values_plort_phosphor_sr2.png)**Phosphor** | 12 | 40 |
| [PlortTabbySR2](plort_market_sr2_plort_values_plort_tabby_sr2.png)**Tabby** | 12 | 40 |
| [PlortRockSR2](plort_market_sr2_plort_values_plort_rock_sr2.png)**Rock** | 15 | 30 |
| [PlortAnglerSR2](plort_market_sr2_plort_values_plort_angler_sr2.png)**Angler** | 15 | 30 |
| [PlortHoneySR2](plort_market_sr2_plort_values_plort_honey_sr2.png)**Honey** | 15 | 30 |
| [PlortBattySR2](plort_market_sr2_plort_values_plort_batty_sr2.png)**Batty** | 15 | 30 |
| [PlortBoomSR2](plort_market_sr2_plort_values_plort_boom_sr2.png)**Boom** | 18 | 20 |
| [PlortHunterSR2](plort_market_sr2_plort_values_plort_hunter_sr2.png)**Hunter** | 15 | 20 |
| [PlortCrystalSR2](plort_market_sr2_plort_values_plort_crystal_sr2.png)**Crystal** | 18 | 20 |
| [PlortFlutterSR2](plort_market_sr2_plort_values_plort_flutter_sr2.png)**Flutter** | 15 | 20 |
| [PlortFireSR2](plort_market_sr2_plort_values_plort_fire_sr2.png)**Fire** | 20 | 20 |
| [PlortPuddleSR2](plort_market_sr2_plort_values_plort_puddle_sr2.png)**Puddle** | 20 | 20 |
| [PlortRingtailSR2](plort_market_sr2_plort_values_plort_ringtail_sr2.png)**Ringtail** | 20 | 15 |
| [SaberPlortSR2](plort_market_sr2_plort_values_saber_plort_sr2.png)**Saber** | 22 | 15 |
| [PlortYolkySR2](plort_market_sr2_plort_values_plort_yolky_sr2.png)**Yolky** | 28 | 15 |
| [PlortGoldSR2](plort_market_sr2_plort_values_plort_gold_sr2.png)**Gold** | 200 | 50000 |
| [IconPlortDervish](plort_market_sr2_plort_values_icon_plort_dervish.png)**Dervish** | 25 | 15 |
| [IconPlortTangle](plort_market_sr2_plort_values_icon_plort_tangle.png)**Tangle** | 25 | 15 |
| [PlortTwinSR2](plort_market_sr2_plort_values_plort_twin_sr2.png)**Twin** | 29 | 15 |
| [PlortSloomberSR2](plort_market_sr2_plort_values_plort_sloomber_sr2.png)**Sloomber** | 29 | 15 |
| [Hyper Plort](plort_market_sr2_plort_values_hyper_plort.png)**Hyper** | 27 | 15 |
| [PlortShadowSR2](plort_market_sr2_plort_values_plort_shadow_sr2.png)**Shadow** | 30 | 15 |
| [PlortPrismaSR2](plort_market_sr2_plort_values_plort_prisma_sr2.png)**Prisma** | 32 | 15 |

## Gallery

- The plort market in game. (As of 1.3.0 version)

1. ↑ [1] approximation of the formula

## 圖片清單

| 本機檔名 | 尺寸 | 說明 (caption) | 來源段落 | wiki 原檔名 |
|---|---|---|---|---|
| [plort_market_sr2_plort_values_plort_pink_sr2.png](plort_market_sr2_plort_values_plort_pink_sr2.png) | 1024x1024 | PlortPinkSR2 | Plort Values | [PlortPinkSR2.png](https://slimerancher.fandom.com/wiki/File:PlortPinkSR2.png) |
| [plort_market_sr2_plort_values_plort_cotton_sr2.png](plort_market_sr2_plort_values_plort_cotton_sr2.png) | 1024x1024 | PlortCottonSR2 | Plort Values | [PlortCottonSR2.png](https://slimerancher.fandom.com/wiki/File:PlortCottonSR2.png) |
| [plort_market_sr2_plort_values_plort_phosphor_sr2.png](plort_market_sr2_plort_values_plort_phosphor_sr2.png) | 1024x1024 | PlortPhosphorSR2 | Plort Values | [PlortPhosphorSR2.png](https://slimerancher.fandom.com/wiki/File:PlortPhosphorSR2.png) |
| [plort_market_sr2_plort_values_plort_tabby_sr2.png](plort_market_sr2_plort_values_plort_tabby_sr2.png) | 1024x1024 | PlortTabbySR2 | Plort Values | [PlortTabbySR2.png](https://slimerancher.fandom.com/wiki/File:PlortTabbySR2.png) |
| [plort_market_sr2_plort_values_plort_rock_sr2.png](plort_market_sr2_plort_values_plort_rock_sr2.png) | 1024x1024 | PlortRockSR2 | Plort Values | [PlortRockSR2.png](https://slimerancher.fandom.com/wiki/File:PlortRockSR2.png) |
| [plort_market_sr2_plort_values_plort_angler_sr2.png](plort_market_sr2_plort_values_plort_angler_sr2.png) | 1024x1024 | PlortAnglerSR2 | Plort Values | [PlortAnglerSR2.png](https://slimerancher.fandom.com/wiki/File:PlortAnglerSR2.png) |
| [plort_market_sr2_plort_values_plort_honey_sr2.png](plort_market_sr2_plort_values_plort_honey_sr2.png) | 1024x1024 | PlortHoneySR2 | Plort Values | [PlortHoneySR2.png](https://slimerancher.fandom.com/wiki/File:PlortHoneySR2.png) |
| [plort_market_sr2_plort_values_plort_batty_sr2.png](plort_market_sr2_plort_values_plort_batty_sr2.png) | 1024x1024 | PlortBattySR2 | Plort Values | [PlortBattySR2.png](https://slimerancher.fandom.com/wiki/File:PlortBattySR2.png) |
| [plort_market_sr2_plort_values_plort_boom_sr2.png](plort_market_sr2_plort_values_plort_boom_sr2.png) | 1024x1024 | PlortBoomSR2 | Plort Values | [PlortBoomSR2.png](https://slimerancher.fandom.com/wiki/File:PlortBoomSR2.png) |
| [plort_market_sr2_plort_values_plort_hunter_sr2.png](plort_market_sr2_plort_values_plort_hunter_sr2.png) | 1024x1024 | PlortHunterSR2 | Plort Values | [PlortHunterSR2.png](https://slimerancher.fandom.com/wiki/File:PlortHunterSR2.png) |
| [plort_market_sr2_plort_values_plort_crystal_sr2.png](plort_market_sr2_plort_values_plort_crystal_sr2.png) | 1024x1024 | PlortCrystalSR2 | Plort Values | [PlortCrystalSR2.png](https://slimerancher.fandom.com/wiki/File:PlortCrystalSR2.png) |
| [plort_market_sr2_plort_values_plort_flutter_sr2.png](plort_market_sr2_plort_values_plort_flutter_sr2.png) | 1024x1024 | PlortFlutterSR2 | Plort Values | [PlortFlutterSR2.png](https://slimerancher.fandom.com/wiki/File:PlortFlutterSR2.png) |
| [plort_market_sr2_plort_values_plort_fire_sr2.png](plort_market_sr2_plort_values_plort_fire_sr2.png) | 1024x1024 | PlortFireSR2 | Plort Values | [PlortFireSR2.png](https://slimerancher.fandom.com/wiki/File:PlortFireSR2.png) |
| [plort_market_sr2_plort_values_plort_puddle_sr2.png](plort_market_sr2_plort_values_plort_puddle_sr2.png) | 1024x1024 | PlortPuddleSR2 | Plort Values | [PlortPuddleSR2.png](https://slimerancher.fandom.com/wiki/File:PlortPuddleSR2.png) |
| [plort_market_sr2_plort_values_plort_ringtail_sr2.png](plort_market_sr2_plort_values_plort_ringtail_sr2.png) | 1024x1024 | PlortRingtailSR2 | Plort Values | [PlortRingtailSR2.png](https://slimerancher.fandom.com/wiki/File:PlortRingtailSR2.png) |
| [plort_market_sr2_plort_values_saber_plort_sr2.png](plort_market_sr2_plort_values_saber_plort_sr2.png) | 1024x1024 | SaberPlortSR2 | Plort Values | [SaberPlortSR2.png](https://slimerancher.fandom.com/wiki/File:SaberPlortSR2.png) |
| [plort_market_sr2_plort_values_plort_yolky_sr2.png](plort_market_sr2_plort_values_plort_yolky_sr2.png) | 1024x1024 | PlortYolkySR2 | Plort Values | [PlortYolkySR2.png](https://slimerancher.fandom.com/wiki/File:PlortYolkySR2.png) |
| [plort_market_sr2_plort_values_plort_gold_sr2.png](plort_market_sr2_plort_values_plort_gold_sr2.png) | 1024x1024 | PlortGoldSR2 | Plort Values | [PlortGoldSR2.png](https://slimerancher.fandom.com/wiki/File:PlortGoldSR2.png) |
| [plort_market_sr2_plort_values_icon_plort_dervish.png](plort_market_sr2_plort_values_icon_plort_dervish.png) | 1024x1024 | IconPlortDervish | Plort Values | [IconPlortDervish.png](https://slimerancher.fandom.com/wiki/File:IconPlortDervish.png) |
| [plort_market_sr2_plort_values_icon_plort_tangle.png](plort_market_sr2_plort_values_icon_plort_tangle.png) | 1024x1024 | IconPlortTangle | Plort Values | [IconPlortTangle.png](https://slimerancher.fandom.com/wiki/File:IconPlortTangle.png) |
| [plort_market_sr2_plort_values_plort_twin_sr2.png](plort_market_sr2_plort_values_plort_twin_sr2.png) | 1024x1024 | PlortTwinSR2 | Plort Values | [PlortTwinSR2.png](https://slimerancher.fandom.com/wiki/File:PlortTwinSR2.png) |
| [plort_market_sr2_plort_values_plort_sloomber_sr2.png](plort_market_sr2_plort_values_plort_sloomber_sr2.png) | 1024x1024 | PlortSloomberSR2 | Plort Values | [PlortSloomberSR2.png](https://slimerancher.fandom.com/wiki/File:PlortSloomberSR2.png) |
| [plort_market_sr2_plort_values_hyper_plort.png](plort_market_sr2_plort_values_hyper_plort.png) | 1024x1024 | Hyper Plort | Plort Values | [PlortHyperSR2.png](https://slimerancher.fandom.com/wiki/File:PlortHyperSR2.png) |
| [plort_market_sr2_plort_values_plort_shadow_sr2.png](plort_market_sr2_plort_values_plort_shadow_sr2.png) | 1024x1024 | PlortShadowSR2 | Plort Values | [PlortShadowSR2.png](https://slimerancher.fandom.com/wiki/File:PlortShadowSR2.png) |
| [plort_market_sr2_plort_values_plort_prisma_sr2.png](plort_market_sr2_plort_values_plort_prisma_sr2.png) | 1024x1024 | PlortPrismaSR2 | Plort Values | [PlortPrismaSR2.png](https://slimerancher.fandom.com/wiki/File:PlortPrismaSR2.png) |
- ⚠ 未下載成功：Plort_Market.png
- ⚠ 未下載成功：SR2PlortMarket.png
