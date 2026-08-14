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
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(value = Dist.CLIENT)
public class ReplacePlayerHandRenderEvent {
    @SubscribeEvent
    public static void onRenderHand(RenderArmEvent event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (ClientConfig.DISABLE_SELF_MODEL.get()) {
            return;
        }
        if (ClientConfig.DISABLE_SELF_HANDS.get()) {
            return;
        }
        if (!(event.getAvatar() instanceof LocalPlayer player)) {
            return;
        }

        PlayerAnimatableCapability cap = ClientAnimatableCache.getOrCreate(player);
        if (!cap.isInitializedAndEnabled()) {
            return;
        }
        HumanoidArm arm = event.getArm();
        ModelRenderTarget model = cap.getModelRenderTarget();
        var variant = cap.getModelVariant();
        if (model == null || variant == null || !hasArmBone(arm, variant.armModel())) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CustomFirstPersonArmRenderer armRenderer = RegisterEntityRenderersEvent.getFirstPersonArmRenderer();
        if (armRenderer.render(player, cap, arm, poseStack, event.getSubmitNodeCollector(),
                event.getLightCoords(), partialTick)) {
            event.setCanceled(true);
        }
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
