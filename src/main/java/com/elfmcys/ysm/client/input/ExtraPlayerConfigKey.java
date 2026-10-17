package com.elfmcys.ysm.client.input;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.gui.ExtraPlayerConfigScreen;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.elfmcys.ysm.util.InputConstantsCompat;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class ExtraPlayerConfigKey {
    public static final KeyMapping EXTRA_PLAYER_RENDER_KEY = new KeyMapping("key.yes_steve_model.open_extra_player_render.desc",
            InputConstantsCompat.keyType(),
            InputConstantsCompat.keyP(),
            YesSteveModel.keyCategory());

    public static void register() {
        KeyMappingHelper.registerKeyMapping(EXTRA_PLAYER_RENDER_KEY);
        ClientTickEvents.START_CLIENT_TICK.register(client -> onKeyboardInput());
    }

    public static void onKeyboardInput() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (!InputCheckUtil.consumeClick(EXTRA_PLAYER_RENDER_KEY)) {
            return;
        }
        Minecraft.getInstance().gui.setScreen(new ExtraPlayerConfigScreen());
    }
}