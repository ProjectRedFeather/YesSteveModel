package com.elfmcys.ysm.client.input;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.gui.ConfigScreen;
import com.elfmcys.ysm.client.gui.DisclaimerScreen;
import com.elfmcys.ysm.client.gui.PlayerModelScreen;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.elfmcys.ysm.util.InputConstantsCompat;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class PlayerModelScreenKey {
    public static final KeyMapping PLAYER_MODEL_KEY = new KeyMapping("key.yes_steve_model.player_model.desc",
            InputConstantsCompat.keyType(),
            InputConstantsCompat.keyY(),
            YesSteveModel.keyCategory());

    public static void register() {
        KeyMappingHelper.registerKeyMapping(PLAYER_MODEL_KEY);
        ClientTickEvents.START_CLIENT_TICK.register(client -> onKeyboardInput());
    }

    public static void onKeyboardInput() {
        if (!InputCheckUtil.consumeClick(PLAYER_MODEL_KEY)) {
            return;
        }
        if (!YesSteveModel.isAvailable()) {
            YesSteveModel.sendUnavailableMessage();
            return;
        }
        if (NetworkHandler.isRemoteChannelPresent() && !ServerConfig.CAN_SWITCH_MODEL.get()) {
            Minecraft.getInstance().gui.setScreen(new ConfigScreen(null));
            return;
        }
        if (ClientConfig.DISCLAIMER_SHOW.get()) {
            Minecraft.getInstance().gui.setScreen(new DisclaimerScreen());
        } else {
            Minecraft.getInstance().gui.setScreen(new PlayerModelScreen());
        }
    }
}