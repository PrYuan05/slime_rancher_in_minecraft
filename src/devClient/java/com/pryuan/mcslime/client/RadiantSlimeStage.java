package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** 光輝版和普通版並排（MCSLIME_CAPTURE_STAGE=radiant_slimes）：左邊普通、右邊光輝，白天三個角度，晚上一個。有 + 的是 Largo。 */
final class RadiantSlimeStage {
    private RadiantSlimeStage() {}

    private static final List<String> SUBJECTS = List.of("cotton", "tabby", "pink", "pink+cotton", "cotton+rock", "cotton+tabby", "tabby+rock");
    /** 名稱、鏡頭繞到幾度（0 是正面）、高度（體型的倍數）、時間。 */
    private record View(String name, double deg, double up, int time) {}
    private static final List<View> VIEWS = List.of(new View("front", 0, 0.75, 6000), new View("q34", 38, 1.5, 6000), new View("back", 180, 0.95, 6000), new View("night", 0, 0.75, 18000));
    private static final int STEP = 40;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.getWindow().setWindowed(1708, 960);
            server.execute(() -> {
                for (String c : List.of("gamemode spectator @a", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
            });
        }
        int at = t - 60, shot = at / STEP, local = at % STEP;
        if (at < 0) return;
        if (shot >= SUBJECTS.size() * VIEWS.size()) {
            RadiantFxStage.tick(mc, server, at - SUBJECTS.size() * VIEWS.size() * STEP);   // 接著錄特效的短片，錄完關遊戲
            return;
        }
        String id = SUBJECTS.get(shot / VIEWS.size());
        View v = VIEWS.get(shot % VIEWS.size());
        if (local == 0) server.execute(() -> {
            double size = id.contains("+") ? 1.75 : 1, y = server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
            if (v == VIEWS.getFirst()) spawn(server.overworld(), id, y, size);
            run(server, "time set " + v.time);
            double a = Math.toRadians(v.deg), dist = 2.5 * size, up = v.up * size, aim = 0.42 * size;
            run(server, String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", dist * Math.sin(a), y + up - 1.62, dist * Math.cos(a), 180 - v.deg, Math.toDegrees(Math.atan2(up - aim, dist))));
        });
        if (local == STEP - 2) Screenshot.grab(mc.gameDirectory, "radiant_" + id.replace('+', '-') + "_" + v.name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                msg -> McSlimeMod.LOGGER.info("[RadiantSlimes] {}", msg.getString()));
    }

    private static void spawn(ServerLevel level, String id, double y, double size) {
        for (BaseSlimeEntity e : level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(-40, y - 5, -40, 40, y + 20, 40))) e.discard();
        String[] p = id.split("\\+");
        for (int i = 0; i < 2; i++) {
            BaseSlimeEntity s;
            if (p.length > 1) {
                var largo = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
                largo.setSpecies(SlimeSpecies.byId(p[0]));
                largo.setSecondarySpecies(SlimeSpecies.byId(p[1]));
                s = largo;
            } else s = McSlimeEntities.getSlimeType(SlimeSpecies.byId(p[0])).create(level, EntitySpawnReason.COMMAND);
            s.setRadiant(i == 1);
            s.setPos((i * 2 - 1) * 0.72 * size, y, 0);
            s.setNoAi(true);
            s.setPersistenceRequired();
            s.setYRot(0);
            s.setYBodyRot(0);
            s.setYHeadRot(0);
            level.addFreshEntity(s);
        }
    }

    private static void run(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }
}
