package com.elfmcys.ysm.client.input;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.gui.overlay.DebugAnimationScreen;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class DebugAnimationKey {
    public static final KeyMapping DEBUG_ANIMATION_KEY = new KeyMapping("key.yes_steve_model.debug_animation.desc",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
            YesSteveModel.keyCategory());

    public static void register() {
        KeyMappingHelper.registerKeyMapping(DEBUG_ANIMATION_KEY);
        ClientTickEvents.START_CLIENT_TICK.register(client -> onKeyboardInput());
    }

    public static void onKeyboardInput() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (!InputCheckUtil.consumeClick(DEBUG_ANIMATION_KEY)) {
            return;
        }
        if (!DebugAnimationScreen.isEnabled()) {
            DebugAnimationScreen.enable();
        } else {
            DebugAnimationScreen.disable();
        }
    }
}