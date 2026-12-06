# Sodium / Iris 相容性（2026-11-30 測試）

環境：NeoForge 26.3.0.118、mcslime（partner/ai-collab）。mcslime 本身**沒有任何 mixin**、沒有自訂 shader 或 render pipeline，只用原版／NeoForge 公開的渲染 API。

| 組合 | 結果 |
| :-- | :-- |
| Sodium 0.9.2 + Iris 1.11.7（Iris 指定要的組合） | **啟動就崩潰**：Sodium 自己的 mixin `LevelExtractorMixin` 找不到 `LevelExtractor.extractVisibleBlockEntities(Camera, float, LevelRenderState, Frustum)`。NeoForge 26.3.0.118 裡這個方法只有 3 個參數（沒有 Frustum），所以是 Sodium 0.9.2 和這個 NeoForge 版本不合，跟 mcslime 無關。 |
| Sodium 0.9.4-beta.2 + Iris 1.11.7 | NeoForge 拒絕載入：「Mod sodium is incompatible with iris below 1.12.1」。目前 Modrinth 上 26.3 的 Iris 只有 1.11.7。 |
| **Sodium 0.9.4-beta.2（不裝 Iris）** | **正常**：圍欄、玻璃牆、史萊姆果凍與表情、粒子都畫得正確。 |

## 建議
- 現在要用：只裝 Sodium 0.9.4-beta.2，先不要裝 Iris。
- 要用光影：等 Iris 出 26.3 的 1.12.1 以上版本，或改用 Sodium 0.9.2 能對應的 NeoForge 26.3 版本（需另外確認）。
- 如果裝了上述能啟動的組合後 mcslime 的東西仍然顯示異常，請提供 `logs/latest.log` 或 `crash-reports/` 裡的檔案。
