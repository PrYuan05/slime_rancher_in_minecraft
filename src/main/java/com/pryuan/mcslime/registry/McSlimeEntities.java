package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeEntities {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(McSlimeMod.MODID);

    // sized() 寫的是沒放大的大小，碰撞箱是它 × Attributes.SCALE（一般史萊姆 1.25）。
    // 一般史萊姆的寬和高都不超過 0.78：放大後不到 1 格，尋路和 1 格寬、1 格高的路都過得去。
    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> PINK_SLIME =
            ENTITIES.registerEntityType("pink_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.PINK);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> HONEY_SLIME =
            ENTITIES.registerEntityType("honey_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.HONEY);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.78F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> PUDDLE_SLIME =
            ENTITIES.registerEntityType("puddle_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.PUDDLE);
                return s;
            }, MobCategory.WATER_CREATURE, b -> b.sized(0.78F, 0.45F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> TABBY_SLIME =
            ENTITIES.registerEntityType("tabby_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.TABBY);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> ROCK_SLIME =
            ENTITIES.registerEntityType("rock_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.ROCK);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.72F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> PHOSPHOR_SLIME =
            ENTITIES.registerEntityType("phosphor_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.PHOSPHOR);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.70F, 0.70F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> COTTON_SLIME =
            ENTITIES.registerEntityType("cotton_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.COTTON);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.72F, 0.72F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> ANGLER_SLIME =
            ENTITIES.registerEntityType("angler_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.ANGLER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.72F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> BATTY_SLIME =
            ENTITIES.registerEntityType("batty_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.BATTY);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.70F, 0.70F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> FLUTTER_SLIME =
            ENTITIES.registerEntityType("flutter_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.FLUTTER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.68F, 0.68F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> RINGTAIL_SLIME =
            ENTITIES.registerEntityType("ringtail_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.RINGTAIL);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> BOOM_SLIME =
            ENTITIES.registerEntityType("boom_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.BOOM);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> RAD_SLIME =
            ENTITIES.registerEntityType("rad_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.RAD);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> CRYSTAL_SLIME =
            ENTITIES.registerEntityType("crystal_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.CRYSTAL);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> HUNTER_SLIME =
            ENTITIES.registerEntityType("hunter_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.HUNTER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> FIRE_SLIME =
            ENTITIES.registerEntityType("fire_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.FIRE);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> QUANTUM_SLIME =
            ENTITIES.registerEntityType("quantum_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.QUANTUM);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> DERVISH_SLIME =
            ENTITIES.registerEntityType("dervish_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.DERVISH);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> TANGLE_SLIME =
            ENTITIES.registerEntityType("tangle_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.TANGLE);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.78F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> MOSAIC_SLIME =
            ENTITIES.registerEntityType("mosaic_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.MOSAIC);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.75F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> SABER_SLIME =
            ENTITIES.registerEntityType("saber_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.SABER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> YOLKY_SLIME =
            ENTITIES.registerEntityType("yolky_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.YOLKY);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.65F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> TWIN_SLIME =
            ENTITIES.registerEntityType("twin_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.TWIN);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> SLOOMBER_SLIME =
            ENTITIES.registerEntityType("sloomber_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.SLOOMBER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.78F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> SHADOW_SLIME =
            ENTITIES.registerEntityType("shadow_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.SHADOW);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> HYPER_SLIME =
            ENTITIES.registerEntityType("hyper_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.HYPER);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.7F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> GOLD_SLIME =
            ENTITIES.registerEntityType("gold_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.GOLD);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<BaseSlimeEntity>> LUCKY_SLIME =
            ENTITIES.registerEntityType("lucky_slime", (type, level) -> {
                BaseSlimeEntity s = new BaseSlimeEntity(type, level);
                s.setSpecies(SlimeSpecies.LUCKY);
                return s;
            }, MobCategory.CREATURE, b -> b.sized(0.78F, 0.75F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<LargoSlimeEntity>> LARGO_SLIME =
            ENTITIES.registerEntityType("largo_slime", LargoSlimeEntity::new, MobCategory.CREATURE,
                    b -> b.sized(0.75F, 0.75F).clientTrackingRange(10));   // 碰撞箱＝身體 0.75 格 × Attributes.SCALE（getDimensions 會再乘 getScale，這裡不要先放大）

    public static final DeferredHolder<EntityType<?>, EntityType<GordoSlimeEntity>> GORDO_SLIME =
            ENTITIES.registerEntityType("gordo_slime", GordoSlimeEntity::new, MobCategory.CREATURE,
                    b -> b.sized(0.75F, 0.75F).clientTrackingRange(10));   // 碰撞箱＝身體 0.75 格 × Attributes.SCALE（getDimensions 會再乘 getScale，這裡不要先放大）

    public static final DeferredHolder<EntityType<?>, EntityType<TarrSlimeEntity>> TARR_SLIME =
            ENTITIES.registerEntityType("tarr_slime", TarrSlimeEntity::new, MobCategory.MONSTER,
                    b -> b.sized(0.75F, 0.75F).clientTrackingRange(10));   // × SCALE 1.8 = 1.35 格：比畫面（約 1.49 寬）小一點，過得了 2 格高的通道

    public static final DeferredHolder<EntityType<?>, EntityType<SlimeToyEntity>> SLIME_TOY =
            ENTITIES.registerEntityType("slime_toy", SlimeToyEntity::new, MobCategory.MISC,
                    b -> b.sized(0.55F, 0.55F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<SRChickenEntity>> HEN_HEN =
            ENTITIES.registerEntityType("hen_hen", (type, level) -> {
                SRChickenEntity c = new SRChickenEntity(type, level);
                c.setVariant(SRChickenEntity.HEN_HEN);
                return c;
            }, MobCategory.CREATURE, b -> b.sized(0.55F, 0.65F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<SRChickenEntity>> ROOSTRO =
            ENTITIES.registerEntityType("roostro", (type, level) -> {
                SRChickenEntity c = new SRChickenEntity(type, level);
                c.setVariant(SRChickenEntity.ROOSTRO);
                return c;
            }, MobCategory.CREATURE, b -> b.sized(0.6F, 0.72F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<SRChickenEntity>> CHICKADOO =
            ENTITIES.registerEntityType("chickadoo", (type, level) -> {
                SRChickenEntity c = new SRChickenEntity(type, level);
                c.setVariant(SRChickenEntity.CHICKADOO);
                return c;
            }, MobCategory.CREATURE, b -> b.sized(0.35F, 0.42F).clientTrackingRange(8));

    /** The other SR2 breeds (Stony, Sea, Briar, Painted, Candied, Thundercluck, Elder), keyed by variant id. */
    public static final Map<String, DeferredHolder<EntityType<?>, EntityType<SRChickenEntity>>> EXTRA_CHICKENS = new LinkedHashMap<>();

    static {
        for (String v : SRChickenBreed.allVariants()) {
            if (v.equals(SRChickenEntity.HEN_HEN) || v.equals(SRChickenEntity.ROOSTRO) || v.equals(SRChickenEntity.CHICKADOO)) continue;
            SRChickenBreed.Stage stage = SRChickenBreed.stageOf(v);
            float w = stage == SRChickenBreed.Stage.CHICK ? 0.35F : (stage == SRChickenBreed.Stage.ROOSTER ? 0.6F : 0.55F);
            float h = stage == SRChickenBreed.Stage.CHICK ? 0.42F : (stage == SRChickenBreed.Stage.ROOSTER ? 0.72F : 0.65F);
            EXTRA_CHICKENS.put(v, ENTITIES.registerEntityType(v, (type, level) -> {
                SRChickenEntity c = new SRChickenEntity(type, level);
                c.setVariant(v);
                return c;
            }, MobCategory.CREATURE, b -> b.sized(w, h).clientTrackingRange(8)));
        }
    }

    public static EntityType<BaseSlimeEntity> getSlimeType(SlimeSpecies species) {
        return switch (species) {
            case HONEY -> HONEY_SLIME.get();
            case PUDDLE -> PUDDLE_SLIME.get();
            case TABBY -> TABBY_SLIME.get();
            case ROCK -> ROCK_SLIME.get();
            case PHOSPHOR -> PHOSPHOR_SLIME.get();
            case COTTON -> COTTON_SLIME.get();
            case ANGLER -> ANGLER_SLIME.get();
            case BATTY -> BATTY_SLIME.get();
            case FLUTTER -> FLUTTER_SLIME.get();
            case RINGTAIL -> RINGTAIL_SLIME.get();
            case BOOM -> BOOM_SLIME.get();
            case RAD -> RAD_SLIME.get();
            case CRYSTAL -> CRYSTAL_SLIME.get();
            case HUNTER -> HUNTER_SLIME.get();
            case FIRE -> FIRE_SLIME.get();
            case QUANTUM -> QUANTUM_SLIME.get();
            case DERVISH -> DERVISH_SLIME.get();
            case TANGLE -> TANGLE_SLIME.get();
            case MOSAIC -> MOSAIC_SLIME.get();
            case SABER -> SABER_SLIME.get();
            case YOLKY -> YOLKY_SLIME.get();
            case TWIN -> TWIN_SLIME.get();
            case SLOOMBER -> SLOOMBER_SLIME.get();
            case SHADOW -> SHADOW_SLIME.get();
            case HYPER -> HYPER_SLIME.get();
            case GOLD -> GOLD_SLIME.get();
            case LUCKY -> LUCKY_SLIME.get();
            default -> PINK_SLIME.get();
        };
    }

    public static EntityType<SRChickenEntity> getChickenType(String variant) {
        return switch (variant) {
            case SRChickenEntity.ROOSTRO -> ROOSTRO.get();
            case SRChickenEntity.CHICKADOO -> CHICKADOO.get();
            case SRChickenEntity.HEN_HEN -> HEN_HEN.get();
            default -> EXTRA_CHICKENS.containsKey(variant) ? EXTRA_CHICKENS.get(variant).get() : HEN_HEN.get();
        };
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(PINK_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(HONEY_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(PUDDLE_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(TABBY_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(ROCK_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(PHOSPHOR_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(COTTON_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(ANGLER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(BATTY_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(FLUTTER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(RINGTAIL_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(BOOM_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(RAD_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(CRYSTAL_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(HUNTER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(FIRE_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(QUANTUM_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(DERVISH_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(TANGLE_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(MOSAIC_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(SABER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(YOLKY_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(TWIN_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(SLOOMBER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(SHADOW_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(HYPER_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(GOLD_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(LUCKY_SLIME.get(), BaseSlimeEntity.createSlimeAttributes().build());
        event.put(LARGO_SLIME.get(), LargoSlimeEntity.createLargoAttributes().build());
        event.put(GORDO_SLIME.get(), GordoSlimeEntity.createGordoAttributes().build());
        event.put(TARR_SLIME.get(), TarrSlimeEntity.createTarrAttributes().build());
        event.put(SLIME_TOY.get(), SlimeToyEntity.createToyAttributes().build());
        event.put(HEN_HEN.get(), SRChickenEntity.createChickenAttributes().build());
        event.put(ROOSTRO.get(), SRChickenEntity.createChickenAttributes().build());
        event.put(CHICKADOO.get(), SRChickenEntity.createChickenAttributes().build());
        for (var holder : EXTRA_CHICKENS.values()) {
            event.put(holder.get(), SRChickenEntity.createChickenAttributes().build());
        }
        event.put(GIGI.get(), com.pryuan.mcslime.entity.npc.GigiEntity.createAttributes().build());
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.pryuan.mcslime.entity.npc.GigiEntity>> GIGI =
            ENTITIES.registerEntityType("gigi", com.pryuan.mcslime.entity.npc.GigiEntity::new,
                    MobCategory.MISC, b -> b.sized(0.6F, 1.8F).clientTrackingRange(10));

    private McSlimeEntities() {}

    /**
     * Natural spawning rules: slimes need grass-like ground and light (like animals); Phosphor, Batty and Sloomber
     * only come out at night; Puddle spawns in shallow water (at most 3 blocks deep).
     */
    public static void registerSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        for (com.pryuan.mcslime.slime.SlimeSpecies sp : com.pryuan.mcslime.slime.SlimeSpecies.values()) {
            EntityType<BaseSlimeEntity> type;
            try { type = getSlimeType(sp); } catch (Exception e) { continue; }
            if (type == null) continue;
            if (sp == com.pryuan.mcslime.slime.SlimeSpecies.PUDDLE) {
                event.register(type, net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        McSlimeEntities::shallowWater, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
                continue;
            }
            boolean night = sp == com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR || sp == com.pryuan.mcslime.slime.SlimeSpecies.BATTY
                    || sp == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER || sp == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW;
            event.register(type, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> groundOk(level, reason, pos, night),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }

        // Register natural ON_GROUND spawn placements for all SR2 chicken breeds
        java.util.List<EntityType<SRChickenEntity>> chickenTypes = new java.util.ArrayList<>();
        chickenTypes.add(HEN_HEN.get());
        chickenTypes.add(ROOSTRO.get());
        chickenTypes.add(CHICKADOO.get());
        for (var holder : EXTRA_CHICKENS.values()) {
            chickenTypes.add(holder.get());
        }
        for (EntityType<SRChickenEntity> cType : chickenTypes) {
            event.register(cType, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> groundOk(level, reason, pos, false),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    private static boolean groundOk(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
                                    net.minecraft.core.BlockPos pos, boolean night) {
        var below = level.getBlockState(pos.below());
        if (below.isAir() || !below.getFluidState().isEmpty()) return false;
        if (reason != net.minecraft.world.entity.EntitySpawnReason.NATURAL && reason != net.minecraft.world.entity.EntitySpawnReason.CHUNK_GENERATION) return true;
        var dim = level.getLevel().dimension();
        if (dim == net.minecraft.world.level.Level.NETHER || dim == net.minecraft.world.level.Level.END) return true;
        if (com.pryuan.mcslime.world.SlimeDensityManager.isAreaOverpopulated(level, pos, reason)) return false;
        if (night) {
            // Nocturnal / cave slimes (Phosphor, Batty, Sloomber, Shadow) spawn at night OR in dark caves/vaults
            return level.getLevel().isDarkOutside() || (!level.canSeeSky(pos) && level.getRawBrightness(pos, 0) <= 6);
        }
        return true;
    }

    private static boolean shallowWater(EntityType<BaseSlimeEntity> t, net.minecraft.world.level.ServerLevelAccessor level,
                                        net.minecraft.world.entity.EntitySpawnReason reason, net.minecraft.core.BlockPos pos,
                                        net.minecraft.util.RandomSource random) {
        if (!level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) return false;
        if (com.pryuan.mcslime.world.SlimeDensityManager.isAreaOverpopulated(level, pos, reason)) return false;
        int depth = 0;
        net.minecraft.core.BlockPos p = pos;
        while (depth < 6 && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) { depth++; p = p.below(); }
        return depth <= 5;   // likes shallow water, but rivers are often 3-5 deep
    }
}
