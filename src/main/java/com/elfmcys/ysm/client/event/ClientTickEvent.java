package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.client.sound.decoder.DecoderManager;
import com.elfmcys.ysm.client.texture.CustomTextureManager;
import com.elfmcys.ysm.network.forge.ClientProtocolGateway;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public class ClientTickEvent {
    private static int tickCount;
    private static int refreshRate = 60;

    private ClientTickEvent() {
    }

    /** Fabric 事件注册（ClientTickEvents.START_CLIENT_TICK）。 */
    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> onClientTick());
    }

    public static void onClientTick() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        tickCount++;
        CustomTextureManager.tick();
        ClientModelService.current().ifPresent(ClientModelService::tick);
        DecoderManager.tick();
        refreshRate = Minecraft.getInstance().getWindow().getRefreshRate();

        var player = Minecraft.getInstance().player;
        if (player != null) {
            var capability = ClientAnimatableCache.getOrCreate(player);
            capability.handleRoamingVarsChanges();
            ClientProtocolGateway.tick(player, capability);
        }
    }

    public static int getTickCount() {
        return tickCount;
    }

    public static int getRefreshRate() {
        return refreshRate;
    }
}
