package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.renderer.CustomFirstPersonArmRenderer;
import com.elfmcys.ysm.client.renderer.CustomPlayerRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(value = Dist.CLIENT)
public class RegisterEntityRenderersEvent {
    private static CustomPlayerRenderer CUSTOM_PLAYER_RENDERER;
    private static CustomFirstPersonArmRenderer CUSTOM_FIRST_PERSON_RENDERER;
    private static EntityRendererProvider.Context CONTEXT;

    private static void init(ResourceManager resourceManager) {
        if (CONTEXT == null) {
            return;
        }
        CUSTOM_PLAYER_RENDERER = new CustomPlayerRenderer(CONTEXT);
        CUSTOM_FIRST_PERSON_RENDERER = new CustomFirstPersonArmRenderer();
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        CONTEXT = event.getContext();
        init(CONTEXT.getResourceManager());
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddClientReloadListenersEvent event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        event.addListener(net.minecraft.resources.Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "renderers"),
                (ResourceManagerReloadListener) RegisterEntityRenderersEvent::init);
    }

    public static CustomPlayerRenderer getPlayerRenderer() {
        if (CUSTOM_PLAYER_RENDERER == null) {
            init(Minecraft.getInstance().getResourceManager());
        }
        return CUSTOM_PLAYER_RENDERER;
    }

    public static CustomFirstPersonArmRenderer getFirstPersonArmRenderer() {
        if (CUSTOM_FIRST_PERSON_RENDERER == null) {
            init(Minecraft.getInstance().getResourceManager());
        }
        return CUSTOM_FIRST_PERSON_RENDERER;
    }

}
