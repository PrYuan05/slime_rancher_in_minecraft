package com.pryuan.mcslime.block;

import com.pryuan.mcslime.world.terrain.LeafHold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * 砍掉樹幹後樹葉自己消失。只有 {@link #FALLS} 是 true 的葉子（種出來的樹）會掉；木頭不見時才看附近的葉子，沒砍的樹不花時間。
 * 規則見 docs/art_spec_v7/overworld_trees/leaves_fall.md。
 */
public final class LeafFall {
    /** 種出來的樹的葉子。手放的、建築的、舊存檔的都是 false，永遠不掉。 */
    public static final BooleanProperty FALLS = BooleanProperty.create("falls");
    /** 果樹的葉子：這麼近有同種果樹的原木就不掉。 */
    public static final int FRUIT_REACH = 6;
    private static final int SOONEST = 20, SPREAD = 600;

    /** 星光巨樹和正午樹有上萬片葉子：自己掉的時候十片只有一片照平常的機率給樹苗（5% 變 0.5%）。使用者 2026-12-24。 */
    private static final int BIG_TREE_SHARE = 10;
    /** 等著掉的葉子裡，哪些是那兩種大樹的。只放在記憶體：重開遊戲頂多讓最後半分鐘的葉子照平常給。 */
    private static final java.util.Map<ServerLevel, java.util.Set<BlockPos>> FROM_BIG = new java.util.WeakHashMap<>();

    private LeafFall() {}

    /** 這片等著掉的葉子是大樹的，給的樹苗比較少。 */
    public static boolean fewSaplings(ServerLevel level, BlockPos pos) {
        return FROM_BIG.getOrDefault(level, java.util.Set.of()).contains(pos);
    }

    /**
     * 查一片葉子要看附近八千多格，砍倒星光巨樹時一刻要查幾十片。相鄰的格子幾乎都在同一個區段，
     * 所以記住剛才那個區段，不必每一格都從世界重新找。
     */
    private static LeafHold.WoodAt wood(ServerLevel level) {
        return new LeafHold.WoodAt() {
            private int cx = Integer.MIN_VALUE, cz, sy;
            private LevelChunk chunk;
            private LevelChunkSection section;   // 整段都是空氣或在世界外面就是 null

            @Override
            public int code(int x, int y, int z) {
                if (chunk == null || x >> 4 != cx || z >> 4 != cz) {
                    chunk = level.getChunk(cx = x >> 4, cz = z >> 4);
                    sy = Integer.MIN_VALUE;
                }
                if (y >> 4 != sy) {
                    sy = y >> 4;
                    section = level.isOutsideBuildHeight(y) ? null : chunk.getSection(level.getSectionIndex(y));
                    if (section != null && section.hasOnlyAir()) section = null;
                }
                if (section == null) return -1;
                BlockState st = section.getBlockState(x & 15, y & 15, z & 15);
                return st.getBlock() instanceof OutdoorTreeBlock tree ? tree.code(st) : -1;
            }
        };
    }

    /** 野外樹的一格木頭不見了。 */
    static void woodGone(ServerLevel level, BlockPos pos, int code) {
        var kind = com.pryuan.mcslime.world.terrain.TreeShapes.kind(code);
        boolean big = kind == com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_GREAT || kind == com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_MIDDAY;
        java.util.Set<BlockPos> few = FROM_BIG.computeIfAbsent(level, l -> new java.util.HashSet<>());
        for (int[] c : LeafHold.loosened(code, pos.getX(), pos.getY(), pos.getZ(), wood(level))) {
            BlockPos p = new BlockPos(c[0], c[1], c[2]);
            if (!loosen(level, p)) continue;
            if (big) few.add(p);
            else few.remove(p);
        }
    }

    /** 果樹的一格原木不見了。 */
    static void fruitWoodGone(ServerLevel level, BlockPos pos, Block log) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-FRUIT_REACH, -FRUIT_REACH, -FRUIT_REACH), pos.offset(FRUIT_REACH, FRUIT_REACH, FRUIT_REACH))) {
            if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof FruitingLeavesBlock leaves && logOf(leaves) == log) loosen(level, p.immutable());
        }
    }

    private static boolean loosen(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState st = level.getBlockState(p);
        if (!st.getValueOrElse(FALLS, false)) return false;
        level.scheduleTick(p, st.getBlock(), SOONEST + level.getRandom().nextInt(SPREAD));
        return true;
    }

    /** 排到的時間到了：還有木頭撐著就留著，沒有就掉。 */
    static void tick(BlockState state, ServerLevel level, BlockPos pos) {
        if (!state.getValueOrElse(FALLS, false)) return;
        boolean held = state.getBlock() instanceof FruitingLeavesBlock leaves ? fruitHeld(level, pos, logOf(leaves))
                : LeafHold.held(pos.getX(), pos.getY(), pos.getZ(), wood(level));
        boolean few = fewSaplings(level, pos);
        if (few) FROM_BIG.get(level).remove(pos);
        if (held) return;
        if (!few || level.getRandom().nextInt(BIG_TREE_SHARE) == 0) Block.dropResources(state, level, pos);
        level.removeBlock(pos, false);
    }

    private static boolean fruitHeld(BlockGetter level, BlockPos pos, Block log) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-FRUIT_REACH, -FRUIT_REACH, -FRUIT_REACH), pos.offset(FRUIT_REACH, FRUIT_REACH, FRUIT_REACH))) {
            if (p.distSqr(pos) <= FRUIT_REACH * FRUIT_REACH && level.getBlockState(p).is(log)) return true;
        }
        return false;
    }

    /** 同一種果樹的原木：xxx_leaves 的 xxx_log。 */
    private static Block logOf(FruitingLeavesBlock leaves) {
        var id = BuiltInRegistries.BLOCK.getKey(leaves);
        return BuiltInRegistries.BLOCK.getValue(id.withPath(p -> p.replace("_leaves", "_log")));
    }
}
