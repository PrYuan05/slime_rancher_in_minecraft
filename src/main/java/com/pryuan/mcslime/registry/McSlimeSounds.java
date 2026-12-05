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

    // --- Species-specific SR2 voices & abilities ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_COTTON_HOP =
            register("entity.mcslime.cotton_slime.hop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_COTTON_HIGHJUMP =
            register("entity.mcslime.cotton_slime.highjump");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BATTY_HAPPY =
            register("entity.mcslime.batty_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BATTY_SURPRISED =
            register("entity.mcslime.batty_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTTER_HAPPY =
            register("entity.mcslime.flutter_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTTER_SURPRISED =
            register("entity.mcslime.flutter_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTTER_FLY =
            register("entity.mcslime.flutter_slime.fly");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ANGLER_HAPPY =
            register("entity.mcslime.angler_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ANGLER_SURPRISED =
            register("entity.mcslime.angler_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ANGLER_FLASH =
            register("entity.mcslime.angler_slime.flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_PUDDLE_HAPPY =
            register("entity.mcslime.puddle_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_PUDDLE_SURPRISED =
            register("entity.mcslime.puddle_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TWIN_HAPPY =
            register("entity.mcslime.twin_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TWIN_SURPRISED =
            register("entity.mcslime.twin_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SLOOMBER_YAWN =
            register("entity.mcslime.sloomber_slime.yawn");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SLOOMBER_PUFF =
            register("entity.mcslime.sloomber_slime.puff");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CRYSTAL_FORM =
            register("entity.mcslime.crystal_slime.form");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CRYSTAL_EXPLODE =
            register("entity.mcslime.crystal_slime.explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_DERVISH_CYCLONE =
            register("entity.mcslime.dervish_slime.cyclone");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TANGLE_AURA =
            register("entity.mcslime.tangle_slime.aura");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HUNTER_APPEAR =
            register("entity.mcslime.hunter_slime.appear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HUNTER_VANISH =
            register("entity.mcslime.hunter_slime.vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BOOM_EXPLODE =
            register("entity.mcslime.boom_slime.explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BOUNCE =
            register("entity.mcslime.slime.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_CHOMP =
            register("entity.mcslime.slime.chomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SPLAT =
            register("entity.mcslime.slime.splat");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SPAWN_RADIANT =
            register("entity.mcslime.slime.spawn_radiant");
    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_GULP =
            register("entity.mcslime.gordo.gulp");

    // --- Chickens ---
    public static final DeferredHolder<SoundEvent, SoundEvent> HEN_IDLE =
            register("entity.mcslime.hen.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHICK_IDLE =
            register("entity.mcslime.chick.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROOSTER_IDLE =
            register("entity.mcslime.rooster.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> THUNDERCLUCK_IDLE =
            register("entity.mcslime.thundercluck.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> THUNDERCLUCK_DEATH =
            register("entity.mcslime.thundercluck.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHICKEN_FLAP =
            register("entity.mcslime.chicken.flap");

    // --- Tarr ---
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_ALARM =
            register("entity.mcslime.tarr.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_CHOMP =
            register("entity.mcslime.tarr.chomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_DEATH =
            register("entity.mcslime.tarr.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_FEAR =
            register("entity.mcslime.tarr.fear");

    // --- Ranch & Vacpack ---
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_BUILD_PEN =
            register("block.mcslime.ranch.build_pen");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_BUILD_SPECIAL =
            register("block.mcslime.ranch.build_special");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_BUTTON_PRESS =
            register("ui.mcslime.ranch_button");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_SPRINKLER =
            register("block.mcslime.ranch.sprinkler");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_SCARESLIME_HIT =
            register("block.mcslime.ranch.scareslime_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_EMPTYSHOT =
            register("item.mcslime.vacpack.emptyshot");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_SUSTAINED =
            register("item.mcslime.vacpack.sustained");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_GADGET_OPEN =
            register("item.mcslime.vacpack.gadget_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_GADGET_CLOSE =
            register("item.mcslime.vacpack.gadget_close");

    // --- Future-ready / Reserved SR2 SFX ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_AMBIENT =
            register("entity.mcslime.lucky_slime.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_LUCKY_COINS =
            register("entity.mcslime.lucky_slime.coins");
    public static final DeferredHolder<SoundEvent, SoundEvent> RARE_SLIME_POOF =
            register("entity.mcslime.rare_slime.poof");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FERAL_GROWL =
            register("entity.mcslime.feral_slime.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FERAL_RECOVER =
            register("entity.mcslime.feral_slime.recover");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TWIN_PORTAL =
            register("entity.mcslime.twin_slime.portal");

    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_START =
            register("item.mcslime.jetpack.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_LOOP =
            register("item.mcslime.jetpack.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_END =
            register("item.mcslime.jetpack.end");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_WARNING =
            register("item.mcslime.jetpack.warning");

    public static final DeferredHolder<SoundEvent, SoundEvent> PLAYER_DAMAGE =
            register("entity.mcslime.player.damage");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLAYER_JUMP =
            register("entity.mcslime.player.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLAYER_SPLASH =
            register("entity.mcslime.player.splash");

    public static final DeferredHolder<SoundEvent, SoundEvent> TELEPORTER_ARRIVE =
            register("block.mcslime.teleporter.arrive");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEPORTER_DEPART =
            register("block.mcslime.teleporter.depart");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_ARRIVE =
            register("block.mcslime.portal.arrive");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_DEPART =
            register("block.mcslime.portal.depart");

    public static final DeferredHolder<SoundEvent, SoundEvent> TREASURE_POD_OPEN =
            register("block.mcslime.treasure_pod.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_BREAK =
            register("block.mcslime.crate.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_REWARD =
            register("block.mcslime.crate.reward");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAMING_BELL =
            register("block.mcslime.taming_bell.activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CLICK =
            register("ui.mcslime.click");

    // --- Complete SR2 Slime, Tarr, Gordo & Vacpack Authentic Audio ---
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_INITIATE =
            register("item.mcslime.vacpack.initiate");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_END =
            register("item.mcslime.vacpack.end");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_ITEM_ACQUIRE =
            register("item.mcslime.vacpack.item_acquire");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_PLORT_POP =
            register("entity.mcslime.slime.plort_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_DAMAGE =
            register("entity.mcslime.slime.damage");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SPLAT_HEAVY =
            register("entity.mcslime.slime.splat_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SPIN_ATTACK =
            register("entity.mcslime.rock_slime.spin_attack");

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TABBY_WIGGLE =
            register("entity.mcslime.tabby_slime.wiggle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_COTTON_LEAPAWAY =
            register("entity.mcslime.cotton_slime.leapaway");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BATTY_BOUNCE =
            register("entity.mcslime.batty_slime.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BATTY_FLY =
            register("entity.mcslime.batty_slime.fly");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_BATTY_DAMAGE =
            register("entity.mcslime.batty_slime.damage");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTTER_BOUNCE =
            register("entity.mcslime.flutter_slime.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FLUTTER_CALM =
            register("entity.mcslime.flutter_slime.calm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ANGLER_CHARGE =
            register("entity.mcslime.angler_slime.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_ANGLER_DAMAGE =
            register("entity.mcslime.angler_slime.damage");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_PUDDLE_TOOT =
            register("entity.mcslime.puddle_slime.toot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_RINGTAIL_TRANSFORM =
            register("entity.mcslime.ringtail_slime.transform");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FIRE_AURA =
            register("entity.mcslime.fire_slime.aura");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FIRE_SNUFF =
            register("entity.mcslime.fire_slime.snuff");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TANGLE_VINE =
            register("entity.mcslime.tangle_slime.vine");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SABER_WIGGLE =
            register("entity.mcslime.saber_slime.wiggle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SLOOMBER_SLEEP =
            register("entity.mcslime.sloomber_slime.sleep");

    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_JUMP =
            register("entity.mcslime.tarr.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_HURT =
            register("entity.mcslime.tarr.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_INFECT =
            register("entity.mcslime.tarr.infect");
    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_STRAIN =
            register("entity.mcslime.gordo.strain");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(McSlimeMod.id(name)));
    }

    private McSlimeSounds() {}
}
