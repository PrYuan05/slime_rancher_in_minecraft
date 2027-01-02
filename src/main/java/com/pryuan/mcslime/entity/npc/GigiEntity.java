package com.pryuan.mcslime.entity.npc;

import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Gigi, the translucent holographic guardian NPC inside the Grey Labyrinth Prisma Core.
 * The one in the Prisma Core tells of the five bells and the Nullifier when she is first spoken to there, and from then on accepts
 * 3x {@code mcslime:prisma_plort} to unlock {@code flag:nullifier_unlocked}, its blueprint (SR2's order; user 2026-12-25:
 * 「可以，核心才給」): anyone can then make Nullifiers at a Refinery, as many as they like. A world that has the blueprint keeps it.
 * She also starts the battle, when asked to ({@link GigiTalk}). A Gigi elsewhere only sends players to the core.
 * So does the one over a {@link com.pryuan.mcslime.block.GigiProjectorBlock}, wherever it stands: she takes no plorts, gives no blueprint,
 * starts no battle and lasts as long as her lamp shines ({@link #over}).
 */
public class GigiEntity extends PathfinderMob {
    public static final String FLAG_NULLIFIER_UNLOCKED = "flag:nullifier_unlocked";
    /** Someone in this world has spoken to her in the Prisma Core. */
    public static final String FLAG_MET = "flag:gigi_met";
    public static final int REQUIRED_PRISMA_PLORTS = 3;
    /** Ticks in which her picture goes out. */
    public static final int FADE = 8;
    private static final EntityDataAccessor<Boolean> FADING = SynchedEntityData.defineId(GigiEntity.class, EntityDataSerializers.BOOLEAN);

    /** The lamp that shows her, and where; null: she needs none, as the one in the Prisma Core. */
    private @Nullable BlockPos projector;
    private Vec3 lens = Vec3.ZERO;
    private int faded;
    /** Whom the one over a lamp has just answered, and when: a button held down does not make her say it again and again. */
    private int answered = -1;
    private long answeredAt;

    public GigiEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    /** Lets a projector show her. */
    public static @Nullable GigiEntity over(ServerLevel level, BlockPos projector, Vec3 lens) {
        GigiEntity gigi = McSlimeEntities.GIGI.get().create(level, EntitySpawnReason.TRIGGERED);
        if (gigi == null) return null;
        gigi.projector = projector.immutable();
        gigi.lens = lens;
        gigi.blocksBuilding = false;
        gigi.setNoAi(true);
        gigi.snapTo(lens);
        return level.addFreshEntity(gigi) ? gigi : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(FADING, false);
    }

    /** Lets her picture go out: in {@link #FADE} ticks she is gone. */
    public void fade() {
        entityData.set(FADING, true);
    }

    public boolean isFading() {
        return entityData.get(FADING);
    }

    /** How much of her picture is left, 1 to 0. */
    public float shown(float partialTick) {
        return isFading() ? Math.max(0.0F, 1.0F - (faded + partialTick) / FADE) : 1.0F;
    }

    /** Only a picture that a projector throws; the client cannot tell. */
    public boolean isProjected() { return projector != null; }

    /** A picture that a projector throws is never saved: the lamp makes it anew. */
    @Override
    public boolean save(ValueOutput output) {
        return projector == null && super.save(output);
    }

    @Override
    public boolean canBeLeashed() {
        return projector == null && super.canBeLeashed();
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return projector != null || super.ignoreExplosion(explosion);
    }

    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (isFading() && ++faded >= FADE && !level().isClientSide()) discard();
        if (projector != null) {
            if (!position().equals(lens)) snapTo(lens);
            if (tickCount % 5 == 0 && !(level().getBlockEntity(projector) instanceof GigiProjectorBlockEntity lamp && lamp.shown() == this)) fade();
            return;
        }
        if (this.level() instanceof ServerLevel sl && this.tickCount % 15 == 0) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.1, getZ(), 2, 0.25, 0.35, 0.25, 0.01);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(this.level() instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        return interactWithPlayer(sl, sp, player.getItemInHand(hand), ProgressionSavedData.get(sl));
    }

    /** Whether she stands in the Prisma Core: the hall there is, or one with SR2's battle that is no test ground. */
    private boolean atCore(ServerLevel sl) {
        CoreFightArenas.Arena hall = CoreFightArenas.get(sl).at(position());
        return hall != null ? !hall.practice() : GigiTalk.atCore(sl.dimension(), position());
    }

    /** {@code data}: the world's own progress; tests bring one of theirs. */
    public InteractionResult interactWithPlayer(ServerLevel sl, ServerPlayer sp, ItemStack held, ProgressionSavedData data) {
        if (projector != null) {   // one that knows its place has a talk of its own; any other only lines the game has already
            boolean again = answered == sp.getId() && sl.getGameTime() - answeredAt < 20;
            answered = sp.getId();
            answeredAt = sl.getGameTime();
            if (again || sl.getBlockEntity(projector) instanceof GigiProjectorBlockEntity lamp && com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk.talk(sl, sp, lamp)) return InteractionResult.SUCCESS;
            sendChat(sp, data.isLabyrinthStabilized() ? Component.translatable("dialogue.mcslime.gigi.stabilized")
                    : data.isFlagUnlocked(FLAG_NULLIFIER_UNLOCKED) ? Component.translatable("dialogue.mcslime.gigi.harmonizers_hint")
                    : Component.translatable("dialogue.mcslime.gigi.find_core"));
            return InteractionResult.SUCCESS;
        }
        boolean blueprint = data.isFlagUnlocked(FLAG_NULLIFIER_UNLOCKED), atCore = atCore(sl), met = data.isFlagUnlocked(FLAG_MET);
        if (!blueprint && atCore && met && held.is(McSlimeItems.PRISMA_PLORT.get()) && held.getCount() >= REQUIRED_PRISMA_PLORTS) {
            if (!sp.isCreative()) held.shrink(REQUIRED_PRISMA_PLORTS);
            unlock(sl, data, FLAG_NULLIFIER_UNLOCKED);
            sl.playSound(null, blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.GIGI_AWARD.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            sl.sendParticles(ParticleTypes.GLOW, getX(), getY() + 1.2, getZ(), 28, 0.45, 0.5, 0.45, 0.05);
            sendChat(sp, Component.translatable("dialogue.mcslime.gigi.nullifier_unlocked"));
            com.pryuan.mcslime.network.SyncProgressionPayload.syncToAll(sl);
            return InteractionResult.SUCCESS;
        }
        boolean busy = data.isPurificationActive();   // no time for long talks in a battle
        if (!blueprint && !busy) sendChat(sp, !atCore ? Component.translatable("dialogue.mcslime.gigi.find_core")
                : Component.translatable(met ? "dialogue.mcslime.gigi.need_prisma" : "dialogue.mcslime.gigi.first_talk", REQUIRED_PRISMA_PLORTS));
        if (atCore && !met && !busy) unlock(sl, data, FLAG_MET);

        if (com.pryuan.mcslime.mechanic.corefight.CoreFightTalk.talk(sl, sp, position(), data) != null) return InteractionResult.SUCCESS;   // she stands in a hall with SR2's battle
        GigiTalk.Talk talk = GigiTalk.atCore(sl.dimension(), position()) ? GigiTalk.talk(sl, sp, data) : null;   // null: a Gigi set down elsewhere, who has no battle to start
        if (talk == GigiTalk.Talk.BATTLE_RUNNING) return InteractionResult.SUCCESS;
        if (data.isLabyrinthStabilized()) sendChat(sp, Component.translatable("dialogue.mcslime.gigi.stabilized"));
        else if (blueprint && talk != GigiTalk.Talk.READY) sendChat(sp, Component.translatable("dialogue.mcslime.gigi.harmonizers_hint"));
        return InteractionResult.SUCCESS;
    }

    private static void unlock(ServerLevel sl, ProgressionSavedData data, String flag) {
        if (data == ProgressionSavedData.get(sl)) LinkNodeManager.unlock(sl, flag);   // tells the world's listeners too
        else data.unlockFlag(flag);
    }

    private static void sendChat(ServerPlayer sp, Component msg) {
        if (sp.connection != null && !sp.isFakePlayer()) {
            sp.sendSystemMessage(msg);
        }
    }
}
