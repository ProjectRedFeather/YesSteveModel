package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.capability.PlayerAnimatableCapability;
import com.elfmcys.ysm.client.model.ModelRenderTarget;
import com.elfmcys.ysm.client.renderer.CustomFirstPersonArmRenderer;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.geckolib3.geo.render.built.GeoModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 第一人称手臂接管。Fabric 无 RenderArmEvent，由
 * {@link com.elfmcys.ysm.mixin.client.AvatarRendererMixin} 调用。
 */
public class ReplacePlayerHandRenderEvent {
    private ReplacePlayerHandRenderEvent() {
    }

    /** @return true 表示已渲染自定义手臂，调用方应取消原版手臂渲染 */
    public static boolean renderCustomArm(Avatar avatar, HumanoidArm arm, PoseStack poseStack,
                                          SubmitNodeCollector bufferSource, int lightCoords,
                                          float partialTick) {
        if (!YesSteveModel.isAvailable()) {
            return false;
        }
        if (ClientConfig.DISABLE_SELF_MODEL.get()) {
            return false;
        }
        if (ClientConfig.DISABLE_SELF_HANDS.get()) {
            return false;
        }
        if (!(avatar instanceof LocalPlayer player)) {
            return false;
        }

        PlayerAnimatableCapability cap = ClientAnimatableCache.getOrCreate(player);
        if (!cap.isInitializedAndEnabled()) {
            return false;
        }
        ModelRenderTarget model = cap.getModelRenderTarget();
        var variant = cap.getModelVariant();
        if (model == null || variant == null || !hasArmBone(arm, variant.armModel())) {
            return false;
        }

        CustomFirstPersonArmRenderer armRenderer = RegisterEntityRenderersEvent.getFirstPersonArmRenderer();
        return armRenderer.render(player, cap, arm, poseStack, bufferSource,
                lightCoords, partialTick);
    }

    /**
     * 第一人称手臂模型（arm model）以 LeftArm / RightArm（允许数字后缀，如 LeftArm2）
     * 作为左右臂的根骨骼，原版约定下这两根骨骼各自包含整条手臂的子树。
     * 这里直接检查骨骼名，而不是 locator —— 手臂不是 locator 组。
     */
    private static boolean hasArmBone(HumanoidArm arm, GeoModel model) {
        var target = arm == HumanoidArm.LEFT ? "LeftArm" : "RightArm";
        for (var bone : model.sortedBones()) {
            if (stripTrailingDigits(bone.name()).equals(target)) {
                return true;
            }
        }
        return false;
    }

    private static String stripTrailingDigits(String name) {
        int end = name.length();
        while (end > 0 && Character.isDigit(name.charAt(end - 1))) {
            end--;
        }
        return name.substring(0, end);
    }
}
