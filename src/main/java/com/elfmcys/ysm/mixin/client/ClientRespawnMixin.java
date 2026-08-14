package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.client.event.LocalPlayerRespawnEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric 移植：NeoForge 的 ClientPlayerNetworkEvent.Clone 对应物。
 * 本地玩家重生（ClientboundRespawnPacket 替换玩家实体）时，旧实体被新实体
 * 取代，YSM 的玩家模型状态必须迁移到新 capability 上，否则新玩家会一直以
 * 默认模型渲染（模型"被卸载"后不再恢复）。
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientRespawnMixin {
    @Unique
    private LocalPlayer ysm$respawnOldPlayer;

    @Inject(method = "handleRespawn", at = @At("HEAD"))
    private void ysm$captureOldPlayer(ClientboundRespawnPacket packet, CallbackInfo ci) {
        ysm$respawnOldPlayer = Minecraft.getInstance().player;
    }

    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void ysm$fireRespawnClone(ClientboundRespawnPacket packet, CallbackInfo ci) {
        var oldPlayer = ysm$respawnOldPlayer;
        ysm$respawnOldPlayer = null;
        var newPlayer = Minecraft.getInstance().player;
        if (oldPlayer != null && newPlayer != null && oldPlayer != newPlayer) {
            LocalPlayerRespawnEvent.onFire(oldPlayer, newPlayer);
        }
    }
}
