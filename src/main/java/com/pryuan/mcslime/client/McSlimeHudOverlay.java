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
    public static void render(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.gui.hud.isHidden()) return;   // F1 hides our HUD too

        // 1. Emerald Coin Pouch balance pill (top-right corner)
        long balance = player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
        boolean holdingVac = player.getMainHandItem().is(McSlimeItems.VACPACK.get())
                || player.getOffhandItem().is(McSlimeItems.VACPACK.get());

        if (balance > 0 || holdingVac) {
            int w = gui.guiWidth();
            String balText = "◆ " + balance + " E";
            gui.fill(w - 87, 7, w - 7, 25, 0xFFD6C391);
            gui.fill(w - 86, 8, w - 8, 24, 0xFFF6EBCB);
            gui.text(mc.font, Component.literal(balText), w - 80, 12, 0xFF3E8A4E, false);
        }

        // 2. Vacpack = hotbar slots 6-9 (design A). Not equipped: teal frames mark slots 6-9 on the vanilla hotbar.
        //    Equipped: the vanilla hotbar is replaced by 4 SR2 cards showing one page of the hotbar
        //    (1-4 / 5-8 / 9,1,2,3 -- Alt + wheel), wheel picks a card, left click shoots it; + water card.
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        boolean equipped = vac.isEquipped() && holdingVac;
        if (!equipped) {
            if (!player.isSpectator()) {
                int left = gui.guiWidth() / 2 - 91, top = gui.guiHeight() - 22;
                for (int i = com.pryuan.mcslime.vacpack.VacHotbar.FIRST; i <= com.pryuan.mcslime.vacpack.VacHotbar.LAST; i++) {
                    frame(gui, left + 1 + i * 20, top + 1, 20, 20, 0xFF2BB5C9);
                }
            }
            return;
        }
        int cards = vac.hasWaterTank() ? 5 : 4;
        // compact cards in the hotbar's own strip, so hearts / hunger above stay visible
        final int CW = 26, CH = 26, GAP = 4;
        int total = cards * CW + (cards - 1) * GAP;
        int x0 = (gui.guiWidth() - total) / 2;
        int y0 = gui.guiHeight() - CH - 2;
        int cap = vac.getSlotCapacity();
        for (int i = 0; i < cards; i++) {
            boolean water = i == 4;
            boolean selected = vac.getSelectedSlot() == i;
            int hb = water ? -1 : com.pryuan.mcslime.vacpack.VacHotbar.hotbarIndex(vac, i);
            ItemStack st = water ? ItemStack.EMPTY : player.getInventory().getItem(hb);
            boolean vacSlot = !water && com.pryuan.mcslime.vacpack.VacHotbar.isVacSlot(hb);
            String entry = water ? null : com.pryuan.mcslime.vacpack.VacHotbar.entryOf(st);
            int amount = water ? vac.getWaterAmount() : st.getCount();
            boolean empty = amount <= 0;
            int col = water ? 0x4FB6F0 : (empty ? 0x8C93A8 : colorFor(entry));
            int x = x0 + i * (CW + GAP);
            int y = y0 - (selected ? 2 : 0);

            // card (+ teal outer frame for the Vacpack slots 6-9) + number tab = hotbar number
            int edge = selected ? (0xFF000000 | col) : 0xFFD6C391;
            if (vacSlot) roundRect(gui, x - 3, y - 3, CW + 6, CH + 6, 0xFF2BB5C9);
            roundRect(gui, x - 1, y - 1, CW + 2, CH + 2, edge);
            roundRect(gui, x, y, CW, CH, 0xFFF6EBCB);
            String num = water ? "~" : String.valueOf(hb + 1);

            // icon window: navy, filled from the bottom with the item's colour by amount / capacity
            int wx = x + 3, wy = y + 3, ws = CW - 6;
            gui.fill(wx, wy, wx + ws, wy + ws, 0xFF2D3657);
            int full = water ? Math.max(1, vac.getWaterCapacity()) : Math.max(1, Math.min(cap, st.getMaxStackSize()));
            if (!empty) {
                int fillH = Math.max(1, Math.min(ws, Math.round(ws * Math.min(1.0F, amount / (float) full))));
                gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws, 0xD0000000 | col);
                gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws - fillH + 1, 0xFF000000 | brighten(col));
            }
            if (empty) {
                drawX(gui, wx + 6, wy + 6, ws - 12, 0xFF8C93A8);
            } else {
                ItemStack icon = water ? new ItemStack(Items.WATER_BUCKET) : st;
                if (!drawBigIcon(gui, icon, wx + 1, wy + 1, ws - 2)) {
                    gui.fakeItem(icon, wx + (ws - 16) / 2, wy + (ws - 16) / 2);
                }
                if (entry != null && entry.endsWith(":radiant")) {
                    gui.text(mc.font, Component.literal("\u2605"), wx + ws - 7, wy + 1, 0xFFFFE066, true);
                }
            }
            // hotbar number (top-left) and count (bottom-right), like vanilla slot numbers / stack counts
            gui.text(mc.font, Component.literal(num), wx + 1, wy, 0xFFE8E4EE, true);
            String cnt = empty ? "" : String.valueOf(amount);
            gui.text(mc.font, Component.literal(cnt), wx + ws - mc.font.width(cnt), wy + ws - 8, 0xFFFFFFFF, true);

            if (selected && !empty) {
                Component name = water ? Component.translatable("block.minecraft.water")
                        : (com.pryuan.mcslime.vacpack.VacHotbar.isLocked(st) ? nameFor(entry) : st.getHoverName());
                String txt = name.getString().toUpperCase(java.util.Locale.ROOT);
                int tw = mc.font.width(txt) + 10;
                int px = x + CW / 2 - tw / 2;
                int py = gui.guiHeight() - 62;   // above hearts / hunger / armour
                roundRect(gui, px, py, tw, 12, 0xF0F6EBCB);
                gui.text(mc.font, Component.literal(txt), px + 5, py + 2, 0xFF000000 | darken(col), false);
            }
        }
        // page dots (1-4 / 5-8 / 9-3)
        for (int p = 0; p < VacpackInventoryModel.PAGES; p++) {
            int dx = gui.guiWidth() / 2 - 12 + p * 12;
            roundRect(gui, dx, gui.guiHeight() - 30, 6, 3, p == vac.getPage() ? 0xFF2BB5C9 : 0xFFD6C391);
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

    private static final java.util.Map<Identifier, Boolean> FLAT_TEX = new java.util.HashMap<>();

    /** Flat items (plorts, spawn-egg faces, food): blit the 16 px texture enlarged. 3D block items return false. */
    public static boolean drawBigIcon(GuiGraphicsExtractor gui, ItemStack icon, int x, int y, int size) {
        if (icon.isEmpty()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(icon.getItem());
        Identifier tex = Identifier.fromNamespaceAndPath(key.getNamespace(), "textures/item/" + key.getPath() + ".png");
        boolean exists = FLAT_TEX.computeIfAbsent(tex,
                t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
        if (!exists || icon.getItem() instanceof net.minecraft.world.item.BlockItem) return false;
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
            return Component.translatable("entity.mcslime." + sp + "_slime");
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

    private McSlimeHudOverlay() {}
}
