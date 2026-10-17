package com.elfmcys.ysm.client.input;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.gui.AnimationRouletteScreen;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.elfmcys.ysm.util.InputConstantsCompat;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class AnimationRouletteKey {
    public static final KeyMapping ANIMATION_ROULETTE_KEY = new KeyMapping("key.yes_steve_model.animation_roulette.desc",
            InputConstantsCompat.keyType(),
            InputConstantsCompat.keyZ(),
            YesSteveModel.keyCategory());

    public static final KeyMapping LOCK_ROULETTE_KEY = new KeyMapping("key.yes_steve_model.lock_roulette.desc",
            InputConstantsCompat.keyType(),
            InputConstantsCompat.keyL(),
            YesSteveModel.keyCategory());

    public static void register() {
        KeyMappingHelper.registerKeyMapping(ANIMATION_ROULETTE_KEY);
        KeyMappingHelper.registerKeyMapping(LOCK_ROULETTE_KEY);
        ClientTickEvents.START_CLIENT_TICK.register(client -> onKeyboardInput());
    }

    public static void onKeyboardInput() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (InputCheckUtil.consumeClick(ANIMATION_ROULETTE_KEY)
                && (!NetworkHandler.isRemoteChannelPresent() || ServerConfig.CAN_SWITCH_MODEL.get())) {
            if (Minecraft.getInstance().player != null) {
                var cap = ClientAnimatableCache.getOrCreate(Minecraft.getInstance().player);
                String modelId = cap.getModelId();
                var model = cap.getModelRenderTarget();
                if (model != null && !model.info().properties().extraAnimationOrderMap().isEmpty()) {
                    if (Minecraft.getInstance().gui.screen() == null) {
                        Minecraft.getInstance().gui.setScreen(new AnimationRouletteScreen(modelId, model, cap));
                        return;
                    }
                    if (Minecraft.getInstance().gui.screen() instanceof AnimationRouletteScreen) {
                        Minecraft.getInstance().gui.setScreen(null);
                    }
                }
            }
        }
    }
}