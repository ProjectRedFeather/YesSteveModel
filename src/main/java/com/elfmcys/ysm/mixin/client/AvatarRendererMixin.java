package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.client.event.ReplacePlayerHandRenderEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第一人称手臂接管：Fabric 无 RenderArmEvent，在 AvatarRenderer 的
 * renderLeftHand / renderRightHand 前注入，由 YSM 自定义手臂渲染器接管。
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "renderRightHand", at = @At("HEAD"), cancellable = true)
    private void ysm$onRenderRightHand(PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                       int lightCoords, Identifier skinTexture, boolean hasSleeve,
                                       CallbackInfo ci) {
        var avatar = Minecraft.getInstance().player;
        if (avatar == null) {
            return;
        }
        if (ReplacePlayerHandRenderEvent.renderCustomArm(avatar, HumanoidArm.RIGHT,
                poseStack, submitNodeCollector, lightCoords,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLeftHand", at = @At("HEAD"), cancellable = true)
    private void ysm$onRenderLeftHand(PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                      int lightCoords, Identifier skinTexture, boolean hasSleeve,
                                      CallbackInfo ci) {
        var avatar = Minecraft.getInstance().player;
        if (avatar == null) {
            return;
        }
        if (ReplacePlayerHandRenderEvent.renderCustomArm(avatar, HumanoidArm.LEFT,
                poseStack, submitNodeCollector, lightCoords,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))) {
            ci.cancel();
        }
    }
}
