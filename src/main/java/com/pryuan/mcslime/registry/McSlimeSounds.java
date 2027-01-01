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
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIMEPEDIA_OPEN =
            register("ui.mcslime.slimepedia.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIMEPEDIA_CLOSE =
            register("ui.mcslime.slimepedia.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIMEPEDIA_SLIDER =
            register("ui.mcslime.slimepedia.slider");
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
    /** SR2 water splash: the water tank spraying, and refilling at a lower pitch. */
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_WATER_SPLASH =
            register("item.mcslime.vacpack.water_splash");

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
    /** A return portal grinding up out of its Gordo's dais (SR2 pillar rise). */
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_RISE =
            register("block.mcslime.portal.rise");
    /** The risen portal lighting up as its beam climbs. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_GLOW =
            register("block.mcslime.portal.glow");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_SWITCH_ACTIVATE =
            register("block.mcslime.portal_switch.activate");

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

    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HYPER_CHARGE =
            register("entity.mcslime.hyper_slime.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HYPER_CHARGE_VOICE =
            register("entity.mcslime.hyper_slime.charge_voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HYPER_DASH =
            register("entity.mcslime.hyper_slime.dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HYPER_DASH_VOICE =
            register("entity.mcslime.hyper_slime.dash_voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_HYPER_IMPACT =
            register("entity.mcslime.hyper_slime.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SHADOW_BOUNCE =
            register("entity.mcslime.shadow_slime.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SHADOW_SPLAT =
            register("entity.mcslime.shadow_slime.splat");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SHADOW_VANISH =
            register("entity.mcslime.shadow_slime.vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SHADOW_HAPPY =
            register("entity.mcslime.shadow_slime.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_SHADOW_SURPRISED =
            register("entity.mcslime.shadow_slime.surprised");
    public static final DeferredHolder<SoundEvent, SoundEvent> LARGO_TRANSFORM =
            register("entity.mcslime.largo.transform");
    public static final DeferredHolder<SoundEvent, SoundEvent> LARGO_TRANSFORM_TARR =
            register("entity.mcslime.largo.transform_tarr");
    public static final DeferredHolder<SoundEvent, SoundEvent> LARGO_BOUNCE =
            register("entity.mcslime.largo.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> LARGO_GULP =
            register("entity.mcslime.largo.gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FERAL_BASH_LEAP =
            register("entity.mcslime.feral_slime.bash_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FERAL_BASH_LAND =
            register("entity.mcslime.feral_slime.bash_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TWIN_PORTAL_IN =
            register("entity.mcslime.twin_slime.portal_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TWIN_PORTAL_OUT =
            register("entity.mcslime.twin_slime.portal_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_FIRE_BURN =
            register("entity.mcslime.fire_slime.burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TANGLE_BUD_GROW =
            register("entity.mcslime.tangle_slime.bud_grow");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TANGLE_BUD_POP =
            register("entity.mcslime.tangle_slime.bud_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_TABBY_STEAL =
            register("entity.mcslime.tabby_slime.steal");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_GULP =
            register("entity.mcslime.slime.gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIME_JUMP =
            register("entity.mcslime.slime.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_IDLE =
            register("entity.mcslime.tarr.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_LUNGE =
            register("entity.mcslime.tarr.lunge");

    public static final DeferredHolder<SoundEvent, SoundEvent> INCINERATOR_BURN =
            register("block.mcslime.incinerator.burn");
    // SR2 doors, gates, puzzles and lab devices
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_DOOR_OPEN =
            register("block.mcslime.plort_door.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADOW_DOOR_OPEN =
            register("block.mcslime.shadow_door.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADOW_DOOR_DEPOSIT =
            register("block.mcslime.shadow_door.deposit");
    public static final DeferredHolder<SoundEvent, SoundEvent> STABILIZING_GATE_STABILIZE =
            register("block.mcslime.stabilizing_gate.stabilize");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNSTABLE_WALL_CRUMBLE =
            register("block.mcslime.unstable_wall.crumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAP_NODE_UNCOVER =
            register("block.mcslime.map_node.uncover");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENERGY_LINK_CONNECT =
            register("block.mcslime.energy_link.connect");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISMA_BARRIER_START =
            register("block.mcslime.prisma_barrier.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGI_AWARD =
            register("entity.mcslime.gigi.award");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARMONIZER_ACTIVATE =
            register("block.mcslime.harmonizer.activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_STATUE_ACTIVATE =
            register("block.mcslime.plort_statue.activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIANT_PROJECTOR_ROTATE =
            register("block.mcslime.radiant_projector.rotate");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_FOG_LAMP_ON =
            register("block.mcslime.sea_fog_lamp.on");
    // plort statues: the note each fed statue sings (pitched up per statue of its door) and the door's opening jingle
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_STATUE_FEED =
            register("block.mcslime.plort_statue.feed");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_STATUE_COMPLETE =
            register("block.mcslime.plort_statue.complete");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_FOG_LAMP_OFF =
            register("block.mcslime.sea_fog_lamp.off");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISMA_POP =
            register("entity.mcslime.prisma.pop");
    /** SR2 resource node: the node opening, and the resources popping out. */
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_NODE_HARVEST =
            register("block.mcslime.resource_node.harvest");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_NODE_REWARD =
            register("block.mcslime.resource_node.reward");
    /** SR2 crystal shard shatter (Crystal slime spikes). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTAL_SPIKE_SHATTER =
            register("block.mcslime.crystal_spike.shatter");
    /** SR2 geyser launch, when a geyser throws someone up. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GEYSER_BOOST =
            register("block.mcslime.geyser.boost");
    /** A geyser's jet while it runs (loop, client/GeyserSoundClient), and the jet dying down. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GEYSER_SPOUT =
            register("block.mcslime.geyser.spout");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEYSER_SPOUT_END =
            register("block.mcslime.geyser.spout_end");
    /** SR2's plain Labyrinth switch (labySwitchSimple) pressed. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_SWITCH_PRESS =
            register("block.mcslime.labyrinth_switch.press");
    /** The big water gate parting or closing: 10 s, its thud as the pieces stop. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_WATER_GATE_MOVE =
            register("block.mcslime.labyrinth_water_gate.move");
    /** The Impossible Sky's wheel window opening. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_WHEEL_DOOR_OPEN =
            register("block.mcslime.labyrinth_wheel_door.open");
    /** SR2's labyrinthDoor_simple, the bronze grate in an arch, sinking into the floor or rising. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_GRATE_DOOR_MOVE =
            register("block.mcslime.labyrinth_grate_door.move");
    /** The Grey Labyrinth's quiet running sounds (loops, client/LabyrinthAmbienceClient): fountain, wall basin, great pipes, thin copper pipes, grated pipe mouths, aquarium, lamps. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_FOUNTAIN_AMBIENT =
            register("block.mcslime.labyrinth_fountain.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_TROUGH_AMBIENT =
            register("block.mcslime.labyrinth_trough.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_PIPE_AMBIENT =
            register("block.mcslime.labyrinth_pipe.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_PIPE_THIN_AMBIENT =
            register("block.mcslime.labyrinth_pipe_thin.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_PIPE_GRATE_AMBIENT =
            register("block.mcslime.labyrinth_pipe_grate.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_AQUARIUM_AMBIENT =
            register("block.mcslime.labyrinth_aquarium.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_LAMP_HUM =
            register("block.mcslime.labyrinth_lamp.hum");
    /** A hanging lamp stirring now and then, one of several creaks: a big one, a small one. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_LAMP_SWING_LARGE =
            register("block.mcslime.labyrinth_lamp.swing_large");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_LAMP_SWING_SMALL =
            register("block.mcslime.labyrinth_lamp.swing_small");
    /** SR2's Waterworks platform let down (27 seconds; SR2 starts it 1.2 seconds after the switch). */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_WATERWORKS_PLATFORM_LOWER =
            register("block.mcslime.labyrinth_waterworks_platform.lower");
    /** SR2's discordant bell: its switch's melody, the bell starting up, and one stroke of it and of its echo (five notes each). */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BELL_SWITCH =
            register("block.mcslime.labyrinth_bell.switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BELL_ACTIVATE =
            register("block.mcslime.labyrinth_bell.activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BELL_RING_PRIMARY =
            register("block.mcslime.labyrinth_bell.ring_primary");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BELL_RING_SECONDARY =
            register("block.mcslime.labyrinth_bell.ring_secondary");
    /** The round door and the well's bronze door: as long as they sink ({@code LabyrinthRoundDoorBlockEntity.SINK}), then the thud. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BRONZE_DOOR_OPEN =
            register("block.mcslime.labyrinth_bronze_door.open");
    /** A portal switch that comes up out of the ground and goes back. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_SWITCH_RISE =
            register("block.mcslime.portal_switch.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_SWITCH_SINK =
            register("block.mcslime.portal_switch.sink");
    /** The core road's two stone bridges (thud at 2.2 seconds) and the Waterworks' walkway (3.1): one sound for the whole way up. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_BRIDGE_RISE =
            register("block.mcslime.labyrinth_bridge.rise");
    /** The sea of clouds over the core road goes down: SR2's own sound for it, 16 seconds. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_CLOUDS_SINK =
            register("block.mcslime.labyrinth_clouds.sink");
    public static final DeferredHolder<SoundEvent, SoundEvent> LABYRINTH_WALKWAY_RISE =
            register("block.mcslime.labyrinth_walkway.rise");
    /** The last battle: a growth comes, and is sprayed ({@link #TARR_GROWTH_WASH} once it bursts, and for each spray that hurts the barrier). */
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_GROWTH_SPAWN =
            register("block.mcslime.tarr_growth.spawn");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_GROWTH_HIT =
            register("block.mcslime.tarr_growth.hit");
    /** Its intakes, and its sprinkler: turned on, and the water for the ten seconds that it runs. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_INTAKE_ACCEPT =
            register("block.mcslime.core_intake.accept");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_INTAKE_REJECT =
            register("block.mcslime.core_intake.reject");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_SPRINKLER_START =
            register("block.mcslime.core_sprinkler.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_SPRINKLER_RUN =
            register("block.mcslime.core_sprinkler.run");
    /** Its barrier comes up, throws water back, and turns red; the battle is won. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_BARRIER_RISE =
            register("block.mcslime.core_barrier.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_BARRIER_BLOCK =
            register("block.mcslime.core_barrier.block");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_BARRIER_OPEN =
            register("block.mcslime.core_barrier.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_FIGHT_WON =
            register("block.mcslime.core_fight.won");
    /** SR2's discordant wall: a Nullifier quiets it, it comes back, and it is there (a loop, as the next two: client/LabyrinthAmbienceClient). */
    public static final DeferredHolder<SoundEvent, SoundEvent> UNSTABLE_WALL_OPEN =
            register("block.mcslime.unstable_wall.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNSTABLE_WALL_CLOSE =
            register("block.mcslime.unstable_wall.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNSTABLE_WALL_HUM =
            register("block.mcslime.unstable_wall.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> STABILIZING_GATE_HUM =
            register("block.mcslime.stabilizing_gate.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIGHT_BEAM_HUM =
            register("block.mcslime.light_beam.hum");
    /** A radiant beam loses the device it had hold of ({@link #ENERGY_LINK_CONNECT} when it takes hold). */
    public static final DeferredHolder<SoundEvent, SoundEvent> ENERGY_LINK_DISCONNECT =
            register("block.mcslime.energy_link.disconnect");
    /** Rainbow flames (client/FlameSoundClient), and what they do to a player who runs into them. */
    public static final DeferredHolder<SoundEvent, SoundEvent> RAINBOW_FLAMES_START =
            register("block.mcslime.rainbow_flames.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAINBOW_FLAMES_LOOP =
            register("block.mcslime.rainbow_flames.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAINBOW_FLAMES_END =
            register("block.mcslime.rainbow_flames.end");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAINBOW_FLAMES_BURN =
            register("block.mcslime.rainbow_flames.burn");
    /** SR2 hydro turret firing its water jet. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDRO_TURRET_FIRE =
            register("block.mcslime.hydro_turret.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> REFINERY_OPEN =
            register("block.mcslime.refinery.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> REFINERY_CRAFT =
            register("block.mcslime.refinery.craft");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLORT_MARKET_COINS =
            register("block.mcslime.plort_market.coins");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILO_DEPOSIT =
            register("block.mcslime.silo.deposit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILO_WITHDRAW =
            register("block.mcslime.silo.withdraw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_SNARE_BAIT =
            register("block.mcslime.gordo_snare.bait");
    public static final DeferredHolder<SoundEvent, SoundEvent> GORDO_SNARE_SPRING =
            register("block.mcslime.gordo_snare.spring");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_GADGET_PLACE =
            register("block.mcslime.ranch.gadget_place");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_GADGET_REMOVE =
            register("block.mcslime.ranch.gadget_remove");
    public static final DeferredHolder<SoundEvent, SoundEvent> RANCH_GADGET_READY =
            register("block.mcslime.ranch.gadget_ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRUIT_TREE_RUSTLE =
            register("block.mcslime.fruit_tree.rustle");
    /** SR2 tarr-growth hit: a tarr growth washed away with water. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TARR_GROWTH_WASH =
            register("block.mcslime.tarr_growth.wash");
    /** SR2 fireflower sizzle: a phosphor slime smoking, then fizzling out, in sunlight. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PHOSPHOR_SIZZLE =
            register("entity.mcslime.phosphor_slime.sizzle");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROP_PLUCK =
            register("block.mcslime.crop.pluck");
    public static final DeferredHolder<SoundEvent, SoundEvent> POND_FILL =
            register("block.mcslime.pond.fill");
    public static final DeferredHolder<SoundEvent, SoundEvent> POND_DRAIN =
            register("block.mcslime.pond.drain");

    /** Vacpack shot landing, by what was shot. */
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_HIT_PLORT =
            register("item.mcslime.vacpack.hit_plort");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_HIT_FOOD =
            register("item.mcslime.vacpack.hit_food");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_HIT_CHICKEN =
            register("item.mcslime.vacpack.hit_chicken");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAC_HIT_SOFT =
            register("item.mcslime.vacpack.hit_soft");

    /** Per-toy bump sounds (SR2 hit_* sets), keyed by toy id. */
    private static final java.util.Map<String, DeferredHolder<SoundEvent, SoundEvent>> TOY_HITS = new java.util.HashMap<>();
    static {
        for (String toy : new String[]{"beach_ball", "yarn_ball", "night_light", "buzzy_bee", "rubber_ducky", "bouncy_ball",
                "glow_worm", "full_moon", "pufferfish", "trash_can", "stego_buddy", "happy_plush_bread_loaf", "stuffed_chicken",
                "sol_mate", "gyro_top", "spinner_toy", "stuffed_sheep", "rocket_ship", "big_rock", "bomb_ball", "crystal_ball",
                "charcoal_brick", "power_cell", "puzzle_cube", "disco_ball"}) {
            TOY_HITS.put(toy, register("entity.mcslime.slime_toy.hit_" + toy));
        }
    }

    // Resource Detector toy (SR2 v1.2): lock-on, the ping by distance, the screen showing the target
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_DETECTOR_LOCK = register("item.mcslime.resource_detector.lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_DETECTOR_DISPLAY_TARGET = register("item.mcslime.resource_detector.display_target");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_DETECTOR_PING_FAR = register("item.mcslime.resource_detector.ping_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_DETECTOR_PING_MEDIUM = register("item.mcslime.resource_detector.ping_medium");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESOURCE_DETECTOR_PING_CLOSE = register("item.mcslime.resource_detector.ping_close");

    public static SoundEvent toyHit(String toyId) {
        DeferredHolder<SoundEvent, SoundEvent> h = TOY_HITS.get(toyId);
        return h != null ? h.get() : VAC_HIT_SOFT.get();
    }

    // --- Zone ambience beds (SR2 non-spatial wind / cave loops, seamless & level-matched) ---
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_ZONE_RAINBOW_FIELDS =
            register("ambient.mcslime.zone.rainbow_fields");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_ZONE_EMBER_VALLEY =
            register("ambient.mcslime.zone.ember_valley");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_ZONE_STARLIGHT_STRAND =
            register("ambient.mcslime.zone.starlight_strand");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_ZONE_POWDERFALL_BLUFFS =
            register("ambient.mcslime.zone.powderfall_bluffs");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_ZONE_GREY_LABYRINTH =
            register("ambient.mcslime.zone.grey_labyrinth");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_UNDERGROUND =
            register("ambient.mcslime.underground");

    // --- SR2 weather: looping beds, thunder / lightning, pollen vine growth ---
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_WIND_LIGHT = register("weather.mcslime.wind_light");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_WIND_HEAVY = register("weather.mcslime.wind_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_RAIN_MEDIUM = register("weather.mcslime.rain_medium");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_RAIN_HEAVY = register("weather.mcslime.rain_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_SLIMERAIN = register("weather.mcslime.slimerain");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_THUNDER_FAR = register("weather.mcslime.thunder_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_THUNDER_NEAR = register("weather.mcslime.thunder_near");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_LIGHTNING = register("weather.mcslime.lightning");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_POLLEN_GROW = register("weather.mcslime.pollen_grow");

    /** SR2 footsteps, jumps and landings by ground material, keyed "step.grass", "jump.stone", "land_heavy.snow"... */
    private static final java.util.Map<String, DeferredHolder<SoundEvent, SoundEvent>> FOOTSTEPS = new java.util.HashMap<>();
    static {
        FOOTSTEPS.put("step.grass", register("player.mcslime.step.grass"));
        FOOTSTEPS.put("step.foliage", register("player.mcslime.step.foliage"));
        FOOTSTEPS.put("step.dirt", register("player.mcslime.step.dirt"));
        FOOTSTEPS.put("step.stone", register("player.mcslime.step.stone"));
        FOOTSTEPS.put("step.glass", register("player.mcslime.step.glass"));
        FOOTSTEPS.put("step.metal", register("player.mcslime.step.metal"));
        FOOTSTEPS.put("step.snow", register("player.mcslime.step.snow"));
        FOOTSTEPS.put("step.quilt", register("player.mcslime.step.quilt"));
        FOOTSTEPS.put("step.moss", register("player.mcslime.step.moss"));
        FOOTSTEPS.put("step.honey", register("player.mcslime.step.honey"));
        FOOTSTEPS.put("jump.foliage", register("player.mcslime.jump.foliage"));
        FOOTSTEPS.put("jump.dirt", register("player.mcslime.jump.dirt"));
        FOOTSTEPS.put("jump.stone", register("player.mcslime.jump.stone"));
        FOOTSTEPS.put("jump.glass", register("player.mcslime.jump.glass"));
        FOOTSTEPS.put("jump.metal", register("player.mcslime.jump.metal"));
        FOOTSTEPS.put("jump.snow", register("player.mcslime.jump.snow"));
        FOOTSTEPS.put("jump.quilt", register("player.mcslime.jump.quilt"));
        FOOTSTEPS.put("jump.moss", register("player.mcslime.jump.moss"));
        FOOTSTEPS.put("jump.honey", register("player.mcslime.jump.honey"));
        FOOTSTEPS.put("land.foliage", register("player.mcslime.land.foliage"));
        FOOTSTEPS.put("land.dirt", register("player.mcslime.land.dirt"));
        FOOTSTEPS.put("land.honey", register("player.mcslime.land.honey"));
        FOOTSTEPS.put("land.stone", register("player.mcslime.land.stone"));
        FOOTSTEPS.put("land.glass", register("player.mcslime.land.glass"));
        FOOTSTEPS.put("land.metal", register("player.mcslime.land.metal"));
        FOOTSTEPS.put("land.snow", register("player.mcslime.land.snow"));
        FOOTSTEPS.put("land.quilt", register("player.mcslime.land.quilt"));
        FOOTSTEPS.put("land.moss", register("player.mcslime.land.moss"));
        FOOTSTEPS.put("land_heavy.foliage", register("player.mcslime.land_heavy.foliage"));
        FOOTSTEPS.put("land_heavy.dirt", register("player.mcslime.land_heavy.dirt"));
        FOOTSTEPS.put("land_heavy.stone", register("player.mcslime.land_heavy.stone"));
        FOOTSTEPS.put("land_heavy.glass", register("player.mcslime.land_heavy.glass"));
        FOOTSTEPS.put("land_heavy.metal", register("player.mcslime.land_heavy.metal"));
        FOOTSTEPS.put("land_heavy.snow", register("player.mcslime.land_heavy.snow"));
        FOOTSTEPS.put("land_heavy.quilt", register("player.mcslime.land_heavy.quilt"));
        FOOTSTEPS.put("land_heavy.moss", register("player.mcslime.land_heavy.moss"));
        FOOTSTEPS.put("land_heavy.honey", register("player.mcslime.land_heavy.honey"));
    }

    /** The SR2 player sound for a kind ("step", "jump", "land", "land_heavy") and material, or null if SR2 has none. */
    public static SoundEvent footstep(String kind, String material) {
        DeferredHolder<SoundEvent, SoundEvent> h = FOOTSTEPS.get(kind + "." + material);
        return h == null ? null : h.get();
    }

    /** SR2 environment emitters: waterfall / lava fall loops, cave drips, lava bursts. */
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_WATERFALL = register("ambient.mcslime.waterfall");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_LAVA_FALL = register("ambient.mcslime.lava_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_CAVE_DRIP = register("ambient.mcslime.cave_drip");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_LAVA_BURST = register("ambient.mcslime.lava_burst");

    /** SR2 zone themes keyed by {@link com.pryuan.mcslime.client.IslandZones#musicTrack}. */
    private static final java.util.Map<String, DeferredHolder<SoundEvent, SoundEvent>> ZONE_MUSIC = new java.util.HashMap<>();
    static {
        ZONE_MUSIC.put("rainbow_fields_day", register("music.mcslime.zone.rainbow_fields_day"));
        ZONE_MUSIC.put("rainbow_fields_night", register("music.mcslime.zone.rainbow_fields_night"));
        ZONE_MUSIC.put("ember_valley_day", register("music.mcslime.zone.ember_valley_day"));
        ZONE_MUSIC.put("ember_valley_night", register("music.mcslime.zone.ember_valley_night"));
        ZONE_MUSIC.put("starlight_strand_day", register("music.mcslime.zone.starlight_strand_day"));
        ZONE_MUSIC.put("starlight_strand_night", register("music.mcslime.zone.starlight_strand_night"));
        ZONE_MUSIC.put("powderfall_bluffs_day", register("music.mcslime.zone.powderfall_bluffs_day"));
        ZONE_MUSIC.put("powderfall_bluffs_night", register("music.mcslime.zone.powderfall_bluffs_night"));
        ZONE_MUSIC.put("labyrinth_hub", register("music.mcslime.zone.labyrinth_hub"));
        ZONE_MUSIC.put("labyrinth_dream_land", register("music.mcslime.zone.labyrinth_dream_land"));
        ZONE_MUSIC.put("labyrinth_lava_depths", register("music.mcslime.zone.labyrinth_lava_depths"));
        ZONE_MUSIC.put("labyrinth_terrarium", register("music.mcslime.zone.labyrinth_terrarium"));
        ZONE_MUSIC.put("labyrinth_waterworks", register("music.mcslime.zone.labyrinth_waterworks"));
        ZONE_MUSIC.put("weather_pollen", register("music.mcslime.weather.pollen"));
        ZONE_MUSIC.put("weather_rain", register("music.mcslime.weather.rain"));
        ZONE_MUSIC.put("weather_thunder", register("music.mcslime.weather.thunder"));
        ZONE_MUSIC.put("weather_wind", register("music.mcslime.weather.wind"));
        ZONE_MUSIC.put("core_fight", register("music.mcslime.core_fight"));
    }

    /** The zone theme for a track key, or null if unknown. */
    public static SoundEvent zoneMusic(String key) {
        DeferredHolder<SoundEvent, SoundEvent> h = key == null ? null : ZONE_MUSIC.get(key);
        return h == null ? null : h.get();
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(McSlimeMod.id(name)));
    }

    private McSlimeSounds() {}
}
