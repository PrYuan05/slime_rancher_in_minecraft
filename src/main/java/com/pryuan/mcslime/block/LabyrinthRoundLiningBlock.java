package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 天空區建築裡圓形空間的弧面：圓石管、玻璃管、水族箱的岩壁、拱頂、圓拱，和圓亭的圓環、圓頂（SR2 {@code labyBuildingCylinder_Hollow}、{@code labyCurvedGlassFull}…），
 * 以及連接段裡不能照方格擺的東西：沙丘、斜放的石塊、牆腳、柱頭柱腳。
 * 使用者的規定：圓的部分用斜放元素做，不用階梯。
 *
 * <p>{@link #PART} 是哪一種圓、哪一個方向、圓上的哪一格。模型、方塊狀態、{@link LabyrinthRoundLiningData} 和用到它的結構檔都由
 * {@code scripts/sr2/round_lining_model.py} 一起產生，編號會跟著重排，所以沒有物品，只出現在那些結構裡，也不支援把結構轉向。
 * 碰撞箱照圓弧每 4 px 一階，站在管子裡不會撞到看不見的牆角。
 */
public class LabyrinthRoundLiningBlock extends Block {
    public static final int PARTS = LabyrinthRoundLiningData.PARTS.length / 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    private static final VoxelShape[] SHAPES = new VoxelShape[PARTS];
    private static final java.util.BitSet LAMPS = new java.util.BitSet(PARTS);

    static {
        for (int i = 0; i < PARTS; i++) SHAPES[i] = shape(i);
        for (int i : LabyrinthRoundLiningData.LAMPS) LAMPS.set(i);
    }

    /** What lies outside the circle, or within it for the outside of a ring, in rows of 4 px; for a dome what lies over it, in columns of 8 px. */
    private static VoxelShape shape(int part) {
        int[] all = LabyrinthRoundLiningData.PARTS;
        int[] section = LabyrinthRoundLiningData.SECTIONS[all[part * 4]];
        int along = all[part * 4 + 1];
        if (section[3] == 5) return Shapes.block();
        if (section[3] > 5) return all[part * 4 + 3] == 0 ? Shapes.empty() : Block.box(0, 0, 0, 16, all[part * 4 + 3], 16);
        if (section[3] == 4) return dome(section, all[part * 4 + 2], all[part * 4 + 3]);
        VoxelShape out = Shapes.empty();
        for (int y = 0; y < 16; y += 4) {
            double up = y + 2 + all[part * 4 + 3] * 16 - section[2];
            int from = -1;
            for (int a = 0; a <= 16; a += 2) {
                double across = a + 1 + all[part * 4 + 2] * 16 - section[1];
                boolean solid = a < 16 && across * across + up * up >= section[0] * section[0] != (section[3] == 3);
                if (solid && from < 0) from = a;
                if (!solid && from >= 0) {
                    out = Shapes.or(out, switch (along) {
                        case 1 -> Block.box(0, y, from, 16, y + 4, a);
                        case 2 -> Block.box(from, 0, 12 - y, a, 16, 16 - y);
                        default -> Block.box(from, y, 0, a, y + 4, 16);
                    });
                    from = -1;
                }
            }
        }
        return out;
    }

    private static VoxelShape dome(int[] section, int a, int q) {
        VoxelShape out = Shapes.empty();
        for (int x = 0; x < 16; x += 8) {
            for (int up = 0; up < 16; up += 8) {
                double across = x + 4 + a * 16 - section[1], north = up + 4 + q * 16 - section[2];
                double left = section[0] * section[0] - across * across - north * north;
                double from = Math.max(0, Math.round(Math.sqrt(Math.max(0, left)) - section[4]));
                if (from < 16) out = Shapes.or(out, Block.box(x, from, 8 - up, x + 8, 16, 16 - up));
            }
        }
        return out;
    }

    public LabyrinthRoundLiningBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    /** 圓壁燈（SR2 {@code labyLampWall03}）嵌在管壁裡，和管壁是同一格。 */
    public static int light(BlockState state) {
        return LAMPS.get(state.getValue(PART)) ? 15 : 0;
    }

    /** 0 石頭、1 玻璃、2 泡在水裡的岩壁、3 圓環的外緣、4 圓頂、5 水槽兩頭平的岩壁（整格實心）、6 單獨擺著的東西（沙丘、斜放的石塊、牆腳、柱頭柱腳）、7 同樣的東西泡在水裡。 */
    private static int kind(BlockState state) {
        return LabyrinthRoundLiningData.SECTIONS[LabyrinthRoundLiningData.PARTS[state.getValue(PART) * 4]][3];
    }

    public static boolean isGlass(BlockState state) {
        return kind(state) == 1;
    }

    /** 岩壁這一格也有水，水面才不會停在弧面前面一格一格的。 */
    @Override
    protected FluidState getFluidState(BlockState state) {
        return kind(state) == 2 || kind(state) == 7 ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    /** 玻璃外面就是水：水朝玻璃的那一面是一格一格的平面，畫出來會在弧面後面變成階梯，所以不畫。 */
    @Override
    public boolean shouldHideAdjacentFluidFace(BlockState state, Direction selfFace, FluidState adjacentFluid) {
        return true;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(switch (kind(state)) {
            case 1 -> McSlimeBlocks.TERRARIUM_GLASS.get();
            case 2, 5 -> McSlimeBlocks.LABYRINTH_VIOLET_ROCK.get();
            case 6, 7 -> switch (LabyrinthRoundLiningData.SECTIONS[LabyrinthRoundLiningData.PARTS[state.getValue(PART) * 4]][0]) {
                case 1 -> McSlimeBlocks.SR2_SAND.get();
                case 2 -> McSlimeBlocks.LABYRINTH_VIOLET_ROCK.get();
                default -> McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get();
            };
            default -> McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get();
        });
    }
}
