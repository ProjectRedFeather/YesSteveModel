package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.client.sound.decoder.DecoderManager;
import com.elfmcys.ysm.client.texture.CustomTextureManager;
import com.elfmcys.ysm.network.forge.ClientProtocolGateway;
import com.elfmcys.ysm.network.forge.PlayerStateHandler;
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
        // 26.3 移除了 Window#getRefreshRate()，改由当前显示模式提供。
        var videoMode = Minecraft.getInstance().getWindow().getActiveVideoMode();
        refreshRate = videoMode == null ? 60 : (int) Math.round(videoMode.getRefreshRate());

        var player = Minecraft.getInstance().player;
        if (player != null) {
            var capability = ClientAnimatableCache.getOrCreate(player);
            capability.handleRoamingVarsChanges();
            // 重放断线重连时因世界尚未加载而被暂存的 authoritative FULL 更新，
            // 否则玩家模型会一直停留在卸载后的默认状态。
            PlayerStateHandler.retryPendingUpdates();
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
