package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.RadiantSavedData;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.util.Mth;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Core Slime Rancher 2 slime entity supporting:
 * - Strict SR2 dietary rules + 2x favorite food plort drops
 * - Largo transformation on eating a second species' plort
 * - Honey plort sweet aroma attraction
 * - Puddle slime water dependency, shyness cap (3 normal / 4 with Rubber Ducky), & Hydro Bubble land protection
 * - Radiant (★) shiny variant + star sparkles
 * - Never starves to death; deep pet bonding (petting, friendship Lv.1-5, wearable accessories, companion follow + buffs)
 * - Procedural Squash & Stretch hop animation + dynamic facial expressions
 */
public class BaseSlimeEntity extends PathfinderMob implements SlimeHopMoveControl.Hopper, SlimeRoom.Body {
    /** Twin: false = pink form, true = cerulean form (it phases between the two). */
    private static final EntityDataAccessor<Boolean> DATA_TWIN_BLUE =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    /** Fire: ticks its flame stays out after a splash of water (0 = burning). */
    private static final EntityDataAccessor<Integer> DATA_FIRE_OUT =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_SPECIES =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_EXPRESSION =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_RADIANT =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FRIENDSHIP =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_COMPANION =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_HUNGER =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGITATION =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    /** Entity id of the player whose Vacpack is pulling this slime (-1 = none); drives the suction look. */
    /** Food currently being swallowed / digested (shown inside the jelly while it swells). */
    private static final EntityDataAccessor<ItemStack> DATA_GULP_ITEM =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Eating sequence length (ticks): gulp 0-7, swell 7-24, spit at {@link #GULP_SPIT_AT}, settle until the end. */
    public static final int GULP_TOTAL = 34;
    public static final int GULP_SPIT_AT = 25;
    private int gulpAge = -1;
    private int gulpPlorts = 0;
    /** The food being digested was unstable (a Prisma Disruption): its plorts come out unstable. */
    private boolean gulpUnstable;
    /** Client: tickCount when the current gulp started (-1 = none). */
    public int clientGulpStart = -1;
    private static final EntityDataAccessor<Integer> DATA_VAC_PULLER =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    /** Ringtail: 0..PETRIFY_MAX, how far the sunlight stiffening has got (fully stone at PETRIFY_MAX). */
    private static final EntityDataAccessor<Boolean> DATA_DAZED =   // for the stars round its head; sent only when it changes
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PETRIFY_PROG =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    public static final int PETRIFY_MAX = 70;
    private static final EntityDataAccessor<Boolean> DATA_PETRIFIED =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);
    /** Tangle: the pod on its flower (0 = none, 1 = fruit, 2 = veggie, 3 = meat / a chick). */
    private static final EntityDataAccessor<Integer> DATA_TANGLE_BUD =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    /** Which mod fruit / veggie is in the pod (index into SlimeAbilities.TANGLE_FRUITS / TANGLE_VEGGIES). */
    private static final EntityDataAccessor<Integer> DATA_TANGLE_POD =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    /** Tangle 藤蔓抓取中的目標實體 id（-1 = 沒有）。客戶端用它畫從目標底下長出來的藤蔓。 */
    private static final EntityDataAccessor<Integer> DATA_TANGLE_GRAB =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.INT);
    /** Largo gone feral (SR2): growls, lunges at ranchers, only food calms it down. */
    private static final EntityDataAccessor<Boolean> DATA_FERAL =
            SynchedEntityData.defineId(BaseSlimeEntity.class, EntityDataSerializers.BOOLEAN);

    public static final byte EVENT_ANTICIPATE = 64;
    public static final byte EVENT_DERVISH_TORNADO = 65;
    public static final byte EVENT_BOOM_PULSE = 66;
    public static final byte EVENT_ROCK_ROLL = 67;
    public static final byte EVENT_ANGLER_FLASH = 68;
    public static final byte EVENT_TANGLE_VINE = 69;
    public static final byte EVENT_TABBY_BOOP = 70;
    public static final byte EVENT_SABER_ROAR = 71;
    public static final byte EVENT_TWIN_HOP = 72;
    public static final byte EVENT_FLUTTER_CALM = 73;
    public static final byte EVENT_HYPER_CHARGE = 74;
    public static final byte EVENT_HYPER_LAUNCH = 75;
    public static final byte EVENT_HYPER_LAND = 76;
    /** Boom 快爆炸了（爆炸前 BOOM_CHARGE_TICKS tick 送出）：客戶端裂紋漸亮、閃爍。 */
    public static final byte EVENT_BOOM_CHARGE = 77;
    public static final int BOOM_CHARGE_TICKS = 30;
    /** 史萊姆嚇一跳（附近爆炸、被 Boom 炸到）：客戶端顯示震驚臉。 */
    public static final byte EVENT_SLIME_SHOCK = 78;
    /** Client-only hook populated by McSlimeClient to start spatial Dervish cyclone audio safely. */
    public static java.util.function.Consumer<BaseSlimeEntity> CLIENT_DERVISH_SOUND = s -> {};
    /** Client-only skill animation countdown timers (ticks remaining; decremented in client tick). */
    public int clientDervishTicks = 0;
    public int clientBoomTicks = 0;
    public int clientBoomChargeTicks = 0;   // 使用者「只有要爆炸時才會特別亮」：爆炸前倒數
    public int clientShockTicks = 0;        // 震驚臉倒數（EVENT_SLIME_SHOCK）
    public int clientPostBoomTicks = 0;     // 爆炸後：身體焦黑＋大圓眼小 O 嘴（SR2 face_default_postBoom）
    public int clientRockRollTicks = 0;
    public int clientStarsSeen = -99;       // tickCount when the stars of a daze were last there
    public int clientAnglerFlashTicks = 0;
    public int clientTangleVineTicks = 0;
    /** Tangle 藤蔓抓取（伺服器）：進行到第幾 tick、搬運要幾 tick、冷卻、藤蔓的根（目標原本站的地面）。 */
    public int tangleGrabT = 0, tangleCarryTicks = 0, tangleGrabCooldown = 0;
    @Nullable public Vec3 tangleGrabRoot = null, tangleGrabLastSet = null;
    /** Tangle 藤蔓抓取（客戶端）：目前畫的目標、從開始過了幾 tick、收回剩幾 tick、根和最後的藤蔓尖。 */
    public int clientTangleGrabId = -1, clientTangleGrabTicks = 0, clientTangleRetract = 0;
    @Nullable public Vec3 clientTangleRoot = null, clientTangleLastTip = null;
    public int clientTabbyWiggleTicks = 0;
    public int clientSaberRoarTicks = 0;
    public int clientTwinHopTicks = 0;
    public int clientFlutterCalmTicks = 0;
    public int clientHyperChargeTicks = 0;
    public int clientHyperFlightTicks = 0;
    /** Hyper launch (server): wind-up ticks left, then ticks of flight left. */
    public int hyperChargeTicks = 0;
    public int hyperFlightTicks = 0;
    /** A slime watching a Hyper shoot past: ticks left and the Hyper's entity id. */
    public int hyperWatchTicks = 0;
    public int hyperWatchTarget = -1;
    public void startSurprised(int ticks) { this.vacSurprisedTicks = Math.max(this.vacSurprisedTicks, ticks); }
    public void startHappy(int ticks) { this.happyTicks = Math.max(this.happyTicks, ticks); }
    /** What this slime is in the middle of: dazed, soaked, dashing, rolling, pouncing... (server side, see {@link SlimeBehaviours}). */
    public final SlimeBehaviours.State behaviour = new SlimeBehaviours.State();

    // Client-side squash-and-stretch animation fields
    public float squish = 0.0F;
    public float oSquish = 0.0F;
    public float targetSquish = 0.0F;
    public int clientAnticipateSeq = 0;
    private boolean wasOnGroundLastTick = false;
    private boolean wasPetrifiedLastTick = false;

    // Gameplay timers
    protected int hopCooldown = 25;
    /** Winged slimes: > 0 = hovering for this many more ticks; < 0 = resting on the ground for -n more ticks. */
    protected int flightTicks = -100;
    private float flightPhase = 0F;
    private Vec3 flightDrift = Vec3.ZERO;
    private double flightAlt = 1.5D;
    protected int hungerTimer = 0;
    protected int eatCooldown = 0;
    protected int petCooldown = 0;
    protected int vacSurprisedTicks = 0;
    protected int vacPullTicks = 0;
    private int vacHandsTicks = 0;
    protected int agitatedTicks = 0;
    protected int happyTicks = 0;
    protected int happyVoiceCooldown = 0;
    protected int toyPlayCooldown = 0;
    protected int puddlePlortTimer = 0;
    protected int outOfWaterTicks = 0;
    protected int friendshipPoints = 0;
    @Nullable
    protected UUID ownerUuid;

    /** Hop movement state (see SlimeHopMoveControl): where the slime wants to hop, how eagerly. */
    @Nullable
    protected Vec3 hopTarget;
    protected double hopSpeed = 1.0D;
    protected boolean chasingFood = false;

    public BaseSlimeEntity(EntityType<? extends BaseSlimeEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.moveControl = new SlimeHopMoveControl(this, this);
        this.refreshDimensions();   // a default SCALE never counts as changed: without this the hitbox keeps the EntityType's bare size
    }

    private boolean cramped;
    @Override public boolean cramped() { return cramped; }
    @Override public void setCramped(boolean cramped) { this.cramped = cramped; }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var d = super.getDefaultDimensions(pose);
        return cramped ? d.scale(1.0F / getScale()) : d;   // getDimensions multiplies by the scale: this leaves the bare size
    }

    @Override
    public void setHopTarget(@Nullable Vec3 target, double speed) {
        this.hopTarget = target;
        this.hopSpeed = speed;
    }

    /** Liquid slimes (Puddle, Fire, Yolky) don't hop on land: they ooze along the ground like a snail. */
    public boolean isLiquid() {
        return getSpecies() == SlimeSpecies.PUDDLE || getSpecies() == SlimeSpecies.FIRE || getSpecies() == SlimeSpecies.YOLKY;
    }

    private int glideTicks = 0, glideRest = 30, glideClimbCooldown = 0, glideClimbTicks = 0;
    private Vec3 glideDir = Vec3.ZERO;

    /**
     * Snail-like crawl: a steady slow slide (about 1 block/s, 1.8 when eager) toward the move target, or, idle, short
     * wanders of 1.5-4 s with rests in between. Only a ledge in the way gets a small hop; the renderer stretches the
     * body along its heading while it moves (see SlimeBodyRenderer).
     */
    protected void tickGlide(ServerLevel level) {
        if (glideClimbCooldown > 0) glideClimbCooldown--;
        boolean eager = chasingFood || getAgitation() >= 50 || hopSpeed > 1.05D;
        Vec3 dir = null;
        if (hopTarget != null) {
            Vec3 d = new Vec3(hopTarget.x - getX(), 0.0D, hopTarget.z - getZ());
            if (d.lengthSqr() > 0.04D) dir = d.normalize();
        }
        if (dir == null) {
            if (glideTicks > 0) {
                glideTicks--;
                dir = glideDir;
            } else if (--glideRest <= 0) {
                double a = random.nextDouble() * Math.PI * 2;
                glideDir = new Vec3(Math.cos(a), 0, Math.sin(a));
                glideTicks = 30 + random.nextInt(50);
                glideRest = 40 + random.nextInt(100);
            }
        } else {
            glideDir = dir;
        }
        Vec3 v = this.getDeltaMovement();
        // a ledge in the way: crawl up it (a steady slow rise while pressed against it) instead of hopping over
        if (dir != null && glideClimbTicks > 0 && blockAhead(dir)) {
            glideClimbTicks--;
            double speed = eager ? 0.07D : 0.045D;
            this.setDeltaMovement(dir.x * speed, 0.2D, dir.z * speed);
            this.needsSync = true;
            return;
        }
        glideClimbTicks = 0;
        if (dir != null && this.onGround()) {
            double speed = eager ? 0.09D : 0.055D;
            double vy = v.y;
            if (blockAhead(dir)) glideClimbTicks = 14;
            this.setDeltaMovement(dir.x * speed, vy, dir.z * speed);
            float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
            this.setYRot(Mth.rotLerp(0.15F, this.getYRot(), yaw));
            this.yBodyRot = this.getYRot();
            this.needsSync = true;
        } else if (this.onGround()) {
            this.setDeltaMovement(v.x * 0.5D, v.y, v.z * 0.5D);
        }
    }

    /** True for this slime's species, or either half of a Largo. */
    public boolean hasSpecies(SlimeSpecies species) {
        return getSpecies() == species;
    }

    /** Slimes are bouncy: no fall damage, but heavy landings splat! */
    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        if (!this.level().isClientSide() && fallDistance > 1.8D) {
            float vol = Math.min(0.85F, 0.35F + (float) (fallDistance * 0.08D));
            SoundEvent splat = (this instanceof LargoSlimeEntity)
                    ? McSlimeSounds.SLIME_SPLAT_HEAVY.get()
                    : (hasSpecies(SlimeSpecies.SHADOW) ? McSlimeSounds.SLIME_SHADOW_SPLAT.get() : McSlimeSounds.SLIME_SPLAT.get());
            playSound(splat, vol, 0.94F + random.nextFloat() * 0.12F);
        }
        return false;
    }

    @Override
    public boolean fireImmune() {
        return hasSpecies(SlimeSpecies.FIRE) || super.fireImmune();
    }

    protected boolean hasWings() {
        return hasSpecies(SlimeSpecies.PHOSPHOR) || hasSpecies(SlimeSpecies.BATTY) || hasSpecies(SlimeSpecies.FLUTTER);
    }

    /** Hop speeds: v = 0.34 peaks at ~0.85 blocks; v = 0.43 at ~1.3 blocks (clears one block). */
    protected static final double HOP_VY = 0.336D, CLIMB_VY = 0.43D;

    /**
     * One hop (turn already done by the move control). Normal hops are ~0.85 blocks high; only when a block
     * is in the way does the slime jump high enough to get on top of it. Idle slimes mostly bounce in place;
     * when going somewhere they hop forward. Winged slimes still flutter high (corral walls), Cotton a bit
     * higher than the rest, Puddle bobs in water.
     */
    protected void performSlimeHop() {
        boolean eager = chasingFood || getAgitation() >= 50 || hopSpeed > 1.05D;
        Vec3 dir = null;
        double len = 0.0D;
        if (hopTarget != null) {
            Vec3 d = new Vec3(hopTarget.x - getX(), 0.0D, hopTarget.z - getZ());
            len = d.length();
            if (len > 0.05D) dir = d.scale(1.0D / len);
        }
        // idle: a playful random hop -- direction mostly ahead (sometimes a turn), style picked at random
        double idleVy = -1, idleDash = 0;
        if (!eager) {
            float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
            double turn = random.nextFloat() < 0.75F ? (random.nextDouble() - 0.5D) * 2.1D : (random.nextDouble() - 0.5D) * 4.2D;
            Vec3 fwd = dir != null && random.nextFloat() < 0.6F ? dir
                    : new Vec3(-Mth.sin(yawRad), 0, Mth.cos(yawRad));
            double c = Math.cos(turn), sn = Math.sin(turn);
            dir = new Vec3(fwd.x * c - fwd.z * sn, 0, fwd.x * sn + fwd.z * c).normalize();
            float r = random.nextFloat();
            if (r < 0.30F)      { idleVy = 0.30D; idleDash = 0.10D; }   // small bounce   ~0.7 high, 0.6 far
            else if (r < 0.65F) { idleVy = 0.36D; idleDash = 0.18D; }   // normal hop     ~1.0 high, 1.2 far
            else if (r < 0.80F) { idleVy = 0.46D; idleDash = 0.08D; }   // high hop       ~1.5 high, 0.6 far
            else if (r < 0.95F) { idleVy = 0.38D; idleDash = 0.42D; }   // long leap      ~1.1 high, 3 far
            else                { idleVy = 0.46D; idleDash = 0.32D; }   // big leap       ~1.5 high, 2.5 far
            idleVy += random.nextDouble() * 0.01D;
            idleDash *= 1.8D;   // the launch tick still counts as on-ground (ground friction ~x0.55): compensate
            float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
        }
        boolean climb = dir != null && blockAhead(dir);

        double vy;
        if (hasSpecies(SlimeSpecies.PUDDLE) && this.isInWater()) {
            vy = 0.18D;
        } else if (climb) {
            vy = Math.max(CLIMB_VY + random.nextDouble() * 0.02D, idleVy);
        } else if (idleVy > 0) {
            vy = idleVy;                                     // capped at ~1.5 blocks (basic 2-block walls hold)
        } else if (hasSpecies(SlimeSpecies.COTTON)) {
            vy = 0.37D + random.nextDouble() * 0.02D;       // ~1 block
        } else {
            vy = HOP_VY + random.nextDouble() * 0.008D;     // ~0.84-0.87 blocks
        }
        double hx = 0.0D, hz = 0.0D;
        if (dir != null) {
            double dash = eager
                    ? Math.min(len * 0.16D, (0.24D + random.nextDouble() * 0.06D) * Math.min(1.4D, hopSpeed))
                    : idleDash;
            hx = dir.x * dash;
            hz = dir.z * dash;
        }
        this.setDeltaMovement(hx, vy, hz);
        this.needsSync = true;
        SoundEvent bounceSfx;
        if (this instanceof LargoSlimeEntity) bounceSfx = McSlimeSounds.LARGO_BOUNCE.get();
        else if (hasSpecies(SlimeSpecies.BATTY)) bounceSfx = McSlimeSounds.SLIME_BATTY_BOUNCE.get();
        else if (hasSpecies(SlimeSpecies.FLUTTER)) bounceSfx = McSlimeSounds.SLIME_FLUTTER_BOUNCE.get();
        else if (hasSpecies(SlimeSpecies.SHADOW)) bounceSfx = McSlimeSounds.SLIME_SHADOW_BOUNCE.get();
        else bounceSfx = McSlimeSounds.SLIME_BOUNCE.get();
        playSound(bounceSfx, 0.55F, 0.95F + random.nextFloat() * 0.12F);
        if (hasSpecies(SlimeSpecies.COTTON) && vy >= 0.37D && random.nextFloat() < 0.35F) {
            playSound(McSlimeSounds.SLIME_COTTON_HIGHJUMP.get(), 0.45F, 0.96F + random.nextFloat() * 0.08F);
        } else if (vy >= 0.42D && !(this instanceof LargoSlimeEntity) && random.nextFloat() < 0.15F) {
            playSound(McSlimeSounds.SLIME_JUMP.get(), 0.4F, 0.95F + random.nextFloat() * 0.1F);
        }
        playHappySpeciesVoice(0.03F);
    }

    /** A solid block right in front at foot level (with room above it), so the next hop has to climb. */
    protected boolean blockAhead(Vec3 dir) {
        double reach = getBbWidth() * 0.5D + 0.7D;   // starts the climb a little earlier
        net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(getX() + dir.x * reach, getY() + 0.1D, getZ() + dir.z * reach);
        net.minecraft.world.level.Level lv = this.level();
        var ahead = lv.getBlockState(feet).getCollisionShape(lv, feet);
        if (ahead.isEmpty()) return this.horizontalCollision;
        // low things (ash layers, slabs, carpets...) are just walked over by the normal step-up: no climb, no hop
        if (feet.getY() + ahead.max(net.minecraft.core.Direction.Axis.Y) - getY() <= 0.6D) return false;
        net.minecraft.core.BlockPos above = feet.above();
        return lv.getBlockState(above).getCollisionShape(lv, above).isEmpty();
    }

    /** Ticks until the next hop: 10-32, sooner when agitated or chasing food. */
    protected int nextHopDelay() {
        boolean eager = chasingFood || getAgitation() >= 50 || hopTarget != null && hopSpeed > 1.05D;
        if (eager) return 10 + random.nextInt(9);
        if (random.nextFloat() < 0.2F) return 4 + random.nextInt(3);       // quick little double / triple hops
        return 12 + random.nextInt(13);                                     // 0.6-1.2 s between idle hops
    }

    public static AttributeSupplier.Builder createSlimeAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .add(Attributes.SCALE, BODY_SCALE);   // 整體放大（畫面和碰撞箱一起；使用者：大小可以變大、碰撞箱也跟著變大）
    }

    /** 一般史萊姆的大小倍率；Largo、Gordo 的 SCALE 也乘上它。 */
    public static final double BODY_SCALE = 1.25D;

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIES, SlimeSpecies.PINK.getId());
        builder.define(DATA_TWIN_BLUE, false);
        builder.define(DATA_FIRE_OUT, 0);
        builder.define(DATA_EXPRESSION, (byte) SlimeExpression.NEUTRAL.ordinal());
        builder.define(DATA_RADIANT, false);
        builder.define(DATA_FRIENDSHIP, 1);
        builder.define(DATA_COMPANION, false);
        builder.define(DATA_HUNGER, 20);      // 0 (full) .. 100 (very hungry)
        builder.define(DATA_AGITATION, 0);    // 0 (calm) .. 100 (very agitated)
        builder.define(DATA_VAC_PULLER, -1);
        builder.define(DATA_GULP_ITEM, ItemStack.EMPTY);
        builder.define(DATA_PETRIFIED, false);
        builder.define(DATA_PETRIFY_PROG, 0);
        builder.define(DATA_DAZED, false);
        builder.define(DATA_TANGLE_BUD, 0);
        builder.define(DATA_TANGLE_POD, 0);
        builder.define(DATA_TANGLE_GRAB, -1);
        builder.define(DATA_FERAL, false);
    }

    public int getTangleBud() { return entityData.get(DATA_TANGLE_BUD); }
    /** Setting a fruit or veggie pod also picks which one grows in it. */
    public void setTangleBud(int kind) {
        int k = Math.max(0, Math.min(3, kind));
        if (k != getTangleBud() && (k == 1 || k == 2)) {
            String[] pool = k == 1 ? SlimeAbilities.TANGLE_FRUITS : SlimeAbilities.TANGLE_VEGGIES;
            entityData.set(DATA_TANGLE_POD, random.nextInt(pool.length));
        }
        entityData.set(DATA_TANGLE_BUD, k);
    }
    public int getTanglePod() { return entityData.get(DATA_TANGLE_POD); }
    public int getTangleGrab() { return entityData.get(DATA_TANGLE_GRAB); }

    /** Tangle 被移除或卸載時放開抓著的目標。 */
    @Override
    public void onRemoval(Entity.RemovalReason reason) {
        if (!this.level().isClientSide() && getTangleGrab() >= 0) SlimeAbilities.tangleDrop(this);
        super.onRemoval(reason);
    }
    public void setTangleGrab(int id) { entityData.set(DATA_TANGLE_GRAB, id); }

    /** The mod item growing in the pod, or EMPTY for no pod / a chick pod. */
    public ItemStack getTanglePodItem() {
        int k = getTangleBud();
        if (k != 1 && k != 2) return ItemStack.EMPTY;
        String[] pool = k == 1 ? SlimeAbilities.TANGLE_FRUITS : SlimeAbilities.TANGLE_VEGGIES;
        return new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(pool[Math.floorMod(getTanglePod(), pool.length)])));
    }
    public boolean isFeral() { return entityData.get(DATA_FERAL); }
    public void setFeral(boolean feral) { entityData.set(DATA_FERAL, feral); }

    /** Crystal: ticks left before it grows spikes again after a soaking (SR2: water stops the crystal growth). */
    public int crystalPauseTicks = 0;
    /** Phosphor: ticks spent in direct sunlight (it evaporates at {@link SlimeAbilities#PHOSPHOR_SUN_LIMIT}). */
    public int sunTicks = 0;
    /** Tangle: how long it has been content (a pod grows at {@link SlimeAbilities#TANGLE_BUD_TICKS}). */
    public int tangleContentTicks = 0;
    /** Feral Largo: ticks of calm left after being fed (Hunter Largos turn feral again when it runs out). */
    public int feralCalmTicks = 0;

    /** Tangle: the pod pops off its flower as food (fruit / veggie) or a chick (meat). */
    public boolean popTangleBud(ServerLevel level) {
        int kind = getTangleBud();
        if (kind == 0) return false;
        ItemStack podItem = getTanglePodItem();
        setTangleBud(0);
        double y = getY() + getBbHeight() + 0.2;
        if (kind == 3) {
            var chick = McSlimeEntities.getChickenType(com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO).create(level, EntitySpawnReason.EVENT);
            if (chick != null) {
                chick.setVariant(com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO);
                chick.setRanch();   // only a player takes the pod off
                chick.setPos(getX(), y, getZ());
                level.addFreshEntity(chick);
            }
        } else {
            ItemEntity drop = new ItemEntity(level, getX(), y, getZ(), podItem);
            drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.2, 0.25, (random.nextDouble() - 0.5) * 0.2);
            level.addFreshEntity(drop);
        }
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.PETAL.get(), getX(), y, getZ(), 10, 0.3, 0.2, 0.3, 0.05);
        playSound(McSlimeSounds.SLIME_TANGLE_BUD_POP.get(), 0.8F, 1.0F);
        return true;
    }

    public boolean isPetrified() { return entityData.get(DATA_PETRIFIED); }
    /** Stunned by a flash (both sides know). */
    public boolean isDazed() { return entityData.get(DATA_DAZED); }
    void setDazed(boolean dazed) { entityData.set(DATA_DAZED, dazed); }
    public float getPetrifyProgress01() { return entityData.get(DATA_PETRIFY_PROG) / (float) PETRIFY_MAX; }
    public void setPetrified(boolean petrified) { entityData.set(DATA_PETRIFIED, petrified); }

    @Override
    public boolean canBeCollidedWith(@Nullable net.minecraft.world.entity.Entity other) {
        return isPetrified() || super.canBeCollidedWith(other);
    }

    @Override
    public boolean isPushable() {
        return !isPetrified() && super.isPushable();
    }

    @Override
    public void push(double x, double y, double z) {
        if (!isPetrified()) {
            super.push(x, y, z);
        }
    }

    @Override
    public void knockback(double strength, double x, double z, net.minecraft.world.damagesource.DamageSource source, float damage, boolean bypassArmor) {
        if (!isPetrified()) {
            super.knockback(strength, x, z, source, damage, bypassArmor);
        }
    }

    /**
     * Vanilla calls a path done half a body's width before its end: 0.87 blocks for a Largo, which then sat just out of reach of food in a
     * corner. Going after something, a wide slime walks right up to the end; idle strolls stay as they are.
     */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(this, level) {
            @Override
            protected void followThePath() {
                if (this.speedModifier > 1.05D && this.mob.getBbWidth() > 1.0F && this.path.getNextNodeIndex() == this.path.getNodeCount() - 1) {
                    Vec3 end = this.path.getNextEntityPos(this.mob);
                    if (Math.max(Math.abs(end.x - this.mob.getX()), Math.abs(end.z - this.mob.getZ())) > 0.3D) {   // where the hop control stops
                        this.doStuckDetection(this.getTempMobPos());
                        return;
                    }
                }
                super.followThePath();
            }
        };
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // wander rarely (vanilla interval 120): idle slimes mostly bounce in place
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.85D) {{ this.interval = 100; }});
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    // --- Accessors ---
    public SlimeSpecies getSpecies() {
        return SlimeSpecies.byId(this.entityData.get(DATA_SPECIES));
    }

    public void setSpecies(SlimeSpecies species) {
        this.entityData.set(DATA_SPECIES, species.getId());
        if (species == SlimeSpecies.TWIN) this.entityData.set(DATA_TWIN_BLUE, this.random.nextBoolean());
    }

    public SlimeExpression getExpression() {
        return SlimeExpression.byId(this.entityData.get(DATA_EXPRESSION));
    }

    public void setExpression(SlimeExpression expr) {
        if (isFeral() && expr != SlimeExpression.SURPRISED && expr != SlimeExpression.SLEEPING) expr = SlimeExpression.FERAL;   // no other mood shows through, not even for one tick
        this.entityData.set(DATA_EXPRESSION, (byte) expr.ordinal());
    }

    public boolean isTwinBlue() { return this.entityData.get(DATA_TWIN_BLUE); }
    public void setTwinBlue(boolean blue) { this.entityData.set(DATA_TWIN_BLUE, blue); }

    /** Fire: is its flame burning right now (not doused by water)? */
    public boolean isFireLit() { return this.entityData.get(DATA_FIRE_OUT) <= 0; }
    public int getFireOutTicks() { return this.entityData.get(DATA_FIRE_OUT); }
    public void setFireOutTicks(int t) { this.entityData.set(DATA_FIRE_OUT, Math.max(0, t)); }
    /** Fire: how long it has been away from ash / heat (it snuffs out at {@link SlimeAbilities#FIRE_SNUFF_TICKS}). */
    public int fireHomelessTicks = 0;

    /** Splashed by the Vacpack water tank: puts out a Fire slime's flame for a while. */
    public void splashWithWater() {
        if (getSpecies() == SlimeSpecies.FIRE && this.level() instanceof ServerLevel sl) SlimeAbilities.extinguishFire(this, sl);
        if (hasSpecies(SlimeSpecies.CRYSTAL)) {   // SR2: a soaked Crystal slime stops growing crystals for a while
            crystalPauseTicks = SlimeAbilities.CRYSTAL_WATER_PAUSE;
            if (this.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.6, getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        }
        SlimeBehaviours.splashed(this);
    }

    /** Gold / Lucky: ticks left before a spotted rare slime poofs away (-1 = hasn't seen a rancher). */
    public int rareSpottedTicks = -1;
    /** Gold: cooldown between plorts knocked loose by items. */
    public int goldStruckCooldown = 0;
    /** Lucky: how many times it has eaten (coin bursts grow with each feed). */
    public int luckyFeeds = 0;
    /** Lucky: emeralds awarded by the last burst (for tests). */
    public int lastLuckyEmeralds = 0;

    public void spitGoldPlort() { spitPlort(McSlimeItems.GOLD_PLORT.get(), 0.0D); }

    /** Shadow: ticks until it may vanish again (also used as the struck-by-item cooldown). */
    public int shadowVanishCooldown = 0;

    /** SR2 Shadow: disappears in a swirl of black and reappears 8-14 blocks away. */
    public void vanishShadow(ServerLevel level) {
        shadowVanishCooldown = 80;
        playSound(McSlimeSounds.SLIME_SHADOW_VANISH.get(), 0.8F, 1.0F);
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.QUANTUM.get(), getX(), getY() + 0.4D, getZ(), 14, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK, getX(), getY() + 0.4D, getZ(), 10, 0.25, 0.25, 0.25, 0.02);
        for (int i = 0; i < 8; i++) {
            double ang = random.nextDouble() * Math.PI * 2.0D;
            double r = 8.0D + random.nextDouble() * 6.0D;
            double x = getX() + Math.cos(ang) * r, z = getZ() + Math.sin(ang) * r;
            net.minecraft.core.BlockPos g = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.core.BlockPos.containing(x, getY(), z));
            if (Math.abs(g.getY() - getY()) > 6 || !level.getFluidState(g.below()).isEmpty()) continue;
            this.teleportTo(x, g.getY(), z);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK, x, g.getY() + 0.4D, z, 10, 0.25, 0.25, 0.25, 0.02);
            break;
        }
    }

    /** Ticks left asleep from a Sloomber's aura (0 = awake). */
    protected int sleepAuraTicks = 0;

    public void fallAsleepFromAura(int ticks) {
        if (isNoAi()) return;
        this.sleepAuraTicks = Math.max(this.sleepAuraTicks, ticks);
    }

    public boolean isAuraAsleep() { return sleepAuraTicks > 0; }

    public void onVacuumPulled() {
        this.sleepAuraTicks = 0;      // sucked awake
        SlimeBehaviours.vacuumed(this);
        if (flightTicks > 0) { flightTicks = -200; this.setNoGravity(false); }   // sucked out of the air
        this.vacSurprisedTicks = 16;
        this.vacHandsTicks = 20;
        setExpression(SlimeExpression.SURPRISED);
    }

    /** A Vacpack pulls, holds or has just flung it: where it goes is up to the rancher. */
    public boolean inVacpackHands() { return vacHandsTicks > 0; }

    /** Called every Vacpack suction pulse while this slime is being pulled toward the nozzle. */
    public void markVacPulled(net.minecraft.world.entity.player.Player puller) {
        this.vacPullTicks = com.pryuan.mcslime.vacpack.VacSuction.PULL_TICKS;
        this.entityData.set(DATA_VAC_PULLER, puller.getId());
    }

    public ItemStack getGulpItem() { return this.entityData.get(DATA_GULP_ITEM); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_GULP_ITEM.equals(key) && this.level().isClientSide()) {
            clientGulpStart = getGulpItem().isEmpty() ? -1 : this.tickCount;
        }
    }

    /** Swallow the food: it sits inside the body while the slime swells, then the plorts are spat out. */
    protected void startGulp(ItemStack food, int plorts) {
        if (gulpAge >= 0) spitPendingPlorts();
        gulpUnstable = com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(food);
        ItemStack shown = food.isEmpty() ? ItemStack.EMPTY : food.copyWithCount(1);
        this.entityData.set(DATA_GULP_ITEM, shown.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.SLIME_BALL) : shown);
        gulpAge = 0;
        gulpPlorts = plorts;
        playSound(this instanceof LargoSlimeEntity ? McSlimeSounds.LARGO_GULP.get() : McSlimeSounds.SLIME_GULP.get(),
                0.8F, 0.95F + random.nextFloat() * 0.1F);
    }

    /** Ends digestion at once (spits any pending plorts). Also used by game tests. */
    public void spitPendingPlorts() {
        if (gulpAge < 0) return;
        if (gulpPlorts > 0) {
            producePlorts(gulpPlorts);
            playSound(McSlimeSounds.SLIME_PLORT_POP.get(), 0.80F, 0.96F + random.nextFloat() * 0.10F);
        }
        gulpPlorts = 0;
        gulpUnstable = false;
        gulpAge = -1;
        this.entityData.set(DATA_GULP_ITEM, ItemStack.EMPTY);
    }

    private void tickGulp() {
        if (gulpAge < 0) return;
        gulpAge++;
        if (gulpAge == GULP_SPIT_AT && gulpPlorts > 0) {
            producePlorts(gulpPlorts);
            gulpPlorts = 0;
            gulpUnstable = false;
            playSound(McSlimeSounds.SLIME_PLORT_POP.get(), 0.80F, 0.96F + random.nextFloat() * 0.10F);
        }
        if (gulpAge >= GULP_TOTAL) {
            gulpAge = -1;
            this.entityData.set(DATA_GULP_ITEM, ItemStack.EMPTY);
        }
    }

    /** A plort spat out of the front of the body. */
    protected void spitPlort(Item plort, double upOffset) {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double r = 0.45 * getScale();
        ItemStack plortStack = new ItemStack(plort);
        // a slime spawned unstable by a Prisma Disruption makes unstable plorts, and so does one fed unstable food
        if (gulpUnstable || com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.isUnstable(this)) {
            com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.markUnstable(plortStack, this.level().getGameTime());
        }
        ItemEntity drop = new ItemEntity(this.level(), getX() + fx * r, getY() + 0.45 * getScale() + upOffset, getZ() + fz * r, plortStack);
        drop.setDeltaMovement(fx * 0.12 + (this.random.nextDouble() - 0.5) * 0.08, 0.26 + this.random.nextDouble() * 0.05,
                fz * 0.12 + (this.random.nextDouble() - 0.5) * 0.08);
        drop.setPickUpDelay(10);
        com.pryuan.mcslime.item.PlortDecay.loose(drop);
        this.level().addFreshEntity(drop);
    }

    public int getVacPullerId() { return this.entityData.get(DATA_VAC_PULLER); }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hit = super.hurtServer(level, source, amount);
        if (hit) {
            this.agitatedTicks = 45;
            setExpression(SlimeExpression.AGITATED);
            playSurprisedSpeciesVoice();
        }
        return hit;
    }

    @Override
    public void push(Entity entity) {
        super.push(entity);
        if (!this.level().isClientSide() && entity instanceof Player && this.agitatedTicks <= 0) {
            this.agitatedTicks = 25;
            setExpression(SlimeExpression.AGITATED);
        }
    }

    protected boolean isAboutToMutateTarr(ServerLevel level) {
        return false;
    }

    public boolean isRadiant() {
        return this.entityData.get(DATA_RADIANT);
    }

    public void setRadiant(boolean radiant) {
        this.entityData.set(DATA_RADIANT, radiant);
    }

    public int getFriendshipLevel() {
        return this.entityData.get(DATA_FRIENDSHIP);
    }

    public void setFriendshipLevel(int level) {
        this.entityData.set(DATA_FRIENDSHIP, Math.max(1, Math.min(5, level)));
    }

    public boolean isCompanionMode() {
        return this.entityData.get(DATA_COMPANION);
    }

    public void setCompanionMode(boolean companion) {
        this.entityData.set(DATA_COMPANION, companion);
    }

    public int getHunger() {
        return this.entityData.get(DATA_HUNGER);
    }

    public void setHunger(int hunger) {
        this.entityData.set(DATA_HUNGER, Math.max(0, Math.min(100, hunger)));
    }

    public int getAgitation() {
        return this.entityData.get(DATA_AGITATION);
    }

    public void setAgitation(int agitation) {
        this.entityData.set(DATA_AGITATION, Math.max(0, Math.min(100, agitation)));
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public boolean isHungry() {
        return getHunger() >= 35;
    }

    /** Fullness = 100 - hunger; when hunger <= 15 (fullness >= 85%) the slime is full and won't eat more yet. */
    public boolean isFull() {
        return getHunger() <= 15;
    }

    public void calmDown(int amount) {
        setAgitation(getAgitation() - amount);
    }

    public void addFriendshipPoints(int points) {
        this.friendshipPoints += points;
        int newLevel = Math.min(5, 1 + (this.friendshipPoints / 25));
        if (newLevel > getFriendshipLevel()) {
            setFriendshipLevel(newLevel);
        }
    }

    @Override
    public Component getName() {
        Component base = super.getName();
        if (isRadiant() && !hasCustomName()) {
            return Component.translatable("species.mcslime.radiant_prefix")
                    .append(" ")
                    .append(base);
        }
        return base;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            EntitySpawnReason spawnReason,
            @Nullable SpawnGroupData groupData
    ) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnReason, groupData);
        if (level instanceof ServerLevel serverLevel && !isRadiant()) {
            if (RadiantSavedData.get(serverLevel).rollNextSpawn(getSpecies())) {
                setRadiant(true);
                playSound(McSlimeSounds.SLIME_SPAWN_RADIANT.get(), 0.8F, 1.0F);
                if (RadiantFx.isBirth(spawnReason) && RadiantFx.ready(this)) RadiantFx.born(serverLevel, this);
            }
        }
        return data;
    }

    // --- Diet & Eating Logic (Strict SR2 rules) ---
    public boolean canEatItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        // Check plorts for Largo / Tarr transformation
        if (McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            SlimeSpecies plortSpecies = SlimeSpecies.byPlortId(key.getPath());
            return canEatPlort(plortSpecies);
        }
        return isFavoriteFoodStack(stack)
                || SlimeFoodRegistry.isSlimeEdibleItem(getSpecies().getDiet(), key.getNamespace(), key.getPath());
    }

    protected boolean canEatPlort(@Nullable SlimeSpecies plortSpecies) {
        return plortSpecies != null && SlimeSpecies.canFormLargo(getSpecies(), plortSpecies)
                && !com.pryuan.mcslime.mechanic.corefight.CoreFight.brought(this);   // the last battle's plorts are for its intakes
    }

    public boolean isFavoriteFoodStack(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return McSlimeMod.MODID.equals(key.getNamespace()) && getSpecies().isFavoriteFood(key.getPath());
    }

    public boolean canEatChicken() {
        return getSpecies().getDiet().acceptsFoodCategory(SlimeDiet.MEAT);
    }

    protected boolean isFavoriteChicken(SRChickenEntity chicken) {
        String variant = chicken.getVariant();
        if (getSpecies().isFavoriteFood(variant)) return true;
        if (this instanceof LargoSlimeEntity largo && largo.getSecondarySpecies().isFavoriteFood(variant)) return true;
        return false;
    }

    public boolean feedItem(ItemStack stack, @Nullable Player feeder) {
        if (this.level().isClientSide() || !canEatItem(stack)) {
            return false;
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (McSlimeMod.MODID.equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            SlimeSpecies plortSpecies = SlimeSpecies.byPlortId(key.getPath());
            if (plortSpecies != null) {
                return onConsumePlort(plortSpecies);
            }
        }

        if (isFull() && !SlimeBehaviours.neverFull(this)) {
            if (feeder != null) {
                feeder.sendOverlayMessage(Component.translatable("message.mcslime.slime.full"));
            }
            return false;
        }

        boolean favorite = isFavoriteFoodStack(stack);
        onConsumeFood(favorite, feeder, stack);
        return true;
    }

    protected boolean onConsumePlort(SlimeSpecies plortSpecies) {
        if (!SlimeSpecies.canFormLargo(getSpecies(), plortSpecies)) {
            return false;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            LargoSlimeEntity largo = McSlimeEntities.LARGO_SLIME.get().create(serverLevel, EntitySpawnReason.CONVERSION);
            if (largo != null) {
                largo.setPos(getX(), getY(), getZ());
                largo.setYRot(getYRot());
                largo.setSpecies(getSpecies());
                largo.setSecondarySpecies(plortSpecies);
                largo.setRadiant(isRadiant());
                largo.setFriendshipLevel(getFriendshipLevel());
                largo.friendshipPoints = this.friendshipPoints;
                largo.setCompanionMode(isCompanionMode());
                largo.setOwnerUuid(this.ownerUuid);
                if (hasCustomName()) {
                    largo.setCustomName(getCustomName());
                }
                serverLevel.addFreshEntity(largo);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.6, getZ(), 14, 0.4, 0.4, 0.4, 0.05);
                playSound(McSlimeSounds.SLIME_SPLAT.get(), 0.95F, 0.95F);
                playSound(McSlimeSounds.LARGO_TRANSFORM.get(), 0.9F, 1.0F);
                this.discard();
                return true;
            }
        }
        return false;
    }

    protected void onConsumeFood(boolean favorite, @Nullable Player feeder) {
        onConsumeFood(favorite, feeder, ItemStack.EMPTY);
    }

    protected void onConsumeFood(boolean favorite, @Nullable Player feeder, ItemStack food) {
        boolean stuffed = isFull() && SlimeBehaviours.neverFull(this);   // a full Ringtail eats on, for nothing
        if (!stuffed) setHunger(Math.max(0, getHunger() - 55));   // a snack does not put off its next real meal
        calmDown(favorite ? 35 : 20);
        eatCooldown = 40;
        if (favorite) {
            happyTicks = 70;
        }
        setExpression(SlimeExpression.FEEDING);
        addFriendshipPoints(favorite ? 12 : 5);
        if (feeder != null && this.ownerUuid == null) {
            this.ownerUuid = feeder.getUUID();
        }
        startGulp(food, stuffed ? 0 : favorite ? 2 : 1);
        if (stuffed) startHappy(110);   // TODO SR2 shows a sly face here; not drawn yet
        SlimeBehaviours.ate(this, food);
        playSound(McSlimeSounds.SLIME_CHOMP.get(), 0.80F, 0.96F + random.nextFloat() * 0.08F);
        playHappySpeciesVoice(favorite ? 1.0F : 0.65F);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(favorite ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER,
                    getX(), getY() + 0.6, getZ(), favorite ? 8 : 5, 0.3, 0.3, 0.3, 0.04);
        }
    }

    protected void producePlorts(int count) {
        if (getSpecies() == SlimeSpecies.LUCKY) {
            if (this.level() instanceof ServerLevel sl) SlimeAbilities.luckyCoinBurst(this, sl);
            return;
        }
        Item plortItem = McSlimeItems.getPlortItem(getSpecies());
        if (plortItem != null) {
            int total = count;
            // SR2 Charcoal Brick bonus: Fire Slimes near their favorite Charcoal Brick produce an extra plort
            if (getSpecies() == SlimeSpecies.FIRE && this.level() instanceof ServerLevel sl && hasFavoriteToyNearby(sl)) {
                total += 1;
            }
            for (int i = 0; i < total; i++) {
                spitPlort(plortItem, i * 0.08);
            }
        }
    }

    // --- Pet Bonding & Right-Click Interaction ---
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // SR2 Gold: any item that strikes it knocks loose a Gold Plort, then it panics and flees
        if (getSpecies() == SlimeSpecies.GOLD && !stack.isEmpty()) {
            if (this.level() instanceof ServerLevel sl && goldStruckCooldown <= 0) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                SlimeAbilities.goldStruck(this, sl);
            }
            return InteractionResult.SUCCESS;
        }

        // SR2 Shadow: it eats nothing; a thrown/offered item startles it into dropping plorts, then it vanishes
        if (hasSpecies(SlimeSpecies.SHADOW) && !stack.isEmpty()) {
            if (!this.level().isClientSide() && this.level() instanceof ServerLevel sl && shadowVanishCooldown <= 0) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                spitPlort(com.pryuan.mcslime.registry.McSlimeItems.SHADOW_PLORT.get(), 0.0D);
                com.pryuan.mcslime.mechanic.ShadowProjectileHandler.disturb(sl, this, player);
            }
            return InteractionResult.SUCCESS;
        }

        // 2. Direct hand feeding (strict SR2 food)
        if (!stack.isEmpty() && canEatItem(stack)) {
            if (!this.level().isClientSide()) {
                if (feedItem(stack, player)) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // Tangle pod: an empty hand picks it off the flower
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND && getTangleBud() > 0) {
            if (this.level() instanceof ServerLevel sl) popTangleBud(sl);
            return InteractionResult.SUCCESS;
        }

        // 3. Empty-hand interactions: Sneak = toggle Companion Mode; Normal = Pet!
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (!this.level().isClientSide()) {
                if (player.isShiftKeyDown()) {
                    toggleCompanionMode(player);
                } else {
                    petSlime(player);
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    public void petSlime(Player player) {
        if (petCooldown > 0) return;
        petCooldown = 30;
        happyTicks = 60;
        this.ownerUuid = player.getUUID();
        calmDown(15);
        addFriendshipPoints(8);
        setExpression(SlimeExpression.HAPPY);
        this.setDeltaMovement(this.getDeltaMovement().add(0, 0.28, 0));
        playSound(McSlimeSounds.SLIME_BOUNCE.get(), 0.75F, 1.15F);
        playHappySpeciesVoice(0.85F);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.7, getZ(), 5, 0.25, 0.25, 0.25, 0.03);
        }
        player.sendOverlayMessage(Component.translatable("message.mcslime.slime.pet", getName(), getFriendshipLevel()));
    }

    public void toggleCompanionMode(Player player) {
        if (getFriendshipLevel() < 3) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime.companion_locked", getFriendshipLevel()));
            return;
        }
        this.ownerUuid = player.getUUID();
        boolean next = !isCompanionMode();
        setCompanionMode(next);
        player.sendOverlayMessage(Component.translatable(
                next ? "message.mcslime.slime.companion_on" : "message.mcslime.slime.companion_off", getName()));
        playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, next ? 1.4F : 0.8F);
    }

    /**
     * Corral walls are no blocks, and tick() looks at them only after the step: a leap or a shove from next to one was on the other side by
     * then. So before a fast step they are looked at as well.
     */
    @Override
    public void travel(Vec3 input) {
        if (!this.level().isClientSide() && !this.isNoAi() && !inVacpackHands() && this.tickCount >= 20 && this.getDeltaMovement().horizontalDistanceSqr() > 0.04D) {
            com.pryuan.mcslime.ranch.CorralZoneSavedData.shortenStep(this, true);
        }
        super.travel(input);
    }

    // --- Main Tick Loop ---
    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel here) SlimeRoom.tick(this, here);
        super.tick();
        if (!this.level().isClientSide() && !this.isNoAi()) {
            if (com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceForMob(this, this.tickCount < 20)) behaviour.atCorralWall();
        }

        // Client-side Squash & Stretch animation + Radiant sparkles + skill animation timers
        if (this.level().isClientSide()) {
            if (clientDervishTicks > 0) clientDervishTicks--;
            if (clientBoomTicks > 0) clientBoomTicks--;
            if (clientBoomChargeTicks > 0) clientBoomChargeTicks--;
            if (clientPostBoomTicks > 0) clientPostBoomTicks--;
            if (clientShockTicks > 0) clientShockTicks--;
            if (clientRockRollTicks > 0) clientRockRollTicks--;
            if (clientAnglerFlashTicks > 0) clientAnglerFlashTicks--;
            SlimeBehaviours.clientFx(this);
            if (clientTangleVineTicks > 0) clientTangleVineTicks--;
            {   // Tangle 藤蔓：記下目標開始被抓時站的位置（藤蔓的根），抓完後藤蔓縮回地面
                int g = getTangleGrab();
                if (g >= 0) {
                    if (g != clientTangleGrabId) {
                        Entity tg = this.level().getEntity(g);
                        clientTangleGrabId = g;
                        clientTangleGrabTicks = 0;
                        clientTangleRoot = tg != null ? tg.position() : null;
                        clientTangleLastTip = clientTangleRoot;
                    }
                    clientTangleGrabTicks++;
                    clientTangleRetract = 0;
                } else if (clientTangleGrabId >= 0) {
                    clientTangleGrabId = -1;
                    clientTangleRetract = SlimeAbilities.TANGLE_RETRACT;
                } else if (clientTangleRetract > 0) {
                    clientTangleRetract--;
                }
            }
            if (clientTabbyWiggleTicks > 0) clientTabbyWiggleTicks--;
            if (clientSaberRoarTicks > 0) clientSaberRoarTicks--;
            if (clientTwinHopTicks > 0) clientTwinHopTicks--;
            if (clientFlutterCalmTicks > 0) clientFlutterCalmTicks--;
            if (clientHyperChargeTicks > 0) clientHyperChargeTicks--;
            if (clientHyperFlightTicks > 0) clientHyperFlightTicks--;
            this.oSquish = this.squish;
            this.squish += (this.targetSquish - this.squish) * 0.45F;
            boolean justLanded = this.onGround() && !this.wasOnGroundLastTick;
            SlimeAbilities.clientTick(this, justLanded);
            if (justLanded) {
                this.targetSquish = -0.35F;
            } else if (!this.onGround() && this.wasOnGroundLastTick) {
                this.targetSquish = 0.4F;
            } else {
                this.targetSquish *= 0.6F;
            }
            this.wasOnGroundLastTick = this.onGround();

            return;
        }

        // Sloomber's sleep aura: a sleeping slime stays put, eats nothing and makes no plorts until it wakes up
        if (sleepAuraTicks > 0) {
            sleepAuraTicks--;
            setExpression(SlimeExpression.SLEEPING);
            Vec3 sv = this.getDeltaMovement();
            if (this.onGround()) this.setDeltaMovement(0.0D, sv.y, 0.0D);
            if (this.tickCount % 40 == 0 && this.level() instanceof ServerLevel sl) {
                sl.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.DREAM.get(), getX(), getY() + getBbHeight() + 0.2D, getZ(), 1, 0.2, 0.1, 0.2, 0.01);
            }
            return;
        }
        if (shadowVanishCooldown > 0) shadowVanishCooldown--;
        if (goldStruckCooldown > 0) goldStruckCooldown--;
        if (getFireOutTicks() > 0 && !this.level().isClientSide()) setFireOutTicks(getFireOutTicks() - 1);
        tickGulp();
        if (this.level() instanceof ServerLevel tl) SlimeAbilities.tickTornado(this, tl);
        if (eatCooldown > 0) eatCooldown--;
        if (petCooldown > 0) petCooldown--;
        if (vacSurprisedTicks > 0) vacSurprisedTicks--;
        if (vacHandsTicks > 0) vacHandsTicks--;
        if (vacPullTicks > 0 && --vacPullTicks == 0) this.entityData.set(DATA_VAC_PULLER, -1);
        if (agitatedTicks > 0) agitatedTicks--;
        if (happyTicks > 0) happyTicks--;
        if (happyVoiceCooldown > 0) happyVoiceCooldown--;
        if (toyPlayCooldown > 0) toyPlayCooldown--;

        // Preserve manually assigned expressions on NoAI display slimes
        if (this.isNoAi()) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) this.level();
        SlimeBehaviours.tickFx(this, serverLevel);
        if (SlimeBehaviours.tickDaze(this)) {   // dazed by a flash or by its own explosion
            hungerTimer++;                      // it gets hungry all the same, so nobody makes fewer plorts for it
            return;
        }

        // 1. Tarr panic check
        List<TarrSlimeEntity> nearbyTarrs = serverLevel.getEntitiesOfClass(TarrSlimeEntity.class, getBoundingBox().inflate(10.0D));
        if (!nearbyTarrs.isEmpty()) {
            setExpression(SlimeExpression.SURPRISED);
            TarrSlimeEntity tarr = nearbyTarrs.getFirst();
            Vec3 away = this.position().subtract(tarr.position()).normalize();
            this.setDeltaMovement(away.x * 0.35, this.onGround() ? 0.35 : this.getDeltaMovement().y, away.z * 0.35);
            return;
        }

        // 2. Puddle Slime water dependency & shyness mechanics
        if (getSpecies().isWaterDependent()) {
            tickPuddleSlime(serverLevel);
        } else {
            tickStandardSlimeHungerAndDiet(serverLevel);
        }

        // 3. Slime Toy interaction (passive calm + active playful chasing & booping)
        if (this.tickCount % 40 == 0) {
            tickToyInteraction(serverLevel);
        }
        if (this.tickCount % 10 == 0 && !chasingFood && toyPlayCooldown <= 0 && !isRingtailPetrified(serverLevel)) {
            tickActiveToyPlay(serverLevel);
        }

        // 3b. Fire Slime panics & leaps out of water
        if (hasSpecies(SlimeSpecies.FIRE) && this.isInWater() && this.tickCount % 20 == 0) {
            playSurprisedSpeciesVoice();
            serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.4, getZ(), 6, 0.25, 0.2, 0.25, 0.04);
            this.setDeltaMovement(this.getDeltaMovement().x, 0.44D, this.getDeltaMovement().z);
            this.needsSync = true;
        }

        // 3c. Ringtail Slime petrifies into a solid stone statue in direct daytime sunlight (unless under Solar Shield)
        // Gradual: the sun stiffens it over ~3.5 s (slowing, then drowsy, dust puffing off), shade thaws it twice as fast
        int prog = entityData.get(DATA_PETRIFY_PROG);
        if (hasSpecies(SlimeSpecies.RINGTAIL)) {
            boolean sun = isRingtailPetrified(serverLevel);
            int np = sun ? Math.min(PETRIFY_MAX, prog + 1) : Math.max(0, prog - 2);
            if (np != prog) {
                if (prog == 0) playSound(McSlimeSounds.SLIME_RINGTAIL_TRANSFORM.get(), 0.5F, 1.25F);
                entityData.set(DATA_PETRIFY_PROG, np);
                prog = np;
            }
            if (prog > 0 && prog < PETRIFY_MAX) {
                double k = 1.0D - prog / (double) PETRIFY_MAX;
                Vec3 mv = this.getDeltaMovement();
                this.setDeltaMovement(mv.x * (0.55D + 0.45D * k), mv.y, mv.z * (0.55D + 0.45D * k));
                if (prog > PETRIFY_MAX / 2 && getExpression() != SlimeExpression.SLEEPING) setExpression(SlimeExpression.SLEEPING);
                if (this.tickCount % 5 == 0) {
                    serverLevel.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),
                            getX(), getY() + 0.35D, getZ(), 1, 0.28D, 0.3D, 0.28D, 0.02D);
                }
            }
        } else if (prog != 0) {
            entityData.set(DATA_PETRIFY_PROG, 0);
        }
        boolean petrifiedNow = hasSpecies(SlimeSpecies.RINGTAIL) && prog >= PETRIFY_MAX;
        if (petrifiedNow != wasPetrifiedLastTick) {
            wasPetrifiedLastTick = petrifiedNow;
            setPetrified(petrifiedNow);
            if (hasSpecies(SlimeSpecies.RINGTAIL)) {
                playSound(McSlimeSounds.SLIME_RINGTAIL_TRANSFORM.get(), 0.80F, petrifiedNow ? 0.95F : 1.08F);
            }
        } else if (isPetrified() != petrifiedNow) {
            setPetrified(petrifiedNow);
        }
        if (petrifiedNow) {
            setExpression(SlimeExpression.SLEEPING);
            this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);
            this.getNavigation().stop();
            tickSpeciesAbilities(serverLevel);
            return;
        }
        if (hasSpecies(SlimeSpecies.SLOOMBER) && getExpression() == SlimeExpression.SLEEPING && this.tickCount % 90 == 0 && random.nextFloat() < 0.45F) {
            playSound(McSlimeSounds.SLIME_SLOOMBER_SLEEP.get(), 0.45F, 0.95F + random.nextFloat() * 0.10F);
        }

        // 4. Companion follow mode & species mini-buffs
        if (isCompanionMode() && ownerUuid != null) {
            tickCompanionBehavior(serverLevel);
        }

        // 4a. Puddle slimes swim (dashing, preferring shallow water) and head back to water when on land
        if (hasSpecies(SlimeSpecies.PUDDLE)) {
            if (this.isInWater()) {
                tickSwim(serverLevel);
                tickSpeciesAbilities(serverLevel);
                return;
            } else if (this.tickCount % 40 == 0 && hopTarget == null) {
                net.minecraft.core.BlockPos w = findShallowWater(serverLevel, 8);
                if (w != null) this.getNavigation().moveTo(w.getX() + 0.5, w.getY(), w.getZ() + 0.5, 1.0D);
            }
        }

        // 4b. Winged slimes take off now and then, hover and drift, then come down to rest
        if (hasWings() && !(this.isInWater())) {
            if (tickFlight()) {
                tickSpeciesAbilities(serverLevel);
                return;
            }
        }

        // 4c. Liquid slimes crawl instead of hopping
        if (isLiquid() && !this.isNoAi()) {
            tickGlide(serverLevel);
            tickSpeciesAbilities(serverLevel);
            return;
        }

        // 5. Hop movement: wind up (EVENT_ANTICIPATE squash), then a quick hop forward
        if (this.onGround() || (hasSpecies(SlimeSpecies.PUDDLE) && this.isInWater())) {
            if (hopCooldown > nextHopDelayCap()) hopCooldown = nextHopDelayCap();
            hopCooldown--;
            if (hopCooldown == 4) {
                serverLevel.broadcastEntityEvent(this, EVENT_ANTICIPATE);
            }
            if (hopCooldown <= 0) {
                performSlimeHop();
                hopCooldown = nextHopDelay();
            }
        } else if (hasWings() && this.getDeltaMovement().y < -0.08D) {
            // winged slimes glide a little on the way down
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x, v.y * 0.82D, v.z);
        }
        tickSpeciesAbilities(serverLevel);
    }

    /**
     * Hover: 1.4-2.8 blocks above the ground (per flight; the high ones clear a basic 2-block wall), bobbing, drifting toward
     * where it wants to go (or a random direction); 6-12 s in the air, then gravity brings it down for a 8-16 s rest.
     * @return true while flying (normal hopping is skipped)
     */
    protected boolean tickFlight() {
        if (flightTicks < 0) {
            if (this.onGround()) flightTicks++;
            if (flightTicks == 0) {
                flightTicks = 120 + random.nextInt(120);
                // most flights stay low; some go high enough to clear a basic 2-block wall (higher walls hold them)
                flightAlt = 1.4D + random.nextDouble() * 1.4D;
                double a = random.nextDouble() * Math.PI * 2;
                flightDrift = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.045D);
                this.setDeltaMovement(this.getDeltaMovement().add(0, 0.35D, 0));   // take-off flap
                SoundEvent flySfx = hasSpecies(SlimeSpecies.BATTY)
                        ? McSlimeSounds.SLIME_BATTY_FLY.get()
                        : McSlimeSounds.SLIME_FLUTTER_FLY.get();
                playSound(flySfx, 0.50F, 0.95F + random.nextFloat() * 0.12F);
            }
            return false;
        }
        if (flightTicks % 24 == 0) {
            SoundEvent flySfx = hasSpecies(SlimeSpecies.BATTY)
                    ? McSlimeSounds.SLIME_BATTY_FLY.get()
                    : McSlimeSounds.SLIME_FLUTTER_FLY.get();
            playSound(flySfx, 0.28F, 0.95F + random.nextFloat() * 0.10F);
        }
        if (--flightTicks <= 0) {
            flightTicks = -(160 + random.nextInt(160));   // land and rest
            this.setNoGravity(false);
            return false;
        }
        this.setNoGravity(true);
        flightPhase += 0.12F;
        double ground = this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(getX()), (int) Math.floor(getZ()));
        double targetY = ground + flightAlt + Math.sin(flightPhase) * 0.3D;
        Vec3 drift = flightDrift;
        Vec3 look = chasingFood ? null : SlimeBehaviours.gaze(this);
        if (look != null) {   // Flutter: comes closer, then hangs in the air and stares
            Vec3 d = new Vec3(look.x - getX(), 0, look.z - getZ());
            double far = d.length();
            drift = far > 2.2D ? d.scale(0.05D / far) : Vec3.ZERO;
            targetY = Mth.clamp(look.y + 0.3D, ground + 0.6D, ground + 2.8D) + Math.sin(flightPhase) * 0.2D;
            getNavigation().stop();
            SlimeBehaviours.face(this, d);
        } else if (hopTarget != null) {
            Vec3 d = new Vec3(hopTarget.x - getX(), 0, hopTarget.z - getZ());
            if (d.lengthSqr() > 0.04D) drift = d.normalize().scale(0.06D * Math.min(1.3D, hopSpeed));
        }
        Vec3 v = this.getDeltaMovement();
        double vy = Mth.clamp((targetY - getY()) * 0.08D, -0.08D, 0.08D);
        this.setDeltaMovement(v.x * 0.8D + drift.x, vy, v.z * 0.8D + drift.z);
        if (drift.lengthSqr() > 1.0E-4D) {
            float yaw = (float) (Mth.atan2(drift.z, drift.x) * (180.0D / Math.PI)) - 90.0F;
            this.setYRot(Mth.rotLerp(0.2F, this.getYRot(), yaw));
            this.yBodyRot = this.getYRot();
        }
        this.needsSync = true;
        return true;
    }

    private int swimCooldown = 10;

    /** Water depth (blocks of water straight down from the surface) at x, z near this slime; 0 = no water. */
    private int waterDepthAt(ServerLevel level, int x, int z) {
        int y0 = (int) Math.floor(getY()) + 2;
        int top = Integer.MIN_VALUE;
        for (int y = y0; y >= y0 - 6; y--) {
            if (level.getFluidState(new net.minecraft.core.BlockPos(x, y, z)).is(net.minecraft.tags.FluidTags.WATER)) { top = y; break; }
        }
        if (top == Integer.MIN_VALUE) return 0;
        int d = 0;
        while (d < 8 && level.getFluidState(new net.minecraft.core.BlockPos(x, top - d, z)).is(net.minecraft.tags.FluidTags.WATER)) d++;
        return d;
    }

    @Nullable
    private net.minecraft.core.BlockPos findShallowWater(ServerLevel level, int r) {
        net.minecraft.core.BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            int x = (int) Math.floor(getX()) + random.nextInt(2 * r + 1) - r;
            int z = (int) Math.floor(getZ()) + random.nextInt(2 * r + 1) - r;
            int depth = waterDepthAt(level, x, z);
            if (depth < 1 || depth > 3) continue;
            double d = (x - getX()) * (x - getX()) + (z - getZ()) * (z - getZ());
            if (d < bestD) { bestD = d; best = new net.minecraft.core.BlockPos(x, (int) Math.floor(getY()), z); }
        }
        return best;
    }

    /**
     * Puddle swimming: floats just under the surface and glides; every 1-2 s a swim dash (splash + bubbles) toward
     * where it wants to go, or, idle, toward the shallowest nearby water (it likes 1-2 deep water best).
     */
    protected void tickSwim(ServerLevel level) {
        int bx = (int) Math.floor(getX()), bz = (int) Math.floor(getZ());
        int surface = (int) Math.floor(getY());
        while (surface < getY() + 4 && level.getFluidState(new net.minecraft.core.BlockPos(bx, surface + 1, bz)).is(net.minecraft.tags.FluidTags.WATER)) surface++;
        double targetY = surface + 1.0D - 0.55D;
        Vec3 v = this.getDeltaMovement();
        double vy = Mth.clamp((targetY - getY()) * 0.12D, -0.07D, 0.07D);
        this.setDeltaMovement(v.x * 0.9D, vy, v.z * 0.9D);

        if (--swimCooldown <= 0) {
            Vec3 dir = null;
            boolean eager = chasingFood || getAgitation() >= 50 || hopSpeed > 1.05D;
            if (hopTarget != null && eager) {      // idle wandering targets are land-minded: ignore them in water
                Vec3 d = new Vec3(hopTarget.x - getX(), 0, hopTarget.z - getZ());
                if (d.lengthSqr() > 0.04D) dir = d.normalize();
            }
            if (dir == null) {
                double bestScore = -1e9;
                for (int k = 0; k < 8; k++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    Vec3 c = new Vec3(Math.cos(a), 0, Math.sin(a));
                    double score = 0;
                    for (int reach : new int[]{3, 6}) {    // look a little ahead and further: shallow water wins
                        int depth = waterDepthAt(level, (int) Math.floor(getX() + c.x * reach), (int) Math.floor(getZ() + c.z * reach));
                        score += depth == 0 ? -6 : (depth <= 2 ? 3 - depth * 0.2 : 0.8 - depth * 0.4);
                    }
                    score += random.nextDouble() * 0.6;
                    if (score > bestScore) { bestScore = score; dir = c; }
                }
            }
            double dash = (0.32D + random.nextDouble() * 0.1D) * Math.min(1.3D, Math.max(0.8D, hopSpeed));
            this.setDeltaMovement(this.getDeltaMovement().add(dir.x * dash, 0.02D, dir.z * dash));
            float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.WATER_SPRAY.get(), getX() - dir.x * 0.4D, getY() + 0.3D,
                    getZ() - dir.z * 0.4D, 4, 0.15D, 0.05D, 0.15D, 0.02D);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 0.1D, getZ(), 5, 0.2D, 0.1D, 0.2D, 0.05D);
            playSound(McSlimeSounds.SLIME_PUDDLE_TOOT.get(), 0.45F, 0.95F + random.nextFloat() * 0.12F);
            swimCooldown = 20 + random.nextInt(25);
        }
        this.needsSync = true;
    }

    private int nextHopDelayCap() {
        return (chasingFood || getAgitation() >= 50) ? 18 : 32;
    }

    /** Species abilities (pure slimes and Largos alike, via hasSpecies). */
    protected void tickSpeciesAbilities(ServerLevel level) {
        SlimeAbilities.tick(this, level);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_ANTICIPATE) {
            this.clientAnticipateSeq++;
            return;
        }
        if (id == EVENT_DERVISH_TORNADO) {
            this.clientDervishTicks = 42;
            CLIENT_DERVISH_SOUND.accept(this);
            return;
        }
        if (id == EVENT_BOOM_PULSE) { this.clientBoomTicks = 22; this.clientBoomChargeTicks = 0; this.clientPostBoomTicks = 70; return; }
        if (id == EVENT_BOOM_CHARGE) { this.clientBoomChargeTicks = BOOM_CHARGE_TICKS; return; }
        if (id == EVENT_SLIME_SHOCK) { this.clientShockTicks = 32; return; }
        if (id == EVENT_ROCK_ROLL) { this.clientRockRollTicks = 22; return; }
        if (id == EVENT_ANGLER_FLASH) { this.clientAnglerFlashTicks = 18; return; }
        if (id == EVENT_TANGLE_VINE) { this.clientTangleVineTicks = 18; return; }
        if (id == EVENT_TABBY_BOOP) { this.clientTabbyWiggleTicks = 16; return; }
        if (id == EVENT_SABER_ROAR) { this.clientSaberRoarTicks = 18; return; }
        if (id == EVENT_TWIN_HOP) { this.clientTwinHopTicks = 16; return; }
        if (id == EVENT_FLUTTER_CALM) { this.clientFlutterCalmTicks = 24; return; }
        if (id == EVENT_HYPER_CHARGE) { this.clientHyperChargeTicks = SlimeAbilities.HYPER_CHARGE; return; }
        if (id == EVENT_HYPER_LAUNCH) { this.clientHyperChargeTicks = 0; this.clientHyperFlightTicks = 40; return; }
        if (id == EVENT_HYPER_LAND) { this.clientHyperFlightTicks = 0; SlimeAbilities.hyperLandFx(this); return; }
        super.handleEntityEvent(id);
    }

    private void tickPuddleSlime(ServerLevel level) {
        boolean hydrated = this.isInWater() || this.isInWaterOrRain();
        if (!hydrated) {
            outOfWaterTicks++;
            setExpression(SlimeExpression.SURPRISED);
            if (outOfWaterTicks % 20 == 0) {
                level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 2, 0.2, 0.1, 0.2, 0.02);
            }
            if (outOfWaterTicks >= 600) { // 30 seconds dry -> evaporate
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 10, 0.3, 0.2, 0.3, 0.03);
                this.discard();
            }
            return;
        }
        outOfWaterTicks = 0;

        // Check shyness: >3 other slimes nearby (4 if Rubber Ducky is nearby!)
        boolean hasDucky = hasFavoriteToyNearby(level);
        int shyCap = hasDucky ? 4 : 3;
        List<BaseSlimeEntity> otherSlimes = level.getEntitiesOfClass(BaseSlimeEntity.class, getBoundingBox().inflate(5.0D),
                other -> other != this);
        boolean shy = otherSlimes.size() > shyCap;
        if (vacSurprisedTicks > 0) {
            setExpression(SlimeExpression.SURPRISED);
        } else if (agitatedTicks > 0) {
            setExpression(SlimeExpression.AGITATED);
        } else if (shy) {
            setExpression(SlimeExpression.SHY);
        } else if (hasDucky || happyTicks > 0) {
            setExpression(SlimeExpression.HAPPY);
        } else if (level.isDarkOutside() && this.onGround()) {
            setExpression(SlimeExpression.SLEEPING);
        } else {
            setExpression(SlimeExpression.NEUTRAL);
        }

        if (!shy && this.isInWater()) {
            puddlePlortTimer++;
            if (puddlePlortTimer >= McSlimeConfig.PUDDLE_PLORT_INTERVAL_TICKS.get()) {
                puddlePlortTimer = 0;
                // Cap at 8 puddle plorts nearby (exact SR2 rule)
                long nearbyPlorts = level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(6.0D),
                        it -> it.getItem().is(McSlimeItems.PUDDLE_PLORT.get())).size();
                if (nearbyPlorts < 8) {
                    producePlorts(1);
                }
            }
        }
    }

    private void tickStandardSlimeHungerAndDiet(ServerLevel level) {
        hungerTimer += SlimeBehaviours.hungerPace(this, level);
        int interval = McSlimeConfig.SLIME_HUNGER_INTERVAL_TICKS.get();
        if (hungerTimer >= interval) {
            hungerTimer = 0;
            setHunger(getHunger() + 10);
            if (getHunger() >= 65) {
                setAgitation(getAgitation() + 8);
            }
        }

        // Update 10-state SR2 vector expression (HANDOFF.md Stage 2 #3)
        if (vacSurprisedTicks > 0) {
            setExpression(SlimeExpression.SURPRISED);
        } else if (isFeral() || isAboutToMutateTarr(level)) {   // a feral Largo keeps this one face: a second one set from elsewhere made it flicker
            setExpression(SlimeExpression.FERAL);
        } else if (agitatedTicks > 0 || getAgitation() >= 60) {
            setExpression(SlimeExpression.AGITATED);
        } else if (eatCooldown > 20) {
            setExpression(SlimeExpression.FEEDING);
        } else if (!this.onGround()) {
            setExpression(SlimeExpression.EXCITED);
        } else if (petCooldown > 0 || happyTicks > 0) {
            setExpression(SlimeExpression.HAPPY);
        } else if (getHunger() >= 55) {
            setExpression(SlimeExpression.HUNGRY);
        } else if (level.isDarkOutside() && !SlimeBehaviours.nocturnal(this)) {
            setExpression(SlimeExpression.SLEEPING);
        } else {
            setExpression(SlimeExpression.NEUTRAL);
        }

        // Seek & eat nearby SR2 food or plorts (Honey plort aroma attracts from 8 blocks!)
        // (not while a Tangle vine is carrying something to it: it waits for the vine instead of chasing and biting)
        if (eatCooldown <= 0 && this.tickCount % 10 == 0 && getTangleGrab() < 0) {
            AABB searchBox = getBoundingBox().inflate(SlimeBehaviours.foodRange(this, 8.0D));
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, searchBox);
            ItemEntity bestTarget = null;
            double bestDist = Double.MAX_VALUE;
            for (ItemEntity itemEntity : items) {
                ItemStack st = itemEntity.getItem();
                if (!canEatItem(st)) continue;
                Identifier ik = BuiltInRegistries.ITEM.getKey(st.getItem());
                boolean isPlort = McSlimeMod.MODID.equals(ik.getNamespace()) && ik.getPath().endsWith("_plort");
                if (isFull() && !isPlort && !SlimeBehaviours.neverFull(this)) continue;
                boolean isHoneyPlort = st.is(McSlimeItems.HONEY_PLORT.get());
                double maxRange = SlimeBehaviours.foodRange(this, isHoneyPlort ? 8.0D : (isHungry() ? 6.0D : 3.0D));
                double d = distanceTo(itemEntity);
                if (d <= maxRange && d < bestDist) {
                    bestDist = d;
                    bestTarget = itemEntity;
                }
            }

            chasingFood = bestTarget != null;
            if (bestTarget != null) {
                setExpression(SlimeExpression.FEEDING);
                this.getNavigation().moveTo(bestTarget, 1.15D);
                if (bestDist <= Math.max(1.4D, getBbWidth() * 0.5D + 0.75D)) {   // a Largo in a corner: its middle stays 1.5 away
                    ItemStack st = bestTarget.getItem();
                    if (feedItem(st, null)) {
                        st.shrink(1);
                        if (st.isEmpty()) bestTarget.discard();
                    }
                }
            } else if (isHungry()) {
                // Hungry slimes can also walk up to ripe SlimeCropBlock on the ground and chomp it directly!
                net.minecraft.core.BlockPos bestCrop = null;
                double bestCropDist = Double.MAX_VALUE;
                net.minecraft.core.BlockPos origin = this.blockPosition();
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            net.minecraft.core.BlockPos cp = origin.offset(dx, dy, dz);
                            var cState = level.getBlockState(cp);
                            if (cState.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock crop && crop.isRipe(cState)) {
                                if (!canEatItem(new ItemStack(crop.getHarvestItem()))) continue;
                                double d = this.distanceToSqr(cp.getX() + 0.5, cp.getY() + 0.2, cp.getZ() + 0.5);
                                if (d < bestCropDist) {
                                    bestCropDist = d;
                                    bestCrop = cp;
                                }
                            }
                        }
                    }
                }
                if (bestCrop != null) {
                    setExpression(SlimeExpression.FEEDING);
                    this.getNavigation().moveTo(bestCrop.getX() + 0.5, bestCrop.getY(), bestCrop.getZ() + 0.5, 1.15D);
                    if (bestCropDist <= 2.25D) {
                        var cState = level.getBlockState(bestCrop);
                        if (cState.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock crop && crop.isRipe(cState)) {
                            if (feedItem(com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, bestCrop, new ItemStack(crop.getHarvestItem())), null)) {
                                level.setBlock(bestCrop, cState.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 0), 3);
                                level.playSound(null, bestCrop, com.pryuan.mcslime.registry.McSlimeSounds.CROP_PLUCK.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
                            }
                        }
                    }
                } else if (canEatChicken()) {
                    huntNearbyChicken(level, SlimeBehaviours.foodRange(this, 8.0D));
                }
            } else if ((!isFull() || SlimeBehaviours.neverFull(this)) && canEatChicken()) {
                huntNearbyChicken(level, SlimeBehaviours.foodRange(this, 6.0D));
            }
        }
    }

    private void huntNearbyChicken(ServerLevel level, double range) {
        List<SRChickenEntity> chickens = level.getEntitiesOfClass(SRChickenEntity.class, getBoundingBox().inflate(range),
                c -> c.isAlive() && !c.isBabyChickadoo());
        if (chickens.isEmpty()) return;
        SRChickenEntity prey = null;
        double bestScore = Double.MAX_VALUE;
        for (SRChickenEntity c : chickens) {
            double d = distanceTo(c);
            double score = isFavoriteChicken(c) ? d * 0.65D : d;
            if (score < bestScore) {
                bestScore = score;
                prey = c;
            }
        }
        if (prey == null) return;
        chasingFood = true;
        setExpression(SlimeExpression.FEEDING);
        this.getNavigation().moveTo(prey, 1.25D);
        double dist = distanceTo(prey);
        if (this.onGround() && dist > 1.8D) {
            Vec3 toPrey = prey.position().subtract(this.position());
            double hLen = Math.hypot(toPrey.x, toPrey.z);
            if (hLen > 0.05D) {
                this.setDeltaMovement(toPrey.x / hLen * 0.32D, 0.34D, toPrey.z / hLen * 0.32D);
                this.needsSync = true;
            }
        }
        if (dist <= 1.65D) {
            boolean fav = isFavoriteChicken(prey);
            prey.discard();
            onConsumeFood(fav, null, prey.asFood());
        }
    }

    public boolean hasFavoriteToyNearby(ServerLevel level) {
        String favToy = getSpecies().getFavoriteToyId();
        if (favToy == null) return false;
        return !level.getEntitiesOfClass(SlimeToyEntity.class, getBoundingBox().inflate(6.0D),
                t -> favToy.equals(t.getToyId())).isEmpty();
    }

    public boolean isRingtailPetrified(ServerLevel level) {
        return hasSpecies(SlimeSpecies.RINGTAIL)
                && !level.isDarkOutside()
                && level.canSeeSky(this.blockPosition())
                && !com.pryuan.mcslime.ranch.CorralZoneSavedData.isUnderSolarShield(level, this);
    }

    public void boostHappyTicks(int ticks) {
        this.happyTicks = Math.max(this.happyTicks, ticks);
    }

    public void triggerHappyVoice(float chance) {
        playHappySpeciesVoice(chance);
    }

    private void tickActiveToyPlay(ServerLevel level) {
        List<SlimeToyEntity> toys = level.getEntitiesOfClass(SlimeToyEntity.class, getBoundingBox().inflate(7.0D));
        if (toys.isEmpty()) return;

        String favToy = getSpecies().getFavoriteToyId();
        SlimeToyEntity target = null;
        double bestDist = Double.MAX_VALUE;
        boolean targetIsFav = false;
        for (SlimeToyEntity toy : toys) {
            boolean isFav = favToy != null && favToy.equals(toy.getToyId());
            double d = distanceTo(toy);
            if (target == null || (isFav && !targetIsFav) || (isFav == targetIsFav && d < bestDist)) {
                target = toy;
                bestDist = d;
                targetIsFav = isFav;
            }
        }
        if (target == null) return;

        if (bestDist <= 1.45D) {
            target.boopFrom(this.position(), targetIsFav ? 0.34D : 0.24D, targetIsFav ? 0.28D : 0.20D);
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x, Math.max(v.y, 0.26D), v.z);
            this.needsSync = true;
            this.happyTicks = Math.max(this.happyTicks, 55);
            setExpression(targetIsFav ? SlimeExpression.EXCITED : SlimeExpression.HAPPY);
            level.sendParticles(targetIsFav ? ParticleTypes.HEART : ParticleTypes.NOTE,
                    target.getX(), target.getY() + 0.55, target.getZ(),
                    targetIsFav ? 4 : 2, 0.25, 0.25, 0.25, 0.04);
            playHappySpeciesVoice(targetIsFav ? 0.85F : 0.40F);
            this.toyPlayCooldown = 70 + random.nextInt(50);
        } else if (targetIsFav || random.nextFloat() < 0.45F) {
            this.getNavigation().moveTo(target, targetIsFav ? 1.15D : 1.0D);
        }
    }

    private void tickToyInteraction(ServerLevel level) {
        List<SlimeToyEntity> toys = level.getEntitiesOfClass(SlimeToyEntity.class, getBoundingBox().inflate(6.0D));
        if (toys.isEmpty()) return;
        boolean fav = hasFavoriteToyNearby(level);
        calmDown(fav ? 12 : 5);
        if (fav) {
            addFriendshipPoints(1);
        }
    }

    private void tickCompanionBehavior(ServerLevel level) {
        Player owner = level.getPlayerByUUID(ownerUuid);
        if (owner == null || !owner.isAlive()) return;

        double dist = distanceTo(owner);
        if (dist > 18.0D) {
            this.teleportTo(owner.getX() + (random.nextDouble() - 0.5) * 2.0, owner.getY(), owner.getZ() + (random.nextDouble() - 0.5) * 2.0);
            SlimeRoom.settle(this, level);
        } else if (dist > 3.2D) {
            this.getNavigation().moveTo(owner, 1.3D);
        }

        // Apply species companion mini-buffs every 2 seconds while close to owner
        if (this.tickCount % 40 == 0 && dist <= 10.0D) {
            applyCompanionBuff(owner, level);
        }
    }

    protected void applyCompanionBuff(Player owner, ServerLevel level) {
        switch (getSpecies()) {
            case PINK -> {
                owner.addEffect(new MobEffectInstance(MobEffects.LUCK, 80, 0, true, false));
                // Gentle item magnet aura
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(4.5D))) {
                    Vec3 pull = owner.position().subtract(item.position()).normalize().scale(0.12D);
                    item.setDeltaMovement(item.getDeltaMovement().add(pull));
                }
            }
            case HONEY -> {
                if (owner.getFoodData().getFoodLevel() < 20) {
                    owner.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20, 0, true, false));
                }
            }
            case PUDDLE -> {
                owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false));
                if (owner.isOnFire()) {
                    owner.clearFire();
                    level.sendParticles(ParticleTypes.SPLASH, owner.getX(), owner.getY() + 1.0, owner.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
                }
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Species", getSpecies().getId());
        out.putBoolean("TwinBlue", isTwinBlue());
        if (getSpecies() == SlimeSpecies.FIRE) out.putInt("FireHomeless", fireHomelessTicks);
        out.putBoolean("IsRadiant", isRadiant());
        out.putInt("FriendshipLevel", getFriendshipLevel());
        out.putInt("FriendshipPoints", friendshipPoints);
        out.putBoolean("CompanionMode", isCompanionMode());
        out.putInt("Hunger", getHunger());
        out.putInt("Agitation", getAgitation());
        out.putInt("OutOfWaterTicks", outOfWaterTicks);
        out.putInt("TangleBud", getTangleBud());
        out.putInt("TanglePod", getTanglePod());
        out.putBoolean("Feral", isFeral());
        out.putInt("FeralCalm", feralCalmTicks);
        out.putInt("CrystalPause", crystalPauseTicks);
        out.putInt("SunTicks", sunTicks);
        if (ownerUuid != null) {
            out.putString("OwnerUuid", ownerUuid.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setSpecies(SlimeSpecies.byId(in.getStringOr("Species", getSpecies().getId())));   // no Species (a summon's or a spawn egg's NBT): keep the type's own
        setTwinBlue(in.getBooleanOr("TwinBlue", isTwinBlue()));
        fireHomelessTicks = in.getIntOr("FireHomeless", 0);
        setRadiant(in.getBooleanOr("IsRadiant", false));
        setFriendshipLevel(in.getIntOr("FriendshipLevel", 1));
        this.friendshipPoints = in.getIntOr("FriendshipPoints", 0);
        setCompanionMode(in.getBooleanOr("CompanionMode", false));
        setHunger(in.getIntOr("Hunger", 20));
        setAgitation(in.getIntOr("Agitation", 0));
        this.outOfWaterTicks = in.getIntOr("OutOfWaterTicks", 0);
        setTangleBud(in.getIntOr("TangleBud", 0));
        entityData.set(DATA_TANGLE_POD, in.getIntOr("TanglePod", getTanglePod()));
        setFeral(in.getBooleanOr("Feral", false));
        this.feralCalmTicks = in.getIntOr("FeralCalm", 0);
        this.crystalPauseTicks = in.getIntOr("CrystalPause", 0);
        this.sunTicks = in.getIntOr("SunTicks", 0);
        String ownerStr = in.getStringOr("OwnerUuid", "");
        if (!ownerStr.isEmpty()) {
            try {
                this.ownerUuid = UUID.fromString(ownerStr);
            } catch (IllegalArgumentException ignored) {
                this.ownerUuid = null;
            }
        }
    }

    private void playHappySpeciesVoice(float chance) {
        if (chance < 0.80F && happyVoiceCooldown > 0) return;
        if (random.nextFloat() > chance) return;
        happyVoiceCooldown = 120 + random.nextInt(80);
        SoundEvent sfx;
        float pitch = 1.0F;
        float vol = 0.7F;
        SlimeSpecies sp = getSpecies();
        if (hasSpecies(SlimeSpecies.FIRE)) {
            sfx = McSlimeSounds.SLIME_FIRE_HAPPY.get();
        } else if (hasSpecies(SlimeSpecies.RINGTAIL)) {
            sfx = McSlimeSounds.SLIME_RINGTAIL_WIGGLE.get();
        } else if (hasSpecies(SlimeSpecies.YOLKY)) {
            sfx = McSlimeSounds.SLIME_YOLKY_HAPPY.get();
        } else if (hasSpecies(SlimeSpecies.SABER) && random.nextInt(3) == 0) {
            sfx = McSlimeSounds.SLIME_SABER_ROAR.get();
            vol = 0.65F;
        } else {
            switch (sp) {
                case PINK -> { sfx = McSlimeSounds.SLIME_CLASSIC_HAPPY.get(); pitch = 1.05F; }
                case COTTON -> { sfx = McSlimeSounds.SLIME_COTTON_HOP.get(); pitch = 1.0F; }
                case HONEY -> { sfx = McSlimeSounds.SLIME_CLASSIC_HAPPY.get(); pitch = 0.92F; }
                case TWIN -> { sfx = McSlimeSounds.SLIME_TWIN_HAPPY.get(); pitch = 1.0F; }
                case TABBY -> { sfx = McSlimeSounds.SLIME_CAT_HAPPY.get(); pitch = 1.0F; vol = 0.78F; }
                case HUNTER -> { sfx = McSlimeSounds.SLIME_CAT_HAPPY.get(); pitch = 0.80F; vol = 0.72F; }
                case BATTY -> { sfx = McSlimeSounds.SLIME_BATTY_HAPPY.get(); pitch = 1.0F; vol = 0.70F; }
                case PHOSPHOR -> { sfx = McSlimeSounds.SLIME_FLUTE_CHIME.get(); pitch = 1.10F; vol = 0.62F; }
                case FLUTTER -> { sfx = McSlimeSounds.SLIME_FLUTTER_HAPPY.get(); pitch = 1.0F; vol = 0.72F; }
                case CRYSTAL -> { sfx = McSlimeSounds.SLIME_CRYSTAL_FORM.get(); pitch = 1.0F; vol = 0.72F; }
                case MOSAIC -> { sfx = McSlimeSounds.SLIME_BELL_CHIME.get(); pitch = 1.24F; vol = 0.68F; }
                case PUDDLE -> { sfx = McSlimeSounds.SLIME_PUDDLE_HAPPY.get(); pitch = 1.0F; vol = 0.70F; }
                case ANGLER -> { sfx = McSlimeSounds.SLIME_ANGLER_HAPPY.get(); pitch = 1.0F; }
                case ROCK -> { sfx = McSlimeSounds.SLIME_CLASSIC_HAPPY.get(); pitch = 0.80F; vol = 0.65F; }
                case SHADOW -> { sfx = McSlimeSounds.SLIME_SHADOW_HAPPY.get(); pitch = 1.0F; vol = 0.72F; }
                case HYPER -> { sfx = McSlimeSounds.SLIME_HYPER_CHARGE_VOICE.get(); pitch = 1.0F; vol = 0.6F; }
                case BOOM -> { sfx = McSlimeSounds.SLIME_CLASSIC_HAPPY.get(); pitch = 0.90F; vol = 0.72F; }
                case RAD -> { sfx = McSlimeSounds.SLIME_AURA_SHIMMER.get(); pitch = 1.18F; vol = 0.55F; }
                case QUANTUM -> { sfx = McSlimeSounds.SLIME_AURA_SHIMMER.get(); pitch = 1.35F; vol = 0.55F; }
                case DERVISH -> { sfx = McSlimeSounds.SLIME_SOFT_PUFF.get(); pitch = 0.92F; vol = 0.65F; }
                case TANGLE -> { sfx = McSlimeSounds.SLIME_TANGLE_AURA.get(); pitch = 1.0F; vol = 0.68F; }
                case SLOOMBER -> { sfx = McSlimeSounds.SLIME_SLOOMBER_YAWN.get(); pitch = 1.0F; vol = 0.68F; }
                case SABER -> { sfx = McSlimeSounds.SLIME_SABER_WIGGLE.get(); pitch = 1.0F; vol = 0.72F; }
                default -> { sfx = McSlimeSounds.SLIME_CLASSIC_HAPPY.get(); pitch = 1.0F; }
            }
            if (isRadiant() && random.nextInt(3) == 0) {
                playSound(McSlimeSounds.SLIME_AURA_SHIMMER.get(), 0.45F, 1.15F + random.nextFloat() * 0.15F);
            }
        }
        playSound(sfx, vol * 0.55F, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    private void playSurprisedSpeciesVoice() {
        SoundEvent sfx;
        float pitch = 1.0F;
        float vol = 0.80F;
        SlimeSpecies sp = getSpecies();
        if (hasSpecies(SlimeSpecies.FIRE)) {
            sfx = McSlimeSounds.SLIME_FIRE_SURPRISED.get();
        } else if (hasSpecies(SlimeSpecies.RINGTAIL)) {
            sfx = McSlimeSounds.SLIME_RINGTAIL_SPLAT.get();
        } else if (hasSpecies(SlimeSpecies.YOLKY)) {
            sfx = McSlimeSounds.SLIME_YOLKY_SURPRISED.get();
        } else if (hasSpecies(SlimeSpecies.SABER)) {
            sfx = McSlimeSounds.SLIME_SABER_ROAR.get();
        } else {
            switch (sp) {
                case PINK -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 1.06F; }
                case COTTON -> { sfx = McSlimeSounds.SLIME_COTTON_HIGHJUMP.get(); pitch = 1.0F; }
                case HONEY -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 0.94F; }
                case TWIN -> { sfx = McSlimeSounds.SLIME_TWIN_SURPRISED.get(); pitch = 1.0F; }
                case TABBY -> { sfx = McSlimeSounds.SLIME_CAT_HAPPY.get(); pitch = 1.16F; }
                case HUNTER -> { sfx = McSlimeSounds.SLIME_SABER_ROAR.get(); pitch = 1.32F; vol = 0.65F; }
                case BATTY -> { sfx = McSlimeSounds.SLIME_BATTY_SURPRISED.get(); pitch = 1.0F; }
                case PHOSPHOR -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 1.22F; }
                case FLUTTER -> { sfx = McSlimeSounds.SLIME_FLUTTER_SURPRISED.get(); pitch = 1.0F; }
                case CRYSTAL -> { sfx = McSlimeSounds.SLIME_CRYSTAL_EXPLODE.get(); pitch = 1.0F; vol = 0.75F; }
                case MOSAIC -> { sfx = McSlimeSounds.SLIME_BELL_CHIME.get(); pitch = 1.32F; vol = 0.7F; }
                case PUDDLE -> { sfx = McSlimeSounds.SLIME_PUDDLE_SURPRISED.get(); pitch = 1.0F; vol = 0.72F; }
                case ANGLER -> { sfx = McSlimeSounds.SLIME_ANGLER_SURPRISED.get(); pitch = 1.0F; }
                case ROCK -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 0.78F; }
                case SHADOW -> { sfx = McSlimeSounds.SLIME_SHADOW_SURPRISED.get(); pitch = 1.0F; vol = 0.72F; }
                case BOOM -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 0.90F; }
                case RAD -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 0.94F; }
                case QUANTUM -> { sfx = McSlimeSounds.SLIME_SPARKLE_HAPPY.get(); pitch = 1.35F; }
                case DERVISH -> { sfx = McSlimeSounds.SLIME_SOFT_PUFF.get(); pitch = 1.12F; vol = 0.65F; }
                case TANGLE -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 0.96F; }
                case SLOOMBER -> { sfx = McSlimeSounds.SLIME_SLOOMBER_PUFF.get(); pitch = 1.0F; vol = 0.72F; }
                default -> { sfx = McSlimeSounds.SLIME_CLASSIC_SURPRISED.get(); pitch = 1.0F; }
            }
        }
        playSound(sfx, vol, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        if (isPetrified()) return SoundEvents.STONE_HIT;
        if (hasSpecies(SlimeSpecies.BATTY)) return McSlimeSounds.SLIME_BATTY_DAMAGE.get();
        if (hasSpecies(SlimeSpecies.ANGLER)) return McSlimeSounds.SLIME_ANGLER_DAMAGE.get();
        if (hasSpecies(SlimeSpecies.FIRE)) return McSlimeSounds.SLIME_FIRE_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.YOLKY)) return McSlimeSounds.SLIME_YOLKY_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.PUDDLE)) return McSlimeSounds.SLIME_PUDDLE_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.FLUTTER)) return McSlimeSounds.SLIME_FLUTTER_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.TWIN)) return McSlimeSounds.SLIME_TWIN_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.SHADOW)) return McSlimeSounds.SLIME_SHADOW_SURPRISED.get();
        if (hasSpecies(SlimeSpecies.COTTON)) return McSlimeSounds.SLIME_COTTON_LEAPAWAY.get();
        if (hasSpecies(SlimeSpecies.SABER)) return McSlimeSounds.SLIME_SABER_ROAR.get();
        return McSlimeSounds.SLIME_DAMAGE.get();
    }
}
