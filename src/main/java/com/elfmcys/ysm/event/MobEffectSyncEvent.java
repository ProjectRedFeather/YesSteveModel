package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ModelInfoCapability;
import com.elfmcys.ysm.init.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber
@SuppressWarnings("resource")
public class MobEffectSyncEvent {
    @SubscribeEvent
    public static void onAdded(MobEffectEvent.Added event) {
        if (!YesSteveModel.isAvailable() || event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && event.getEffectInstance().getEffect() != null) {
            var effectInstance = event.getEffectInstance();
            ModelInfoCapability cap = player.getData(ModAttachments.MODEL_INFO.get());
            cap.getPropertiesTracker().addEffect(player, effectInstance.getEffect(), effectInstance.getAmplifier() + 1);
        }
    }

    @SubscribeEvent
    public static void onRemoved(MobEffectEvent.Remove event) {
        if (!YesSteveModel.isAvailable() || event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && event.getEffect() != null) {
            ModelInfoCapability cap = player.getData(ModAttachments.MODEL_INFO.get());
            cap.getPropertiesTracker().removeEffect(player, event.getEffect());
        }
    }

    @SubscribeEvent
    public static void onExpired(MobEffectEvent.Expired event) {
        if (!YesSteveModel.isAvailable() || event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && event.getEffectInstance() != null && event.getEffectInstance().getEffect() != null) {
            ModelInfoCapability cap = player.getData(ModAttachments.MODEL_INFO.get());
            cap.getPropertiesTracker().removeEffect(player, event.getEffectInstance().getEffect());
        }
    }
}
