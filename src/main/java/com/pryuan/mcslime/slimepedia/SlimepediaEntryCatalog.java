package com.pryuan.mcslime.slimepedia;

import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Slimepedia entries, grouped into SR2-style tabs. All text lives in the lang files under {@code pedia.mcslime.*}
 * (see docs/art_spec_v7/ui16/pedia_lang_gen.py); facts (diet, favourites, prices, who eats what) are read from the
 * species / food / chicken data so they always match the game. Built when the book opens, so a language switch
 * picks up the right sections.
 */
public final class SlimepediaEntryCatalog {
    /** Top tabs, in display order. icon = "item:ns:path" or "gui:name" (textures/gui/icons). */
    public enum Tab {
        SLIMES("slimes", "item:mcslime:pink_slime_spawn_egg", 0xFFEE4E86),
        PLORTS("plorts", "item:mcslime:pink_plort", 0xFFB56BD6),
        FOOD("food", "item:mcslime:pogofruit", 0xFFE89A3A),
        TOYS("toys", "item:mcslime:beach_ball", 0xFF2BB5C9),
        CHICKENS("chickens", "item:mcslime:hen_hen_spawn_egg", 0xFFD9893A),
        RANCH("ranch", "gui:round_corral", 0xFF3E8A4E),
        TECH("tech", "item:mcslime:vacpack", 0xFF4F8FE0),
        WORLD("world", "gui:pond", 0xFF7A6BD6),
        GUIDES("guides", "item:mcslime:slimepedia", 0xFFC0405A);

        public final String key;
        public final String icon;
        public final int accent;

        Tab(String key, String icon, int accent) {
            this.key = key;
            this.icon = icon;
            this.accent = accent;
        }

        public Component label() {
            return Component.translatable("pedia.mcslime.tab." + key);
        }
    }

    public record Fact(Component label, Component value) {}

    public record Section(Component title, Component body) {}

    public record Entry(String id, Tab tab, String icon, Component name, Component intro,
                        List<Fact> facts, List<Section> sections, int accent) {}

    private static final String P = "pedia.mcslime.";

    private static final List<String> FOODS = List.of(
            "slime_carrot", "water_lettuce", "heart_beet", "oca_oca", "odd_onion", "silver_parsnip", "gilded_ginger",
            "turbo_tater", "pogofruit", "mint_mango", "cuberry", "phase_lemon", "polaricherry", "pomegranite",
            "prickle_pear", "kookadoba", "moondew_nectar", "ash");

    /** id suffix, icon. Names, intros and sections come from the lang file. */
    private static final String[][] RANCH = {
            {"corral", "gui:round_corral"}, {"auto_feeder", "gui:auto_feeder"}, {"plort_collector", "gui:plort_collector"},
            {"music_box", "gui:music_box"}, {"garden", "gui:garden"}, {"sprinkler", "gui:sprinkler"},
            {"scarecrow", "gui:scarecrow"}, {"harvester", "gui:harvester"}, {"incinerator", "gui:incinerator"},
            {"pond", "gui:pond"}, {"coop", "gui:coop"}, {"silo", "item:mcslime:silo"},
            {"refinery", "item:mcslime:refinery"}, {"market", "item:mcslime:plort_intake"}};
    private static final String[][] TECH = {
            {"vacpack", "item:mcslime:vacpack"}, {"water_tank", "gui:water_tank"}, {"tank_booster", "gui:tank_booster"},
            {"jetpack", "gui:jetpack"}, {"pulse_wave", "gui:pulse_wave"},
            {"heart_module", "gui:heart_module"}, {"regenerator", "gui:regenerator"},
            {"dash_boots", "gui:dash_boots"}, {"extra_tank", "gui:extra_tank"},
            {"slime_bait", "item:mcslime:slime_bait"}, {"hydro_turret", "item:mcslime:hydro_turret"},
            {"teleporter", "item:mcslime:teleporter"}, {"market_link", "item:mcslime:market_link"},
            {"refinery_link", "item:mcslime:refinery_link"},
            {"emerald_pouch", "item:mcslime:emerald_pouch"},
            {"zoning_tool", "item:mcslime:ranch_zoning_tool"}, {"slimepedia", "item:mcslime:slimepedia"}};
    private static final String[][] WORLD = {
            {"gordo", "gui:pedia_gordo"}, {"gordo_snare", "item:mcslime:novice_gordo_snare"},
            {"treasure_pod", "item:mcslime:treasure_pod"}, {"largo", "gui:pedia_largo"},
            {"tarr", "item:mcslime:tarr_slime_spawn_egg"}, {"radiant", "gui:pedia_radiant"},
            {"liquid", "item:mcslime:puddle_slime_spawn_egg"}, {"rare", "item:mcslime:gold_slime_spawn_egg"},
            {"giant_egg", "item:mcslime:giant_egg"},
            {"rainbow_fields", "gui:pedia_rainbow_fields"},
            {"starlight_strand", "gui:pedia_starlight_strand"},
            {"ember_valley", "gui:pedia_ember_valley"},
            {"powderfall_bluffs", "gui:pedia_powderfall_bluffs"},
            {"rainbow_island", "gui:pedia_rainbow_island"},
            {"weather", "gui:pedia_weather"}};
    private static final String[][] GUIDES = {
            {"start", "item:mcslime:slimepedia"}, {"feeding", "item:mcslime:mint_mango"}, {"happiness", "gui:music_box"},
            {"bonding", "gui:companion_whistle"}, {"economy", "gui:coin"}, {"controls", "item:mcslime:vacpack"}};

    private SlimepediaEntryCatalog() {}

    /** Every entry, grouped by tab (tab order, then entry order). */
    public static Map<Tab, List<Entry>> build() {
        Map<Tab, List<Entry>> out = new EnumMap<>(Tab.class);
        for (Tab t : Tab.values()) out.put(t, new ArrayList<>());
        Language lang = Language.getInstance();

        // Slimes
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            String id = "slime_" + sp.getId();
            List<Fact> f = new ArrayList<>();
            f.add(fact("diet", diet(sp.getDiet())));
            f.add(fact("fav_food", sp.getFavoriteFoodId() == null ? tr("fact.none") : foodName(sp.getFavoriteFoodId())));
            f.add(fact("fav_toy", sp.getFavoriteToyId() == null ? tr("fact.none") : tr("e.toy_" + sp.getFavoriteToyId() + ".name")));
            if (sp.hasPlort()) f.add(fact("price", tr("fact.emeralds", sp.getBaseEmeraldPrice())));
            f.add(fact("largo", tr(sp.canLargo() ? "fact.yes" : "fact.no")));
            out.get(Tab.SLIMES).add(new Entry(id, Tab.SLIMES, "item:mcslime:" + sp.getId() + "_slime_spawn_egg",
                    slimeName(sp), tr("e." + id + ".intro"), f, sections(lang, id), 0xFF000000 | sp.getOuterColor()));
        }

        // Plorts
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            if (!sp.hasPlort()) continue;
            String id = "plort_" + sp.getId();
            Component buyer = Component.translatable("entity.minecraft.villager." + sp.getBuyerProfession());
            List<Fact> f = List.of(fact("made_by", slimeName(sp)),
                    fact("price", tr("fact.emeralds", sp.getBaseEmeraldPrice())),
                    fact("buyer", buyer),
                    fact("largo", tr(sp.canLargo() ? "fact.yes" : "fact.no")));
            List<Section> s = new ArrayList<>();
            s.add(new Section(tr("tpl.plort.1.t"), tr("tpl.plort.1", buyer)));
            s.add(new Section(tr("tpl.plort.2.t"), tr(sp.canLargo() ? "tpl.plort.2" : "tpl.plort.2n")));
            s.add(new Section(tr("tpl.plort.3.t"), tr("tpl.plort.3")));
            if (lang.has(P + "e." + id + ".note")) s.add(new Section(tr("tpl.plort.note.t"), tr("e." + id + ".note")));
            out.get(Tab.PLORTS).add(new Entry(id, Tab.PLORTS, "item:mcslime:" + sp.getPlortId(),
                    Component.translatable("item.mcslime." + sp.getPlortId()), tr("tpl.plort.intro", slimeName(sp)),
                    f, s, 0xFF000000 | sp.getOuterColor()));
        }

        // Food
        for (String food : FOODS) {
            SlimeDiet cat = SlimeFoodRegistry.getFoodCategory("mcslime", food);
            if (cat == null) continue;
            String id = "food_" + food, c = cat.getId();
            List<SlimeSpecies> fans = new ArrayList<>();
            for (SlimeSpecies sp : SlimeSpecies.values()) if (food.equals(sp.getFavoriteFoodId())) fans.add(sp);
            List<Fact> f = new ArrayList<>();
            f.add(fact("type", tr("fact." + c)));
            f.add(fact("loved_by", fans.isEmpty() ? tr("fact.none") : join(fans)));
            f.add(fact("eaten_by", eaters(cat)));
            List<Section> s = new ArrayList<>();
            s.add(new Section(tr("fact.eaten_by"), tr("tpl.food.intro." + c)));
            s.add(new Section(tr("tpl.food.grow.t"), tr("tpl.food.grow." + c)));
            if (!fans.isEmpty()) s.add(new Section(tr("fact.loved_by"), tr("tpl.food.fav")));
            out.get(Tab.FOOD).add(new Entry(id, Tab.FOOD, "item:mcslime:" + food, foodName(food),
                    tr("e." + id + ".intro"), f, sections(lang, id, s), cat == SlimeDiet.VEGGIE ? 0xFFE0823A : 0xFFE05A7A));
        }

        // Toys (in species order, each once)
        LinkedHashSet<String> toys = new LinkedHashSet<>();
        for (SlimeSpecies sp : SlimeSpecies.values()) if (sp.getFavoriteToyId() != null) toys.add(sp.getFavoriteToyId());
        toys.add("resource_detector");   // SR2 v1.2: a toy for the rancher, no slime's favourite
        for (String toy : toys) {
            String id = "toy_" + toy;
            List<SlimeSpecies> fans = new ArrayList<>();
            for (SlimeSpecies sp : SlimeSpecies.values()) if (toy.equals(sp.getFavoriteToyId())) fans.add(sp);
            List<Section> s = fans.isEmpty() ? List.of()
                    : List.of(new Section(tr("tpl.toy.1.t"), tr("tpl.toy.1")), new Section(tr("tpl.toy.2.t"), tr("tpl.toy.2")));
            out.get(Tab.TOYS).add(new Entry(id, Tab.TOYS, "item:mcslime:" + toy, tr("e." + id + ".name"), tr("e." + id + ".intro"),
                    List.of(fact("toy_of", join(fans))), sections(lang, id, s),
                    fans.isEmpty() ? Tab.TOYS.accent : 0xFF000000 | fans.get(0).getOuterColor()));
        }

        // Chickens
        for (SRChickenBreed b : SRChickenBreed.values()) {
            String id = "chicken_" + b.name().toLowerCase(Locale.ROOT);
            MutableComponent family = Component.translatable("entity.mcslime." + b.hen);
            if (b.rooster != null) family.append(" · ").append(Component.translatable("entity.mcslime." + b.rooster));
            if (b.chick != null) family.append(" · ").append(Component.translatable("entity.mcslime." + b.chick));
            List<SlimeSpecies> hunters = new ArrayList<>();
            for (SlimeSpecies sp : SlimeSpecies.values()) {
                String fav = sp.getFavoriteFoodId();
                if (fav != null && (fav.equals(b.hen) || fav.equals(b.rooster))) hunters.add(sp);
            }
            List<Section> s = new ArrayList<>();
            if (b != SRChickenBreed.ELDER) s.add(new Section(tr("tpl.chicken.1.t"), tr("tpl.chicken.1")));
            s.add(new Section(tr("tpl.chicken.2.t"), tr("tpl.chicken.2")));
            out.get(Tab.CHICKENS).add(new Entry(id, Tab.CHICKENS, "item:mcslime:" + b.hen + "_spawn_egg",
                    tr("e." + id + ".name"), tr("e." + id + ".intro"),
                    List.of(fact("family", family), fact("fav_food", tr("fact.meat")),
                            fact("hunted_by", hunters.isEmpty() ? tr("fact.none") : join(hunters))),
                    sections(lang, id, s), Tab.CHICKENS.accent));
        }

        addStatic(out, lang, Tab.RANCH, "ranch_", RANCH, "fact.facility");
        addStatic(out, lang, Tab.TECH, "tech_", TECH, "fact.gadget");
        addStatic(out, lang, Tab.WORLD, "world_", WORLD, "fact.phenomenon");
        addStatic(out, lang, Tab.GUIDES, "guide_", GUIDES, "fact.guide");
        return out;
    }

    private static void addStatic(Map<Tab, List<Entry>> out, Language lang, Tab tab, String prefix, String[][] rows, String category) {
        for (String[] r : rows) {
            String id = prefix + r[0];
            out.get(tab).add(new Entry(id, tab, r[1], tr("e." + id + ".name"), tr("e." + id + ".intro"),
                    List.of(fact("category", tr(category))), sections(lang, id), tab.accent));
        }
    }

    /** Sections n = 1, 2, ... written in the lang file for this entry. */
    private static List<Section> sections(Language lang, String id) {
        return sections(lang, id, new ArrayList<>());
    }

    private static List<Section> sections(Language lang, String id, List<Section> head) {
        List<Section> s = new ArrayList<>(head);
        for (int n = 1; n < 32 && lang.has(P + "e." + id + "." + n); n++) {
            s.add(new Section(tr("e." + id + "." + n + ".t"), tr("e." + id + "." + n)));
        }
        return s;
    }

    private static Fact fact(String key, Component value) {
        return new Fact(tr("fact." + key), value);
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    private static Component diet(SlimeDiet d) {
        return tr("diet." + d.getId());
    }

    public static Component slimeName(SlimeSpecies sp) {
        return Component.translatable("entity.mcslime." + sp.getId() + "_slime");
    }

    /** Favourite foods are items (fruit / veggies) or chicken variants (meat eaters). */
    public static Component foodName(String id) {
        Language lang = Language.getInstance();
        if (lang.has("item.mcslime." + id)) return Component.translatable("item.mcslime." + id);
        if (lang.has("entity.mcslime." + id)) return Component.translatable("entity.mcslime." + id);
        return Component.translatable("block.mcslime." + id);
    }

    private static Component join(List<SlimeSpecies> species) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < species.size(); i++) {
            if (i > 0) c.append(", ");
            c.append(slimeName(species.get(i)));
        }
        return species.isEmpty() ? tr("fact.none") : c;
    }

    /** Who eats a food category (short): omnivores + that diet, as diet names. */
    private static Component eaters(SlimeDiet cat) {
        if (cat == SlimeDiet.ASH) return slimeName(SlimeSpecies.FIRE);
        if (cat == SlimeDiet.NECTAR) return slimeName(SlimeSpecies.FLUTTER);
        return diet(cat).copy().append(" · ").append(diet(SlimeDiet.OMNIVORE));
    }
}
