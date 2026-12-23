package com.pryuan.mcslime.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Key pictures on the message card (MCSLIME_CAPTURE_STAGE=key_icons), 1920x1080 at GUI scale 4: the 14 messages that name
 * keys in both languages, three as they were, some sent by the real blocks, and other key settings.
 */
final class KeyIconsStage {
    private KeyIconsStage() {}

    private static final int START = 100, STEP = 34, GRAB = 24;
    private static final BlockPos FLOOR = new BlockPos(0, 170, 0);

    private record Shot(String name, String language, Runnable before, Runnable after) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static Language original;

    private static Component message(String key, ChatFormatting colour, Object... args) {
        return Component.translatable("message.mcslime." + key, args).withStyle(colour);
    }

    private static void show(Component c) {
        Minecraft.getInstance().gui.hud.setOverlayMessage(c, false);
    }

    private static void plan(Minecraft mc, IntegratedServer server) {
        Component r = KeyHint.use(), l = KeyHint.attack(), s = KeyHint.sneak(), w = KeyHint.wheel();
        old("equipped", "\u771F\u7A7A\u69CD\u5DF2\u88DD\u5099\uFF08\u6EFE\u8F2A\uFF1A\u9078\u683C\u5B50\uFF0CAlt\uFF0B\u6EFE\u8F2A\uFF1A\u63DB\u4E0B\u4E00\u7D44\u56DB\u683C\uFF0C\u5DE6\u9375\uFF1A\u5C04\u51FA\uFF0C\u53F3\u9375\uFF1A\u5438\uFF0CShift\uFF0B\u53F3\u9375\uFF1A\u5438\u65B9\u584A\uFF09");
        old("intake", "\u00A7e\u624B\u6301\u4EFB\u610F\u7D50\u6676\u53F3\u9375\u5373\u53EF\u552E\u51FA\uFF08\u8E72\u4E0B\u53F3\u9375\u53EF\u6574\u7D44\u552E\u51FA\uFF09");
        old("has_tree", "\u00A7e\u9019\u584A\u8015\u5730\u5DF2\u6709\u679C\u6A39\uFF01\u6BCF\u584A\u8015\u5730\u9650\u7A2E\u4E00\u68F5\uFF08\u6F5B\u884C\uFF0B\u53F3\u9375\u5713\u9802\u53EF\u6E05\u7A7A\u4E26\u66F4\u63DB\uFF09");
        for (String lang : new String[]{"zh_tw", "en_us"}) {
            // sent by the server through the real code
            shot("equipped", lang, () -> onServer(server, () -> equip(server, true)));
            for (String block : new String[]{"plort_intake", "novice_gordo_snare", "slime_bait", "plort_price_sign"}) shot("block_" + block, lang, () -> use(server, block));
            shot("has_tree", lang, () -> show(message("garden_dome.has_tree", ChatFormatting.YELLOW, s, r)));
            shot("full", lang, () -> show(message("garden_dome.full", ChatFormatting.YELLOW, s, r, s, r)));
            shot("empty", lang, () -> show(message("garden_dome.empty", ChatFormatting.GRAY, r)));
            shot("status", lang, () -> show(message("garden_dome.status", ChatFormatting.AQUA, 12, 16, r, s, r)));
            shot("assembled", lang, () -> show(message("refinery.assembled", ChatFormatting.GREEN, r)));
            shot("incomplete", lang, () -> show(message("refinery.incomplete", ChatFormatting.YELLOW, 3, 12, message("refinery.incomplete.blocked", ChatFormatting.YELLOW, 2), s, r)));
            shot("next_page", lang, () -> show(message("plort_board.next_page", ChatFormatting.AQUA, s, r)));
            shot("water", lang, () -> show(message("vacpack.water_empty", ChatFormatting.WHITE, r)));
            shot("zoning", lang, () -> show(message("zoning.bound", ChatFormatting.WHITE, Component.literal("Ranch Zone"), 2, 16, r, s, r)));
        }
        Component all = message("vacpack.equipped", ChatFormatting.WHITE, w, KeyHint.vacPage(), w, l, r, s, r);
        // changed while the same message is on the screen
        SHOTS.add(new Shot("keys_changed", "zh_tw", () -> { show(all); }, () -> set(mc, "key.keyboard.r", "key.mouse.4", "key.keyboard.left.control")));
        SHOTS.add(new Shot("keys_unbound", "zh_tw", () -> { set(mc, "key.keyboard.unknown", "key.mouse.middle", "key.keyboard.keypad.enter"); show(all); }, () -> {}));
        SHOTS.add(new Shot("keys_back", "zh_tw", () -> { reset(mc); show(all.copy()); }, () -> {}));
        for (int scale : new int[]{2, 3}) {
            SHOTS.add(new Shot("scale_" + scale + "_equipped", "zh_tw", () -> { mc.options.guiScale().set(scale); show(all.copy()); }, () -> {}));
            SHOTS.add(new Shot("scale_" + scale + "_full", "zh_tw", () -> show(message("garden_dome.full", ChatFormatting.YELLOW, s, r, s, r)), () -> {}));
        }
        SHOTS.add(new Shot("chat", "zh_tw", () -> { mc.options.guiScale().set(4); show(Component.literal(" ")); mc.gui.hud.getChat().addClientSystemMessage(all); }, () -> {}));
    }

    private static void old(String name, String text) {
        SHOTS.add(new Shot("before_" + name, "zh_tw", () -> show(Component.literal(text)), () -> {}));
    }

    private static void shot(String name, String lang, Runnable work) {
        SHOTS.add(new Shot(lang + "_" + name, lang, work, () -> {}));
    }

    private static void set(Minecraft mc, String use, String attack, String sneak) {
        mc.options.keyUse.setKey(InputConstants.getKey(use));
        mc.options.keyAttack.setKey(InputConstants.getKey(attack));
        mc.options.keyShift.setKey(InputConstants.getKey(sneak));
        KeyMapping.resetMapping();
    }

    private static void reset(Minecraft mc) {
        for (KeyMapping k : new KeyMapping[]{mc.options.keyUse, mc.options.keyAttack, mc.options.keyShift}) k.setKey(k.getDefaultKey());
        KeyMapping.resetMapping();
    }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        try {
            step(mc, server, t);
        } catch (Throwable e) {
            McSlimeMod.LOGGER.error("[KeyIcons] FAILED at tick {}", t, e);
            if (t % STEP == 0 || t < START) mc.stop();
        }
    }

    private static void step(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            original = Language.getInstance();
            plan(mc, server);
            mc.getWindow().setWindowed(1920, 1080);
            onServer(server, () -> build(server));
        }
        if (t == 40) {
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.guiScale().set(4);
            mc.getTutorial().setStep(TutorialSteps.NONE);   // its card covers the message
        }
        if (t < START) return;
        int i = (t - START) / STEP, local = (t - START) % STEP;
        if (i >= SHOTS.size()) {
            if (local == 0) {
                reset(mc);
                Language.inject(original);
                mc.options.guiScale().set(0);
            }
            if (local == 10) mc.stop();
            return;
        }
        Shot shot = SHOTS.get(i);
        if (local == 0) {
            if (i == 0 || !SHOTS.get(i - 1).language.equals(shot.language)) {
                Language.inject(ClientLanguage.loadFrom(mc.getResourceManager(), List.of("en_us", shot.language), false));
            }
            if (shot.name.endsWith("_equipped")) onServer(server, () -> equip(server, false));
        }
        if (local == 3) shot.before.run();
        if (local == 14) shot.after.run();
        if (local == GRAB) {
            McSlimeMod.LOGGER.info("[KeyIcons] {} at {}x{}: {}", shot.name, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), MessagePopup.state());
            Screenshot.grab(mc.gameDirectory, String.format("key_icons_%02d_%s.png", i + 1, shot.name), mc.gameRenderer.mainRenderTarget(), 1, msg -> {});
        }
    }

    private static void onServer(IntegratedServer server, Runnable work) {
        server.execute(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[KeyIcons] FAILED on the server", e);
            }
        });
    }

    private static void equip(IntegratedServer server, boolean on) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.getInventory().clearContent();
        if (on) p.getInventory().setItem(20, new ItemStack(McSlimeItems.VACPACK.get()));
        if (p.getData(McSlimeAttachments.VACPACK_DATA).isEquipped() != on) VacpackItem.toggleEquip(p);
    }

    /** What an empty hand on the block does. */
    private static void use(IntegratedServer server, String block) {
        onServer(server, () -> {
            equip(server, false);   // its message is replaced by the block's
            ServerLevel level = server.overworld();
            BlockPos at = FLOOR.offset(3, 1, -3);
            level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mcslime", block)).defaultBlockState());
            var state = level.getBlockState(at);
            McSlimeMod.LOGGER.info("[KeyIcons] {} -> {}", block, state);
            state.useWithoutItem(level, server.getPlayerList().getPlayers().getFirst(), new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        });
    }

    private static void build(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (String c : new String[]{"time set 6000", "weather clear"}) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
        for (BlockPos pos : BlockPos.betweenClosed(FLOOR.offset(-4, 0, -4), FLOOR.offset(4, 0, 5))) level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.connection.teleport(FLOOR.getX() + 0.5, FLOOR.getY() + 1, FLOOR.getZ() + 0.5, 0.0F, 4.0F);
    }
}
