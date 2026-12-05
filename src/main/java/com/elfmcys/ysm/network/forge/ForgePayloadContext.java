package com.elfmcys.ysm.network.forge;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;

import java.util.concurrent.CompletableFuture;

/**
 * 网络消息上下文：适配 Fabric Networking 的接收器上下文。
 * 语义与 NeoForge 的 ForgePayloadContext 一致（getSender / getNetworkManager / enqueueWork）。
 */
public final class ForgePayloadContext {
    private final ServerPlayer sender;
    private final Connection connection;

    private ForgePayloadContext(ServerPlayer sender, Connection connection) {
        this.sender = sender;
        this.connection = connection;
    }

    public static ForgePayloadContext ofServer(ServerPlayNetworking.Context context) {
        var player = context.player();
        return new ForgePayloadContext(player, ((com.elfmcys.ysm.mixin.ServerCommonPacketListenerAccessor) player.connection).ysm$getConnection());
    }

    public static ForgePayloadContext ofClient(ClientPlayNetworking.Context context) {
        var player = context.player();
        return new ForgePayloadContext(null, player.connection.getConnection());
    }

    public ServerPlayer getSender() {
        return sender;
    }

    public Connection getNetworkManager() {
        return connection;
    }

    public CompletableFuture<Void> enqueueWork(Runnable task) {
        if (sender != null && sender.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            return CompletableFuture.runAsync(task, serverLevel.getServer());
        }
        return CompletableFuture.runAsync(task, Minecraft.getInstance());
    }

    public void setPacketHandled(boolean handled) {
    }
}
