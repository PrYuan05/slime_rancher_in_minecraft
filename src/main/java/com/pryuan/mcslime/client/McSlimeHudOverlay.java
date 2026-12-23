package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;

/**
 * Renders the sleek Vacpack 4+1 Slot HUD (when holding Vacpack) and Emerald Coin Pouch badge.
 */
public final class McSlimeHudOverlay {
    private static volatile String activeWeatherId = "clear";
    private static volatile int weatherRemainingTicks = 0;

    /** The weather id last synced from the server ("clear" when none). */
    public static String weatherId() {
        return activeWeatherId;
    }

    /** Intensity 0-3 of the synced weather (SR2's blue / yellow / orange arrows). */
    public static int weatherIntensity() {
        return weatherIntensity;
    }

    private static volatile int weatherIntensity = 0;

    public static void setWeatherHud(String weatherId, int intensity, int remainingTicks) {
        weatherIntensity = Math.clamp(intensity, 0, 3);
        activeWeatherId = (weatherId == null || weatherId.isBlank()) ? "clear" : weatherId;
        weatherRemainingTicks = Math.max(0, remainingTicks);
    }

    public static void render(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.gui.hud.isHidden()) return;   // F1 hides our HUD too

        renderWeatherBadge(gui, mc);
        WeatherAlertClient.render(gui, mc);

        // 1. Emerald pouch + day chip live in TargetInfoHud (top-right floating cards).
        boolean holdingVac = player.getMainHandItem().is(McSlimeItems.VACPACK.get())
                || player.getOffhandItem().is(McSlimeItems.VACPACK.get());

        // 2. Hotbar, SR2 style. Normal: the vanilla hotbar is drawn as 9 compact cream cards (works like vanilla;
        //    slots 6-9 = the Vacpack's storage, teal frame). Vacpack equipped (V): the big video-style cards, one
        //    page of 4 (slots 6-9, or Alt + wheel the four other slots), wheel picks a card, left click shoots it.
        if (player.isSpectator()) return;
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        boolean equipped = vac.isEquipped() && holdingVac;
        int cap = vac.getSlotCapacity();
        if (!equipped) {
            int x0 = gui.guiWidth() / 2 - 90, y0 = gui.guiHeight() - 21;
            int sel = player.getInventory().getSelectedSlot();
            for (int i = 0; i < 9; i++) {
                ItemStack st = player.getInventory().getItem(i);
                card(gui, mc, x0 + i * 20, y0 - (i == sel ? 2 : 0), false, i == sel,
                        com.pryuan.mcslime.vacpack.VacHotbar.isVacSlot(i), st, false, String.valueOf(i + 1), cap, vac);
            }
            ItemStack off = player.getOffhandItem();
            if (!off.isEmpty()) card(gui, mc, x0 - 29, y0, false, false, false, off, false, "", cap, vac);
            return;
        }
        int activeSlots = vac.getActiveSlotCount();
        int cards = vac.hasWaterTank() ? (activeSlots + 1) : activeSlots;
        final int CW = 32, CH = 44, GAP = 5;
        int total = cards * CW + (cards - 1) * GAP;
        int x0 = (gui.guiWidth() - total) / 2;
        int y0 = gui.guiHeight() - CH - 12;      // in the hotbar's place; the stat bars move up above the cards
        for (int i = 0; i < cards; i++) {
            boolean water = i == activeSlots;
            int hb = water ? -1 : com.pryuan.mcslime.vacpack.VacHotbar.hotbarIndex(player, vac, i);
            ItemStack st = water ? ItemStack.EMPTY : player.getInventory().getItem(hb);
            boolean selected = vac.getSelectedSlot() == i;
            card(gui, mc, x0 + i * (CW + GAP), y0 - (selected ? 5 : 0), true, selected,
                    !water && com.pryuan.mcslime.vacpack.VacHotbar.isVacSlot(hb, vac), st, water, water ? "~" : String.valueOf(hb + 1), cap, vac);
        }
        // page tabs: small numbered tabs stacked on the left of the cards (Alt + wheel flips)
        for (int p = 0; p < VacpackInventoryModel.PAGES; p++) {
            boolean on = p == vac.getPage();
            int tx = x0 - 16 + (on ? -2 : 0), ty = y0 + 4 + p * 14;
            SrDraw.roundBox(gui, tx, ty + 1, tx + 12, ty + 13, 3, on ? 0xFF1E8C9C : 0xFFB8A57A);
            SrDraw.roundBox(gui, tx, ty, tx + 12, ty + 12, 3, on ? 0xFF2BB5C9 : 0xFFF6EBCB);
            String n = PAGE_LABELS[Math.min(p, PAGE_LABELS.length - 1)];
            gui.text(mc.font, n, tx + 6 - mc.font.width(n) / 2, ty + 2, on ? 0xFFFFFFFF : 0xFF8A7B58, false);
        }
    }

    /**
     * One SR2 slot card. big = the video-style Vacpack card (32x44: navy window filled with the item's colour by
     * amount / capacity, enlarged icon, "x N", number tab, name pill when selected); small = 20x20 hotbar card.
     */
    private static void card(GuiGraphicsExtractor gui, Minecraft mc, int x, int y, boolean big, boolean selected, boolean vacSlot,
                             ItemStack st, boolean water, String num, int cap, VacpackInventoryModel vac) {
        int CW = big ? 32 : 20, CH = big ? 44 : 20;
        String entry = water ? null : com.pryuan.mcslime.vacpack.VacHotbar.entryOf(st);
        int amount = water ? vac.getWaterAmount() : st.getCount();
        boolean empty = amount <= 0;
        int col = water ? 0x4FB6F0 : (empty ? 0x8C93A8
                : com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(st) ? 0x2B93F2 : colorFor(entry));   // SR2: one blue for all unstable things

        int edge = selected ? (empty ? 0xFF8A7B58 : 0xFF000000 | col) : 0xFFD6C391;
        if (vacSlot) roundRect(gui, x - 2, y - 2, CW + 4, CH + 4, 0xFF2BB5C9);
        roundRect(gui, x - 1, y - 1, CW + 2, CH + 2, edge);
        roundRect(gui, x, y, CW, CH, 0xFFF6EBCB);
        if (big) {
            roundRect(gui, x + CW / 2 - 6, y + CH - 1, 12, 9, 0xFFF6EBCB);
            gui.text(mc.font, Component.literal(num), x + CW / 2 - mc.font.width(num) / 2, y + CH, 0xFF8A7B58, false);
        }
        int pad = big ? 3 : 2;
        int wx = x + pad, wy = y + pad, ws = CW - pad * 2;
        gui.fill(wx, wy, wx + ws, wy + ws, 0xFF2D3657);
        int full = water ? Math.max(1, vac.getWaterCapacity()) : (vacSlot && st.getItem().getDefaultMaxStackSize() > 1 ? Math.max(1, cap) : Math.max(1, Math.min(cap, st.getMaxStackSize())));
        if (!empty) {
            int fillH = Math.max(1, Math.min(ws, Math.round(ws * Math.min(1.0F, amount / (float) full))));
            gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws, 0xD0000000 | col);
            gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws - fillH + 1, 0xFF000000 | brighten(col));
            ItemStack icon = water ? new ItemStack(Items.WATER_BUCKET) : st;
            if (!big || !drawBigIcon(gui, icon, wx, wy, ws)) {
                gui.fakeItem(icon, wx + (ws - 16) / 2, wy + (ws - 16) / 2);
            }
            if (entry != null && entry.endsWith(":radiant")) {
                gui.text(mc.font, Component.literal("\u2605"), wx + ws - 7, wy + 1, 0xFFFFE066, true);
            }
        } else if (big) {
            drawX(gui, wx + 6, wy + 6, ws - 12, 0xFF8C93A8);
        }
        if (big) {
            String cnt = empty ? "" : "x " + amount;
            gui.text(mc.font, Component.literal(cnt), x + CW / 2 - mc.font.width(cnt) / 2, y + CH - 12, 0xFF000000 | darken(col), false);
            if (selected && !empty) {
                Component name = water ? Component.translatable("block.minecraft.water")
                        : (com.pryuan.mcslime.vacpack.VacHotbar.isLocked(st)
                                ? (com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(st)
                                        ? Component.translatable("item.mcslime.unstable_name", nameFor(entry)) : nameFor(entry))
                                : st.getHoverName());
                String txt = name.getString().toUpperCase(java.util.Locale.ROOT);
                int tw = mc.font.width(txt) + 10;
                int px = x + CW / 2 - tw / 2;
                roundRect(gui, px, y - 15, tw, 12, 0xF0F6EBCB);
                gui.text(mc.font, Component.literal(txt), px + 5, y - 13, 0xFF000000 | darken(col), false);
            }
        } else if (amount > 1) {
            String cnt = String.valueOf(amount);
            gui.text(mc.font, Component.literal(cnt), x + CW - mc.font.width(cnt), y + CH - 8, 0xFFFFFFFF, true);
        }
    }

    private static void frame(GuiGraphicsExtractor gui, int x, int y, int w, int h, int argb) {
        gui.fill(x, y, x + w, y + 1, argb);
        gui.fill(x, y + h - 1, x + w, y + h, argb);
        gui.fill(x, y, x + 1, y + h, argb);
        gui.fill(x + w - 1, y, x + w, y + h, argb);
    }

    private static void roundRect(GuiGraphicsExtractor gui, int x, int y, int w, int h, int argb) {
        gui.fill(x + 1, y, x + w - 1, y + h, argb);
        gui.fill(x, y + 1, x + w, y + h - 1, argb);
    }

    private static void drawX(GuiGraphicsExtractor gui, int x, int y, int s, int argb) {
        for (int i = 0; i < s; i++) {
            gui.fill(x + i, y + i, x + i + 2, y + i + 2, argb);
            gui.fill(x + s - 1 - i, y + i, x + s + 1 - i, y + i + 2, argb);
        }
    }

    private static final String[] PAGE_LABELS = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};

    private static final java.util.Map<Identifier, Boolean> FLAT_TEX = new java.util.HashMap<>();

    /** Flat items (plorts, spawn-egg faces, fruits, veggie BlockItems): blit the 16 px texture enlarged. */
    public static boolean drawBigIcon(GuiGraphicsExtractor gui, ItemStack icon, int x, int y, int size) {
        if (icon.isEmpty()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(icon.getItem());
        if (com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(icon)) {   // its look, not its kind; no picture yet = its model is drawn
            key = icon.getOrDefault(net.minecraft.core.component.DataComponents.ITEM_MODEL, key);
        }
        Identifier tex = Identifier.fromNamespaceAndPath(key.getNamespace(), "textures/item/" + key.getPath() + ".png");
        boolean exists = FLAT_TEX.computeIfAbsent(tex,
                t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
        if (!exists) return false;
        gui.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, size, size, 16, 16, 16, 16);
        return true;
    }

    /** Colour of what is stored: slime / plort species colour, chicken orange, a block's map colour. */
    private static int colorFor(String entryId) {
        try {
            if (entryId.startsWith("slime:")) {
                return com.pryuan.mcslime.slime.SlimeSpecies.byId(entryId.split(":")[1]).getOuterColor() & 0xFFFFFF;
            }
            if (entryId.startsWith("chicken:")) return 0xE89A3A;
            if (entryId.startsWith("item:")) {
                Identifier id = Identifier.tryParse(entryId.substring("item:".length()));
                if (id != null && id.getPath().endsWith("_plort")) {
                    var sp = com.pryuan.mcslime.slime.SlimeSpecies.byId(id.getPath().substring(0, id.getPath().length() - 6));
                    if (sp != null) return sp.getOuterColor() & 0xFFFFFF;
                }
                Item item = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
                if (item instanceof net.minecraft.world.item.BlockItem bi) {
                    int c = bi.getBlock().defaultMapColor().col;
                    if (c != 0) return c;
                }
            }
        } catch (RuntimeException ignored) {
        }
        return 0x5EC8E0;
    }

    private static int brighten(int c) {
        int r = Math.min(255, (c >> 16 & 255) + 60), g = Math.min(255, (c >> 8 & 255) + 60), b = Math.min(255, (c & 255) + 60);
        return r << 16 | g << 8 | b;
    }

    private static int darken(int c) {
        int r = (c >> 16 & 255) * 7 / 10, g = (c >> 8 & 255) * 7 / 10, b = (c & 255) * 7 / 10;
        return r << 16 | g << 8 | b;
    }

    private static Component nameFor(String entryId) {
        if (entryId.startsWith("slime:")) {
            String sp = entryId.split(":")[1];
            Component name = Component.translatable("entity.mcslime." + sp + "_slime");
            return entryId.endsWith(":radiant") ? Component.translatable("species.mcslime.radiant_prefix").append(" ").append(name) : name;
        }
        if (entryId.startsWith("chicken:")) {
            return Component.translatable("entity.mcslime." + entryId.substring("chicken:".length()));
        }
        ItemStack st = iconFor(entryId);
        return st.isEmpty() ? Component.literal(entryId) : st.getHoverName();
    }

    /** Vacpack entry id -> icon: "slime:<species>[:radiant]", "chicken:<variant>", "item:<item id>". */
    private static ItemStack iconFor(String entryId) {
        Identifier id = null;
        if (entryId.startsWith("slime:")) {
            String species = entryId.split(":")[1];
            id = McSlimeMod.id(species + "_slime_spawn_egg");
        } else if (entryId.startsWith("chicken:")) {
            id = McSlimeMod.id(entryId.substring("chicken:".length()) + "_spawn_egg");
        } else if (entryId.startsWith("item:")) {
            id = Identifier.tryParse(entryId.substring("item:".length()));
        }
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static String formatShortId(String entryId) {
        int lastColon = entryId.lastIndexOf(':');
        String raw = lastColon >= 0 ? entryId.substring(lastColon + 1) : entryId;
        if (raw.length() > 6) return raw.substring(0, 6);
        return raw;
    }

    /** SR2 strength arrows (blue / yellow / orange), stacked upward from (ax, bottomY). */
    /** One SR2 strength arrow (5 x 5) with its top-left at (ax, ay), coloured by the level (blue / yellow / orange). */
    static void strengthArrow(GuiGraphicsExtractor gui, int ax, int ay, int lvl) {
        int arrowCol = lvl >= 3 ? 0xFFFF8A2A : lvl == 2 ? 0xFFFFD23C : 0xFF4FA8FF;
        for (int row = 0; row < 3; row++) {
            gui.fill(ax + 2 - row, ay + row, ax + 3 + row, ay + row + 1, arrowCol);
        }
        gui.fill(ax + 1, ay + 3, ax + 4, ay + 5, arrowCol);
    }

    private static void renderWeatherBadge(GuiGraphicsExtractor gui, Minecraft mc) {
        String id = activeWeatherId;
        if (id == null || id.isEmpty() || "clear".equals(id)) return;
        int accent = switch (id) {
            case "pollen" -> 0xFFF4B430;
            case "storm" -> 0xFF9B72FF;
            case "aurora" -> 0xFF4CE6D6;
            case "slimefall" -> 0xFFFF7AA8;
            case "rain" -> 0xFF5C9DFF;
            case "wind" -> 0xFFB8E6D0;
            case "snow" -> 0xFFE8F4FF;
            default -> 0xFFD6C391;
        };
        // SR2 weather icon: a 32 px pixel diamond (white rim, its own fill), drawn 1:1 with no box behind it
        int bx = 6, by = 6, size = 32;
        Identifier tex = McSlimeMod.id("textures/gui/weather/" + id + ".png");
        if (mc.getResourceManager().getResource(tex).isPresent()) {
            gui.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, bx, by, 0.0F, 0.0F, size, size, 32, 32, 32, 32);
        } else {
            SrDraw.roundBox(gui, bx + 4, by + 4, bx + size - 4, by + size - 4, 5, accent);
            String glyph = id.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
            gui.text(mc.font, glyph, bx + (size - mc.font.width(glyph)) / 2, by + 12, 0xFF1B2233, false);
        }
        // SR2 strength arrows: one per level, blue / yellow / orange
        int lvl = weatherIntensity;
        if (lvl > 0) {
            int arrowCol = lvl >= 3 ? 0xFFFF8A2A : lvl == 2 ? 0xFFFFD23C : 0xFF4FA8FF;
            int ax = bx + size + 1;
            for (int i = 0; i < lvl; i++) {
                int ay = by + 21 - i * 7;
                for (int row = 0; row < 3; row++) {
                    gui.fill(ax + 2 - row, ay + row, ax + 3 + row, ay + row + 1, arrowCol);
                }
                gui.fill(ax + 1, ay + 3, ax + 4, ay + 5, arrowCol);
            }
        }
        // Only show countdown when weather is almost ending (<= 15 seconds = 300 ticks)
        int rem = weatherRemainingTicks;
        if (rem > 0 && rem <= 300) {
            int secs = Math.max(1, (rem + 19) / 20);
            String cd = secs + "s";
            int tw = mc.font.width(cd);
            int px = bx + (size - tw) / 2;
            int py = by + size + 3;
            SrDraw.roundBox(gui, px - 3, py - 1, px + tw + 3, py + 9, 3, 0xCC1B2233);
            int txtCol = rem <= 100 ? 0xFFFF6E6E : 0xFFFFD86B;
            gui.text(mc.font, cd, px, py, txtCol, false);
        }
    }

    private McSlimeHudOverlay() {}
}
