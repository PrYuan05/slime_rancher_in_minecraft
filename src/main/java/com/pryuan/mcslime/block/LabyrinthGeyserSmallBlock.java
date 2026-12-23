package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 3×3 的小迷宮噴泉，給縮成 70% 的建築用（使用者 2026-12-23）：{@link LabyrinthGeyserBlock} 的 0.6 倍，高 9/16 格，不用跳就走得上去。
 * 什麼時候噴、噴多高都和大的一樣。模型由 {@code scripts/sr2/labyrinth_geyser_small_model.py} 產生。
 */
public class LabyrinthGeyserSmallBlock extends LabyrinthGeyserBlock {
    /** 3×3 裡的哪一格（由西到東、由北到南，中心是 4）。 */
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 8);
    private static final VoxelShape[] SHAPES = shapes(3, 0.6);

    public LabyrinthGeyserSmallBlock(Properties properties) {
        super(properties);
    }

    @Override IntegerProperty cells() { return CELL; }

    @Override int wide() { return 3; }

    @Override public double scale() { return 0.6; }

    @Override VoxelShape[] boxes() { return SHAPES; }
}
