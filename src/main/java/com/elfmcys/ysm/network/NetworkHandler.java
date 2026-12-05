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
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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
        return ((com.elfmcys.ysm.mixin.ConnectionAccessor) connection).ysm$getChannel().attr(ATTRIBUTE_CHANNEL_VERSION).compareAndSet(null, channelVersion);
    }

    public static boolean setPeerProfile(Connection connection, PeerProtocolProfile profile) {
        return ((com.elfmcys.ysm.mixin.ConnectionAccessor) connection).ysm$getChannel().attr(ATTRIBUTE_PEER_PROFILE).compareAndSet(null, profile);
    }

    public static Optional<PeerProtocolProfile> peerProfile(@Nullable Connection connection) {
        return connection == null || ((com.elfmcys.ysm.mixin.ConnectionAccessor) connection).ysm$getChannel() == null
                ? Optional.empty() : Optional.ofNullable(((com.elfmcys.ysm.mixin.ConnectionAccessor) connection).ysm$getChannel().attr(ATTRIBUTE_PEER_PROFILE).get());
    }

    /** Fabric 下 payload 类型注册后即始终可用（无通道协商状态）。 */
    public static boolean isPlayerChannelPresent(ServerPlayer player) {
        return player != null && player.connection != null;
    }

    /** Fabric 下连接到服务器且已注册 payload 即视为通道存在。 */
    public static boolean isRemoteChannelPresent() {
        return Minecraft.getInstance().getConnection() != null;
    }

    public static boolean isChannelPresent(@Nullable Connection connection) {
        return connection != null && connection.isConnected();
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

    /** Fabric 网络注册：payload 类型 + 全局接收器。在入口（onInitialize / onInitializeClient）调用。 */
    public static synchronized void initNetworking() {
        init();
        if (networkingInitialized) {
            return;
        }
        networkingInitialized = true;
        PayloadTypeRegistry.serverboundPlay().register(ServerboundEnvelope.TYPE, SERVERBOUND_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClientboundEnvelope.TYPE, CLIENTBOUND_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ServerboundEnvelope.TYPE,
                (payload, context) -> payload.handle(ForgePayloadContext.ofServer(context)));
        ClientPlayNetworking.registerGlobalReceiver(ClientboundEnvelope.TYPE,
                (payload, context) -> payload.handle(ForgePayloadContext.ofClient(context)));
    }

    private static boolean networkingInitialized;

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
            ClientPlayNetworking.send(envelope);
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
        var serverPlayer = (ServerPlayer) player;
        if (!serverPlayer.connection.isAcceptingMessages()) {
            envelope.close();
            return;
        }
        sendEnvelope(serverPlayer, envelope);
    }

    public static void broadcastToAllPlayers(ProtoMessage<?> message) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            payload(message).close();
            return;
        }
        for (var player : server.getPlayerList().getPlayers()) {
            if (player.connection.isAcceptingMessages()) {
                sendEnvelope(player, clientbound(payload(message)));
            }
        }
    }

    public static void broadcastToVisiblePlayers(ProtoMessage<?> message, Entity centerEntity) {
        if (!(centerEntity.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            payload(message).close();
            return;
        }
        for (var player : serverLevel.players()) {
            if (player.distanceToSqr(centerEntity) <= 32.0 * 32.0
                    && player.connection.isAcceptingMessages()) {
                sendEnvelope(player, clientbound(payload(message)));
            }
        }
    }

    public static void broadcastToVisiblePlayersAndSelf(ProtoMessage<?> message, Player self) {
        if (!(self.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            payload(message).close();
            return;
        }
        for (var player : serverLevel.players()) {
            if (player.distanceToSqr(self) <= 32.0 * 32.0
                    && player.connection.isAcceptingMessages()) {
                sendEnvelope(player, clientbound(payload(message)));
            }
        }
    }

    /**
     * Fabric 下 netty 在事件循环线程上异步编码数据包，因此不能发送后立即
     * close 信封（编码可能还没发生）。这里给每个玩家独立信封，并在写入
     * 完成（编码结束）后由 ChannelFutureListener 关闭释放。
     */
    private static void sendEnvelope(ServerPlayer player, ClientboundEnvelope envelope) {
        var packet = new net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket(envelope);
        var connection = ((com.elfmcys.ysm.mixin.ServerCommonPacketListenerAccessor) player.connection)
                .ysm$getConnection();
        connection.send(packet, future -> envelope.close(), true);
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
