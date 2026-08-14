package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.animation.AnimationParallelTicker;
import com.elfmcys.ysm.client.entity.CustomPlayerEntity;
import com.elfmcys.ysm.client.model.ModelRenderTarget;
import com.elfmcys.ysm.client.renderer.CustomPlayerRenderer;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvent;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvents;
import com.elfmcys.ysm.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class RenderFirstPlayerBackground {
    /**
     * 因为手持渲染可有几率会渲染多次，所以为了避免多次渲染，这样设计
     */
    private static boolean ALREADY_RENDERED = false;

    private RenderFirstPlayerBackground() {
    }

    /** 世界渲染开始（由 GameRenderer.renderLevel mixin 调用）。 */
    public static void onLevelRenderStart() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        RenderUtil.setRenderingLevel(true);
        AnimationParallelTicker.scheduleAll(
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        ALREADY_RENDERED = false;
    }

    /** 世界渲染结束（由 GameRenderer.renderLevel mixin 调用）。 */
    public static void onLevelRenderEnd() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        AnimationParallelTicker.waitAll();
        RenderUtil.setRenderingLevel(false);
    }

    /** 由 GameRenderer.renderItemInHand mixin 调用。 */
    public static void onRenderHand(PoseStack poseStack, float partialTick) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (ClientConfig.DISABLE_SELF_MODEL.get()) {
            return;
        }
        if (ClientConfig.DISABLE_SELF_HANDS.get()) {
            return;
        }
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null || ALREADY_RENDERED) {
            return;
        }
        ALREADY_RENDERED = true;
        var cap = ClientAnimatableCache.getOrCreate(player);
        if (!cap.isInitializedAndEnabled()) {
            return;
        }
        String modelId = cap.getModelId();
        ModelRenderTarget model = cap.getModelRenderTarget();
        var variant = cap.getModelVariant();
        if (model == null || variant == null) {
            return;
        }
        CustomPlayerRenderer renderer = RegisterEntityRenderersEvent.getPlayerRenderer();
        CustomPlayerEntity customPlayer = cap;
        if (SpecialPlayerRenderEvents.post(
                new SpecialPlayerRenderEvent(player, customPlayer, modelId))) {
            return;
        }

        if (renderer != null) {
            poseStack.pushPose();
            if (Minecraft.getInstance().options.bobView().get()) {
                bobView(poseStack, partialTick, player);
            }
            poseStack.translate(0, -1.5, 0);
            poseStack.popPose();
        }
    }

    private static void bobView(PoseStack poseStack, float partialTick, Player player) {
        if (!(player instanceof net.minecraft.client.entity.ClientAvatarEntity avatar)) {
            return;
        }
        var state = avatar.avatarState();
        float walk = state.getBackwardsInterpolatedWalkDistance(partialTick);
        float bob = state.getInterpolatedBob(partialTick);
        poseStack.translate(Mth.sin(walk * (float) Math.PI) * bob * 0.5F,
                -Math.abs(Mth.cos(walk * (float) Math.PI) * bob), 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(walk * (float) Math.PI) * bob * 3.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(
                Math.abs(Mth.cos(walk * (float) Math.PI - 0.2F) * bob) * 5.0F));
    }
}
