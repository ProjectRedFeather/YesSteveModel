package com.elfmcys.ysm.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.model.server.ServerModelService;
import net.minecraft.server.MinecraftServer;

public class ServerStartingEvent {
    private ServerStartingEvent() {
    }

    /** ServerLifecycleEvents.SERVER_STARTING。 */
    public static void onServerStarting(MinecraftServer server) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        ServerModelService.start(server);
    }

    /** ServerLifecycleEvents.SERVER_STOPPING。 */
    public static void onServerStopping(MinecraftServer server) {
        ServerModelService.current().ifPresent(ServerModelService::close);
    }
}
