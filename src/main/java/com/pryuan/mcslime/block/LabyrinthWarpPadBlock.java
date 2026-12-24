package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.StoryPortalBlock.Part;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Grey Labyrinth's warp portal, a 3 x 3 SR2 labyrinth teleporter (user #91 round 3: 「做成3*3的傳送門 也參考SR2的圖片」,
 * after SR2's glowing labyrinth portal, docs/sr2_recon/frames/gl_27900.jpg): nine blocks flush with the floor whose tops
 * make one round lilac-stone dais, a raised stone curb round its outer edge, a glowing violet ring and a swirling portal
 * face in the middle (an animated texture: no block entity, so worldgen can place it). Like the story portal it works
 * out its place in the 3 x 3 ({@link StoryPortalBlock.Part}) from its neighbours.
 *
 * <p>#93 round 12: it is the floor of an exit gate's empty doorway, and walking through the doorway (see
 * {@link #playerTick}) sends you out of the labyrinth. As in SR2 there are no warps between the labyrinth's own areas
 * (user #93: 「照SR2做，拿掉內部傳送門」), only its four ways out: the return gates in the Lava Depths and Waterworks
 * arrival caves, the Twin gordo's portal on the Sky plaza to the Rainbow Fields and the Sloomber gordo's one-way portal
 * from Dream Land to the ranch. The links come from {@link LabyrinthLayout#warps()}, keyed by the portal's middle
 * block; it reuses the gadget teleporter's sounds and portal particles.
 */
public class LabyrinthWarpPadBlock extends Block {
    public static final int COOLDOWN_TICKS = 60;
    /** The curb round the portal's outer edge: 3 px wide, 3 px above the floor. */
    private static final int CURB_W = 3, CURB_H = 3;
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    /** Extra links outside the labyrinth (GameTests), keyed by the portal's middle block. */
    private static final Map<Long, BlockPos> EXTRA = new ConcurrentHashMap<>();
    private static final Map<Part, VoxelShape> SHAPES = new EnumMap<>(Part.class);

    static {
        VoxelShape full = Shapes.block();
        VoxelShape n = box(0, 16, 0, 16, 16 + CURB_H, CURB_W), s = box(0, 16, 16 - CURB_W, 16, 16 + CURB_H, 16);
        VoxelShape e = box(16 - CURB_W, 16, 0, 16, 16 + CURB_H, 16), w = box(0, 16, 0, CURB_W, 16 + CURB_H, 16);
        for (Part p : Part.values()) {
            VoxelShape sh = full;
            String id = p.getSerializedName();
            if (p != Part.CENTER && p != Part.SINGLE) {
                if (id.contains("north")) sh = Shapes.or(sh, n);
                if (id.contains("south")) sh = Shapes.or(sh, s);
                if (id.contains("east")) sh = Shapes.or(sh, e);
                if (id.contains("west")) sh = Shapes.or(sh, w);
            }
            SHAPES.put(p, sh);
        }
    }

    public LabyrinthWarpPadBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(StoryPortalBlock.PART).beam() ? 12 : 8));
        registerDefaultState(stateDefinition.any().setValue(StoryPortalBlock.PART, Part.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(StoryPortalBlock.PART);
    }

    public static Part partAt(BlockGetter level, BlockPos pos) {
        BlockState self = level.getBlockState(pos);
        Block b = self.getBlock();
        return Part.of(level.getBlockState(pos.north()).is(b), level.getBlockState(pos.south()).is(b),
                level.getBlockState(pos.east()).is(b), level.getBlockState(pos.west()).is(b));
    }

    /** The part of the block at offset (dx, dz) from the middle of a 3 x 3 portal. */
    public static Part partOf(int dx, int dz) {
        return Part.of(dz > -1, dz < 1, dx < 1, dx > -1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        Level l = ctx.getLevel();
        return defaultBlockState().setValue(StoryPortalBlock.PART, Part.of(l.getBlockState(p.north()).is(this),
                l.getBlockState(p.south()).is(this), l.getBlockState(p.east()).is(this), l.getBlockState(p.west()).is(this)));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (dir.getAxis().isHorizontal()) return state.setValue(StoryPortalBlock.PART, partAt(level, pos));
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(StoryPortalBlock.PART));
    }

    /** The middle block of the portal this part belongs to. */
    public static BlockPos middle(BlockState state, BlockPos pos) {
        String id = state.getValue(StoryPortalBlock.PART).getSerializedName();
        int dx = id.contains("east") ? -1 : id.contains("west") ? 1 : 0;
        int dz = id.contains("north") ? 1 : id.contains("south") ? -1 : 0;
        return pos.offset(dx, 0, dz);
    }

    /** Links the portal whose middle is {@code from} to an arrival point {@code to} (the block the player lands on top of). */
    public static void link(BlockPos from, BlockPos to) { EXTRA.put(from.asLong(), to.immutable()); }


    public static void unlink(BlockPos from) { EXTRA.remove(from.asLong()); EXTRA_EXIT.remove(from.asLong()); }

    /** Extra exits outside the labyrinth (GameTests): the portal whose middle is {@code from} leads out by {@code exit}. */
    private static final Map<Long, String> EXTRA_EXIT = new ConcurrentHashMap<>();

    public static void linkExit(BlockPos from, String exit) { EXTRA_EXIT.put(from.asLong(), exit); }

    /** The way out of the labyrinth the portal whose middle is {@code middle} is (a {@link LabyrinthLayout.Warp} exit), or null. */
    public static String exitAt(Level level, BlockPos middle) {
        String extra = EXTRA_EXIT.get(middle.asLong());
        if (extra != null) return extra;
        if (!level.dimension().equals(LabyrinthDimension.LEVEL)) return null;
        for (LabyrinthLayout.Warp w : LabyrinthLayout.get().warps())
            if (w.x() == middle.getX() && w.y() == middle.getY() && w.z() == middle.getZ() && w.exits()) return w.exit();
        return null;
    }

    /** Where an exit lands: the level and the floor block the player stands on. */
    public record Landing(ServerLevel level, BlockPos floor) {}

    /** Where Rainbow Fields' exit lands (x, z): south of the Conservatory plateau, through its south rim gap. */
    public static final int RAINBOW_X = 0, RAINBOW_Z = 112;

    /**
     * The landing of a way out (SR2's labyrinth exits, #93 round 8): back through the entrance you came in by (the
     * overworld gate's recorded spot, else the ranch), the Rainbow Fields below the Conservatory (the Twin gordo's
     * portal), or the ranch itself (the Sloomber gordo's one-way portal home).
     */
    public static Landing landing(net.minecraft.server.MinecraftServer server, String exit) {
        ServerLevel ow = server.overworld();
        BlockPos spawn = ow.getRespawnData().pos();
        if (exit.equals(LabyrinthLayout.Warp.EXIT_ENTRY_LAVA) || exit.equals(LabyrinthLayout.Warp.EXIT_ENTRY_WATER)) {
            String id = exit.equals(LabyrinthLayout.Warp.EXIT_ENTRY_LAVA) ? "portal:labyrinth_lava_overworld" : "portal:labyrinth_water_overworld";
            var a = com.pryuan.mcslime.progression.ProgressionSavedData.get(ow).getAnchor(id)
                    .filter(g -> g.dimension().equals(Level.OVERWORLD));
            if (a.isPresent()) return new Landing(ow, a.get().pos().below());   // the anchor is the spot over the gate's pad
        }
        BlockPos col = switch (exit) {
            case LabyrinthLayout.Warp.EXIT_RAINBOW -> new BlockPos(RAINBOW_X, 0, RAINBOW_Z);
            default -> spawn;
        };
        // land on dry ground: the column itself, else the nearest dry one in rings out to 24 (#93 round 9: the Rainbow
        // Fields spot had a pond on it)
        for (int r = 0; r <= 24; r += 2) for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            int x = col.getX() + dx, z = col.getZ() + dz;
            ow.getChunk(x >> 4, z >> 4);
            int top = ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            BlockPos floor = new BlockPos(x, top, z);
            boolean dry = true;   // the spot and the 3 x 3 round it: not at a pond's edge either (#93 round 10)
            for (int ax = -1; ax <= 1 && dry; ax++) for (int az = -1; az <= 1 && dry; az++)
                dry = ow.getFluidState(floor.offset(ax, 0, az)).isEmpty() && ow.getFluidState(floor.offset(ax, 1, az)).isEmpty();
            if (dry) return new Landing(ow, floor);
        }
        int top = ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ()) - 1;
        return new Landing(ow, new BlockPos(col.getX(), top, col.getZ()));
    }

    /** Where the portal whose middle is {@code middle} sends a player (the floor block they land on), or null. */
    public static BlockPos target(Level level, BlockPos middle) {
        BlockPos extra = EXTRA.get(middle.asLong());
        if (extra != null) return extra;
        if (!level.dimension().equals(LabyrinthDimension.LEVEL)) return null;
        for (LabyrinthLayout.Warp w : LabyrinthLayout.get().warps())
            if (w.x() == middle.getX() && w.y() == middle.getY() && w.z() == middle.getZ()) return new BlockPos(w.tx(), w.ty(), w.tz());
        return null;
    }

    /** Per player: {x, z, game time} last tick, to see which side of a doorway they were on. */
    private static final Map<UUID, double[]> LAST = new ConcurrentHashMap<>();

    /**
     * The middle pad block of the gate whose doorway veil is at {@code pos}, or null when {@code pos} holds no veil. In
     * the labyrinth the gate whose ring hole holds {@code pos} (round 14: the hole is a 9-wide disc, wider than the
     * pad); elsewhere (GameTests) the pad straight below.
     */
    public static BlockPos doorwayMiddle(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof LabyrinthWarpLightBlock) || st.getValue(LabyrinthWarpLightBlock.PART) == LabyrinthWarpLightBlock.KEYSTONE) return null;
        if (level.dimension().equals(LabyrinthDimension.LEVEL))
            for (LabyrinthLayout.Warp w : LabyrinthLayout.get().warps()) {
                int du = w.opensNorthSouth() ? pos.getX() - w.x() : pos.getZ() - w.z();
                int df = w.opensNorthSouth() ? pos.getZ() - w.z() : pos.getX() - w.x();
                if (df == 0 && LabyrinthLayout.Warp.inHole(du, pos.getY() - w.y())) return new BlockPos(w.x(), w.y(), w.z());
            }
        for (int dy = 1; dy <= 12; dy++) {
            BlockPos q = pos.below(dy);
            BlockState qs = level.getBlockState(q);
            if (qs.getBlock() instanceof LabyrinthWarpPadBlock) return middle(qs, q);
            if (!(qs.getBlock() instanceof LabyrinthWarpLightBlock)) return null;
        }
        return null;
    }

    /**
     * Called every server tick for each player in the labyrinth (and by the GameTests). #93 round 12 (user:
     * 「圓拱是空的，玩家走過門洞就自動被傳送」): a gate's doorway is empty, and walking through it warps you: when the
     * player's feet or head are in the doorway's veil and they have crossed its middle plane since last tick. Standing
     * beside the ring, or in front of the doorway, or on the pad without crossing, does nothing. Returns whether this
     * call warped them.
     */
    public static boolean playerTick(ServerLevel level, Player player) {
        UUID id = player.getUUID();
        long now = level.getGameTime();
        double[] last = LAST.put(id, new double[]{player.getX(), player.getZ(), now});
        if (now < COOLDOWN_UNTIL.getOrDefault(id, 0L)) return false;
        BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.1, player.getZ());
        BlockPos veil = feet, mid = doorwayMiddle(level, feet);
        if (mid == null) { veil = feet.above(); mid = doorwayMiddle(level, veil); }
        if (mid == null || last == null || now - (long) last[2] > 2) return false;
        boolean alongX = level.getBlockState(veil).getValue(LabyrinthWarpLightBlock.AXIS) == net.minecraft.core.Direction.Axis.X;
        double plane = (alongX ? veil.getZ() : veil.getX()) + 0.5;
        double was = (alongX ? last[1] : last[0]) - plane, is = (alongX ? player.getZ() : player.getX()) - plane;
        if (was == 0 || Math.signum(was) == Math.signum(is)) return false;
        String exit = exitAt(level, mid);
        Landing out = exit != null ? landing(level.getServer(), exit) : null;
        BlockPos to = out != null ? out.floor() : target(level, mid);
        if (to == null) return false;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp
                && com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.blocksTravel(sp)) return false;
        ServerLevel destLevel = out != null ? out.level() : level;
        COOLDOWN_UNTIL.put(id, now + COOLDOWN_TICKS);
        level.playSound(null, mid.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, mid.getX() + 0.5, mid.getY() + 1.2, mid.getZ() + 0.5, 40, 0.8, 0.8, 0.8, 0.05);
        player.teleportTo(destLevel, to.getX() + 0.5, to.getY() + 1.05, to.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), false);
        player.fallDistance = 0.0F;
        destLevel.sendParticles(ParticleTypes.PORTAL, to.getX() + 0.5, to.getY() + 1.0, to.getZ() + 0.5, 24, 0.4, 0.6, 0.4, 0.1);
        destLevel.playSound(null, to.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendOverlayMessage(Component.translatable("message.mcslime.labyrinth_warp.warped"));
        return true;
    }

    /** The swirl breathes out particles from the middle; the ring's blocks now and then send up a spark. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Part part = state.getValue(StoryPortalBlock.PART);
        if (part.beam()) {
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = 0.3 + random.nextDouble() * (part == Part.CENTER ? 1.0 : 0.3);
                level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.5 + Math.cos(a) * r, pos.getY() + 1.05,
                        pos.getZ() + 0.5 + Math.sin(a) * r, -Math.sin(a) * 0.3, 0.25, Math.cos(a) * 0.3);
            }
            if (random.nextInt(4) == 0)
                level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.2, pos.getY() + 1.1,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.2, 0, 0.05, 0);
        } else if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.WITCH, pos.getX() + random.nextDouble(), pos.getY() + 1.15, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
        }
    }
}
