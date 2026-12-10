package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/**
 * The floor seal's works: set in the floor of the chamber under the seal, it watches the seal's gate and lowers the
 * disc into that chamber once the gate opens ({@link VaultSealBlockEntity}).
 */
public class VaultSealCoreBlock extends Block implements EntityBlock {
    public VaultSealCoreBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .lightLevel(s -> 6));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VaultSealBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.VAULT_SEAL.get()
                ? (l, p, s, be) -> VaultSealBlockEntity.serverTick((ServerLevel) l, p, (VaultSealBlockEntity) be)
                : null;
    }
}
