package com.pryuan.mcslime.mechanic;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Places that stay as they were built (user 2026-12-24: the long road cannot be dug): nobody digs there, puts a block down, empties or
 * fills a bucket, strips a log, or blows a hole. Players in Creative Mode can. What the mod does itself (doors, walkways that rise) goes on
 * as ever, and so does using what stands there.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class KeptPlaces {
    /**
     * The road from the switch room to the core with the ground on both sides of it, in the buildings' own coordinates ({@code origin_mod_y100}
     * in core_road_mechs.json and core_road_scenery_mechs.json): the road itself, up to over its highest rock, and the bell tower under the
     * switch room, up to over its own roof.
     */
    public static final List<BoundingBox> CORE_ROAD = List.of(new BoundingBox(-60, 20, -560, 179, 220, -119), new BoundingBox(12, 20, -118, 179, 110, 6));

    /** The Grey Labyrinth's, once the buildings are on the map: {@code moved(CORE_ROAD, ...)}. */
    public static final List<BoundingBox> ON_THE_MAP = List.of();

    /** A place for a test, in the level that runs it. */
    @VisibleForTesting
    public record Trial(Level level, BoundingBox box) {}

    @VisibleForTesting
    public static final List<Trial> TEST = new CopyOnWriteArrayList<>();

    private KeptPlaces() {}

    public static List<BoundingBox> moved(List<BoundingBox> boxes, BlockPos by) {
        return boxes.stream().map(b -> b.moved(by.getX(), by.getY(), by.getZ())).toList();
    }

    public static boolean isKept(Level level, BlockPos pos) {
        return isKept(level, pos, 0);
    }

    /** Whether a kept place is here or no more than {@code near} blocks away. */
    private static boolean isKept(Level level, BlockPos pos, int near) {
        if (LabyrinthDimension.isLabyrinth(level)) for (BoundingBox b : ON_THE_MAP) if (b.inflatedBy(near).isInside(pos)) return true;
        for (Trial t : TEST) if (t.level == level && t.box.inflatedBy(near).isInside(pos)) return true;
        return false;
    }

    /** Whether this spot is kept from {@code by}, who may be nobody. */
    public static boolean keeps(Level level, BlockPos pos, @Nullable Entity by) {
        return !(by instanceof Player p && p.isCreative()) && isKept(level, pos);
    }

    /** Both sides: no cracks show. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getPosition().filter(p -> keeps(event.getEntity().level(), p, event.getEntity())).isPresent()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof Level level && keeps(level, event.getPos(), event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        boolean kept = event instanceof BlockEvent.EntityMultiPlaceEvent many
                ? many.getReplacedBlockSnapshots().stream().anyMatch(s -> keeps(level, s.getPos(), event.getEntity())) : keeps(level, event.getPos(), event.getEntity());
        if (kept) event.setCanceled(true);
    }

    /** Stripping, scraping, tilling, flattening. */
    @SubscribeEvent
    public static void onTool(BlockEvent.BlockToolModificationEvent event) {
        if (event.getLevel() instanceof Level level && keeps(level, event.getPos(), event.getPlayer())) event.setCanceled(true);
    }

    /** Buckets and lily pads look for their own spot, and no other event tells of it. */
    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Item item = event.getItemStack().getItem();
        ClipContext.Fluid fluid = item instanceof BucketItem bucket ? bucket.getFluidContext() : item instanceof PlaceOnWaterBlockItem ? ClipContext.Fluid.SOURCE_ONLY : null;
        if (fluid == null) return;
        Player player = event.getEntity();
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(player.blockInteractionRange())), ClipContext.Block.OUTLINE, fluid, player));
        if (hit.getType() != HitResult.Type.BLOCK || !keeps(player.level(), hit.getBlockPos(), player) && !keeps(player.level(), hit.getBlockPos().relative(hit.getDirection()), player)) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    /** Whoever set it off: those who are hurt by it still are. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(p -> isKept(event.getLevel(), p));
    }

    /** Endermen, withers and the like. */
    @SubscribeEvent
    public static void onMobGriefing(EntityMobGriefingEvent event) {
        if (isKept(event.getEntity().level(), event.getEntity().blockPosition())) event.setCanGrief(false);
    }

    /** A piston from outside: it neither pushes anything in here nor pulls anything out. */
    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (event.getPistonMoveType().isExtend ? pushes(level, event) : pulls(level, event)) event.setCanceled(true);
    }

    private static boolean pushes(Level level, PistonEvent.Pre event) {
        if (isKept(level, event.getFaceOffsetPos())) return true;
        PistonStructureResolver moves = event.getStructureHelper();
        return moves != null && moves.resolve() && (moves.getToDestroy().stream().anyMatch(p -> isKept(level, p))
                || moves.getToPush().stream().anyMatch(p -> isKept(level, p) || isKept(level, p.relative(event.getDirection()))));
    }

    /** What it pulls cannot be worked out while its own head is still in the way, so with slime or honey on it a place within its reach is enough. */
    private static boolean pulls(Level level, PistonEvent.Pre event) {
        if (!event.getState().is(Blocks.STICKY_PISTON)) return false;
        BlockPos first = event.getFaceOffsetPos().relative(event.getDirection());
        BlockState state = level.getBlockState(first);
        return !state.isAir() && isKept(level, first, state.isStickyBlock() ? PistonStructureResolver.MAX_PUSH_DEPTH : 0);
    }
}
