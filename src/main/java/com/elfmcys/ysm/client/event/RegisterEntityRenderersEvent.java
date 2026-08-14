package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.renderer.CustomFirstPersonArmRenderer;
import com.elfmcys.ysm.client.renderer.CustomPlayerRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityTypes;

public class RegisterEntityRenderersEvent {
    private static CustomPlayerRenderer CUSTOM_PLAYER_RENDERER;
    private static CustomFirstPersonArmRenderer CUSTOM_FIRST_PERSON_RENDERER;
    private static EntityRendererProvider.Context CONTEXT;

    private RegisterEntityRenderersEvent() {
    }

    /** Fabric 注册：捕获渲染器上下文 + 资源重载监听。 */
    public static void register() {
        EntityRendererRegistry.register(EntityTypes.PLAYER, ctx -> {
            CONTEXT = ctx;
            init(ctx.getResourceManager());
            return new AvatarRenderer(ctx, false);
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public Identifier getFabricId() {
                        return Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "renderers");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager manager) {
                        init(manager);
                    }
                });
    }

    private static void init(ResourceManager resourceManager) {
        if (CONTEXT == null) {
            return;
        }
        CUSTOM_PLAYER_RENDERER = new CustomPlayerRenderer(CONTEXT);
        CUSTOM_FIRST_PERSON_RENDERER = new CustomFirstPersonArmRenderer();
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
