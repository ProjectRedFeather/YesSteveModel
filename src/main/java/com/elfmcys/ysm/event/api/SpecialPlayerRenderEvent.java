package com.elfmcys.ysm.event.api;

import com.elfmcys.ysm.client.entity.CustomPlayerEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 玩家模型渲染前派发的事件（Fabric 自研分发，替代 NeoForge Event）。
 */
public class SpecialPlayerRenderEvent {
    private final Player player;
    private final CustomPlayerEntity customPlayer;
    private final String modelId;
    private boolean canceled;
    @Nullable
    private Identifier textureLocationOverride;

    public SpecialPlayerRenderEvent(Player player, CustomPlayerEntity customPlayer, String modelId) {
        this.player = player;
        this.customPlayer = customPlayer;
        this.modelId = modelId;
    }

    public Player getPlayer() {
        return player;
    }

    public CustomPlayerEntity getCustomPlayer() {
        return customPlayer;
    }

    public String getModelId() {
        return modelId;
    }

    public boolean isCanceled() {
        return canceled;
    }

    public void setCanceled(boolean canceled) {
        this.canceled = canceled;
    }

    @Nullable
    public Identifier getTextureLocationOverride() {
        return textureLocationOverride;
    }

    public void setTextureLocationOverride(@Nullable Identifier textureLocationOverride) {
        this.textureLocationOverride = textureLocationOverride;
    }
}
