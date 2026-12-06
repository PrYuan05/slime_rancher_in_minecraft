package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.client.render.CorralZoneClientCache;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Corral management (opened with the Ranch Zoning Tool inside / next to a corral):
 * upgrade or lower the walls (2 / 3.5 / 5 blocks, winged slimes hop over 2-block walls),
 * toggle the Air Net and Solar Shield, or remove the whole corral (asks to confirm; half the upgrade
 * cost is refunded to the Emerald Pouch).
 */
public class CorralManagerScreen extends Screen {
    private final String zoneId;
    private boolean confirmRemove = false;
    private Button wallUp, wallDown, airNet, solar, remove;

    public CorralManagerScreen(String zoneId) {
        super(Component.translatable("gui.mcslime.corral.title"));
        this.zoneId = zoneId;
    }

    private CorralZone zone() {
        for (CorralZone z : CorralZoneClientCache.getZones()) {
            if (z.id().equals(zoneId)) return z;
        }
        return null;
    }

    private void send(int action) {
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.CorralActionPayload(zoneId, action));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        wallUp = addRenderableWidget(CreamButton.cream(Component.empty(), b -> send(0)).bounds(cx - 120, cy - 22, 116, 20).build());
        wallDown = addRenderableWidget(CreamButton.cream(Component.translatable("gui.mcslime.corral.wall_down"), b -> send(1))
                .bounds(cx + 4, cy - 22, 116, 20).build());
        airNet = addRenderableWidget(CreamButton.cream(Component.empty(), b -> send(2)).bounds(cx - 120, cy + 4, 116, 20).build());
        solar = addRenderableWidget(CreamButton.cream(Component.empty(), b -> send(3)).bounds(cx + 4, cy + 4, 116, 20).build());
        remove = addRenderableWidget(CreamButton.cream(Component.empty(), b -> {
            if (!confirmRemove) {
                confirmRemove = true;
            } else {
                send(4);
                this.onClose();
            }
        }).bounds(cx - 120, cy + 36, 240, 20).build());
        addRenderableWidget(CreamButton.cream(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(cx - 40, cy + 62, 80, 20).build());
    }

    @Override
    public void tick() {
        CorralZone z = zone();
        if (z == null) {
            this.onClose();
            return;
        }
        int lv = z.effectiveWallLevel();
        boolean max = lv >= CorralZoneSavedData.MAX_WALL_LEVEL;
        wallUp.setMessage(max ? Component.translatable("gui.mcslime.corral.wall_max")
                : Component.translatable("gui.mcslime.corral.wall_up", lv + 1, CorralZoneSavedData.wallUpgradeCost(lv + 1)));
        wallUp.active = !max;
        wallDown.active = lv > 1;
        airNet.setMessage(z.airNet() ? Component.translatable("gui.mcslime.corral.air_net_off")
                : Component.translatable("gui.mcslime.corral.air_net_on", CorralZoneSavedData.AIR_NET_COST));
        solar.setMessage(z.solarShield() ? Component.translatable("gui.mcslime.corral.solar_off")
                : Component.translatable("gui.mcslime.corral.solar_on", CorralZoneSavedData.SOLAR_SHIELD_COST));
        remove.setMessage(confirmRemove ? Component.translatable("gui.mcslime.corral.remove_confirm", z.upgradeValue() / 2)
                : Component.translatable("gui.mcslime.corral.remove"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int cx = this.width / 2;
        int cy = this.height / 2;
        gui.fill(cx - 130, cy - 82, cx + 130, cy + 90, 0xFFD6C391);
        gui.fill(cx - 128, cy - 80, cx + 128, cy + 88, 0xFFF6EBCB);
        CorralZone z = zone();
        gui.text(this.font, this.title, cx - 120, cy - 72, 0xFF8A5A1E, false);
        if (z != null) {
            Component shape = z.circle()
                    ? Component.translatable("gui.mcslime.corral.shape_circle", String.format("%.1f", z.radius()))
                    : Component.translatable("gui.mcslime.corral.shape_polygon", z.vertices().size(),
                            String.format("%.0f", CorralZoneSavedData.polygonArea(z.vertices())));
            gui.text(this.font, shape, cx - 120, cy - 58, 0xFF4A3A28, false);
            gui.text(this.font, Component.translatable("gui.mcslime.corral.wall_now", z.effectiveWallLevel(),
                    String.format("%.1f", z.wallHeight())), cx - 120, cy - 46, 0xFF9A6A10, false);
            long balance = Minecraft.getInstance().player != null
                    ? Minecraft.getInstance().player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance() : 0;
            gui.text(this.font, Component.translatable("gui.mcslime.corral.balance", balance), cx - 120, cy - 34, 0xFF3E8A4E, false);
            gui.text(this.font, Component.translatable("gui.mcslime.corral.hint"), cx - 120, cy + 26, 0xFF8A7B58, false);
        }
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
