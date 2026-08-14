package com.elfmcys.ysm.client.renderer;

import com.elfmcys.ysm.api.ILivingRenderer;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.capability.PlayerAnimatableCapability;
import com.elfmcys.ysm.client.entity.CustomPlayerEntity;
import com.elfmcys.ysm.client.renderer.layer.CustomParrotOnShoulderLayer;
import com.elfmcys.ysm.client.renderer.layer.CustomPlayerElytraLayer;
import com.elfmcys.ysm.client.renderer.layer.CustomPlayerHeadLayer;
import com.elfmcys.ysm.client.renderer.layer.CustomPlayerItemInHandLayer;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvent;
import com.elfmcys.ysm.event.api.SpecialPlayerRenderEvents;
import com.elfmcys.ysm.geckolib3.geo.GeoReplacedEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

public class CustomPlayerRenderer extends GeoReplacedEntityRenderer<Player, CustomPlayerEntity> {
    @SuppressWarnings("all")
    public CustomPlayerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        addLayer(new CustomPlayerItemInHandLayer(ctx));
        addLayer(new CustomPlayerElytraLayer(ctx));
        addLayer(new CustomParrotOnShoulderLayer(ctx));
        addLayer(new CustomPlayerHeadLayer(ctx));
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return state.skin.body().texturePath();
    }

    public boolean renderPlayer(AbstractClientPlayer player, AvatarRenderState renderState,
                                PoseStack poseStack, SubmitNodeCollector bufferSource,
                                CameraRenderState cameraState) {
        PlayerAnimatableCapability cap = ClientAnimatableCache.getOrCreate(player);
        cap.checkModelUpdate();
        if (!cap.isInitializedAndEnabled()) {
            return false;
        }

        var event = new SpecialPlayerRenderEvent(player, cap, cap.getModelId());
        if (SpecialPlayerRenderEvents.post(event)) {
            return false;
        }

        float partialTick = net.minecraft.client.Minecraft.getInstance()
                .getDeltaTracker().getGameTimeDeltaPartialTick(false);
        renderAnimatableEntity(cap, event.getTextureLocationOverride(), renderState.bodyRot,
                partialTick, poseStack, bufferSource, renderState.lightCoords,
                cameraState.projectionMatrix);
        ((ILivingRenderer) this).ysm$submitEntityFeatures(renderState, poseStack,
                bufferSource, cameraState);
        return true;
    }
}
