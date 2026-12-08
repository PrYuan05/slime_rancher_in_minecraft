package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.SlimeSeaFluid;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Custom FluidType and Fluids for the Rainbow Archipelago's iridescent {@code mcslime:slime_sea}.
 */
public final class McSlimeFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, McSlimeMod.MODID);

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, McSlimeMod.MODID);

    public static final DeferredHolder<FluidType, FluidType> SLIME_SEA_TYPE = FLUID_TYPES.register(
            "slime_sea",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid_type.mcslime.slime_sea")
                    .density(1020)
                    .viscosity(1050)
                    .canSwim(true)
                    .canDrown(false)
                    .canConvertToSource(false)
                    .motionScale(0.014D)
                    .fallDistanceModifier(0.0F)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY))
    );

    public static final DeferredHolder<Fluid, FlowingFluid> SLIME_SEA_STILL =
            FLUIDS.register("slime_sea", SlimeSeaFluid.Source::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SLIME_SEA_FLOW =
            FLUIDS.register("slime_sea_flowing", SlimeSeaFluid.Flowing::new);

    private McSlimeFluids() {}
}
