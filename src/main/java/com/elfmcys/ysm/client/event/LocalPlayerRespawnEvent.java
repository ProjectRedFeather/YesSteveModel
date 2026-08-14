package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.network.forge.ClientProtocolGateway;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * 本地玩家重生克隆。Fabric 无 ClientPlayerNetworkEvent.Clone，
 * 由 {@link com.elfmcys.ysm.mixin.client.ClientRespawnMixin} 调用。
 */
public class LocalPlayerRespawnEvent {
    private LocalPlayerRespawnEvent() {
    }

    public static void onFire(AbstractClientPlayer oldPlayer, AbstractClientPlayer newPlayer) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        // 仅客户端运行时，执行后续的 copyFrom 会出现 null 值问题
        if (!NetworkHandler.isRemoteChannelPresent()) {
            return;
        }

        var oldCap = ClientAnimatableCache.getOrCreate(oldPlayer);
        var newCap = ClientAnimatableCache.getOrCreate(newPlayer);
        newCap.moveFrom(oldCap);
        ClientProtocolGateway.localPlayerCloned();
    }
}
