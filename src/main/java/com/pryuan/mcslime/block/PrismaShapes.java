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

    // 光束謎題的三個機關，模型都由 docs/art_spec_v7/labyrinth/build_beam_devices.py 產生（SR2 energyBeam_*，光束高度＝上格 y=8）

    /** 光源下格：石頭台座、三角形頭的底。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 1, 15, 13, 15), Block.box(1, 13, 3, 15, 16, 13)));
    /** 光源上格：石頭的三角形頭，正面是笑臉（光從臉上射出）。 */
    static final Map<Direction, VoxelShape> LIGHT_SOURCE_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 9, 14), Block.box(5, 9, 3, 11, 16, 13)));

    // 兩格高的機關：*_UPPER 是上半格自己的座標（模型 y−16）

    /** 輻射投射器下格：圓底座、灰柱、U 形支架的底。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 1, 15, 4, 15), Block.box(5, 4, 5, 11, 13, 11), Block.box(3, 13, 6, 13, 16, 11)));
    /** 輻射投射器上格：支架與橫軸、北邊的圓盤（光從這裡射出）、南邊的鏡筒和玻璃球（光從這裡進來）。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 5, 14, 11, 11), Block.box(1, 1, 0, 15, 15, 3), Block.box(4, 4, 3, 12, 12, 16)));
    /** 朝上射的那一種：圓盤在頂上。 */
    static final Map<Direction, VoxelShape> RADIANT_PROJECTOR_UPPER_AIMED_UP = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 5, 14, 11, 11), Block.box(1, 13, 1, 15, 16, 15), Block.box(5, 11, 5, 11, 13, 11), Block.box(4, 4, 3, 12, 12, 16)));

    /** 光球下格：往上收的石頭台座（四面三角形面板）、頸環。 */
    static final VoxelShape LIGHT_ORB = Shapes.or(Block.box(2, 0, 2, 14, 4, 14), Block.box(2, 4, 2, 14, 10, 14),
            Block.box(3, 10, 3, 13, 16, 13));
    /** 光球上格：直徑 14 的玻璃球（中心在上格 y=8）。 */
    static final VoxelShape LIGHT_ORB_UPPER = Shapes.or(Block.box(1, 1, 1, 15, 15, 15), Block.box(4, 15, 4, 12, 16, 12));

    /** 小共鳴器下格：石頭底板、兩側的支架腳、掛在中間的鐘（不擺時的位置，docs/art_spec_v7/labyrinth/build_harmonizer.py）。 */
    static final Map<Direction, VoxelShape> HARMONIZER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0, 0, 3, 16, 2, 13), Block.box(0, 2, 6, 3, 16, 10), Block.box(13, 2, 6, 16, 16, 10),
            Block.box(4, 5, 4, 12, 10, 12), Block.box(2, 10, 2, 14, 16, 14)));
    /** 小共鳴器上格：鐘的上半、支架腳和圓拱。 */
    static final Map<Direction, VoxelShape> HARMONIZER_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 6, 14), Block.box(4, 6, 4, 12, 10, 12),
            Block.box(0, 0, 6, 3, 10, 10), Block.box(13, 0, 6, 16, 10, 10), Block.box(2, 10, 6, 14, 15, 10)));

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
