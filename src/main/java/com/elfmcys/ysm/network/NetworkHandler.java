package com.elfmcys.ysm.network;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.network.forge.AssetTransferHandler;
import com.elfmcys.ysm.network.forge.ClientboundEnvelope;
import com.elfmcys.ysm.network.forge.ControlHandler;
import com.elfmcys.ysm.network.forge.ForgeMessageBinding;
import com.elfmcys.ysm.network.forge.ForgePayloadContext;
import com.elfmcys.ysm.network.forge.ForgeProtoCodec;
import com.elfmcys.ysm.network.forge.ForgeProtocolRegistry;
import com.elfmcys.ysm.network.forge.HandshakeHandler;
import com.elfmcys.ysm.network.forge.MinecraftStateHandler;
import com.elfmcys.ysm.network.forge.PlayerStateHandler;
import com.elfmcys.ysm.network.forge.ServerboundEnvelope;
import com.elfmcys.ysm.network.protocol.MessageDirection;
import com.elfmcys.ysm.network.protocol.PeerProtocolProfile;
import com.elfmcys.ysm.network.protocol.ProtocolMessageSpec;
import com.elfmcys.ysm.network.protocol.ProtocolVersion;
import com.elfmcys.ysm.network.protocol.ProtocolMessages;
import com.elfmcys.ysm.proto.network.protocol.v0.AssetTransferV0;
import com.elfmcys.ysm.proto.network.protocol.v0.ControlV0;
import com.elfmcys.ysm.proto.network.protocol.v0.HandshakeV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.proto.network.protocol.v0.minecraft.MinecraftStateV0;
import io.netty.util.AttributeKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;
import us.hebi.quickbuf.ProtoMessage;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class NetworkHandler {
    public static final String VERSION = ProtocolVersion.TRANSPORT_VERSION;
    public static final Identifier CHANNEL_NAME =
            Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, ProtocolVersion.CHANNEL_PATH);
    private static final AttributeKey<String> ATTRIBUTE_CHANNEL_VERSION =
            AttributeKey.valueOf(YesSteveModel.MOD_ID + "_channel_version");
    private static final AttributeKey<PeerProtocolProfile> ATTRIBUTE_PEER_PROFILE =
            AttributeKey.valueOf(YesSteveModel.MOD_ID + "_peer_protocol_profile");
    private static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ServerboundEnvelope>
            SERVERBOUND_CODEC = CustomPacketPayload.codec(ForgeProtoCodec::encode,
            buffer -> (ServerboundEnvelope) ForgeProtoCodec.decode(buffer, MessageDirection.CLIENT_TO_SERVER));
    private static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ClientboundEnvelope>
            CLIENTBOUND_CODEC = CustomPacketPayload.codec(ForgeProtoCodec::encode,
            buffer -> (ClientboundEnvelope) ForgeProtoCodec.decode(buffer, MessageDirection.SERVER_TO_CLIENT));
    private static boolean initialized;

    private NetworkHandler() {
    }

    public static boolean setChannelVersion(Connection connection, String channelVersion) {
        return connection.channel().attr(ATTRIBUTE_CHANNEL_VERSION).compareAndSet(null, channelVersion);
    }

    public static boolean setPeerProfile(Connection connection, PeerProtocolProfile profile) {
        return connection.channel().attr(ATTRIBUTE_PEER_PROFILE).compareAndSet(null, profile);
    }

    public static Optional<PeerProtocolProfile> peerProfile(@Nullable Connection connection) {
        return connection == null || connection.channel() == null
                ? Optional.empty() : Optional.ofNullable(connection.channel().attr(ATTRIBUTE_PEER_PROFILE).get());
    }

    @SuppressWarnings("ConstantValue")
    public static boolean isPlayerChannelPresent(ServerPlayer player) {
        return player.connection != null && NetworkRegistry.hasChannel(
                player.connection, ClientboundEnvelope.TYPE.id());
    }

    public static boolean isRemoteChannelPresent() {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        return listener != null && NetworkRegistry.hasChannel(listener, ServerboundEnvelope.TYPE.id());
    }

    public static boolean isChannelPresent(@Nullable Connection connection) {
        return connection != null && connection.channel() != null
                && (NetworkRegistry.hasChannel(connection, ConnectionProtocol.PLAY, ServerboundEnvelope.TYPE.id())
                || NetworkRegistry.hasChannel(connection, ConnectionProtocol.PLAY, ClientboundEnvelope.TYPE.id()));
    }

    public static boolean isPayloadChannel(Identifier id) {
        return ServerboundEnvelope.TYPE.id().equals(id) || ClientboundEnvelope.TYPE.id().equals(id);
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        registerProto(HandshakeV0.ClientHello.class, HandshakeV0.ClientHello::parseFrom,
                HandshakeHandler::handleClientHello);
        registerProto(HandshakeV0.ServerHello.class, HandshakeV0.ServerHello::parseFrom,
                HandshakeHandler::handleServerHello);
        registerProto(PlayerStateV0.PlayerStateReport.class, PlayerStateV0.PlayerStateReport::parseFrom,
                PlayerStateHandler::handleReport);
        registerProto(PlayerStateV0.PlayerStateUpdate.class, PlayerStateV0.PlayerStateUpdate::parseFrom,
                PlayerStateHandler::handleUpdate);
        registerProto(ControlV0.SelectModelRequest.class, ControlV0.SelectModelRequest::parseFrom,
                ControlHandler::handleSelectModel);
        registerProto(ControlV0.AuthorizedModelsSnapshot.class, ControlV0.AuthorizedModelsSnapshot::parseFrom,
                ControlHandler::handleAuthorizedModels);
        registerProto(ControlV0.StarredModelsSnapshot.class, ControlV0.StarredModelsSnapshot::parseFrom,
                ControlHandler::handleStarredModels);
        registerProto(ControlV0.UpdateStarredModelRequest.class, ControlV0.UpdateStarredModelRequest::parseFrom,
                ControlHandler::handleUpdateStar);
        registerProto(ControlV0.EntityAnimationActionRequest.class, ControlV0.EntityAnimationActionRequest::parseFrom,
                ControlHandler::handleEntityAnimation);
        registerProto(ControlV0.ExecuteMolangEvent.class, ControlV0.ExecuteMolangEvent::parseFrom,
                ControlHandler::handleExecuteMolang);
        registerProto(ControlV0.SubmitRouletteExpressionRequest.class,
                ControlV0.SubmitRouletteExpressionRequest::parseFrom, ControlHandler::handleSubmitRoulette);
        registerProto(ControlV0.EmitMolangSync.class, ControlV0.EmitMolangSync::parseFrom,
                ControlHandler::handleEmitMolangSync);
        registerProto(ControlV0.MolangSyncEvent.class, ControlV0.MolangSyncEvent::parseFrom,
                ControlHandler::handleMolangSync);
        registerProto(ControlV0.SwingHandRequest.class, ControlV0.SwingHandRequest::parseFrom,
                ControlHandler::handleSwingHand);
        registerProto(MinecraftStateV0.ProjectileModelState.class, MinecraftStateV0.ProjectileModelState::parseFrom,
                MinecraftStateHandler::handleProjectile);
        registerProto(MinecraftStateV0.VehicleModelState.class, MinecraftStateV0.VehicleModelState::parseFrom,
                MinecraftStateHandler::handleVehicle);
        register(AssetTransferV0.AssetFragment.class, AssetTransferV0.AssetFragment::parseFrom,
                AssetTransferHandler::handleFragmentPayload);
        registerProto(AssetTransferV0.ModelAssetBatchRequest.class, AssetTransferV0.ModelAssetBatchRequest::parseFrom,
                AssetTransferHandler::handleBatchRequest);
        registerProto(AssetTransferV0.ModelAssetBatchFailure.class, AssetTransferV0.ModelAssetBatchFailure::parseFrom,
                AssetTransferHandler::handleBatchFailure);
        registerProto(AssetTransferV0.CatalogResyncRequest.class, AssetTransferV0.CatalogResyncRequest::parseFrom,
                AssetTransferHandler::handleCatalogResync);
        registerProto(AssetTransferV0.ModelAssetBatchCancel.class, AssetTransferV0.ModelAssetBatchCancel::parseFrom,
                AssetTransferHandler::handleBatchCancel);
        registerProto(AssetTransferV0.AssetTransferRelease.class, AssetTransferV0.AssetTransferRelease::parseFrom,
                AssetTransferHandler::handleTransferRelease);
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        init();
        var registrar = event.registrar(VERSION).optional().executesOn(HandlerThread.NETWORK);
        registrar.playToServer(ServerboundEnvelope.TYPE, SERVERBOUND_CODEC, ServerboundEnvelope::handle);
        registrar.playToClient(ClientboundEnvelope.TYPE, CLIENTBOUND_CODEC, ClientboundEnvelope::handle);
    }

    private static <T extends ProtoMessage<T>> void registerProto(
            Class<T> type, ForgeProtoCodec.Parser<T> parser,
            BiConsumer<T, Supplier<ForgePayloadContext>> handler) {
        register(type, parser, (payload, context) -> {
            try (payload) {
                if (payload.raw().isPresent()) {
                    throw new IllegalArgumentException("Raw attachment is not valid for " + type.getName());
                }
                handler.accept(payload.protobuf(), context);
            }
        });
    }

    private static <T extends ProtoMessage<T>> void register(
            Class<T> type, ForgeProtoCodec.Parser<T> parser,
            BiConsumer<NetworkPayload<T>, Supplier<ForgePayloadContext>> handler) {
        ProtocolMessageSpec<T> spec = ProtocolMessages.REGISTRY.find(type).orElseThrow();
        ForgeProtocolRegistry.add(new ForgeMessageBinding<>(spec, parser, handler));
    }

    public static void sendToServer(ProtoMessage<?> message) {
        sendToServer(payload(message));
    }

    public static void sendToServer(NetworkPayload<?> payload) {
        if (!isRemoteChannelPresent()) {
            payload.close();
            return;
        }
        var envelope = serverbound(payload);
        try {
            ClientPacketDistributor.sendToServer(envelope);
        } catch (Throwable error) {
            envelope.close();
            throw error;
        }
    }

    public static void sendToClientPlayer(ProtoMessage<?> message, Player player) {
        sendToClientPlayer(payload(message), player);
    }

    public static void sendToClientPlayer(NetworkPayload<?> payload, Player player) {
        var envelope = clientbound(payload);
        try {
            PacketDistributor.sendToPlayer((ServerPlayer) player, envelope);
        } catch (Throwable error) {
            envelope.close();
            throw error;
        }
    }

    public static void broadcastToAllPlayers(ProtoMessage<?> message) {
        PacketDistributor.sendToAllPlayers(clientbound(payload(message)));
    }

    public static void broadcastToVisiblePlayers(ProtoMessage<?> message, Entity centerEntity) {
        PacketDistributor.sendToPlayersTrackingEntity(centerEntity, clientbound(payload(message)));
    }

    public static void broadcastToVisiblePlayersAndSelf(ProtoMessage<?> message, Player self) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(self, clientbound(payload(message)));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static NetworkPayload<?> payload(ProtoMessage<?> message) {
        return NetworkPayload.protobuf((ProtoMessage) message);
    }

    private static ServerboundEnvelope serverbound(NetworkPayload<?> payload) {
        return new ServerboundEnvelope(binding(payload, MessageDirection.CLIENT_TO_SERVER), payload, true);
    }

    private static ClientboundEnvelope clientbound(NetworkPayload<?> payload) {
        return new ClientboundEnvelope(binding(payload, MessageDirection.SERVER_TO_CLIENT), payload, true);
    }

    private static ForgeMessageBinding<?> binding(NetworkPayload<?> payload, MessageDirection direction) {
        var spec = ProtocolMessages.REGISTRY.find(payload.protobuf().getClass())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unregistered protocol message type: " + payload.protobuf().getClass().getName()));
        if (spec.direction() != direction) {
            throw new IllegalArgumentException("Protocol message has the wrong network direction");
        }
        return ForgeProtocolRegistry.find(spec.id(), direction).orElseThrow();
    }
}
