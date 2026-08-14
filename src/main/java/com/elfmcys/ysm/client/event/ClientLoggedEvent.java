package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.network.forge.ClientSessionRuntime;
import com.elfmcys.ysm.network.session.ActiveSessionMode;
import com.elfmcys.ysm.network.session.SessionMode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class ClientLoggedEvent {
    private static boolean LOGGED_IN = false;

    private ClientLoggedEvent() {
    }

    /** Fabric 事件注册（ClientPlayConnectionEvents.JOIN / DISCONNECT）。 */
    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                onPlayerLoggedIn(handler.getConnection()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onPlayerLoggedOut());
    }

    public static void onPlayerLoggedIn(Connection connection) {
        if (LOGGED_IN) {
            // 上一次连接的 DISCONNECT 可能没有触发（异常断开、事件丢失或乱序），
            // 会话状态残留。若直接返回，本次连接永远不会重新握手，模型目录与玩家
            // 模型都停留在卸载后的空状态（表现为模型完全不渲染）。这里先把残留的
            // 旧会话按断开流程清理掉，再按新连接重新建立会话。
            YesSteveModel.LOGGER.warn(
                    "YSM client joined while a previous session was still active; resetting the stale session");
            onPlayerLoggedOut();
        }
        if (!YesSteveModel.isAvailable()) {
            LOGGED_IN = true;
            YesSteveModel.sendUnavailableMessage();
            return;
        }
        try {
            ClientModelService.instance().awaitBuiltinReadiness();
        } catch (RuntimeException error) {
            YesSteveModel.LOGGER.error(
                    "Builtin models were not ready before entering the level", error);
            connection.disconnect(Component.translatable(
                    "disconnect.yes_steve_model.builtin_initialization_failed"));
            return;
        }
        var connectionGeneration = ClientSessionRuntime.beginConnection();
        // 单机整合服：双方都是本模组，ServerHello 一定会到达，但世界加载 + 内置
        // 模型烘焙可能超过 5 秒；若按截止时间先落到 LOCAL_ONLY，之后的模型切换
        // 请求会因为没有 transport 而全部静默失败。因此本地服务器不设探测截止。
        if (!Minecraft.getInstance().isLocalServer()) {
            CompletableFuture.runAsync(
                    () -> Minecraft.getInstance().execute(
                            () -> ClientSessionRuntime.completeGameServerDetection(connectionGeneration)),
                    CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS));
        }
        LOGGED_IN = true;

        if (Minecraft.getInstance().isLocalServer()) {
            return;
        }
        var notifyThread = new Thread(() -> {
            try {
                Thread.sleep(60000);
            } catch (InterruptedException ignored) {
                return;
            }
            Minecraft.getInstance().execute(() -> {
                var player = Minecraft.getInstance().player;
                var session = ClientSessionRuntime.snapshot();
                if (player != null && player.connection.isAcceptingMessages()
                        && session.requestedMode() == SessionMode.AUTO
                        && session.activeMode().orElse(null) == ActiveSessionMode.LOCAL_ONLY
                        && !NetworkHandler.isChannelPresent(((com.elfmcys.ysm.mixin.ServerCommonPacketListenerAccessor) player.connection).ysm$getConnection())) {
                    player.sendSystemMessage(Component.translatable("message.yes_steve_model.client.server_not_found"));
                }
            });
        });
        notifyThread.setDaemon(true);
        notifyThread.start();
    }

    public static void onPlayerLoggedOut() {
        if (!LOGGED_IN) {
            return;
        }
        LOGGED_IN = false;
        if (YesSteveModel.isAvailable()) {
            ClientSessionRuntime.disconnect();
        }
    }
}
