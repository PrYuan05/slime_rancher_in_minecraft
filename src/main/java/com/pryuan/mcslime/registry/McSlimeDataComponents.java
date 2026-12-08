package com.pryuan.mcslime.registry;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Custom MC 26.3 {@link DataComponentType}s for Grey Labyrinth unstable Prisma items.
 */
public final class McSlimeDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, McSlimeMod.MODID);

    /** Bucketed game-tick timestamp after which an unstable Prisma item dissolves if not stabilized. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> UNSTABLE_EXPIRE_TICK =
            DATA_COMPONENTS.registerComponentType("unstable_expire_tick", builder -> builder
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG));

    private McSlimeDataComponents() {}
}
