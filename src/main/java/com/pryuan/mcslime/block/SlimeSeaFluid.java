package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeFluids;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Iridescent Slime Sea fluid enclosing the Rainbow Archipelago islands and straits.
 */
public abstract class SlimeSeaFluid extends BaseFlowingFluid {
    protected SlimeSeaFluid() {
        super(new Properties(
                McSlimeFluids.SLIME_SEA_TYPE,
                McSlimeFluids.SLIME_SEA_STILL,
                McSlimeFluids.SLIME_SEA_FLOW)
                .block(McSlimeBlocks.SLIME_SEA)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1));
    }

    public static final class Source extends SlimeSeaFluid {
        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }

    public static final class Flowing extends SlimeSeaFluid {
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }

    public static class SlimeSeaLiquidBlock extends LiquidBlock {
        public SlimeSeaLiquidBlock(BlockBehaviour.Properties properties) {
            super(McSlimeFluids.SLIME_SEA_STILL.get(), properties
                    .mapColor(MapColor.COLOR_CYAN)
                    .replaceable()
                    .noCollision()
                    .strength(100.0F)
                    .pushReaction(PushReaction.POPPED)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY));
        }

        public static boolean isSlimeSea(BlockState state) {
            return state.is(McSlimeBlocks.SLIME_SEA.get())
                    || state.getFluidState().getFluidType() == McSlimeFluids.SLIME_SEA_TYPE.get();
        }
    }
}
