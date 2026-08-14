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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.Optional;

@EventBusSubscriber
public final class CapabilityEvent {
    @SubscribeEvent
    public static void onTrackingPlayer(PlayerEvent.StartTracking event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (event.getTarget() instanceof ServerPlayer trackPlayer) {
            final Player player = event.getEntity();
            ModelInfoCapability cap = getModelInfoCap(trackPlayer);
            if (!NetworkHandler.isPlayerChannelPresent(trackPlayer) && !cap.isMandatory()) {
                return;
            }
            buildModelInfoPacket(trackPlayer, cap).ifPresentOrElse(packet -> {
                NetworkHandler.sendToClientPlayer(packet, player);
            }, cap::markDirty);
        } else if (event.getTarget() instanceof Projectile projectile) {
            ProjectileModelInfoCapability cap = projectile.getData(ModAttachments.PROJECTILE_MODEL_INFO.get());
            if (cap.isInitialized()) {
                NetworkHandler.sendToClientPlayer(
                        MinecraftStateHandler.projectile(projectile.getId(), cap), event.getEntity());
            }
        } else if (event.getTarget() != null) {
            VehicleModelInfoCapability cap = event.getTarget().getData(ModAttachments.VEHICLE_MODEL_INFO.get());
            if (cap.isInitialized()) {
                NetworkHandler.sendToClientPlayer(
                        MinecraftStateHandler.vehicle(event.getTarget().getId(), cap), event.getEntity());
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinLevelEvent event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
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
    }

    /**
     * 同步客户端服务端数据
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        var players = event.getServer().getPlayerList().getPlayers();
            var lowBandwidthUsage = ServerConfig.LOW_BANDWIDTH_USAGE.get();
            for (ServerPlayer player : players) {
                ModelInfoCapability cap = getModelInfoCap(player);
                // 握手完成标志必须是"收到过 ClientHello"（peerProfile 被设置）。
                // isPlayerChannelPresent 只是 payload 通道注册判定，本地整合服务器
                // 下恒为 true，用它判断会让重发逻辑永不执行；且首次 ServerHello
                // （PlayerLoggedInEvent）可能早于客户端 beginConnection 被丢弃，
                // 因此握手完成前每 5 tick 快速重发一次，直至客户端回 ClientHello。
                if (NetworkHandler.peerProfile(player.connection.getConnection()).isEmpty()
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
        ProjectileModelInfoCapability cap = projectile.getData(ModAttachments.PROJECTILE_MODEL_INFO.get());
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
        VehicleModelInfoCapability cap = vehicle.getData(ModAttachments.VEHICLE_MODEL_INFO.get());
        // 失败就丢弃
        ownerCap.getMolangVars().ifPresent(molangVars -> {
            cap.update(ownerCap.getModelHash(), molangVars);
            NetworkHandler.broadcastToVisiblePlayers(
                    MinecraftStateHandler.vehicle(vehicle.getId(), cap), vehicle);
        });
    }

    private static ModelInfoCapability getModelInfoCap(Player player) {
        return player.getData(ModAttachments.MODEL_INFO.get());
    }

    private static Optional<PlayerStateV0.PlayerStateUpdate> buildModelInfoPacket(
            ServerPlayer player, ModelInfoCapability capability) {
        return ServerModelService.current().flatMap(ServerModelService::snapshot)
                .flatMap(snapshot -> ModelInfoSyncAssembler.build(
                        player, capability, snapshot));
    }

    private static AuthModelsCapability getAuthModelsCap(Player player) {
        return player.getData(ModAttachments.AUTH_MODELS.get());
    }

    private static StarModelsCapability getStarModelsCap(Player player) {
        return player.getData(ModAttachments.STAR_MODELS.get());
    }
}
