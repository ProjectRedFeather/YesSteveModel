package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.client.event.RenderFirstPlayerBackground;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.2：renderItemInHand 已在原版内部应用 bobView 且手持渲染改走
 * CameraRenderState/ItemInHandRenderer，YSM 不再需要拦截（第一人称手臂由
 * AvatarRendererMixin + CustomFirstPersonArmRenderer 接管）。
 * 这里只保留 renderLevel 前后钩子，驱动动画并行 ticker 与 level 标记。
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"))
    private void ysm$onLevelRenderStart(DeltaTracker deltaTracker, CallbackInfo ci) {
        RenderFirstPlayerBackground.onLevelRenderStart();
    }

    @Inject(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V", at = @At("RETURN"))
    private void ysm$onLevelRenderEnd(DeltaTracker deltaTracker, CallbackInfo ci) {
        RenderFirstPlayerBackground.onLevelRenderEnd();
    }
}
