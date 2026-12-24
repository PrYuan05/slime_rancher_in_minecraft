package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 受重力往下擠壓的果凍身體（規格 §2.6A）：程式產生、每一幀變形的圓角立方網格。
 * 幾何與變形函式（buildBase / roundPoint / deform / normals / facePoint / BodyAnim）
 * 與 mcslime_spec_v5/work/body_mesh.py 一一對應。
 */
public final class SlimeBodyMesh {
    private SlimeBodyMesh() {}

    public static final Identifier PINK_TEX = McSlimeMod.id("textures/entity/slime/pink_slime.png");
    public static final Identifier PINK_RADIANT_TEX = McSlimeMod.id("textures/entity/slime/pink_slime_radiant.png");
    public static final Identifier PINK_HALO = McSlimeMod.id("textures/entity/slime/pink_slime_halo.png");
    public static final Identifier HONEY_TEX = McSlimeMod.id("textures/entity/slime/honey_slime.png");
    public static final Identifier HONEY_RADIANT_TEX = McSlimeMod.id("textures/entity/slime/honey_slime_radiant.png");
    public static final Identifier HONEY_HALO = McSlimeMod.id("textures/entity/slime/honey_slime_halo.png");
    public static final Identifier PUDDLE_TEX = McSlimeMod.id("textures/entity/slime/puddle_slime.png");
    public static final Identifier PUDDLE_RADIANT_TEX = McSlimeMod.id("textures/entity/slime/puddle_slime_radiant.png");
    public static final Identifier PUDDLE_HALO = McSlimeMod.id("textures/entity/slime/puddle_slime_halo.png");
    public static final Identifier TABBY_TEX = McSlimeMod.id("textures/entity/slime/tabby_slime.png");
    public static final Identifier TABBY_RADIANT_TEX = McSlimeMod.id("textures/entity/slime/tabby_slime_radiant.png");
    public static final Identifier ROCK_TEX = McSlimeMod.id("textures/entity/slime/rock_slime.png");
    public static final Identifier PHOSPHOR_TEX = McSlimeMod.id("textures/entity/slime/phosphor_slime.png");
    public static final Identifier COTTON_TEX = McSlimeMod.id("textures/entity/slime/cotton_slime.png");
    public static final Identifier COTTON_RADIANT_TEX = McSlimeMod.id("textures/entity/slime/cotton_slime_radiant.png");
    public static final Identifier ANGLER_TEX = McSlimeMod.id("textures/entity/slime/angler_slime.png");
    public static final Identifier BATTY_TEX = McSlimeMod.id("textures/entity/slime/batty_slime.png");
    public static final Identifier FLUTTER_TEX = McSlimeMod.id("textures/entity/slime/flutter_slime.png");
    public static final Identifier RINGTAIL_TEX = McSlimeMod.id("textures/entity/slime/ringtail_slime.png");
    public static final Identifier BOOM_TEX = McSlimeMod.id("textures/entity/slime/boom_slime.png");
    public static final Identifier RAD_TEX = McSlimeMod.id("textures/entity/slime/rad_slime.png");
    public static final Identifier CRYSTAL_TEX = McSlimeMod.id("textures/entity/slime/crystal_slime.png");
    public static final Identifier HUNTER_TEX = McSlimeMod.id("textures/entity/slime/hunter_slime.png");
    public static final Identifier FIRE_TEX = McSlimeMod.id("textures/entity/slime/fire_slime.png");
    public static final Identifier QUANTUM_TEX = McSlimeMod.id("textures/entity/slime/quantum_slime.png");
    public static final Identifier DERVISH_TEX = McSlimeMod.id("textures/entity/slime/dervish_slime.png");
    public static final Identifier TANGLE_TEX = McSlimeMod.id("textures/entity/slime/tangle_slime.png");
    public static final Identifier MOSAIC_TEX = McSlimeMod.id("textures/entity/slime/mosaic_slime.png");
    public static final Identifier SABER_TEX = McSlimeMod.id("textures/entity/slime/saber_slime.png");
    public static final Identifier YOLKY_TEX = McSlimeMod.id("textures/entity/slime/yolky_slime.png");
    public static final Identifier TWIN_PINK_TEX = McSlimeMod.id("textures/entity/slime/twin_slime_pink.png");
    public static final Identifier TWIN_BLUE_TEX = McSlimeMod.id("textures/entity/slime/twin_slime_blue.png");
    public static final Identifier TWIN_TEX = McSlimeMod.id("textures/entity/slime/twin_slime.png");
    public static final Identifier SHADOW_TEX = McSlimeMod.id("textures/entity/slime/shadow_slime.png");
    public static final Identifier HYPER_TEX = McSlimeMod.id("textures/entity/slime/hyper_slime.png");
    public static final Identifier GOLD_TEX = McSlimeMod.id("textures/entity/slime/gold_slime.png");
    public static final Identifier LUCKY_TEX = McSlimeMod.id("textures/entity/slime/lucky_slime.png");
    public static final Identifier SLOOMBER_TEX = McSlimeMod.id("textures/entity/slime/sloomber_slime.png");
    public static final Identifier TARR_TEX = McSlimeMod.id("textures/entity/slime/tarr_slime.png");
    public static final Identifier TARR_HALO = McSlimeMod.id("textures/entity/slime/tarr_slime_halo.png");
    public static final Identifier TARR_STREAKS_TEX = McSlimeMod.id("textures/entity/slime/tarr_rainbow_streaks.png");
    public static final Identifier WHITE = McSlimeMod.id("textures/entity/slime/face_white.png");

    /** 身體變形輪廓：標準果凍圓頂，或水窪史萊姆的寬裙擺液態水窪。 */
    public enum Shape { STANDARD, PUDDLE, SABER, TWIN, SLOOMBER, HUNTER, YOLK, GOLD }   // Partner：SABER＝海象圓頂、TWIN＝蛋形；SLOOMBER＝鐘形水母圓頂

    /** 各物種果凍身體視覺樣式（貼圖、頂部柔光、腹部反光、夜間輪廓光暈、蜂巢冠、光澤強度、體型）。 */
    public record Style(Identifier tex, float[] sheenRgb, float[] bounceRgb, float[] haloRgb,
                        boolean hasHoneycombCrown, float sheenBoost, Shape shape) {
        public Style withTex(Identifier t) {
            return new Style(t, sheenRgb, bounceRgb, haloRgb, hasHoneycombCrown, sheenBoost, shape);
        }

        /** 光輝版：形狀和光澤不變，三個光的顏色照 SR2 的換色表（RadiantColors）。 */
        private Style radiant(com.pryuan.mcslime.slime.SlimeSpecies species, Identifier t) {
            RadiantColors c = RadiantColors.ofBody(species);
            return new Style(t, c.turn(sheenRgb), c.turn(bounceRgb), c.turn(haloRgb), hasHoneycombCrown, sheenBoost, shape);
        }

        public static final Style PINK = new Style(
                PINK_TEX,
                new float[]{0xF8 / 255f, 0xA8 / 255f, 0xC8 / 255f},   // 審核 r1 P2「頭頂洗白 25%」：柔光改粉（原 FFE0EC）
                new float[]{0xFF / 255f, 0xA6 / 255f, 0xC6 / 255f},
                new float[]{0xFF / 255f, 0x86 / 255f, 0xB4 / 255f},
                false,
                1.0f,
                Shape.STANDARD);
        public static final Style PINK_RADIANT = new Style(
                PINK_RADIANT_TEX,
                new float[]{0xFF / 255f, 0xDA / 255f, 0xFF / 255f},
                new float[]{0xF4 / 255f, 0x9C / 255f, 0xFF / 255f},
                new float[]{0xFF / 255f, 0x9E / 255f, 0xFF / 255f},
                false,
                1.22f,
                Shape.STANDARD);
        public static final Style HONEY = new Style(
                HONEY_TEX,
                new float[]{0xFF / 255f, 0xD8 / 255f, 0x90 / 255f},   // 使用者：「照 SR2 的蜂蜜感」：琥珀橘身體 (198,114,30)、邊緣亮金黃 (246,174,30)
                new float[]{0xF6 / 255f, 0xAE / 255f, 0x1E / 255f},
                new float[]{0xFF / 255f, 0xD6 / 255f, 0x48 / 255f},
                true,
                1.25f,
                Shape.STANDARD);
        public static final Style HONEY_RADIANT = new Style(
                HONEY_RADIANT_TEX,
                new float[]{0xFF / 255f, 0xE6 / 255f, 0xFF / 255f},
                new float[]{0xE8 / 255f, 0xA6 / 255f, 0xFF / 255f},
                new float[]{0xEA / 255f, 0xAC / 255f, 0xFF / 255f},
                true,
                1.30f,
                Shape.STANDARD);
        public static final Style PUDDLE = new Style(
                PUDDLE_TEX,
                new float[]{0x3C / 255f, 0xB4 / 255f, 0xE8 / 255f},   // 審核 P2「正面頭頂偏淺 S0.33」：柔光再靠近身體藍（原 60C8F0）。審核 r3「整隻同一個藍、沒有高光」：頂部稍亮＋×1.02 打開小白高光點（gloss 幾乎不增）。審核 r1 中段 S0.36 → 和身體同飽和。使用者「Puddle的柔光也一起修」：柔光層蓋滿整個圓頂（和 Fire 一樣），淡色 9CE4FF 把 SR2 藍 (24,152,200) 洗淡；改成只比身體亮一點的藍
                new float[]{0x38 / 255f, 0xD8 / 255f, 0xF8 / 255f},   // 底緣反光：SR2 亮邊 (56,216,248)
                new float[]{0x38 / 255f, 0xC8 / 255f, 0xF8 / 255f},
                false,
                1.02f,   // 審核 r1：boost >1.01 時柔光用全亮光照＋白高光點，在受光身體上仍是一層淡膜 → 1.00
                Shape.PUDDLE);
        public static final Style PUDDLE_RADIANT = new Style(
                PUDDLE_RADIANT_TEX,
                new float[]{0xC8 / 255f, 0xCE / 255f, 0xFF / 255f},
                new float[]{0x9C / 255f, 0xA4 / 255f, 0xFF / 255f},
                new float[]{0x9C / 255f, 0xA4 / 255f, 0xFF / 255f},
                false,
                1.24f,
                Shape.PUDDLE);
        public static final Style TABBY = new Style(
                TABBY_TEX,
                new float[]{0xFD / 255f, 0xFF / 255f, 0xFF / 255f},
                new float[]{0xBD / 255f, 0xC1 / 255f, 0xC2 / 255f},
                new float[]{0xBD / 255f, 0xC8 / 255f, 0xCC / 255f},
                false,
                1.02f,
                Shape.STANDARD);
        public static final Style TABBY_RADIANT = TABBY.radiant(com.pryuan.mcslime.slime.SlimeSpecies.TABBY, TABBY_RADIANT_TEX);
        public static final Style ROCK = new Style(
                ROCK_TEX,
                new float[]{0x7F / 255f, 0x9B / 255f, 0xD3 / 255f},   // 使用者「每隻史萊姆材質都要改到」：柔光原本 E1EAFF ×1.10 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Rock 身體 (72,112,192) 往白混 30%
                new float[]{0x93 / 255f, 0xA9 / 255f, 0xE2 / 255f},
                new float[]{0x6C / 255f, 0x9C / 255f, 0xFF / 255f},
                false,
                1.04f,
                Shape.STANDARD);
        public static final Style PHOSPHOR = new Style(
                PHOSPHOR_TEX,
                new float[]{0x8C / 255f, 0x90 / 255f, 0xE8 / 255f},   // 審核 r3「仍 S0.22、頭頂洗白 19%」→ 更藍紫、×1.00。審核 r1 P2「身體偏灰 S0.17，SR2 0.37」：柔光改藍紫（原 E8E9FF ×1.22）
                new float[]{0xB9 / 255f, 0xBC / 255f, 0xFF / 255f},
                new float[]{0xF3 / 255f, 0xE2 / 255f, 0xB8 / 255f},
                false,
                1.00f,
                Shape.STANDARD);
        public static final Style COTTON = new Style(
                COTTON_TEX,
                new float[]{0xFF / 255f, 0xF5 / 255f, 0xD2 / 255f},
                new float[]{0xFC / 255f, 0xE0 / 255f, 0x9A / 255f},
                new float[]{0xEF / 255f, 0xC5 / 255f, 0x72 / 255f},
                false,
                1.08f,
                Shape.STANDARD);
        public static final Style COTTON_RADIANT = COTTON.radiant(com.pryuan.mcslime.slime.SlimeSpecies.COTTON, COTTON_RADIANT_TEX);
        public static final Style ANGLER = new Style(
                ANGLER_TEX,
                new float[]{0xDD / 255f, 0xF4 / 255f, 0xFF / 255f},
                new float[]{0x6C / 255f, 0xE4 / 255f, 0xFF / 255f},
                new float[]{0x42 / 255f, 0xDC / 255f, 0xFF / 255f},
                false,
                1.20f,
                Shape.STANDARD);
        public static final Style BATTY = new Style(
                BATTY_TEX,
                new float[]{0xEC / 255f, 0xDE / 255f, 0xFF / 255f},
                new float[]{0xA4 / 255f, 0x81 / 255f, 0xD4 / 255f},
                new float[]{0xB0 / 255f, 0x6A / 255f, 0xFF / 255f},
                false,
                1.06f,
                Shape.STANDARD);
        public static final Style FLUTTER = new Style(
                FLUTTER_TEX,
                new float[]{0xEF / 255f, 0x85 / 255f, 0x74 / 255f},   // 使用者「柔光可以留」：柔光原本 FFEADC ×1.14 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Flutter (232,80,56) 往白混 30%（貼圖不動）
                new float[]{0xFF / 255f, 0xB8 / 255f, 0x6C / 255f},
                new float[]{0xFF / 255f, 0xB0 / 255f, 0x58 / 255f},
                false,
                1.06f,
                Shape.STANDARD);
        public static final Style RINGTAIL = new Style(
                RINGTAIL_TEX,
                new float[]{0xA8 / 255f, 0x84 / 255f, 0x68 / 255f},   // 使用者「柔光可以留」：柔光原本 FFF2EB ×0.98 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Ringtail (112,72,48) 往白混 30%（貼圖不動）
                new float[]{0xC8 / 255f, 0x9C / 255f, 0x76 / 255f},
                new float[]{0xC8 / 255f, 0x9C / 255f, 0x76 / 255f},
                false,
                0.98f,
                Shape.STANDARD);
        public static final Style BOOM = new Style(
                BOOM_TEX,
                new float[]{0xF0 / 255f, 0x50 / 255f, 0x5C / 255f},   // 使用者「每隻史萊姆材質都要改到」：SR2 Boom 身體和 Fire 同一個紅 (232,40,48)；柔光改成只亮一點的紅（原本奶油色 FFE4B8 ×1.22 把頂洗成白粉）
                new float[]{0xC0 / 255f, 0x18 / 255f, 0x30 / 255f},   // 底緣 SR2 暗紅 (192,24,48)
                new float[]{0xF8 / 255f, 0xD8 / 255f, 0x50 / 255f},   // 光暈照 SR2 裂紋黃 (248,216,80)
                false,
                1.04f,
                Shape.STANDARD);
        public static final Style RAD = new Style(
                RAD_TEX,
                new float[]{0x79 / 255f, 0xB7 / 255f, 0x7E / 255f},   // 使用者「每隻史萊姆材質都要改到」：柔光原本 D8FFDE ×1.24 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Rad (64,152,72) 往白混 30%
                new float[]{0x58 / 255f, 0xB0 / 255f, 0x60 / 255f},   // 審核 r2 P2「身體偏淺」：反光改身體綠（原 5AFF9C）
                new float[]{0x24 / 255f, 0x60 / 255f, 0x30 / 255f},   // 審核 r2 P1「側面、背面還是約 2 倍寬的淡綠圓罩」＝這個加法邊緣光暈（原 5AFF9C）；光暈改由 emitRadAuraShell 負責，這裡只留很淡的綠
                false,
                1.00f,
                Shape.STANDARD);
        public static final Style CRYSTAL = new Style(
                CRYSTAL_TEX,
                new float[]{0x60 / 255f, 0x4E / 255f, 0xD0 / 255f},   // 審核 P2「頭頂洗白 16%」：柔光改身體紫（原 8579D3）、boost 1.12→1.02。使用者「每隻史萊姆材質都要改到」：柔光原本 C8F4FF ×1.26 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Crystal (80,64,192)，晶體仍保留較強光澤 往白混 30%
                new float[]{0x7A / 255f, 0xB8 / 255f, 0xFF / 255f},
                new float[]{0x5D / 255f, 0xE4 / 255f, 0xFF / 255f},
                false,
                1.02f,
                Shape.STANDARD);
        public static final Style HUNTER = new Style(
                HUNTER_TEX,
                new float[]{0xFF / 255f, 0xE6 / 255f, 0xD2 / 255f},   // 審核 v4「Hunter 偏紫」：SR2 暖棕 (136,88,72) H15，柔光、反光都往暖棕
                new float[]{0xB0 / 255f, 0x80 / 255f, 0x64 / 255f},
                new float[]{0xE8 / 255f, 0xD4 / 255f, 0x5E / 255f},
                false,
                1.0f,
                Shape.HUNTER);
        public static final Style FIRE = new Style(
                FIRE_TEX,
                new float[]{0xE8 / 255f, 0x30 / 255f, 0x3C / 255f},   // 審核 r1 頭頂仍 S0.21 → 和身體同飽和。使用者「先修好 Fire」：SR2 (232,40,48)。實拍量到柔光層幾乎蓋滿整個圓頂（改前被洗成柔光的奶油色 (253,219,164)、上一版的粉紅 (255,190,165)），所以柔光色只比身體亮一點的紅
                new float[]{0xC0 / 255f, 0x18 / 255f, 0x30 / 255f},   // 底緣 SR2 暗紅 (192,24,48)
                new float[]{0xF0 / 255f, 0x78 / 255f, 0x08 / 255f},   // 邊緣光暈照 SR2 外圈火焰 (240,120,8)
                false,
                1.00f,   // 審核 r1：boost >1.01 時柔光用全亮光照＋白高光點，在受光身體上仍是一層淡膜 → 1.00
                Shape.PUDDLE);   // 使用者確認：Fire 跟 Puddle 一樣是液態水窪
        public static final Style QUANTUM = new Style(
                QUANTUM_TEX,
                new float[]{0xF8 / 255f, 0xC8 / 255f, 0x48 / 255f},   // 審核 P2「頭頂洗白 24%」：柔光改身體金（原 FAD36E）、boost 1.06→1.00。使用者「每隻史萊姆材質都要改到」：柔光原本 FFF7B8 ×1.22 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Quantum (248,192,48) 往白混 30%
                new float[]{0xEA / 255f, 0xC4 / 255f, 0x1C / 255f},
                new float[]{0xFF / 255f, 0xF7 / 255f, 0x72 / 255f},
                false,
                1.00f,
                Shape.STANDARD);
        public static final Style DERVISH = new Style(
                DERVISH_TEX,
                new float[]{0xD0 / 255f, 0xA0 / 255f, 0xE4 / 255f},   // 審核 r1 P2「頭頂白高光洗白 26%」：柔光改紫（原 F4DCFF）
                new float[]{0x8B / 255f, 0x86 / 255f, 0xA9 / 255f},
                new float[]{0xC9 / 255f, 0x8A / 255f, 0xE0 / 255f},
                false,
                1.00f,
                Shape.STANDARD);
        public static final Style TANGLE = new Style(
                TANGLE_TEX,
                new float[]{0xD8 / 255f, 0xFF / 255f, 0xEA / 255f},
                new float[]{0x35 / 255f, 0x87 / 255f, 0x52 / 255f},
                new float[]{0x6C / 255f, 0xF0 / 255f, 0xA8 / 255f},
                false,
                1.04f,
                Shape.STANDARD);
        public static final Style MOSAIC = new Style(
                MOSAIC_TEX,
                new float[]{0xE8 / 255f, 0xFC / 255f, 0xFF / 255f},
                new float[]{0x65 / 255f, 0xE5 / 255f, 0x8A / 255f},
                new float[]{0xC0 / 255f, 0xF1 / 255f, 0xF2 / 255f},
                false,
                1.28f,
                Shape.STANDARD);
        public static final Style SABER = new Style(
                SABER_TEX,
                new float[]{0xE4 / 255f, 0xB2 / 255f, 0x7A / 255f},   // 暖褐柔光：米白柔光會把額頭洗成 (249,223,187)，SR2 身體是 (200,154,104)
                new float[]{0x9C / 255f, 0x6F / 255f, 0x44 / 255f},
                new float[]{0xF0 / 255f, 0xD0 / 255f, 0xA8 / 255f},
                false,
                0.96f,
                Shape.SABER);
        public static final Style YOLKY = new Style(
                YOLKY_TEX,
                new float[]{0xF2 / 255f, 0xB2 / 255f, 0x30 / 255f},   // 深金黃的柔光：扁圓頂整片朝上，白色柔光會把蛋黃洗淡
                new float[]{0xE0 / 255f, 0xA0 / 255f, 0x20 / 255f},   // 審核 P1「蛋黃被洗淡 31%（S0.40，SR2 0.78）」：反光、光暈改蛋黃同色系（原本 FFE680／奶油 FFF3CB）
                new float[]{0xF8 / 255f, 0xC8 / 255f, 0x48 / 255f},
                false,
                1.00f,   // 審核 r2 P1「蛋黃仍 S0.44」：boost >1.01 會用全亮光照＋白高光點
                Shape.YOLK);   // SR2 SR2_yolky_body：跟 Puddle 同一個扁帽形，圓頂是蛋黃（蛋白裙擺另由 SlimeTraitMeshes 畫）
        public static final Style TWIN = new Style(
                TWIN_TEX,
                new float[]{0xFF / 255f, 0xEA / 255f, 0xF4 / 255f},
                new float[]{0x78 / 255f, 0xD2 / 255f, 0xF7 / 255f},
                new float[]{0xE8 / 255f, 0xF6 / 255f, 0xFF / 255f},
                false,
                1.10f,
                Shape.STANDARD);   // 使用者決定：雙子維持原本的形狀（2026-12-19 再查：SR2 沒有 Twin 專屬身體模型，Twin 用 slime_default，實機也是一般圓頂；圖示的歪水滴只是插畫姿勢）
        public static final Style SLOOMBER = new Style(
                SLOOMBER_TEX,
                new float[]{0xE4 / 255f, 0xC4 / 255f, 0xFA / 255f},   // 使用者「每隻史萊姆材質都要改到」：柔光原本 FAEEFF ×1.08 比身體淡很多、蓋滿圓頂把顏色洗淡；改成 SR2 Sloomber (216,168,248) 往白混 30%
                new float[]{0x99 / 255f, 0xB5 / 255f, 0xFF / 255f},
                new float[]{0xEF / 255f, 0xCB / 255f, 0xFF / 255f},
                false,
                1.04f,
                Shape.STANDARD);   // 使用者「sloomber 可以修一下牠的體型模型」：SR2 Sloomber 用 slime_default（圓頂，12.8³），不是高鐘形（疊圖面積 1.25～1.52 倍）；Gordo 早就是 STANDARD
        public static final Style SHADOW = new Style(
                SHADOW_TEX,
                new float[]{0x2C / 255f, 0x4C / 255f, 0x70 / 255f},   // 使用者「每隻史萊姆材質都要改到」：SR2 Shadow 是深海軍藍 (22,48,80)、底部 (16,32,48)，不是藍紫；柔光照身體色亮一點
                new float[]{0x08 / 255f, 0x10 / 255f, 0x1C / 255f},
                new float[]{0x68 / 255f, 0x70 / 255f, 0x80 / 255f},   // 光暈照 SR2 外圍灰煙 (104,112,128)
                false,
                1.10f,
                Shape.STANDARD);
        public static final Style HYPER = new Style(
                HYPER_TEX,
                new float[]{0xFF / 255f, 0x9A / 255f, 0x62 / 255f},   // 審核第三輪：身體改紅橘 (253,76,42)，柔光偏暖橘、地面反光紅橘
                new float[]{0xFF / 255f, 0x6A / 255f, 0x34 / 255f},
                new float[]{0xFF / 255f, 0xEE / 255f, 0x60 / 255f},
                false,
                1.12f,
                Shape.STANDARD);
        public static final Style GOLD = new Style(
                GOLD_TEX,
                new float[]{0xFF / 255f, 0xF4 / 255f, 0xB0 / 255f},
                new float[]{0xD4 / 255f, 0x7A / 255f, 0x12 / 255f},
                new float[]{0xFF / 255f, 0xE0 / 255f, 0x70 / 255f},
                false,
                1.35f,
                Shape.GOLD);
        public static final Style LUCKY = new Style(
                LUCKY_TEX,
                new float[]{0xEC / 255f, 0xEC / 255f, 0xF4 / 255f},   // 審核 v4：額頭被純白柔光洗成 (254,252,241)，SR2 是灰 (200,200,216)
                new float[]{0xC8 / 255f, 0xD0 / 255f, 0xE0 / 255f},   // 使用者「又 white 又亮」：底緣反光改淡藍白（原 A8AAB0）
                new float[]{0xE8 / 255f, 0xF0 / 255f, 0xFF / 255f},   // 邊緣光暈改白藍（原金 FFE080）
                false,
                1.04f,
                Shape.STANDARD);
        public static final Style TARR = new Style(
                TARR_TEX,
                new float[]{0x60 / 255f, 0xEC / 255f, 0xFF / 255f},
                new float[]{0xB8 / 255f, 0x48 / 255f, 0xFF / 255f},
                new float[]{0x48 / 255f, 0xE8 / 255f, 0xFF / 255f},
                false,
                1.30f,
                Shape.STANDARD);

        public static Style forSpecies(com.pryuan.mcslime.slime.SlimeSpecies species) {
            return forSpecies(species, false);
        }

        public static Style forSpecies(com.pryuan.mcslime.slime.SlimeSpecies species, boolean radiant) {
            if (species == null) return radiant ? PINK_RADIANT : PINK;
            return switch (species) {
                case HONEY -> radiant ? HONEY_RADIANT : HONEY;
                case PUDDLE -> radiant ? PUDDLE_RADIANT : PUDDLE;
                case TABBY -> radiant ? TABBY_RADIANT : TABBY;
                case ROCK -> ROCK;
                case PHOSPHOR -> PHOSPHOR;
                case COTTON -> radiant ? COTTON_RADIANT : COTTON;
                case ANGLER -> ANGLER;
                case BATTY -> BATTY;
                case FLUTTER -> FLUTTER;
                case RINGTAIL -> RINGTAIL;
                case BOOM -> BOOM;
                case RAD -> RAD;
                case CRYSTAL -> CRYSTAL;
                case HUNTER -> HUNTER;
                case FIRE -> FIRE;
                case QUANTUM -> QUANTUM;
                case DERVISH -> DERVISH;
                case TANGLE -> TANGLE;
                case MOSAIC -> MOSAIC;
                case SABER -> SABER;
                case YOLKY -> YOLKY;
                case TWIN -> TWIN;
                case SLOOMBER -> SLOOMBER;
                case SHADOW -> SHADOW;
                case HYPER -> HYPER;
                case GOLD -> GOLD;
                case LUCKY -> LUCKY;
                default -> radiant ? PINK_RADIANT : PINK;
            };
        }
    }

    // ---- 常數（= body_mesh.py）------------------------------------------------
    static final float BODY_H = 12f;                       // h = y / BODY_H（外殼與內核共用同一個果凍場）
    static final float[] GRID_SHELL = {0, 1, 2.5f, 4, 6, 8, 9.5f, 11, 12};   // 每面 8 格，外圈 1 px 自成一格
    static final float[] GRID_CORE = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    static final float[] RADII_SHELL = {5.9f, 6.0f, 4.2f}; // 側、頂、底：接近球體（SR2 史萊姆是圓球），貼地處仍略平（使用者：本體不夠球體）
    static final float[] RADII_CORE = {3.8f, 4.0f, 2.6f};   // 內核跟著外殼一起變圓

    static final float SAG0 = 0.10f, SAG_K = 1.2f;   // 靜止時下垂少一點，才不會變成下寬上尖的蛋形；水平 × (1 + sag·SAG_K·(1 − smoothstep(h)))
    static final float FOOT_H = 0.08f, FOOT_W = 0.04f, FOOT_PRESS = 0.6f;
    static final float DOME_H = 0.65f, DOME_IN = 0.0f, DOME_UP = 0.3f;   // 頭頂不再往內收、只微微拱起（圓頂交給圓角半徑）
    static final float VOL = 0.5f;
    static final float BREATH_AMP = 0.03f, BREATH_T = 2.4f;
    static final float WOB_AMP = 0.02f, WOB_W = 3f, WOB_K = 0.6f;
    static final float ANTIC_SAG = 0.18f, AIR_SAG = -0.18f, AIR_STRETCH = 0.20f;   // 起跳前蹲、空中拉長都加大（使用者：不夠彈）
    static final float LAND_SAG = 0.28f, LAND_STRETCH = -0.28f;   // 落地壓扁加大
    static final float SPRING_K = 180f, SPRING_C = 9f, SUB = 1 / 120f;   // 阻尼變小：回彈多晃 1～2 下
    static final int CORE_LAG_TICKS = 2;
    static final float CORE_AMP = 0.6f, CORE_TOP_GAP = 1.5f, CORE_SIDE_GAP = 1.5f;
    static final float FACE_WIDEN = 0.08f, HALO_OUT = 0.5f;
    static final float SHEEN_A = 0.6f, BOUNCE_A = 0.45f;
    static final float[] SHEEN_DIR = norm(0.3f, 1f, -0.55f);
    static final float[] SHEEN_RGB = {0xFF / 255f, 0xE0 / 255f, 0xEC / 255f};   // SL hl
    static final float[] BOUNCE_RGB = {0xFF / 255f, 0xA6 / 255f, 0xC6 / 255f};  // SL l2

    // 貼圖配置（= build_assets.py），順序 north, south, east, west, up, down
    static final int[][] SHELL_FRAME = {{0, 0}, {12, 0}, {24, 0}, {36, 0}, {48, 0}, {0, 24}};
    static final int[][] SHELL_FULL = {{1, 13}, {13, 13}, {25, 13}, {37, 13}, {49, 13}, {13, 25}};
    static final int[][] CORE_FRAME = {{0, 40}, {8, 40}, {16, 40}, {24, 40}, {32, 40}, {40, 40}};
    static final int[][] CORE_FULL = {{1, 49}, {9, 49}, {17, 49}, {25, 49}, {33, 49}, {41, 49}};

    // ---- 1. 基礎網格（快取一次）------------------------------------------------
    /** 未變形的網格：焊接後的頂點 p₀、每個四邊形的 4 個頂點編號（TL, BL, BR, TR，從外面看逆時針）與 UV（texel）。 */
    public static final class Base {
        final boolean shell;
        final float[] pos;      // V × 3
        final int[] quads;      // Q × 4
        final float[] uv;       // Q × 8（texel；送出時 /64）
        final byte[] dir;       // Q
        Base(boolean shell, float[] pos, int[] quads, float[] uv, byte[] dir) {
            this.shell = shell; this.pos = pos; this.quads = quads; this.uv = uv; this.dir = dir;
        }
        int vertexCount() { return pos.length / 3; }
        int quadCount() { return quads.length / 4; }
    }

    public static final Base SHELL = buildBase(true, 1);
    public static final Base CORE = buildBase(false, 1);
    /** 遠處用的身體（SlimeBodyRenderer.BODY_LOD_BLOCKS 以外）：同一顆身體每兩條格線取一條，每面 4×4 格，四邊形是近處的 1/4。 */
    static final Base SHELL_FAR = buildBase(true, 2), CORE_FAR = buildBase(false, 2);

    /** 立方表面上的點 → 圓角立方（橢圓倒角；側、頂、底三種半徑）。= body_mesh.round_point */
    static void roundPoint(float px, float py, float pz, float[] lo, float[] hi, float[] r, float[] out) {
        float rs = r[0], rt = r[1], rb = r[2];
        float cx = clamp(px, lo[0] + rs, hi[0] - rs), cy = clamp(py, lo[1] + rb, hi[1] - rt), cz = clamp(pz, lo[2] + rs, hi[2] - rs);
        float dx = px - cx, dy = py - cy, dz = pz - cz;
        float ry = dy > 0 ? rt : rb;
        float ex = dx / rs, ey = dy / ry, ez = dz / rs;
        float n = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (n < 1e-9f) { out[0] = px; out[1] = py; out[2] = pz; return; }
        out[0] = cx + ex / n * rs; out[1] = cy + ey / n * ry; out[2] = cz + ez / n * rs;
    }

    /** = geo_render.face_frame：(P00, Pu, Pv) = 貼圖左上、右上、左下角（從外面看）。 */
    static float[][] faceFrame(int d, float[] lo, float[] hi) {
        float x0 = lo[0], y0 = lo[1], z0 = lo[2], x1 = hi[0], y1 = hi[1], z1 = hi[2];
        return switch (d) {
            case 0 -> new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x1, y0, z0}};   // north
            case 1 -> new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x0, y0, z1}};   // south
            case 2 -> new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z1}};   // east
            case 3 -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z0}};   // west
            case 4 -> new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x0, y1, z1}};   // up
            default -> new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x0, y0, z0}};  // down
        };
    }

    static Base buildBase(boolean shell, int step) {
        float[] lo = shell ? new float[]{-6, 0, -6} : new float[]{-4, 1, -4};
        float[] hi = shell ? new float[]{6, 12, 6} : new float[]{4, 9, 4};
        final int N = 8 / step;
        float[] G = new float[N + 1];
        for (int i = 0; i <= N; i++) G[i] = (shell ? GRID_SHELL : GRID_CORE)[i * step];
        float[] R = shell ? RADII_SHELL : RADII_CORE;
        int n = shell ? 12 : 8;
        int[][] frame = shell ? SHELL_FRAME : CORE_FRAME, full = shell ? SHELL_FULL : CORE_FULL;
        Map<String, Integer> keys = new HashMap<>();
        float[] pos = new float[6 * (N + 1) * (N + 1) * 3];
        int[] vcount = {0};
        int[] quads = new int[6 * N * N * 4];
        float[] uv = new float[6 * N * N * 8];
        byte[] dir = new byte[6 * N * N];
        float[] tmp = new float[3];
        int q = 0;
        for (int d = 0; d < 6; d++) {
            float[][] f = faceFrame(d, lo, hi);
            int[][] idx = new int[N + 1][N + 1];
            for (int i = 0; i <= N; i++)
                for (int j = 0; j <= N; j++) {
                    float a = G[i] / n, b = G[j] / n;
                    float px = f[0][0] + a * (f[1][0] - f[0][0]) + b * (f[2][0] - f[0][0]);
                    float py = f[0][1] + a * (f[1][1] - f[0][1]) + b * (f[2][1] - f[0][1]);
                    float pz = f[0][2] + a * (f[1][2] - f[0][2]) + b * (f[2][2] - f[0][2]);
                    String k = Math.round(px * 1e4) + "," + Math.round(py * 1e4) + "," + Math.round(pz * 1e4);
                    Integer id = keys.get(k);
                    if (id == null) {                       // 焊接：相鄰兩面共用稜線上的頂點，法線才連續
                        id = vcount[0]++;
                        keys.put(k, id);
                        roundPoint(px, py, pz, lo, hi, R, tmp);
                        System.arraycopy(tmp, 0, pos, id * 3, 3);
                    }
                    idx[i][j] = id;
                }
            int fu = frame[d][0], fv = frame[d][1], cu = full[d][0], cv = full[d][1];
            for (int i = 0; i < N; i++)
                for (int j = 0; j < N; j++) {
                    boolean ringC = i == 0 || i == 7, ringR = j == 0 || j == 7;
                    float[][] ab = {{G[i], G[j]}, {G[i], G[j + 1]}, {G[i + 1], G[j + 1]}, {G[i + 1], G[j]}};
                    for (int v = 0; v < 4; v++) {
                        float u0, v0;
                        if (step > 1) {                     // 粗格跨過外圈：整面都用 FULL 區，邊上夾住
                            u0 = cu + clamp(ab[v][0] - 1, 0.5f, n - 2.5f); v0 = cv + clamp(ab[v][1] - 1, 0.5f, n - 2.5f);
                        } else if (ringC && ringR) {               // 舊方塊的倒角角落沒有 texel → 取同一列相鄰的外圈 texel（單色）
                            u0 = fu + (i == 0 ? 1 : n - 2) + 0.5f; v0 = fv + G[j] + 0.5f;
                        } else if (ringC || ringR) {        // FRAME 區（12×12／8×8 的外圈）
                            u0 = fu + ab[v][0]; v0 = fv + ab[v][1];
                        } else {                            // FULL 區（10×10／6×6）
                            u0 = cu + ab[v][0] - 1; v0 = cv + ab[v][1] - 1;
                        }
                        uv[q * 8 + v * 2] = u0; uv[q * 8 + v * 2 + 1] = v0;
                    }
                    quads[q * 4] = idx[i][j]; quads[q * 4 + 1] = idx[i][j + 1];
                    quads[q * 4 + 2] = idx[i + 1][j + 1]; quads[q * 4 + 3] = idx[i + 1][j];
                    dir[q] = (byte) d;
                    q++;
                }
        }
        float[] p = new float[vcount[0] * 3];
        System.arraycopy(pos, 0, p, 0, p.length);
        return new Base(shell, p, quads, uv, dir);   // 外殼、內核各 386 個頂點、384 個四邊形
    }

    // ---- 2. 變形（§2.6A.2）----------------------------------------------------
    /** sag 已含呼吸與壓扁；stretch：高度 ×(1 + stretch)；ground：1 貼地、0 在空中；t：秒（晃動波）。 */
    public record Params(float sag, float stretch, float ground, float t, float wobble) {
        public static final Params REST = new Params(SAG0, 0, 1, 0, WOB_AMP);
    }

    static float sagProfile(float h) { return 1 - h * h * (3 - 2 * h); }   // 1 − smoothstep(h)

    /** = body_mesh.deform。in/out 都是 V×3（可以是同一個陣列以外的兩個陣列）。 */
    public static void deform(float[] p0, Params bp, float[] out) {
        deform(p0, bp, Shape.STANDARD, out);
    }

    /**
     * 一組固定的靜止點，和變形算式裡只跟靜止位置有關的部分（每幀不用重算，正弦也只算一次一個高度）。
     * {@link #deform(Rest, Params, Shape, float[])} 算出來跟 {@link #deform(float[], Params, Shape, float[])} 逐位元相同。
     */
    static final class Rest {
        final float[] p;
        private final float[] sag, foot, dome, lift, saber, ys;
        private final int[] yi;

        Rest(float[] p) {
            this.p = p;
            int n = p.length / 3;
            sag = new float[n]; foot = new float[n]; dome = new float[n]; lift = new float[n]; saber = new float[n]; yi = new int[n];
            java.util.Map<Integer, Integer> seen = new java.util.HashMap<>();
            float[] u = new float[n];
            for (int k = 0, i = 0; k < n; k++, i += 3) {
                float x = p[i], y = p[i + 1], z = p[i + 2];
                float h = clamp(y / BODY_H, 0, 1);
                sag[k] = sagProfile(h);
                foot[k] = 1 - smoothstep(0, FOOT_H * 2, h);
                float wd = smoothstep(DOME_H, 1, h);
                dome[k] = 1 - DOME_IN * wd;
                lift[k] = DOME_UP * wd * (1 - clamp((x * x + z * z) / 36f, 0, 1));
                saber[k] = saberBulge(x, z, h);
                Integer at = seen.putIfAbsent(Float.floatToRawIntBits(y), seen.size());
                yi[k] = at != null ? at : seen.size() - 1;
                u[yi[k]] = y;
            }
            ys = java.util.Arrays.copyOf(u, seen.size());
        }
    }

    static void deform(Rest r, Params bp, Shape shape, float[] out) {
        if (shape == Shape.PUDDLE || shape == Shape.YOLK) { deform(r.p, bp, shape, out); return; }
        float hm = (1 + bp.stretch()) / (1 + VOL * bp.sag());
        float vol = 1 / (float) Math.sqrt(1 + Math.max(bp.stretch(), 0));
        float[] wob = new float[r.ys.length];
        for (int k = 0; k < wob.length; k++) wob[k] = 1 + bp.wobble() * (float) Math.sin(bp.t() * WOB_W + r.ys[k] * WOB_K);
        final float[] p = r.p;
        for (int i = 0, k = 0; i < p.length; i += 3, k++) {
            float s = 1 + bp.sag() * r.sag[k] * SAG_K;
            float foot = r.foot[k] * bp.ground();
            s *= 1 + FOOT_W * foot;
            s *= r.dome[k];
            s *= wob[r.yi[k]];
            s *= vol;
            out[i] = p[i] * s;
            out[i + 1] = (p[i + 1] * (1 - FOOT_PRESS * foot) + r.lift[k]) * hm;
            out[i + 2] = p[i + 2] * s;
        }
        if (shape == Shape.SABER) for (int i = 0, k = 0; i < p.length; i += 3, k++) out[i] *= r.saber[k];
        else if (shape == Shape.TWIN || shape == Shape.SLOOMBER || shape == Shape.HUNTER || shape == Shape.GOLD) reshape(p, shape, out);
    }

    /** Saber 側邊鼓起的倍率：以高 5（h≈0.42）為中心，越朝正側面鼓越多。 */
    private static float saberBulge(float x, float z, float h) {
        float dh = h - 0.42f;
        float g = 0.30f * (float) Math.exp(-dh * dh / (2f * 0.14f * 0.14f));
        float rx2 = x * x, rz2 = z * z;
        float side = rx2 + rz2 > 1e-4f ? rx2 / (rx2 + rz2) : 0f;
        return 1f + g * side * (float) Math.sqrt(side);
    }

    /** 依體型變形：STANDARD 為標準果凍圓頂，PUDDLE 為寬裙擺液態水窪＋圓潤水滴頭（對照 IMG_4609 / IMG_4610）。 */
    public static void deform(float[] p0, Params bp, Shape shape, float[] out) {
        if (shape == Shape.PUDDLE || shape == Shape.YOLK) {
            deformPuddle(p0, bp, shape == Shape.YOLK ? YOLK_SHELL_PROFILE : PUDDLE_SHELL_PROFILE,
                    shape == Shape.YOLK ? YOLK_CORE_PROFILE : PUDDLE_CORE_PROFILE, out);
            return;
        }
        if (shape == Shape.SABER || shape == Shape.TWIN || shape == Shape.SLOOMBER || shape == Shape.HUNTER || shape == Shape.GOLD) {
            deform(p0, bp, Shape.STANDARD, out);
            reshape(p0, shape, out);
            return;
        }
        float hm = (1 + bp.stretch()) / (1 + VOL * bp.sag());
        float vol = 1 / (float) Math.sqrt(1 + Math.max(bp.stretch(), 0));   // 壓扁時的變寬已經由 sag 給了
        for (int i = 0; i < p0.length; i += 3) {
            float x = p0[i], y = p0[i + 1], z = p0[i + 2];
            float h = clamp(y / BODY_H, 0, 1);
            float s = 1 + bp.sag() * sagProfile(h) * SAG_K;                 // 1. 重力下垂：底部外鼓
            float foot = (1 - smoothstep(0, FOOT_H * 2, h)) * bp.ground();  // 2. 貼地：壓平、再寬 4%
            s *= 1 + FOOT_W * foot;
            float wd = smoothstep(DOME_H, 1, h);                            // 3. 頂部圓頂
            s *= 1 - DOME_IN * wd;
            float rr = clamp((x * x + z * z) / 36f, 0, 1);
            float lift = DOME_UP * wd * (1 - rr);
            s *= 1 + bp.wobble() * (float) Math.sin(bp.t() * WOB_W + y * WOB_K);   // 5. 晃動
            s *= vol;                                                       // 4. 保持體積
            out[i] = x * s;
            out[i + 1] = (y * (1 - FOOT_PRESS * foot) + lift) * hm;
            out[i + 2] = z * s;
        }
    }

    /**
     * Partner 新增：在標準果凍變形之後再套體型輪廓（h 用變形前的高度算，動畫照常）。
     * - SABER（SR2 slime_saber，洋蔥形）：和一般身體一樣高、前後一樣長，只有左右兩側在高 2～9 往外鼓，
     *   高 5 最寬（一般身體的 1.30 倍，SR2 寬 15.3）；斜 45° 只鼓一點（1.08 倍）。
     *   正面下半（嘴巴一帶）往前鼓出最多 1.4 px 的口吻，劍齒掛在口吻上。
     * - GOLD（SR2 slime_gold，整隻水滴形）：先照 GOLD_K 放射比例表把頭頂、後上半顆頭撐出去（頭頂從正面看變尖），
     *   再從頭頂後方（仰角 62°）拉出往後的細尖，尖端在往後 9.3、高 13.2。
     * - SLOOMBER（SR2 夢境，鐘形水母圓頂）：上半拉高 1.12×、頂部圓潤微收（0.90×）、下緣略張（1.06×）。
     * - TWIN（SR2 雙子，蛋形／淚滴）：高 1.12×、上半收窄到 0.80×，頭頂往觀看者左邊（+x）歪 1.2 px。
     */
    /** Gold 水滴尖：拉的中心（靜止身體表面、頭頂後方仰角 62°）和尖端（往後 = +z）。 */
    static final float[] GOLD_DRIP_A = {0f, 6f + 6f * (float) Math.sin(Math.toRadians(62)), 6f * (float) Math.cos(Math.toRadians(62))};
    static final float[] GOLD_DRIP_T = {0f, 13.2f, 9.3f};
    static final float GOLD_DRIP_SIGMA = 1.6f;
    /**
     * Gold 對一般身體的放射比例：從身體中心 (0,6,0) 往各方向，SR2 slime_gold 的半徑 ÷ SR2 slime_default 的半徑
     * （從 SR2 模型量的，只存比例）。列＝仰角 20°..90°（每 5°，20° 以下都是 1），行＝方位 0°（臉前）..180°（正後方），每 10°。
     * 正後方那一行在仰角 ≤45° 是細尖本身（SR2 1.83），這裡改用旁邊那行，細尖交給 GOLD_DRIP 拉。
     */
    static final float[][] GOLD_K = {
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.01f, 1.01f, 1.01f},   // 20°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.01f, 1.01f, 1.01f, 1.01f},   // 25°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.02f, 1.03f, 1.02f, 1.02f, 1.02f},   // 30°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.03f, 1.04f, 1.06f, 1.07f, 1.07f},   // 35°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.01f, 1.02f, 1.03f, 1.05f, 1.07f, 1.09f, 1.09f},   // 40°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.02f, 1.03f, 1.05f, 1.07f, 1.11f, 1.15f, 1.15f},   // 45°
            {0.99f, 0.99f, 0.99f, 0.99f, 0.99f, 1.00f, 1.00f, 1.01f, 1.01f, 1.01f, 1.02f, 1.02f, 1.03f, 1.04f, 1.06f, 1.10f, 1.16f, 1.42f, 1.53f},   // 50°
            {0.99f, 0.99f, 0.99f, 0.99f, 1.00f, 1.00f, 1.00f, 1.01f, 1.01f, 1.01f, 1.03f, 1.03f, 1.04f, 1.06f, 1.08f, 1.11f, 1.21f, 1.37f, 1.46f},   // 55°
            {0.99f, 0.99f, 0.99f, 1.00f, 0.99f, 0.99f, 1.00f, 1.02f, 1.02f, 1.02f, 1.04f, 1.05f, 1.06f, 1.09f, 1.12f, 1.16f, 1.25f, 1.32f, 1.39f},   // 60°
            {1.00f, 1.00f, 1.00f, 1.00f, 0.99f, 0.99f, 1.01f, 1.02f, 1.03f, 1.02f, 1.04f, 1.06f, 1.08f, 1.10f, 1.13f, 1.18f, 1.23f, 1.28f, 1.32f},   // 65°
            {1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.01f, 1.02f, 1.02f, 1.03f, 1.05f, 1.07f, 1.08f, 1.10f, 1.12f, 1.15f, 1.19f, 1.22f, 1.25f},   // 70°
            {1.01f, 1.01f, 1.01f, 1.02f, 1.02f, 1.02f, 1.03f, 1.03f, 1.03f, 1.03f, 1.05f, 1.07f, 1.09f, 1.11f, 1.13f, 1.14f, 1.16f, 1.18f, 1.20f},   // 75°
            {1.04f, 1.04f, 1.04f, 1.04f, 1.04f, 1.04f, 1.04f, 1.05f, 1.05f, 1.05f, 1.06f, 1.07f, 1.09f, 1.10f, 1.11f, 1.13f, 1.14f, 1.15f, 1.16f},   // 80°
            {1.07f, 1.07f, 1.06f, 1.06f, 1.06f, 1.06f, 1.06f, 1.06f, 1.06f, 1.07f, 1.07f, 1.08f, 1.09f, 1.09f, 1.10f, 1.11f, 1.11f, 1.12f, 1.12f},   // 85°
            {1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f, 1.08f},   // 90°
    };
    /** 靜止身體上的拉伸中心被 GOLD_K 撐出去之後的位置（拉伸量從這裡算，尖端才會剛好落在 GOLD_DRIP_T）。 */
    static final float[] GOLD_DRIP_AS;
    static {
        float k = goldK(GOLD_DRIP_A[0], GOLD_DRIP_A[1] - 6f, GOLD_DRIP_A[2]), hm = 1f / (1f + VOL * SAG0);
        GOLD_DRIP_AS = new float[]{0f, 6f * hm + (GOLD_DRIP_A[1] - 6f) * hm * k, GOLD_DRIP_A[2] * k};
    }

    /** GOLD_K 雙線性內插；(dx,dy,dz) 是靜止頂點相對身體中心 (0,6,0) 的方向（臉朝 −z）。 */
    static float goldK(float dx, float dy, float dz) {
        float el = (float) Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        if (el <= 20f) return 1f;
        float az = (float) Math.toDegrees(Math.atan2(Math.abs(dx), -dz));
        float fi = (el - 20f) / 5f, fj = az / 10f;
        int i0 = Math.min((int) fi, GOLD_K.length - 2), j0 = Math.min((int) fj, GOLD_K[0].length - 2);
        float ti = Math.min(1f, fi - i0), tj = Math.min(1f, fj - j0);
        return GOLD_K[i0][j0] * (1 - ti) * (1 - tj) + GOLD_K[i0 + 1][j0] * ti * (1 - tj)
                + GOLD_K[i0][j0 + 1] * (1 - ti) * tj + GOLD_K[i0 + 1][j0 + 1] * ti * tj;
    }

    static void reshape(float[] p0, Shape shape, float[] out) {
        for (int i = 0; i < p0.length; i += 3) {
            float h = clamp(p0[i + 1] / BODY_H, 0, 1);
            float x = out[i], y = out[i + 1], z = out[i + 2];
            if (shape == Shape.SABER) {
                x *= saberBulge(p0[i], p0[i + 2], h);
                // 吻部不在這裡捏（身體網格太粗）：改由 saberMuzzle 高度場＋SlimeTraitMeshes 的細網格臉面做
            } else if (shape == Shape.HUNTER) {
                // 獵手：嘴巴一帶從身體輕輕捏出一個小口鼻（不是另外黏上的球）
                float front = smoothstep(0f, -4f, p0[i + 2]);
                float dx = p0[i] + 0.7f, dy = p0[i + 1] - 5.0f;
                float g = (float) Math.exp(-(dx * dx) / (2f * 2.6f * 2.6f) - (dy * dy) / (2f * 1.7f * 1.7f));
                z -= 0.95f * front * g;
                // SR2 獵手：下半身略寬，眼罩以上收成一個微微隆起的兜帽圓頂
                float hood = smoothstep(0.62f, 1.0f, h);
                float sc = (1.05f - 0.05f * smoothstep(0.35f, 0.60f, h)) * (1f - 0.05f * hood);
                x *= sc; z *= sc;
                float rr = clamp((p0[i] * p0[i] + p0[i + 2] * p0[i + 2]) / 36f, 0, 1);
                y = y * 0.96f + 0.45f * hood * (1f - rr);
            } else if (shape == Shape.GOLD) {
                // 1. 整隻水滴形：照 SR2 量的放射比例，從身體中心把頭頂、後上半顆頭撐出去
                float k = goldK(p0[i], p0[i + 1] - 6f, p0[i + 2]);
                if (k != 1f) {
                    float cy = 6f * y / Math.max(p0[i + 1], 1e-3f);   // 這個頂點所在高度縮放後的身體中心
                    x *= k; z *= k; y = cy + (y - cy) * k;
                }
                // 2. 細尖：以頭頂後方（仰角 62°）為中心的一塊，照高斯權重拉到尖端 (0, 13.2, 9.3)
                float ax = p0[i], ay = p0[i + 1] - GOLD_DRIP_A[1], az = p0[i + 2] - GOLD_DRIP_A[2];
                float d2 = ax * ax + (ay / 0.8f) * (ay / 0.8f) + az * az;
                float w = (float) Math.exp(-d2 / (2f * GOLD_DRIP_SIGMA * GOLD_DRIP_SIGMA));
                y += w * (GOLD_DRIP_T[1] - GOLD_DRIP_AS[1]);
                z += w * (GOLD_DRIP_T[2] - GOLD_DRIP_AS[2]);
            } else if (shape == Shape.SLOOMBER) {
                float s = 1.08f - 0.18f * smoothstep(0.28f, 0.95f, h);    // 鐘形：下寬上圓收
                x *= s; z *= s;
                float bellLift = 1.0f + 0.02f * smoothstep(0.25f, 1.0f, h);
                y *= bellLift;
            } else {
                float s = 1.04f - 0.24f * smoothstep(0.40f, 1.0f, h);
                x *= s; z *= s; y *= 1.12f;
                x += 1.2f * smoothstep(0.50f, 1.0f, h);
            }
            out[i] = x; out[i + 1] = y; out[i + 2] = z;
        }
    }

    /**
     * 水窪史萊姆專用液態變形，照 SR2 模型 slime_puddle_LOD0 的輪廓：
     * 寬 20 格、厚約 2 格的扁平裙擺，上面坐一顆底寬約 13 格的圓頂，頂端離地 7.9 格（模組單位，身體直徑 12 ＝ SR2 0.976）。
     * 做法：圓身體上每個頂點依「緯度」u（底極 0、赤道 0.5、頂極 1）對應到 SR2 輪廓上的同一個位置，方位角不變；
     * 再疊上下垂、拉伸、裙擺水波紋和晃動。Fire 共用這個形狀（使用者確認：Fire 跟 Puddle 一樣是液態水窪）。
     */
    // u → (半徑, 高)：外殼照 SR2 slime_puddle 量（u 的分段讓裙擺外緣分到足夠的頂點）
    static final float[][] PUDDLE_SHELL_PROFILE = {
            // 使用者「puddle 要再更加液態一點」＋SR2 實機圖：裙擺是貼地的薄水層 → 裙擺厚度約 ×0.6（原 0.50/1.10/1.70/2.15/2.50）
            {0.00f, 0.0f, 0.00f}, {0.22f, 7.3f, 0.00f}, {0.30f, 9.6f, 0.30f}, {0.36f, 10.0f, 0.66f},
            {0.42f, 9.7f, 1.00f}, {0.47f, 9.0f, 1.35f}, {0.52f, 7.0f, 2.20f}, {0.57f, 6.4f, 3.00f},
            {0.63f, 5.8f, 3.60f}, {0.70f, 5.35f, 4.50f}, {0.77f, 4.8f, 5.50f}, {0.84f, 4.1f, 6.40f},
            {0.90f, 3.3f, 7.00f}, {0.95f, 2.0f, 7.55f}, {1.00f, 0.0f, 7.90f}};
    // 內核：撐滿圓頂（離外殼約 1.3 格），圓頂才有 SR2 那種深藍；Fire 的紅核也靠它
    static final float[][] PUDDLE_CORE_PROFILE = {
            {0.00f, 0.0f, 0.70f}, {0.20f, 3.2f, 0.80f}, {0.35f, 4.6f, 1.40f}, {0.50f, 5.1f, 2.50f},
            {0.62f, 4.9f, 3.60f}, {0.78f, 4.0f, 4.90f}, {0.90f, 2.6f, 5.90f}, {1.00f, 0.0f, 6.40f}};
    /** 我們靜止時的 Pink 比 SR2 身體寬 1.067 倍（SAG0 下垂），水窪跟著同一個比例，疊圖才對得上。 */
    static final float PUDDLE_K = 1.067f;

    // Yolky 的蛋黃：u ≥ 0.57 跟 Puddle 圓頂一樣；下半收進蛋白裡（SR2 頂點色 R 通道：y 1.5～3.5 由白轉黃）
    static final float[][] YOLK_SHELL_PROFILE = {
            {0.00f, 0.0f, 1.00f}, {0.22f, 5.6f, 1.00f}, {0.30f, 6.2f, 1.20f}, {0.36f, 6.6f, 1.50f},
            {0.42f, 6.9f, 1.90f}, {0.47f, 7.0f, 2.25f}, {0.52f, 6.9f, 2.60f}, {0.57f, 6.4f, 3.00f},
            {0.63f, 5.8f, 3.60f}, {0.70f, 5.35f, 4.50f}, {0.77f, 4.8f, 5.50f}, {0.84f, 4.1f, 6.40f},
            {0.90f, 3.3f, 7.00f}, {0.95f, 2.0f, 7.55f}, {1.00f, 0.0f, 7.90f}};
    // Yolky 的不透明蛋黃核心：貼著蛋黃圓頂內側約 0.4 格，讓整顆蛋黃是飽和的金黃（Puddle 的小核心會讓圓頂只剩一層半透明殼，看起來很淡）
    static final float[][] YOLK_CORE_PROFILE = {
            {0.00f, 0.0f, 1.20f}, {0.20f, 4.5f, 1.30f}, {0.35f, 5.8f, 1.80f}, {0.50f, 6.1f, 2.60f},
            {0.62f, 5.4f, 3.60f}, {0.72f, 4.9f, 4.60f}, {0.82f, 4.3f, 5.60f}, {0.90f, 3.3f, 6.60f},
            {0.96f, 1.9f, 7.20f}, {1.00f, 0.0f, 7.40f}};
    // Yolky 的蛋白裙擺輪廓（從底面中心往外、往上，最後收進蛋黃底下）：(半徑, 高, 裙擺權重)
    static final float[][] YOLK_WHITE_PROFILE = {
            {0.0f, 0.02f, 1f}, {7.3f, 0.0f, 1f}, {9.6f, 0.5f, 1f}, {10.0f, 1.1f, 1f}, {9.7f, 1.7f, 1f},
            {9.0f, 2.15f, 0.8f}, {7.6f, 2.45f, 0.3f}, {6.2f, 2.6f, 0f}};

    /** 水窪族（Puddle、Fire、Yolky 蛋黃與蛋白）共用的動態：輪廓點 (R, Y) 在方位 ang 的位置。skirt＝裙擺權重（0 圓頂～1 外緣）。 */
    public static void puddleLathe(float R, float Y, float ang, float skirt, Params bp, float[] out) {
        float hmRest = 1f / (1f + VOL * SAG0);
        float hm = (1 + bp.stretch()) / (1 + VOL * bp.sag()) / hmRest;
        float vol = 1 / (float) Math.sqrt(1 + Math.max(bp.stretch(), 0));
        R *= PUDDLE_K; Y *= PUDDLE_K;
        R *= 1f + (bp.sag() - SAG0) * (0.45f + 0.55f * skirt);
        R *= 1f + skirt * (0.052f * (float) Math.sin(4f * ang + bp.t() * 2.2f)          // 使用者「更加液態」：水窪外緣再不規則一點（原 0.040／0.022）
                         + 0.028f * (float) Math.cos(3f * ang - bp.t() * 1.6f)
                         + 0.020f * (float) Math.sin(7f * ang + 1.3f + bp.t() * 1.1f));
        R *= 1f + bp.wobble() * 1.45f * (float) Math.sin(bp.t() * (WOB_W * 1.15f) + Y * WOB_K);
        R *= vol;
        float ny = Y * (1f + (hm - 1f) * (1f - 0.5f * skirt));
        out[0] = (float) Math.cos(ang) * R;
        out[1] = Math.max(0.05f, ny);
        out[2] = (float) Math.sin(ang) * R;
    }

    static void deformPuddle(float[] p0, Params bp, float[][] shellProf, float[][] coreProf, float[] out) {
        boolean core = p0 == CORE.pos || p0 == CORE_FAR.pos;
        float[][] prof = core ? coreProf : shellProf;
        // 未變形圓身體的幾何（= buildBase）：下半橢圓中心、上半橢圓中心、側／頂／底半徑
        float yLo = core ? 3.6f : 4.2f, yHi = core ? 5.0f : 6.0f;
        float rSide = core ? 4.0f : 6.0f, rTop = core ? 4.0f : 6.0f, rBot = core ? 2.6f : 4.2f;
        float[] tmp3 = new float[3];
        for (int i = 0; i < p0.length; i += 3) {
            float x = p0[i], y = p0[i + 1], z = p0[i + 2];
            float rho = (float) Math.sqrt(x * x + z * z);
            float u;
            if (y < yLo) u = 0.5f * (float) (Math.atan2(rho / rSide, (yLo - y) / rBot) / (Math.PI / 2));
            else if (y > yHi) u = 0.5f + 0.5f * (float) (Math.atan2((y - yHi) / rTop, rho / rSide) / (Math.PI / 2));
            else u = 0.5f;
            u = clamp(u, 0f, 1f);
            int k = 0;
            while (k < prof.length - 2 && u > prof[k + 1][0]) k++;
            float t = clamp((u - prof[k][0]) / (prof[k + 1][0] - prof[k][0]), 0f, 1f);
            float R = prof[k][1] + (prof[k + 1][1] - prof[k][1]) * t;
            float Y = prof[k][2] + (prof[k + 1][2] - prof[k][2]) * t;
            float skirt = 1f - smoothstep(0.30f, 0.52f, u);   // 裙擺外緣（含平台）
            puddleLathe(R, Y, (float) Math.atan2(z, x), skirt, bp, tmp3);
            out[i] = tmp3[0]; out[i + 1] = tmp3[1]; out[i + 2] = tmp3[2];
        }
    }

    /**
     * 焦油怪撲咬全身 3D 變形（非貼圖零件，直接把整顆 3D 果凍身體上下劈開張大嘴！精準對照 image_2 / image_3）：
     * - 整體保持寬扁厚實（比高還寬），不拉成長條幽靈狀；
     * - 上半部（y0 >= 7.2）適度上掀 +16°，保留厚實深黑焦油眉骨與右側向下突出的 3D 大黑尖牙；
     * - 下半部（y0 <= 2.8）保留厚實深黑下顎唇緣，大幅向前下方探出（-Z 前伸 + 加寬 24%）成巨型吞噬下巴；
     * - 正中央口部（3.0 < y0 < 7.2）頂點向體內深凹，直接在 3D 身體上拉出四面被深黑焦油包圍的立體發光巨口空腔！
     */
    public static void deformTarrBite(float[] p0, Params bp, float biteOpen, float[] out) {
        deform(p0, bp, Shape.STANDARD, out);
        // 焦油怪專屬有機寬矮蠕動輪廓（art_spec_v7 P2：寬 ×1.08、矮 ×0.88，外加 3 顆緩慢移動的低頻焦油鼓包）
        float t = bp.t();
        for (int i = 0; i < out.length; i += 3) {
            float x = out[i], y = out[i + 1], z = out[i + 2];
            float blob = 0.34f * (float) Math.sin(x * 0.42f + y * 0.35f + t * 1.15f)
                       + 0.24f * (float) Math.cos(z * 0.48f - y * 0.32f - t * 0.85f)
                       + 0.18f * (float) Math.sin((x - z) * 0.36f + t * 1.45f);
            float hMask = smoothstep(0.5f, 3.0f, y);
            float radScale = 1.08f + (blob * 0.045f) * hMask;
            out[i] = x * radScale;
            out[i + 1] = Math.max(0.08f, y * 0.88f + blob * 0.22f * hMask);
            out[i + 2] = z * radScale;
        }
        float open = clamp(biteOpen, 0f, 1f);
        if (open <= 0.005f) return;

        float pivotY = 5.2f, pivotZ = 2.6f;
        double angUp = Math.toRadians(16.0 * open);
        float cosU = (float) Math.cos(angUp), sinU = (float) Math.sin(angUp);

        for (int i = 0; i < out.length; i += 3) {
            float x0 = p0[i], y0 = p0[i + 1], z0 = p0[i + 2];
            float x = out[i], y = out[i + 1], z = out[i + 2];

            // 右側（模型空間 -X = 觀看者右側）標誌性大黑尖牙向下突出的不規則劈開線
            float bigFang = 1.35f * (float) Math.exp(-((x0 + 1.55f) / 1.10f) * ((x0 + 1.55f) / 1.10f));
            float splitY = 5.15f + 0.35f * (float) Math.sin(x0 * 0.72f + 0.4f) - bigFang * open;

            // 前半部權重（背面幾乎不動，正面大幅劈開變形）
            float front = smoothstep(2.8f, -4.4f, z0);
            float upperT = smoothstep(splitY - 1.1f, splitY + 1.1f, y0);
            float lowerT = 1f - upperT;

            // 1. 上顎適度向後上掀（保留厚實圓頂，不拉成細長條）
            float ry = y - pivotY, rz = z - pivotZ;
            float uy = pivotY + ry * cosU - rz * sinU;
            float uz = pivotZ + ry * sinU + rz * cosU;

            float ny = y + (uy - y) * upperT * (0.30f + 0.70f * front);
            float nz = z + (uz - z) * upperT * (0.30f + 0.70f * front);

            // 2. 下顎保留厚實唇高（不壓扁到地板！），改為大幅向前探出並往左右撐寬成巨型吞噬下巴
            float lowerJawLip = smoothstep(4.2f, 1.2f, y0) * front;
            nz -= 3.10f * open * lowerJawLip;
            // 下顎略微下沉一點點（保留至少 0.25~2.8 的厚實下唇厚度）
            ny -= 0.45f * open * smoothstep(4.2f, 2.2f, y0) * smoothstep(0.0f, 1.4f, y0) * front;

            // 3. 上顎右側大黑尖牙向下並微微向前突出（嚴格限定在眼睛下方 y0 < 7.2 的上唇，絕不拉扯到右眼！）
            float upperLipBand = smoothstep(4.4f, 5.8f, y0) * (1f - smoothstep(6.3f, 7.2f, y0)) * front;
            ny -= 1.55f * bigFang * open * upperLipBand;
            nz -= 1.00f * bigFang * open * upperLipBand;

            // 4. 整隻張嘴時橫向大幅撐寬（+22%），呈現原作寬大壓迫感的張嘴輪廓
            float nx = x * (1f + 0.22f * open * (0.45f + 0.55f * front) * (0.75f + 0.25f * lowerT));

            // 5. 正中央口部區域（介於上下厚黑唇之間）平滑向體內凹陷 3.0 px，保留真實 3D 口腔景深且無低模峭壁穿模！
            float inMouthX = 1f - smoothstep(3.8f, 5.2f, Math.abs(x0));
            float inMouthY = 1f - smoothstep(1.35f, 2.55f, Math.abs(y0 - splitY));
            float inMouthZ = smoothstep(-1.8f, -4.8f, z0);
            float cavity = inMouthX * inMouthY * inMouthZ * open;
            if (cavity > 0.001f) {
                nz += 3.0f * cavity;
                nx *= (1f - 0.05f * cavity);
            }

            // 6. 上顎頂部微前傾撲咬感
            nz -= 0.65f * open * smoothstep(2.0f, 11.0f, y0);

            out[i] = nx;
            out[i + 1] = Math.max(0.08f, ny);
            out[i + 2] = nz;
        }
    }

    /** 內核不可以穿出外殼：太高／太寬時把內核壓回去（= body_mesh.contain_core）。 */
    static void containCore(float[] cpos, float[] spos) {
        float st = -1e9f, ct = -1e9f, sr = 0, cr = 0;
        for (int i = 0; i < spos.length; i += 3) { st = Math.max(st, spos[i + 1]); sr = Math.max(sr, (float) Math.hypot(spos[i], spos[i + 2])); }
        for (int i = 0; i < cpos.length; i += 3) { ct = Math.max(ct, cpos[i + 1]); cr = Math.max(cr, (float) Math.hypot(cpos[i], cpos[i + 2])); }
        float ky = ct > st - CORE_TOP_GAP ? (st - CORE_TOP_GAP) / ct : 1;
        float kr = cr > sr - CORE_SIDE_GAP ? (sr - CORE_SIDE_GAP) / cr : 1;
        for (int i = 0; i < cpos.length; i += 3) { cpos[i] *= kr; cpos[i + 1] *= ky; cpos[i + 2] *= kr; }
    }

    /** 變形後重算法線：每個四邊形的面法線（面積加權）累加到焊接後的頂點。 */
    static void normals(float[] pos, int[] quads, float[] out) {
        java.util.Arrays.fill(out, 0);
        for (int q = 0; q < quads.length; q += 4) {
            int a = quads[q] * 3, b = quads[q + 1] * 3, c = quads[q + 2] * 3, d = quads[q + 3] * 3;
            float ux = pos[b] - pos[d], uy = pos[b + 1] - pos[d + 1], uz = pos[b + 2] - pos[d + 2];   // BL − TR
            float vx = pos[c] - pos[a], vy = pos[c + 1] - pos[a + 1], vz = pos[c + 2] - pos[a + 2];   // BR − TL
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            for (int k = 0; k < 4; k++) { int o = quads[q + k] * 3; out[o] += nx; out[o + 1] += ny; out[o + 2] += nz; }
        }
        for (int i = 0; i < out.length; i += 3) {
            float l = (float) Math.sqrt(out[i] * out[i] + out[i + 1] * out[i + 1] + out[i + 2] * out[i + 2]);
            if (l > 1e-9f) { out[i] /= l; out[i + 1] /= l; out[i + 2] /= l; }
        }
    }

    private static final Rest SHELL_REST = new Rest(SHELL.pos), CORE_REST = new Rest(CORE.pos), SHELL_FAR_REST = new Rest(SHELL_FAR.pos), CORE_FAR_REST = new Rest(CORE_FAR.pos);

    /** 一幀的變形結果（每個實體各一份，重複使用陣列，不要每幀 new）。 */
    public static final class Frame {
        private final float[] nsp = new float[SHELL.pos.length], nsn = new float[SHELL.pos.length], ncp = new float[CORE.pos.length], ncn = new float[CORE.pos.length];
        private final float[] fsp = new float[SHELL_FAR.pos.length], fsn = new float[SHELL_FAR.pos.length], fcp = new float[CORE_FAR.pos.length], fcn = new float[CORE_FAR.pos.length];
        /** 這一幀用的網格（近處或遠處）和變形後的位置、法線。 */
        Base shell = SHELL, core = CORE;
        float[] spos = nsp, snrm = nsn, cpos = ncp, cnrm = ncn;
        /** 遠處：用較粗的身體。由 SlimeBodyRenderer 在 compute 前決定，記在這裡切換才有遲滯。 */
        boolean far;

        public Frame compute(Params shell, Params core) {
            return compute(shell, core, Shape.STANDARD);
        }

        public Frame compute(Params shell, Params core, Shape shape) {
            boolean coarse = far && shape != Shape.PUDDLE && shape != Shape.YOLK;   // 水窪的肩線、裙擺靠每一圈頂點撐出來，不能取粗
            this.shell = coarse ? SHELL_FAR : SHELL;
            this.core = coarse ? CORE_FAR : CORE;
            spos = coarse ? fsp : nsp; snrm = coarse ? fsn : nsn; cpos = coarse ? fcp : ncp; cnrm = coarse ? fcn : ncn;
            deform(coarse ? SHELL_FAR_REST : SHELL_REST, shell, shape, spos);
            normals(spos, this.shell.quads, snrm);
            deform(coarse ? CORE_FAR_REST : CORE_REST, core, shape, cpos);
            containCore(cpos, spos);
            normals(cpos, this.core.quads, cnrm);
            return this;
        }

        /** 焦油怪專用：全身 3D 上下顎劈開變形，並把內核向後縮入避免擋住張開的立體巨口空腔。 */
        public Frame computeTarrBite(Params shell, Params core, float biteOpen) {
            deformTarrBite(SHELL.pos, shell, biteOpen, spos);
            normals(spos, SHELL.quads, snrm);
            deform(CORE.pos, core, Shape.STANDARD, cpos);
            if (biteOpen > 0.01f) {
                float shrink = 1f - 0.30f * biteOpen;
                for (int i = 0; i < cpos.length; i += 3) {
                    cpos[i] *= shrink;
                    cpos[i + 1] = cpos[i + 1] * shrink + 1.2f * biteOpen;
                    cpos[i + 2] = cpos[i + 2] * shrink + 2.6f * biteOpen; // 內核退往後側讓出 3D 巨口空腔
                }
            }
            containCore(cpos, spos);
            normals(cpos, CORE.quads, cnrm);
            return this;
        }
    }

    // ---- 3. 送出頂點 ------------------------------------------------------------
    /** 顏色 0..1 → ARGB，跟遊戲 VertexConsumer.setColor(float…) 的換算一樣。 */
    static int argb(float r, float g, float b, float a) {
        return ((int) (a * 255.0f) & 255) << 24 | ((int) (r * 255.0f) & 255) << 16 | ((int) (g * 255.0f) & 255) << 8 | (int) (b * 255.0f) & 255;
    }

    /**
     * 把四邊形直接寫進遊戲的緩衝區：每個格點只轉換一次、一次寫完整個頂點（遊戲的快速路徑），送出去的位元跟逐項寫 {@code vc} 完全一樣。
     * 中間不能再包一層逐頂點的轉送器：離線量過，轉送花的時間會吃掉少送頂點省下的大部分時間。
     * <p>看不到的四邊形在轉換法線、寫入之前就跳過，只有這三種情況：
     * <ul>
     * <li>這一層的渲染方式本來就會由顯示卡丟掉背面（{@link #layer}），先丟掉結果一樣。</li>
     * <li>{@link #closed}：不透明又封閉的零件（內核、金屬殼、岩石…），背面永遠被自己的正面擋住。</li>
     * <li>{@link #onlyLast}：同一片正反各送一次的不透明零件（耳朵、尾巴），先送的那一份一定被後送的蓋掉。</li>
     * </ul>
     * 半透明的外殼、翅膀、葉子、鬍鬚一律全送。「背對鏡頭」用最後的 pose（縮放、壓扁、旋轉、殘影都算進去），
     * 只有確定鏡頭在 pose 空間原點（world，見 SlimeBodyRenderer.View）時才會丟；不在 layer 裡面時全送。
     */
    static final class Draw {
        /** 走路晃動會讓真正的鏡頭離原點一點點（格）：四邊形要背對這個半徑裡的每一點才丟。 */
        static final float EYE_SLACK = 0.15f;
        /** 拍照、測試比對用：照舊全部送出。 */
        static boolean debugSendAll = false;
        private static final ThreadLocal<Draw> STATE = ThreadLocal.withInitial(Draw::new);

        /** 這一層不透明、鏡頭在外面：closed 有用。 */
        private boolean solid;
        /** 0 全送；1 丟掉看起來順時針的（正面逆時針）；-1 丟掉看起來逆時針的（emitRingGrid 舊繞向的零件）。 */
        private int front;
        /** 遠處：零件可以用較少的面。 */
        private boolean far;
        private float[] p = new float[0], n = p;      // 轉換過的位置、法線
        private int[] pAt = new int[0], nAt = pAt;    // 第幾張格點轉換的（省得每次清空）
        private int turn;
        private final float[] cell = new float[12];
        private final org.joml.Vector3f t = new org.joml.Vector3f();

        /**
         * 畫一層。顯示卡本來就不畫背面的（entityTranslucentCull、eyes）直接丟背面；不透明的預設全送，
         * 零件自己用 closed 標出可以丟的部分；其他半透明的全送。
         * @param world 鏡頭在 pose 空間的原點（世界裡的史萊姆；物品欄、圖鑑的不是）
         * @param outside 鏡頭在史萊姆外面（在裡面時看得到零件的內側，不丟）
         * @param far 遠處：零件可以用較少的面（見 {@link #far()}）
         */
        static void layer(net.minecraft.client.renderer.rendertype.RenderType type, boolean world, boolean outside, boolean far, Runnable draw) {
            boolean solid = !type.hasBlending();
            layer(solid, !solid && type.pipeline().isCull(), world, outside, far, draw);
        }

        /** solid 不透明層；gpuCull 顯示卡會丟背面的半透明層。 */
        static void layer(boolean solid, boolean gpuCull, boolean world, boolean outside, boolean far, Runnable draw) {
            Draw s = STATE.get();
            boolean wasSolid = s.solid, wasFar = s.far;
            int was = s.front;
            boolean on = world && !debugSendAll;
            s.solid = on && solid && outside;
            s.far = far;
            s.front = on && gpuCull ? 1 : 0;
            try {
                draw.run();
            } finally {
                s.solid = wasSolid;
                s.far = wasFar;
                s.front = was;
            }
        }

        /** 遠處的史萊姆：零件用較少的面。 */
        static boolean far() { return STATE.get().far; }

        /** part 是封閉的不透明零件；dir = 1 從外面看逆時針、-1 順時針。別的層（半透明、鏡頭在裡面）照樣全送。 */
        static void closed(int dir, Runnable part) {
            Draw s = STATE.get();
            if (!s.solid) { part.run(); return; }
            int was = s.front;
            s.front = dir;
            part.run();
            s.front = was;
        }

        /**
         * 同一片正反各送一次的零件（耳朵、尾巴），在不透明層只要送後面那一份：兩份位置相同，深度一樣時後畫的蓋掉先畫的，
         * 而不透明層兩面都畫，所以從哪一邊看到的本來就都是後面那一份。半透明層兩份會疊色，照舊都送。
         * 四個點不在同一平面時（尾巴），兩份切成三角形的對角線不同、不會完全重疊，也照舊都送。
         */
        static boolean onlyLast(float[] a, float[] b, float[] c, float[] d) {
            if (!STATE.get().solid) return false;
            float ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2], vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;   // 兩條對角線的公垂線
            float gap = nx * (b[0] - a[0]) + ny * (b[1] - a[1]) + nz * (b[2] - a[2]);       // 兩條對角線的距離 × |n|
            return gap * gap <= FLAT * FLAT * (nx * nx + ny * ny + nz * nz);
        }

        /**
         * 這一格切細之後的每一小塊都會因為背對鏡頭被丟掉（這樣就不用算它的顏色）。四邊形裡任何一點的法線都是四個角的法線的混合，
         * 所以四個角的法線對四個角的位置都背對鏡頭，整格就都背對。pos 是頂點座標，i0..i3 是四個角的起始索引。
         */
        static boolean cellAway(PoseStack.Pose pose, float[] pos, int i0, int i1, int i2, int i3) {
            Draw s = STATE.get();
            if (s.front == 0) return false;
            float[] c = s.cell;
            int[] idx = {i0, i1, i2, i3};
            for (int k = 0; k < 4; k++) {
                pose.pose().transformPosition(pos[idx[k]], pos[idx[k] + 1], pos[idx[k] + 2], s.t);
                c[k * 3] = s.t.x; c[k * 3 + 1] = s.t.y; c[k * 3 + 2] = s.t.z;
            }
            for (int k = 0; k < 4; k++) {
                int a = k * 3, b = (k + 1) % 4 * 3, e = (k + 3) % 4 * 3;
                float ux = c[b] - c[a], uy = c[b + 1] - c[a + 1], uz = c[b + 2] - c[a + 2], vx = c[e] - c[a], vy = c[e + 1] - c[a + 1], vz = c[e + 2] - c[a + 2];
                float nx = (uy * vz - uz * vy) * s.front, ny = (uz * vx - ux * vz) * s.front, nz = (ux * vy - uy * vx) * s.front;
                float need = EYE_SLACK * (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                for (int j = 0; j < 12; j += 3) if (nx * c[j] + ny * c[j + 1] + nz * c[j + 2] <= need) return false;
            }
            return true;
        }

        /** 算「平的」的容許誤差（身體像素，1/16 格）。 */
        private static final float FLAT = 0.0005f;

        /** closed 零件裡正反各送一次時，後送的那一份繞向相反。 */
        static void flip() {
            Draw s = STATE.get();
            if (s.solid) s.front = -s.front;
        }

        static int front() { return STATE.get().front; }

        private void room(int count) {
            if (pAt.length < count) {
                p = new float[count * 3];
                n = new float[count * 3];
                pAt = new int[count];
                nAt = new int[count];
                turn = 0;
            }
            if (++turn == 0) { java.util.Arrays.fill(pAt, 0); java.util.Arrays.fill(nAt, 0); turn = 1; }
        }

        /**
         * 一張格點網格。quads 每 4 個是一個四邊形的格點編號；col 每個格點的顏色（null = 全部用 flat）；
         * uv 每個角的貼圖座標（像素／64；null = 0.5, 0.5）；a 不是 null 時，四個角的 a 都小於 minA 的四邊形不送。
         */
        static void mesh(PoseStack.Pose pose, VertexConsumer vc, int[] quads, float[] pos, float[] nrm, int[] col, int flat, float[] uv,
                         int light, int overlay, float[] a, float minA) {
            Draw s = STATE.get();
            s.room(pos.length / 3);
            final float[] p = s.p, n = s.n;
            final int[] pAt = s.pAt, nAt = s.nAt;
            final int turn = s.turn, front = s.front;
            final org.joml.Matrix4f m = pose.pose();
            final org.joml.Vector3f t = s.t;
            for (int q = 0; q < quads.length; q += 4) {
                if (a != null && Math.max(Math.max(a[quads[q]], a[quads[q + 1]]), Math.max(a[quads[q + 2]], a[quads[q + 3]])) < minA) continue;
                for (int v = 0; v < 4; v++) {
                    int k = quads[q + v];
                    if (pAt[k] == turn) continue;
                    pAt[k] = turn;
                    int i = k * 3;
                    m.transformPosition(pos[i], pos[i + 1], pos[i + 2], t);
                    p[i] = t.x; p[i + 1] = t.y; p[i + 2] = t.z;
                }
                if (hidden(p, quads[q] * 3, quads[q + 1] * 3, quads[q + 2] * 3, quads[q + 3] * 3, front)) continue;
                for (int v = 0; v < 4; v++) {
                    int k = quads[q + v], i = k * 3;
                    if (nAt[k] != turn) {
                        nAt[k] = turn;
                        pose.transformNormal(nrm[i], nrm[i + 1], nrm[i + 2], t);
                        n[i] = t.x; n[i + 1] = t.y; n[i + 2] = t.z;
                    }
                    vc.addVertex(p[i], p[i + 1], p[i + 2], col != null ? col[k] : flat,
                            uv != null ? uv[(q + v) * 2] / 64f : 0.5f, uv != null ? uv[(q + v) * 2 + 1] / 64f : 0.5f,
                            overlay, light, n[i], n[i + 1], n[i + 2]);
                }
            }
        }

        private static final float[] MID = {0.5f, 0.5f};

        /** 單一個四邊形，一個顏色、一個法線。 */
        static void quad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d, int col,
                         float nx, float ny, float nz, int light, int overlay) {
            quad(pose, vc, a, b, c, d, MID, MID, MID, MID, col, col, col, col, nx, ny, nz, light, overlay);
        }

        static void quad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d, int ca, int cb, int cc, int cd,
                         float nx, float ny, float nz, int light, int overlay) {
            quad(pose, vc, a, b, c, d, MID, MID, MID, MID, ca, cb, cc, cd, nx, ny, nz, light, overlay);
        }

        static void quad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                         float[] ua, float[] ub, float[] uc, float[] ud, int ca, int cb, int cc, int cd,
                         float nx, float ny, float nz, int light, int overlay) {
            Draw s = STATE.get();
            s.room(4);
            final float[] p = s.p;
            final org.joml.Matrix4f m = pose.pose();
            final org.joml.Vector3f t = s.t;
            m.transformPosition(a[0], a[1], a[2], t); p[0] = t.x; p[1] = t.y; p[2] = t.z;
            m.transformPosition(b[0], b[1], b[2], t); p[3] = t.x; p[4] = t.y; p[5] = t.z;
            m.transformPosition(c[0], c[1], c[2], t); p[6] = t.x; p[7] = t.y; p[8] = t.z;
            m.transformPosition(d[0], d[1], d[2], t); p[9] = t.x; p[10] = t.y; p[11] = t.z;
            if (hidden(p, 0, 3, 6, 9, s.front)) return;
            pose.transformNormal(nx, ny, nz, t);
            vc.addVertex(p[0], p[1], p[2], ca, ua[0], ua[1], overlay, light, t.x, t.y, t.z);
            vc.addVertex(p[3], p[4], p[5], cb, ub[0], ub[1], overlay, light, t.x, t.y, t.z);
            vc.addVertex(p[6], p[7], p[8], cc, uc[0], uc[1], overlay, light, t.x, t.y, t.z);
            vc.addVertex(p[9], p[10], p[11], cd, ud[0], ud[1], overlay, light, t.x, t.y, t.z);
        }

        /** 單一個頂點，一律送出（薄片、半透明的零件）。 */
        static void vert(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float r, float g, float b, float a,
                         float u, float v, int overlay, int light, float nx, float ny, float nz) {
            org.joml.Vector3f p = pose.pose().transformPosition(x, y, z, new org.joml.Vector3f());
            org.joml.Vector3f n = pose.transformNormal(nx, ny, nz, new org.joml.Vector3f());
            vc.addVertex(p.x, p.y, p.z, argb(r, g, b, a), u, v, overlay, light, n.x, n.y, n.z);
        }

        /** 四邊形（p 裡的 4 個位移，順序同送出）的兩個三角形都背對鏡頭；front = 0 時一律 false。 */
        static boolean hidden(float[] p, int a, int b, int c, int d, int front) {
            return front != 0 && away(p, a, b, c, front) && away(p, c, d, a, front);
        }

        /** 這個三角形背對鏡頭（鏡頭在原點，容許 EYE_SLACK 的誤差）；面積 0 的三角形什麼都不會畫，也算。 */
        private static boolean away(float[] p, int a, int b, int c, int front) {
            float ax = p[a], ay = p[a + 1], az = p[a + 2];
            float ux = p[b] - ax, uy = p[b + 1] - ay, uz = p[b + 2] - az, vx = p[c] - ax, vy = p[c + 1] - ay, vz = p[c + 2] - az;
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float nn = nx * nx + ny * ny + nz * nz;
            if (nn == 0f) return true;
            float d = (nx * ax + ny * ay + nz * az) * front;
            return d > 0f && d * d > EYE_SLACK * EYE_SLACK * nn;
        }
    }

    /** 內核：RenderTypes.entityCutout(TEX)（26.3 無背面剔除 cutout）。 */
    public static void emitCore(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) {
        emit(pose, vc, f.core, f.cpos, f.cnrm, light, overlay, 1f);
    }

    /** 外殼：RenderTypes.entityTranslucent(TEX)（不剔除，背面也畫）。 */
    public static void emitShell(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) {
        emit(pose, vc, f.shell, f.spos, f.snrm, light, overlay, 1f);
    }

    /**
     * 同 emitCore／emitShell，但送給遊戲打光的法線往上偏 upBias（Hyper：SR2 全身亮度 ≥ 0.98，下半不能被方向打光壓暗；
     * 顏色明暗交給貼圖的上下漸層）。
     */
    public static void emitCoreLit(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay, float upBias) {
        emit(pose, vc, f.core, f.cpos, upNormals(f.cnrm, upBias), light, overlay, 1f);
    }

    public static void emitShellLit(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay, float upBias) {
        emit(pose, vc, f.shell, f.spos, upNormals(f.snrm, upBias), light, overlay, 1f);
    }

    private static float[] upNormals(float[] nrm, float upBias) {
        float[] o = new float[nrm.length];
        for (int i = 0; i < nrm.length; i += 3) {
            float x = nrm[i], y = nrm[i + 1] + upBias, z = nrm[i + 2];
            float l = (float) Math.sqrt(x * x + y * y + z * z);
            if (l < 1e-5f) { o[i + 1] = 1f; continue; }
            o[i] = x / l; o[i + 1] = y / l; o[i + 2] = z / l;
        }
        return o;
    }

    /**
     * Gold 液態金的顏色，照使用者給的 SR2 Gold 圖由上往下量（外觀審核 2026-12-18，身體高度百分比的中位數）：
     * 頂 15–30% (253,254,208)、30–45% (253,252,158)、45–60% (252,226,81)、60–75% (249,200,29)、75–90% (240,124,16)、
     * 底 90–100% (232,196,69) 是地面反光。GOLD_UY 是每一色對應的「法線在鏡頭畫面裡朝上的量」。
     */
    static final float[] GOLD_UY = {0.80f, 0.50f, 0.20f, -0.12f, -0.45f, -0.78f, -1.0f};
    static final float[][] GOLD_RAMP = {
            {253 / 255f, 254 / 255f, 212 / 255f}, {253 / 255f, 252 / 255f, 160 / 255f}, {252 / 255f, 226 / 255f, 81 / 255f},
            {249 / 255f, 200 / 255f, 29 / 255f}, {240 / 255f, 124 / 255f, 16 / 255f}, {240 / 255f, 124 / 255f, 16 / 255f},
            {232 / 255f, 196 / 255f, 69 / 255f}};
    static final float[] GOLD_SPEC = {0xFF / 255f, 0xFE / 255f, 0xEC / 255f};
    /** 下半流動條紋：深琥珀（SR2 圖嘴巴以下的深色紋）和夾在中間的亮黃反光。 */
    static final float[] GOLD_STREAK_DARK = {0x8C / 255f, 0x34 / 255f, 0x08 / 255f}, GOLD_STREAK_LIT = {0xFF / 255f, 0xD8 / 255f, 0x52 / 255f};

    /** 依 GOLD_UY／GOLD_RAMP 內插。 */
    static void goldRamp(float uy, float[] out) {
        if (uy >= GOLD_UY[0]) { System.arraycopy(GOLD_RAMP[0], 0, out, 0, 3); return; }
        for (int i = 1; i < GOLD_UY.length; i++)
            if (uy >= GOLD_UY[i]) { mix3(GOLD_RAMP[i - 1], GOLD_RAMP[i], (GOLD_UY[i - 1] - uy) / (GOLD_UY[i - 1] - GOLD_UY[i]), out); return; }
        System.arraycopy(GOLD_RAMP[GOLD_RAMP.length - 1], 0, out, 0, 3);
    }

    /**
     * Gold 的身體（使用者：「GOLD要做成不透明的金屬金」）：RenderTypes.entityCutout(WHITE)，不透明，不畫內核和果凍光澤。
     * 顏色在這裡算（不用 SR2 的 gold_sphere 貼圖）：依法線在「鏡頭畫面」裡朝上或朝下取 GOLD_RAMP
     * （頭頂淡檸檬黃 → 臉的高度飽和黃 → 下半亮橘 → 最底地面反光），頭頂左上一個小白色高光。
     * 水滴尖（頭頂後方）整條照上半身的亮黃走，下側朝下的法線不算成橘色。
     * 使用者：「讓黃金稍微流動」——顏色帶跟著時間慢慢起伏，下半最明顯（SR2 圖下半的流動斑紋），頭頂只動一點點。
     * 法線一律送「朝上」，遊戲的方向打光就不會再疊一次暗面。
     * @param cam 身體座標裡指向鏡頭的單位向量（MosaicGlass.toCamLocal）
     * @param time 秒（流動用）
     */
    public static void emitGoldMetal(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay, float[] cam, float time) {
        float vx = cam[0], vy = cam[1], vz = cam[2];
        float upx = -vx * vy, upy = 1f - vy * vy, upz = -vz * vy;            // 鏡頭畫面的「上」
        float ul = (float) Math.sqrt(upx * upx + upy * upy + upz * upz);
        if (ul < 1e-4f) { upx = 0f; upy = 0f; upz = 1f; } else { upx /= ul; upy /= ul; upz /= ul; }
        float lx = -vz, lz = vx;                                             // 鏡頭畫面的「左」（V × 上，水平）
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        if (ll > 1e-4f) { lx /= ll; lz /= ll; }
        float[] H = norm(vx + 0.75f * upx + 0.35f * lx, vy + 0.75f * upy, vz + 0.75f * upz + 0.35f * lz);   // 高光的法線：頭頂左上
        float[] H2 = norm(vx - 0.55f * upx - 0.6f * lx, vy - 0.55f * upy, vz - 0.55f * upz - 0.6f * lz);    // 第二個反光：右下（SR2 圖下半右邊的亮點）
        float[] ctx = {vx, vy, vz, upx, upy, upz, H[0], H[1], H[2], H2[0], H2[1], H2[2], time};
        // 身體網格每格約 11°，條紋和高光在這麼粗的格子上會變成鋸齒三角形：每格切成 GOLD_SUB×GOLD_SUB 小格，每個小格點各算一次顏色
        final int S = GOLD_SUB, W = S + 1;
        float[] gp = new float[W * W * 6], c = new float[3];
        Draw d = Draw.STATE.get();
        d.room(W * W);
        float[] p = d.p;
        int[] col = new int[W * W];
        pose.transformNormal(0f, 1f, 0f, d.t);
        final float nx = d.t.x, ny = d.t.y, nz = d.t.z;
        for (int q = 0; q < f.shell.quadCount(); q++) {
            int i0 = f.shell.quads[q * 4] * 3, i1 = f.shell.quads[q * 4 + 1] * 3, i2 = f.shell.quads[q * 4 + 2] * 3, i3 = f.shell.quads[q * 4 + 3] * 3;
            if (Draw.cellAway(pose, f.spos, i0, i1, i2, i3)) continue;
            for (int b = 0; b <= S; b++)
                for (int a = 0; a <= S; a++) {
                    float s0 = (float) a / S, t0 = (float) b / S;
                    float w0 = (1 - s0) * (1 - t0), w1 = s0 * (1 - t0), w2 = s0 * t0, w3 = (1 - s0) * t0;
                    int g = b * W + a, o = g * 6;
                    for (int j = 0; j < 3; j++) gp[o + j] = w0 * f.spos[i0 + j] + w1 * f.spos[i1 + j] + w2 * f.spos[i2 + j] + w3 * f.spos[i3 + j];
                    pose.pose().transformPosition(gp[o], gp[o + 1], gp[o + 2], d.t);
                    p[g * 3] = d.t.x; p[g * 3 + 1] = d.t.y; p[g * 3 + 2] = d.t.z;
                }
            int done = 0;                                                    // 顏色很貴：看得到的小格用到哪個點才算哪個點
            for (int b = 0; b < S; b++)
                for (int a = 0; a < S; a++) {
                    int g0 = b * W + a, g1 = g0 + 1, g2 = g1 + W, g3 = g0 + W;
                    if (Draw.hidden(p, g0 * 3, g1 * 3, g2 * 3, g3 * 3, d.front)) continue;
                    for (int v = 0; v < 4; v++) {
                        int g = v == 0 ? g0 : v == 1 ? g1 : v == 2 ? g2 : g3, o = g * 6;
                        if ((done >> g & 1) == 0) {
                            done |= 1 << g;
                            float s0 = (float) (g % W) / S, t0 = (float) (g / W) / S;
                            float w0 = (1 - s0) * (1 - t0), w1 = s0 * (1 - t0), w2 = s0 * t0, w3 = (1 - s0) * t0;
                            for (int j = 0; j < 3; j++) gp[o + 3 + j] = w0 * f.snrm[i0 + j] + w1 * f.snrm[i1 + j] + w2 * f.snrm[i2 + j] + w3 * f.snrm[i3 + j];
                            float nl = (float) Math.sqrt(gp[o + 3] * gp[o + 3] + gp[o + 4] * gp[o + 4] + gp[o + 5] * gp[o + 5]);
                            if (nl > 1e-5f) { gp[o + 3] /= nl; gp[o + 4] /= nl; gp[o + 5] /= nl; }
                            goldColor(gp, o, ctx, c);
                            col[g] = argb(c[0], c[1], c[2], 1f);
                        }
                        vc.addVertex(p[g * 3], p[g * 3 + 1], p[g * 3 + 2], col[g], 0.5f, 0.5f, overlay, light, nx, ny, nz);
                    }
                }
        }
    }

    /** Gold 身體每一格切幾份（顏色在小格點上算，條紋、高光才不會被粗網格切成鋸齒）。 */
    static final int GOLD_SUB = 4;

    /** 一個表面點的 Gold 顏色。g[o..o+2] 位置、g[o+3..o+5] 法線；ctx = 鏡頭方向、鏡頭畫面的上、兩個高光法線、時間。 */
    static void goldColor(float[] g, int o, float[] ctx, float[] c) {
        float px = g[o], py = g[o + 1], pz = g[o + 2], nx = g[o + 3], ny = g[o + 4], nz = g[o + 5];
        float vx = ctx[0], vy = ctx[1], vz = ctx[2], upx = ctx[3], upy = ctx[4], upz = ctx[5], time = ctx[12];
        float uy0 = nx * upx + ny * upy + nz * upz;
        // 水滴尖：頭頂後上方那一塊（往後 z>1、高 y>7）整條當上半身，連尖根下面朝下的那一片也算
        float tip = smoothstep(7.0f, 9.0f, py) * smoothstep(1.0f, 3.5f, pz);
        float uy = uy0 + (Math.max(uy0, 0.35f) - uy0) * tip;
        // 流動（使用者：「讓黃金稍微流動」）：沿身體往下慢慢流的彎曲條紋，把顏色帶上下推（下半推得多）
        float warp = 0.55f * (float) Math.sin(0.9f * px + 0.7f * pz + 0.6f * time) + 0.45f * (float) Math.sin(1.3f * pz - 0.8f * px - 0.45f * time);
        float flow = (float) Math.sin(1.15f * py + 1.6f * warp + 1.1f * time);
        float lower = 1f - smoothstep(-0.1f, 0.5f, uy);
        uy += (0.05f + 0.15f * lower) * flow * (1f - tip);
        goldRamp(uy, c);
        // 使用者：「還是缺漏一點深色部分 光澤感不夠」——SR2 圖嘴巴以下有跟著流的深琥珀條紋，旁邊夾亮黃反光
        float low = smoothstep(-0.02f, -0.32f, uy0) * (1f - tip);
        mix3(c, GOLD_STREAK_DARK, 0.82f * low * smoothstep(-0.35f, -0.85f, flow), c);
        mix3(c, GOLD_STREAK_LIT, 0.55f * low * smoothstep(0.55f, 0.95f, flow), c);
        // 下緣輪廓那一圈是地面反光 (232,196,69)（SR2 圖最下面那一圈偏黃）：側對鏡頭、又在下半的地方
        float ndv = Math.max(0f, nx * vx + ny * vy + nz * vz);
        mix3(c, GOLD_RAMP[GOLD_RAMP.length - 1], 0.85f * smoothstep(0.35f, 0.8f, 1f - ndv) * smoothstep(0.05f, -0.35f, uy0), c);
        // 光澤：頭頂左上一個銳利白點＋外圍一圈柔光，右下一個小反光
        float hd = Math.max(0f, nx * ctx[6] + ny * ctx[7] + nz * ctx[8]);
        float hd2 = Math.max(0f, nx * ctx[9] + ny * ctx[10] + nz * ctx[11]);
        float spec = Math.min(1f, (float) Math.pow(hd, 160) + 0.38f * (float) Math.pow(hd, 14) + 0.55f * (float) Math.pow(hd2, 90));
        mix3(c, GOLD_SPEC, spec, c);
    }

    static void mix3(float[] a, float[] b, float t, float[] out) {
        for (int j = 0; j < 3; j++) out[j] = a[j] + (b[j] - a[j]) * t;
    }

    /** 量子史萊姆專用：平移縮放的同網格半透明殘影複製（取代舊版方塊殘影）。 */
    public static void emitShellOffset(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay,
                                       float dx, float dy, float dz, float scale, float r, float g, float b, float alpha) {
        float[] pos = new float[f.spos.length];
        for (int i = 0; i < pos.length; i += 3) { pos[i] = f.spos[i] * scale + dx; pos[i + 1] = f.spos[i + 1] * scale + dy; pos[i + 2] = f.spos[i + 2] * scale + dz; }
        Draw.mesh(pose, vc, f.shell.quads, pos, f.snrm, null, argb(r, g, b, alpha), f.shell.uv, light, overlay, null, 0f);
    }

    /** 菲涅耳外層：越接近輪廓（法線和視線越垂直）越不透明，正面中間透明。Boom 用來讓黃色燃料中心柔和過渡到紅橘邊緣。
     *  (tx,ty,tz)＝身體局部座標裡指向相機的單位向量；繞身體中心 (0,cy0,0) 放大 scale 倍，不和外殼共面。 */
    public static void emitShellFresnel(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay,
                                        float tx, float ty, float tz, float cy0, float scale, float r, float g, float b, float maxA, float pw) {
        float[] pos = new float[f.spos.length], nrm = f.snrm;
        int[] argb = new int[f.shell.vertexCount()];
        for (int k = 0, i = 0; k < argb.length; k++, i += 3) {
            float nd = Math.max(0f, nrm[i] * tx + nrm[i + 1] * ty + nrm[i + 2] * tz);
            argb[k] = argb(r, g, b, maxA * (float) Math.pow(1f - nd, pw));
            pos[i] = f.spos[i] * scale; pos[i + 1] = cy0 + (f.spos[i + 1] - cy0) * scale; pos[i + 2] = f.spos[i + 2] * scale;
        }
        Draw.mesh(pose, vc, f.shell.quads, pos, nrm, argb, 0, f.shell.uv, light, overlay, null, 0f);
    }

    /** Twin 換色：由下往上擴散的漸變遮罩（blend 0..1）；core=true 畫內核，否則畫外殼。 */
    public static void emitWipe(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay,
                                boolean core, float scale, float blend) {
        Base m = core ? f.core : f.shell;
        float[] pos = core ? f.cpos : f.spos, nrm = core ? f.cnrm : f.snrm;
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int i = 1; i < pos.length; i += 3) { lo = Math.min(lo, pos[i]); hi = Math.max(hi, pos[i]); }
        float span = Math.max(1e-3f, hi - lo);
        float[] out = new float[pos.length];
        int[] argb = new int[m.vertexCount()];
        for (int k = 0, i = 0; k < argb.length; k++, i += 3) {
            float t = (pos[i + 1] - lo) / span;
            argb[k] = argb(1f, 1f, 1f, Math.max(0f, Math.min(1f, blend * 1.8f - t * 0.8f)));
            out[i] = pos[i] * scale; out[i + 1] = pos[i + 1] * scale; out[i + 2] = pos[i + 2] * scale;
        }
        Draw.mesh(pose, vc, m.quads, out, nrm, argb, 0, m.uv, light, overlay, null, 0f);
    }

    /** 身體的四邊形反過來排（近處、遠處）；和一整顆身體都一樣的法線。 */
    private static final int[] SHELL_INSIDE_OUT = insideOut(SHELL.quads), SHELL_FAR_INSIDE_OUT = insideOut(SHELL_FAR.quads);
    private static final float[] AURA_NORMAL = new float[SHELL.pos.length];
    static {
        for (int i = 0; i < AURA_NORMAL.length; i += 3) { AURA_NORMAL[i + 1] = 1f; AURA_NORMAL[i + 2] = -0.35f; }
    }

    private static int[] insideOut(int[] quads) {
        int[] q = new int[quads.length];
        for (int i = 0; i < q.length; i++) q[i] = quads[i ^ 3];
        return q;
    }

    /**
     * Shadow Slime: an unstable smoky aura -- a slightly larger copy of the shell whose surface keeps bubbling in
     * and out (travelling bumps), drawn translucent grey around the dark body like the SR2 icon's wobbly rim.
     */
    public static void emitUnstableAura(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay,
                                        float time, float r, float g, float b, float alpha) {
        Base m = f.shell;
        float[] pos = f.spos, nrm = f.snrm;
        float cx = 0, cy = 0, cz = 0;
        int n = m.vertexCount();
        for (int i = 0; i < n; i++) { cx += pos[i * 3]; cy += pos[i * 3 + 1]; cz += pos[i * 3 + 2]; }
        cx /= n; cy /= n; cz /= n;
        float[] out = new float[pos.length];
        int[] argb = new int[n];
        for (int v = 0, i = 0; v < n; v++, i += 3) {
            float px = pos[i] - cx, py = pos[i + 1] - cy, pz = pos[i + 2] - cz;
            float len = (float) Math.sqrt(px * px + py * py + pz * pz) + 1e-4f;
            float ux = px / len, uy = py / len, uz = pz / len;
            float bump = 0.55f * (float) Math.sin(ux * 4.1f + time * 2.3f) * (float) Math.sin(uz * 3.7f - time * 1.9f)
                    + 0.35f * (float) Math.sin(uy * 5.3f + ux * 2.0f - time * 3.1f)
                    + 0.25f * (float) Math.sin((ux + uz) * 7.0f + time * 4.2f);
            float bloat = Math.max(0f, bump);
            float k = 1.13f + 0.08f * bump + 0.26f * bloat * bloat + 0.06f * Math.max(0f, uy);
            argb[v] = argb(r, g, b, alpha * (0.85f + 0.15f * (float) Math.sin(time * 5.0f + ux * 6.0f + uy * 4.0f)));
            out[i] = cx + px * k; out[i + 1] = cy + py * k; out[i + 2] = cz + pz * k;
        }
        // reversed winding: with back-face culling only the far side shows -> a rim around the silhouette
        // flat, evenly lit grey like the icon rim
        Draw.mesh(pose, vc, m == SHELL ? SHELL_INSIDE_OUT : SHELL_FAR_INSIDE_OUT, out, AURA_NORMAL, argb, 0, null, light, overlay, null, 0f);
    }

    static void emit(PoseStack.Pose pose, VertexConsumer vc, Base m, float[] pos, float[] nrm, int light, int overlay, float a) {
        Draw.mesh(pose, vc, m.quads, pos, nrm, null, argb(1f, 1f, 1f, a), m.uv, light, overlay, null, 0f);
    }

    /** 每個頂點沿自己的法線往外 d。 */
    private static float[] pushed(float[] pos, float[] nrm, float d) {
        float[] o = new float[pos.length];
        for (int i = 0; i < o.length; i++) o[i] = pos[i] + nrm[i] * d;
        return o;
    }

    static final float[] SHEEN_DIR2 = norm(-0.36f, 0.52f, -0.78f);

    /** 光澤：RenderTypes.entityTranslucentCull(WHITE)，頂點色 = 頂部大片柔光＋濕潤高光點＋鼓起處的地面反光。 */
    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float[] sheenRgb, float[] bounceRgb, float sheenBoost) {
        float[] a = new float[f.shell.vertexCount()], col = new float[f.shell.vertexCount() * 3];
        sheen(f.spos, f.snrm, a, col, sheenRgb, bounceRgb, sheenBoost);
        int[] argb = new int[a.length];
        for (int k = 0; k < a.length; k++) argb[k] = argb(col[k * 3], col[k * 3 + 1], col[k * 3 + 2], a[k]);
        Draw.mesh(pose, vc, f.shell.quads, pushed(f.spos, f.snrm, 0.01f), f.snrm, argb, 0, null, light, OverlayTexture.NO_OVERLAY, a, 0.004f);
    }

    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float[] sheenRgb, float[] bounceRgb) {
        emitSheen(pose, vc, f, light, sheenRgb, bounceRgb, 1.0f);
    }

    public static void emitSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light) {
        emitSheen(pose, vc, f, light, SHEEN_RGB, BOUNCE_RGB, 1.0f);
    }

    /** = body_mesh.sheen_alpha（含蜂蜜等高光澤物種的銳利濕潤高光，保留金黃果凍本體不泛白） */
    static void sheen(float[] pos, float[] nrm, float[] aOut, float[] colOut, float[] sheenRgb, float[] bounceRgb, float sheenBoost) {
        float extra = Math.max(0f, sheenBoost - 1.0f);
        float maxAlpha = extra > 0.01f ? 0.94f : 0.90f;
        for (int k = 0; k < aOut.length; k++) {
            int i = k * 3;
            float h = clamp(pos[i + 1] / BODY_H, 0, 1);
            float nd = nrm[i] * SHEEN_DIR[0] + nrm[i + 1] * SHEEN_DIR[1] + nrm[i + 2] * SHEEN_DIR[2];
            // 扁平低裙擺（水窪外緣）避免大片白霧反光蓋掉透明水藍本色，高光集中在圓頂與斜坡
            float domeFade = 0.28f + 0.72f * smoothstep(0.08f, 0.34f, h);
            float gloss = SHEEN_A * (1f + extra * 0.35f) * smoothstep(0.60f, 0.97f, nd) * domeFade;
            float spec = 0f;
            if (extra > 0.01f) {
                float nd2 = nrm[i] * SHEEN_DIR2[0] + nrm[i + 1] * SHEEN_DIR2[1] + nrm[i + 2] * SHEEN_DIR2[2];
                // 銳利濕潤高光點（只亮在受光最高點，不覆蓋整片裙擺與臉部）
                // 審核 P2（Puddle 正面頭頂 S0.33、Boom 頭頂洗白 17%）：低 boost（<1.08）的物種高光點跟著變弱
                float specK = clamp(extra / 0.08f, 0.35f, 1f);
                spec = specK * (0.78f * smoothstep(0.86f, 0.99f, nd) + 0.50f * smoothstep(0.88f, 0.995f, nd2)) * domeFade;
            }
            float bounce = h < 0.35f ? BOUNCE_A * (1f + extra * 0.45f) * clamp(1 - Math.abs(nrm[i + 1] + 0.12f) / 0.3f, 0, 1) * clamp(-nrm[i + 2] + 0.3f, 0, 1) : 0;
            float a = gloss + spec + bounce;
            float tBounce = a > 1e-6f ? bounce / a : 0;
            float tSpec = a > 1e-6f ? clamp(spec / a * 1.25f, 0f, 1f) : 0;
            aOut[k] = Math.min(a, maxAlpha);
            for (int c = 0; c < 3; c++) {
                float baseCol = sheenRgb[c] * (1 - tBounce) + bounceRgb[c] * tBounce;
                float specCol = c == 2 ? 0.93f : 1.0f; // 亮金白高光點
                colOut[i + c] = baseCol * (1 - tSpec) + specCol * tSpec;
            }
        }
    }

    /** 野化面容微黑暗影：直接沿外殼 8×8 曲面法線 +0.018 疊加依物種色相偏移的平滑暗影，完美貼合圓角曲面不穿模。 */
    public static void emitFeralShade(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, float feral, float[] shadeRgb) {
        if (feral <= 0.01f) return;
        float[] a = new float[f.shell.vertexCount()];
        for (int k = 0; k < a.length; k++) {
            int i = k * 3;
            float h = clamp(f.spos[i + 1] / BODY_H, 0, 1);
            float front = smoothstep(0.05f, 0.85f, -f.snrm[i + 2]);
            float lower = 1.0f - 0.52f * smoothstep(0.35f, 0.92f, h);
            a[k] = clamp(0.46f * feral * front * lower, 0f, 0.52f);
        }
        int[] argb = new int[a.length];
        for (int k = 0; k < a.length; k++) argb[k] = argb(shadeRgb[0], shadeRgb[1], shadeRgb[2], a[k]);
        Draw.mesh(pose, vc, f.shell.quads, pushed(f.spos, f.snrm, 0.018f), f.snrm, argb, 0, null, light, OverlayTexture.NO_OVERLAY, a, 0.004f);
    }

    /**
     * 蜂蜜史萊姆／蜂蜜混種標誌性的「三格焦糖琥珀六角蜂巢冠」（對照 SR2 實機 ds_honey.jpg / ds_honey_gordo.jpg）：
     * 上排 2 格 ＋ 下排中央 1 格，前傾 52° 貼合於變形後的額頭斜面上，採用柔和淺焦糖色與低對比柔邊，融入果凍體色。
     */
    public static void emitHoneycombCrown(PoseStack.Pose pose, VertexConsumer vc, Params shellP, int light, int overlay) {
        emitHoneycombCrown(pose, vc, shellP, light, overlay, null);
    }

    public static void emitHoneycombCrown(PoseStack.Pose pose, VertexConsumer vc, Params shellP, int light, int overlay, float[] baseRgb) {
        // 錨點設在額頭前斜面（y=9.8, z=-4.8），隨果凍呼吸／壓扁即時變形
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        float[] base = new float[3], anchor = new float[3];
        roundPoint(0f, 9.8f, -4.8f, lo, hi, RADII_SHELL, base);
        deform(base, shellP, anchor);

        // 沿著額頭圓頂前傾 52°（讓正面與 3/4 視角都清楚看到三格蜂巢的六角平面）
        double tilt = Math.toRadians(52.0);
        float cosT = (float) Math.cos(tilt), sinT = (float) Math.sin(tilt);

        // 3 格六角蜂巢中心（上排 2 格 ＋ 下排中央 1 格朝眉心）
        float cellR = 1.42f;
        float hexH = 0.64f;
        float dx = cellR * 0.90f;
        float dz = cellR * 1.48f;
        float[][] centers = {
            {-dx,  dz * 0.48f},   // 左上格
            { dx,  dz * 0.48f},   // 右上格
            { 0f, -dz * 0.52f},   // 下中格（朝眉心）
        };

        // 蜂巢冠色彩跟隨主體底色（蜂蜜本體維持淺暖焦糖色；粉紅蜂蜜 Largo 呈現柔粉蜂巢；閃光蜂蜜呈現淡紫蜂巢！）
        float[] colRim, colTop, colSide, colEdge;
        if (baseRgb == null) {
            // SR2 圖示的蜂巢 (150,90,54)、暗面 (114,66,30)（舊的 (188,126,64) 太淺）
            colRim  = new float[]{0xAE / 255f, 0x6C / 255f, 0x42 / 255f};
            colTop  = new float[]{0x96 / 255f, 0x5A / 255f, 0x36 / 255f};
            colSide = new float[]{0x82 / 255f, 0x4C / 255f, 0x28 / 255f};
            colEdge = new float[]{0x72 / 255f, 0x42 / 255f, 0x1E / 255f};
        } else {
            colRim  = new float[]{clamp(baseRgb[0] * 0.78f + 0.22f, 0, 1), clamp(baseRgb[1] * 0.78f + 0.22f, 0, 1), clamp(baseRgb[2] * 0.78f + 0.22f, 0, 1)};
            colTop  = new float[]{clamp(baseRgb[0] * 0.94f, 0, 1),         clamp(baseRgb[1] * 0.94f, 0, 1),         clamp(baseRgb[2] * 0.94f, 0, 1)};
            colSide = new float[]{clamp(baseRgb[0] * 0.82f, 0, 1),         clamp(baseRgb[1] * 0.82f, 0, 1),         clamp(baseRgb[2] * 0.82f, 0, 1)};
            colEdge = new float[]{clamp(baseRgb[0] * 0.74f, 0, 1),         clamp(baseRgb[1] * 0.74f, 0, 1),         clamp(baseRgb[2] * 0.74f, 0, 1)};
        }
        int crownLight = LightCoordsUtil.lightCoordsWithEmission(light, 6);

        for (float[] c : centers) {
            emitHexCell(pose, vc, anchor, cosT, sinT, c[0], c[1], cellR, hexH, colRim, colTop, colSide, colEdge, crownLight, overlay);
        }
    }

    private static void emitHexCell(PoseStack.Pose pose, VertexConsumer vc, float[] anchor, float cosT, float sinT,
                                    float cu, float cv, float r, float h,
                                    float[] colRim, float[] colTop, float[] colSide, float[] colEdge, int light, int overlay) {
        float rOuter = r * 0.94f;
        float rInner = r * 0.76f;
        float yBase = -0.48f;
        float yTop  = h;
        float yDish = h - 0.03f;

        float[][] bOut = new float[6][3], tOut = new float[6][3], tIn = new float[6][3];
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(30.0 + 60.0 * i); // 尖頂朝前後（標準蜂巢排版）
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            toCrownWorld(cu + rOuter * ca, yBase, cv + rOuter * sa, anchor, cosT, sinT, bOut[i]);
            toCrownWorld(cu + rOuter * ca, yTop,  cv + rOuter * sa, anchor, cosT, sinT, tOut[i]);
            toCrownWorld(cu + rInner * ca, yDish, cv + rInner * sa, anchor, cosT, sinT, tIn[i]);
        }
        float[] centerDish = new float[3];
        toCrownWorld(cu, yDish - 0.01f, cv, anchor, cosT, sinT, centerDish);

        // 朝上偏置法線，搭配正向 CCW 繞序讓蜂巢頂面柔和受光
        float nTopX = 0f, nTopY = 0.96f, nTopZ = -0.28f;

        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            double midAng = Math.toRadians(60.0 + 60.0 * i);
            float snx = (float) Math.cos(midAng) * 0.35f;
            float snz = (float) Math.sin(midAng) * 0.35f;
            float[] sideN = norm(snx, 0.88f, snz * cosT);
            float[] sideCol = (i == 0 || i == 5) ? colEdge : colSide;

            // 嚴格正向 CCW 繞序（從外部看逆時針，避免雙面著色翻轉法線導致變暗）
            // 1. 側壁
            putQuad(pose, vc, tOut[j], bOut[j], bOut[i], tOut[i], sideCol, light, overlay, sideN[0], sideN[1], sideN[2]);
            // 2. 蜂巢頂部厚稜框（淺蜂蜜高光邊）
            putQuad(pose, vc, tOut[i], tIn[i], tIn[j], tOut[j], colRim, light, overlay, nTopX, nTopY, nTopZ);
            // 3. 蜂巢格內平滑暖焦糖面（退化四邊形＝三角形）
            putQuad(pose, vc, centerDish, tIn[j], tIn[i], tIn[i], colTop, light, overlay, nTopX, nTopY, nTopZ);
        }
    }

    private static void toCrownWorld(float lu, float lh, float lv, float[] anchor, float cosT, float sinT, float[] out) {
        // 局部 (lu, lh, lv) 繞 X 軸前傾 tilt：+lh 往 (0, cosT, -sinT)，+lv 往 (0, sinT, cosT)
        out[0] = anchor[0] + lu;
        out[1] = anchor[1] + lh * cosT + lv * sinT;
        out[2] = anchor[2] - lh * sinT + lv * cosT;
    }

    private static void putQuad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                float[] rgb, int light, int overlay, float nx, float ny, float nz) {
        Draw.quad(pose, vc, a, b, c, d, argb(rgb[0], rgb[1], rgb[2], 1f), nx, ny, nz, light, overlay);
    }

    static final float[] HALO_RGB = {0xFF / 255f, 0x86 / 255f, 0xB4 / 255f};

    /** 光暈：Minecraft 26.3 的 RenderTypes.eyes(WHITE)（depthWrite=false）輪廓柔光。glow：夜間 1、Radiant 1.5。 */
    public static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow, float[] haloRgb) {
        int[] argb = new int[f.shell.vertexCount()];
        for (int k = 0, i = 0; k < argb.length; k++, i += 3) {
            float rim = haloRim(f.snrm[i] * toCamX + f.snrm[i + 1] * toCamY + f.snrm[i + 2] * toCamZ);
            argb[k] = argb(haloRgb[0], haloRgb[1], haloRgb[2], clamp(rim * 0.58f * glow, 0f, 0.88f));
        }
        Draw.mesh(pose, vc, f.shell.quads, pushed(f.spos, f.snrm, HALO_OUT), f.snrm, argb, 0, null, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0f);
    }

    public static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow) {
        emitHalo(pose, vc, f, toCamX, toCamY, toCamZ, glow, HALO_RGB);
    }

    static float haloRim(float nDotView) {
        float c = Math.abs(nDotView);
        return clamp(0.18f + 1.65f * (float) Math.pow(1 - c, 1.45), 0, 1.45f);
    }

    /**
     * 焦油怪微弱柔光反光（art_spec_v7 P0.1）：
     * 只在左上方留下柔和的小面積焦油濕潤高光（跟隨環境光，不用 FULL_BRIGHT），
     * 完全移除整片紫綠塑膠油膜與低模斜線反光，讓純黑焦油本體成為主角。
     */
    public static void emitTarrOilSheen(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light) {
        int n = f.shell.vertexCount();
        float[] a = new float[n];
        for (int k = 0; k < n; k++) {
            int i = k * 3;
            float nx = f.snrm[i], ny = f.snrm[i + 1], nz = f.snrm[i + 2];
            float nd = nx * SHEEN_DIR[0] + ny * SHEEN_DIR[1] + nz * SHEEN_DIR[2];
            // 僅左上方小塊柔光，alpha 上限 0.22，不搶走深黑本體與發光嘴部對比
            a[k] = 0.22f * smoothstep(0.78f, 0.98f, nd);
        }
        int[] argb = new int[n];
        for (int k = 0; k < n; k++) argb[k] = argb(0.88f, 0.84f, 0.96f, a[k]);
        Draw.mesh(pose, vc, f.shell.quads, pushed(f.spos, f.snrm, 0.012f), f.snrm, argb, 0, null, light, OverlayTexture.NO_OVERLAY, a, 0.01f);
    }

    /**
     * 焦油怪「細發光彩虹筆觸」（art_spec_v7 P0.2）：
     * 以 128×128 細線條遮罩貼圖（TARR_STREAKS_TEX）搭配 RenderTypes.eyes 加法全亮繪製，
     * UV 隨時間緩慢捲動，頂點色沿筆觸提供飽滿全光譜彩虹漸變（紅→橘→黃→綠→青→紫），
     * 並避開正臉口腔區域，確保深黑底色＋細彩虹流動線條＋清晰白嘴對比！
     */
    public static void emitTarrRainbowStreaks(PoseStack.Pose pose, VertexConsumer vc, Frame f, float t) {
        float scrollU = (t * 0.045f) % 1.0f;
        float scrollV = (t * 0.020f) % 1.0f;
        for (int q = 0; q < f.shell.quadCount(); q++) {
            for (int v = 0; v < 4; v++) {
                int k = f.shell.quads[q * 4 + v], i = k * 3;
                float x0 = f.shell.pos[i], y0 = f.shell.pos[i + 1], z0 = f.shell.pos[i + 2];
                // 避開嘴巴正中央，筆觸集中於上半身、額頭與側面輪廓
                float mouthClear = 1f - (1f - smoothstep(3.6f, 5.2f, Math.abs(x0)))
                        * (1f - smoothstep(1.6f, 3.0f, Math.abs(y0 - 4.8f)))
                        * smoothstep(-2.0f, -4.8f, z0);
                float upperBias = 0.35f + 0.65f * smoothstep(1.5f, 7.5f, y0);
                float intensity = 0.82f * mouthClear * upperBias;

                // 飽滿全光譜彩虹頂點色（沿球面角度流動）
                float ang = (float) Math.atan2(x0, z0);
                float hue = ang * 1.15f + y0 * 0.28f + t * 0.85f;
                float r = (0.52f + 0.48f * (float) Math.sin(hue)) * intensity;
                float g = (0.52f + 0.48f * (float) Math.sin(hue + 2.094f)) * intensity;
                float b = (0.52f + 0.48f * (float) Math.sin(hue + 4.188f)) * intensity;

                float uu = (ang / (float) (2.0 * Math.PI) + 0.5f + scrollU) % 1.0f;
                float vv = (y0 / BODY_H + scrollV) % 1.0f;
                Draw.vert(pose, vc, f.spos[i] + f.snrm[i] * 0.022f, f.spos[i + 1] + f.snrm[i + 1] * 0.022f, f.spos[i + 2] + f.snrm[i + 2] * 0.022f, r, g, b, 1.0f,
                        uu, vv, OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, f.snrm[i], f.snrm[i + 1], f.snrm[i + 2]);
            }
        }
    }

    // 焦油怪待機不規則寬口巨顎折點：{fx, upperY, lowerY}（與生氣張嘴呼應的寬大鋸齒張口剪影＋右側大黑尖牙缺口）
    private static final float[][] TARR_MAW_BASE = {
        {-4.65f, -0.55f, -1.65f},   // 左嘴角尖端
        {-3.95f,  0.48f, -2.35f},   // 左頰上拱
        {-2.85f,  0.88f, -2.55f},   // 左上顎高拱
        {-1.65f,  0.62f, -2.42f},   // 中左微齒
        {-0.45f,  1.05f, -2.18f},   // 正中上拱＋下顎微凸牙
        { 0.65f,  0.82f, -2.48f},   // 中右高拱
        { 1.55f, -0.42f, -2.58f},   // 右中標誌性大黑尖牙向下切口！
        { 2.55f,  0.68f, -2.38f},   // 右側寬拱
        { 3.75f,  0.22f, -1.95f},   // 右外緣
        { 4.65f, -0.58f, -1.48f},   // 右嘴角尖端
    };

    // 焦油怪撲咬張大嘴時的不規則巨口折點：{fx, upperY, lowerY}（直接貼附於 deformTarrBite 凹陷的 3D 口腔內壁，硬邊無糊光暈！）
    private static final float[][] TARR_MAW_BITE = {
        {-5.05f, -0.70f, -2.25f},   // 左嘴角張開
        {-4.25f,  0.75f, -3.25f},   // 左頰高拱
        {-3.05f,  1.35f, -3.55f},   // 左上顎大幅張開
        {-1.75f,  0.98f, -3.35f},   // 中左上微齒
        {-0.45f,  1.52f, -2.95f},   // 正中上拱＋下顎中央牙凸起
        { 0.65f,  1.25f, -3.45f},   // 中右高拱
        { 1.55f, -0.78f, -3.60f},   // 右中標誌性大黑尖牙深插向下！
        { 2.65f,  1.08f, -3.30f},   // 右側張開
        { 3.95f,  0.42f, -2.65f},   // 右外緣
        { 5.00f, -0.72f, -2.05f},   // 右嘴角張開
    };

    /**
     * 焦油怪「無糊光暈、硬邊不規則外型」3D 口腔內層：
     * - 直接在張開的 3D 口腔內壁（facePointTarrBite）上貼附一層 alpha=1.0 的不規則鋸齒內壁，完全消除模糊白光暈；
     * - 待機（biteOpen=0）與撲咬（biteOpen=1）平滑連續變形，不規則外型始終銳利並保留右側大黑尖牙缺口；
     * - 嘴內顏色以高亮度純白為主體（約 78% 熾白），深喉中央點綴淡青／薰衣草紫／淡粉流動能量漩渦。
     */
    public static void emitTarrMawCavity(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen, float animT) {
        float open = clamp(biteOpen, 0f, 1f);
        int cols = TARR_MAW_BASE.length;
        int rows = 5;
        float[][][] pts = new float[cols][rows + 1][3];
        float[][][] rgb = new float[cols][rows + 1][3];

        for (int c = 0; c < cols; c++) {
            float fx = TARR_MAW_BASE[c][0] + (TARR_MAW_BITE[c][0] - TARR_MAW_BASE[c][0]) * open;
            float ut = TARR_MAW_BASE[c][1] + (TARR_MAW_BITE[c][1] - TARR_MAW_BASE[c][1]) * open;
            float lt = TARR_MAW_BASE[c][2] + (TARR_MAW_BITE[c][2] - TARR_MAW_BASE[c][2]) * open;
            float u = (float) c / (cols - 1);
            float edgeU = 1f - Math.min(1f, Math.abs(u - 0.5f) * 2.15f);

            for (int r = 0; r <= rows; r++) {
                float v = (float) r / rows; // 0 = 下唇緣, 1 = 上唇緣
                float fy = lt + (ut - lt) * v;
                // 緊貼變形後的 3D 凹陷口腔內壁，張嘴時沿正前方 -Z 清出 1.35 像素安全距離，徹底零穿模同時深藏於探出的厚黑上下顎之內！
                facePointTarrBite(fx, fy, 0.14f, shellP, open, pts[c][r]);
                pts[c][r][2] -= 1.35f * open;

                // 口腔外圈（靠近焦油唇緣）保持 100% 純白，深喉中央浮現明亮高白度的淡青／淡洋紅／淡粉流動漩渦
                float centerMask = edgeU * (float) Math.sin(Math.PI * v);
                float plasmaAmt = centerMask * (0.18f + 0.54f * open);
                float swirl = (float) Math.sin(fx * 0.88f + fy * 1.15f + animT * 3.6f)
                            + 0.70f * (float) Math.cos(fx * 0.62f - fy * 1.25f - animT * 2.7f);
                float s01 = clamp(0.5f + 0.44f * swirl, 0f, 1f);
                float pr, pg, pb;
                if (s01 < 0.45f) {
                    float t = s01 / 0.45f;
                    pr = 0.74f + (0.94f - 0.74f) * t;
                    pg = 0.98f + (0.68f - 0.98f) * t;
                    pb = 1.00f;
                } else {
                    float t = (s01 - 0.45f) / 0.55f;
                    pr = 0.94f + (1.00f - 0.94f) * t;
                    pg = 0.68f + (0.58f - 0.68f) * t;
                    pb = 1.00f;
                }
                // 高光熱點直接拉成純白，讓嘴內整體非常雪白透亮
                float hotWhite = smoothstep(0.15f, 0.95f, swirl) * 0.86f;
                float colorWeight = clamp(plasmaAmt * (1f - hotWhite), 0f, 0.48f);
                rgb[c][r][0] = 1.0f * (1f - colorWeight) + pr * colorWeight;
                rgb[c][r][1] = 1.0f * (1f - colorWeight) + pg * colorWeight;
                rgb[c][r][2] = 1.0f * (1f - colorWeight) + pb * colorWeight;
            }
        }

        // 正向 CCW 繞序繪製硬邊不透明（alpha=1.0）的 3D 不規則口腔內壁，絕無模糊外溢光暈！
        for (int c = 0; c < cols - 1; c++) {
            for (int r = 0; r < rows; r++) {
                float[] tl = pts[c][r + 1],     tr = pts[c + 1][r + 1];
                float[] bl = pts[c][r],         br = pts[c + 1][r];
                float[] ctl = rgb[c][r + 1],    ctr = rgb[c + 1][r + 1];
                float[] cbl = rgb[c][r],        cbr = rgb[c + 1][r];
                putColoredFaceQuad(pose, vc, tl, bl, br, tr, ctl, cbl, cbr, ctr, 1.0f);
            }
        }
    }

    private static void putColoredFaceQuad(PoseStack.Pose pose, VertexConsumer vc,
                                           float[] a, float[] b, float[] c, float[] d,
                                           float[] ca, float[] cb, float[] cc, float[] cd, float alpha) {
        Draw.quad(pose, vc, a, b, c, d, argb(ca[0], ca[1], ca[2], alpha), argb(cb[0], cb[1], cb[2], alpha),
                argb(cc[0], cc[1], cc[2], alpha), argb(cd[0], cd[1], cd[2], alpha), 0f, 1f, 0f, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    /**
     * 焦油怪發光大白眼（art_spec_v7 P1：放大並下移至嘴正上方，支援 3D 上顎上掀，張嘴時略收窄呈凶狠月牙感）。
     */
    public static void emitTarrFace(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen) {
        float open = clamp(biteOpen, 0f, 1f);
        float[] glowEyeCol = {1.0f, 0.72f, 0.92f};
        float[] white = {1.0f, 1.0f, 1.0f};

        // 較大的不對稱斜切發光白眼（rx 1.32/1.48，位於嘴正上方 fy 1.62/1.70；張嘴時微壓成月牙眼）
        float eyeScaleY = 1.0f - 0.18f * open;
        emitTarrEye(pose, vc, shellP, open, -2.65f, 1.62f + 0.42f * open, 1.32f, 0.74f * eyeScaleY, -0.34f, glowEyeCol, white);
        emitTarrEye(pose, vc, shellP, open,  2.55f, 1.70f + 0.42f * open, 1.48f, 0.84f * eyeScaleY,  0.32f, glowEyeCol, white);
    }

    public static void emitTarrFace(PoseStack.Pose pose, VertexConsumer vc, Params shellP) {
        emitTarrFace(pose, vc, shellP, 0f);
    }

    /** 焦油怪專用 facePoint：直接映射到 deformTarrBite 變形後的 3D 上下顎表面上。 */
    public static void facePointTarrBite(float fx, float fy, float dz, Params bp, float biteOpen, float[] out) {
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        float cx = clamp(-fx, -6, 6), cy = clamp(6 + fy, 0, 12), e = 0.05f;
        float[] p = new float[9], r = new float[3], d = new float[9];
        roundPoint(cx, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 0, 3);
        roundPoint(cx + e, cy, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 3, 3);
        roundPoint(cx, cy + e, -6, lo, hi, RADII_SHELL, r); System.arraycopy(r, 0, p, 6, 3);
        deformTarrBite(p, bp, biteOpen, d);
        float ax = d[6] - d[0], ay = d[7] - d[1], az = d[8] - d[2];
        float bx = d[3] - d[0], by = d[4] - d[1], bz = d[5] - d[2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-6f) l = 1f;
        out[0] = d[0] + nx / l * dz; out[1] = d[1] + ny / l * dz; out[2] = d[2] + nz / l * dz;
    }

    private static void emitTarrEye(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen,
                                    float cx, float cy, float rx, float ry, float tiltRad,
                                    float[] glowCol, float[] coreCol) {
        float cos = (float) Math.cos(tiltRad), sin = (float) Math.sin(tiltRad);
        emitTarrOval(pose, vc, shellP, biteOpen, cx, cy, rx * 1.15f, ry * 1.18f, cos, sin, 0.18f, glowCol, 0.42f);
        emitTarrOval(pose, vc, shellP, biteOpen, cx, cy, rx, ry, cos, sin, 0.26f, coreCol, 1.0f);
    }

    private static void emitTarrOval(PoseStack.Pose pose, VertexConsumer vc, Params shellP, float biteOpen,
                                     float cx, float cy, float rx, float ry, float cos, float sin,
                                     float dz, float[] col, float alpha) {
        int seg = 12;
        float[] center = new float[3], p1 = new float[3], p2 = new float[3];
        facePointTarrBite(cx, cy, dz, shellP, biteOpen, center);
        for (int i = 0; i < seg; i++) {
            double a1 = 2 * Math.PI * i / seg;
            double a2 = 2 * Math.PI * (i + 1) / seg;
            float x1 = (float) (rx * Math.cos(a1)), y1 = (float) (ry * Math.sin(a1));
            float x2 = (float) (rx * Math.cos(a2)), y2 = (float) (ry * Math.sin(a2));
            if (y1 > ry * 0.25f) y1 = ry * 0.25f + (y1 - ry * 0.25f) * 0.25f;
            if (y2 > ry * 0.25f) y2 = ry * 0.25f + (y2 - ry * 0.25f) * 0.25f;
            facePointTarrBite(cx + x1 * cos - y1 * sin, cy + x1 * sin + y1 * cos, dz, shellP, biteOpen, p1);
            facePointTarrBite(cx + x2 * cos - y2 * sin, cy + x2 * sin + y2 * cos, dz, shellP, biteOpen, p2);
            putFaceQuad(pose, vc, center, p1, p2, p2, col, alpha);
        }
    }

    private static void emitTarrMaw(PoseStack.Pose pose, VertexConsumer vc, Params shellP,
                                    float[][] maw, float expand, float dz, float[] col, float alpha) {
        float[] a = new float[3], b = new float[3], c = new float[3], d = new float[3];
        for (int i = 0; i < maw.length - 1; i++) {
            float x0 = maw[i][0], ut0 = maw[i][1] + expand, lt0 = maw[i][2] - expand;
            float x1 = maw[i + 1][0], ut1 = maw[i + 1][1] + expand, lt1 = maw[i + 1][2] - expand;
            facePoint(x0, ut0, dz, shellP, Shape.STANDARD, a);
            facePoint(x1, ut1, dz, shellP, Shape.STANDARD, b);
            facePoint(x1, lt1, dz, shellP, Shape.STANDARD, c);
            facePoint(x0, lt0, dz, shellP, Shape.STANDARD, d);
            // 正向 CCW 繞序（確保 FULL_BRIGHT 純白不吃背面 0.4× 陰影）
            putFaceQuad(pose, vc, a, d, c, b, col, alpha);
        }
    }

    private static void putFaceQuad(PoseStack.Pose pose, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                                    float[] rgb, float alpha) {
        Draw.quad(pose, vc, a, b, c, d, argb(rgb[0], rgb[1], rgb[2], alpha), 0f, 1f, 0f, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    // ---- 4. 臉貼在變形後的正面（§2.6A.3）------------------------------------------
    /** 臉空間（模型像素；原點 = 外殼正面中心、x = 觀看者的右邊、y 向上）→ 變形後外殼正面上的點，沿表面法線往前 dz。 */
    public static void facePoint(float fx, float fy, float dz, Params bp, float[] out) {
        facePoint(fx, fy, dz, bp, Shape.STANDARD, out);
    }

    public static void facePoint(float fx, float fy, float dz, Params bp, Shape shape, float[] out) {
        facePointRaw(fx, fy, shape == Shape.SABER ? dz + saberMuzzle(fx, fy, null) : dz, bp, shape, out);
    }

    // ---- Saber 吻部（平滑重做）：量 SR2 slime_saber 正面比背面（鏡射）多凸出的量，擬合成平滑解析曲面 ------------
    // 量到的形狀：一道倒 V 拱形上唇（中間最高 fy 2.1，兩邊往下到 |fx| 2.5 的 fy 0.8），唇的上方往額頭緩緩隆起、
    // 兩邊犬齒上方的唇袋最厚（|fx| 2.5～3.5 約 0.79），唇緣底下往嘴巴收回去。擬合誤差 rms 0.035（模型像素），
    // 沒有 SR2 低面數的折面凹坑。劍齒另外畫（SlimeTraitMeshes.SABER_TUSK_LINE），從唇袋底下長出來。
    /** 上唇下緣的高度（fy）：倒 V（尖端圓角 0.25）＋兩側往外微微翹回。 */
    public static float saberLipEdge(float ax) {
        float k = (ax - 1.5f) / 0.326f;
        float soft = k > 20f ? k : (float) Math.log1p(Math.exp(k));
        return 2.132f - 0.681f * ((float) Math.sqrt(ax * ax + 0.0625f) - 0.25f) + 0.0642f * soft;
    }

    /** Saber 吻部凸出量（fx、fy 和 facePoint 一樣）。info 可為 null：[0] 深棕臉斑、[1] 眉斑（0～1）。 */
    public static float saberMuzzle(float fx, float fy, float[] info) {
        float ax = Math.abs(fx);
        float e = saberLipEdge(ax);
        float top = 4.753f - 0.104f * ax * ax;
        float amp = (0.553f + 0.232f * smoothstep(0.919f, 2.519f, ax))
                * (1f - smoothstep(3.257f, 6.257f, ax)) * (1f - smoothstep(4.7f, 5.5f, ax));
        float h;
        if (fy >= e) {
            h = amp * smoothstep(0f, 1f, (top - fy) / Math.max(top - e, 0.3f));
        } else {
            float d = (e - fy) / 0.551f;
            h = amp * (float) Math.exp(-d * d);
        }
        if (info != null) {
            info[0] = saberPatch(fx, fy);
            info[1] = saberBrow(fx, fy);
        }
        return h;
    }

    /** 臉部貼花用的點：有 Saber 吻部時（Saber 本體，或 Saber 當 Largo 另一半）貼花疊在吻部臉面（+0.06）上面，
     *  不然 Largo 的眼睛會被吻部臉面蓋住。 */
    public static void decalPoint(float fx, float fy, float dz, Params bp, Shape shape, boolean saberFace, float[] out) {
        facePointRaw(fx, fy, saberFace || shape == Shape.SABER ? dz + saberMuzzle(fx, fy, null) + 0.06f : dz, bp, shape, out);
    }

    /** SR2 臉斑（body_stripes_saber 的深棕區，量成臉座標）：上半是橢圓（中心 fy 0.3、半寬 4.15、往上 3.8），
     *  下緣收在唇袋底（fy −0.8），再接兩根劍齒中間往下的下巴（超橢圓 n 2.5，中心 fy −1.2、半寬 2.2、往下 2.0；
     *  上半段延伸到劍齒底下，和 SR2 一樣臉斑墊在劍齒後面，牙和下巴之間不露出身體色）。 */
    public static float saberPatch(float fx, float fy) {
        float ux = Math.abs(fx) / 4.15f, dy = fy - 0.3f;
        float r1;
        if (dy >= 0f) {
            float vy = dy / 3.8f;
            r1 = (float) Math.sqrt(ux * ux + vy * vy);
        } else {
            float vy = -dy / 1.1f;
            r1 = (float) Math.cbrt(ux * ux * ux + vy * vy * vy);
        }
        float cx = Math.abs(fx) / 2.2f, cy = Math.abs(fy + 1.2f) / 2.0f;
        float r2 = (float) Math.pow(Math.pow(cx, 2.5) + Math.pow(cy, 2.5), 0.4);
        return Math.max(1f - smoothstep(0.97f, 1.03f, r1), 1f - smoothstep(0.95f, 1.05f, r2));
    }

    /** SR2 兩顆圓眉斑：中心 (±2.2, 3.62)，半寬 0.53、半高 0.34。 */
    public static float saberBrow(float fx, float fy) {
        float u = (Math.abs(fx) - 2.2f) / 0.55f, v = (fy - 3.62f) / 0.36f;
        return 1f - smoothstep(0.82f, 1.12f, (float) Math.sqrt(u * u + v * v));
    }

    static int clampI(int v, int lo, int hi) { return v < lo ? lo : v > hi ? hi : v; }

    /** facePoint 但不加 Saber 吻部（劍齒用：牙根埋在唇鞘底下）。 */
    public static void facePointRaw(float fx, float fy, float dz, Params bp, Shape shape, float[] out) {
        float[] b = new float[6];
        faceBasis(fx, fy, bp, shape, b, new float[9], new float[3], new float[9]);
        out[0] = b[0] + b[3] * dz; out[1] = b[1] + b[4] * dz; out[2] = b[2] + b[5] * dz;
    }

    static final float[] FACE_LO = {-6, 0, -6}, FACE_HI = {6, 12, 6};

    /** 臉空間 (fx, fy) → 外殼表面點 b[0..2] 和單位法線 b[3..5]（點 = 表面點 + 法線 × dz）。p、r、d 是暫存陣列（9、3、9）。 */
    static void faceBasis(float fx, float fy, Params bp, Shape shape, float[] b, float[] p, float[] r, float[] d) {
        faceRest(fx, fy, shape, p, 0, r);
        deform(p, bp, shape, d);
        faceBasis(d, 0, b);
    }

    /** 靜止身體上的三個點（表面點、往 +x、往 +y 各 0.05）→ p[o..o+8]。 */
    static void faceRest(float fx, float fy, Shape shape, float[] p, int o, float[] r) {
        // 水窪：臉在圓頂正面中段（圓身體的 y≈10 對應到圓頂高 4.8 一帶）
        boolean flat = shape == Shape.PUDDLE || shape == Shape.YOLK;
        float cx = flat ? clamp(-fx, -5.6f, 5.6f) : clamp(-fx, -6, 6);
        float cy = flat ? clamp(10.0f + fy * 0.85f, 7.0f, 11.7f) : clamp(6 + fy, 0, 12);
        float e = 0.05f;
        roundPoint(cx, cy, -6, FACE_LO, FACE_HI, RADII_SHELL, r); System.arraycopy(r, 0, p, o, 3);
        roundPoint(cx + e, cy, -6, FACE_LO, FACE_HI, RADII_SHELL, r); System.arraycopy(r, 0, p, o + 3, 3);
        roundPoint(cx, cy + e, -6, FACE_LO, FACE_HI, RADII_SHELL, r); System.arraycopy(r, 0, p, o + 6, 3);
    }

    /** 變形後的三個點 d[o..o+8] → 表面點和單位法線。 */
    static void faceBasis(float[] d, int o, float[] b) {
        float ax = d[o + 6] - d[o], ay = d[o + 7] - d[o + 1], az = d[o + 8] - d[o + 2];     // ∂/∂y
        float bx = d[o + 3] - d[o], by = d[o + 4] - d[o + 1], bz = d[o + 5] - d[o + 2];     // ∂/∂x
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        b[0] = d[o]; b[1] = d[o + 1]; b[2] = d[o + 2]; b[3] = nx / l; b[4] = ny / l; b[5] = nz / l;
    }

    /**
     * 臉貼到外殼上（= facePoint），每隻史萊姆一份、每幀 begin() 一次：同一個 (fx, fy) 的表面點和法線只算一次，
     * 臉的各層、切細的格點、Hunter 薄片嘴的 5 層都共用（表面點和法線跟 dz 無關）。算出來的點和 facePoint 逐位元相同，
     * 外觀不變；很多史萊姆同時在畫面裡時，臉不再是每個頂點都重算一次身體變形（協調 #6 史萊姆太多會卡）。只在渲染執行緒用。
     */
    public static final class FaceSurface {
        private Params bp = Params.REST;
        private Shape shape = Shape.STANDARD;
        private long[] keys = new long[512];
        private int[] gens = new int[512];
        private float[] vals = new float[512 * 6];
        private int gen = 1, size, subdiv = 4;
        /** 上一幀的遠近選擇（切換時的遲滯用）：貼花切 2×2、臉的細節。 */
        boolean wasFar, wasPlain;
        private final float[] b = new float[6], p = new float[9], r = new float[3], d = new float[9];

        /** 這一幀的外殼參數和體型；之前算過的點全部作廢。 */
        public FaceSurface begin(Params bp, Shape shape) {
            return begin(bp, shape, false);
        }

        /** far：遠處的臉，大塊貼花只切 2×2（點本身照算，只是切得比較粗）；Saber 一律 4×4（見 farAllowed）。 */
        public FaceSurface begin(Params bp, Shape shape, boolean far) {
            this.bp = bp;
            this.shape = shape;
            this.subdiv = far && farAllowed(shape) ? 2 : 4;
            if (++gen == 0) { java.util.Arrays.fill(gens, 0); gen = 1; }
            size = 0;
            return this;
        }

        /** 給 SlimeFace.emitLayers 的曲面：dz 另外加上 lift（Saber 口吻的抬高、Hunter 薄片嘴的厚度）。 */
        /** Saber 捏出的口吻有內凹，切 4×4 本來就是為了不讓嘴中段陷進那裡，遠處也不切粗。 */
        static boolean farAllowed(Shape shape) {
            return shape != Shape.SABER;
        }

        public SlimeFace.Surface lifted(float lift) {
            return new SlimeFace.Surface() {
                @Override public void map(float fx, float fy, float dz, float[] out) { FaceSurface.this.map(fx, fy, dz + lift, out); }
                @Override public int maxSubdiv() { return subdiv; }
            };
        }

        /** = decalPoint：Saber 本體或 Saber Largo 的貼花疊在吻部臉面上面（吻部凸出 + 0.06）；有吻部時一律切 4×4。 */
        public SlimeFace.Surface decal(boolean saberFace, float lift) {
            final boolean extra = saberFace && shape != Shape.SABER;   // Shape.SABER 的吻部 map() 已經加了
            final boolean muzzle = saberFace || shape == Shape.SABER;
            final float l = lift + (muzzle ? 0.06f : 0f);
            final int sub = muzzle ? 4 : subdiv;
            return new SlimeFace.Surface() {
                @Override public void map(float fx, float fy, float dz, float[] out) {
                    FaceSurface.this.map(fx, fy, dz + l + (extra ? saberMuzzle(fx, fy, null) : 0f), out);
                }
                @Override public int maxSubdiv() { return sub; }
            };
        }

        /**
         * 野化的臉用，位置同 decal，但曲面換成一格一格的平面（每格兩個三角形）：臉的每一層都落在同一套平面上、只差高度，
         * 所以各層照原本很小的間距，不管臉怎麼彎、從哪個角度看，都不會互相穿插。吻部彎得急，格子切小一半。
         * 平面比圓的曲面低一點點，大格子和吻部要多抬 0.03～0.04 px，才不會有一小角陷進身體。
         */
        public SlimeFace.Surface facets(boolean saberFace) {
            final boolean muzzle = saberFace || shape == Shape.SABER;
            facets = facets(facets, muzzle, muzzle ? 0.10f : subdiv < 4 ? 0.03f : 0f, 0f);
            return facets.flat();
        }

        /**
         * 戴著 Hyper 墨鏡時野化的眼睛：平常的眼睛浮在臉外面 lift 像素（鏡片前面），野化時收到緊貼鏡片，從正面看位置不變，
         * 斜著看也不會飄在眼鏡外面。onLens：0 還在平常的位置，1 貼在鏡片上。
         */
        public SlimeFace.Surface lens(boolean saberFace, float lift, float onLens) {
            final boolean muzzle = saberFace || shape == Shape.SABER;
            lens = facets(lens, muzzle, muzzle ? lift + 0.06f : lift, onLens);
            return lens.flat();
        }

        private FaceSurface facets(FaceSurface f, boolean muzzle, float lift, float onLens) {
            final float cell = muzzle ? 0.25f : subdiv < 4 ? 1f : 0.5f;
            if (f == null || f.cells.cell() != cell) { f = new FaceSurface(); f.cells = new FaceCellCutter(cell); f.from = gen - 1; }
            if (f.from != gen || f.muzzle != muzzle || f.lift != lift || f.onLens != onLens) { f.begin(bp, shape); f.muzzle = muzzle; f.lift = lift; f.onLens = onLens; f.from = gen; }
            return f;
        }

        private SlimeFace.Surface flat() {
            return new SlimeFace.Surface() {
                @Override public void map(float fx, float fy, float dz, float[] out) {
                    int o = slot(fx, fy) * 6;
                    out[0] = vals[o] + vals[o + 3] * dz; out[1] = vals[o + 1] + vals[o + 4] * dz; out[2] = vals[o + 2] + vals[o + 5] * dz;
                }
                @Override public FaceCellCutter cutter() { return cells; }
            };
        }

        private FaceSurface facets, lens;
        // 下面這幾個只有 facets、lens 那兩份用到
        private FaceCellCutter cells;
        private boolean muzzle;
        private float lift, onLens;
        private int from;
        private final float[] c0 = new float[6], c1 = new float[6], c2 = new float[6], glass = new float[6];

        /** 格子平面上的點和法線 → b：格點照原本的曲面（含 Saber 吻部），中間是三個格點的內插。 */
        private void facet(float fx, float fy) {
            float s = cells.cell(), x0 = (float) Math.floor(fx / s) * s, y0 = (float) Math.floor(fy / s) * s, u = (fx - x0) / s, v = (fy - y0) / s;
            if (u == 0f && v == 0f) {
                float h = lift + (muzzle ? saberMuzzle(fx, fy, null) : 0f);
                faceBasis(fx, fy, bp, shape, b, p, r, d);
                for (int k = 0; k < 3; k++) b[k] += b[k + 3] * h;
                if (onLens > 0f) {
                    faceBasis(p, 0, glass);        // 還沒變形的身體上，鏡片和臉從正面看是同一個位置
                    SlimeTraitMeshes.lensBasis(glass[0] + glass[3] * h, glass[1] + glass[4] * h, bp, glass);
                    for (int k = 0; k < 6; k++) b[k] += (glass[k] - b[k]) * onLens;
                }
                return;
            }
            corner(x0, y0, c0);
            corner(u >= v ? x0 + s : x0, u >= v ? y0 : y0 + s, c1);   // 對角線右下或左上
            corner(x0 + s, y0 + s, c2);
            float w0 = 1f - Math.max(u, v), w1 = Math.abs(u - v), w2 = Math.min(u, v);
            for (int k = 0; k < 6; k++) b[k] = c0[k] * w0 + c1[k] * w1 + c2[k] * w2;
        }

        private void corner(float x, float y, float[] out) {
            int o = slot(x, y) * 6;           // 先查（表格可能變大），再讀
            System.arraycopy(vals, o, out, 0, 6);
        }

        // 臉轉到背面時看不到的部分不送：每 2 px 一個檢查點，用到才算
        private static final int FN = 7;                        // fx、fy 各 −6..6
        private final byte[] turned = new byte[FN * FN];        // 0 還沒算、1 看得到、2 背對鏡頭
        private final org.joml.Vector3f eye = new org.joml.Vector3f();

        /**
         * 只留下可能看得到的貼花（順序不變）。貼花浮在外殼上最多 lift 像素，所在的那塊外殼要背對鏡頭夠多、
         * 一定被身體擋住才拿掉；拿不準的（側面、斜後方輪廓上的鬍鬚和嘴）都留著。
         * @param pose 臉用的 pose，鏡頭在它的原點；臉大致朝著鏡頭時直接回傳原本的清單
         */
        public java.util.List<float[]> facing(java.util.List<float[]> quads, PoseStack.Pose pose, float lift) {
            float len = eyeLocal(pose, eye);
            if (-eye.z > 0.55f * len) return quads;
            java.util.Arrays.fill(turned, (byte) 0);
            float margin = hideMargin(len, lift);
            java.util.ArrayList<float[]> kept = new java.util.ArrayList<>(quads.size());
            for (float[] q : quads) if (!turnedAway(q, margin)) kept.add(q);
            return kept;
        }

        /** 鏡頭（pose 的原點）在身體座標裡的位置，回傳離身體中心多遠。 */
        static float eyeLocal(PoseStack.Pose pose, org.joml.Vector3f eye) {
            pose.pose().invert(new org.joml.Matrix4f()).transformPosition(0f, 0f, 0f, eye);
            float ey = eye.y - 6f;
            return (float) Math.sqrt(eye.x * eye.x + ey * ey + eye.z * eye.z);
        }

        /**
         * 外殼的法線和「往鏡頭的方向」的內積小於 −這個值時，浮在上面 lift 像素的東西一定被身體擋住：離中心 6 px 的球面上方 lift 的點，
         * 視線要偏過這麼多才被球擋住；再留一點給身體變形和走路晃動（2.4 px ＝ 0.15 格）。
         */
        static float hideMargin(float eyeDist, float lift) {
            float k = 6f / (6f + lift);
            return (float) Math.sqrt(1f - k * k) + 0.07f + 2.4f / Math.max(eyeDist - 6f, 1f);
        }

        private boolean turnedAway(float[] q, float margin) {
            float x0 = q[1], x1 = x0, y0 = q[2], y1 = y0;
            for (int o = 7; o < 25; o += 6) {
                x0 = Math.min(x0, q[o]); x1 = Math.max(x1, q[o]); y0 = Math.min(y0, q[o + 1]); y1 = Math.max(y1, q[o + 1]);
            }
            int i1 = node((float) Math.ceil(x1 / 2f)), j0 = node((float) Math.floor(y0 / 2f)), j1 = node((float) Math.ceil(y1 / 2f));
            for (int i = node((float) Math.floor(x0 / 2f)); i <= i1; i++)
                for (int j = j0; j <= j1; j++) {
                    int n = i * FN + j;
                    if (turned[n] == 0) {
                        faceBasis(i * 2f - 6f, j * 2f - 6f, bp, shape, b, p, r, d);
                        float ex = eye.x - b[0], ey = eye.y - b[1], ez = eye.z - b[2];
                        float dot = b[3] * ex + b[4] * ey + b[5] * ez;
                        turned[n] = (byte) (dot < -margin * (float) Math.sqrt(ex * ex + ey * ey + ez * ez) ? 2 : 1);
                    }
                    if (turned[n] == 1) return false;
                }
            return true;
        }

        private static int node(float v) { return Math.max(0, Math.min(FN - 1, (int) v + 3)); }

        void map(float fx, float fy, float dz, float[] out) {
            if (shape == Shape.SABER) dz += saberMuzzle(fx, fy, null);   // = facePoint（Saber 平滑吻部沿法線凸出）
            int o = slot(fx, fy) * 6;
            out[0] = vals[o] + vals[o + 3] * dz; out[1] = vals[o + 1] + vals[o + 4] * dz; out[2] = vals[o + 2] + vals[o + 5] * dz;
        }

        private int slot(float fx, float fy) {
            long key = ((long) Float.floatToRawIntBits(fx) << 32) | (Float.floatToRawIntBits(fy) & 0xFFFFFFFFL);
            int i = find(key);
            if (gens[i] == gen) return i;
            boolean moved = cells != null;    // facet 會先放進格點，這個點的空格可能就被用掉了
            if (moved) facet(fx, fy);
            else faceBasis(fx, fy, bp, shape, b, p, r, d);
            if (size + 1 > keys.length * 3 / 5) { grow(); moved = true; }
            if (moved) i = find(key);
            keys[i] = key; gens[i] = gen; size++;
            System.arraycopy(b, 0, vals, i * 6, 6);
            return i;
        }

        /** 這個點放在哪一格，或可以放的空格。 */
        private int find(long key) {
            int mask = keys.length - 1, i = hash(key) & mask;
            while (gens[i] == gen && keys[i] != key) i = (i + 1) & mask;
            return i;
        }

        /** 兩個 float 的位元混在一起（murmur3 fmix64），格點座標的低位元很規律，不混均勻的話會一長串撞在一起。 */
        private static int hash(long h) {
            h ^= h >>> 33; h *= 0xFF51AFD7ED558CCDL; h ^= h >>> 33; h *= 0xC4CEB9FE1A85EC53L; h ^= h >>> 33;
            return (int) h;
        }

        private void grow() {
            long[] ok = keys; int[] og = gens; float[] ov = vals;
            keys = new long[ok.length * 2]; gens = new int[ok.length * 2]; vals = new float[ok.length * 2 * 6];
            int mask = keys.length - 1;
            for (int k = 0; k < ok.length; k++) {
                if (og[k] != gen) continue;
                int i = hash(ok[k]) & mask;
                while (gens[i] == gen) i = (i + 1) & mask;
                keys[i] = ok[k]; gens[i] = gen;
                System.arraycopy(ov, k * 6, vals, i * 6, 6);
            }
        }
    }

    // ---- 5. 用戶端動畫狀態 ----------------------------------------------------------
    /** 每個實體一份（client-only）。update() 每幀呼叫；內核讀 2 tick 前的值 × 0.6。 */
    public static final class BodyAnim {
        float xs, xh, vs, vh, ts, th;               // 彈簧：sag 偏移、stretch，速度與目標
        float ground = 1, groundTarget = 1, t, acc;
        boolean wasOnGround = true;
        final float[] hist = new float[16 * 4];     // 每 tick 一筆：t, sag 偏移, stretch, breath
        int histN;
        float tickAcc;

        public void anticipate() { ts = ANTIC_SAG; th = 0; }
        public void takeoff() { ts = AIR_SAG; th = AIR_STRETCH; groundTarget = 0; }
        public void land() { xs = LAND_SAG; xh = LAND_STRETCH; vs = vh = 0; ts = th = 0; groundTarget = 1; ground = 1; }

        public void update(float dt, boolean onGround) {
            if (wasOnGround && !onGround) takeoff();
            if (!wasOnGround && onGround) land();
            wasOnGround = onGround;
            acc += Math.min(dt, 0.25f);
            while (acc >= SUB) {                    // 固定 1/120 秒的半隱式 Euler（和 Python 一樣）
                acc -= SUB;
                vs += (SPRING_K * (ts - xs) - SPRING_C * vs) * SUB; xs += vs * SUB;
                vh += (SPRING_K * (th - xh) - SPRING_C * vh) * SUB; xh += vh * SUB;
                ground += (groundTarget - ground) * (1 - (float) Math.exp(-30 * SUB));
                t += SUB;
            }
            tickAcc += dt;
            while (tickAcc >= 0.05f) {              // 20 Hz 記錄，給內核的延遲用
                tickAcc -= 0.05f;
                int o = (histN++ % 16) * 4;
                hist[o] = t; hist[o + 1] = xs; hist[o + 2] = xh; hist[o + 3] = breath(t);
            }
        }

        float breath(float tt) { return BREATH_AMP * (float) Math.sin(2 * Math.PI * tt / BREATH_T); }

        public Params shell() { return new Params(SAG0 + breath(t) * ground + xs, xh, ground, t, WOB_AMP); }

        public Params core() {
            float tl = t - CORE_LAG_TICKS / 20f, so = xs, st = xh, br = breath(t);
            for (int k = Math.max(0, histN - 16); k < histN; k++) {   // 最後一筆 ≤ tl 的紀錄
                int o = (k % 16) * 4;
                if (hist[o] <= tl + 1e-6f) { so = hist[o + 1]; st = hist[o + 2]; br = hist[o + 3]; }
            }
            return new Params(SAG0 + CORE_AMP * (br * ground + so), CORE_AMP * st, ground, tl, WOB_AMP * CORE_AMP);
        }

        /** 0..1，落地壓扁的程度：給臉加寬 8%（§2.6.3）。 */
        public float squash01() { return clamp(xs / LAND_SAG, 0, 1); }
        public float airborne() { return 1 - ground; }
    }

    // ---- 小工具 ---------------------------------------------------------------------
    static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
    static float smoothstep(float e0, float e1, float x) { float t = clamp((x - e0) / (e1 - e0), 0, 1); return t * t * (3 - 2 * t); }
    static float[] norm(float x, float y, float z) { float l = (float) Math.sqrt(x * x + y * y + z * z); return new float[]{x / l, y / l, z / l}; }
}
