package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.AuthModelsCapability;
import com.elfmcys.ysm.capability.ModelInfoCapability;
import com.elfmcys.ysm.capability.ModelInfoSyncAssembler;
import com.elfmcys.ysm.capability.ProjectileModelInfoCapability;
import com.elfmcys.ysm.capability.StarModelsCapability;
import com.elfmcys.ysm.capability.VehicleModelInfoCapability;
import com.elfmcys.ysm.init.ModAttachments;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.model.server.ServerModelService;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.network.forge.HandshakeHandler;
import com.elfmcys.ysm.network.forge.MinecraftStateHandler;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.network.forge.ControlHandler;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.Optional;

public final class CapabilityEvent {
    private CapabilityEvent() {
    }

    /** Fabric 事件注册（替代 @EventBusSubscriber）。 */
    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ServerPlayer serverPlayer) {
                onEntityJoinWorld(serverPlayer);
            }
        });
        // Fabric 移植：NeoForge 的 PlayerEvent.StartTracking 对应物。
        // 玩家开始追踪某个实体（包括另一玩家死亡重生后新实体进入追踪范围）时，
        // 立即把被追踪玩家的模型状态直接发给追踪者；否则其它客户端只能依赖
        // 报告-广播链路，重生的玩家经常收不到状态，表现为"重生后不渲染"。
        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            if (!YesSteveModel.isAvailable()) {
                return;
            }
            if (trackedEntity instanceof ServerPlayer trackPlayer) {
                onTrackingPlayer(trackPlayer, player);
            } else if (trackedEntity instanceof Projectile projectile) {
                ProjectileModelInfoCapability cap = ModAttachments.getProjectileModelInfo(projectile);
                if (cap.isInitialized()) {
                    NetworkHandler.sendToClientPlayer(
                            MinecraftStateHandler.projectile(projectile.getId(), cap), player);
                }
            } else if (trackedEntity != null) {
                VehicleModelInfoCapability cap = ModAttachments.getVehicleModelInfo(trackedEntity);
                if (cap.isInitialized()) {
                    NetworkHandler.sendToClientPlayer(
                            MinecraftStateHandler.vehicle(trackedEntity.getId(), cap), player);
                }
            }
        });
    }

    /** 把被追踪玩家的模型状态发送给追踪者（PlayerEvent.StartTracking 移植）。 */
    public static void onTrackingPlayer(ServerPlayer trackedPlayer, ServerPlayer trackingPlayer) {
        ModelInfoCapability cap = getModelInfoCap(trackedPlayer);
        if (!NetworkHandler.isPlayerChannelPresent(trackedPlayer) && !cap.isMandatory()) {
            return;
        }
        buildModelInfoPacket(trackedPlayer, cap).ifPresentOrElse(packet ->
                NetworkHandler.sendToClientPlayer(packet, trackingPlayer), cap::markDirty);
    }

    public static void onEntityJoinWorld(ServerPlayer serverPlayer) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        ModelInfoCapability modelInfoCap = getModelInfoCap(serverPlayer);
        if (!NetworkHandler.isPlayerChannelPresent(serverPlayer) && !modelInfoCap.isMandatory()) {
            modelInfoCap.markDirty();
            return;
        }
        modelInfoCap.stopAnimation(serverPlayer);
        buildModelInfoPacket(serverPlayer, modelInfoCap).ifPresentOrElse(packet -> {
            NetworkHandler.sendToClientPlayer(packet, serverPlayer);
        }, modelInfoCap::markDirty);

        AuthModelsCapability authModelsCap = getAuthModelsCap(serverPlayer);
        NetworkHandler.sendToClientPlayer(ControlHandler.authorizedModels(authModelsCap.getAuthModels(), 1), serverPlayer);

        StarModelsCapability starModelCap = getStarModelsCap(serverPlayer);
        NetworkHandler.sendToClientPlayer(ControlHandler.starredModels(starModelCap.getStarModels(), 1), serverPlayer);
    }

    /**
     * 同步客户端服务端数据（ServerTickEvents.END_SERVER_TICK）。
     */
    public static void onServerTick(MinecraftServer server) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        var players = server.getPlayerList().getPlayers();
        var lowBandwidthUsage = ServerConfig.LOW_BANDWIDTH_USAGE.get();
        for (ServerPlayer player : players) {
            if (!player.connection.isAcceptingMessages()) {
                continue;
            }
            ModelInfoCapability cap = getModelInfoCap(player);
            // 握手完成标志必须是"收到过 ClientHello"（peerProfile 被设置）。
            // isPlayerChannelPresent 只是 payload 通道注册判定，本地整合服务器
            // 下恒为 true，用它判断会让重发逻辑永不执行；且首次 ServerHello
            // （PlayerLoggedInEvent）可能早于客户端 beginConnection 被丢弃，
            // 因此握手完成前每 5 tick 快速重发一次，直至客户端回 ClientHello。
            if (NetworkHandler.peerProfile(((com.elfmcys.ysm.mixin.ServerCommonPacketListenerAccessor) player.connection).ysm$getConnection()).isEmpty()
                    && !cap.isMandatory()) {
                if (player.tickCount <= 100 && player.tickCount % 5 == 0
                        || player.tickCount == 200 || player.tickCount == 600
                        || player.tickCount == 1800) {
                    HandshakeHandler.sendServerHello(player);
                }
                continue;
            }
            if (cap.isDirty()) {
                cap.getPropertiesTracker().tick(player, false, lowBandwidthUsage);
                buildModelInfoPacket(player, cap).ifPresent(packet -> {
                    cap.clearDirty();
                    NetworkHandler.broadcastToVisiblePlayersAndSelf(packet, player);
                    if (player.getVehicle() != null && player.getVehicle().getFirstPassenger() == player) {
                        CapabilityEvent.onVehicleSetModel(player.getVehicle(), player);
                    }
                });
            } else {
                cap.getPropertiesTracker().tick(player, true, lowBandwidthUsage);
            }
        }
    }

    public static void onProjectileSetOwner(Projectile projectile, ServerPlayer owner) {
        ModelInfoCapability ownerCap = getModelInfoCap(owner);
        if (!NetworkHandler.isPlayerChannelPresent(owner) && !ownerCap.isMandatory()) {
            return;
        }
        ProjectileModelInfoCapability cap = ModAttachments.getProjectileModelInfo(projectile);
        ownerCap.executeWithMolangVars(molangVars -> {
            cap.init(ownerCap.getModelHash(), molangVars);
            NetworkHandler.broadcastToVisiblePlayers(
                    MinecraftStateHandler.projectile(projectile.getId(), cap), projectile);
        });
    }

    public static void onVehicleSetModel(Entity vehicle, ServerPlayer owner) {
        ModelInfoCapability ownerCap = getModelInfoCap(owner);
        if (!NetworkHandler.isPlayerChannelPresent(owner) && !ownerCap.isMandatory()) {
            return;
        }
        VehicleModelInfoCapability cap = ModAttachments.getVehicleModelInfo(vehicle);
        // 失败就丢弃
        ownerCap.getMolangVars().ifPresent(molangVars -> {
            cap.update(ownerCap.getModelHash(), molangVars);
            NetworkHandler.broadcastToVisiblePlayers(
                    MinecraftStateHandler.vehicle(vehicle.getId(), cap), vehicle);
        });
    }

    private static ModelInfoCapability getModelInfoCap(Player player) {
        return ModAttachments.getModelInfo(player);
    }

    private static Optional<PlayerStateV0.PlayerStateUpdate> buildModelInfoPacket(
            ServerPlayer player, ModelInfoCapability capability) {
        return ServerModelService.current().flatMap(ServerModelService::snapshot)
                .flatMap(snapshot -> ModelInfoSyncAssembler.build(
                        player, capability, snapshot));
    }

    private static AuthModelsCapability getAuthModelsCap(Player player) {
        return ModAttachments.getAuthModels(player);
    }

    private static StarModelsCapability getStarModelsCap(Player player) {
        return ModAttachments.getStarModels(player);
    }
}
