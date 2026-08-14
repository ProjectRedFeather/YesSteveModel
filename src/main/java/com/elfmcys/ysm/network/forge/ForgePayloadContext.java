package com.elfmcys.ysm.network.forge;

import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.concurrent.CompletableFuture;

public final class ForgePayloadContext {
    private final IPayloadContext delegate;

    ForgePayloadContext(IPayloadContext delegate) {
        this.delegate = delegate;
    }

    public ServerPlayer getSender() {
        return delegate.player() instanceof ServerPlayer player ? player : null;
    }

    public Connection getNetworkManager() {
        return delegate.connection();
    }

    public CompletableFuture<Void> enqueueWork(Runnable task) {
        return delegate.enqueueWork(task);
    }

    public void setPacketHandled(boolean handled) {
    }
}
