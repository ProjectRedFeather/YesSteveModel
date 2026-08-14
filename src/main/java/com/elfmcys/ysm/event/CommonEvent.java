package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.model.ModelRuntime;
import com.elfmcys.ysm.network.NetworkHandler;

/**
 * 公共初始化（Fabric 入口调用）：替代 NeoForge 的 FMLCommonSetupEvent /
 * RegisterPayloadHandlersEvent 订阅。
 */
public final class CommonEvent {
    private CommonEvent() {
    }

    public static void setupCommon() {
        if (!YesSteveModel.isAvailable()) {
            YesSteveModel.LOGGER.warn(YesSteveModel.getUnavailableWarning());
            return;
        }
        ModelRuntime.initialize();
        NetworkHandler.initNetworking();
    }
}
