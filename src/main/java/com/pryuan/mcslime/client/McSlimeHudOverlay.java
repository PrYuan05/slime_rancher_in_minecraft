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

        // 2. Vacpack slots, SR2 style: cream cards with a navy icon window that fills with the stored thing's
        //    colour in proportion to amount / 64, the enlarged icon on top, "x N" below, slot number tab.
        //    The cards always sit above the vanilla hotbar, hearts, hunger and armour (the 9-slot hotbar stays usable).
        if (!holdingVac) return;
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        boolean equipped = vac.isEquipped();
        int slotCount = vac.hasWaterTank() ? VacpackInventoryModel.TOTAL_SLOTS : VacpackInventoryModel.VAC_SLOT_COUNT;
        final int CW = 32, CH = 44, GAP = 5;
        int total = slotCount * CW + (slotCount - 1) * GAP;
        int x0 = (gui.guiWidth() - total) / 2;
        int y0 = gui.guiHeight() - 60 - CH;
        for (int i = 0; i < slotCount; i++) {
            boolean selected = vac.getSelectedSlot() == i;
            int x = x0 + i * (CW + GAP);
            int y = y0 - (selected ? 5 : 0);
            boolean water = i == VacpackInventoryModel.WATER_SLOT_INDEX;
            VacpackInventoryModel.VacSlot slot = water ? null : vac.getSlot(i);
            int amount = water ? vac.getWaterAmount() : slot.count;
            boolean empty = water ? amount <= 0 : slot.isEmpty();
            int col = water ? 0x4FB6F0 : (empty ? 0x8C93A8 : colorFor(slot.entryId));

            // card + number tab
            int edge = selected ? (0xFF000000 | col) : 0xFFD6C391;
            roundRect(gui, x - 1, y - 1, CW + 2, CH + 2, edge);
            roundRect(gui, x, y, CW, CH, 0xFFF6EBCB);
            roundRect(gui, x + CW / 2 - 6, y + CH - 1, 12, 9, 0xFFF6EBCB);
            String num = String.valueOf(i + 1);
            gui.text(mc.font, Component.literal(num), x + CW / 2 - mc.font.width(num) / 2, y + CH, 0xFF8A7B58, false);

            // icon window: navy, filled from the bottom with the item's colour by amount / 64
            int wx = x + 3, wy = y + 3, ws = CW - 6;
            gui.fill(wx, wy, wx + ws, wy + ws, 0xFF2D3657);
            if (!empty) {
                int fillH = Math.max(1, Math.min(ws, Math.round(ws * Math.min(1.0F, amount / 64.0F))));
                gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws, 0xD0000000 | col);
                gui.fill(wx, wy + ws - fillH, wx + ws, wy + ws - fillH + 1, 0xFF000000 | brighten(col));
            }
            if (empty) {
                drawX(gui, wx + 6, wy + 6, ws - 12, 0xFF8C93A8);
            } else {
                ItemStack icon = water ? new ItemStack(Items.WATER_BUCKET) : iconFor(slot.entryId);
                if (!drawBigIcon(gui, icon, wx + 1, wy + 1, ws - 2)) {
                    gui.fakeItem(icon, wx + (ws - 16) / 2, wy + (ws - 16) / 2);
                }
                if (!water && slot.entryId.endsWith(":radiant")) {
                    gui.text(mc.font, Component.literal("\u2605"), wx + ws - 7, wy + 1, 0xFFFFE066, true);
                }
            }
            // "x N" in the item's colour
            String cnt = empty ? "" : "x " + amount;
            gui.text(mc.font, Component.literal(cnt), x + CW / 2 - mc.font.width(cnt) / 2, y + CH - 12,
                    0xFF000000 | darken(col), false);

            // name pill above the selected card
            if (selected && !empty) {
                Component name = water ? Component.translatable("block.minecraft.water") : nameFor(slot.entryId);
                String txt = name.getString().toUpperCase(java.util.Locale.ROOT);
                int tw = mc.font.width(txt) + 10;
                int px = x + CW / 2 - tw / 2;
                roundRect(gui, px, y - 15, tw, 12, 0xF0F6EBCB);
                gui.text(mc.font, Component.literal(txt), px + 5, y - 13, 0xFF000000 | darken(col), false);
            }
        }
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
    private static boolean drawBigIcon(GuiGraphicsExtractor gui, ItemStack icon, int x, int y, int size) {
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
