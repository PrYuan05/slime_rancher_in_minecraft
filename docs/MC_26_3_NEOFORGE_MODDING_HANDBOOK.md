# Minecraft 26.3 NeoForge 現代模組開發、建模與色彩學實戰手冊

> **版本基準**：Minecraft `26.3` ｜ NeoForge `26.3.0.118` ｜ Java `25` ｜ Gradle `9.2.1` ｜ ModDevGradle `2.0.148` ｜ Mojang Official Mappings (Mojmap)
>
> **編寫原則**：**零過時 API、零冗餘樣板、效能優先、全簽名實測驗證**。本手冊整合 NeoForge 官方 26.1～26.3 文件與遷移指南、本機 `neoforge-26.3.0.118-universal.jar` 實測簽名、Blockbench 官方風格指南、SLYNYRD／Saint11 像素色彩學，以及 `minecraft-texture-crafter` 原版材質實戰規範。

---

## 一、環境基準與「淘汰 API → 26.3 正統寫法」速查表

開發 Minecraft 26.3 NeoForge 模組時，**絕對不要照抄 1.20.1／1.21.1 舊教學**。以下是最常見的過時寫法與 26.3 唯一建議取代方案：

| 領域 | ❌ 過時／已移除寫法（禁止再寫） | ✅ Minecraft 26.3 / NeoForge 26.3 正統寫法 |
| :--- | :--- | :--- |
| **識別碼** | `ResourceLocation` | `net.minecraft.resources.Identifier`（`Identifier.fromNamespaceAndPath(modId, path)`） |
| **物品資料** | `ItemStack#getOrCreateTag()` (NBT) | `DataComponentType<T>`（Java `record` + `Codec` + `StreamCodec`） |
| **方塊／實體存檔** | `CompoundTag` 手動 `putInt`/`getInt` | `ValueOutput` / `ValueInput`（`saveAdditional` / `loadAdditional`、`addAdditionalSaveData` / `readAdditionalSaveData`） |
| **附加資料** | Forge Capabilities 存資料 / `getPersistentData()` | `AttachmentType<T>`（`ValueIOSerializable` 或 `MapCodec` + `.sync(...)`） |
| **世界存檔** | 舊 `SavedData.Factory` + `CompoundTag` | `SavedDataType<T>`（`Identifier` + 建構子 + `Codec`） |
| **跨方塊傳輸** | `IItemHandler` / `Capabilities.ItemHandler.BLOCK` | **Transfer & Transaction API**：`Capabilities.Item.BLOCK`（`ResourceHandler<ItemResource>`）、`Capabilities.Fluid.BLOCK`、`Capabilities.Energy.BLOCK`、`ItemStacksResourceHandler`、`Transaction.openRoot()` |
| **網路封包** | `SimpleChannel` / 雙端寫在同一個事件裡 | `CustomPacketPayload` + `StreamCodec`；伺服端用 `RegisterPayloadHandlersEvent`、**客戶端獨立用 `RegisterClientPayloadHandlersEvent`**；傳送用 `PacketDistributor`（S2C）與 `ClientPacketDistributor`（C2S） |
| **實體／方塊實體渲染** | 直接在 `render()` 讀實體欄位 ＋ `MultiBufferSource` | **`RenderState` + `SubmitNodeCollector` 兩段式管線**（`extractRenderState` 提取狀態 → `submit` 提交渲染節點） |
| **底層圖形與著色器** | `com.mojang.blaze3d.*`、`Tesselator`、`#moj_import`、`PoseStack#mulPose` | `com.mojang.renderpearl.*`、`RenderPipeline`、`OitPipelineSet`（Wavelet OIT）、`#include` + 顯式 `layout(location = N)`、`PoseStack#rotate` / `rotateDegrees` |
| **鍵盤／文字輸入** | `GLFW` 鍵碼、`GLFW.GLFW_KEY_*` | **LWJGL + SDL**：`InputConstants` / `SDLScancode`、`KeyEvent`（`key` 為 scancode）、GUI 焦點變更時呼叫 `Minecraft.getInstance().onTextInputFocusChange(this, focused)` |
| **GUI / HUD** | `GuiGraphics`、`Minecraft.getInstance().screen` | `GuiGraphicsExtractor`、`Minecraft.getInstance().gui.screen()`、`Minecraft.getInstance().gui.hud`、`RegisterGuiLayersEvent` |
| **物品模型定義** | 只有 `models/item/*.json` + `overrides` | **Client Items**（`assets/<modid>/items/<id>.json`）＋ `ItemQuads.split(...)` ＋ `DataComponents.ITEM_MODEL` |
| **模型 DataGen** | `BlockStateProvider` / `ItemModelProvider` | 原版整合的 `ModelProvider`（`BlockModelGenerators` + `ItemModelGenerators`）＋ `GatherDataEvent.Client` |
| **方塊／物品屬性 ID** | `BlockBehaviour.Properties.of()` 不設 ID | 必須設定 `setId(ResourceKey)`，或優先使用 `DeferredRegister.Blocks#registerBlock` / `DeferredRegister.Items#registerItem` 自動注入 |
| **設定檔同步類型** | `ModConfig.Type.COMMON` / `ModConfig.Type.SERVER` | **`ModConfig.Type.LOCAL`**（本地共用）、**`ModConfig.Type.SYNCED`**（伺服端自動同步至客戶端）、`CLIENT`、`STARTUP`（實測 `loader-12.0.17.jar`） |
| **音效事件註冊** | 手動 `new SoundEvent(...)` 裸建 | `DeferredRegister.create(Registries.SOUND_EVENT, modId)` ＋ `SoundEvent.createVariableRangeEvent(Identifier)` ＋ `assets/<modid>/sounds.json` |

---

## 二、核心程式架構（26.3 實測可編譯範本）

### 2.1 專化註冊器（`DeferredRegister`）與自動事件匯流排

NeoForge 提供專化註冊器 `DeferredRegister.Blocks`、`DeferredRegister.Items`、`DeferredRegister.DataComponents`、`DeferredRegister.Entities`，會自動把 `ResourceKey` 塞進 `Properties#setId(...)`，避免手動寫漏導致啟動崩潰。

```java
public final class ModRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MyMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MyMod.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MyMod.MODID);

    // 自動注入 setId，不寫重複的 ResourceKey 樣板
    public static final DeferredBlock<MachineBlock> MACHINE =
            BLOCKS.registerBlock("machine", MachineBlock::new,
                    BlockBehaviour.Properties.of().strength(3.0F).noOcclusion());

    public static final DeferredItem<BlockItem> MACHINE_ITEM =
            ITEMS.registerSimpleBlockItem("machine", MACHINE);
}
```

- **事件匯流排（Event Bus）精簡化**：使用 `@EventBusSubscriber(modid = MyMod.MODID)`（客戶端加上 `value = Dist.CLIENT`），NeoForge 會依事件是否實作 `IModBusEvent` **自動分流**到 Mod Bus 或 `NeoForge.EVENT_BUS`，無需再手寫 `bus = Bus.MOD`。

---

### 2.2 資料持久化四大正統（零原始 NBT）

#### A. 物品資料：`DataComponentType`（不可變 `record`）
```java
public record ChargeData(int energy, boolean active) {
    public static final ChargeData EMPTY = new ChargeData(0, false);

    public static final Codec<ChargeData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("energy").forGetter(ChargeData::energy),
            Codec.BOOL.fieldOf("active").forGetter(ChargeData::active)
    ).apply(inst, ChargeData::new));

    public static final StreamCodec<ByteBuf, ChargeData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChargeData::energy,
            ByteBufCodecs.BOOL, ChargeData::active,
            ChargeData::new
    );
}

public static final Supplier<DataComponentType<ChargeData>> CHARGE =
        COMPONENTS.registerComponentType("charge", b -> b
                .persistent(ChargeData.CODEC)
                .networkSynchronized(ChargeData.STREAM_CODEC));
```
> **重要原則**：Component 值必須不可變（實作 `equals`/`hashCode`，直接用 `record` 最安全）；修改時用 `stack.update(CHARGE, ChargeData.EMPTY, old -> new ChargeData(old.energy() + 10, true))`。只存不傳網路則設 `.networkSynchronized(StreamCodec.unit(ChargeData.EMPTY))`。

#### B. 方塊實體與實體存檔：`ValueInput` / `ValueOutput`
```java
public class MachineBlockEntity extends BlockEntity {
    private int progress;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE.get(), pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        // 支援 Codec 寫入：output.store("mode", Mode.CODEC, this.mode);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        // 支援 Codec 讀取：this.mode = input.read("mode", Mode.CODEC).orElse(Mode.IDLE);
    }
}
```
> **移除副作用**：若方塊破壞時需掉落內容物，覆寫 `BlockEntity#preRemoveSideEffects(BlockPos, BlockState)`，並在方塊端覆寫 `affectNeighborsAfterRemoval` 通知紅石比較器。

#### C. 附加在原版／跨模組物件的資料：`AttachmentType`
```java
public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MyMod.MODID);

public static final Supplier<AttachmentType<Integer>> MANA = ATTACHMENTS.register("mana", () ->
        AttachmentType.builder(() -> 0)
                .serialize(Codec.INT.fieldOf("mana"))
                .sync((holder, to) -> holder == to, ByteBufCodecs.VAR_INT) // 僅同步給本人，省頻寬
                .copyOnDeath()
                .build());
```
> 使用 `hasData(MANA)` 避免無意義觸發預設實例建構；對可變物件（實作 `ValueIOSerializable`）修改內部狀態後，務必手動呼叫 `setChanged()`（BlockEntity）或 `setUnsaved(true)`（Chunk）與 `syncData(TYPE)`。

#### D. 世界／維度級存檔：`SavedDataType`
```java
public class RanchEconomyData extends SavedData {
    public static final SavedDataType<RanchEconomyData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MyMod.MODID, "ranch_economy"),
            RanchEconomyData::new,
            RecordCodecBuilder.create(inst -> inst.group(
                    Codec.INT.fieldOf("day").forGetter(d -> d.day)
            ).apply(inst, RanchEconomyData::new))
    );
    private int day;
    public RanchEconomyData() { this(0); }
    public RanchEconomyData(int day) { this.day = day; }
    public void advanceDay() { this.day++; this.setDirty(); }
}
// 讀取：serverLevel.getDataStorage().computeIfAbsent(RanchEconomyData.TYPE);
```

---

### 2.3 NeoForge 26.3 資源傳輸與交易系統（Transfer & Transaction API）

NeoForge 26.x 已以 **不可變 `Resource` + `ResourceHandler` + `Transaction`** 取代舊版 `IItemHandler`／`IFluidHandler`：
- 能力常數位於 **`Capabilities.Item.BLOCK`**、**`Capabilities.Fluid.BLOCK`**、**`Capabilities.Energy.BLOCK`**（已驗證於 `neoforge-26.3.0.118-universal.jar`）。
- 方塊內建物品容器優先使用 `ItemStacksResourceHandler`，所有跨容器搬移都包在 `try (Transaction tx = Transaction.openRoot())` 內，失敗自動回滾、絕不刷物品：

```java
// 1. BlockEntity 內建儲存
private final ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(5) {
    @Override
    protected void onContentsChanged(int index, ItemStack previousContents) {
        MachineBlockEntity.this.setChanged();
    }
};

// 2. 註冊 Capability（Mod Bus）
@SubscribeEvent
public static void registerCaps(RegisterCapabilitiesEvent event) {
    event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.MACHINE.get(),
            (be, side) -> be.getInventory());
}

// 3. 安全原子傳輸（無刷物品 Bug）
try (Transaction tx = Transaction.openRoot()) {
    int moved = ResourceHandlerUtil.move(fromHandler, toHandler, res -> res.is(Items.APPLE), 8, tx);
    if (moved > 0) {
        tx.commit();
    }
}
```

---

### 2.4 雙端安全網路封包（26.1+ 強制拆分客戶端 Handler）

為了根治多人伺服器載入 `net.minecraft.client.*` 崩潰，NeoForge 將客戶端封包處理獨立為 **`RegisterClientPayloadHandlersEvent`**：

```java
public record SyncActionPayload(int actionId) implements CustomPacketPayload {
    public static final Type<SyncActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(MyMod.MODID, "sync_action"));
    public static final StreamCodec<ByteBuf, SyncActionPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SyncActionPayload::actionId, SyncActionPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

// Common（Mod Bus）：只註冊協議與 Server Handler
@SubscribeEvent
public static void registerPayloads(RegisterPayloadHandlersEvent event) {
    PayloadRegistrar reg = event.registrar("1");
    reg.playToServer(SyncActionPayload.TYPE, SyncActionPayload.STREAM_CODEC, ServerHandlers::handleAction);
    reg.playToClient(SyncUiPayload.TYPE, SyncUiPayload.STREAM_CODEC); // 不在此傳 client handler
}

// Client-Only（Dist.CLIENT, Mod Bus）：只註冊 Client Handler
@SubscribeEvent
public static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
    event.register(SyncUiPayload.TYPE, ClientHandlers::handleUi);
}
```
- **傳送方式**：客戶端 → 伺服端用 `ClientPacketDistributor.sendToServer(payload)`；伺服端 → 客戶端用 `PacketDistributor.sendToPlayer(player, payload)` 或 `PacketDistributor.sendToPlayersTrackingChunk(level, chunkPos, payload)`。
- **重計算卸載**：大型解壓縮或演算法可設 `.executesOn(HandlerThread.NETWORK)` 留在網路執行緒，完成後用 `context.enqueueWork(...)` 回到主執行緒，並務必接 `.exceptionally(...)` 避免吞掉例外。

---

## 三、26.3 現代渲染管線（RenderState、Renderpearl、Client Items）

### 3.1 兩段式渲染管線：`EntityRenderState` + `SubmitNodeCollector`

自 1.21.9～26.3 起，Minecraft 全面淘汰 `MultiBufferSource` 即時繪製，改為 **「抽取（Extract）→ 批次提交（Submit）→ 統一排程（FeatureRenderDispatcher）」**：

1. **`createRenderState()`**：建立可重用的 `EntityRenderState`（或 `BlockEntityRenderState`）。
2. **`extractRenderState(entity, state, partialTick)`**：只把渲染所需的純數值（旋轉、顏色、進度、`ItemStackRenderState`）複製進 `state`，**不要把 `Entity` 參考存進 `state`**。
3. **`submit(state, poseStack, collector, cameraState)`**：透過 `collector.order(n).submitModel(...)` 或 `submitCustomGeometry(...)` 提交，不可在 `submit` 內回頭讀世界或實體。
4. **擴充原版實體免 Mixin**：使用 `RegisterRenderStateModifiersEvent` + `ContextKey<T>`（`state.setRenderData(KEY, val)`）搭配 `EntityRenderersEvent.AddLayers`，即可無侵入掛載外層模型與特效。
5. **NeoForge 原生 JSON 關鍵幀動畫**：可直接放在 `assets/<modid>/neoforge/animations/entity/<path>.json`，在 `EntityModel` 用 `Model.getAnimation(id).get().bake(root)` 烘焙並於 `setupAnim(state)` 套用，免引入沉重第三方動畫庫也能做流暢動畫。

### 3.2 Minecraft 26.3 圖形與輸入關鍵變更（Renderpearl / OIT / SDL）

- **Renderpearl 取代 Blaze3D**：底層 GPU 抽象全移至 `com.mojang.renderpearl.*`（支援 OpenGL 與 Vulkan 雙後端）。`PoseStack#mulPose` 改名 **`PoseStack#rotate`**（並提供 `rotateDegrees`）。
- **著色器 GLSL 規範**：改由 `GlslCompiler`（Shaderc → SPIR-V）編譯，`#moj_import` 改為 **`#include`**，且所有 `in`/`out` 必須顯式宣告 **`layout(location = N)`**。若自訂半透明著色器要支援 26.3 的 **Wavelet OIT（順序無關透明）**，須處理 `OIT_ALPHA_ONLY` / `OIT_ACCUMULATE` 並透過 `OitPipelineSet` 建立三階段管線。
- **ItemQuads 與破壞覆層**：自訂 `ItemModel` 使用預先拆分的 `ItemQuads.split(quads)`（快取成欄位，切勿每幀拆）；破壞裂紋改由 `OrderedSubmitNodeCollector#submitCrumblingOverlay(...)` 提交。
- **Palette Metadata（`.png.mcmeta`）**：26.3 支援在實體貼圖 `.mcmeta` 宣告 `"palette": { "base_palette": "..." }`，透過 `PalettedTextureManager` 動態產生換色變體，免保存數十張重複 PNG。
- **SDL 輸入**：`InputConstants` 改用 SDL Scancode；自訂輸入框 Widget 務必在 `setFocused(boolean)` 呼叫 `Minecraft.getInstance().onTextInputFocusChange(this, focused)`，否則中文 IME 與鍵盤輸入在 SDL 下無法正常啟動。

### 3.3 Client Items（`assets/<modid>/items/<name>.json`）與 `ModelProvider`

不再在 `models/item/*.json` 寫 `overrides`！所有物品的顯示條件（切換手持 3D／GUI 2D、依 `DataComponent` 變換外觀、複合模型、特殊渲染器）統一定義在 `assets/<modid>/items/<name>.json`：
```json
{
  "model": {
    "type": "minecraft:select",
    "property": "minecraft:display_context",
    "cases": [
      { "when": ["gui", "fixed"], "model": { "type": "minecraft:model", "model": "mymod:item/tool_2d" } }
    ],
    "fallback": { "type": "minecraft:model", "model": "mymod:item/tool_3d" }
  }
}
```
使用 `GatherDataEvent.Client` + 原版 `ModelProvider`（`BlockModelGenerators` & `ItemModelGenerators`）一次產出 blockstate、model 與 client item JSON，杜絕手寫拼字錯誤。

---

## 四、高效能模組開發準則（杜絕無效率設計）

```mermaid
flowchart LR
    A["需求分析"] --> B{"需要任意資料或定時邏輯?"}
    B -- 否 --> C["Block + BlockState\n(零記憶體/零 Tick 開銷)"]
    B -- 是 --> D["BlockEntity + 降頻 Tick\n(每 10~20 ticks 執行)"]
    D --> E{"需要客戶端即時顯示?"}
    E -- 靜態外觀 --> F["BlockState 切換模型\n(區塊重繪一次即可)"]
    E -- 動態動畫 --> G["BER + RenderState\n(僅在狀態變化時同步)"]
```

### 4.1 伺服端 TPS 與記憶體紀律
1. **狀態數少（≤ 數百種）絕不用 BlockEntity**：開關、朝向、生長階段、液位全交給 `BlockState`；純靜態方塊不佔區塊載入記憶體，也不參與 Tick 排程。
2. **Tick 必須降頻與分攤（Staggered Ticking）**：在 `BlockEntity.tick` 或 `Entity.tick` 做範圍搜尋（`getEntitiesOfClass`、掃描方塊）時，用 `(level.getGameTime() + pos.asLong()) % 20 == 0` 降頻且錯峰，避免所有機器在同一 tick 同時尖峰卡頓。
3. **禁止在 Tick 內暴力遍歷大體積 `BlockPos`**：掃描半徑儘量 ≤ 4~6 格，改用 `BlockPos.MutableBlockPos` 零配置遍歷，或改由事件（方塊放置／破壞）維護快取清單。
4. **最小化網路同步**：只在值「真的改變」時呼叫 `setChanged()` 與 `sendBlockUpdated(...)`；同步玩家個人資料時加上 `(holder, to) -> holder == to` 過濾，不廣播給無關玩家。
5. **客戶端不信任原則**：伺服端處理所有 `playToServer` 封包時必須驗證距離（`distanceToSqr`）、物品持有、冷卻與權限，且避免在封包內傳送龐大 JSON／字串（改傳整數 enum／Registry ID）。

### 4.2 客戶端 FPS 與 GC 紀律
1. **渲染路徑零配置（Zero-Allocation per Frame）**：`extractRenderState` 與 `submit` 每秒執行 60～240 次——**嚴禁在每幀內 `new HashMap`、`new ArrayList`、`String.format`、`Identifier.fromNamespaceAndPath`、重建 `BakedQuad` 或讀取檔案**。所有 `Identifier`、`RenderType`、`ItemQuads`、`VoxelShape` 都必須宣告為 `static final` 或於建構期快取。
2. **非必要不用 BER**：只要能用靜態方塊模型（JSON + `BlockState`）表現的就不寫 `BlockEntityRenderer`（BER 每幀都提交繪製，而靜態方塊會被烘焙進 Chunk Mesh 一次畫完）。
3. **零 Mixin 優先策略**：優先使用 NeoForge Event Bus、`RegisterRenderStateModifiersEvent`、`ModifyDefaultComponentsEvent`、`BiomeModifier`、`DataPackRegistry`。零 Mixin 能大幅降低與 Sodium／Iris／Vulkan 後端的相容性炸彈。

---

## 五、Minecraft 3D 建模實戰規範（Blockbench）

整合 **Blockbench Official Minecraft Style Guide** 與 Java Edition 效能實務：

### 5.1 幾何精簡與原版輪廓美學
- **低 Element 數量原則（Element Count）**：**模型定義整體輪廓，貼圖負責表面細節**。不要用 30 個小方塊硬堆出浮雕花紋——能用貼圖表達的就不要加 cube，每多一個 element 就多 12 個三角形繪製成本。
- **斜面用旋轉，不用階梯**：斜坡、屋頂、尖牙優先旋轉單一 cube（Java 方塊模型支援單軸 `-45° / -22.5° / 0° / 22.5° / 45°`），避免用階梯狀堆疊破壞原版俐落感；同時避免用大量微角度旋轉硬湊「偽光滑圓球」（在 Minecraft 風格中，圓柱／球體通常化約為單一或極少數方塊，如木桶、南瓜、燈籠）。
- **善用 2D 透明平面（Planes）**：葉片、花瓣、觸角、羽毛、耳朵、鐵鍊等細薄結構，使用單一 0 厚度平面搭配透明像素，比多個微小 1×1 方塊更輕量且更貼合原版。
- **比例與可讀性（Size & Proportions）**：1 方塊 = $16 \times 16 \times 16\text{ px}$ = $1\text{ m}^3$（1 像素 = $6.25\text{ cm}$）。極小物體（如蜜蜂、蝴蝶、果實）以「辨識度」優先於真實物理比例；與玩家互動的機器／工具則需對齊史蒂夫偏寬厚的體型比例。

### 5.2 UV 映射、Mixels 禁令與方塊效能最佳化
- **嚴禁 Mixels（混解析度）**：全模型維持一致的像素密度（1 Blockbench 單位 = 1 貼圖像素）。嚴禁把貼圖拉大或縮放 cube 造成有的面像素很大、有的面像素很小（僅外層裝飾衣甲可極微幅 `inflate` $0.25 \sim 0.5$）。
- **UV 鐵律**：
  - 每面貼圖用 Blockbench **Auto UV** 與 **Snap UV to Pixels** 防止拉伸模糊。
  - **UV 嚴格落在 `[0, 16]` 區間內**：超出範圍在 Blockbench 可能顯示透明，進遊戲卻會採樣到方塊圖集（Atlas）裡隔壁貼圖的像素造成破圖。
  - **貼圖尺寸一律為 2 的次方**（16、32、64、128）：哪怕只有一張非 2 次方貼圖（如 21×21），都會拖累整個方塊圖集的 mipmap 等級，導致遠景全地圖閃爍。
- **方塊模型必做兩項效能最佳化**：
  1. **設定 `cullface`**：凡是貼齊方塊六個外邊界（`0` 或 `16`）的完整實心面，在 Blockbench UV 分頁設定對應的 `cullface`（`north/south/east/west/up/down`），被鄰接不透明方塊遮住時自動不渲染。
  2. **刪除不可見內面 & 防 Z-Fighting**：包在模型內部永遠看不到的面直接刪除（透明／不匯出）；兩片重疊的面至少錯開 `0.01~0.02` 單位，防止遠距離深度緩衝閃爍（Z-Fighting）。

### 5.3 實體模型（Modded Entity）與骨骼階層
- **Box UV 展開規則**：一個 `w × h × d` 方塊由 `(u, v)` 自動展開為「上／下」與「右／正／左／背」兩排，North（`-Z`）為正面（臉部朝向）。
- **關節樞軸（Pivot Point）**：將每個 `PartDefinition`（頭、四肢、翅膀、尾巴）的 Pivot 精準放在旋轉關節中心，而非方塊幾何中心，擺動動畫才不會脫臼。
- **匯出與動畫**：在 Blockbench 選擇 **Modded Entity** 格式，匯出 Java `LayerDefinition`；動畫則搭配 NeoForge JSON 動畫格式（`neoforge/animations/entity/`）或程式化 `setupAnim(state)` 驅動。

---

## 六、Minecraft 像素色彩學與材質繪製全書（自我補充整合版）

本章融合了 **`minecraft-texture-crafter` Skill**（Step 0 Material Brief、Watt、Plantkillable、ArtsByKev、Cotufa + Jappa 18 項檢核、雙層色階、深色材質專項、生物量測）與聯網研讀的 **SLYNYRD（Mondo 色盤設計法）**、**Saint11 / Pedro Medeiros（Pixel Grimoire 色彩理論）**、**Blockbench Style Guide**，建立完整且無死角的材質設計方法論。

### 6.1 繪製前第零步：材質本質卡（Material Brief）
動筆前先確定四件事，絕不盲目調色或只改原版顏色：
1. **定位與環境氛圍**：所屬生態域與環境光色溫（決定共通暗部 Shared Dark）。
2. **物理表面與反光策略**：高反光金屬／晶體（高對比＋斜向高光條）、啞光岩石／沉積岩（窄跨度柔和像素簇）、有機／木／布（溫潤纖維漸層）、自發光（80% 低飽和底 + 20% 高飽和焦點）。
3. **現實物質參照**：指定 1～2 種真實礦物／生物結構（例：頁岩用水平薄層劈理，而非圓形鵝卵石）。
4. **原版結構基準（Vanilla Anchor）**：對照 Minecraft 26.3 原版同類貼圖的色數、$\Delta\text{Lum}$ 與微紋理密度。

### 6.2 HSB/HSV 進階色彩學：視覺明度、色相偏移與 SLYNYRD 曲線

1. **黃金定律：明度決定結構，色相決定氛圍**
   - 轉成黑白灰階（Grayscale Test）後依然能一眼辨識立體結構與邊界，明度配置才算過關。
   - **視覺明度補償（Perceptual Luminosity Compensation，Saint11）**：即使 HSV 的 $V$ 相同，**藍／紫在人眼裡看起來比黃／青暗得多**。建構跨色相色盤時必須用感知亮度（Luminance）或灰階檢視補償，不可只看數值 $V$。
   - **拒絕純黑 `#000000` 與純白 `#FFFFFF`**，也避免使用 $S = 100\%$ 刺眼純色（大面積建議 $S \le 85\% \sim 90\%$）。

2. **色相偏移（Hue Shifting）與非線性 S/B 曲線（Watt + SLYNYRD）**
   - 禁止只加白加黑的「直線漸層（Straight Ramp）」，否則材質會顯得灰死、髒濁。
   - **標準受光偏移**：
     - **亮部（往暖）**：相對固有色往黃／橘偏移 $\Delta H \approx +10^\circ \sim +20^\circ$，$V\uparrow$、$S\downarrow$（高光洗白防燒眼）。
     - **暗部（往冷）**：相對固有色往藍／紫（紅系往深紅紫）偏移 $\Delta H \approx 15^\circ \sim 30^\circ$，$V\downarrow$；$S$ 依材質調整（金屬／寶石升高、啞光岩石持平或微升）。
   - **SLYNYRD 弧線與 X 型曲線（進階色盤調律）**：
     - 飽和度 $S$ 在兩端步幅大、中段峰值處步幅小（呈現圓弧），明度 $V$ 越接近頂端步幅越小，才能讓每一階的「視覺對比間距」均勻。
     - 若希望陰影鮮明濃郁（寶石、卡通果凍、魔法晶體），可讓 $S$ 隨 $V$ 下降持續上升（與 $V$ 形成 **X 型交叉曲線**）。
   - **跨色階統一模組色盤（Mondo 思路）**：先做一條完美的 7～9 階色相偏移主色帶，再以 $45^\circ$ 間隔旋轉整組色帶並複製一組降飽和自然灰階，最後讓不同材質的暗部收斂至相近的 **共通暗部（Shared Dark）**。因為色相彼此偏移銜接，取色時既能橫向也能斜向借色，全模組美術風格會自然高度統一。

3. **色彩相對性與配色方案（Saint11）**
   - **冷暖對立造就真實光感**：暖陽光配冷天光陰影（或夜幕冷月光配暖燭火反光），即使陰影只是低飽和冷紫灰，在暖光對比下人眼就會強烈感受到「藍色陰影」。
   - **鄰近色（Analogous）**適合自然方塊與地形；**互補色（Complementary）**適合核心道具與稀有礦物，但必須遵守 **80% 低飽和基底 + 20% 高飽和焦點**，不可五五平分互搶視線。
   - **低飽和中間調橋接（Cotufa）**：在暗部與亮部之間插入降飽和過渡色，讓色彩既有深度又不刺眼。

### 6.3 四大材質類型的專屬數值與拓撲規則

| 維度 | 物品（Items） | 方塊（Blocks，反 AI 平塗） | 深色／黑系材質（$\overline{\text{Lum}} \le 0.25$） | 生物貼圖（Entities） |
| :--- | :--- | :--- | :--- | :--- |
| **光源策略** | **左上角光源**（左亮右暗） | **左上角光源**（每顆像素簇皆左上亮、右下暗） | 同左，但亮部不硬往黃偏（防發泥感） | **遊戲自動依面向打光**；貼圖只畫極淡上亮下暗（≤ 0.10）＋ 接縫陰影 |
| **色數與架構** | 每材質 **4～7 色**（高對比） | **雙層色階 5～8 色**：4～5 結構主色 ＋ **1～3 微紋理緩衝副色** | 允許至 8～9 色；用 **絕對彩度 $C$** 取代極暗區失真的 HSV $S$ | 整張 **10～40 色**（中位數約 17），每材質 **3～5 色** |
| **明度跨度與階距** | 相鄰 $\Delta V \ge 8\% \sim 15\%$；總 $\Delta\text{Lum} \approx 0.35 \sim 0.65$ | 啞光岩總 $\Delta\text{Lum} \approx 0.18 \sim 0.38$；微紋理副色 $\Delta V \approx 2.5\% \sim 6\%$ | 總 $\Delta\text{Lum} \approx 0.11 \sim 0.29$；**70/20/10 暗部主導**（高光 ≤ 10% 面積） | 柔和過渡為主（約 70%～85% 相鄰邊界 $\Delta\text{Lum} < 0.10$） |
| **外框規範** | **1 px 選擇性外框（Sel-Out）**：受光側亮一階、角對角相接、**禁 L 形 2×2 雙角**、尖角破框 | 無外框；**逐階緩衝橋接**（深縫旁必貼 1 px 次暗緩衝，禁最亮直撞最暗） | 同左；可選四大深色色相模型（冷灰→冷淵／冷亮→暖褐→暗紅紫 S 曲線／濃彩暗色／幽匿螢光） | **無外框**（靠模型幾何與遊戲打光分面） |
| **反平塗與顆粒** | 2～6 px 像素簇；材質專屬高光（金屬長條、寶石刻面、木紋短條） | **最大單色 ≤ 40%～50%**；消除 $\ge 4 \times 5$ 平塗死區；相鄰紋理變化率 ≥ 45%；**禁孤兒雜點** | 75% 面積壓在暗部但不平塗死黑 | 允許單點亮斑（原版孤兒中位數 ~15%）；最大單色 ≤ 35% |
| **幾何／平鋪拓撲** | 手持沿 $y = 15 - x$（1:1 階梯）；一般物品置中 12～14 px 留白 1～2 px | **環面無縫**（`(x%16, y%16)`）；禁 >4 px 筆直邊界；木板 4 列、磚錯縫 50%、礦石外圈留 1～2 px 原石 | 視石材家族對應原版 5 種磚骨與切製／雕紋五件套 | **Box UV 跨面銜接**：斑紋與毛流須跨面連貫；寒帶靠加毛部件而非整張塗藍 |

### 6.4 像素著色四大禁忌診斷（Blockbench Style Guide + Saint11）

1. **Banding（階梯帶狀／貼邊陰影）**：色階沿輪廓呈等寬平行線或 1:1 貼齊對角階梯排列，會讓像素格線刺眼暴露並毀掉立體感。解法：用大小錯落、有體積感的 **像素簇（Clusters）** 取代等寬描邊。
2. **Pillow Shading（枕頭式著色）**：無視光源方向，從外圍最暗往中心同心圓一圈圈變亮，讓物體像充氣塑膠枕頭。解法：嚴格鎖定光源方向（物品／方塊為左上角），依 3D 曲率決定明暗交界線。
3. **Pancake Shading（煎餅式著色）**：只把左半塗亮、右半塗暗，完全忽略表面凹凸與結構分面。解法：先畫出立體次結構單元（石塊、木板、肌肉分組），再逐一施光。
4. **過度抖動與隨機噪點（Over-Dithering & Noise）**：大面積使用 1×1 棋盤格（Checkerboard）或隨機灑單像素點，在 $16 \times 16$ 貼圖裡會嚴重髒化畫面；寧可用 1 個微差中間調色塊做自然緩衝，也不要濫用棋盤抖動。

### 6.5 工程級工作流與自動化檢核
1. **3×3 無縫繪製法（ArtsByKev / Blockbench）**：在 Blockbench 建立共用同一張 UV 的 $3 \times 3$ 方塊陣列（或開啟 2D 編輯器 Tiled View），在「只有 2～3 個主色」的草稿階段就先檢查平鋪與網格效應，確認無重複斑點與十字縫後，再細化微紋理與光影。
2. **自動化 18 項品質把關**：
   - 方塊／物品／工具／礦石：`inspect_vanilla_texture.py <png> --kind <item|handheld|block|planks|bricks|chiseled|ore>`（自動驗證灰階跨度、色相偏移、零純黑白、孤兒像素、單色佔比、柔和過渡率與 $3 \times 3$／$4 \times 4$ 預覽）。
   - 生物貼圖：`inspect_mob_texture.py <png> --ref <原版生物>`（驗證色數、最大單色、柔和度與輪廓保護）。

### 6.6 自訂模型 3D 斷面與跨面連續性檢查（強制把關）
繪製任何自訂 3D 模型（設施、多面方塊、圓柱、圖集、實體）的貼圖與 UV 時，必須通過三層斷面連貫性檢核，杜絕「頂面與側面各自畫一套不連貫紋理」的硬切感：
1. **上下左右環面無縫（Torus Wrap Check）**：量測每個平鋪區塊的 `col 0 ↔ col 15`（左右）與 `row 0 ↔ row 15`（上下）接縫跳變，其相對於貼圖內部相鄰對比度的**接縫比（`seam_err / inner_neighbor_err`）須 $\le 1.25\times$**；原石／石磚圖塊須跨邊橋接，禁止把深縫直切在邊界。
2. **頂面 ↔ 側面、側面 ↔ 側面 90° 摺線連貫（Cross-Face Crease Continuity）**：
   - **貼圖層**：相鄰的頂面與側面必須共享同一原版基準貼圖（如 Minecraft 26.3 Client JAR 提取的 `cobblestone.png`）或同一套 3D 連續座標／環面結構場，確保四條共邊像素差趨近於 `0`。
   - **UV 映射層**：程式碼繪製的多面體（如 `CorralZoneRenderer.obox`、`IncineratorRenderer.box`）**嚴禁**以未錨定的世界 Y（`y0..y1`）切斷側面上緣，也**嚴禁**以負號反轉（`-s`）錯位共邊；四個側面必須依**3D 展開紙盒（Cube-Net Unfold）**規則，沿共用摺線逐像素延續頂面的 `u`/`v` 座標（`dqRaw` 支援雙向 `s`/`t`）。
3. **展開圖視覺驗證（3D Seam Audit Sheet）**：貼圖生成腳本須自動輸出「$3\times 3$ 頂面平鋪 ＋ $3\times 3$ 側面平鋪 ＋ 十字展開 3D Cube-Net 檢核圖」（例如 `docs/art_spec_v7/facilities/seam_audit_sheet.png`），先以數值斷言與肉眼確認四條 90° 摺線零斷層，再進遊戲實機截圖驗收。

---

## 七、音效系統與外部音訊轉檔管線

### 7.1 `SoundEvent` 註冊與 `sounds.json` 紀律
- **統一使用 `DeferredRegister<SoundEvent>`**：
  ```java
  public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
          DeferredRegister.create(Registries.SOUND_EVENT, MyMod.MODID);

  public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_JUMP =
          SOUND_EVENTS.register("slime_jump",
                  () -> SoundEvent.createVariableRangeEvent(MyMod.id("slime_jump")));
  ```
- **`assets/<modid>/sounds.json` 零缺檔原則**：每一個註冊的 `SoundEvent` 都必須在 `sounds.json` 有對應條目，且每個 `sounds[]` 指向的 `.ogg` 必須真實存在於 `assets/<modid>/sounds/` 下。建議在單元測試或 CI 加入自動化檢查（比對 `McSlimeSounds` 常數 ↔ `sounds.json` ↔ `.ogg` 檔案 100% 齊全）。
- **`SoundSource` 分流正確**：史萊姆與生物走 `SoundSource.NEUTRAL` / `HOSTILE`、玩家工具與吸塵槍走 `SoundSource.PLAYERS`、牧場機器走 `SoundSource.BLOCKS`、環境與天氣走 `SoundSource.AMBIENT` / `WEATHER`，避免玩家調小某個音量滑桿時無效。

### 7.2 實體／環境循環音效防重疊模式（Anti-Overlap）
- **嚴禁在 `Entity.tick()` 內每隔 N tick 直接 `playSound(...)` 播放長音檔或環境音**：這會造成多段音效同時疊加、突兀重啟或距離外仍爆音。
- **正統做法**：使用客戶端專屬的 `AbstractTickableSoundInstance`（`looping = true`），並以 `Map<Integer, MyLoopSound>`（鍵為 `entity.getId()`）做單例去重：
  - 檢查 `soundManager.isActive(existing)`：若已在播放就只更新座標與音量（依距離平滑衰減／淡入淡出），絕不重複 `play(...)`。
  - 當實體被移除、死亡或超出聽覺半徑時呼叫 `stop()` 並清除快取條目。

### 7.3 外部音訊（如 `sr2_resource/_SFX_Export`）轉譯為 Minecraft OGG 規格
- **格式**：OGG Vorbis（`.ogg`），取樣率 `44100 Hz`（或 `48000 Hz`）。
- **聲道規則**：
  - 3D 空間定位音效（生物叫聲、機器、掉落物）**必須為單聲道（Mono, `-ac 1`）**——立體聲 OGG 在 Minecraft OpenAL 裡不會做 3D 空間衰減，會聽起來像貼著耳朵放。
  - 僅純 UI 點擊音、背景音樂（`stream: true`）可使用立體聲（Stereo）。
- **音量正規化與防爆音**：轉換時用 FFmpeg 做響度正規化（如 `-af "loudnorm=I=-16:TP=-1.5:LRA=11"`）並檢查頭尾零點淡入淡出（`afade` 10–30 ms），避免循環接縫產生「啪」聲（Pop/Click）。

---

## 八、現代 Worldgen 與生態域相容架構

### 8.1 鐵律：嚴禁覆寫原版 `world_preset/normal.json`
- **反模式**：把整個原版 `data/minecraft/worldgen/world_preset/normal.json`（動輒 >1.5 MB）複製出來並塞入自訂生態域。
- **致命缺點**：
  1. **與所有其他主世界生態域模組互斥**（Biomes O' Plenty、Terralith、Oh The Biomes We've Gone 等只要順序不同就會互相蓋掉）。
  2. **跨版本極度脆弱**：只要 Minecraft 微調原版大陸性／氣候參數，整份 1.5 MB JSON 就會過時或破壞原版生態域分布。

### 8.2 三條正統相容路徑決策樹

```mermaid
flowchart TD
    Q1{"要加入的新內容是什麼?"} -->|"生怪 / 植物 / 礦物 / 結構\n放進既有生態域"| A["NeoForge BiomeModifier\n(data/<modid>/neoforge/biome_modifier/)\n零衝突、純資料包"]
    Q1 -->|"全新的主世界自訂生態域"| Q2{"希望獨立世界還是融入主世界?"}
    Q2 -->|"融入主世界\n且與其他模組共存"| B["TerraBlender 軟依賴\n(Region API 分配權重)\n多模組和平共存"]
    Q2 -->|"完整掌控地形/天空/天氣\n零外部依賴"| C["自訂獨立維度\n(dimension + dimension_type)\n透過傳送門進出"]
```

- **優先順序**：
  1. 若只需在原版生態域生成史萊姆、野果樹、野生蔬菜與神殿結構，一律用 **`BiomeModifier`**（`neoforge:add_spawns`、`neoforge:add_features`）與標準 `worldgen/structure_set/`。
  2. 若要新增多個專屬生態域（如 Rainbow Fields、Starlight Strand、Ember Valley、Powderfall Bluffs、Grey Labyrinth），採用 **TerraBlender 26.3（`maven.modrinth:terrablender:Vmc9zVfq`）** 的 `Region`（`RegionType.OVERWORLD`）＋ **`MaterialRuleManager.addRules(...)`**（注意：MC 26.3 已將舊版 `SurfaceRules` / `SurfaceRuleManager` 更名為 **`net.minecraft.world.level.levelgen.material.MaterialRules`** 與 **`terrablender.api.MaterialRuleManager`**）。

### 8.3 TerraBlender ＋ Terralith/BOP 聯調與 Worldgen 長期糾錯 SOP
為避免世界生成模組最常見的三類致命隱患，專案強制執行三道長期防線：
1. **防線 1（JUnit 靜態防呆）**：每次修改任一生態域 JSON，必須跑完 `M3WorldgenAndResourcesTest`：
   - 嚴禁出現 `data/minecraft/worldgen/world_preset/normal.json` 覆寫。
   - **Feature 拓撲 DAG 無循環檢核**：所有同維度生態域的 11 個生成步驟內，共用 feature（例如 `ore_diamond` 永遠在 `ore_lapis` 之前，`mcslime:wild_*` 一律按字母序排列）絕對不可出現反序循環，否則區塊生成必觸發 `FeatureSorter` 崩潰。
   - 每個在 `biome/*.json` 引用的 `mcslime:*` placed_feature 與 feature 檔案必須 100% 存在。
2. **防線 2（GameTest 實機防線）**：`testBiomesRegistered` 於 `runGameTestServer` 驗證全部 5 大生態域已載入 `Registries.BIOME`、TerraBlender `overworld_region` 已註冊、`MaterialRules` 可正常建構，且 `ResourceNodePatchFeature` 可實機放置充能節點。
3. **防線 3（視覺與聯調抽樣 SOP）**：開新世界後依序測試 `/mcslime island rainbow_fields`、`starlight_strand`、`ember_valley`、`powderfall_bluffs`、`grey_labyrinth`，對照雲端 `slime_rancher_wiki`（`1mUMCrj5rkDWmY2MS2ZdHFo_Dt3-EU6po`）貼圖與本機 `Locations/` 檢查：
   - 地表 `MaterialRules` 必須帶 `waterBlockCheck(-1, 0)` 保護水底，陡坡用 `steep()` 露出原版岩／冰層（Terralith 手法）。
   - 與 Terralith / Biomes O' Plenty 並存時，若生態域過密可調降 `RainbowIslandRegion.DEFAULT_WEIGHT`（預設 `4` → `2`）。

---

## 九、DataGen 自動化管線與漸進遷移

### 9.1 MC 26.3 DataGen 正統架構
- Minecraft 26.3 / NeoForge 26.3 已將資料生成收斂至 **`GatherDataEvent.Client`**，並在 `build.gradle` 透過 `runs.data { clientData() }` 執行，輸出至 `src/generated/resources/`。
- 核心 Provider 組合：
  - **模型與方塊狀態**：原版整合的 `ModelProvider`（覆寫 `registerModels(BlockModelGenerators, ItemModelGenerators)`，取代已移除的舊版 `BlockStateProvider` / `ItemModelProvider`）。
  - **戰利品表**：`LootTableProvider`（`BlockLootSubProvider`、`EntityLootSubProvider`）。
  - **合成配方**：`RecipeProvider.Runner`（26.3 配方與解鎖條件）。
  - **標籤與語系**：`BlockTagsProvider`、`ItemTagsProvider`、`LanguageProvider`（可輸出基準 `en_us`，或搭配雙語校驗測試保證 `zh_tw` 鍵值 100% 齊全）。

### 9.2 大型既有專案的「漸進遷移」策略
當專案已存在數百份手寫 JSON 時，**不要一次停工全部重寫**，應採用雙軌漸進規則：
1. **新內容強制 DataGen**：自啟動 DataGen 起，所有新增的方塊、物品、戰利品表、配方與標籤一律走 `src/generated/resources/`。
2. **舊內容遇改即遷**：只有當某個舊方塊／物品需要修改模型、配方或掉落物時，才順手遷入 DataGen 並刪除 `src/main/resources/` 對應舊檔（避免同路徑衝突）。
3. **防衝突守則**：`build.gradle` 中 `src/generated/resources` 與 `src/main/resources` 不可同時存在同名 JSON，CI／測試可加一道重複路徑檢查。

---

## 十、測試工程與除錯工具隔離

### 10.1 雙層自動化測試金字塔
| 測試層級 | 執行指令 | 適用對象 | 執行速度 |
| :--- | :--- | :--- | :--- |
| **JUnit 5 單元測試**（`src/test/java/`） | `./gradlew test` | 純邏輯演算法（經濟波動公式、吸槍物理計算、Shuffle Bag、Codec／序列化回環、配方與語系鍵值不變量、音效檔案完整性） | 極快（數秒） |
| **NeoForge GameTest**（`gametest/`） | `./gradlew runGameTestServer` | 真實世界互動（方塊實體、圍欄物理、史萊姆 AI／進食／Largo／Tarr、筒倉 Capability、焚化爐灰燼層、同步設定） | 中等（數十秒） |

### 10.2 除錯與截圖工具隔離紀律
- **禁止將大型開發專用截圖／審核腳本直接編譯進正式版 JAR**：例如數千行的自動化截圖腳本（`StageCaptureHelper`）若留在 `src/main/java` 並掛載於 `ClientTickEvent`，不僅膨脹 JAR 體積，還可能在玩家環境引入意外狀態。
- **正統做法**：
  - 在 `build.gradle` 建立獨立的 `devClient`（或 `test`）`sourceSet`，僅於 `runs.client` 開發啟動時加入 classpath，正式 `jar` 任務完全排除；或在過渡期以 `System.getProperty("modid.devHarness") != null` 條件註冊 listener，不在一般玩家執行期註冊 `ClientTickEvent`。

---

## 十一、外部資產參考與 SR2 資源轉譯規範

當開發致敬或改編專案（如本機備有 `sr2_resource/` 拆包參考與 Wiki 壓縮庫）時，必須嚴守「**參考不重發、風格原版化、倉庫不膨脹**」三大紀律：

1. **版權與合規邊界**：
   - 原始遊戲拆包檔（`sr2_resource/`、Wiki zip）僅作為**設計規格、比例、配色、生態數據與音效結構的開發參考**。
   - **嚴禁**將原遊戲高解析度貼圖、商業 3D Mesh 或未授權素材直接打包進公開發行的 Mod JAR；所有進入 `src/main/resources/assets/` 的貼圖皆須依 §5–§6 規範重新繪製為 16×16 原版像素風格。
2. **Git 倉庫衛生**：
   - `sr2_resource/`、`.texture_backups/`、大型審查拼圖與暫存檔必須列入 `.gitignore`，避免 Git 歷史膨脹數 GB。
3. **跨來源資料對齊（SSOT）**：
   - 數值規格（如最愛食物、Gordo 進食門檻、生態域分布、21 種資源配方）優先以本機解壓的 `docs/reference/slime_rancher_wiki/` 為準，並與程式常數（如 `SlimeSpecies`）透過單元測試交叉核對。

---

## 十二、防過時維護與 AI 協作單一事實來源（SSOT）規範

技術文件最常見的死法是「寫完第一版後，程式碼往前跑了 50 個 commit，文件還停在 Phase 1」。要讓本指南與專案文件**永遠不過時**，強制執行以下三條機制：

### 12.1 任何 MC / NeoForge 升級必跑的 `javap` 實測查核
不要憑記憶或網路舊文猜測 API——直接對本機 Gradle 快取裡的真實 JAR 驗簽：
```powershell
# 1. 找到本機 Gradle Java 25 的 javap.exe
$javap = Get-ChildItem "$env:USERPROFILE\.gradle\jdks" -Recurse -Filter "javap.exe" | Select-Object -First 1 -ExpandProperty FullName

# 2. 查核 NeoForge Loader / ModConfig 等關鍵簽名
$loaderJar = Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Recurse -Filter "loader-*.jar" | Select-Object -First 1 -ExpandProperty FullName
& $javap -cp $loaderJar 'net.neoforged.fml.config.ModConfig$Type'

# 3. 查核 NeoForge Universal JAR 的事件或 API 簽名
$nfJar = Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Recurse -Filter "neoforge-26.3*-universal.jar" | Select-Object -First 1 -ExpandProperty FullName
& $javap -cp $nfJar 'net.neoforged.neoforge.data.event.GatherDataEvent$Client'
```
只要確認簽名有變，立刻更新本手冊 §1 的「淘汰 API → 正統寫法」速查表與頂部版本基準標頭。

### 12.2 文件分層治理（單一事實來源 SSOT）
| 文件層級 | 定位 | 變更頻率 | 規則 |
| :--- | :--- | :--- | :--- |
| **通用技術手冊**（本文件） | MC 26.3 NeoForge 程式／音效／Worldgen／DataGen／建模／色彩標準 | 隨 MC/NeoForge 改版或新增規範更新 | 零過時 API、所有簽名須 `javap` 或編譯實測 |
| **專案診斷與路線圖**（`PROJECT_AUDIT_AND_ROADMAP.md`） | 本專案唯一現況、技術債方案與 M1–M4 待辦清單 | 每完成一個里程碑同步更新 | 取代分散的多份 TODO／進度檔 |
| **歷史設計藍圖**（如 `MOD_DESIGN_BLUEPRINT.md`） | 初期構想與歷史紀錄 | 歸檔凍結 | 頂部必須加 `> [!WARNING]` 歸檔標頭，指向最新 SSOT |

### 12.3 AI / 多人協作交付檢核（Pre-Commit Gate）
每次完成功能或重構，必須同時滿足以下條件才算「完成」：
1. `./gradlew test` 與 `./gradlew build` 綠燈（有涉及世界互動時加跑 `./gradlew runGameTestServer`）。
2. 若新增或變更模組功能／架構，同步更新 `PROJECT_AUDIT_AND_ROADMAP.md` 對應勾選框與 `README.md`。
3. 絕不把未使用的依賴、零引用死碼或臨時除錯檔留在 `src/main/`。

---

## 十三、權威學習資源索引

- **NeoForge 官方文件（26.1+ 最新架構）**：[docs.neoforged.net](https://docs.neoforged.net/)（Registries、Data Components、Value I/O、Data Attachments、Saved Data、Transactions、Networking、EntityRenderers、BER、Client Items、Model Datagen）
- **NeoForge 版本遷移指南（Primers）**：[26.1 Neo Changes](https://docs.neoforged.net/primer/docs/26.1/neo/) ｜ [26.1→26.2](https://docs.neoforged.net/primer/docs/26.2/) ｜ [26.2→26.3](https://docs.neoforged.net/primer/docs/26.3/)
- **Blockbench 官方建模與風格指南**：[Minecraft Style Guide](https://blockbench.net/wiki/guides/minecraft-style-guide/) ｜ [Blockbench Overview & Tips](https://blockbench.net/wiki/guides/blockbench-overview-tips/)
- **像素色彩學與色盤設計**：[SLYNYRD Pixelblog #1 Color Palettes](https://www.slynyrd.com/blog/2018/1/10/pixelblog-1-color-palettes) ｜ [Pedro Medeiros (Saint11) Pixel Grimoire #6 Color Theory](https://medium.com/pixel-grimoire/how-to-start-making-pixel-art-6-a74f562a4056) ｜ 專案內 `minecraft-texture-crafter` Skill（`references/texture_art_handbook.md`、`references/mob_texture_guide.md`）
