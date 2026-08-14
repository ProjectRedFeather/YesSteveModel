package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.network.forge.HandshakeHandler;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

public final class LoginEvent {
    private LoginEvent() {
    }

    /** Fabric 事件注册：玩家登录后发送 YSM ServerHello。 */
    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            onLoggedInServer(handler.getPlayer());
        });
    }

    public static void onLoggedInServer(ServerPlayer serverPlayer) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        HandshakeHandler.sendServerHello(serverPlayer);
    }
}
