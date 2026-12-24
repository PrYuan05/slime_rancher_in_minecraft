package com.pryuan.mcslime.client;

import com.pryuan.mcslime.mechanic.KeyHint;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.KeyModifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pictures of the keys a message names: a mouse with the button to press lit up, or a key cap with the key's name (user
 * 2026-12-24: cream keys, lit in teal). They follow the player's own key settings.
 */
final class KeyIcons {
    enum Kind { LEFT, RIGHT, MIDDLE, WHEEL, CAP }

    record Icon(Kind kind, String label) {}

    static final int HEIGHT = 13;
    private static final int MOUSE_W = 11, WHEEL_W = 18, LONGEST = 100;
    /** SHADE is a cap's front edge and a wheel that is not the one to turn. */
    private static final int EDGE = 0xFF4A3A28, FACE = SrDraw.WHITE, SHADE = 0xFFCDB98A, LIT = SrDraw.TEAL;
    private static final String[] BUTTONS = {
            "..#######..", ".#LLL#RRR#.", "#LLL#W#RRR#", "#LLL#W#RRR#", "#LLL#W#RRR#", "#LLL###RRR#",
            "###########", "#bbbbbbbbb#", "#bbbbbbbbb#", "#bbbbbbbbb#", ".#bbbbbbb#.", "..#######.."};
    private static final String[] WHEEL = {
            "..#######..", ".#bbbbbbb#.", "#bbbWWWbbb#", "#bbbWWWbbb#", "#bbbWWWbbb#", "#bbbWWWbbb#",
            "#bbbWWWbbb#", "#bbbbbbbbb#", "#bbbbbbbbb#", "#bbbbbbbbb#", ".#bbbbbbb#.", "..#######.."};
    /** The usual one of a pair needs no "left". */
    private static final Map<String, String> SHORT = Map.of("key.keyboard.left.shift", "Shift", "key.keyboard.left.control", "Ctrl",
            "key.keyboard.left.alt", "Alt");

    private static final Map<String, KeyMapping> KEYS = new HashMap<>();

    private KeyIcons() {}

    /** The picture for an action's key as it is set now. */
    static Icon of(String action) {
        if (action.equals(KeyHint.WHEEL_KEY)) return new Icon(Kind.WHEEL, "");
        KeyMapping key = KEYS.computeIfAbsent(action, name -> {
            for (KeyMapping k : Minecraft.getInstance().options.keyMappings) if (k.getName().equals(name)) return k;
            return null;
        });
        if (key == null) return new Icon(Kind.CAP, Component.keybind(action).getString());
        return icon(key.getKey().getName(), key.getKeyModifier() != KeyModifier.NONE, key.getTranslatedKeyMessage().getString());
    }

    /** key = its name in the settings file, such as key.mouse.left; one that is not set has a name to show as well. */
    static Icon icon(String key, boolean withModifier, String shown) {
        if (withModifier) return new Icon(Kind.CAP, shown);
        return switch (key) {
            case "key.mouse.left" -> new Icon(Kind.LEFT, "");
            case "key.mouse.right" -> new Icon(Kind.RIGHT, "");
            case "key.mouse.middle" -> new Icon(Kind.MIDDLE, "");
            default -> new Icon(Kind.CAP, SHORT.getOrDefault(key, shown.isBlank() ? "?" : shown));
        };
    }

    static List<Icon> of(List<String> actions) {
        return actions.stream().map(KeyIcons::of).toList();
    }

    static int width(Font font, Icon icon) {
        return switch (icon.kind) {
            case LEFT, RIGHT, MIDDLE -> MOUSE_W;
            case WHEEL -> WHEEL_W;
            case CAP -> Math.max(HEIGHT, font.width(label(font, icon)) + 7);
        };
    }

    private static String label(Font font, Icon icon) {
        return font.width(icon.label) <= LONGEST ? icon.label : font.plainSubstrByWidth(icon.label, LONGEST - 8) + "...";
    }

    static void draw(GuiGraphicsExtractor gui, Font font, Icon icon, int x, int y) {
        if (icon.kind == Kind.CAP) {
            int w = width(font, icon);
            String label = label(font, icon);
            gui.fill(x + 1, y, x + w - 1, y + 1, EDGE);
            gui.fill(x, y + 1, x + 1, y + HEIGHT - 1, EDGE);
            gui.fill(x + 1, y + 1, x + w - 1, y + 10, FACE);
            gui.fill(x + w - 1, y + 1, x + w, y + HEIGHT - 1, EDGE);
            gui.fill(x + 1, y + 10, x + w - 1, y + HEIGHT - 1, SHADE);
            gui.fill(x + 1, y + HEIGHT - 1, x + w - 1, y + HEIGHT, EDGE);
            gui.text(font, label, x + (w - font.width(label) + 1) / 2, y + 2, SrDraw.BROWN, false);
            return;
        }
        String[] rows = icon.kind == Kind.WHEEL || icon.kind == Kind.MIDDLE ? WHEEL : BUTTONS;
        for (int j = 0; j < rows.length; j++) {
            String row = rows[j];
            for (int i = 0, from = 0; i < row.length(); i = from) {
                while (from < row.length() && row.charAt(from) == row.charAt(i)) from++;
                int colour = colour(row.charAt(i), icon.kind);
                if (colour != 0) gui.fill(x + i, y + j, x + from, y + j + 1, colour);
            }
        }
        if (icon.kind == Kind.WHEEL) {
            for (int q = 0; q < 3; q++) {   // up and down
                gui.fill(x + 15 - q, y + 1 + q, x + 16 + q, y + 2 + q, EDGE);
                gui.fill(x + 15 - q, y + 10 - q, x + 16 + q, y + 11 - q, EDGE);
            }
        }
    }

    private static int colour(char c, Kind kind) {
        return switch (c) {
            case '.' -> 0;
            case '#' -> EDGE;
            case 'L' -> kind == Kind.LEFT ? LIT : FACE;
            case 'R' -> kind == Kind.RIGHT ? LIT : FACE;
            case 'W' -> kind == Kind.LEFT || kind == Kind.RIGHT ? SHADE : LIT;
            default -> FACE;
        };
    }
}
