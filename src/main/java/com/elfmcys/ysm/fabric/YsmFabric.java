package com.elfmcys.ysm.fabric;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.event.CapabilityEvent;
import com.elfmcys.ysm.event.CommonEvent;
import com.elfmcys.ysm.event.LoggedOutEvent;
import com.elfmcys.ysm.event.LoginEvent;
import com.elfmcys.ysm.event.ServerStartingEvent;
import com.elfmcys.ysm.init.ModAttachments;
import com.elfmcys.ysm.util.NativeLibUtil;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Fabric entry point (common / server side).
 */
public final class YsmFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ModAttachments.init();
        try {
            NativeLibUtil.load();
        } catch (java.io.IOException error) {
            YesSteveModel.LOGGER.error("Failed to load YSM native library", error);
        }
        if (!NativeLibUtil.isAvailable()) {
            YesSteveModel.LOGGER.error(YesSteveModel.getUnavailableMessageString());
            return;
        }
        ServerConfig.init();
        CommonEvent.setupCommon();

        // 服务端事件注册（替代 NeoForge @EventBusSubscriber）
        ServerLifecycleEvents.SERVER_STARTING.register(ServerStartingEvent::onServerStarting);
        ServerLifecycleEvents.SERVER_STOPPING.register(ServerStartingEvent::onServerStopping);
        ServerTickEvents.END_SERVER_TICK.register(CapabilityEvent::onServerTick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                com.elfmcys.ysm.event.CommandRegistry.registerCommands(dispatcher));
        LoginEvent.register();
        LoggedOutEvent.register();
        CapabilityEvent.register();

        // 所有模组初始化完成后再发现 @YsmEventHandler，与上游 FMLLoadCompleteEvent 的时机对齐
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                com.elfmcys.ysm.api.internal.event.YsmEventHandlerLoader.load());
    }
}
