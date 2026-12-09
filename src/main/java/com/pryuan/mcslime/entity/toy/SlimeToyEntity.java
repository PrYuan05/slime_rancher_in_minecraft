package com.pryuan.mcslime.entity.toy;

import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Interactive Slime Toy entity (Beach Ball, Buzzy Bee, Rubber Ducky).
 * - Reduces agitation of nearby slimes (especially favorite species)
 * - Rubber Ducky floats on water surfaces and raises Puddle Slime shyness cap from 3 to 4!
 * - Sneak + right-click picks the toy back up cleanly.
 */
public class SlimeToyEntity extends Mob {
    private static final EntityDataAccessor<String> DATA_TOY_ID =
            SynchedEntityData.defineId(SlimeToyEntity.class, EntityDataSerializers.STRING);

    public SlimeToyEntity(EntityType<? extends SlimeToyEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        // Toys have no autonomous AI goals, but keep aiStep/travel active so physics, boops, and Vacpack suction work.
    }

    public static AttributeSupplier.Builder createToyAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TOY_ID, "beach_ball");
    }

    public String getToyId() { return entityData.get(DATA_TOY_ID); }
    public void setToyId(String id) { entityData.set(DATA_TOY_ID, id); }

    @Override
    public void tick() {
        if (!this.level().isClientSide() && this.isNoAi()) {
            this.setNoAi(false);
        }
        super.tick();
        // Water toys (Rubber Ducky, Beach Ball, Pufferfish) gently bob on top of water pools!
        String toyId = getToyId();
        if (("rubber_ducky".equals(toyId) || "beach_ball".equals(toyId) || "pufferfish".equals(toyId)) && this.isInWater()) {
            Vec3 vel = getDeltaMovement();
            setDeltaMovement(vel.x * 0.9, Math.max(vel.y, 0.06D), vel.z * 0.9);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    public void boopFrom(Vec3 fromPos, double horizPush, double upPush) {
        Vec3 diff = this.position().subtract(fromPos);
        Vec3 flat = new Vec3(diff.x, 0.0D, diff.z);
        Vec3 dir = flat.lengthSqr() > 1.0e-4D ? flat.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        this.setOnGround(false);
        this.setDeltaMovement(dir.x * horizPush, upPush, dir.z * horizPush);
        this.needsSync = true;
        playSound(com.pryuan.mcslime.registry.McSlimeSounds.toyHit(getToyId()), 0.7F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).getItem() instanceof VacpackItem) {
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide()) {
            if (player.isShiftKeyDown()) {
                Item toyItem = McSlimeItems.getToyItem(getToyId());
                if (toyItem != null) {
                    player.addItem(new ItemStack(toyItem));
                }
                playSound(com.pryuan.mcslime.registry.McSlimeSounds.toyHit(getToyId()), 0.7F, 1.1F);
                this.discard();
            } else {
                // Playful boop bounce!
                boopFrom(player.position(), 0.55D, 0.35D);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("ToyId", getToyId());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setToyId(in.getStringOr("ToyId", "beach_ball"));
    }
}
