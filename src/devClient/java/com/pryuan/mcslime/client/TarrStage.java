package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=tarr_look: the Tarr of sheet 79 on a lawn high over the ground: its four looks together and taking turns, from all sides, biting, hit by
 * water, by night, farther and farther off, beside other slimes, and hunting one. Pictures and films tarr_*.png.
 */
final class TarrStage {
    private TarrStage() {}

    private static final BlockPos LAWN = new BlockPos(600, 170, 600);
    private static final int DAY = 6000, NIGHT = 18000;

    private static final ShotList SHOTS = new ShotList("tarr_",
            still("go", 59, s -> { build(s); see(s, 0, 1.5, 7.2, 0.7); }), still("wait0", 59, s -> {}), still("wait1", 59, s -> {}), still("wait2", 59, s -> {}),
            still("1_four_looks", 50, s -> { four(s, DAY); see(s, 0, 1.5, 7.2, 0.7); }),
            film("film_1_looks", 50, 30, 1, s -> { four(s, DAY); see(s, 0, 1.5, 7.2, 0.7); }, (s, i) -> {}),
            still("2_front", 50, s -> { one(s, DAY); see(s, 0, 1.0, 3.3, 0.72); }),
            film("film_2_near", 50, 92, 1, s -> { one(s, DAY); see(s, 0, 1.0, 3.3, 0.72); }, (s, i) -> {}),
            still("3_askew", 50, s -> { one(s, DAY); see(s, 2.3, 1.5, 2.5, 0.7); }),
            still("4_side", 50, s -> { one(s, DAY); see(s, 3.3, 1.0, 0, 0.7); }),
            still("5_back", 50, s -> { one(s, DAY); see(s, 0, 1.2, -3.3, 0.7); }),
            still("6_from_above", 50, s -> { one(s, DAY); see(s, 1.2, 3.4, 2.2, 0.7); }),
            still("7_bite_front", 50, s -> { bite(one(s, DAY)); see(s, 0, 1.0, 3.7, 0.8); }),
            still("8_bite_askew", 50, s -> { bite(one(s, DAY)); see(s, 2.6, 1.5, 2.8, 0.8); }),
            still("9_bite_side", 50, s -> { bite(one(s, DAY)); see(s, 3.7, 1.0, 0.5, 0.8); }),
            still("10_bite_near", 50, s -> { bite(one(s, DAY)); see(s, 0.7, 0.9, 2.2, 0.8); }),
            film("film_3_bite", 50, 20, 1, s -> { one(s, DAY); see(s, 1.6, 1.3, 3.3, 0.8); }, (s, i) -> all(s).forEach(t -> t.setBiteTicks(TarrSlimeEntity.BITE_DURATION_TICKS + 1 - i))),
            film("film_4_water", 50, 20, 1, s -> { one(s, DAY); see(s, 1.6, 1.3, 3.3, 0.8); }, (s, i) -> { if (i == 3) all(s).forEach(TarrSlimeEntity::splashWithWater); }),
            still("11_night_front", 59, s -> { one(s, NIGHT); see(s, 0, 1.0, 3.3, 0.72); }),
            still("12_night_askew", 50, s -> { one(s, NIGHT); see(s, 2.3, 1.5, 2.5, 0.7); }),
            still("13_night_bite", 50, s -> { bite(one(s, NIGHT)); see(s, 1.4, 1.2, 3.4, 0.8); }),
            still("14_night_four", 50, s -> { four(s, NIGHT); see(s, 0, 1.5, 7.2, 0.7); }),
            film("film_5_night", 50, 24, 1, s -> { one(s, NIGHT); see(s, 1.4, 1.2, 3.4, 0.8); }, (s, i) -> { if (i > 5) all(s).forEach(t -> t.setBiteTicks(TarrSlimeEntity.BITE_DURATION_TICKS + 7 - i)); }),
            still("15_off_10", 59, s -> { four(s, DAY); see(s, 0, 2.0, 10, 0.7); }),
            still("16_off_18", 50, s -> { four(s, DAY); see(s, 0, 2.5, 18, 0.7); }),
            still("17_off_28", 50, s -> { four(s, DAY); see(s, 0, 3.0, 28, 0.7); }),
            still("18_night_off_18", 59, s -> { four(s, NIGHT); see(s, 0, 2.5, 18, 0.7); }),
            still("19_beside_others", 59, s -> { beside(s); see(s, 0, 1.5, 5.6, 0.7); }),
            film("film_6_hunt", 40, 60, 2, s -> { hunt(s); see(s, 4.5, 3.2, 8.5, 0.7); }, (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (mc.level != null) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Mob m && m.isNoAi()) m.setOnGround(true);   // it is not told: it would keep the shape of a leap
        SHOTS.tick(mc, server, now);
    }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static Shot film(String name, int ready, int frames, int ticks, Consumer<IntegratedServer> first, ShotList.Film at) {
        return new Shot(name, ready, frames, ticks, CameraType.FIRST_PERSON, false, first, at);
    }

    /** The eye there, from the middle of the lawn, looking at its middle so high up. */
    private static void see(IntegratedServer s, double x, double y, double z, double high) {
        player(s).setGameMode(GameType.SPECTATOR);
        look(s, foot(x, z).add(0, y, 0), foot(0, 0).add(0, high, 0));
    }

    private static Vec3 foot(double x, double z) { return Vec3.atBottomCenterOf(LAWN.above()).add(x, 0, z); }

    private static void build(IntegratedServer s) {
        for (String c : List.of("weather clear", "gamerule advance_time false", "gamerule spawn_mobs false", "time set " + DAY)) run(s, c);
        SlimeWeatherManager.applyWeather(s.overworld(), SlimeWeatherType.CLEAR, 72000);   // no storm over the pictures
        ServerLevel level = s.overworld();
        for (int x = -2; x <= 1; x++) for (int z = -1; z <= 2; z++) level.setChunkForced((LAWN.getX() >> 4) + x, (LAWN.getZ() >> 4) + z, true);
        for (int x = -11; x <= 11; x++) for (int z = -9; z <= 32; z++) {
            level.setBlock(LAWN.offset(x, -1, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(LAWN.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            if (Math.abs(x) == 11 || z == -9 || z == 32) for (int y = 1; y < 5; y++) level.setBlock(LAWN.offset(x, y, z), Blocks.BARRIER.defaultBlockState(), 2);
        }
    }

    private static List<TarrSlimeEntity> all(IntegratedServer s) {
        return s.overworld().getEntitiesOfClass(TarrSlimeEntity.class, new AABB(LAWN).inflate(60));
    }

    private static void clear(IntegratedServer s, int time) {
        run(s, "time set " + time);
        for (Mob m : s.overworld().getEntitiesOfClass(Mob.class, new AABB(LAWN).inflate(60))) m.discard();
    }

    /** Puts a creature on the lawn, looking to the south. */
    private static <T extends Mob> T put(IntegratedServer s, T mob, double x, double z, boolean still) {
        Vec3 p = foot(x, z);
        mob.setPos(p.x, p.y, p.z);
        mob.setNoAi(still);
        mob.setPersistenceRequired();
        mob.setYRot(0);
        mob.setYBodyRot(0);
        mob.setYHeadRot(0);
        s.overworld().addFreshEntity(mob);
        return mob;
    }

    private static TarrSlimeEntity tarr(IntegratedServer s) { return McSlimeEntities.TARR_SLIME.get().create(s.overworld(), EntitySpawnReason.COMMAND); }

    private static BaseSlimeEntity slime(IntegratedServer s, SlimeSpecies of) { return McSlimeEntities.getSlimeType(of).create(s.overworld(), EntitySpawnReason.COMMAND); }

    private static TarrSlimeEntity one(IntegratedServer s, int time) {
        clear(s, time);
        return put(s, tarr(s), 0, 0, true);
    }

    private static void bite(TarrSlimeEntity t) { t.setBiteTicks(TarrSlimeEntity.BITE_DURATION_TICKS - 6); }

    /** Four in a row, each with another of the four looks: a Tarr's clock starts by its number. */
    private static void four(IntegratedServer s, int time) {
        clear(s, time);
        List<TarrSlimeEntity> row = new ArrayList<>();
        for (int tries = 0; row.size() < 4 && tries < 400; tries++) {
            TarrSlimeEntity t = tarr(s);
            double ahead = row.isEmpty() ? 0 : Mth.positiveModulo((t.getId() - row.getFirst().getId()) * 1.7 * 0.9 - row.size() + 2, 4) - 2;
            if (Math.abs(ahead) < 0.1) row.add(t);
        }
        for (int i = 0; i < row.size(); i++) put(s, row.get(i), (i - 1.5) * 2.5, 0, true);
    }

    private static void beside(IntegratedServer s) {
        one(s, DAY);
        put(s, slime(s, SlimeSpecies.PINK), -2.1, 0.2, true);
        put(s, slime(s, SlimeSpecies.PHOSPHOR), 2.1, 0.2, true);
        var largo = McSlimeEntities.LARGO_SLIME.get().create(s.overworld(), EntitySpawnReason.COMMAND);
        largo.setSpecies(SlimeSpecies.PINK);
        largo.setSecondarySpecies(SlimeSpecies.TABBY);
        put(s, largo, 4.2, 0, true);
    }

    /** Two that are awake, and three pink slimes for them to eat. */
    private static void hunt(IntegratedServer s) {
        clear(s, DAY);
        for (int i = 0; i < 2; i++) put(s, tarr(s), i * 3 - 5, 0, false);
        for (int i = 0; i < 3; i++) put(s, slime(s, SlimeSpecies.PINK), 1 + i * 1.6, (i % 2) * 2 - 1, true);
    }
}
