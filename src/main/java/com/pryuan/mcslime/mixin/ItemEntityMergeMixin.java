package com.pryuan.mcslime.mixin;

import com.pryuan.mcslime.item.PlortDecay;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A plort that may vanish never joins a pile of the same plorts that must stay (a rancher's belongings next to a slime). */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMergeMixin {
    @Inject(method = "tryToMerge", at = @At("HEAD"), cancellable = true)
    private void mcslime$keepLoosePlortsApart(ItemEntity other, CallbackInfo ci) {
        if (PlortDecay.apart((ItemEntity) (Object) this, other)) ci.cancel();
    }
}
