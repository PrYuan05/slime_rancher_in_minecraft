package com.pryuan.mcslime.mixin.client;

import com.pryuan.mcslime.client.screen.GigiTalkScreen;
import com.pryuan.mcslime.mechanic.gigi.GigiWindow;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.dialog.DialogScreens;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.MultiActionDialog;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 琪琪的對話視窗用自己的畫面（{@link GigiTalkScreen}），其他視窗照原版。{@code require = 0}：找不到這裡時琪琪的也照原版，不會當掉。 */
@Mixin(DialogScreens.class)
public abstract class GigiTalkScreenMixin {
    @Inject(method = "createFromData", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mcslime$talkWithGigi(Dialog dialog, @Nullable Screen previous, DialogConnectionAccess access, CallbackInfoReturnable<DialogScreen<?>> cir) {
        if (GigiWindow.isHers(dialog)) cir.setReturnValue(new GigiTalkScreen(previous, (MultiActionDialog) dialog, access));
    }
}
