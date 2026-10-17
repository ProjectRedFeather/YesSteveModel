package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.network.forge.ClientProtocolGateway;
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

        if (Boolean.getBoolean("ysm.debug.deathRespawnTest")) {
            // 临时调试：窗口失焦时单人世界会自动暂停，干扰重生测试，先关掉
            Minecraft.getInstance().options.pauseOnLostFocus = false;
            maybeScheduleDeathRespawnTest();
        }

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
                        && !NetworkHandler.isChannelPresent(player.connection.getConnection())) {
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

    // ==== 临时调试：死亡重生验证（验证后删除） ====
    private static final java.util.concurrent.atomic.AtomicBoolean DEBUG_RESPAWN_SCHEDULED =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static void maybeScheduleDeathRespawnTest() {
        if (!DEBUG_RESPAWN_SCHEDULED.compareAndSet(false, true)) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        YesSteveModel.LOGGER.warn("YSM DEBUG: death+respawn test scheduled");
        CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(12000);
            } catch (InterruptedException ignored) {
                return;
            }
            minecraft.execute(() -> {
                var player = minecraft.player;
                if (player == null) {
                    return;
                }
                var service = ClientModelService.instance();
                service.catalog().models().values().stream()
                        .filter(entry -> entry.builtin())
                        .filter(entry -> !entry.displayPath().equals("default")
                                && !entry.displayPath().equals("default.mxc"))
                        .findFirst()
                        .ifPresent(entry -> {
                            var hash = entry.modelHash();
                            var texture = entry.displayDescriptor().view().getPlayer()
                                    .getTextureNames().stream().findFirst().orElse("");
                            var cap = com.elfmcys.ysm.capability.ClientAnimatableCache.getOrCreate(player);
                            cap.updateModelAndTexture(hash, texture);
                            ClientProtocolGateway.selectModel(hash, texture);
                            YesSteveModel.LOGGER.warn("YSM DEBUG: selected model {}", service.displayPath(hash));
                        });
            });
            try {
                Thread.sleep(4000);
            } catch (InterruptedException ignored) {
                return;
            }
            minecraft.execute(() -> {
                YesSteveModel.LOGGER.warn("YSM DEBUG: killing player");
                minecraft.getConnection().sendCommand("kill");
            });
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ignored) {
                return;
            }
            minecraft.execute(() -> {
                YesSteveModel.LOGGER.warn("YSM DEBUG: sending respawn");
                minecraft.getConnection().send(new net.minecraft.network.protocol.game
                        .ServerboundClientCommandPacket(net.minecraft.network.protocol.game
                        .ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            });
            for (var sample = 0; sample < 10; sample++) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {
                    return;
                }
                minecraft.execute(() -> {
                    var player = minecraft.player;
                    if (player == null) {
                        YesSteveModel.LOGGER.warn("YSM DEBUG: no local player");
                        return;
                    }
                    var cap = com.elfmcys.ysm.capability.ClientAnimatableCache.getOrCreate(player);
                    var loadedFlag = false;
                    try {
                        var method = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredMethod("hasClientLoaded");
                        method.setAccessible(true);
                        loadedFlag = (Boolean) method.invoke(player.connection);
                    } catch (Exception ignored) {
                    }
                    YesSteveModel.LOGGER.warn("YSM DEBUG: state tick={} hurt={} death={} dead={} screen={} model={} present={} seek={} bone={} loaded={}",
                            player.tickCount, player.hurtTime, player.deathTime, player.isDeadOrDying(),
                            minecraft.gui.screen() == null ? "null" : minecraft.gui.screen().getClass().getSimpleName(),
                            cap.getModelHash() == null ? "null" : cap.getModelHash().toString().substring(0, 8),
                            cap.isModelPresent(), String.format(java.util.Locale.ROOT, "%.2f", cap.getSeekTime()),
                            (cap.getLoadedGeoModel() == null ? "null" : "bone:" + String.format(java.util.Locale.ROOT, "%.2f/%.2f",
                                    cap.getBone(com.elfmcys.ysm.geckolib3.core.molang.util.StringPool.computeIfAbsent("Head")) == null ? 0f : cap.getBone(com.elfmcys.ysm.geckolib3.core.molang.util.StringPool.computeIfAbsent("Head")).getRotationX(),
                                    cap.getBone(com.elfmcys.ysm.geckolib3.core.molang.util.StringPool.computeIfAbsent("Head")) == null ? 0f : cap.getBone(com.elfmcys.ysm.geckolib3.core.molang.util.StringPool.computeIfAbsent("Head")).getRotationY())),
                            loadedFlag);
                });
            }
        });
    }
}
