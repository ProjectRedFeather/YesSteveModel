package com.elfmcys.ysm.client.renderer.layer;

import com.elfmcys.ysm.client.entity.CustomPlayerEntity;
import com.elfmcys.ysm.geckolib3.geo.GeoLayerRenderer;
import com.elfmcys.ysm.geckolib3.geo.GeoRenderData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class CustomPlayerHeadLayer extends GeoLayerRenderer<CustomPlayerEntity> {
    public CustomPlayerHeadLayer(EntityRendererProvider.Context context) {
    }

    @Override
    public void render(PoseStack poseStack, SubmitNodeCollector buffer, CustomPlayerEntity animatable, GeoRenderData renderData, int packedLight, int overlay) {
    }
}
