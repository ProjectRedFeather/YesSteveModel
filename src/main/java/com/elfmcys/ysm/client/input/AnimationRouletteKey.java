package com.elfmcys.ysm.client.input;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.gui.AnimationRouletteScreen;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(value = Dist.CLIENT)
public class AnimationRouletteKey {
    public static final KeyMapping ANIMATION_ROULETTE_KEY = new KeyMapping("key.yes_steve_model.animation_roulette.desc",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            YesSteveModel.KEY_CATEGORY);

    public static final KeyMapping LOCK_ROULETTE_KEY = new KeyMapping("key.yes_steve_model.lock_roulette.desc",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_L,
            YesSteveModel.KEY_CATEGORY);

    @SubscribeEvent
    public static void onKeyboardInput(InputEvent.Key event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (!InputCheckUtil.isInGame()) {
            return;
        }
        if (event.getAction() == GLFW.GLFW_PRESS && InputCheckUtil.keyIsMatch(event, ANIMATION_ROULETTE_KEY)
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
