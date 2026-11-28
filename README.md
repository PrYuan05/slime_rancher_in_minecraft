# Slime Rancher in Minecraft (`mcslime`)

A **Minecraft 26.3 (NeoForge)** mod bringing the charm, ranching loop, adorable slimes, and deep pet-raising experience of *Slime Rancher 2* into Minecraft!

## Key Features (Phase 1 Vertical Slice)
- **Adorable Cube-Slimes**: Pink Slime, Honey Slime, and Puddle Slime rendered in a glossy rounded-cube *Cube Slimes* aesthetic with squash-and-stretch physics, dynamic facial expressions, 3D species features, and rare **Radiant (★)** shiny variants using SR2's Shuffle Bag guarantee!
- **Universal Largo, Gordo & Tarr Foundation**:
  - Feed a Pink Slime a Honey Plort (or vice versa) to create a **Pink-Honey Largo** with dual features, combined diets, and 4x plort output on favorite foods!
  - Feed giant **Gordo Slimes** until they POP for rewards.
  - **The Tarr** (no block griefing, defeated by water, toggleable off in config for cozy play!).
- **Deep Pet Bonding & Companion Mode**:
  - Slimes never starve to death; pet them with an empty hand to reduce agitation and raise **Friendship (Lv.1–5)**.
  - Equip cute **Fashion Accessories** (Ribbon Bow, Sunglasses, Mini Crown, Flower Crown, Top Hat, and **Hydro Bubble** so Puddle Slimes can adventure on dry land!).
  - Toggle **Companion Follow Mode** at Friendship Lv.3+ for species-specific mini-buffs!
- **Full 4+1 Vacpack**: Early craftable with Copper, Iron, Glass, and Redstone; 4 independent vacuum slots + dedicated Water Tank slot, upgradeable at the Refinery.
- **Create-Style Dynamic Zoning Ranch Devices**: Free-form Minecraft building enhanced with a **Ranch Zoning Wrench** that resizes upgradeable device zones (Lv.1–3): Sprinkler, Nutrient Soil, Air Net Projector, Plort Collector (hopper/chest compatible), Auto-Feeder, Slime Music Box, and Solar Shield.
- **Villager Floating Plort Market + Emerald Coin Pouch + Interactive Refinery**:
  - Sell plorts to matching Vanilla Villager professions (Librarian/Cleric → Pink, Farmer → Honey, Fisherman → Puddle) at daily fluctuating prices.
  - Earnings go into your **Emerald Coin Pouch UI** with 1:1 lossless withdrawal/deposit of Vanilla Emeralds.
  - Spend both **Refinery stored plorts** and **Emerald Pouch coins** to craft upgrades, toys, and accessories!
- **SR2 Crops, Hanging Fruit Trees & Chickens**: Pogofruit & Mint Mango hanging fruit trees (regrow after harvest/vac), Ranch Carrot & Water Lettuce multi-drop crops, and Hen Hen + Roostro automatic Chickadoo breeding.
- **Vanilla-Block Rainbow Island Biomes**: **Rainbow Fields** (`mcslime:rainbow_fields`) and **Starlight Strand** (`mcslime:starlight_strand`) plus compatible Overworld spawning and Rainbow Treasure Pods!

## Planning & Design Docs
- [Slime Rancher 2 Complete Slime Compendium](docs/SLIME_COMPENDIUM.md)
- [Master Mod Design Blueprint (GDD)](docs/MOD_DESIGN_BLUEPRINT.md)

## Building & Verification
Requires **Java 25** (Minecraft 26.3 / NeoForge 26.3.0.118).
```bash
./gradlew test
./gradlew build
./gradlew runGameTestServer
```
