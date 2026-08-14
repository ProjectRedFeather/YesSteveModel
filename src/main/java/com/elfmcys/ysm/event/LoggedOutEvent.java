package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.model.server.ServerModelService;
import com.elfmcys.ysm.network.NetworkHandler;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

public class LoggedOutEvent {
    private LoggedOutEvent() {
    }

    /** Fabric 事件注册：玩家断开连接。 */
    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var serverPlayer = handler.getPlayer();
            onPlayerLoggedOut(serverPlayer);
        });
    }

    public static void onPlayerLoggedOut(ServerPlayer serverPlayer) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (NetworkHandler.isPlayerChannelPresent(serverPlayer)) {
            ServerModelService.current().ifPresent(service -> service.playerDisconnected(serverPlayer.getUUID()));
        }
    }
}
