package com.elfmcys.ysm.fabric;

import com.elfmcys.ysm.client.event.ClientLoggedEvent;
import com.elfmcys.ysm.client.event.ClientSetupEvent;
import com.elfmcys.ysm.client.event.ClientTickEvent;
import com.elfmcys.ysm.client.event.RegisterEntityRenderersEvent;
import com.elfmcys.ysm.client.event.RenderFirstPlayerBackground;
import com.elfmcys.ysm.client.event.VanillaPlayerRenderEvent;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.init.ModSounds;
import com.elfmcys.ysm.network.NetworkHandler;
import net.fabricmc.api.ClientModInitializer;

/**
 * Fabric client entry point.
 */
public final class YsmFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfig.init();
        ModSounds.init();
        NetworkHandler.initNetworking();

        // 事件与注册（替代 NeoForge @EventBusSubscriber）
        ClientLoggedEvent.register();
        ClientTickEvent.register();
        ClientSetupEvent.onRegisterKeyMappings();
        ClientSetupEvent.onRegisterGuiOverlays();
        RegisterEntityRenderersEvent.register();
        VanillaPlayerRenderEvent.register();

        ClientSetupEvent.onClientSetup();

        // 所有模组初始化完成后再发现 @YsmEventHandler，与上游 FMLLoadCompleteEvent 的时机对齐
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED
                .register(client -> com.elfmcys.ysm.api.internal.event.YsmEventHandlerLoader.load());
    }
}
