package com.elfmcys.ysm.geckolib3.geo;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;import com.elfmcys.ysm.client.entity.CustomHumanoidEntity;
import com.elfmcys.ysm.geckolib3.core.util.Color;
import com.elfmcys.ysm.geckolib3.util.EModelRenderCycle;
import com.elfmcys.ysm.geckolib3.util.IRenderCycle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;

import java.util.List;

public abstract class GeoReplacedEntityRenderer<TEntity extends LivingEntity, T extends CustomHumanoidEntity<TEntity>> extends LivingEntityRenderer<TEntity, AvatarRenderState, PlayerModel> implements IGeoRenderer<T> {
    protected final List<GeoLayerRenderer<T>> layerRenderers = new ObjectArrayList<>();
    private IRenderCycle currentModelRenderCycle = EModelRenderCycle.INITIAL;

    public GeoReplacedEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    @NotNull
    public IRenderCycle getCurrentModelRenderCycle() {
        return this.currentModelRenderCycle;
    }

    @Override
    public void setCurrentModelRenderCycle(IRenderCycle currentModelRenderCycle) {
        this.currentModelRenderCycle = currentModelRenderCycle;
    }

    @Override
    public void renderEarly(GeoRenderData data, T animatable, PoseStack poseStack) {
        IGeoRenderer.super.renderEarly(data, animatable, poseStack);
    }

    public void renderAnimatableEntity(T animatableEntity, float entityYaw, float partialTick,
                                       PoseStack poseStack, SubmitNodeCollector bufferSource, int packedLight,
                                       Matrix4fc projection) {
        renderAnimatableEntity(animatableEntity, null, entityYaw, partialTick, poseStack,
                bufferSource, packedLight, projection);
    }

    public void renderAnimatableEntity(T animatableEntity, @Nullable Identifier textureOverride,
                                       float entityYaw, float partialTick, PoseStack poseStack,
                                       SubmitNodeCollector bufferSource, int packedLight,
                                       Matrix4fc projection) {
        final TEntity entity = animatableEntity.getEntity();
        AvatarRenderState renderState = createRenderState(entity, partialTick);
        var mc = Minecraft.getInstance();
        var data = animatableEntity.update(partialTick);
        if (data != null && mc.player != null) {
            setCurrentModelRenderCycle(EModelRenderCycle.INITIAL);
            poseStack.pushPose();
            try {

                if (entity.getPose() == Pose.SLEEPING) {
                    Direction direction = entity.getBedOrientation();
                    if (direction != null) {
                        float eyeOffset = entity.getEyeHeight(Pose.STANDING) - 0.1f;
                        poseStack.translate(-direction.getStepX() * eyeOffset, 0, -direction.getStepZ() * eyeOffset);
                    }
                }

                // 用调用方传入的 entityYaw（来自 render state 的 bodyRot），而不是
                // 动画求值时的实体 yaw：GUI 预览（pip）在 extract 之后才真正渲染，
                // 那时 renderModelInGui 已经恢复了实体朝向，直接读实体 yaw 会让
                // 预览模型背对相机
                this.setupRotations(entity, renderState, poseStack, entityYaw);

                if (animatableEntity.getEntity().getVehicle() != null) {
                    var cap = ClientAnimatableCache.getOrCreate(animatableEntity.getEntity().getVehicle());
                    var rot = cap.getRotation();
                    if (rot != null) {
                        poseStack.rotate(new Quaternionf().rotateZYX(rot.z, 0, rot.x).invert());
                    }
                }

                preRenderCallback(entity, poseStack, partialTick);
                poseStack.translate(0, 0.01f, 0);

                var texture = textureOverride == null ? data.texture : textureOverride;
                var bodyVisible = this.isBodyVisible(renderState) && !entity.isInvisibleTo(mc.player);
                var glowing = mc.shouldEntityAppearGlowing(entity);
                var renderType = getRenderType(texture,
                        bodyVisible, glowing, false); // TODO: model.getModelData().isTranslucent()

                var renderLayersFirst = data.renderLayersFirst;
                var packedOverlay = getOverlayCoords(renderState, getOverlayProgress(entity, partialTick));

                preRender(data, animatableEntity, partialTick, poseStack, bufferSource, null,
                        packedLight, packedOverlay, Color.WHITE);
                if (renderLayersFirst && !entity.isSpectator()) {
                    renderLayer(poseStack, bufferSource, animatableEntity, data, packedLight, packedOverlay);
                }
                if (renderType != null) {
                    var event = new com.elfmcys.ysm.api.rendering.v0.event.RenderModelEvent(
                            animatableEntity.getEntity(),
                            com.elfmcys.ysm.api.rendering.v0.TargetKind.PLAYER,
                            data,
                            bufferSource,
                            renderType,
                            poseStack,
                            packedLight,
                            packedOverlay,
                            Color.WHITE.getColor());
                    if (!YesSteveModel.postEvent(event)) {
                        render(data, animatableEntity, renderType, poseStack, bufferSource, null,
                                packedLight, packedOverlay, Color.WHITE, projection);
                    }
                }
                if (!renderLayersFirst && !entity.isSpectator()) {
                    renderLayer(poseStack, bufferSource, animatableEntity, data, packedLight, packedOverlay);
                }
            } finally {
                poseStack.popPose();
            }
        }

    }

    protected void renderLayer(PoseStack poseStack, SubmitNodeCollector buffer, T animatable, GeoRenderData renderData, int packedLight, int overlay) {
        var event = new com.elfmcys.ysm.api.rendering.v0.event.RenderLayerEvent(
                animatable.getEntity(),
                com.elfmcys.ysm.api.rendering.v0.TargetKind.PLAYER,
                renderData,
                poseStack,
                buffer,
                packedLight,
                overlay);
        if (YesSteveModel.postEvent(event)) {
            return;
        }
        for (GeoLayerRenderer<T> layerRenderer : this.layerRenderers) {
            layerRenderer.render(poseStack, buffer, animatable, renderData, packedLight, overlay);
        }
    }

    protected float getOverlayProgress(TEntity entity, float partialTicks) {
        return 0.0F;
    }

    protected void preRenderCallback(TEntity entity, PoseStack poseStack, float partialTick) {
    }

    protected void setupRotations(TEntity entity, AvatarRenderState renderState, PoseStack poseStack, float bodyRot) {
        int deathTime = entity.deathTime;
        float renderStateDeathTime = renderState.deathTime;
        boolean renderStateAutoSpinAttack = renderState.isAutoSpinAttack;
        if (deathTime > 0) {
            renderState.deathTime = 0;
        }
        if (entity.isAutoSpinAttack()) {
            renderState.isAutoSpinAttack = false;
        }

        if (entity.onClimbable()) {
            var climbablePos = entity.getLastClimbablePos();
            if (climbablePos.isPresent()) {
                BlockState blockState = entity.level().getBlockState(climbablePos.get());
                var facing = blockState.getOptionalValue(HorizontalDirectionalBlock.FACING);
                if (facing.isPresent()) {
                    bodyRot = facing.get().getOpposite().get2DDataValue() * 90;
                }
            }
        }

        try {
            super.setupRotations(renderState, poseStack, bodyRot, renderState.scale);
        } finally {
            renderState.deathTime = renderStateDeathTime;
            renderState.isAutoSpinAttack = renderStateAutoSpinAttack;
        }
    }

    public boolean shouldShowName(TEntity entity) {
        double nameRenderDistance = entity.isDiscrete() ? 32d : 64d;
        if (this.entityRenderDispatcher.distanceToSqr(entity) >= nameRenderDistance * nameRenderDistance) {
            return false;
        }
        return entity.shouldShowName() || entity == this.entityRenderDispatcher.crosshairPickEntity && entity.hasCustomName();
    }

    public final boolean addLayer(GeoLayerRenderer<T> layer) {
        return this.layerRenderers.add(layer);
    }
}
