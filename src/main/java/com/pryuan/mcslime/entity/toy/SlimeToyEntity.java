package com.pryuan.mcslime.entity.toy;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
        this.setNoAi(true);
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
        super.tick();
        // Rubber Ducky gently bobs on top of water pools!
        if ("rubber_ducky".equals(getToyId()) && this.isInWater()) {
            Vec3 vel = getDeltaMovement();
            setDeltaMovement(vel.x * 0.9, Math.max(vel.y, 0.06D), vel.z * 0.9);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide() && hand == InteractionHand.MAIN_HAND) {
            if (player.isShiftKeyDown()) {
                Item toyItem = McSlimeItems.getToyItem(getToyId());
                if (toyItem != null) {
                    player.addItem(new ItemStack(toyItem));
                }
                playSound(SoundEvents.ITEM_PICKUP, 0.8F, 1.3F);
                this.discard();
                return InteractionResult.SUCCESS;
            } else {
                // Playful boop bounce!
                Vec3 push = this.position().subtract(player.position()).normalize();
                this.setDeltaMovement(push.x * 0.35, 0.3, push.z * 0.35);
                playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.7F, 1.6F);
                return InteractionResult.SUCCESS;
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
