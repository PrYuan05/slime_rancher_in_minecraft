package com.pryuan.mcslime.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Player-attached persistent data for Vacpack (4+1 slots & upgrades), Emerald Coin Pouch, and Slimepedia.
 */
public final class McSlimeAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, McSlimeMod.MODID);

    // --- 1. Emerald Coin Pouch Attachment ---
    public static final MapCodec<EmeraldPouchModel> POUCH_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.LONG.fieldOf("balance").forGetter(EmeraldPouchModel::getBalance)
    ).apply(inst, EmeraldPouchModel::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmeraldPouchModel> POUCH_STREAM_CODEC =
            ByteBufCodecs.VAR_LONG.map(EmeraldPouchModel::new, EmeraldPouchModel::getBalance).cast();

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<EmeraldPouchModel>> EMERALD_POUCH =
            ATTACHMENTS.register("emerald_pouch", () -> AttachmentType.builder(() -> new EmeraldPouchModel())
                    .serialize(POUCH_CODEC)
                    .sync(POUCH_STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    // --- 2. Vacpack 4+1 Inventory & Upgrades Attachment ---
    private record VacSlotRecord(String id, int count) {
        static final Codec<VacSlotRecord> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("id").forGetter(VacSlotRecord::id),
                Codec.INT.fieldOf("count").forGetter(VacSlotRecord::count)
        ).apply(inst, VacSlotRecord::new));
    }

    public static final MapCodec<VacpackInventoryModel> VACPACK_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            VacSlotRecord.CODEC.listOf().fieldOf("slots").forGetter(m -> {
                List<VacSlotRecord> list = new ArrayList<>(VacpackInventoryModel.MAX_VAC_SLOT_COUNT);
                for (int i = 0; i < VacpackInventoryModel.MAX_VAC_SLOT_COUNT; i++) {
                    var s = m.getSlot(i);
                    list.add(new VacSlotRecord(s.entryId == null ? "" : s.entryId, s.count));
                }
                return list;
            }),
            Codec.INT.fieldOf("water").forGetter(VacpackInventoryModel::getWaterAmount),
            Codec.INT.fieldOf("selected").forGetter(VacpackInventoryModel::getSelectedSlot),
            Codec.INT.fieldOf("tank_level").forGetter(VacpackInventoryModel::getTankLevel),
            Codec.BOOL.fieldOf("has_water_tank").forGetter(VacpackInventoryModel::hasWaterTank),
            Codec.BOOL.fieldOf("has_jetpack").forGetter(VacpackInventoryModel::hasJetpack),
            Codec.BOOL.fieldOf("has_pulse_wave").forGetter(VacpackInventoryModel::hasPulseWave),
            Codec.BOOL.fieldOf("has_whistle").forGetter(VacpackInventoryModel::hasCompanionWhistle),
            Codec.BOOL.optionalFieldOf("equipped", false).forGetter(VacpackInventoryModel::isEquipped),
            Codec.INT.optionalFieldOf("page", 0).forGetter(VacpackInventoryModel::getPage),
            Codec.INT.optionalFieldOf("heart_module", 0).forGetter(VacpackInventoryModel::getHeartModuleLevel),
            Codec.INT.optionalFieldOf("regenerator", 0).forGetter(VacpackInventoryModel::getRegeneratorLevel),
            Codec.INT.optionalFieldOf("dash_boots", 0).forGetter(VacpackInventoryModel::getDashBootsLevel),
            Codec.INT.optionalFieldOf("extra_tank", 0).forGetter(VacpackInventoryModel::getExtraTankLevel)
    ).apply(inst, (slotList, water, selected, tankLevel, hasWater, hasJet, hasPulse, hasWhistle, equipped, page, heart, regen, dash, extraTank) -> {
        VacpackInventoryModel m = new VacpackInventoryModel();
        m.setEquipped(equipped);
        m.setPage(page);
        m.setExtraTankLevel(extraTank);
        for (int i = 0; i < Math.min(slotList.size(), VacpackInventoryModel.MAX_VAC_SLOT_COUNT); i++) {
            m.getSlot(i).entryId = slotList.get(i).id();
            m.getSlot(i).count = slotList.get(i).count();
        }
        m.setTankLevel(tankLevel);
        m.setHasWaterTank(hasWater);
        m.setHasJetpack(hasJet);
        m.setHasPulseWave(hasPulse);
        m.setHasCompanionWhistle(hasWhistle);
        m.setHeartModuleLevel(heart);
        m.setRegeneratorLevel(regen);
        m.setDashBootsLevel(dash);
        m.setWaterAmount(water);
        m.setSelectedSlot(selected);
        return m;
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, VacpackInventoryModel> VACPACK_STREAM_CODEC =
            StreamCodec.of(
                    (buf, m) -> {
                        for (int i = 0; i < VacpackInventoryModel.MAX_VAC_SLOT_COUNT; i++) {
                            var s = m.getSlot(i);
                            buf.writeUtf(s.entryId == null ? "" : s.entryId);
                            buf.writeVarInt(s.count);
                        }
                        buf.writeVarInt(m.getWaterAmount());
                        buf.writeVarInt(m.getSelectedSlot());
                        buf.writeVarInt(m.getTankLevel());
                        buf.writeBoolean(m.hasWaterTank());
                        buf.writeBoolean(m.hasJetpack());
                        buf.writeBoolean(m.hasPulseWave());
                        buf.writeBoolean(m.hasCompanionWhistle());
                        buf.writeBoolean(m.isEquipped());
                        buf.writeVarInt(m.getPage());
                        buf.writeVarInt(m.getHeartModuleLevel());
                        buf.writeVarInt(m.getRegeneratorLevel());
                        buf.writeVarInt(m.getDashBootsLevel());
                        buf.writeVarInt(m.getExtraTankLevel());
                    },
                    buf -> {
                        VacpackInventoryModel m = new VacpackInventoryModel();
                        for (int i = 0; i < VacpackInventoryModel.MAX_VAC_SLOT_COUNT; i++) {
                            m.getSlot(i).entryId = buf.readUtf();
                            m.getSlot(i).count = buf.readVarInt();
                        }
                        int water = buf.readVarInt();
                        int selected = buf.readVarInt();
                        m.setTankLevel(buf.readVarInt());
                        m.setHasWaterTank(buf.readBoolean());
                        m.setHasJetpack(buf.readBoolean());
                        m.setHasPulseWave(buf.readBoolean());
                        m.setHasCompanionWhistle(buf.readBoolean());
                        m.setEquipped(buf.readBoolean());
                        m.setPage(buf.readVarInt());
                        m.setHeartModuleLevel(buf.readVarInt());
                        m.setRegeneratorLevel(buf.readVarInt());
                        m.setDashBootsLevel(buf.readVarInt());
                        m.setExtraTankLevel(buf.readVarInt());
                        m.setWaterAmount(water);
                        m.setSelectedSlot(selected);
                        return m;
                    }
            );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<VacpackInventoryModel>> VACPACK_DATA =
            ATTACHMENTS.register("vacpack_data", () -> AttachmentType.builder(VacpackInventoryModel::new)
                    .serialize(VACPACK_CODEC)
                    .sync(VACPACK_STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    // --- 3. Slimepedia Progress Attachment ---
    public static class SlimepediaData {
        private boolean receivedStarterBook;
        private final Set<String> unlockedEntries = new HashSet<>();

        public SlimepediaData() {
            this.receivedStarterBook = false;
            this.unlockedEntries.add("basics_vacpack");
        }

        public SlimepediaData(boolean receivedStarterBook, List<String> entries) {
            this.receivedStarterBook = receivedStarterBook;
            this.unlockedEntries.addAll(entries);
            this.unlockedEntries.add("basics_vacpack");
        }

        public boolean hasReceivedStarterBook() { return receivedStarterBook; }
        public void setReceivedStarterBook(boolean v) { this.receivedStarterBook = v; }
        public Set<String> getUnlockedEntries() { return unlockedEntries; }
        public boolean unlock(String entryId) { return unlockedEntries.add(entryId); }
    }

    public static final MapCodec<SlimepediaData> SLIMEPEDIA_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.BOOL.fieldOf("starter_given").forGetter(SlimepediaData::hasReceivedStarterBook),
            Codec.STRING.listOf().fieldOf("unlocked").forGetter(d -> new ArrayList<>(d.getUnlockedEntries()))
    ).apply(inst, SlimepediaData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SlimepediaData> SLIMEPEDIA_STREAM_CODEC =
            StreamCodec.of(
                    (buf, d) -> {
                        buf.writeBoolean(d.hasReceivedStarterBook());
                        buf.writeVarInt(d.getUnlockedEntries().size());
                        for (String e : d.getUnlockedEntries()) {
                            buf.writeUtf(e);
                        }
                    },
                    buf -> {
                        boolean starter = buf.readBoolean();
                        int n = buf.readVarInt();
                        List<String> list = new ArrayList<>(n);
                        for (int i = 0; i < n; i++) list.add(buf.readUtf());
                        return new SlimepediaData(starter, list);
                    }
            );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SlimepediaData>> SLIMEPEDIA_DATA =
            ATTACHMENTS.register("slimepedia_data", () -> AttachmentType.builder(SlimepediaData::new)
                    .serialize(SLIMEPEDIA_CODEC)
                    .sync(SLIMEPEDIA_STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    // --- 4. Safe Anchor Attachment (Overworld Slime Sea + Grey Labyrinth Cloud Sea) ---
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<com.pryuan.mcslime.mechanic.safety.SafeAnchorAttachment>> SAFE_ANCHOR =
            ATTACHMENTS.register("safe_anchor", () -> AttachmentType.builder(com.pryuan.mcslime.mechanic.safety.SafeAnchorAttachment::new)
                    .serialize(com.pryuan.mcslime.mechanic.safety.SafeAnchorAttachment.CODEC)
                    .copyOnDeath()
                    .build());

    // --- 5. First-Spawn Conservatory Teleport Flag ---
    /** Game time a slime was born at (Long.MIN_VALUE = not set); saved so timed lives (unstable slimes, calm Shadows) survive reloads. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> SLIME_BORN_AT =
            ATTACHMENTS.register("slime_born_at", () -> AttachmentType.builder(() -> Long.MIN_VALUE)
                    .serialize(com.mojang.serialization.Codec.LONG.fieldOf("born_at"))
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> FIRST_SPAWN_TELEPORTED =
            ATTACHMENTS.register("first_spawn_teleported", () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .serialize(com.mojang.serialization.Codec.BOOL.fieldOf("teleported"))
                    .copyOnDeath()
                    .build());

    // --- route A M2 (terrain session): Refinery jetpack booster bought, the climb cap goes from 12 back to 24 blocks
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> JETPACK_BOOSTED =
            ATTACHMENTS.register("jetpack_boosted", () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .serialize(com.mojang.serialization.Codec.BOOL.fieldOf("boosted"))
                    .sync(ByteBufCodecs.BOOL.cast())
                    .copyOnDeath()
                    .build());

    // --- the labyrinth map (LabyrinthLayout.MAP_VERSION) this player last logged in with; 0 = from before the number
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> LABYRINTH_MAP_SEEN =
            ATTACHMENTS.register("labyrinth_map_seen", () -> AttachmentType.builder(() -> 0)
                    .serialize(com.mojang.serialization.Codec.INT.fieldOf("version"))
                    .copyOnDeath()
                    .build());

    private McSlimeAttachments() {}
}
