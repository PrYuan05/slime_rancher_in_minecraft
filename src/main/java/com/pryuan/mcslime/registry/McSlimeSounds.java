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

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(McSlimeMod.id(name)));
    }

    private McSlimeSounds() {}
}
