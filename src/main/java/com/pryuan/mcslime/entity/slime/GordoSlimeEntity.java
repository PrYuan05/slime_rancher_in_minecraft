package com.pryuan.mcslime.entity.slime;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * Giant stationary Gordo Slime! Feed it its strict SR2 diet (favorites count 2x) until it POPs
 * into pure slimes, plorts, and a bonus Slime Toy / Fashion Accessory reward!
 */
public class GordoSlimeEntity extends Mob {
    private static final EntityDataAccessor<String> DATA_SPECIES =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_FED =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GOAL =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.INT);

    /** Ringtail Gordo: 0..PETRIFY_MAX, sunlight stiffening progress (it is a stone statue at PETRIFY_MAX and cannot be fed). */
    private static final EntityDataAccessor<Integer> DATA_PETRIFY_PROG =
            SynchedEntityData.defineId(GordoSlimeEntity.class, EntityDataSerializers.INT);
    public static final int PETRIFY_MAX = 70;

    public static final byte EVENT_GORDO_FEED = 64;
    /** The burst itself: the client draws the soft flash ({@link #clientBurstFx}). */
    public static final byte EVENT_GORDO_BURST = 65;
    /** Set by the client: the burst's glow (the burst_halo particle, McSlimeClient). A no-op on a dedicated server. */
    public static java.util.function.Consumer<GordoSlimeEntity> clientBurstFx = g -> {};
    /** SR2: once full the Gordo holds (straining) for about 2 s before it bursts. */
    public static final int POP_DELAY_TICKS = 42;
    private static final int POP_STRAIN_AT = 22;
    /** Near-full strain groans are spaced out instead of playing on every bite. */
    private static final int STRAIN_GAP_TICKS = 50;
    private int popCountdown = -1;
    private int lastStrainTick = -STRAIN_GAP_TICKS;
    public int clientFeedAnimTicks = 0;
    private String linkId = "";

    public GordoSlimeEntity(EntityType<? extends GordoSlimeEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoAi(true);
        this.refreshDimensions();   // the default SCALE counts for the hitbox too (see BaseSlimeEntity)
    }

    /** It never moves and fills its nook (the Honey cave's reaches into the roof): walls do not choke it. */
    @Override
    public boolean isInWall() { return false; }

    /** Food on the ground it swallows by itself: about 2.9 blocks from its middle, however big its hitbox is. */
    private net.minecraft.world.phys.AABB foodReach() {
        return new net.minecraft.world.phys.AABB(getX() - 2.875D, getY() - 2.5D, getZ() - 2.875D, getX() + 2.875D, getY() + 3.25D, getZ() + 2.875D);
    }

    public static AttributeSupplier.Builder createGordoAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.SCALE, 3.2D * BaseSlimeEntity.BODY_SCALE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIES, SlimeSpecies.PINK.getId());
        builder.define(DATA_FED, 0);
        builder.define(DATA_GOAL, 30);
        builder.define(DATA_PETRIFY_PROG, 0);
    }

    public float getPetrifyProgress01() { return entityData.get(DATA_PETRIFY_PROG) / (float) PETRIFY_MAX; }
    public boolean isPetrified() { return entityData.get(DATA_PETRIFY_PROG) >= PETRIFY_MAX; }

    private void tickPetrify(ServerLevel level) {
        int prog = entityData.get(DATA_PETRIFY_PROG);
        boolean sun = getSpecies() == SlimeSpecies.RINGTAIL && !level.isDarkOutside() && level.canSeeSky(this.blockPosition().above())
                && !com.pryuan.mcslime.ranch.CorralZoneSavedData.isUnderSolarShield(level, this);
        int np = sun ? Math.min(PETRIFY_MAX, prog + 1) : Math.max(0, prog - 2);
        if (np == prog) return;
        if (prog == 0 || (prog == PETRIFY_MAX && np < prog)) playSound(McSlimeSounds.SLIME_RINGTAIL_TRANSFORM.get(), 1.0F, np > prog ? 0.8F : 1.0F);
        entityData.set(DATA_PETRIFY_PROG, np);
        if (np > 0 && np < PETRIFY_MAX && this.tickCount % 4 == 0) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),
                    getX(), getY() + 1.4D, getZ(), 3, 0.9D, 0.9D, 0.9D, 0.03D);
        }
    }

    public SlimeSpecies getSpecies() { return SlimeSpecies.byId(entityData.get(DATA_SPECIES)); }
    public void setSpecies(SlimeSpecies species) {
        entityData.set(DATA_SPECIES, species.getId());
        setFedGoal(goalFor(species));
    }

    /** SR2 wiki burst counts: how many foods a Gordo of this species eats before it bursts. */
    public static int goalFor(SlimeSpecies species) {
        return switch (species) {
            case GOLD -> 6;          // SR2 Gold Gordo: 6 Gilded Ginger
            case FLUTTER -> 15;
            case TANGLE -> 25;
            case HUNTER, HONEY, RINGTAIL, ANGLER, BATTY, BOOM, CRYSTAL, ROCK, TABBY, TWIN,
                 DERVISH, RAD, QUANTUM, MOSAIC, SABER -> 50;
            default -> 30;
        };
    }

    public String getLinkId() { return linkId; }
    public void setLinkId(String linkId) { this.linkId = linkId == null ? "" : linkId.trim(); }
    public int getFedCount() { return entityData.get(DATA_FED); }
    public void setFedCount(int fed) { entityData.set(DATA_FED, fed); }
    public int getFedGoal() { return entityData.get(DATA_GOAL); }
    public void setFedGoal(int goal) { entityData.set(DATA_GOAL, Math.max(1, goal)); }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (clientFeedAnimTicks > 0) clientFeedAnimTicks--;
            if (getSpecies() == SlimeSpecies.SLOOMBER && !isPetrified()) {
                var r = this.getRandom();
                double sc = this.getScale();
                // 審核 P2「Gordo 旁邊還有方形白粒子」：和小 Sloomber 一樣改成零星小星芒（原 CLOUD 方塊雲粒）
                for (int k = 0; k < 1; k++) {
                    if (r.nextInt(5) != 0) continue;
                    double a = r.nextDouble() * Math.PI * 2, rad = (1.0D + r.nextDouble() * 0.6D) * sc * 0.55D;
                    this.level().addParticle(com.pryuan.mcslime.registry.McSlimeParticles.CRYSTAL_GLINT.get(),
                            getX() + Math.cos(a) * rad, getY() + (0.05D + r.nextDouble() * 0.25D) * sc, getZ() + Math.sin(a) * rad,
                            Math.cos(a) * 0.006, 0.006 + r.nextDouble() * 0.006, Math.sin(a) * 0.006);
                }
            }
            return;
        }
        if (this.level() instanceof ServerLevel pl) {
            if (this.tickCount % 20 == 1 && com.pryuan.mcslime.world.archipelago.PortalNetwork.SABER_RETURN.equals(linkId)
                    && com.pryuan.mcslime.progression.ProgressionSavedData.get(pl).isFlagUnlocked(linkId)) {
                discard();   // the Saber moved from the summit to the springs: an older world can hold both, and one of them has burst
                return;
            }
            tickPetrify(pl);
            if (tickPop(pl)) return;
        }
        if (this.tickCount % 10 != 0) return;

        // Automatically consume nearby dropped SR2 food matching diet
        List<ItemEntity> foods = this.level().getEntitiesOfClass(ItemEntity.class, foodReach());
        for (ItemEntity itemEntity : foods) {
            if (tryFeed(itemEntity.getItem(), null)) {
                itemEntity.getItem().shrink(1);
                if (itemEntity.getItem().isEmpty()) itemEntity.discard();
                return;
            }
        }
        // One that eats meat takes the chickens themselves: there are none as items, the Vacpack shoots them alive. Chicks are spared, as by the small slimes
        if (!getSpecies().getDiet().acceptsFoodCategory(SlimeDiet.MEAT) || isPetrified() || isFull()) return;
        for (SRChickenEntity chicken : this.level().getEntitiesOfClass(SRChickenEntity.class, foodReach(), c -> c.isAlive() && !c.isBabyChickadoo())) {
            chicken.discard();
            feedAmount(getSpecies().isFavoriteFood(chicken.getVariant()) ? 2 : 1, null);
            return;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isPetrified()) {
            if (!this.level().isClientSide()) player.sendOverlayMessage(Component.translatable("message.mcslime.gordo_petrified"));
            return InteractionResult.SUCCESS;
        }
        if (!stack.isEmpty() && !this.level().isClientSide() && !isFull()) {
            // Special container feeding for Puddle Gordo (Water Bucket -> Bucket, Water Bottle -> Glass Bottle)
            if (getSpecies() == SlimeSpecies.PUDDLE) {
                if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                    feedAmount(5, player);
                    if (!player.getAbilities().instabuild) {
                        player.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.BUCKET));
                    }
                    return InteractionResult.SUCCESS;
                }
                if (stack.is(net.minecraft.world.item.Items.POTION)) {
                    feedAmount(3, player);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                        player.addItem(new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            if (tryFeed(stack, player)) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    /** Called by Vacpack Water Tank spray when hydrating a Puddle Gordo. */
    public boolean feedWater(Player feeder, int amount) {
        if (getSpecies() != SlimeSpecies.PUDDLE || isPetrified() || isFull() || this.level().isClientSide()) return false;
        feedAmount(amount, feeder);
        return true;
    }

    public boolean tryFeed(ItemStack stack, Player feeder) {
        if (isPetrified() || isFull()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int amount = 0;
        if (getSpecies() == SlimeSpecies.GOLD) {   // only Gilded Ginger
            if (!(McSlimeMod.MODID.equals(key.getNamespace()) && "gilded_ginger".equals(key.getPath()))) return false;
            feedAmount(1, feeder);
            return true;
        }
        if (getSpecies() == SlimeSpecies.PUDDLE) {
            if (stack.is(net.minecraft.world.item.Items.WET_SPONGE)) amount = 4;
            else if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) amount = 5;
            else if (stack.is(net.minecraft.world.item.Items.POTION)) amount = 3;
            else return false;
        } else if (getSpecies() == SlimeSpecies.FIRE) {
            if (stack.is(net.minecraft.world.item.Items.COAL) || stack.is(net.minecraft.world.item.Items.CHARCOAL)) amount = 2;
            else if (stack.is(net.minecraft.world.item.Items.BLAZE_POWDER)) amount = 3;
        }
        if (amount == 0) {
            if (!SlimeFoodRegistry.isSlimeEdibleItem(getSpecies().getDiet(), key.getNamespace(), key.getPath())) {
                return false;
            }
            boolean fav = McSlimeMod.MODID.equals(key.getNamespace()) && getSpecies().isFavoriteFood(key.getPath());
            amount = fav ? 2 : 1;
        }
        feedAmount(amount, feeder);
        return true;
    }

    private void feedAmount(int amount, Player feeder) {
        int nextFed = getFedCount() + Math.max(1, amount);
        setFedCount(nextFed);
        // SR2 feeding is just the Gordo's gulp (no slime chomp layered on top); Puddle keeps its toot.
        if (getSpecies() == SlimeSpecies.PUDDLE) {
            playSound(McSlimeSounds.SLIME_PUDDLE_TOOT.get(), 1.0F, 0.80F + random.nextFloat() * 0.12F);
        }
        playSound(McSlimeSounds.GORDO_GULP.get(), 1.1F, 0.95F + random.nextFloat() * 0.1F);
        if (nextFed < getFedGoal() && nextFed >= (int) (getFedGoal() * 0.70F) && this.tickCount - lastStrainTick >= STRAIN_GAP_TICKS) {
            lastStrainTick = this.tickCount;
            playSound(McSlimeSounds.GORDO_STRAIN.get(), 0.85F, 0.95F + random.nextFloat() * 0.1F);
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.broadcastEntityEvent(this, EVENT_GORDO_FEED);
            serverLevel.sendParticles(
                    getSpecies() == SlimeSpecies.PUDDLE ? ParticleTypes.SPLASH : ParticleTypes.HAPPY_VILLAGER,
                    getX(), getY() + 1.5, getZ(), 8, 0.8, 0.6, 0.8, 0.05);
            if (feeder != null) {
                feeder.sendOverlayMessage(Component.literal(
                        getSpecies().getId().toUpperCase() + " Gordo: " + Math.min(nextFed, getFedGoal()) + " / " + getFedGoal()));
            }
            if (nextFed >= getFedGoal() && popCountdown < 0) {
                popCountdown = POP_DELAY_TICKS;   // hold, strain, then burst in tickPop
            }
        }
    }

    /** Test hook: runs a full Gordo's strain-then-burst countdown right away (game tests can't rely on chunk entity ticking). */
    public static void tickUntilBurst(GordoSlimeEntity gordo) {
        if (!(gordo.level() instanceof ServerLevel level)) return;
        for (int i = 0; i <= POP_DELAY_TICKS + 1 && gordo.isAlive(); i++) gordo.tickPop(level);
    }

    private boolean isFull() {
        return getFedCount() >= getFedGoal();
    }

    /** Full-Gordo countdown: strain groan midway, burst at zero. Also resumes a full Gordo after a reload. Returns true once popped. */
    private boolean tickPop(ServerLevel level) {
        if (!isFull() || isPetrified()) {
            popCountdown = -1;
            return false;
        }
        if (popCountdown < 0) popCountdown = POP_DELAY_TICKS;
        popCountdown--;
        if (popCountdown == POP_STRAIN_AT) {
            playSound(McSlimeSounds.GORDO_STRAIN.get(), 1.0F, 0.95F + random.nextFloat() * 0.1F);
            level.broadcastEntityEvent(this, EVENT_GORDO_FEED);
        }
        if (popCountdown > 0) return false;
        popGordo(level);
        return true;
    }

    /**
     * Puts a burst slime around the Gordo's centre without embedding it in the hillside the Gordo sits against
     * (an embedded slime suffocates on its first tick and stacks hurt yelps over the burst sound).
     */
    private void placeBurstSlime(ServerLevel level, BaseSlimeEntity slime) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double spread = attempt < 4 ? 2.0 : 0.0;
            double lift = attempt < 4 ? 0.5 : 0.5 + (attempt - 3) * getBbHeight() * 0.4;
            slime.setPos(getX() + (random.nextDouble() - 0.5) * spread, getY() + lift, getZ() + (random.nextDouble() - 0.5) * spread);
            if (level.noCollision(slime, slime.getBoundingBox())) return;
        }
        slime.setPos(getX(), getY() + getBbHeight() * 0.8, getZ());
    }

    private void popGordo(ServerLevel level) {
        playSound(McSlimeSounds.GORDO_ECHO_BURST.get(), 1.15F, 1.0F);
        // SR2: a soft flash and a spray of the Gordo's own colours (not vanilla's white explosion puffs)
        level.broadcastEntityEvent(this, EVENT_GORDO_BURST);
        double mid = getY() + getBbHeight() * 0.5;
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(com.pryuan.mcslime.registry.McSlimeParticles.GOO.get(),
                getSpecies().getOuterColor()), getX(), mid, getZ(), 14, getBbWidth() * 0.3, getBbHeight() * 0.25, getBbWidth() * 0.3, 0.35);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(com.pryuan.mcslime.registry.McSlimeParticles.GOO.get(),
                getSpecies().getInnerColor()), getX(), mid, getZ(), 8, getBbWidth() * 0.3, getBbHeight() * 0.25, getBbWidth() * 0.3, 0.3);
        com.pryuan.mcslime.world.RiftWallBurst.burst(level, this);   // Flutter: the wall behind it blows open on the portal room

        if (getSpecies() == SlimeSpecies.GOLD) {   // SR2 Gold Gordo: a shower of gold plorts and emeralds, no slimes
            level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.0, getZ(), new ItemStack(McSlimeItems.GOLD_PLORT.get(), 8)));
            level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.2, getZ(), new ItemStack(net.minecraft.world.item.Items.EMERALD, 12)));
            level.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.2, getZ(), 40, 1.0, 1.0, 1.0, 0.2);
            unlockLinkIfPresent(level);
            this.discard();
            return;
        }
        // Spawn 4 pure slimes
        EntityType<BaseSlimeEntity> slimeType = McSlimeEntities.getSlimeType(getSpecies());
        for (int i = 0; i < 4; i++) {
            BaseSlimeEntity slime = slimeType.create(level, EntitySpawnReason.EVENT);
            if (slime != null) {
                slime.setSpecies(getSpecies());
                placeBurstSlime(level, slime);
                slime.setDeltaMovement((random.nextDouble() - 0.5) * 0.4, 0.45, (random.nextDouble() - 0.5) * 0.4);
                level.addFreshEntity(slime);
            }
        }
        // Drop 6 plorts + species favorite toy reward!
        Item plort = McSlimeItems.getPlortItem(getSpecies());
        if (plort != null) {
            level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.0, getZ(), new ItemStack(plort, 6)));
        }
        Item rewardToy = McSlimeItems.getToyItem(getSpecies().getFavoriteToyId());
        level.addFreshEntity(new ItemEntity(level, getX(), getY() + 1.2, getZ(), new ItemStack(rewardToy)));

        unlockLinkIfPresent(level);
        this.discard();
    }

    private void unlockLinkIfPresent(ServerLevel level) {
        if (!linkId.isBlank()) {
            com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, linkId);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_GORDO_FEED) {
            this.clientFeedAnimTicks = 20;
            return;
        }
        if (id == EVENT_GORDO_BURST) {
            clientBurstFx.accept(this);
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return McSlimeSounds.SLIME_SPLAT_HEAVY.get();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Species", getSpecies().getId());
        out.putInt("Fed", getFedCount());
        out.putInt("Goal", getFedGoal());
        out.putBoolean("GoalV2", true);
        if (!linkId.isBlank()) {
            out.putString("LinkId", linkId);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setSpecies(SlimeSpecies.byId(in.getStringOr("Species", getSpecies().getId())));   // no Species (a summon's or a spawn egg's NBT): keep the type's own
        setFedCount(in.getIntOr("Fed", 0));
        // Saves written before per-species goals stored a flat 30: migrate those to the species value.
        if (in.getBooleanOr("GoalV2", false)) setFedGoal(in.getIntOr("Goal", goalFor(getSpecies())));
        else setFedGoal(goalFor(getSpecies()));
        setLinkId(in.getStringOr("LinkId", ""));
    }
}
