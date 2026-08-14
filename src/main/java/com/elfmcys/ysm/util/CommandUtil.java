package com.elfmcys.ysm.util;

import com.elfmcys.ysm.fabric.FabricEnv;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

public class CommandUtil {
    private static final String MESSAGE_HEADER = "§6§l【§aYSM§6§l】§r";

    public static Component wrapMessage(Component message) {
        return Component.literal(MESSAGE_HEADER).append(message);
    }

    // 是否为单人模式，或联机模式下的房主
    public static boolean isLocalPlayer(Entity player) {
        return player != null && FabricEnv.isClient() && player.getUUID().equals(Minecraft.getInstance().getUser().getProfileId());
    }

    private static boolean hasPermissionLevel(Entity source, int level) {
        return source instanceof net.minecraft.world.entity.player.Player player
                && player.permissions() instanceof LevelBasedPermissionSet permissions
                && permissions.level().isEqualOrHigherThan(PermissionLevel.byId(level));
    }

    public static boolean hasPermission(@Nullable Entity source, int level) {
        if (source == null) {
            return false;
        }
        if (hasPermissionLevel(source, level)) {
            return true;
        }
        if (isLocalPlayer(source)) {
            return true;
        }
        return false;
    }

    public static boolean hasPermission(CommandSourceStack source, int level) {
        if (source.permissions() instanceof LevelBasedPermissionSet permissions
                && permissions.level().isEqualOrHigherThan(PermissionLevel.byId(level))) {
            return true;
        }
        if (source.getEntity() != null && isLocalPlayer(source.getEntity())) {
            return true;
        }
        return false;
    }

    public static void sendAsyncFeedback(@Nullable final CommandSourceStack oldSource, final Component feedbackMsg, final boolean allowLogging) {
        final MinecraftServer server;
        if (oldSource != null && oldSource.getServer() != null) {
            server = oldSource.getServer();
        } else if (FabricEnv.isClient()) {
            // 客户端整合服（单人/局域网）；联机客户端无服务器则直接返回
            server = Minecraft.getInstance().getSingleplayerServer();
        } else {
            return;
        }
        if (server == null) {
            return;
        }
        server.execute(() -> {
            CommandSourceStack commandSource = null;
            if (oldSource != null && oldSource.getEntity() instanceof ServerPlayer) {
                ServerPlayer newSender = server.getPlayerList().getPlayer(oldSource.getEntity().getUUID());
                if (newSender != null) {
                    commandSource = newSender.createCommandSourceStack();
                }
            }
            if(commandSource == null) {
                commandSource = server.createCommandSourceStack();
            }
            commandSource.sendSuccess(() -> feedbackMsg, allowLogging);
        });
    }
}
