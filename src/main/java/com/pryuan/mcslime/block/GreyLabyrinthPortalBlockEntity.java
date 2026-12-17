package com.pryuan.mcslime.block;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Owner of a {@link GreyLabyrinthPortalBlock} and its dwell / teleport tick. */
public class GreyLabyrinthPortalBlockEntity extends BlockEntity {
    private UUID owner;

    public GreyLabyrinthPortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GREY_LABYRINTH_PORTAL.get(), pos, state);
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public UUID getOwner() {
        return owner;
    }

    /**
     * Sends a player whose dwell is done; true if they went. The GameTest server has no labyrinth level, so the tests
     * swap this for a recorder (and put it back).
     */
    public static java.util.function.Predicate<ServerPlayer> send = LabyrinthDimension::teleportToSkyLanding;

    static void serverTick(ServerLevel sl, BlockPos pos, GreyLabyrinthPortalBlockEntity be) {
        if (LabyrinthDimension.isLabyrinth(sl)) return;   // carried in some other way: it does nothing in there
        long now = sl.getGameTime();
        // a copy: sending a player to another dimension takes them out of this level's list mid-loop
        for (ServerPlayer sp : List.copyOf(sl.players())) {
            if (sp.isSpectator() || sp.getBlockX() != pos.getX() || sp.getBlockZ() != pos.getZ()
                    || Math.abs(sp.getY() - (pos.getY() + GreyLabyrinthPortalBlock.STAND_Y)) > 0.6) continue;
            int t = PortalNetwork.step(sp, "grey_labyrinth:" + pos.toShortString(), now);
            if (t <= 0) continue;
            if (t < PortalNetwork.DWELL_TICKS) {
                if (now % 2L == 0L) sl.sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 0.9, sp.getZ(), 2 + t / 2, 0.45, 0.8, 0.45, 0.05);
                continue;
            }
            sl.playSound(null, pos.above(), McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            if (send.test(sp)) {
                PortalNetwork.arrived(sp, now);
                sp.sendOverlayMessage(Component.translatable("message.mcslime.grey_labyrinth_portal.arrived"));
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.putString("Owner", owner.toString());
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        String o = in.getStringOr("Owner", "");
        owner = o.isEmpty() ? null : UUID.fromString(o);
    }

    /** Each player's one Grey Labyrinth Portal (SR2: only one can exist at a time), saved with the overworld. */
    public static final class Placed extends SavedData {
        static final Codec<Placed> CODEC = Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC).xmap(Placed::new, p -> p.byOwner);
        static final SavedDataType<Placed> TYPE = new SavedDataType<>(McSlimeMod.id("grey_labyrinth_portals"), Placed::new, CODEC);

        private final Map<String, GlobalPos> byOwner = new HashMap<>();

        public Placed() {}

        Placed(Map<String, GlobalPos> m) {
            byOwner.putAll(m);
        }

        public static Placed get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
        }

        /** Where the owner's portal stands now, if any. */
        public GlobalPos of(UUID owner) {
            return byOwner.get(owner.toString());
        }

        /**
         * Records the owner's new portal. Their old one, if it still stands, is taken up and given back to them
         * (into their inventory, else dropped at their feet).
         */
        void place(ServerLevel any, ServerPlayer owner, GlobalPos now) {
            GlobalPos old = byOwner.put(owner.getUUID().toString(), now);
            setDirty();
            if (old == null || old.equals(now)) return;
            ServerLevel lv = any.getServer().getLevel(old.dimension());
            if (lv == null) return;
            if (!lv.getBlockState(old.pos()).is(McSlimeBlocks.GREY_LABYRINTH_PORTAL.get())) return;
            lv.removeBlock(old.pos(), false);
            lv.sendParticles(ParticleTypes.REVERSE_PORTAL, old.pos().getX() + 0.5, old.pos().getY() + 0.5, old.pos().getZ() + 0.5,
                    20, 0.4, 0.3, 0.4, 0.05);
            ItemStack back = new ItemStack(McSlimeItems.GREY_LABYRINTH_PORTAL.get());
            if (!owner.getInventory().add(back)) net.minecraft.world.level.block.Block.popResource(owner.level(), owner.blockPosition(), back);
            owner.sendOverlayMessage(Component.translatable("message.mcslime.grey_labyrinth_portal.moved"));
        }
    }
}
