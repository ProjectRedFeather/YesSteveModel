package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.client.event.ModInputEvent;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class ClientMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void ysm$onMouseButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        ModInputEvent.onMouseInput(info.button(), action);
    }
}
