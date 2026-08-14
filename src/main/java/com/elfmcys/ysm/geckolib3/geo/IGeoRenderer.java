package com.elfmcys.ysm.geckolib3.geo;

import com.elfmcys.ysm.geckolib3.core.util.Color;
import com.elfmcys.ysm.geckolib3.model.AnimatableEntity;
import com.elfmcys.ysm.geckolib3.util.EModelRenderCycle;
import com.elfmcys.ysm.geckolib3.util.IRenderCycle;
import com.elfmcys.ysm.natives.render.NativeRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public interface IGeoRenderer<T extends AnimatableEntity<?>> {
    default void preRender(GeoRenderData data, T animatable, float partialTick, PoseStack poseStack,
                           @Nullable SubmitNodeCollector bufferSource, @Nullable VertexConsumer buffer,
                           int packedLight, int packedOverlay, Color color) {
        renderEarly(data, animatable, poseStack);
        renderLate(data, animatable, partialTick, poseStack, bufferSource, buffer,
                packedLight, packedOverlay, color);
    }

    default void render(GeoRenderData data, T animatable,
                        RenderType type, PoseStack poseStack, @Nullable SubmitNodeCollector bufferSource,
                        @Nullable VertexConsumer buffer, int packedLight, int packedOverlay, Color color,
                        Matrix4fc projection) {
        var modelState = data.modelState;
        var projectionSnapshot = new Matrix4f(projection);
        if (buffer == null) {
            bufferSource.submitCustomGeometry(poseStack, type, (pose, vertexConsumer) -> NativeRenderer.render(
                    vertexConsumer, pose, projectionSnapshot, modelState.getNativeState(),
                    modelState.getVertexCount(), packedLight, packedOverlay, color.getColor(),
                    data.ctx.nativeType()));
        } else {
            NativeRenderer.render(buffer, poseStack.last(), projectionSnapshot,
                    modelState.getNativeState(), modelState.getVertexCount(), packedLight,
                    packedOverlay, color.getColor(), data.ctx.nativeType());
        }
        animatable.countRender();
        setCurrentModelRenderCycle(EModelRenderCycle.REPEATED);
    }

    default void renderEarly(GeoRenderData data, T animatable, PoseStack poseStack) {
        if (getCurrentModelRenderCycle() == EModelRenderCycle.INITIAL) {
            poseStack.scale(data.widthScale, data.heightScale, data.widthScale);
        }
    }

    default void renderLate(GeoRenderData data, T animatable, float partialTick, PoseStack poseStack,
                            @Nullable SubmitNodeCollector bufferSource, @Nullable VertexConsumer buffer,
                            int packedLight, int packedOverlay, Color color) {
    }

    @Nullable
    default RenderType getRenderType(Identifier texture, boolean visible, boolean glowing, boolean translucent) {
        if (visible) {
            return translucent ? CustomTranslucentRenderType.create(texture) : RenderTypes.entityCutout(texture);
        }
        return glowing ? RenderTypes.outline(texture) : null;
    }

    @NotNull
    default IRenderCycle getCurrentModelRenderCycle() {
        return EModelRenderCycle.INITIAL;
    }

    default void setCurrentModelRenderCycle(IRenderCycle cycle) {
    }
}
