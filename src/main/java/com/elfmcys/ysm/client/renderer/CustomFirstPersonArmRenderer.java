package com.elfmcys.ysm.client.renderer;

import com.elfmcys.ysm.capability.PlayerAnimatableCapability;
import com.elfmcys.ysm.client.entity.CustomFirstPersonArmEntity;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvent;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvents;
import com.elfmcys.ysm.geckolib3.core.util.Color;
import com.elfmcys.ysm.geckolib3.geo.CustomTranslucentRenderType;
import com.elfmcys.ysm.geckolib3.geo.GeoRenderData;
import com.elfmcys.ysm.geckolib3.geo.RenderContext;
import com.elfmcys.ysm.natives.render.NativeRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;

/**
 * 第一人称手臂渲染器。
 * <p>
 * 在 {@code RenderArmEvent} 中取代原版手臂：左臂和右臂各持有一个
 * {@link CustomFirstPersonArmEntity}（手臂模型 + fp_arm 动画），提取状态时
 * 隐藏另一条手臂的整棵子树，从而让一次 draw 只输出当前手臂的顶点。
 */
public class CustomFirstPersonArmRenderer {
    /**
     * 第一人称手臂位于关卡渲染阶段（hand pass），但发生时机在
     * {@code RenderLevelStageEvent.AfterLevel} 之后；level 标记保证
     * {@code q.is_first_person} 等 molang 查询与主模型一致
     */
    private static final RenderContext ARM_RENDER_CONTEXT =
            new RenderContext(true, false, false, false, false, false, false);

    private CustomFirstPersonArmEntity leftArmEntity = null;
    private CustomFirstPersonArmEntity rightArmEntity = null;

    /**
     * @return 是否真的输出了自定义手臂；返回 {@code false} 时调用方不应取消原版手臂渲染
     */
    public boolean render(LocalPlayer player, PlayerAnimatableCapability cap, HumanoidArm arm,
                          PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                          int packedLight, float partialTick) {
        CustomFirstPersonArmEntity armEntity = getOrCreateArmEntity(player, cap, arm);
        armEntity.checkModelUpdate();

        GeoRenderData data = armEntity.updateFirstPersonArm(partialTick, arm, ARM_RENDER_CONTEXT);
        if (data == null) {
            return false;
        }

        var renderEvent = new SpecialPlayerRenderEvent(player, cap, cap.getModelId());
        if (SpecialPlayerRenderEvents.post(renderEvent)) {
            return false;
        }

        Identifier textureLocation = renderEvent.getTextureLocationOverride() == null
                ? data.texture : renderEvent.getTextureLocationOverride();
        var renderType = CustomTranslucentRenderType.create(textureLocation);

        // 手臂与原版手持物品一样使用 HUD 3D 投影（固定 70° FOV、反转深度）
        var cameraState = Minecraft.getInstance().gameRenderer
                .gameRenderState().levelRenderState.cameraRenderState;
        float width = Minecraft.getInstance().getWindow().getWidth();
        float height = Minecraft.getInstance().getWindow().getHeight();
        Matrix4f projection = new Matrix4f();
        projection.setPerspective(cameraState.hudFov * (float) (Math.PI / 180.0), width / height,
                100.0F, 0.05F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());

        poseStack.pushPose();
        if (arm == HumanoidArm.LEFT) {
            poseStack.translate(0.25, 1.8, 0);
        } else {
            poseStack.translate(-0.25, 1.8, 0);
        }
        poseStack.scale(-1, -1, 1);
        submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, vertexConsumer) ->
                NativeRenderer.render(vertexConsumer, pose, projection, data.modelState.getNativeState(),
                        data.modelState.getVertexCount(), packedLight, OverlayTexture.NO_OVERLAY,
                        Color.WHITE.getColor(), data.ctx.nativeType()));
        poseStack.popPose();

        armEntity.countRender();
        return true;
    }

    private CustomFirstPersonArmEntity getOrCreateArmEntity(LocalPlayer player,
                                                           PlayerAnimatableCapability cap,
                                                           HumanoidArm arm) {
        if (arm == HumanoidArm.LEFT) {
            if (leftArmEntity == null || leftArmEntity.getEntity() != player) {
                leftArmEntity = new CustomFirstPersonArmEntity(player, cap);
            }
            return leftArmEntity;
        }
        if (rightArmEntity == null || rightArmEntity.getEntity() != player) {
            rightArmEntity = new CustomFirstPersonArmEntity(player, cap);
        }
        return rightArmEntity;
    }
}
