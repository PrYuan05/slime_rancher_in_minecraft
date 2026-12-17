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

    /** 光源下格：深紫八角台座、三角形頭的底（SR2 energyBeam_emitter，build_sr2_projector_source.py）。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 1, 15, 13, 15), Block.box(1, 13, 3, 15, 16, 13)));
    /** 光源上格：青色三角形頭、前後鏡片（中心在上格 y=7，對準光束）。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 9, 14), Block.box(5, 9, 3, 11, 16, 13)));

    // 兩格高的機關（docs/art_spec_v7/models/build_tall_prisma.py）：*_UPPER 是上半格自己的座標（模型 y−16）

    /** 輻射投射器下格：圓底座、灰柱、U 形支架的底（SR2 energyBeam_gadget，build_sr2_projector_source.py）。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 1, 15, 4, 15), Block.box(5, 4, 5, 11, 13, 11), Block.box(3, 13, 6, 13, 16, 11)));
    /** 輻射投射器上格：支架與橫軸、北邊的玻璃球（中心在上格 y=8，對準光束）、南邊的碟盤。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 5, 14, 13, 12), Block.box(4, 4, 0, 12, 12, 5), Block.box(1, 1, 12, 15, 15, 15)));

    /** 光球下格：往上收的深紫台座（四面三角形面板）、青色頸環（SR2 energyBeam_receiver，build_sr2_projector_source.py）。 */
    static final VoxelShape LIGHT_ORB = Shapes.or(Block.box(2, 0, 2, 14, 4, 14), Block.box(2, 4, 2, 14, 10, 14),
            Block.box(3, 10, 3, 13, 16, 13));
    /** 光球上格：直徑 14 的玻璃球（中心在上格 y=8）。 */
    static final VoxelShape LIGHT_ORB_UPPER = Shapes.or(Block.box(1, 1, 1, 15, 15, 15), Block.box(4, 15, 4, 12, 16, 12));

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
