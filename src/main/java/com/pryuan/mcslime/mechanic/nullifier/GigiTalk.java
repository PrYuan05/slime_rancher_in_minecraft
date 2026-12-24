package com.pryuan.mcslime.mechanic.nullifier;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Talking with the Prisma Core's Gigi (user 2026-12-24: 「改成跟 Gigi 說話」). With all 5 Harmonizers rung she asks whether to start the
 * Purification Battle, and it starts with that answer, not with the talk. The question is the game's own dialog; the answer is checked anew
 * when it arrives, as the world may have moved on while the player was reading. What a purified labyrinth offers (the replay of the
 * disruptions, the battle again) stays with the console. The words are our own plain prompts, not lines from SR2.
 */
public final class GigiTalk {
    /** What a talk came to. */
    public enum Talk { HARMONIZERS_MISSING, READY, BATTLE_RUNNING, PURIFIED }

    /** What a yes did; {@code NOTHING}: the labyrinth is purified already. */
    public enum Result { NOTHING, HARMONIZERS_MISSING, BATTLE_STARTED, BATTLE_RUNNING }

    private static final Identifier START = McSlimeMod.id("gigi/start");

    private record Asked(ResourceKey<Level> level, Vec3 at) {}

    private static final double EARSHOT = 10.0D;
    /** Who has been asked something, and where they stood: an answer counts once, and only from there. */
    private static final Map<UUID, Asked> ASKED = new HashMap<>();

    private GigiTalk() {}

    /** Only the Gigi in there starts the battle, not one set down elsewhere. */
    public static boolean atCore(ResourceKey<Level> level, Vec3 at) { return level == LabyrinthDimension.LEVEL && inCoreHall(at.x, at.z); }

    public static boolean inCoreHall(double x, double z) {
        return Math.hypot(x - LabyrinthLayout.CX - 0.5D, z - LabyrinthLayout.CZ - 0.5D) <= LabyrinthLayout.CORE_R;
    }

    public static Talk talk(ServerLevel level, ServerPlayer player, ProgressionSavedData data) {
        if (data.isPurificationActive()) {
            tellRunning(player, data);
            return Talk.BATTLE_RUNNING;
        }
        if (data.isLabyrinthStabilized()) return Talk.PURIFIED;
        List<String> missing = PurificationBattleManager.missingHarmonizers(data);
        if (!missing.isEmpty()) {
            tell(player, missingMessage(missing));
            return Talk.HARMONIZERS_MISSING;
        }
        if (player.connection != null && !player.isFakePlayer()) {
            ASKED.put(player.getUUID(), new Asked(level.dimension(), player.position()));
            player.openDialog(Holder.direct(question()));
        }
        return Talk.READY;
    }

    /** An answer as it comes from a player's screen; false when it is not one to Gigi. */
    public static boolean onClick(ServerPlayer player, Identifier id) {
        if (!START.equals(id)) return false;
        Asked asked = ASKED.remove(player.getUUID());
        ServerLevel level = player.level();
        if (asked != null && asked.level() == level.dimension() && asked.at().closerThan(player.position(), EARSHOT) && player.isAlive())
            start(level, player, ProgressionSavedData.get(level));
        return true;
    }

    public static void forget(ServerPlayer player) { ASKED.remove(player.getUUID()); }

    /** The player said yes. {@code data}: the world's own progress; tests bring one of theirs. */
    public static Result start(ServerLevel level, ServerPlayer player, ProgressionSavedData data) {
        if (data.isPurificationActive()) {   // someone else was quicker
            tellRunning(player, data);
            return Result.BATTLE_RUNNING;
        }
        if (data.isLabyrinthStabilized()) return Result.NOTHING;
        if (!PurificationBattleManager.tryStartBattle(level, data)) {
            tell(player, missingMessage(PurificationBattleManager.missingHarmonizers(data)));
            return Result.HARMONIZERS_MISSING;
        }
        level.playSound(null, player.blockPosition(), McSlimeSounds.PRISMA_BARRIER_START.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
        return Result.BATTLE_STARTED;
    }

    /** "Start the battle" and "not now", which only closes the screen. The game goes on behind it. */
    public static MultiActionDialog question() {
        return new MultiActionDialog(new CommonDialogData(Component.translatable("dialogue.mcslime.gigi.name"), Optional.empty(), true, false, DialogAction.CLOSE,
                List.of(new PlainMessage(Component.translatable("dialogue.mcslime.gigi.ready", PurificationBattleManager.TARGET_CLEARS), 260)), List.of()),
                List.of(button("start", Optional.of(new CustomAll(START, Optional.empty()))), button("not_yet", Optional.empty())), Optional.empty(), 1);
    }

    private static ActionButton button(String answer, Optional<net.minecraft.server.dialog.action.Action> action) {
        return new ActionButton(new CommonButtonData(Component.translatable("dialogue.mcslime.gigi.answer." + answer), 200), action);
    }

    /** "2 Harmonizers still to ring: Fire (red), Moon (violet)". */
    public static Component missingMessage(List<String> colors) {
        MutableComponent names = Component.empty();
        for (int i = 0; i < colors.size(); i++) {
            // Chinese has no spaces to break a line at, so its fourth name starts a new one
            if (i > 0) names.append(Component.translatable(i == 3 ? "message.mcslime.list_separator_wrap" : "message.mcslime.list_separator"));
            names.append(Component.translatable("harmonizer.mcslime." + colors.get(i)));
        }
        return Component.translatable("message.mcslime.gigi_harmonizers_missing", colors.size(), names);
    }

    private static void tellRunning(ServerPlayer player, ProgressionSavedData data) {
        tell(player, Component.translatable("message.mcslime.gigi_battle_running", data.getPurificationClears(), PurificationBattleManager.TARGET_CLEARS));
    }

    private static void tell(ServerPlayer player, Component message) {
        if (player.connection != null && !player.isFakePlayer()) player.sendOverlayMessage(message);
    }
}
