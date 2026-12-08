package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * Prisma／Grey Labyrinth 機關的外框與碰撞形狀，跟著第三批的非立方體模型走
 * （docs/art_spec_v7/models/build_prisma_models.py，像素座標；有朝向的以朝北為準，再依 FACING 旋轉）。
 */
final class PrismaShapes {
    private PrismaShapes() {}

    /** 光源：貼牆的背板＋往前凸的鏡座（鏡片朝 FACING）。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 1, 13, 15, 15, 16), Block.box(4, 4, 7, 12, 12, 13)));

    /** 輻射投射器：底座、短柱、托架＋鏡盤。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14), Block.box(6, 3, 6, 10, 5, 10), Block.box(2, 5, 5, 14, 16, 11)));

    /** 光球：底座、柱、球。 */
    static final VoxelShape LIGHT_ORB = Shapes.or(
            Block.box(3, 0, 3, 13, 2, 13), Block.box(7, 2, 7, 9, 5, 9), Block.box(3, 5, 3, 13, 15, 13));

    /** 和諧鐘：鐘架＋鐘身＋頂環。 */
    static final VoxelShape HARMONIZER = Shapes.or(
            Block.box(0, 0, 4, 3, 1, 12), Block.box(13, 0, 4, 16, 1, 12),
            Block.box(0, 1, 6, 2, 14, 10), Block.box(14, 1, 6, 16, 14, 10), Block.box(0, 14, 5, 16, 16, 11),
            Block.box(2, 1, 2, 14, 9, 14), Block.box(4, 9, 7, 12, 14, 9));

    /** Tarr 增生：一團團黑色肉瘤，最高 12 px。 */
    static final VoxelShape TARR_GROWTH = Shapes.or(
            Block.box(1, 0, 1, 15, 5, 15), Block.box(3, 5, 2, 14, 9, 13), Block.box(4, 9, 5, 8, 12, 9));

    /** Prisma 核心主控台（螢幕朝 FACING）。 */
    static final Map<Direction, VoxelShape> CONSOLE = Shapes.rotateHorizontal(Shapes.or(
            Block.box(3, 0, 3, 13, 2, 13), Block.box(5, 2, 6, 11, 10, 12), Block.box(2, 9, 3, 14, 14, 13)));

    /** 獎盃：金色底座＋上方浮著的鑽石。 */
    static final VoxelShape TROPHY = Shapes.or(
            Block.box(3, 0, 3, 13, 2, 13), Block.box(6, 2, 6, 10, 6, 10), Block.box(4, 6, 4, 12, 9, 12),
            Block.box(5, 9, 5, 11, 16, 11));
}
