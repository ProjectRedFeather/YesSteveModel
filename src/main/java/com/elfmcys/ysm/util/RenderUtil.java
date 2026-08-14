package com.elfmcys.ysm.util;

import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.compat.IrisCompat;
import com.elfmcys.ysm.client.entity.CustomHumanoidEntity;
import com.elfmcys.ysm.client.entity.IPreviewEntity;
import com.elfmcys.ysm.client.gui.CustomGuiPlayerEntity;
import com.elfmcys.ysm.client.renderer.replace.EntityRendererReplace;
import com.elfmcys.ysm.geckolib3.geo.GeoReplacedEntityRenderer;
import com.elfmcys.ysm.geckolib3.geo.RenderContext;
import com.elfmcys.ysm.geckolib3.model.AnimatableEntity;
import com.elfmcys.ysm.geckolib3.model.AnimatedGeoModel;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@SuppressWarnings("all")
public final class RenderUtil {
    private static boolean renderingInInventory = false;
    private static boolean renderingInPaperDoll = false;
    private static boolean renderingLevel = false;

    /**
     * 模型选择界面左侧大预览的头部视线覆盖值（角度）。
     * pip 渲染发生在 extractRenderState 之后，所以这里用静态字段把当前帧
     * 的鼠标朝向传给稍后执行的动画求值；仅本地玩家（左侧预览）读取。
     * 记录设置时的 tick，只在同一 tick 内生效，避免残留值影响其他界面
     * （如纸娃娃）的本地玩家预览。
     */
    private static float previewHeadYaw = Float.NaN;
    private static float previewHeadPitch = Float.NaN;
    private static int previewHeadLookTick = -1;

    public static void setPreviewHeadLook(float yaw, float pitch) {
        previewHeadYaw = yaw;
        previewHeadPitch = pitch;
        previewHeadLookTick = com.elfmcys.ysm.client.event.ClientTickEvent.getTickCount();
    }

    public static void clearPreviewHeadLook() {
        previewHeadYaw = Float.NaN;
        previewHeadPitch = Float.NaN;
        previewHeadLookTick = -1;
    }

    public static boolean hasPreviewHeadLook() {
        return Float.isFinite(previewHeadYaw) && Float.isFinite(previewHeadPitch)
                && previewHeadLookTick == com.elfmcys.ysm.client.event.ClientTickEvent.getTickCount();
    }

    public static float previewHeadYaw() {
        return previewHeadYaw;
    }

    public static float previewHeadPitch() {
        return previewHeadPitch;
    }

    public static void setRenderingInInventory(boolean value) {
        renderingInInventory = value;
    }

    public static void setRenderingInPaperDoll(boolean renderingEntitiesInPaperDoll) {
        RenderUtil.renderingInPaperDoll = renderingEntitiesInPaperDoll;
    }

    public static void setRenderingLevel(boolean renderingLevel) {
        RenderUtil.renderingLevel = renderingLevel;
    }

    public static boolean isRenderingLevel() {
        RenderSystem.assertOnRenderThread();
        return renderingLevel;
    }

    public static RenderContext extractRenderContext() {
        RenderSystem.assertOnRenderThread();
        return new RenderContext(
                renderingLevel,
                IrisCompat.isRenderingShadow(),
                false,
                renderingInInventory,
                renderingInPaperDoll,
                false,
                false);
    }

    public static void adjustPassengerPosition(Entity entity, PoseStack poseStack, float partialTicks) {
        Entity vehicle = entity.getVehicle();
        if (vehicle == null) {
            return;
        }
        var vehicleCap = ClientAnimatableCache.getOrCreate(vehicle);
        if (!vehicleCap.isInitialized() || !vehicleCap.isModelPresent()) {
            return;
        }
        int index = vehicle.getPassengers().indexOf(entity);
        if (index < 0) {
            return;
        }
        AnimatedGeoModel loadedGeoModel = vehicleCap.getLoadedGeoModel();
        // TODO
//                if (loadedGeoModel == null || loadedGeoModel.passengerBones().isEmpty() || index >= loadedGeoModel.passengerBones().size()) {
//                    return;
//                }
//                var bone = loadedGeoModel.passengerBones().get(index);
//                if (bone == null) {
//                    return;
//                }
        float rawVehicleYaw = Mth.lerp(partialTicks, vehicle.yRotO, vehicle.getYRot());
        float vehicleYaw = EntityRendererReplace.getYaw(vehicle, rawVehicleYaw, partialTicks);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - vehicleYaw));
        // TODO
       // RenderUtils.prepMatrixForLocator(poseStack, bone);
        poseStack.mulPose(Axis.YN.rotationDegrees(180 - vehicleYaw));

        Vec3 ridingPosition = vehicle.getPassengerRidingPosition(entity);
        double yOffset = entity.getY() - ridingPosition.y;
        // 如果乘客带有玩家 cap，那么不扣除 0.5 偏移
        boolean playerHasCap = entity instanceof Player player
                && ClientAnimatableCache.getOrCreate((AbstractClientPlayer) player) != null;
        if (playerHasCap) {
            yOffset = yOffset - 0.5;
        }
        poseStack.translate(0, yOffset, 0);
    }

    public static <T extends LivingEntity, TAnimatable extends AnimatableEntity<T> & IPreviewEntity> void renderTextureScreenEntity(GuiGraphicsExtractor graphics, float pPosX, float pPosY, float pScale, float pitch, float yaw, float partialTicks, TAnimatable entity, GeoReplacedEntityRenderer<T, ? super TAnimatable> renderer, boolean showGround) {
        setRenderingInInventory(true);
        T living = entity.getEntity();
        float yBodyRot = living.yBodyRot;
        float yBodyRotO = living.yBodyRotO;
        float yRot = living.getYRot();
        float yRotO = living.yRotO;
        float xRot = living.getXRot();
        float xRotO = living.xRotO;
        float yHeadRotO = living.yHeadRotO;
        float yHeadRot = living.yHeadRot;
        Pose pose = living.getPose();

        living.yBodyRot = -yaw;
        living.yBodyRotO = -yaw;
        living.setYRot(180);
        living.yRotO = 180;
        living.setXRot(0);
        living.xRotO = 0;
        living.yHeadRot = -yaw;
        living.yHeadRotO = -yaw;

        if (entity instanceof CustomGuiPlayerEntity guiEntity) {
            guiEntity.ensureRenderable();
        }

        var state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living).createRenderState(living, partialTicks);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        Quaternionf rotation = Axis.ZP.rotation((float) Math.PI);
        Quaternionf xRotation = Axis.XP.rotationDegrees(-10 + pitch);
        if (state instanceof LivingEntityRenderState livingState) {
            livingState.bodyRot = -yaw;
            livingState.yRot = 0;
        }
        graphics.entity(state, pScale, new Vector3f(pPosX, pPosY, 0), rotation, xRotation, 0, 0, graphics.guiWidth(), graphics.guiHeight());

        living.yBodyRot = yBodyRot;
        living.yBodyRotO = yBodyRotO;
        living.setYRot(yRot);
        living.yRotO = yRotO;
        living.setXRot(xRot);
        living.xRotO = xRotO;
        living.yHeadRotO = yHeadRotO;
        living.yHeadRot = yHeadRot;
        living.setPose(pose);
        setRenderingInInventory(false);
    }


    public static <T extends LivingEntity, TAnimatable extends CustomHumanoidEntity<T>> void renderModelInGui(
            GuiGraphicsExtractor graphics,
            int x0,
            int y0,
            int x1,
            int y1,
            float pScale,
            float partialTicks,
            TAnimatable animatableEntity,
            GeoReplacedEntityRenderer<T, TAnimatable> renderer,
            boolean disablePreviewRotation,
            boolean disableEquipments) {
        setRenderingInInventory(true);
        var living = animatableEntity.getEntity();


        float yBodyRot = living.yBodyRot;
        float yBodyRotO = living.yBodyRotO;
        float yRot = living.getYRot();
        float yRotO = living.yRotO;
        float xRot = living.getXRot();
        float xRotO = living.xRotO;
        float yHeadRotO = living.yHeadRotO;
        float yHeadRot = living.yHeadRot;

        ItemStack[] itemStacks;
        if (disableEquipments && living instanceof Player player) {
            var slots = EquipmentSlot.values();
            itemStacks = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++) {
                var slot = slots[i];
                itemStacks[i] = player.getItemBySlot(slot);
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
        } else {
            itemStacks = null;
        }

        float yRotGui = disablePreviewRotation ? 180 : 200;
        living.yBodyRot = yRotGui;
        living.yBodyRotO = yRotGui;
        living.setYRot(yRotGui);
        living.yRotO = yRotGui;
        living.setXRot(0);
        living.xRotO = 0;
        living.yHeadRot = living.getYRot();
        living.yHeadRotO = living.getYRot();

        if (living.getVehicle() instanceof LivingEntity vehicle) {
            float vehicleYRot = vehicle.getYRot();
            living.yHeadRot = vehicleYRot;
            living.yHeadRotO = vehicleYRot;
        }

        if (animatableEntity instanceof CustomGuiPlayerEntity guiEntity) {
            guiEntity.ensureRenderable();
        }

        var state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living).createRenderState(living, partialTicks);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        Quaternionf rotation = Axis.ZP.rotation((float) Math.PI);
        Quaternionf xRotation = Axis.XP.rotationDegrees(disablePreviewRotation ? 0 : -10);
        if (state instanceof LivingEntityRenderState livingState) {
            // bodyRot 决定渲染时的模型朝向（yaw = 180 - bodyRot）。
            // 180 让模型正面朝向相机（与 Vanilla renderEntityInInventoryFollowsAngle
            // 一致）；preview rotation 开启时用 200 保留轻微侧转的 3/4 视角。
            livingState.bodyRot = yRotGui;
            livingState.yRot = 0;
            livingState.boundingBoxWidth = livingState.boundingBoxWidth / livingState.scale;
            livingState.boundingBoxHeight = livingState.boundingBoxHeight / livingState.scale;
            livingState.scale = 1.0F;
        }
        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
        graphics.entity(state, pScale, translation, rotation, xRotation, x0, y0, x1, y1);

        living.yBodyRot = yBodyRot;
        living.yBodyRotO = yBodyRotO;
        living.setYRot(yRot);
        living.yRotO = yRotO;
        living.setXRot(xRot);
        living.xRotO = xRot;
        living.yHeadRotO = yHeadRotO;
        living.yHeadRot = yHeadRot;

        if (itemStacks != null) {
            Player player = (Player) living;
            var slots = EquipmentSlot.values();
            for (int i = 0; i < slots.length; i++) {
                player.setItemSlot(slots[i], itemStacks[i]);
            }
        }

        setRenderingInInventory(false);
    }

    public static void renderExtraPlayerEntity(GuiGraphicsExtractor graphics, LocalPlayer player, double posX, double posY, float scale, float yawOffset, int z, float partialTicks) {
        RenderUtil.setRenderingInPaperDoll(true);
        try {
            var state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).createRenderState(player, partialTicks);
            state.shadowPieces.clear();
            state.outlineColor = 0;
            Quaternionf rotation = Axis.ZP.rotation((float) Math.PI);
            rotation.mul(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, player.yBodyRotO, player.yBodyRot) + yawOffset - 180));
            graphics.entity(state, scale, new Vector3f((float) posX, (float) posY, 0), rotation, new Quaternionf(), 0, 0, graphics.guiWidth(), graphics.guiHeight());
        } finally {
            RenderUtil.setRenderingInPaperDoll(false);
        }
    }
}
