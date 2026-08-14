package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.event.RegisterEntityRenderersEvent;
import com.elfmcys.ysm.client.gui.CustomGuiPlayerEntity;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.util.PersonView;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @WrapWithCondition(
            method = "submit",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
            )
    )
    private boolean replaceRender(EntityRenderer<?, ?> renderer, EntityRenderState state,
                                  PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                  CameraRenderState cameraState) {
        if (!YesSteveModel.isAvailable() || !(state instanceof AvatarRenderState avatarState)) {
            return true;
        }

        var minecraft = Minecraft.getInstance();

        // GUI 预览的 FakePlayer 不在 ClientLevel 里，level.getEntity 查不到，优先走
        // 预览映射直接渲染 CustomGuiPlayerEntity（它才是预览动画的载体，不能用
        // ClientAnimatableCache 里的 PlayerAnimatableCapability 顶替）。
        var preview = CustomGuiPlayerEntity.findById(avatarState.id);
        if (preview != null) {
            return renderGuiPreview(preview, avatarState, poseStack, submitNodeCollector, cameraState);
        }

        var level = minecraft.level;
        if (level == null || !(level.getEntity(avatarState.id) instanceof AbstractClientPlayer player)) {
            return true;
        }
        if (avatarState.isSpectator
                || player == minecraft.player && ClientConfig.DISABLE_SELF_MODEL.get()
                || player != minecraft.player && ClientConfig.DISABLE_OTHER_MODEL.get()) {
            return true;
        }

        var animatable = ClientAnimatableCache.getOrCreate(player);
        if (PersonView.isFirstPersonView(animatable)
                && !ClientConfig.DISABLE_EXTERNAL_FIRST_PERSON_ANIM.get()) {
            return true;
        }

        var customRenderer = RegisterEntityRenderersEvent.getPlayerRenderer();
        return customRenderer == null
                || !customRenderer.renderPlayer(player, avatarState, poseStack,
                        submitNodeCollector, cameraState);
    }

    private static boolean renderGuiPreview(CustomGuiPlayerEntity preview, AvatarRenderState avatarState,
                                            PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                            CameraRenderState cameraState) {
        preview.checkModelUpdate();
        if (!preview.isInitializedAndEnabled()) {
            return true;
        }
        var customRenderer = RegisterEntityRenderersEvent.getPlayerRenderer();
        if (customRenderer == null) {
            return true;
        }
        float partialTick = net.minecraft.client.Minecraft.getInstance()
                .getDeltaTracker().getGameTimeDeltaPartialTick(false);
        customRenderer.renderAnimatableEntity(preview, avatarState.bodyRot, partialTick,
                poseStack, submitNodeCollector, avatarState.lightCoords,
                cameraState.projectionMatrix);
        return false;
    }
}
