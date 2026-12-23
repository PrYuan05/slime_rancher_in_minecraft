package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Connectable Villager Plort Market Board (Partner's machines_plan.md §2):
 * - Single 1×1 panel: shows 1 pinned plort icon + emerald price + trend arrow.
 * - Connected W×H panels (same facing, auto-connecting via up/down/left/right): merges seamlessly into ONE framed
 *   chalkboard displaying ALL 24 plort prices in multi-column list mode with automatic & manual paging!
 */
public class PlortMarketBoardBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    private static final VoxelShape SHAPE_SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 1.0);
    private static final VoxelShape SHAPE_NORTH = Block.box(0.0, 0.0, 15.0, 16.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_EAST = Block.box(0.0, 0.0, 0.0, 1.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_WEST = Block.box(15.0, 0.0, 0.0, 16.0, 16.0, 16.0);

    public PlortMarketBoardBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(LEFT, false)
                .setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // like a wall sign: clicking the side of a block mounts the board flat on that face
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite();
        return computeConnections(context.getLevel(), context.getClickedPos(),
                this.defaultBlockState().setValue(FACING, facing));
    }

    private static boolean sameBoard(LevelAccessor level, BlockPos pos, Direction facing) {
        BlockState st = level.getBlockState(pos);
        return st.getBlock() instanceof PlortMarketBoardBlock && st.getValue(FACING) == facing;
    }

    public static BlockState computeConnections(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Direction leftDir = facing.getClockWise();
        Direction rightDir = facing.getCounterClockWise();
        return state
                .setValue(UP, sameBoard(level, pos.above(), facing))
                .setValue(DOWN, sameBoard(level, pos.below(), facing))
                .setValue(LEFT, sameBoard(level, pos.relative(leftDir), facing))
                .setValue(RIGHT, sameBoard(level, pos.relative(rightDir), facing));
    }

    /**
     * Recomputes up/down/left/right connections AND assigns top-left controller + W×H dimensions across the connected board!
     */
    public static void refreshConnectedGroup(ServerLevel level, BlockPos startPos) {
        BlockState startState = level.getBlockState(startPos);
        if (!(startState.getBlock() instanceof PlortMarketBoardBlock)) return;
        Direction facing = startState.getValue(FACING);
        Direction leftDir = facing.getClockWise();
        Direction rightDir = facing.getCounterClockWise();

        // BFS all connected same-facing boards in this plane
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        visited.add(startPos);
        queue.add(startPos);
        while (!queue.isEmpty() && visited.size() < 36) {
            BlockPos cur = queue.poll();
            for (BlockPos nb : new BlockPos[]{cur.above(), cur.below(), cur.relative(leftDir), cur.relative(rightDir)}) {
                if (!visited.contains(nb) && sameBoard(level, nb, facing)) {
                    visited.add(nb);
                    queue.add(nb);
                }
            }
        }

        // Update connection properties for every panel
        for (BlockPos p : visited) {
            BlockState st = level.getBlockState(p);
            BlockState updated = computeConnections(level, p, st);
            if (!updated.equals(st)) {
                level.setBlock(p, updated, 3);
            }
        }

        // Find top-left panel (max Y, then furthest along leftDir)
        BlockPos topLeft = startPos;
        for (BlockPos p : visited) {
            if (p.getY() > topLeft.getY()) {
                topLeft = p;
            } else if (p.getY() == topLeft.getY()) {
                int deltaRight = (p.getX() - topLeft.getX()) * rightDir.getStepX()
                        + (p.getZ() - topLeft.getZ()) * rightDir.getStepZ();
                if (deltaRight < 0) topLeft = p;
            }
        }

        // Measure contiguous W (along rightDir) and H (downward) from topLeft
        int width = 1;
        while (visited.contains(topLeft.relative(rightDir, width))) width++;
        int height = 1;
        while (true) {
            boolean fullRow = true;
            for (int c = 0; c < width; c++) {
                if (!visited.contains(topLeft.relative(rightDir, c).below(height))) {
                    fullRow = false;
                    break;
                }
            }
            if (!fullRow) break;
            height++;
        }

        // Assign topLeft as controller (W×H) and all other panels as non-controllers
        for (BlockPos p : visited) {
            if (level.getBlockEntity(p) instanceof PlortMarketDisplayBlockEntity be) {
                boolean isCtrl = p.equals(topLeft);
                be.setBoardLayout(isCtrl, isCtrl ? width : 1, isCtrl ? height : 1, level);
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel sl) {
            refreshConnectedGroup(sl, pos);
        }
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof ServerLevel sl) {
            Direction facing = state.getValue(FACING);
            for (BlockPos nb : new BlockPos[]{pos.above(), pos.below(),
                    pos.relative(facing.getClockWise()), pos.relative(facing.getCounterClockWise())}) {
                if (sameBoard(sl, nb, facing)) {
                    refreshConnectedGroup(sl, nb);
                }
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlortMarketDisplayBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> SHAPE_NORTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_SOUTH;
        };
    }

    @Nullable
    private PlortMarketDisplayBlockEntity findController(ServerLevel level, BlockPos pos, Direction facing) {
        Direction leftDir = facing.getClockWise();
        Direction rightDir = facing.getCounterClockWise();
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        visited.add(pos);
        queue.add(pos);
        while (!queue.isEmpty() && visited.size() < 36) {
            BlockPos cur = queue.poll();
            if (level.getBlockEntity(cur) instanceof PlortMarketDisplayBlockEntity be && be.isController()) {
                return be;
            }
            for (BlockPos nb : new BlockPos[]{cur.above(), cur.below(), cur.relative(leftDir), cur.relative(rightDir)}) {
                if (!visited.contains(nb) && sameBoard(level, nb, facing)) {
                    visited.add(nb);
                    queue.add(nb);
                }
            }
        }
        return level.getBlockEntity(pos) instanceof PlortMarketDisplayBlockEntity be ? be : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            String speciesId = key.getPath().substring(0, key.getPath().length() - "_plort".length());
            SlimeSpecies species = SlimeSpecies.byId(speciesId);
            if (species != null) {
                if (level instanceof ServerLevel serverLevel) {
                    PlortMarketDisplayBlockEntity ctrl = findController(serverLevel, pos, state.getValue(FACING));
                    if (ctrl != null) {
                        ctrl.setPinnedSpecies(species, serverLevel);
                        player.sendOverlayMessage(Component.literal(
                                "§a已將【" + stack.getHoverName().getString() + "】釘選至看板第一格：今日 " + ctrl.getDisplayPrice() + " 綠寶石"));
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            PlortMarketDisplayBlockEntity ctrl = findController(serverLevel, pos, state.getValue(FACING));
            if (ctrl != null && ctrl.getBoardWidth() * ctrl.getBoardHeight() >= 2 && !player.isShiftKeyDown()) {
                ctrl.nextPage(serverLevel);
                ctrl.refreshAllPrices(serverLevel);
                player.sendOverlayMessage(Component.translatable("message.mcslime.plort_board.next_page",
                        KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.AQUA));
                return InteractionResult.SUCCESS;
            }
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            String mode = (ctrl != null && ctrl.getBoardWidth() * ctrl.getBoardHeight() >= 2)
                    ? "相連清單看板 " + ctrl.getBoardWidth() + "×" + ctrl.getBoardHeight()
                    : "單格行情看板";
            player.sendSystemMessage(Component.literal("§6=== 村莊浮動結晶市場【" + mode + "】==="));
            for (SlimeSpecies sp : SlimeSpecies.sellable()) {
                PlortMarketCalculator.MarketEntry e = market.getCalculator().getEntry(sp);
                int bonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, pos, sp);
                int effective = Math.max(1, Math.round(e.currentPrice * (100 + bonus) / 100.0F));
                String arrow = e.currentPrice > e.previousPrice ? "§a▲" : (e.currentPrice < e.previousPrice ? "§c▼" : "§7-");
                String bonusTag = bonus > 0 ? " §b(+" + bonus + "%)" : "";
                player.sendSystemMessage(Component.literal(
                        "§e" + sp.getId() + "§f: §a" + effective + " 綠寶石 " + arrow + bonusTag
                                + " §7(收購職業: " + sp.getBuyerProfession() + ")"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
