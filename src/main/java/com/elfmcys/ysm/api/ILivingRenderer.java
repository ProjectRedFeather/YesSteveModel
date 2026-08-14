package com.elfmcys.ysm.api;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

public interface ILivingRenderer {
    void ysm$submitEntityFeatures(EntityRenderState state, PoseStack poseStack,
                                  SubmitNodeCollector submitNodeCollector,
                                  CameraRenderState cameraState);
}
