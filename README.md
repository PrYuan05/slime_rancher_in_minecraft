# Slime Rancher in Minecraft (`mcslime`)

A **Minecraft 26.3 (NeoForge 26.3.0.118 · Java 25)** mod bringing the ranching loop, slimes, gadgets, economy, and exploration of *Slime Rancher 1 & 2* into Minecraft!

## Key Features (Current State)
- **28 Pure Slime Species + Universal Largo, Gordo, Tarr & Radiant**:
  - Includes all core SR2 slimes (Pink, Cotton, Tabby, Phosphor, Rock, Angler, Honey, Puddle, Batty, Flutter, Ringtail, Boom, Crystal, Hunter, Fire, Dervish, Tangle, Saber, Yolky, Twin, Sloomber, Shadow, Hyper, Gold, Lucky) plus 3 SR1 favorites (Rad, Quantum, Mosaic).
  - Universal dynamic **Largo Slimes** (including Feral Largo & Feral Hunter Largo), giant **Gordo Slimes** (species-accurate feed goals, 7 biome shrines, Novice/Advanced/Master Gordo Snares, Gold Gordo), configurable **The Tarr** (toggleable off for Cozy Mode), and **Radiant (★)** shiny variants via Shuffle Bag.
- **Full 4+1 Vacpack**:
  - Vacuum & shoot slimes, plorts, crops, fruit, and chickens; extract directly from Silos, Plort Collectors, and Harvesters; plant directly into Nutrient Soil and Garden Domes; includes Tank Booster (Lv.0–3), Water Tank, Jetpack, Pulse Wave, and Companion Whistle.
- **Free-Form Ranch Plots & Automation Devices**:
  - Polygon/circle **Corrals** (stepped walls, Air Net, Solar Shield, Auto-Feeder, Plort Collector, Music Box), **Gardens** (Nutrient Soil, Sprinkler, Scareslime, Harvester, 9×9 Rail + Dome), **Coops** (Spring Grass, Vitamizer, Elder Collector), **Ponds**, **Incinerator Spaces** (1–16 Ash Layers), **Silos** (1–4 ports, NeoForge `Capabilities.Item.BLOCK` hopper/pipe support), and a **3×3×3 Multiblock Refinery**.
- **Full SR2 Crops, Chickens, 25 Toys & Plort Economy**:
  - 8 hanging fruit trees, 8 veggie crops, Moondew Nectar, full SR2 chicken breeds + Yolky Giant Eggs, 25 favorite slime toys with unique hit sounds, floating **Plort Market** (board, price signs, village stall, daily volatility), **Emerald Pouch**, and **Slimepedia**.
- **Audio & Localization**:
  - 201 registered sound events (100% matched `.ogg` coverage) and 1,252 `en_us` / `zh_tw` translation keys with 100% parity.

## Documentation (Single Source of Truth)
- **MC 26.3 Modding Handbook (Up-to-date Technical Guide)**: [docs/MC_26_3_NEOFORGE_MODDING_HANDBOOK.md](docs/MC_26_3_NEOFORGE_MODDING_HANDBOOK.md)
- **Project Audit, Solutions & M1–M4 Roadmap**: [docs/PROJECT_AUDIT_AND_ROADMAP.md](docs/PROJECT_AUDIT_AND_ROADMAP.md)
- **Slime Compendium (28 Species Reference)**: [docs/SLIME_COMPENDIUM.md](docs/SLIME_COMPENDIUM.md)
- **Content Expansion SOP**: [docs/EXPANSION_HANDBOOK.md](docs/EXPANSION_HANDBOOK.md)

## Building & Verification
Requires **Java 25** (Minecraft `26.3` / NeoForge `26.3.0.118`).
```bash
./gradlew test
./gradlew build
./gradlew runGameTestServer
```
