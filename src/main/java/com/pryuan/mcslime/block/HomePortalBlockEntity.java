package com.pryuan.mcslime.block;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Owner of a {@link HomePortalBlock} and its dwell / teleport tick. */
public class HomePortalBlockEntity extends BlockEntity {
    /** Where a lone home portal leads: the middle of the spawn plateau. */
    public static final BlockPos PLATEAU_SPOT = new BlockPos(0, ArchipelagoTopology.CONSERVATORY_PLATEAU_Y + 1, 12);

    private UUID owner;

    public HomePortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.HOME_PORTAL.get(), pos, state);
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    static void serverTick(ServerLevel sl, BlockPos pos, HomePortalBlockEntity be) {
        long now = sl.getGameTime();
        // a copy: sending a player to another dimension takes them out of this level's list mid-loop
        for (ServerPlayer sp : java.util.List.copyOf(sl.players())) {
            if (sp.isSpectator() || sp.getBlockX() != pos.getX() || sp.getBlockZ() != pos.getZ()
                    || Math.abs(sp.getY() - (pos.getY() + 1)) > 0.6) continue;
            int t = PortalNetwork.step(sp, "home:" + pos.toShortString(), now);
            if (t <= 0) continue;
            if (t < PortalNetwork.DWELL_TICKS) {
                if (now % 2L == 0L) sl.sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 0.9, sp.getZ(), 2 + t / 2, 0.45, 0.8, 0.45, 0.05);
                continue;
            }
            GlobalPos to = be.owner == null ? null : Pairs.get(sl).partner(sl, be.owner, GlobalPos.of(sl.dimension(), pos));
            ServerLevel dest = to == null ? sl.getServer().overworld() : sl.getServer().getLevel(to.dimension());
            if (dest == null) dest = sl.getServer().overworld();
            BlockPos target = to == null ? PLATEAU_SPOT : to.pos().above();
            dest.getChunk(target.getX() >> 4, target.getZ() >> 4);
            sl.playSound(null, pos.above(), McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.teleportTo(dest, target.getX() + 0.5, target.getY() + 0.1, target.getZ() + 0.5, Set.of(), sp.getYRot(), sp.getXRot(), false);
            } else {
                sp.setPos(target.getX() + 0.5, target.getY() + 0.1, target.getZ() + 0.5);
            }
            sp.fallDistance = 0.0F;
            PortalNetwork.arrived(sp, now);
            dest.playSound(null, target, McSlimeSounds.TELEPORTER_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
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

    /** Each player's two newest home portals (world-wide, saved with the overworld). */
    public static final class Pairs extends SavedData {
        static final Codec<Pairs> CODEC = Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC.listOf())
                .xmap(Pairs::new, p -> p.byOwner);
        static final SavedDataType<Pairs> TYPE = new SavedDataType<>(McSlimeMod.id("home_portals"), Pairs::new, CODEC);

        private final Map<String, List<GlobalPos>> byOwner = new HashMap<>();

        public Pairs() {}

        Pairs(Map<String, List<GlobalPos>> m) {
            m.forEach((k, v) -> byOwner.put(k, new ArrayList<>(v)));
        }

        public static Pairs get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
        }

        void add(UUID owner, GlobalPos pos) {
            List<GlobalPos> l = byOwner.computeIfAbsent(owner.toString(), k -> new ArrayList<>());
            l.remove(pos);
            l.add(pos);
            while (l.size() > 2) l.remove(0);
            setDirty();
        }

        /** The owner's other home portal that still stands, or null. */
        GlobalPos partner(ServerLevel any, UUID owner, GlobalPos self) {
            List<GlobalPos> l = byOwner.get(owner.toString());
            if (l == null) return null;
            for (GlobalPos g : List.copyOf(l)) {
                if (g.equals(self)) continue;
                ServerLevel lv = any.getServer().getLevel(g.dimension());
                if (lv != null && lv.getBlockState(g.pos()).is(McSlimeBlocks.HOME_PORTAL.get())) return g;
                l.remove(g);   // broken since: forget it
                setDirty();
            }
            return null;
        }
    }
}
