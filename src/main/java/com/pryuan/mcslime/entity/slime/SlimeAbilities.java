package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Species abilities and ambient particles. Uses {@link BaseSlimeEntity#hasSpecies} so Largos get both
 * halves' abilities. All particles are the mod's own (McSlimeParticles), not vanilla ones.
 */
public final class SlimeAbilities {

    private static boolean every(BaseSlimeEntity s, int period) {
        return (s.tickCount + s.getId() * 7) % period == 0;
    }

    // ------------------------------------------------------------------ server
    public static void tick(BaseSlimeEntity s, ServerLevel level) {
        if (s.getSpecies().isRareWild()) tickRareWild(s, level);
        if (s.getSpecies() == SlimeSpecies.FIRE) tickFireLife(s, level);
        if (s.hyperWatchTicks > 0) watchHyper(s, level);
        if (s.hasSpecies(SlimeSpecies.HYPER)) tickHyperLaunch(s, level);
        if (s.hasSpecies(SlimeSpecies.BOOM) && (s.tickCount + s.getId() * 7 + BaseSlimeEntity.BOOM_CHARGE_TICKS) % 260 == 0)
            level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_BOOM_CHARGE);   // 爆炸前預警：裂紋漸亮
        if (s.hasSpecies(SlimeSpecies.BOOM) && every(s, 260)) boomShockwave(s, level);
        if (s.hasSpecies(SlimeSpecies.RAD) && every(s, 100)) radGlow(s, level);
        boolean soaked = s.behaviour.waterPause > 0;   // fresh water holds Quantum and Mosaic back
        if (s.hasSpecies(SlimeSpecies.CRYSTAL) && !s.isCompanionMode() && every(s, 10)) crystalPrick(s, level);
        if (s.crystalPauseTicks > 0) {
            s.crystalPauseTicks--;
            if (every(s, 15)) level.sendParticles(ParticleTypes.DRIPPING_WATER, s.getX(), s.getY() + s.getBbHeight(), s.getZ(), 1, 0.25, 0.1, 0.25, 0);
        }
        if (s.hasSpecies(SlimeSpecies.CRYSTAL) && !s.isCompanionMode() && s.onGround() && s.crystalPauseTicks <= 0 && every(s, 160)
                && s.getRandom().nextInt(s.getAgitation() >= 50 ? 1 : 2) == 0) {
            com.pryuan.mcslime.block.CrystalSpikeBlock.tryGrowNear(level, s);   // SR2：在身邊地上長出晶簇
        }
        if (s.hasSpecies(SlimeSpecies.TANGLE)) tangleVine(s, level);
        if (s.hasSpecies(SlimeSpecies.DERVISH) && every(s, s.getAgitation() >= 50 ? 70 : 160)) dervishWhirl(s, level);
        if (every(s, 100) && s.getAgitation() > 0 && com.pryuan.mcslime.ranch.CorralZoneSavedData.isUnderSolarShield(level, s)) {
            s.setAgitation(s.getAgitation() - 2);   // Solar Shield: shaded slimes calm down
        }
        if (s.hasSpecies(SlimeSpecies.QUANTUM) && !soaked && s.getAgitation() >= QUANTUM_UPSET && every(s, 70)
                && s.getRandom().nextInt(3) == 0) quantumPhase(s, level);

        // Species-distinct ecological behaviors
        if (s.hasSpecies(SlimeSpecies.TABBY) && every(s, 90)) tabbyBoop(s, level);
        if (s.hasSpecies(SlimeSpecies.HUNTER) && every(s, 80)) hunterStealth(s, level);
        if (s.hasSpecies(SlimeSpecies.ROCK) && every(s, 180)) rockRoll(s, level);
        if (s.hasSpecies(SlimeSpecies.HONEY) && every(s, 110)) honeyAroma(s, level);
        if (s.hasSpecies(SlimeSpecies.FLUTTER) && every(s, 80)) flutterNectarCalm(s, level);
        if (s.hasSpecies(SlimeSpecies.FIRE) && every(s, 80)) fireHeatJoy(s, level);
        if (s.hasSpecies(SlimeSpecies.MOSAIC) && !soaked && every(s, 90)) mosaicGlintLure(s, level);
        if (s.hasSpecies(SlimeSpecies.SABER) && every(s, 130)) saberPounceRoar(s, level);
        if (s.hasSpecies(SlimeSpecies.YOLKY) && every(s, 100)) yolkyEncourageHens(s, level);
        if (s.hasSpecies(SlimeSpecies.SHADOW) && every(s, 5)) shadowSkitter(s, level);
        if (s.hasSpecies(SlimeSpecies.HYPER) && every(s, 50)) hyperDash(s, level);
        if (s.hasSpecies(SlimeSpecies.TWIN) && every(s, 20)) twinDoubleHop(s, level);
        if (s.hasSpecies(SlimeSpecies.TWIN) && every(s, 300)) twinPortal(s, level);
        if (s.hasSpecies(SlimeSpecies.SLOOMBER) && every(s, s.getAgitation() >= 50 ? 120 : 500)) sloomberDreamCalm(s, level);   // wiki: occasional puffs, far more often when agitated
        if (s.hasSpecies(SlimeSpecies.PINK) && every(s, 120)) pinkCuriousGreet(s, level);

        // Wiki gap step 5: signature behaviours
        if (s.hasSpecies(SlimeSpecies.TANGLE) && every(s, 20)) tangleGrowBud(s, level);
        boolean thief = s.hasSpecies(SlimeSpecies.TABBY) || s.hasSpecies(SlimeSpecies.SABER);   // wiki: Sabers pick food up like Tabbies
        if (thief) tabbyCarry(s, level);
        if (thief && every(s, 60)) tabbySteal(s, level);
        if (s.hasSpecies(SlimeSpecies.PHOSPHOR) && every(s, 20)) phosphorSun(s, level);
        if (s.hasSpecies(SlimeSpecies.BATTY) && every(s, 20)) battyLight(s, level);
        if (s instanceof LargoSlimeEntity largo) tickFeral(largo, level);
        SlimeBehaviours.tick(s, level);
    }

    // ------------------------------------------------------------------ step 5 behaviours
    public static final int CRYSTAL_WATER_PAUSE = 1200;   // 60 s without new crystal spikes after a soaking
    public static final int PHOSPHOR_SUN_LIMIT = 300;     // 15 s of direct sun and a Phosphor slime evaporates
    public static final int TANGLE_BUD_TICKS = 1200;      // 1 min of contentment grows a pod on the flower
    public static final int FERAL_CALM_TICKS = 2400;      // a fed Hunter Largo stays calm for 2 min
    public static final String[] TANGLE_FRUITS = {"pogofruit", "cuberry", "mint_mango", "pomegranite"};
    public static final String[] TANGLE_VEGGIES = {"slime_carrot", "heart_beet", "oca_oca", "odd_onion"};

    /** Direct sunlight on this slime (day, open sky, no Solar Shield, not sheltered by rain or water). */
    public static boolean inSunlight(BaseSlimeEntity s, ServerLevel level) {
        return !level.isDarkOutside() && !level.isRaining() && !s.isInWater()
                && level.canSeeSky(BlockPos.containing(s.getX(), s.getEyeY(), s.getZ()))
                && !com.pryuan.mcslime.ranch.CorralZoneSavedData.isUnderSolarShield(level, s);
    }

    /** Tangle: a well-fed, calm Tangle slowly grows a pod (fruit, veggie or a chick) on its flower. */
    public static void tangleGrowBud(BaseSlimeEntity s, ServerLevel level) {
        if (s.getTangleBud() > 0) return;
        if (s.isHungry() || s.getAgitation() >= 30) { s.tangleContentTicks = Math.max(0, s.tangleContentTicks - 40); return; }
        s.tangleContentTicks += 20;
        if (s.tangleContentTicks < TANGLE_BUD_TICKS) return;
        s.tangleContentTicks = 0;
        s.setTangleBud(1 + s.getRandom().nextInt(3));
        level.sendParticles(McSlimeParticles.PETAL.get(), s.getX(), s.getY() + s.getBbHeight() + 0.3, s.getZ(), 8, 0.25, 0.2, 0.25, 0.02);
        s.playSound(McSlimeSounds.SLIME_TANGLE_BUD_GROW.get(), 0.7F, 1.0F);
    }

    /** Tabby: what each Tabby is running off with (the item entity rides on its head). */
    private static final java.util.Map<BaseSlimeEntity, ItemEntity> TABBY_LOOT = new java.util.WeakHashMap<>();
    private static final java.util.Map<BaseSlimeEntity, Integer> TABBY_LOOT_TICKS = new java.util.WeakHashMap<>();

    public static boolean isFood(net.minecraft.world.item.ItemStack st) {
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem());
        com.pryuan.mcslime.slime.SlimeDiet cat = com.pryuan.mcslime.slime.SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath());
        return cat == com.pryuan.mcslime.slime.SlimeDiet.FRUIT || cat == com.pryuan.mcslime.slime.SlimeDiet.VEGGIE;
    }

    @org.jetbrains.annotations.Nullable
    public static ItemEntity tabbyLoot(BaseSlimeEntity s) { return TABBY_LOOT.get(s); }

    /** Tabby (SR2): steals food lying around or straight out of a silo, and runs off with it on its head. */
    public static void tabbySteal(BaseSlimeEntity s, ServerLevel level) {
        if (TABBY_LOOT.containsKey(s) || s.isCompanionMode() || s.getRandom().nextInt(3) != 0) return;
        ItemEntity target = null;
        double best = Double.MAX_VALUE;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(6.0D),
                it -> it.isAlive() && isFood(it.getItem()) && !TABBY_LOOT.containsValue(it))) {
            double d = it.distanceToSqr(s);
            if (d < best) { best = d; target = it; }
        }
        if (target == null) {   // raid a silo
            BlockPos c = s.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 2, 3))) {
                if (!(level.getBlockEntity(p) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo)) continue;
                for (int i = 0; i < silo.slotCount(); i++) {
                    if (silo.countAt(i) <= 0 || !isFood(new net.minecraft.world.item.ItemStack(silo.itemAt(i)))) continue;
                    net.minecraft.world.item.ItemStack one = silo.extract(i, 1);
                    target = new ItemEntity(level, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, one);
                    level.addFreshEntity(target);
                    break;
                }
                if (target != null) break;
            }
        }
        if (target == null) return;
        if (target.distanceToSqr(s) > 2.5D) {   // hop over to it first
            Vec3 d = target.position().subtract(s.position());
            if (s.onGround()) { s.setDeltaMovement(d.x * 0.12, 0.38, d.z * 0.12); s.needsSync = true; }
            return;
        }
        target.setNoGravity(true);
        target.setPickUpDelay(40);
        TABBY_LOOT.put(s, target);
        TABBY_LOOT_TICKS.put(s, 0);
        s.setExpression(SlimeExpression.EXCITED);
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_TABBY_BOOP);
        s.playSound((s.hasSpecies(SlimeSpecies.TABBY) ? McSlimeSounds.SLIME_TABBY_STEAL : McSlimeSounds.SLIME_SABER_WIGGLE).get(), 0.8F, 1.0F);
    }

    /** Keeps the loot on the Tabby's head; it scampers away from ranchers, then eats it or drops it somewhere. */
    static void tabbyCarry(BaseSlimeEntity s, ServerLevel level) {
        ItemEntity loot = TABBY_LOOT.get(s);
        if (loot == null) return;
        int t = TABBY_LOOT_TICKS.merge(s, 1, Integer::sum);
        if (!loot.isAlive() || t > 200 || s.getVacPullerId() >= 0) { dropLoot(s, level, loot); return; }
        loot.setPos(s.getX(), s.getY() + s.getBbHeight() + 0.05, s.getZ());
        loot.setDeltaMovement(Vec3.ZERO);
        loot.setPickUpDelay(40);
        Player pl = level.getNearestPlayer(s, 6.0D);
        if (pl != null && s.onGround() && t % 10 == 0) {   // scamper off
            Vec3 away = s.position().subtract(pl.position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1e-4) {
                away = away.normalize();
                s.setDeltaMovement(away.x * 0.36, 0.34, away.z * 0.36);
                s.needsSync = true;
            }
        }
        if (t > 60 && s.isHungry() && s.canEatItem(loot.getItem())) {   // a hungry Tabby eats what it stole
            TABBY_LOOT.remove(s); TABBY_LOOT_TICKS.remove(s);
            loot.setNoGravity(false);
            s.feedItem(loot.getItem(), null);
            loot.discard();
        }
    }

    private static void dropLoot(BaseSlimeEntity s, ServerLevel level, ItemEntity loot) {
        TABBY_LOOT.remove(s);
        TABBY_LOOT_TICKS.remove(s);
        if (!loot.isAlive()) return;
        loot.setNoGravity(false);
        loot.setPickUpDelay(10);
        loot.setDeltaMovement((s.getRandom().nextDouble() - 0.5) * 0.2, 0.2, (s.getRandom().nextDouble() - 0.5) * 0.2);
    }

    /** Phosphor (SR2): direct sunlight makes it evaporate; it fizzles first, shade or night resets the timer. */
    public static void phosphorSun(BaseSlimeEntity s, ServerLevel level) {
        if (s.isCompanionMode()) { s.sunTicks = 0; return; }
        if (!inSunlight(s, level)) { s.sunTicks = Math.max(0, s.sunTicks - 40); return; }
        s.sunTicks += 20;
        s.setAgitation(s.getAgitation() + 3);
        if (s.sunTicks >= PHOSPHOR_SUN_LIMIT / 3) {
            s.setExpression(SlimeExpression.SURPRISED);
            level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + s.getBbHeight() * 0.8, s.getZ(), 3 + s.sunTicks / 60, 0.3, 0.2, 0.3, 0.01);
            s.playSound(com.pryuan.mcslime.registry.McSlimeSounds.PHOSPHOR_SIZZLE.get(), 0.35F, 1.2F);
        }
        if (s.sunTicks >= PHOSPHOR_SUN_LIMIT) {
            level.sendParticles(McSlimeParticles.GLOW.get(), s.getX(), s.getY() + 0.5, s.getZ(), 24, 0.4, 0.4, 0.4, 0.04);
            level.sendParticles(ParticleTypes.CLOUD, s.getX(), s.getY() + 0.5, s.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
            s.playSound(com.pryuan.mcslime.registry.McSlimeSounds.PHOSPHOR_SIZZLE.get(), 0.9F, 0.9F);
            s.discard();
        }
    }

    /** Batty (SR2): hates daylight; it gets agitated in the sun and flutters off toward shade, and relaxes at night. */
    static void battyLight(BaseSlimeEntity s, ServerLevel level) {
        if (!inSunlight(s, level)) {
            if (level.isDarkOutside() && every(s, 100)) { s.calmDown(2); s.boostHappyTicks(30); }
            return;
        }
        s.setAgitation(s.getAgitation() + 2);
        if (!s.onGround() && !s.isInWater()) return;
        BlockPos shade = null;
        BlockPos c = s.blockPosition();
        double best = Double.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx += 2) for (int dz = -6; dz <= 6; dz += 2) {
            BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.offset(dx, 0, dz));
            BlockPos ground = BlockPos.containing(c.getX() + dx, c.getY(), c.getZ() + dz);
            if (p.getY() <= ground.getY() + 1) continue;   // open sky here
            double d = dx * dx + dz * dz;
            if (d < best) { best = d; shade = ground; }
        }
        if (shade != null) s.getNavigation().moveTo(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5, 1.15D);
        else if (s.getRandom().nextInt(3) == 0) { s.setDeltaMovement(s.getDeltaMovement().add((s.getRandom().nextDouble() - 0.5) * 0.4, 0.3, (s.getRandom().nextDouble() - 0.5) * 0.4)); s.needsSync = true; }
    }

    /** Feral Largo (SR2): a maxed-out Largo turns feral; Hunter Largos are feral unless just fed. */
    public static void tickFeral(LargoSlimeEntity s, ServerLevel level) {
        if (s.feralCalmTicks > 0) s.feralCalmTicks--;
        if (!s.isFeral()) {
            boolean goFeral = s.getAgitation() >= 100 || (s.hasSpecies(SlimeSpecies.HUNTER) && s.feralCalmTicks <= 0);
            if (goFeral && !s.isCompanionMode()) {
                s.setFeral(true);
                s.playSound(McSlimeSounds.SLIME_FERAL_GROWL.get(), 1.0F, 0.9F);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, s.getX(), s.getY() + 0.8, s.getZ(), 10, 0.5, 0.4, 0.5, 0.02);
            }
            return;
        }
        s.setAgitation(100);
        if (every(s, 10)) s.setExpression(SlimeExpression.FERAL);
        if (every(s, 30)) level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + s.getBbHeight(), s.getZ(), 2, 0.3, 0.1, 0.3, 0.01);
        Player pl = level.getNearestPlayer(s, 7.0D);
        if (pl == null || pl.isSpectator() || pl.getAbilities().instabuild) return;
        if (s.getBoundingBox().inflate(0.25D).intersects(pl.getBoundingBox()) && every(s, 20)) {
            pl.hurtServer(level, s.damageSources().mobAttack(s), 3.0F);
            s.playSound(McSlimeSounds.SLIME_FERAL_BASH_LAND.get(), 0.9F, 0.95F + s.getRandom().nextFloat() * 0.1F);
        }
        if (s.onGround() && every(s, 35)) {   // lunge
            Vec3 d = pl.position().subtract(s.position());
            double len = Math.max(0.5D, d.horizontalDistance());
            s.setDeltaMovement(d.x / len * 0.55D, 0.42D, d.z / len * 0.55D);
            s.needsSync = true;
            s.playSound(McSlimeSounds.SLIME_FERAL_BASH_LEAP.get(), 0.8F, 0.95F + s.getRandom().nextFloat() * 0.1F);
            if (s.getRandom().nextInt(3) == 0) s.playSound(McSlimeSounds.SLIME_FERAL_GROWL.get(), 0.8F, 1.0F);
        }
    }

    /** Boom: harmless shockwave that knocks nearby creatures back (no block damage). */
    public static void boomShockwave(BaseSlimeEntity s, ServerLevel level) {
        Vec3 c = s.position().add(0, 0.4, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(4.0D), e -> e != s)) {
            Vec3 d = e.position().subtract(s.position());
            double len = Math.max(0.3D, d.length());
            double k = (4.5D - len) / 4.5D;
            if (k <= 0) continue;
            e.push(d.x / len * 0.9D * k, 0.35D * k, d.z / len * 0.9D * k);
            e.needsSync = true;
        }
        level.sendParticles(McSlimeParticles.SHOCKWAVE.get(), c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(McSlimeParticles.BOOM_SPARK.get(), c.x, c.y, c.z, 14, 0.3, 0.2, 0.3, 0.25);
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_BOOM_PULSE);
        // 使用者：被炸到的史萊姆會很震驚；附近的 Boom 聽到爆炸也會嚇一跳
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(8.0D), o -> o != s)) {
            if (o.distanceTo(s) <= 4.5F || o.hasSpecies(SlimeSpecies.BOOM)) level.broadcastEntityEvent(o, BaseSlimeEntity.EVENT_SLIME_SHOCK);
        }
        s.playSound(McSlimeSounds.SLIME_BOOM_EXPLODE.get(), 0.75F, 1.0F);
    }

    /** Rad: nearby creatures glow for a moment; agitated Rads also make players queasy. */
    private static void radGlow(BaseSlimeEntity s, ServerLevel level) {
        boolean agitated = s.getAgitation() >= 50;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(4.0D),
                e -> e != s && !(e instanceof BaseSlimeEntity))) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
            if (agitated && e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, true));
        }
        level.sendParticles(McSlimeParticles.RAD_MOTE.get(), s.getX(), s.getY() + 0.5, s.getZ(), 10, 1.2, 0.5, 1.2, 0.01);
    }

    /** Crystal: bumping into a (non-companion) Crystal slime pricks. */
    private static void crystalPrick(BaseSlimeEntity s, ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(0.15D),
                e -> e != s && !(e instanceof BaseSlimeEntity))) {
            e.hurtServer(level, s.damageSources().cactus(), 1.0F);
            level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), e.getX(), e.getY() + 0.6, e.getZ(), 5, 0.25, 0.3, 0.25, 0);
        }
    }

    // Tangle 藤蔓抓取（SR2；使用者：「藤蔓是從目標底下伸上來把他舉起來吃掉」）：
    // 遠處（2.5～10 格）的食物、可以變 Largo 的 plort、雞：藤蔓從目標腳下的地面長出來纏住（RISE）、
    // 把它舉高（LIFT），再沿弧線送到 Tangle 嘴邊吃掉（carry，依距離 12～30 tick）。
    public static final int TANGLE_RISE = 10, TANGLE_LIFT = 14, TANGLE_RETRACT = 8;
    public static final double TANGLE_REACH = 10.0D, TANGLE_MIN = 2.5D, TANGLE_LIFT_H = 1.5D;

    public static void tangleVine(BaseSlimeEntity s, ServerLevel level) {
        if (s.isRemoved()) return;
        int id = s.getTangleGrab();
        if (id < 0) {
            if (s.tangleGrabCooldown > 0) { s.tangleGrabCooldown--; return; }
            if (!every(s, 10) || s.isPetrified()) return;
            net.minecraft.world.entity.Entity target = findTangleTarget(s, level);
            if (target == null) return;
            s.tangleGrabLastSet = null;
            s.tangleGrabT = 0;
            s.tangleCarryTicks = 0;
            s.tangleGrabRoot = target.position();
            s.setTangleGrab(target.getId());
            s.setExpression(SlimeExpression.FEEDING);
            s.playSound(McSlimeSounds.SLIME_TANGLE_VINE.get(), 0.70F, 0.95F + s.getRandom().nextFloat() * 0.12F);
            level.sendParticles(McSlimeParticles.PETAL.get(), target.getX(), target.getY() + 0.1, target.getZ(), 6, 0.25, 0.05, 0.25, 0.02);
            return;
        }
        net.minecraft.world.entity.Entity target = level.getEntity(id);
        Vec3 root = s.tangleGrabRoot;
        // 中斷：目標不見了（被吃、被吸槍吸走）、太遠、被別的東西挪走（位置不是上一 tick 我們放的地方）、視線被擋住
        boolean moved = s.tangleGrabLastSet != null && target != null && target.position().distanceToSqr(s.tangleGrabLastSet) > 0.16D;
        if (target == null || !target.isAlive() || root == null || target.distanceToSqr(s) > 16.0D * 16.0D || moved
                || (s.tangleGrabT % 5 == 4 && !s.hasLineOfSight(target))) {
            tangleRelease(s, target);
            s.tangleGrabCooldown = 20;
            return;
        }
        int t = ++s.tangleGrabT;
        // 抓著東西的時候 Tangle 站著不動等藤蔓送過來（不跳、不走）
        s.getNavigation().stop();
        s.hopCooldown = Math.max(s.hopCooldown, 6);
        Vec3 lifted = root.add(0, TANGLE_LIFT_H, 0);
        Vec3 pos;
        if (t <= TANGLE_RISE) {
            pos = root;
        } else if (t <= TANGLE_RISE + TANGLE_LIFT) {
            double k = smooth((t - TANGLE_RISE) / (double) TANGLE_LIFT);
            pos = root.add(0, TANGLE_LIFT_H * k, 0);
        } else {
            Vec3 mouth = s.position().add(0, s.getBbHeight() * 0.65D, 0);
            if (s.tangleCarryTicks == 0) s.tangleCarryTicks = (int) Math.max(12, Math.min(30, lifted.distanceTo(mouth) * 2.6D));
            double k = (t - TANGLE_RISE - TANGLE_LIFT) / (double) s.tangleCarryTicks;
            if (k >= 1.0D) {
                tangleEat(s, level, target);
                tangleRelease(s, target);
                s.tangleGrabCooldown = 30;
                return;
            }
            double e = smooth(k);
            pos = lifted.add(mouth.subtract(lifted).scale(e)).add(0, Math.sin(Math.PI * e) * 0.9D, 0);
            s.getLookControl().setLookAt(target);
        }
        tangleHold(target, pos);
        s.tangleGrabLastSet = pos;
        // 掉落物的位置平常一秒才同步一次，抓著的時候每 tick 送給附近玩家，舉起來、送過去的過程才看得到
        if (target instanceof ItemEntity) level.getChunkSource().sendToTrackingPlayers(target,
                net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket.of(target));
        if (target instanceof ItemEntity it) it.setPickUpDelay(10);
        if (t % 6 == 0) level.sendParticles(McSlimeParticles.PETAL.get(), root.x, root.y + 0.1, root.z, 1, 0.2, 0.02, 0.2, 0.01);
    }

    private static double smooth(double k) {
        k = Math.max(0.0D, Math.min(1.0D, k));
        return k * k * (3.0D - 2.0D * k);
    }

    /** 最近的可抓目標：牠能吃的掉落物（餓的時候；可以變 Largo 的 plort 不餓也抓）和雞（餓的時候）。 */
    @org.jetbrains.annotations.Nullable
    private static net.minecraft.world.entity.Entity findTangleTarget(BaseSlimeEntity s, ServerLevel level) {
        net.minecraft.world.entity.Entity best = null;
        double bestD = Double.MAX_VALUE;
        boolean hungry = s.isHungry();
        // 別隻 Tangle 正抓著的目標不搶
        java.util.Set<Integer> held = new java.util.HashSet<>();
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(TANGLE_REACH + 12.0D),
                o -> o != s && o.getTangleGrab() >= 0)) held.add(o.getTangleGrab());
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(TANGLE_REACH))) {
            if (held.contains(it.getId()) || it.getDeltaMovement().lengthSqr() > 0.04D || !s.canEatItem(it.getItem())) continue;
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem().getItem());
            boolean plort = key.getPath().endsWith("_plort");
            if (!plort && (!hungry || s.isFull())) continue;
            double d = s.distanceTo(it);
            if (d < TANGLE_MIN || d > TANGLE_REACH || !s.hasLineOfSight(it)) continue;
            if (d < bestD) { bestD = d; best = it; }
        }
        if (hungry && s.canEatChicken()) {
            for (SRChickenEntity c : level.getEntitiesOfClass(SRChickenEntity.class, s.getBoundingBox().inflate(TANGLE_REACH),
                    c -> c.isAlive() && !c.isBabyChickadoo() && !c.isPassenger())) {
                if (held.contains(c.getId())) continue;
                double d = s.distanceTo(c);
                if (d < TANGLE_MIN || d > TANGLE_REACH || !s.hasLineOfSight(c)) continue;
                if (d * 0.9D < bestD) { bestD = d * 0.9D; best = c; }   // 雞稍微優先（Tangle 吃肉）
            }
        }
        return best;
    }

    /** 抓著的時候每 tick 把目標放回藤蔓上、速度歸零、雞停下腳步（不改會存檔的旗標，存檔或卸載時不會留下浮空的雞或 plort）。 */
    private static void tangleHold(net.minecraft.world.entity.Entity e, Vec3 pos) {
        e.setPos(pos.x, pos.y, pos.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.resetFallDistance();
        if (e instanceof SRChickenEntity c) c.getNavigation().stop();
    }

    private static void tangleRelease(BaseSlimeEntity s, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity target) {
        s.setTangleGrab(-1);
        s.tangleGrabRoot = null;
        s.tangleGrabLastSet = null;
        s.tangleGrabT = 0;
        s.tangleCarryTicks = 0;
    }

    /** Tangle 被移除／卸載：放開目標。 */
    public static void tangleDrop(BaseSlimeEntity s) {
        net.minecraft.world.entity.Entity target = s.level().getEntity(s.getTangleGrab());
        tangleRelease(s, target);
    }

    private static void tangleEat(BaseSlimeEntity s, ServerLevel level, net.minecraft.world.entity.Entity target) {
        if (target instanceof ItemEntity it) {
            net.minecraft.world.item.ItemStack st = it.getItem();
            if (s.feedItem(st, null)) {
                st.shrink(1);
                if (st.isEmpty()) it.discard();
            }
        } else if (target instanceof SRChickenEntity c && s.canEatChicken()) {
            boolean fav = s.isFavoriteChicken(c);
            c.discard();
            s.onConsumeFood(fav, null, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHICKEN));
        }
    }

    /** Dervish: spins up a little whirlwind that lifts nearby loose items. */
    public static void dervishWhirl(BaseSlimeEntity s, ServerLevel level) {
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(4.0D))) {
            Vec3 d = it.position().subtract(s.position());
            Vec3 tangent = new Vec3(-d.z, 0, d.x).normalize().scale(0.18D);
            it.setDeltaMovement(it.getDeltaMovement().add(tangent).add(0, 0.32D, 0));
        }
        TORNADO.put(s, 40);                       // the tornado keeps spinning for 2 s (tickTornado)
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_DERVISH_TORNADO);
    }

    private static final java.util.Map<BaseSlimeEntity, Integer> TORNADO = new java.util.WeakHashMap<>();

    /**
     * Dervish tornado: three interleaved helices of wind streaks (like a twisted rope) climbing ~4 blocks,
     * narrow at the ground and flaring at the top, rotating every tick; dense at the bottom, gusts flung outward.
     */
    public static void tickTornado(BaseSlimeEntity s, ServerLevel level) {
        Integer left = TORNADO.get(s);
        if (left == null) return;
        if (left <= 0) { TORNADO.remove(s); return; }
        TORNADO.put(s, left - 1);
        double sc = s.getScale();
        // 旋風本體改由 SlimeSkillVisuals 畫半透明漏斗（使用者選的）；這裡不再撒一圈圈方形粒子
        // the funnel lifts: the Dervish rides up its own tornado, nearby creatures get swept round and up
        double base = s.getY();
        Vec3 sv = s.getDeltaMovement();
        double lift = left > 12 ? 0.12D : 0.0D;                  // last 0.6 s: let go, drift back down
        s.setDeltaMovement(sv.x * 0.6D, Math.max(sv.y, lift), sv.z * 0.6D);
        s.setYRot(s.getYRot() + 25.0F);
        s.yBodyRot = s.getYRot();
        s.resetFallDistance();
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                s.getBoundingBox().inflate(3.5D, 3.0D, 3.5D), e -> e != s && e.isAlive() && !e.isSpectator()
                        && !(e instanceof BaseSlimeEntity o && o.hasSpecies(SlimeSpecies.DERVISH)))) {   // wiki: other Dervishes, Largos too, are immune
            if (e instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() && pl.getAbilities().flying)) continue;
            Vec3 d = e.position().subtract(s.position());
            double dist = Math.max(0.5D, Math.sqrt(d.x * d.x + d.z * d.z));
            Vec3 tangent = new Vec3(-d.z, 0, d.x).scale(1.0D / dist);
            Vec3 inward = new Vec3(-d.x, 0, -d.z).scale(1.0D / dist);
            boolean player = e instanceof net.minecraft.world.entity.player.Player;
            double up = left > 12 && e.getY() < base + 3.0D ? (player ? 0.08D : 0.11D) : 0.0D;
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.7D + tangent.x * 0.22D + inward.x * 0.05D, Math.max(v.y, up), v.z * 0.7D + tangent.z * 0.22D + inward.z * 0.05D);
            e.needsSync = true;
            e.resetFallDistance();
            if (left == 1 && !(e instanceof BaseSlimeEntity)) {   // set them down gently
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 50, 0, false, false));
            }
        }
        s.needsSync = true;

        if (left % 8 == 0) {                      // light dust accent at base and top
            level.sendParticles(McSlimeParticles.WIND.get(), s.getX(), s.getY() + 0.2, s.getZ(), 2, 0.7 * sc, 0.08, 0.7 * sc, 0.06);
            level.sendParticles(McSlimeParticles.WIND.get(), s.getX(), s.getY() + 4.5 * sc, s.getZ(), 2, 1.6 * sc, 0.2, 1.6 * sc, 0.12);
        }
    }

    /** wiki: a Quantum starts to swap places at 20% agitation. */
    public static final int QUANTUM_UPSET = 20;

    /**
     * Quantum: once agitated it swaps places with another of its realities a few blocks away. SR1: that may well be outside its
     * corral, but never inside somebody else's. Feeding calms it, water holds it back for a while.
     */
    public static boolean quantumPhase(BaseSlimeEntity s, ServerLevel level) {
        if (s.getVacPullerId() >= 0 || s.isPetrified() || s.isPassenger()) return false;
        Vec3 from = s.position();
        for (int tries = 0; tries < 8; tries++) {
            Vec3 to = swapSpot(s, level, from.x + (s.getRandom().nextDouble() - 0.5D) * 6.0D, from.z + (s.getRandom().nextDouble() - 0.5D) * 6.0D);
            if (to == null || to.distanceToSqr(from) < 1.0D || !CorralZoneSavedData.maySwapTo(level, s, to)) continue;
            CorralZoneSavedData.forgetInside(s);   // or its old corral would fetch it back
            s.teleportTo(to.x, to.y, to.z);
            s.setDeltaMovement(Vec3.ZERO);
            s.getNavigation().stop();
            level.sendParticles(McSlimeParticles.QUANTUM.get(), from.x, from.y + 0.4, from.z, 10, 0.3, 0.3, 0.3, 0.02);
            level.sendParticles(McSlimeParticles.QUANTUM.get(), to.x, to.y + 0.4, to.z, 10, 0.3, 0.3, 0.3, 0.02);
            s.playSound(McSlimeSounds.PORTAL_DEPART.get(), 0.45F, 1.35F);
            return true;
        }
        return false;
    }

    /** Where it would stand at (x, z): all of it on harmless ground at most three blocks higher or lower, in no wall and no liquid; null if nowhere. */
    private static Vec3 swapSpot(BaseSlimeEntity s, ServerLevel level, double x, double z) {
        if (!level.hasChunkAt(BlockPos.containing(x, s.getY(), z))) return null;
        int feet = (int) Math.floor(s.getY() + 0.01D);
        double half = s.getBbWidth() * 0.5D;
        for (int i = 0; i <= 6; i++) {
            double top = footing(level, x, feet + (i % 2 == 0 ? -i / 2 : (i + 1) / 2), z);
            if (Double.isNaN(top)) continue;
            AABB box = s.getBoundingBox().move(x - s.getX(), top - s.getY(), z - s.getZ());
            if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(s, box.deflate(1.0E-4D)) || level.containsAnyLiquid(box)) continue;
            boolean whole = true;
            for (int k = 0; k < 4 && whole; k++) {   // no corner of it over an edge
                double cx = x + (k < 2 ? half : -half), cz = z + (k % 2 == 0 ? half : -half);
                double under = footing(level, cx, (int) Math.floor(top + 0.01D), cz);
                whole = !Double.isNaN(under) && Math.abs(under - top) <= 0.6D;
            }
            if (whole) return new Vec3(x, top, z);
        }
        return null;
    }

    /** Height of the ground whose surface lies in the block at y or at that block's bottom; NaN if there is none, or it burns or stings. */
    private static double footing(ServerLevel level, double x, int y, double z) {
        for (int d = 0; d <= 1; d++) {
            BlockPos at = BlockPos.containing(x, y - d, z);
            BlockState st = level.getBlockState(at);
            if (!st.getFluidState().isEmpty() || st.is(BlockTags.FIRE) || st.is(BlockTags.CAMPFIRES)
                    || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.CACTUS)
                    || st.getBlock() instanceof com.pryuan.mcslime.block.CrystalSpikeBlock) return Double.NaN;
            var shape = st.getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            double top = at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            return top >= y - 0.51D && top < y + 1.0D ? top : Double.NaN;
        }
        return Double.NaN;
    }

    /** Tabby: playfully boops nearby players or loose items and hops with affection. */
    private static void tabbyBoop(BaseSlimeEntity s, ServerLevel level) {
        if (s.isHungry()) return;
        Player pl = level.getNearestPlayer(s, 4.0D);
        if (pl != null && !pl.isSpectator()) {
            Vec3 d = pl.position().subtract(s.position());
            double len = Math.max(0.4D, d.length());
            if (len < 3.5D && s.onGround()) {
                s.setDeltaMovement(d.x / len * 0.28D, 0.30D, d.z / len * 0.28D);
                s.needsSync = true;
                s.boostHappyTicks(40);
                s.setExpression(SlimeExpression.HAPPY);
                level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_TABBY_BOOP);
                s.playSound(McSlimeSounds.SLIME_TABBY_WIGGLE.get(), 0.65F, 0.96F + s.getRandom().nextFloat() * 0.10F);
                level.sendParticles(ParticleTypes.HEART, s.getX(), s.getY() + 0.7, s.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
            }
        }
    }

    /** Hunter: turns stealthy invisible when calm; reveals itself when pouncing near chickens or players. */
    private static void hunterStealth(BaseSlimeEntity s, ServerLevel level) {
        boolean nearPrey = !level.getEntitiesOfClass(SRChickenEntity.class, s.getBoundingBox().inflate(2.5D)).isEmpty();
        if (s.hurtTime > 0 || nearPrey || s.getAgitation() >= 55) {
            if (s.hasEffect(MobEffects.INVISIBILITY)) {
                s.removeEffect(MobEffects.INVISIBILITY);
                s.playSound(McSlimeSounds.SLIME_HUNTER_APPEAR.get(), 0.7F, 1.0F);
            }
            return;
        }
        if (!s.hasEffect(MobEffects.INVISIBILITY) && s.getRandom().nextFloat() < 0.45F) {
            s.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 75, 0, true, false));
            s.playSound(McSlimeSounds.SLIME_HUNTER_VANISH.get(), 0.65F, 1.0F);
        }
    }

    /** Rock: curls into a spiny ball and rolls forward, gently nudging non-slime creatures in its path. */
    private static void rockRoll(BaseSlimeEntity s, ServerLevel level) {
        if (!s.onGround() || s.isInWater()) return;
        float yaw = s.getYRot() * (float) (Math.PI / 180.0D);
        double dx = -Math.sin(yaw), dz = Math.cos(yaw);
        s.setDeltaMovement(dx * 0.52D, 0.14D, dz * 0.52D);
        s.needsSync = true;
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_ROCK_ROLL);
        s.playSound(McSlimeSounds.SLIME_SPIN_ATTACK.get(), 0.70F, 0.92F + s.getRandom().nextFloat() * 0.12F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(1.5D),
                e -> e != s && !(e instanceof BaseSlimeEntity))) {
            e.push(dx * 0.45D, 0.22D, dz * 0.45D);
            e.needsSync = true;
        }
    }

    /** Honey: sweet nectar aroma gently attracts & calms nearby slimes. */
    private static void honeyAroma(BaseSlimeEntity s, ServerLevel level) {
        for (BaseSlimeEntity other : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(5.5D),
                o -> o != s && !o.hasSpecies(SlimeSpecies.HONEY))) {
            other.calmDown(3);
        }
        level.sendParticles(McSlimeParticles.HONEY_DRIP.get(), s.getX(), s.getY() + 0.5, s.getZ(), 4, 0.6, 0.3, 0.6, 0.01);
    }

    /** Flutter: calms down and flutters gently when near flowers. */
    private static void flutterNectarCalm(BaseSlimeEntity s, ServerLevel level) {
        BlockPos origin = s.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            if (level.getBlockState(pos).is(BlockTags.FLOWERS)) {
                s.calmDown(8);
                s.boostHappyTicks(35);
                level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_FLUTTER_CALM);
                if (s.getRandom().nextFloat() < 0.40F) {
                    s.playSound(McSlimeSounds.SLIME_FLUTTER_CALM.get(), 0.55F, 1.0F);
                }
                level.sendParticles(McSlimeParticles.PETAL.get(), s.getX(), s.getY() + 0.6, s.getZ(), 3, 0.35, 0.25, 0.35, 0.02);
                return;
            }
        }
    }

    /** Fire: loves sitting near lava, campfires, or magma blocks — becomes joyful and calm. */
    private static void fireHeatJoy(BaseSlimeEntity s, ServerLevel level) {
        BlockPos origin = s.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            BlockState st = level.getBlockState(pos);
            if (st.is(Blocks.LAVA) || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.CAMPFIRE) || st.is(Blocks.SOUL_CAMPFIRE)) {
                s.calmDown(10);
                s.boostHappyTicks(45);
                s.triggerHappyVoice(0.35F);
                if (s.getRandom().nextFloat() < 0.45F) {
                    s.playSound(McSlimeSounds.SLIME_FIRE_AURA.get(), 0.55F, 0.96F + s.getRandom().nextFloat() * 0.10F);
                }
                level.sendParticles(McSlimeParticles.EMBER.get(), s.getX(), s.getY() + 0.6, s.getZ(), 5, 0.3, 0.25, 0.3, 0.03);
                return;
            }
        }
    }

    /** Mosaic: daytime sunlit glints attract nearby curious slimes. */
    private static void mosaicGlintLure(BaseSlimeEntity s, ServerLevel level) {
        if (level.isDarkOutside()) return;
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), s.getX(), s.getY() + 0.4, s.getZ(), 6, 0.9, 0.3, 0.9, 0.01);
        for (BaseSlimeEntity other : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(5.0D),
                o -> o != s && !o.isHungry())) {
            other.calmDown(2);
        }
    }

    /** Saber: roars when hungry/agitated and leaps eagerly toward nearby chickens. */
    private static void saberPounceRoar(BaseSlimeEntity s, ServerLevel level) {
        if (!s.isHungry() && s.getAgitation() < 45) return;
        List<SRChickenEntity> hens = level.getEntitiesOfClass(SRChickenEntity.class, s.getBoundingBox().inflate(7.5D));
        if (hens.isEmpty()) return;
        SRChickenEntity prey = hens.getFirst();
        SlimeBehaviours.roar(s, level);   // "dibs" on the meal
        if (s.onGround()) SlimeBehaviours.saberLeap(s, prey);
    }

    /** Yolky: hops cheerfully near hens and speeds up their breeding timer! */
    /**
     * SR2 Twin Portals: every ~15 s the Twin opens a pair of reality-defying portals that snag something from the
     * environment and drop it somewhere else -- usually a ripe fruit that hangs out of reach (dropped at its feet),
     * sometimes a loose item flung just to cause trouble.
     */
    private static void twinPortal(BaseSlimeEntity s, ServerLevel level) {
        if (s.isAuraAsleep()) return;
        // each portal swaps the Twin to its other phase: pink <-> cerulean
        s.setTwinBlue(!s.isTwinBlue());
        portalFx(level, s.position().add(0.0D, 0.5D, 0.0D));
        s.playSound(McSlimeSounds.SLIME_TWIN_PORTAL.get(), 0.6F, 1.0F);
        var rnd = level.getRandom();
        net.minecraft.core.BlockPos base = s.blockPosition();
        net.minecraft.core.BlockPos fruit = null;
        int count = 0;
        for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(base.offset(-8, -1, -8), base.offset(8, 6, 8))) {
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock hf && hf.isRipe(st) && rnd.nextInt(++count) == 0) {
                fruit = p.immutable();
            }
        }
        boolean trouble = rnd.nextFloat() < 0.25F;
        if (fruit != null) {
            BlockState st = level.getBlockState(fruit);
            var hf = (com.pryuan.mcslime.block.HangingFruitBlock) st.getBlock();
            level.setBlock(fruit, st.setValue(com.pryuan.mcslime.block.HangingFruitBlock.AGE, 0), 3);
            Vec3 from = Vec3.atCenterOf(fruit);
            Vec3 to = trouble ? s.position().add((rnd.nextDouble() - 0.5D) * 16.0D, 0.5D, (rnd.nextDouble() - 0.5D) * 16.0D)
                              : s.position().add(0.0D, 0.6D, 0.0D);
            portalFx(level, from);
            portalFx(level, to);
            ItemEntity drop = new ItemEntity(level, to.x, to.y, to.z, new net.minecraft.world.item.ItemStack(hf.getFruitItem()));
            drop.setDeltaMovement(0.0D, 0.12D, 0.0D);
            level.addFreshEntity(drop);
            s.playSound(McSlimeSounds.SLIME_TWIN_PORTAL_OUT.get(), 0.6F, 1.0F);
            return;
        }
        List<ItemEntity> loose = level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(8.0D, 3.0D, 8.0D));
        if (!loose.isEmpty() && trouble) {
            ItemEntity it = loose.get(rnd.nextInt(loose.size()));
            portalFx(level, it.position());
            Vec3 to = it.position().add((rnd.nextDouble() - 0.5D) * 20.0D, 1.0D, (rnd.nextDouble() - 0.5D) * 20.0D);
            it.setPos(to.x, to.y, to.z);
            it.setDeltaMovement(0.0D, 0.1D, 0.0D);
            portalFx(level, to);
            s.playSound(McSlimeSounds.SLIME_TWIN_PORTAL_IN.get(), 0.6F, 1.0F);
        }
    }

    /**
     * SR2 Shadow: stares at the player, bolts away when the player gets close and, when cornered, vanishes in a
     * black swirl to reappear some way off.
     */
    /**
     * SR2 Shadow: left alone it stays put and turns to face a watching player; once a player comes close it laughs,
     * hops about and vanishes a few seconds later ({@link com.pryuan.mcslime.mechanic.ShadowProjectileHandler}).
     */
    private static void shadowSkitter(BaseSlimeEntity s, ServerLevel level) {
        if (s.isAuraAsleep()) return;
        if (com.pryuan.mcslime.mechanic.ShadowProjectileHandler.isFleeing(s.getUUID())) return;
        s.getNavigation().stop();   // calm Shadows don't wander off
        net.minecraft.world.entity.player.Player p = level.getNearestPlayer(s, 16.0D);
        if (p == null || p.isSpectator() || p.isCreative() && p.isShiftKeyDown()) return;
        s.getLookControl().setLookAt(p, 40.0F, 40.0F);
        if (s.distanceTo(p) < com.pryuan.mcslime.mechanic.ShadowProjectileHandler.DISTURB_RADIUS) {
            com.pryuan.mcslime.mechanic.ShadowProjectileHandler.disturb(level, s, p);
        }
    }

    // ------------------------------------------------------------------ Fire: ash, habitat, burning touch, water

    /** A Fire slime away from ash or heat for this long snuffs out (SR2: "if it is anywhere else for too long, it disappears"). */
    public static final int FIRE_SNUFF_TICKS = 2400;
    /** How long a splash of water keeps its flame out. */
    public static final int FIRE_OUT_TICKS = 600;
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> FIRE_BIOMES =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, com.pryuan.mcslime.McSlimeMod.id("has_fire_slime"));

    private static void tickFireLife(BaseSlimeEntity s, ServerLevel level) {
        if (s.isNoAi()) return;
        // water and rain put its flame out
        if (s.isInWaterOrRain() && s.isFireLit()) extinguishFire(s, level);

        // burning touch: food and chicks that touch it burn up, other slimes get scorched and knocked away
        if (s.isFireLit() && every(s, 5)) {
            var box = s.getBoundingBox().inflate(0.15D);
            for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, box)) {
                var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem().getItem());
                var cat = com.pryuan.mcslime.slime.SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath());
                if (cat == null || cat == com.pryuan.mcslime.slime.SlimeDiet.ASH) continue;
                level.sendParticles(ParticleTypes.SMOKE, it.getX(), it.getY() + 0.2, it.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
                level.sendParticles(McSlimeParticles.EMBER.get(), it.getX(), it.getY() + 0.2, it.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
                it.discard();
                s.playSound(McSlimeSounds.SLIME_FIRE_BURN.get(), 0.5F, 0.95F + s.getRandom().nextFloat() * 0.1F);
            }
            for (SRChickenEntity c : level.getEntitiesOfClass(SRChickenEntity.class, box, SRChickenEntity::isBabyChickadoo)) {
                level.sendParticles(ParticleTypes.SMOKE, c.getX(), c.getY() + 0.3, c.getZ(), 8, 0.15, 0.15, 0.15, 0.02);
                c.discard();
                s.playSound(McSlimeSounds.SLIME_FIRE_BURN.get(), 0.5F, 0.95F + s.getRandom().nextFloat() * 0.1F);
            }
            for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, box,
                    o -> o != s && !o.hasSpecies(SlimeSpecies.FIRE))) {
                Vec3 d = o.position().subtract(s.position());
                Vec3 n = new Vec3(d.x, 0, d.z).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(d.x, 0, d.z).normalize();
                o.setDeltaMovement(n.x * 0.7D, 0.45D, n.z * 0.7D);
                o.needsSync = true;
                o.setAgitation(o.getAgitation() + 25);
                o.setExpression(SlimeExpression.AGITATED);
                level.sendParticles(McSlimeParticles.EMBER.get(), o.getX(), o.getY() + 0.4, o.getZ(), 6, 0.2, 0.2, 0.2, 0.03);
            }
        }

        // habitat: ash troughs, the incinerator, lava, magma, fire, or its home biomes; elsewhere it slowly snuffs out
        if (!every(s, 20)) return;
        eatAshLayer(s, level);
        if (fireHasHabitat(s, level)) {
            s.fireHomelessTicks = 0;
            return;
        }
        s.fireHomelessTicks += 20;
        if (s.fireHomelessTicks > FIRE_SNUFF_TICKS / 2) {
            // dimming: sputtering smoke warns the rancher
            level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + 0.6, s.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
            if (s.getHunger() < 60) s.setHunger(60);
        }
        if (s.fireHomelessTicks >= FIRE_SNUFF_TICKS) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, s.getX(), s.getY() + 0.4, s.getZ(), 14, 0.3, 0.3, 0.3, 0.03);
            s.playSound(McSlimeSounds.SLIME_FIRE_SNUFF.get(), 1.0F, 0.9F);
            Player p = level.getNearestPlayer(s, 24.0D);
            if (p != null) p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.fire_snuffed"));
            // it leaves a little heap of ash where it went out
            int heap = s instanceof LargoSlimeEntity ? 3 : 2;
            for (int i = 0; i < heap; i++)
                com.pryuan.mcslime.block.AshLayerBlock.addLayer(level, s.blockPosition(), com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get());
            s.discard();
        }
    }

    /** A hungry ash-eater eats from the Ash Layer block near its feet: one layer per bite, with a puff of ash. */
    private static void eatAshLayer(BaseSlimeEntity s, ServerLevel level) {
        if (s.getSpecies().getDiet() != com.pryuan.mcslime.slime.SlimeDiet.ASH || !s.isHungry()) return;
        // 焚化爐地板上堆的灰燼（餘燼地板上的灰燼層）：站在裡面就吃，每次吃掉一層
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, s.getX(), s.getY(), s.getZ());
        if (zone != null) {
            BlockPos c = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorPos(level, zone);
            if (level.getBlockEntity(c) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib && ib.getAshStored() > 0
                    && s.feedItem(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.ASH.get()), null)) {
                ib.takeAsh(com.pryuan.mcslime.block.IncineratorBlockEntity.ASH_PER_LAYER);
                level.sendParticles(ParticleTypes.ASH, s.getX(), s.getY() + 0.2, s.getZ(), 14, 0.3, 0.08, 0.3, 0.0);
                level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + 0.4, s.getZ(), 4, 0.15, 0.1, 0.15, 0.01);
                s.playSound(SoundEvents.SAND_BREAK, 0.6F, 1.1F);
                return;
            }
            return;   // inside the incinerator space only the floor store is eaten (its blocks are drawn from it)
        }
        var layerBlock = com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get();
        BlockPos o = s.blockPosition(), best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, -1, -2), o.offset(2, 0, 2))) {
            if (!level.getBlockState(p).is(layerBlock)) continue;
            double d = p.distToCenterSqr(s.getX(), s.getY(), s.getZ());
            if (d < bd) { bd = d; best = p.immutable(); }
        }
        if (best == null || !s.feedItem(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.ASH.get()), null)) return;
        BlockState st = level.getBlockState(best);
        int n = st.getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS);
        if (n <= 1) level.setBlock(best, Blocks.AIR.defaultBlockState(), 3);
        else level.setBlock(best, st.setValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS, n - 1), 3);
        double h = (n - 1) / 16.0D;
        level.sendParticles(ParticleTypes.ASH, best.getX() + 0.5, best.getY() + h + 0.1, best.getZ() + 0.5, 14, 0.3, 0.08, 0.3, 0.0);
        level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + 0.4, s.getZ(), 4, 0.15, 0.1, 0.15, 0.01);
        s.playSound(SoundEvents.SAND_BREAK, 0.6F, 1.1F);
    }

    public static boolean fireHasHabitat(BaseSlimeEntity s, ServerLevel level) {
        if (level.dimension() == Level.NETHER) return true;
        BlockPos o = s.blockPosition();
        if (level.getBiome(o).is(FIRE_BIOMES)) return true;
        if (com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, s.getX(), s.getY(), s.getZ()) != null) return true;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-3, -2, -3), o.offset(3, 1, 3))) {
            BlockState st = level.getBlockState(p);
            if (st.is(com.pryuan.mcslime.registry.McSlimeBlocks.INCINERATOR.get())
                    || st.is(com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get())
                    || st.is(Blocks.LAVA) || st.is(Blocks.MAGMA_BLOCK) || st.is(BlockTags.FIRE)
                    || (st.is(BlockTags.CAMPFIRES) && st.getValue(net.minecraft.world.level.block.CampfireBlock.LIT))) return true;
        }
        return false;
    }

    /** Water douses its flame for {@link #FIRE_OUT_TICKS}: it stops burning things and looks like a dull red blob. */
    public static void extinguishFire(BaseSlimeEntity s, ServerLevel level) {
        boolean wasLit = s.isFireLit();
        s.setFireOutTicks(FIRE_OUT_TICKS);
        if (wasLit) {
            s.playSound(McSlimeSounds.SLIME_FIRE_SNUFF.get(), 0.8F, 1.2F);
            s.playSound(SoundEvents.FIRE_EXTINGUISH, 0.6F, 1.3F);
            level.sendParticles(ParticleTypes.CLOUD, s.getX(), s.getY() + 0.6, s.getZ(), 10, 0.3, 0.25, 0.3, 0.02);
        }
    }

    // ------------------------------------------------------------------ Gold & Lucky (rare wild slimes)

    /** How far a rare slime can spot a rancher (SR2: 25 units in its field of view). */
    private static final double RARE_SIGHT = 16.0D;

    private static void tickRareWild(BaseSlimeEntity s, ServerLevel level) {
        if (s.isNoAi()) return;
        boolean gold = s.getSpecies() == SlimeSpecies.GOLD;
        // ambient: Gold sparkles, Lucky's coins jingle
        if (every(s, 70)) {
            if (gold) s.playSound(McSlimeSounds.SLIME_GOLD_SPARKLE.get(), 0.8F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            else s.playSound(McSlimeSounds.SLIME_LUCKY_AMBIENT.get(), 0.8F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        }
        if (gold && s.goldStruckCooldown <= 0 && every(s, 2)) goldTouchItems(s, level);

        if (s.rareSpottedTicks > 0) {
            Player p = level.getNearestPlayer(s, 32.0D);
            if (gold) {
                // Gold: dashes away from the rancher in quick hops
                if (p != null && s.onGround()) {
                    Vec3 away = s.position().subtract(p.position());
                    Vec3 n = new Vec3(away.x, 0.0D, away.z).normalize();
                    s.setDeltaMovement(n.x * 0.55D, 0.36D, n.z * 0.55D);
                    s.needsSync = true;
                }
            } else {
                // Lucky: freezes on the spot, staring back
                Vec3 v = s.getDeltaMovement();
                s.setDeltaMovement(0.0D, Math.min(0.0D, v.y), 0.0D);
                if (p != null) s.getLookControl().setLookAt(p, 40.0F, 40.0F);
            }
            if (--s.rareSpottedTicks == 0) rarePoof(s, level);
            return;
        }
        if (!every(s, 5) || s.isAuraAsleep()) return;
        Player p = level.getNearestPlayer(s, RARE_SIGHT);
        if (p == null || p.isSpectator() || (p.isCreative() && p.isShiftKeyDown())) return;
        if (!s.onGround() || !s.hasLineOfSight(p)) return;
        Vec3 look = s.getViewVector(1.0F);
        Vec3 to = p.getEyePosition().subtract(s.getEyePosition()).normalize();
        if (look.dot(to) < 0.25D && s.distanceTo(p) > 4.0D) return;   // only sees what's in front of it (or right next to it)
        rareSpotted(s, level);
    }

    /** The rare slime has noticed a rancher: Gold yelps and runs, Lucky freezes; both vanish soon after. */
    public static void rareSpotted(BaseSlimeEntity s, ServerLevel level) {
        if (s.rareSpottedTicks > 0) return;
        boolean gold = s.getSpecies() == SlimeSpecies.GOLD;
        s.rareSpottedTicks = gold ? 90 : 60;
        s.setExpression(SlimeExpression.SURPRISED);
        s.playSound(McSlimeSounds.SLIME_ALARM.get(), 1.0F, gold ? 1.1F : 1.0F);
        // they can't be vacuumed, so meeting one is what unlocks its Slimepedia page
        Player p = level.getNearestPlayer(s, 32.0D);
        if (p != null) com.pryuan.mcslime.item.VacpackItem.unlockSlimepedia(p, "slime_" + s.getSpecies().getId());
    }

    private static void rarePoof(BaseSlimeEntity s, ServerLevel level) {
        boolean gold = s.getSpecies() == SlimeSpecies.GOLD;
        level.sendParticles(ParticleTypes.POOF, s.getX(), s.getY() + 0.4D, s.getZ(), 16, 0.3, 0.3, 0.3, 0.04);
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), s.getX(), s.getY() + 0.5D, s.getZ(), 10, 0.4, 0.4, 0.4, 0.02);
        s.playSound(McSlimeSounds.RARE_SLIME_POOF.get(), 1.0F, gold ? 1.15F : 1.0F);
        s.discard();
    }

    /** Gold: an item (thrown, shot from the vacpack, or handed over) strikes it: out pops a Gold Plort. */
    public static void goldStruck(BaseSlimeEntity s, ServerLevel level) {
        s.goldStruckCooldown = 12;
        s.spitGoldPlort();
        s.playSound(McSlimeSounds.SLIME_GOLD_SPARKLE.get(), 1.0F, 1.1F);
        s.playSound(McSlimeSounds.SLIME_PLORT_POP.get(), 0.9F, 1.0F);
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), s.getX(), s.getY() + 0.5D, s.getZ(), 12, 0.35, 0.35, 0.35, 0.03);
        rareSpotted(s, level);
    }

    /** Gold: food, chickens' feathers-and-all or plorts lying around bump into it and get turned into a Gold Plort. */
    private static void goldTouchItems(BaseSlimeEntity s, ServerLevel level) {
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(0.2D))) {
            var stack = it.getItem();
            if (stack.isEmpty() || stack.is(com.pryuan.mcslime.registry.McSlimeItems.GOLD_PLORT.get())) continue;
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            boolean plort = com.pryuan.mcslime.McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_plort");
            boolean food = com.pryuan.mcslime.slime.SlimeFoodRegistry.isSlimeEdibleItem(com.pryuan.mcslime.slime.SlimeDiet.OMNIVORE,
                    key.getNamespace(), key.getPath());
            if (!plort && !food) continue;
            stack.shrink(1);
            if (stack.isEmpty()) it.discard();
            goldStruck(s, level);
            return;
        }
    }

    /** Lucky: each meal makes it burst into emeralds and shoot into the air (SR2: 2-3 coins, then double, then 6). */
    public static void luckyCoinBurst(BaseSlimeEntity s, ServerLevel level) {
        int feeds = ++s.luckyFeeds;
        var r = level.getRandom();
        int coins = feeds == 1 ? 2 + r.nextInt(2) : feeds == 2 ? 2 * (2 + r.nextInt(2)) : 6;
        int emeralds = coins * LUCKY_EMERALDS_PER_COIN;
        s.setDeltaMovement(s.getDeltaMovement().x * 0.3D, 0.95D, s.getDeltaMovement().z * 0.3D);
        s.needsSync = true;
        s.playSound(McSlimeSounds.SLIME_LUCKY_COINS.get(), 1.0F, 0.95F + r.nextFloat() * 0.1F);
        var emeraldFx = new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,
                net.minecraft.world.item.Items.EMERALD);
        level.sendParticles(emeraldFx, s.getX(), s.getY() + 0.6D, s.getZ(), 10 + coins * 3, 0.35, 0.4, 0.35, 0.22);
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), s.getX(), s.getY() + 0.6D, s.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
        Player p = level.getNearestPlayer(s, 32.0D);
        if (p instanceof net.minecraft.server.level.ServerPlayer sp && !sp.isSpectator()) {
            // SR2 awards the newbucks straight to the rancher; here they go into the Emerald Pouch
            sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).deposit(emeralds);
            sp.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.lucky_coins", emeralds));
        } else {
            net.minecraft.world.Containers.dropItemStack(level, s.getX(), s.getY() + 0.6D, s.getZ(),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, Math.min(64, emeralds)));
        }
        s.lastLuckyEmeralds = emeralds;
    }

    /** One SR2 coin is 50 newbucks; plort prices here are newbucks / 5, so a coin is 10 emeralds. */
    public static final int LUCKY_EMERALDS_PER_COIN = 10;

    /** SR2 Hyper: restless dashes -- bursts of speed and bounce in random directions, bouncing off walls. */
    private static void hyperDash(BaseSlimeEntity s, ServerLevel level) {
        if (s.isAuraAsleep() || !s.onGround() || s.isInWater() || s.hyperChargeTicks > 0 || s.hyperFlightTicks > 0) return;
        if (level.getRandom().nextFloat() > 0.6F) return;
        double ang = level.getRandom().nextDouble() * Math.PI * 2.0D;
        s.setDeltaMovement(Math.cos(ang) * 0.55D, 0.38D, Math.sin(ang) * 0.55D);
        s.needsSync = true;
        level.sendParticles(McSlimeParticles.GLOW.get(), s.getX(), s.getY() + 0.2, s.getZ(), 4, 0.25, 0.1, 0.25, 0.03);
    }

    public static final int HYPER_CHARGE = 14;

    /**
     * Hyper "shooting through the air": now and then it trembles and crackles for a moment, then rockets off
     * a few blocks in a short fast dash trailing electric sparks, and lands in a burst. Slimes nearby stop and watch it go.
     */
    private static void tickHyperLaunch(BaseSlimeEntity s, ServerLevel level) {
        if (s.hyperChargeTicks > 0) {
            s.hyperChargeTicks--;
            // hovers in the air while it charges (SR2 wiki: "hover in the air for a short time and charge up")
            s.setDeltaMovement(0.0D, s.hyperChargeTicks > HYPER_CHARGE - 4 ? 0.14D : 0.0D, 0.0D);
            s.needsSync = true;
            if (s.hyperChargeTicks % 3 == 0) {
                level.sendParticles(McSlimeParticles.SPARK.get(), s.getX(), s.getY() + 0.3 * s.getScale(), s.getZ(),
                        3, 0.35 * s.getScale(), 0.25 * s.getScale(), 0.35 * s.getScale(), 0.05);
            }
            if (s.hyperChargeTicks == 0) hyperLaunch(s, level);
            return;
        }
        if (s.hyperFlightTicks > 0) {
            s.hyperFlightTicks--;
            if (s.onGround() && s.hyperFlightTicks < 36 || s.isInWater() || s.hyperFlightTicks == 0) {
                s.hyperFlightTicks = 0;
                level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_HYPER_LAND);
                level.sendParticles(McSlimeParticles.SPARK.get(), s.getX(), s.getY() + 0.1, s.getZ(), 18, 0.6, 0.15, 0.6, 0.12);
                level.sendParticles(McSlimeParticles.GLOW.get(), s.getX(), s.getY() + 0.1, s.getZ(), 6, 0.5, 0.1, 0.5, 0.03);
                s.playSound(McSlimeSounds.SLIME_HYPER_IMPACT.get(), 0.7F, 0.95F + s.getRandom().nextFloat() * 0.1F);
            }
            return;
        }
        // SR2 wiki: dashes more often when agitated
        boolean agitated = s.getAgitation() >= 50;
        if (every(s, agitated ? 50 : 160) && !s.isAuraAsleep() && s.onGround() && !s.isInWater() && !s.isNoAi()
                && level.getRandom().nextFloat() < (agitated ? 0.85F : 0.50F)) {
            s.hyperChargeTicks = HYPER_CHARGE;
            level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_HYPER_CHARGE);
            s.playSound(McSlimeSounds.SLIME_HYPER_CHARGE.get(), 0.6F, 1.0F);
            s.playSound(McSlimeSounds.SLIME_HYPER_CHARGE_VOICE.get(), 0.55F, 0.95F + s.getRandom().nextFloat() * 0.1F);
        }
    }

    private static void hyperLaunch(BaseSlimeEntity s, ServerLevel level) {
        // pick the clearest of a few random headings so it does not just smack into a wall
        double best = -1, bestAng = 0;
        for (int k = 0; k < 6; k++) {
            double ang = level.getRandom().nextDouble() * Math.PI * 2.0D, free = 0;
            for (int d = 1; d <= 5; d++) {
                net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(s.getX() + Math.cos(ang) * d, s.getY() + 1.5, s.getZ() + Math.sin(ang) * d);
                if (!level.getBlockState(bp).isAir()) break;
                free = d;
            }
            if (free > best) { best = free; bestAng = ang; }
        }
        // SR2 wiki: "a small but fast dash" -> a few blocks, not a long flight
        double speed = 0.62D + level.getRandom().nextDouble() * 0.22D;
        s.setDeltaMovement(Math.cos(bestAng) * speed, 0.30D, Math.sin(bestAng) * speed);
        s.setYRot((float) Math.toDegrees(bestAng) - 90.0F);
        s.yBodyRot = s.getYRot();
        s.needsSync = true;
        s.hyperFlightTicks = 40;
        level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_HYPER_LAUNCH);
        level.sendParticles(McSlimeParticles.SPARK.get(), s.getX(), s.getY() + 0.2, s.getZ(), 14, 0.4, 0.1, 0.4, 0.15);
        s.playSound(McSlimeSounds.SLIME_HYPER_DASH.get(), 0.75F, 1.0F);
        s.playSound(McSlimeSounds.SLIME_HYPER_DASH_VOICE.get(), 0.6F, 0.95F + s.getRandom().nextFloat() * 0.1F);
        // its friends stop and watch it fly
        for (BaseSlimeEntity o : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(10.0D),
                o -> o != s && !o.isNoAi() && !o.isAuraAsleep())) {
            o.hyperWatchTicks = 45 + o.getRandom().nextInt(15);
            o.hyperWatchTarget = s.getId();
            if (o.getRandom().nextBoolean()) o.startSurprised(30); else o.startHappy(50);
        }
    }

    /** Watching a Hyper: stand still and keep turning to face it. */
    private static void watchHyper(BaseSlimeEntity s, ServerLevel level) {
        s.hyperWatchTicks--;
        net.minecraft.world.entity.Entity t = level.getEntity(s.hyperWatchTarget);
        if (t == null || !t.isAlive()) { s.hyperWatchTicks = 0; return; }
        double dx = t.getX() - s.getX(), dz = t.getZ() - s.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx))) - 90.0F;
        s.setYRot(yaw);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
        s.getNavigation().stop();
        Vec3 v = s.getDeltaMovement();
        if (s.onGround()) s.setDeltaMovement(0.0D, v.y, 0.0D);
    }

    /** Client: spark burst where a launched Hyper lands. */
    public static void hyperLandFx(BaseSlimeEntity s) {
        Level level = s.level();
        var r = s.getRandom();
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2 / 16;
            level.addParticle(McSlimeParticles.SPARK.get(), s.getX(), s.getY() + 0.1, s.getZ(), Math.cos(a) * 0.25, 0.05 + r.nextDouble() * 0.08, Math.sin(a) * 0.25);
        }
    }

    private static void portalFx(ServerLevel level, Vec3 at) {
        level.sendParticles(McSlimeParticles.QUANTUM.get(), at.x, at.y, at.z, 10, 0.25, 0.3, 0.25, 0.04);
        level.sendParticles(McSlimeParticles.GLOW.get(), at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.02);
    }

    private static void yolkyEncourageHens(BaseSlimeEntity s, ServerLevel level) {
        List<SRChickenEntity> hens = level.getEntitiesOfClass(SRChickenEntity.class, s.getBoundingBox().inflate(6.0D),
                SRChickenEntity::isHen);
        if (hens.isEmpty()) return;
        SRChickenEntity hen = hens.getFirst();
        hen.boostBreedTimer(200);
        // SR2: a Yolky nearby can make the hen lay a Giant Egg instead (one per area)
        if (hen.getBreed().chick != null && level.getRandom().nextFloat() < 0.08F) {
            net.minecraft.core.BlockPos hp = hen.blockPosition();
            boolean eggNear = net.minecraft.core.BlockPos.betweenClosedStream(hp.offset(-6, -2, -6), hp.offset(6, 2, 6))
                    .anyMatch(p -> level.getBlockState(p).getBlock() instanceof com.pryuan.mcslime.block.GiantEggBlock);
            if (!eggNear && level.getBlockState(hp).isAir() && level.getBlockState(hp.below()).isFaceSturdy(level, hp.below(), net.minecraft.core.Direction.UP)) {
                level.setBlock(hp, com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_EGG.get().defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.GiantEggBlock.VARIANT, com.pryuan.mcslime.block.GiantEggBlock.variantOf(hen.getBreed())), 3);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, hp.getX() + 0.5, hp.getY() + 0.6, hp.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
            }
        }
        s.boostHappyTicks(40);
        s.triggerHappyVoice(0.45F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, hen.getX(), hen.getY() + 0.6, hen.getZ(), 3, 0.25, 0.2, 0.25, 0.02);
    }

    /** Twin: performs a playful mid-air double-hop with a glowing pulse. */
    private static void twinDoubleHop(BaseSlimeEntity s, ServerLevel level) {
        Vec3 v = s.getDeltaMovement();
        if (!s.onGround() && !s.isInWater() && v.y < 0.05D && v.y > -0.15D && s.getRandom().nextFloat() < 0.25F) {
            s.setDeltaMovement(v.x * 1.1D, 0.28D, v.z * 1.1D);
            s.needsSync = true;
            level.broadcastEntityEvent(s, BaseSlimeEntity.EVENT_TWIN_HOP);
            level.sendParticles(McSlimeParticles.GLOW.get(), s.getX(), s.getY() + 0.2, s.getZ(), 5, 0.3, 0.1, 0.3, 0.02);
        }
    }

    /** Sloomber: releases soothing dream clouds that calm nearby agitated slimes. */
    /**
     * SR2 Sleep Aura: other slimes (other Sloombers too) near a Sloomber doze off for a while, which disrupts
     * feeding schedules and plort production. Players holding a Sloomber Plort get drowsy (see McSlimeEvents).
     */
    private static void sloomberDreamCalm(BaseSlimeEntity s, ServerLevel level) {
        if (s.isAuraAsleep()) return;       // a sleeping Sloomber's aura is down too
        for (BaseSlimeEntity other : level.getEntitiesOfClass(BaseSlimeEntity.class, s.getBoundingBox().inflate(5.0D),
                o -> o != s)) {
            other.calmDown(10);
            other.fallAsleepFromAura(200 + level.getRandom().nextInt(100));
        }
        level.sendParticles(McSlimeParticles.DREAM.get(), s.getX(), s.getY() + 0.8, s.getZ(), 5, 0.8, 0.3, 0.8, 0.015);
    }

    /** Pink: cheerfully bounces toward nearby players to say hi. */
    private static void pinkCuriousGreet(BaseSlimeEntity s, ServerLevel level) {
        if (s.isHungry()) return;
        Player pl = level.getNearestPlayer(s, 5.0D);
        if (pl != null && !pl.isSpectator() && s.onGround()) {
            s.boostHappyTicks(30);
            s.setExpression(SlimeExpression.HAPPY);
            s.getNavigation().moveTo(pl, 1.0D);
        }
    }

    // ------------------------------------------------------------------ client ambience
    /** Called every client tick: species ambience + jelly splat on landing. */
    public static void clientTick(BaseSlimeEntity s, boolean justLanded) {
        Level level = s.level();
        var r = s.getRandom();
        double scale = s.getScale();
        double x = s.getX(), y = s.getY(), z = s.getZ();
        double top = y + 0.75D * scale;
        double w = 0.35D * scale;
        if (justLanded) {
            ColorParticleOption goo = ColorParticleOption.create(McSlimeParticles.GOO.get(), s.getSpecies().getOuterColor());
            for (int i = 0; i < 4; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                level.addParticle(goo, x + Math.cos(a) * w, y + 0.1, z + Math.sin(a) * w,
                        Math.cos(a) * 0.08, 0.12 + r.nextDouble() * 0.06, Math.sin(a) * 0.08);
            }
        }
        if (s.isRadiant() && r.nextInt(5) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * 0.9 * scale, y + r.nextDouble() * scale,
                    z + (r.nextDouble() - 0.5) * 0.9 * scale, 0, 0.015, 0);
        }
        if (s.hasSpecies(SlimeSpecies.FIRE) && !s.isFireLit() && r.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x + (r.nextDouble() - 0.5) * w, top, z + (r.nextDouble() - 0.5) * w, 0, 0.02, 0);
        }
        if (s.hasSpecies(SlimeSpecies.FIRE) && s.isFireLit() && r.nextInt(3) == 0) {
            level.addParticle(McSlimeParticles.EMBER.get(), x + (r.nextDouble() - 0.5) * w * 2, top, z + (r.nextDouble() - 0.5) * w * 2,
                    0, 0.03 + r.nextDouble() * 0.02, 0);
        }
        if (s.hasSpecies(SlimeSpecies.BOOM) && r.nextInt(18) == 0) {
            level.addParticle(McSlimeParticles.BOOM_SPARK.get(), x + (r.nextDouble() - 0.5) * w * 2, y + 0.5 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2, (r.nextDouble() - 0.5) * 0.1, 0.1, (r.nextDouble() - 0.5) * 0.1);
        }
        if (s.hasSpecies(SlimeSpecies.RAD) && r.nextInt(6) == 0) {
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(McSlimeParticles.RAD_MOTE.get(), x + Math.cos(a) * w * 1.8, y + r.nextDouble() * scale,
                    z + Math.sin(a) * w * 1.8, 0, 0.01, 0);
        }
        if (s.hasSpecies(SlimeSpecies.CRYSTAL) && r.nextInt(12) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * w * 2.2, y + r.nextDouble() * 0.9 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.2, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.MOSAIC) && r.nextInt(9) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * 1.1 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.TWIN) && r.nextInt(14) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * w * 3, y + 0.4 * scale + r.nextDouble() * 0.6 * scale,
                    z + (r.nextDouble() - 0.5) * w * 3, 0, 0.005, 0);
        }
        if (s.hasSpecies(SlimeSpecies.HYPER)) {
            // restless crackle: sparks fizzing off the whole body, a few trailing streaks when it is moving fast
            if (r.nextInt(3) == 0) {
                level.addParticle(McSlimeParticles.SPARK.get(), x + (r.nextDouble() - 0.5) * w * 2.6, y + 0.1 * scale + r.nextDouble() * 0.8 * scale,
                        z + (r.nextDouble() - 0.5) * w * 2.6, (r.nextDouble() - 0.5) * 0.06, 0.02 + r.nextDouble() * 0.04, (r.nextDouble() - 0.5) * 0.06);
            }
            if (s.getDeltaMovement().horizontalDistanceSqr() > 0.02D && r.nextInt(2) == 0) {
                level.addParticle(McSlimeParticles.GLOW.get(), x, y + 0.35 * scale, z, 0, 0.01, 0);
            }
        }
        if (s.clientHyperFlightTicks > 0 && !s.onGround()) {
            // electric trail while it rockets through the air
            for (int k = 0; k < 3; k++) {
                level.addParticle(McSlimeParticles.SPARK.get(), x + (r.nextDouble() - 0.5) * w, y + (0.2 + r.nextDouble() * 0.5) * scale,
                        z + (r.nextDouble() - 0.5) * w, 0, 0, 0);
            }
            level.addParticle(McSlimeParticles.GLOW.get(), x, y + 0.35 * scale, z, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.SHADOW)) {
            if (false && r.nextInt(10) == 0) {   // 審核 P1「頭上方塊像素團」：WISP 貼圖是 0.2 格的方塊像素煙 → 不噴（使用者 2026-12-19 決定「維持不畫」）
                level.addParticle(McSlimeParticles.WISP.get(), x + (r.nextDouble() - 0.5) * w * 2.2, y + r.nextDouble() * 0.7 * scale,
                        z + (r.nextDouble() - 0.5) * w * 2.2, 0, 0.012, 0);
            }
        }
        if (s.getSpecies() == SlimeSpecies.GOLD && r.nextInt(5) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * 1.0 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0.01, 0);
        }
        if (s.getSpecies() == SlimeSpecies.LUCKY && r.nextInt(18) == 0) {
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + (r.nextDouble() - 0.5) * 0.3 * scale, top + 0.25 * scale,
                    z + (r.nextDouble() - 0.5) * 0.3 * scale, 0, 0.01, 0);
        }
        if (s.hasSpecies(SlimeSpecies.TANGLE) && r.nextInt(45) == 0) {
            level.addParticle(McSlimeParticles.PETAL.get(), x, top + 0.1, z, (r.nextDouble() - 0.5) * 0.05, 0.02, (r.nextDouble() - 0.5) * 0.05);
        }
        // Dervish 腳下的小旋風改成 SlimeSkillVisuals 的半透明漏斗（使用者：散落的方形粒子不像旋風）
        if (s.hasSpecies(SlimeSpecies.QUANTUM) && r.nextInt(10) == 0) {
            level.addParticle(McSlimeParticles.QUANTUM.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.SLOOMBER) && s.getExpression() == SlimeExpression.SLEEPING && r.nextInt(25) == 0) {
            level.addParticle(McSlimeParticles.DREAM.get(), x + 0.2 * scale, top + 0.1, z, 0, 0.012, 0);
        }
        if (s.hasSpecies(SlimeSpecies.SLOOMBER) && r.nextInt(9) == 0) {
            // 審核 P1：0.3～0.5 格的模糊方塊雲粒 → SR2 是身體旁邊零星的小星芒
            double a = r.nextDouble() * Math.PI * 2, rad = w * (1.7D + r.nextDouble() * 0.6D);   // 離身體遠一點，不落在臉上
            level.addParticle(McSlimeParticles.CRYSTAL_GLINT.get(), x + Math.cos(a) * rad, y + (0.25D + r.nextDouble() * 0.6D) * scale, z + Math.sin(a) * rad,
                    0, 0.006, 0);
        }
        if (s.hasSpecies(SlimeSpecies.HONEY) && r.nextInt(30) == 0) {
            level.addParticle(McSlimeParticles.HONEY_DRIP.get(), x + (r.nextDouble() - 0.5) * w * 1.6, y + 0.3 * scale,
                    z + (r.nextDouble() - 0.5) * w * 1.6, 0, 0, 0);
        }
        if (s.hasSpecies(SlimeSpecies.PHOSPHOR) && r.nextInt(level.isDarkOutside() ? 4 : 12) == 0) {
            level.addParticle(McSlimeParticles.GLOW.get(), x + (r.nextDouble() - 0.5) * w * 2.4, y + r.nextDouble() * 1.1 * scale,
                    z + (r.nextDouble() - 0.5) * w * 2.4, 0, 0.01, 0);
        }
    }

    private SlimeAbilities() {}
}
