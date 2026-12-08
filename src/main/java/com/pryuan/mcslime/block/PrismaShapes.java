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

    /** 光源下格：八角底座、石柱、鏡箱下緣（立式發射器，鏡片朝 FACING）。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 1, 15, 4, 15), Block.box(4, 4, 4, 12, 14, 12), Block.box(3, 14, 4, 13, 16, 14)));
    /** 光源上格：鏡箱、前方的鏡片框（中心在上格 y=8，對準光束）、頂蓋。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(3, 0, 3, 13, 13, 14), Block.box(5, 13, 5, 11, 16, 12)));

    // 兩格高的機關（docs/art_spec_v7/models/build_tall_prisma.py）：*_UPPER 是上半格自己的座標（模型 y−16）

    /** 輻射投射器下格：底座、石柱、鏡筒下緣。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14), Block.box(5, 3, 5, 11, 14, 11), Block.box(4, 14, 5, 12, 16, 15)));
    /** 輻射投射器上格：鏡筒＋直徑 14 的鏡盤（中心在上格 y=8，對準光束）。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(4, 0, 5, 12, 4, 15), Block.box(1, 1, 5, 15, 15, 7)));

    /** 光球下格：底座、細柱。 */
    static final VoxelShape LIGHT_ORB = Shapes.or(Block.box(3, 0, 3, 13, 3, 13), Block.box(6, 3, 6, 10, 16, 10));
    /** 光球上格：柱頂＋靶心球。 */
    static final VoxelShape LIGHT_ORB_UPPER = Shapes.or(Block.box(6, 0, 6, 10, 4, 10), Block.box(3, 3, 3, 13, 15, 13));

    /** 和諧鐘下格：三腳底座、短柱、C 形環的底部（環會轉，所以用整圈的範圍）。 */
    static final VoxelShape HARMONIZER = Shapes.or(
            Block.box(3, 0, 3, 13, 5, 13), Block.box(6, 5, 6, 10, 13, 10), Block.box(2, 13, 2, 14, 16, 14));
    /** 和諧鐘上格：轉動的 C 形環＋發光球。 */
    static final VoxelShape HARMONIZER_UPPER = Block.box(2, 0, 2, 14, 16, 14);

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
