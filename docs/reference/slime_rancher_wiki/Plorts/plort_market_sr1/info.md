# Plort Market (Slime Rancher)

- 來源：https://slimerancher.fandom.com/wiki/Plort_Market_(Slime_Rancher)（版本 119852）
- 遊戲：Slime Rancher 1
- wiki 分類：Economy, Facilities, Gameplay Mechanics, The Ranch, Slime Rancher

> 文字內容取自 Slime Rancher Wiki (Fandom)，授權 CC BY-SA 3.0，轉用請註明來源；遊戲圖像版權屬 Monomi Park。

> *Feed slimes. Collect plorts. Get paid.* — the **Slimepedia**

*This article is about plort prices. For the plorts themselves, see: Plorts*<br> *For the gadget which functions as a mobile Plort Market, see: Market Link*

[PlortMarketSP1]

The **Plort Market** is a building located next to the Ranch House. As the name suggests, it is a facility for selling plorts earned from ranching slimes. It is the main method of earning Newbucks.

The prices of plorts fluctuate daily, and the change always occurs at midnight in-game time.

Once the Mochi's Extra Mile passive effect has been unlocked, plorts have a 5% chance to award double its stated monetary value.

## Slimepedia entry

*The plort market is a network of buyers and sellers of plorts across the galaxy. Ranchers use plort market machines on their ranch to send plorts to the market for sale. Ranchers are paid immediately when depositing plorts at the plort's current market value.*

*Plort market values fluctuate and some of the more savvy ranchers will hoard certain plorts for days when sale prices are high, especially rare plorts.*

## Algorithm

[PlortMarketSP2]

Market prices are adjusted every day according to a noise (randomness) function. An individual *plort's* price can change ±30% from its base price; in addition to that, the entire market is also affected by another ±30%. Thus, the total random deviation of a plort's price can theoretically be from 49% to 169% of its base price (though, in practice, the constraints of the used source of randomness actually put the limit at 50% to 167%).

Selling plorts will cause them to drop in value. Each plort sold goes "on the market" and contributes to its market volume. The larger the market volume, the lower the price; in the worst case, when the volume is at or above the maximum, the price is halved.

**Examples:**

- Selling 40 or more Pink Plorts will cause them to roughly halve in value
- Selling 15 Rock Plorts will cause their value to drop by roughly 25%
- Selling 10000 Rock Plorts will cause their value to halve, and stay halved for about 20 days (10000 × 75%20 ≅ 30)
- Selling any number of Gold Plorts will not affect their value significantly, because of the very high volume cap.

Every day, the volume is reduced by 25% of its previous value. Initially (on Day 1), the volume is at 50% of its maximum.

## Plort Values

*This table showcases an extensive list of plort values currently in the game.*

| Plort | Plort Prices Newbucks |  |  |  |  | Max. Volume<br>before half price drop |
|---|---|---|---|---|---|---|
|  | **Base** | **Default** | **Minimum** | **Medium** | **Maximum** |  |
| [Pink Slime](plort_market_sr1_plort_values_plort_pink.png) | 7 | 10 | 4 | 10-18 | 23 | [Pink Slime](plort_market_sr1_plort_values_plort_pink.png) × 40 |
| [Rock Slime](plort_market_sr1_plort_values_plort_rock.png) | 15 | 22 | 8 | 21-39 | 50 | [Rock Slime](plort_market_sr1_plort_values_plort_rock.png) × 30 |
| [Phosphor Slime](plort_market_sr1_plort_values_plort_phosphor.png) | 15 | 22 | 8 | 21-39 | 49 | [Phosphor Slime](plort_market_sr1_plort_values_plort_phosphor.png) × 30 |
| [Tabby Slime](plort_market_sr1_plort_values_plort_tabby.png) | 15 | 22 | 8 | 21-39 | 50 | [Tabby Slime](plort_market_sr1_plort_values_plort_tabby.png) × 30 |
| [Rad Slime](plort_market_sr1_plort_values_plort_rad.png) | 30 | 45 | 15 | 42-78 | 99 | [Rad Slime](plort_market_sr1_plort_values_plort_rad.png) × 20 |
| [Honey Slime](plort_market_sr1_plort_values_plort_honey.png) | 30 | 45 | 15 | 42-78 | 98 | [Honey Slime](plort_market_sr1_plort_values_plort_honey.png) × 20 |
| [Boom Slime](plort_market_sr1_plort_values_plort_boom.png) | 30 | 45 | 15 | 42-78 | 98 | [Boom Slime](plort_market_sr1_plort_values_plort_boom.png) × 20 |
| [Puddle Slime] | 30 | 45 | 15 | 42-78 | 99 | [Puddle Slime] × 20 |
| [Fire Slime](plort_market_sr1_plort_values_plort_fire.png) | 30 | 45 | 15 | 42-78 | 99 | [Fire Slime](plort_market_sr1_plort_values_plort_fire.png) × 20 |
| [Crystal Slime](plort_market_sr1_plort_values_plort_crystal.png) | 40 | 60 | 21 | 56-104 | 132 | [Crystal Slime](plort_market_sr1_plort_values_plort_crystal.png) × 15 |
| [Quantum Slime](plort_market_sr1_plort_values_plort_quantum.png) | 40 | 60 | 21 | 56-104 | 130 | [Quantum Slime](plort_market_sr1_plort_values_plort_quantum.png) × 15 |
| [Dervish Slime](plort_market_sr1_plort_values_plort_dervish.png) | 50 | 75 | 26 | 70-130 | 164 | [Dervish Slime](plort_market_sr1_plort_values_plort_dervish.png) × 12 |
| [Hunter Slime](plort_market_sr1_plort_values_plort_hunter.png) | 40 | 60 | 20 | 56-104 | 132 | [Hunter Slime](plort_market_sr1_plort_values_plort_hunter.png) × 15 |
| [Mosaic Slime](plort_market_sr1_plort_values_plort_mosaic.png) | 50 | 75 | 26 | 70-130 | 165 | [Mosaic Slime](plort_market_sr1_plort_values_plort_mosaic.png) × 12 |
| [Tangle Slime] | 50 | 75 | 25 | 70-130 | 167 | [Tangle Slime] × 12 |
| [Saber Slime](plort_market_sr1_plort_values_plort_saber.png) | 40 | 60 | 20 | 56-104 | 134 | [Saber Slime](plort_market_sr1_plort_values_plort_saber.png) × 15 |
| [Gold Slime](plort_market_sr1_plort_values_plort_gold.png) | 200 | 300 | 102 | 280-520 | 658 | [Gold Slime](plort_market_sr1_plort_values_plort_gold.png) × 50000 |

A market price predictor is available, which can predict market prices from your save file, although it does not account for market volume (example results).

Base prices are values in the code used to determine the value of the plort. Default prices are day 1 prices where the RNG multipliers amount to 1x, or the prices you'd see in rush mode.

## Unsellable

*The following plorts exist in the game but can not be sold on the Plort Market.*

| [PlortQUICKSILVER]**Quicksilver Plort** | **Quicksilver Plort** *Quicksilver Plorts are traded to Mochi Miles' Range Exchange at Mochi's Manor.* <br><br> **Price:** 200Newbucks are received for every 10; effectively making them 20Newbucks per plort. |
|---|---|

## Upgrades

| [MochisExtraMileSP]**Mochi's Extra Mile** | **First trade: *Mochi's Extra Mile*** *This passive effect will randomly double a plort's value when depositing plorts at the Plort Market.*<br> **Price:** 150 Quicksilver Plorts required to unlock this upgrade.<br><br>*Note: This effect also applies to plorts sold by Drones.* |
|---|---|

## Rush Mode

Main article: Rush Mode

[RushPlortMarket]

In Rush Mode, all plorts are sold at their default price without any fluctuation in the market or resetting at midnight.

Collecting 25 of any given plort will grant a bonus to improve your score, thus multiplying the amount of Newbucks earned. Selling 25 of every plort will nearly double the profit earned in that run. Saber plorts are not shown on the market, as Ogden's Retreat, and by extension, The Wilds are closed off in this mode.

## Gallery

- Concepts for the Plort Market and Silo
- Plort Market after update 1.1.0
- Old plort market

## 圖片清單

| 本機檔名 | 尺寸 | 說明 (caption) | 來源段落 | wiki 原檔名 |
|---|---|---|---|---|
| [plort_market_sr1_plort_values_plort_pink.png](plort_market_sr1_plort_values_plort_pink.png) | 1024x1024 |  | Plort Values | [PlortPINK.png](https://slimerancher.fandom.com/wiki/File:PlortPINK.png) |
| [plort_market_sr1_plort_values_plort_rock.png](plort_market_sr1_plort_values_plort_rock.png) | 1024x1024 |  | Plort Values | [PlortROCK.png](https://slimerancher.fandom.com/wiki/File:PlortROCK.png) |
| [plort_market_sr1_plort_values_plort_phosphor.png](plort_market_sr1_plort_values_plort_phosphor.png) | 1024x1024 |  | Plort Values | [PlortPHOSPHOR.png](https://slimerancher.fandom.com/wiki/File:PlortPHOSPHOR.png) |
| [plort_market_sr1_plort_values_plort_tabby.png](plort_market_sr1_plort_values_plort_tabby.png) | 1024x1024 |  | Plort Values | [PlortTABBY.png](https://slimerancher.fandom.com/wiki/File:PlortTABBY.png) |
| [plort_market_sr1_plort_values_plort_rad.png](plort_market_sr1_plort_values_plort_rad.png) | 1024x1024 |  | Plort Values | [PlortRAD.png](https://slimerancher.fandom.com/wiki/File:PlortRAD.png) |
| [plort_market_sr1_plort_values_plort_honey.png](plort_market_sr1_plort_values_plort_honey.png) | 1024x1024 |  | Plort Values | [PlortHONEY.png](https://slimerancher.fandom.com/wiki/File:PlortHONEY.png) |
| [plort_market_sr1_plort_values_plort_boom.png](plort_market_sr1_plort_values_plort_boom.png) | 1024x1024 |  | Plort Values | [PlortBOOM.png](https://slimerancher.fandom.com/wiki/File:PlortBOOM.png) |
| [plort_market_sr1_plort_values_plort_fire.png](plort_market_sr1_plort_values_plort_fire.png) | 512x512 |  | Plort Values | [PlortFIRE.png](https://slimerancher.fandom.com/wiki/File:PlortFIRE.png) |
| [plort_market_sr1_plort_values_plort_crystal.png](plort_market_sr1_plort_values_plort_crystal.png) | 512x512 |  | Plort Values | [PlortCRYSTAL.png](https://slimerancher.fandom.com/wiki/File:PlortCRYSTAL.png) |
| [plort_market_sr1_plort_values_plort_quantum.png](plort_market_sr1_plort_values_plort_quantum.png) | 512x512 |  | Plort Values | [PlortQUANTUM.png](https://slimerancher.fandom.com/wiki/File:PlortQUANTUM.png) |
| [plort_market_sr1_plort_values_plort_dervish.png](plort_market_sr1_plort_values_plort_dervish.png) | 512x512 |  | Plort Values | [PlortDERVISH.png](https://slimerancher.fandom.com/wiki/File:PlortDERVISH.png) |
| [plort_market_sr1_plort_values_plort_hunter.png](plort_market_sr1_plort_values_plort_hunter.png) | 512x512 |  | Plort Values | [PlortHUNTER.png](https://slimerancher.fandom.com/wiki/File:PlortHUNTER.png) |
| [plort_market_sr1_plort_values_plort_mosaic.png](plort_market_sr1_plort_values_plort_mosaic.png) | 512x512 |  | Plort Values | [PlortMOSAIC.png](https://slimerancher.fandom.com/wiki/File:PlortMOSAIC.png) |
| [plort_market_sr1_plort_values_plort_saber.png](plort_market_sr1_plort_values_plort_saber.png) | 512x512 |  | Plort Values | [PlortSABER.png](https://slimerancher.fandom.com/wiki/File:PlortSABER.png) |
| [plort_market_sr1_plort_values_plort_gold.png](plort_market_sr1_plort_values_plort_gold.png) | 1024x1024 |  | Plort Values | [PlortGOLD.png](https://slimerancher.fandom.com/wiki/File:PlortGOLD.png) |
- ⚠ 未下載成功：PlortMarketSP1.png
- ⚠ 未下載成功：PlortMarketSP2.png
- ⚠ 未下載成功：PlortPUDDLE.png
- ⚠ 未下載成功：PlortTANGLE.png
- ⚠ 未下載成功：PlortQUICKSILVER.png
- ⚠ 未下載成功：MochisExtraMileSP.png
- ⚠ 未下載成功：RushPlortMarket.jpg
- ⚠ 未下載成功：Modularranch2-620x349.jpg
- ⚠ 未下載成功：PlortMarket.V1.1.0.png
- ⚠ 未下載成功：PlortMarket.png
