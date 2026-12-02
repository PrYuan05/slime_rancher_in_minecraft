package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Custom sound events sourced from Slime Rancher audio archives and registered in assets/mcslime/sounds.json.
 */
public final class McSlimeSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, McSlimeMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FIRE_HAPPY =
            register("entity.mcslime.fire_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FIRE_SURPRISED =
            register("entity.mcslime.fire_slime.surprised");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_RINGTAIL_WIGGLE =
            register("entity.mcslime.ringtail_slime.wiggle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_RINGTAIL_SPLAT =
            register("entity.mcslime.ringtail_slime.splat");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_YOLKY_HAPPY =
            register("entity.mcslime.yolky_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_YOLKY_SURPRISED =
            register("entity.mcslime.yolky_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> YOLKY_EGG_IDLE =
            register("entity.mcslime.yolky_egg.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> YOLKY_EGG_CREATE =
            register("entity.mcslime.yolky_egg.create");
    public static final DeferredHolder<SoundEvent, SoundEvent> YOLKY_EGG_BREAK =
            register("entity.mcslime.yolky_egg.break");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SABER_ROAR =
            register("entity.mcslime.saber_slime.roar");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_GOLD_SPARKLE =
            register("entity.mcslime.gold_slime.sparkle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_COINS =
            register("entity.mcslime.lucky_slime.coins");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_JINGLE =
            register("entity.mcslime.lucky_slime.jingle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_PUFF =
            register("entity.mcslime.lucky_slime.puff");

    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_ECHO_AURA =
            register("entity.mcslime.gordo.aura");
    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_ECHO_BURST =
            register("entity.mcslime.gordo.burst");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ALARM =
            register("ui.mcslime.slime_alarm");

    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_HEN_IDLE =
            register("entity.mcslime.sea_hen.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_HEN_DEATH =
            register("entity.mcslime.sea_hen.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_MUSIC_BOX =
            register("block.mcslime.music_box");

    // Additional species vocalization & ranch device sound events (mapped to existing SR audio archives with tuned pitch/variants)
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CLASSIC_HAPPY =
            register("entity.mcslime.slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CLASSIC_SURPRISED =
            register("entity.mcslime.slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SPARKLE_HAPPY =
            register("entity.mcslime.slime.sparkle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CAT_HAPPY =
            register("entity.mcslime.slime.cat_happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SOFT_PUFF =
            register("entity.mcslime.slime.puff");

    public static final DeferredHolder<SoundEvent, SoundEvent> AUTO_FEEDER_DISPENSE =
            register("block.mcslime.auto_feeder.dispense");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARVESTER_COLLECT =
            register("block.mcslime.harvester.collect");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_COLLECTOR_SUCK =
            register("block.mcslime.plort_collector.suck");
    public static final DeferredHolder<SoundEvent, SoundEvent> GARDEN_DOME_PLANT =
            register("block.mcslime.garden_dome.plant");

    // Authentic Slime Rancher audio clips integrated for slimes, vacpack, ranch upgrades, and player events
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_AMBIENT =
            register("entity.mcslime.slime.lucky_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTE_CHIME =
            register("entity.mcslime.slime.flute_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BELL_CHIME =
            register("entity.mcslime.slime.bell_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_AURA_SHIMMER =
            register("entity.mcslime.slime.aura_shimmer");

    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_SHOOT_POP =
            register("item.mcslime.vacpack.shoot_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_PULSE_WAVE =
            register("item.mcslime.vacpack.pulse_wave");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_SLOT_SWITCH =
            register("item.mcslime.vacpack.slot_switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_UPGRADE_CHIME =
            register("ui.mcslime.upgrade_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_SELL_CHIME =
            register("ui.mcslime.sell_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLAYER_KNOCKED_OUT =
            register("entity.mcslime.player.knocked_out");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(McSlimeMod.id(name)));
    }

    private McSlimeSounds() {}
}
