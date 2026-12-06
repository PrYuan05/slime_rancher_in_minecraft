package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Hydro Turret gadget: automatically sprays nearby Tarr slimes (and calms feral Largos) with water jets.
 */
public class HydroTurretBlock extends Block implements EntityBlock {
    public HydroTurretBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HydroTurretBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.HYDRO_TURRET.get()
                ? (lvl, p, st, be) -> HydroTurretBlockEntity.serverTick(lvl, p, st, (HydroTurretBlockEntity) be)
                : null;
    }
}
